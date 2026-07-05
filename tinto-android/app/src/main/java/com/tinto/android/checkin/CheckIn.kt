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

sealed class CheckInException(message: String) : Exception(message) {
    class InvalidToken : CheckInException("The QR code does not contain a valid token.")
    class StaleStaticQr : CheckInException("This QR code is no longer valid. Please ask the barista for the current code.")
    class CheckInCooldown : CheckInException("You've already checked in recently. Please wait before trying again.")
    class Server(message: String) : CheckInException(message)
    class Failed : CheckInException("Check-in failed. Please try again.")
}

object CheckInService {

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

    /** Decodes the JWT payload without verifying the signature; the backend is the authority. */
    fun decodeJwt(jwt: String): JsonObject {
        return decodePayload(jwt) ?: throw CheckInException.InvalidToken()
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
