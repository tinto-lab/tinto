package com.example.tintoandroid.ui.reviews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tintoandroid.data.model.Cafe
import com.example.tintoandroid.data.model.Review
import com.example.tintoandroid.ui.theme.TintoTheme
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewsScreen(
    cafe: Cafe,
    viewModel: ReviewViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(cafe.id) {
        viewModel.fetchReviews(cafe.id)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(cafe.name, fontWeight = FontWeight.Bold, color = TintoTheme.claudeInk) },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Header summary if reviews exist
            val summary = viewModel.summary
            if (summary != null && summary.totalCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = TintoTheme.claudeCrail,
                        modifier = Modifier.size(36.dp)
                    )
                    Column {
                        Text(
                            text = String.format("%.1f", summary.averageRating),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = TintoTheme.claudeInk
                        )
                        Text(
                            text = "${summary.totalCount} reviews",
                            fontSize = 12.sp,
                            color = TintoTheme.claudeSubtle
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                if (viewModel.isLoadingReviews) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = TintoTheme.claudeCrail)
                    }
                } else if (viewModel.reviews.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No reviews yet. Be the first!",
                            color = TintoTheme.claudeSubtle
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(viewModel.reviews) { review ->
                            ReviewRow(review = review)
                            HorizontalDivider(
                                color = TintoTheme.claudeSand,
                                modifier = Modifier.padding(top = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewRow(
    review: Review,
    modifier: Modifier = Modifier
) {
    val dateStr = SimpleDateFormat("MMM d, yyyy", Locale.US).format(review.createdAt)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = review.reviewerName,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = TintoTheme.claudeInk
            )
            Text(
                text = dateStr,
                fontSize = 12.sp,
                color = TintoTheme.claudeSubtle
            )
        }

        // Stars row
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (star in 1..5) {
                Icon(
                    imageVector = if (star <= review.rating) Icons.Default.Star else Icons.Outlined.Star,
                    contentDescription = null,
                    tint = TintoTheme.claudeCrail,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        review.comment?.let { comment ->
            Text(
                text = comment,
                fontSize = 14.sp,
                color = TintoTheme.claudeSubtle
            )
        }
    }
}
