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
import org.hamcrest.CoreMatchers.notNullValue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tinto.PostgresTestResource
import tinto.repository.UserRepository
import tinto.repository.VendorRepository
import java.util.UUID

private const val CUSTOMER_ID = "00000000-0000-0000-0000-000000000001"
private const val OWNER_ID = "00000000-0000-0000-0000-000000000002"

@QuarkusTest
@QuarkusTestResource(PostgresTestResource::class)
class VendorReviewResourceTest {

    @Inject
    lateinit var client: Pool

    @Inject
    lateinit var vendorRepository: VendorRepository

    @Inject
    lateinit var userRepository: UserRepository

    private lateinit var vendorId: UUID

    @BeforeEach
    fun setUp(): Unit = runBlocking {
        client.query("TRUNCATE TABLE users CASCADE").execute().awaitSuspending()

        client.preparedQuery("INSERT INTO users (id, email, provider, provider_id) VALUES ($1, 'customer@test.com', 'dev', 'dev-customer')")
            .execute(Tuple.of(UUID.fromString(CUSTOMER_ID))).awaitSuspending()
        client.preparedQuery("INSERT INTO user_roles (user_id, role) VALUES ($1, 'CUSTOMER')")
            .execute(Tuple.of(UUID.fromString(CUSTOMER_ID))).awaitSuspending()

        client.preparedQuery("INSERT INTO users (id, email, provider, provider_id) VALUES ($1, 'owner@test.com', 'dev', 'dev-owner')")
            .execute(Tuple.of(UUID.fromString(OWNER_ID))).awaitSuspending()
        client.preparedQuery("INSERT INTO user_roles (user_id, role) VALUES ($1, 'BUSINESS')")
            .execute(Tuple.of(UUID.fromString(OWNER_ID))).awaitSuspending()

        vendorId = vendorRepository.save(
            UUID.fromString(OWNER_ID), "Test Cafe",
            latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St"
        ).id
    }

    // --- GET /vendors/{vendorId}/reviews ---

    @Test
    fun `GET reviews returns empty list when no reviews`() {
        given()
            .`when`().get("/vendors/$vendorId/reviews")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(0))
    }

    @Test
    fun `GET reviews returns 404 for unknown vendor`() {
        given()
            .`when`().get("/vendors/${UUID.randomUUID()}/reviews")
            .then()
            .statusCode(404)
    }

    // --- GET /vendors/{vendorId}/reviews/summary ---

    @Test
    fun `GET reviews summary returns zero counts when no reviews`() {
        given()
            .`when`().get("/vendors/$vendorId/reviews/summary")
            .then()
            .statusCode(200)
            .body("totalCount", `is`(0))
    }

    // --- POST /vendors/{vendorId}/reviews ---

    @Test
    @TestSecurity(user = CUSTOMER_ID)
    fun `POST review happy path returns 201 with reviewerName snapshot`() {
        runBlocking { userRepository.updateName(UUID.fromString(CUSTOMER_ID), "Alice") }

        given()
            .contentType(ContentType.JSON)
            .body("""{"rating":5,"comment":"Great!"}""")
            .`when`().post("/vendors/$vendorId/reviews")
            .then()
            .statusCode(201)
            .body("id", notNullValue())
            .body("reviewerName", equalTo("Alice"))
            .body("rating", `is`(5))
    }

    @Test
    @TestSecurity(user = CUSTOMER_ID)
    fun `POST review returns 400 when user has no display name`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"rating":4,"comment":"Nice"}""")
            .`when`().post("/vendors/$vendorId/reviews")
            .then()
            .statusCode(400)
    }

    @Test
    @TestSecurity(user = CUSTOMER_ID)
    fun `POST review returns 400 when rating is out of range`() {
        runBlocking { userRepository.updateName(UUID.fromString(CUSTOMER_ID), "Alice") }

        given()
            .contentType(ContentType.JSON)
            .body("""{"rating":6,"comment":"Too high"}""")
            .`when`().post("/vendors/$vendorId/reviews")
            .then()
            .statusCode(400)
    }

    @Test
    fun `POST review returns 401 when unauthenticated`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"rating":5,"comment":"Great!"}""")
            .`when`().post("/vendors/$vendorId/reviews")
            .then()
            .statusCode(401)
    }

    @Test
    @TestSecurity(user = CUSTOMER_ID)
    fun `POST review returns 404 for unknown vendor`() {
        runBlocking { userRepository.updateName(UUID.fromString(CUSTOMER_ID), "Alice") }

        given()
            .contentType(ContentType.JSON)
            .body("""{"rating":5,"comment":"Great!"}""")
            .`when`().post("/vendors/${UUID.randomUUID()}/reviews")
            .then()
            .statusCode(404)
    }

    @Test
    @TestSecurity(user = CUSTOMER_ID)
    fun `POST review snapshots name at write time`() {
        runBlocking { userRepository.updateName(UUID.fromString(CUSTOMER_ID), "Alice") }

        val reviewId = given()
            .contentType(ContentType.JSON)
            .body("""{"rating":5,"comment":"Great!"}""")
            .`when`().post("/vendors/$vendorId/reviews")
            .then()
            .statusCode(201)
            .extract().path<String>("id")

        // Change name after review is written
        runBlocking { userRepository.updateName(UUID.fromString(CUSTOMER_ID), "Bob") }

        // Review still shows original name
        given()
            .`when`().get("/vendors/$vendorId/reviews")
            .then()
            .statusCode(200)
            .body("[0].id", equalTo(reviewId))
            .body("[0].reviewerName", equalTo("Alice"))
    }
}
