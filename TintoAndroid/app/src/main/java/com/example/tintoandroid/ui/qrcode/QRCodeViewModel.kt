package com.example.tintoandroid.ui.qrcode

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tintoandroid.data.model.Vendor
import com.example.tintoandroid.data.network.APIClient
import com.example.tintoandroid.data.network.Config
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class QRCodeViewModel(
    private val apiClient: APIClient = APIClient.getInstance()
) : ViewModel() {
    val vendors = mutableStateListOf<Vendor>()
    private val _selectedVendor = mutableStateOf<Vendor?>(null)
    var selectedVendor: Vendor?
        get() = _selectedVendor.value
        set(value) {
            _selectedVendor.value = value
            refreshJob?.cancel()
            if (value != null) {
                fetchQRToken(value)
            }
        }

    var qrBitmap by mutableStateOf<Bitmap?>(null)
        private set
    var error by mutableStateOf<String?>(null)
    var isLoading by mutableStateOf(false)

    private var refreshJob: Job? = null

    fun loadVendors() {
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
                if (selectedVendor == null) {
                    selectedVendor = list.firstOrNull()
                }
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Failed to load vendors"
            } finally {
                isLoading = false
            }
        }
    }

    @Serializable
    private data class QRTokenResponse(val token: String)

    fun fetchQRToken(vendor: Vendor) {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                val url = "${Config.baseURL}/vendors/${vendor.id}/qr-token"
                val data = apiClient.get(url)
                val response = Json.decodeFromString(
                    QRTokenResponse.serializer(),
                    String(data, Charsets.UTF_8)
                )
                qrBitmap = generateQRCode(response.token)
                scheduleRefresh(vendor)
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Failed to generate QR code"
            } finally {
                isLoading = false
            }
        }
    }

    fun refresh() {
        val vendor = selectedVendor ?: return
        fetchQRToken(vendor)
    }

    private fun scheduleRefresh(vendor: Vendor) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            delay(9 * 60 * 1000)
            fetchQRToken(vendor)
        }
    }

    private fun generateQRCode(text: String): Bitmap? {
        return try {
            val writer = QRCodeWriter()
            val bitMatrix = writer.encode(text, BarcodeFormat.QR_CODE, 512, 512)
            val width = bitMatrix.width
            val height = bitMatrix.height
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
            for (x in 0 until width) {
                for (y in 0 until height) {
                    bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            bitmap
        } catch (e: Exception) {
            null
        }
    }

    override fun onCleared() {
        refreshJob?.cancel()
        super.onCleared()
    }
}
