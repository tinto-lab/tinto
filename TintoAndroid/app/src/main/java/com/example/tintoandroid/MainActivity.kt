package com.example.tintoandroid

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.tintoandroid.data.network.AuthTokenStore
import com.example.tintoandroid.ui.navigation.AppNavigation
import com.example.tintoandroid.ui.profile.AuthenticationViewModel
import com.example.tintoandroid.ui.theme.TintoAndroidTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize singletons
        AuthTokenStore.initialize(applicationContext)

        val prefs = getSharedPreferences("tinto_auth_prefs", Context.MODE_PRIVATE)

        setContent {
            var themePreference by remember {
                mutableStateOf(prefs.getString("themePreference", "system") ?: "system")
            }

            val darkTheme = when (themePreference) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }

            TintoAndroidTheme(darkTheme = darkTheme) {
                val authViewModel: AuthenticationViewModel = viewModel()

                AppNavigation(
                    authViewModel = authViewModel,
                    themePreference = themePreference,
                    onThemeChange = { newTheme ->
                        themePreference = newTheme
                        prefs.edit().putString("themePreference", newTheme).apply()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}