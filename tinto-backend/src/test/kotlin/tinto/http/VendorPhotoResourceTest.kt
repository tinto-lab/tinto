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
import org.hamcrest.CoreMatchers.notNullValue
import org.hamcrest.Matchers.`is`
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tinto.FakeGcsTestResource
import tinto.PostgresTestResource
import tinto.repository.VendorRepository
import java.util.UUID

@QuarkusTest
@QuarkusTestResource(PostgresTestResource::class)
@QuarkusTestResource(FakeGcsTestResource::class)
class VendorPhotoResourceTest {

    @Inject
    lateinit var client: Pool

    @Inject
    lateinit var vendorRepository: VendorRepository

    private val ownerId = UUID.fromString("00000000-0000-0000-0000-000000000099")
    private val otherUserId = UUID.fromString("00000000-0000-0000-0000-000000000088")

    @BeforeEach
    fun setUp(): Unit = runBlocking {
        client.query("TRUNCATE TABLE users CASCADE").execute().awaitSuspending()
        client.preparedQuery("INSERT INTO users (id, email, name, provider, provider_id) VALUES ($1, 'owner@test.com', 'Test Owner', 'dev', 'test-owner')")
            .execute(Tuple.of(ownerId)).awaitSuspending()
        client.preparedQuery("INSERT INTO user_roles (user_id, role) VALUES ($1, 'BUSINESS')")
            .execute(Tuple.of(ownerId)).awaitSuspending()
    }

    // ── GET ─────────────────────────────────────────────────────────────────────

    @Test
    fun `GET photos returns 404 for unknown vendor`() {
        given()
            .`when`().get("/vendors/${UUID.randomUUID()}/photos")
            .then()
            .statusCode(404)
    }

    @Test
    fun `GET photos is public and returns empty list for new vendor`() {
        val vendor = runBlocking { vendorRepository.save(ownerId, "Test Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St") }
        given()
            .`when`().get("/vendors/${vendor.id}/photos")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(0))
    }

    // ── POST ────────────────────────────────────────────────────────────────────

    @Test
    fun `POST photos returns 401 without authentication`() {
        val vendor = runBlocking { vendorRepository.save(ownerId, "Test Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St") }
        given()
            .contentType(ContentType.MULTIPART)
            .multiPart("photo", "test.jpg", byteArrayOf(1, 2, 3), "image/jpeg")
            .`when`().post("/vendors/${vendor.id}/photos")
            .then()
            .statusCode(401)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000088")
    fun `POST photos returns 403 when user does not own the vendor`() {
        val vendor = runBlocking { vendorRepository.save(ownerId, "Test Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St") }
        runBlocking {
            client.preparedQuery("INSERT INTO users (id, email, name, provider, provider_id) VALUES ($1, 'other@test.com', 'Other', 'dev', 'other')")
                .execute(Tuple.of(otherUserId)).awaitSuspending()
        }
        given()
            .contentType(ContentType.MULTIPART)
            .multiPart("photo", "test.jpg", byteArrayOf(1, 2, 3), "image/jpeg")
            .`when`().post("/vendors/${vendor.id}/photos")
            .then()
            .statusCode(403)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `POST photos uploads photo and returns 201 with metadata`() {
        val vendor = runBlocking { vendorRepository.save(ownerId, "Test Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St") }
        given()
            .contentType(ContentType.MULTIPART)
            .multiPart("photo", "test.jpg", byteArrayOf(1, 2, 3, 4, 5), "image/jpeg")
            .`when`().post("/vendors/${vendor.id}/photos")
            .then()
            .statusCode(201)
            .body("id", notNullValue())
            .body("vendorId", equalTo(vendor.id.toString()))
            .body("contentType", equalTo("image/jpeg"))
            .body("fileSize", equalTo(5))
            .body("url", org.hamcrest.CoreMatchers.containsString("/content"))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `GET photos after upload returns list with one entry`() {
        val vendor = runBlocking { vendorRepository.save(ownerId, "Test Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St") }
        given()
            .contentType(ContentType.MULTIPART)
            .multiPart("photo", "test.jpg", byteArrayOf(1, 2, 3), "image/jpeg")
            .`when`().post("/vendors/${vendor.id}/photos")
            .then()
            .statusCode(201)

        given()
            .`when`().get("/vendors/${vendor.id}/photos")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(1))
    }
    // ── GET content ─────────────────────────────────────────────────────────────

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `GET photo content returns image bytes`() {
        val vendor = runBlocking { vendorRepository.save(ownerId, "Test Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St") }
        val photoId = given()
            .contentType(ContentType.MULTIPART)
            .multiPart("photo", "test.jpg", byteArrayOf(1, 2, 3, 4, 5), "image/jpeg")
            .`when`().post("/vendors/${vendor.id}/photos")
            .then()
            .statusCode(201)
            .extract().path<String>("id")

        given()
            .`when`().get("/vendors/${vendor.id}/photos/$photoId/content")
            .then()
            .statusCode(200)
            .contentType("image/jpeg")
    }

    @Test
    fun `GET photo content returns 404 for unknown photo`() {
        val vendor = runBlocking { vendorRepository.save(ownerId, "Test Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St") }
        given()
            .`when`().get("/vendors/${vendor.id}/photos/${UUID.randomUUID()}/content")
            .then()
            .statusCode(404)
    }

    // ── PATCH ────────────────────────────────────────────────────────────────────

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `PATCH photo replaces file and returns updated metadata`() {
        val vendor = runBlocking { vendorRepository.save(ownerId, "Test Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St") }

        val photoId = given()
            .contentType(ContentType.MULTIPART)
            .multiPart("photo", "test.jpg", byteArrayOf(1, 2, 3), "image/jpeg")
            .`when`().post("/vendors/${vendor.id}/photos")
            .then()
            .statusCode(201)
            .extract().path<String>("id")

        given()
            .contentType(ContentType.MULTIPART)
            .multiPart("photo", "updated.png", byteArrayOf(10, 20, 30, 40), "image/png")
            .`when`().patch("/vendors/${vendor.id}/photos/$photoId")
            .then()
            .statusCode(200)
            .body("id", equalTo(photoId))
            .body("contentType", equalTo("image/png"))
            .body("fileSize", equalTo(4))
            .body("url", org.hamcrest.CoreMatchers.containsString("/content"))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `PATCH photo returns 404 for unknown photo`() {
        val vendor = runBlocking { vendorRepository.save(ownerId, "Test Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St") }
        given()
            .contentType(ContentType.MULTIPART)
            .multiPart("photo", "test.jpg", byteArrayOf(1, 2, 3), "image/jpeg")
            .`when`().patch("/vendors/${vendor.id}/photos/${UUID.randomUUID()}")
            .then()
            .statusCode(404)
    }

    // ── DELETE ───────────────────────────────────────────────────────────────────

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `DELETE photo returns 204`() {
        val vendor = runBlocking { vendorRepository.save(ownerId, "Test Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St") }
        val photoId = given()
            .contentType(ContentType.MULTIPART)
            .multiPart("photo", "test.jpg", byteArrayOf(1, 2, 3), "image/jpeg")
            .`when`().post("/vendors/${vendor.id}/photos")
            .then()
            .statusCode(201)
            .extract().path<String>("id")

        given()
            .`when`().delete("/vendors/${vendor.id}/photos/$photoId")
            .then()
            .statusCode(204)

        given()
            .`when`().get("/vendors/${vendor.id}/photos")
            .then()
            .statusCode(200)
            .body("$.size()", `is`(0))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `DELETE photo returns 404 for unknown photo`() {
        val vendor = runBlocking { vendorRepository.save(ownerId, "Test Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St") }
        given()
            .`when`().delete("/vendors/${vendor.id}/photos/${UUID.randomUUID()}")
            .then()
            .statusCode(404)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000088")
    fun `DELETE photo returns 403 when user does not own the vendor`() {
        // Vendor is owned by ownerId (099); this user (088) should get 403
        // Ownership check fires before photo existence check, so any photo UUID triggers it
        val vendor = runBlocking { vendorRepository.save(ownerId, "Test Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St") }
        runBlocking {
            client.preparedQuery("INSERT INTO users (id, email, name, provider, provider_id) VALUES ($1, 'other@test.com', 'Other', 'dev', 'other')")
                .execute(Tuple.of(otherUserId)).awaitSuspending()
        }
        given()
            .`when`().delete("/vendors/${vendor.id}/photos/${UUID.randomUUID()}")
            .then()
            .statusCode(403)
    }
}
