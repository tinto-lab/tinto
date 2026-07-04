package com.tinto.android.viewmodel

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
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
import kotlinx.serialization.Serializable

@Serializable
private data class QRTokenResponse(val token: String)

/**
 * Port of the iOS `QRCodeViewModel`: dynamic QR (10-min expiry, auto-refresh
 * after 9 min) and static QR (no expiry, regenerate rotates the jti).
 */
class QRCodeViewModel(
    private val apiClient: ApiClientProtocol = ApiClient,
) : ViewModel() {

    private val _cafes = MutableStateFlow<List<Cafe>>(emptyList())
    val cafes: StateFlow<List<Cafe>> = _cafes.asStateFlow()

    private val _selectedCafe = MutableStateFlow<Cafe?>(null)
    val selectedCafe: StateFlow<Cafe?> = _selectedCafe.asStateFlow()

    private val _qrBitmap = MutableStateFlow<Bitmap?>(null)
    val qrBitmap: StateFlow<Bitmap?> = _qrBitmap.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _isRegenerating = MutableStateFlow(false)
    val isRegenerating: StateFlow<Boolean> = _isRegenerating.asStateFlow()

    private val _isStaticMode = MutableStateFlow(false)
    val isStaticMode: StateFlow<Boolean> = _isStaticMode.asStateFlow()

    private var refreshJob: Job? = null

    fun selectCafe(cafe: Cafe) {
        _selectedCafe.value = cafe
        refreshJob?.cancel()
        viewModelScope.launch {
            if (cafe.staticQrEnabled) fetchStaticQrToken(cafe) else fetchQRToken(cafe)
        }
    }

    suspend fun loadCafes() {
        _error.value = null
        try {
            val data = apiClient.get(ApiClient.url("/vendors/mine"))
            _cafes.value = ApiJson.decodeFromString<List<Cafe>>(String(data))
            if (_selectedCafe.value == null) _cafes.value.firstOrNull()?.let { selectCafe(it) }
        } catch (e: Exception) {
            _error.value = e.message
        }
    }

    suspend fun fetchQRToken(cafe: Cafe) {
        _error.value = null
        try {
            val data = apiClient.get(ApiClient.url("/vendors/${cafe.id}/qr-token"))
            val response = ApiJson.decodeFromString<QRTokenResponse>(String(data))
            _qrBitmap.value = makeQRBitmap(response.token)
            _isStaticMode.value = false
            scheduleRefresh(cafe)
        } catch (e: Exception) {
            _error.value = e.message
        }
    }

    suspend fun fetchStaticQrToken(cafe: Cafe) {
        _error.value = null
        try {
            val data = apiClient.get(ApiClient.url("/vendors/${cafe.id}/static-qr-token"))
            val response = ApiJson.decodeFromString<QRTokenResponse>(String(data))
            _qrBitmap.value = makeQRBitmap(response.token)
            _isStaticMode.value = true
            refreshJob?.cancel()
        } catch (e: Exception) {
            _error.value = e.message
        }
    }

    suspend fun refresh() {
        val cafe = _selectedCafe.value ?: return
        if (_isStaticMode.value) fetchStaticQrToken(cafe) else fetchQRToken(cafe)
    }

    suspend fun generateStaticToken(cafe: Cafe) = mutateStaticToken(cafe, "/static-qr-token")

    suspend fun regenerateStaticToken(cafe: Cafe) = mutateStaticToken(cafe, "/static-qr-token/regenerate")

    private suspend fun mutateStaticToken(cafe: Cafe, pathSuffix: String) {
        _isRegenerating.value = true
        _error.value = null
        try {
            val data = apiClient.post(ApiClient.url("/vendors/${cafe.id}$pathSuffix"))
            val response = ApiJson.decodeFromString<QRTokenResponse>(String(data))
            _qrBitmap.value = makeQRBitmap(response.token)
            _isStaticMode.value = true
            refreshJob?.cancel()
            loadCafes()
        } catch (e: Exception) {
            _error.value = e.message
        } finally {
            _isRegenerating.value = false
        }
    }

    suspend fun disableStaticQr(cafe: Cafe) {
        _error.value = null
        try {
            apiClient.delete(ApiClient.url("/vendors/${cafe.id}/static-qr-token"))
            _isStaticMode.value = false
            fetchQRToken(cafe)
            loadCafes()
        } catch (e: Exception) {
            _error.value = e.message
        }
    }

    private fun scheduleRefresh(cafe: Cafe) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            delay(9 * 60 * 1000L)
            fetchQRToken(cafe)
        }
    }

    private fun makeQRBitmap(content: String): Bitmap {
        val size = 512
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1,
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                pixels[y * size + x] = if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.RGB_565)
    }
}
