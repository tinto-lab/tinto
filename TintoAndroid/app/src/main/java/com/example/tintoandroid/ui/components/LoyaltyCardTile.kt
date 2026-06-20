package com.example.tintoandroid.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tintoandroid.data.model.LoyaltyCard
import com.example.tintoandroid.ui.theme.TintoTheme
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun LoyaltyCardTile(
    card: LoyaltyCard,
    cafeName: String,
    modifier: Modifier = Modifier,
    onRedeem: (suspend () -> Unit)? = null
) {
    val isRedeemed = card.status == LoyaltyCard.Status.redeemed
    val stampsRemaining = (card.goalCount - card.stampCount).coerceAtLeast(0)
    val programSince = SimpleDateFormat("MMM yyyy", Locale.US).format(card.programStartedAt)

    val bottomLabel = when (card.status) {
        LoyaltyCard.Status.active -> "Since $programSince · ${
            if (stampsRemaining == 1) "1 stamp to go" else "$stampsRemaining stamps to go"
        }"
        LoyaltyCard.Status.redeemable -> "Reward ready"
        LoyaltyCard.Status.redeemed -> "Since $programSince · Redeemed ✓"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isRedeemed) {
                TintoTheme.claudeBackground.copy(alpha = 0.6f)
            } else {
                TintoTheme.claudeBackground
            }
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isRedeemed) 0.dp else 4.dp
        )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Stamps grid
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(card.goalCount) { index ->
                        val isStamped = index < card.stampCount
                        val tint = when {
                            isRedeemed -> TintoTheme.claudeSubtle.copy(alpha = 0.3f)
                            isStamped -> TintoTheme.claudeCrail
                            else -> TintoTheme.claudeSubtle.copy(alpha = 0.4f)
                        }

                        Icon(
                            imageVector = Icons.Filled.LocalCafe,
                            contentDescription = if (isStamped) "Stamped coffee cup" else "Empty coffee cup",
                            tint = tint,
                            modifier = Modifier
                                .size(28.dp)
                                .aspectRatio(1f)
                        )
                    }
                }
            }

            HorizontalDivider(
                color = TintoTheme.claudeSand,
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            // Bottom section
            if (onRedeem != null && card.status == LoyaltyCard.Status.redeemable) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = cafeName,
                        color = TintoTheme.claudeSubtle,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    SlideToRedeemBar(onRedeem = onRedeem)
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Column {
                        Text(
                            text = cafeName,
                            color = TintoTheme.claudeSubtle,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = bottomLabel,
                            color = if (isRedeemed) TintoTheme.claudeSubtle else TintoTheme.claudeInk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
