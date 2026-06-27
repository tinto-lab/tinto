package tinto.http

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.SqlConnection
import jakarta.annotation.PostConstruct
import jakarta.enterprise.context.ApplicationScoped
import jakarta.ws.rs.core.Response
import tinto.repository.CheckInRepository
import tinto.repository.LoyaltyCardRepository
import tinto.repository.LoyaltyProgramRepository
import tinto.repository.VendorRepository
import tinto.repository.VendorStaticQrRepository
import org.eclipse.microprofile.config.inject.ConfigProperty
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.time.Instant
import java.util.Base64
import java.util.UUID

data class CheckInRequest(val qrToken: String)
data class CheckInResponse(val cafeId: String, val checkedInAt: Instant)

@ApplicationScoped
class CheckInService(
    private val client: Pool,
    private val checkInRepository: CheckInRepository,
    private val loyaltyProgramRepository: LoyaltyProgramRepository,
    private val loyaltyCardRepository: LoyaltyCardRepository,
    private val vendorRepository: VendorRepository,
    private val vendorStaticQrRepository: VendorStaticQrRepository,
    private val objectMapper: ObjectMapper,
    @param:ConfigProperty(name = "mp.jwt.verify.publickey.location") private val publicKeyLocation: String
) {

    private lateinit var publicKey: PublicKey

    @PostConstruct
    fun init() {
        val pemContent = if (publicKeyLocation.startsWith("file:")) {
            java.io.File(publicKeyLocation.substring(5)).readText()
        } else {
            val resourcePath = if (publicKeyLocation.startsWith("/")) publicKeyLocation else "/$publicKeyLocation"
            CheckInService::class.java.getResourceAsStream(resourcePath)
                ?.reader()?.readText()
                ?: throw IllegalStateException("Public key not found: $publicKeyLocation. Ensure the key is on the classpath or mount it using 'file:' prefix.")
        }

        val pemStripped = pemContent
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace(Regex("\\s"), "")
        publicKey = KeyFactory.getInstance("RSA")
            .generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(pemStripped)))
    }

    private suspend fun <T> Pool.inTransaction(block: suspend (SqlConnection) -> T): T {
        val conn = this.connection.awaitSuspending()
        val tx = conn.begin().awaitSuspending()
        return try {
            val result = block(conn)
            tx.commit().awaitSuspending()
            result
        } catch (e: Throwable) {
            runCatching { tx.rollback().awaitSuspending() }
            throw e
        } finally {
            conn.close().awaitSuspending()
        }
    }

    suspend fun checkIn(userId: UUID, request: CheckInRequest): CheckInResponse {
        val payload = verifyQrToken(request.qrToken)
        return if (payload["type"]?.asText() == "static") {
            checkInWithStaticToken(userId, payload)
        } else {
            checkInWithDynamicToken(userId, payload)
        }
    }

    private suspend fun checkInWithDynamicToken(userId: UUID, payload: JsonNode): CheckInResponse {
        val jti    = payload["jti"]?.asText() ?: throw missingClaims()
        val cafeId = (payload["cafeId"] ?: payload["sub"])?.asText() ?: throw missingClaims()
        val exp    = Instant.ofEpochSecond(payload["exp"]?.asLong() ?: throw missingClaims())
        val vendorId = UUID.fromString(cafeId)

        return client.inTransaction { conn ->
            val program = loyaltyProgramRepository.findLatestByVendor(vendorId, conn)
            if (program != null && !program.active) {
                if (loyaltyCardRepository.findActive(userId, vendorId, conn) == null) {
                    throw CheckInException("Loyalty program has been deactivated", Response.Status.BAD_REQUEST)
                }
            }
            checkInRepository.insert(userId, cafeId, jti, exp, conn)
            stampLoyaltyCard(userId, vendorId, conn)
            CheckInResponse(cafeId, Instant.now())
        }
    }

    private suspend fun checkInWithStaticToken(userId: UUID, payload: JsonNode): CheckInResponse {
        val jti    = payload["jti"]?.asText() ?: throw missingClaims()
        val cafeId = (payload["cafeId"] ?: payload["sub"])?.asText() ?: throw missingClaims()
        val vendorId = UUID.fromString(cafeId)

        vendorRepository.findById(vendorId) ?: throw staleStaticToken()
        val storedJti = vendorStaticQrRepository.findJti(vendorId) ?: throw staleStaticToken()
        if (storedJti != jti) throw staleStaticToken()

        return client.inTransaction { conn ->
            val program = loyaltyProgramRepository.findLatestByVendor(vendorId, conn)
                ?: throw CheckInException("Loyalty program has been deactivated", Response.Status.BAD_REQUEST)
            if (!program.active && loyaltyCardRepository.findActive(userId, vendorId, conn) == null) {
                throw CheckInException("Loyalty program has been deactivated", Response.Status.BAD_REQUEST)
            }

            val cooldownHours = program.staticQrCooldownHours
            if (cooldownHours > 0) {
                val lastCheckIn = checkInRepository.findMostRecentForUser(userId, vendorId, conn)
                if (lastCheckIn != null) {
                    val secondsSinceLast = java.time.Duration.between(lastCheckIn.toInstant(), Instant.now()).seconds
                    if (secondsSinceLast < cooldownHours * 3600L) throw checkInCooldown()
                }
            }

            val freshJti = UUID.randomUUID().toString()
            checkInRepository.insert(userId, cafeId, freshJti, Instant.now(), conn)
            stampLoyaltyCard(userId, vendorId, conn)
            CheckInResponse(cafeId, Instant.now())
        }
    }

    private suspend fun stampLoyaltyCard(userId: UUID, vendorId: UUID, conn: SqlConnection) {
        val program = loyaltyProgramRepository.findLatestByVendor(vendorId, conn) ?: return
        val existingCard = loyaltyCardRepository.findActive(userId, vendorId, conn)
        // Skip issuing a new card if the program was deactivated between the pre-check and here.
        if (existingCard == null && !program.active) return
        val card = existingCard ?: loyaltyCardRepository.create(userId, vendorId, program, conn)
        val updated = loyaltyCardRepository.incrementAndGet(card.id, conn)
        if (updated.stampCount >= updated.goalCount) {
            loyaltyCardRepository.updateStatus(card.id, "redeemable", conn)
        }
    }

    private fun verifyQrToken(jwt: String): JsonNode {
        val parts = jwt.split(".")
        if (parts.size != 3) throw invalidToken()

        val signedData = "${parts[0]}.${parts[1]}".toByteArray(Charsets.UTF_8)
        val signature  = Base64.getDecoder().decode(parts[2].toBase64Padded())

        val valid = Signature.getInstance("SHA256withRSA").run {
            initVerify(publicKey)
            update(signedData)
            verify(signature)
        }
        if (!valid) throw invalidSignature()

        val payload = objectMapper.readTree(Base64.getDecoder().decode(parts[1].toBase64Padded()))

        if (payload["iss"]?.asText() != "tinto") throw invalidIssuer()
        if (payload["type"]?.asText() != "static") {
            val exp = payload["exp"]?.asLong() ?: throw missingClaims()
            if (Instant.ofEpochSecond(exp).isBefore(Instant.now())) throw expiredToken()
        }

        return payload
    }

    private fun String.toBase64Padded(): String {
        var s = replace("-", "+").replace("_", "/")
        while (s.length % 4 != 0) s += "="
        return s
    }
}
