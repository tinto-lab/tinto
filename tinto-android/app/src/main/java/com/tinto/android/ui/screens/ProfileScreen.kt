package com.tinto.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tinto.android.auth.AuthenticationService
import com.tinto.android.model.UserMode
import com.tinto.android.ui.components.LargeTitle
import com.tinto.android.ui.theme.Claude
import com.tinto.android.viewmodel.AuthenticationViewModel
import com.tinto.android.viewmodel.ProfileViewModel
import kotlinx.coroutines.launch

private const val EMAIL_PASSWORD_MIN_LENGTH = 8

/** Port of the iOS `ProfileView` (authenticated + unauthenticated states). */
@Composable
fun ProfileScreen(authViewModel: AuthenticationViewModel) {
    val currentUser by authViewModel.currentUser.collectAsState()
    if (currentUser != null) {
        AuthenticatedProfile(authViewModel)
    } else {
        UnauthenticatedProfile(authViewModel)
    }
    if (authViewModel.needsNameSetup) {
        NameSetupSheet(authViewModel)
    }
}

// MARK: - Authenticated

@Composable
private fun AuthenticatedProfile(authViewModel: AuthenticationViewModel) {
    val profileViewModel: ProfileViewModel = viewModel()
    val user = authViewModel.currentUser.collectAsState().value ?: return
    val activeMode by authViewModel.activeMode.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showBusinessSignup by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showNameEdit by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Claude.background)
            .verticalScroll(rememberScrollState()),
    ) {
        LargeTitle("Profile")

        SectionHeader("Mode")
        SettingsCard {
            ModePicker(
                selected = activeMode ?: UserMode.CUSTOMER,
                onSelect = { selected ->
                    if (selected == UserMode.BUSINESS && !user.isBusiness) {
                        showBusinessSignup = true
                    } else {
                        authViewModel.setActiveMode(selected)
                    }
                },
            )
        }

        SectionHeader("Account")
        SettingsCard {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { showNameEdit = true }
                    .padding(16.dp),
            ) {
                Text("Name", color = Claude.ink, fontSize = 16.sp)
                Spacer(Modifier.weight(1f))
                Text(user.name ?: "", color = Claude.subtle, fontSize = 16.sp)
            }
            androidx.compose.material3.HorizontalDivider(color = Claude.sand)
            Row(Modifier.padding(16.dp)) {
                Text("Email", color = Claude.ink, fontSize = 16.sp)
                Spacer(Modifier.weight(1f))
                Text(user.email, color = Claude.subtle, fontSize = 16.sp)
            }
        }

        SectionHeader("")
        SettingsCard {
            Text(
                "Sign Out",
                color = Claude.crail,
                fontSize = 16.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { authViewModel.signOut(context) }
                    .padding(16.dp),
            )
            androidx.compose.material3.HorizontalDivider(color = Claude.sand)
            Text(
                "Delete Account",
                color = Claude.crail,
                fontSize = 16.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDeleteConfirmation = true }
                    .padding(16.dp),
            )
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete Account?") },
            text = {
                Text(
                    "This action cannot be undone. All your data, including check-ins and reviews, " +
                        "will be permanently deleted."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirmation = false
                    scope.launch { authViewModel.deleteAccount(context) }
                }) { Text("Delete Permanently", color = Claude.crail) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) { Text("Cancel", color = Claude.ink) }
            },
            containerColor = Claude.background,
            titleContentColor = Claude.ink,
            textContentColor = Claude.subtle,
        )
    }

    if (showNameEdit) {
        NameEditSheet(
            profileViewModel = profileViewModel,
            authViewModel = authViewModel,
            onDismiss = { showNameEdit = false },
        )
    }

    if (showBusinessSignup) {
        BusinessSignupSheet(authViewModel, onDismiss = { showBusinessSignup = false })
    }
}

@Composable
private fun SectionHeader(title: String) {
    if (title.isNotEmpty()) {
        Text(
            title.uppercase(),
            fontSize = 12.sp,
            color = Claude.subtle,
            modifier = Modifier.padding(start = 32.dp, top = 20.dp, bottom = 6.dp),
        )
    } else {
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(12.dp),
        color = Claude.sand.copy(alpha = 0.5f),
    ) {
        Column { content() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModePicker(selected: UserMode, onSelect: (UserMode) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
    ) {
        SegmentedButton(
            selected = selected == UserMode.CUSTOMER,
            onClick = { onSelect(UserMode.CUSTOMER) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            colors = SegmentedButtonDefaults.colors(
                activeContainerColor = Claude.ink,
                activeContentColor = Claude.background,
                inactiveContainerColor = Claude.background,
                inactiveContentColor = Claude.ink,
            ),
        ) { Text("Customer") }
        SegmentedButton(
            selected = selected == UserMode.BUSINESS,
            onClick = { onSelect(UserMode.BUSINESS) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            colors = SegmentedButtonDefaults.colors(
                activeContainerColor = Claude.ink,
                activeContentColor = Claude.background,
                inactiveContainerColor = Claude.background,
                inactiveContentColor = Claude.ink,
            ),
        ) { Text("Owner") }
    }
}

// MARK: - Unauthenticated

@Composable
private fun UnauthenticatedProfile(authViewModel: AuthenticationViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isLoading by authViewModel.isLoading.collectAsState()
    val errorMessage by authViewModel.errorMessage.collectAsState()
    var showEmailAuth by remember { mutableStateOf(false) }

    val googleConfigured = remember { AuthenticationService().isGoogleSignInConfigured }

    Box(
        Modifier
            .fillMaxSize()
            .background(Claude.background),
    ) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))

            Icon(
                Icons.Filled.Coffee,
                contentDescription = null,
                tint = Claude.subtle,
                modifier = Modifier.size(72.dp),
            )
            Text(
                "Tinto",
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = Claude.ink,
                modifier = Modifier.padding(top = 12.dp),
            )

            Spacer(Modifier.weight(1f))

            Column(
                Modifier.padding(bottom = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                if (googleConfigured) {
                    Button(
                        onClick = { scope.launch { authViewModel.signInWithGoogle(context) } },
                        enabled = !isLoading,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Claude.background,
                            contentColor = Claude.ink,
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Claude.subtle.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 40.dp)
                            .height(50.dp),
                    ) {
                        Text("Sign in with Google", fontWeight = FontWeight.Medium)
                    }
                } else {
                    Text("Google Sign In not configured", color = Claude.subtle, fontSize = 15.sp)
                }

                errorMessage?.let {
                    Text(
                        it,
                        fontSize = 12.sp,
                        color = Claude.subtle,
                        modifier = Modifier
                            .padding(horizontal = 40.dp)
                            .background(Claude.sand, RoundedCornerShape(8.dp))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }

                // Email/password is a secondary path — kept deliberately muted.
                TextButton(onClick = {
                    authViewModel.clearError()
                    showEmailAuth = true
                }) {
                    Text(
                        "Sign in with email",
                        fontSize = 13.sp,
                        color = Claude.subtle,
                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                    )
                }
            }
        }

        if (isLoading && !showEmailAuth) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Claude.ink.copy(alpha = 0.3f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Claude.ink)
            }
        }
    }

    if (showEmailAuth) {
        EmailAuthSheet(authViewModel, onDismiss = {
            showEmailAuth = false
            authViewModel.clearError()
        })
    }
}

// MARK: - Email / Password Sheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmailAuthSheet(authViewModel: AuthenticationViewModel, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val errorMessage by authViewModel.errorMessage.collectAsState()

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var isRegistering by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }

    val canSubmit = email.trim().isNotEmpty() && password.isNotEmpty() && !isSubmitting

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Claude.background) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !isRegistering,
                    onClick = { isRegistering = false; authViewModel.clearError() },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) { Text("Sign In") }
                SegmentedButton(
                    selected = isRegistering,
                    onClick = { isRegistering = true; authViewModel.clearError() },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) { Text("Create Account") }
            }

            if (isRegistering) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Claude.sand, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = Claude.crail, modifier = Modifier.size(20.dp))
                    Text(
                        "Tinto can't reset forgotten passwords yet. If you lose this password, getting back " +
                            "into your account needs manual review, takes time, and isn't guaranteed. For the " +
                            "most reliable access, sign in with Google instead.",
                        fontSize = 13.sp,
                        color = Claude.ink,
                    )
                }

                AuthField(name, { name = it }, "Name (optional)")
            }

            AuthField(email, { email = it }, "Email", keyboardType = KeyboardType.Email)
            AuthField(password, { password = it }, "Password", isPassword = true)

            if (isRegistering) {
                Text(
                    "Use at least $EMAIL_PASSWORD_MIN_LENGTH characters.",
                    fontSize = 12.sp,
                    color = Claude.subtle,
                )
            }

            errorMessage?.let {
                Text(
                    it,
                    fontSize = 14.sp,
                    color = Claude.crail,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Claude.sand, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                )
            }

            Button(
                onClick = {
                    val trimmedEmail = email.trim()
                    val trimmedName = name.trim()
                    scope.launch {
                        isSubmitting = true
                        authViewModel.clearError()
                        if (isRegistering) {
                            authViewModel.signUpWithEmail(trimmedEmail, password, trimmedName.ifEmpty { null })
                        } else {
                            authViewModel.signInWithEmail(trimmedEmail, password)
                        }
                        isSubmitting = false
                        if (authViewModel.isAuthenticated) onDismiss()
                    }
                },
                enabled = canSubmit,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Claude.ink,
                    contentColor = Claude.background,
                    disabledContainerColor = Claude.ink.copy(alpha = 0.4f),
                    disabledContentColor = Claude.background,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Claude.background, strokeWidth = 2.dp)
                } else {
                    Text(if (isRegistering) "Create Account" else "Sign In", fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = Claude.subtle) },
        singleLine = true,
        visualTransformation = if (isPassword) PasswordVisualTransformation()
        else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isPassword) KeyboardType.Password else keyboardType,
        ),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Claude.ink,
            unfocusedTextColor = Claude.ink,
            focusedContainerColor = Claude.sand,
            unfocusedContainerColor = Claude.sand,
            focusedBorderColor = Claude.subtle.copy(alpha = 0.4f),
            unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

// MARK: - Name Edit Sheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NameEditSheet(
    profileViewModel: ProfileViewModel,
    authViewModel: AuthenticationViewModel,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val error by profileViewModel.error.collectAsState()
    val isLoading by profileViewModel.isLoading.collectAsState()
    var name by remember { mutableStateOf(authViewModel.currentUser.value?.name ?: "") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Claude.background) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text("Cancel", color = Claude.ink) }
                Text(
                    "Edit Name",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = Claude.ink,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        scope.launch {
                            profileViewModel.updateName(name, authViewModel)
                            if (profileViewModel.error.value == null) onDismiss()
                        }
                    },
                    enabled = name.trim().isNotEmpty() && !isLoading,
                ) { Text("Save", color = Claude.ink, fontWeight = FontWeight.SemiBold) }
            }

            AuthField(name, { name = it }, "Display name")

            error?.let { Text(it, fontSize = 13.sp, color = Claude.subtle) }

            Spacer(Modifier.height(16.dp))
        }
    }
}
