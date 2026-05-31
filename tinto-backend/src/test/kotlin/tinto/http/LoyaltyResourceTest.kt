package tinto.http

import io.quarkus.test.common.QuarkusTestResource
import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.security.TestSecurity
import io.restassured.RestAssured.given
import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import io.vertx.mutiny.sqlclient.Tuple
import jakarta.inject.Inject
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.`is`
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tinto.PostgresTestResource
import tinto.db.LoyaltyCardRepository
import tinto.db.LoyaltyProgramRepository
import tinto.db.VendorRepository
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

    private val customerId = UUID.fromString("00000000-0000-0000-0000-000000000001")
    private val ownerId    = UUID.fromString("00000000-0000-0000-0000-000000000002")
    private val otherCustomerId = UUID.fromString("00000000-0000-0000-0000-000000000003")

    private lateinit var program: LoyaltyProgram
    private lateinit var activeCard: LoyaltyCard
    private lateinit var redeemableCard: LoyaltyCard
    private lateinit var redeemedCard: LoyaltyCard

    @BeforeEach
    fun setUp(): Unit = runBlocking {
        pool.query("TRUNCATE TABLE users CASCADE").execute().awaitSuspending()

        for ((id, email, extra) in listOf(
            Triple(customerId,      "customer@test.com", "CUSTOMER"),
            Triple(ownerId,         "owner@test.com",    "BUSINESS"),
            Triple(otherCustomerId, "other@test.com",    "CUSTOMER"),
        )) {
            pool.preparedQuery("INSERT INTO users (id, email, name, provider, provider_id) VALUES (\$1, \$2, 'Test', 'dev', \$2)")
                .execute(Tuple.of(id, email)).awaitSuspending()
            pool.preparedQuery("INSERT INTO user_roles (user_id, role) VALUES (\$1, \$2)")
                .execute(Tuple.of(id, extra)).awaitSuspending()
        }

        val vendor = vendorRepository.save(ownerId, "The Daily Grind", country = "USA", address = "123 Main St")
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
}
