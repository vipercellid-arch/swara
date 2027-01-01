// FrostedGlass.kt

package com.swara.music.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import android.app.ActivityManager
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.dp
import com.swara.music.constants.ChromeGlassStyle
import com.swara.music.constants.ChromeGlassStyleKey
import com.swara.music.constants.DisableBlurKey
import com.swara.music.utils.rememberEnumPreference
import com.swara.music.utils.rememberPreference

/*
 * The floating chrome, the nav bar and the mini player, drawn to the Figma: #131313 at 78% over
 * the blurred app, a 2px white hairline at 5% just inside the edge, and a faint shadow under it.
 * Both bars use what's here, so they can't drift apart.
 */

/** How much of the chrome colour covers the blurred app. */
private const val FrostTintAlpha = 0.78f

/** The hairline is 2 real pixels on every screen, not 2dp: any thicker and it reads as a border. */
private const val ChromeOutlineWidthPx = 2f
private val ChromeOutlineColor: Color get() = (if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color.Black else Color.White).copy(alpha = 0.07f)
private val ChromeOutlineStroke = Stroke(ChromeOutlineWidthPx)

/** Lifts the chrome off a light page without looking like a dark halo on a black one. */
val ChromeShadow = Shadow(radius = 6.3.dp, color = Color.Black.copy(alpha = 0.12f), spread = 2.dp)

/** The lit tab's pill in the nav bar, and the round press behind the mini player's buttons. */
val ChromeHighlightColor: Color get() = (if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color.Black else Color.White).copy(alpha = 0.08f)

/**
 * A faint grain over the glass. A dark blur only has a few shades to work with, so without it the
 * glass shows bands; this breaks them up and is too faint to see as grain.
 */
private const val FrostGrainAlpha = 0.035f
private const val FrostGrainTileSize = 64

/** A small tile of grain, half lighter and half darker pixels, repeated over the glass. Made once. */
private val FrostGrainBrush: ShaderBrush by lazy {
    val random = java.util.Random(0x6A55)
    val pixels = IntArray(FrostGrainTileSize * FrostGrainTileSize) {
        val alpha = random.nextInt(256) shl 24
        if (random.nextBoolean()) alpha or 0xFFFFFF else alpha
    }
    val tile = android.graphics.Bitmap.createBitmap(
        pixels, FrostGrainTileSize, FrostGrainTileSize, android.graphics.Bitmap.Config.ARGB_8888,
    )
    ShaderBrush(ImageShader(tile.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

/**
 * The frosted glass behind the nav bar and the mini player.
 *
 * The blur reads a margin of the app around the glass (see `bleed` on [GlassPillBackground]). It
 * used to see only what was right under the glass and repeat the edge row past it, so anything
 * bright touching an edge was smeared across the whole bar: streaks while scrolling, and a flash
 * of glow each time a cover or a title crossed in. The parent has to clip it to its shape.
 */
@Composable
fun FrostedChromeGlass(
    state: GlassState,
    pureBlack: Boolean,
    accentWash: (() -> Color)?,
    modifier: Modifier = Modifier,
    // which bar this is, so a look's glass shader can draw each one its own way
    surface: ChromeSurface = ChromeSurface.NavBar,
    // the lit tab's pill for a glass that draws it, given the bar's size; read while drawing
    pill: ((Size) -> ChromePill?)? = null,
) {
    val moduleGlass = rememberChromeModuleGlass()
    if (moduleGlass != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        ModuleChromeGlass(state, moduleGlass, pureBlack, accentWash, surface, modifier, pill)
        return
    }
    val context = LocalContext.current
    val isLightTheme = com.swara.music.ui.theme.SwaraThemeState.isLight
    val (swaraGlassMode) = rememberPreference(com.swara.music.constants.SwaraGlassModeKey, defaultValue = "glass")
    val liquidGlass = swaraGlassMode != "solid"
    val (blurOff) = rememberPreference(DisableBlurKey, defaultValue = false)
    if (!liquidGlass) {
        val solidColor = if (isLightTheme) Color(0xFFFFFFFF) else Color(0xFF121212)
        Box(modifier = modifier.background(solidColor))
        return
    }
    val blurQuality = LocalBlurQuality.current
    val isLowRamDevice = remember(context) {
        runCatching {
            val am = context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.isLowRamDevice == true
        }.getOrDefault(false)
    }
    // 3-Tier Adaptive Liquid Glass Engine:
    // Tier 1 (HP Kentang / Android <12 / Low-RAM / Low Quality): Zero-Blur Ambient Translucent Mesh + Specular Rim (0% GPU blur cost)
    // Tier 2/3 (Android 12+ High Quality): Hardware RenderNode Blur + Specular Rim + Subtle Film Grain
    val useZeroBlurLiquidTier = liquidGlass && (
        blurOff ||
            android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S ||
            isLowRamDevice ||
            blurQuality == com.swara.music.constants.BlurQuality.LOW
        )
    val color = when {
        isLightTheme -> Color(0xFFF6F7FA)
        pureBlack -> Color.Black
        else -> GlassChromeColor
    }
    val tintAlpha = when {
        isLightTheme -> if (liquidGlass) 0.46f else 0.86f
        else -> if (liquidGlass) 0.36f else FrostTintAlpha
    }
    val grain = !useZeroBlurLiquidTier && blurQuality == com.swara.music.constants.BlurQuality.HIGH
    if (useZeroBlurLiquidTier) {
        val meshAlpha = if (isLightTheme) 0.76f else 0.66f
        val sheenTop = if (isLightTheme) Color.White.copy(alpha = 0.74f) else Color.White.copy(alpha = 0.22f)
        val sheenMid = if (isLightTheme) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.05f)
        Box(
            modifier = modifier
                .background(color.copy(alpha = meshAlpha))
                .drawWithContent {
                    drawContent()
                    accentWash?.invoke()?.let { wash ->
                        if (wash.alpha > 0.001f) {
                            drawRect(color = wash.copy(alpha = (wash.alpha * 1.15f).coerceAtMost(0.24f)))
                        }
                    }
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to sheenTop,
                            0.38f to sheenMid,
                            1f to Color.Transparent,
                        ),
                    )
                },
        )
        return
    }
    Box(
        modifier = modifier.drawWithContent {
            drawContent()
            if (liquidGlass) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = if (isLightTheme) 0.52f else 0.14f),
                        0.35f to Color.White.copy(alpha = if (isLightTheme) 0.08f else 0.02f),
                        1f to Color.Transparent,
                    ),
                )
            }
            if (grain) drawRect(brush = FrostGrainBrush, alpha = FrostGrainAlpha)
        }
    ) {
        GlassPillBackground(
            state = state,
            blurRadius = { GlassChromeBlurRadius },
            tint = color.copy(alpha = tintAlpha),
            foundationColor = color,
            accentWash = accentWash,
            // Only reaches the margin's outer edge now, too far out to show.
            tileMode = android.graphics.Shader.TileMode.CLAMP,
            bleed = true,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** the look's glass while the bars draw it, so a bar can leave out the hairline, shadow or pill the glass draws itself; null while they keep mochy's frost */
@Composable
internal fun rememberChromeModuleGlass(): com.swara.music.modules.skin.ActiveGlass? {
    // a look module can swap the frost for a glass shader of its own; android 13+ runs it, older phones and blur switched off keep the frost
    val (style) = rememberEnumPreference(ChromeGlassStyleKey, defaultValue = ChromeGlassStyle.FROSTED)
    val (blurOff) = rememberPreference(DisableBlurKey, defaultValue = false)
    val glass = com.swara.music.modules.skin.ActiveSkin.glass
    return glass.takeIf { style == ChromeGlassStyle.MODULE && !blurOff && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU }
}

/** the bars that share the chrome glass; [kind] is the number a look's glass shader gets for each */
enum class ChromeSurface(val kind: Float) { NavBar(0f), MiniPlayer(1f), WideBar(2f) }

/**
 * The chrome's hairline round a rounded rect, kept just inside it so the parent's clip can't
 * shave half of it off. [alpha] fades it, for the mini player as it opens.
 */
fun DrawScope.drawChromeOutline(
    topLeft: Offset,
    size: Size,
    cornerRadius: Float,
    alpha: Float = 1f,
) {
    val half = ChromeOutlineWidthPx / 2f
    drawRoundRect(
        color = ChromeOutlineColor,
        topLeft = Offset(topLeft.x + half, topLeft.y + half),
        size = Size(size.width - ChromeOutlineWidthPx, size.height - ChromeOutlineWidthPx),
        cornerRadius = CornerRadius((cornerRadius - half).coerceAtLeast(0f)),
        style = ChromeOutlineStroke,
        alpha = alpha,
    )
}

/**
 * Pure OLED monochrome dark (#000000) / crisp editorial light (#F3F4F8) screen background.
 */
@Composable
fun Modifier.swaraScreenBackground(
    showGlow: Boolean = true,
    showDots: Boolean = true,
): Modifier {
    val bg = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFFF3F4F8) else Color(0xFF000000)
    return this.background(bg)
}
