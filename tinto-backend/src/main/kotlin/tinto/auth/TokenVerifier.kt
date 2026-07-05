package tinto.auth

import com.google.auth.oauth2.TokenVerifier as GoogleAuthTokenVerifier
import com.google.api.client.json.webtoken.JsonWebSignature
import com.google.api.client.json.gson.GsonFactory
import jakarta.annotation.PostConstruct
import jakarta.enterprise.context.ApplicationScoped
import org.eclipse.microprofile.config.inject.ConfigProperty
import org.jose4j.jwk.HttpsJwks
import org.jose4j.keys.resolvers.HttpsJwksVerificationKeyResolver
import org.jose4j.keys.resolvers.VerificationKeyResolver
import org.jose4j.jwt.consumer.JwtConsumerBuilder
import org.jose4j.jwt.consumer.InvalidJwtException

data class ProviderClaims(
    val sub: String,
    val email: String?,
)

interface TokenVerifier {
    fun verify(provider: String, token: String): ProviderClaims
}

@ApplicationScoped
class GoogleTokenVerifier(
    @param:ConfigProperty(name = "tinto.auth.google.client-ids") private val clientIds: List<String>
) {

    private lateinit var verifiersByClientId: Map<String, GoogleAuthTokenVerifier>

    @PostConstruct
    fun init() {
        verifiersByClientId = clientIds.associateWith { id ->
            GoogleAuthTokenVerifier.newBuilder()
                .setAudience(id)
                .setIssuer("https://accounts.google.com")
                .build()
        }
    }

    fun verify(token: String): ProviderClaims {
        val rawAud = JsonWebSignature.parse(GsonFactory.getDefaultInstance(), token).payload.audience
        val aud: String = when (rawAud) {
            is String -> rawAud
            is List<*> -> rawAud.filterIsInstance<String>().firstOrNull()
                ?: throw IllegalArgumentException("Google ID token missing aud claim")
            else -> throw IllegalArgumentException("Google ID token missing aud claim")
        }

        val verifier = verifiersByClientId[aud]
            ?: throw IllegalArgumentException("Google ID token audience not recognized: $aud")

        val payload = try {
            verifier.verify(token).payload
        } catch (e: GoogleAuthTokenVerifier.VerificationException) {
            throw IllegalArgumentException("Invalid or expired Google ID token", e)
        }
        return ProviderClaims(sub = payload.subject, email = payload["email"] as String)
    }
}

@ApplicationScoped
class AppleTokenVerifier(
    @param:ConfigProperty(name = "tinto.auth.apple.client-id") private val clientId: String
) {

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
            val sub = claims.subject
                ?: throw IllegalArgumentException("Apple token missing sub claim")
            return ProviderClaims(
                sub = sub,
                email = claims.getStringClaimValue("email"),
            )
        } catch (e: InvalidJwtException) {
            throw IllegalArgumentException("Invalid or expired Apple ID token: ${e.message}", e)
        }
    }
}

@ApplicationScoped
class TokenVerifierDispatcher(
    private val googleVerifier: GoogleTokenVerifier,
    private val appleVerifier: AppleTokenVerifier
) : TokenVerifier {

    override fun verify(provider: String, token: String): ProviderClaims = when (provider.uppercase()) {
        "GOOGLE" -> googleVerifier.verify(token)
        "APPLE" -> appleVerifier.verify(token)
        else -> throw IllegalArgumentException("Unknown provider: $provider")
    }
}
