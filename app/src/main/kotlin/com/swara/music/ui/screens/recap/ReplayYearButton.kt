package com.swara.music.ui.screens.recap

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlin.math.sin

/**
 * Tombol pil REPLAY'26 ▶ ala BitChord dengan animasi huruf split-flap bergantian naik/turun.
 */
@Composable
fun ReplayYearButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    yearSuffix: String = (LocalDate.now().year % 100).toString().padStart(2, '0'),
) {
    val label = "REPLAY'$yearSuffix"
    val transition = rememberInfiniteTransition(label = "replaySplitFlap")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "flapPhase",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color(0xFF1F1916), Color(0xFF332318), Color(0xFF1A1614)),
                ),
            )
            .border(
                width = 0.9.dp,
                color = Color(0xFFD98A4E).copy(alpha = 0.55f),
                shape = RoundedCornerShape(999.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        label.forEachIndexed { idx, ch ->
            val wave = sin((phase + idx * 0.45f).toDouble()).toFloat()
            val dir = if (idx % 2 == 0) 1f else -1f
            Text(
                text = ch.toString(),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
                modifier = Modifier
                    .offset(y = (wave * dir * 1.4f).dp)
                    .graphicsLayer {
                        alpha = 0.84f + 0.16f * ((wave + 1f) * 0.5f)
                    },
            )
        }
        Spacer(Modifier.width(7.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xFFD98A4E))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                text = "▶",
                color = Color(0xFF14110F),
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
            )
        }
    }
}
