package com.tinto.android.viewmodel

import android.annotation.SuppressLint
import android.content.Context
import androidx.lifecycle.ViewModel
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.tinto.android.core.ApiClient
import com.tinto.android.core.ApiClientProtocol
import com.tinto.android.core.ApiJson
import com.tinto.android.model.Cafe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

enum class LocationStatus { IDLE, REQUESTING, GRANTED, DENIED }

/**
 * Port of the iOS `CreateCafeViewModel`. Location comes from the fused location
 * provider; the runtime permission is requested by the screen before calling
 * [fetchLocation].
 */
class CreateCafeViewModel(
    existingCafe: Cafe? = null,
    private val apiClient: ApiClientProtocol = ApiClient,
) : ViewModel() {

    val name = MutableStateFlow(existingCafe?.name ?: "")
    val address = MutableStateFlow(existingCafe?.address ?: "")
    val country = MutableStateFlow(existingCafe?.country ?: "")
    val email = MutableStateFlow(existingCafe?.email ?: "")
    val phoneNumber = MutableStateFlow(existingCafe?.phoneNumber ?: "")
    val instagramUrl = MutableStateFlow(existingCafe?.instagramUrl ?: "")

    private val _latitude = MutableStateFlow(existingCafe?.location?.latitude)
    val latitude: StateFlow<Double?> = _latitude.asStateFlow()

    private val _longitude = MutableStateFlow(existingCafe?.location?.longitude)
    val longitude: StateFlow<Double?> = _longitude.asStateFlow()

    private val _locationStatus = MutableStateFlow(
        if (existingCafe != null) LocationStatus.GRANTED else LocationStatus.IDLE
    )
    val locationStatus: StateFlow<LocationStatus> = _locationStatus.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    val nameIsValid: Boolean get() = name.value.trim().isNotEmpty()

    fun clearError() {
        _error.value = null
    }

    fun onPermissionDenied() {
        _locationStatus.value = LocationStatus.DENIED
    }

    fun onRequestingLocation() {
        _locationStatus.value = LocationStatus.REQUESTING
    }

    /** Call only after ACCESS_FINE_LOCATION (or COARSE) has been granted. */
    @SuppressLint("MissingPermission")
    fun fetchLocation(context: Context) {
        _locationStatus.value = LocationStatus.REQUESTING
        LocationServices.getFusedLocationProviderClient(context)
            .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
            .addOnSuccessListener { location ->
                if (location != null) {
                    _latitude.value = location.latitude
                    _longitude.value = location.longitude
                    _locationStatus.value = LocationStatus.GRANTED
                } else {
                    _locationStatus.value = LocationStatus.DENIED
                }
            }
            .addOnFailureListener { _locationStatus.value = LocationStatus.DENIED }
    }

    suspend fun createCafe(): Cafe? = save { body ->
        apiClient.post(ApiClient.url("/vendors"), body)
    }

    suspend fun updateCafe(id: String): Cafe? = save { body ->
        apiClient.patch(ApiClient.url("/vendors/$id"), body)
    }

    private suspend fun save(request: suspend (String) -> ByteArray): Cafe? {
        val lat = _latitude.value ?: return null
        val lon = _longitude.value ?: return null
        val fields = buildMap {
            put("name", JsonPrimitive(name.value.trim()))
            put("address", JsonPrimitive(address.value))
            put("country", JsonPrimitive(country.value))
            put("latitude", JsonPrimitive(lat))
            put("longitude", JsonPrimitive(lon))
            if (email.value.isNotEmpty()) put("email", JsonPrimitive(email.value))
            if (phoneNumber.value.isNotEmpty()) put("phoneNumber", JsonPrimitive(phoneNumber.value))
            if (instagramUrl.value.isNotEmpty()) put("instagramUrl", JsonPrimitive(instagramUrl.value))
        }
        _isSaving.value = true
        _error.value = null
        return try {
            val data = request(JsonObject(fields).toString())
            ApiJson.decodeFromString<Cafe>(String(data))
        } catch (e: Exception) {
            _error.value = e.message
            null
        } finally {
            _isSaving.value = false
        }
    }
}
