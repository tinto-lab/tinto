package com.tinto.android.viewmodel

import androidx.lifecycle.ViewModel
import com.tinto.android.core.ApiClient
import com.tinto.android.core.ApiClientProtocol
import com.tinto.android.core.ApiJson
import com.tinto.android.model.Cafe
import com.tinto.android.model.LoyaltyProgram
import com.tinto.android.model.ProgramStats
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Port of the iOS `CafeOwnerViewModel`: programs + stats for one owned cafe. */
class CafeOwnerViewModel(
    initialCafe: Cafe,
    private val apiClient: ApiClientProtocol = ApiClient,
) : ViewModel() {

    private val _cafe = MutableStateFlow(initialCafe)
    val cafe: StateFlow<Cafe> = _cafe.asStateFlow()

    private val _programs = MutableStateFlow<List<LoyaltyProgram>>(emptyList())
    val programs: StateFlow<List<LoyaltyProgram>> = _programs.asStateFlow()

    private val _statsMap = MutableStateFlow<Map<String, ProgramStats>>(emptyMap())
    val statsMap: StateFlow<Map<String, ProgramStats>> = _statsMap.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun clearError() {
        _error.value = null
    }

    suspend fun reloadCafe() {
        try {
            val data = apiClient.get(ApiClient.url("/vendors/${_cafe.value.id}"))
            _cafe.value = ApiJson.decodeFromString<Cafe>(String(data))
        } catch (e: Exception) {
            // non-fatal — stale cafe info is acceptable
        }
    }

    suspend fun load() {
        _isLoading.value = true
        _error.value = null
        try {
            fetchPrograms()
            fetchAllStats()
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun createProgram(goalCount: Int) {
        val body = JsonObject(
            mapOf(
                "vendorId" to JsonPrimitive(_cafe.value.id),
                "goalCount" to JsonPrimitive(goalCount),
            )
        ).toString()
        _isSaving.value = true
        _error.value = null
        try {
            apiClient.post(ApiClient.url("/loyalty/programs"), body)
            fetchPrograms()
            fetchAllStats()
        } catch (e: Exception) {
            _error.value = e.message
        } finally {
            _isSaving.value = false
        }
    }

    suspend fun setActive(isActive: Boolean, program: LoyaltyProgram) {
        val body = JsonObject(mapOf("active" to JsonPrimitive(isActive))).toString()
        _isSaving.value = true
        _error.value = null
        try {
            val data = apiClient.patch(ApiClient.url("/loyalty/programs/${program.id}"), body)
            val updated = ApiJson.decodeFromString<LoyaltyProgram>(String(data))
            _programs.value = _programs.value.map { if (it.id == program.id) updated else it }
        } catch (e: Exception) {
            _error.value = e.message
        } finally {
            _isSaving.value = false
        }
    }

    private suspend fun fetchPrograms() {
        try {
            val data = apiClient.get(ApiClient.url("/loyalty/programs/${_cafe.value.id}/all"))
            _programs.value = ApiJson.decodeFromString<List<LoyaltyProgram>>(String(data))
        } catch (e: Exception) {
            _error.value = e.message
        }
    }

    private suspend fun fetchAllStats() = coroutineScope {
        _programs.value.forEach { program ->
            launch {
                try {
                    val data = apiClient.get(ApiClient.url("/loyalty/programs/${program.id}/stats"))
                    val stats = ApiJson.decodeFromString<ProgramStats>(String(data))
                    _statsMap.value = _statsMap.value + (program.id to stats)
                } catch (e: Exception) {
                    // non-fatal: row shows no stats if this fails
                }
            }
        }
    }
}
