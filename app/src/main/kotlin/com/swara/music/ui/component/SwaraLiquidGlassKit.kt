package com.swara.music.ui.component

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swara.music.constants.SwaraGlassModeKey
import com.swara.music.ui.theme.SwaraThemeState
import com.swara.music.utils.rememberPreference

/**
 * Swara v2.7.7 Luxury Liquid Glass Design System (Haze 2 / Apple iOS 26 Liquid Glass inspired).
 * - Real translucent Pearl Frost Glass in Light Mode (never flat opaque white)
 * - Deep Obsidian Specular Glass in Dark Mode with prismatic Fresnel rim
 * - AGSL RuntimeShader chromatic glass refraction sheen on Android 13+ (API 33+)
 * - Tactile Liquid Press Bulge spring physics across buttons, chips, and panels
 */
@Immutable
data class SwaraGlassTokens(
    val isLight: Boolean,
    val isLiquidGlass: Boolean,
    val screenBg: Color,
    val panelFill: Color,
    val panelElevatedFill: Color,
    val fieldFill: Color,
    val pillFill: Color,
    val rimTop: Color,
    val rimBottom: Color,
    val sheenTop: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val divider: Color,
    val shadowColor: Color,
) {
    val textPrimary: Color get() = inkPrimary
    val textSecondary: Color get() = inkSecondary
    val textMuted: Color get() = inkMuted
}

private const val SWARA_LIQUID_GLASS_AGSL = """
uniform float2 iResolution;
uniform float iLightMode;
half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(iResolution, float2(1.0));
    float topBand = smoothstep(0.52, 0.0, uv.y);
    float fresnel = pow(abs(uv.x - 0.5) * 2.0, 2.2) * 0.45 + pow(1.0 - uv.y, 2.6) * 0.55;
    float r = smoothstep(0.0, 1.0, uv.x + 0.08) * fresnel;
    float g = smoothstep(0.0, 1.0, 1.0 - abs(uv.x - 0.5) * 1.4) * fresnel;
    float b = smoothstep(0.0, 1.0, 1.0 - uv.x + 0.08) * fresnel;
    if (iLightMode > 0.5) {
        float alpha = clamp(topBand * 0.24 + fresnel * 0.14, 0.0, 0.34);
        return half4(half(0.96 + r * 0.04), half(0.97 + g * 0.03), half(1.0), half(alpha));
    } else {
        float alpha = clamp(topBand * 0.16 + fresnel * 0.12, 0.0, 0.24);
        return half4(half(0.84 + r * 0.16), half(0.89 + g * 0.11), half(1.0), half(alpha));
    }
}
"""

@Composable
fun rememberSwaraGlassTokens(): SwaraGlassTokens {
    val isLight = SwaraThemeState.isLight
    val (glassMode) = rememberPreference(SwaraGlassModeKey, defaultValue = "glass")
    val isLiquid = glassMode != "solid"
    return remember(isLight, isLiquid) {
        if (isLight) {
            SwaraGlassTokens(
                isLight = true,
                isLiquidGlass = isLiquid,
                screenBg = Color(0xFFEDF1F8),
                panelFill = if (isLiquid) Color(0xB3FFFFFF) else Color(0xFFFFFFFF),
                panelElevatedFill = if (isLiquid) Color(0xCCFFFFFF) else Color(0xFFFFFFFF),
                fieldFill = if (isLiquid) Color(0xA6E9EEF8) else Color(0xFFE7EBF3),
                pillFill = if (isLiquid) Color(0xBFFFFFFF) else Color(0xFFFFFFFF),
                rimTop = Color(0xF5FFFFFF),
                rimBottom = Color(0x360F172A),
                sheenTop = Color(0xA6FFFFFF),
                inkPrimary = Color(0xFF0F172A),
                inkSecondary = Color(0xFF334155),
                inkMuted = Color(0xFF526074),
                divider = Color(0x1C0F172A),
                shadowColor = Color(0x1F0F172A),
            )
        } else {
            SwaraGlassTokens(
                isLight = false,
                isLiquidGlass = isLiquid,
                screenBg = Color(0xFF000000),
                panelFill = if (isLiquid) Color(0x9C151822) else Color(0xFF14161A),
                panelElevatedFill = if (isLiquid) Color(0xB81D2130) else Color(0xFF1A1D24),
                fieldFill = if (isLiquid) Color(0x99181C26) else Color(0xFF181B22),
                pillFill = if (isLiquid) Color(0xAD1C202D) else Color(0xFF1A1D24),
                rimTop = Color(0x52FFFFFF),
                rimBottom = Color(0x1AFFFFFF),
                sheenTop = Color(0x2BFFFFFF),
                inkPrimary = Color(0xFFF8FAFC),
                inkSecondary = Color(0xFFCBD5E1),
                inkMuted = Color(0xFF94A3B8),
                divider = Color(0x1EFFFFFF),
                shadowColor = Color(0x75000000),
            )
        }
    }
}

/**
 * Tactile Apple iOS 26 Liquid Glass press physics: subtle bouncy scale + specular press bloom.
 */
fun Modifier.swaraLiquidPress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.955f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "swaraLiquidPressScale",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.16f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "swaraLiquidPressGlow",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .drawWithContent {
            drawContent()
            if (glowAlpha > 0.005f) {
                drawRect(color = Color.White.copy(alpha = glowAlpha))
            }
        }
}

fun Modifier.swaraLiquidGlass(
    shape: Shape = RoundedCornerShape(22.dp),
    elevation: Int,
    tintOverride: Color? = null,
    borderWidth: Dp = 1.dp,
): Modifier = swaraLiquidGlass(
    shape = shape,
    elevated = elevation >= 2,
    accentTint = tintOverride,
    borderWidth = borderWidth,
)

fun Modifier.swaraLiquidGlass(
    shape: Shape = RoundedCornerShape(22.dp),
    elevated: Boolean = false,
    accentTint: Color? = null,
    borderWidth: Dp = 1.dp,
): Modifier = composed {
    val tokens = rememberSwaraGlassTokens()
    val baseFill = if (elevated) tokens.panelElevatedFill else tokens.panelFill
    val agslShader = remember(tokens.isLiquidGlass) {
        if (tokens.isLiquidGlass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(SWARA_LIQUID_GLASS_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    val rimBrush = remember(tokens, accentTint) {
        val prismaticMid = if (tokens.isLight) Color(0x6693C5FD) else Color(0x38818CF8)
        Brush.linearGradient(
            colors = listOf(
                accentTint?.copy(alpha = if (tokens.isLight) 0.48f else 0.62f) ?: tokens.rimTop,
                prismaticMid,
                tokens.rimBottom,
            ),
            start = Offset.Zero,
            end = Offset(640f, 640f),
        )
    }
    this
        .shadow(
            elevation = if (tokens.isLight) (if (elevated) 10.dp else 6.dp) else (if (elevated) 14.dp else 10.dp),
            shape = shape,
            ambientColor = tokens.shadowColor,
            spotColor = tokens.shadowColor,
            clip = false,
        )
        .clip(shape)
        .background(baseFill)
        .drawBehind {
            if (tokens.isLiquidGlass) {
                if (agslShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    runCatching {
                        agslShader.setFloatUniform("iResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                        agslShader.setFloatUniform("iLightMode", if (tokens.isLight) 1f else 0f)
                        drawRect(brush = ShaderBrush(agslShader))
                    }
                } else {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to tokens.sheenTop,
                            0.38f to Color.Transparent,
                            1f to (if (tokens.isLight) Color(0x0D0F172A) else Color(0x14FFFFFF)),
                        ),
                    )
                }
                // Crisp inner top specular lip
                drawLine(
                    color = if (tokens.isLight) Color(0xCCFFFFFF) else Color(0x40FFFFFF),
                    start = Offset(size.width * 0.08f, 1f),
                    end = Offset(size.width * 0.92f, 1f),
                    strokeWidth = 1.5f,
                )
            }
            if (accentTint != null) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentTint.copy(alpha = if (tokens.isLight) 0.16f else 0.26f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.18f),
                        radius = size.maxDimension * 0.88f,
                    ),
                )
            }
        }
        .border(BorderStroke(borderWidth, rimBrush), shape)
}

@Composable
fun SwaraGlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    elevated: Boolean = false,
    accentTint: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.swaraLiquidGlass(
            shape = shape,
            elevated = elevated,
            accentTint = accentTint,
        ),
        content = content,
    )
}

/**
 * Luxury circular Liquid Glass Back Button with Liquid Press Bulge and guaranteed Light/Dark contrast.
 */
@Composable
fun SwaraGlassBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Kembali",
    size: Dp = 42.dp,
) {
    val tokens = rememberSwaraGlassTokens()
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(size)
            .swaraLiquidPress(interactionSource, pressedScale = 0.92f)
            .swaraLiquidGlass(shape = CircleShape, elevated = true)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = contentDescription,
            tint = tokens.inkPrimary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun SwaraGlassIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tint: Color? = null,
    size: Dp = 42.dp,
    accentTint: Color? = null,
) {
    val tokens = rememberSwaraGlassTokens()
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(size)
            .swaraLiquidPress(interactionSource, pressedScale = 0.92f)
            .swaraLiquidGlass(shape = CircleShape, elevated = true, accentTint = accentTint)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint ?: tokens.inkPrimary,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Non-overlapping floating Liquid Glass top header bar for Settings, Storage, History, etc.
 */
@Composable
fun SwaraGlassTopHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val tokens = rememberSwaraGlassTokens()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SwaraGlassBackButton(onClick = onBack)
        Box(
            modifier = Modifier
                .weight(1f)
                .swaraLiquidGlass(shape = RoundedCornerShape(22.dp), elevated = true)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = title,
                    color = tokens.inkPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = subtitle,
                        color = tokens.inkMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
        if (trailing != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = trailing,
            )
        }
    }
}

/**
 * High-contrast Liquid Glass Search Bar that never washes out in Light Mode.
 */
@Composable
fun SwaraGlassSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberSwaraGlassTokens()
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .swaraLiquidGlass(shape = shape, elevated = false)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = tokens.inkSecondary,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = tokens.inkMuted,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = tokens.inkPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(tokens.divider)
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = tokens.inkPrimary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
fun SwaraGlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val tokens = rememberSwaraGlassTokens()
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(999.dp)
    val bgColor = when {
        !enabled -> tokens.divider
        primary -> accentColor
        else -> tokens.pillFill
    }
    val contentColor = when {
        !enabled -> tokens.inkMuted
        primary -> if (accentColor.red * 0.299f + accentColor.green * 0.587f + accentColor.blue * 0.114f > 0.65f) Color(0xFF0A0F14) else Color.White
        else -> tokens.inkPrimary
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = shape,
        color = bgColor,
        border = if (!primary) BorderStroke(1.dp, if (tokens.isLight) Color(0x280F172A) else Color(0x32FFFFFF)) else null,
        modifier = modifier
            .height(44.dp)
            .swaraLiquidPress(interactionSource, pressedScale = 0.95f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = contentColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Helper to check if the current Android locale is Indonesian.
 */
@Composable
fun isSwaraIndonesian(): Boolean {
    val lang = androidx.compose.ui.platform.LocalContext.current.resources.configuration.locales[0]?.language ?: "id"
    return lang.equals("in", ignoreCase = true) || lang.equals("id", ignoreCase = true)
}

fun isSwaraIndonesianLocale(context: android.content.Context): Boolean {
    val lang = context.resources.configuration.locales[0]?.language ?: "id"
    return lang.equals("in", ignoreCase = true) || lang.equals("id", ignoreCase = true)
}
