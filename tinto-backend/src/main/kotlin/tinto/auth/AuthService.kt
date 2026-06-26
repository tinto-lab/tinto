package tinto.auth

import com.fasterxml.jackson.annotation.JsonProperty
import io.smallrye.jwt.build.Jwt
import jakarta.enterprise.context.ApplicationScoped
import org.eclipse.microprofile.config.inject.ConfigProperty
import jakarta.ws.rs.ClientErrorException
import jakarta.ws.rs.core.Response
import tinto.model.Role
import tinto.repository.UpsertResult
import tinto.repository.UserRepository
import java.time.Duration

data class LoginRequest(val provider: String, val idToken: String)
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

        val token = Jwt.issuer(issuer)
            .subject(result.user.id.toString())
            .claim("email", result.user.email)
            .expiresIn(expiresIn)
            .sign()

        return AuthResponse(
            token = token,
            userId = result.user.id.toString(),
            email = result.user.email,
            name = result.user.name,
            roles = result.user.roles,
            isNewUser = result.isNewUser,
        )
    }
}
