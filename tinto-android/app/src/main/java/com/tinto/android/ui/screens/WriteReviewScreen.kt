package com.tinto.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.tinto.android.core.AuthTokenStore
import com.tinto.android.model.Cafe
import com.tinto.android.ui.activityViewModel
import com.tinto.android.ui.components.InlineTitleBar
import com.tinto.android.ui.theme.Claude
import com.tinto.android.viewmodel.ReviewViewModel
import kotlinx.coroutines.launch

/** Port of the iOS `WriteReviewView`. */
@Composable
fun WriteReviewScreen(navController: NavHostController, cafe: Cafe) {
    val viewModel: ReviewViewModel = activityViewModel(key = "review-${cafe.id}")
    val isSubmitting by viewModel.isSubmitting.collectAsState()
    val token by AuthTokenStore.tokenFlow.collectAsState()
    val isSignedIn = token != null
    val scope = rememberCoroutineScope()

    var selectedRating by remember { mutableIntStateOf(0) }
    var comment by remember { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .background(Claude.background),
    ) {
        InlineTitleBar("Write a Review", onBack = { navController.popBackStack() })

        Column(
            Modifier
                .fillMaxSize()
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                "How was ${cafe.name}?",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Claude.ink,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Row(
                Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                (1..5).forEach { star ->
                    IconButton(onClick = { selectedRating = star }) {
                        Icon(
                            if (star <= selectedRating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "$star stars",
                            tint = Claude.subtle,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Comment (optional)",
                    fontSize = 12.sp,
                    color = Claude.subtle,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                BasicTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    textStyle = TextStyle(color = Claude.ink, fontSize = 16.sp),
                    cursorBrush = SolidColor(Claude.ink),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .heightIn(min = 100.dp)
                        .background(Claude.sand, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                )
            }

            Spacer(Modifier.weight(1f))

            if (!isSignedIn) {
                Text(
                    "Sign in to write a review.",
                    fontSize = 12.sp,
                    color = Claude.subtle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }

            Button(
                onClick = {
                    scope.launch {
                        val success = viewModel.submitReview(
                            cafeId = cafe.id,
                            rating = selectedRating,
                            comment = comment.ifEmpty { null },
                        )
                        if (success) navController.popBackStack()
                    }
                },
                enabled = selectedRating != 0 && !isSubmitting && isSignedIn,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Claude.ink,
                    contentColor = Claude.background,
                    disabledContainerColor = Claude.subtle.copy(alpha = 0.3f),
                    disabledContentColor = Claude.background,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Claude.background, strokeWidth = 2.dp)
                } else {
                    Text("Submit Review", fontSize = 16.sp)
                }
            }
        }
    }
}
