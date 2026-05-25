package tinto.auth

import com.fasterxml.jackson.annotation.JsonProperty
import io.smallrye.jwt.build.Jwt
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import org.eclipse.microprofile.config.inject.ConfigProperty
import tinto.db.UserRepository
import java.time.Duration

data class LoginRequest(val provider: String, val idToken: String, val name: String? = null, val userType: String = "CUSTOMER")
data class AuthResponse(
    val token: String,
    val userId: String,
    val email: String,
    val userType: String,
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

        // Apple only sends name on the first login; fallback to frontend-supplied name
        val resolvedName = claims.name ?: request.name

        val result = userRepository.upsert(
            provider = request.provider.uppercase(),
            providerId = claims.sub,
            email = claims.email,
            name = resolvedName,
            userType = request.userType.uppercase(),
        )

        val token = Jwt.issuer(issuer)
            .subject(result.user.id.toString())
            .claim("email", result.user.email)
            .expiresIn(Duration.ofDays(30))
            .sign()

        return AuthResponse(
            token = token,
            userId = result.user.id.toString(),
            email = result.user.email,
            userType = result.user.userType,
            isNewUser = result.isNewUser,
        )
    }
}
