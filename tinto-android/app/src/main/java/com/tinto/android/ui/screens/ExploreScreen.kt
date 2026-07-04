package com.tinto.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.tinto.android.ui.activityViewModel
import com.tinto.android.ui.components.CardView
import com.tinto.android.ui.components.LargeTitle
import com.tinto.android.ui.navigation.Routes
import com.tinto.android.ui.theme.Claude
import com.tinto.android.viewmodel.ExploreViewModel
import kotlinx.coroutines.launch

/** Port of the iOS `ExploreView`: debounced search + cafe list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(navController: NavHostController) {
    val viewModel: ExploreViewModel = activityViewModel()
    val cafes by viewModel.cafes.collectAsState()
    val isLoading by viewModel.isLoadingCafes.collectAsState()
    val error by viewModel.cafesError.collectAsState()
    val searchText by viewModel.searchText.collectAsState()
    val scope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (cafes.isEmpty() && !isLoading) viewModel.loadCafes()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Claude.background),
    ) {
        LargeTitle("Explore")

        // Search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .background(Claude.sand, RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = Claude.subtle, modifier = Modifier.size(20.dp))
            Box(Modifier.weight(1f)) {
                if (searchText.isEmpty()) {
                    Text("Search cafes...", color = Claude.subtle, fontSize = 16.sp)
                }
                BasicTextField(
                    value = searchText,
                    onValueChange = viewModel::onSearchTextChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Claude.ink, fontSize = 16.sp),
                    cursorBrush = SolidColor(Claude.ink),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (searchText.isNotEmpty()) {
                IconButton(onClick = { viewModel.onSearchTextChange("") }, modifier = Modifier.size(20.dp)) {
                    Icon(Icons.Filled.Cancel, contentDescription = "Clear", tint = Claude.subtle)
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                scope.launch {
                    isRefreshing = true
                    viewModel.loadCafes()
                    isRefreshing = false
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                isLoading -> CenteredMessage("Looking cafes...")
                error != null -> CenteredMessage(error ?: "")
                cafes.isEmpty() -> CenteredMessage(
                    if (searchText.isEmpty()) "No cafes found." else "No cafes match your search."
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(cafes, key = { it.id }) { cafe ->
                        CardView(
                            title = cafe.name,
                            subtitle = cafe.address,
                            modifier = Modifier.clickable {
                                navController.navigate(Routes.cafeDetail(cafe))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CenteredMessage(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = Claude.subtle, fontSize = 15.sp)
    }
}
