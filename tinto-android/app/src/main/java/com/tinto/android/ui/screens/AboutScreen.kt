package com.tinto.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.tinto.android.ui.components.InlineTitleBar
import com.tinto.android.ui.theme.Claude

/** Port of the iOS `AboutView`. */
@Composable
fun AboutScreen(navController: NavHostController) {
    val context = LocalContext.current
    val (versionName, versionCode) = try {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        @Suppress("DEPRECATION")
        (info.versionName ?: "—") to info.versionCode.toString()
    } catch (e: Exception) {
        "—" to "—"
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Claude.background),
    ) {
        InlineTitleBar("About", onBack = { navController.popBackStack() })

        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))

            Icon(
                Icons.Filled.Coffee,
                contentDescription = null,
                tint = Claude.subtle,
                modifier = Modifier.size(64.dp),
            )
            Text(
                "Tinto",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = Claude.ink,
                modifier = Modifier.padding(top = 16.dp),
            )
            Text(
                "Version $versionName ($versionCode)",
                fontSize = 15.sp,
                color = Claude.subtle,
                modifier = Modifier.padding(top = 8.dp),
            )

            Spacer(Modifier.weight(1f))
        }
    }
}
