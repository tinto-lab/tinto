package tinto.auth

import com.fasterxml.jackson.annotation.JsonProperty
import io.quarkus.elytron.security.common.BcryptUtil
import io.smallrye.jwt.build.Jwt
import jakarta.enterprise.context.ApplicationScoped
import org.eclipse.microprofile.config.inject.ConfigProperty
import jakarta.ws.rs.ClientErrorException
import jakarta.ws.rs.core.Response
import org.wildfly.security.password.PasswordFactory
import org.wildfly.security.password.WildFlyElytronPasswordProvider
import org.wildfly.security.password.interfaces.BCryptPassword
import org.wildfly.security.password.util.ModularCrypt
import tinto.model.Role
import tinto.model.User
import tinto.repository.UpsertResult
import tinto.repository.UserRepository
import java.time.Duration

data class LoginRequest(val provider: String, val idToken: String)
data class RegisterRequest(val email: String, val password: String, val name: String?)
data class PasswordLoginRequest(val email: String, val password: String)
data class AuthResponse(
    val token: String,
    val userId: String,
    val email: String,
    val name: String?,
    val roles: List<Role>,
    @get:JsonProperty("isNewUser") val isNewUser: Boolean,
)

@ApplicationScoped
class AuthService(
    private val tokenVerifier: TokenVerifier,
    private val userRepository: UserRepository,
    @param:ConfigProperty(name = "mp.jwt.verify.issuer") private val issuer: String,
    @param:ConfigProperty(name = "tinto.auth.jwt.expires-in") private val expiresIn: Duration
) {

    suspend fun login(request: LoginRequest): AuthResponse {
        val claims = tokenVerifier.verify(request.provider, request.idToken)

        val result = if (claims.email != null) {
            userRepository.upsert(
                provider = request.provider.uppercase(),
                providerId = claims.sub,
                email = claims.email,
            )
        } else {
            // Apple omits email on subsequent sign-ins; use the stored email for returning users.
            val existing = userRepository.findByProviderId(request.provider.uppercase(), claims.sub)
                ?: throw ClientErrorException(
                    Response.status(400)
                        .entity(mapOf("message" to "Apple did not share your email. Please go to Settings → [Your Name] → Password & Security → Sign in with Apple, remove Tinto, then sign in again."))
                        .type("application/json")
                        .build()
                )
            UpsertResult(user = existing, isNewUser = false)
        }

        return authResponse(result.user, isNewUser = result.isNewUser)
    }

    suspend fun register(request: RegisterRequest): AuthResponse {
        val email = request.email.trim().lowercase()
        if (!EMAIL_REGEX.matches(email)) {
            throw clientError(400, "Please enter a valid email address.")
        }
        if (request.password.length < MIN_PASSWORD_LENGTH) {
            throw clientError(400, "Password must be at least $MIN_PASSWORD_LENGTH characters.")
        }
        val name = request.name?.trim()?.takeIf { it.isNotBlank() }

        val passwordHash = BcryptUtil.bcryptHash(request.password, BCRYPT_COST)
        val user = userRepository.createWithPassword(email = email, passwordHash = passwordHash, name = name)
            ?: throw clientError(409, "An account with this email already exists.")

        return authResponse(user, isNewUser = true)
    }

    suspend fun loginWithPassword(request: PasswordLoginRequest): AuthResponse {
        val email = request.email.trim().lowercase()
        val login = userRepository.findPasswordLoginByEmail(email)
        // Run a hash verify against a fixed dummy hash even when the account is missing,
        // so response timing doesn't reveal whether the email exists. Both the
        // unknown-email and wrong-password paths return an identical generic 401.
        val matches = if (login != null) {
            verifyPassword(request.password, login.passwordHash)
        } else {
            verifyPassword(request.password, DUMMY_HASH)
            false
        }
        val user = if (matches) userRepository.findById(login!!.userId) else null
        if (user == null) {
            throw clientError(401, "Invalid email or password.")
        }
        return authResponse(user, isNewUser = false)
    }

    /** Verify a plaintext password against a stored bcrypt Modular Crypt Format hash via Elytron. */
    private fun verifyPassword(password: String, storedHash: String): Boolean = try {
        val factory = PasswordFactory.getInstance(BCryptPassword.ALGORITHM_BCRYPT, ELYTRON_PROVIDER)
        val stored = factory.translate(ModularCrypt.decode(storedHash))
        factory.verify(stored, password.toCharArray())
    } catch (_: Exception) {
        false
    }

    /** Build a JSON error response (`{"message": ...}`) the iOS APIClient can surface verbatim. */
    private fun clientError(status: Int, message: String): ClientErrorException =
        ClientErrorException(
            Response.status(status)
                .entity(mapOf("message" to message))
                .type("application/json")
                .build()
        )

    private fun issueToken(user: User): String =
        Jwt.issuer(issuer)
            .subject(user.id.toString())
            .claim("email", user.email)
            .expiresIn(expiresIn)
            .sign()

    private fun authResponse(user: User, isNewUser: Boolean) = AuthResponse(
        token = issueToken(user),
        userId = user.id.toString(),
        email = user.email,
        name = user.name,
        roles = user.roles,
        isNewUser = isNewUser,
    )

    companion object {
        private const val MIN_PASSWORD_LENGTH = 8
        private const val BCRYPT_COST = 12
        private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        private val ELYTRON_PROVIDER = WildFlyElytronPasswordProvider()
        // A valid bcrypt hash used only to keep failed-login timing constant when no
        // account exists. Generated at load time so it's always well-formed. Not a real credential.
        private val DUMMY_HASH: String =
            BcryptUtil.bcryptHash("tinto-timing-equalizer", BCRYPT_COST)
    }
}
