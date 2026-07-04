package com.tinto.android.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.tinto.android.ui.components.LargeTitle
import com.tinto.android.ui.navigation.Routes
import com.tinto.android.ui.theme.Claude

private const val SUPPORT_EMAIL = "wwang107@gmail.com"
private const val MAIL_SUBJECT = "Tinto Support"
private const val PRIVACY_URL = "https://wwang107.github.io/tinto-privacy/"
private const val TERMS_URL = "https://wwang107.github.io/tinto-privacy/support"

/** Port of the iOS `MoreView`. */
@Composable
fun MoreScreen(navController: NavHostController) {
    val context = LocalContext.current

    fun openUrl(url: String) {
        CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(url))
    }

    fun contactSupport() {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:$SUPPORT_EMAIL?subject=${Uri.encode(MAIL_SUBJECT)}")
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            // No mail app; nothing else to do on Android — the address is visible in About.
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Claude.background)
            .verticalScroll(rememberScrollState()),
    ) {
        LargeTitle("More")

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(12.dp),
            color = Claude.sand.copy(alpha = 0.5f),
        ) {
            Column {
                MoreRow(Icons.Outlined.Settings, "Settings") { navController.navigate(Routes.SETTINGS) }
                HorizontalDivider(color = Claude.sand)
                MoreRow(Icons.Outlined.Info, "About") { navController.navigate(Routes.ABOUT) }
                HorizontalDivider(color = Claude.sand)
                MoreRow(Icons.AutoMirrored.Outlined.HelpOutline, "Help & Support") { contactSupport() }
                HorizontalDivider(color = Claude.sand)
                MoreRow(Icons.Outlined.Description, "Privacy Policy") { openUrl(PRIVACY_URL) }
                HorizontalDivider(color = Claude.sand)
                MoreRow(Icons.Outlined.TextSnippet, "Terms of Service") { openUrl(TERMS_URL) }
            }
        }
    }
}

@Composable
private fun MoreRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Claude.ink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, fontSize = 16.sp, color = Claude.ink)
    }
}
