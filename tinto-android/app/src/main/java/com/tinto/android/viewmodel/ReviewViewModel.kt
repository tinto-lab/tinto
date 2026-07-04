package com.tinto.android.viewmodel

import androidx.lifecycle.ViewModel
import com.tinto.android.core.ApiClient
import com.tinto.android.core.ApiClientProtocol
import com.tinto.android.core.ApiJson
import com.tinto.android.model.Review
import com.tinto.android.model.ReviewSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Port of the iOS `ReviewViewModel`. */
class ReviewViewModel(
    private val apiClient: ApiClientProtocol = ApiClient,
) : ViewModel() {

    private val _reviews = MutableStateFlow<List<Review>>(emptyList())
    val reviews: StateFlow<List<Review>> = _reviews.asStateFlow()

    private val _summary = MutableStateFlow<ReviewSummary?>(null)
    val summary: StateFlow<ReviewSummary?> = _summary.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    suspend fun fetchSummary(cafeId: String) {
        try {
            val data = apiClient.get(ApiClient.url("/vendors/$cafeId/reviews/summary"))
            _summary.value = ApiJson.decodeFromString<ReviewSummary>(String(data))
        } catch (e: Exception) {
            // non-fatal: summary chip just won't show
        }
    }

    suspend fun fetchReviews(cafeId: String) {
        _isLoading.value = true
        _error.value = null
        try {
            val data = apiClient.get(ApiClient.url("/vendors/$cafeId/reviews"))
            _reviews.value = ApiJson.decodeFromString<List<Review>>(String(data))
        } catch (e: Exception) {
            _error.value = e.message
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun submitReview(cafeId: String, rating: Int, comment: String?): Boolean {
        _isSubmitting.value = true
        return try {
            val body = JsonObject(
                mapOf(
                    "rating" to JsonPrimitive(rating),
                    "comment" to (comment?.let { JsonPrimitive(it) } ?: JsonNull),
                )
            ).toString()
            apiClient.post(ApiClient.url("/vendors/$cafeId/reviews"), body)
            fetchReviews(cafeId)
            fetchSummary(cafeId)
            true
        } catch (e: Exception) {
            _error.value = e.message
            false
        } finally {
            _isSubmitting.value = false
        }
    }
}
