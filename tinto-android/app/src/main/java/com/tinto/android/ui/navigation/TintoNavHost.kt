package com.tinto.android.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.tinto.android.ui.screens.AboutScreen
import com.tinto.android.ui.screens.CafeDetailScreen
import com.tinto.android.ui.screens.CafeManagementScreen
import com.tinto.android.ui.screens.CafeOwnerDetailScreen
import com.tinto.android.ui.screens.CreateCafeScreen
import com.tinto.android.ui.screens.ExploreScreen
import com.tinto.android.ui.screens.LoyaltyCardScreen
import com.tinto.android.ui.screens.MoreScreen
import com.tinto.android.ui.screens.ProfileScreen
import com.tinto.android.ui.screens.QRCodeScreen
import com.tinto.android.ui.screens.ReviewsScreen
import com.tinto.android.ui.screens.ScanScreen
import com.tinto.android.ui.screens.SettingsScreen
import com.tinto.android.ui.screens.WriteReviewScreen
import com.tinto.android.viewmodel.AuthenticationViewModel

@Composable
fun TintoNavHost(navController: NavHostController, authViewModel: AuthenticationViewModel) {
    NavHost(
        navController = navController,
        startDestination = Routes.EXPLORE,
        // No transitions: the library's default 700ms crossfade makes navigation feel slow.
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
    ) {

        // MARK: Root tabs

        composable(Routes.EXPLORE) { ExploreScreen(navController) }
        composable(Routes.SCAN) { ScanScreen(navController) }
        composable(Routes.QR_CODE) { QRCodeScreen() }
        composable(Routes.CAFE_MANAGEMENT) { CafeManagementScreen(navController) }
        composable(Routes.PROFILE) { ProfileScreen(authViewModel) }
        composable(Routes.MORE) { MoreScreen(navController) }

        // MARK: Explore destinations

        composable(
            Routes.CAFE_DETAIL,
            arguments = listOf(
                navArgument("cafeJson") { type = NavType.StringType },
                navArgument("celebrate") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { entry ->
            val cafe = Routes.decodeCafe(entry.arguments?.getString("cafeJson")) ?: return@composable
            CafeDetailScreen(
                navController = navController,
                cafe = cafe,
                showCelebration = entry.arguments?.getBoolean("celebrate") ?: false,
                isOwner = false,
            )
        }

        composable(
            Routes.REVIEWS,
            arguments = listOf(navArgument("cafeJson") { type = NavType.StringType }),
        ) { entry ->
            val cafe = Routes.decodeCafe(entry.arguments?.getString("cafeJson")) ?: return@composable
            ReviewsScreen(navController, cafe)
        }

        composable(
            Routes.LOYALTY_CARD,
            arguments = listOf(navArgument("cafeJson") { type = NavType.StringType }),
        ) { entry ->
            val cafe = Routes.decodeCafe(entry.arguments?.getString("cafeJson")) ?: return@composable
            LoyaltyCardScreen(navController, cafe)
        }

        composable(
            Routes.WRITE_REVIEW,
            arguments = listOf(navArgument("cafeJson") { type = NavType.StringType }),
        ) { entry ->
            val cafe = Routes.decodeCafe(entry.arguments?.getString("cafeJson")) ?: return@composable
            WriteReviewScreen(navController, cafe)
        }

        // MARK: More destinations

        composable(Routes.SETTINGS) { SettingsScreen(navController) }
        composable(Routes.ABOUT) { AboutScreen(navController) }

        // MARK: Cafe management destinations

        composable(
            Routes.CAFE_OWNER_DETAIL,
            arguments = listOf(navArgument("cafeJson") { type = NavType.StringType }),
        ) { entry ->
            val cafe = Routes.decodeCafe(entry.arguments?.getString("cafeJson")) ?: return@composable
            CafeOwnerDetailScreen(navController, cafe)
        }

        composable(Routes.CREATE_CAFE) {
            CreateCafeScreen(navController, existingCafe = null)
        }

        composable(
            Routes.CAFE_DETAIL_OWNER,
            arguments = listOf(navArgument("cafeJson") { type = NavType.StringType }),
        ) { entry ->
            val cafe = Routes.decodeCafe(entry.arguments?.getString("cafeJson")) ?: return@composable
            CafeDetailScreen(
                navController = navController,
                cafe = cafe,
                showCelebration = false,
                isOwner = true,
            )
        }
    }
}
