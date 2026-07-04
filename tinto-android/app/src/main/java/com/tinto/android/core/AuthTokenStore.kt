package com.tinto.android.core

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.doubleOrNull

/**
 * Port of the iOS `AuthTokenStore`: an observable JWT store backed by
 * SharedPreferences. Views observe [tokenFlow]; writes persist immediately.
 */
object AuthTokenStore {
    private const val KEY = "authToken"

    private val _tokenFlow = MutableStateFlow<String?>(null)
    val tokenFlow: StateFlow<String?> get() = _tokenFlow

    var token: String?
        get() = _tokenFlow.value
        set(value) {
            _tokenFlow.value = value
            Prefs.putString(KEY, value)
        }

    fun init(context: Context) {
        _tokenFlow.value = Prefs.getString(KEY)
    }

    /**
     * Decoded `exp` claim (epoch millis) of the stored JWT; null when there is no
     * token or it can't be parsed — the 401 handling remains the backstop then.
     */
    val tokenExpiresAtMillis: Long?
        get() {
            val t = token ?: return null
            val parts = t.split(".")
            if (parts.size != 3) return null
            return try {
                val payload = String(Base64.decode(parts[1], Base64.URL_SAFE))
                val exp = Json.parseToJsonElement(payload).jsonObject["exp"]
                    ?.jsonPrimitive?.doubleOrNull ?: return null
                (exp * 1000).toLong()
            } catch (e: Exception) {
                null
            }
        }
}
