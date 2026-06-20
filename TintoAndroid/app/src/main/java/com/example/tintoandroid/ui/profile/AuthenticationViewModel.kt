package com.example.tintoandroid.ui.profile

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tintoandroid.data.model.User
import com.example.tintoandroid.data.network.AuthenticationService
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class AuthenticationViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("tinto_auth_prefs", Context.MODE_PRIVATE)
    private val authService = AuthenticationService()

    var currentUser by mutableStateOf<User?>(null)
        private set
    var isLoading by mutableStateOf(false)
    var errorMessage by mutableStateOf<String?>(null)
    var isNewUser by mutableStateOf(false)
    var activeRole by mutableStateOf<User.UserType?>(null)

    val isAuthenticated: Boolean
        get() = currentUser != null

    val loginProvider: String?
        get() = prefs.getString("loginProvider", null)

    init {
        loadSavedUser()
        loadActiveRole()
    }

    fun signInWithGoogle(idToken: String, name: String?) {
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            try {
                val result = authService.signInWithGoogle(idToken, name)
                currentUser = result.user
                isNewUser = result.isNewUser
                saveUser(result.user)
                prefs.edit().putString("loginProvider", "google").apply()
                if (activeRole == null || !result.user.userTypes.contains(activeRole!!)) {
                    activeRole = result.user.userTypes.firstOrNull()
                    saveActiveRole()
                }
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Google Sign In failed"
            } finally {
                isLoading = false
            }
        }
    }

    fun signOut() {
        authService.signOut()
        currentUser = null
        activeRole = null
        clearSavedUser()
        prefs.edit().remove("activeRole").remove("loginProvider").apply()
    }

    fun deleteAccount() {
        val user = currentUser ?: return
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            try {
                authService.deleteAccount(user.id)
                signOut()
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Delete account failed"
            } finally {
                isLoading = false
            }
        }
    }

    fun handleSessionExpiry() {
        signOut()
        errorMessage = "Your session has expired. Please sign in again."
    }

    fun updateUser(user: User) {
        currentUser = user
        saveUser(user)
        if (activeRole != null && !user.userTypes.contains(activeRole!!)) {
            activeRole = user.userTypes.firstOrNull()
            saveActiveRole()
        }
    }

    fun selectActiveRole(role: User.UserType) {
        activeRole = role
        saveActiveRole()
    }

    private fun saveUser(user: User) {
        val jsonString = Json.encodeToString(User.serializer(), user)
        prefs.edit().putString("currentUser", jsonString).apply()
    }

    private fun loadSavedUser() {
        val jsonString = prefs.getString("currentUser", null) ?: return
        try {
            currentUser = Json.decodeFromString(User.serializer(), jsonString)
        } catch (e: Exception) {
            clearSavedUser()
        }
    }

    private fun clearSavedUser() {
        prefs.edit().remove("currentUser").apply()
    }

    private fun saveActiveRole() {
        prefs.edit().putString("activeRole", activeRole?.name).apply()
    }

    private fun loadActiveRole() {
        val raw = prefs.getString("activeRole", null)
        activeRole = if (raw != null) {
            try {
                User.UserType.valueOf(raw)
            } catch (e: Exception) {
                currentUser?.userTypes?.firstOrNull()
            }
        } else {
            currentUser?.userTypes?.firstOrNull()
        }
    }
}
