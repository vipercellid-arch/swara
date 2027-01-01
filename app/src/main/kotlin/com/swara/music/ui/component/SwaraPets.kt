package com.swara.music.ui.component

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.swara.music.constants.SwaraGlassModeKey
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.ui.theme.SwaraThemeState
import com.swara.music.utils.rememberPreference
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class SwaraPetSpecies(
    val id: String,
    val defaultName: String,
    val tagline: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val glowColor: Color,
) {
    LUMI(
        id = "lumi",
        defaultName = "Lumi",
        tagline = "Roh Awan Melodi",
        primaryColor = Color(0xFF7DD3FC),
        secondaryColor = Color(0xFFBAE6FD),
        glowColor = Color(0xFF38BDF8),
    ),
    ECHO(
        id = "echo",
        defaultName = "Echo",
        tagline = "Roh Bintang Kristal",
        primaryColor = Color(0xFFA78BFA),
        secondaryColor = Color(0xFFDDD6FE),
        glowColor = Color(0xFF8B5CF6),
    ),
    MOCHI(
        id = "mochi",
        defaultName = "Mochi",
        tagline = "Blob Kosmik Ceria",
        primaryColor = Color(0xFFFDA4AF),
        secondaryColor = Color(0xFFFECDD3),
        glowColor = Color(0xFFFB7185),
    );

    companion object {
        fun fromId(id: String?): SwaraPetSpecies =
            entries.firstOrNull { it.id == id } ?: LUMI
    }
}

enum class SwaraPetStage(
    val label: String,
    val minFeeds: Int,
    val nextFeeds: Int,
    val baseScale: Float,
) {
    BABY("Bayi", 0, 5, 0.74f),
    TEEN("Remaja", 5, 15, 0.88f),
    ADULT("Dewasa", 15, 30, 1.00f),
    LEGEND("Legenda", 30, 50, 1.12f);

    companion object {
        fun fromFeeds(feeds: Int): SwaraPetStage = when {
            feeds >= 30 -> LEGEND
            feeds >= 15 -> ADULT
            feeds >= 5 -> TEEN
            else -> BABY
        }
    }
}

data class SwaraPetProfile(
    val adopted: Boolean = false,
    val species: SwaraPetSpecies = SwaraPetSpecies.LUMI,
    val name: String = "Lumi",
    val feedCount: Int = 0,
    val snacks: Int = 5,
    val energy: Int = 85,
    val streakDays: Int = 1,
    val lastCheckInDate: String = "",
) {
    val stage: SwaraPetStage get() = SwaraPetStage.fromFeeds(feedCount)

    /** Smoothly grows larger as feedCount increases within & across stages. */
    val growthScale: Float
        get() {
            val s = stage
            val span = (s.nextFeeds - s.minFeeds).coerceAtLeast(1)
            val progress = ((feedCount - s.minFeeds).toFloat() / span).coerceIn(0f, 1f)
            return (s.baseScale + progress * 0.08f).coerceAtMost(1.20f)
        }

    val stageProgress: Float
        get() {
            val s = stage
            if (s == SwaraPetStage.LEGEND) return 1f
            val span = (s.nextFeeds - s.minFeeds).coerceAtLeast(1)
            return ((feedCount - s.minFeeds).toFloat() / span).coerceIn(0f, 1f)
        }

    val feedsToNextStage: Int
        get() = (stage.nextFeeds - feedCount).coerceAtLeast(0)
}

object SwaraPetStore {
    private const val PREF_NAME = "swara_pets_v1"
    private val stateRef: MutableState<SwaraPetProfile?> = mutableStateOf(null)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun load(context: Context): SwaraPetProfile {
        stateRef.value?.let { return it }
        val p = prefs(context)
        val today = runCatching { LocalDate.now().toString() }.getOrDefault("")
        val lastDate = p.getString("last_date", "").orEmpty()
        var streak = p.getInt("streak_days", 1).coerceAtLeast(1)
        var snacks = p.getInt("snacks", 5)
        var energy = p.getInt("energy", 85).coerceIn(20, 100)
        val adopted = p.getBoolean("adopted", false)

        if (adopted && today.isNotBlank() && lastDate != today) {
            val yesterday = runCatching { LocalDate.now().minusDays(1).toString() }.getOrDefault("")
            streak = if (lastDate == yesterday) streak + 1 else 1
            snacks = (snacks + 3).coerceAtMost(99)
            energy = (energy - 10).coerceAtLeast(45)
            p.edit()
                .putString("last_date", today)
                .putInt("streak_days", streak)
                .putInt("snacks", snacks)
                .putInt("energy", energy)
                .apply()
        }

        val profile = SwaraPetProfile(
            adopted = adopted,
            species = SwaraPetSpecies.fromId(p.getString("species", "lumi")),
            name = p.getString("name", "Lumi").orEmpty().ifBlank { "Lumi" },
            feedCount = p.getInt("feed_count", 0).coerceAtLeast(0),
            snacks = snacks,
            energy = energy,
            streakDays = streak,
            lastCheckInDate = today,
        )
        stateRef.value = profile
        return profile
    }

    private fun persist(context: Context, profile: SwaraPetProfile): SwaraPetProfile {
        prefs(context).edit()
            .putBoolean("adopted", profile.adopted)
            .putString("species", profile.species.id)
            .putString("name", profile.name)
            .putInt("feed_count", profile.feedCount)
            .putInt("snacks", profile.snacks)
            .putInt("energy", profile.energy)
            .putInt("streak_days", profile.streakDays)
            .putString("last_date", profile.lastCheckInDate)
            .apply()
        stateRef.value = profile
        return profile
    }

    fun adopt(context: Context, species: SwaraPetSpecies, customName: String): SwaraPetProfile {
        val cleanName = customName.trim().take(18).ifBlank { species.defaultName }
        val today = runCatching { LocalDate.now().toString() }.getOrDefault("")
        return persist(
            context,
            SwaraPetProfile(
                adopted = true,
                species = species,
                name = cleanName,
                feedCount = 0,
                snacks = 6,
                energy = 90,
                streakDays = 1,
                lastCheckInDate = today,
            ),
        )
    }

    fun feed(context: Context): SwaraPetProfile {
        val cur = load(context)
        val nextSnacks = if (cur.snacks > 0) cur.snacks - 1 else 0
        return persist(
            context,
            cur.copy(
                feedCount = cur.feedCount + 1,
                snacks = nextSnacks,
                energy = (cur.energy + 15).coerceAtMost(100),
            ),
        )
    }

    fun rewardListeningSnack(context: Context, amount: Int = 1): SwaraPetProfile {
        val cur = load(context)
        if (!cur.adopted) return cur
        return persist(context, cur.copy(snacks = (cur.snacks + amount).coerceAtMost(99)))
    }

    fun rename(context: Context, newName: String): SwaraPetProfile {
        val cur = load(context)
        val clean = newName.trim().take(18).ifBlank { cur.species.defaultName }
        return persist(context, cur.copy(name = clean))
    }

    fun changeSpecies(context: Context, species: SwaraPetSpecies): SwaraPetProfile {
        val cur = load(context)
        return persist(context, cur.copy(species = species))
    }

    @Composable
    fun rememberProfile(): SwaraPetProfile {
        val context = LocalContext.current
        if (stateRef.value == null) {
            load(context)
        }
        return stateRef.value ?: load(context)
    }
}

/**
 * Rich Canvas-drawn animated fantasy creature for Swara Pets.
 * Supports idle float, breathing squash/stretch, periodic blink,
 * music-reactive bounce + floating notes, tap-to-pet joyful jump + hearts,
 * eating animation, and visual growth by stage.
 */
@Composable
fun SwaraPetAvatar(
    species: SwaraPetSpecies,
    stage: SwaraPetStage,
    growthScale: Float,
    isPlaying: Boolean,
    isHappy: Boolean = false,
    isEating: Boolean = false,
    size: Dp = 76.dp,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "swaraPetLife")
    val bobPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 1150 else 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "petBob",
    )
    val notePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "petNotes",
    )
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "petOrbit",
    )

    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3200)
            isBlinking = true
            delay(130)
            isBlinking = false
        }
    }

    val jumpOffset = remember { Animatable(0f) }
    val eatPulse = remember { Animatable(1f) }
    LaunchedEffect(isHappy) {
        if (isHappy) {
            jumpOffset.animateTo(-14f, spring(dampingRatio = 0.45f, stiffness = 520f))
            jumpOffset.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 360f))
        }
    }
    LaunchedEffect(isEating) {
        if (isEating) {
            repeat(3) {
                eatPulse.animateTo(1.16f, tween(110, easing = FastOutSlowInEasing))
                eatPulse.animateTo(0.94f, tween(110, easing = FastOutSlowInEasing))
            }
            eatPulse.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 400f))
        }
    }

    val animatedGrowth by animateFloatAsState(
        targetValue = growthScale,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 260f),
        label = "petGrowthScale",
    )

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                val bobY = sin(bobPhase) * (if (isPlaying) 5.5f else 3.2f)
                translationY = bobY + jumpOffset.value
                val breathe = 1f + sin(bobPhase) * (if (isPlaying) 0.045f else 0.022f)
                val finalScale = animatedGrowth * eatPulse.value
                scaleX = finalScale * (2f - breathe)
                scaleY = finalScale * breathe
            },
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height * 0.54f
        val r = this.size.minDimension * 0.30f

        // Soft outer aura glow (stronger at Teen/Adult/Legend)
        val auraAlpha = when (stage) {
            SwaraPetStage.BABY -> 0.22f
            SwaraPetStage.TEEN -> 0.32f
            SwaraPetStage.ADULT -> 0.40f
            SwaraPetStage.LEGEND -> 0.50f
        }
        drawCircle(
            brush = Brush.radialGradient(
                0f to species.glowColor.copy(alpha = auraAlpha),
                1f to Color.Transparent,
                center = Offset(cx, cy),
                radius = r * 1.65f,
            ),
            radius = r * 1.65f,
            center = Offset(cx, cy),
        )

        // Ground shadow
        drawOval(
            color = Color.Black.copy(alpha = 0.16f),
            topLeft = Offset(cx - r * 0.72f, this.size.height * 0.87f),
            size = Size(r * 1.44f, r * 0.24f),
        )

        // Adult & Legend orbiting sound ring
        if (stage == SwaraPetStage.ADULT || stage == SwaraPetStage.LEGEND) {
            rotate(degrees = orbitAngle * 0.4f, pivot = Offset(cx, cy)) {
                drawOval(
                    color = species.glowColor.copy(alpha = 0.42f),
                    topLeft = Offset(cx - r * 1.38f, cy - r * 0.46f),
                    size = Size(r * 2.76f, r * 0.92f),
                    style = Stroke(width = (r * 0.08f).coerceAtLeast(1.5f)),
                )
            }
        }

        // Species body
        when (species) {
            SwaraPetSpecies.LUMI -> drawLumiCloud(cx, cy, r, species)
            SwaraPetSpecies.ECHO -> drawEchoStar(cx, cy, r, species, orbitAngle)
            SwaraPetSpecies.MOCHI -> drawMochiBlob(cx, cy, r, species, bobPhase)
        }

        // Legend crown halo / Teen sprout sparkle
        when (stage) {
            SwaraPetStage.LEGEND -> {
                val crownY = cy - r * 1.18f
                val crownPath = Path().apply {
                    moveTo(cx - r * 0.36f, crownY + r * 0.16f)
                    lineTo(cx - r * 0.28f, crownY - r * 0.18f)
                    lineTo(cx - r * 0.08f, crownY + r * 0.02f)
                    lineTo(cx, crownY - r * 0.28f)
                    lineTo(cx + r * 0.08f, crownY + r * 0.02f)
                    lineTo(cx + r * 0.28f, crownY - r * 0.18f)
                    lineTo(cx + r * 0.36f, crownY + r * 0.16f)
                    close()
                }
                drawPath(crownPath, color = Color(0xFFFACC15))
            }
            SwaraPetStage.TEEN, SwaraPetStage.ADULT -> {
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = r * 0.12f,
                    center = Offset(cx + r * 0.86f, cy - r * 0.82f),
                )
            }
            SwaraPetStage.BABY -> Unit
        }

        // Expressive Face
        drawPetFace(
            cx = cx,
            cy = cy + r * 0.04f,
            r = r,
            isHappy = isHappy || isEating,
            isBlinking = isBlinking,
            isEating = isEating,
        )

        // Floating music notes when playing
        if (isPlaying) {
            val ny1 = cy - r * 0.8f - notePhase * r * 1.1f
            val nx1 = cx + r * 0.95f + sin(notePhase * 2f * PI).toFloat() * r * 0.2f
            val alpha1 = (1f - notePhase).coerceIn(0f, 1f)
            drawCircle(
                color = species.glowColor.copy(alpha = alpha1),
                radius = r * 0.13f,
                center = Offset(nx1, ny1),
            )
            drawLine(
                color = species.glowColor.copy(alpha = alpha1),
                start = Offset(nx1 + r * 0.10f, ny1),
                end = Offset(nx1 + r * 0.10f, ny1 - r * 0.36f),
                strokeWidth = (r * 0.08f).coerceAtLeast(1.5f),
                cap = StrokeCap.Round,
            )
        }

        // Floating heart/sparkle particles when petted or eating
        if (isHappy || isEating) {
            val particleColor = if (isEating) Color(0xFFFACC15) else Color(0xFFFB7185)
            for (i in 0 until 3) {
                val angle = (-125f + i * 35f) * (PI / 180f)
                val dist = r * 1.32f
                val px = cx + cos(angle).toFloat() * dist
                val py = cy + sin(angle).toFloat() * dist
                drawCircle(color = particleColor, radius = r * 0.13f, center = Offset(px, py))
            }
        }
    }
}

private fun DrawScope.drawLumiCloud(cx: Float, cy: Float, r: Float, species: SwaraPetSpecies) {
    val bodyBrush = Brush.verticalGradient(
        0f to Color.White,
        0.55f to species.secondaryColor,
        1f to species.primaryColor,
        startY = cy - r * 1.1f,
        endY = cy + r * 1.0f,
    )
    drawCircle(brush = bodyBrush, radius = r * 0.88f, center = Offset(cx, cy))
    drawCircle(brush = bodyBrush, radius = r * 0.62f, center = Offset(cx - r * 0.62f, cy + r * 0.16f))
    drawCircle(brush = bodyBrush, radius = r * 0.62f, center = Offset(cx + r * 0.62f, cy + r * 0.16f))
    drawCircle(brush = bodyBrush, radius = r * 0.56f, center = Offset(cx - r * 0.32f, cy - r * 0.42f))
    drawCircle(brush = bodyBrush, radius = r * 0.56f, center = Offset(cx + r * 0.32f, cy - r * 0.42f))
    // Specular highlight
    drawOval(
        color = Color.White.copy(alpha = 0.55f),
        topLeft = Offset(cx - r * 0.48f, cy - r * 0.72f),
        size = Size(r * 0.55f, r * 0.24f),
    )
}

private fun DrawScope.drawEchoStar(cx: Float, cy: Float, r: Float, species: SwaraPetSpecies, orbitAngle: Float) {
    val starPath = Path()
    val points = 5
    val outer = r * 1.12f
    val inner = r * 0.62f
    for (i in 0 until points * 2) {
        val radius = if (i % 2 == 0) outer else inner
        val angle = (i * PI / points) - PI / 2.0
        val x = cx + cos(angle).toFloat() * radius
        val y = cy + sin(angle).toFloat() * radius
        if (i == 0) starPath.moveTo(x, y) else starPath.lineTo(x, y)
    }
    starPath.close()
    drawPath(
        path = starPath,
        brush = Brush.radialGradient(
            0f to Color.White,
            0.45f to species.secondaryColor,
            1f to species.primaryColor,
            center = Offset(cx - r * 0.15f, cy - r * 0.2f),
            radius = r * 1.25f,
        ),
    )
    // Orbiting mini crystal dot
    val rad = (orbitAngle * PI / 180.0)
    drawCircle(
        color = Color.White.copy(alpha = 0.9f),
        radius = r * 0.14f,
        center = Offset(cx + cos(rad).toFloat() * r * 1.25f, cy + sin(rad).toFloat() * r * 0.55f),
    )
}

private fun DrawScope.drawMochiBlob(cx: Float, cy: Float, r: Float, species: SwaraPetSpecies, phase: Float) {
    val earWiggle = sin(phase) * r * 0.08f
    // Cute cosmic antennae ears
    drawLine(
        color = species.primaryColor,
        start = Offset(cx - r * 0.35f, cy - r * 0.72f),
        end = Offset(cx - r * 0.55f, cy - r * 1.18f + earWiggle),
        strokeWidth = (r * 0.14f).coerceAtLeast(2f),
        cap = StrokeCap.Round,
    )
    drawCircle(
        color = species.glowColor,
        radius = r * 0.16f,
        center = Offset(cx - r * 0.55f, cy - r * 1.22f + earWiggle),
    )
    drawLine(
        color = species.primaryColor,
        start = Offset(cx + r * 0.35f, cy - r * 0.72f),
        end = Offset(cx + r * 0.55f, cy - r * 1.18f - earWiggle),
        strokeWidth = (r * 0.14f).coerceAtLeast(2f),
        cap = StrokeCap.Round,
    )
    drawCircle(
        color = species.glowColor,
        radius = r * 0.16f,
        center = Offset(cx + r * 0.55f, cy - r * 1.22f - earWiggle),
    )

    // Plump mochi body
    drawRoundRect(
        brush = Brush.verticalGradient(
            0f to Color.White,
            0.35f to species.secondaryColor,
            1f to species.primaryColor,
            startY = cy - r,
            endY = cy + r,
        ),
        topLeft = Offset(cx - r * 0.96f, cy - r * 0.84f),
        size = Size(r * 1.92f, r * 1.68f),
        cornerRadius = CornerRadius(r * 0.85f, r * 0.85f),
    )
    // Glossy jelly highlight
    drawOval(
        color = Color.White.copy(alpha = 0.62f),
        topLeft = Offset(cx - r * 0.52f, cy - r * 0.62f),
        size = Size(r * 0.44f, r * 0.20f),
    )
}

private fun DrawScope.drawPetFace(
    cx: Float,
    cy: Float,
    r: Float,
    isHappy: Boolean,
    isBlinking: Boolean,
    isEating: Boolean,
) {
    val eyeInk = Color(0xFF18181B)
    val eyeSpacing = r * 0.34f
    val eyeY = cy - r * 0.06f
    val eyeR = r * 0.12f

    // Rosy cheeks
    drawOval(
        color = Color(0xFFFB7185).copy(alpha = 0.38f),
        topLeft = Offset(cx - eyeSpacing - r * 0.22f, eyeY + r * 0.14f),
        size = Size(r * 0.26f, r * 0.14f),
    )
    drawOval(
        color = Color(0xFFFB7185).copy(alpha = 0.38f),
        topLeft = Offset(cx + eyeSpacing - r * 0.04f, eyeY + r * 0.14f),
        size = Size(r * 0.26f, r * 0.14f),
    )

    if (isHappy) {
        // Happy ^ ^ curved eyes
        val stroke = Stroke(width = (r * 0.10f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
        for (dir in listOf(-1f, 1f)) {
            val ex = cx + dir * eyeSpacing
            val path = Path().apply {
                moveTo(ex - eyeR, eyeY + eyeR * 0.3f)
                quadraticTo(ex, eyeY - eyeR * 1.1f, ex + eyeR, eyeY + eyeR * 0.3f)
            }
            drawPath(path, color = eyeInk, style = stroke)
        }
    } else if (isBlinking) {
        val strokeW = (r * 0.09f).coerceAtLeast(1.6f)
        for (dir in listOf(-1f, 1f)) {
            val ex = cx + dir * eyeSpacing
            drawLine(eyeInk, Offset(ex - eyeR, eyeY), Offset(ex + eyeR, eyeY), strokeWidth = strokeW, cap = StrokeCap.Round)
        }
    } else {
        for (dir in listOf(-1f, 1f)) {
            val ex = cx + dir * eyeSpacing
            drawCircle(color = eyeInk, radius = eyeR, center = Offset(ex, eyeY))
            drawCircle(
                color = Color.White,
                radius = eyeR * 0.38f,
                center = Offset(ex - eyeR * 0.28f, eyeY - eyeR * 0.28f),
            )
        }
    }

    // Mouth
    val mouthY = eyeY + r * 0.22f
    if (isEating) {
        drawCircle(color = Color(0xFFE11D48), radius = r * 0.12f, center = Offset(cx, mouthY))
    } else {
        val smilePath = Path().apply {
            moveTo(cx - r * 0.13f, mouthY - r * 0.02f)
            quadraticTo(cx, mouthY + r * 0.14f, cx + r * 0.13f, mouthY - r * 0.02f)
        }
        drawPath(
            smilePath,
            color = eyeInk,
            style = Stroke(width = (r * 0.08f).coerceAtLeast(1.5f), cap = StrokeCap.Round),
        )
    }
}

/**
 * Animated Mini-Pet badge that slides gracefully beside the "Beranda" title when scrolling.
 */
@Composable
fun SwaraMiniPetBadge(
    visible: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = SwaraPetStore.rememberProfile()
    if (!profile.adopted) return
    val isLight = SwaraThemeState.isLight
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(initialOffsetX = { -it / 2 }) + fadeIn(tween(240)) + scaleIn(initialScale = 0.78f),
        exit = slideOutHorizontally(targetOffsetX = { -it / 2 }) + fadeOut(tween(180)) + scaleOut(targetScale = 0.78f),
        modifier = modifier,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    if (isLight) Color.White.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.12f),
                )
                .border(
                    width = 0.8.dp,
                    color = profile.species.glowColor.copy(alpha = 0.45f),
                    shape = CircleShape,
                )
                .clickable(onClick = onClick),
        ) {
            SwaraPetAvatar(
                species = profile.species,
                stage = profile.stage,
                growthScale = 0.86f,
                isPlaying = isPlaying,
                size = 30.dp,
            )
        }
    }
}

/**
 * Home Card for Swara Pets.
 * - Tablet Landscape Bento Column 3: compact = false (vertical luxury glass card)
 * - Phone Home (Bento / Showcase / Pulse): compact = true (sleek horizontal glass card)
 */
@Composable
fun SwaraPetHomeCard(
    isPlaying: Boolean,
    compact: Boolean,
    onOpenCare: () -> Unit,
    onOpenAdopt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val profile = SwaraPetStore.rememberProfile()
    val isLight = SwaraThemeState.isLight
    val (swaraGlassMode) = rememberPreference(SwaraGlassModeKey, defaultValue = "glass")
    val isGlass = swaraGlassMode != "solid"

    var isHappy by remember { mutableStateOf(false) }
    var isEating by remember { mutableStateOf(false) }

    val cardShape = RoundedCornerShape(24.dp)
    val ink = if (isLight) Color(0xFF101218) else Color.White
    val subInk = ink.copy(alpha = 0.64f)
    val cardBg = when {
        isLight && isGlass -> Color.White.copy(alpha = 0.72f)
        isLight -> Color.White
        isGlass -> Color(0xFF161820).copy(alpha = 0.72f)
        else -> Color(0xFF141519)
    }
    val borderCol = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.14f)

    if (!profile.adopted) {
        // Unadopted prompt card on Home
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(cardBg)
                .border(1.dp, borderCol, cardShape)
                .clickable(onClick = onOpenAdopt)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            SwaraPetAvatar(
                species = SwaraPetSpecies.LUMI,
                stage = SwaraPetStage.BABY,
                growthScale = 0.85f,
                isPlaying = isPlaying,
                size = 54.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Adopsi Swara Pet",
                    color = ink,
                    fontFamily = InterFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Pilih 1 dari 3 teman musik & beri makan agar tumbuh besar!",
                    color = subInk,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    maxLines = 2,
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(ink)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(
                    text = "Pilih",
                    color = if (isLight) Color.White else Color.Black,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        return
    }

    val triggerPet: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            isHappy = true
            delay(850)
            isHappy = false
        }
    }
    val triggerFeed: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        SwaraPetStore.feed(context)
        scope.launch {
            isEating = true
            delay(900)
            isEating = false
        }
    }

    if (compact) {
        // Phone Horizontal Liquid Glass Card
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(cardBg)
                .background(
                    Brush.horizontalGradient(
                        0f to profile.species.glowColor.copy(alpha = if (isLight) 0.14f else 0.18f),
                        0.55f to Color.Transparent,
                    ),
                )
                .border(1.dp, borderCol, cardShape)
                .clickable(onClick = onOpenCare)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(62.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = triggerPet,
                    ),
            ) {
                SwaraPetAvatar(
                    species = profile.species,
                    stage = profile.stage,
                    growthScale = profile.growthScale,
                    isPlaying = isPlaying,
                    isHappy = isHappy,
                    isEating = isEating,
                    size = 60.dp,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = profile.name,
                        color = ink,
                        fontFamily = InterFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(profile.species.glowColor.copy(alpha = 0.22f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = profile.stage.label,
                            color = ink,
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (isPlaying) {
                        "Sedang menikmati musik · Streak ${profile.streakDays}h"
                    } else {
                        "Pakan ${profile.feedCount}x · Energi ${profile.energy}%"
                    },
                    color = subInk,
                    fontFamily = InterFontFamily,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                // Growth progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.10f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(profile.stageProgress.coerceIn(0.06f, 1f))
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(profile.species.glowColor),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(profile.species.glowColor.copy(alpha = if (isLight) 0.22f else 0.28f))
                    .border(0.8.dp, profile.species.glowColor.copy(alpha = 0.45f), CircleShape)
                    .clickable(onClick = triggerFeed)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "Makan",
                    color = ink,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    } else {
        // Tablet Landscape Bento Column 3 Vertical Card
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(cardBg)
                .background(
                    Brush.verticalGradient(
                        0f to profile.species.glowColor.copy(alpha = if (isLight) 0.16f else 0.22f),
                        0.6f to Color.Transparent,
                    ),
                )
                .border(1.dp, borderCol, cardShape)
                .clickable(onClick = onOpenCare)
                .padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Swara Pets",
                    color = subInk,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(profile.species.glowColor.copy(alpha = 0.22f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "${profile.stage.label} · ${profile.streakDays}h",
                        color = ink,
                        fontFamily = InterFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(96.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = triggerPet,
                    ),
            ) {
                SwaraPetAvatar(
                    species = profile.species,
                    stage = profile.stage,
                    growthScale = profile.growthScale,
                    isPlaying = isPlaying,
                    isHappy = isHappy,
                    isEating = isEating,
                    size = 92.dp,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = profile.name,
                color = ink,
                fontFamily = InterFontFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (isPlaying) "Lagi joget bareng musik" else "Makan ${profile.feedCount}x · Energi ${profile.energy}%",
                color = subInk,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(ink.copy(alpha = 0.10f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(profile.stageProgress.coerceIn(0.06f, 1f))
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(profile.species.glowColor),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.09f))
                        .clickable(onClick = triggerPet)
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        text = "Elus",
                        color = ink,
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(profile.species.glowColor.copy(alpha = 0.30f))
                        .border(0.8.dp, profile.species.glowColor.copy(alpha = 0.50f), CircleShape)
                        .clickable(onClick = triggerFeed)
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        text = "Beri Makan",
                        color = ink,
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

/**
 * First-Time Adoption Popup for new / unadopted accounts.
 * Lets user choose 1 of 3 animated fantasy pets (Lumi, Echo, Mochi) and give it a custom name.
 */
@Composable
fun SwaraPetAdoptionDialog(
    onDismiss: () -> Unit,
    onAdopted: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isLight = SwaraThemeState.isLight
    val ink = if (isLight) Color(0xFF101218) else Color.White
    val subInk = ink.copy(alpha = 0.65f)
    val surfaceBg = if (isLight) Color(0xFFF7F8FC).copy(alpha = 0.96f) else Color(0xFF14161D).copy(alpha = 0.95f)
    val borderCol = if (isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.18f)

    var selectedSpecies by remember { mutableStateOf(SwaraPetSpecies.LUMI) }
    var petName by remember { mutableStateOf(SwaraPetSpecies.LUMI.defaultName) }
    var userEditedName by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .widthIn(max = 420.dp)
                .shadow(28.dp, shape)
                .clip(shape)
                .background(surfaceBg)
                .border(1.dp, borderCol, shape)
                .padding(22.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(selectedSpecies.glowColor.copy(alpha = 0.20f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "BARU DI SWARA",
                    color = ink,
                    fontFamily = InterFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Pilih Swara Pet Pertamamu",
                color = ink,
                fontFamily = InterFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Rawat dan beri makan terus supaya teman musikmu tumbuh makin besar dari Bayi hingga Legenda.",
                color = subInk,
                fontFamily = InterFontFamily,
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(18.dp))

            // 3 Animated Pet Pickers
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SwaraPetSpecies.entries.forEach { species ->
                    val selected = species == selectedSpecies
                    val itemShape = RoundedCornerShape(20.dp)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(itemShape)
                            .background(
                                if (selected) species.glowColor.copy(alpha = if (isLight) 0.18f else 0.26f)
                                else ink.copy(alpha = 0.05f),
                            )
                            .border(
                                width = if (selected) 1.5.dp else 0.8.dp,
                                color = if (selected) species.glowColor else borderCol,
                                shape = itemShape,
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedSpecies = species
                                if (!userEditedName) petName = species.defaultName
                            }
                            .padding(vertical = 12.dp, horizontal = 6.dp),
                    ) {
                        SwaraPetAvatar(
                            species = species,
                            stage = SwaraPetStage.BABY,
                            growthScale = if (selected) 0.96f else 0.80f,
                            isPlaying = selected,
                            isHappy = selected,
                            size = 64.dp,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = species.defaultName,
                            color = ink,
                            fontFamily = InterFontFamily,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = species.tagline,
                            color = subInk,
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Custom Name Input
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Beri Nama Pet-mu",
                    color = subInk,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ink.copy(alpha = 0.07f))
                        .border(1.dp, borderCol, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    if (petName.isEmpty()) {
                        Text(
                            text = "Contoh: ${selectedSpecies.defaultName}",
                            color = subInk,
                            fontFamily = InterFontFamily,
                            fontSize = 14.sp,
                        )
                    }
                    BasicTextField(
                        value = petName,
                        onValueChange = {
                            userEditedName = true
                            petName = it.take(18)
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = ink,
                            fontFamily = InterFontFamily,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        cursorBrush = SolidColor(selectedSpecies.glowColor),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(0.42f)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.08f))
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 12.dp),
                ) {
                    Text(
                        text = "Nanti",
                        color = ink,
                        fontFamily = InterFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(0.58f)
                        .clip(CircleShape)
                        .background(selectedSpecies.glowColor)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            SwaraPetStore.adopt(context, selectedSpecies, petName)
                            onAdopted()
                        }
                        .padding(vertical = 12.dp),
                ) {
                    Text(
                        text = "Adopsi ${petName.trim().ifBlank { selectedSpecies.defaultName }}",
                        color = Color.White,
                        fontFamily = InterFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Interactive Care, Feed & Rename Modal when user taps their Swara Pet on Home or Header.
 */
@Composable
fun SwaraPetCareDialog(
    isPlaying: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val profile = SwaraPetStore.rememberProfile()
    val isLight = SwaraThemeState.isLight
    val ink = if (isLight) Color(0xFF101218) else Color.White
    val subInk = ink.copy(alpha = 0.65f)
    val surfaceBg = if (isLight) Color(0xFFF7F8FC).copy(alpha = 0.96f) else Color(0xFF14161D).copy(alpha = 0.95f)
    val borderCol = if (isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.18f)

    var isHappy by remember { mutableStateOf(false) }
    var isEating by remember { mutableStateOf(false) }
    var editingName by remember { mutableStateOf(false) }
    var draftName by remember(profile.name) { mutableStateOf(profile.name) }
    var feedFeedback by remember { mutableIntStateOf(0) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(horizontal = 22.dp)
                .widthIn(max = 400.dp)
                .shadow(28.dp, shape)
                .clip(shape)
                .background(surfaceBg)
                .border(1.dp, borderCol, shape)
                .padding(22.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(profile.species.glowColor.copy(alpha = 0.22f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "${profile.stage.label} · Ukuran ${(profile.growthScale * 100).toInt()}%",
                        color = ink,
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.08f))
                        .clickable(onClick = onDismiss),
                ) {
                    Text("✕", color = ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(10.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(126.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            isHappy = true
                            delay(850)
                            isHappy = false
                        }
                    },
            ) {
                SwaraPetAvatar(
                    species = profile.species,
                    stage = profile.stage,
                    growthScale = profile.growthScale,
                    isPlaying = isPlaying,
                    isHappy = isHappy,
                    isEating = isEating,
                    size = 116.dp,
                )
            }

            Spacer(Modifier.height(6.dp))

            if (editingName) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ink.copy(alpha = 0.08f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        BasicTextField(
                            value = draftName,
                            onValueChange = { draftName = it.take(18) },
                            singleLine = true,
                            textStyle = TextStyle(color = ink, fontFamily = InterFontFamily, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            cursorBrush = SolidColor(profile.species.glowColor),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(profile.species.glowColor)
                            .clickable {
                                SwaraPetStore.rename(context, draftName)
                                editingName = false
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text("Simpan", color = Color.White, fontFamily = InterFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.clickable { editingName = true },
                ) {
                    Text(
                        text = profile.name,
                        color = ink,
                        fontFamily = InterFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "✎",
                        color = subInk,
                        fontSize = 13.sp,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = if (profile.stage == SwaraPetStage.LEGEND) {
                    "Tahap Legenda tercapai! Total ${profile.feedCount}x makan · Streak ${profile.streakDays} hari"
                } else {
                    "Makan ${profile.feedsToNextStage}x lagi untuk tumbuh lebih besar · Streak ${profile.streakDays} hari"
                },
                color = subInk,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(ink.copy(alpha = 0.10f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(profile.stageProgress.coerceIn(0.06f, 1f))
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(profile.species.glowColor),
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.08f))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch {
                                isHappy = true
                                delay(850)
                                isHappy = false
                            }
                        }
                        .padding(vertical = 12.dp),
                ) {
                    Text(
                        text = "Elus Pet",
                        color = ink,
                        fontFamily = InterFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1.25f)
                        .clip(CircleShape)
                        .background(profile.species.glowColor)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            SwaraPetStore.feed(context)
                            feedFeedback++
                            scope.launch {
                                isEating = true
                                delay(850)
                                isEating = false
                            }
                        }
                        .padding(vertical = 12.dp),
                ) {
                    Text(
                        text = "Beri Makan (+Besar)",
                        color = Color.White,
                        fontFamily = InterFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
