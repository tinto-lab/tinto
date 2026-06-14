package tinto.auth

import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.enterprise.context.ApplicationScoped
import org.eclipse.microprofile.config.inject.ConfigProperty
import org.jboss.logging.Logger
import org.jose4j.jws.AlgorithmIdentifiers
import org.jose4j.jws.JsonWebSignature
import org.jose4j.jwt.JwtClaims
import org.jose4j.jwt.NumericDate
import java.io.File
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64

@ApplicationScoped
class AppleRevocationService(
    @param:ConfigProperty(name = "tinto.auth.apple.client-id") private val clientId: String,
    @param:ConfigProperty(name = "tinto.auth.apple.team-id") private val teamId: java.util.Optional<String>,
    @param:ConfigProperty(name = "tinto.auth.apple.key-id") private val keyId: java.util.Optional<String>,
    @param:ConfigProperty(name = "tinto.auth.apple.private-key") private val privateKeyPem: java.util.Optional<String>
) {

    private val log = Logger.getLogger(AppleRevocationService::class.java)
    private val httpClient = HttpClient.newHttpClient()
    private val objectMapper = ObjectMapper()

    private fun loadPrivateKey(pemOrPath: String): PrivateKey {
        val file = File(pemOrPath)
        val pemContent = if (file.exists()) {
                file.readText()
            } else {
                Thread.currentThread().contextClassLoader.getResource(pemOrPath)?.readText()
                    ?: throw IllegalArgumentException("Private key file not found: $pemOrPath")
            }
        val cleanPem = pemContent
            .replace("-----BEGIN PRIVATE KEY-----", "")
            .replace("-----END PRIVATE KEY-----", "")
            .replace("\\s".toRegex(), "")
        val decoded = Base64.getDecoder().decode(cleanPem)
        val spec = PKCS8EncodedKeySpec(decoded)
        val kf = KeyFactory.getInstance("EC")
        return kf.generatePrivate(spec)
    }

    private fun generateClientSecret(): String {
        val team = teamId.orElse(null)
        val kid = keyId.orElse(null)
        val pk = privateKeyPem.orElse(null)
        if (team.isNullOrBlank() || kid.isNullOrBlank() || pk.isNullOrBlank()) {
            throw IllegalStateException("Apple credentials not fully configured")
        }
        val privateKey = loadPrivateKey(pk)
        val claims = JwtClaims().apply {
            issuer = team
            setAudience("https://appleid.apple.com")
            subject = clientId
            val now = System.currentTimeMillis() / 1000
            setIssuedAt(NumericDate.fromSeconds(now))
            setExpirationTime(NumericDate.fromSeconds(now + 300))
        }
        val jws = JsonWebSignature().apply {
            payload = claims.toJson()
            algorithmHeaderValue = AlgorithmIdentifiers.ECDSA_USING_P256_CURVE_AND_SHA256
            key = privateKey
            keyIdHeaderValue = kid
        }
        return jws.compactSerialization
    }

    suspend fun revokeToken(authorizationCode: String) {
        val team = teamId.orElse(null)
        val kid = keyId.orElse(null)
        val pk = privateKeyPem.orElse(null)
        if (team.isNullOrBlank() || kid.isNullOrBlank() || pk.isNullOrBlank()) {
            log.warn("Apple revocation configuration missing. Skipping token revocation.")
            return
        }

        try {
            val clientSecret = generateClientSecret()

            // 1. Exchange authorization code for refresh token
            val tokenParams = mapOf(
                "client_id" to clientId,
                "client_secret" to clientSecret,
                "code" to authorizationCode,
                "grant_type" to "authorization_code"
            )
            val tokenBody = tokenParams.entries.joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, StandardCharsets.UTF_8)}=${URLEncoder.encode(v, StandardCharsets.UTF_8)}"
            }
            val tokenRequest = HttpRequest.newBuilder()
                .uri(URI.create("https://appleid.apple.com/auth/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(tokenBody))
                .build()

            val tokenResponse = httpClient.send(tokenRequest, HttpResponse.BodyHandlers.ofString())
            if (tokenResponse.statusCode() != 200) {
                log.error("Failed to exchange Apple authorization code: Status ${tokenResponse.statusCode()}, Body: ${tokenResponse.body()}")
                return
            }

            val responseNode = objectMapper.readTree(tokenResponse.body())
            val refreshToken = responseNode.get("refresh_token")?.asText()
            if (refreshToken.isNullOrBlank()) {
                log.error("Apple token response missing refresh_token.")
                return
            }

            // 2. Revoke the refresh token
            val revokeParams = mapOf(
                "client_id" to clientId,
                "client_secret" to clientSecret,
                "token" to refreshToken,
                "token_type_hint" to "refresh_token"
            )
            val revokeBody = revokeParams.entries.joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, StandardCharsets.UTF_8)}=${URLEncoder.encode(v, StandardCharsets.UTF_8)}"
            }
            val revokeRequest = HttpRequest.newBuilder()
                .uri(URI.create("https://appleid.apple.com/auth/revoke"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(revokeBody))
                .build()

            val revokeResponse = httpClient.send(revokeRequest, HttpResponse.BodyHandlers.ofString())
            if (revokeResponse.statusCode() != 200) {
                log.error("Failed to revoke Apple token: Status ${revokeResponse.statusCode()}, Body: ${revokeResponse.body()}")
            } else {
                log.info("Successfully revoked Apple token for client_id: $clientId")
            }
        } catch (e: Exception) {
            log.error("Error during Apple token revocation: ${e.message}", e)
        }
    }
}
