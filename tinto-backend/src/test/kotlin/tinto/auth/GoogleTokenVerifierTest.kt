package tinto.auth

import com.google.auth.oauth2.TokenVerifier as GoogleAuthTokenVerifier
import com.google.api.client.json.gson.GsonFactory
import org.jose4j.jwk.RsaJwkGenerator
import org.jose4j.jws.AlgorithmIdentifiers
import org.jose4j.jws.JsonWebSignature
import org.jose4j.jwt.JwtClaims
import org.jose4j.jwt.NumericDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class GoogleTokenVerifierTest {

    private val iosClientId = "ios-client-id.apps.googleusercontent.com"
    private val androidClientId = "android-client-id.apps.googleusercontent.com"

    private lateinit var rsaKeyPair: org.jose4j.jwk.RsaJsonWebKey
    private lateinit var verifier: GoogleTokenVerifier

    @BeforeEach
    fun setUp() {
        rsaKeyPair = RsaJwkGenerator.generateJwk(2048)

        // Build verifier map with our test public key injected — no network calls needed.
        val verifiersByClientId = listOf(iosClientId, androidClientId).associateWith { id ->
            GoogleAuthTokenVerifier.newBuilder()
                .setAudience(id)
                .setIssuer("https://accounts.google.com")
                .setPublicKey(rsaKeyPair.publicKey as java.security.interfaces.RSAPublicKey)
                .build()
        }

        verifier = GoogleTokenVerifier(listOf(iosClientId, androidClientId))
        val field = GoogleTokenVerifier::class.java.getDeclaredField("verifiersByClientId")
        field.isAccessible = true
        field.set(verifier, verifiersByClientId)
    }

    private fun buildToken(aud: String, sub: String = "google-sub-123", email: String = "test@example.com", expOffsetSeconds: Long = 3600): String {
        val claims = JwtClaims()
        claims.issuer = "https://accounts.google.com"
        claims.setAudience(aud)
        claims.subject = sub
        claims.setClaim("email", email)
        claims.expirationTime = NumericDate.fromSeconds(System.currentTimeMillis() / 1000 + expOffsetSeconds)

        val jws = JsonWebSignature()
        jws.payload = claims.toJson()
        jws.key = rsaKeyPair.privateKey
        jws.algorithmHeaderValue = AlgorithmIdentifiers.RSA_USING_SHA256
        return jws.compactSerialization
    }

    @Test
    fun `verify accepts valid token for iOS client`() {
        val token = buildToken(aud = iosClientId, sub = "ios-sub", email = "ios@example.com")
        val claims = verifier.verify(token)
        assertEquals("ios-sub", claims.sub)
        assertEquals("ios@example.com", claims.email)
    }

    @Test
    fun `verify accepts valid token for Android client`() {
        val token = buildToken(aud = androidClientId, sub = "android-sub", email = "android@example.com")
        val claims = verifier.verify(token)
        assertEquals("android-sub", claims.sub)
        assertEquals("android@example.com", claims.email)
    }

    @Test
    fun `verify rejects token with unknown audience`() {
        val token = buildToken(aud = "unknown-client.apps.googleusercontent.com")
        assertThrows(IllegalArgumentException::class.java) {
            verifier.verify(token)
        }
    }

    @Test
    fun `verify rejects malformed token`() {
        assertThrows(Exception::class.java) {
            verifier.verify("not.a.jwt")
        }
    }

    @Test
    fun `verify rejects expired token`() {
        val token = buildToken(aud = iosClientId, expOffsetSeconds = -3600)
        assertThrows(IllegalArgumentException::class.java) {
            verifier.verify(token)
        }
    }

    @Test
    fun `verify rejects token signed with wrong key`() {
        val wrongKey = RsaJwkGenerator.generateJwk(2048)
        val claims = JwtClaims()
        claims.issuer = "https://accounts.google.com"
        claims.setAudience(iosClientId)
        claims.subject = "sub"
        claims.setClaim("email", "test@example.com")
        claims.expirationTime = NumericDate.fromSeconds(System.currentTimeMillis() / 1000 + 3600)

        val jws = JsonWebSignature()
        jws.payload = claims.toJson()
        jws.key = wrongKey.privateKey
        jws.algorithmHeaderValue = AlgorithmIdentifiers.RSA_USING_SHA256

        assertThrows(IllegalArgumentException::class.java) {
            verifier.verify(jws.compactSerialization)
        }
    }
}
