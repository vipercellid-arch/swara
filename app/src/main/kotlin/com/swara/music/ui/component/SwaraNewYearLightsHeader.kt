package com.swara.music.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.sin

private val NewYearBulbPalette = listOf(
    Color(0xFFFFD166), // Warm Gold
    Color(0xFF4CC9F0), // Ice Blue
    Color(0xFFFF5D73), // Festive Coral
    Color(0xFF4AD66D), // Mint Emerald
    Color(0xFFC77DFF), // Soft Violet
)

/**
 * Swara v2.2.2: Lightweight 100% vector Canvas New Year string lights header (Auvalys-inspired).
 * Zero bitmap allocations, crisp on every DPI, and smooth 60fps even on low-end devices.
 */
@Composable
fun SwaraNewYearLightsHeader(
    isLightTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "swaraNewYearLights")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "lightsPhase",
    )

    val wireColor = if (isLightTheme) {
        Color(0xFF2B2F3A).copy(alpha = 0.42f)
    } else {
        Color.White.copy(alpha = 0.28f)
    }
    val socketColor = if (isLightTheme) Color(0xFF3A3F4B) else Color(0xFF8C92A4)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Gentle catenary drape across the very top of Home
        val baseTop = h * 0.22f
        val sag = (h * 0.26f).coerceAtMost(14f * density)
        val wirePath = Path().apply {
            moveTo(0f, baseTop)
            quadraticTo(w * 0.5f, baseTop + sag, w, baseTop)
        }
        drawPath(
            path = wirePath,
            color = wireColor,
            style = Stroke(width = 1.35f * density, cap = StrokeCap.Round),
        )

        // Responsive bulb count for phone vs tablet
        val bulbCount = ((w / (24f * density)).toInt()).coerceIn(14, 34)
        val bulbRadius = 3.1f * density
        val glowRadius = 10.5f * density

        for (i in 0 until bulbCount) {
            val t = (i + 0.5f) / bulbCount.toFloat()
            val x = w * t
            // Quadratic Bezier y(t) = (1-t)^2*y0 + 2(1-t)t*yc + t^2*y2
            val oneMinusT = 1f - t
            val wireY = oneMinusT * oneMinusT * baseTop +
                2f * oneMinusT * t * (baseTop + sag) +
                t * t * baseTop

            val dropLen = (3.5f + (i % 3) * 1.4f) * density
            val bulbY = wireY + dropLen

            // Tiny socket stem
            drawLine(
                color = socketColor.copy(alpha = 0.72f),
                start = Offset(x, wireY),
                end = Offset(x, bulbY - bulbRadius * 0.6f),
                strokeWidth = 1.4f * density,
                cap = StrokeCap.Round,
            )

            // Phase-shifted twinkle
            val wave = (sin(phase + i * 1.15f) * 0.5f + 0.5f)
            val intensity = 0.48f + 0.52f * wave
            val bulbColor = NewYearBulbPalette[i % NewYearBulbPalette.size]

            // Soft radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        bulbColor.copy(alpha = (if (isLightTheme) 0.42f else 0.55f) * intensity),
                        Color.Transparent,
                    ),
                    center = Offset(x, bulbY),
                    radius = glowRadius,
                ),
                radius = glowRadius,
                center = Offset(x, bulbY),
            )

            // Bulb core
            drawCircle(
                color = bulbColor.copy(alpha = (0.68f + 0.32f * intensity).coerceIn(0f, 1f)),
                radius = bulbRadius,
                center = Offset(x, bulbY),
            )

            // Specular highlight dot
            drawCircle(
                color = Color.White.copy(alpha = 0.72f * intensity),
                radius = bulbRadius * 0.38f,
                center = Offset(x - bulbRadius * 0.25f, bulbY - bulbRadius * 0.25f),
            )
        }
    }
}
