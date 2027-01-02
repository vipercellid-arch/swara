package com.swara.music.ui.component

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.swara.music.constants.HideSwaraPetKey
import com.swara.music.constants.ShowPetOnPlayerKey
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
        defaultName = "Mochio",
        tagline = "Blob Kosmik Ceria",
        primaryColor = Color(0xFFFDA4AF),
        secondaryColor = Color(0xFFFECDD3),
        glowColor = Color(0xFFFB7185),
    );

    companion object {
        fun fromId(id: String?): SwaraPetSpecies =
            entries.firstOrNull { it.id == id } ?: MOCHI
    }
}

enum class SwaraPetOutfit(
    val id: String,
    val label: String,
    val unlockLevel: Int,
) {
    NONE("none", "Polos", 1),
    HEADPHONES("headphones", "Headphone", 1),
    BEANIE("beanie", "Topi Rajut", 2),
    SCARF("scarf", "Syal Hangat", 4),
    STAR_GLASSES("stars", "Kacamata", 6),
    CROWN("crown", "Mahkota", 8);

    companion object {
        fun fromId(id: String?): SwaraPetOutfit =
            entries.firstOrNull { it.id == id } ?: HEADPHONES
    }
}

enum class SwaraPetStage(
    val label: String,
    val minLevel: Int,
    val baseScale: Float,
) {
    BABY("Bayi", 1, 0.78f),
    TEEN("Remaja", 3, 0.90f),
    ADULT("Dewasa", 6, 1.02f),
    LEGEND("Legenda", 9, 1.12f);

    companion object {
        fun fromLevel(level: Int): SwaraPetStage = when {
            level >= 9 -> LEGEND
            level >= 6 -> ADULT
            level >= 3 -> TEEN
            else -> BABY
        }
    }
}

data class SwaraPetProfile(
    val adopted: Boolean = false,
    val species: SwaraPetSpecies = SwaraPetSpecies.MOCHI,
    val name: String = "Mochio",
    val totalXp: Int = 0,
    val todayListeningSeconds: Int = 0,
    val todaySongsCount: Int = 0,
    val streakDays: Int = 1,
    val lastActiveDate: String = "",
    val outfit: SwaraPetOutfit = SwaraPetOutfit.HEADPHONES,
) {
    companion object {
        /** Daily listening target = 20 minutes (1200 seconds) for full daily XP & warmth. */
        const val DAILY_TARGET_SECONDS = 1200
        const val MAX_LEVEL = 10
        const val XP_PER_LEVEL = 120
    }

    val level: Int get() = ((totalXp / XP_PER_LEVEL) + 1).coerceIn(1, MAX_LEVEL)
    val stage: SwaraPetStage get() = SwaraPetStage.fromLevel(level)
    val isChilly: Boolean get() = todayListeningSeconds < 30
    val todayMinutes: Int get() = (todayListeningSeconds / 60).coerceAtMost(20)
    val dailyProgress: Float get() = (todayListeningSeconds.toFloat() / DAILY_TARGET_SECONDS).coerceIn(0f, 1f)
    val levelProgress: Float
        get() = if (level >= MAX_LEVEL) 1f else ((totalXp % XP_PER_LEVEL).toFloat() / XP_PER_LEVEL).coerceIn(0f, 1f)
    val growthScale: Float
        get() = (stage.baseScale + levelProgress * 0.06f).coerceAtMost(1.18f)
}

object SwaraPetStore {
    private const val PREF_NAME = "swara_pets_v2"
    private const val LEGACY_PREF = "swara_pets_v1"
    private val stateRef: MutableState<SwaraPetProfile?> = mutableStateOf(null)
    val activeRoomState: MutableState<Int> = mutableIntStateOf(0)
    val showOnLyricsState: MutableState<Boolean> = mutableStateOf(true)

    fun setActiveRoom(context: Context, room: Int) {
        val clamped = room.coerceIn(0, 3)
        activeRoomState.value = clamped
        prefs(context).edit().putInt("active_room", clamped).apply()
    }

    fun setShowOnLyrics(context: Context, show: Boolean) {
        showOnLyricsState.value = show
        prefs(context).edit().putBoolean("show_on_lyrics", show).apply()
    }

    fun syncRoomAndLyricsPrefs(context: Context) {
        val p = prefs(context)
        activeRoomState.value = p.getInt("active_room", 0).coerceIn(0, 3)
        showOnLyricsState.value = p.getBoolean("show_on_lyrics", true)
    }
    private var lastSongIdTracked: String? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun load(context: Context): SwaraPetProfile {
        stateRef.value?.let { return it }
        val p = prefs(context)
        val today = runCatching { LocalDate.now().toString() }.getOrDefault("")

        // Seamless one-time migration from v1 if user already adopted a pet
        if (!p.contains("adopted")) {
            val legacy = context.applicationContext.getSharedPreferences(LEGACY_PREF, Context.MODE_PRIVATE)
            if (legacy.getBoolean("adopted", false)) {
                val migrated = SwaraPetProfile(
                    adopted = true,
                    species = SwaraPetSpecies.fromId(legacy.getString("species", "mochi")),
                    name = legacy.getString("name", "Mochio").orEmpty().ifBlank { "Mochio" },
                    totalXp = (legacy.getInt("feed_count", 0) * 20).coerceAtLeast(0),
                    todayListeningSeconds = 0,
                    todaySongsCount = 0,
                    streakDays = legacy.getInt("streak_days", 1).coerceAtLeast(1),
                    lastActiveDate = legacy.getString("last_date", today).orEmpty(),
                    outfit = SwaraPetOutfit.HEADPHONES,
                )
                return persist(context, migrated)
            }
        }

        val lastDate = p.getString("last_date", "").orEmpty()
        var streak = p.getInt("streak_days", 1).coerceAtLeast(1)
        var todaySeconds = p.getInt("today_seconds", 0).coerceAtLeast(0)
        var todaySongs = p.getInt("today_songs", 0).coerceAtLeast(0)
        val adopted = p.getBoolean("adopted", false)

        if (adopted && today.isNotBlank() && lastDate != today) {
            val yesterday = runCatching { LocalDate.now().minusDays(1).toString() }.getOrDefault("")
            streak = if (lastDate == yesterday) streak + 1 else 1
            todaySeconds = 0
            todaySongs = 0
            p.edit()
                .putString("last_date", today)
                .putInt("streak_days", streak)
                .putInt("today_seconds", 0)
                .putInt("today_songs", 0)
                .apply()
        }

        val profile = SwaraPetProfile(
            adopted = adopted,
            species = SwaraPetSpecies.fromId(p.getString("species", "mochi")),
            name = p.getString("name", "Mochio").orEmpty().ifBlank { "Mochio" },
            totalXp = p.getInt("total_xp", 0).coerceAtLeast(0),
            todayListeningSeconds = todaySeconds,
            todaySongsCount = todaySongs,
            streakDays = streak,
            lastActiveDate = today,
            outfit = SwaraPetOutfit.fromId(p.getString("outfit", "headphones")),
        )
        stateRef.value = profile
        return profile
    }

    private fun persist(context: Context, profile: SwaraPetProfile): SwaraPetProfile {
        prefs(context).edit()
            .putBoolean("adopted", profile.adopted)
            .putString("species", profile.species.id)
            .putString("name", profile.name)
            .putInt("total_xp", profile.totalXp)
            .putInt("today_seconds", profile.todayListeningSeconds)
            .putInt("today_songs", profile.todaySongsCount)
            .putInt("streak_days", profile.streakDays)
            .putString("last_date", profile.lastActiveDate)
            .putString("outfit", profile.outfit.id)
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
                totalXp = 20,
                todayListeningSeconds = 0,
                todaySongsCount = 0,
                streakDays = 1,
                lastActiveDate = today,
                outfit = SwaraPetOutfit.HEADPHONES,
            ),
        )
    }

    /**
     * Automatically grows pet from genuine music listening with a daily cap (20 mins/day = 120 XP/day).
     * Eliminates manual spam-feeding!
     */
    fun recordListeningTick(context: Context, deltaSeconds: Int, currentSongId: String?): SwaraPetProfile {
        val cur = load(context)
        if (!cur.adopted || deltaSeconds <= 0) return cur
        val songIncrement = if (!currentSongId.isNullOrBlank() && currentSongId != lastSongIdTracked) {
            lastSongIdTracked = currentSongId
            1
        } else 0

        val prevCapped = cur.todayListeningSeconds.coerceAtMost(SwaraPetProfile.DAILY_TARGET_SECONDS)
        val nextSeconds = (cur.todayListeningSeconds + deltaSeconds).coerceAtMost(SwaraPetProfile.DAILY_TARGET_SECONDS * 2)
        val nextCapped = nextSeconds.coerceAtMost(SwaraPetProfile.DAILY_TARGET_SECONDS)

        // Earn 1 XP per 10 seconds of daily listening (max 120 XP/day)
        val xpDelta = (nextCapped / 10) - (prevCapped / 10)
        val nextSongs = (cur.todaySongsCount + songIncrement).coerceAtMost(99)
        if (xpDelta == 0 && songIncrement == 0 && nextSeconds == cur.todayListeningSeconds) return cur

        return persist(
            context,
            cur.copy(
                totalXp = cur.totalXp + xpDelta.coerceAtLeast(0),
                todayListeningSeconds = nextSeconds,
                todaySongsCount = nextSongs,
            ),
        )
    }

    fun rename(context: Context, newName: String): SwaraPetProfile {
        val cur = load(context)
        val clean = newName.trim().take(18).ifBlank { cur.species.defaultName }
        return persist(context, cur.copy(name = clean))
    }

    fun equipOutfit(context: Context, outfit: SwaraPetOutfit): SwaraPetProfile {
        val cur = load(context)
        if (cur.level < outfit.unlockLevel) return cur
        return persist(context, cur.copy(outfit = outfit))
    }

    fun changeSpecies(context: Context, species: SwaraPetSpecies): SwaraPetProfile {
        val cur = load(context)
        return persist(context, cur.copy(species = species))
    }

    @Composable
    fun rememberProfile(): SwaraPetProfile {
        val context = LocalContext.current
        LaunchedEffect(context) { syncRoomAndLyricsPrefs(context) }
        if (stateRef.value == null) load(context)
        return stateRef.value ?: load(context)
    }
}

/**
 * Animated Canvas Swara Pet v2.0 with:
 * - Warm singing/bouncing mode when playing music
 * - Cute chilly/sleepy wrapped-blanket state when user hasn't listened yet today
 * - Unlockable Outfit / Accessories rendering (Headphones, Beanie, Scarf, Star Glasses, Crown)
 */

enum class SwaraPetMood {
    CALM,
    SAD,
    UPBEAT,
    PARTY_DISCO,
    SLEEPING,
}

fun inferSwaraPetMood(title: String?, artist: String?, isPlaying: Boolean): SwaraPetMood {
    if (!isPlaying) {
        val hour = runCatching { java.time.LocalTime.now().hour }.getOrDefault(14)
        return if (hour >= 22 || hour < 6) SwaraPetMood.SLEEPING else SwaraPetMood.CALM
    }
    val text = "${title.orEmpty()} ${artist.orEmpty()}".lowercase()
    val partyKeywords = listOf(
        "dj ", "remix", "disco", "party", "dance", "club", "edm", "rave", "house", "techno",
        "blackpink", "bts", "twice", "newjeans", "aespa", "stray kids", "seventeen", "ive",
        "le sserafim", "jung kook", "jungkook", "lisa", "jennie", "itzy", "exo", "nct",
        "k-pop", "kpop", "funkot", "jedag", "bass", "bounce", "upbeat", "hype", "dynamite", "butter"
    )
    if (partyKeywords.any { text.contains(it) }) return SwaraPetMood.PARTY_DISCO

    val sadKeywords = listOf(
        "sad", "cry", "tears", "hurt", "heartbreak", "broken", "alone", "lonely", "goodbye",
        "miss you", "sorry", "pain", "galau", "sedih", "pilu", "rindu", "pergi", "luka",
        "hampa", "kecewa", "sisa rasa", "tak ingin usai", "komang", "sial", "runtuh",
        "acoustic", "ballad", "slowed", "reverb", "perfect", "glimpse of us", "all too well"
    )
    if (sadKeywords.any { text.contains(it) }) return SwaraPetMood.SAD

    return SwaraPetMood.UPBEAT
}

@Composable
fun SwaraPetAvatar(
    species: SwaraPetSpecies,
    stage: SwaraPetStage,
    growthScale: Float,
    isPlaying: Boolean,
    isHappy: Boolean = false,
    isChilly: Boolean = false,
    outfit: SwaraPetOutfit = SwaraPetOutfit.HEADPHONES,
    mood: SwaraPetMood = if (isPlaying) SwaraPetMood.UPBEAT else SwaraPetMood.CALM,
    interactive: Boolean = false,
    size: Dp = 76.dp,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "swaraPetLife2")
    val bobPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 1050 else if (isChilly) 3200 else 2300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "petBob",
    )
    val shiverPhase by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 120, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "petShiver",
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
    LaunchedEffect(isHappy) {
        if (isHappy) {
            jumpOffset.animateTo(-14f, spring(dampingRatio = 0.45f, stiffness = 520f))
            jumpOffset.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 360f))
        }
    }

    val animatedGrowth by animateFloatAsState(
        targetValue = growthScale,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 260f),
        label = "petGrowthScale",
    )

    var petBurstCount by remember { mutableIntStateOf(0) }
    val petHeartAnim = remember { Animatable(0f) }
    LaunchedEffect(petBurstCount) {
        if (petBurstCount > 0) {
            petHeartAnim.snapTo(0f)
            petHeartAnim.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        }
    }
    LaunchedEffect(petBurstCount) {
        if (petBurstCount > 0) {
            jumpOffset.animateTo(-12f, spring(dampingRatio = 0.45f, stiffness = 560f))
            jumpOffset.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 360f))
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .then(
                if (interactive) {
                    Modifier
                        .pointerInput(Unit) {
                            var acc = 0f
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                acc += dragAmount.getDistance()
                                if (acc >= 26f) {
                                    acc = 0f
                                    petBurstCount++
                                }
                            }
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { petBurstCount++ }
                } else Modifier
            ),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val amp = when {
                        mood == SwaraPetMood.PARTY_DISCO -> 7.2f
                        isPlaying && mood == SwaraPetMood.SAD -> 2.4f
                        isPlaying -> 5.5f
                        mood == SwaraPetMood.SLEEPING -> 1.2f
                        isChilly -> 1.5f
                        else -> 3.0f
                    }
                    val bobY = sin(bobPhase) * amp
                    translationY = bobY + jumpOffset.value
                    translationX = when {
                        isChilly && !isPlaying -> shiverPhase * 1.9f
                        mood == SwaraPetMood.PARTY_DISCO -> sin(bobPhase * 0.5f) * 2.5f
                        else -> 0f
                    }
                    val breathe = 1f + sin(bobPhase) * (if (mood == SwaraPetMood.PARTY_DISCO) 0.06f else if (isPlaying) 0.045f else 0.02f)
                    scaleX = animatedGrowth * (2f - breathe)
                    scaleY = animatedGrowth * breathe
                },
        ) {
        val cx = this.size.width / 2f
        val cy = this.size.height * 0.56f
        val r = this.size.minDimension * 0.30f

        // Swara Pets 3.0: Party/Disco spotlight beams behind Pet for DJ/K-Pop/Dance tracks
        if (mood == SwaraPetMood.PARTY_DISCO && isPlaying) {
            val beam1X = cx + sin(bobPhase) * (this.size.width * 0.28f)
            val beam2X = cx - sin(bobPhase + 1.4f) * (this.size.width * 0.28f)
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFEC4899).copy(alpha = 0.52f), Color.Transparent),
                    start = Offset(beam1X, 0f),
                    end = Offset(cx, cy + r),
                ),
                start = Offset(beam1X, 0f),
                end = Offset(cx, cy + r),
                strokeWidth = r * 0.85f,
                cap = StrokeCap.Round,
            )
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.48f), Color.Transparent),
                    start = Offset(beam2X, 0f),
                    end = Offset(cx, cy + r),
                ),
                start = Offset(beam2X, 0f),
                end = Offset(cx, cy + r),
                strokeWidth = r * 0.85f,
                cap = StrokeCap.Round,
            )
        }

        // Soft ambient glow (adapts to chilly / sad / disco mood)
        val glowCol = when {
            isChilly && !isPlaying -> Color(0xFF93C5FD)
            mood == SwaraPetMood.SAD -> Color(0xFF60A5FA)
            mood == SwaraPetMood.PARTY_DISCO -> Color(0xFFF472B6)
            else -> species.glowColor
        }
        drawCircle(
            brush = Brush.radialGradient(
                0f to glowCol.copy(alpha = if (isPlaying) 0.42f else 0.24f),
                1f to Color.Transparent,
                center = Offset(cx, cy),
                radius = r * 1.85f,
            ),
            radius = r * 1.85f,
            center = Offset(cx, cy),
        )

        // Ground shadow
        drawOval(
            color = Color.Black.copy(alpha = 0.14f),
            topLeft = Offset(cx - r * 0.65f, cy + r * 0.92f),
            size = Size(r * 1.3f, r * 0.26f),
        )

        // Body
        val bodyBrush = Brush.verticalGradient(
            0f to species.secondaryColor,
            0.55f to species.primaryColor,
            1f to species.glowColor,
            startY = cy - r,
            endY = cy + r,
        )
        drawCircle(brush = bodyBrush, radius = r, center = Offset(cx, cy))

        // Specular top gloss on body
        drawOval(
            color = Color.White.copy(alpha = 0.35f),
            topLeft = Offset(cx - r * 0.48f, cy - r * 0.78f),
            size = Size(r * 0.55f, r * 0.26f),
        )

        // Species antennas / ears
        when (species) {
            SwaraPetSpecies.MOCHI -> {
                val antL = Offset(cx - r * 0.34f, cy - r * 1.18f)
                val antR = Offset(cx + r * 0.34f, cy - r * 1.18f)
                drawLine(species.primaryColor, Offset(cx - r * 0.22f, cy - r * 0.85f), antL, strokeWidth = r * 0.11f, cap = StrokeCap.Round)
                drawLine(species.primaryColor, Offset(cx + r * 0.22f, cy - r * 0.85f), antR, strokeWidth = r * 0.11f, cap = StrokeCap.Round)
                drawCircle(species.glowColor, radius = r * 0.12f, center = antL)
                drawCircle(species.glowColor, radius = r * 0.12f, center = antR)
            }
            SwaraPetSpecies.LUMI -> {
                drawCircle(species.secondaryColor, radius = r * 0.34f, center = Offset(cx - r * 0.72f, cy + r * 0.12f))
                drawCircle(species.secondaryColor, radius = r * 0.34f, center = Offset(cx + r * 0.72f, cy + r * 0.12f))
            }
            SwaraPetSpecies.ECHO -> {
                val earL = Path().apply {
                    moveTo(cx - r * 0.65f, cy - r * 0.55f)
                    lineTo(cx - r * 0.85f, cy - r * 1.15f)
                    lineTo(cx - r * 0.25f, cy - r * 0.85f)
                    close()
                }
                val earR = Path().apply {
                    moveTo(cx + r * 0.65f, cy - r * 0.55f)
                    lineTo(cx + r * 0.85f, cy - r * 1.15f)
                    lineTo(cx + r * 0.25f, cy - r * 0.85f)
                    close()
                }
                drawPath(earL, species.primaryColor)
                drawPath(earR, species.primaryColor)
            }
        }

        // Chilly cozy blanket overlay when user hasn't listened yet today
        if (isChilly && !isPlaying) {
            drawRoundRect(
                color = Color(0xFFFDE68A).copy(alpha = 0.88f),
                topLeft = Offset(cx - r * 0.96f, cy + r * 0.18f),
                size = Size(r * 1.92f, r * 0.82f),
                cornerRadius = CornerRadius(r * 0.35f, r * 0.35f),
            )
        }

        // Eyes & Mouth
        val eyeY = cy - r * 0.06f
        val eyeOffsetX = r * 0.32f
        val eyeColor = Color(0xFF1F1624)
        if (isBlinking || (isChilly && !isPlaying)) {
            drawLine(eyeColor, Offset(cx - eyeOffsetX - r * 0.12f, eyeY), Offset(cx - eyeOffsetX + r * 0.12f, eyeY), strokeWidth = r * 0.09f, cap = StrokeCap.Round)
            drawLine(eyeColor, Offset(cx + eyeOffsetX - r * 0.12f, eyeY), Offset(cx + eyeOffsetX + r * 0.12f, eyeY), strokeWidth = r * 0.09f, cap = StrokeCap.Round)
        } else {
            drawCircle(eyeColor, radius = r * 0.12f, center = Offset(cx - eyeOffsetX, eyeY))
            drawCircle(eyeColor, radius = r * 0.12f, center = Offset(cx + eyeOffsetX, eyeY))
            drawCircle(Color.White, radius = r * 0.045f, center = Offset(cx - eyeOffsetX - r * 0.04f, eyeY - r * 0.04f))
            drawCircle(Color.White, radius = r * 0.045f, center = Offset(cx + eyeOffsetX - r * 0.04f, eyeY - r * 0.04f))
        }

        // Cheeks
        drawOval(Color(0xFFFF6B8B).copy(alpha = 0.38f), Offset(cx - r * 0.62f, cy + r * 0.08f), Size(r * 0.24f, r * 0.14f))
        drawOval(Color(0xFFFF6B8B).copy(alpha = 0.38f), Offset(cx + r * 0.38f, cy + r * 0.08f), Size(r * 0.24f, r * 0.14f))

        // Mouth
        val mouthPath = Path().apply {
            if (isChilly && !isPlaying) {
                moveTo(cx - r * 0.12f, cy + r * 0.18f)
                quadraticTo(cx, cy + r * 0.10f, cx + r * 0.12f, cy + r * 0.18f)
            } else {
                moveTo(cx - r * 0.16f, cy + r * 0.12f)
                quadraticTo(cx, cy + r * 0.28f, cx + r * 0.16f, cy + r * 0.12f)
            }
        }
        drawPath(mouthPath, color = eyeColor, style = Stroke(width = r * 0.08f, cap = StrokeCap.Round))

        // Outfit & Accessories
        when (outfit) {
            SwaraPetOutfit.HEADPHONES -> {
                drawArc(
                    color = Color(0xFF334155),
                    startAngle = 190f,
                    sweepAngle = 160f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 1.06f, cy - r * 1.08f),
                    size = Size(r * 2.12f, r * 2.0f),
                    style = Stroke(width = r * 0.14f, cap = StrokeCap.Round),
                )
                drawRoundRect(Color(0xFF1E293B), Offset(cx - r * 1.18f, cy - r * 0.22f), Size(r * 0.26f, r * 0.50f), CornerRadius(r * 0.12f, r * 0.12f))
                drawRoundRect(Color(0xFF1E293B), Offset(cx + r * 0.92f, cy - r * 0.22f), Size(r * 0.26f, r * 0.50f), CornerRadius(r * 0.12f, r * 0.12f))
            }
            SwaraPetOutfit.BEANIE -> {
                drawArc(
                    color = Color(0xFFE11D48),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(cx - r * 0.85f, cy - r * 1.25f),
                    size = Size(r * 1.70f, r * 1.1f),
                )
                drawCircle(Color(0xFFFDA4AF), radius = r * 0.18f, center = Offset(cx, cy - r * 1.28f))
            }
            SwaraPetOutfit.SCARF -> {
                drawRoundRect(
                    color = Color(0xFFF59E0B),
                    topLeft = Offset(cx - r * 0.85f, cy + r * 0.42f),
                    size = Size(r * 1.70f, r * 0.28f),
                    cornerRadius = CornerRadius(r * 0.14f, r * 0.14f),
                )
            }
            SwaraPetOutfit.STAR_GLASSES -> {
                drawCircle(Color(0xFFFACC15), radius = r * 0.24f, center = Offset(cx - eyeOffsetX, eyeY), style = Stroke(width = r * 0.08f))
                drawCircle(Color(0xFFFACC15), radius = r * 0.24f, center = Offset(cx + eyeOffsetX, eyeY), style = Stroke(width = r * 0.08f))
                drawLine(Color(0xFFFACC15), Offset(cx - r * 0.08f, eyeY), Offset(cx + r * 0.08f, eyeY), strokeWidth = r * 0.07f)
            }
            SwaraPetOutfit.CROWN -> {
                val crown = Path().apply {
                    moveTo(cx - r * 0.42f, cy - r * 0.88f)
                    lineTo(cx - r * 0.48f, cy - r * 1.32f)
                    lineTo(cx - r * 0.18f, cy - r * 1.06f)
                    lineTo(cx, cy - r * 1.40f)
                    lineTo(cx + r * 0.18f, cy - r * 1.06f)
                    lineTo(cx + r * 0.48f, cy - r * 1.32f)
                    lineTo(cx + r * 0.42f, cy - r * 0.88f)
                    close()
                }
                drawPath(crown, Color(0xFFFACC15))
            }
            SwaraPetOutfit.NONE -> Unit
        }

        // Music notes when playing
        if (isPlaying) {
            val yFloat = cy - r * 0.9f - notePhase * r * 0.7f
            val xFloat = cx + r * 0.85f + sin(notePhase * 2f * PI).toFloat() * r * 0.2f
            drawCircle(
                color = species.glowColor.copy(alpha = (1f - notePhase).coerceIn(0f, 1f)),
                radius = r * 0.11f,
                center = Offset(xFloat, yFloat),
            )
            drawLine(
                color = species.glowColor.copy(alpha = (1f - notePhase).coerceIn(0f, 1f)),
                start = Offset(xFloat + r * 0.09f, yFloat),
                end = Offset(xFloat + r * 0.09f, yFloat - r * 0.34f),
                strokeWidth = r * 0.06f,
                cap = StrokeCap.Round,
            )
        }
    }

        // Swara Pets 3.0: Sleep mode Zzz floating badge
        if (mood == SwaraPetMood.SLEEPING && !isPlaying) {
            Text(
                text = "Zzz",
                color = Color(0xFF93C5FD),
                fontSize = (size.value * 0.16f).coerceIn(8f, 14f).sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .graphicsLayer {
                        translationY = -sin(bobPhase) * 3f
                        alpha = 0.7f + 0.3f * sin(bobPhase)
                    },
            )
        }
        // Swara Pets 3.0: Floating heart particles on petting/rubbing
        if (petBurstCount > 0 && petHeartAnim.value < 0.99f) {
            val p = petHeartAnim.value
            val heartAlpha = (1f - p).coerceIn(0f, 1f)
            Text(
                text = "♥",
                color = Color(0xFFFF4D8D).copy(alpha = heartAlpha),
                fontSize = (size.value * 0.24f).coerceIn(11f, 20f).sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        translationY = -(p * size.value * 0.45f)
                        translationX = sin(p * 6f) * 8f
                        scaleX = 0.8f + p * 0.45f
                        scaleY = 0.8f + p * 0.45f
                    },
            )
            Text(
                text = "♥",
                color = Color(0xFFFF85B3).copy(alpha = heartAlpha * 0.85f),
                fontSize = (size.value * 0.18f).coerceIn(9f, 15f).sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .graphicsLayer {
                        translationY = -(p * size.value * 0.36f)
                        translationX = -sin(p * 5f) * 6f
                    },
            )
        }
    }
}

/**
 * Compact Home Card for Swara Pets 2.0:
 * NO manual "Makan" spam button — displays live listening progress, warmth/chilly state, & streak!
 */
@Composable
fun SwaraPetHomeCard(
    isPlaying: Boolean,
    compact: Boolean = true,
    onOpenCare: () -> Unit,
    onOpenAdopt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (hidden) = rememberPreference(HideSwaraPetKey, defaultValue = false)
    if (hidden) return

    val profile = SwaraPetStore.rememberProfile()
    val isLight = SwaraThemeState.isLight
    val cardBg = if (isLight) Color.White else Color(0xFF13141A)
    val cardBorder = if (isLight) Color(0xFFE2E6F0) else Color.White.copy(alpha = 0.09f)
    val textPrimary = if (isLight) Color(0xFF101218) else Color.White
    val textSecondary = if (isLight) Color(0xFF5A6070) else Color(0xFFA1A1A6)

    if (!profile.adopted) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                .clickable(onClick = onOpenAdopt)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            SwaraPetAvatar(
                species = SwaraPetSpecies.MOCHI,
                stage = SwaraPetStage.BABY,
                growthScale = 0.85f,
                isPlaying = isPlaying,
                size = 52.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text("Adopsi Swara Pet", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = textPrimary)
                Text("Tumbuh otomatis saat kamu dengar musik", fontFamily = InterFontFamily, fontSize = 12.sp, color = textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isLight) Color(0xFF101218) else Color.White)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text("Pilih", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (isLight) Color.White else Color.Black)
            }
        }
        return
    }

    val tint = if (profile.isChilly && !isPlaying) Color(0xFF60A5FA) else profile.species.primaryColor
    if (compact) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.horizontalGradient(
                        0f to tint.copy(alpha = if (isLight) 0.14f else 0.16f),
                        1f to cardBg,
                    ),
                )
                .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                .clickable(onClick = onOpenCare)
                .padding(horizontal = 14.dp, vertical = 11.dp),
        ) {
            val miniRoom = SwaraPetStore.activeRoomState.value
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .border(1.dp, tint.copy(alpha = 0.28f), CircleShape),
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    when (miniRoom) {
                        0 -> {
                            drawRect(Brush.verticalGradient(0f to if (isLight) Color(0xFFFFF7ED) else Color(0xFF1D1A28), 1f to if (isLight) Color(0xFFE5C9A8) else Color(0xFF211B18)))
                            drawOval(tint.copy(alpha = 0.28f), topLeft = Offset(size.width * 0.14f, size.height * 0.72f), size = Size(size.width * 0.72f, size.height * 0.22f))
                        }
                        1 -> {
                            drawRect(Brush.verticalGradient(0f to if (isLight) Color(0xFFEEF2FF) else Color(0xFF0E122B), 1f to if (isLight) Color(0xFFC7D2FE) else Color(0xFF1D2246)))
                            drawCircle(Color(0xFFFDE68A).copy(alpha = 0.85f), radius = size.minDimension * 0.11f, center = Offset(size.width * 0.74f, size.height * 0.26f))
                        }
                        2 -> {
                            drawRect(Brush.verticalGradient(0f to if (isLight) Color(0xFFE0F2FE) else Color(0xFF0C1E2C), 0.65f to if (isLight) Color(0xFFDCFCE7) else Color(0xFF102A22), 1f to if (isLight) Color(0xFF86EFAC) else Color(0xFF143526)))
                            drawCircle(Color(0xFFFACC15).copy(alpha = 0.72f), radius = size.minDimension * 0.12f, center = Offset(size.width * 0.26f, size.height * 0.24f))
                        }
                        else -> {
                            drawRect(Brush.verticalGradient(0f to if (isLight) Color(0xFF311B4F) else Color(0xFF160B26), 1f to if (isLight) Color(0xFF1F1233) else Color(0xFF090512)))
                            drawCircle(Color(0xFFEC4899).copy(alpha = 0.34f), radius = size.minDimension * 0.38f, center = Offset(size.width * 0.5f, size.height * 0.42f))
                        }
                    }
                }
                SwaraPetAvatar(
                    species = profile.species,
                    stage = profile.stage,
                    growthScale = profile.growthScale,
                    isPlaying = isPlaying,
                    isChilly = profile.isChilly,
                    outfit = profile.outfit,
                    size = 50.dp,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(profile.name, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(tint.copy(alpha = 0.22f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text("Lv.${profile.level} • 🔥 ${profile.streakDays}h", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp, color = textPrimary)
                    }
                }
                Text(
                    text = if (profile.isChilly && !isPlaying) "Putar musik hari ini agar ${profile.name} hangat" else "Dengar ${profile.todayMinutes}/20 mnt hari ini",
                    fontFamily = InterFontFamily,
                    fontSize = 11.5.sp,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(if (isLight) Color(0xFFE5E7EB) else Color.White.copy(alpha = 0.12f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(profile.dailyProgress.coerceAtLeast(0.04f))
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(tint),
                    )
                }
            }
        }
    } else {
        // Tablet Bento 3rd Column Card
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = modifier
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        0f to tint.copy(alpha = if (isLight) 0.16f else 0.18f),
                        1f to cardBg,
                    ),
                )
                .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                .clickable(onClick = onOpenCare)
                .padding(14.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Swara Pets", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = textSecondary)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.22f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text("Lv.${profile.level} · 🔥${profile.streakDays}h", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.5.sp, color = textPrimary)
                }
            }
            SwaraPetAvatar(
                species = profile.species,
                stage = profile.stage,
                growthScale = profile.growthScale,
                isPlaying = isPlaying,
                isChilly = profile.isChilly,
                outfit = profile.outfit,
                size = 86.dp,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(profile.name, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = textPrimary)
                Text(
                    text = if (profile.isChilly && !isPlaying) "Kedinginan · Putar musik!" else "Dengar ${profile.todayMinutes}/20 mnt",
                    fontFamily = InterFontFamily,
                    fontSize = 11.5.sp,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(if (isLight) Color(0xFFE5E7EB) else Color.White.copy(alpha = 0.12f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(profile.dailyProgress.coerceAtLeast(0.05f))
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(tint),
                    )
                }
            }
        }
    }
}

/**
 * Swara Pets 3.0: Mini-Pet perched directly on top of the Mini-Player's album cover (Phone & Tablet).
 */
@Composable
fun SwaraMiniPlayerPetBadge(
    isPlaying: Boolean,
    songTitle: String? = null,
    songArtist: String? = null,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val (hidden) = rememberPreference(HideSwaraPetKey, defaultValue = false)
    val profile = SwaraPetStore.rememberProfile()
    if (hidden || !profile.adopted) return

    val mood = remember(songTitle, songArtist, isPlaying) {
        inferSwaraPetMood(songTitle, songArtist, isPlaying)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(32.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        SwaraPetAvatar(
            species = profile.species,
            stage = profile.stage,
            growthScale = 0.82f,
            isPlaying = isPlaying,
            isChilly = profile.isChilly,
            outfit = profile.outfit,
            mood = mood,
            interactive = true,
            size = 30.dp,
        )
    }
}

/**
 * Swara Pets 3.0: Animated Mini-Pet sitting directly above the song title (left-aligned)
 * in both Portrait and Landscape/Tablet Player modes, with live mood reactions & petting hearts.
 */
@Composable
fun SwaraPlayerMiniPetOverlay(
    isPlaying: Boolean,
    songTitle: String? = null,
    songArtist: String? = null,
    alignment: Alignment.Horizontal = Alignment.Start,
    modifier: Modifier = Modifier,
) {
    val (hidden) = rememberPreference(HideSwaraPetKey, defaultValue = false)
    val (showOnPlayer) = rememberPreference(ShowPetOnPlayerKey, defaultValue = true)
    val profile = SwaraPetStore.rememberProfile()
    if (hidden || !showOnPlayer || !profile.adopted) return

    val mood = remember(songTitle, songArtist, isPlaying) {
        inferSwaraPetMood(songTitle, songArtist, isPlaying)
    }
    Row(
        horizontalArrangement = if (alignment == Alignment.CenterHorizontally) Arrangement.Center else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        SwaraPetAvatar(
            species = profile.species,
            stage = profile.stage,
            growthScale = 0.84f,
            isPlaying = isPlaying,
            isChilly = profile.isChilly,
            outfit = profile.outfit,
            mood = mood,
            interactive = true,
            size = 38.dp,
        )
    }
}

/**
 * Full-Screen Swara Pets 2.0 Sanctuary (replaces old small popup dialog).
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
    val bg = if (isLight) Color(0xFFF6F7FB) else Color(0xFF0A0B10)
    val cardBg = if (isLight) Color.White else Color(0xFF141620)
    val cardBorder = if (isLight) Color(0xFFE3E7F0) else Color.White.copy(alpha = 0.09f)
    val textPrimary = if (isLight) Color(0xFF101218) else Color.White
    val textSecondary = if (isLight) Color(0xFF5A6070) else Color(0xFFA1A1A6)

    var happyPulse by remember { mutableStateOf(false) }
    var editingName by remember { mutableStateOf(false) }
    var draftName by remember(profile.name) { mutableStateOf(profile.name) }
    var showMenu by remember { mutableStateOf(false) }
    val (showOnPlayer, setShowOnPlayer) = rememberPreference(ShowPetOnPlayerKey, defaultValue = true)
    val (_, setHidePet) = rememberPreference(HideSwaraPetKey, defaultValue = false)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bg)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Header: Back + Streak Counter + Menu ...
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(cardBg)
                            .border(1.dp, cardBorder, CircleShape)
                            .clickable(onClick = onDismiss),
                    ) {
                        Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Kembali", tint = textPrimary, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFFF6B35).copy(alpha = 0.18f))
                            .border(1.dp, Color(0xFFFF6B35).copy(alpha = 0.45f), CircleShape)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = "🔥 ${profile.streakDays} Hari Runtunan",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isLight) Color(0xFFC2410C) else Color(0xFFFFB088),
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(cardBg)
                            .border(1.dp, cardBorder, CircleShape)
                            .clickable { showMenu = !showMenu },
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Menu", tint = textPrimary, modifier = Modifier.size(20.dp))
                    }
                }

                // Inline Quick Menu (...)
                AnimatedVisibility(visible = showMenu) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    editingName = true
                                    showMenu = false
                                }
                                .padding(vertical = 6.dp),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = textPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Ubah Nama Pet", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = textPrimary)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { setShowOnPlayer(!showOnPlayer) }
                                .padding(vertical = 6.dp),
                        ) {
                            Text("Tampilkan Mini-Pet di Pemutar", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = textPrimary, modifier = Modifier.weight(1f))
                            AppSwitch(checked = showOnPlayer, onCheckedChange = setShowOnPlayer)
                        }
                        val showOnLyrics = SwaraPetStore.showOnLyricsState.value
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { SwaraPetStore.setShowOnLyrics(context, !showOnLyrics) }
                                .padding(vertical = 6.dp),
                        ) {
                            Text("Tampilkan di Lirik", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = textPrimary, modifier = Modifier.weight(1f))
                            AppSwitch(checked = showOnLyrics, onCheckedChange = { SwaraPetStore.setShowOnLyrics(context, it) })
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Swara Pet-ku ${profile.name} sudah Level ${profile.level} dengan ${profile.streakDays} hari runtunan musik di Swara! 🎵🔥 https://swaraapp.my.id")
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(shareIntent, "Bagikan Swara Pet")) }
                                    showMenu = false
                                }
                                .padding(vertical = 6.dp),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = textPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Bagikan ke Story / Sosmed", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = textPrimary)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    setHidePet(true)
                                    onDismiss()
                                }
                                .padding(vertical = 6.dp),
                        ) {
                            Text("Sembunyikan Swara Pet", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color(0xFFEF4444))
                        }
                    }
                }

                // Swara Pets 4.0: 4 Swipeable Rooms (Ruang Tamu, Kamar Tidur, Taman, Panggung) — NO top pills!
                val sanctuaryRooms = listOf("Ruang Tamu", "Kamar Tidur", "Taman", "Panggung")
                val activeRoom = SwaraPetStore.activeRoomState.value

                // Pet Stage Hero with custom illustrated 4-room backdrop & horizontal swipe
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .border(1.dp, cardBorder, RoundedCornerShape(28.dp))
                        .pointerInput(activeRoom) {
                            var swipeAcc = 0f
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (swipeAcc < -55f) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        SwaraPetStore.setActiveRoom(context, (activeRoom + 1) % sanctuaryRooms.size)
                                    } else if (swipeAcc > 55f) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        SwaraPetStore.setActiveRoom(context, (activeRoom + sanctuaryRooms.size - 1) % sanctuaryRooms.size)
                                    }
                                    swipeAcc = 0f
                                },
                                onHorizontalDrag = { _, dragAmount -> swipeAcc += dragAmount },
                            )
                        },
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        when (activeRoom) {
                            0 -> { // Ruang Tamu: sofa, karpet, jendela hangat & tanaman hias
                                drawRect(
                                    Brush.verticalGradient(
                                        0f to if (isLight) Color(0xFFFFF7ED) else Color(0xFF1D1A28),
                                        0.68f to if (isLight) Color(0xFFFEF3C7) else Color(0xFF151320),
                                        1f to if (isLight) Color(0xFFE5C9A8) else Color(0xFF211B18),
                                    ),
                                )
                                // Window frame
                                drawRoundRect(
                                    color = (if (isLight) Color(0xFFBAE6FD) else Color(0xFF2E3A59)).copy(alpha = 0.65f),
                                    topLeft = Offset(size.width * 0.70f, size.height * 0.10f),
                                    size = Size(size.width * 0.22f, size.height * 0.28f),
                                    cornerRadius = CornerRadius(14f, 14f),
                                )
                                // Sofa silhouette
                                drawRoundRect(
                                    color = (if (isLight) Color(0xFFD97706) else Color(0xFF4C3A6B)).copy(alpha = 0.34f),
                                    topLeft = Offset(size.width * 0.12f, size.height * 0.56f),
                                    size = Size(size.width * 0.76f, size.height * 0.20f),
                                    cornerRadius = CornerRadius(24f, 24f),
                                )
                                // Cozy rug
                                drawOval(
                                    color = profile.species.primaryColor.copy(alpha = 0.26f),
                                    topLeft = Offset(size.width * 0.14f, size.height * 0.74f),
                                    size = Size(size.width * 0.72f, size.height * 0.20f),
                                )
                                // Potted plant left
                                drawRoundRect(
                                    color = Color(0xFFB45309).copy(alpha = 0.55f),
                                    topLeft = Offset(size.width * 0.06f, size.height * 0.68f),
                                    size = Size(size.width * 0.08f, size.height * 0.11f),
                                    cornerRadius = CornerRadius(8f, 8f),
                                )
                                drawCircle(
                                    color = Color(0xFF22C55E).copy(alpha = 0.55f),
                                    radius = size.minDimension * 0.065f,
                                    center = Offset(size.width * 0.10f, size.height * 0.63f),
                                )
                            }
                            1 -> { // Kamar Tidur: kasur nyaman, bantal, lampu tidur hangat & jendela bulan bintang
                                drawRect(
                                    Brush.verticalGradient(
                                        0f to if (isLight) Color(0xFFEEF2FF) else Color(0xFF0E122B),
                                        0.68f to if (isLight) Color(0xFFE0E7FF) else Color(0xFF161B3A),
                                        1f to if (isLight) Color(0xFFC7D2FE) else Color(0xFF1D2246),
                                    ),
                                )
                                // Night window + crescent moon
                                drawRoundRect(
                                    color = Color(0xFF1E293B).copy(alpha = if (isLight) 0.35f else 0.75f),
                                    topLeft = Offset(size.width * 0.70f, size.height * 0.10f),
                                    size = Size(size.width * 0.22f, size.height * 0.28f),
                                    cornerRadius = CornerRadius(14f, 14f),
                                )
                                drawCircle(
                                    color = Color(0xFFFDE68A).copy(alpha = 0.85f),
                                    radius = size.minDimension * 0.055f,
                                    center = Offset(size.width * 0.82f, size.height * 0.20f),
                                )
                                // Bedside warm lamp glow
                                drawCircle(
                                    color = Color(0xFFFBBF24).copy(alpha = 0.22f),
                                    radius = size.minDimension * 0.16f,
                                    center = Offset(size.width * 0.18f, size.height * 0.44f),
                                )
                                drawRoundRect(
                                    color = Color(0xFFF59E0B).copy(alpha = 0.75f),
                                    topLeft = Offset(size.width * 0.13f, size.height * 0.40f),
                                    size = Size(size.width * 0.10f, size.height * 0.09f),
                                    cornerRadius = CornerRadius(10f, 10f),
                                )
                                // Cozy Bed + Pillow + Blanket
                                drawRoundRect(
                                    color = Color(0xFF78350F).copy(alpha = 0.55f),
                                    topLeft = Offset(size.width * 0.12f, size.height * 0.62f),
                                    size = Size(size.width * 0.76f, size.height * 0.24f),
                                    cornerRadius = CornerRadius(22f, 22f),
                                )
                                drawRoundRect(
                                    color = Color.White.copy(alpha = if (isLight) 0.85f else 0.35f),
                                    topLeft = Offset(size.width * 0.18f, size.height * 0.65f),
                                    size = Size(size.width * 0.22f, size.height * 0.10f),
                                    cornerRadius = CornerRadius(14f, 14f),
                                )
                                drawRoundRect(
                                    color = profile.species.glowColor.copy(alpha = 0.38f),
                                    topLeft = Offset(size.width * 0.34f, size.height * 0.66f),
                                    size = Size(size.width * 0.50f, size.height * 0.18f),
                                    cornerRadius = CornerRadius(18f, 18f),
                                )
                            }
                            2 -> { // Taman: langit cerah, matahari, bukit rumput, pohon & bunga
                                drawRect(
                                    Brush.verticalGradient(
                                        0f to if (isLight) Color(0xFF7DD3FC) else Color(0xFF0C2336),
                                        0.58f to if (isLight) Color(0xFFE0F2FE) else Color(0xFF10314A),
                                        1f to if (isLight) Color(0xFFBBF7D0) else Color(0xFF0D2E22),
                                    ),
                                )
                                drawCircle(
                                    color = Color(0xFFFDE047).copy(alpha = if (isLight) 0.88f else 0.62f),
                                    radius = size.minDimension * 0.085f,
                                    center = Offset(size.width * 0.18f, size.height * 0.16f),
                                )
                                // Tree trunk + canopy
                                drawRoundRect(
                                    color = Color(0xFF92400E).copy(alpha = 0.65f),
                                    topLeft = Offset(size.width * 0.83f, size.height * 0.52f),
                                    size = Size(size.width * 0.05f, size.height * 0.22f),
                                    cornerRadius = CornerRadius(6f, 6f),
                                )
                                drawCircle(
                                    color = (if (isLight) Color(0xFF16A34A) else Color(0xFF15803D)).copy(alpha = 0.68f),
                                    radius = size.minDimension * 0.13f,
                                    center = Offset(size.width * 0.86f, size.height * 0.44f),
                                )
                                // Rolling hills
                                drawOval(
                                    color = (if (isLight) Color(0xFF4ADE80) else Color(0xFF15803D)).copy(alpha = 0.55f),
                                    topLeft = Offset(-size.width * 0.1f, size.height * 0.66f),
                                    size = Size(size.width * 0.75f, size.height * 0.45f),
                                )
                                drawOval(
                                    color = (if (isLight) Color(0xFF22C55E) else Color(0xFF166534)).copy(alpha = 0.62f),
                                    topLeft = Offset(size.width * 0.35f, size.height * 0.70f),
                                    size = Size(size.width * 0.80f, size.height * 0.45f),
                                )
                                // Small flowers
                                listOf(0.20f to 0.82f, 0.32f to 0.86f, 0.74f to 0.83f).forEach { (fx, fy) ->
                                    drawCircle(
                                        color = Color(0xFFF472B6).copy(alpha = 0.85f),
                                        radius = 5f,
                                        center = Offset(size.width * fx, size.height * fy),
                                    )
                                }
                            }
                            else -> { // Panggung (Konser): panggung kayu, lampu sorot warna-warni & speaker!
                                drawRect(
                                    Brush.verticalGradient(
                                        0f to Color(0xFF120B29),
                                        0.62f to Color(0xFF231147),
                                        1f to Color(0xFF3B1D38),
                                    ),
                                )
                                // Concert spotlights
                                drawCircle(
                                    color = Color(0xFFF472B6).copy(alpha = 0.22f),
                                    radius = size.minDimension * 0.30f,
                                    center = Offset(size.width * 0.24f, size.height * 0.22f),
                                )
                                drawCircle(
                                    color = Color(0xFF38BDF8).copy(alpha = 0.22f),
                                    radius = size.minDimension * 0.30f,
                                    center = Offset(size.width * 0.76f, size.height * 0.22f),
                                )
                                drawCircle(
                                    color = Color(0xFFFACC15).copy(alpha = 0.18f),
                                    radius = size.minDimension * 0.26f,
                                    center = Offset(size.width * 0.50f, size.height * 0.18f),
                                )
                                // Stage deck floor
                                drawOval(
                                    color = Color(0xFF92400E).copy(alpha = 0.58f),
                                    topLeft = Offset(size.width * 0.06f, size.height * 0.70f),
                                    size = Size(size.width * 0.88f, size.height * 0.26f),
                                )
                                // Left & Right Speakers
                                drawRoundRect(
                                    color = Color(0xFF1E293B).copy(alpha = 0.85f),
                                    topLeft = Offset(size.width * 0.06f, size.height * 0.48f),
                                    size = Size(size.width * 0.12f, size.height * 0.26f),
                                    cornerRadius = CornerRadius(10f, 10f),
                                )
                                drawRoundRect(
                                    color = Color(0xFF1E293B).copy(alpha = 0.85f),
                                    topLeft = Offset(size.width * 0.82f, size.height * 0.48f),
                                    size = Size(size.width * 0.12f, size.height * 0.26f),
                                    cornerRadius = CornerRadius(10f, 10f),
                                )
                            }
                        }
                    }
                    // Subtle room badge & swipe dot indicators at top-right / bottom-center
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.28f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "${sanctuaryRooms[activeRoom]} · Geser ⇄",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp,
                            color = Color.White.copy(alpha = 0.90f),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp),
                    ) {
                        sanctuaryRooms.indices.forEach { idx ->
                            Box(
                                modifier = Modifier
                                    .size(if (idx == activeRoom) 8.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (idx == activeRoom) Color.White
                                        else Color.White.copy(alpha = 0.35f)
                                    ),
                            )
                        }
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                    ) {
                    if (editingName) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BasicTextField(
                                value = draftName,
                                onValueChange = { if (it.length <= 18) draftName = it },
                                singleLine = true,
                                textStyle = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = textPrimary, textAlign = TextAlign.Center),
                                cursorBrush = SolidColor(profile.species.glowColor),
                                modifier = Modifier
                                    .widthIn(min = 120.dp, max = 200.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isLight) Color(0xFFF1F5F9) else Color.White.copy(alpha = 0.08f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(profile.species.glowColor)
                                    .clickable {
                                        SwaraPetStore.rename(context, draftName)
                                        editingName = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text("Simpan", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.clickable { editingName = true },
                        ) {
                            Text(profile.name, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = textPrimary)
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit Nama", tint = textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text("Level ${profile.level} • ${profile.stage.label}", fontFamily = InterFontFamily, fontSize = 13.sp, color = textSecondary)
                    Spacer(Modifier.height(10.dp))
                    var isCrying by remember { mutableStateOf(false) }
                    var heartBurstTick by remember { mutableIntStateOf(0) }
                    val heartRise = remember { Animatable(0f) }
                    LaunchedEffect(heartBurstTick) {
                        if (heartBurstTick > 0) {
                            heartRise.snapTo(0f)
                            heartRise.animateTo(1f, tween(durationMillis = 850))
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(154.dp)
                            .pointerInput("petTapCry") {
                                detectTapGestures(
                                    onTap = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        happyPulse = false
                                        isCrying = true
                                        scope.launch {
                                            delay(1400)
                                            isCrying = false
                                        }
                                    },
                                )
                            }
                            .pointerInput("petRubHappy") {
                                var rubAcc = 0f
                                detectDragGestures(
                                    onDragEnd = { rubAcc = 0f },
                                    onDragCancel = { rubAcc = 0f },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        rubAcc += kotlin.math.hypot(dragAmount.x, dragAmount.y)
                                        if (rubAcc >= 22f) {
                                            rubAcc = 0f
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            isCrying = false
                                            happyPulse = true
                                            heartBurstTick += 1
                                            scope.launch {
                                                delay(900)
                                                happyPulse = false
                                            }
                                        }
                                    },
                                )
                            },
                    ) {
                        SwaraPetAvatar(
                            species = profile.species,
                            stage = profile.stage,
                            growthScale = profile.growthScale,
                            isPlaying = isPlaying,
                            isHappy = happyPulse,
                            isChilly = profile.isChilly,
                            outfit = profile.outfit,
                            mood = if (isCrying) SwaraPetMood.SAD else if (isPlaying) SwaraPetMood.UPBEAT else SwaraPetMood.CALM,
                            interactive = true,
                            size = 136.dp,
                        )
                        if (isCrying) {
                            Text(
                                text = "😢",
                                fontSize = 24.sp,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 8.dp, end = 14.dp),
                            )
                        }
                        if (heartBurstTick > 0 && heartRise.value < 0.98f) {
                            val p = heartRise.value
                            val a = (1f - p).coerceIn(0f, 1f)
                            Text(
                                text = "♥",
                                fontSize = 20.sp,
                                color = Color(0xFFFF4D8D).copy(alpha = a),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .offset(x = (-18).dp, y = (18f - p * 38f).dp),
                            )
                            Text(
                                text = "♥",
                                fontSize = 16.sp,
                                color = Color(0xFFFB7185).copy(alpha = a),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .offset(x = 20.dp, y = (24f - p * 44f).dp),
                            )
                        }
                    }
                    if (profile.isChilly && !isPlaying) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFFF97316).copy(alpha = 0.16f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = "🎵 Putar musik hari ini agar ${profile.name} tetap hangat & tumbuh!",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                color = if (isLight) Color(0xFF9A3412) else Color(0xFFFDBA74),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Target Dengar Harian", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = textPrimary)
                                Text("${profile.todayMinutes}/20 mnt", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = profile.species.glowColor)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isLight) Color(0xFFE5E7EB) else Color.White.copy(alpha = 0.10f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(profile.dailyProgress.coerceAtLeast(0.03f))
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(profile.species.glowColor),
                                )
                            }
                        }
                    }
                    }
                }

                // Perjalanan Pertumbuhan (Lv.1 - Lv.10)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Perjalanan Pertumbuhan", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = textPrimary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (lv in 1..SwaraPetProfile.MAX_LEVEL) {
                            val reached = profile.level >= lv
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (reached) profile.species.glowColor.copy(alpha = 0.22f) else Color.Transparent)
                                    .border(1.dp, if (reached) profile.species.glowColor else cardBorder, CircleShape)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "Lv.$lv",
                                    fontFamily = InterFontFamily,
                                    fontWeight = if (profile.level == lv) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = if (reached) textPrimary else textSecondary,
                                )
                            }
                        }
                    }
                }

                // Aksesoris & Outfit
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Aksesoris & Outfit", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = textPrimary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SwaraPetOutfit.entries.forEach { outfit ->
                            val unlocked = profile.level >= outfit.unlockLevel
                            val equipped = profile.outfit == outfit
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(86.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (equipped) profile.species.glowColor.copy(alpha = 0.18f) else Color.Transparent)
                                    .border(1.dp, if (equipped) profile.species.glowColor else cardBorder, RoundedCornerShape(16.dp))
                                    .clickable(enabled = unlocked) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        SwaraPetStore.equipOutfit(context, outfit)
                                    }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(46.dp)) {
                                    SwaraPetAvatar(
                                        species = profile.species,
                                        stage = profile.stage,
                                        growthScale = 0.85f,
                                        isPlaying = false,
                                        isChilly = false,
                                        outfit = outfit,
                                        interactive = false,
                                        size = 44.dp,
                                    )
                                    if (!unlocked) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(if (isLight) Color.White else Color(0xFF141620)),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = textSecondary,
                                                modifier = Modifier.size(12.dp),
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(outfit.label, fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = if (unlocked) textPrimary else textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (unlocked) (if (equipped) "Dipakai" else "Pakai") else "Lv.${outfit.unlockLevel}", fontFamily = InterFontFamily, fontSize = 10.sp, color = textSecondary)
                            }
                        }
                    }
                }

                // Misi Dengar Harian
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Misi Dengar Harian", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = textPrimary)
                    MissionRow("Dengarkan musik 5 menit", "${profile.todayMinutes.coerceAtMost(5)}/5 mnt", profile.todayMinutes >= 5, textPrimary, textSecondary, profile.species.glowColor)
                    MissionRow("Putar 3 lagu berbeda", "${profile.todaySongsCount.coerceAtMost(3)}/3 lagu", profile.todaySongsCount >= 3, textPrimary, textSecondary, profile.species.glowColor)
                    MissionRow("Capai target hangat 20 menit", "${profile.todayMinutes}/20 mnt", profile.todayMinutes >= 20, textPrimary, textSecondary, profile.species.glowColor)
                }

                // Lencana Runtunan
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Lencana Runtunan", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = textPrimary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf(3, 10, 30, 100, 200).forEach { days ->
                            val earned = profile.streakDays >= days
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(if (earned) Color(0xFFFF6B35).copy(alpha = 0.20f) else Color.Transparent)
                                        .border(1.2.dp, if (earned) Color(0xFFFF6B35) else cardBorder, CircleShape),
                                ) {
                                    Text(if (earned) "🔥" else "🔒", fontSize = 18.sp)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("${days}h", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = if (earned) textPrimary else textSecondary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun MissionRow(
    title: String,
    progress: String,
    done: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    accent: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, fontFamily = InterFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.5.sp, color = textPrimary, modifier = Modifier.weight(1f))
        Text(
            text = if (done) "Selesai ✓" else progress,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = if (done) accent else textSecondary,
        )
    }
}

/**
 * First-time Pet Adoption Dialog (3 Species + Custom Name).
 */
@Composable
fun SwaraPetAdoptionDialog(
    onDismiss: () -> Unit,
    onAdopted: () -> Unit,
) {
    val context = LocalContext.current
    val isLight = SwaraThemeState.isLight
    val cardBg = if (isLight) Color.White else Color(0xFF141620)
    val cardBorder = if (isLight) Color(0xFFE3E7F0) else Color.White.copy(alpha = 0.12f)
    val textPrimary = if (isLight) Color(0xFF101218) else Color.White
    val textSecondary = if (isLight) Color(0xFF5A6070) else Color(0xFFA1A1A6)

    var selected by remember { mutableStateOf(SwaraPetSpecies.MOCHI) }
    var petName by remember { mutableStateOf(SwaraPetSpecies.MOCHI.defaultName) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(28.dp))
                .padding(20.dp),
        ) {
            Text("Pilih Swara Pet-mu", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = textPrimary)
            Text("Pet akan tumbuh dan membuka outfit baru otomatis setiap hari saat kamu mendengarkan musik.", fontFamily = InterFontFamily, fontSize = 12.5.sp, color = textSecondary, textAlign = TextAlign.Center)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SwaraPetSpecies.entries.forEach { sp ->
                    val active = selected == sp
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (active) sp.primaryColor.copy(alpha = 0.18f) else Color.Transparent)
                            .border(1.2.dp, if (active) sp.glowColor else cardBorder, RoundedCornerShape(18.dp))
                            .clickable {
                                selected = sp
                                petName = sp.defaultName
                            }
                            .padding(vertical = 10.dp),
                    ) {
                        SwaraPetAvatar(species = sp, stage = SwaraPetStage.BABY, growthScale = 0.86f, isPlaying = active, size = 58.dp)
                        Text(sp.defaultName, fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = textPrimary)
                    }
                }
            }

            BasicTextField(
                value = petName,
                onValueChange = { if (it.length <= 18) petName = it },
                singleLine = true,
                textStyle = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = textPrimary, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(selected.glowColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isLight) Color(0xFFF3F4F8) else Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(selected.glowColor)
                    .clickable {
                        SwaraPetStore.adopt(context, selected, petName)
                        onAdopted()
                    },
            ) {
                Text("Adopsi ${petName.ifBlank { selected.defaultName }}", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = Color.White)
            }
        }
    }
}


/**
 * Swara Pets 4.0: Mini-Pet bouncing smoothly on the Lyrics screen when "Tampilkan di Lirik" is ON.
 */
@Composable
fun SwaraLyricsBouncingPet(
    isPlaying: Boolean,
    songTitle: String?,
    songArtist: String?,
    modifier: Modifier = Modifier,
) {
    val (hidden) = rememberPreference(HideSwaraPetKey, defaultValue = false)
    val showOnLyrics = SwaraPetStore.showOnLyricsState.value
    val profile = SwaraPetStore.rememberProfile()
    if (hidden || !showOnLyrics || !profile.adopted) return

    val mood = remember(songTitle, songArtist, isPlaying) {
        inferSwaraPetMood(songTitle, songArtist, isPlaying)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier,
    ) {
        SwaraPetAvatar(
            species = profile.species,
            stage = profile.stage,
            growthScale = 0.92f,
            isPlaying = isPlaying,
            outfit = profile.outfit,
            mood = mood,
            size = 38.dp,
        )
    }
}
