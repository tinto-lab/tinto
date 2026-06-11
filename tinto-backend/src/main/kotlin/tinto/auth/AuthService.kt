package tinto.auth

import com.fasterxml.jackson.annotation.JsonProperty
import io.smallrye.jwt.build.Jwt
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import org.eclipse.microprofile.config.inject.ConfigProperty
import tinto.db.UserRepository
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
class AuthService {

    @Inject
    lateinit var tokenVerifier: TokenVerifier

    @Inject
    lateinit var userRepository: UserRepository

    @ConfigProperty(name = "mp.jwt.verify.issuer")
    lateinit var issuer: String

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
            .expiresIn(Duration.ofMinutes(10))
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
