package com.example.tintoandroid.ui.reviews

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tintoandroid.ui.theme.TintoTheme
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WriteReviewScreen(
    vendorId: UUID,
    vendorName: String,
    viewModel: ReviewViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var selectedRating by remember { mutableIntStateOf(0) }
    var comment by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Write a Review", fontWeight = FontWeight.Bold, color = TintoTheme.claudeInk) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TintoTheme.claudeInk
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TintoTheme.claudeBackground)
            )
        },
        containerColor = TintoTheme.claudeBackground,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = "How was $vendorName?",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TintoTheme.claudeInk
            )

            // Rating Stars
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (star in 1..5) {
                    val isSelected = star <= selectedRating
                    Icon(
                        imageVector = if (isSelected) Icons.Default.Star else Icons.Outlined.Star,
                        contentDescription = "Select $star stars",
                        tint = TintoTheme.claudeCrail,
                        modifier = Modifier
                            .size(36.dp)
                            .clickable { selectedRating = star }
                    )
                }
            }

            // Comment Box
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Comment (optional)",
                    fontSize = 12.sp,
                    color = TintoTheme.claudeSubtle
                )

                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    placeholder = { Text("Write your thoughts...", color = TintoTheme.claudeSubtle) },
                    minLines = 4,
                    maxLines = 6,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = TintoTheme.claudeSand,
                        unfocusedContainerColor = TintoTheme.claudeSand,
                        focusedTextColor = TintoTheme.claudeInk,
                        unfocusedTextColor = TintoTheme.claudeInk,
                        focusedBorderColor = TintoTheme.claudeCrail,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Submit Button
            Button(
                onClick = {
                    scope.launch {
                        val success = viewModel.submitReview(
                            vendorId = vendorId,
                            rating = selectedRating,
                            comment = comment
                        )
                        if (success) {
                            onBack()
                        }
                    }
                },
                enabled = selectedRating > 0 && !viewModel.isSubmitting,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedRating == 0) {
                        TintoTheme.claudeSubtle.copy(alpha = 0.3f)
                    } else {
                        TintoTheme.claudeInk
                    },
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                if (viewModel.isSubmitting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Text("Submit Review", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}
