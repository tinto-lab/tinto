package com.example.tintoandroid.data.network

import com.example.tintoandroid.data.model.User
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

class AuthenticationService(
    private val apiClient: APIClient = APIClient.getInstance(),
    private val tokenStore: AuthTokenStore = AuthTokenStore.getInstance()
) {
    data class SignInResult(
        val user: User,
        val isNewUser: Boolean
    )

    @Serializable
    private data class LoginBody(
        val provider: String,
        val idToken: String,
        val name: String? = null
    )

    @Serializable
    private data class BackendAuthResponse(
        val token: String,
        val userId: String,
        val email: String,
        val userTypes: List<User.UserType>,
        val isNewUser: Boolean
    )

    suspend fun signInWithGoogle(idToken: String, name: String?): SignInResult {
        val body = Json.encodeToString(LoginBody.serializer(), LoginBody("google", idToken, name))
        val responseBytes = apiClient.post("${Config.baseURL}/auth/login", body)
        val authResponse = Json.decodeFromString(
            BackendAuthResponse.serializer(),
            String(responseBytes, Charsets.UTF_8)
        )

        tokenStore.setAuthToken(authResponse.token)

        val user = User(
            id = UUID.fromString(authResponse.userId),
            name = name ?: "Google User",
            email = authResponse.email,
            userTypes = authResponse.userTypes
        )
        return SignInResult(user, authResponse.isNewUser)
    }

    suspend fun deleteAccount(userId: UUID) {
        apiClient.delete("${Config.baseURL}/users/$userId")
    }

    fun signOut() {
        tokenStore.setAuthToken(null)
    }
}
