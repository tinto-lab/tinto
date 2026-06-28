package tinto.http

import io.quarkus.test.InjectMock
import io.quarkus.test.common.QuarkusTestResource
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import io.smallrye.mutiny.coroutines.awaitSuspending
import io.vertx.mutiny.sqlclient.Pool
import jakarta.inject.Inject
import kotlinx.coroutines.runBlocking
import org.hamcrest.CoreMatchers.notNullValue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import tinto.PostgresTestResource
import tinto.auth.ProviderClaims
import tinto.auth.TokenVerifier

@QuarkusTest
@QuarkusTestResource(PostgresTestResource::class)
class AuthResourceTest {

    @InjectMock
    lateinit var tokenVerifier: TokenVerifier

    @Inject
    lateinit var client: Pool

    @BeforeEach
    fun cleanUp() {
        runBlocking {
            client.query("TRUNCATE TABLE users CASCADE").execute().awaitSuspending()
        }
    }

    @BeforeEach
    fun setUpMocks() {
        `when`(tokenVerifier.verify("GOOGLE", "valid-google-token")).thenReturn(
            ProviderClaims(sub = "google-sub-1", email = "google@example.com")
        )
        `when`(tokenVerifier.verify("APPLE", "valid-apple-token")).thenReturn(
            ProviderClaims(sub = "apple-sub-1", email = "apple@example.com")
        )
        `when`(tokenVerifier.verify("APPLE", "apple-token-no-email")).thenReturn(
            ProviderClaims(sub = "apple-sub-1", email = null)
        )
    }

    @Test
    fun `POST auth login with Google token returns JWT and user info`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"provider":"GOOGLE","idToken":"valid-google-token"}""")
            .`when`().post("/auth/login")
            .then()
            .statusCode(200)
            .body("token", notNullValue())
            .body("userId", notNullValue())
            .body("email", org.hamcrest.CoreMatchers.equalTo("google@example.com"))
            .body("roles.size()", org.hamcrest.CoreMatchers.equalTo(0))
    }

    @Test
    fun `POST auth login with Apple token returns JWT and user info`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"provider":"APPLE","idToken":"valid-apple-token"}""")
            .`when`().post("/auth/login")
            .then()
            .statusCode(200)
            .body("token", notNullValue())
            .body("email", org.hamcrest.CoreMatchers.equalTo("apple@example.com"))
            .body("roles.size()", org.hamcrest.CoreMatchers.equalTo(0))
    }

    @Test
    fun `POST auth login twice with same credentials returns same userId`() {
        val firstUserId = given()
            .contentType(ContentType.JSON)
            .body("""{"provider":"GOOGLE","idToken":"valid-google-token"}""")
            .`when`().post("/auth/login")
            .then()
            .statusCode(200)
            .extract().path<String>("userId")

        val secondUserId = given()
            .contentType(ContentType.JSON)
            .body("""{"provider":"GOOGLE","idToken":"valid-google-token"}""")
            .`when`().post("/auth/login")
            .then()
            .statusCode(200)
            .extract().path<String>("userId")

        assert(firstUserId == secondUserId)
    }

    @Test
    fun `POST auth login with Apple token without email succeeds for returning user`() {
        // First login seeds the account with email
        given()
            .contentType(ContentType.JSON)
            .body("""{"provider":"APPLE","idToken":"valid-apple-token"}""")
            .`when`().post("/auth/login")
            .then()
            .statusCode(200)

        // Subsequent login with no email claim (Apple's normal behaviour) still works
        given()
            .contentType(ContentType.JSON)
            .body("""{"provider":"APPLE","idToken":"apple-token-no-email"}""")
            .`when`().post("/auth/login")
            .then()
            .statusCode(200)
            .body("email", org.hamcrest.CoreMatchers.equalTo("apple@example.com"))
    }

    @Test
    fun `POST auth login with Apple token without email returns 400 for unknown user`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"provider":"APPLE","idToken":"apple-token-no-email"}""")
            .`when`().post("/auth/login")
            .then()
            .statusCode(400)
    }

    @Test
    fun `POST auth login with blank provider returns 400`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"provider":"","idToken":"valid-google-token"}""")
            .`when`().post("/auth/login")
            .then()
            .statusCode(400)
    }

    @Test
    fun `POST auth login with blank idToken returns 400`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"provider":"GOOGLE","idToken":""}""")
            .`when`().post("/auth/login")
            .then()
            .statusCode(400)
    }

    // MARK: - Email/password registration

    @Test
    fun `POST auth register creates account and returns JWT`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"email":"new@example.com","password":"hunter2hunter","name":"New"}""")
            .`when`().post("/auth/register")
            .then()
            .statusCode(200)
            .body("token", notNullValue())
            .body("userId", notNullValue())
            .body("email", org.hamcrest.CoreMatchers.equalTo("new@example.com"))
            .body("name", org.hamcrest.CoreMatchers.equalTo("New"))
            .body("isNewUser", org.hamcrest.CoreMatchers.equalTo(true))
            .body("roles.size()", org.hamcrest.CoreMatchers.equalTo(0))
    }

    @Test
    fun `POST auth register normalizes email to lowercase`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"email":"MixedCase@Example.com","password":"hunter2hunter","name":null}""")
            .`when`().post("/auth/register")
            .then()
            .statusCode(200)
            .body("email", org.hamcrest.CoreMatchers.equalTo("mixedcase@example.com"))
    }

    @Test
    fun `POST auth register with duplicate email returns 409`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"email":"dupe@example.com","password":"hunter2hunter","name":null}""")
            .`when`().post("/auth/register")
            .then()
            .statusCode(200)

        // Same email, different case — still a duplicate after normalization.
        given()
            .contentType(ContentType.JSON)
            .body("""{"email":"DUPE@example.com","password":"anotherpass","name":null}""")
            .`when`().post("/auth/register")
            .then()
            .statusCode(409)
    }

    @Test
    fun `POST auth register with short password returns 400 with explanatory message`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"email":"shortpw@example.com","password":"short","name":null}""")
            .`when`().post("/auth/register")
            .then()
            .statusCode(400)
            .body("message", org.hamcrest.CoreMatchers.equalTo("Password must be at least 8 characters."))
    }

    @Test
    fun `POST auth register with malformed email returns 400 with explanatory message`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"email":"not-an-email","password":"hunter2hunter","name":null}""")
            .`when`().post("/auth/register")
            .then()
            .statusCode(400)
            .body("message", org.hamcrest.CoreMatchers.equalTo("Please enter a valid email address."))
    }

    @Test
    fun `POST auth register with blank password returns 400`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"email":"blankpw@example.com","password":"","name":null}""")
            .`when`().post("/auth/register")
            .then()
            .statusCode(400)
    }

    // MARK: - Email/password login

    @Test
    fun `POST auth login email with correct password returns JWT`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"email":"login@example.com","password":"hunter2hunter","name":"L"}""")
            .`when`().post("/auth/register")
            .then()
            .statusCode(200)

        given()
            .contentType(ContentType.JSON)
            .body("""{"email":"login@example.com","password":"hunter2hunter"}""")
            .`when`().post("/auth/login/email")
            .then()
            .statusCode(200)
            .body("token", notNullValue())
            .body("email", org.hamcrest.CoreMatchers.equalTo("login@example.com"))
            .body("isNewUser", org.hamcrest.CoreMatchers.equalTo(false))
    }

    @Test
    fun `POST auth login email is case-insensitive on email`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"email":"casey@example.com","password":"hunter2hunter","name":null}""")
            .`when`().post("/auth/register")
            .then()
            .statusCode(200)

        given()
            .contentType(ContentType.JSON)
            .body("""{"email":"Casey@Example.com","password":"hunter2hunter"}""")
            .`when`().post("/auth/login/email")
            .then()
            .statusCode(200)
    }

    @Test
    fun `POST auth login email with wrong password returns generic 401`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"email":"wrongpw@example.com","password":"hunter2hunter","name":null}""")
            .`when`().post("/auth/register")
            .then()
            .statusCode(200)

        given()
            .contentType(ContentType.JSON)
            .body("""{"email":"wrongpw@example.com","password":"not-the-password"}""")
            .`when`().post("/auth/login/email")
            .then()
            .statusCode(401)
            .body("message", org.hamcrest.CoreMatchers.equalTo("Invalid email or password."))
    }

    @Test
    fun `POST auth login email with unknown email returns identical generic 401`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"email":"nobody@example.com","password":"hunter2hunter"}""")
            .`when`().post("/auth/login/email")
            .then()
            .statusCode(401)
            .body("message", org.hamcrest.CoreMatchers.equalTo("Invalid email or password."))
    }

    @Test
    fun `POST auth login email with blank password returns 400`() {
        given()
            .contentType(ContentType.JSON)
            .body("""{"email":"blank@example.com","password":""}""")
            .`when`().post("/auth/login/email")
            .then()
            .statusCode(400)
    }
}
