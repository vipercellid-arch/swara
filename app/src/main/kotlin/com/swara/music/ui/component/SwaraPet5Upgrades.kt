package com.swara.music.ui.component

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure accessory-only icon (no repeated Pet face) for Swara Pet 5.5 Sanctuary outfit picker.
 */
@Composable
fun SwaraPetAccessoryOnlyIcon(
    outfit: SwaraPetOutfit,
    accent: Color,
    tint: Color,
    size: Dp = 36.dp,
) {
    val name = outfit.name.uppercase()
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        when {
            name.contains("HEADPHONE") -> {
                drawArc(
                    color = accent,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.16f, h * 0.16f),
                    size = Size(w * 0.68f, h * 0.68f),
                    style = Stroke(width = w * 0.10f, cap = StrokeCap.Round),
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.12f, h * 0.46f),
                    size = Size(w * 0.20f, h * 0.34f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.68f, h * 0.46f),
                    size = Size(w * 0.20f, h * 0.34f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                )
            }
            name.contains("CROWN") || name.contains("MAHKOTA") -> {
                val path = Path().apply {
                    moveTo(w * 0.14f, h * 0.72f)
                    lineTo(w * 0.20f, h * 0.30f)
                    lineTo(w * 0.38f, h * 0.50f)
                    lineTo(cx, h * 0.22f)
                    lineTo(w * 0.62f, h * 0.50f)
                    lineTo(w * 0.80f, h * 0.30f)
                    lineTo(w * 0.86f, h * 0.72f)
                    close()
                }
                drawPath(path, Color(0xFFFFD166))
                drawRoundRect(
                    color = Color(0xFFF59E0B),
                    topLeft = Offset(w * 0.14f, h * 0.70f),
                    size = Size(w * 0.72f, h * 0.12f),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                )
            }
            name.contains("GLASS") || name.contains("SHADE") || name.contains("KACA") -> {
                drawRoundRect(
                    color = Color(0xFF1F2937),
                    topLeft = Offset(w * 0.10f, h * 0.36f),
                    size = Size(w * 0.34f, h * 0.28f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                )
                drawRoundRect(
                    color = Color(0xFF1F2937),
                    topLeft = Offset(w * 0.56f, h * 0.36f),
                    size = Size(w * 0.34f, h * 0.28f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(w * 0.10f, h * 0.36f),
                    size = Size(w * 0.34f, h * 0.28f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = Stroke(width = w * 0.06f),
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(w * 0.56f, h * 0.36f),
                    size = Size(w * 0.34f, h * 0.28f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = Stroke(width = w * 0.06f),
                )
                drawLine(accent, Offset(w * 0.44f, h * 0.48f), Offset(w * 0.56f, h * 0.48f), strokeWidth = w * 0.06f)
            }
            name.contains("SCARF") || name.contains("SYAL") -> {
                drawRoundRect(
                    color = Color(0xFFEF4444),
                    topLeft = Offset(w * 0.14f, h * 0.26f),
                    size = Size(w * 0.72f, h * 0.22f),
                    cornerRadius = CornerRadius(w * 0.11f, w * 0.11f),
                )
                drawRoundRect(
                    color = Color(0xFFDC2626),
                    topLeft = Offset(w * 0.52f, h * 0.40f),
                    size = Size(w * 0.22f, h * 0.42f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                )
                drawLine(Color(0xFFFCA5A5), Offset(w * 0.24f, h * 0.37f), Offset(w * 0.76f, h * 0.37f), strokeWidth = w * 0.05f, cap = StrokeCap.Round)
            }
            name.contains("BEANIE") || name.contains("HAT") || name.contains("TOPI") -> {
                drawCircle(color = accent, radius = w * 0.09f, center = Offset(cx, h * 0.20f))
                drawArc(
                    color = accent,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(w * 0.16f, h * 0.24f),
                    size = Size(w * 0.68f, h * 0.72f),
                )
                drawRoundRect(
                    color = tint.copy(alpha = 0.85f),
                    topLeft = Offset(w * 0.12f, h * 0.56f),
                    size = Size(w * 0.76f, h * 0.20f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                )
            }
            else -> {
                drawCircle(
                    color = accent.copy(alpha = 0.28f),
                    radius = w * 0.34f,
                    center = Offset(cx, cy),
                    style = Stroke(width = w * 0.08f),
                )
                drawCircle(
                    color = accent,
                    radius = w * 0.10f,
                    center = Offset(cx, cy),
                )
            }
        }
    }
}

/**
 * Animated moving 3D stage spotlights for the Sanctuary "Panggung" room.
 */
@Composable
fun SwaraPetStageSpotlights(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "stageSpotlights")
    val sweep by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "spotlightSweep",
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val leftBeam = Path().apply {
            moveTo(w * 0.18f, 0f)
            lineTo(w * (0.28f + sweep * 0.16f), h)
            lineTo(w * (0.58f + sweep * 0.16f), h)
            close()
        }
        val rightBeam = Path().apply {
            moveTo(w * 0.82f, 0f)
            lineTo(w * (0.42f - sweep * 0.16f), h)
            lineTo(w * (0.72f - sweep * 0.16f), h)
            close()
        }
        drawPath(leftBeam, Brush.verticalGradient(listOf(Color(0x558B5CF6), Color(0x008B5CF6))))
        drawPath(rightBeam, Brush.verticalGradient(listOf(Color(0x55EC4899), Color(0x00EC4899))))
    }
}

/**
 * Real animated falling teardrops directly on the Pet's cheeks.
 */
@Composable
fun SwaraPetAnimatedTearsOverlay(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "petTears")
    val drop by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(950, easing = LinearEasing), RepeatMode.Restart),
        label = "tearFall",
    )
    Canvas(modifier = modifier.size(136.dp)) {
        val w = size.width
        val h = size.height
        val leftX = w * 0.36f
        val rightX = w * 0.64f
        val startY = h * 0.48f
        val fallDist = h * 0.28f
        val alpha = (1f - drop * 0.75f).coerceIn(0.15f, 0.95f)
        val tearColor = Color(0xFF60A5FA).copy(alpha = alpha)
        val dropY1 = startY + drop * fallDist
        val dropY2 = startY + ((drop + 0.5f) % 1f) * fallDist
        drawCircle(tearColor, radius = 4.2.dp.toPx(), center = Offset(leftX, dropY1))
        drawCircle(tearColor, radius = 3.2.dp.toPx(), center = Offset(leftX - 3.dp.toPx(), dropY2))
        drawCircle(tearColor, radius = 4.2.dp.toPx(), center = Offset(rightX, dropY2))
        drawCircle(tearColor, radius = 3.2.dp.toPx(), center = Offset(rightX + 3.dp.toPx(), dropY1))
    }
}

// ============================================================================
// SWARA PET 5.5 — REALISTIC 2.5D SANCTUARY GAME ENGINE
// Soft-body squash & stretch, drag & bounce physics, 2.5D z-sorted foreground
// occlusion (sofa/bed/speaker/plant), eye-tracking, and physics particle system.
// ============================================================================

private enum class PetParticleKind { SPARKLE, HEART, NOTE, EMBER, CRUMB }

private data class PetGameParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val size: Float,
    val color: Color,
    val kind: PetParticleKind,
)

@Composable
fun SwaraPetSanctuary25DGame(
    profile: SwaraPetProfile,
    activeRoom: Int,
    isPlaying: Boolean,
    mood: SwaraPetMood,
    onActionPlay: () -> Unit,
    onActionFeed: () -> Unit,
    onOpenAccessories: () -> Unit,
    onOpenShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isId = isSwaraIndonesian()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var stageSize by remember { mutableStateOf(IntSize(1, 1)) }
    // Normalized room coordinates (0..1)
    var petX by remember { mutableFloatStateOf(0.50f) }
    var petY by remember { mutableFloatStateOf(0.64f) }
    var velX by remember { mutableFloatStateOf(0f) }
    var velY by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var isHidingBehindSofa by remember { mutableStateOf(false) }
    var rapidTapCount by remember { mutableIntStateOf(0) }
    var lastTapTimeMs by remember { mutableStateOf(0L) }
    var touchLookTarget by remember { mutableStateOf<Offset?>(null) }
    var statusBubble by remember { mutableStateOf<String?>(null) }

    // Soft-body squash & stretch animatables
    val squashX = remember { Animatable(1f) }
    val squashY = remember { Animatable(1f) }

    // Physics particles
    val particles = remember { mutableStateListOf<PetGameParticle>() }
    var simTime by remember { mutableFloatStateOf(0f) }

    fun spawnBurst(nx: Float, ny: Float, kind: PetParticleKind, count: Int, baseColor: Color) {
        val w = stageSize.width.coerceAtLeast(1).toFloat()
        val h = stageSize.height.coerceAtLeast(1).toFloat()
        repeat(count) {
            val angle = Random.nextFloat() * (2f * PI.toFloat())
            val speed = 60f + Random.nextFloat() * 140f
            particles.add(
                PetGameParticle(
                    x = nx * w + (Random.nextFloat() - 0.5f) * 28f,
                    y = ny * h + (Random.nextFloat() - 0.5f) * 28f,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed - 90f,
                    life = 0f,
                    maxLife = 0.7f + Random.nextFloat() * 0.6f,
                    size = 4f + Random.nextFloat() * 5f,
                    color = baseColor,
                    kind = kind,
                ),
            )
        }
    }

    fun triggerSquash(sx: Float = 1.24f, sy: Float = 0.78f) {
        scope.launch {
            squashX.snapTo(sx)
            squashY.snapTo(sy)
            launch { squashX.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) }
            launch { squashY.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) }
        }
    }

    // 60fps physics & autonomous wander/peek game loop
    LaunchedEffect(isPlaying, activeRoom) {
        var lastNanos = 0L
        var noteEmitAccum = 0f
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = frameNanos
                simTime += dt

                // Physics velocity & wall bounce when tossed
                if (!isDragging) {
                    if (abs(velX) > 0.002f || abs(velY) > 0.002f) {
                        petX += velX * dt
                        petY += velY * dt
                        // Friction / damping
                        velX *= (1f - 3.2f * dt).coerceIn(0f, 1f)
                        velY *= (1f - 3.2f * dt).coerceIn(0f, 1f)

                        // Wall collisions with restitution
                        if (petX < 0.16f) {
                            petX = 0.16f
                            velX = -velX * 0.68f
                            triggerSquash(0.76f, 1.24f)
                        } else if (petX > 0.84f) {
                            petX = 0.84f
                            velX = -velX * 0.68f
                            triggerSquash(0.76f, 1.24f)
                        }
                        if (petY < 0.36f) {
                            petY = 0.36f
                            velY = -velY * 0.62f
                            triggerSquash(1.22f, 0.80f)
                        } else if (petY > 0.78f) {
                            petY = 0.78f
                            velY = -velY * 0.62f
                            triggerSquash(1.24f, 0.78f)
                        }
                    } else if (isHidingBehindSofa) {
                        // Glide smoothly behind sofa/bed occlusion zone
                        petX += (0.56f - petX) * (4.5f * dt).coerceAtMost(1f)
                        petY += (0.56f - petY) * (4.5f * dt).coerceAtMost(1f)
                    } else {
                        // Gentle living idle wander on floor
                        val targetX = 0.50f + sin(simTime * 0.45f) * 0.12f
                        val targetY = 0.64f + cos(simTime * 0.65f) * 0.03f
                        petX += (targetX - petX) * (1.2f * dt).coerceAtMost(1f)
                        petY += (targetY - petY) * (1.2f * dt).coerceAtMost(1f)
                    }
                }

                // Emit subtle music notes from speaker when playing
                if (isPlaying) {
                    noteEmitAccum += dt
                    if (noteEmitAccum >= 0.85f) {
                        noteEmitAccum = 0f
                        spawnBurst(0.20f, 0.46f, PetParticleKind.NOTE, 1, profile.species.primaryColor)
                    }
                }

                // Advance particles with gravity
                val iter = particles.listIterator()
                while (iter.hasNext()) {
                    val p = iter.next()
                    p.life += dt
                    if (p.life >= p.maxLife) {
                        iter.remove()
                    } else {
                        p.x += p.vx * dt
                        p.y += p.vy * dt
                        p.vy += when (p.kind) {
                            PetParticleKind.CRUMB -> 280f * dt
                            PetParticleKind.EMBER, PetParticleKind.NOTE, PetParticleKind.HEART -> -45f * dt
                            PetParticleKind.SPARKLE -> 30f * dt
                        }
                    }
                }
            }
        }
    }

    val roomPalettes = remember {
        listOf(
            Triple(Color(0xFF1F1B2E), Color(0xFF2D243F), Color(0xFF5A3F2B)), // Kamar Hangat
            Triple(Color(0xFF111827), Color(0xFF1E293B), Color(0xFF2A3244)), // Studio Musik
            Triple(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF1F3B36)), // Taman Bintang
            Triple(Color(0xFF1A0E2E), Color(0xFF3B1254), Color(0xFF2A1838)), // Panggung Konser
        )
    }
    val (wallTop, wallBottom, floorColor) = roomPalettes[activeRoom.coerceIn(0, 3)]

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 2.5D Interactive Isometric Sanctuary Viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(278.dp)
                .clip(RoundedCornerShape(26.dp))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(26.dp))
                .onSizeChanged { stageSize = it }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        touchLookTarget = offset
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val now = System.currentTimeMillis()
                        if (now - lastTapTimeMs < 900L) {
                            rapidTapCount += 1
                        } else {
                            rapidTapCount = 1
                        }
                        lastTapTimeMs = now

                        if (isHidingBehindSofa) {
                            isHidingBehindSofa = false
                            statusBubble = if (isId) "Cilukba! ✨" else "Peek-a-boo! ✨"
                            triggerSquash(0.82f, 1.24f)
                            spawnBurst(petX, petY, PetParticleKind.SPARKLE, 10, Color(0xFFFFD166))
                        } else if (rapidTapCount >= 3) {
                            isHidingBehindSofa = true
                            rapidTapCount = 0
                            statusBubble = if (isId) "Malu ah... ngintip!" else "Shy... peeking!"
                            triggerSquash(1.20f, 0.82f)
                            spawnBurst(petX, petY, PetParticleKind.HEART, 6, Color(0xFFF472B6))
                        } else {
                            statusBubble = if (isId) "Hehe geli! ♥" else "Hehe tickles! ♥"
                            triggerSquash(1.26f, 0.76f)
                            spawnBurst(petX, petY, PetParticleKind.HEART, 6, profile.species.primaryColor)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { pos ->
                            isDragging = true
                            isHidingBehindSofa = false
                            touchLookTarget = pos
                            triggerSquash(0.88f, 1.15f)
                        },
                        onDragEnd = {
                            isDragging = false
                            // If dropped near sofa zone, tuck behind sofa to peek!
                            if (petX in 0.34f..0.68f && petY in 0.44f..0.60f) {
                                isHidingBehindSofa = true
                                statusBubble = if (isId) "Ngumpet di balik sofa!" else "Hiding behind the sofa!"
                            }
                            triggerSquash(1.22f, 0.80f)
                        },
                        onDragCancel = { isDragging = false },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val w = stageSize.width.coerceAtLeast(1).toFloat()
                            val h = stageSize.height.coerceAtLeast(1).toFloat()
                            petX = (petX + dragAmount.x / w).coerceIn(0.14f, 0.86f)
                            petY = (petY + dragAmount.y / h).coerceIn(0.32f, 0.80f)
                            velX = (dragAmount.x / w) * 14f
                            velY = (dragAmount.y / h) * 14f
                            touchLookTarget = change.position
                        },
                    )
                },
        ) {
            // Layer 1: 2.5D Room Background, Floor Lamp, Wooden Speaker, Cozy Bed, Plant, Pet, and Z-Sorted Sofa
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Back walls gradient
                drawRect(
                    brush = Brush.verticalGradient(listOf(wallTop, wallBottom)),
                    size = Size(w, h * 0.62f),
                )
                // Warm wooden isometric floor with perspective gradient
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(floorColor.copy(alpha = 0.92f), floorColor.copy(alpha = 0.65f), Color(0xFF141118)),
                    ),
                    topLeft = Offset(0f, h * 0.56f),
                    size = Size(w, h * 0.44f),
                )
                // Subtle floor planks
                for (i in 1..4) {
                    val ly = h * (0.58f + i * 0.09f)
                    drawLine(
                        color = Color.Black.copy(alpha = 0.16f),
                        start = Offset(0f, ly),
                        end = Offset(w, ly),
                        strokeWidth = 1.5f,
                    )
                }

                // Warm floor lamp glow (back center-left)
                val lampX = w * 0.48f
                val lampY = h * 0.25f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x66FDE68A), Color(0x22F59E0B), Color.Transparent),
                        center = Offset(lampX, lampY),
                        radius = w * 0.36f,
                    ),
                    radius = w * 0.36f,
                    center = Offset(lampX, lampY),
                )
                drawLine(Color(0xFF92400E), Offset(lampX, lampY + 12f), Offset(lampX, h * 0.56f), strokeWidth = 5f, cap = StrokeCap.Round)
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFFFEF3C7), Color(0xFFF59E0B))),
                    topLeft = Offset(lampX - 18f, lampY - 12f),
                    size = Size(36f, 26f),
                    cornerRadius = CornerRadius(10f, 10f),
                )

                // Potted plant (left back)
                drawRoundRect(
                    color = Color(0xFF9A5B36),
                    topLeft = Offset(w * 0.27f, h * 0.47f),
                    size = Size(24f, 24f),
                    cornerRadius = CornerRadius(6f, 6f),
                )
                drawCircle(Color(0xFF15803D), radius = 14f, center = Offset(w * 0.27f + 6f, h * 0.43f))
                drawCircle(Color(0xFF22C55E), radius = 13f, center = Offset(w * 0.27f + 18f, h * 0.41f))

                // Wooden Speaker (left side) with beat-reactive soundwave rings
                val spX = w * 0.10f
                val spY = h * 0.43f
                val beatPulse = if (isPlaying) 1f + sin(simTime * 9f) * 0.06f else 1f
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF8B5A2B), Color(0xFF5C3A21))),
                    topLeft = Offset(spX, spY),
                    size = Size(w * 0.13f, h * 0.25f),
                    cornerRadius = CornerRadius(12f, 12f),
                )
                drawCircle(
                    color = Color(0xFF1E1B18),
                    radius = (w * 0.042f) * beatPulse,
                    center = Offset(spX + w * 0.065f, spY + h * 0.15f),
                )
                drawCircle(
                    color = Color(0xFFD97706),
                    radius = (w * 0.018f) * beatPulse,
                    center = Offset(spX + w * 0.065f, spY + h * 0.15f),
                )
                if (isPlaying) {
                    val ringProgress = (simTime * 1.4f) % 1f
                    drawCircle(
                        color = profile.species.primaryColor.copy(alpha = (1f - ringProgress) * 0.55f),
                        radius = w * 0.05f + ringProgress * w * 0.11f,
                        center = Offset(spX + w * 0.065f, spY + h * 0.15f),
                        style = Stroke(width = 3f),
                    )
                }

                // Cozy Bed (right back)
                drawRoundRect(
                    color = Color(0xFF5B3A29),
                    topLeft = Offset(w * 0.72f, h * 0.44f),
                    size = Size(w * 0.24f, h * 0.20f),
                    cornerRadius = CornerRadius(14f, 14f),
                )
                drawRoundRect(
                    color = Color(0xFFE2E8F0),
                    topLeft = Offset(w * 0.74f, h * 0.47f),
                    size = Size(w * 0.20f, h * 0.08f),
                    cornerRadius = CornerRadius(8f, 8f),
                )
                drawRoundRect(
                    color = Color(0xFF6366F1).copy(alpha = 0.78f),
                    topLeft = Offset(w * 0.73f, h * 0.53f),
                    size = Size(w * 0.22f, h * 0.11f),
                    cornerRadius = CornerRadius(10f, 10f),
                )

                // Stage spotlights if activeRoom == 3
                if (activeRoom == 3) {
                    val sweep = sin(simTime * 1.6f) * 0.16f
                    val beam = Path().apply {
                        moveTo(w * 0.2f, 0f)
                        lineTo(w * (0.3f + sweep), h)
                        lineTo(w * (0.6f + sweep), h)
                        close()
                    }
                    drawPath(beam, Brush.verticalGradient(listOf(Color(0x44A855F7), Color.Transparent)))
                }

                // Z-SORTING: If Pet is hiding behind sofa, draw Pet BEFORE sofa foreground!
                val drawPetAtCurrentPos: DrawScope.() -> Unit = {
                    val px = petX * w
                    val bounceOffset = if (isPlaying && !isDragging && !isHidingBehindSofa) {
                        -abs(sin(simTime * 5.2f)) * 18f
                    } else {
                        sin(simTime * 2.4f) * 4f
                    }
                    val py = petY * h + bounceOffset
                    val baseR = (w * 0.115f) * profile.growthScale.coerceIn(0.85f, 1.15f)

                    // Ground contact shadow (shrinks when Pet jumps higher)
                    val shadowScale = (1f - abs(bounceOffset) / 90f).coerceIn(0.55f, 1f)
                    drawOval(
                        color = Color.Black.copy(alpha = 0.36f * shadowScale),
                        topLeft = Offset(px - baseR * 0.92f * shadowScale, petY * h + baseR * 0.62f),
                        size = Size(baseR * 1.84f * shadowScale, baseR * 0.42f * shadowScale),
                    )

                    // Soft-body 2.5D shaded Pet
                    drawRealistic25DPet(
                        center = Offset(px, py),
                        radius = baseR,
                        species = profile.species,
                        outfit = profile.outfit,
                        squashX = squashX.value,
                        squashY = squashY.value,
                        simTime = simTime,
                        lookTarget = touchLookTarget,
                        isHappy = isPlaying || statusBubble != null,
                        isPeeking = isHidingBehindSofa,
                    )
                }

                val drawPlushSofaForeground: DrawScope.() -> Unit = {
                    val sx = w * 0.28f
                    val sy = h * 0.57f
                    val sw = w * 0.40f
                    val sh = h * 0.22f
                    // Sofa shadow
                    drawOval(
                        color = Color.Black.copy(alpha = 0.40f),
                        topLeft = Offset(sx - 6f, sy + sh - 8f),
                        size = Size(sw + 12f, 22f),
                    )
                    // Sofa backrest
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF475569), Color(0xFF1E293B))),
                        topLeft = Offset(sx + 8f, sy - 10f),
                        size = Size(sw - 16f, sh * 0.62f),
                        cornerRadius = CornerRadius(18f, 18f),
                    )
                    // Sofa seat cushion
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF0F172A))),
                        topLeft = Offset(sx + 4f, sy + sh * 0.34f),
                        size = Size(sw - 8f, sh * 0.56f),
                        cornerRadius = CornerRadius(14f, 14f),
                    )
                    // Left & Right velvet armrests
                    drawRoundRect(
                        color = Color(0xFF3B475C),
                        topLeft = Offset(sx, sy + 6f),
                        size = Size(18f, sh * 0.78f),
                        cornerRadius = CornerRadius(10f, 10f),
                    )
                    drawRoundRect(
                        color = Color(0xFF3B475C),
                        topLeft = Offset(sx + sw - 18f, sy + 6f),
                        size = Size(18f, sh * 0.78f),
                        cornerRadius = CornerRadius(10f, 10f),
                    )
                    // Specular fabric highlight along sofa top
                    drawLine(
                        color = Color.White.copy(alpha = 0.16f),
                        start = Offset(sx + 20f, sy - 6f),
                        end = Offset(sx + sw - 20f, sy - 6f),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round,
                    )
                }

                if (isHidingBehindSofa) {
                    drawPetAtCurrentPos()
                    drawPlushSofaForeground()
                } else {
                    drawPlushSofaForeground()
                    drawPetAtCurrentPos()
                }

                // Render physics particles on top
                particles.forEach { p ->
                    val alpha = (1f - (p.life / p.maxLife)).coerceIn(0f, 1f)
                    when (p.kind) {
                        PetParticleKind.SPARKLE, PetParticleKind.EMBER -> {
                            drawCircle(
                                color = p.color.copy(alpha = alpha),
                                radius = p.size * (0.6f + 0.4f * alpha),
                                center = Offset(p.x, p.y),
                                blendMode = BlendMode.Plus,
                            )
                        }
                        PetParticleKind.HEART -> {
                            drawCircle(p.color.copy(alpha = alpha), radius = p.size * 0.7f, center = Offset(p.x - p.size * 0.4f, p.y))
                            drawCircle(p.color.copy(alpha = alpha), radius = p.size * 0.7f, center = Offset(p.x + p.size * 0.4f, p.y))
                            drawCircle(p.color.copy(alpha = alpha), radius = p.size * 0.75f, center = Offset(p.x, p.y + p.size * 0.45f))
                        }
                        PetParticleKind.NOTE -> {
                            drawCircle(p.color.copy(alpha = alpha), radius = p.size * 0.8f, center = Offset(p.x, p.y))
                            drawLine(
                                color = p.color.copy(alpha = alpha),
                                start = Offset(p.x + p.size * 0.6f, p.y),
                                end = Offset(p.x + p.size * 0.6f, p.y - p.size * 2.4f),
                                strokeWidth = 2.5f,
                                cap = StrokeCap.Round,
                            )
                        }
                        PetParticleKind.CRUMB -> {
                            drawCircle(Color(0xFFFBBF24).copy(alpha = alpha), radius = p.size * 0.85f, center = Offset(p.x, p.y))
                        }
                    }
                }
            }

            // Floating speech bubble
            statusBubble?.let { msg ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.56f))
                        .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(msg, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Hint pill at bottom-left
            Text(
                text = if (isId) "Seret keliling • Ketuk 3x untuk ngumpet" else "Drag around • Tap 3x to hide & peek",
                color = Color.White.copy(alpha = 0.68f),
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.36f))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }

        // Liquid Glass Mini-Game Action Pills (Main, Beri Makan, Aksesori, Bagikan)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val actions = listOf(
                Triple(Icons.Rounded.SportsEsports, if (isId) "Main" else "Play") {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    isHidingBehindSofa = false
                    velX = (Random.nextFloat() - 0.5f) * 1.6f
                    velY = -1.2f
                    triggerSquash(0.76f, 1.30f)
                    spawnBurst(petX, petY, PetParticleKind.SPARKLE, 14, Color(0xFF38BDF8))
                    statusBubble = if (isId) "Asyik main! +5 XP" else "Fun playtime! +5 XP"
                    onActionPlay()
                },
                Triple(Icons.Rounded.Cookie, if (isId) "Makan" else "Feed") {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    isHidingBehindSofa = false
                    triggerSquash(1.25f, 0.78f)
                    spawnBurst(petX, petY - 0.08f, PetParticleKind.CRUMB, 12, Color(0xFFFBBF24))
                    spawnBurst(petX, petY, PetParticleKind.HEART, 5, Color(0xFFF472B6))
                    statusBubble = if (isId) "Nyam nyam enak! +5 XP" else "Yummy treat! +5 XP"
                    onActionFeed()
                },
                Triple(Icons.Rounded.Checkroom, if (isId) "Aksesori" else "Outfits", onOpenAccessories),
                Triple(Icons.Rounded.Share, if (isId) "Bagikan" else "Share", onOpenShare),
            )
            actions.forEach { (icon, label, onClick) ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .swaraLiquidGlass(shape = RoundedCornerShape(18.dp), elevated = true)
                        .clickable(onClick = onClick)
                        .padding(vertical = 10.dp),
                ) {
                    Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text(label, color = Color.White.copy(alpha = 0.90f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

/**
 * Procedural 2.5D Shaded Pet renderer with glossy jelly/crystal radial lighting,
 * specular highlight, rim light, natural eye blink, and real-time touch eye-tracking.
 */
private fun DrawScope.drawRealistic25DPet(
    center: Offset,
    radius: Float,
    species: SwaraPetSpecies,
    outfit: SwaraPetOutfit,
    squashX: Float,
    squashY: Float,
    simTime: Float,
    lookTarget: Offset?,
    isHappy: Boolean,
    isPeeking: Boolean,
) {
    withTransform({
        translate(center.x, center.y)
        scale(squashX, squashY, pivot = Offset.Zero)
    }) {
        // Ambient aura glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(species.glowColor.copy(alpha = 0.42f), Color.Transparent),
                center = Offset.Zero,
                radius = radius * 1.55f,
            ),
            radius = radius * 1.55f,
            center = Offset.Zero,
        )

        // 2.5D Spherical shaded body (top-left lit, bottom-right deep)
        val bodyBrush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.92f),
                species.secondaryColor,
                species.primaryColor,
                species.glowColor,
            ),
            center = Offset(-radius * 0.30f, -radius * 0.34f),
            radius = radius * 1.48f,
        )

        when (species) {
            SwaraPetSpecies.LUMI -> {
                // Fluffy cloud silhouette
                drawCircle(bodyBrush, radius = radius * 0.92f, center = Offset(0f, 0f))
                drawCircle(bodyBrush, radius = radius * 0.56f, center = Offset(-radius * 0.55f, radius * 0.14f))
                drawCircle(bodyBrush, radius = radius * 0.56f, center = Offset(radius * 0.55f, radius * 0.14f))
                drawCircle(bodyBrush, radius = radius * 0.48f, center = Offset(0f, -radius * 0.46f))
            }
            SwaraPetSpecies.ECHO -> {
                // Soft rounded star spirit
                val starPath = Path().apply {
                    val points = 5
                    for (i in 0 until points * 2) {
                        val r = if (i % 2 == 0) radius * 1.08f else radius * 0.72f
                        val a = (i * PI / points) - PI / 2.0
                        val x = (cos(a) * r).toFloat()
                        val y = (sin(a) * r).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(starPath, bodyBrush)
            }
            SwaraPetSpecies.MOCHI -> {
                // Plump squishy mochi blob
                drawOval(
                    brush = bodyBrush,
                    topLeft = Offset(-radius * 1.04f, -radius * 0.92f),
                    size = Size(radius * 2.08f, radius * 1.84f),
                )
            }
        }

        // Specular glossy jelly highlight (top-left)
        drawOval(
            color = Color.White.copy(alpha = 0.55f),
            topLeft = Offset(-radius * 0.54f, -radius * 0.64f),
            size = Size(radius * 0.46f, radius * 0.24f),
        )
        // Subtle rim light around bottom edge
        drawArc(
            color = Color.White.copy(alpha = 0.28f),
            startAngle = 25f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(-radius * 0.94f, -radius * 0.84f),
            size = Size(radius * 1.88f, radius * 1.68f),
            style = Stroke(width = 3f, cap = StrokeCap.Round),
        )

        // Eye tracking offset toward user's finger
        val lookOffset = if (lookTarget != null) {
            val dx = lookTarget.x - center.x
            val dy = lookTarget.y - center.y
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            val maxShift = radius * 0.10f
            Offset((dx / dist) * maxShift, (dy / dist) * maxShift)
        } else {
            Offset(sin(simTime * 0.9f) * radius * 0.05f, 0f)
        }

        // Natural blink every ~3.8 seconds
        val blinkPhase = simTime % 3.8f
        val isBlinking = blinkPhase > 3.66f
        val eyeY = if (isPeeking) -radius * 0.18f else -radius * 0.06f
        val eyeSpacing = radius * 0.36f
        val eyeR = radius * 0.145f

        listOf(-eyeSpacing, eyeSpacing).forEach { ex ->
            val ec = Offset(ex + lookOffset.x, eyeY + lookOffset.y)
            if (isBlinking) {
                drawLine(
                    color = Color(0xFF1E1B4B),
                    start = Offset(ec.x - eyeR, ec.y),
                    end = Offset(ec.x + eyeR, ec.y),
                    strokeWidth = 4f,
                    cap = StrokeCap.Round,
                )
            } else {
                drawCircle(Color(0xFF1E1B4B), radius = eyeR, center = ec)
                // Glossy twin catchlights
                drawCircle(Color.White, radius = eyeR * 0.38f, center = Offset(ec.x - eyeR * 0.30f, ec.y - eyeR * 0.32f))
                drawCircle(Color.White.copy(alpha = 0.7f), radius = eyeR * 0.18f, center = Offset(ec.x + eyeR * 0.28f, ec.y + eyeR * 0.28f))
            }
        }

        // Rosy cheeks
        drawOval(
            color = Color(0xFFFB7185).copy(alpha = 0.42f),
            topLeft = Offset(-eyeSpacing - radius * 0.22f, eyeY + radius * 0.14f),
            size = Size(radius * 0.28f, radius * 0.15f),
        )
        drawOval(
            color = Color(0xFFFB7185).copy(alpha = 0.42f),
            topLeft = Offset(eyeSpacing - radius * 0.06f, eyeY + radius * 0.14f),
            size = Size(radius * 0.28f, radius * 0.15f),
        )

        // Happy / cute mouth
        if (!isPeeking) {
            drawArc(
                color = Color(0xFF1E1B4B),
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(-radius * 0.16f, eyeY + radius * 0.14f),
                size = Size(radius * 0.32f, if (isHappy) radius * 0.24f else radius * 0.14f),
                style = Stroke(width = 3.5f, cap = StrokeCap.Round),
            )
        }

        // Equipped accessory
        when (outfit) {
            SwaraPetOutfit.HEADPHONES -> {
                drawArc(
                    color = Color(0xFFF8FAFC),
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(-radius * 1.05f, -radius * 1.05f),
                    size = Size(radius * 2.10f, radius * 1.85f),
                    style = Stroke(width = radius * 0.16f, cap = StrokeCap.Round),
                )
                drawRoundRect(
                    color = species.glowColor,
                    topLeft = Offset(-radius * 1.18f, -radius * 0.28f),
                    size = Size(radius * 0.28f, radius * 0.56f),
                    cornerRadius = CornerRadius(radius * 0.14f, radius * 0.14f),
                )
                drawRoundRect(
                    color = species.glowColor,
                    topLeft = Offset(radius * 0.90f, -radius * 0.28f),
                    size = Size(radius * 0.28f, radius * 0.56f),
                    cornerRadius = CornerRadius(radius * 0.14f, radius * 0.14f),
                )
            }
            SwaraPetOutfit.CROWN -> {
                val crown = Path().apply {
                    moveTo(-radius * 0.42f, -radius * 0.84f)
                    lineTo(-radius * 0.34f, -radius * 1.24f)
                    lineTo(-radius * 0.10f, -radius * 1.00f)
                    lineTo(0f, -radius * 1.32f)
                    lineTo(radius * 0.10f, -radius * 1.00f)
                    lineTo(radius * 0.34f, -radius * 1.24f)
                    lineTo(radius * 0.42f, -radius * 0.84f)
                    close()
                }
                drawPath(crown, Color(0xFFFFD166))
            }
            else -> Unit
        }
    }
}

// ============================================================================
// GPU AGSL RuntimeShader (API 33+) + Canvas Fallback BURNING STREAK PET BADGE
// 3 Tiers: 1–6 Hari (Api Hangat), 7–29 Hari (Api Membara), 30+ Hari (Api Legendaris)
// ============================================================================

private const val AGSL_FLAME_SHADER = """
uniform float2 iResolution;
uniform float iTime;
uniform float iTier;
float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}
float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}
half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(iResolution, float2(1.0, 1.0));
    float2 p = float2((uv.x - 0.5) * 2.15, (0.86 - uv.y) * 1.45);
    float n1 = vnoise(float2(p.x * 3.5, p.y * 3.2 - iTime * 3.8));
    float n2 = vnoise(float2(p.x * 7.2 + 2.1, p.y * 6.4 - iTime * 6.2));
    float turb = (n1 * 0.65 + n2 * 0.35 - 0.5) * (0.28 + max(p.y, 0.0) * 0.42);
    float taper = mix(0.62, 0.04, clamp(p.y, 0.0, 1.0));
    float shape = 1.0 - smoothstep(taper * 0.35, taper, abs(p.x + turb));
    float vert = smoothstep(-0.12, 0.16, p.y) * smoothstep(1.08, 0.12, p.y);
    float outerFlame = clamp(shape * vert, 0.0, 1.0);
    float core = clamp((1.0 - smoothstep(taper * 0.05, taper * 0.52, abs(p.x + turb * 0.45))) * smoothstep(-0.04, 0.14, p.y) * smoothstep(0.68, 0.08, p.y), 0.0, 1.0);
    half3 baseWarm = half3(0.95, 0.24, 0.05);
    half3 midWarm  = half3(1.0, 0.62, 0.08);
    half3 baseHot  = half3(0.88, 0.11, 0.34);
    half3 midHot   = half3(1.0, 0.52, 0.06);
    half3 baseLeg  = half3(0.18, 0.52, 1.0);
    half3 midLeg   = half3(0.22, 0.88, 0.98);
    half3 cBase = iTier > 1.5 ? baseLeg : (iTier > 0.5 ? baseHot : baseWarm);
    half3 cMid  = iTier > 1.5 ? midLeg  : (iTier > 0.5 ? midHot  : midWarm);
    half3 cCore = half3(1.0, 0.97, 0.82);
    half3 col = mix(cBase, cMid, half(clamp(p.y * 1.15, 0.0, 1.0)));
    col = mix(col, cCore, half(core));
    float alpha = clamp(outerFlame * 1.15, 0.0, 1.0);
    return half4(col * half(alpha), half(alpha));
}
"""

@Composable
fun SwaraPetLivingFlameStreakBadge(
    profile: SwaraPetProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isId = isSwaraIndonesian()
    val tokens = rememberSwaraGlassTokens()
    val days = profile.streakDays.coerceAtLeast(1)
    val tier = when {
        days >= 30 -> 2 // Api Plasma / Legendaris
        days >= 7 -> 1  // Api Membara
        else -> 0       // Api Hangat
    }
    val tierLabel = when (tier) {
        2 -> if (isId) "Api Plasma" else "Plasma Flame"
        1 -> if (isId) "Api Membara" else "Blazing"
        else -> if (isId) "Api Hangat" else "Warm Flame"
    }
    val infinite = rememberInfiniteTransition(label = "petFlameStreak")
    val flicker by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 12.56636f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "flameFlicker",
    )

    val (gradStart, gradEnd, textTint) = when (tier) {
        2 -> Triple(Color(0xFF0EA5E9), Color(0xFF38BDF8), if (tokens.isLight) Color(0xFF0369A1) else Color(0xFF7DD3FC))
        1 -> Triple(Color(0xFFE11D48), Color(0xFFFF6A00), if (tokens.isLight) Color(0xFFC2410C) else Color(0xFFFF9F43))
        else -> Triple(Color(0xFFEA580C), Color(0xFFFBBF24), if (tokens.isLight) Color(0xFFB45309) else Color(0xFFFCD34D))
    }

    val agslShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(AGSL_FLAME_SHADER) }.getOrNull()
        } else null
    }
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .swaraLiquidPress(interactionSource, pressedScale = 0.94f)
            .swaraLiquidGlass(
                shape = RoundedCornerShape(50),
                elevated = true,
                accentTint = gradStart,
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(36.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && agslShader != null && w > 0f && h > 0f) {
                    runCatching {
                        agslShader.setFloatUniform("iResolution", w, h)
                        agslShader.setFloatUniform("iTime", flicker)
                        agslShader.setFloatUniform("iTier", tier.toFloat())
                        drawRect(brush = ShaderBrush(agslShader))
                    }
                } else {
                    val sway = sin(flicker * 2.0f) * w * 0.08f
                    // Volumetric outer aura
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(gradEnd.copy(alpha = 0.55f), Color.Transparent),
                            center = Offset(w * 0.5f, h * 0.62f),
                            radius = w * 0.52f,
                        ),
                    )
                    // Outer teardrop flame
                    val outerPath = Path().apply {
                        moveTo(w * 0.50f, h * 0.94f)
                        cubicTo(w * 0.10f, h * 0.88f, w * 0.12f, h * 0.42f, w * 0.50f + sway, h * 0.06f)
                        cubicTo(w * 0.88f, h * 0.42f, w * 0.90f, h * 0.88f, w * 0.50f, h * 0.94f)
                        close()
                    }
                    drawPath(outerPath, Brush.verticalGradient(listOf(gradEnd, gradStart)))
                    // Inner white-gold core
                    val corePath = Path().apply {
                        moveTo(w * 0.50f, h * 0.90f)
                        cubicTo(w * 0.28f, h * 0.86f, w * 0.30f, h * 0.58f, w * 0.50f + sway * 0.5f, h * 0.34f)
                        cubicTo(w * 0.70f, h * 0.58f, w * 0.72f, h * 0.86f, w * 0.50f, h * 0.90f)
                        close()
                    }
                    drawPath(corePath, Color(0xFFFFF8D6))
                }
                // Rising glowing ember sparks
                for (i in 0 until 3) {
                    val p = ((flicker * 0.25f) + i * 0.33f) % 1f
                    val ex = w * 0.5f + sin(flicker * 1.6f + i * 2.1f) * w * 0.22f
                    val ey = h * (0.62f - p * 0.56f)
                    drawCircle(
                        color = Color(0xFFFFF5B8).copy(alpha = (1f - p).coerceIn(0f, 1f)),
                        radius = (2.6f * (1f - p * 0.45f)).coerceAtLeast(1f),
                        center = Offset(ex, ey),
                    )
                }
            }
        }
        Column {
            Text(
                text = if (isId) "$days Hari" else "$days Days",
                color = textTint,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 15.sp,
            )
            Text(
                text = tierLabel,
                color = tokens.inkMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 12.sp,
            )
        }
    }
}

/**
 * Interactive Visual Pet Share Card Editor (renders high-res 2.5D PNG story card).
 */
@Composable
fun SwaraPetVisualShareDialog(
    profile: SwaraPetProfile,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val isId = isSwaraIndonesian()
    val themes = remember {
        listOf(
            Triple("Aurora", listOf(Color(0xFF1E1B4B), Color(0xFF6D28D9), Color(0xFFEC4899)), listOf(0xFF1E1B4B.toInt(), 0xFFEC4899.toInt())),
            Triple("Midnight", listOf(Color(0xFF0B0E14), Color(0xFF1E293B), Color(0xFF0F172A)), listOf(0xFF0B0E14.toInt(), 0xFF1E293B.toInt())),
            Triple("Sunset", listOf(Color(0xFF451A03), Color(0xFFEA580C), Color(0xFFF59E0B)), listOf(0xFF451A03.toInt(), 0xFFF59E0B.toInt())),
            Triple("Pastel", listOf(Color(0xFF3B0764), Color(0xFFA855F7), Color(0xFF38BDF8)), listOf(0xFF3B0764.toInt(), 0xFF38BDF8.toInt())),
        )
    }
    var selectedTheme by remember { mutableIntStateOf(0) }
    val active = themes[selectedTheme]

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .swaraLiquidGlass(shape = RoundedCornerShape(28.dp), elevated = true)
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val tokens = rememberSwaraGlassTokens()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isId) "Bagikan Kartu Swara Pet" else "Share Swara Pet Card",
                    color = tokens.inkPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = tokens.inkSecondary)
                }
            }

            // Story Card Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(active.second))
                    .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(24.dp))
                    .padding(20.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "SWARA PET SANCTUARY",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp,
                    )
                    SwaraPetAvatar(
                        species = profile.species,
                        stage = profile.stage,
                        growthScale = profile.growthScale,
                        isPlaying = true,
                        isHappy = true,
                        isChilly = false,
                        outfit = profile.outfit,
                        interactive = false,
                        size = 118.dp,
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(profile.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            if (isId) {
                                "Level ${profile.level} • ${profile.stage.label} • ${profile.streakDays.coerceAtLeast(1)} Hari Runtunan"
                            } else {
                                "Level ${profile.level} • ${profile.stage.name} • ${profile.streakDays.coerceAtLeast(1)} Day Streak"
                            },
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // Theme selector pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                themes.forEachIndexed { idx, (label, colors, _) ->
                    val isSelected = idx == selectedTheme
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(colors))
                            .border(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) Color.White else Color.White.copy(alpha = 0.25f),
                                RoundedCornerShape(50),
                            )
                            .clickable { selectedTheme = idx },
                    ) {
                        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            SwaraGlassPillButton(
                text = if (isId) "Bagikan Gambar Kartu" else "Share Visual Card",
                icon = Icons.Rounded.Share,
                primary = true,
                accentColor = Color.White,
                onClick = {
                    sharePetVisualCardPng(context, profile, active.third[0], active.third[1])
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun sharePetVisualCardPng(
    context: Context,
    profile: SwaraPetProfile,
    startColor: Int,
    endColor: Int,
) {
    runCatching {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), startColor, endColor, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Glowing 2.5D pet orb matching actual species
        val cx = w / 2f
        val cy = h * 0.45f
        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF }
        c.drawCircle(cx, cy, 240f, orbPaint)

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - 60f,
                cy - 70f,
                220f,
                intArrayOf(0xFFFFFFFF.toInt(), profile.species.secondaryColor.toArgb(), profile.species.primaryColor.toArgb(), profile.species.glowColor.toArgb()),
                floatArrayOf(0f, 0.35f, 0.72f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawCircle(cx, cy, 175f, bodyPaint)

        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E1B4B.toInt() }
        val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        c.drawCircle(cx - 56f, cy - 12f, 22f, eyePaint)
        c.drawCircle(cx + 56f, cy - 12f, 22f, eyePaint)
        c.drawCircle(cx - 63f, cy - 20f, 8f, glossPaint)
        c.drawCircle(cx + 49f, cy - 20f, 8f, glossPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 76f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xEEFFFFFF.toInt()
            textSize = 40f
            textAlign = Paint.Align.CENTER
        }
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 34f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        c.drawText("SWARA PET SANCTUARY", cx, 150f, brandPaint)
        c.drawText(profile.name, cx, h * 0.74f, titlePaint)
        c.drawText("Level ${profile.level} • ${profile.streakDays.coerceAtLeast(1)} Hari Runtunan Musik", cx, h * 0.80f, subPaint)
        c.drawText("swaraapp.my.id", cx, h * 0.91f, brandPaint)

        val outDir = File(context.cacheDir, "shared_pet").apply { mkdirs() }
        val file = File(outDir, "swara_pet_card.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Swara Pet-ku ${profile.name} (Lv.${profile.level}) di Swara! https://swaraapp.my.id")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Kartu Swara Pet"))
    }
}
