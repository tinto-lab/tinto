package com.tinto.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tinto.android.core.AuthTokenStore
import com.tinto.android.model.UserMode
import com.tinto.android.ui.navigation.Routes
import com.tinto.android.ui.navigation.TintoNavHost
import com.tinto.android.ui.navigation.navigateToTab
import com.tinto.android.ui.theme.Claude
import com.tinto.android.viewmodel.AuthenticationViewModel
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

private data class TabItem(val route: String, val label: String, val icon: ImageVector)

private const val EXPIRY_WARNING_WINDOW_MS = 5 * 60 * 1000L

/** Port of the iOS `AppView`: mode-dependent tabs + session-expiry handling. */
@Composable
fun AppView() {
    val authViewModel: AuthenticationViewModel = activityViewModel()
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    val currentUser by authViewModel.currentUser.collectAsState()
    val activeMode by authViewModel.activeMode.collectAsState()
    val token by AuthTokenStore.tokenFlow.collectAsState()

    var expiryBannerDismissed by remember { mutableStateOf(false) }
    var lastToken by remember { mutableStateOf(token) }

    // Token cleared by ApiClient on a 401 (or any external invalidation) while
    // the UI still shows a signed-in user: reset auth state, land on Profile.
    LaunchedEffect(token) {
        if (token != null && lastToken == null) expiryBannerDismissed = false
        if (token == null && authViewModel.isAuthenticated) {
            authViewModel.handleSessionExpiry()
            navController.navigateToTab(Routes.PROFILE)
        }
        lastToken = token
    }

    // Token already past its exp at launch: don't wait for the first 401.
    LaunchedEffect(Unit) {
        val expiresAt = AuthTokenStore.tokenExpiresAtMillis
        if (authViewModel.isAuthenticated && expiresAt != null && expiresAt <= System.currentTimeMillis()) {
            authViewModel.handleSessionExpiry()
            navController.navigateToTab(Routes.PROFILE)
        }
    }

    // Refresh the profile whenever the app returns to the foreground.
    LifecycleResumeEffect(Unit) {
        if (authViewModel.isAuthenticated) {
            scope.launch { authViewModel.refreshCurrentUser() }
        }
        onPauseOrDispose { }
    }

    val showsExpiryBanner = run {
        val expiresAt = AuthTokenStore.tokenExpiresAtMillis
        currentUser != null && !expiryBannerDismissed && expiresAt != null &&
            expiresAt > System.currentTimeMillis() &&
            expiresAt <= System.currentTimeMillis() + EXPIRY_WARNING_WINDOW_MS
    }

    val tabs = if (activeMode == UserMode.BUSINESS) {
        listOf(
            TabItem(Routes.CAFE_MANAGEMENT, "My Cafes", Icons.Outlined.Coffee),
            TabItem(Routes.QR_CODE, "Check-in", Icons.Outlined.Verified),
            TabItem(Routes.PROFILE, "Profile", Icons.Outlined.Person),
            TabItem(Routes.MORE, "More", Icons.Outlined.MoreHoriz),
        )
    } else {
        listOf(
            TabItem(Routes.EXPLORE, "Explore", Icons.Outlined.Map),
            TabItem(Routes.SCAN, "Check-in", Icons.Outlined.Verified),
            TabItem(Routes.PROFILE, "Profile", Icons.Outlined.Person),
            TabItem(Routes.MORE, "More", Icons.Outlined.MoreHoriz),
        )
    }

    // Leaving business mode while parked on a business-only tab (and vice versa)
    // must land somewhere valid.
    LaunchedEffect(activeMode) {
        val current = navController.currentDestination?.route
        val roots = tabs.map { it.route }
        if (current != null && current in listOf(Routes.EXPLORE, Routes.SCAN, Routes.QR_CODE, Routes.CAFE_MANAGEMENT) &&
            current !in roots
        ) {
            navController.navigateToTab(roots.first())
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        containerColor = Claude.background,
        bottomBar = {
            NavigationBar(containerColor = Claude.background, contentColor = Claude.ink) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = { navController.navigateToTab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Claude.ink,
                            selectedTextColor = Claude.ink,
                            unselectedIconColor = Claude.subtle,
                            unselectedTextColor = Claude.subtle,
                            indicatorColor = Claude.sand,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            if (showsExpiryBanner) {
                SessionExpiryBanner(
                    isRenewing = authViewModel.isLoading.collectAsState().value,
                    onRenew = {
                        // Email/Google sessions can't be silently renewed on Android:
                        // reset auth state and send the user to the sign-in screen.
                        authViewModel.handleSessionExpiry()
                        navController.navigateToTab(Routes.PROFILE)
                    },
                    onDismiss = { expiryBannerDismissed = true },
                )
            }
            TintoNavHost(navController = navController, authViewModel = authViewModel)
        }
    }
}

@Composable
private fun SessionExpiryBanner(isRenewing: Boolean, onRenew: () -> Unit, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .background(Claude.crail.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = Claude.crail, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text("Your session expires soon.", fontSize = 14.sp, color = Claude.ink, modifier = Modifier.weight(1f))
        TextButton(onClick = onRenew, enabled = !isRenewing) {
            Text("Renew", color = Claude.crail, fontSize = 14.sp)
        }
        IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = Claude.subtle, modifier = Modifier.size(16.dp))
        }
    }
}
