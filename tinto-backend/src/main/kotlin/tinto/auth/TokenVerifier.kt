package tinto.auth

import com.google.auth.oauth2.TokenVerifier as GoogleAuthTokenVerifier
import jakarta.annotation.PostConstruct
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import org.eclipse.microprofile.config.inject.ConfigProperty
import org.jose4j.jwk.HttpsJwks
import org.jose4j.keys.resolvers.HttpsJwksVerificationKeyResolver
import org.jose4j.keys.resolvers.VerificationKeyResolver
import org.jose4j.jwt.consumer.JwtConsumerBuilder
import org.jose4j.jwt.consumer.InvalidJwtException

data class ProviderClaims(
    val sub: String,
    val email: String,
    val name: String?,
)

interface TokenVerifier {
    fun verify(provider: String, token: String): ProviderClaims
}

@ApplicationScoped
class GoogleTokenVerifier {

    @ConfigProperty(name = "tinto.auth.google.client-id")
    lateinit var clientId: String

    private lateinit var verifier: GoogleAuthTokenVerifier

    @PostConstruct
    fun init() {
        verifier = GoogleAuthTokenVerifier.newBuilder()
            .setAudience(clientId)
            .setIssuer("https://accounts.google.com")
            .build()
    }

    fun verify(token: String): ProviderClaims {
        val jws = try {
            verifier.verify(token)
        } catch (e: GoogleAuthTokenVerifier.VerificationException) {
            throw IllegalArgumentException("Invalid or expired Google ID token", e)
        }
        val payload = jws.payload
        return ProviderClaims(
            sub = payload.subject,
            email = payload["email"] as String,
            name = payload["name"] as? String,
        )
    }
}

@ApplicationScoped
class AppleTokenVerifier {

    @ConfigProperty(name = "tinto.auth.apple.client-id")
    lateinit var clientId: String

    var resolver: VerificationKeyResolver? = null

    @PostConstruct
    fun init() {
        if (resolver == null) {
            val httpsJwks = HttpsJwks("https://appleid.apple.com/auth/keys")
            resolver = HttpsJwksVerificationKeyResolver(httpsJwks)
        }
    }

    fun verify(token: String): ProviderClaims {
        val jwtConsumer = JwtConsumerBuilder()
            .setVerificationKeyResolver(resolver!!)
            .setExpectedIssuer("https://appleid.apple.com")
            .setExpectedAudience(clientId)
            .setRequireExpirationTime()
            .setAllowedClockSkewInSeconds(30)
            .build()

        try {
            val claims = jwtConsumer.processToClaims(token)
            val email = claims.getStringClaimValue("email")
                ?: throw IllegalArgumentException("Apple token missing email claim")
            val sub = claims.subject
                ?: throw IllegalArgumentException("Apple token missing sub claim")
            return ProviderClaims(
                sub = sub,
                email = email,
                name = null
            )
        } catch (e: InvalidJwtException) {
            throw IllegalArgumentException("Invalid or expired Apple ID token: ${e.message}", e)
        }
    }
}

@ApplicationScoped
class TokenVerifierDispatcher : TokenVerifier {

    @Inject
    lateinit var googleVerifier: GoogleTokenVerifier

    @Inject
    lateinit var appleVerifier: AppleTokenVerifier

    override fun verify(provider: String, token: String): ProviderClaims = when (provider.uppercase()) {
        "GOOGLE" -> googleVerifier.verify(token)
        "APPLE" -> appleVerifier.verify(token)
        else -> throw IllegalArgumentException("Unknown provider: $provider")
    }
}
