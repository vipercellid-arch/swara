// SwaraAmbientCoverGlow.kt — Swara v2.5.0 Global Dotted-Grid + Dynamic Top & Bottom Ambient Cover Glow
package com.swara.music.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.swara.music.ui.theme.SwaraThemeState

/**
 * Shared drawing routine for Swara v2.5.0 signature backdrop:
 * 1. Base surface (#F7F8FA in Light Mode, #000000 OLED in Dark Mode)
 * 2. Subtle editorial dotted-grid (20.dp pitch, 1.15.dp dot radius)
 * 3. Ambient cover-art color glow ONLY at top edge (0%..26%) and bottom edge (76%..100%),
 *    keeping the center (26%..76%) 100% clean and high-contrast.
 */
private fun DrawScope.drawSwaraBackdrop(
    animatedTint: Color,
    mode: String,
    isLight: Boolean,
    drawBase: Boolean,
    showDots: Boolean,
    showGlow: Boolean,
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    if (drawBase) {
        drawRect(color = if (isLight) Color(0xFFF7F8FA) else Color.Black)
    }

    if (showGlow && mode != "off") {
        val topAlpha = when {
            mode == "full" && isLight -> 0.42f
            mode == "full" && !isLight -> 0.48f
            isLight -> 0.26f
            else -> 0.30f
        }
        val bottomAlpha = when {
            mode == "full" && isLight -> 0.32f
            mode == "full" && !isLight -> 0.38f
            isLight -> 0.19f
            else -> 0.23f
        }

        val topBandHeight = h * 0.26f
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to animatedTint.copy(alpha = topAlpha),
                    0.42f to animatedTint.copy(alpha = topAlpha * 0.50f),
                    0.80f to animatedTint.copy(alpha = topAlpha * 0.12f),
                    1.00f to Color.Transparent,
                ),
                startY = 0f,
                endY = topBandHeight,
            ),
            topLeft = Offset.Zero,
            size = Size(w, topBandHeight),
        )

        val bottomBandHeight = h * 0.24f
        val bottomStartY = h - bottomBandHeight
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color.Transparent,
                    0.22f to animatedTint.copy(alpha = bottomAlpha * 0.14f),
                    0.58f to animatedTint.copy(alpha = bottomAlpha * 0.52f),
                    1.00f to animatedTint.copy(alpha = bottomAlpha),
                ),
                startY = bottomStartY,
                endY = h,
            ),
            topLeft = Offset(0f, bottomStartY),
            size = Size(w, bottomBandHeight),
        )
    }

    if (showDots) {
        val spacing = 20.dp.toPx()
        val radius = 1.1.dp.toPx()
        val dotColor = if (isLight) {
            Color(0xFF0F172A).copy(alpha = 0.095f)
        } else {
            Color.White.copy(alpha = 0.09f)
        }
        var y = spacing * 0.5f
        while (y < h) {
            var x = spacing * 0.5f
            while (x < w) {
                drawCircle(color = dotColor, radius = radius, center = Offset(x, y))
                x += spacing
            }
            y += spacing
        }
    }
}

@Composable
fun SwaraAmbientCoverGlow(
    coverColor: Color,
    mode: String,
    isLight: Boolean,
    modifier: Modifier = Modifier,
    showDots: Boolean = true,
) {
    val targetTint = if (isLight) {
        lerp(coverColor, Color(0xFFFFFFFF), 0.12f)
    } else {
        coverColor
    }

    val animatedTint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = tween(durationMillis = 650),
        label = "swara_ambient_glow_color",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawSwaraBackdrop(
            animatedTint = animatedTint,
            mode = mode,
            isLight = isLight,
            drawBase = false,
            showDots = showDots,
            showGlow = true,
        )
    }
}

/**
 * Reusable Swara v2.5.0 screen background modifier with base surface + subtle dotted-grid +
 * dynamic top & bottom ambient cover-art glow (center remains 100% clean).
 */
fun Modifier.swaraScreenBackground(
    showGlow: Boolean = true,
    showDots: Boolean = true,
): Modifier = composed {
    val isLight = SwaraThemeState.isLight
    val mode = SwaraThemeState.ambientGlowMode
    val coverColor = SwaraThemeState.ambientGlowColor
    val targetTint = if (isLight) {
        lerp(coverColor, Color(0xFFFFFFFF), 0.12f)
    } else {
        coverColor
    }
    val animatedTint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = tween(durationMillis = 650),
        label = "swara_screen_bg_tint",
    )
    this.drawBehind {
        drawSwaraBackdrop(
            animatedTint = animatedTint,
            mode = mode,
            isLight = isLight,
            drawBase = true,
            showDots = showDots,
            showGlow = showGlow,
        )
    }
}
