package com.tinto.android.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.tinto.android.core.ApiClient
import com.tinto.android.core.ApiJson
import com.tinto.android.core.AuthTokenStore
import com.tinto.android.model.Cafe
import com.tinto.android.model.LoyaltyCard
import com.tinto.android.ui.activityViewModel
import com.tinto.android.ui.components.ConfettiView
import com.tinto.android.ui.components.ErrorAlert
import com.tinto.android.ui.components.InfoRow
import com.tinto.android.ui.components.InlineTitleBar
import com.tinto.android.ui.components.PhotoCarousel
import com.tinto.android.ui.navigation.Routes
import com.tinto.android.ui.theme.Claude
import com.tinto.android.viewmodel.CafePhotoViewModel
import com.tinto.android.viewmodel.LoyaltyCardViewModel
import com.tinto.android.viewmodel.ReviewViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Port of the iOS `CafeDetailView` (customer + owner-edit modes). */
@Composable
fun CafeDetailScreen(
    navController: NavHostController,
    cafe: Cafe,
    showCelebration: Boolean = false,
    isOwner: Boolean = false,
) {
    val loyaltyVM: LoyaltyCardViewModel = activityViewModel(key = "loyalty-${cafe.id}")
    val reviewVM: ReviewViewModel = activityViewModel(key = "review-${cafe.id}")
    val photoVM: CafePhotoViewModel = activityViewModel(key = "photos-${cafe.id}") { CafePhotoViewModel(cafe.id) }

    val token by AuthTokenStore.tokenFlow.collectAsState()
    val cards by loyaltyVM.cards.collectAsState()
    val summary by reviewVM.summary.collectAsState()
    val photos by photoVM.photos.collectAsState()
    val photoError by photoVM.error.collectAsState()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentCafe by remember(cafe.id) { mutableStateOf(cafe) }
    var celebrationActive by remember { mutableStateOf(false) }

    // Edit mode state
    var isEditing by remember { mutableStateOf(false) }
    var editAddress by remember(cafe.id) { mutableStateOf(cafe.address) }
    var editEmail by remember(cafe.id) { mutableStateOf(cafe.email ?: "") }
    var editPhone by remember(cafe.id) { mutableStateOf(cafe.phoneNumber ?: "") }
    var editInstagram by remember(cafe.id) { mutableStateOf(cafe.instagramUrl ?: "") }
    var isSaving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var showToast by remember { mutableStateOf(false) }

    val hasChanges = editAddress != currentCafe.address ||
        editEmail != (currentCafe.email ?: "") ||
        editPhone != (currentCafe.phoneNumber ?: "") ||
        editInstagram != (currentCafe.instagramUrl ?: "")

    LaunchedEffect(cafe.id) {
        loyaltyVM.load(cafe.id, statuses = listOf("active", "redeemable"))
        reviewVM.fetchSummary(cafe.id)
        photoVM.load()
    }

    LaunchedEffect(showCelebration) {
        if (showCelebration) celebrationActive = true
    }

    fun resetEditFields() {
        editAddress = currentCafe.address
        editEmail = currentCafe.email ?: ""
        editPhone = currentCafe.phoneNumber ?: ""
        editInstagram = currentCafe.instagramUrl ?: ""
    }

    suspend fun saveChanges() {
        val fields = buildMap {
            put("name", JsonPrimitive(currentCafe.name))
            put("address", JsonPrimitive(editAddress))
            put("country", JsonPrimitive(currentCafe.country))
            put("latitude", JsonPrimitive(currentCafe.location.latitude))
            put("longitude", JsonPrimitive(currentCafe.location.longitude))
            if (editEmail.isNotEmpty()) put("email", JsonPrimitive(editEmail))
            if (editPhone.isNotEmpty()) put("phoneNumber", JsonPrimitive(editPhone))
            if (editInstagram.isNotEmpty()) put("instagramUrl", JsonPrimitive(editInstagram))
        }
        isSaving = true
        try {
            val data = ApiClient.patch(ApiClient.url("/vendors/${currentCafe.id}"), JsonObject(fields).toString())
            currentCafe = ApiJson.decodeFromString<Cafe>(String(data))
            isEditing = false
            showToast = true
            scope.launch {
                delay(2000)
                showToast = false
            }
        } catch (e: Exception) {
            saveError = e.message
        } finally {
            isSaving = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Claude.background),
    ) {
        Column(Modifier.fillMaxSize()) {
            InlineTitleBar(
                title = "Cafe Details",
                onBack = if (isEditing) null else ({ navController.popBackStack() }),
                actions = {
                    if (isEditing) {
                        TextButton(onClick = {
                            resetEditFields()
                            isEditing = false
                        }) { Text("Cancel", color = Claude.ink) }
                        when {
                            isSaving -> CircularProgressIndicator(
                                Modifier.size(24.dp), color = Claude.ink, strokeWidth = 2.dp,
                            )
                            hasChanges -> TextButton(onClick = { scope.launch { saveChanges() } }) {
                                Text("Save", color = Claude.ink, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    } else if (isOwner) {
                        IconButton(onClick = { isEditing = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = Claude.ink)
                        }
                    } else {
                        IconButton(onClick = {
                            val text = listOfNotNull(currentCafe.name, currentCafe.instagramUrl).joinToString("\n")
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(Intent.createChooser(intent, currentCafe.name))
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = "Share", tint = Claude.ink)
                        }
                    }
                },
            )

            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // Photo section
                if (isOwner && isEditing) {
                    PhotoEditSlots(vm = photoVM)
                } else {
                    PhotoCarousel(photos = photos, onReported = { scope.launch { photoVM.load() } })
                }

                Text(
                    currentCafe.name,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Claude.ink,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )

                // Action chips — hidden for owner
                if (!isOwner) {
                    Row(
                        Modifier.padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ActionChip(
                            label = if (token != null) "Write a Review" else "Sign in to review",
                            icon = Icons.Outlined.RateReview,
                            enabled = token != null,
                            onClick = { navController.navigate(Routes.writeReview(currentCafe)) },
                        )
                        if (currentCafe.hasActiveLoyaltyProgram) {
                            Box {
                                ActionChip(
                                    label = if (token != null) "My Loyalty Card" else "Sign in for loyalty card",
                                    icon = Icons.Outlined.CardGiftcard,
                                    enabled = token != null,
                                    onClick = { navController.navigate(Routes.loyaltyCard(currentCafe)) },
                                )
                                if (cards.any { it.status == LoyaltyCard.Status.REDEEMABLE }) {
                                    Box(
                                        Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 4.dp, y = (-4).dp)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Claude.crail),
                                    )
                                }
                            }
                        }
                    }
                }

                // Review summary row
                ReviewSummaryRow(
                    averageRating = summary?.averageRating,
                    totalCount = summary?.totalCount ?: 0,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .let {
                            if (!isOwner) it.clickable { navController.navigate(Routes.reviews(currentCafe)) } else it
                        },
                )

                // Information section
                Column(Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        "About",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Claude.ink,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (isEditing) {
                            EditableInfoRow(Icons.Outlined.Place, "Address", editAddress, "Street address") { editAddress = it }
                            InfoDivider()
                            InfoRow(Icons.Outlined.Flag, "Country", currentCafe.country)
                            InfoDivider()
                            EditableInfoRow(Icons.Outlined.Phone, "Phone", editPhone, "Phone number") { editPhone = it }
                            InfoDivider()
                            EditableInfoRow(Icons.Outlined.Email, "Email", editEmail, "Email address") { editEmail = it }
                            InfoDivider()
                            EditableInfoRow(Icons.Outlined.CameraAlt, "Instagram", editInstagram, "Instagram URL") { editInstagram = it }
                        } else {
                            InfoRow(Icons.Outlined.Place, "Address", currentCafe.address)
                            InfoDivider()
                            InfoRow(Icons.Outlined.Flag, "Country", currentCafe.country)
                            currentCafe.phoneNumber?.let { phone ->
                                InfoDivider()
                                InfoRow(Icons.Outlined.Phone, "Phone", phone) {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                                }
                            }
                            currentCafe.email?.let { email ->
                                InfoDivider()
                                InfoRow(Icons.Outlined.Email, "Email", email) {
                                    context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")))
                                }
                            }
                            currentCafe.instagramUrl?.let { url ->
                                InfoDivider()
                                InfoRow(Icons.Outlined.CameraAlt, "Instagram", url) {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            }
                        }
                    }
                }

                // Map section — Android has no keyless embedded map, so this links
                // out to the user's maps app with a labeled pin instead.
                Box(Modifier.padding(horizontal = 16.dp)) {
                    InfoRow(
                        Icons.Outlined.Place,
                        "Location",
                        "Open in Maps",
                        onClick = {
                            val loc = currentCafe.location
                            val uri = Uri.parse(
                                "geo:${loc.latitude},${loc.longitude}?q=${loc.latitude},${loc.longitude}(${Uri.encode(currentCafe.name)})"
                            )
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        },
                    )
                }

                Spacer(Modifier.height(24.dp))
            }
        }

        // Confetti overlay
        if (celebrationActive) {
            ConfettiView(Modifier.fillMaxSize())
        }

        // Saved toast
        if (showToast) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
                    .clip(CircleShape)
                    .background(Claude.ink.copy(alpha = 0.85f))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text("Saved", color = Claude.background, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
    }

    ErrorAlert(message = photoError, title = "Photo Error", onDismiss = { photoVM.setError(null) })
    ErrorAlert(message = saveError, onDismiss = { saveError = null })
}

@Composable
private fun InfoDivider() {
    HorizontalDivider(
        color = Claude.sand,
        modifier = Modifier.padding(start = 44.dp),
    )
}

@Composable
private fun ActionChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    val borderColor = if (enabled) Claude.subtle.copy(alpha = 0.4f) else Claude.subtle.copy(alpha = 0.2f)
    val contentColor = if (enabled) Claude.ink else Claude.subtle.copy(alpha = 0.5f)
    Row(
        Modifier
            .clip(CircleShape)
            .border(1.dp, borderColor, CircleShape)
            .let { if (enabled) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(16.dp))
        Text(label, fontSize = 14.sp, color = contentColor)
    }
}

@Composable
private fun ReviewSummaryRow(averageRating: Double?, totalCount: Int, modifier: Modifier = Modifier) {
    val avgText = if (totalCount > 0 && averageRating != null) String.format("%.1f", averageRating) else "-"
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Claude.sand.copy(alpha = 0.5f))
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.StarBorder, contentDescription = null, tint = Claude.ink, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(avgText, fontWeight = FontWeight.Bold, color = Claude.ink, fontSize = 15.sp)
        }
        Box(
            Modifier
                .width(1.dp)
                .height(30.dp)
                .background(Claude.subtle.copy(alpha = 0.3f)),
        )
        Text(
            "$totalCount ${if (totalCount == 1) "review" else "reviews"}",
            color = Claude.subtle,
            fontSize = 15.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun EditableInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Claude.subtle, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 12.sp, color = Claude.subtle)
            Box {
                if (value.isEmpty()) Text(placeholder, color = Claude.subtle, fontSize = 16.sp)
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Claude.ink, fontSize = 16.sp),
                    cursorBrush = SolidColor(Claude.ink),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
