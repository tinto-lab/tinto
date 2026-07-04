package com.tinto.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tinto.android.model.ReportReason
import com.tinto.android.model.ReportableType
import com.tinto.android.ui.theme.Claude
import com.tinto.android.viewmodel.ReportViewModel
import kotlinx.coroutines.launch

/**
 * Port of the iOS `ReportContentView`: report a review or photo as
 * objectionable. A single report hides the content pending moderation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportContentSheet(
    contentType: ReportableType,
    contentId: String,
    onReported: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val viewModel: ReportViewModel = viewModel(key = "report-$contentId")
    val isSubmitting by viewModel.isSubmitting.collectAsState()
    val error by viewModel.error.collectAsState()
    val scope = rememberCoroutineScope()

    var reason by remember { mutableStateOf(ReportReason.SPAM) }
    var details by remember { mutableStateOf("") }

    val contentNoun = if (contentType == ReportableType.REVIEW) "review" else "photo"

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Claude.background) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel", color = Claude.ink) }
                Text(
                    "Report $contentNoun",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = Claude.ink,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                if (isSubmitting) {
                    CircularProgressIndicator(Modifier.padding(12.dp), color = Claude.ink, strokeWidth = 2.dp)
                } else {
                    TextButton(onClick = {
                        scope.launch {
                            val ok = viewModel.submit(contentType, contentId, reason, details)
                            if (ok) {
                                onReported()
                                onDismiss()
                            }
                        }
                    }) { Text("Submit", color = Claude.crail, fontWeight = FontWeight.SemiBold) }
                }
            }

            Text(
                "Why are you reporting this $contentNoun?",
                fontSize = 13.sp,
                color = Claude.subtle,
            )

            ReportReason.entries.forEach { r ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(selected = reason == r, onClick = { reason = r }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = reason == r,
                        onClick = { reason = r },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = Claude.crail,
                            unselectedColor = Claude.subtle,
                        ),
                    )
                    Text(r.label, color = Claude.ink, fontSize = 15.sp)
                }
            }

            OutlinedTextField(
                value = details,
                onValueChange = { details = it },
                placeholder = { Text("Add details (optional)", color = Claude.subtle) },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Claude.ink,
                    unfocusedTextColor = Claude.ink,
                    focusedBorderColor = Claude.subtle,
                    unfocusedBorderColor = Claude.sand,
                ),
            )

            if (error != null) {
                Text(error ?: "", color = Claude.crail, fontSize = 13.sp)
            }
        }
    }
}
