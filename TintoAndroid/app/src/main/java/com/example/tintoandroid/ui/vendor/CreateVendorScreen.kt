package com.example.tintoandroid.ui.vendor

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.tintoandroid.data.model.Vendor
import com.example.tintoandroid.ui.theme.TintoTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateVendorScreen(
    viewModel: CreateVendorViewModel,
    existingVendor: Vendor?,
    onBack: () -> Unit,
    onSaved: (Vendor) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showNameError by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.requestLocation()
        } else {
            viewModel.locationStatus = LocationStatus.denied
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existingVendor == null) "New Venue" else "Edit Venue", fontWeight = FontWeight.Bold, color = TintoTheme.claudeInk) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TintoTheme.claudeInk)
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            if (!viewModel.nameIsValid) {
                                showNameError = true
                            } else {
                                val target = existingVendor
                                if (target != null) {
                                    viewModel.updateVendor(target.id, onSaved)
                                } else {
                                    viewModel.createVendor(onSaved)
                                }
                            }
                        },
                        enabled = !viewModel.isSaving
                    ) {
                        Text("Save", fontWeight = FontWeight.Bold, color = TintoTheme.claudeCrail)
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
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Venue Details Section
            SectionHeader(title = "Venue")
            Card(
                colors = CardDefaults.cardColors(containerColor = TintoTheme.claudeSand),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OutlinedTextField(
                        value = viewModel.name,
                        onValueChange = {
                            viewModel.name = it
                            if (showNameError && it.trim().isNotEmpty()) {
                                showNameError = false
                            }
                        },
                        label = { Text("Name") },
                        isError = showNameError,
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (showNameError) {
                        Text("Name is required", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }

                    OutlinedTextField(
                        value = viewModel.instagramUrl,
                        onValueChange = { viewModel.instagramUrl = it },
                        label = { Text("Instagram URL") },
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Contact Section
            SectionHeader(title = "Contact")
            Card(
                colors = CardDefaults.cardColors(containerColor = TintoTheme.claudeSand),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OutlinedTextField(
                        value = viewModel.email,
                        onValueChange = { viewModel.email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = viewModel.phoneNumber,
                        onValueChange = { viewModel.phoneNumber = it },
                        label = { Text("Phone") },
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Location Section
            SectionHeader(title = "Location")
            Card(
                colors = CardDefaults.cardColors(containerColor = TintoTheme.claudeSand),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OutlinedTextField(
                        value = viewModel.address,
                        onValueChange = { viewModel.address = it },
                        label = { Text("Address") },
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = viewModel.country,
                        onValueChange = { viewModel.country = it },
                        label = { Text("Country") },
                        singleLine = true,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Location Status Row
                    when (viewModel.locationStatus) {
                        LocationStatus.idle -> {
                            Button(
                                onClick = {
                                    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    if (fine || coarse) {
                                        viewModel.requestLocation()
                                    } else {
                                        permissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = TintoTheme.claudeInk),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(imageVector = Icons.Default.LocationOn, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Use My Location")
                            }
                        }
                        LocationStatus.requesting -> {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = TintoTheme.claudeCrail)
                            }
                        }
                        LocationStatus.granted -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Location acquired ✓", color = TintoTheme.claudeCrail, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    text = "Coordinates: ${String.format("%.4f", viewModel.latitude)}, ${String.format("%.4f", viewModel.longitude)}",
                                    color = TintoTheme.claudeSubtle,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        LocationStatus.denied -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Location access denied", color = TintoTheme.claudeSubtle, fontSize = 14.sp)
                                TextButton(onClick = { viewModel.locationStatus = LocationStatus.idle }) {
                                    Text("Retry", color = TintoTheme.claudeCrail, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            if (viewModel.error != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TintoTheme.claudeSand, RoundedCornerShape(8.dp))
                        .padding(16.dp)
                ) {
                    Text(text = viewModel.error ?: "", color = TintoTheme.claudeSubtle, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = TintoTheme.claudeSubtle,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = TintoTheme.claudeCrail,
    unfocusedBorderColor = TintoTheme.claudeSubtle.copy(alpha = 0.4f),
    focusedLabelColor = TintoTheme.claudeCrail,
    unfocusedLabelColor = TintoTheme.claudeSubtle,
    focusedTextColor = TintoTheme.claudeInk,
    unfocusedTextColor = TintoTheme.claudeInk,
    focusedContainerColor = TintoTheme.claudeBackground,
    unfocusedContainerColor = TintoTheme.claudeBackground
)
