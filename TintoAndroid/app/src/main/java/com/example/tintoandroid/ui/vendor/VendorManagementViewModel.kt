package com.example.tintoandroid.ui.vendor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tintoandroid.data.model.Vendor
import com.example.tintoandroid.data.network.APIClient
import com.example.tintoandroid.data.network.Config
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class VendorManagementViewModel(
    private val apiClient: APIClient = APIClient.getInstance()
) : ViewModel() {
    val vendors = mutableStateListOf<Vendor>()
    var isLoading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    fun load() {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                val data = apiClient.get("${Config.baseURL}/vendors/mine")
                val list = Json.decodeFromString(
                    kotlinx.serialization.serializer<List<Vendor>>(),
                    String(data, Charsets.UTF_8)
                )
                vendors.clear()
                vendors.addAll(list)
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Failed to load vendors"
            } finally {
                isLoading = false
            }
        }
    }
}
