// RecapStory.kt — Swara v2.2.1
//
// Full BitChord Replay adaptation for Swara Wrap (Monthly & Yearly, Bilingual ID / EN):
// - Centered vertical 9:16 Story frame on wide/tablet screens (> 520.dp) over pure black backdrop.
// - Top-left header: "<Bulan> <2-digit year>" (e.g. "Desember 26" / "December 26").
// - Top-right header: Swara logo + "Swara" + Mute/Unmute + Close.
// - Fast audio pre-buffer loading screen ("Menyiapkan kilas balikmu...") so Slide 1 music plays at 0ms lag.
// - 10 kinetic slides driven by real ListeningStats: Intro (tilted CoverWall + confetti), Total Minutes,
//   Biggest Day (calendar heatmap), Peak Hour (24-tick radial clock + persona), Top Artist, Top Song
//   (3D mystery '?' flip), Top 5 Artists, Top 5 Songs, Exploration, and Final 2-Column Summary.
// - Circular Share (↑) button at bottom-right of EVERY slide opening frosted-glass "Bagikan Wrap" sheet.

package com.swara.music.ui.screens.recap

import android.graphics.drawable.ColorDrawable
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.swara.music.LocalDatabase
import com.swara.music.LocalPlayerConnection
import com.swara.music.R
import com.swara.music.ui.component.TopToaster
import com.swara.music.ui.haptics.SwaraHaptic
import com.swara.music.ui.haptics.rememberSwaraHaptics
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.ui.utils.resize
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

internal val DateLong: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
internal val StoryDark = Color(0xFF0A0A0D)
internal val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private const val SLIDE_DURATION_MS = 8_600f

@Immutable
internal class RecapStoryData(
    val stats: ListeningStats,
    val monthProgress: Int,
    val username: String,
    val photo: Any?,
    val cardNumber: String,
    val joinedText: String,
    val joinedDate: LocalDate,
    val allTimeMs: Long,
) {
    val name: String get() = username.trim().ifEmpty { "Swara" }
    val monthName: String get() = stats.range.label
    val artists: List<RecapArtist> = stats.topArtists.take(10)
    val songs: List<RecapSong> = stats.topSongs
    val heroArtist: RecapArtist? = artists.firstOrNull()
    val heroSong: RecapSong? = songs.firstOrNull()
    val favouriteDay: Int = stats.weekdayMs.indices.maxByOrNull { stats.weekdayMs[it] } ?: 0
    val favouriteDayMs: Long = stats.weekdayMs.getOrElse(favouriteDay) { 0L }
    val runnerUpMs: Long = stats.weekdayMs.filterIndexed { i, _ -> i != favouriteDay }.maxOrNull() ?: 0L
}

@Immutable
internal class RecapAnchors(
    val expandedCard: Rect,
    val headerCard: Rect,
    val headerHeight: Float,
    val topInset: Float,
)

private enum class ReplaySlide {
    INTRO,
    MINUTES,
    BIGGEST_DAY,
    PEAK_HOUR,
    TOP_GENRES,
    TOP_ARTIST,
    TOP5_ARTISTS,
    TOP_SONG,
    TOP5_SONGS,
    TOP5_ALBUMS,
    EXPLORED,
    SUMMARY,
    OUTRO,
}

private data class SlidePalette(
    val accent: Color,
    val gradient: List<Color>,
)

private fun paletteFor(slide: ReplaySlide): SlidePalette = when (slide) {
    ReplaySlide.INTRO -> SlidePalette(
        accent = Color(0xFFFF8A5B),
        gradient = listOf(Color(0xFF5B21B6), Color(0xFF9D174D), Color(0xFF1E1B4B)),
    )
    ReplaySlide.MINUTES -> SlidePalette(
        accent = Color(0xFF38BDF8),
        gradient = listOf(Color(0xFF0369A1), Color(0xFF1D4ED8), Color(0xFF0F172A)),
    )
    ReplaySlide.BIGGEST_DAY -> SlidePalette(
        accent = Color(0xFF34D399),
        gradient = listOf(Color(0xFF047857), Color(0xFF0F766E), Color(0xFF062822)),
    )
    ReplaySlide.PEAK_HOUR -> SlidePalette(
        accent = Color(0xFFC084FC),
        gradient = listOf(Color(0xFF4C1D95), Color(0xFF701A75), Color(0xFF170D2E)),
    )
    ReplaySlide.TOP_GENRES -> SlidePalette(
        accent = Color(0xFF2DD4BF),
        gradient = listOf(Color(0xFF0F766E), Color(0xFF1E3A8A), Color(0xFF0B192C)),
    )
    ReplaySlide.TOP_ARTIST -> SlidePalette(
        accent = Color(0xFFFB7185),
        gradient = listOf(Color(0xFFBE123C), Color(0xFF7E22CE), Color(0xFF1F0D1B)),
    )
    ReplaySlide.TOP_SONG -> SlidePalette(
        accent = Color(0xFFFBBF24),
        gradient = listOf(Color(0xFFB45309), Color(0xFF9A3412), Color(0xFF231308)),
    )
    ReplaySlide.TOP5_ARTISTS -> SlidePalette(
        accent = Color(0xFF818CF8),
        gradient = listOf(Color(0xFF3730A3), Color(0xFF5B21B6), Color(0xFF13112B)),
    )
    ReplaySlide.TOP5_SONGS -> SlidePalette(
        accent = Color(0xFFF472B6),
        gradient = listOf(Color(0xFF9D174D), Color(0xFF6D28D9), Color(0xFF1E0D24)),
    )
    ReplaySlide.TOP5_ALBUMS -> SlidePalette(
        accent = Color(0xFFFB923C),
        gradient = listOf(Color(0xFFC2410C), Color(0xFF9F1239), Color(0xFF24100B)),
    )
    ReplaySlide.EXPLORED -> SlidePalette(
        accent = Color(0xFF38BDF8),
        gradient = listOf(Color(0xFF0284C7), Color(0xFF4338CA), Color(0xFF0D1830)),
    )
    ReplaySlide.OUTRO -> SlidePalette(
        accent = Color(0xFFFDA4AF),
        gradient = listOf(Color(0xFF7E22CE), Color(0xFFBE185D), Color(0xFF18102B)),
    )
    ReplaySlide.SUMMARY -> SlidePalette(
        accent = Color(0xFFFDE68A),
        gradient = listOf(Color(0xFF312E81), Color(0xFF6D28D9), Color(0xFF0F172A)),
    )
}

private fun isIndonesian(): Boolean {
    val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
    return lang == "id" || lang == "in"
}

private fun activeLocale(isId: Boolean): Locale =
    if (isId) Locale("id", "ID") else Locale.US

private fun localizedMonthName(month: Int, isId: Boolean): String {
    val idMonths = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember",
    )
    val enMonths = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )
    val idx = (month - 1).coerceIn(0, 11)
    return if (isId) idMonths[idx] else enMonths[idx]
}

private fun shortMonthName(month: Int, isId: Boolean): String {
    val idShort = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
    val enShort = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    return if (isId) idShort[(month - 1).coerceIn(0, 11)] else enShort[(month - 1).coerceIn(0, 11)]
}

private fun shortPeriodHeader(range: StatsRange, isId: Boolean): String {
    val yy = (range.year % 100).toString().padStart(2, '0')
    return when (range.kind) {
        StatsRange.Kind.Week -> if (isId) "Minggu Ini" else "This Week"
        StatsRange.Kind.Month -> "${localizedMonthName(range.month, isId)} $yy"
        StatsRange.Kind.Year -> "${range.year}"
        StatsRange.Kind.AllTime -> if (isId) "Sepanjang Waktu" else "All Time"
    }
}

private fun fullPeriodTitle(range: StatsRange, isId: Boolean): String {
    return when (range.kind) {
        StatsRange.Kind.Week -> if (isId) "Minggu Ini" else "This Week"
        StatsRange.Kind.Month -> "${localizedMonthName(range.month, isId)} ${range.year}"
        StatsRange.Kind.Year -> "${range.year}"
        StatsRange.Kind.AllTime -> if (isId) "Sepanjang Waktu" else "All Time"
    }
}

private fun formatPeakDateLabel(date: LocalDate, isId: Boolean): String {
    return if (isId) {
        "${date.dayOfMonth} ${localizedMonthName(date.monthValue, true)} ${date.year}"
    } else {
        "${localizedMonthName(date.monthValue, false)} ${date.dayOfMonth}, ${date.year}"
    }
}

private fun formatHourClock(hour: Int, isId: Boolean): String {
    val h = hour.coerceIn(0, 23)
    return if (isId) {
        "${h.toString().padStart(2, '0')}.00"
    } else {
        when {
            h == 0 -> "12 AM"
            h < 12 -> "$h AM"
            h == 12 -> "12 PM"
            else -> "${h - 12} PM"
        }
    }
}

private data class HourPersona(
    val badge: String,
    val description: String,
)

private fun personaForHour(hour: Int, isId: Boolean): HourPersona {
    val h = hour.coerceIn(0, 23)
    return when (h) {
        in 5..10 -> if (isId) {
            HourPersona("Early Bird • Pendengar Pagi", "Musik selalu menjadi penyemangat awal harimu.")
        } else {
            HourPersona("Early Bird", "Music kicks off your mornings before anything else.")
        }
        in 11..16 -> if (isId) {
            HourPersona("Daytime Flow • Fokus Siang", "Ritme siangmu selalu ditemani deretan lagu favorit.")
        } else {
            HourPersona("Daytime Listener", "Your midday focus runs on a steady soundtrack.")
        }
        in 17..21 -> if (isId) {
            HourPersona("Golden Hour • Penikmat Senja", "Sore hingga malam adalah waktu terbaikmu menikmati musik.")
        } else {
            HourPersona("Golden Hour", "Unwinding from dusk into evening is your prime time.")
        }
        else -> if (isId) {
            HourPersona("Night Owl • Pendengar Tengah Malam", "Dunia mulai tenang, dan telingamu justru paling hidup.")
        } else {
            HourPersona("Night Owl", "When the world goes quiet, your headphones come alive.")
        }
    }
}

private fun songForSlide(slide: ReplaySlide, data: RecapStoryData): String? {
    // Swara v2.7.3: Deterministic zero-duplicate track assignment across all Wrap slides
    val heroSongId = data.heroSong?.id?.takeIf { it.isNotBlank() }
    val poolSet = LinkedHashSet<String>()
    fun addPool(id: String?) {
        if (!id.isNullOrBlank()) poolSet.add(id)
    }
    data.songs.forEach { addPool(it.id) }
    data.artists.forEach { addPool(it.topSong?.id) }
    data.stats.newSongs.forEach { addPool(it.id) }
    addPool(data.stats.repeat?.song?.id)
    addPool(data.heroArtist?.topSong?.id)
    addPool(heroSongId)
    val pool: List<String> = poolSet.toList()
    if (pool.isEmpty()) return null
    val assigned = LinkedHashMap<ReplaySlide, String>()
    val used = HashSet<String>()
    fun claim(s: ReplaySlide, preferred: String?) {
        val pick = preferred?.takeIf { it.isNotBlank() && it !in used }
            ?: pool.firstOrNull { it !in used && (s == ReplaySlide.TOP_SONG || it != heroSongId) }
            ?: pool.firstOrNull { it !in used }
            ?: pool[s.ordinal.mod(pool.size)]
        assigned[s] = pick
        used.add(pick)
    }
    claim(ReplaySlide.TOP_SONG, heroSongId)
    claim(ReplaySlide.TOP_ARTIST, data.heroArtist?.topSong?.id ?: data.songs.firstOrNull { it.artists.any { a -> a.equals(data.heroArtist?.name, ignoreCase = true) } }?.id)
    claim(ReplaySlide.BIGGEST_DAY, data.stats.repeat?.song?.id?.takeIf { it != heroSongId })
    claim(ReplaySlide.EXPLORED, data.stats.newSongs.firstOrNull { it.id != heroSongId }?.id)
    claim(ReplaySlide.TOP5_ARTISTS, data.artists.getOrNull(1)?.topSong?.id?.takeIf { it != heroSongId })
    claim(ReplaySlide.TOP5_SONGS, data.songs.getOrNull(1)?.id?.takeIf { it != heroSongId })
    for (s in ReplaySlide.entries) {
        if (s !in assigned) claim(s, null)
    }
    return assigned[slide]
}

private fun fallbackShareKindFor(slide: ReplaySlide): WrapShareCardKind = when (slide) {
    ReplaySlide.TOP_ARTIST, ReplaySlide.TOP5_ARTISTS -> WrapShareCardKind.TOP5_ARTISTS
    ReplaySlide.TOP_SONG, ReplaySlide.TOP5_SONGS -> WrapShareCardKind.TOP5_SONGS
    else -> WrapShareCardKind.FINAL_SUMMARY
}

@Composable
private fun ReplayArtworkImage(
    url: String?,
    sizePx: Int = 540,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isStill = LocalReplayClock.current === ReplayStillClock
    val resolved = remember(url, sizePx) { url?.resize(sizePx, sizePx) }
    if (!resolved.isNullOrBlank()) {
        AsyncImage(
            model = remember(context, resolved, isStill) {
                ImageRequest.Builder(context)
                    .data(resolved)
                    .crossfade(!isStill)
                    .apply { if (isStill) allowHardware(false) }
                    .build()
            },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    }
}

/**
 * Full-screen BitChord Replay-adapted Swara Wrap dialog host.
 */
@Composable
internal fun RecapStoryHost(
    data: RecapStoryData,
    anchors: RecapAnchors,
    payload: String,
    caption: String,
    onCovered: () -> Unit,
    onReturned: () -> Unit,
    onClosed: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playerConnection = LocalPlayerConnection.current
    val haptics = rememberSwaraHaptics()
    val isId = remember { isIndonesian() }

    var genreShares by remember(data) { mutableStateOf<List<GenreShare>>(emptyList()) }
    LaunchedEffect(data) {
        genreShares = runCatching { RecapGenres.shares(context.applicationContext, data.artists).orEmpty() }
            .getOrDefault(emptyList())
    }

    val slides = remember(data, genreShares) {
        buildList {
            add(ReplaySlide.INTRO)
            add(ReplaySlide.MINUTES)
            if (data.stats.bucketMs.any { it > 0L } || data.stats.habits?.biggestDay != null) {
                add(ReplaySlide.BIGGEST_DAY)
            }
            if (data.stats.hourMs.any { it > 0L }) {
                add(ReplaySlide.PEAK_HOUR)
            }
            if (genreShares.isNotEmpty()) {
                add(ReplaySlide.TOP_GENRES)
            }
            if (data.heroArtist != null) add(ReplaySlide.TOP_ARTIST)
            if (data.artists.size >= 2) add(ReplaySlide.TOP5_ARTISTS)
            if (data.heroSong != null) add(ReplaySlide.TOP_SONG)
            if (data.songs.size >= 2) add(ReplaySlide.TOP5_SONGS)
            if (data.stats.topAlbums.isNotEmpty()) add(ReplaySlide.TOP5_ALBUMS)
            add(ReplaySlide.EXPLORED)
            add(ReplaySlide.SUMMARY)
        add(ReplaySlide.OUTRO)
        }
    }

    var preloading by remember { mutableStateOf(true) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var direction by remember { mutableIntStateOf(1) }
    var fingerHeld by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var sharingSlide by remember { mutableStateOf<ReplaySlide?>(null) }
    var elapsedMs by remember { mutableFloatStateOf(0f) }

    val isPaused = fingerHeld || sharingSlide != null
    val liveClock = remember { ReplaySlideClock { elapsedMs } }

    val snippetPlayer = remember { RecapSnippetPlayer(context.applicationContext, scope) }
    var wasMainPlaying by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onCovered()
        wasMainPlaying = playerConnection?.player?.isPlaying == true
        if (wasMainPlaying) {
            runCatching { playerConnection?.player?.pause() }
        }
        onDispose {
            snippetPlayer.release()
            if (wasMainPlaying) {
                runCatching { playerConnection?.player?.play() }
            }
            onReturned()
        }
    }

    // Fast Preload: resolve & pre-buffer top song stream to STATE_READY at chorus before Slide 1 opens
    LaunchedEffect(data, slides) {
        val started = System.currentTimeMillis()
        val candidateIds = buildList {
            slides.forEach { sl -> songForSlide(sl, data)?.let(::add) }
            data.heroSong?.id?.let(::add)
            data.heroArtist?.topSong?.id?.let(::add)
            data.stats.repeat?.song?.id?.let(::add)
            data.songs.take(6).forEach { add(it.id) }
        }.distinct()
        snippetPlayer.preload(candidateIds, maxWaitMs = 6_000L)
        val remain = 900L - (System.currentTimeMillis() - started)
        if (remain > 0L) delay(remain)
        preloading = false
    }

    // Sync hold/share pause state with audio engine instantaneously
    LaunchedEffect(isPaused) {
        snippetPlayer.setHeld(isPaused)
    }

    // Sync mute toggle smoothly without tearing down stream
    LaunchedEffect(muted) {
        snippetPlayer.setMuted(muted)
    }

    // Zero-lag slide audio playback + background priming of the upcoming slide
    LaunchedEffect(preloading, currentIndex) {
        if (preloading) return@LaunchedEffect
        val slide = slides.getOrNull(currentIndex) ?: return@LaunchedEffect
        val targetSong = songForSlide(slide, data)?.takeIf { it.isNotBlank() } ?: data.heroSong?.id
        if (!targetSong.isNullOrBlank()) {
            snippetPlayer.play(targetSong, fadeInMs = 320L)
        }
        val nextSlide = slides.getOrNull(currentIndex + 1)
        if (nextSlide != null) {
            snippetPlayer.primeNext(songForSlide(nextSlide, data))
        }
    }

    // Smooth 60/120fps SlideClock driving kinetic animations & story progress bar
    LaunchedEffect(preloading, currentIndex) {
        if (preloading) return@LaunchedEffect
        elapsedMs = 0f
        var lastFrame = -1L
        val slide = slides.getOrNull(currentIndex) ?: return@LaunchedEffect
        while (true) {
            val done = withFrameMillis { now ->
                if (lastFrame < 0L) {
                    lastFrame = now
                } else {
                    val dt = (now - lastFrame).coerceIn(0L, 64L)
                    lastFrame = now
                    if (!isPaused) {
                        elapsedMs += dt.toFloat()
                    }
                }
                // Swara v2.3.0: Manual tap-only navigation (never auto-skip slides)
                false
            }
            if (done) break
        }
    }

    val currentSlide = slides[currentIndex.coerceIn(0, slides.lastIndex)]
    val palette = remember(currentSlide) { paletteFor(currentSlide) }
    val periodShort = remember(data.stats.range, isId) { shortPeriodHeader(data.stats.range, isId) }
    val periodFull = remember(data.stats.range, isId) { fullPeriodTitle(data.stats.range, isId) }

    var isClosing by remember { mutableStateOf(false) }
    val exitScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isClosing) 0.88f else 1f,
        animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
        label = "recapExitScale",
    )
    val exitAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isClosing) 0f else 1f,
        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
        label = "recapExitAlpha",
    )
    LaunchedEffect(isClosing) {
        if (isClosing) {
            delay(215)
            onClosed()
        }
    }
    val requestSmoothClose = {
        if (!isClosing) {
            isClosing = true
        }
    }

    Dialog(
        onDismissRequest = {
            if (sharingSlide != null) {
                sharingSlide = null
            } else {
                requestSmoothClose()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.BLACK))
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }

        var dragAccum by remember { mutableFloatStateOf(0f) }

        // Pure black outer stage; wide/tablet screens (> 520.dp) frame the Story in a centered 9:16 vertical card
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = exitAlpha))
                .graphicsLayer {
                    scaleX = exitScale
                    scaleY = exitScale
                    alpha = exitAlpha
                },
        ) {
            val useTabletFrame = maxWidth > 520.dp
            val frameShape = RoundedCornerShape(if (useTabletFrame) 28.dp else 0.dp)

            val frameModifier = if (useTabletFrame) {
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxHeight(0.92f)
                    .aspectRatio(9f / 16f, matchHeightConstraintsFirst = true)
                    .shadow(32.dp, frameShape)
                    .clip(frameShape)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), frameShape)
            } else {
                Modifier.fillMaxSize()
            }

            val isSummarySlide = currentSlide == ReplaySlide.SUMMARY
            Box(
                modifier = frameModifier
                    .background(
                        if (isSummarySlide) Brush.verticalGradient(listOf(Color(0xFF0A121C), Color(0xFF071320)))
                        else Brush.verticalGradient(palette.gradient),
                    )
                    .pointerInput(sharingSlide) {
                        if (sharingSlide != null) return@pointerInput
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragAccum > 140f) requestSmoothClose()
                                dragAccum = 0f
                            },
                            onDragCancel = { dragAccum = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                if (dragAmount > 0f) dragAccum += dragAmount
                            },
                        )
                    }
                    .pointerInput(preloading, currentIndex, slides.size, sharingSlide) {
                        if (preloading || sharingSlide != null) return@pointerInput
                        detectTapGestures(
                            onPress = {
                                fingerHeld = true
                                tryAwaitRelease()
                                fingerHeld = false
                            },
                            onTap = { pos ->
                                val leftZone = size.width * 0.32f
                                if (pos.x < leftZone) {
                                    if (currentIndex > 0) {
                                        haptics.play(SwaraHaptic.Tap)
                                        direction = -1
                                        currentIndex--
                                    } else {
                                        elapsedMs = 0f
                                    }
                                } else {
                                    if (currentIndex < slides.lastIndex) {
                                        haptics.play(SwaraHaptic.Tap)
                                        direction = 1
                                        currentIndex++
                                    }
                                }
                            },
                        )
                    },
            ) {
                if (preloading) {
                    ReplayPreloadScreen(
                        periodFull = periodFull,
                        isId = isId,
                        accent = palette.accent,
                        onClose = requestSmoothClose,
                        applySystemInsets = !useTabletFrame,
                    )
                } else {
                    CompositionLocalProvider(LocalReplayClock provides liveClock) {
                        // Slide-level background artwork wall for Intro
                        if (currentSlide == ReplaySlide.INTRO) {
                            val coverUrls = remember(data) {
                                buildList {
                                    data.songs.mapNotNull { it.thumbnailUrl }.forEach(::add)
                                    data.artists.mapNotNull { it.thumbnailUrl }.forEach(::add)
                                }.distinct()
                            }
                            ReplayCoverWall(urls = coverUrls)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (!useTabletFrame) {
                                        Modifier.statusBarsPadding().navigationBarsPadding()
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                        ) {
                            // Top Segmented Progress Bars
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                val activeFill = if (currentSlide == ReplaySlide.OUTRO) {
                                    1f
                                } else {
                                    (elapsedMs / SLIDE_DURATION_MS).coerceIn(0f, 1f)
                                }
                                slides.indices.forEach { idx ->
                                    val fill = when {
                                        idx < currentIndex -> 1f
                                        idx == currentIndex -> activeFill
                                        else -> 0f
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.24f)),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(fill)
                                                .background(Color.White),
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            // Top Header Bar:
                            // Left: "<Bulan> <2-digit tahun>" (e.g. "Desember 26")
                            // Right: Swara logo + "Swara" + Mute/Unmute + Close (×)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = periodShort,
                                    color = Color.White,
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    letterSpacing = (-0.3).sp,
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(end = 2.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mochy_mark),
                                            contentDescription = "Swara",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Swara",
                                            color = Color.White,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            letterSpacing = (-0.2).sp,
                                        )
                                    }

                                    // Mute / Unmute button
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .clickable {
                                                haptics.play(SwaraHaptic.Tap)
                                                muted = !muted
                                            },
                                    ) {
                                        Icon(
                                            painter = painterResource(
                                                if (muted) R.drawable.volume_off else R.drawable.volume_up,
                                            ),
                                            contentDescription = if (muted) "Unmute" else "Mute",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }

                                    // Close (×) button
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .clickable {
                                                haptics.play(SwaraHaptic.Tap)
                                                requestSmoothClose()
                                            },
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.close),
                                            contentDescription = "Close",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }

                            // Active Kinetic Slide Body + Bottom-Right Share (↑) Button on EVERY Slide
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            ) {
                                AnimatedContent(
                                    targetState = currentSlide,
                                    transitionSpec = {
                                        val dir = direction
                                        (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { fullW -> dir * (fullW / 4) } +
                                            fadeIn(tween(240))) togetherWith
                                            (slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { fullW -> -dir * (fullW / 5) } +
                                                fadeOut(tween(180)))
                                    },
                                    label = "swaraReplaySlide",
                                    modifier = Modifier.fillMaxSize(),
                                ) { slide ->
                                    ReplaySlideDispatch(
                                        slide = slide,
                                        data = data,
                                        genreShares = genreShares,
                                        isId = isId,
                                        accent = paletteFor(slide).accent,
                                        paused = { isPaused },
                                        includeIntroWall = false,
                                    )
                                }

                                // Subtle manual-tap cue at bottom-left (v2.3.0: manual tap-only)
                                if (currentIndex < slides.lastIndex) {
                                    Text(
                                        text = if (isId) "Ketuk kanan untuk lanjut" else "Tap right for next",
                                        color = Color.White.copy(alpha = 0.52f),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.5.sp,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(bottom = 14.dp, start = 4.dp),
                                    )
                                }

                                // Share (↑) button at bottom-right of EVERY slide
                                RecapReplayShareButton(
                                    onClick = { sharingSlide = currentSlide },
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(bottom = 6.dp, end = 2.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Frosted-glass "Bagikan Wrap" Bottom Sheet over the story stage
            val activeShareSlide = sharingSlide ?: currentSlide
            val sharePalette = paletteFor(activeShareSlide)
            RecapReplayShareSheet(
                visible = sharingSlide != null,
                isId = isId,
                slideKey = activeShareSlide.name,
                periodHeader = periodShort,
                shareChooserTitle = periodFull,
                accentColor = sharePalette.accent,
                slideGradient = sharePalette.gradient,
                fallbackStats = data.stats,
                fallbackUserName = data.name,
                fallbackKind = fallbackShareKindFor(activeShareSlide),
                onDismiss = { sharingSlide = null },
            ) {
                ReplaySlideDispatch(
                    slide = activeShareSlide,
                    data = data,
                    genreShares = genreShares,
                    isId = isId,
                    accent = sharePalette.accent,
                    paused = { true },
                    includeIntroWall = true,
                )
            }
        }
    }
}

@Composable
private fun ReplayPreloadScreen(
    periodFull: String,
    isId: Boolean,
    accent: Color,
    onClose: () -> Unit,
    applySystemInsets: Boolean,
) {
    var localMs by remember { mutableFloatStateOf(0f) }
    val preloadClock = remember { ReplaySlideClock { localMs } }
    LaunchedEffect(Unit) {
        var prev = -1L
        while (true) {
            withFrameMillis { now ->
                if (prev >= 0L) localMs += (now - prev).coerceIn(0L, 64L)
                prev = now
            }
        }
    }

    CompositionLocalProvider(LocalReplayClock provides preloadClock) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (applySystemInsets) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
                .padding(20.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable(onClick = onClose),
            ) {
                Icon(
                    painter = painterResource(R.drawable.close),
                    contentDescription = "Close",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.align(Alignment.Center),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(148.dp),
                ) {
                    ReplayOrbitRings(
                        accent = accent,
                        progressFraction = 0.76f,
                        startMs = 0,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .replayBreathe(periodMs = 1_800f, scaleAmp = 0.06f, startAfterMs = 0),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mochy_mark),
                            contentDescription = "Swara",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                Text(
                    text = if (isId) "Menyiapkan kilas balikmu..." else "Building your wrap...",
                    color = Color.White,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = periodFull,
                    color = Color.White.copy(alpha = 0.60f),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun ReplaySlideDispatch(
    slide: ReplaySlide,
    data: RecapStoryData,
    genreShares: List<GenreShare>,
    isId: Boolean,
    accent: Color,
    paused: () -> Boolean,
    includeIntroWall: Boolean,
) {
    when (slide) {
        ReplaySlide.INTRO -> IntroSlide(data, isId, accent, paused, includeIntroWall)
        ReplaySlide.MINUTES -> MinutesSlide(data, isId, accent, paused)
        ReplaySlide.BIGGEST_DAY -> BiggestDaySlide(data, isId, accent, paused)
        ReplaySlide.PEAK_HOUR -> PeakHourSlide(data, isId, accent, paused)
        ReplaySlide.TOP_GENRES -> TopGenresSlide(genreShares, isId, accent, paused)
        ReplaySlide.TOP_ARTIST -> TopArtistSlide(data, isId, accent, paused)
        ReplaySlide.TOP5_ARTISTS -> Top5ArtistsSlide(data, isId, accent, paused)
        ReplaySlide.TOP_SONG -> TopSongSlide(data, isId, accent, paused)
        ReplaySlide.TOP5_SONGS -> Top5SongsSlide(data, isId, accent, paused)
        ReplaySlide.TOP5_ALBUMS -> Top5AlbumsSlide(data, isId, accent, paused)
        ReplaySlide.EXPLORED -> ExploredSlide(data, isId, accent, paused)
        ReplaySlide.SUMMARY -> SummarySlide(data, isId, accent, paused)
        ReplaySlide.OUTRO -> OutroSlide(data, isId, accent)
    }
}

// =================================================================================================
// 1. INTRO — Tilted CoverWall filmstrip + Period Slam + Confetti
// =================================================================================================
@Composable
private fun IntroSlide(
    data: RecapStoryData,
    isId: Boolean,
    accent: Color,
    paused: () -> Boolean,
    includeWall: Boolean,
) {
    ReplayHapticBeats(140, 320, accentAtMs = 460, paused = paused)
    val range = data.stats.range
    val monthOrLabel = when (range.kind) {
        StatsRange.Kind.Week -> if (isId) "Kilas Balik" else "Your Week"
        StatsRange.Kind.Month -> localizedMonthName(range.month, isId)
        StatsRange.Kind.Year -> if (isId) "Kilas Balik" else "Your Year"
        StatsRange.Kind.AllTime -> if (isId) "Kilas Balik" else "Your Journey"
    }
    val yearStr = when (range.kind) {
        StatsRange.Kind.Week -> if (isId) "Minggu Ini" else "This Week"
        StatsRange.Kind.Month -> "${range.year}"
        StatsRange.Kind.Year -> "${range.year}"
        StatsRange.Kind.AllTime -> if (isId) "Semua Waktu" else "All Time"
    }
    val yearFontSize = if (range.kind == StatsRange.Kind.Week || range.kind == StatsRange.Kind.AllTime) 40.sp else 62.sp
    val locale = activeLocale(isId)
    val nf = remember(locale) { NumberFormat.getIntegerInstance(locale) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (includeWall) {
            val coverUrls = remember(data) {
                buildList {
                    data.songs.mapNotNull { it.thumbnailUrl }.forEach(::add)
                    data.artists.mapNotNull { it.thumbnailUrl }.forEach(::add)
                }.distinct()
            }
            ReplayCoverWall(urls = coverUrls)
        }

        ReplayBurst(accent = accent, atMs = 420)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 28.dp),
        ) {
            Box(
                modifier = Modifier
                    .replayEnter(delayMs = 80, durationMs = 400)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.20f))
                    .border(1.dp, accent.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = if (isId) "Kilas Balik Musikmu" else "Your Listening Story",
                    color = Color.White,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                )
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = monthOrLabel,
                color = Color.White,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 40.sp,
                lineHeight = 44.sp,
                letterSpacing = (-1.2).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.replaySlam(atMs = 180, durationMs = 520, fromScale = 1.35f),
            )

            Text(
                text = yearStr,
                color = accent,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = yearFontSize,
                lineHeight = if (yearFontSize == 62.sp) 64.sp else 44.sp,
                letterSpacing = (-2.0).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .replaySlam(atMs = 340, durationMs = 560, fromScale = 1.55f)
                    .replayBreathe(startAfterMs = 950),
            )

            Spacer(Modifier.height(18.dp))

            ReplayKineticText(
                text = if (isId) {
                    "Setiap lagu yang menemani harimu sepanjang ${fullPeriodTitle(range, true)}."
                } else {
                    "Every track that shaped your ${fullPeriodTitle(range, false)}."
                },
                style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                ),
                color = Color.White.copy(alpha = 0.78f),
                startMs = 520,
                staggerMs = 48,
                modifier = Modifier.padding(horizontal = 12.dp),
            )

            Spacer(Modifier.height(26.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.replayEnter(delayMs = 780, durationMs = 440),
            ) {
                StatChip(
                    text = if (isId) {
                        "${nf.format(data.stats.plays)} putaran"
                    } else {
                        "${nf.format(data.stats.plays)} plays"
                    },
                )
                StatChip(
                    text = if (isId) {
                        "${nf.format(data.stats.songCount)} lagu"
                    } else {
                        "${nf.format(data.stats.songCount)} songs"
                    },
                )
            }
        }
    }
}

// =================================================================================================
// 2. TOTAL MINUTES — Circular Orbit Arcs + CountUp + Hours Equivalent
// =================================================================================================
@Composable
private fun MinutesSlide(
    data: RecapStoryData,
    isId: Boolean,
    accent: Color,
    paused: () -> Boolean,
) {
    ReplayHapticBeats(180, 460, 760, accentAtMs = 1_150, paused = paused)
    val totalMinutes = remember(data.stats.totalMs) { (data.stats.totalMs / 60_000L).coerceAtLeast(1L) }
    val hoursOneDec = remember(totalMinutes) {
        val h = totalMinutes / 60.0
        if (h >= 10.0) "${h.roundToLong()}" else String.format(activeLocale(isId), "%.1f", h)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ReplayBurst(accent = accent, atMs = 1_100, particleCount = 28)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 28.dp),
        ) {
            ReplayKineticText(
                text = if (isId) "Waktu yang kamu habiskan bersama musik" else "Time you spent immersed in music",
                style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                ),
                color = Color.White.copy(alpha = 0.76f),
                startMs = 80,
            )

            Spacer(Modifier.height(22.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(252.dp)
                    .replayBreathe(startAfterMs = 1_400),
            ) {
                ReplayOrbitRings(
                    accent = accent,
                    progressFraction = (totalMinutes.toFloat() / 3_000f).coerceIn(0.32f, 0.94f),
                    startMs = 160,
                    modifier = Modifier.fillMaxSize(),
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ReplayCountUp(
                        target = totalMinutes,
                        startMs = 240,
                        durationMs = 1_200,
                        locale = activeLocale(isId),
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = if (totalMinutes >= 100_000L) 38.sp else 48.sp,
                            letterSpacing = (-1.6).sp,
                        ),
                        color = Color.White,
                    )
                    Text(
                        text = if (isId) "menit" else "minutes",
                        color = accent,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.replayEnter(delayMs = 450),
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            Box(
                modifier = Modifier
                    .replayEnter(delayMs = 950, durationMs = 480)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.09f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Text(
                    text = if (isId) {
                        "Itu setara $hoursOneDec jam musik tanpa henti"
                    } else {
                        "That's $hoursOneDec hours of pure music"
                    },
                    color = Color.White,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// =================================================================================================
// 3. BIGGEST DAY — Calendar Dot/Heatmap Grid + Peak Date, Duration & Top Song
// =================================================================================================
@Composable
private fun BiggestDaySlide(
    data: RecapStoryData,
    isId: Boolean,
    accent: Color,
    paused: () -> Boolean,
) {
    ReplayHapticBeats(150, 520, accentAtMs = 760, paused = paused)
    val stats = data.stats
    val buckets = stats.bucketMs
    val maxBucketIdx = remember(buckets) {
        buckets.indices.maxByOrNull { buckets[it] } ?: 0
    }
    val peakDate = remember(stats) {
        stats.habits?.biggestDay ?: if (stats.range.kind == StatsRange.Kind.Month) {
            stats.range.start.plusDays(maxBucketIdx.toLong())
        } else {
            LocalDate.of(stats.range.year, (maxBucketIdx + 1).coerceIn(1, 12), 1)
        }
    }
    val peakHighlightIdx = remember(stats, peakDate, maxBucketIdx) {
        if (stats.range.kind == StatsRange.Kind.Month) {
            (peakDate.dayOfMonth - 1).coerceIn(0, (buckets.size - 1).coerceAtLeast(0))
        } else {
            (peakDate.monthValue - 1).coerceIn(0, (buckets.size - 1).coerceAtLeast(0))
        }
    }
    val peakMs = remember(stats, maxBucketIdx) {
        maxOf(
            stats.habits?.biggestDayMs ?: 0L,
            buckets.getOrElse(peakHighlightIdx) { 0L },
            buckets.getOrElse(maxBucketIdx) { 0L },
        )
    }
    val peakMinutes = (peakMs / 60_000L).coerceAtLeast(1L)
    val dateLabel = remember(peakDate, stats.range.kind, isId) {
        if (stats.range.kind == StatsRange.Kind.Month && stats.habits?.biggestDay == null) {
            formatPeakDateLabel(peakDate, isId)
        } else if (stats.habits?.biggestDay != null) {
            formatPeakDateLabel(peakDate, isId)
        } else {
            "${shortMonthName(peakDate.monthValue, isId)} ${stats.range.year}"
        }
    }
    val featuredSong = stats.repeat?.song ?: data.heroSong

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 24.dp),
    ) {
        Text(
            text = if (isId) "Hari terbesarmu" else "Your biggest day",
            color = accent,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.replayEnter(delayMs = 80),
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = dateLabel,
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 28.sp,
            letterSpacing = (-0.8).sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.replaySlam(atMs = 200, durationMs = 480, fromScale = 1.28f),
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = if (isId) {
                "$peakMinutes menit musik dalam satu hari"
            } else {
                "$peakMinutes minutes listened in a single day"
            },
            color = Color.White.copy(alpha = 0.74f),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            modifier = Modifier.replayEnter(delayMs = 360),
        )

        Spacer(Modifier.height(22.dp))

        // Animated Calendar Dot / Tile Heatmap
        CalendarHeatmapCard(
            range = stats.range,
            buckets = buckets,
            dayOfYearMs = stats.dayOfYearMs,
            peakDate = peakDate,
            peakIndex = peakHighlightIdx,
            accent = accent,
            isId = isId,
            modifier = Modifier
                .fillMaxWidth()
                .replayEnter(delayMs = 420, durationMs = 500),
        )

        if (featuredSong != null) {
            Spacer(Modifier.height(18.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .replayEnter(delayMs = 760, durationMs = 460)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.09f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                    .padding(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.10f)),
                ) {
                    ReplayArtworkImage(
                        url = featuredSong.thumbnailUrl,
                        sizePx = 220,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isId) "Lagu terpopuler" else "Most played track",
                        color = accent,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                    )
                    Text(
                        text = featuredSong.title,
                        color = Color.White,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = featuredSong.artistName,
                        color = Color.White.copy(alpha = 0.65f),
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarHeatmapCard(
    range: StatsRange,
    buckets: List<Long>,
    dayOfYearMs: Map<LocalDate, Long>,
    peakDate: LocalDate?,
    peakIndex: Int,
    accent: Color,
    isId: Boolean,
    modifier: Modifier = Modifier,
) {
    val clock = LocalReplayClock.current
    val isYearMatrix = range.kind == StatsRange.Kind.Year || range.kind == StatsRange.Kind.AllTime
    val monthLetters = remember(isId) {
        if (isId) listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
        else listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        if (isYearMatrix) {
            // BitChord-style 12-row (J F M A M J J A S O N D) x 31-day horizontal heatmap matrix
            val matrix = remember(dayOfYearMs) {
                val arr = Array(12) { LongArray(31) }
                dayOfYearMs.forEach { (d, ms) ->
                    val m = (d.monthValue - 1).coerceIn(0, 11)
                    val dayIdx = (d.dayOfMonth - 1).coerceIn(0, 30)
                    arr[m][dayIdx] += ms
                }
                arr
            }
            val maxDayVal = remember(matrix) {
                var best = 1L
                for (m in 0 until 12) for (d in 0 until 31) if (matrix[m][d] > best) best = matrix[m][d]
                best
            }
            val peakMonthIdx = (peakDate?.monthValue?.minus(1)) ?: peakIndex.coerceIn(0, 11)
            val peakDayIdx = (peakDate?.dayOfMonth?.minus(1)) ?: 14
            val isLeap = java.time.Year.isLeap(range.year.toLong())

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .width(16.dp)
                        .height(174.dp),
                ) {
                    monthLetters.forEach { ch ->
                        Text(
                            text = ch,
                            color = Color.White.copy(alpha = 0.45f),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            lineHeight = 10.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(174.dp),
                ) {
                    val now = clock.ms()
                    val cols = 31
                    val rows = 12
                    val cellW = size.width / cols
                    val cellH = size.height / rows
                    val tileSide = (minOf(cellW, cellH) * 0.72f).coerceAtLeast(3.dp.toPx())
                    val corner = CornerRadius(tileSide * 0.30f, tileSide * 0.30f)

                    for (m in 0 until rows) {
                        val daysInMonth = java.time.Month.of(m + 1).length(isLeap)
                        val rowAppear = replayEaseOutCubic(replayWindow(now, 430 + m * 28, 280))
                        if (rowAppear <= 0.01f) continue

                        for (d in 0 until daysInMonth) {
                            val cx = cellW * (d + 0.5f)
                            val cy = cellH * (m + 0.5f)
                            val value = matrix[m][d]
                            val isPeak = m == peakMonthIdx && d == peakDayIdx

                            if (isPeak) {
                                val pulse = if (clock === ReplayStillClock) 1f else 0.85f + 0.25f * sin((now / 260f).toDouble()).toFloat()
                                drawCircle(
                                    color = accent.copy(alpha = 0.36f * rowAppear),
                                    radius = tileSide * 1.45f * pulse,
                                    center = Offset(cx, cy),
                                )
                                drawCircle(
                                    color = accent.copy(alpha = rowAppear),
                                    radius = tileSide * 0.82f * rowAppear,
                                    center = Offset(cx, cy),
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.95f * rowAppear),
                                    radius = tileSide * 0.34f * rowAppear,
                                    center = Offset(cx, cy),
                                )
                            } else {
                                val ratio = (value.toFloat() / maxDayVal.toFloat()).coerceIn(0f, 1f)
                                val alpha = if (value <= 0L) 0.11f else (0.28f + 0.64f * ratio)
                                val color = if (value <= 0L) Color.White else accent
                                val side = tileSide * rowAppear
                                drawRoundRect(
                                    color = color.copy(alpha = alpha * rowAppear),
                                    topLeft = Offset(cx - side / 2f, cy - side / 2f),
                                    size = Size(side, side),
                                    cornerRadius = corner,
                                )
                            }
                        }
                    }
                }
            }
            return@Column
        }

        val maxVal = remember(buckets) { (buckets.maxOrNull() ?: 1L).coerceAtLeast(1L) }
        val leadingOffset = remember(range) {
            if (range.kind == StatsRange.Kind.Month) range.start.dayOfWeek.value - 1 else 0
        }
        val cols = 7
        val dayHeaders = remember(isId, range) {
            if (range.kind == StatsRange.Kind.Week) {
                (0 until 7).map { offset ->
                    val dow = range.start.plusDays(offset.toLong()).dayOfWeek.value
                    val labels = if (isId) listOf("S", "S", "R", "K", "J", "S", "M") else listOf("M", "T", "W", "T", "F", "S", "S")
                    labels[(dow - 1).coerceIn(0, 6)]
                }
            } else {
                if (isId) listOf("S", "S", "R", "K", "J", "S", "M") else listOf("M", "T", "W", "T", "F", "S", "S")
            }
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            dayHeaders.forEach { d ->
                Text(
                    text = d,
                    color = Color.White.copy(alpha = 0.48f),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(24.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        val totalSlots = leadingOffset + buckets.size
        val rows = (totalSlots + cols - 1) / cols
        val canvasHeight = if (range.kind == StatsRange.Kind.Month) (rows * 30).dp else 54.dp

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(canvasHeight),
        ) {
            val now = clock.ms()
            val cellW = size.width / cols
            val cellH = size.height / rows.coerceAtLeast(1)
            val dotRadius = (minOf(cellW, cellH) * 0.34f).coerceAtMost(14.dp.toPx())

            for (idx in buckets.indices) {
                val slot = leadingOffset + idx
                val r = slot / cols
                val c = slot % cols
                val cx = cellW * (c + 0.5f)
                val cy = cellH * (r + 0.5f)

                val appear = replayEaseOutCubic(replayWindow(now, 450 + idx * 16, 300))
                if (appear <= 0.01f) continue

                val ratio = (buckets[idx].toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val isPeak = idx == peakIndex

                if (isPeak) {
                    val pulse = if (clock === ReplayStillClock) {
                        1f
                    } else {
                        0.85f + 0.25f * sin((now / 260f).toDouble()).toFloat()
                    }
                    drawCircle(
                        color = accent.copy(alpha = 0.30f * appear),
                        radius = dotRadius * 1.75f * pulse,
                        center = Offset(cx, cy),
                    )
                    drawCircle(
                        color = accent.copy(alpha = appear),
                        radius = dotRadius * 1.15f * appear,
                        center = Offset(cx, cy),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.92f * appear),
                        radius = dotRadius * 0.42f * appear,
                        center = Offset(cx, cy),
                    )
                } else {
                    val fillAlpha = if (buckets[idx] <= 0L) 0.10f else (0.22f + 0.58f * ratio)
                    val baseColor = if (buckets[idx] <= 0L) Color.White else accent
                    drawRoundRect(
                        color = baseColor.copy(alpha = fillAlpha * appear),
                        topLeft = Offset(cx - dotRadius * appear, cy - dotRadius * appear),
                        size = Size(dotRadius * 2f * appear, dotRadius * 2f * appear),
                        cornerRadius = CornerRadius(dotRadius * 0.65f, dotRadius * 0.65f),
                    )
                }
            }
        }
    }
}

// =================================================================================================
// 4. PEAK HOUR — 24-Tick Radial Clock Dial + Persona Label
// =================================================================================================
@Composable
private fun PeakHourSlide(
    data: RecapStoryData,
    isId: Boolean,
    accent: Color,
    paused: () -> Boolean,
) {
    ReplayHapticBeats(160, 480, accentAtMs = 820, paused = paused)
    val hourMs = data.stats.hourMs
    val peakHour = remember(hourMs) {
        hourMs.indices.maxByOrNull { hourMs[it] } ?: 21
    }
    val persona = remember(peakHour, isId) { personaForHour(peakHour, isId) }
    val clockLabel = remember(peakHour, isId) { formatHourClock(peakHour, isId) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 24.dp),
    ) {
        Text(
            text = if (isId) "Kamu paling hidup sekitar" else "You came alive around",
            color = Color.White.copy(alpha = 0.76f),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            modifier = Modifier.replayEnter(delayMs = 80),
        )

        Spacer(Modifier.height(20.dp))

        // 24-tick radial clock dial
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(248.dp)
                .replayBreathe(startAfterMs = 1_200),
        ) {
            RadialHourDial(
                hourMs = hourMs,
                peakHour = peakHour,
                accent = accent,
                modifier = Modifier.fillMaxSize(),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = clockLabel,
                    color = Color.White,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 36.sp,
                    letterSpacing = (-1.0).sp,
                    modifier = Modifier.replaySlam(atMs = 680, durationMs = 480, fromScale = 1.38f),
                )
                Text(
                    text = if (isId) "Jam Puncak" else "Peak Hour",
                    color = accent,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.replayEnter(delayMs = 820),
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        val cosmic = remember(peakHour) { resolveCosmicCharacter(peakHour) }
        SwaraCosmicCharacterCard(
            character = cosmic,
            modifier = Modifier
                .replayEnter(delayMs = 880, durationMs = 480)
                .padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun RadialHourDial(
    hourMs: List<Long>,
    peakHour: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val clock = LocalReplayClock.current
    val maxMs = remember(hourMs) { (hourMs.maxOrNull() ?: 1L).coerceAtLeast(1L) }

    Canvas(modifier = modifier) {
        val now = clock.ms()
        val center = Offset(size.width / 2f, size.height / 2f)
        val innerR = minOf(size.width, size.height) * 0.30f
        val maxBarLen = minOf(size.width, size.height) * 0.17f

        drawCircle(
            color = Color.White.copy(alpha = 0.10f),
            radius = innerR - 6.dp.toPx(),
            center = center,
            style = Stroke(width = 1.2.dp.toPx()),
        )

        for (h in 0 until 24) {
            val appear = replayEaseOutCubic(replayWindow(now, 140 + h * 22, 340))
            if (appear <= 0.01f) continue

            val deg = -90f + h * 15f
            val rad = Math.toRadians(deg.toDouble())
            val ratio = (hourMs.getOrElse(h) { 0L }.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
            val isPeak = h == peakHour
            val barLen = (8.dp.toPx() + maxBarLen * (if (isPeak) 1f else (0.12f + 0.82f * ratio))) * appear

            val pStart = Offset(
                center.x + cos(rad).toFloat() * innerR,
                center.y + sin(rad).toFloat() * innerR,
            )
            val pEnd = Offset(
                center.x + cos(rad).toFloat() * (innerR + barLen),
                center.y + sin(rad).toFloat() * (innerR + barLen),
            )

            drawLine(
                color = if (isPeak) {
                    accent
                } else if (ratio > 0.35f) {
                    accent.copy(alpha = 0.55f)
                } else {
                    Color.White.copy(alpha = 0.22f)
                },
                start = pStart,
                end = pEnd,
                strokeWidth = (if (isPeak) 5.5.dp else if (h % 6 == 0) 3.2.dp else 2.4.dp).toPx(),
                cap = StrokeCap.Round,
            )

            if (isPeak) {
                drawCircle(
                    color = Color.White.copy(alpha = appear),
                    radius = 4.dp.toPx(),
                    center = pEnd,
                )
            }
        }
    }
}

// =================================================================================================
// 5. TOP ARTIST — Runner-Up Flicker + Circular Photo Slam + Confetti + Minutes & Plays
// =================================================================================================
@Composable
private fun TopArtistSlide(
    data: RecapStoryData,
    isId: Boolean,
    accent: Color,
    paused: () -> Boolean,
) {
    val artist = data.heroArtist ?: return
    ReplayHapticBeats(180, 420, 720, 1040, accentAtMs = 1380, paused = paused)
    val clock = LocalReplayClock.current
    val runnersUp = remember(data.artists) { data.artists.drop(1).take(9).reversed() }
    val preRevealDuration = if (runnersUp.size >= 5) 1320f else 720f
    val mins = (artist.playTimeMs / 60_000L).coerceAtLeast(1L)
    val nf = remember(isId) { NumberFormat.getIntegerInstance(activeLocale(isId)) }

    Box(modifier = Modifier.fillMaxSize()) {
        ReplayBurst(accent = accent, atMs = preRevealDuration.toInt() + 40, particleCount = 42)

        val now = clock.ms()
        val inPreReveal = clock !== ReplayStillClock && runnersUp.isNotEmpty() && now < preRevealDuration

        if (inPreReveal) {
            val slot = ((now / preRevealDuration) * runnersUp.size).toInt().coerceIn(0, runnersUp.lastIndex)
            val runner = runnersUp[slot]
            val rankNum = runnersUp.size - slot + 1
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize(),
            ) {
                Text(
                    text = "#$rankNum",
                    color = accent,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 24.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = runner.name,
                    color = Color.White.copy(alpha = 0.80f),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        } else {
            val baseDelay = if (runnersUp.isNotEmpty()) preRevealDuration.toInt() + 20 else 120
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 24.dp),
            ) {
                Text(
                    text = if (isId) "Artis Teratas #1" else "Your #1 Top Artist",
                    color = accent,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.replayEnter(delayMs = baseDelay),
                )

                Spacer(Modifier.height(18.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(226.dp)
                        .replayBreathe(startAfterMs = baseDelay + 600),
                ) {
                    ReplayOrbitRings(
                        accent = accent,
                        progressFraction = 0.88f,
                        startMs = baseDelay,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .size(164.dp)
                            .replaySlam(atMs = baseDelay + 40, durationMs = 520, fromScale = 1.42f)
                            .shadow(24.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(2.dp, Color.White.copy(alpha = 0.32f), CircleShape),
                    ) {
                        ReplayArtworkImage(
                            url = artist.thumbnailUrl ?: artist.topSong?.thumbnailUrl,
                            sizePx = 640,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = artist.name,
                    color = Color.White,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 30.sp,
                    lineHeight = 34.sp,
                    letterSpacing = (-0.8).sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.replaySlam(atMs = baseDelay + 140, durationMs = 460, fromScale = 1.25f),
                )

                Spacer(Modifier.height(16.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.replayEnter(delayMs = baseDelay + 320, durationMs = 420),
                ) {
                    StatChip(text = if (isId) "${nf.format(mins)} menit" else "${nf.format(mins)} mins")
                    StatChip(text = if (isId) "${nf.format(artist.plays)}× diputar" else "${nf.format(artist.plays)} plays")
                }
            }
        }
    }
}

// =================================================================================================
// 6. TOP SONG — 3D Spinning Mystery '?' Card Flip -> Album Cover + Title, Artist & Plays
// =================================================================================================
@Composable
private fun TopSongSlide(
    data: RecapStoryData,
    isId: Boolean,
    accent: Color,
    paused: () -> Boolean,
) {
    val song = data.heroSong ?: return
    ReplayHapticBeats(220, 560, accentAtMs = 880, paused = paused)
    val clock = LocalReplayClock.current
    val mins = (song.playTimeMs / 60_000L).coerceAtLeast(1L)
    val nf = remember(isId) { NumberFormat.getIntegerInstance(activeLocale(isId)) }

    Box(modifier = Modifier.fillMaxSize()) {
        ReplayBurst(accent = accent, atMs = 880, particleCount = 36)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 24.dp),
        ) {
            Text(
                text = if (isId) "Lagu Teratas #1" else "Your #1 Top Song",
                color = accent,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                modifier = Modifier.replayEnter(delayMs = 80),
            )

            Spacer(Modifier.height(20.dp))

            val now = clock.ms()
            val flipT = if (clock === ReplayStillClock) {
                1f
            } else {
                replayEaseInOutCubic(replayWindow(now, 480, 680))
            }
            val showFrontCover = flipT >= 0.5f
            val cardAngle = if (flipT < 0.5f) {
                flipT * 180f
            } else {
                (1f - flipT) * -180f
            }
            val cardShape = RoundedCornerShape(24.dp)

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(214.dp)
                    .replayBreathe(startAfterMs = 1_250)
                    .graphicsLayer {
                        cameraDistance = 14f * density
                        rotationY = cardAngle
                        val pop = if (flipT in 0.3f..0.95f) 1f + 0.06f * sin((flipT * Math.PI)).toFloat() else 1f
                        scaleX = pop
                        scaleY = pop
                    }
                    .shadow(26.dp, cardShape)
                    .clip(cardShape)
                    .background(
                        if (showFrontCover) {
                            Brush.linearGradient(listOf(Color(0xFF222026), Color(0xFF141317)))
                        } else {
                            Brush.linearGradient(listOf(accent.copy(alpha = 0.38f), Color(0xFF1C1824)))
                        },
                    )
                    .border(1.5.dp, Color.White.copy(alpha = 0.28f), cardShape),
            ) {
                if (showFrontCover) {
                    ReplayArtworkImage(
                        url = song.thumbnailUrl,
                        sizePx = 720,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = "?",
                        color = Color.White,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 76.sp,
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = song.title,
                color = Color.White,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 24.sp,
                lineHeight = 29.sp,
                letterSpacing = (-0.6).sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.replayEnter(delayMs = 880, durationMs = 460),
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = song.artistName,
                color = Color.White.copy(alpha = 0.72f),
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.replayEnter(delayMs = 980, durationMs = 420),
            )

            Spacer(Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.replayEnter(delayMs = 1_100, durationMs = 420),
            ) {
                StatChip(text = if (isId) "${nf.format(song.plays)}× diputar" else "${nf.format(song.plays)} plays")
                StatChip(text = if (isId) "${nf.format(mins)} menit" else "${nf.format(mins)} mins")
            }
        }
    }
}

// =================================================================================================
// 7. TOP 5 ARTISTS — Staggered Ranking List
// =================================================================================================
@Composable
private fun Top5ArtistsSlide(
    data: RecapStoryData,
    isId: Boolean,
    accent: Color,
    paused: () -> Boolean,
) {
    val top5 = remember(data.artists) { data.artists.take(5) }
    ReplayHapticBeats(140, 260, 380, 500, 620, paused = paused)
    val nf = remember(isId) { NumberFormat.getIntegerInstance(activeLocale(isId)) }

    Column(
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 24.dp),
    ) {
        Text(
            text = if (isId) "5 Artis Teratas" else "Top 5 Artists",
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 26.sp,
            letterSpacing = (-0.6).sp,
            modifier = Modifier.replayEnter(delayMs = 60),
        )

        Spacer(Modifier.height(16.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            top5.forEachIndexed { idx, artist ->
                val mins = (artist.playTimeMs / 60_000L).coerceAtLeast(1L)
                val isFirst = idx == 0
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .replayEnter(delayMs = 150 + idx * 110, durationMs = 440)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (isFirst) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.07f),
                        )
                        .border(
                            width = 1.dp,
                            color = if (isFirst) accent.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(18.dp),
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "${idx + 1}",
                        color = if (isFirst) accent else Color.White.copy(alpha = 0.55f),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(22.dp),
                    )
                    Box(
                        modifier = Modifier
                            .size(if (isFirst) 50.dp else 44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f)),
                    ) {
                        ReplayArtworkImage(
                            url = artist.thumbnailUrl ?: artist.topSong?.thumbnailUrl,
                            sizePx = 240,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artist.name,
                            color = Color.White,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isFirst) 16.sp else 14.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isId) {
                                "${nf.format(mins)} menit • ${nf.format(artist.plays)}×"
                            } else {
                                "${nf.format(mins)} mins • ${nf.format(artist.plays)} plays"
                            },
                            color = Color.White.copy(alpha = 0.62f),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 8. TOP 5 SONGS — Staggered Ranking List
// =================================================================================================
@Composable
private fun Top5SongsSlide(
    data: RecapStoryData,
    isId: Boolean,
    accent: Color,
    paused: () -> Boolean,
) {
    val top5 = remember(data.songs) { data.songs.take(5) }
    ReplayHapticBeats(140, 260, 380, 500, 620, paused = paused)
    val nf = remember(isId) { NumberFormat.getIntegerInstance(activeLocale(isId)) }

    Column(
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 24.dp),
    ) {
        Text(
            text = if (isId) "5 Lagu Teratas" else "Top 5 Songs",
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 26.sp,
            letterSpacing = (-0.6).sp,
            modifier = Modifier.replayEnter(delayMs = 60),
        )

        Spacer(Modifier.height(16.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            top5.forEachIndexed { idx, song ->
                val isFirst = idx == 0
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .replayEnter(delayMs = 150 + idx * 110, durationMs = 440)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (isFirst) accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.07f),
                        )
                        .border(
                            width = 1.dp,
                            color = if (isFirst) accent.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(18.dp),
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "${idx + 1}",
                        color = if (isFirst) accent else Color.White.copy(alpha = 0.55f),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(22.dp),
                    )
                    Box(
                        modifier = Modifier
                            .size(if (isFirst) 50.dp else 44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.10f)),
                    ) {
                        ReplayArtworkImage(
                            url = song.thumbnailUrl,
                            sizePx = 240,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            color = Color.White,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isFirst) 15.5.sp else 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = song.artistName,
                            color = Color.White.copy(alpha = 0.65f),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "${nf.format(song.plays)}×",
                        color = if (isFirst) accent else Color.White.copy(alpha = 0.78f),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}

// =================================================================================================
// =================================================================================================
// 5. TOP GENRES — Kinetic 1-2-3 Genre Podium & Listening Share Bars
// =================================================================================================
@Composable
private fun TopGenresSlide(
    genres: List<GenreShare>,
    isId: Boolean,
    accent: Color,
    paused: () -> Boolean,
) {
    ReplayHapticBeats(140, 380, 620, accentAtMs = 880, paused = paused)
    val top = remember(genres) { genres.take(5) }
    val hero = top.firstOrNull()
    val nf = remember(isId) { NumberFormat.getIntegerInstance(activeLocale(isId)) }

    Column(
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 20.dp),
    ) {
        Text(
            text = if (isId) "Nuansa Musikmu" else "Your Top Genres",
            color = accent,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.replayEnter(delayMs = 100),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = hero?.name ?: (if (isId) "Beragam Genre" else "Eclectic Mix"),
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 36.sp,
            lineHeight = 40.sp,
            letterSpacing = (-1.1).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.replaySlam(atMs = 180, durationMs = 460, fromScale = 1.24f),
        )
        Spacer(Modifier.height(22.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            top.forEachIndexed { idx, g ->
                val pct = (g.fraction * 100f).roundToLong().coerceIn(1L, 100L)
                val barWidth = g.fraction.coerceIn(0.14f, 1f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .replayEnter(delayMs = 340 + idx * 110, durationMs = 380),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "#${idx + 1}",
                                color = if (idx == 0) accent else Color.White.copy(alpha = 0.56f),
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp,
                            )
                            Text(
                                text = g.name,
                                color = Color.White,
                                fontFamily = InterFontFamily,
                                fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "${nf.format(pct)}%",
                            color = Color.White.copy(alpha = 0.78f),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(barWidth)
                                .clip(CircleShape)
                                .background(
                                    if (idx == 0) accent else accent.copy(alpha = (0.72f - idx * 0.11f).coerceAtLeast(0.28f)),
                                ),
                        )
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 10. TOP 5 ALBUMS — "Album yang menemanimu" / "Albums you lived in"
// =================================================================================================
@Composable
private fun Top5AlbumsSlide(
    data: RecapStoryData,
    isId: Boolean,
    accent: Color,
    paused: () -> Boolean,
) {
    ReplayHapticBeats(140, 360, 580, accentAtMs = 820, paused = paused)
    val albums = remember(data.stats.topAlbums) { data.stats.topAlbums.take(5) }
    val nf = remember(isId) { NumberFormat.getIntegerInstance(activeLocale(isId)) }

    Column(
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp, vertical = 14.dp),
    ) {
        Text(
            text = if (isId) "5 Album Teratas" else "Top 5 Albums",
            color = accent,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            modifier = Modifier.replayEnter(delayMs = 80),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (isId) "Album yang menemanimu di periode ini" else "Albums you lived in",
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 26.sp,
            lineHeight = 30.sp,
            letterSpacing = (-0.7).sp,
            modifier = Modifier.replayEnter(delayMs = 150),
        )
        Spacer(Modifier.height(16.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            albums.forEachIndexed { idx, alb ->
                val mins = (alb.playTimeMs / 60_000L).coerceAtLeast(1L)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (idx == 0) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f),
                        )
                        .border(
                            width = 1.dp,
                            color = if (idx == 0) accent.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(16.dp),
                        )
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                        .replayEnter(delayMs = 240 + idx * 105, durationMs = 360),
                ) {
                    Text(
                        text = "${idx + 1}",
                        color = if (idx == 0) accent else Color.White.copy(alpha = 0.65f),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp,
                        modifier = Modifier.width(20.dp),
                        textAlign = TextAlign.Center,
                    )
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.10f)),
                    ) {
                        ReplayArtworkImage(
                            url = alb.thumbnailUrl,
                            sizePx = 240,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = alb.title,
                            color = Color.White,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = alb.artistName,
                            color = Color.White.copy(alpha = 0.66f),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = if (isId) "${nf.format(mins)}m" else "${nf.format(mins)}m",
                        color = Color.White.copy(alpha = 0.78f),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

// =================================================================================================
// 11. EXPLORATION — Animated Counters for Unique Songs, Artists, and Albums
// =================================================================================================
@Composable
private fun ExploredSlide(
    data: RecapStoryData,
    isId: Boolean,
    accent: Color,
    paused: () -> Boolean,
) {
    val stats = data.stats
    ReplayHapticBeats(200, 460, 720, accentAtMs = 960, paused = paused)
    val locale = activeLocale(isId)

    Column(
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 24.dp),
    ) {
        Text(
            text = if (isId) "Eksplorasi musikmu" else "How wide you explored",
            color = accent,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.replayEnter(delayMs = 80),
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = if (isId) "Dunia suara yang kamu jelajahi" else "The universe of sound you discovered",
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 24.sp,
            lineHeight = 29.sp,
            letterSpacing = (-0.6).sp,
            modifier = Modifier.replayEnter(delayMs = 160),
        )

        Spacer(Modifier.height(22.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ExploreCounterCard(
                target = stats.songCount.toLong(),
                label = if (isId) "Lagu unik diputar" else "Unique songs played",
                accent = accent,
                startMs = 260,
                locale = locale,
            )
            ExploreCounterCard(
                target = stats.artistCount.toLong(),
                label = if (isId) "Artis berbeda" else "Different artists",
                accent = Color(0xFFA78BFA),
                startMs = 460,
                locale = locale,
            )
            ExploreCounterCard(
                target = stats.albumCount.toLong(),
                label = if (isId) "Album dijelajahi" else "Albums explored",
                accent = Color(0xFF34D399),
                startMs = 660,
                locale = locale,
            )
        }

        if (stats.newSongCount > 0) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = if (isId) {
                    "Termasuk ${stats.newSongCount} lagu baru yang pertama kali kamu dengar periode ini."
                } else {
                    "Including ${stats.newSongCount} brand-new tracks discovered this period."
                },
                color = Color.White.copy(alpha = 0.68f),
                fontFamily = InterFontFamily,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.replayEnter(delayMs = 920),
            )
        }
    }
}

@Composable
private fun ExploreCounterCard(
    target: Long,
    label: String,
    accent: Color,
    startMs: Int,
    locale: Locale,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .replayEnter(delayMs = startMs, durationMs = 460)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.82f),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            modifier = Modifier.weight(1f),
        )
        ReplayCountUp(
            target = target,
            startMs = startMs + 60,
            durationMs = 960,
            locale = locale,
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 30.sp,
                letterSpacing = (-0.8).sp,
            ),
            color = accent,
        )
    }
}

// =================================================================================================
// 10. FINAL SUMMARY — Clean 2-Column Card ("Desember 2026" | Top Artists | Top Songs | Minutes + Swara Logo)
// =================================================================================================
@Composable
private fun SummarySlide(
    data: RecapStoryData,
    isId: Boolean,
    accent: Color,
    paused: () -> Boolean,
) {
    ReplayHapticBeats(160, accentAtMs = 440, paused = paused)
    val stats = data.stats
    val periodTitle = remember(stats.range, isId) { fullPeriodTitle(stats.range, isId) }
    val totalMins = (stats.totalMs / 60_000L).coerceAtLeast(1L)
    val nf = remember(isId) { NumberFormat.getIntegerInstance(activeLocale(isId)) }
    val heroArtUrl = data.heroArtist?.thumbnailUrl ?: data.heroSong?.thumbnailUrl

    // Swara v2.7.3: Full-canvas edge-to-edge Wrap summary poster (zero purple outer margin)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .replayEnter(delayMs = 100, durationMs = 500)
            .background(Color(0xFF0A121C)),
    ) {
        // Full-bleed #1 Artist Hero Banner at top (zero dead gap)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.36f)
                .align(Alignment.TopCenter),
        ) {
            ReplayArtworkImage(
                url = heroArtUrl,
                sizePx = 720,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.16f),
                            0.55f to Color(0xFF0A121C).copy(alpha = 0.65f),
                            1f to Color(0xFF0A121C),
                        ),
                    ),
            )
        }

        // Rich bottom editorial gradient
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.32f to Color(0xFF0A121C).copy(alpha = 0.85f),
                        0.70f to Color(0xFF0B253A).copy(alpha = 0.96f),
                        1f to Color(0xFF071320),
                    ),
                ),
        )

        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            // Top Editorial Header over Hero Art
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isId) "SWARA WRAP" else "SWARA WRAP",
                        color = Color(0xFF9DF7E5),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        letterSpacing = 1.4.sp,
                    )
                    Text(
                        text = periodTitle,
                        color = Color.White.copy(alpha = 0.90f),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                }
                Spacer(Modifier.height(48.dp))
                Text(
                    text = data.heroArtist?.name ?: periodTitle,
                    color = Color.White,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 26.sp,
                    letterSpacing = (-0.8).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isId) {
                        "Artis #1 · ${nf.format(stats.songCount)} lagu · ${nf.format(stats.artistCount)} artis"
                    } else {
                        "#1 Artist · ${nf.format(stats.songCount)} songs · ${nf.format(stats.artistCount)} artists"
                    },
                    color = Color.White.copy(alpha = 0.78f),
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.16f)),
            )

            // Middle: 2-Column Top 5 Artists | Top 5 Songs
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = if (isId) "5 Artis Teratas" else "Top 5 Artists",
                        color = Color(0xFF9DF7E5),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                    data.artists.take(5).forEachIndexed { i, a ->
                        SummaryRankItem(rank = i + 1, label = a.name)
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = if (isId) "5 Lagu Teratas" else "Top 5 Songs",
                        color = Color(0xFF9DF7E5),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                    data.songs.take(5).forEachIndexed { i, s ->
                        SummaryRankItem(rank = i + 1, label = s.title)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.16f)),
            )

            // Bottom Totals + swaraapp.my.id Watermark
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Text(
                            text = if (isId) "Menit Mendengarkan" else "Minutes Listened",
                            color = Color.White.copy(alpha = 0.72f),
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                        )
                        Text(
                            text = nf.format(totalMins),
                            color = Color.White,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 28.sp,
                            letterSpacing = (-0.8).sp,
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (isId) "Genre Teratas" else "Top Genre",
                            color = Color.White.copy(alpha = 0.72f),
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                        )
                        Text(
                            text = SwaraWrapShareRenderer.resolveFallbackGenre(data.stats),
                            color = Color.White,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 19.sp,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mochy_mark),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Swara",
                            color = Color.White.copy(alpha = 0.92f),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                    Text(
                        text = "",
                        color = Color.White.copy(alpha = 0.65f),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.5.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryRankItem(rank: Int, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "$rank",
            color = Color.White.copy(alpha = 0.48f),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier.width(13.dp),
        )
        Text(
            text = label,
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatChip(text: String) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = text,
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
        )
    }
}

/**
 * Direct route screen for "recap" (used by HomeScreen's holiday WRAP '26 > pill).
 */
/**
 * Swara v2.3.2: Jembatan periode aktif dari tab Statistik -> Putar Swara Wrap
 * agar tab Mingguan / Bulanan / Tahunan / Sepanjang Waktu membuka Wrap sesuai periode aktifnya.
 */
object SwaraWrapPeriodBridge {
    @Volatile
    var pendingStats: ListeningStats? = null
    @Volatile
    var pendingUserName: String? = null
}

@Composable
fun SwaraWrapRouteScreen(onBack: () -> Unit) {
    val database = LocalDatabase.current
    var storyData by remember { mutableStateOf<RecapStoryData?>(null) }
    var emptyMsg by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val bridgedStats = SwaraWrapPeriodBridge.pendingStats.also { SwaraWrapPeriodBridge.pendingStats = null }
        val bridgedName = SwaraWrapPeriodBridge.pendingUserName.also { SwaraWrapPeriodBridge.pendingUserName = null }
        val now = LocalDate.now()
        if (bridgedStats != null && bridgedStats.totalMs > 0L) {
            storyData = RecapStoryData(
                stats = bridgedStats,
                monthProgress = 100,
                username = bridgedName?.ifBlank { "Swara" } ?: "Swara",
                photo = null,
                cardNumber = "00000000000",
                joinedText = now.format(DateLong),
                joinedDate = now,
                allTimeMs = bridgedStats.totalMs,
            )
            return@LaunchedEffect
        }
        val res = runCatching {
            RecapRepository.recapFor(database, now, force = true)
        }.getOrNull()
        if (res is RecapAvailability.Ready) {
            storyData = RecapStoryData(
                stats = res.stats,
                monthProgress = res.monthProgressPercent,
                username = bridgedName?.ifBlank { "Swara" } ?: "Swara",
                photo = null,
                cardNumber = "00000000000",
                joinedText = now.format(DateLong),
                joinedDate = now,
                allTimeMs = res.stats.totalMs,
            )
        } else {
            emptyMsg = true
        }
    }

    val ready = storyData
    if (ready != null) {
        RecapStoryHost(
            data = ready,
            anchors = RecapAnchors(Rect.Zero, Rect.Zero, 0f, 0f),
            payload = "",
            caption = "",
            onCovered = {},
            onReturned = {},
            onClosed = onBack,
        )
    } else if (emptyMsg) {
        LaunchedEffect(Unit) {
            TopToaster.show(
                text = if (isIndonesian()) "Putar beberapa lagu dulu untuk membuka Wrap" else "Play a few songs first to unlock Wrap",
                iconRes = R.drawable.ic_mochy_mark,
            )
            onBack()
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(StoryDark),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = Color.White)
        }
    }
}

@Composable
private fun OutroSlide(
    data: RecapStoryData,
    isId: Boolean,
    accent: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_mochy_mark),
            contentDescription = "Swara",
            tint = Color.White,
            modifier = Modifier.size(64.dp),
        )
        Spacer(Modifier.height(26.dp))
        FlyingLettersClosingHeadline(
            text = if (isId) "Sampai jumpa di periode berikutnya!" else "See you next period!",
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (isId) {
                "Terus dengarkan musik favoritmu di Swara untuk membuka cerita baru berikutnya."
            } else {
                "Keep listening on Swara to unlock your next music story."
            },
            fontFamily = InterFontFamily,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            color = Color.White.copy(alpha = 0.78f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Swara Wrap • ${data.stats.range.label}",
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = accent,
        )
    }
}


@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FlyingLettersClosingHeadline(text: String) {
    val isStill = LocalReplayClock.current === ReplayStillClock
    val progress = remember(text) { androidx.compose.animation.core.Animatable(if (isStill) 1f else 0f) }
    LaunchedEffect(text, isStill) {
        if (!isStill) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = 1250,
                    easing = androidx.compose.animation.core.CubicBezierEasing(0.16f, 1f, 0.3f, 1f),
                ),
            )
        }
    }
    val words = remember(text) { text.split(" ") }
    var globalCharIndex = 0
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        words.forEach { word ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                word.forEach { ch ->
                    val idx = globalCharIndex++
                    val dir = idx % 4
                    val stagger = (idx * 0.016f).coerceAtMost(0.42f)
                    val p = ((progress.value - stagger) / (1f - stagger)).coerceIn(0f, 1f)
                    val inv = 1f - p
                    val startX = when (dir) {
                        0 -> -95f
                        1 -> 95f
                        else -> 0f
                    }
                    val startY = when (dir) {
                        2 -> -85f
                        3 -> 85f
                        else -> 0f
                    }
                    Text(
                        text = ch.toString(),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 30.sp,
                        lineHeight = 36.sp,
                        color = Color.White,
                        modifier = Modifier.graphicsLayer {
                            translationX = startX * inv * density
                            translationY = startY * inv * density
                            alpha = p
                            val s = 0.72f + 0.28f * p
                            scaleX = s
                            scaleY = s
                        },
                    )
                }
            }
        }
    }
}
