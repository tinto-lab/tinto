package tinto.http

import io.quarkus.test.common.QuarkusTestResource
import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.security.TestSecurity
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.Tuple
import jakarta.inject.Inject
import kotlinx.coroutines.runBlocking
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.`is`
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tinto.PostgresTestResource
import tinto.repository.LoyaltyCardRepository
import tinto.repository.LoyaltyProgramRepository
import tinto.repository.VendorRepository
import tinto.model.LoyaltyCard
import tinto.model.LoyaltyProgram
import java.util.UUID

@QuarkusTest
@QuarkusTestResource(PostgresTestResource::class)
class LoyaltyResourceTest {

    @Inject lateinit var pool: Pool
    @Inject lateinit var vendorRepository: VendorRepository
    @Inject lateinit var loyaltyProgramRepository: LoyaltyProgramRepository
    @Inject lateinit var loyaltyCardRepository: LoyaltyCardRepository

    private val customerId      = UUID.fromString("00000000-0000-0000-0000-000000000001")
    private val ownerId         = UUID.fromString("00000000-0000-0000-0000-000000000002")
    private val otherCustomerId = UUID.fromString("00000000-0000-0000-0000-000000000003")

    private lateinit var program: LoyaltyProgram
    private lateinit var activeCard: LoyaltyCard
    private lateinit var redeemableCard: LoyaltyCard
    private lateinit var redeemedCard: LoyaltyCard

    @BeforeEach
    fun setUp(): Unit = runBlocking {
        pool.query("TRUNCATE TABLE users CASCADE").execute().awaitSuspending()

        for ((id, email, role) in listOf(
            Triple(customerId,      "customer@test.com", null),
            Triple(ownerId,         "owner@test.com",    "BUSINESS"),
            Triple(otherCustomerId, "other@test.com",    null),
        )) {
            pool.preparedQuery("INSERT INTO users (id, email, provider, provider_id) VALUES (\$1, \$2, 'dev', \$2)")
                .execute(Tuple.of(id, email)).awaitSuspending()
            if (role != null) {
                pool.preparedQuery("INSERT INTO user_roles (user_id, role) VALUES (\$1, \$2)")
                    .execute(Tuple.of(id, role)).awaitSuspending()
            }
        }

        val vendor = vendorRepository.save("The Daily Grind", latitude = 0.0, longitude = 0.0, country = "USA", address = "123 Main St")
        vendorRepository.addOwner(vendor.id, ownerId)
        program = loyaltyProgramRepository.create(vendor.id, 5)

        activeCard     = loyaltyCardRepository.create(customerId, vendor.id, program)
        redeemableCard = loyaltyCardRepository.create(customerId, vendor.id, program)
            .let { loyaltyCardRepository.updateStatus(it.id, "redeemable") }
        redeemedCard   = loyaltyCardRepository.create(customerId, vendor.id, program)
            .let { loyaltyCardRepository.updateStatus(it.id, "redeemed") }
    }

    // --- GET /loyalty/cards/mine ---

    @Test
    fun `GET loyalty cards mine returns 401 without authentication`() {
        given()
            .`when`().get("/loyalty/cards/mine?vendorId=${activeCard.vendorId}")
            .then()
            .statusCode(401)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000001")
    fun `GET loyalty cards mine with no status filter returns all statuses`() {
        given()
            .`when`().get("/loyalty/cards/mine?vendorId=${activeCard.vendorId}")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(3))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000001")
    fun `GET loyalty cards mine with status filter returns only matching cards`() {
        given()
            .`when`().get("/loyalty/cards/mine?vendorId=${activeCard.vendorId}&status=active&status=redeemable")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(2))
            .body("status.flatten()", org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem("redeemed")))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000001")
    fun `GET loyalty cards mine with single status returns only that status`() {
        given()
            .`when`().get("/loyalty/cards/mine?vendorId=${activeCard.vendorId}&status=redeemed")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(1))
            .body("[0].status", equalTo("redeemed"))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000001")
    fun `GET loyalty cards mine with invalid status returns 400`() {
        given()
            .`when`().get("/loyalty/cards/mine?vendorId=${activeCard.vendorId}&status=invalid")
            .then()
            .statusCode(400)
    }

    // --- POST /loyalty/cards/{cardId}/redeem ---

    @Test
    fun `POST redeem returns 401 without authentication`() {
        given()
            .`when`().post("/loyalty/cards/${redeemableCard.id}/redeem")
            .then()
            .statusCode(401)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000001")
    fun `POST redeem marks a redeemable card as redeemed`() {
        given()
            .`when`().post("/loyalty/cards/${redeemableCard.id}/redeem")
            .then()
            .statusCode(200)
            .body("status", equalTo("redeemed"))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000001")
    fun `POST redeem returns 400 when card is not redeemable`() {
        given()
            .`when`().post("/loyalty/cards/${activeCard.id}/redeem")
            .then()
            .statusCode(400)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000003")
    fun `POST redeem returns 403 when card belongs to a different customer`() {
        given()
            .`when`().post("/loyalty/cards/${redeemableCard.id}/redeem")
            .then()
            .statusCode(403)
    }

    // --- PATCH /loyalty/programs/{programId} ---

    @Test
    fun `PATCH programs returns 401 without authentication`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"active":false}""")
            .`when`().patch("/loyalty/programs/${program.id}")
            .then()
            .statusCode(401)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000002")
    fun `PATCH programs owner can archive active program`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"active":false}""")
            .`when`().patch("/loyalty/programs/${program.id}")
            .then()
            .statusCode(200)
            .body("active", `is`(false))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000002")
    fun `PATCH programs owner can restore archived program`() {
        runBlocking { loyaltyProgramRepository.setActive(program.id, false) }
        given()
            .contentType(ContentType.JSON)
            .body("""{"active":true}""")
            .`when`().patch("/loyalty/programs/${program.id}")
            .then()
            .statusCode(200)
            .body("active", `is`(true))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000001")
    fun `PATCH programs returns 403 when user does not own the vendor`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"active":false}""")
            .`when`().patch("/loyalty/programs/${program.id}")
            .then()
            .statusCode(403)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000002")
    fun `PATCH programs returns 404 for non-existent program`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"active":false}""")
            .`when`().patch("/loyalty/programs/${UUID.randomUUID()}")
            .then()
            .statusCode(404)
    }

    // --- GET /loyalty/programs/{vendorId}/all ---

    @Test
    fun `GET programs all returns 401 without authentication`() {
        given()
            .`when`().get("/loyalty/programs/${program.vendorId}/all")
            .then()
            .statusCode(401)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000002")
    fun `GET programs all returns all programs newest first`() {
        val newerProgram = runBlocking { loyaltyProgramRepository.create(program.vendorId, 10) }
        given()
            .`when`().get("/loyalty/programs/${program.vendorId}/all")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(2))
            .body("[0].goalCount", equalTo(newerProgram.goalCount))
            .body("[1].goalCount", equalTo(program.goalCount))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000001")
    fun `GET programs all returns 403 when user does not own the vendor`() {
        given()
            .`when`().get("/loyalty/programs/${program.vendorId}/all")
            .then()
            .statusCode(403)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000002")
    fun `GET programs all returns empty list when vendor has no programs`() {
        val emptyVendor = runBlocking {
            val v = vendorRepository.save("Empty Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St")
            vendorRepository.addOwner(v.id, ownerId)
            v
        }
        given()
            .`when`().get("/loyalty/programs/${emptyVendor.id}/all")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(0))
    }

    // --- GET /loyalty/programs/{vendorId}/stats ---

    @Test
    fun `GET program stats returns 401 without authentication`() {
        given()
            .`when`().get("/loyalty/programs/${program.id}/stats")
            .then()
            .statusCode(401)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000002")
    fun `GET program stats returns correct counts`() {
        given()
            .`when`().get("/loyalty/programs/${program.id}/stats")
            .then()
            .statusCode(200)
            .body("activeCount",     `is`(1))
            .body("redeemableCount", `is`(1))
            .body("redeemedCount",   `is`(1))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000002")
    fun `GET program stats returns zeros for a program with no cards`() {
        val emptyProgram = runBlocking { loyaltyProgramRepository.create(program.vendorId, 3) }
        given()
            .`when`().get("/loyalty/programs/${emptyProgram.id}/stats")
            .then()
            .statusCode(200)
            .body("activeCount",     `is`(0))
            .body("redeemableCount", `is`(0))
            .body("redeemedCount",   `is`(0))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000001")
    fun `GET program stats returns 403 when user does not own the vendor`() {
        given()
            .`when`().get("/loyalty/programs/${program.id}/stats")
            .then()
            .statusCode(403)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000002")
    fun `GET program stats returns 404 for non-existent program`() {
        given()
            .`when`().get("/loyalty/programs/${UUID.randomUUID()}/stats")
            .then()
            .statusCode(404)
    }
}
