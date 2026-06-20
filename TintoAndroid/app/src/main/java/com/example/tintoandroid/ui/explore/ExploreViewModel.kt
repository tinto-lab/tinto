package com.example.tintoandroid.ui.explore

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tintoandroid.data.model.Cafe
import com.example.tintoandroid.data.network.APIClient
import com.example.tintoandroid.data.network.Config
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class ExploreViewModel(
    private val apiClient: APIClient = APIClient.getInstance()
) : ViewModel() {
    var cafes by mutableStateOf<List<Cafe>>(emptyList())
        private set
    var isLoadingCafes by mutableStateOf(false)
    var cafesError by mutableStateOf<String?>(null)

    private val _searchText = mutableStateOf("")
    var searchText: String
        get() = _searchText.value
        set(value) {
            _searchText.value = value
            searchJob?.cancel()
            searchJob = viewModelScope.launch {
                delay(300)
                searchCafes()
            }
        }

    private var searchJob: Job? = null

    fun loadCafes() {
        viewModelScope.launch {
            isLoadingCafes = true
            cafesError = null
            try {
                val data = apiClient.get("${Config.baseURL}/vendors")
                cafes = Json.decodeFromString(
                    kotlinx.serialization.serializer<List<Cafe>>(),
                    String(data, Charsets.UTF_8)
                )
            } catch (e: Exception) {
                cafesError = e.localizedMessage ?: "Failed to load cafes"
            } finally {
                isLoadingCafes = false
            }
        }
    }

    private suspend fun searchCafes() {
        val query = searchText.trim()
        if (query.isEmpty()) {
            loadCafes()
            return
        }
        isLoadingCafes = true
        cafesError = null
        try {
            val url = "${Config.baseURL}/vendors?name=${java.net.URLEncoder.encode(query, "UTF-8")}"
            val data = apiClient.get(url)
            cafes = Json.decodeFromString(
                kotlinx.serialization.serializer<List<Cafe>>(),
                String(data, Charsets.UTF_8)
            )
        } catch (e: Exception) {
            cafesError = e.localizedMessage ?: "Search failed"
        } finally {
            isLoadingCafes = false
        }
    }
}
