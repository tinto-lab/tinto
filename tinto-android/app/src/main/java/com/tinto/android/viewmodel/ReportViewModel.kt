package com.tinto.android.viewmodel

import androidx.lifecycle.ViewModel
import com.tinto.android.core.ApiClient
import com.tinto.android.core.ApiClientProtocol
import com.tinto.android.model.ReportReason
import com.tinto.android.model.ReportableType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Port of the iOS `ReportViewModel`. A single report hides the content pending moderation. */
class ReportViewModel(
    private val apiClient: ApiClientProtocol = ApiClient,
) : ViewModel() {

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    suspend fun submit(type: ReportableType, contentId: String, reason: ReportReason, details: String?): Boolean {
        val trimmed = details?.trim()
        val fields = buildMap {
            put("contentType", JsonPrimitive(type.name))
            put("contentId", JsonPrimitive(contentId))
            put("reason", JsonPrimitive(reason.name))
            if (!trimmed.isNullOrEmpty()) put("details", JsonPrimitive(trimmed))
        }
        _isSubmitting.value = true
        _error.value = null
        return try {
            apiClient.post(ApiClient.url("/reports"), JsonObject(fields).toString())
            true
        } catch (e: Exception) {
            _error.value = e.message
            false
        } finally {
            _isSubmitting.value = false
        }
    }
}
