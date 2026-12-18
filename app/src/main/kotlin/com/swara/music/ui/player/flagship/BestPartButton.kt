package com.swara.music.ui.player.flagship

import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swara.music.LocalPlayerConnection
import com.swara.music.R
import com.swara.music.constants.BestPartEnabledKey
import com.swara.music.constants.PlayerHapticsKey
import com.swara.music.utils.rememberPreference

/**
 * Menghitung posisi "Best Part" (reff / bagian paling sering diputar ulang).
 * Lagu >= 2 menit diarahkan ke ~32% durasi (rentang 42s–75s).
 * Lagu lebih pendek diarahkan ke ~25% durasi (rentang 10s–38s).
 */
fun estimateBestPartMs(durationMs: Long): Long {
    if (durationMs <= 15_000L) return 0L
    return if (durationMs >= 120_000L) {
        (durationMs * 0.32).toLong().coerceIn(42_000L, 75_000L)
    } else {
        (durationMs * 0.25).toLong().coerceIn(10_000L, 38_000L)
    }.coerceAtMost((durationMs - 5_000L).coerceAtLeast(0L))
}

/**
 * Tombol pill "Best Part" ala BitChord untuk melompat seketika ke reff lagu.
 */
@Composable
fun BestPartButton(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val enabled by rememberPreference(BestPartEnabledKey, defaultValue = true)
    if (!enabled) return

    val hapticsEnabled by rememberPreference(PlayerHapticsKey, defaultValue = true)
    val playerConnection = LocalPlayerConnection.current ?: return
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "bestPartScale",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
            ) {
                val player = playerConnection.player
                val duration = player.duration.takeIf { it > 0L } ?: 0L
                val target = estimateBestPartMs(duration)
                if (target > 0L) {
                    playerConnection.seekTo(target)
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    val mm = (target / 1000L) / 60L
                    val ss = (target / 1000L) % 60L
                    Toast.makeText(
                        context,
                        String.format("Best Part • %d:%02d", mm, ss),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
            .padding(
                horizontal = if (compact) 10.dp else 12.dp,
                vertical = if (compact) 5.dp else 6.dp,
            ),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_mochy_mark),
            contentDescription = "Best Part",
            tint = Color(0xFFD98A4E),
            modifier = Modifier.size(if (compact) 12.dp else 14.dp),
        )
        Text(
            text = "Best Part",
            color = Color.White.copy(alpha = 0.94f),
            fontSize = if (compact) 11.sp else 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
