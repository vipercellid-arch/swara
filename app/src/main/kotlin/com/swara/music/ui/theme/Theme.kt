// Theme.kt

package com.swara.music.ui.theme

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.materialkolor.score.Score

val DefaultThemeColor = Color(0xFF8E8E8E)

/**
 * mochy renders dark-only.
 *
 * The light palette was never finished - large parts of the UI hardcode white text and dark
 * glass - so on a light-mode phone the app looked broken rather than light. Pinned here as one
 * switch instead of being decided independently at every call site.
 */
const val ForceDarkTheme = true

@Composable
fun MochyTheme(
    darkTheme: Boolean = ForceDarkTheme,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current

    // Dynamic (Material You) colour is deliberately not used - the app ships its own palette.
    // The branch is gone rather than dead-but-present: dynamic*ColorScheme is API 31.
    SwaraThemeState.isLight = !darkTheme
    val baseColorScheme = run {

        if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFFE0E0E0),
                onPrimary = Color.Black,
                primaryContainer = Color(0xFF333333),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFB0B0B0),
                onSecondary = Color.Black,
                secondaryContainer = Color(0xFF2C2C2C),
                onSecondaryContainer = Color.White,
                background = Color.Black,
                onBackground = Color.White,
                surface = Color.Black,
                onSurface = Color.White,
                surfaceVariant = Color(0xFF1A1A1A),
                onSurfaceVariant = Color.White,
                surfaceTint = Color.Black
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF111318),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE5EAF3),
                onPrimaryContainer = Color(0xFF111318),
                secondary = Color(0xFF3E4552),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE8ECF4),
                onSecondaryContainer = Color(0xFF111318),
                background = Color(0xFFF3F6FA),
                onBackground = Color(0xFF111318),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF111318),
                surfaceVariant = Color(0xFFEDF1F7),
                onSurfaceVariant = Color(0xFF5A6270),
                surfaceContainer = Color(0xFFF0F3F8),
                surfaceContainerHigh = Color(0xFFE6EBF3),
                outline = Color(0xFFCBD3E0),
                outlineVariant = Color(0xFFE1E6EF),
                surfaceTint = Color.White,
            )
        }
    }

    val colorScheme = remember(baseColorScheme, pureBlack, darkTheme) {
        if (darkTheme && pureBlack) {
            baseColorScheme.pureBlack(true)
        } else {
            baseColorScheme
        }
    }

    val fontConfig = rememberSwaraFontConfig()
    androidx.compose.runtime.LaunchedEffect(fontConfig.global.fontId, fontConfig.importedPath) {
        val globalFam = resolveFontFamily(fontConfig.global.fontId, fontConfig.importedPath)
        LookFont.family = if (fontConfig.global.fontId == FONT_INTER) null else globalFam
    }
    val typography = remember(fontConfig) { buildSwaraTypography(fontConfig) }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
    ) {
        ProvideTextStyle(
            value = typography.bodyLarge,
            content = content
        )
    }
}

fun Bitmap.extractThemeColor(): Color {
    val colorsToPopulation = Palette.from(this)
        .maximumColorCount(8)
        .generate()
        .swatches
        .associate { it.rgb to it.population }
    val rankedColors = Score.score(colorsToPopulation)
    return Color(rankedColors.first())
}

fun Bitmap.extractGradientColors(): List<Color> {
    val extractedColors = Palette.from(this)
        .maximumColorCount(64)
        .generate()
        .swatches
        .associate { it.rgb to it.population }

    val orderedColors = Score.score(extractedColors, 2, 0xff4285f4.toInt(), true)
        .sortedByDescending { Color(it).luminance() }

    return if (orderedColors.size >= 2)
        listOf(Color(orderedColors[0]), Color(orderedColors[1]))
    else
        listOf(Color(0xFF595959), Color(0xFF0D0D0D))
}

fun ColorScheme.pureBlack(apply: Boolean) =
    if (apply) copy(
        surface = Color.Black,
        background = Color.Black
    ) else this

val ColorSaver = object : Saver<Color, Int> {
    override fun restore(value: Int): Color = Color(value)
    override fun SaverScope.save(value: Color): Int = value.toArgb()
}

data class SwaraPalette(
    val isLight: Boolean,
    val bg: Color,
    val card: Color,
    val cardElevated: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val pillBg: Color,
    val accentBg: Color,
    val accentText: Color,
    val divider: Color,
)

@Composable
fun rememberSwaraPalette(): SwaraPalette {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    return remember(isLight) {
        if (isLight) {
            SwaraPalette(
                isLight = true,
                bg = Color(0xFFF3F6FA),
                card = Color(0xFFFFFFFF),
                cardElevated = Color(0xFFEDF1F7),
                cardBorder = Color(0xFFE1E6EF),
                textPrimary = Color(0xFF111318),
                textSecondary = Color(0xFF5A6270),
                textMuted = Color(0xFF7A8394),
                pillBg = Color(0xFFE8ECF4),
                accentBg = Color(0xFF111318),
                accentText = Color.White,
                divider = Color(0xFFE1E6EF),
            )
        } else {
            SwaraPalette(
                isLight = false,
                bg = Color.Black,
                card = Color(0xFF17171F),
                cardElevated = Color(0xFF1F1F2A),
                cardBorder = Color(0xFF2B2B38),
                textPrimary = Color.White,
                textSecondary = Color(0xFF9CA3AF),
                textMuted = Color(0xFF6B7280),
                pillBg = Color(0xFF23232E),
                accentBg = Color.White,
                accentText = Color.Black,
                divider = Color(0xFF24242F),
            )
        }
    }
}

object SwaraThemeState {
    var isLight by androidx.compose.runtime.mutableStateOf(false)
}
