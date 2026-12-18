package com.swara.music.ui.component

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.swara.music.constants.DisableBlurKey
import com.swara.music.constants.UiStyleMode
import com.swara.music.constants.UiStyleModeKey
import com.swara.music.utils.rememberEnumPreference
import com.swara.music.utils.rememberPreference

/**
 * Helper global untuk mengecek apakah user sedang memilih gaya UI BitChord Glass.
 */
@Composable
fun rememberIsBitChordGlass(): Boolean {
    val (mode) = rememberEnumPreference(UiStyleModeKey, defaultValue = UiStyleMode.BITCHORD_GLASS)
    return mode == UiStyleMode.BITCHORD_GLASS
}

/**
 * Helper untuk mengecek apakah efek blur aktif dan didukung oleh perangkat.
 */
@Composable
fun rememberGlassBlurSupported(): Boolean {
    val (disableBlur) = rememberPreference(DisableBlurKey, defaultValue = false)
    return !disableBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
}

/**
 * Permukaan frosted glass ala BitChord dengan fallback gelap OLED yang tetap bersih
 * saat efek blur dimatikan atau pada perangkat Android < 12.
 */
fun Modifier.swaraBitChordGlass(
    enabled: Boolean,
    shape: Shape = RoundedCornerShape(22.dp),
    tintAlpha: Float = 0.10f,
    borderAlpha: Float = 0.16f,
    borderWidth: Dp = 0.75.dp,
): Modifier {
    if (!enabled) {
        return this
            .clip(shape)
            .background(Color(0xFF141416), shape)
    }
    return this
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = tintAlpha + 0.04f),
                    Color(0xFF141418).copy(alpha = 0.72f),
                ),
            ),
            shape = shape,
        )
        .border(
            width = borderWidth,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = borderAlpha + 0.06f),
                    Color.White.copy(alpha = borderAlpha * 0.35f),
                ),
            ),
            shape = shape,
        )
}
