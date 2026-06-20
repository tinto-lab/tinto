package com.example.tintoandroid.data.network

import android.content.Context
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Date

class AuthTokenStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("tinto_auth_prefs", Context.MODE_PRIVATE)

    var token: String? by mutableStateOf(prefs.getString("authToken", null))
        private set

    val tokenExpiresAt: Date?
        get() {
            val currentToken = token ?: return null
            val parts = currentToken.split(".")
            if (parts.size != 3) return null
            return try {
                val payloadB64 = parts[1]
                val decodedBytes = Base64.decode(
                    payloadB64,
                    Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
                )
                val jsonString = String(decodedBytes, Charsets.UTF_8)
                val jsonObject = Json.parseToJsonElement(jsonString).jsonObject
                val exp = jsonObject["exp"]?.jsonPrimitive?.content?.toLong() ?: return null
                Date(exp * 1000)
            } catch (e: Exception) {
                null
            }
        }

    fun setAuthToken(newToken: String?) {
        token = newToken
        if (newToken != null) {
            prefs.edit().putString("authToken", newToken).apply()
        } else {
            prefs.edit().remove("authToken").apply()
        }
    }

    companion object {
        @Volatile
        private var instance: AuthTokenStore? = null

        fun initialize(context: Context): AuthTokenStore {
            return instance ?: synchronized(this) {
                instance ?: AuthTokenStore(context.applicationContext).also { instance = it }
            }
        }

        fun getInstance(): AuthTokenStore {
            return instance ?: throw IllegalStateException("AuthTokenStore must be initialized with context first.")
        }
    }
}
