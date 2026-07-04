package com.tinto.android.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tinto.android.ui.theme.Claude
import com.tinto.android.viewmodel.AuthenticationViewModel

private const val RECIPIENT = "wwang107@gmail.com"

/**
 * Port of the iOS `BusinessSignupView`: an in-app "Become an Owner" application
 * form that opens the mail app addressed to the Tinto team. The user's account
 * ID is included so the application can be matched when the BUSINESS role is
 * granted (roles are granted out of band; no API adds them).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessSignupSheet(authViewModel: AuthenticationViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val user by authViewModel.currentUser.collectAsState()
    val userId = user?.id ?: ""

    var cafeName by remember { mutableStateOf("") }
    var ownerName by remember { mutableStateOf(user?.name ?: "") }
    var email by remember { mutableStateOf(user?.email ?: "") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var website by remember { mutableStateOf("") }

    val isValid = listOf(cafeName, ownerName, email, phone, address).none { it.trim().isEmpty() }

    fun mailBody(): String {
        val lines = mutableListOf(
            "User ID:      $userId",
            "Café name:    ${cafeName.trim()}",
            "Owner name:   ${ownerName.trim()}",
            "Email:        ${email.trim()}",
            "Phone:        ${phone.trim()}",
            "Address:      ${address.trim()}",
        )
        if (website.trim().isNotEmpty()) lines.add("Website:      ${website.trim()}")
        return lines.joinToString("\n")
    }

    fun submit() {
        if (!isValid) return
        val subject = "Tinto Business Signup — ${cafeName.trim()}"
        val uri = Uri.parse(
            "mailto:$RECIPIENT?subject=${Uri.encode(subject)}&body=${Uri.encode(mailBody())}"
        )
        try {
            context.startActivity(Intent(Intent.ACTION_SENDTO, uri))
            onDismiss()
        } catch (e: Exception) {
            // No mail app installed; keep the sheet open.
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Claude.background) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text("Cancel", color = Claude.ink) }
                Text(
                    "Become an Owner",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = Claude.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { submit() }, enabled = isValid) {
                    Text("Submit", color = if (isValid) Claude.ink else Claude.subtle, fontWeight = FontWeight.Bold)
                }
            }

            FormSectionLabel("ACCOUNT")
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Claude.sand.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(12.dp),
            ) {
                Text("User ID", color = Claude.subtle, fontSize = 14.sp)
                Spacer(Modifier.weight(1f))
                Text(userId, color = Claude.subtle, fontSize = 12.sp)
            }

            FormSectionLabel("BUSINESS")
            FormField("Café name", cafeName) { cafeName = it }
            FormField("Owner name", ownerName) { ownerName = it }
            FormField("Website or Instagram (optional)", website) { website = it }

            FormSectionLabel("CONTACT")
            FormField("Email", email) { email = it }
            FormField("Phone", phone) { phone = it }
            FormField("Business address", address) { address = it }

            Text(
                "We'll review your application and reach out to get you set up.",
                fontSize = 12.sp,
                color = Claude.subtle,
            )

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FormSectionLabel(label: String) {
    Text(label, fontSize = 12.sp, color = Claude.subtle, modifier = Modifier.padding(top = 8.dp))
}

@Composable
internal fun FormField(placeholder: String, value: String, onValueChange: (String) -> Unit) {
    androidx.compose.foundation.layout.Box(
        Modifier
            .fillMaxWidth()
            .background(Claude.sand, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        if (value.isEmpty()) Text(placeholder, color = Claude.subtle, fontSize = 15.sp)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = Claude.ink, fontSize = 15.sp),
            cursorBrush = SolidColor(Claude.ink),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
