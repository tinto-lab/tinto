package com.tinto.android.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.tinto.android.checkin.CheckInService
import com.tinto.android.model.Cafe
import com.tinto.android.ui.components.LargeTitle
import com.tinto.android.ui.navigation.Routes
import com.tinto.android.ui.navigation.navigateToTab
import com.tinto.android.ui.theme.Claude
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

/** Port of the iOS `ScanView`: camera QR scanner + check-in confirmation sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(navController: NavHostController) {
    val context = LocalContext.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }
    var detectedToken by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionDenied = !granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Claude.background),
    ) {
        LargeTitle("Scan")

        when {
            hasCameraPermission -> QrScannerPreview(
                isActive = detectedToken == null,
                onQrDetected = { payload -> if (detectedToken == null) detectedToken = payload },
            )
            else -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    Icons.Outlined.QrCodeScanner,
                    contentDescription = null,
                    tint = Claude.subtle,
                    modifier = Modifier.size(56.dp),
                )
                Text(
                    if (permissionDenied) "Camera access is needed to scan check-in codes. Enable it in Settings."
                    else "Scanner Not Available",
                    color = Claude.subtle,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
    }

    detectedToken?.let { token ->
        CheckInSheet(
            token = token,
            cafeName = CheckInService.decodeCafeName(token) ?: "this cafe",
            onComplete = { cafe ->
                detectedToken = null
                if (cafe != null) {
                    navController.navigateToTab(Routes.EXPLORE)
                    navController.navigate(Routes.cafeDetail(cafe, celebrate = true))
                }
            },
        )
    }
}

@Composable
private fun QrScannerPreview(isActive: Boolean, onQrDetected: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            executor.shutdown()
            ProcessCameraProvider.getInstance(context).get().unbindAll()
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener({
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                val options = BarcodeScannerOptions.Builder()
                    .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                    .build()
                val scanner = BarcodeScanning.getClient(options)

                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                analysis.setAnalyzer(executor) { imageProxy ->
                    @androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
                    val mediaImage = imageProxy.image
                    if (mediaImage != null) {
                        val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                        scanner.process(input)
                            .addOnSuccessListener { barcodes ->
                                barcodes.firstOrNull()?.rawValue?.let(onQrDetected)
                            }
                            .addOnCompleteListener { imageProxy.close() }
                    } else {
                        imageProxy.close()
                    }
                }

                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
    )
}

/** Port of the iOS `CheckInSheetView`. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CheckInSheet(
    token: String,
    cafeName: String,
    onComplete: (Cafe?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isCheckingIn by remember { mutableStateOf(false) }
    var checkInSucceeded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = { if (!isCheckingIn && !checkInSucceeded) onComplete(null) },
        containerColor = Claude.background,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 48.dp, top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            if (checkInSucceeded) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = Claude.ink,
                    modifier = Modifier.size(72.dp),
                )
                Text("Checked In!", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Claude.ink)
            } else {
                Icon(
                    Icons.Outlined.Verified,
                    contentDescription = null,
                    tint = Claude.ink,
                    modifier = Modifier.size(56.dp),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Check in at", fontSize = 15.sp, color = Claude.subtle)
                    Text(cafeName, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Claude.ink, textAlign = TextAlign.Center)
                }

                errorMessage?.let {
                    Text(it, fontSize = 13.sp, color = Claude.subtle, textAlign = TextAlign.Center)
                }

                Button(
                    onClick = {
                        scope.launch {
                            isCheckingIn = true
                            errorMessage = null
                            try {
                                CheckInService.verifyAndDecodeJwt(token)
                                CheckInService.postCheckIn(token)
                                val cafe = CheckInService.fetchCafe(CheckInService.decodeCafeId(token))
                                checkInSucceeded = true
                                delay(1500)
                                onComplete(cafe)
                            } catch (e: Exception) {
                                errorMessage = e.message
                                isCheckingIn = false
                            }
                        }
                    },
                    enabled = !isCheckingIn,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Claude.ink,
                        contentColor = Claude.background,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    if (isCheckingIn) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Claude.background, strokeWidth = 2.dp)
                    } else {
                        Text("Check In!", fontWeight = FontWeight.SemiBold)
                    }
                }

                TextButton(onClick = { onComplete(null) }) {
                    Text("Cancel", color = Claude.subtle)
                }
            }
        }
    }
}
