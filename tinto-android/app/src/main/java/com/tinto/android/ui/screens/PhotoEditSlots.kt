package com.tinto.android.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tinto.android.model.CafePhoto
import com.tinto.android.ui.theme.Claude
import com.tinto.android.viewmodel.CafePhotoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Port of the iOS `PhotoEditSlotsView`: three photo slots with add / replace /
 * delete. Camera capture uses TakePicturePreview; library uses the photo picker.
 */
@Composable
fun PhotoEditSlots(vm: CafePhotoViewModel) {
    val photos by vm.photos.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingReplaceId by remember { mutableStateOf<String?>(null) }
    var showSourceDialog by remember { mutableStateOf(false) }

    fun handleBitmap(bitmap: Bitmap) {
        val replaceId = pendingReplaceId
        pendingReplaceId = null
        scope.launch {
            val data = withContext(Dispatchers.Default) { bitmap.toResizedJpeg(maxDimension = 1200) }
            if (replaceId != null) {
                vm.replace(replaceId, data, "image/jpeg")
            } else {
                vm.upload(data, "image/jpeg")
            }
        }
    }

    val libraryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) {
            pendingReplaceId = null
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                } catch (e: Exception) {
                    null
                }
            }
            if (bitmap != null) {
                handleBitmap(bitmap)
            } else {
                pendingReplaceId = null
                vm.setError("That photo couldn't be opened. Try a different photo.")
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) handleBitmap(bitmap) else pendingReplaceId = null
    }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(3) { index ->
            Box(
                Modifier
                    .weight(1f)
                    .height(110.dp),
            ) {
                if (index < photos.size) {
                    FilledSlot(
                        photo = photos[index],
                        onReplace = {
                            pendingReplaceId = photos[index].id
                            showSourceDialog = true
                        },
                        onDelete = { scope.launch { vm.delete(photos[index].id) } },
                    )
                } else {
                    EmptySlot(onClick = {
                        pendingReplaceId = null
                        showSourceDialog = true
                    })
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
            title = { Text("Add Photo") },
            text = {
                androidx.compose.foundation.layout.Column {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                showSourceDialog = false
                                cameraLauncher.launch(null)
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = Claude.ink)
                        Text("Camera", color = Claude.ink)
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                showSourceDialog = false
                                libraryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = Claude.ink)
                        Text("Photo Library", color = Claude.ink)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = {
                    showSourceDialog = false
                    pendingReplaceId = null
                }) { Text("Cancel", color = Claude.ink) }
            },
            containerColor = Claude.background,
            titleContentColor = Claude.ink,
        )
    }
}

@Composable
private fun FilledSlot(photo: CafePhoto, onReplace: () -> Unit, onDelete: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(8.dp))
            .background(Claude.sand)
            .clickable(onClick = onReplace),
    ) {
        AsyncImage(
            model = photo.url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f)),
        ) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = "Delete photo",
                tint = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.size(12.dp),
            )
        }
    }
}

@Composable
private fun EmptySlot(onClick: () -> Unit) {
    val subtle = Claude.subtle
    Box(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            drawRoundRect(
                color = subtle.copy(alpha = 0.5f),
                cornerRadius = CornerRadius(8.dp.toPx()),
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f),
                ),
            )
        }
        Icon(Icons.Filled.Add, contentDescription = "Add photo", tint = subtle)
    }
}

private fun Bitmap.toResizedJpeg(maxDimension: Int): ByteArray {
    val scaled = if (width <= maxDimension && height <= maxDimension) {
        this
    } else {
        val ratio = width.toFloat() / height
        val (newW, newH) = if (ratio > 1f) {
            maxDimension to (maxDimension / ratio).toInt()
        } else {
            (maxDimension * ratio).toInt() to maxDimension
        }
        Bitmap.createScaledBitmap(this, newW.coerceAtLeast(1), newH.coerceAtLeast(1), true)
    }
    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 75, out)
    return out.toByteArray()
}
