package tinto.auth

import org.jose4j.jwk.RsaJwkGenerator
import org.jose4j.jws.JsonWebSignature
import org.jose4j.jws.AlgorithmIdentifiers
import org.jose4j.jwt.JwtClaims
import org.jose4j.jwt.NumericDate
import org.jose4j.keys.resolvers.VerificationKeyResolver
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class AppleTokenVerifierTest {

    @Test
    fun `verify validates Apple token correctly`() {
        val rsaJsonWebKey = RsaJwkGenerator.generateJwk(2048)
        rsaJsonWebKey.keyId = "test-kid"

        val verifier = AppleTokenVerifier()
        verifier.clientId = "ww.TintoIOS"
        verifier.resolver = VerificationKeyResolver { _, _ ->
            rsaJsonWebKey.publicKey
        }
        verifier.init()

        // Generate a valid Apple token signed by our test key
        val claims = JwtClaims()
        claims.issuer = "https://appleid.apple.com"
        claims.setAudience("ww.TintoIOS")
        claims.expirationTime = NumericDate.fromSeconds((System.currentTimeMillis() / 1000) + 3600)
        claims.setClaim("email", "apple-test@example.com")
        claims.subject = "apple-sub-test-123"

        val jws = JsonWebSignature()
        jws.payload = claims.toJson()
        jws.key = rsaJsonWebKey.privateKey
        jws.keyIdHeaderValue = rsaJsonWebKey.keyId
        jws.algorithmHeaderValue = AlgorithmIdentifiers.RSA_USING_SHA256

        val token = jws.compactSerialization

        val providerClaims = verifier.verify(token)
        assertEquals("apple-sub-test-123", providerClaims.sub)
        assertEquals("apple-test@example.com", providerClaims.email)
    }

    @Test
    fun `verify throws exception on invalid issuer`() {
        val rsaJsonWebKey = RsaJwkGenerator.generateJwk(2048)
        rsaJsonWebKey.keyId = "test-kid"

        val verifier = AppleTokenVerifier()
        verifier.clientId = "ww.TintoIOS"
        verifier.resolver = VerificationKeyResolver { _, _ ->
            rsaJsonWebKey.publicKey
        }
        verifier.init()

        val claims = JwtClaims()
        claims.issuer = "https://wrong-issuer.com"
        claims.setAudience("ww.TintoIOS")
        claims.expirationTime = NumericDate.fromSeconds((System.currentTimeMillis() / 1000) + 3600)
        claims.setClaim("email", "apple-test@example.com")
        claims.subject = "apple-sub-test-123"

        val jws = JsonWebSignature()
        jws.payload = claims.toJson()
        jws.key = rsaJsonWebKey.privateKey
        jws.keyIdHeaderValue = rsaJsonWebKey.keyId
        jws.algorithmHeaderValue = AlgorithmIdentifiers.RSA_USING_SHA256

        val token = jws.compactSerialization

        assertThrows(IllegalArgumentException::class.java) {
            verifier.verify(token)
        }
    }

    @Test
    fun `verify throws exception on invalid audience`() {
        val rsaJsonWebKey = RsaJwkGenerator.generateJwk(2048)
        rsaJsonWebKey.keyId = "test-kid"

        val verifier = AppleTokenVerifier()
        verifier.clientId = "ww.TintoIOS"
        verifier.resolver = VerificationKeyResolver { _, _ ->
            rsaJsonWebKey.publicKey
        }
        verifier.init()

        val claims = JwtClaims()
        claims.issuer = "https://appleid.apple.com"
        claims.setAudience("wrong.bundle.id")
        claims.expirationTime = NumericDate.fromSeconds((System.currentTimeMillis() / 1000) + 3600)
        claims.setClaim("email", "apple-test@example.com")
        claims.subject = "apple-sub-test-123"

        val jws = JsonWebSignature()
        jws.payload = claims.toJson()
        jws.key = rsaJsonWebKey.privateKey
        jws.keyIdHeaderValue = rsaJsonWebKey.keyId
        jws.algorithmHeaderValue = AlgorithmIdentifiers.RSA_USING_SHA256

        val token = jws.compactSerialization

        assertThrows(IllegalArgumentException::class.java) {
            verifier.verify(token)
        }
    }

    @Test
    fun `verify throws exception on expired token`() {
        val rsaJsonWebKey = RsaJwkGenerator.generateJwk(2048)
        rsaJsonWebKey.keyId = "test-kid"

        val verifier = AppleTokenVerifier()
        verifier.clientId = "ww.TintoIOS"
        verifier.resolver = VerificationKeyResolver { _, _ ->
            rsaJsonWebKey.publicKey
        }
        verifier.init()

        val claims = JwtClaims()
        claims.issuer = "https://appleid.apple.com"
        claims.setAudience("ww.TintoIOS")
        claims.expirationTime = NumericDate.fromSeconds((System.currentTimeMillis() / 1000) - 3600) // expired 1 hour ago
        claims.setClaim("email", "apple-test@example.com")
        claims.subject = "apple-sub-test-123"

        val jws = JsonWebSignature()
        jws.payload = claims.toJson()
        jws.key = rsaJsonWebKey.privateKey
        jws.keyIdHeaderValue = rsaJsonWebKey.keyId
        jws.algorithmHeaderValue = AlgorithmIdentifiers.RSA_USING_SHA256

        val token = jws.compactSerialization

        assertThrows(IllegalArgumentException::class.java) {
            verifier.verify(token)
        }
    }
}
