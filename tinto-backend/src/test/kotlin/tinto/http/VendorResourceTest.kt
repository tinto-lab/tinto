package tinto.http

import io.quarkus.test.common.QuarkusTestResource
import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.security.TestSecurity
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import jakarta.inject.Inject
import kotlinx.coroutines.runBlocking
import org.hamcrest.CoreMatchers.`is`
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.notNullValue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tinto.PostgresTestResource
import tinto.db.VendorRepository
import java.util.UUID

@QuarkusTest
@QuarkusTestResource(PostgresTestResource::class)
class VendorResourceTest {

    @Inject
    lateinit var client: Pool

    @Inject
    lateinit var vendorRepository: VendorRepository

    private val ownerId = UUID.fromString("00000000-0000-0000-0000-000000000099")

    @BeforeEach
    fun setUp(): Unit = runBlocking {
        client.query("TRUNCATE TABLE vendors, users CASCADE").execute().awaitSuspending()
        client.preparedQuery("INSERT INTO users (id, email, name, provider, provider_id) VALUES ($1, 'owner@test.com', 'Test Owner', 'dev', 'test-owner')")
            .execute(io.vertx.mutiny.sqlclient.Tuple.of(ownerId)).awaitSuspending()
        client.preparedQuery("INSERT INTO user_roles (user_id, role) VALUES ($1, 'CUSTOMER'), ($1, 'BUSINESS')")
            .execute(io.vertx.mutiny.sqlclient.Tuple.of(ownerId)).awaitSuspending()

        vendorRepository.save(ownerId, "The Daily Grind", country = "USA", address = "123 Main St, Santa Barbara, CA")
        vendorRepository.save(ownerId, "Cafe Blossom", country = "Netherlands", address = "Den Haag")
        vendorRepository.save(ownerId, "Bean Scene", country = "USA", address = "456 Oak Ave, Los Angeles, CA")
    }

    @Test
    fun `GET vendors cafes is public and returns all cafes`() {
        given()
            .`when`().get("/vendors/cafes")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(3))
    }

    @Test
    fun `GET vendors is public and returns all vendors`() {
        given()
            .`when`().get("/vendors")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(3))
    }

    @Test
    fun `GET vendors with name filter returns matching vendor`() {
        given()
            .`when`().get("/vendors?name=bean")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(1))
            .body("[0].name", equalTo("Bean Scene"))
    }

    @Test
    fun `GET vendors with name filter is case insensitive`() {
        given()
            .`when`().get("/vendors?name=DAILY")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(1))
            .body("[0].name", equalTo("The Daily Grind"))
    }

    @Test
    fun `GET vendors with no match returns empty list`() {
        given()
            .`when`().get("/vendors?name=nonexistent")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(0))
    }

    @Test
    fun `POST vendors cafes returns 401 without authentication`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"name":"New Cafe"}""")
            .`when`().post("/vendors/cafes")
            .then()
            .statusCode(401)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `POST vendors cafes creates and returns vendor when authenticated`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"name":"New Cafe","country":"USA","address":"789 Pine St"}""")
            .`when`().post("/vendors/cafes")
            .then()
            .statusCode(200)
            .body("name", equalTo("New Cafe"))
            .body("ownerId", equalTo("00000000-0000-0000-0000-000000000099"))
    }

    // --- GET /vendors/mine ---

    @Test
    fun `GET vendors mine returns 401 without authentication`() {
        given()
            .`when`().get("/vendors/mine")
            .then()
            .statusCode(401)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `GET vendors mine returns only vendors owned by the authenticated user`() {
        val otherOwnerId = UUID.fromString("00000000-0000-0000-0000-000000000088")
        runBlocking {
            client.preparedQuery("INSERT INTO users (id, email, name, provider, provider_id) VALUES ($1, 'other@test.com', 'Other', 'dev', 'other')")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(otherOwnerId)).awaitSuspending()
            client.preparedQuery("INSERT INTO user_roles (user_id, role) VALUES ($1, 'BUSINESS')")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(otherOwnerId)).awaitSuspending()
            vendorRepository.save(otherOwnerId, "Other Cafe")
        }

        given()
            .`when`().get("/vendors/mine")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(3))
            .body("[0].ownerId", equalTo("00000000-0000-0000-0000-000000000099"))
    }

    // --- GET /vendors/{id}/qr-token ---

    @Test
    fun `GET vendors qr-token returns 401 without authentication`() {
        val vendorId = runBlocking { vendorRepository.findAll().first().id }
        given()
            .`when`().get("/vendors/$vendorId/qr-token")
            .then()
            .statusCode(401)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `GET vendors qr-token returns signed JWT for owned vendor`() {
        val vendorId = runBlocking { vendorRepository.findAll().first().id }
        given()
            .`when`().get("/vendors/$vendorId/qr-token")
            .then()
            .statusCode(200)
            .body("token", notNullValue())
            .body("token", org.hamcrest.Matchers.matchesPattern("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+"))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `GET vendors qr-token returns 404 for non-existent vendor`() {
        given()
            .`when`().get("/vendors/${UUID.randomUUID()}/qr-token")
            .then()
            .statusCode(404)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000088")
    fun `GET vendors qr-token returns 403 when user does not own the vendor`() {
        val otherOwnerId = UUID.fromString("00000000-0000-0000-0000-000000000088")
        runBlocking {
            client.preparedQuery("INSERT INTO users (id, email, name, provider, provider_id) VALUES ($1, 'other@test.com', 'Other', 'dev', 'other')")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(otherOwnerId)).awaitSuspending()
            client.preparedQuery("INSERT INTO user_roles (user_id, role) VALUES ($1, 'BUSINESS')")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(otherOwnerId)).awaitSuspending()
        }
        val vendorId = runBlocking { vendorRepository.findAll().first().id }
        given()
            .`when`().get("/vendors/$vendorId/qr-token")
            .then()
            .statusCode(403)
    }
}
