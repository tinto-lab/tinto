package com.tinto.android.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tinto.android.auth.AuthenticationCancelled
import com.tinto.android.auth.AuthenticationService
import com.tinto.android.auth.AuthenticationServiceProtocol
import com.tinto.android.auth.SignInResult
import com.tinto.android.core.ApiClient
import com.tinto.android.core.ApiError
import com.tinto.android.core.ApiJson
import com.tinto.android.core.Prefs
import com.tinto.android.model.User
import com.tinto.android.model.UserMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Port of the iOS `AuthenticationViewModel`. */
class AuthenticationViewModel(
    private val authService: AuthenticationServiceProtocol = AuthenticationService(),
) : ViewModel() {

    private val userDefaultsKey = "currentUser"
    private val activeModeKey = "activeMode"
    private val loginProviderKey = "loginProvider"

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _activeMode = MutableStateFlow<UserMode?>(null)
    val activeMode: StateFlow<UserMode?> = _activeMode.asStateFlow()

    var isNewUser = false
        private set

    val isAuthenticated: Boolean get() = _currentUser.value != null
    val needsNameSetup: Boolean get() = isAuthenticated && _currentUser.value?.name == null
    val loginProvider: String? get() = Prefs.getString(loginProviderKey)

    init {
        loadSavedUser()
        loadActiveMode()
    }

    fun clearError() {
        _errorMessage.value = null
    }

    // MARK: Sign In / Sign Up

    suspend fun signInWithGoogle(activityContext: Context) {
        _isLoading.value = true
        _errorMessage.value = null
        try {
            applySignIn(authService.signInWithGoogle(activityContext), provider = "google")
        } catch (e: AuthenticationCancelled) {
            // Ignore cancellation
        } catch (e: Exception) {
            _errorMessage.value = e.message ?: "Sign in failed. Please try again."
        }
        _isLoading.value = false
    }

    suspend fun signUpWithEmail(email: String, password: String, name: String?) =
        emailAuth { authService.register(email, password, name) }

    suspend fun signInWithEmail(email: String, password: String) =
        emailAuth { authService.loginWithEmail(email, password) }

    private suspend fun emailAuth(action: suspend () -> SignInResult) {
        _isLoading.value = true
        _errorMessage.value = null
        try {
            applySignIn(action(), provider = "email")
        } catch (e: Exception) {
            _errorMessage.value = e.message ?: "Sign in failed. Please try again."
        }
        _isLoading.value = false
    }

    private fun applySignIn(result: SignInResult, provider: String) {
        _currentUser.value = result.user
        isNewUser = result.isNewUser
        saveUser(result.user)
        Prefs.putString(loginProviderKey, provider)
        if (_activeMode.value == null || (_activeMode.value == UserMode.BUSINESS && !result.user.isBusiness)) {
            _activeMode.value = UserMode.CUSTOMER
            saveActiveMode()
        }
    }

    // MARK: Sign Out

    fun signOut(activityContext: Context? = null) {
        viewModelScope.launch { authService.signOut(activityContext) }
        _currentUser.value = null
        _activeMode.value = null
        Prefs.remove(userDefaultsKey)
        Prefs.remove(activeModeKey)
        Prefs.remove(loginProviderKey)
    }

    // MARK: Account Deletion

    suspend fun deleteAccount(activityContext: Context?): Boolean {
        val user = _currentUser.value ?: return false
        _isLoading.value = true
        _errorMessage.value = null
        return try {
            authService.deleteAccount(user.id)
            signOut(activityContext)
            _isLoading.value = false
            true
        } catch (e: Exception) {
            _errorMessage.value = e.message
            _isLoading.value = false
            false
        }
    }

    // MARK: Session Expiry

    fun handleSessionExpiry() {
        signOut()
        _errorMessage.value = "Your session has expired. Please sign in again."
    }

    // MARK: User Updates

    suspend fun refreshCurrentUser() {
        val user = _currentUser.value ?: return
        try {
            val data = ApiClient.get(ApiClient.url("/users/${user.id}"))
            updateUser(ApiJson.decodeFromString<User>(String(data)))
        } catch (e: Exception) {
            // Non-fatal; keep the cached user.
        }
    }

    fun updateUser(user: User) {
        _currentUser.value = user
        saveUser(user)
        if (_activeMode.value == UserMode.BUSINESS && !user.isBusiness) {
            _activeMode.value = UserMode.CUSTOMER
            saveActiveMode()
        }
    }

    fun setActiveMode(mode: UserMode) {
        _activeMode.value = mode
        saveActiveMode()
    }

    // MARK: Persistence

    private fun saveUser(user: User) =
        Prefs.putString(userDefaultsKey, ApiJson.encodeToString(User.serializer(), user))

    private fun loadSavedUser() {
        val raw = Prefs.getString(userDefaultsKey) ?: return
        _currentUser.value = try {
            ApiJson.decodeFromString<User>(raw)
        } catch (e: Exception) {
            null
        }
    }

    private fun saveActiveMode() = Prefs.putString(activeModeKey, _activeMode.value?.name)

    private fun loadActiveMode() {
        val raw = Prefs.getString(activeModeKey)
        _activeMode.value = raw?.let { runCatching { UserMode.valueOf(it) }.getOrNull() } ?: UserMode.CUSTOMER
    }
}
