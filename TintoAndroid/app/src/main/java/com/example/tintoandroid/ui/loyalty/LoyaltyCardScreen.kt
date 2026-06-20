package com.example.tintoandroid.ui.loyalty

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tintoandroid.data.model.LoyaltyCard
import com.example.tintoandroid.ui.components.LoyaltyCardTile
import com.example.tintoandroid.ui.theme.TintoTheme
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoyaltyCardScreen(
    vendorId: UUID,
    cafeName: String,
    viewModel: LoyaltyCardViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(vendorId) {
        viewModel.load(vendorId)
    }

    val activeCard = viewModel.cards.firstOrNull { it.status == LoyaltyCard.Status.active }
    val redeemableCards = viewModel.cards.filter { it.status == LoyaltyCard.Status.redeemable }
    val redeemedCards = viewModel.cards.filter { it.status == LoyaltyCard.Status.redeemed }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Loyalty Card", fontWeight = FontWeight.Bold, color = TintoTheme.claudeInk) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TintoTheme.claudeInk
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TintoTheme.claudeBackground)
            )
        },
        containerColor = TintoTheme.claudeBackground,
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (viewModel.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = TintoTheme.claudeCrail)
                }
            } else if (viewModel.cards.isEmpty()) {
                EmptyCardState(cafeName = cafeName)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    items(redeemableCards) { card ->
                        LoyaltyCardTile(
                            card = card,
                            cafeName = cafeName,
                            onRedeem = { viewModel.redeem(card.id, vendorId) }
                        )
                    }

                    activeCard?.let { card ->
                        item {
                            LoyaltyCardTile(card = card, cafeName = cafeName)
                        }
                    }

                    if (redeemedCards.isNotEmpty()) {
                        item {
                            Text(
                                text = "Past Rewards",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = TintoTheme.claudeInk,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }

                        items(redeemedCards) { card ->
                            LoyaltyCardTile(card = card, cafeName = cafeName)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCardState(
    cafeName: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.LocalCafe,
            contentDescription = null,
            tint = TintoTheme.claudeSubtle.copy(alpha = 0.4f),
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Check in at $cafeName to start earning stamps!",
            fontSize = 14.sp,
            color = TintoTheme.claudeSubtle,
            textAlign = TextAlign.Center
        )
    }
}
