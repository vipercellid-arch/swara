package com.swara.music.ui.screens.setup.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.swara.music.ui.theme.InterFontFamily

/** Standard ID-1 card aspect ratio shared by ProfileScreen & Recap IdCardBack. */
internal const val IdCardAspect = 1.586f

/** Layout anchors captured on the Profile ID card so ProfileMorph can animate smoothly. */
internal class IdCardAnchors {
    var root: LayoutCoordinates? = null
    var photo: LayoutCoordinates? = null
    var name: LayoutCoordinates? = null
    var nameLayout: TextLayoutResult? = null
    var number: LayoutCoordinates? = null
    var numberLayout: TextLayoutResult? = null

    val isReady: Boolean
        get() = root?.isAttached == true &&
            photo?.isAttached == true &&
            name?.isAttached == true &&
            nameLayout != null &&
            number?.isAttached == true &&
            numberLayout != null
}

/** Normalized display name printed on the listener card. */
internal fun idCardName(username: String): String =
    username.trim().ifEmpty { "Pendengar Swara" }

/** Vertical repeated marquee strip rendered along the right edge of IdCardBack. */
@Composable
internal fun MarqueeStrip(
    text: String,
    color: Color,
    background: Color,
    modifier: Modifier = Modifier,
    fontSizeSp: Float = 14f,
) {
    val measurer = rememberTextMeasurer()
    val label = remember(text) { "$text   ·   " }
    val style = remember(color, fontSizeSp) {
        TextStyle(
            color = color,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = fontSizeSp.coerceAtLeast(8f).sp,
            letterSpacing = 1.5.sp,
        )
    }
    val measured = remember(label, style) { measurer.measure(label, style) }

    Canvas(
        modifier = modifier
            .background(background)
            .clipToBounds(),
    ) {
        val step = measured.size.width.toFloat().coerceAtLeast(1f)
        val textHeight = measured.size.height.toFloat()
        rotate(degrees = 90f, pivot = Offset.Zero) {
            var x = 0f
            val y = -(size.width + textHeight) / 2f
            while (x < size.height + step) {
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(x, y),
                )
                x += step
            }
        }
    }
}
