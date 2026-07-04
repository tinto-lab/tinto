package com.tinto.android.checkin

import android.util.Base64
import com.tinto.android.core.ApiClient
import com.tinto.android.core.ApiClientProtocol
import com.tinto.android.core.ApiError
import com.tinto.android.core.ApiJson
import com.tinto.android.model.Cafe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

/** Port of the iOS `CheckInError`. */
sealed class CheckInException(message: String) : Exception(message) {
    class InvalidToken : CheckInException("The QR code does not contain a valid token.")
    class InvalidSignature : CheckInException("QR code signature is invalid.")
    class StaleStaticQr : CheckInException("This QR code is no longer valid. Please ask the barista for the current code.")
    class CheckInCooldown : CheckInException("You've already checked in recently. Please wait before trying again.")
    class Server(message: String) : CheckInException(message)
    class Failed : CheckInException("Check-in failed. Please try again.")
}

/**
 * Port of the iOS ScanView JWT helpers: decode + verify the RS256 QR JWT
 * against the embedded Tinto public key, then POST /check-in.
 */
object CheckInService {

    // PKCS#1 RSA public key — same key embedded in the iOS ScanView.
    private const val PKCS1_B64 =
        "MIIBCgKCAQEAzVzkgAkc9RjSHYnV8Tbxw1ErDwwb6M33H/QulcjMIoakTZYdOcvN" +
        "GDSsG/Lf7YNjb0aLVOyQ5rRYUpTZFvCanNKDaZNxbA36U13JPu8C+WgGG/OHwedW" +
        "heXrbu+e5BwZNm3kIEBDREQI4mLh15e89UUZdKANkHF/OZEYIKAGAK4DySVQX5zj" +
        "fsPZlId3hiJ9ncXURxkB5f4YIkuGR2KUPfLe3jBrTW0WzEPA7UfB4eYrVj2zHLMY" +
        "pwhf0tqT++tASU8SoY/KO87oTF8HO0zYTMh0wyYSGU3mqb4Y+yV+Mz7E1qvfMkRQ" +
        "DUAuKFha0RqLIgE0o/0jz0ZptQu/wwdRwwIDAQAB"

    // DER prefix that wraps a 2048-bit/e=65537 PKCS#1 RSAPublicKey into
    // SubjectPublicKeyInfo, which is what X509EncodedKeySpec expects.
    private val SPKI_PREFIX = byteArrayOf(
        0x30, 0x82.toByte(), 0x01, 0x22, 0x30, 0x0d, 0x06, 0x09,
        0x2a, 0x86.toByte(), 0x48, 0x86.toByte(), 0xf7.toByte(), 0x0d, 0x01, 0x01,
        0x01, 0x05, 0x00, 0x03, 0x82.toByte(), 0x01, 0x0f, 0x00,
    )

    private val publicKey: PublicKey by lazy {
        val pkcs1 = Base64.decode(PKCS1_B64, Base64.DEFAULT)
        val spki = SPKI_PREFIX + pkcs1
        KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(spki))
    }

    fun decodeCafeName(jwt: String): String? = decodePayload(jwt)?.get("cafeName")?.jsonPrimitive?.content

    fun decodeCafeId(jwt: String): String? = decodePayload(jwt)?.get("cafeId")?.jsonPrimitive?.content

    private fun decodePayload(jwt: String): JsonObject? {
        val parts = jwt.split(".")
        if (parts.size != 3) return null
        return try {
            val payload = String(Base64.decode(parts[1], Base64.URL_SAFE))
            Json.parseToJsonElement(payload).jsonObject
        } catch (e: Exception) {
            null
        }
    }

    /** Verifies the RS256 signature over "header.payload" and returns the payload. */
    fun verifyAndDecodeJwt(jwt: String): JsonObject {
        val parts = jwt.split(".")
        if (parts.size != 3) throw CheckInException.InvalidToken()
        val payload = decodePayload(jwt) ?: throw CheckInException.InvalidToken()

        val signatureBytes = try {
            Base64.decode(parts[2], Base64.URL_SAFE)
        } catch (e: Exception) {
            throw CheckInException.InvalidToken()
        }

        val verified = try {
            Signature.getInstance("SHA256withRSA").run {
                initVerify(publicKey)
                update("${parts[0]}.${parts[1]}".toByteArray())
                verify(signatureBytes)
            }
        } catch (e: Exception) {
            false
        }
        if (!verified) throw CheckInException.InvalidSignature()
        return payload
    }

    suspend fun postCheckIn(token: String, apiClient: ApiClientProtocol = ApiClient) {
        val body = JsonObject(mapOf("qrToken" to JsonPrimitive(token))).toString()
        try {
            apiClient.post(ApiClient.url("/check-in"), body)
        } catch (e: ApiError) {
            throw when (e.statusCode) {
                410 -> CheckInException.StaleStaticQr()
                429 -> CheckInException.CheckInCooldown()
                else -> CheckInException.Server(e.message)
            }
        }
    }

    suspend fun fetchCafe(cafeId: String?, apiClient: ApiClientProtocol = ApiClient): Cafe {
        if (cafeId.isNullOrBlank()) throw CheckInException.InvalidToken()
        return try {
            val data = apiClient.get(ApiClient.url("/vendors/$cafeId"))
            ApiJson.decodeFromString<Cafe>(String(data))
        } catch (e: Exception) {
            throw CheckInException.Failed()
        }
    }
}
