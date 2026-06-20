package com.example.tintoandroid.ui.components

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class Particle(
    var x: Float,
    var y: Float,
    val vx: Float,
    var vy: Float,
    val size: Float,
    val color: Color,
    var alpha: Float = 1.0f,
    var rotation: Float = 0f,
    val rotSpeed: Float = Random.nextFloat() * 10f - 5f
)

@Composable
fun ConfettiAnimation(
    modifier: Modifier = Modifier
) {
    val particles = remember { mutableStateListOf<Particle>() }
    val colors = listOf(
        Color(0xFFC15F3C), // Crail
        Color(0xFFE5A93B), // Gold
        Color(0xFF4A90E2), // Blue
        Color(0xFF50E3C2), // Mint
        Color(0xFF9013FE)  // Purple
    )

    LaunchedEffect(Unit) {
        val initialParticles = List(100) {
            val angle = Random.nextFloat() * 360f
            val speed = Random.nextFloat() * 18f + 6f
            val radians = Math.toRadians(angle.toDouble())
            Particle(
                x = 0f,
                y = 0f,
                vx = (cos(radians) * speed).toFloat(),
                vy = (sin(radians) * speed).toFloat() - 8f, // bias upwards
                size = Random.nextFloat() * 20f + 10f,
                color = colors[Random.nextInt(colors.size)]
            )
        }
        particles.addAll(initialParticles)

        var lastTime = withInfiniteAnimationFrameMillis { it }
        while (isActive && particles.isNotEmpty()) {
            withInfiniteAnimationFrameMillis { frameTime ->
                val dt = ((frameTime - lastTime) / 16f).coerceIn(0f, 2f)
                lastTime = frameTime

                val iterator = particles.listIterator()
                while (iterator.hasNext()) {
                    val p = iterator.next()
                    p.x += p.vx * dt
                    p.y += p.vy * dt
                    p.vy += 0.5f * dt
                    p.alpha -= 0.015f * dt
                    p.rotation += p.rotSpeed * dt

                    if (p.alpha <= 0f) {
                        iterator.remove()
                    } else {
                        iterator.set(p)
                    }
                }
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val canvasWidth = size.width
        val canvasHeight = size.height

        particles.forEach { p ->
            if (p.x == 0f && p.y == 0f) {
                p.x = canvasWidth / 2f
                p.y = canvasHeight / 3f
            }

            rotate(p.rotation, pivot = Offset(p.x, p.y)) {
                drawRect(
                    color = p.color,
                    topLeft = Offset(p.x - p.size / 2f, p.y - p.size / 2f),
                    size = androidx.compose.ui.geometry.Size(p.size, p.size),
                    alpha = p.alpha
                )
            }
        }
    }
}
