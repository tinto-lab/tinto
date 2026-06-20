package com.example.tintoandroid.ui.vendor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tintoandroid.data.model.LoyaltyProgram
import com.example.tintoandroid.data.model.ProgramStats
import com.example.tintoandroid.data.model.Vendor
import com.example.tintoandroid.data.network.APIClient
import com.example.tintoandroid.data.network.Config
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

class VendorDetailViewModel(
    initialVendor: Vendor,
    private val apiClient: APIClient = APIClient.getInstance()
) : ViewModel() {
    var vendor by mutableStateOf(initialVendor)
        private set

    val programs = mutableStateListOf<LoyaltyProgram>()
    val statsMap = mutableStateMapOf<UUID, ProgramStats>()

    var isLoading by mutableStateOf(false)
    var isSaving by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    fun reloadVendor() {
        viewModelScope.launch {
            try {
                val url = "${Config.baseURL}/vendors/${vendor.id}"
                val data = apiClient.get(url)
                vendor = Json.decodeFromString(Vendor.serializer(), String(data, Charsets.UTF_8))
            } catch (e: Exception) {
                // non-fatal
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                fetchPrograms()
                fetchAllStats()
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Failed to load loyalty programs"
            } finally {
                isLoading = false
            }
        }
    }

    @Serializable
    private data class CreateProgramBody(val vendorId: String, val goalCount: Int)

    fun createProgram(goalCount: Int) {
        viewModelScope.launch {
            isSaving = true
            error = null
            try {
                val url = "${Config.baseURL}/loyalty/programs"
                val body = Json.encodeToString(
                    CreateProgramBody.serializer(),
                    CreateProgramBody(vendor.id.toString(), goalCount)
                )
                apiClient.post(url, body)
                fetchPrograms()
                fetchAllStats()
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Failed to create program"
            } finally {
                isSaving = false
            }
        }
    }

    @Serializable
    private data class ToggleActiveBody(val active: Boolean)

    fun setActive(isActive: Boolean, program: LoyaltyProgram) {
        viewModelScope.launch {
            isSaving = true
            error = null
            try {
                val url = "${Config.baseURL}/loyalty/programs/${program.id}"
                val body = Json.encodeToString(ToggleActiveBody.serializer(), ToggleActiveBody(isActive))
                val data = apiClient.patch(url, body)
                val updated = Json.decodeFromString(LoyaltyProgram.serializer(), String(data, Charsets.UTF_8))
                val idx = programs.indexOfFirst { it.id == program.id }
                if (idx != -1) {
                    programs[idx] = updated
                }
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Failed to update program status"
            } finally {
                isSaving = false
            }
        }
    }

    private suspend fun fetchPrograms() {
        val url = "${Config.baseURL}/loyalty/programs/${vendor.id}/all"
        val data = apiClient.get(url)
        val list = Json.decodeFromString(
            kotlinx.serialization.serializer<List<LoyaltyProgram>>(),
            String(data, Charsets.UTF_8)
        )
        programs.clear()
        programs.addAll(list.sortedByDescending { it.createdAt })
    }

    private suspend fun fetchAllStats() {
        val deferreds = programs.map { program ->
            viewModelScope.async {
                try {
                    val url = "${Config.baseURL}/loyalty/programs/${program.id}/stats"
                    val data = apiClient.get(url)
                    val stats = Json.decodeFromString(ProgramStats.serializer(), String(data, Charsets.UTF_8))
                    statsMap[program.id] = stats
                } catch (e: Exception) {
                    // ignore
                }
            }
        }
        deferreds.awaitAll()
    }
}
