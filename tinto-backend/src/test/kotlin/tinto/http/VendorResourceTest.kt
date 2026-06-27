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
import tinto.repository.LoyaltyProgramRepository
import tinto.repository.VendorRepository
import tinto.repository.VendorStaticQrRepository
import java.util.UUID

@QuarkusTest
@QuarkusTestResource(PostgresTestResource::class)
class VendorResourceTest {

    @Inject
    lateinit var client: Pool

    @Inject
    lateinit var vendorRepository: VendorRepository

    @Inject
    lateinit var loyaltyProgramRepository: LoyaltyProgramRepository

    @Inject
    lateinit var vendorStaticQrRepository: VendorStaticQrRepository

    private val ownerId = UUID.fromString("00000000-0000-0000-0000-000000000099")

    @BeforeEach
    fun setUp(): Unit = runBlocking {
        client.query("TRUNCATE TABLE vendors, users CASCADE").execute().awaitSuspending()
        client.preparedQuery("INSERT INTO users (id, email, provider, provider_id) VALUES ($1, 'owner@test.com', 'dev', 'test-owner')")
            .execute(io.vertx.mutiny.sqlclient.Tuple.of(ownerId)).awaitSuspending()
        client.preparedQuery("INSERT INTO user_roles (user_id, role) VALUES ($1, 'BUSINESS')")
            .execute(io.vertx.mutiny.sqlclient.Tuple.of(ownerId)).awaitSuspending()

        val dg = vendorRepository.save("The Daily Grind", latitude = 0.0, longitude = 0.0, country = "USA", address = "123 Main St, Santa Barbara, CA")
        vendorRepository.addOwner(dg.id, ownerId)
        val cb = vendorRepository.save("Cafe Blossom", latitude = 0.0, longitude = 0.0, country = "Netherlands", address = "Den Haag")
        vendorRepository.addOwner(cb.id, ownerId)
        val bs = vendorRepository.save("Bean Scene", latitude = 0.0, longitude = 0.0, country = "USA", address = "456 Oak Ave, Los Angeles, CA")
        vendorRepository.addOwner(bs.id, ownerId)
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
    fun `GET vendors returns hasActiveLoyaltyProgram false when no program exists`() {
        given()
            .`when`().get("/vendors")
            .then()
            .statusCode(200)
            .body("[0].hasActiveLoyaltyProgram", `is`(false))
    }

    @Test
    fun `GET vendors returns hasActiveLoyaltyProgram true when active program exists`() {
        val vendorId = runBlocking { vendorRepository.findAll().first().id }
        runBlocking { loyaltyProgramRepository.create(vendorId, goalCount = 5) }

        given()
            .`when`().get("/vendors")
            .then()
            .statusCode(200)
            .body("[0].hasActiveLoyaltyProgram", `is`(true))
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
    fun `POST vendors returns 401 without authentication`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"name":"New Cafe"}""")
            .`when`().post("/vendors")
            .then()
            .statusCode(401)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `POST vendors creates and returns vendor when authenticated`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"name":"New Cafe","country":"USA","address":"789 Pine St"}""")
            .`when`().post("/vendors")
            .then()
            .statusCode(200)
            .body("name", equalTo("New Cafe"))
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
            client.preparedQuery("INSERT INTO users (id, email, provider, provider_id) VALUES ($1, 'other@test.com', 'dev', 'other')")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(otherOwnerId)).awaitSuspending()
            client.preparedQuery("INSERT INTO user_roles (user_id, role) VALUES ($1, 'BUSINESS')")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(otherOwnerId)).awaitSuspending()
            val other = vendorRepository.save("Other Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St")
            vendorRepository.addOwner(other.id, otherOwnerId)
        }

        given()
            .`when`().get("/vendors/mine")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(3))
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
            client.preparedQuery("INSERT INTO users (id, email, provider, provider_id) VALUES ($1, 'other@test.com', 'dev', 'other')")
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

    // --- PATCH /vendors/{id} ---

    @Test
    fun `PATCH vendors returns 401 without authentication`() {
        val vendorId = runBlocking { vendorRepository.findAll().first().id }
        given()
            .contentType(ContentType.JSON)
            .body("""{"name":"Updated Name"}""")
            .`when`().patch("/vendors/$vendorId")
            .then()
            .statusCode(401)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `PATCH vendors updates and returns vendor when authenticated owner`() {
        val vendorId = runBlocking { vendorRepository.findAll().first().id }
        given()
            .contentType(ContentType.JSON)
            .body("""{"name":"Renamed Grind","email":"hello@grind.com","country":"Australia"}""")
            .`when`().patch("/vendors/$vendorId")
            .then()
            .statusCode(200)
            .body("id", equalTo(vendorId.toString()))
            .body("name", equalTo("Renamed Grind"))
            .body("email", equalTo("hello@grind.com"))
            .body("country", equalTo("Australia"))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `PATCH vendors clears optional fields when omitted`() {
        val vendorId = runBlocking { vendorRepository.findAll().first().id }
        given()
            .contentType(ContentType.JSON)
            .body("""{"name":"Stripped Grind"}""")
            .`when`().patch("/vendors/$vendorId")
            .then()
            .statusCode(200)
            .body("name", equalTo("Stripped Grind"))
            .body("email", equalTo(null as String?))
            .body("phoneNumber", equalTo(null as String?))
            .body("instagramUrl", equalTo(null as String?))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `PATCH vendors returns 404 for non-existent vendor`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"name":"Ghost Cafe"}""")
            .`when`().patch("/vendors/${UUID.randomUUID()}")
            .then()
            .statusCode(404)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000088")
    fun `PATCH vendors returns 403 when user does not own the vendor`() {
        val otherOwnerId = UUID.fromString("00000000-0000-0000-0000-000000000088")
        runBlocking {
            client.preparedQuery("INSERT INTO users (id, email, provider, provider_id) VALUES ($1, 'other@test.com', 'dev', 'other')")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(otherOwnerId)).awaitSuspending()
            client.preparedQuery("INSERT INTO user_roles (user_id, role) VALUES ($1, 'BUSINESS')")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(otherOwnerId)).awaitSuspending()
        }
        val vendorId = runBlocking { vendorRepository.findAll().first().id }
        given()
            .contentType(ContentType.JSON)
            .body("""{"name":"Stolen Name"}""")
            .`when`().patch("/vendors/$vendorId")
            .then()
            .statusCode(403)
    }

    // --- POST /vendors/{id}/static-qr-token ---

    @Test
    fun `POST vendors static-qr-token returns 401 without authentication`() {
        val vendorId = runBlocking { vendorRepository.findAll().first().id }
        given()
            .`when`().post("/vendors/$vendorId/static-qr-token")
            .then()
            .statusCode(401)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `POST vendors static-qr-token generates signed JWT for owned vendor`() {
        val vendorId = runBlocking { vendorRepository.findAll().first().id }
        given()
            .`when`().post("/vendors/$vendorId/static-qr-token")
            .then()
            .statusCode(200)
            .body("token", notNullValue())
            .body("token", org.hamcrest.Matchers.matchesPattern("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+"))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000088")
    fun `POST vendors static-qr-token returns 403 when user does not own the vendor`() {
        val otherOwnerId = UUID.fromString("00000000-0000-0000-0000-000000000088")
        runBlocking {
            client.preparedQuery("INSERT INTO users (id, email, provider, provider_id) VALUES ($1, 'other@test.com', 'dev', 'other')")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(otherOwnerId)).awaitSuspending()
            client.preparedQuery("INSERT INTO user_roles (user_id, role) VALUES ($1, 'BUSINESS')")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(otherOwnerId)).awaitSuspending()
        }
        val vendorId = runBlocking { vendorRepository.findAll().first().id }
        given()
            .`when`().post("/vendors/$vendorId/static-qr-token")
            .then()
            .statusCode(403)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `POST vendors static-qr-token second call reuses same JTI`() {
        val vendorId = runBlocking { vendorRepository.findAll().first().id }

        val firstToken = given()
            .`when`().post("/vendors/$vendorId/static-qr-token")
            .then()
            .statusCode(200)
            .extract().path<String>("token")

        val secondToken = given()
            .`when`().post("/vendors/$vendorId/static-qr-token")
            .then()
            .statusCode(200)
            .extract().path<String>("token")

        assert(firstToken == secondToken) { "Re-enabling static mode should return the same token" }
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `POST vendors static-qr-token regenerate always produces new JTI`() {
        val vendorId = runBlocking { vendorRepository.findAll().first().id }

        val firstToken = given()
            .`when`().post("/vendors/$vendorId/static-qr-token")
            .then()
            .statusCode(200)
            .extract().path<String>("token")

        val regeneratedToken = given()
            .`when`().post("/vendors/$vendorId/static-qr-token/regenerate")
            .then()
            .statusCode(200)
            .extract().path<String>("token")

        assert(firstToken != regeneratedToken) { "Regenerated token should differ from original" }
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `DELETE vendors static-qr-token preserves JTI so re-enable returns same token`() {
        val vendorId = runBlocking { vendorRepository.findAll().first().id }

        val originalToken = given()
            .`when`().post("/vendors/$vendorId/static-qr-token")
            .then()
            .statusCode(200)
            .extract().path<String>("token")

        given().`when`().delete("/vendors/$vendorId/static-qr-token").then().statusCode(200)

        val reenabledToken = given()
            .`when`().post("/vendors/$vendorId/static-qr-token")
            .then()
            .statusCode(200)
            .extract().path<String>("token")

        assert(originalToken == reenabledToken) { "Re-enabling after disable should return the same token" }
    }

    // --- GET /vendors/{id}/static-qr-token ---

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `GET vendors static-qr-token returns 404 when static QR is not enabled`() {
        val vendorId = runBlocking { vendorRepository.findAll().first().id }
        given()
            .`when`().get("/vendors/$vendorId/static-qr-token")
            .then()
            .statusCode(404)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `GET vendors static-qr-token returns signed JWT when static QR is enabled`() {
        val vendorId = runBlocking { vendorRepository.findAll().first().id }
        // Enable via POST first
        given().`when`().post("/vendors/$vendorId/static-qr-token").then().statusCode(200)

        given()
            .`when`().get("/vendors/$vendorId/static-qr-token")
            .then()
            .statusCode(200)
            .body("token", notNullValue())
    }

    // --- DELETE /vendors/{id}/static-qr-token ---

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `DELETE vendors static-qr-token disables static QR mode`() {
        val vendorId = runBlocking { vendorRepository.findAll().first().id }
        given().`when`().post("/vendors/$vendorId/static-qr-token").then().statusCode(200)

        given()
            .`when`().delete("/vendors/$vendorId/static-qr-token")
            .then()
            .statusCode(200)
            .body("staticQrEnabled", `is`(false))

        given()
            .`when`().get("/vendors/$vendorId/static-qr-token")
            .then()
            .statusCode(404)
    }
}
