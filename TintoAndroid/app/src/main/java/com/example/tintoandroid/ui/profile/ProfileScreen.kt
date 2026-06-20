package com.example.tintoandroid.ui.profile

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tintoandroid.data.model.User
import com.example.tintoandroid.ui.theme.TintoTheme
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException

@Composable
fun ProfileScreen(
    authViewModel: AuthenticationViewModel,
    profileViewModel: ProfileViewModel,
    themePreference: String,
    onThemeChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TintoTheme.claudeBackground)
    ) {
        if (authViewModel.isAuthenticated) {
            AuthenticatedView(
                authViewModel = authViewModel,
                profileViewModel = profileViewModel,
                themePreference = themePreference,
                onThemeChange = onThemeChange
            )
        } else {
            UnauthenticatedView(authViewModel = authViewModel)
        }

        if (authViewModel.isLoading || profileViewModel.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TintoTheme.claudeInk.copy(alpha = 0.3f))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = TintoTheme.claudeInk,
                    strokeWidth = 4.dp
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedView(
    authViewModel: AuthenticationViewModel,
    profileViewModel: ProfileViewModel,
    themePreference: String,
    onThemeChange: (String) -> Unit
) {
    val user = authViewModel.currentUser ?: return
    var roleToConfirm by remember { mutableStateOf<User.UserType?>(null) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "Profile",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = TintoTheme.claudeInk,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // Section Mode
        Card(
            colors = CardDefaults.cardColors(containerColor = TintoTheme.claudeSand),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Mode",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = TintoTheme.claudeSubtle
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(TintoTheme.claudeBackground)
                        .padding(4.dp)
                ) {
                    val active = authViewModel.activeRole ?: User.UserType.CUSTOMER
                    val modes = listOf(User.UserType.CUSTOMER, User.UserType.BUSINESS)

                    modes.forEach { mode ->
                        val isSelected = active == mode
                        val label = if (mode == User.UserType.CUSTOMER) "Customer" else "Owner"

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) TintoTheme.claudeCrail else Color.Transparent)
                                .clickable {
                                    if (user.userTypes.contains(mode)) {
                                        authViewModel.selectActiveRole(mode)
                                    } else {
                                        roleToConfirm = mode
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else TintoTheme.claudeInk
                            )
                        }
                    }
                }

                if (profileViewModel.error != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = profileViewModel.error ?: "",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Section Account
        Card(
            colors = CardDefaults.cardColors(containerColor = TintoTheme.claudeSand),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Account",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = TintoTheme.claudeSubtle
                )

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Name", color = TintoTheme.claudeSubtle, fontSize = 14.sp)
                    Text(text = user.name, color = TintoTheme.claudeInk, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }

                HorizontalDivider(color = TintoTheme.claudeBackground)

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Email", color = TintoTheme.claudeSubtle, fontSize = 14.sp)
                    Text(text = user.email, color = TintoTheme.claudeInk, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        // Section Appearance
        Card(
            colors = CardDefaults.cardColors(containerColor = TintoTheme.claudeSand),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Appearance",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = TintoTheme.claudeSubtle
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(TintoTheme.claudeBackground)
                        .padding(4.dp)
                ) {
                    val themes = listOf("system" to "System", "light" to "Light", "dark" to "Dark")

                    themes.forEach { (tag, label) ->
                        val isSelected = themePreference == tag

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) TintoTheme.claudeCrail else Color.Transparent)
                                .clickable { onThemeChange(tag) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else TintoTheme.claudeInk
                            )
                        }
                    }
                }
            }
        }

        // Actions
        Button(
            onClick = { authViewModel.signOut() },
            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = TintoTheme.claudeCrail),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, TintoTheme.claudeCrail, RoundedCornerShape(12.dp))
        ) {
            Text("Sign Out", fontWeight = FontWeight.Bold)
        }

        Button(
            onClick = { showDeleteConfirmation = true },
            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = TintoTheme.claudeCrail),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Delete Account", fontWeight = FontWeight.Bold)
        }
    }

    // Role confirmation dialog
    if (roleToConfirm != null) {
        val role = roleToConfirm!!
        AlertDialog(
            onDismissRequest = { roleToConfirm = null },
            title = { Text("Add ${role.displayName} role?") },
            text = { Text("You'll be able to use Tinto as a ${role.displayName}.") },
            confirmButton = {
                TextButton(onClick = {
                    val target = role
                    roleToConfirm = null
                    profileViewModel.addRole(target, authViewModel)
                }) {
                    Text("Add ${role.displayName}")
                }
            },
            dismissButton = {
                TextButton(onClick = { roleToConfirm = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete account dialog
    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete Account?") },
            text = { Text("This action cannot be undone. All your data, including check-ins and reviews, will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        authViewModel.deleteAccount()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = TintoTheme.claudeCrail)
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun UnauthenticatedView(
    authViewModel: AuthenticationViewModel
) {
    val context = LocalContext.current

    val googleSignInOptions = remember {
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken("297464887790-fjc2glduljmf65vg040b4pcae81jukic.apps.googleusercontent.com")
            .requestEmail()
            .build()
    }
    val googleSignInClient = remember { GoogleSignIn.getClient(context, googleSignInOptions) }

    val googleAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                val idToken = account.idToken
                if (idToken != null) {
                    authViewModel.signInWithGoogle(idToken, account.displayName)
                }
            } catch (e: Exception) {
                authViewModel.errorMessage = e.localizedMessage ?: "Failed to get Google account details"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(40.dp))

        // Title and Logo
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.LocalCafe,
                contentDescription = null,
                tint = TintoTheme.claudeSubtle,
                modifier = Modifier.size(90.dp)
            )

            Text(
                text = "Tinto",
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = TintoTheme.claudeInk
            )
        }

        // Login options
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Button(
                onClick = {
                    googleSignInClient.signOut()
                    googleAuthLauncher.launch(googleSignInClient.signInIntent)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TintoTheme.claudeSand,
                    contentColor = TintoTheme.claudeInk
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .border(1.dp, TintoTheme.claudeSubtle.copy(alpha = 0.4f), CircleShape)
            ) {
                Text(
                    text = "Sign in with Google",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            if (authViewModel.errorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TintoTheme.claudeSand, RoundedCornerShape(8.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = authViewModel.errorMessage ?: "",
                        fontSize = 12.sp,
                        color = TintoTheme.claudeSubtle,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Text(
                text = "Don't have an account? Sign up above.",
                fontSize = 14.sp,
                color = TintoTheme.claudeSubtle,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}
