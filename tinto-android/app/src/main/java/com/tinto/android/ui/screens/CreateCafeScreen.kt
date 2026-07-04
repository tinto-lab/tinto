package com.tinto.android.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import com.tinto.android.model.Cafe
import com.tinto.android.ui.activityViewModel
import com.tinto.android.ui.components.ErrorAlert
import com.tinto.android.ui.components.InlineTitleBar
import com.tinto.android.ui.navigation.Routes
import com.tinto.android.ui.theme.Claude
import com.tinto.android.viewmodel.CafeManagementViewModel
import com.tinto.android.viewmodel.CreateCafeViewModel
import com.tinto.android.viewmodel.LocationStatus
import kotlinx.coroutines.launch

/** Port of the iOS `CreateCafeView` (create + edit modes). */
@Composable
fun CreateCafeScreen(navController: NavHostController, existingCafe: Cafe?) {
    val viewModel: CreateCafeViewModel = activityViewModel(
        key = "createCafe-${existingCafe?.id ?: "new"}",
    ) { CreateCafeViewModel(existingCafe) }
    val managementViewModel: CafeManagementViewModel = activityViewModel()

    val name by viewModel.name.collectAsState()
    val address by viewModel.address.collectAsState()
    val country by viewModel.country.collectAsState()
    val email by viewModel.email.collectAsState()
    val phoneNumber by viewModel.phoneNumber.collectAsState()
    val instagramUrl by viewModel.instagramUrl.collectAsState()
    val latitude by viewModel.latitude.collectAsState()
    val longitude by viewModel.longitude.collectAsState()
    val locationStatus by viewModel.locationStatus.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val error by viewModel.error.collectAsState()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showNameError by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) viewModel.fetchLocation(context) else viewModel.onPermissionDenied()
    }

    fun requestLocation() {
        val fineGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (fineGranted) {
            viewModel.fetchLocation(context)
        } else {
            viewModel.onRequestingLocation()
            permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Claude.background),
    ) {
        InlineTitleBar(
            title = if (existingCafe == null) "New Venue" else "Edit Venue",
            onBack = { navController.popBackStack() },
            actions = {
                if (isSaving) {
                    CircularProgressIndicator(Modifier.size(24.dp), color = Claude.ink, strokeWidth = 2.dp)
                } else {
                    TextButton(onClick = {
                        if (!viewModel.nameIsValid) {
                            showNameError = true
                            return@TextButton
                        }
                        scope.launch {
                            val cafe = if (existingCafe != null) {
                                viewModel.updateCafe(existingCafe.id)
                            } else {
                                viewModel.createCafe()
                            }
                            if (cafe != null) {
                                managementViewModel.load()
                                navController.popBackStack(Routes.CAFE_MANAGEMENT, inclusive = false)
                                navController.navigate(Routes.cafeOwnerDetail(cafe))
                            }
                        }
                    }) { Text("Save", color = Claude.ink, fontWeight = FontWeight.Bold) }
                }
            },
        )

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionLabel("VENUE")
            FormField("Name", name) {
                viewModel.name.value = it
                if (showNameError && it.isNotEmpty()) showNameError = false
            }
            if (showNameError) {
                Text("Name is required", fontSize = 12.sp, color = Claude.crail)
            }
            FormField("Instagram URL", instagramUrl) { viewModel.instagramUrl.value = it }

            SectionLabel("CONTACT")
            FormField("Email", email) { viewModel.email.value = it }
            FormField("Phone", phoneNumber) { viewModel.phoneNumber.value = it }

            SectionLabel("LOCATION")
            FormField("Address", address) { viewModel.address.value = it }
            FormField("Country", country) { viewModel.country.value = it }

            when (locationStatus) {
                LocationStatus.IDLE -> Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { requestLocation() }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.MyLocation, contentDescription = null, tint = Claude.ink, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Use My Location", color = Claude.ink, fontSize = 15.sp)
                }

                LocationStatus.REQUESTING -> Row(
                    Modifier.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Claude.ink, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Getting location…", color = Claude.subtle, fontSize = 15.sp)
                }

                LocationStatus.GRANTED -> Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Claude.ink, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    if (latitude != null && longitude != null) {
                        Text(
                            String.format("%.5f, %.5f", latitude, longitude),
                            fontSize = 12.sp,
                            color = Claude.subtle,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { requestLocation() }) {
                        Text("Update", fontSize = 12.sp, color = Claude.subtle)
                    }
                }

                LocationStatus.DENIED -> Row(
                    Modifier.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.LocationOff, contentDescription = null, tint = Claude.subtle, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Location unavailable", color = Claude.subtle, fontSize = 15.sp)
                }
            }

            Spacer(Modifier.padding(bottom = 24.dp))
        }
    }

    ErrorAlert(message = error, onDismiss = { viewModel.clearError() })
}

@Composable
private fun SectionLabel(label: String) {
    Text(
        label,
        fontSize = 12.sp,
        color = Claude.subtle,
        modifier = Modifier.padding(top = 12.dp),
    )
}
