package tinto.auth

import com.fasterxml.jackson.annotation.JsonProperty
import io.smallrye.jwt.build.Jwt
import jakarta.enterprise.context.ApplicationScoped
import org.eclipse.microprofile.config.inject.ConfigProperty
import tinto.repository.UserRepository
import java.time.Duration

data class LoginRequest(val provider: String, val idToken: String, val name: String? = null)
data class AuthResponse(
    val token: String,
    val userId: String,
    val email: String,
    val userTypes: List<String>,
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

        val resolvedName = claims.name ?: request.name

        val result = userRepository.upsert(
            provider = request.provider.uppercase(),
            providerId = claims.sub,
            email = claims.email,
            name = resolvedName,
        )

        val token = Jwt.issuer(issuer)
            .subject(result.user.id.toString())
            .claim("email", result.user.email)
            .expiresIn(expiresIn)
            .sign()

        return AuthResponse(
            token = token,
            userId = result.user.id.toString(),
            email = result.user.email,
            userTypes = result.user.userTypes,
            isNewUser = result.isNewUser,
        )
    }
}
