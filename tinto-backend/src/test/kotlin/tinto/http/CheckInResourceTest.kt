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
}
