package com.swara.music.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class Snowflake(
    val xFrac: Float,
    val yOffset: Float,
    val radiusDp: Float,
    val speed: Float,
    val swayAmp: Float,
    val phase: Float,
    val alpha: Float,
)

/**
 * Lightweight, non-interactive gentle snowfall overlay for the Swara Christmas & New Year event.
 * Uses a single infinite clock and Canvas draw pass (zero per-frame allocations, zero touch blocking).
 */
@Composable
fun SwaraHolidaySnowfallOverlay(
    modifier: Modifier = Modifier,
    flakeColor: Color = Color.White,
    flakeCount: Int = 34,
) {
    val flakes = remember(flakeCount) {
        val rng = Random(20261225)
        List(flakeCount) {
            Snowflake(
                xFrac = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                radiusDp = 1.4f + rng.nextFloat() * 2.4f,
                speed = 0.55f + rng.nextFloat() * 0.9f,
                swayAmp = 8f + rng.nextFloat() * 14f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.25f + rng.nextFloat() * 0.52f,
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "swaraHolidaySnow")
    val tick by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "snowTick",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        for (flake in flakes) {
            val yFrac = (flake.yOffset + tick * flake.speed) % 1f
            val y = yFrac * h
            val sway = sin(tick * 2f * PI.toFloat() * 2f + flake.phase) * flake.swayAmp.dp.toPx()
            val x = (flake.xFrac * w + sway).coerceIn(0f, w)
            // Softly fade out near the bottom edge
            val bottomFade = (1f - ((yFrac - 0.75f) / 0.25f).coerceIn(0f, 1f))
            drawCircle(
                color = flakeColor.copy(alpha = flake.alpha * bottomFade),
                radius = flake.radiusDp.dp.toPx(),
                center = Offset(x, y),
            )
        }
    }
}
