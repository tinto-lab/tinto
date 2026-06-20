package com.example.tintoandroid.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tintoandroid.ui.theme.TintoTheme

@Composable
fun SessionExpiryBanner(
    isRenewing: Boolean,
    onRenew: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(TintoTheme.claudeCrail.copy(alpha = 0.12f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = TintoTheme.claudeCrail,
            modifier = Modifier.size(18.dp)
        )

        Text(
            text = "Your session expires soon.",
            color = TintoTheme.claudeInk,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )

        TextButton(
            onClick = onRenew,
            enabled = !isRenewing,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = TintoTheme.claudeCrail)
        ) {
            if (isRenewing) {
                CircularProgressIndicator(
                    color = TintoTheme.claudeCrail,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(
                    text = "Renew",
                    fontSize = 14.sp,
                    color = TintoTheme.claudeCrail
                )
            }
        }

        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(24.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Dismiss",
                tint = TintoTheme.claudeSubtle,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
