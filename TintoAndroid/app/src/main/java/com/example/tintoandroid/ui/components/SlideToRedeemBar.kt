package com.example.tintoandroid.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tintoandroid.ui.theme.TintoTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SlideToRedeemBar(
    onRedeem: suspend () -> Unit,
    modifier: Modifier = Modifier
) {
    var isRedeeming by remember { mutableStateOf(false) }
    var width by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val thumbWidthPx = with(density) { 52.dp.toPx() }
    val paddingPx = with(density) { 8.dp.toPx() }

    val maxOffset = (width - thumbWidthPx - paddingPx).coerceAtLeast(0f)
    val dragOffset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(CircleShape)
            .background(TintoTheme.claudeSand)
            .onSizeChanged { width = it.width },
        contentAlignment = Alignment.CenterStart
    ) {
        val progress = if (maxOffset > 0) dragOffset.value / maxOffset else 0f
        val textAlpha = (1f - progress * 2f).coerceIn(0f, 1f)

        Text(
            text = "Reward ready. Slide to redeem",
            color = TintoTheme.claudeSubtle,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .align(Alignment.Center)
                .alpha(if (isRedeeming) 0f else textAlpha)
        )

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (dragOffset.value + with(density) { 4.dp.toPx() }).roundToInt(),
                        0
                    )
                }
                .width(52.dp)
                .fillMaxHeight()
                .padding(vertical = 4.dp)
                .clip(CircleShape)
                .background(TintoTheme.claudeCrail)
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = !isRedeeming,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            val target = (dragOffset.value + delta).coerceIn(0f, maxOffset)
                            dragOffset.snapTo(target)
                        }
                    },
                    onDragStopped = {
                        scope.launch {
                            if (dragOffset.value >= maxOffset * 0.9f) {
                                dragOffset.animateTo(maxOffset, spring())
                                isRedeeming = true
                                try {
                                    onRedeem()
                                } catch (e: Exception) {
                                    // Reset on error
                                    dragOffset.animateTo(0f, spring())
                                    isRedeeming = false
                                }
                            } else {
                                dragOffset.animateTo(0f, spring())
                            }
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isRedeeming) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp).offset(x = (-8).dp)
                    )
                }
            }
        }
    }
}
