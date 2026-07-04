package com.tinto.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.tinto.android.core.AuthTokenStore
import com.tinto.android.model.Cafe
import com.tinto.android.model.LoyaltyCard
import com.tinto.android.ui.activityViewModel
import com.tinto.android.ui.components.InlineTitleBar
import com.tinto.android.ui.formatIsoMonthYear
import com.tinto.android.ui.theme.Claude
import com.tinto.android.viewmodel.LoyaltyCardViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Port of the iOS `LoyaltyCardView`. */
@Composable
fun LoyaltyCardScreen(navController: NavHostController, cafe: Cafe) {
    val viewModel: LoyaltyCardViewModel = activityViewModel(key = "loyalty-${cafe.id}")
    val cards by viewModel.cards.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val token by AuthTokenStore.tokenFlow.collectAsState()
    val isSignedIn = token != null
    val scope = rememberCoroutineScope()

    LaunchedEffect(cafe.id, isSignedIn) {
        if (isSignedIn) viewModel.load(cafe.id)
    }

    val redeemableCards = cards.filter { it.status == LoyaltyCard.Status.REDEEMABLE }
    val activeCard = cards.firstOrNull { it.status == LoyaltyCard.Status.ACTIVE }
    val redeemedCards = cards.filter { it.status == LoyaltyCard.Status.REDEEMED }

    Column(
        Modifier
            .fillMaxSize()
            .background(Claude.background),
    ) {
        InlineTitleBar("Loyalty Card", onBack = { navController.popBackStack() })

        when {
            !isSignedIn -> EmptyState(Icons.Outlined.CreditCard, "Sign in to view your loyalty card.")
            isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Claude.ink)
            }
            cards.isEmpty() -> EmptyState(
                Icons.Outlined.Coffee,
                "Check in at ${cafe.name} to start earning stamps!",
            )
            else -> LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(redeemableCards, key = { it.id }) { card ->
                    LoyaltyCardTile(card, cafe.name, onRedeem = {
                        viewModel.redeem(card.id, cafe.id)
                    })
                }
                if (activeCard != null) {
                    item(key = activeCard.id) {
                        LoyaltyCardTile(activeCard, cafe.name)
                    }
                }
                if (redeemedCards.isNotEmpty()) {
                    item(key = "past-rewards-header") {
                        Text(
                            "Past Rewards",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 17.sp,
                            color = Claude.ink,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    items(redeemedCards, key = { it.id }) { card ->
                        LoyaltyCardTile(card, cafe.name)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, message: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Claude.subtle.copy(alpha = 0.4f), modifier = Modifier.size(56.dp))
        Text(
            message,
            fontSize = 15.sp,
            color = Claude.subtle,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
    }
}

/** Credit-card-proportioned tile with a 5-column stamp grid. */
@Composable
private fun LoyaltyCardTile(
    card: LoyaltyCard,
    cafeName: String,
    onRedeem: (suspend () -> Unit)? = null,
) {
    val isRedeemed = card.status == LoyaltyCard.Status.REDEEMED
    val stampsRemaining = card.goalCount - card.stampCount
    val programSince = formatIsoMonthYear(card.programStartedAt)

    val bottomLabel = when (card.status) {
        LoyaltyCard.Status.ACTIVE ->
            "Since $programSince · ${if (stampsRemaining == 1) "1 stamp to go" else "$stampsRemaining stamps to go"}"
        LoyaltyCard.Status.REDEEMABLE -> "Reward ready"
        LoyaltyCard.Status.REDEEMED -> "Since $programSince · Redeemed ✓"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (isRedeemed) Claude.background.copy(alpha = 0.6f) else Claude.background,
        shadowElevation = if (isRedeemed) 1.dp else 4.dp,
    ) {
        Column {
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                userScrollEnabled = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(((card.goalCount + 4) / 5 * 50 + 48).dp)
                    .padding(horizontal = 20.dp, vertical = 24.dp),
            ) {
                gridItems((0 until card.goalCount).toList()) { index ->
                    val filled = index < card.stampCount
                    Icon(
                        if (filled) Icons.Filled.Coffee else Icons.Outlined.Coffee,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = when {
                            isRedeemed -> Claude.subtle.copy(alpha = 0.3f)
                            filled -> Claude.crail
                            else -> Claude.subtle.copy(alpha = 0.4f)
                        },
                    )
                }
            }

            HorizontalDivider(color = Claude.sand, modifier = Modifier.padding(horizontal = 20.dp))

            if (onRedeem != null) {
                Column(
                    Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(cafeName, fontSize = 11.sp, color = Claude.subtle)
                    SlideToRedeemBar(onRedeem)
                }
            } else {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(cafeName, fontSize = 11.sp, color = Claude.subtle)
                    Text(
                        bottomLabel,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isRedeemed) Claude.subtle else Claude.ink,
                    )
                }
            }
        }
    }
}

/** Port of the iOS `SlideToRedeemBar` drag gesture. */
@Composable
private fun SlideToRedeemBar(onRedeem: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var isRedeeming by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val thumbWidth = 52.dp
    val barHeight = 44.dp

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(barHeight),
    ) {
        val maxOffsetPx = with(density) { (maxWidth - thumbWidth - 8.dp).toPx() }

        // Track
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Claude.sand),
            contentAlignment = Alignment.Center,
        ) {
            val fade = if (isRedeeming) 0f else (1f - (dragOffset / maxOffsetPx.coerceAtLeast(1f)) * 2f).coerceIn(0f, 1f)
            Text(
                "Reward ready. Slide to redeem",
                fontSize = 12.sp,
                color = Claude.subtle.copy(alpha = fade),
            )
        }

        // Thumb
        Box(
            Modifier
                .offset { IntOffset((with(density) { 4.dp.toPx() } + dragOffset).roundToInt(), 0) }
                .size(width = thumbWidth, height = barHeight)
                .clip(CircleShape)
                .background(Claude.crail)
                .pointerInput(isRedeeming) {
                    if (isRedeeming) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragOffset >= maxOffsetPx * 0.9f) {
                                dragOffset = maxOffsetPx
                                scope.launch {
                                    isRedeeming = true
                                    onRedeem()
                                    // only reached if the server returned an error — reset
                                    dragOffset = 0f
                                    isRedeeming = false
                                }
                            } else {
                                dragOffset = 0f
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragOffset = (dragOffset + dragAmount).coerceIn(0f, maxOffsetPx)
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            if (isRedeeming) {
                CircularProgressIndicator(Modifier.size(20.dp), color = Claude.background, strokeWidth = 2.dp)
            } else {
                Icon(
                    Icons.Filled.KeyboardDoubleArrowRight,
                    contentDescription = "Slide to redeem",
                    tint = Claude.background,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
