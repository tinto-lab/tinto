package com.example.tintoandroid.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = LightClaudeCrail,
    secondary = LightClaudeSubtle,
    tertiary = LightClaudeSand,
    background = LightClaudeBackground,
    surface = LightClaudeBackground,
    onPrimary = Color.White,
    onSecondary = LightClaudeInk,
    onBackground = LightClaudeInk,
    onSurface = LightClaudeInk,
    surfaceVariant = LightClaudeSand,
    onSurfaceVariant = LightClaudeInk
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkClaudeCrail,
    secondary = DarkClaudeSubtle,
    tertiary = DarkClaudeSand,
    background = DarkClaudeBackground,
    surface = DarkClaudeBackground,
    onPrimary = Color.White,
    onSecondary = DarkClaudeInk,
    onBackground = DarkClaudeInk,
    onSurface = DarkClaudeInk,
    surfaceVariant = DarkClaudeSand,
    onSurfaceVariant = DarkClaudeInk
)

// Custom colors extension helper to make referencing specific palette colors easy
object TintoTheme {
    val colors: ColorScheme
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.colorScheme

    val claudeCrail: Color
        @Composable
        @ReadOnlyComposable
        get() = if (isSystemInDarkTheme()) DarkClaudeCrail else LightClaudeCrail

    val claudeBackground: Color
        @Composable
        @ReadOnlyComposable
        get() = if (isSystemInDarkTheme()) DarkClaudeBackground else LightClaudeBackground

    val claudeInk: Color
        @Composable
        @ReadOnlyComposable
        get() = if (isSystemInDarkTheme()) DarkClaudeInk else LightClaudeInk

    val claudeSubtle: Color
        @Composable
        @ReadOnlyComposable
        get() = if (isSystemInDarkTheme()) DarkClaudeSubtle else LightClaudeSubtle

    val claudeSand: Color
        @Composable
        @ReadOnlyComposable
        get() = if (isSystemInDarkTheme()) DarkClaudeSand else LightClaudeSand
}

@Composable
fun TintoAndroidTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}