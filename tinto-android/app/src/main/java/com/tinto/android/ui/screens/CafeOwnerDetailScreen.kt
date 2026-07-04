package com.tinto.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.tinto.android.model.Cafe
import com.tinto.android.model.LoyaltyProgram
import com.tinto.android.model.ProgramStats
import com.tinto.android.ui.activityViewModel
import com.tinto.android.ui.components.ErrorAlert
import com.tinto.android.ui.components.InlineTitleBar
import com.tinto.android.ui.formatIsoDate
import com.tinto.android.ui.navigation.Routes
import com.tinto.android.ui.theme.Claude
import com.tinto.android.viewmodel.CafeOwnerViewModel
import kotlinx.coroutines.launch

/** Port of the iOS `CafeOwnerDetailView`: venue card + loyalty program management. */
@Composable
fun CafeOwnerDetailScreen(navController: NavHostController, cafe: Cafe) {
    val viewModel: CafeOwnerViewModel = activityViewModel(key = "owner-${cafe.id}") { CafeOwnerViewModel(cafe) }
    val currentCafe by viewModel.cafe.collectAsState()
    val programs by viewModel.programs.collectAsState()
    val statsMap by viewModel.statsMap.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val error by viewModel.error.collectAsState()
    val scope = rememberCoroutineScope()

    var showCreateSheet by remember { mutableStateOf(false) }

    LaunchedEffect(cafe.id) {
        viewModel.load()
        viewModel.reloadCafe()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Claude.background),
    ) {
        InlineTitleBar(currentCafe.name, onBack = { navController.popBackStack() })

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // Venue section
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Venue", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Claude.subtle)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { navController.navigate(Routes.cafeDetailOwner(currentCafe)) }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit venue", tint = Claude.ink)
                    }
                }
                CafeInfoCard(currentCafe)
            }

            // Loyalty programs section
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Loyalty Programs", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Claude.subtle)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { showCreateSheet = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "New program", tint = Claude.ink)
                    }
                }

                when {
                    isLoading -> Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator(color = Claude.ink) }

                    programs.isEmpty() -> EmptyProgramsState(onCreate = { showCreateSheet = true })

                    else -> programs.forEach { program ->
                        ProgramRow(
                            program = program,
                            stats = statsMap[program.id],
                            isSaving = isSaving,
                            onToggleActive = {
                                scope.launch { viewModel.setActive(!program.active, program) }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateProgramDialog(
            onCreate = { goalCount ->
                scope.launch {
                    viewModel.createProgram(goalCount)
                    showCreateSheet = false
                }
            },
            onDismiss = { showCreateSheet = false },
        )
    }

    ErrorAlert(message = error, onDismiss = { viewModel.clearError() })
}

@Composable
private fun CafeInfoCard(cafe: Cafe) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Claude.background,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val place = when {
                cafe.address.isNotEmpty() && cafe.country.isNotEmpty() -> "${cafe.address}, ${cafe.country}"
                cafe.address.isNotEmpty() -> cafe.address
                else -> cafe.country
            }
            if (place.isNotEmpty()) SmallInfoRow(Icons.Outlined.Place, place)
            cafe.email?.let { SmallInfoRow(Icons.Outlined.Email, it) }
            cafe.phoneNumber?.let { SmallInfoRow(Icons.Outlined.Phone, it) }
            cafe.instagramUrl?.let { SmallInfoRow(Icons.Outlined.CameraAlt, it) }
        }
    }
}

@Composable
private fun SmallInfoRow(icon: ImageVector, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = Claude.subtle, modifier = Modifier.size(18.dp))
        Text(value, fontSize = 15.sp, color = Claude.ink)
    }
}

@Composable
private fun EmptyProgramsState(onCreate: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(Icons.Outlined.StarOutline, contentDescription = null, tint = Claude.subtle, modifier = Modifier.size(48.dp))
        Text("No Programs Yet", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Claude.ink)
        Text(
            "Create a loyalty program to start rewarding your customers.",
            color = Claude.subtle,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = onCreate,
            colors = ButtonDefaults.buttonColors(containerColor = Claude.ink, contentColor = Claude.background),
        ) { Text("Create First Program") }
    }
}

@Composable
private fun ProgramRow(
    program: LoyaltyProgram,
    stats: ProgramStats?,
    isSaving: Boolean,
    onToggleActive: () -> Unit,
) {
    var showConfirmation by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Claude.background,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${program.goalCount} check-ins",
                    fontWeight = FontWeight.Medium,
                    color = Claude.ink,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (program.active) "Active" else "Archived",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (program.active) Claude.ink else Claude.subtle,
                    modifier = Modifier
                        .border(
                            1.dp,
                            if (program.active) Claude.ink else Claude.subtle,
                            CircleShape,
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(formatIsoDate(program.createdAt), fontSize = 12.sp, color = Claude.subtle)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { showConfirmation = true }, enabled = !isSaving) {
                    Text(
                        if (program.active) "Archive" else "Restore",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (program.active) Claude.crail else Claude.subtle,
                    )
                }
            }

            if (stats != null) {
                HorizontalDivider(color = Claude.sand)
                Row {
                    StatCell("Active", stats.activeCount, Modifier.weight(1f))
                    VerticalStatDivider()
                    StatCell("Redeemable", stats.redeemableCount, Modifier.weight(1f))
                    VerticalStatDivider()
                    StatCell("Redeemed", stats.redeemedCount, Modifier.weight(1f))
                }
            }
        }
    }

    if (showConfirmation) {
        AlertDialog(
            onDismissRequest = { showConfirmation = false },
            title = { Text(if (program.active) "Archive this program?" else "Restore this program?") },
            text = {
                Text(
                    if (program.active) {
                        "Customers won't be able to earn new stamps. Existing loyalty cards won't be affected."
                    } else {
                        "Customers will be able to earn stamps on this program again."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmation = false
                    onToggleActive()
                }) {
                    Text(
                        if (program.active) "Yes, archive it" else "Yes, restore it",
                        color = Claude.crail,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmation = false }) { Text("Cancel", color = Claude.ink) }
            },
            containerColor = Claude.background,
            titleContentColor = Claude.ink,
            textContentColor = Claude.subtle,
        )
    }
}

@Composable
private fun VerticalStatDivider() {
    Box(
        Modifier
            .width(1.dp)
            .height(40.dp)
            .background(Claude.sand),
    )
}

@Composable
private fun StatCell(label: String, count: Int, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text("$count", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Claude.ink)
        Text(label, fontSize = 11.sp, color = Claude.subtle)
    }
}

/** Port of the iOS `CafeProgramSheet`: goal-count stepper. */
@Composable
private fun CreateProgramDialog(onCreate: (Int) -> Unit, onDismiss: () -> Unit) {
    var goalCount by remember { mutableIntStateOf(5) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Program") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("How many check-ins to earn a reward?")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$goalCount check-ins", color = Claude.ink, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { if (goalCount > 1) goalCount-- }, enabled = goalCount > 1) {
                        Icon(Icons.Filled.Remove, contentDescription = "Fewer", tint = Claude.ink)
                    }
                    IconButton(onClick = { if (goalCount < 50) goalCount++ }, enabled = goalCount < 50) {
                        Icon(Icons.Filled.Add, contentDescription = "More", tint = Claude.ink)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(goalCount) }) { Text("Create", color = Claude.ink, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Claude.ink) }
        },
        containerColor = Claude.background,
        titleContentColor = Claude.ink,
        textContentColor = Claude.subtle,
    )
}
