package com.example.tintoandroid.ui.cafedetail

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tintoandroid.data.model.Cafe
import com.example.tintoandroid.data.model.Vendor
import com.example.tintoandroid.data.model.LoyaltyCard
import com.example.tintoandroid.data.network.APIClient
import com.example.tintoandroid.data.network.AuthTokenStore
import com.example.tintoandroid.data.network.Config
import com.example.tintoandroid.ui.components.*
import com.example.tintoandroid.ui.profile.AuthenticationViewModel
import com.example.tintoandroid.ui.loyalty.LoyaltyCardViewModel
import com.example.tintoandroid.ui.reviews.ReviewViewModel
import com.example.tintoandroid.ui.theme.TintoTheme
import com.example.tintoandroid.ui.vendor.VendorPhotoViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CafeDetailScreen(
    cafe: Cafe,
    isOwner: Boolean,
    loyaltyVM: LoyaltyCardViewModel,
    reviewVM: ReviewViewModel,
    authViewModel: AuthenticationViewModel,
    onBack: () -> Unit,
    onWriteReview: () -> Unit,
    onViewReviews: () -> Unit,
    onViewLoyaltyCard: () -> Unit,
    showCelebration: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apiClient = remember { APIClient.getInstance() }
    val photoVM = remember(cafe.id) { VendorPhotoViewModel(cafe.id) }

    var currentCafe by remember { mutableStateOf(cafe) }
    var isEditing by remember { mutableStateOf(false) }
    var celebrationActive by remember { mutableStateOf(showCelebration) }

    // Edit states
    var editAddress by remember { mutableStateOf(currentCafe.address) }
    var editEmail by remember { mutableStateOf(currentCafe.email ?: "") }
    var editPhone by remember { mutableStateOf(currentCafe.phoneNumber ?: "") }
    var editInstagram by remember { mutableStateOf(currentCafe.instagramURL ?: "") }
    var isSaving by remember { mutableStateOf(false) }

    val hasChanges = editAddress != currentCafe.address ||
            editEmail != (currentCafe.email ?: "") ||
            editPhone != (currentCafe.phoneNumber ?: "") ||
            editInstagram != (currentCafe.instagramURL ?: "")

    // Load data
    LaunchedEffect(currentCafe.id) {
        loyaltyVM.load(currentCafe.id, listOf("active", "redeemable"))
        reviewVM.fetchSummary(currentCafe.id)
        photoVM.load()
    }

    if (celebrationActive) {
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(4000)
            celebrationActive = false
        }
    }

    @Serializable
    data class EditBody(
        val address: String?,
        val email: String?,
        @Serializable(with = com.example.tintoandroid.data.model.UUIDSerializer::class) val id: UUID? = null,
        val name: String? = null,
        val country: String? = null,
        val phoneNumber: String? = null,
        val instagramURL: String? = null
    )

    fun saveEdits() {
        scope.launch {
            isSaving = true
            try {
                // Construct parameters matching backend expectations
                val bodyObj = EditBody(
                    address = editAddress.ifEmpty { null },
                    email = editEmail.ifEmpty { null },
                    phoneNumber = editPhone.ifEmpty { null },
                    instagramURL = editInstagram.ifEmpty { null }
                )
                val body = Json.encodeToString(EditBody.serializer(), bodyObj)
                val url = "${Config.baseURL}/vendors/${currentCafe.id}"
                val responseBytes = apiClient.patch(url, body)
                val updatedVendor = Json.decodeFromString(Vendor.serializer(), String(responseBytes, Charsets.UTF_8))
                currentCafe = updatedVendor.toCafe()
                isEditing = false
                Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, e.localizedMessage ?: "Failed to save edits", Toast.LENGTH_LONG).show()
            } finally {
                isSaving = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(currentCafe.name, fontWeight = FontWeight.Bold, color = TintoTheme.claudeInk) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TintoTheme.claudeInk
                        )
                    }
                },
                actions = {
                    if (isOwner) {
                        if (isEditing) {
                            TextButton(
                                onClick = { saveEdits() },
                                enabled = !isSaving && hasChanges
                            ) {
                                Text("Save", color = TintoTheme.claudeCrail, fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = {
                                    isEditing = false
                                    editAddress = currentCafe.address
                                    editEmail = currentCafe.email ?: ""
                                    editPhone = currentCafe.phoneNumber ?: ""
                                    editInstagram = currentCafe.instagramURL ?: ""
                                }
                            ) {
                                Text("Cancel", color = TintoTheme.claudeSubtle)
                            }
                        } else {
                            IconButton(onClick = { isEditing = true }) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Cafe Details",
                                    tint = TintoTheme.claudeInk
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TintoTheme.claudeBackground)
            )
        },
        containerColor = TintoTheme.claudeBackground,
        modifier = modifier
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(innerPadding),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Photos Section
                if (isOwner && isEditing) {
                    PhotoEditSlots(
                        photos = photoVM.photos,
                        onUpload = { data, mime -> photoVM.upload(data, mime) },
                        onReplace = { id, data, mime -> photoVM.replace(id, data, mime) },
                        onDelete = { id -> photoVM.delete(id) }
                    )
                } else {
                    PhotoCarousel(photos = photoVM.photos)
                }

                // Cafe Name and Action Buttons
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = currentCafe.name,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = TintoTheme.claudeInk
                    )

                    if (!isOwner) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Write Review Chip
                            OutlinedButton(
                                onClick = onWriteReview,
                                shape = CircleShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = TintoTheme.claudeInk),
                                border = BorderStroke(1.dp, TintoTheme.claudeInk.copy(alpha = 0.2f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Write a Review", fontSize = 12.sp)
                            }

                            // My Loyalty Card Chip
                            if (AuthTokenStore.getInstance().token != null) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    OutlinedButton(
                                        onClick = onViewLoyaltyCard,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TintoTheme.claudeInk),
                                        border = BorderStroke(1.dp, TintoTheme.claudeInk.copy(alpha = 0.2f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CreditCard,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("My Loyalty Card", fontSize = 12.sp)
                                    }

                                    // Badge dot if redeemable card is found
                                    val hasRedeemable = loyaltyVM.cards.any { it.status == LoyaltyCard.Status.redeemable }
                                    if (hasRedeemable) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(TintoTheme.claudeCrail)
                                                .offset(x = 2.dp, y = (-2).dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Review Summary Row
                val summary = reviewVM.summary
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isOwner, onClick = onViewReviews)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    val ratingStr = if (summary != null && summary.totalCount > 0) {
                        String.format("%.1f", summary.averageRating)
                    } else {
                        "-"
                    }
                    val countStr = if (summary != null) "${summary.totalCount} reviews" else "0 reviews"

                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Rating",
                        tint = TintoTheme.claudeCrail,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "★ $ratingStr | $countStr",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TintoTheme.claudeInk
                    )
                    if (!isOwner) {
                        Spacer(modifier = Modifier.weight(1f))
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "View Reviews",
                            tint = TintoTheme.claudeSubtle
                        )
                    }
                }

                // Information Section
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "About",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TintoTheme.claudeInk,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    Card(
                        colors = CardDefaults.cardColors(containerColor = TintoTheme.claudeSand),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (isEditing) {
                                EditableInfoRow(icon = Icons.Default.LocationOn, title = "Address", value = editAddress, onValueChange = { editAddress = it }, placeholder = "Street Address")
                                HorizontalDivider(color = TintoTheme.claudeBackground)
                                InfoRow(icon = Icons.Default.Flag, title = "Country", value = currentCafe.country)
                                HorizontalDivider(color = TintoTheme.claudeBackground)
                                EditableInfoRow(icon = Icons.Default.Phone, title = "Phone", value = editPhone, onValueChange = { editPhone = it }, placeholder = "Phone Number")
                                HorizontalDivider(color = TintoTheme.claudeBackground)
                                EditableInfoRow(icon = Icons.Default.Email, title = "Email", value = editEmail, onValueChange = { editEmail = it }, placeholder = "Email Address")
                                HorizontalDivider(color = TintoTheme.claudeBackground)
                                EditableInfoRow(icon = Icons.Default.CameraAlt, title = "Instagram", value = editInstagram, onValueChange = { editInstagram = it }, placeholder = "Instagram URL")
                            } else {
                                InfoRow(icon = Icons.Default.LocationOn, title = "Address", value = currentCafe.address)

                                HorizontalDivider(color = TintoTheme.claudeBackground)

                                InfoRow(icon = Icons.Default.Flag, title = "Country", value = currentCafe.country)

                                currentCafe.phoneNumber?.let { phone ->
                                    HorizontalDivider(color = TintoTheme.claudeBackground)
                                    InfoRow(icon = Icons.Default.Phone, title = "Phone", value = phone) {
                                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                        context.startActivity(intent)
                                    }
                                }

                                currentCafe.email?.let { email ->
                                    HorizontalDivider(color = TintoTheme.claudeBackground)
                                    InfoRow(icon = Icons.Default.Email, title = "Email", value = email) {
                                        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email"))
                                        context.startActivity(intent)
                                    }
                                }

                                currentCafe.instagramURL?.let { insta ->
                                    HorizontalDivider(color = TintoTheme.claudeBackground)
                                    InfoRow(icon = Icons.Default.CameraAlt, title = "Instagram", value = insta) {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(insta))
                                        context.startActivity(intent)
                                    }
                                }
                            }
                        }
                    }
                }

                // Map Section via Google Maps Intent
                currentCafe.location?.let { loc ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = TintoTheme.claudeSand),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable {
                                val gmmIntentUri = Uri.parse("geo:${loc.latitude},${loc.longitude}?q=${Uri.encode(currentCafe.name)}")
                                val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
                                mapIntent.setPackage("com.google.android.apps.maps")
                                context.startActivity(mapIntent)
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = null,
                                tint = TintoTheme.claudeCrail,
                                modifier = Modifier.size(32.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Venue Location",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TintoTheme.claudeInk
                                )
                                Text(
                                    text = "Coordinates: ${String.format("%.4f", loc.latitude)}, ${String.format("%.4f", loc.longitude)}",
                                    fontSize = 12.sp,
                                    color = TintoTheme.claudeSubtle
                                )
                            }
                            Text(
                                text = "Open Maps",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = TintoTheme.claudeCrail
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }

            // Confetti Overlay
            if (celebrationActive) {
                ConfettiAnimation(modifier = Modifier.matchParentSize())
            }
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null, onClick = { onClick?.invoke() }),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TintoTheme.claudeSubtle,
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(text = title, fontSize = 10.sp, color = TintoTheme.claudeSubtle)
            Text(text = value, fontSize = 14.sp, color = TintoTheme.claudeInk, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun EditableInfoRow(
    icon: ImageVector,
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TintoTheme.claudeSubtle,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 10.sp, color = TintoTheme.claudeSubtle)
            TextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = { Text(placeholder, color = TintoTheme.claudeSubtle) },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedTextColor = TintoTheme.claudeInk,
                    unfocusedTextColor = TintoTheme.claudeInk,
                    focusedIndicatorColor = TintoTheme.claudeCrail,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(x = (-16).dp) // align text nicely
            )
        }
    }
}
