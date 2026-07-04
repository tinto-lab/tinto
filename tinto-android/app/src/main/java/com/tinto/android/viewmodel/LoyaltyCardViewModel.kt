package com.tinto.android.viewmodel

import androidx.lifecycle.ViewModel
import com.tinto.android.core.ApiClient
import com.tinto.android.core.ApiClientProtocol
import com.tinto.android.core.ApiJson
import com.tinto.android.model.LoyaltyCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Port of the iOS `LoyaltyCardViewModel`. */
class LoyaltyCardViewModel(
    private val apiClient: ApiClientProtocol = ApiClient,
) : ViewModel() {

    private val _cards = MutableStateFlow<List<LoyaltyCard>>(emptyList())
    val cards: StateFlow<List<LoyaltyCard>> = _cards.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    suspend fun load(cafeId: String, statuses: List<String>? = null) {
        _isLoading.value = true
        _error.value = null
        try {
            val statusQuery = statuses?.joinToString("") { "&status=$it" } ?: ""
            val data = apiClient.get(ApiClient.url("/loyalty/cards/mine?vendorId=$cafeId$statusQuery"))
            _cards.value = ApiJson.decodeFromString<List<LoyaltyCard>>(String(data))
        } catch (e: Exception) {
            _error.value = e.message
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun redeem(cardId: String, cafeId: String) {
        try {
            apiClient.post(ApiClient.url("/loyalty/cards/$cardId/redeem"))
            load(cafeId)
        } catch (e: Exception) {
            _error.value = e.message
        }
    }
}
