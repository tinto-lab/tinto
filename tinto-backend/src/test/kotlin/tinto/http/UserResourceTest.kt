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
import org.hamcrest.CoreMatchers.equalTo
import org.hamcrest.CoreMatchers.hasItem
import org.hamcrest.CoreMatchers.not
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tinto.PostgresTestResource
import java.util.UUID

private const val TEST_USER_ID = "00000000-0000-0000-0000-000000000001"
private const val OTHER_USER_ID = "00000000-0000-0000-0000-000000000002"

@QuarkusTest
@QuarkusTestResource(PostgresTestResource::class)
class UserResourceTest {

    @Inject
    lateinit var client: Pool

    @BeforeEach
    fun setUp() {
        runBlocking {
            client.query("TRUNCATE TABLE users CASCADE").execute().awaitSuspending()
            client.query(
                """
                INSERT INTO users (id, email, provider, provider_id)
                VALUES ('$TEST_USER_ID', 'test@example.com', 'GOOGLE', 'google-test-sub')
                """
            ).execute().awaitSuspending()
            client.query(
                "INSERT INTO user_roles (user_id, role) VALUES ('$TEST_USER_ID', 'CUSTOMER')"
            ).execute().awaitSuspending()
        }
    }

    // --- GET /users/{userId} ---

    @Test
    @TestSecurity(user = TEST_USER_ID)
    fun `GET user returns user for authenticated owner`() {
        given()
            .`when`().get("/users/$TEST_USER_ID")
            .then()
            .statusCode(200)
            .body("email", equalTo("test@example.com"))
            .body("userTypes", hasItem("CUSTOMER"))
    }

    @Test
    @TestSecurity(user = OTHER_USER_ID)
    fun `GET user returns 403 when JWT user does not match path userId`() {
        given()
            .`when`().get("/users/$TEST_USER_ID")
            .then()
            .statusCode(403)
    }

    @Test
    fun `GET user returns 401 when unauthenticated`() {
        given()
            .`when`().get("/users/$TEST_USER_ID")
            .then()
            .statusCode(401)
    }

    // --- POST /users/{userId}/roles ---

    @Test
    @TestSecurity(user = TEST_USER_ID)
    fun `POST roles returns 403 when attempting to self-assign BUSINESS role`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"role":"BUSINESS"}""")
            .`when`().post("/users/$TEST_USER_ID/roles")
            .then()
            .statusCode(403)
    }

    @Test
    @TestSecurity(user = TEST_USER_ID)
    fun `POST roles is idempotent when role already exists`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"role":"CUSTOMER"}""")
            .`when`().post("/users/$TEST_USER_ID/roles")
            .then()
            .statusCode(200)
            .body("userTypes.size()", equalTo(1))
    }

    @Test
    @TestSecurity(user = OTHER_USER_ID)
    fun `POST roles returns 403 when JWT user does not match path userId`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"role":"BUSINESS"}""")
            .`when`().post("/users/$TEST_USER_ID/roles")
            .then()
            .statusCode(403)
    }

    @Test
    fun `POST roles returns 401 when unauthenticated`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"role":"BUSINESS"}""")
            .`when`().post("/users/$TEST_USER_ID/roles")
            .then()
            .statusCode(401)
    }

    // --- DELETE /users/{userId}/roles/{role} ---

    @Test
    @TestSecurity(user = TEST_USER_ID)
    fun `DELETE role removes an existing role when multiple roles exist`() {
        // first add BUSINESS so we have two roles
        runBlocking {
            client.query(
                "INSERT INTO user_roles (user_id, role) VALUES ('$TEST_USER_ID', 'BUSINESS')"
            ).execute().awaitSuspending()
        }

        given()
            .`when`().delete("/users/$TEST_USER_ID/roles/CUSTOMER")
            .then()
            .statusCode(200)
            .body("userTypes", hasItem("BUSINESS"))
            .body("userTypes", not(hasItem("CUSTOMER")))
    }

    @Test
    @TestSecurity(user = TEST_USER_ID)
    fun `DELETE role returns 400 when it is the only role`() {
        given()
            .`when`().delete("/users/$TEST_USER_ID/roles/CUSTOMER")
            .then()
            .statusCode(400)
    }

    @Test
    @TestSecurity(user = OTHER_USER_ID)
    fun `DELETE role returns 403 when JWT user does not match path userId`() {
        given()
            .`when`().delete("/users/$TEST_USER_ID/roles/CUSTOMER")
            .then()
            .statusCode(403)
    }

    @Test
    fun `DELETE role returns 401 when unauthenticated`() {
        given()
            .`when`().delete("/users/$TEST_USER_ID/roles/CUSTOMER")
            .then()
            .statusCode(401)
    }

    // --- DELETE /users/{userId} ---

    @Test
    @TestSecurity(user = TEST_USER_ID)
    fun `DELETE user deletes user and cascades check-ins, returning 204`() {
        runBlocking {
            client.preparedQuery(
                """
                INSERT INTO check_ins (user_id, cafe_id, qr_jti, expires_at)
                VALUES ($1, 'cafe-1', 'jti-1', now() + interval '1 hour')
                """.trimIndent()
            ).execute(io.vertx.mutiny.sqlclient.Tuple.of(UUID.fromString(TEST_USER_ID))).awaitSuspending()
        }

        given()
            .`when`().delete("/users/$TEST_USER_ID")
            .then()
            .statusCode(204)

        // Verify that the user is gone
        runBlocking {
            val userRows = client.preparedQuery("SELECT COUNT(*) AS cnt FROM users WHERE id = $1")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(UUID.fromString(TEST_USER_ID))).awaitSuspending()
            org.junit.jupiter.api.Assertions.assertEquals(0L, userRows.first().getLong("cnt"))

            // Verify that the check-in is gone (cascade delete worked!)
            val checkInRows = client.preparedQuery("SELECT COUNT(*) AS cnt FROM check_ins WHERE user_id = $1")
                .execute(io.vertx.mutiny.sqlclient.Tuple.of(UUID.fromString(TEST_USER_ID))).awaitSuspending()
            org.junit.jupiter.api.Assertions.assertEquals(0L, checkInRows.first().getLong("cnt"))
        }
    }

    @Test
    @TestSecurity(user = OTHER_USER_ID)
    fun `DELETE user returns 403 when JWT user does not match path userId`() {
        given()
            .`when`().delete("/users/$TEST_USER_ID")
            .then()
            .statusCode(403)
    }

    @Test
    fun `DELETE user returns 401 when unauthenticated`() {
        given()
            .`when`().delete("/users/$TEST_USER_ID")
            .then()
            .statusCode(401)
    }

    // --- PATCH /users/{userId} ---

    @Test
    @TestSecurity(user = TEST_USER_ID)
    fun `PATCH user sets name and returns updated user`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"name":"Wei"}""")
            .`when`().patch("/users/$TEST_USER_ID")
            .then()
            .statusCode(200)
            .body("name", org.hamcrest.CoreMatchers.equalTo("Wei"))
    }

    @Test
    @TestSecurity(user = TEST_USER_ID)
    fun `PATCH user trims whitespace from name`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"name":"  Wei  "}""")
            .`when`().patch("/users/$TEST_USER_ID")
            .then()
            .statusCode(200)
            .body("name", org.hamcrest.CoreMatchers.equalTo("Wei"))
    }

    @Test
    @TestSecurity(user = TEST_USER_ID)
    fun `PATCH user returns 400 when name is blank`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"name":"   "}""")
            .`when`().patch("/users/$TEST_USER_ID")
            .then()
            .statusCode(400)
    }

    @Test
    @TestSecurity(user = TEST_USER_ID)
    fun `PATCH user returns 400 when name exceeds 100 characters`() {
        val longName = "a".repeat(101)
        given()
            .contentType(ContentType.JSON)
            .body("""{"name":"$longName"}""")
            .`when`().patch("/users/$TEST_USER_ID")
            .then()
            .statusCode(400)
    }

    @Test
    @TestSecurity(user = OTHER_USER_ID)
    fun `PATCH user returns 403 when JWT user does not match path userId`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"name":"Wei"}""")
            .`when`().patch("/users/$TEST_USER_ID")
            .then()
            .statusCode(403)
    }

    @Test
    fun `PATCH user returns 401 when unauthenticated`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"name":"Wei"}""")
            .`when`().patch("/users/$TEST_USER_ID")
            .then()
            .statusCode(401)
    }
}
