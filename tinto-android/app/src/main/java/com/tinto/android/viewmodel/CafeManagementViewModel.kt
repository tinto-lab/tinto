package com.tinto.android.viewmodel

import androidx.lifecycle.ViewModel
import com.tinto.android.core.ApiClient
import com.tinto.android.core.ApiClientProtocol
import com.tinto.android.core.ApiJson
import com.tinto.android.model.Cafe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Port of the iOS `CafeManagementViewModel`: owned cafes for the My Cafes tab. */
class CafeManagementViewModel(
    private val apiClient: ApiClientProtocol = ApiClient,
) : ViewModel() {

    private val _cafes = MutableStateFlow<List<Cafe>>(emptyList())
    val cafes: StateFlow<List<Cafe>> = _cafes.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    suspend fun load() {
        _isLoading.value = true
        _error.value = null
        try {
            val data = apiClient.get(ApiClient.url("/vendors/mine"))
            _cafes.value = ApiJson.decodeFromString<List<Cafe>>(String(data))
        } catch (e: Exception) {
            _error.value = e.message
        } finally {
            _isLoading.value = false
        }
    }
}
