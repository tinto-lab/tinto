package com.example.tintoandroid.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.tintoandroid.data.model.Cafe
import com.example.tintoandroid.data.network.APIClient
import com.example.tintoandroid.data.network.Config
import com.example.tintoandroid.ui.theme.TintoTheme
import androidx.compose.foundation.BorderStroke
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.UUID

@Composable
fun ScanScreen(
    onCheckInSuccess: (Cafe) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TintoTheme.claudeBackground)
    ) {
        if (hasCameraPermission) {
            CameraView(onCheckInSuccess = onCheckInSuccess)
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Tinto needs camera access to scan QR codes.",
                    color = TintoTheme.claudeSubtle,
                    textAlign = TextAlign.Center,
                    fontSize = 16.sp
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = TintoTheme.claudeInk)
                ) {
                    Text("Grant Permission")
                }
            }
        }
    }
}

@Composable
private fun CameraView(
    onCheckInSuccess: (Cafe) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    var activeScanning by remember { mutableStateOf(true) }

    var detectedToken by remember { mutableStateOf<String?>(null) }
    var cafeNameDecoded by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val apiClient = remember { APIClient.getInstance() }

    val publicKeyPem = """
        MIIBCgKCAQEAzVzkgAkc9RjSHYnV8Tbxw1ErDwwb6M33H/QulcjMIoakTZYdOcvN
        GDSsG/Lf7YNjb0aLVOyQ5rRYUpTZFvCanNKDaZNxbA36U13JPu8C+WgGG/OHwedW
        heXrbu+e5BwZNm3kIEBDREQI4mLh15e89UUZdKANkHF/OZEYIKAGAK4DySVQX5zj
        fsPZlId3hiJ9ncXURxkB5f4YIkuGR2KUPfLe3jBrTW0WzEPA7UfB4eYrVj2zHLMY
        pwhf0tqT++tASU8SoY/KO87oTF8HO0zYTMh0wyYSGU3mqb4Y+yV+Mz7E1qvfMkRQ
        DUAuKFha0RqLIgE0o/0jz0ZptQu/wwdRwwIDAQAB
    """.trimIndent().replace("\n", "").replace("\\", "")

    // JWT validation
    fun verifyAndDecodeJWT(jwt: String): Pair<String, String>? {
        val parts = jwt.split(".")
        if (parts.size != 3) {
            errorMessage = "The QR code does not contain a valid token."
            return null
        }
        try {
            // Decode payload
            val payloadB64 = parts[1]
            val payloadBytes = Base64.decode(payloadB64, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
            val payloadString = String(payloadBytes, Charsets.UTF_8)
            val json = Json.parseToJsonElement(payloadString).jsonObject
            val cafeName = json["cafeName"]?.jsonPrimitive?.content ?: "this cafe"
            val cafeId = json["cafeId"]?.jsonPrimitive?.content ?: ""

            // Signature check
            val pkcs1Bytes = Base64.decode(publicKeyPem, Base64.DEFAULT)
            val x509Header = byteArrayOf(
                0x30.toByte(), 0x82.toByte(), 0x01.toByte(), 0x22.toByte(),
                0x30.toByte(), 0x0d.toByte(),
                0x06.toByte(), 0x09.toByte(),
                0x2a.toByte(), 0x86.toByte(), 0x48.toByte(), 0x86.toByte(), 0xf7.toByte(), 0x0d.toByte(), 0x01.toByte(), 0x01.toByte(), 0x01.toByte(),
                0x05.toByte(), 0x00.toByte(),
                0x03.toByte(), 0x82.toByte(), 0x01.toByte(), 0x0f.toByte(), 0x00.toByte()
            )
            val x509Bytes = ByteArray(x509Header.size + pkcs1Bytes.size)
            System.arraycopy(x509Header, 0, x509Bytes, 0, x509Header.size)
            System.arraycopy(pkcs1Bytes, 0, x509Bytes, x509Header.size, pkcs1Bytes.size)

            val keySpec = X509EncodedKeySpec(x509Bytes)
            val keyFactory = KeyFactory.getInstance("RSA")
            val publicKey = keyFactory.generatePublic(keySpec)

            val sigB64 = parts[2]
            val signatureBytes = Base64.decode(sigB64, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

            val signature = Signature.getInstance("SHA256withRSA")
            signature.initVerify(publicKey)
            signature.update("${parts[0]}.${parts[1]}".toByteArray(Charsets.UTF_8))

            if (!signature.verify(signatureBytes)) {
                errorMessage = "QR code signature is invalid."
                return null
            }
            return Pair(cafeId, cafeName)
        } catch (e: Exception) {
            errorMessage = "The QR code does not contain a valid token."
            return null
        }
    }

    @Serializable
    data class CheckInBody(val qrToken: String)

    fun performCheckIn(token: String, cafeId: String) {
        scope.launch {
            try {
                val body = Json.encodeToString(CheckInBody.serializer(), CheckInBody(token))
                val url = "${Config.baseURL}/check-in"
                apiClient.post(url, body)

                // Fetch cafe details
                val cafeUrl = "${Config.baseURL}/vendors/$cafeId"
                val cafeBytes = apiClient.get(cafeUrl)
                val cafe = Json.decodeFromString(Cafe.serializer(), String(cafeBytes, Charsets.UTF_8))

                detectedToken = null
                onCheckInSuccess(cafe)
            } catch (e: APIClient.APIError) {
                errorMessage = e.message
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Check-in failed"
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val preview = Preview.Builder().build()
                val selector = CameraSelector.Builder()
                    .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                    .build()
                preview.setSurfaceProvider(previewView.surfaceProvider)

                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                val barcodeScanner = BarcodeScanning.getClient(
                    BarcodeScannerOptions.Builder()
                        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                        .build()
                )

                imageAnalysis.setAnalyzer(ContextCompat.getMainExecutor(ctx)) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage != null && activeScanning) {
                        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                        barcodeScanner.process(image)
                            .addOnSuccessListener { barcodes ->
                                val first = barcodes.firstOrNull()?.rawValue
                                if (first != null && activeScanning) {
                                    activeScanning = false
                                    detectedToken = first
                                    val result = verifyAndDecodeJWT(first)
                                    if (result != null) {
                                        cafeNameDecoded = result.second
                                    }
                                }
                            }
                            .addOnCompleteListener {
                                imageProxy.close()
                            }
                    } else {
                        imageProxy.close()
                    }
                }

                try {
                    val cameraProvider = cameraProviderFuture.get()
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        imageAnalysis
                    )
                } catch (e: Exception) {
                    Toast.makeText(ctx, "Failed to start camera", Toast.LENGTH_SHORT).show()
                }

                previewView
            },
            modifier = Modifier.fillMaxSize()
        )

        // Bottom dialog/sheet wrapper for scanned token
        if (detectedToken != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(TintoTheme.claudeBackground)
                        .padding(24.dp),
                    colors = CardDefaults.cardColors(containerColor = TintoTheme.claudeBackground)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (errorMessage != null) "Check-In Error" else "Check In",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TintoTheme.claudeInk
                        )

                        if (errorMessage != null) {
                            Text(
                                text = errorMessage ?: "",
                                color = TintoTheme.claudeInk,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = {
                                    detectedToken = null
                                    errorMessage = null
                                    activeScanning = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = TintoTheme.claudeInk),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("OK")
                            }
                        } else {
                            Text(
                                text = "Check in at",
                                fontSize = 14.sp,
                                color = TintoTheme.claudeSubtle
                            )

                            Text(
                                text = cafeNameDecoded,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = TintoTheme.claudeInk,
                                textAlign = TextAlign.Center
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val token = detectedToken
                                        val result = token?.let { verifyAndDecodeJWT(it) }
                                        if (token != null && result != null) {
                                            performCheckIn(token, result.first)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = TintoTheme.claudeInk),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Check In!")
                                }

                                OutlinedButton(
                                    onClick = {
                                        detectedToken = null
                                        activeScanning = true
                                    },
                                    border = BorderStroke(1.dp, TintoTheme.claudeInk.copy(alpha = 0.2f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancel", color = TintoTheme.claudeInk)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
