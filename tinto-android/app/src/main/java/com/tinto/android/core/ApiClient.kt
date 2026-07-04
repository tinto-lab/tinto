package com.tinto.android.core

import com.tinto.android.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Port of the iOS `APIClient`: the single HTTP entry point. Injects the Bearer
 * token, surfaces the server's `message` on non-2xx as [ApiError], and clears
 * the stored token on a 401 so the app falls back to the signed-out state.
 * Never use OkHttp directly in a ViewModel — always go through this interface.
 */
interface ApiClientProtocol {
    suspend fun get(url: String): ByteArray
    suspend fun post(url: String, json: String? = null): ByteArray
    suspend fun patch(url: String, json: String): ByteArray
    suspend fun delete(url: String): ByteArray
    suspend fun postMultipart(url: String, fieldName: String, data: ByteArray, mimeType: String, fileName: String): ByteArray
    suspend fun patchMultipart(url: String, fieldName: String, data: ByteArray, mimeType: String, fileName: String): ByteArray
}

class ApiError(val statusCode: Int, override val message: String) : Exception(message)

object ApiClient : ApiClientProtocol {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json".toMediaType()

    fun url(path: String): String = "${Config.baseURL}$path"

    override suspend fun get(url: String): ByteArray =
        execute(Request.Builder().url(url).get())

    override suspend fun post(url: String, json: String?): ByteArray {
        val body: RequestBody = json?.toRequestBody(jsonMediaType)
            ?: ByteArray(0).toRequestBody(null)
        return execute(Request.Builder().url(url).post(body))
    }

    override suspend fun patch(url: String, json: String): ByteArray =
        execute(Request.Builder().url(url).patch(json.toRequestBody(jsonMediaType)))

    override suspend fun delete(url: String): ByteArray =
        execute(Request.Builder().url(url).delete())

    override suspend fun postMultipart(
        url: String, fieldName: String, data: ByteArray, mimeType: String, fileName: String,
    ): ByteArray = execute(Request.Builder().url(url).post(multipartBody(fieldName, data, mimeType, fileName)))

    override suspend fun patchMultipart(
        url: String, fieldName: String, data: ByteArray, mimeType: String, fileName: String,
    ): ByteArray = execute(Request.Builder().url(url).patch(multipartBody(fieldName, data, mimeType, fileName)))

    private fun multipartBody(fieldName: String, data: ByteArray, mimeType: String, fileName: String): MultipartBody =
        MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(fieldName, fileName, data.toRequestBody(mimeType.toMediaType()))
            .build()

    private suspend fun execute(builder: Request.Builder): ByteArray = withContext(Dispatchers.IO) {
        val token = AuthTokenStore.token
        if (token != null) builder.header("Authorization", "Bearer $token")
        val response = client.newCall(builder.build()).await()
        response.use {
            val bytes = it.body?.bytes() ?: ByteArray(0)
            if (it.code !in 200..299) {
                // A 401 on a request that carried a token means the token is expired
                // or revoked — clear it so the app falls back to the signed-out state.
                if (it.code == 401 && token != null) {
                    AuthTokenStore.token = null
                    throw ApiError(401, "Your session has expired. Please sign in again.")
                }
                throw ApiError(it.code, serverMessage(bytes) ?: "Request failed (${it.code})")
            }
            bytes
        }
    }

    private fun serverMessage(bytes: ByteArray): String? = try {
        Json.parseToJsonElement(String(bytes)).jsonObject["message"]?.jsonPrimitive?.content
    } catch (e: Exception) {
        null
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isCancelled) return
                cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) = cont.resume(response)
        })
        cont.invokeOnCancellation { cancel() }
    }
}
