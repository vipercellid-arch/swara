// SwaraAmbientCoverGlow.kt — Swara v2.4.0 Dynamic Top & Bottom Ambient Cover Glow
package com.swara.music.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Renders an ambient cover-art color gradient ONLY at the top edge and bottom edge
 * of the screen, keeping the middle area (24%..78%) 100% clean and un-tinted.
 *
 * Modes:
 * - "off"    : Mati (no gradient)
 * - "subtle" : Tipis (soft pastel tint in Light Mode, gentle glow in Dark Mode)
 * - "full"   : Penuh (richer top/bottom ambient color wash, still clean in the center)
 */
@Composable
fun SwaraAmbientCoverGlow(
    coverColor: Color,
    mode: String,
    isLight: Boolean,
    modifier: Modifier = Modifier,
) {
    if (mode == "off") return

    // Soften overly dark or neon colors in Light Mode so top/bottom glow always feels airy and editorial
    val targetTint = if (isLight) {
        lerp(coverColor, Color(0xFFFFFFFF), 0.18f)
    } else {
        coverColor
    }

    val animatedTint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = tween(durationMillis = 650),
        label = "swara_ambient_glow_color",
    )

    val topAlpha = when {
        mode == "full" && isLight -> 0.34f
        mode == "full" && !isLight -> 0.42f
        isLight -> 0.20f
        else -> 0.26f
    }
    val bottomAlpha = when {
        mode == "full" && isLight -> 0.26f
        mode == "full" && !isLight -> 0.32f
        isLight -> 0.15f
        else -> 0.20f
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val h = size.height
        val w = size.width
        if (h <= 0f || w <= 0f) return@Canvas

        // Top edge glow ONLY (0% -> 24% height, completely transparent before center)
        val topBandHeight = h * 0.26f
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to animatedTint.copy(alpha = topAlpha),
                    0.45f to animatedTint.copy(alpha = topAlpha * 0.48f),
                    0.82f to animatedTint.copy(alpha = topAlpha * 0.12f),
                    1.00f to Color.Transparent,
                ),
                startY = 0f,
                endY = topBandHeight,
            ),
            topLeft = Offset.Zero,
            size = Size(w, topBandHeight),
        )

        // Bottom edge glow ONLY (76% -> 100% height, completely transparent in center)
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
}
