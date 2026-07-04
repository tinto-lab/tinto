package com.tinto.android.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tinto.android.core.ApiClient
import com.tinto.android.core.ApiClientProtocol
import com.tinto.android.core.ApiJson
import com.tinto.android.model.Cafe
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.URLEncoder

/** Port of the iOS `ExploreViewModel` with 300 ms debounced search. */
class ExploreViewModel(
    private val apiClient: ApiClientProtocol = ApiClient,
) : ViewModel() {

    private val _cafes = MutableStateFlow<List<Cafe>>(emptyList())
    val cafes: StateFlow<List<Cafe>> = _cafes.asStateFlow()

    private val _isLoadingCafes = MutableStateFlow(false)
    val isLoadingCafes: StateFlow<Boolean> = _isLoadingCafes.asStateFlow()

    private val _cafesError = MutableStateFlow<String?>(null)
    val cafesError: StateFlow<String?> = _cafesError.asStateFlow()

    private val _searchText = MutableStateFlow("")
    val searchText: StateFlow<String> = _searchText.asStateFlow()

    private var searchJob: Job? = null

    fun onSearchTextChange(newValue: String) {
        if (newValue == _searchText.value) return
        _searchText.value = newValue
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(300)
            searchCafes()
        }
    }

    suspend fun loadCafes(showLoadingIndicator: Boolean = true) {
        if (showLoadingIndicator) _isLoadingCafes.value = true
        _cafesError.value = null
        try {
            val data = apiClient.get(ApiClient.url("/vendors"))
            _cafes.value = ApiJson.decodeFromString<List<Cafe>>(String(data))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _cafesError.value = e.message
        } finally {
            if (showLoadingIndicator) _isLoadingCafes.value = false
        }
    }

    suspend fun searchCafes() {
        val query = _searchText.value.trim()
        if (query.isEmpty()) {
            // Keep previous results on screen while reloading — flipping the
            // loading state mid-typing makes the search field feel janky.
            loadCafes(showLoadingIndicator = false)
            return
        }
        _cafesError.value = null
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val data = apiClient.get(ApiClient.url("/vendors?name=$encoded"))
            _cafes.value = ApiJson.decodeFromString<List<Cafe>>(String(data))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _cafesError.value = e.message
        }
    }
}
