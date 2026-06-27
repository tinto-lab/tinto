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
import org.hamcrest.Matchers.`is`
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tinto.PostgresTestResource
import tinto.repository.VendorRepository
import java.util.UUID

@QuarkusTest
@QuarkusTestResource(PostgresTestResource::class)
class ReportResourceTest {

    @Inject
    lateinit var client: Pool

    @Inject
    lateinit var vendorRepository: VendorRepository

    private val ownerId = UUID.fromString("00000000-0000-0000-0000-000000000099")
    private val reviewerId = UUID.fromString("00000000-0000-0000-0000-000000000077")
    private val reporterId = UUID.fromString("00000000-0000-0000-0000-000000000088")

    private lateinit var vendorId: UUID

    @BeforeEach
    fun setUp(): Unit = runBlocking {
        client.query("TRUNCATE TABLE users CASCADE").execute().awaitSuspending()
        insertUser(ownerId, "owner@test.com", "owner", "BUSINESS")
        insertUser(reviewerId, "reviewer@test.com", "reviewer", null)
        insertUser(reporterId, "reporter@test.com", "reporter", null)
        val vendor = vendorRepository.save("Test Cafe", latitude = 0.0, longitude = 0.0, country = "USA", address = "1 Main St")
        vendorRepository.addOwner(vendor.id, ownerId)
        vendorId = vendor.id
    }

    private suspend fun insertUser(id: UUID, email: String, providerId: String, role: String?) {
        client.preparedQuery("INSERT INTO users (id, email, provider, provider_id) VALUES ($1, $2, 'dev', $3)")
            .execute(Tuple.of(id, email, providerId)).awaitSuspending()
        if (role != null) {
            client.preparedQuery("INSERT INTO user_roles (user_id, role) VALUES ($1, $2)")
                .execute(Tuple.of(id, role)).awaitSuspending()
        }
    }

    private suspend fun insertReview(comment: String): UUID {
        val rows = client.preparedQuery(
            "INSERT INTO vendor_reviews (vendor_id, customer_id, rating, comment) VALUES ($1, $2, 3, $3) RETURNING id"
        ).execute(Tuple.of(vendorId, reviewerId, comment)).awaitSuspending()
        return rows.first().getUUID("id")
    }

    private suspend fun insertPhoto(): UUID {
        val rows = client.preparedQuery(
            "INSERT INTO vendor_photos (vendor_id, storage_key, url, content_type, file_size) VALUES ($1, 'key', 'url', 'image/jpeg', 3) RETURNING id"
        ).execute(Tuple.of(vendorId)).awaitSuspending()
        return rows.first().getUUID("id")
    }

    private fun reportBody(type: String, id: UUID, reason: String = "SPAM") =
        """{"contentType":"$type","contentId":"$id","reason":"$reason"}"""

    // ── Auth ──────────────────────────────────────────────────────────────────────

    @Test
    fun `POST reports returns 401 without authentication`() {
        val reviewId = runBlocking { insertReview("rude comment") }
        given()
            .contentType(ContentType.JSON)
            .body(reportBody("REVIEW", reviewId))
            .`when`().post("/reports")
            .then()
            .statusCode(401)
    }

    // ── Reviews ───────────────────────────────────────────────────────────────────

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000088")
    fun `report on review hides it and returns 201`() {
        val reviewId = runBlocking { insertReview("rude comment") }

        given()
            .contentType(ContentType.JSON)
            .body(reportBody("REVIEW", reviewId))
            .`when`().post("/reports")
            .then()
            .statusCode(201)

        // Review is gone from the public list and excluded from the summary.
        given().`when`().get("/vendors/$vendorId/reviews")
            .then().statusCode(200).body("$.size()", `is`(0))
        given().`when`().get("/vendors/$vendorId/reviews/summary")
            .then().statusCode(200).body("totalCount", `is`(0))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000088")
    fun `duplicate report from same user is idempotent`() {
        val reviewId = runBlocking { insertReview("rude comment") }
        val body = reportBody("REVIEW", reviewId)

        given().contentType(ContentType.JSON).body(body)
            .`when`().post("/reports").then().statusCode(201)
        // Second time: idempotent success, no new report row.
        given().contentType(ContentType.JSON).body(body)
            .`when`().post("/reports").then().statusCode(200)

        val count = runBlocking {
            client.preparedQuery("SELECT COUNT(*) AS c FROM content_reports WHERE content_id = $1")
                .execute(Tuple.of(reviewId)).awaitSuspending().first().getLong("c")
        }
        assert(count == 1L) { "expected exactly one report row, got $count" }
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000077")
    fun `reporting your own review returns 400`() {
        val reviewId = runBlocking { insertReview("my own review") }
        given()
            .contentType(ContentType.JSON)
            .body(reportBody("REVIEW", reviewId))
            .`when`().post("/reports")
            .then()
            .statusCode(400)
            .body("message", `is`("You cannot report your own content"))
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000088")
    fun `reporting a nonexistent review returns 404`() {
        given()
            .contentType(ContentType.JSON)
            .body(reportBody("REVIEW", UUID.randomUUID()))
            .`when`().post("/reports")
            .then()
            .statusCode(404)
            .body("message", `is`("The content you reported no longer exists"))
    }

    // ── Photos ────────────────────────────────────────────────────────────────────

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000088")
    fun `report on photo hides it from list and content`() {
        val photoId = runBlocking { insertPhoto() }

        given()
            .contentType(ContentType.JSON)
            .body(reportBody("PHOTO", photoId))
            .`when`().post("/reports")
            .then()
            .statusCode(201)

        given().`when`().get("/vendors/$vendorId/photos")
            .then().statusCode(200).body("$.size()", `is`(0))
        given().`when`().get("/vendors/$vendorId/photos/$photoId/content")
            .then().statusCode(404)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000099")
    fun `owner reporting their own vendor photo returns 400`() {
        val photoId = runBlocking { insertPhoto() }
        given()
            .contentType(ContentType.JSON)
            .body(reportBody("PHOTO", photoId))
            .`when`().post("/reports")
            .then()
            .statusCode(400)
    }

    @Test
    @TestSecurity(user = "00000000-0000-0000-0000-000000000088")
    fun `reporting a nonexistent photo returns 404`() {
        given()
            .contentType(ContentType.JSON)
            .body(reportBody("PHOTO", UUID.randomUUID()))
            .`when`().post("/reports")
            .then()
            .statusCode(404)
    }
}
