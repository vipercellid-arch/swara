// AppSwitch.kt

package com.swara.music.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.remember
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.swara.music.ui.theme.SwaraThemeState

private val TrackWidth = 54.dp
private val TrackHeight = 32.dp
private val ThumbSize = 24.dp
private val ThumbInset = (TrackHeight - ThumbSize) / 2

@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    thumbContent: (@Composable () -> Unit)? = null,
) {
    val alpha = if (enabled) 1f else 0.38f
    val isLight = SwaraThemeState.isLight
    val animSpec = tween<Color>(180)
    val accent = MaterialTheme.colorScheme.primary

    val trackStart by animateColorAsState(
        targetValue = when {
            checked -> accent.copy(alpha = (if (isLight) 0.88f else 0.92f) * alpha)
            isLight -> Color(0xFF141824).copy(alpha = 0.14f * alpha)
            else -> Color.White.copy(alpha = 0.16f * alpha)
        },
        animationSpec = animSpec,
        label = "glassSwitchTrackStart",
    )
    val trackEnd by animateColorAsState(
        targetValue = when {
            checked -> accent.copy(alpha = (if (isLight) 0.70f else 0.72f) * alpha)
            isLight -> Color(0xFF141824).copy(alpha = 0.08f * alpha)
            else -> Color.White.copy(alpha = 0.08f * alpha)
        },
        animationSpec = animSpec,
        label = "glassSwitchTrackEnd",
    )
    val trackBorder by animateColorAsState(
        targetValue = when {
            checked -> Color.White.copy(alpha = (if (isLight) 0.55f else 0.34f) * alpha)
            isLight -> Color(0xFF141824).copy(alpha = 0.20f * alpha)
            else -> Color.White.copy(alpha = 0.24f * alpha)
        },
        animationSpec = animSpec,
        label = "glassSwitchBorder",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) TrackWidth - ThumbSize - ThumbInset else ThumbInset,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "glassSwitchOffset",
    )

    val pillShape = RoundedCornerShape(50)

    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(TrackWidth, TrackHeight)
            .clip(pillShape)
            .toggleable(
                value = checked,
                enabled = enabled && onCheckedChange != null,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = { onCheckedChange?.invoke(it) },
            )
            .background(
                Brush.verticalGradient(
                    0f to trackStart,
                    1f to trackEnd,
                )
            )
            .border(1.dp, trackBorder, pillShape),
    ) {
        // Subtle glossy top sheen inside the glass track
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = if (checked) 0.26f * alpha else if (isLight) 0.36f * alpha else 0.14f * alpha),
                        0.45f to Color.Transparent,
                        1f to Color.Transparent,
                    )
                )
        )

        // Tactile Liquid Glass bubble thumb
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = thumbOffset)
                .size(ThumbSize)
                .shadow(
                    elevation = if (enabled) (if (isLight) 2.dp else 4.dp) else 0.dp,
                    shape = CircleShape,
                    clip = true,
                    ambientColor = Color.Black.copy(alpha = if (isLight) 0.16f else 0.28f),
                    spotColor = Color.Black.copy(alpha = if (isLight) 0.16f else 0.28f),
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.98f * alpha),
                        0.6f to if (isLight) Color(0xFFF3F6FC).copy(alpha = 0.96f * alpha) else Color(0xFFE7ECF8).copy(alpha = 0.94f * alpha),
                        1f to if (isLight) Color(0xFFE2E8F4).copy(alpha = 0.95f * alpha) else Color(0xFFD5DDF0).copy(alpha = 0.92f * alpha),
                    )
                )
                .border(
                    width = 0.8.dp,
                    color = Color.White.copy(alpha = 0.85f * alpha),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            // Specular bubble highlight dot
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 2.dp)
                    .size(width = 11.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.72f * alpha))
            )
            thumbContent?.invoke()
        }
    }
}
