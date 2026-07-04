package com.tinto.android.ui.screens

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.tinto.android.ui.activityViewModel
import com.tinto.android.ui.components.LargeTitle
import com.tinto.android.ui.theme.Claude
import com.tinto.android.viewmodel.QRCodeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Port of the iOS `QRCodeView`: dynamic/static check-in code for owned cafes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QRCodeScreen() {
    val viewModel: QRCodeViewModel = activityViewModel()
    val cafes by viewModel.cafes.collectAsState()
    val selectedCafe by viewModel.selectedCafe.collectAsState()
    val qrBitmap by viewModel.qrBitmap.collectAsState()
    val error by viewModel.error.collectAsState()
    val isRegenerating by viewModel.isRegenerating.collectAsState()
    val isStaticMode by viewModel.isStaticMode.collectAsState()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var refreshDisabled by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var showRegenerateConfirmation by remember { mutableStateOf(false) }
    var showCafeMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.loadCafes() }

    fun shareQr() {
        val bitmap = qrBitmap ?: return
        val cafe = selectedCafe ?: return
        scope.launch {
            val uri = withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "qr").apply { mkdirs() }
                val file = File(dir, "tinto-qr.png")
                file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, cafe.name))
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Claude.background)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LargeTitle("Check-In Code", actions = {
            if (qrBitmap != null && selectedCafe != null) {
                IconButton(onClick = { shareQr() }) {
                    Icon(Icons.Filled.Share, contentDescription = "Share", tint = Claude.ink)
                }
            }
        })

        if (cafes.size > 1) {
            Box {
                TextButton(onClick = { showCafeMenu = true }) {
                    Text(selectedCafe?.name ?: "Select cafe", color = Claude.ink)
                }
                DropdownMenu(expanded = showCafeMenu, onDismissRequest = { showCafeMenu = false }) {
                    cafes.forEach { cafe ->
                        DropdownMenuItem(
                            text = { Text(cafe.name) },
                            onClick = {
                                showCafeMenu = false
                                viewModel.selectCafe(cafe)
                            },
                        )
                    }
                }
            }
        }

        val bitmap = qrBitmap
        when {
            bitmap != null -> {
                SingleChoiceSegmentedButtonRow(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    SegmentedButton(
                        selected = !isStaticMode,
                        onClick = {
                            val cafe = selectedCafe ?: return@SegmentedButton
                            if (isStaticMode) scope.launch { viewModel.disableStaticQr(cafe) }
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    ) { Text("Dynamic") }
                    SegmentedButton(
                        selected = isStaticMode,
                        onClick = {
                            val cafe = selectedCafe ?: return@SegmentedButton
                            if (!isStaticMode) scope.launch { viewModel.generateStaticToken(cafe) }
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    ) { Text("Static") }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    shadowElevation = 4.dp,
                    modifier = Modifier.padding(8.dp),
                ) {
                    Box {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Check-in QR code",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(280.dp)
                                .padding(16.dp),
                        )
                        if (isRefreshing || isRegenerating) {
                            Box(
                                Modifier
                                    .size(280.dp)
                                    .background(Color.Black.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) { CircularProgressIndicator(color = Color.White) }
                        }
                    }
                }

                selectedCafe?.let {
                    Text(
                        it.name,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Claude.ink,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }

                Text(
                    if (isStaticMode) "Static — no expiry" else "Dynamic — refreshes every 9 min",
                    fontSize = 12.sp,
                    color = Claude.subtle,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                )

                OutlinedButton(
                    onClick = {
                        if (refreshDisabled || isRegenerating) return@OutlinedButton
                        if (isStaticMode) {
                            showRegenerateConfirmation = true
                        } else {
                            refreshDisabled = true
                            scope.launch {
                                isRefreshing = true
                                viewModel.refresh()
                                isRefreshing = false
                                delay(2000)
                                refreshDisabled = false
                            }
                        }
                    },
                    enabled = !refreshDisabled && !isRegenerating,
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = Claude.ink, modifier = Modifier.size(18.dp))
                    Text("  Refresh", color = Claude.ink)
                }
            }

            error != null -> Column(
                Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(error ?: "", color = Claude.subtle, textAlign = TextAlign.Center)
                OutlinedButton(onClick = { scope.launch { viewModel.refresh() } }) {
                    Text("Retry", color = Claude.ink)
                }
            }

            cafes.isEmpty() -> Text(
                "No cafes found.\nCreate a cafe to generate a QR code.",
                color = Claude.subtle,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp),
            )
        }
    }

    if (showRegenerateConfirmation) {
        AlertDialog(
            onDismissRequest = { showRegenerateConfirmation = false },
            title = { Text("Regenerate Static QR?") },
            text = { Text("Any printed QR codes will stop working immediately. Replace them with the new code.") },
            confirmButton = {
                TextButton(onClick = {
                    showRegenerateConfirmation = false
                    val cafe = selectedCafe ?: return@TextButton
                    scope.launch { viewModel.regenerateStaticToken(cafe) }
                }) { Text("Regenerate — old prints stop working", color = Claude.crail) }
            },
            dismissButton = {
                TextButton(onClick = { showRegenerateConfirmation = false }) { Text("Cancel", color = Claude.ink) }
            },
            containerColor = Claude.background,
            titleContentColor = Claude.ink,
            textContentColor = Claude.subtle,
        )
    }
}
