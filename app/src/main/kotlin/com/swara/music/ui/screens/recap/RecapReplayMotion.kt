// RecapReplayMotion.kt
//
// Kinetic motion, zero-allocation particle confetti, orbital rings, choreographed haptics,
// counting typography, and tilted scrolling cover filmstrip for Swara Wrap v2.2.1
// (adapted from BitChord ReplayYearMotion).

package com.swara.music.ui.screens.recap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.swara.music.ui.haptics.SwaraHaptic
import com.swara.music.ui.haptics.rememberSwaraHaptics
import com.swara.music.ui.utils.resize
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal fun interface ReplaySlideClock {
    fun ms(): Float
}

/** Frozen clock so offscreen share-card captures render every kinetic element in its settled state. */
internal val ReplayStillClock = ReplaySlideClock { 9_200f }

internal val LocalReplayClock = compositionLocalOf<ReplaySlideClock> { ReplayStillClock }

internal fun replayWindow(ms: Float, startMs: Int, durationMs: Int): Float {
    if (durationMs <= 0) return if (ms >= startMs) 1f else 0f
    return ((ms - startMs.toFloat()) / durationMs.toFloat()).coerceIn(0f, 1f)
}

internal fun replayEaseOutCubic(t: Float): Float {
    val u = 1f - t.coerceIn(0f, 1f)
    return 1f - u * u * u
}

internal fun replayEaseInOutCubic(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).let { it * it * it } / 2f
}

internal fun replayEaseOutBack(t: Float, overshoot: Float = 1.65f): Float {
    val x = t.coerceIn(0f, 1f) - 1f
    return 1f + (overshoot + 1f) * x * x * x + overshoot * x * x
}

internal fun replaySmoothstep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/** Fires choreographed haptic ticks/slams aligned to [LocalReplayClock]. */
@Composable
internal fun ReplayHapticBeats(
    vararg beatsMs: Int,
    accentAtMs: Int = -1,
    paused: () -> Boolean = { false },
) {
    val clock = LocalReplayClock.current
    if (clock === ReplayStillClock) return
    val haptics = rememberSwaraHaptics()
    val sorted = remember(beatsMs.toList()) { beatsMs.sorted().toIntArray() }
    LaunchedEffect(clock, sorted) {
        val fired = BooleanArray(sorted.size)
        var accentFired = accentAtMs < 0
        while (true) {
            withFrameMillis {
                if (!paused()) {
                    val now = clock.ms()
                    for (i in sorted.indices) {
                        if (!fired[i] && now >= sorted[i]) {
                            fired[i] = true
                            haptics.play(SwaraHaptic.Tick)
                        }
                    }
                    if (!accentFired && now >= accentAtMs) {
                        accentFired = true
                        haptics.play(SwaraHaptic.Slam)
                    }
                }
            }
            val allDone = accentFired && fired.all { it }
            if (allDone) break
        }
    }
}

@Composable
internal fun Modifier.replayEnter(
    delayMs: Int = 0,
    durationMs: Int = 460,
    slideY: Dp = 26.dp,
    scaleFrom: Float = 0.94f,
): Modifier {
    val clock = LocalReplayClock.current
    return this.graphicsLayer {
        val t = replayEaseOutCubic(replayWindow(clock.ms(), delayMs, durationMs))
        alpha = t
        translationY = (1f - t) * slideY.toPx()
        val s = scaleFrom + (1f - scaleFrom) * t
        scaleX = s
        scaleY = s
    }
}

@Composable
internal fun Modifier.replaySlam(
    atMs: Int = 180,
    durationMs: Int = 520,
    fromScale: Float = 1.45f,
    overshoot: Float = 1.55f,
): Modifier {
    val clock = LocalReplayClock.current
    return this.graphicsLayer {
        val raw = replayWindow(clock.ms(), atMs, durationMs)
        val a = replayEaseOutCubic((raw * 2.2f).coerceIn(0f, 1f))
        val e = replayEaseOutBack(raw, overshoot)
        alpha = a
        val s = fromScale + (1f - fromScale) * e
        scaleX = s
        scaleY = s
    }
}

@Composable
internal fun Modifier.replayBreathe(
    periodMs: Float = 3_400f,
    scaleAmp: Float = 0.025f,
    startAfterMs: Int = 600,
): Modifier {
    val clock = LocalReplayClock.current
    return this.graphicsLayer {
        if (clock === ReplayStillClock) return@graphicsLayer
        val now = clock.ms()
        if (now > startAfterMs) {
            val phase = ((now - startAfterMs) / periodMs) * (2f * PI.toFloat())
            val s = 1f + sin(phase) * scaleAmp
            scaleX *= s
            scaleY *= s
        }
    }
}

/** Staggered word-by-word kinetic text reveal driven directly by [LocalReplayClock]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReplayKineticText(
    text: String,
    style: TextStyle,
    color: Color = Color.White,
    startMs: Int = 120,
    staggerMs: Int = 65,
    wordDurationMs: Int = 380,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    modifier: Modifier = Modifier,
) {
    val words = remember(text) { text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() } }
    val justify = when (horizontalAlignment) {
        Alignment.Start -> Arrangement.Start
        Alignment.End -> Arrangement.End
        else -> Arrangement.Center
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp, horizontalAlignment),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier,
    ) {
        words.forEachIndexed { idx, word ->
            Text(
                text = word,
                style = style,
                color = color,
                textAlign = when (justify) {
                    Arrangement.Start -> TextAlign.Start
                    Arrangement.End -> TextAlign.End
                    else -> TextAlign.Center
                },
                modifier = Modifier.replayEnter(
                    delayMs = startMs + idx * staggerMs,
                    durationMs = wordDurationMs,
                    slideY = 18.dp,
                    scaleFrom = 0.92f,
                ),
            )
        }
    }
}

/** Tabular counting number synchronized to [LocalReplayClock]. */
@Composable
internal fun ReplayCountUp(
    target: Long,
    startMs: Int = 220,
    durationMs: Int = 1_350,
    style: TextStyle,
    color: Color = Color.White,
    locale: Locale = Locale.getDefault(),
    suffix: String = "",
    modifier: Modifier = Modifier,
) {
    val clock = LocalReplayClock.current
    val formatter = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val shownValue by remember(clock, target, startMs, durationMs) {
        derivedStateOf {
            if (clock === ReplayStillClock) {
                target
            } else {
                val t = replayEaseOutCubic(replayWindow(clock.ms(), startMs, durationMs))
                (target.toDouble() * t.toDouble()).toLong().coerceIn(0L, target)
            }
        }
    }
    Text(
        text = formatter.format(shownValue) + suffix,
        style = style.copy(fontFeatureSettings = "tnum"),
        color = color,
        maxLines = 1,
        modifier = modifier,
    )
}

/** Zero-allocation Canvas particle confetti burst triggered at [atMs]. */
@Composable
internal fun ReplayBurst(
    accent: Color,
    atMs: Int = 360,
    durationMs: Int = 1_850,
    particleCount: Int = 36,
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    val clock = LocalReplayClock.current
    // Precomputed deterministic particle angles, speeds, sizes, and spin
    val seeds = remember(particleCount) {
        FloatArray(particleCount * 4) { idx ->
            val p = idx / 4
            when (idx % 4) {
                0 -> (p.toFloat() / particleCount) * (2f * PI.toFloat()) + ((p * 7) % 5) * 0.09f
                1 -> 0.42f + ((p * 13) % 11) / 11f * 0.58f
                2 -> 3.5f + ((p * 17) % 7) * 0.85f
                else -> ((p * 29) % 360).toFloat()
            }
        }
    }
    val palette = remember(accent) {
        arrayOf(
            accent,
            Color.White,
            accent.copy(alpha = 0.85f),
            Color(0xFFFFD580),
        )
    }

    Canvas(modifier = modifier) {
        val raw = if (clock === ReplayStillClock) {
            // Subtle ambient sparkles in still capture so share card looks rich without mid-explosion clutter
            0.72f
        } else {
            replayWindow(clock.ms(), atMs, durationMs)
        }
        if (raw <= 0.001f || raw >= 0.999f) return@Canvas

        val spread = replayEaseOutCubic(raw)
        val fade = (1f - replaySmoothstep((raw - 0.45f) / 0.55f)).coerceIn(0f, 1f) *
            if (clock === ReplayStillClock) 0.45f else 0.92f
        if (fade <= 0.01f) return@Canvas

        val cx = size.width * 0.5f
        val cy = size.height * 0.42f
        val maxRadius = minOf(size.width, size.height) * 0.56f
        val gravity = raw * raw * 46.dp.toPx()

        for (i in 0 until particleCount) {
            val base = i * 4
            val angle = seeds[base]
            val speed = seeds[base + 1]
            val rDp = seeds[base + 2]
            val spinBase = seeds[base + 3]

            val dist = maxRadius * speed * spread
            val px = cx + cos(angle) * dist
            val py = cy + sin(angle) * dist + gravity
            val c = palette[i % palette.size].copy(alpha = fade)
            val sz = rDp.dp.toPx()

            if (i % 2 == 0) {
                drawCircle(color = c, radius = sz * 0.55f, center = Offset(px, py))
            } else {
                rotate(degrees = spinBase + raw * 220f, pivot = Offset(px, py)) {
                    drawRoundRect(
                        color = c,
                        topLeft = Offset(px - sz * 0.7f, py - sz * 0.35f),
                        size = Size(sz * 1.4f, sz * 0.7f),
                        cornerRadius = CornerRadius(sz * 0.2f, sz * 0.2f),
                    )
                }
            }
        }
    }
}

/** Animated concentric orbital arc & tick rings around hero artwork or radial stats. */
@Composable
internal fun ReplayOrbitRings(
    accent: Color,
    progressFraction: Float = 0.82f,
    startMs: Int = 140,
    modifier: Modifier = Modifier,
) {
    val clock = LocalReplayClock.current
    Canvas(modifier = modifier) {
        val now = clock.ms()
        val reveal = replayEaseOutCubic(replayWindow(now, startMs, 950))
        if (reveal <= 0.01f) return@Canvas

        val spin = if (clock === ReplayStillClock) 24f else (now * 0.018f) % 360f
        val minSide = minOf(size.width, size.height)
        val center = Offset(size.width / 2f, size.height / 2f)

        val rOuter = minSide * 0.46f
        val rMid = minSide * 0.38f
        val rInner = minSide * 0.30f

        // Subtle outer track + sweeping accent arc
        drawCircle(
            color = Color.White.copy(alpha = 0.09f * reveal),
            radius = rOuter,
            center = center,
            style = Stroke(width = 2.dp.toPx()),
        )
        drawArc(
            brush = Brush.sweepGradient(
                listOf(
                    accent.copy(alpha = 0.15f * reveal),
                    accent.copy(alpha = 0.90f * reveal),
                    Color.White.copy(alpha = 0.85f * reveal),
                    accent.copy(alpha = 0.15f * reveal),
                ),
                center = center,
            ),
            startAngle = -90f + spin * 0.35f,
            sweepAngle = 360f * progressFraction.coerceIn(0.15f, 1f) * reveal,
            useCenter = false,
            topLeft = Offset(center.x - rMid, center.y - rMid),
            size = Size(rMid * 2f, rMid * 2f),
            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
        )

        // Fine radial ticks on outer ring
        val tickCount = 36
        for (i in 0 until tickCount) {
            val deg = i * (360f / tickCount) - spin * 0.25f
            val rad = Math.toRadians(deg.toDouble())
            val major = i % 3 == 0
            val len = (if (major) 7.dp else 4.dp).toPx()
            val p1 = Offset(
                center.x + cos(rad).toFloat() * (rOuter - len),
                center.y + sin(rad).toFloat() * (rOuter - len),
            )
            val p2 = Offset(
                center.x + cos(rad).toFloat() * (rOuter + 2.dp.toPx()),
                center.y + sin(rad).toFloat() * (rOuter + 2.dp.toPx()),
            )
            drawLine(
                color = Color.White.copy(alpha = (if (major) 0.26f else 0.12f) * reveal),
                start = p1,
                end = p2,
                strokeWidth = (if (major) 1.6.dp else 1.dp).toPx(),
                cap = StrokeCap.Round,
            )
        }

        drawCircle(
            color = accent.copy(alpha = 0.18f * reveal),
            radius = rInner,
            center = center,
            style = Stroke(width = 1.2.dp.toPx()),
        )
    }
}

/**
 * Tilted 3-row continuous scrolling album-art filmstrip background for Slide 1 (Intro),
 * populated exclusively from the user's real top songs & artists.
 */
@Composable
internal fun ReplayCoverWall(
    urls: List<String>,
    modifier: Modifier = Modifier,
) {
    if (urls.isEmpty()) return
    val clock = LocalReplayClock.current
    val context = LocalContext.current
    val tileSize = 112.dp
    val gap = 12.dp
    val cols = 6

    val rows = remember(urls) {
        List(3) { rowIdx ->
            List(cols) { colIdx ->
                urls[(rowIdx * 3 + colIdx) % urls.size]
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                rotationZ = -11f
                scaleX = 1.32f
                scaleY = 1.32f
                alpha = 0.44f
            },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(gap),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.wrapContentSize(unbounded = true),
        ) {
            rows.forEachIndexed { rowIdx, rowUrls ->
                val dir = if (rowIdx % 2 == 0) -1f else 1f
                Row(
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    modifier = Modifier
                        .wrapContentSize(unbounded = true)
                        .offset {
                            val tSec = if (clock === ReplayStillClock) 2.2f else clock.ms() / 1_000f
                            val spanPx = ((tileSize + gap).toPx() * 2f).coerceAtLeast(1f)
                            val dx = ((tSec * 22.dp.toPx() * dir) % spanPx).roundToInt()
                            IntOffset(dx, 0)
                        },
                ) {
                    rowUrls.forEach { rawUrl ->
                        val resized = remember(rawUrl) { rawUrl.resize(320, 320) }
                        Box(
                            modifier = Modifier
                                .size(tileSize)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                        ) {
                            AsyncImage(
                                model = remember(context, resized) {
                                    ImageRequest.Builder(context)
                                        .data(resized)
                                        .crossfade(false)
                                        .build()
                                },
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }

        // Deep vignette over the tilted cover wall so foreground kinetic typography pops crisply
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xDD07070A),
                        0.42f to Color(0x8807070A),
                        0.82f to Color(0xDD07070A),
                        1f to Color(0xF507070A),
                    ),
                ),
        )
    }
}
