package com.tinto.android.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiPiece(
    val startXFraction: Float,
    val velocityY: Float,     // px/s at 1x density baseline
    val drift: Float,         // horizontal sway amplitude
    val spinSpeed: Float,     // degrees/s
    val delaySeconds: Float,
    val color: Color,
    val width: Float,
    val height: Float,
)

private val confettiColors = listOf(
    Color(0xFFFF3B30), Color(0xFF007AFF), Color(0xFFFFCC00),
    Color(0xFF34C759), Color(0xFFAF52DE), Color(0xFFFF9500), Color(0xFFFF2D55),
)

/**
 * Port of the iOS `ConfettiView` (CAEmitterLayer): a short burst of falling,
 * spinning rectangles from the top edge, fading out over ~3.5 s.
 */
@Composable
fun ConfettiView(modifier: Modifier = Modifier) {
    val pieces = remember {
        List(120) {
            ConfettiPiece(
                startXFraction = Random.nextFloat(),
                velocityY = 500f + Random.nextFloat() * 400f,
                drift = 20f + Random.nextFloat() * 60f,
                spinSpeed = (Random.nextFloat() - 0.5f) * 720f,
                delaySeconds = Random.nextFloat() * 0.8f,
                color = confettiColors.random(),
                width = 18f + Random.nextFloat() * 12f,
                height = 10f + Random.nextFloat() * 8f,
            )
        }
    }
    var progressTarget by remember { mutableStateOf(0f) }
    val durationSeconds = 4f
    val progress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween((durationSeconds * 1000).toInt(), easing = LinearEasing),
        label = "confetti",
    )
    LaunchedEffect(Unit) { progressTarget = 1f }

    Canvas(modifier.fillMaxSize()) {
        val t = progress * durationSeconds
        for (piece in pieces) {
            val localT = t - piece.delaySeconds
            if (localT <= 0f) continue
            val alpha = (1f - localT / 3.5f).coerceIn(0f, 1f)
            if (alpha <= 0f) continue
            // Constant velocity + light gravity term, like the CAEmitter config.
            val y = -20f + piece.velocityY * localT + 90f * localT * localT
            if (y > size.height + 40f) continue
            val x = piece.startXFraction * size.width +
                piece.drift * sin(localT * 2f * PI.toFloat() * 0.8f)
            rotate(piece.spinSpeed * localT, pivot = Offset(x, y)) {
                drawRect(
                    color = piece.color.copy(alpha = alpha),
                    topLeft = Offset(x - piece.width / 2f, y - piece.height / 2f),
                    size = Size(piece.width, piece.height),
                )
            }
        }
    }
}
