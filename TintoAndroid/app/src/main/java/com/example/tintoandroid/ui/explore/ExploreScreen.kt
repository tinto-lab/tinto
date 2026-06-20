package com.example.tintoandroid.ui.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tintoandroid.data.model.Cafe
import com.example.tintoandroid.ui.theme.TintoTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    viewModel: ExploreViewModel,
    onCafeClick: (Cafe) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        if (viewModel.cafes.isEmpty() && !viewModel.isLoadingCafes) {
            viewModel.loadCafes()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Explore", fontWeight = FontWeight.Bold, color = TintoTheme.claudeInk) },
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
            // Search Bar
            OutlinedTextField(
                value = viewModel.searchText,
                onValueChange = { viewModel.searchText = it },
                placeholder = { Text("Search cafes...", color = TintoTheme.claudeSubtle) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = TintoTheme.claudeSubtle
                    )
                },
                trailingIcon = {
                    if (viewModel.searchText.isNotEmpty()) {
                        IconButton(onClick = { viewModel.searchText = "" }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search",
                                tint = TintoTheme.claudeSubtle
                            )
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TintoTheme.claudeCrail,
                    unfocusedBorderColor = TintoTheme.claudeSubtle.copy(alpha = 0.4f),
                    focusedContainerColor = TintoTheme.claudeSand,
                    unfocusedContainerColor = TintoTheme.claudeSand,
                    focusedTextColor = TintoTheme.claudeInk,
                    unfocusedTextColor = TintoTheme.claudeInk
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            // Pull to refresh / List container
            PullToRefreshBox(
                isRefreshing = viewModel.isLoadingCafes,
                onRefresh = { viewModel.loadCafes() },
                modifier = Modifier.weight(1f)
            ) {
                if (viewModel.cafesError != null) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = viewModel.cafesError ?: "",
                            color = TintoTheme.claudeSubtle,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else if (viewModel.cafes.isEmpty() && !viewModel.isLoadingCafes) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (viewModel.searchText.isEmpty()) "No cafes found." else "No cafes match your search.",
                            color = TintoTheme.claudeSubtle
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(viewModel.cafes) { cafe ->
                            CardView(
                                title = cafe.name,
                                subtitle = cafe.address,
                                onClick = { onCafeClick(cafe) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardView(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = TintoTheme.claudeBackground),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 4.dp, shape = RoundedCornerShape(12.dp), ambientColor = TintoTheme.claudeInk.copy(alpha = 0.08f), spotColor = TintoTheme.claudeInk.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TintoTheme.claudeInk
            )

            if (subtitle != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    color = TintoTheme.claudeSubtle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
