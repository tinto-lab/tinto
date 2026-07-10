package com.tinto.android.viewmodel

import androidx.lifecycle.ViewModel
import com.tinto.android.core.ApiClient
import com.tinto.android.core.ApiClientProtocol
import com.tinto.android.core.ApiJson
import com.tinto.android.model.CafePhoto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Port of the iOS `CafePhotoViewModel`. */
class CafePhotoViewModel(
    private val cafeId: String,
    private val apiClient: ApiClientProtocol = ApiClient,
) : ViewModel() {

    private val _photos = MutableStateFlow<List<CafePhoto>>(emptyList())
    val photos: StateFlow<List<CafePhoto>> = _photos.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun setError(message: String?) {
        _error.value = message
    }

    suspend fun load() {
        _isLoading.value = true
        try {
            val data = apiClient.get(ApiClient.url("/vendors/$cafeId/photos"))
            _photos.value = ApiJson.decodeFromString<List<CafePhoto>>(String(data))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _error.value = e.message
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun upload(imageData: ByteArray, mimeType: String) {
        try {
            val data = apiClient.postMultipart(
                ApiClient.url("/vendors/$cafeId/photos"),
                fieldName = "photo", data = imageData, mimeType = mimeType, fileName = "photo.jpg",
            )
            _photos.value = _photos.value + ApiJson.decodeFromString<CafePhoto>(String(data))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _error.value = e.message
        }
    }

    suspend fun replace(photoId: String, imageData: ByteArray, mimeType: String) {
        try {
            val data = apiClient.patchMultipart(
                ApiClient.url("/vendors/$cafeId/photos/$photoId"),
                fieldName = "photo", data = imageData, mimeType = mimeType, fileName = "photo.jpg",
            )
            val updated = ApiJson.decodeFromString<CafePhoto>(String(data))
            _photos.value = _photos.value.map { if (it.id == photoId) updated else it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _error.value = e.message
        }
    }

    suspend fun delete(photoId: String) {
        try {
            apiClient.delete(ApiClient.url("/vendors/$cafeId/photos/$photoId"))
            _photos.value = _photos.value.filterNot { it.id == photoId }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _error.value = e.message
        }
    }
}
