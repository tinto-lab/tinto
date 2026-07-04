package com.tinto.android.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.tinto.android.Config
import com.tinto.android.core.ApiClient
import com.tinto.android.core.ApiClientProtocol
import com.tinto.android.core.ApiJson
import com.tinto.android.core.AuthTokenStore
import com.tinto.android.model.User
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class AuthenticationException(message: String) : Exception(message)
class AuthenticationCancelled : Exception("Authentication was cancelled")

/**
 * Port of the iOS `AuthenticationService`. Google Sign-In uses Credential
 * Manager (the modern replacement for the GoogleSignIn SDK); Apple Sign-In has
 * no first-class Android SDK and is intentionally not offered here — Apple
 * users can use email/password or Google on Android.
 */
interface AuthenticationServiceProtocol {
    suspend fun signInWithGoogle(activityContext: Context): SignInResult
    suspend fun register(email: String, password: String, name: String?): SignInResult
    suspend fun loginWithEmail(email: String, password: String): SignInResult
    suspend fun signOut(activityContext: Context?)
    suspend fun deleteAccount(userId: String)
}

data class SignInResult(val user: User, val isNewUser: Boolean)

class AuthenticationService(private val apiClient: ApiClientProtocol = ApiClient) : AuthenticationServiceProtocol {

    @Serializable
    private data class BackendAuthResponse(
        val token: String,
        val userId: String,
        val email: String,
        val name: String? = null,
        val roles: List<User.Role> = emptyList(),
        val isNewUser: Boolean,
    )

    val isGoogleSignInConfigured: Boolean get() = Config.googleWebClientId.isNotBlank()

    // MARK: Google Sign-In

    override suspend fun signInWithGoogle(activityContext: Context): SignInResult {
        if (!isGoogleSignInConfigured) throw AuthenticationException("Google Sign In not configured")

        val option = GetGoogleIdOption.Builder()
            .setServerClientId(Config.googleWebClientId)
            .setFilterByAuthorizedAccounts(false)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

        val credential = try {
            CredentialManager.create(activityContext)
                .getCredential(activityContext, request)
                .credential
        } catch (e: GetCredentialCancellationException) {
            throw AuthenticationCancelled()
        }

        if (credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            throw AuthenticationException("Unexpected credential type from Google")
        }
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        return backendLogin(provider = "google", idToken = idToken)
    }

    // MARK: Email / Password

    override suspend fun register(email: String, password: String, name: String?): SignInResult =
        emailAuth("/auth/register", buildMap {
            put("email", email)
            put("password", password)
            if (name != null) put("name", name)
        })

    override suspend fun loginWithEmail(email: String, password: String): SignInResult =
        emailAuth("/auth/login/email", mapOf("email" to email, "password" to password))

    private suspend fun emailAuth(path: String, body: Map<String, String>): SignInResult {
        val json = JsonObject(body.mapValues { JsonPrimitive(it.value) }).toString()
        val data = apiClient.post(ApiClient.url(path), json)
        return storeAndBuildResult(ApiJson.decodeFromString<BackendAuthResponse>(String(data)))
    }

    // MARK: OAuth exchange

    private suspend fun backendLogin(provider: String, idToken: String): SignInResult {
        val json = JsonObject(
            mapOf("provider" to JsonPrimitive(provider), "idToken" to JsonPrimitive(idToken))
        ).toString()
        val data = apiClient.post(ApiClient.url("/auth/login"), json)
        return storeAndBuildResult(ApiJson.decodeFromString<BackendAuthResponse>(String(data)))
    }

    private fun storeAndBuildResult(response: BackendAuthResponse): SignInResult {
        AuthTokenStore.token = response.token
        val user = User(
            id = response.userId,
            email = response.email,
            name = response.name,
            roles = response.roles,
        )
        return SignInResult(user = user, isNewUser = response.isNewUser)
    }

    // MARK: Account deletion / sign-out

    override suspend fun deleteAccount(userId: String) {
        apiClient.delete(ApiClient.url("/users/$userId"))
    }

    override suspend fun signOut(activityContext: Context?) {
        if (activityContext != null) {
            try {
                CredentialManager.create(activityContext)
                    .clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                // Best-effort: clearing provider state must not block local sign-out.
            }
        }
        AuthTokenStore.token = null
    }
}
