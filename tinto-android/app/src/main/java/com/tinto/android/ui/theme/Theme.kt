package com.tinto.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tinto.android.core.Prefs

/** "system" | "light" | "dark" — port of the iOS @AppStorage("colorScheme"). */
object ThemePreference {
    private const val KEY = "colorScheme"
    var value by mutableStateOf(Prefs.getString(KEY) ?: "system")
        private set

    fun set(newValue: String) {
        value = newValue
        Prefs.putString(KEY, newValue)
    }
}

@Composable
fun TintoTheme(content: @Composable () -> Unit) {
    val darkTheme = when (ThemePreference.value) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val claude = if (darkTheme) DarkClaudeColors else LightClaudeColors

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = claude.ink,
            onPrimary = claude.background,
            secondary = claude.crail,
            background = claude.background,
            onBackground = claude.ink,
            surface = claude.background,
            onSurface = claude.ink,
            surfaceVariant = claude.sand,
            onSurfaceVariant = claude.subtle,
            outline = claude.subtle,
        )
    } else {
        lightColorScheme(
            primary = claude.ink,
            onPrimary = claude.background,
            secondary = claude.crail,
            background = claude.background,
            onBackground = claude.ink,
            surface = claude.background,
            onSurface = claude.ink,
            surfaceVariant = claude.sand,
            onSurfaceVariant = claude.subtle,
            outline = claude.subtle,
        )
    }

    CompositionLocalProvider(LocalClaudeColors provides claude) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}
