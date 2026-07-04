package com.tinto.android.viewmodel

import androidx.lifecycle.ViewModel
import com.tinto.android.core.ApiClient
import com.tinto.android.core.ApiClientProtocol
import com.tinto.android.core.ApiError
import com.tinto.android.core.ApiJson
import com.tinto.android.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Port of the iOS `ProfileViewModel`. */
class ProfileViewModel(
    private val apiClient: ApiClientProtocol = ApiClient,
) : ViewModel() {

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun clearError() {
        _error.value = null
    }

    suspend fun updateName(name: String, authViewModel: AuthenticationViewModel) {
        val user = authViewModel.currentUser.value ?: return
        val body = JsonObject(mapOf("name" to JsonPrimitive(name))).toString()
        _isLoading.value = true
        _error.value = null
        try {
            val data = apiClient.patch(ApiClient.url("/users/${user.id}"), body)
            authViewModel.updateUser(ApiJson.decodeFromString<User>(String(data)))
        } catch (e: ApiError) {
            if (e.statusCode == 404) authViewModel.signOut() else _error.value = e.message
        } catch (e: Exception) {
            _error.value = e.message
        } finally {
            _isLoading.value = false
        }
    }
}
