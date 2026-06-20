package com.example.tintoandroid.ui.profile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tintoandroid.data.model.User
import com.example.tintoandroid.data.network.APIClient
import com.example.tintoandroid.data.network.Config
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class ProfileViewModel(
    private val apiClient: APIClient = APIClient.getInstance()
) : ViewModel() {
    var isLoading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    @Serializable
    private data class RoleBody(val role: String)

    fun addRole(role: User.UserType, authViewModel: AuthenticationViewModel) {
        val user = authViewModel.currentUser ?: return
        val url = "${Config.baseURL}/users/${user.id}/roles"
        val body = Json.encodeToString(RoleBody.serializer(), RoleBody(role.name))

        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                val data = apiClient.post(url, body)
                val updatedUser = Json.decodeFromString(User.serializer(), String(data, Charsets.UTF_8))
                authViewModel.updateUser(updatedUser)
                authViewModel.selectActiveRole(role)
            } catch (e: APIClient.APIError) {
                if (e.statusCode == 404) {
                    authViewModel.signOut()
                } else {
                    error = e.localizedMessage
                }
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Failed to add role"
            } finally {
                isLoading = false
            }
        }
    }
}
