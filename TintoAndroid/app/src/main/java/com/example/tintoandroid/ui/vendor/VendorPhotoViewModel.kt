package com.example.tintoandroid.ui.vendor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tintoandroid.data.model.VendorPhoto
import com.example.tintoandroid.data.network.APIClient
import com.example.tintoandroid.data.network.Config
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID

class VendorPhotoViewModel(
    private val vendorId: UUID,
    private val apiClient: APIClient = APIClient.getInstance()
) : ViewModel() {
    val photos = mutableStateListOf<VendorPhoto>()
    var isLoading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    fun load() {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                val url = "${Config.baseURL}/vendors/$vendorId/photos"
                val data = apiClient.get(url)
                val loadedPhotos = Json.decodeFromString(
                    kotlinx.serialization.serializer<List<VendorPhoto>>(),
                    String(data, Charsets.UTF_8)
                )
                photos.clear()
                photos.addAll(loadedPhotos)
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Failed to load photos"
            } finally {
                isLoading = false
            }
        }
    }

    fun upload(imageData: ByteArray, mimeType: String) {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                val url = "${Config.baseURL}/vendors/$vendorId/photos"
                val data = apiClient.postMultipart(url, "photo", imageData, mimeType, "photo.jpg")
                val photo = Json.decodeFromString(VendorPhoto.serializer(), String(data, Charsets.UTF_8))
                photos.add(photo)
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Failed to upload photo"
            } finally {
                isLoading = false
            }
        }
    }

    fun replace(photoId: UUID, imageData: ByteArray, mimeType: String) {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                val url = "${Config.baseURL}/vendors/$vendorId/photos/$photoId"
                val data = apiClient.patchMultipart(url, "photo", imageData, mimeType, "photo.jpg")
                val updated = Json.decodeFromString(VendorPhoto.serializer(), String(data, Charsets.UTF_8))
                val idx = photos.indexOfFirst { it.id == photoId }
                if (idx != -1) {
                    photos[idx] = updated
                }
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Failed to replace photo"
            } finally {
                isLoading = false
            }
        }
    }

    fun delete(photoId: UUID) {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                val url = "${Config.baseURL}/vendors/$vendorId/photos/$photoId"
                apiClient.delete(url)
                photos.removeAll { it.id == photoId }
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Failed to delete photo"
            } finally {
                isLoading = false
            }
        }
    }
}
