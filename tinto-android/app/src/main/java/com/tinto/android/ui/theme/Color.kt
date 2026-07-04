package com.tinto.android.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Port of `Color+Claude.swift` — the only five color tokens the app may use.
 * Do not introduce new tokens; map any new UI element to one of these.
 */
data class ClaudeColors(
    val background: Color,
    val ink: Color,
    val subtle: Color,
    val sand: Color,
    val crail: Color,
)

val LightClaudeColors = ClaudeColors(
    background = Color(0xFFFAF9F7),
    ink = Color(0xFF1A1815),
    subtle = Color(0xFF787068),
    sand = Color(0xFFEDE9E3),
    crail = Color(0xFFC15F3C),
)

val DarkClaudeColors = ClaudeColors(
    background = Color(0xFF1A1714),
    ink = Color(0xFFF0EDE8),
    subtle = Color(0xFF9E9590),
    sand = Color(0xFF252220),
    crail = Color(0xFFD4714A),
)

val LocalClaudeColors = staticCompositionLocalOf { LightClaudeColors }

/** Accessor mirroring `Color.claudeInk` etc.: `Claude.ink`, `Claude.background`… */
object Claude {
    val colors: ClaudeColors
        @Composable @ReadOnlyComposable get() = LocalClaudeColors.current
    val background: Color @Composable @ReadOnlyComposable get() = colors.background
    val ink: Color @Composable @ReadOnlyComposable get() = colors.ink
    val subtle: Color @Composable @ReadOnlyComposable get() = colors.subtle
    val sand: Color @Composable @ReadOnlyComposable get() = colors.sand
    val crail: Color @Composable @ReadOnlyComposable get() = colors.crail
}
