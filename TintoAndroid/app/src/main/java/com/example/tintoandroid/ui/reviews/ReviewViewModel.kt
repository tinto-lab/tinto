package com.example.tintoandroid.ui.reviews

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tintoandroid.data.model.Review
import com.example.tintoandroid.data.model.ReviewSummary
import com.example.tintoandroid.data.network.APIClient
import com.example.tintoandroid.data.network.Config
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

class ReviewViewModel(
    private val apiClient: APIClient = APIClient.getInstance()
) : ViewModel() {
    var summary by mutableStateOf<ReviewSummary?>(null)
        private set
    val reviews = mutableStateListOf<Review>()
    var isLoadingSummary by mutableStateOf(false)
    var isLoadingReviews by mutableStateOf(false)
    var isSubmitting by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    fun fetchSummary(vendorId: UUID) {
        viewModelScope.launch {
            isLoadingSummary = true
            error = null
            try {
                val url = "${Config.baseURL}/vendors/$vendorId/reviews/summary"
                val data = apiClient.get(url)
                summary = Json.decodeFromString(ReviewSummary.serializer(), String(data, Charsets.UTF_8))
            } catch (e: Exception) {
                // non-fatal
            } finally {
                isLoadingSummary = false
            }
        }
    }

    fun fetchReviews(vendorId: UUID) {
        viewModelScope.launch {
            isLoadingReviews = true
            error = null
            try {
                val url = "${Config.baseURL}/vendors/$vendorId/reviews"
                val data = apiClient.get(url)
                val list = Json.decodeFromString(
                    kotlinx.serialization.serializer<List<Review>>(),
                    String(data, Charsets.UTF_8)
                )
                reviews.clear()
                reviews.addAll(list.sortedByDescending { it.createdAt })
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Failed to load reviews"
            } finally {
                isLoadingReviews = false
            }
        }
    }

    @Serializable
    private data class ReviewBody(val rating: Int, val comment: String?)

    suspend fun submitReview(vendorId: UUID, rating: Int, comment: String?): Boolean {
        isSubmitting = true
        error = null
        val body = Json.encodeToString(ReviewBody.serializer(), ReviewBody(rating, comment?.ifEmpty { null }))
        val url = "${Config.baseURL}/vendors/$vendorId/reviews"
        return try {
            apiClient.post(url, body)
            fetchSummary(vendorId)
            fetchReviews(vendorId)
            true
        } catch (e: Exception) {
            error = e.localizedMessage ?: "Failed to submit review"
            false
        } finally {
            isSubmitting = false
        }
    }
}
