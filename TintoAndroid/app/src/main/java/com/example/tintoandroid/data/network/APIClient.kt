package com.example.tintoandroid.data.network

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.android.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.*

class APIClient private constructor() {

    class APIError(val statusCode: Int, override val message: String) : Exception(message)

    val client = HttpClient(Android) {
        install(ContentNegotiation) {
            json(Json {
                prettyPrint = true
                isLenient = true
                ignoreUnknownKeys = true
                coerceInputValues = true
            })
        }

        defaultRequest {
            val token = AuthTokenStore.getInstance().token
            if (token != null) {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        }
    }

    suspend fun get(urlString: String): ByteArray {
        return execute {
            client.get(urlString)
        }
    }

    suspend fun post(urlString: String, jsonBody: String? = null): ByteArray {
        return execute {
            client.post(urlString) {
                if (jsonBody != null) {
                    contentType(ContentType.Application.Json)
                    setBody(jsonBody)
                }
            }
        }
    }

    suspend fun patch(urlString: String, jsonBody: String): ByteArray {
        return execute {
            client.patch(urlString) {
                contentType(ContentType.Application.Json)
                setBody(jsonBody)
            }
        }
    }

    suspend fun delete(urlString: String): ByteArray {
        return execute {
            client.delete(urlString)
        }
    }

    suspend fun postMultipart(
        urlString: String,
        fieldName: String,
        fileData: ByteArray,
        mimeType: String,
        fileName: String
    ): ByteArray {
        return execute {
            client.submitFormWithBinaryData(
                url = urlString,
                formData = formData {
                    append(fieldName, fileData, Headers.build {
                        append(HttpHeaders.ContentType, mimeType)
                        append(HttpHeaders.ContentDisposition, "filename=\"$fileName\"")
                    })
                }
            )
        }
    }

    suspend fun patchMultipart(
        urlString: String,
        fieldName: String,
        fileData: ByteArray,
        mimeType: String,
        fileName: String
    ): ByteArray {
        return execute {
            client.patch(urlString) {
                setBody(MultiPartFormDataContent(formData {
                    append(fieldName, fileData, Headers.build {
                        append(HttpHeaders.ContentType, mimeType)
                        append(HttpHeaders.ContentDisposition, "filename=\"$fileName\"")
                    })
                }))
            }
        }
    }

    private suspend fun execute(requestBlock: suspend () -> HttpResponse): ByteArray {
        try {
            val response = requestBlock()
            val statusCode = response.status.value
            val responseBodyBytes = response.body<ByteArray>()

            if (statusCode !in 200..299) {
                val token = AuthTokenStore.getInstance().token
                if (statusCode == 401 && token != null) {
                    AuthTokenStore.getInstance().setAuthToken(null)
                    throw APIError(401, "Your session has expired. Please sign in again.")
                }

                val message = try {
                    val jsonString = String(responseBodyBytes, Charsets.UTF_8)
                    val errorObj = Json.parseToJsonElement(jsonString).jsonObject
                    errorObj["message"]?.jsonPrimitive?.content ?: response.status.description
                } catch (e: Exception) {
                    response.status.description
                }
                throw APIError(statusCode, message)
            }
            return responseBodyBytes
        } catch (e: APIError) {
            throw e
        } catch (e: Exception) {
            throw Exception(e.localizedMessage ?: "Network error occurred")
        }
    }

    companion object {
        @Volatile
        private var instance: APIClient? = null

        fun getInstance(): APIClient {
            return instance ?: synchronized(this) {
                instance ?: APIClient().also { instance = it }
            }
        }
    }
}
