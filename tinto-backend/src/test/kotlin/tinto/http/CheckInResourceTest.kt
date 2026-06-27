package tinto.http

import io.quarkus.test.common.QuarkusTestResource
import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.security.TestSecurity
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import io.smallrye.jwt.build.Jwt
import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.Tuple
import jakarta.inject.Inject
import kotlinx.coroutines.runBlocking
import org.hamcrest.CoreMatchers.equalTo
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tinto.PostgresTestResource
import tinto.repository.LoyaltyCardRepository
import tinto.repository.LoyaltyProgramRepository
import tinto.repository.VendorRepository
import tinto.repository.VendorStaticQrRepository
import tinto.model.LoyaltyProgram
import tinto.model.Vendor
import java.time.Duration
import java.util.UUID

@QuarkusTest
@QuarkusTestResource(PostgresTestResource::class)
class CheckInResourceTest {

    @Inject lateinit var pool: Pool
    @Inject lateinit var vendorRepository: VendorRepository
    @Inject lateinit var loyaltyProgramRepository: LoyaltyProgramRepository
    @Inject lateinit var loyaltyCardRepository: LoyaltyCardRepository
    @Inject lateinit var vendorStaticQrRepository: VendorStaticQrRepository

    private val ownerId    = UUID.fromString("00000000-0000-0000-0000-000000000011")
    private val customerId = UUID.fromString("00000000-0000-0000-0000-000000000012")

    private lateinit var vendor: Vendor
    private lateinit var program: LoyaltyProgram

    @BeforeEach
    fun setUp(): Unit = runBlocking {
        pool.query("TRUNCATE TABLE users CASCADE").execute().awaitSuspending()
        for ((id, email, role) in listOf(
            Triple(ownerId,    "owner@ci.com",    "BUSINESS"),
            Triple(customerId, "customer@ci.com", null),
        )) {
            pool.preparedQuery("INSERT INTO users (id, email, provider, provider_id) VALUES (\$1, \$2, 'dev', \$2)")
                .execute(Tuple.of(id, email)).awaitSuspending()
            if (role != null) {
                pool.preparedQuery("INSERT INTO user_roles (user_id, role) VALUES (\$1, \$2)")
                    .execute(Tuple.of(id, role)).awaitSuspending()
            }
        }
        vendor = vendorRepository.save("Test Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St")
        vendorRepository.addOwner(vendor.id, ownerId)
        program = loyaltyProgramRepository.create(vendor.id, 5)
    }

    private fun qrToken(): String = Jwt.issuer("tinto")
        .subject(vendor.id.toString())
        .claim("cafeId", vendor.id.toString())
        .claim("cafeName", vendor.name)
        .claim("jti", UUID.randomUUID().toString())
        .expiresIn(Duration.ofMinutes(10))
        .sign()

    private fun staticQrToken(jti: String): String = Jwt.issuer("tinto")
        .claim("type", "static")
        .claim("cafeId", vendor.id.toString())
        .claim("cafeName", vendor.name)
        .claim("jti", jti)
        .sign()

    private suspend fun enableStaticQr(jti: String) {
        vendorStaticQrRepository.upsert(vendor.id, jti)
        vendorRepository.setStaticQrEnabled(vendor.id, true)
    }

    // --- POST /check-in ---

    @Test
    fun `POST check-in returns 401 without authentication`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"qrToken":"fake"}""")
            .`when`().post("/check-in")
            .then()
            .statusCode(401)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000012")
    fun `POST check-in stamps a new loyalty card`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"qrToken":"${qrToken()}"}""")
            .`when`().post("/check-in")
            .then()
            .statusCode(200)
            .body("cafeId", equalTo(vendor.id.toString()))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000012")
    fun `POST check-in returns 409 when QR code is reused`() {
        val token = qrToken()
        given()
            .contentType(ContentType.JSON)
            .body("""{"qrToken":"$token"}""")
            .`when`().post("/check-in")
            .then()
            .statusCode(200)

        given()
            .contentType(ContentType.JSON)
            .body("""{"qrToken":"$token"}""")
            .`when`().post("/check-in")
            .then()
            .statusCode(409)
            .body("message", equalTo("QR code has already been used"))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000012")
    fun `POST check-in returns 400 when program is deactivated and customer has no card`() {
        runBlocking { loyaltyProgramRepository.setActive(program.id, false) }

        given()
            .contentType(ContentType.JSON)
            .body("""{"qrToken":"${qrToken()}"}""")
            .`when`().post("/check-in")
            .then()
            .statusCode(400)
            .body("message", equalTo("Loyalty program has been deactivated"))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000012")
    fun `POST check-in succeeds when program is deactivated but customer has existing active card`() {
        runBlocking {
            loyaltyCardRepository.create(customerId, vendor.id, program)
            loyaltyProgramRepository.setActive(program.id, false)
        }

        given()
            .contentType(ContentType.JSON)
            .body("""{"qrToken":"${qrToken()}"}""")
            .`when`().post("/check-in")
            .then()
            .statusCode(200)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000012")
    fun `POST check-in returns 400 when QR token is malformed`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"qrToken":"not-a-jwt"}""")
            .`when`().post("/check-in")
            .then()
            .statusCode(400)
            .body("message", equalTo("QR code is not valid"))
    }

    // --- Static QR check-in ---

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000012")
    fun `POST check-in stamps card with valid static QR token`() {
        val jti = UUID.randomUUID().toString()
        runBlocking { enableStaticQr(jti) }

        given()
            .contentType(ContentType.JSON)
            .body("""{"qrToken":"${staticQrToken(jti)}"}""")
            .`when`().post("/check-in")
            .then()
            .statusCode(200)
            .body("cafeId", equalTo(vendor.id.toString()))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000012")
    fun `POST check-in allows multiple customers with the same static QR token`() {
        val jti = UUID.randomUUID().toString()
        runBlocking { enableStaticQr(jti) }
        val token = staticQrToken(jti)

        given()
            .contentType(ContentType.JSON)
            .body("""{"qrToken":"$token"}""")
            .`when`().post("/check-in")
            .then()
            .statusCode(200)

        // Same token used again by same customer also succeeds when no cooldown
        given()
            .contentType(ContentType.JSON)
            .body("""{"qrToken":"$token"}""")
            .`when`().post("/check-in")
            .then()
            .statusCode(200)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000012")
    fun `POST check-in returns 410 when static token is stale`() {
        val staleJti = UUID.randomUUID().toString()
        // Never registered in vendor_static_qr

        given()
            .contentType(ContentType.JSON)
            .body("""{"qrToken":"${staticQrToken(staleJti)}"}""")
            .`when`().post("/check-in")
            .then()
            .statusCode(410)
            .body("message", equalTo("This QR code is no longer valid. Please ask the barista for the current code."))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000012")
    fun `POST check-in returns 410 after static token is regenerated`() {
        val oldJti = UUID.randomUUID().toString()
        val newJti = UUID.randomUUID().toString()
        runBlocking {
            enableStaticQr(oldJti)
            vendorStaticQrRepository.upsert(vendor.id, newJti) // regenerate
        }

        given()
            .contentType(ContentType.JSON)
            .body("""{"qrToken":"${staticQrToken(oldJti)}"}""")
            .`when`().post("/check-in")
            .then()
            .statusCode(410)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000012")
    fun `POST check-in returns 429 when within cooldown window`() {
        val jti = UUID.randomUUID().toString()
        runBlocking {
            enableStaticQr(jti)
            loyaltyProgramRepository.setCooldown(program.id, 24)
        }
        val token = staticQrToken(jti)

        given()
            .contentType(ContentType.JSON)
            .body("""{"qrToken":"$token"}""")
            .`when`().post("/check-in")
            .then()
            .statusCode(200)

        given()
            .contentType(ContentType.JSON)
            .body("""{"qrToken":"$token"}""")
            .`when`().post("/check-in")
            .then()
            .statusCode(429)
            .body("message", equalTo("You've already checked in recently. Please wait before trying again."))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000012")
    fun `POST check-in returns 400 for static token when program is deactivated and customer has no card`() {
        val jti = UUID.randomUUID().toString()
        runBlocking {
            enableStaticQr(jti)
            loyaltyProgramRepository.setActive(program.id, false)
        }

        given()
            .contentType(ContentType.JSON)
            .body("""{"qrToken":"${staticQrToken(jti)}"}""")
            .`when`().post("/check-in")
            .then()
            .statusCode(400)
            .body("message", equalTo("Loyalty program has been deactivated"))
    }
}
