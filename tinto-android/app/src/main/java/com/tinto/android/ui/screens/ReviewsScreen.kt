package com.tinto.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.tinto.android.core.AuthTokenStore
import com.tinto.android.model.Cafe
import com.tinto.android.model.ReportableType
import com.tinto.android.model.Review
import com.tinto.android.ui.activityViewModel
import com.tinto.android.ui.components.InlineTitleBar
import com.tinto.android.ui.formatIsoDate
import com.tinto.android.ui.theme.Claude
import com.tinto.android.viewmodel.ReviewViewModel
import kotlinx.coroutines.launch

/** Port of the iOS `ReviewsView`. */
@Composable
fun ReviewsScreen(navController: NavHostController, cafe: Cafe) {
    val viewModel: ReviewViewModel = activityViewModel(key = "review-${cafe.id}")
    val reviews by viewModel.reviews.collectAsState()
    val summary by viewModel.summary.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(cafe.id) { viewModel.fetchReviews(cafe.id) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Claude.background),
    ) {
        InlineTitleBar(cafe.name, onBack = { navController.popBackStack() })

        LazyColumn(Modifier.fillMaxSize()) {
            val s = summary
            if (s != null && s.totalCount > 0) {
                item {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = Claude.subtle, modifier = Modifier.size(36.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                String.format("%.1f", s.averageRating),
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                color = Claude.ink,
                            )
                            Text("${s.totalCount} reviews", fontSize = 15.sp, color = Claude.subtle)
                        }
                    }
                }
            }

            when {
                isLoading -> item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator(color = Claude.ink) }
                }
                reviews.isEmpty() -> item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("No reviews yet. Be the first!", fontSize = 15.sp, color = Claude.subtle) }
                }
                else -> items(reviews, key = { it.id }) { review ->
                    ReviewRow(review, onReported = {
                        scope.launch {
                            viewModel.fetchReviews(cafe.id)
                            viewModel.fetchSummary(cafe.id)
                        }
                    })
                    HorizontalDivider(color = Claude.sand, modifier = Modifier.padding(start = 16.dp))
                }
            }
        }
    }
}

@Composable
internal fun ReviewRow(review: Review, onReported: () -> Unit = {}) {
    val token by AuthTokenStore.tokenFlow.collectAsState()
    var showMenu by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(review.reviewerName, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Claude.ink)
            Spacer(Modifier.weight(1f))
            Text(formatIsoDate(review.createdAt), fontSize = 12.sp, color = Claude.subtle)
            if (token != null) {
                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.MoreHoriz, contentDescription = "More", tint = Claude.subtle, modifier = Modifier.size(16.dp))
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Report", color = Claude.crail) },
                            leadingIcon = { Icon(Icons.Outlined.Flag, contentDescription = null, tint = Claude.crail) },
                            onClick = {
                                showMenu = false
                                showReport = true
                            },
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            (1..5).forEach { star ->
                Icon(
                    if (star <= review.rating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = null,
                    tint = Claude.subtle,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        review.comment?.let {
            Text(it, fontSize = 15.sp, color = Claude.subtle)
        }
    }

    if (showReport) {
        ReportContentSheet(
            contentType = ReportableType.REVIEW,
            contentId = review.id,
            onReported = onReported,
            onDismiss = { showReport = false },
        )
    }
}
