package com.tinto.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.tinto.android.ui.activityViewModel
import com.tinto.android.ui.components.CardView
import com.tinto.android.ui.components.LargeTitle
import com.tinto.android.ui.navigation.Routes
import com.tinto.android.ui.theme.Claude
import com.tinto.android.viewmodel.CafeManagementViewModel
import kotlinx.coroutines.launch

/** Port of the iOS `CafeManagementView`: the My Cafes tab for business users. */
@Composable
fun CafeManagementScreen(navController: NavHostController) {
    val viewModel: CafeManagementViewModel = activityViewModel()
    val cafes by viewModel.cafes.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { viewModel.load() }

    Column(
        Modifier
            .fillMaxSize()
            .background(Claude.background),
    ) {
        LargeTitle("My Cafes", actions = {
            IconButton(onClick = { navController.navigate(Routes.CREATE_CAFE) }) {
                Icon(Icons.Filled.Add, contentDescription = "Add cafe", tint = Claude.ink)
            }
        })

        when {
            isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Claude.ink)
            }

            error != null -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Outlined.Warning, contentDescription = null, tint = Claude.subtle, modifier = Modifier.size(48.dp))
                Text(
                    error ?: "",
                    color = Claude.subtle,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
                Button(
                    onClick = { scope.launch { viewModel.load() } },
                    colors = ButtonDefaults.buttonColors(containerColor = Claude.crail, contentColor = Claude.background),
                ) { Text("Retry") }
            }

            cafes.isEmpty() -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Outlined.Storefront, contentDescription = null, tint = Claude.subtle, modifier = Modifier.size(48.dp))
                Text(
                    "No Cafes",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Claude.ink,
                    modifier = Modifier.padding(top = 16.dp),
                )
                Text(
                    "You have no registered venues yet.",
                    color = Claude.subtle,
                    modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
                )
                Button(
                    onClick = { navController.navigate(Routes.CREATE_CAFE) },
                    colors = ButtonDefaults.buttonColors(containerColor = Claude.ink, contentColor = Claude.background),
                ) { Text("Register Your First Venue") }
            }

            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(cafes, key = { it.id }) { cafe ->
                    CardView(
                        title = cafe.name,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { navController.navigate(Routes.cafeOwnerDetail(cafe)) },
                    )
                }
            }
        }
    }
}
