package com.example.tintoandroid.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.tintoandroid.data.model.VendorPhoto
import com.example.tintoandroid.ui.theme.TintoTheme
import java.io.ByteArrayOutputStream
import java.util.UUID

@Composable
fun PhotoEditSlots(
    photos: List<VendorPhoto>,
    onUpload: (ByteArray, String) -> Unit,
    onReplace: (UUID, ByteArray, String) -> Unit,
    onDelete: (UUID) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingReplaceId by remember { mutableStateOf<UUID?>(null) }
    var showSourceDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current

    fun readBytesFromUri(uri: Uri): ByteArray? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (e: Exception) {
            null
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bytes = readBytesFromUri(uri)
            val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
            if (bytes != null) {
                val replaceId = pendingReplaceId
                if (replaceId != null) {
                    onReplace(replaceId, bytes, mimeType)
                } else {
                    onUpload(bytes, mimeType)
                }
            }
        }
        pendingReplaceId = null
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
            val bytes = stream.toByteArray()
            val replaceId = pendingReplaceId
            if (replaceId != null) {
                onReplace(replaceId, bytes, "image/jpeg")
            } else {
                onUpload(bytes, "image/jpeg")
            }
        }
        pendingReplaceId = null
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (index in 0 until 3) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(110.dp)
            ) {
                if (index < photos.size) {
                    val photo = photos[index]
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(TintoTheme.claudeSand)
                            .clickable {
                                pendingReplaceId = photo.id
                                showSourceDialog = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        SubcomposeAsyncImage(
                            model = photo.url,
                            contentDescription = "Uploaded Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        IconButton(
                            onClick = { onDelete(photo.id) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete Photo",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Transparent)
                            .border(
                                width = 1.5.dp,
                                color = TintoTheme.claudeSubtle.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                pendingReplaceId = null
                                showSourceDialog = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Photo",
                            tint = TintoTheme.claudeSubtle,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }

    if (showSourceDialog) {
        AlertDialog(
            onDismissRequest = {
                showSourceDialog = false
                pendingReplaceId = null
            },
            title = { Text("Add Photo", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = { Text("Select source for photo upload:") },
            confirmButton = {
                TextButton(onClick = {
                    showSourceDialog = false
                    cameraLauncher.launch()
                }) {
                    Text("Camera")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSourceDialog = false
                    galleryLauncher.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                }) {
                    Text("Photo Library")
                }
            }
        )
    }
}
