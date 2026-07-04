package com.tinto.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.tinto.android.ui.components.InlineTitleBar
import com.tinto.android.ui.theme.Claude
import com.tinto.android.ui.theme.ThemePreference

/** Port of the iOS `SettingsView`: System | Light | Dark theme picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(navController: NavHostController) {
    val options = listOf("system" to "System", "light" to "Light", "dark" to "Dark")

    Column(
        Modifier
            .fillMaxSize()
            .background(Claude.background),
    ) {
        InlineTitleBar("Settings", onBack = { navController.popBackStack() })

        Text(
            "APPEARANCE",
            fontSize = 12.sp,
            color = Claude.subtle,
            modifier = Modifier.padding(start = 32.dp, top = 20.dp, bottom = 6.dp),
        )

        SingleChoiceSegmentedButtonRow(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            options.forEachIndexed { index, (value, label) ->
                SegmentedButton(
                    selected = ThemePreference.value == value,
                    onClick = { ThemePreference.set(value) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = Claude.ink,
                        activeContentColor = Claude.background,
                        inactiveContainerColor = Claude.background,
                        inactiveContentColor = Claude.ink,
                    ),
                ) { Text(label) }
            }
        }
    }
}
