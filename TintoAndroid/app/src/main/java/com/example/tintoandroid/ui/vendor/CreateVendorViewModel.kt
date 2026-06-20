package com.example.tintoandroid.ui.vendor

import android.annotation.SuppressLint
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tintoandroid.data.model.Vendor
import com.example.tintoandroid.data.network.APIClient
import com.example.tintoandroid.data.network.Config
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

enum class LocationStatus { idle, requesting, granted, denied }

class CreateVendorViewModel(
    application: Application,
    private val existingVendor: Vendor? = null,
    private val apiClient: APIClient = APIClient.getInstance()
) : AndroidViewModel(application) {
    var name by mutableStateOf("")
    var address by mutableStateOf("")
    var country by mutableStateOf("")
    var email by mutableStateOf("")
    var phoneNumber by mutableStateOf("")
    var instagramUrl by mutableStateOf("")

    var latitude by mutableStateOf<Double?>(null)
    var longitude by mutableStateOf<Double?>(null)
    var locationStatus by mutableStateOf(LocationStatus.idle)

    var isSaving by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    val nameIsValid: Boolean
        get() = name.trim().isNotEmpty()

    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(application)

    init {
        if (existingVendor != null) {
            name = existingVendor.name
            address = existingVendor.address ?: ""
            country = existingVendor.country ?: ""
            email = existingVendor.email ?: ""
            phoneNumber = existingVendor.phoneNumber ?: ""
            instagramUrl = existingVendor.instagramUrl ?: ""
            if (existingVendor.latitude != null && existingVendor.longitude != null) {
                latitude = existingVendor.latitude
                longitude = existingVendor.longitude
                locationStatus = LocationStatus.granted
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun requestLocation() {
        locationStatus = LocationStatus.requesting
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    latitude = loc.latitude
                    longitude = loc.longitude
                    locationStatus = LocationStatus.granted
                } else {
                    locationStatus = LocationStatus.denied
                }
            }
            .addOnFailureListener {
                locationStatus = LocationStatus.denied
            }
    }

    @Serializable
    private data class VendorBody(
        val name: String,
        val address: String? = null,
        val country: String? = null,
        val email: String? = null,
        val phoneNumber: String? = null,
        val instagramUrl: String? = null,
        val latitude: Double? = null,
        val longitude: Double? = null
    )

    fun createVendor(onSuccess: (Vendor) -> Unit) {
        viewModelScope.launch {
            isSaving = true
            error = null
            try {
                val body = Json.encodeToString(
                    VendorBody.serializer(),
                    VendorBody(
                        name = name.trim(),
                        address = address.ifEmpty { null },
                        country = country.ifEmpty { null },
                        email = email.ifEmpty { null },
                        phoneNumber = phoneNumber.ifEmpty { null },
                        instagramUrl = instagramUrl.ifEmpty { null },
                        latitude = latitude,
                        longitude = longitude
                    )
                )
                val data = apiClient.post("${Config.baseURL}/vendors", body)
                val created = Json.decodeFromString(Vendor.serializer(), String(data, Charsets.UTF_8))
                onSuccess(created)
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Failed to create venue"
            } finally {
                isSaving = false
            }
        }
    }

    fun updateVendor(id: UUID, onSuccess: (Vendor) -> Unit) {
        viewModelScope.launch {
            isSaving = true
            error = null
            try {
                val body = Json.encodeToString(
                    VendorBody.serializer(),
                    VendorBody(
                        name = name.trim(),
                        address = address.ifEmpty { null },
                        country = country.ifEmpty { null },
                        email = email.ifEmpty { null },
                        phoneNumber = phoneNumber.ifEmpty { null },
                        instagramUrl = instagramUrl.ifEmpty { null },
                        latitude = latitude,
                        longitude = longitude
                    )
                )
                val data = apiClient.patch("${Config.baseURL}/vendors/$id", body)
                val updated = Json.decodeFromString(Vendor.serializer(), String(data, Charsets.UTF_8))
                onSuccess(updated)
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Failed to update venue"
            } finally {
                isSaving = false
            }
        }
    }
}
