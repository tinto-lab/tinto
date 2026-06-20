package com.example.tintoandroid.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.tintoandroid.data.model.Cafe
import com.example.tintoandroid.data.model.User
import com.example.tintoandroid.data.model.Vendor
import com.example.tintoandroid.data.network.AuthTokenStore
import com.example.tintoandroid.ui.cafedetail.CafeDetailScreen
import com.example.tintoandroid.ui.components.SessionExpiryBanner
import com.example.tintoandroid.ui.explore.ExploreScreen
import com.example.tintoandroid.ui.explore.ExploreViewModel
import com.example.tintoandroid.ui.loyalty.LoyaltyCardScreen
import com.example.tintoandroid.ui.loyalty.LoyaltyCardViewModel
import com.example.tintoandroid.ui.profile.AuthenticationViewModel
import com.example.tintoandroid.ui.profile.ProfileScreen
import com.example.tintoandroid.ui.profile.ProfileViewModel
import com.example.tintoandroid.ui.qrcode.QRCodeScreen
import com.example.tintoandroid.ui.qrcode.QRCodeViewModel
import com.example.tintoandroid.ui.reviews.ReviewViewModel
import com.example.tintoandroid.ui.reviews.ReviewsScreen
import com.example.tintoandroid.ui.reviews.WriteReviewScreen
import com.example.tintoandroid.ui.scan.ScanScreen
import com.example.tintoandroid.ui.theme.TintoTheme
import com.example.tintoandroid.ui.vendor.*
import java.util.Date
import java.util.UUID

sealed class Screen(val route: String) {
    object Explore : Screen("explore")
    object Scan : Screen("scan")
    object Profile : Screen("profile")
    object QRCode : Screen("qrcode")
    object Vendors : Screen("vendors")

    // Sub-screens
    object CafeDetail : Screen("cafe_detail/{cafeId}/{isOwner}") {
        fun createRoute(cafeId: UUID, isOwner: Boolean) = "cafe_detail/$cafeId/$isOwner"
    }

    object Reviews : Screen("reviews/{cafeId}") {
        fun createRoute(cafeId: UUID) = "reviews/$cafeId"
    }

    object WriteReview : Screen("write_review/{cafeId}/{cafeName}") {
        fun createRoute(cafeId: UUID, cafeName: String) = "write_review/$cafeId/$cafeName"
    }

    object LoyaltyCard : Screen("loyalty_card/{cafeId}/{cafeName}") {
        fun createRoute(cafeId: UUID, cafeName: String) = "loyalty_card/$cafeId/$cafeName"
    }

    object VendorDetail : Screen("vendor_detail/{vendorId}") {
        fun createRoute(vendorId: UUID) = "vendor_detail/$vendorId"
    }

    object CreateVendor : Screen("create_vendor?vendorId={vendorId}") {
        fun createRoute(vendorId: UUID? = null) = if (vendorId != null) "create_vendor?vendorId=$vendorId" else "create_vendor"
    }
}

@Composable
fun AppNavigation(
    authViewModel: AuthenticationViewModel,
    themePreference: String,
    onThemeChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val tokenStore = remember { AuthTokenStore.getInstance() }
    var expiryBannerDismissed by remember { mutableStateOf(false) }

    // Session Expiry logic
    var showsExpiryBanner by remember { mutableStateOf(false) }
    LaunchedEffect(authViewModel.currentUser, tokenStore.token, expiryBannerDismissed) {
        if (authViewModel.isAuthenticated && !expiryBannerDismissed) {
            val expiresAt = tokenStore.tokenExpiresAt
            if (expiresAt != null) {
                val now = Date()
                val fiveMinutesFromNow = Date(now.time + 5 * 60 * 1000)
                showsExpiryBanner = expiresAt.after(now) && expiresAt.before(fiveMinutesFromNow)
            }
        } else {
            showsExpiryBanner = false
        }
    }

    // Reset expiry banner dismissed state on new token
    LaunchedEffect(tokenStore.token) {
        if (tokenStore.token != null) {
            expiryBannerDismissed = false
        }
        if (tokenStore.token == null && authViewModel.isAuthenticated) {
            authViewModel.handleSessionExpiry()
        }
    }

    val activeRole = authViewModel.activeRole ?: User.UserType.CUSTOMER

    // Navigation setup
    Scaffold(
        bottomBar = {
            if (authViewModel.isAuthenticated) {
                NavigationBar(containerColor = TintoTheme.claudeSand) {
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = navBackStackEntry?.destination?.route

                    if (activeRole == User.UserType.BUSINESS) {
                        NavigationBarItem(
                            icon = { Icon(Icons.Default.Store, contentDescription = "Vendors") },
                            label = { Text("Vendors") },
                            selected = currentRoute?.startsWith("vendors") == true || currentRoute?.startsWith("vendor_detail") == true,
                            onClick = {
                                navController.navigate(Screen.Vendors.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = TintoTheme.claudeInk,
                                indicatorColor = TintoTheme.claudeCrail,
                                unselectedIconColor = TintoTheme.claudeSubtle,
                                unselectedTextColor = TintoTheme.claudeSubtle
                            )
                        )
                        NavigationBarItem(
                            icon = { Icon(Icons.Default.QrCode, contentDescription = "Check-in QR") },
                            label = { Text("Check-in") },
                            selected = currentRoute == Screen.QRCode.route,
                            onClick = {
                                navController.navigate(Screen.QRCode.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = TintoTheme.claudeInk,
                                indicatorColor = TintoTheme.claudeCrail,
                                unselectedIconColor = TintoTheme.claudeSubtle,
                                unselectedTextColor = TintoTheme.claudeSubtle
                            )
                        )
                    } else {
                        NavigationBarItem(
                            icon = { Icon(Icons.Default.Map, contentDescription = "Explore") },
                            label = { Text("Explore") },
                            selected = currentRoute == Screen.Explore.route || currentRoute?.startsWith("cafe_detail") == true,
                            onClick = {
                                navController.navigate(Screen.Explore.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = TintoTheme.claudeInk,
                                indicatorColor = TintoTheme.claudeCrail,
                                unselectedIconColor = TintoTheme.claudeSubtle,
                                unselectedTextColor = TintoTheme.claudeSubtle
                            )
                        )
                        NavigationBarItem(
                            icon = { Icon(Icons.Default.CreditCard, contentDescription = "Check-in Scanner") },
                            label = { Text("Check-in") },
                            selected = currentRoute == Screen.Scan.route,
                            onClick = {
                                navController.navigate(Screen.Scan.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = TintoTheme.claudeInk,
                                indicatorColor = TintoTheme.claudeCrail,
                                unselectedIconColor = TintoTheme.claudeSubtle,
                                unselectedTextColor = TintoTheme.claudeSubtle
                            )
                        )
                    }

                    NavigationBarItem(
                        icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
                        label = { Text("Profile") },
                        selected = currentRoute == Screen.Profile.route,
                        onClick = {
                            navController.navigate(Screen.Profile.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            selectedTextColor = TintoTheme.claudeInk,
                            indicatorColor = TintoTheme.claudeCrail,
                            unselectedIconColor = TintoTheme.claudeSubtle,
                            unselectedTextColor = TintoTheme.claudeSubtle
                        )
                    )
                }
            }
        },
        containerColor = TintoTheme.claudeBackground,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showsExpiryBanner) {
                SessionExpiryBanner(
                    isRenewing = authViewModel.isLoading,
                    onRenew = {
                        // In Android version, Google Sign-in will trigger automatically or notify
                        authViewModel.currentUser?.email?.let {
                            // Since Apple Sign In is not needed, we just prompt Google sign in or fallback
                            // Trigger Google Sign In from Profile page or show sign in prompt
                        }
                    },
                    onDismiss = { expiryBannerDismissed = true }
                )
            }

            val startDestination = if (authViewModel.isAuthenticated) {
                if (activeRole == User.UserType.BUSINESS) Screen.Vendors.route else Screen.Explore.route
            } else {
                Screen.Profile.route
            }

            // Shared ViewModels to persist search lists / programs between detail screens
            val exploreViewModel: ExploreViewModel = viewModel()
            val profileViewModel: ProfileViewModel = viewModel()
            val qrCodeViewModel: QRCodeViewModel = viewModel()
            val vendorManagementViewModel: VendorManagementViewModel = viewModel()

            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.weight(1f)
            ) {
                composable(Screen.Explore.route) {
                    ExploreScreen(
                        viewModel = exploreViewModel,
                        onCafeClick = { cafe ->
                            navController.navigate(Screen.CafeDetail.createRoute(cafe.id, false))
                        }
                    )
                }

                composable(Screen.Scan.route) {
                    ScanScreen(
                        onCheckInSuccess = { cafe ->
                            // Redirect to Explore tab and navigate to Detail
                            navController.navigate(Screen.CafeDetail.createRoute(cafe.id, false)) {
                                popUpTo(Screen.Explore.route) { inclusive = false }
                            }
                        }
                    )
                }

                composable(Screen.Profile.route) {
                    ProfileScreen(
                        authViewModel = authViewModel,
                        profileViewModel = profileViewModel,
                        themePreference = themePreference,
                        onThemeChange = onThemeChange
                    )
                }

                composable(Screen.QRCode.route) {
                    QRCodeScreen(viewModel = qrCodeViewModel)
                }

                composable(Screen.Vendors.route) {
                    VendorManagementScreen(
                        viewModel = vendorManagementViewModel,
                        onVendorClick = { vendor ->
                            navController.navigate(Screen.VendorDetail.createRoute(vendor.id))
                        },
                        onCreateVendor = {
                            navController.navigate(Screen.CreateVendor.createRoute())
                        }
                    )
                }

                composable(
                    route = Screen.CafeDetail.route,
                    arguments = listOf(
                        navArgument("cafeId") { type = NavType.StringType },
                        navArgument("isOwner") { type = NavType.BoolType }
                    )
                ) { backStackEntry ->
                    val cafeId = UUID.fromString(backStackEntry.arguments?.getString("cafeId"))
                    val isOwner = backStackEntry.arguments?.getBoolean("isOwner") == true

                    // Look up Cafe in current lists or fetch from API
                    val cafe = if (isOwner) {
                        vendorManagementViewModel.vendors.firstOrNull { it.id == cafeId }?.toCafe()
                    } else {
                        exploreViewModel.cafes.firstOrNull { it.id == cafeId }
                    }

                    if (cafe != null) {
                        val loyaltyVM: LoyaltyCardViewModel = viewModel(key = cafeId.toString())
                        val reviewVM: ReviewViewModel = viewModel(key = cafeId.toString())

                        CafeDetailScreen(
                            cafe = cafe,
                            isOwner = isOwner,
                            loyaltyVM = loyaltyVM,
                            reviewVM = reviewVM,
                            authViewModel = authViewModel,
                            onBack = { navController.popBackStack() },
                            onWriteReview = { navController.navigate(Screen.WriteReview.createRoute(cafe.id, cafe.name)) },
                            onViewReviews = { navController.navigate(Screen.Reviews.createRoute(cafe.id)) },
                            onViewLoyaltyCard = { navController.navigate(Screen.LoyaltyCard.createRoute(cafe.id, cafe.name)) }
                        )
                    }
                }

                composable(
                    route = Screen.Reviews.route,
                    arguments = listOf(navArgument("cafeId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val cafeId = UUID.fromString(backStackEntry.arguments?.getString("cafeId"))
                    val cafe = exploreViewModel.cafes.firstOrNull { it.id == cafeId }
                    if (cafe != null) {
                        val reviewVM: ReviewViewModel = viewModel(key = cafeId.toString())
                        ReviewsScreen(
                            cafe = cafe,
                            viewModel = reviewVM,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }

                composable(
                    route = Screen.WriteReview.route,
                    arguments = listOf(
                        navArgument("cafeId") { type = NavType.StringType },
                        navArgument("cafeName") { type = NavType.StringType }
                    )
                ) { backStackEntry ->
                    val cafeId = UUID.fromString(backStackEntry.arguments?.getString("cafeId"))
                    val cafeName = backStackEntry.arguments?.getString("cafeName") ?: ""
                    val reviewVM: ReviewViewModel = viewModel(key = cafeId.toString())
                    WriteReviewScreen(
                        vendorId = cafeId,
                        vendorName = cafeName,
                        viewModel = reviewVM,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Screen.LoyaltyCard.route,
                    arguments = listOf(
                        navArgument("cafeId") { type = NavType.StringType },
                        navArgument("cafeName") { type = NavType.StringType }
                    )
                ) { backStackEntry ->
                    val cafeId = UUID.fromString(backStackEntry.arguments?.getString("cafeId"))
                    val cafeName = backStackEntry.arguments?.getString("cafeName") ?: ""
                    val loyaltyVM: LoyaltyCardViewModel = viewModel(key = cafeId.toString())
                    LoyaltyCardScreen(
                        vendorId = cafeId,
                        cafeName = cafeName,
                        viewModel = loyaltyVM,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Screen.VendorDetail.route,
                    arguments = listOf(navArgument("vendorId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val vendorId = UUID.fromString(backStackEntry.arguments?.getString("vendorId"))
                    val vendor = vendorManagementViewModel.vendors.firstOrNull { it.id == vendorId }
                    if (vendor != null) {
                        val detailVM: VendorDetailViewModel = viewModel(key = vendorId.toString()) {
                            VendorDetailViewModel(vendor)
                        }
                        VendorDetailScreen(
                            viewModel = detailVM,
                            onBack = { navController.popBackStack() },
                            onEditVendor = {
                                navController.navigate(Screen.CafeDetail.createRoute(vendor.id, true))
                            }
                        )
                    }
                }

                composable(
                    route = Screen.CreateVendor.route,
                    arguments = listOf(navArgument("vendorId") { type = NavType.StringType; nullable = true; defaultValue = null })
                ) { backStackEntry ->
                    val vendorIdStr = backStackEntry.arguments?.getString("vendorId")
                    val vendorId = vendorIdStr?.let { UUID.fromString(it) }
                    val vendor = vendorId?.let { id -> vendorManagementViewModel.vendors.firstOrNull { it.id == id } }
                    val createVM: CreateVendorViewModel = viewModel {
                        CreateVendorViewModel(
                            application = authViewModel.getApplication(),
                            existingVendor = vendor
                        )
                    }
                    CreateVendorScreen(
                        viewModel = createVM,
                        existingVendor = vendor,
                        onBack = { navController.popBackStack() },
                        onSaved = { savedVendor ->
                            navController.navigate(Screen.VendorDetail.createRoute(savedVendor.id)) {
                                popUpTo(Screen.Vendors.route) { inclusive = false }
                            }
                        }
                    )
                }
            }
        }
    }
}
