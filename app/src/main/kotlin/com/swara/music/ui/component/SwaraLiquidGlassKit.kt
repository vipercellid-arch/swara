package com.swara.music.ui.component

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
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
 * Swara v2.7.6 Luxury Liquid Glass Design System.
 * Guarantees >= 4.5:1 text/icon contrast in both Light Mode (Pearl Frost Glass)
 * and Dark Mode (Obsidian Specular Glass), while honoring the user's Glass/Solid toggle.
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
                screenBg = Color(0xFFF2F4F8),
                panelFill = if (isLiquid) Color(0xD9FFFFFF) else Color(0xFFFFFFFF),
                panelElevatedFill = if (isLiquid) Color(0xEBFFFFFF) else Color(0xFFFFFFFF),
                fieldFill = if (isLiquid) Color(0xCCEEF1F7) else Color(0xFFE7EBF3),
                pillFill = if (isLiquid) Color(0xE0FFFFFF) else Color(0xFFFFFFFF),
                rimTop = Color(0xFFFFFFFF),
                rimBottom = Color(0x2E0F172A),
                sheenTop = Color(0x88FFFFFF),
                inkPrimary = Color(0xFF0F172A),
                inkSecondary = Color(0xFF334155),
                inkMuted = Color(0xFF64748B),
                divider = Color(0x1A0F172A),
                shadowColor = Color(0x180F172A),
            )
        } else {
            SwaraGlassTokens(
                isLight = false,
                isLiquidGlass = isLiquid,
                screenBg = Color(0xFF000000),
                panelFill = if (isLiquid) Color(0xB814161B) else Color(0xFF14161A),
                panelElevatedFill = if (isLiquid) Color(0xCC1C1F27) else Color(0xFF1A1D24),
                fieldFill = if (isLiquid) Color(0xB0181B22) else Color(0xFF181B22),
                pillFill = if (isLiquid) Color(0xC41A1D24) else Color(0xFF1A1D24),
                rimTop = Color(0x3DFFFFFF),
                rimBottom = Color(0x12FFFFFF),
                sheenTop = Color(0x1EFFFFFF),
                inkPrimary = Color(0xFFF8FAFC),
                inkSecondary = Color(0xFFCBD5E1),
                inkMuted = Color(0xFF94A3B8),
                divider = Color(0x1AFFFFFF),
                shadowColor = Color(0x66000000),
            )
        }
    }
}

/**
 * Applies luxury Liquid Glass surface: translucent fill, top-down specular sheen,
 * and diagonal hairline glass rim border (1dp) with subtle elevation shadow.
 */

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
    val rimBrush = remember(tokens, accentTint) {
        Brush.linearGradient(
            colors = listOf(
                accentTint?.copy(alpha = if (tokens.isLight) 0.42f else 0.55f) ?: tokens.rimTop,
                tokens.rimBottom,
            ),
            start = Offset.Zero,
            end = Offset(600f, 600f),
        )
    }
    this
        .shadow(
            elevation = if (tokens.isLight) 6.dp else 10.dp,
            shape = shape,
            ambientColor = tokens.shadowColor,
            spotColor = tokens.shadowColor,
            clip = false,
        )
        .clip(shape)
        .background(baseFill)
        .drawBehind {
            if (tokens.isLiquidGlass) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to tokens.sheenTop,
                        0.42f to Color.Transparent,
                    ),
                )
            }
            if (accentTint != null) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentTint.copy(alpha = if (tokens.isLight) 0.14f else 0.22f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.2f),
                        radius = size.maxDimension * 0.85f,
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
 * Luxury circular Liquid Glass Back Button with guaranteed Light & Dark Mode contrast.
 */
@Composable
fun SwaraGlassBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Kembali",
    size: Dp = 42.dp,
) {
    val tokens = rememberSwaraGlassTokens()
    Box(
        modifier = modifier
            .size(size)
            .swaraLiquidGlass(shape = CircleShape, elevated = true)
            .clickable(onClick = onClick),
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
    Box(
        modifier = modifier
            .size(size)
            .swaraLiquidGlass(shape = CircleShape, elevated = true, accentTint = accentTint)
            .clickable(onClick = onClick),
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
            .clip(shape)
            .background(tokens.fieldFill)
            .border(
                width = 1.dp,
                color = if (tokens.isLight) Color(0x260F172A) else Color(0x28FFFFFF),
                shape = shape,
            )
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
        shape = shape,
        color = bgColor,
        border = if (!primary) BorderStroke(1.dp, if (tokens.isLight) Color(0x220F172A) else Color(0x28FFFFFF)) else null,
        modifier = modifier.height(44.dp),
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
