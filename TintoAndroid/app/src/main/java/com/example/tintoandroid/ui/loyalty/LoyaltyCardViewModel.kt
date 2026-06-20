package com.example.tintoandroid.ui.loyalty

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tintoandroid.data.model.LoyaltyCard
import com.example.tintoandroid.data.network.APIClient
import com.example.tintoandroid.data.network.Config
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID

class LoyaltyCardViewModel(
    private val apiClient: APIClient = APIClient.getInstance()
) : ViewModel() {
    val cards = mutableStateListOf<LoyaltyCard>()
    var isLoading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    fun load(vendorId: UUID, statuses: List<String> = emptyList()) {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                var url = "${Config.baseURL}/loyalty/cards/mine?vendorId=$vendorId"
                statuses.forEach { status ->
                    url += "&status=$status"
                }
                val data = apiClient.get(url)
                val loadedCards = Json.decodeFromString(
                    kotlinx.serialization.serializer<List<LoyaltyCard>>(),
                    String(data, Charsets.UTF_8)
                )
                cards.clear()
                cards.addAll(loadedCards)
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Failed to load loyalty cards"
            } finally {
                isLoading = false
            }
        }
    }

    suspend fun redeem(cardId: UUID, vendorId: UUID) {
        val url = "${Config.baseURL}/loyalty/cards/$cardId/redeem"
        try {
            apiClient.post(url)
            load(vendorId)
        } catch (e: Exception) {
            error = e.localizedMessage ?: "Redeem failed"
            throw e
        }
    }
}
