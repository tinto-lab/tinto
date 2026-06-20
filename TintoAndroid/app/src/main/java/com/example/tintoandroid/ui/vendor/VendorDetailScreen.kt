package com.example.tintoandroid.ui.vendor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tintoandroid.data.model.LoyaltyProgram
import com.example.tintoandroid.data.model.Vendor
import com.example.tintoandroid.ui.theme.TintoTheme
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VendorDetailScreen(
    viewModel: VendorDetailViewModel,
    onBack: () -> Unit,
    onEditVendor: (Vendor) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateSheet by remember { mutableStateOf(false) }
    var goalCountInput by remember { mutableIntStateOf(5) }

    LaunchedEffect(Unit) {
        viewModel.load()
        viewModel.reloadVendor()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(viewModel.vendor.name, fontWeight = FontWeight.Bold, color = TintoTheme.claudeInk) },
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
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Venue Details",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TintoTheme.claudeSubtle
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { onEditVendor(viewModel.vendor) }) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Details",
                        tint = TintoTheme.claudeInk
                    )
                }
            }

            VendorInfoCard(vendor = viewModel.vendor)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Loyalty Programs",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TintoTheme.claudeSubtle
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    goalCountInput = 5
                    showCreateSheet = true
                }) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Program",
                        tint = TintoTheme.claudeInk
                    )
                }
            }

            if (viewModel.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = TintoTheme.claudeCrail)
                }
            } else if (viewModel.programs.isEmpty()) {
                EmptyProgramsState(onCreateClick = {
                    goalCountInput = 5
                    showCreateSheet = true
                })
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    viewModel.programs.forEach { program ->
                        ProgramRow(
                            program = program,
                            stats = viewModel.statsMap[program.id],
                            isSaving = viewModel.isSaving,
                            onToggleActive = {
                                viewModel.setActive(!program.active, program)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        AlertDialog(
            onDismissRequest = { showCreateSheet = false },
            title = { Text("New Loyalty Program", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Select stamp goal count:")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(5, 8, 10).forEach { count ->
                            val isSelected = goalCountInput == count
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) TintoTheme.claudeCrail else TintoTheme.claudeSand)
                                    .clickable { goalCountInput = count },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$count stamps",
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else TintoTheme.claudeInk
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createProgram(goalCountInput)
                        showCreateSheet = false
                    },
                    enabled = !viewModel.isSaving
                ) {
                    Text("Create", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateSheet = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun VendorInfoCard(vendor: Vendor) {
    val hasDetails = vendor.address != null || vendor.country != null ||
            vendor.email != null || vendor.phoneNumber != null ||
            vendor.instagramUrl != null

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = TintoTheme.claudeSand),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!hasDetails) {
                Text(
                    text = "No details yet",
                    fontSize = 14.sp,
                    color = TintoTheme.claudeSubtle
                )
            } else {
                vendor.address?.let { addr ->
                    val displayAddr = vendor.country?.let { "$addr, $it" } ?: addr
                    InfoRowSimple(icon = Icons.Default.LocationOn, value = displayAddr)
                }
                vendor.email?.let { email ->
                    InfoRowSimple(icon = Icons.Default.Email, value = email)
                }
                vendor.phoneNumber?.let { phone ->
                    InfoRowSimple(icon = Icons.Default.Phone, value = phone)
                }
                vendor.instagramUrl?.let { insta ->
                    InfoRowSimple(icon = Icons.Default.CameraAlt, value = insta)
                }
            }
        }
    }
}

@Composable
private fun InfoRowSimple(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = TintoTheme.claudeSubtle, modifier = Modifier.size(16.dp))
        Text(text = value, fontSize = 14.sp, color = TintoTheme.claudeInk)
    }
}

@Composable
private fun EmptyProgramsState(onCreateClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Star,
            contentDescription = null,
            tint = TintoTheme.claudeSubtle,
            modifier = Modifier.size(48.dp)
        )
        Text(
            text = "No Programs Yet",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = TintoTheme.claudeInk
        )
        Text(
            text = "Create a loyalty program to start rewarding your customers.",
            color = TintoTheme.claudeSubtle,
            fontSize = 14.sp
        )
        Button(
            onClick = onCreateClick,
            colors = ButtonDefaults.buttonColors(containerColor = TintoTheme.claudeInk)
        ) {
            Text("Create First Program")
        }
    }
}

@Composable
private fun ProgramRow(
    program: LoyaltyProgram,
    stats: com.example.tintoandroid.data.model.ProgramStats?,
    isSaving: Boolean,
    onToggleActive: () -> Unit
) {
    val dateStr = SimpleDateFormat("MMM d, yyyy", Locale.US).format(program.createdAt)

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (program.active) TintoTheme.claudeSand else TintoTheme.claudeSand.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${program.goalCount} Stamp Program",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (program.active) TintoTheme.claudeInk else TintoTheme.claudeSubtle
                    )
                    Text(
                        text = "Created on $dateStr",
                        fontSize = 12.sp,
                        color = TintoTheme.claudeSubtle
                    )
                }

                Button(
                    onClick = onToggleActive,
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (program.active) TintoTheme.claudeInk else TintoTheme.claudeCrail
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text(
                        text = if (program.active) "Archive" else "Restore",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (stats != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatBox(label = "Active Cards", count = stats.activeCount, active = program.active)
                    StatBox(label = "Redeemable", count = stats.redeemableCount, active = program.active)
                    StatBox(label = "Redeemed", count = stats.redeemedCount, active = program.active)
                }
            }
        }
    }
}

@Composable
private fun StatBox(label: String, count: Int, active: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = count.toString(), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (active) TintoTheme.claudeInk else TintoTheme.claudeSubtle)
        Text(text = label, fontSize = 10.sp, color = TintoTheme.claudeSubtle)
    }
}
