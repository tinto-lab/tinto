package tinto.http

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import jakarta.ws.rs.core.Response
import tinto.db.CheckInRepository
import tinto.db.LoyaltyCardRepository
import tinto.db.LoyaltyProgramRepository
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.time.Instant
import java.util.Base64
import java.util.UUID

data class CheckInRequest(val qrToken: String)
data class CheckInResponse(val cafeId: String, val checkedInAt: Instant)

@ApplicationScoped
class CheckInService {

    @Inject
    lateinit var checkInRepository: CheckInRepository

    @Inject
    lateinit var loyaltyProgramRepository: LoyaltyProgramRepository

    @Inject
    lateinit var loyaltyCardRepository: LoyaltyCardRepository

    @Inject
    lateinit var objectMapper: ObjectMapper

    suspend fun checkIn(userId: UUID, request: CheckInRequest): CheckInResponse {
        val payload = verifyQrToken(request.qrToken)
        val jti    = payload["jti"]?.asText() ?: throw missingClaims()
        val cafeId = (payload["cafeId"] ?: payload["sub"])?.asText() ?: throw missingClaims()
        val exp    = Instant.ofEpochSecond(payload["exp"]?.asLong() ?: throw missingClaims())
        val vendorId = UUID.fromString(cafeId)

        // Reject before recording if program is deactivated and customer has no existing card.
        val program = loyaltyProgramRepository.findLatestByVendor(vendorId)
        if (program != null && !program.active) {
            if (loyaltyCardRepository.findActive(userId, vendorId) == null) {
                throw CheckInException("Loyalty program has been deactivated", Response.Status.BAD_REQUEST)
            }
        }

        checkInRepository.insert(userId, cafeId, jti, exp)
        stampLoyaltyCard(userId, vendorId)
        return CheckInResponse(cafeId, Instant.now())
    }

    private suspend fun stampLoyaltyCard(userId: UUID, vendorId: UUID) {
        val program = loyaltyProgramRepository.findLatestByVendor(vendorId) ?: return
        val existingCard = loyaltyCardRepository.findActive(userId, vendorId)
        // Skip issuing a new card if the program was deactivated between the pre-check and here.
        if (existingCard == null && !program.active) return
        val card = existingCard ?: loyaltyCardRepository.create(userId, vendorId, program)
        val updated = loyaltyCardRepository.incrementAndGet(card.id)
        if (updated.stampCount >= updated.goalCount) {
            loyaltyCardRepository.updateStatus(card.id, "redeemable")
        }
    }

    private fun verifyQrToken(jwt: String): JsonNode {
        val parts = jwt.split(".")
        if (parts.size != 3) throw invalidToken()

        val signedData = "${parts[0]}.${parts[1]}".toByteArray(Charsets.UTF_8)
        val signature  = Base64.getDecoder().decode(parts[2].toBase64Padded())

        val pemStripped = CheckInService::class.java.getResourceAsStream("/publicKey.pem")!!
            .reader().readText()
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace(Regex("\\s"), "")
        val publicKey = KeyFactory.getInstance("RSA")
            .generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(pemStripped)))

        val valid = Signature.getInstance("SHA256withRSA").run {
            initVerify(publicKey)
            update(signedData)
            verify(signature)
        }
        if (!valid) throw invalidSignature()

        val payload = objectMapper.readTree(Base64.getDecoder().decode(parts[1].toBase64Padded()))

        if (payload["iss"]?.asText() != "tinto") throw invalidIssuer()
        val exp = payload["exp"]?.asLong() ?: throw missingClaims()
        if (Instant.ofEpochSecond(exp).isBefore(Instant.now())) throw expiredToken()

        return payload
    }

    private fun String.toBase64Padded(): String {
        var s = replace("-", "+").replace("_", "/")
        while (s.length % 4 != 0) s += "="
        return s
    }
}
