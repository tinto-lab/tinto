package com.example.tintoandroid.ui.vendor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tintoandroid.data.model.Vendor
import com.example.tintoandroid.ui.theme.TintoTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VendorManagementScreen(
    viewModel: VendorManagementViewModel,
    onVendorClick: (Vendor) -> Unit,
    onCreateVendor: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        viewModel.load()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Cafes", fontWeight = FontWeight.Bold, color = TintoTheme.claudeInk) },
                actions = {
                    IconButton(onClick = onCreateVendor) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Register New Venue",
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
            } else if (viewModel.error != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = viewModel.error ?: "",
                        color = TintoTheme.claudeSubtle,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { viewModel.load() },
                        colors = ButtonDefaults.buttonColors(containerColor = TintoTheme.claudeCrail)
                    ) {
                        Text("Retry")
                    }
                }
            } else if (viewModel.vendors.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Store,
                        contentDescription = null,
                        tint = TintoTheme.claudeSubtle,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No Vendors",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TintoTheme.claudeInk
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "You have no registered venues yet.",
                        color = TintoTheme.claudeSubtle,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onCreateVendor,
                        colors = ButtonDefaults.buttonColors(containerColor = TintoTheme.claudeInk)
                    ) {
                        Text("Register Your First Venue")
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(viewModel.vendors) { vendor ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = TintoTheme.claudeSand),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onVendorClick(vendor) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = vendor.name,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TintoTheme.claudeInk
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = TintoTheme.claudeSubtle
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
