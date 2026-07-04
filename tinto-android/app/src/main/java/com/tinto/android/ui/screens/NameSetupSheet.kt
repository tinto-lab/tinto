package com.tinto.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tinto.android.core.ApiClient
import com.tinto.android.core.ApiError
import com.tinto.android.core.ApiJson
import com.tinto.android.model.User
import com.tinto.android.ui.theme.Claude
import com.tinto.android.viewmodel.AuthenticationViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private val funnyNames = listOf(
    "Mysterious Bean", "Sleepy Barista", "Cold Brew Ghost",
    "Espresso Enigma", "Flat White Phantom", "Caramel Wanderer",
    "Double Shot Dave", "Latte Artist Unknown", "The Decaf Rebel",
    "Oat Milk Oracle", "Lungo Lurker", "Cortado Cryptid",
)

/**
 * Port of the iOS `NameSetupView`: shown after first sign-in until the user
 * picks a display name (or takes a random funny one via "Skip for now").
 * Non-dismissable, mirroring `.interactiveDismissDisabled()`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NameSetupSheet(authViewModel: AuthenticationViewModel) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden },
    )

    suspend fun submit(submittedName: String) {
        val trimmed = submittedName.trim()
        val user = authViewModel.currentUser.value ?: return
        if (trimmed.isEmpty()) return
        val body = JsonObject(mapOf("name" to JsonPrimitive(trimmed))).toString()
        isLoading = true
        error = null
        try {
            val data = ApiClient.patch(ApiClient.url("/users/${user.id}"), body)
            authViewModel.updateUser(ApiJson.decodeFromString<User>(String(data)))
        } catch (e: ApiError) {
            error = e.message
        } catch (e: Exception) {
            error = e.message
        } finally {
            isLoading = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = { /* dismiss disabled until a name is set */ },
        sheetState = sheetState,
        containerColor = Claude.background,
        dragHandle = null,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "What should we call you?",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Claude.ink,
                    textAlign = TextAlign.Center,
                )
                Text(
                    "Your name appears on reviews. You can change it anytime in Profile.",
                    fontSize = 15.sp,
                    color = Claude.subtle,
                    textAlign = TextAlign.Center,
                )
            }

            androidx.compose.foundation.layout.Box(
                Modifier
                    .fillMaxWidth()
                    .background(Claude.sand, RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                if (name.isEmpty()) Text("Display name", color = Claude.subtle, fontSize = 16.sp)
                BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Claude.ink, fontSize = 16.sp),
                    cursorBrush = SolidColor(Claude.ink),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            error?.let {
                Text(it, fontSize = 12.sp, color = Claude.subtle, textAlign = TextAlign.Center)
            }

            Button(
                onClick = { scope.launch { submit(name) } },
                enabled = name.trim().isNotEmpty() && !isLoading,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Claude.ink,
                    contentColor = Claude.background,
                    disabledContainerColor = Claude.subtle,
                    disabledContentColor = Claude.background,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Claude.background, strokeWidth = 2.dp)
                } else {
                    Text("Continue", fontWeight = FontWeight.Bold)
                }
            }

            TextButton(
                onClick = { scope.launch { submit(funnyNames.random()) } },
                enabled = !isLoading,
            ) {
                Text("Skip for now", fontSize = 15.sp, color = Claude.subtle)
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}
