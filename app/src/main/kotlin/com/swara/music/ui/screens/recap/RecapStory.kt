// RecapStory.kt — Swara v2.1.14
// 100% BitChord Replay Architecture adapted to Swara (Monthly & Yearly Wrap, Bilingual ID/EN).
// - Top-left header: "<Bulan> <2-digit year>" (e.g., "Desember 26" / "December 26") — no "Swara Wrap" or "Replay 26" label.
// - Top-right header: Swara logo + "Swara" text + mute/unmute + close.
// - Smooth segmented story progress bars, manual tap left/right, hold-to-pause, swipe-down-to-dismiss.
// - Immediate smooth background snippet audio across slides via RecapSnippetPlayer.
// - Final summary card titled "<Bulan> <Tahun>" (e.g., "Desember 2026") in clean 2-column layout + Save / Share modal.

package com.swara.music.ui.screens.recap

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import coil3.compose.AsyncImage
import com.swara.music.LocalDatabase
import com.swara.music.LocalPlayerConnection
import com.swara.music.R
import com.swara.music.ui.component.TopToaster
import com.swara.music.ui.haptics.SwaraHaptic
import com.swara.music.ui.haptics.rememberSwaraHaptics
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.ui.utils.resize
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

internal val DateLong: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
internal val StoryDark = Color(0xFF0A0A0D)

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
    TOP_ARTIST,
    TOP5_ARTISTS,
    TOP_SONG,
    TOP5_SONGS,
    EXPLORED,
    SUMMARY,
}

private fun isIndonesian(): Boolean {
    val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
    return lang == "id" || lang == "in"
}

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

private fun shortPeriodHeader(range: StatsRange, isId: Boolean): String {
    val yy = (range.year % 100).toString().padStart(2, '0')
    return if (range.kind == StatsRange.Kind.Month) {
        "${localizedMonthName(range.month, isId)} $yy"
    } else {
        "${range.year}"
    }
}

private fun fullPeriodTitle(range: StatsRange, isId: Boolean): String {
    return if (range.kind == StatsRange.Kind.Month) {
        "${localizedMonthName(range.month, isId)} ${range.year}"
    } else {
        "${range.year}"
    }
}

private fun formatMinutes(ms: Long, isId: Boolean): String {
    val mins = (ms / 60_000L).coerceAtLeast(1L)
    return if (isId) "$mins menit" else "$mins mins"
}

private fun weekdayLabel(dayIndex: Int, isId: Boolean): String {
    val idDays = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")
    val enDays = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    val idx = dayIndex.coerceIn(0, 6)
    return if (isId) idDays[idx] else enDays[idx]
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

    val slides = remember(data) {
        buildList {
            add(ReplaySlide.INTRO)
            add(ReplaySlide.MINUTES)
            if (data.heroArtist != null) add(ReplaySlide.TOP_ARTIST)
            if (data.artists.size >= 2) add(ReplaySlide.TOP5_ARTISTS)
            if (data.heroSong != null) add(ReplaySlide.TOP_SONG)
            if (data.songs.size >= 2) add(ReplaySlide.TOP5_SONGS)
            add(ReplaySlide.EXPLORED)
            add(ReplaySlide.SUMMARY)
        }
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var direction by remember { mutableIntStateOf(1) }
    var paused by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var slideProgress by remember { mutableFloatStateOf(0f) }
    var busyExport by remember { mutableStateOf(false) }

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

    // Immediate smooth background music on every slide
    LaunchedEffect(currentIndex, muted) {
        if (muted) {
            snippetPlayer.stop()
            return@LaunchedEffect
        }
        val slide = slides.getOrNull(currentIndex) ?: return@LaunchedEffect
        val songId = when (slide) {
            ReplaySlide.TOP_ARTIST, ReplaySlide.TOP5_ARTISTS ->
                data.heroArtist?.topSong?.id ?: data.heroSong?.id
            ReplaySlide.TOP5_SONGS ->
                data.songs.getOrNull(1)?.id ?: data.heroSong?.id
            ReplaySlide.EXPLORED ->
                data.songs.getOrNull(2)?.id ?: data.heroSong?.id
            else ->
                data.heroSong?.id ?: data.heroArtist?.topSong?.id
        }
        if (!songId.isNullOrBlank()) {
            snippetPlayer.play(songId, fadeInMs = 550L)
        }
    }

    // Manual-first progress bar: slide 0 (Intro) and final Summary NEVER auto-skip unexpectedly;
    // middle story slides fill smoothly over 8.5s when unpaused.
    LaunchedEffect(currentIndex, paused) {
        val slide = slides.getOrNull(currentIndex) ?: return@LaunchedEffect
        if (slide == ReplaySlide.INTRO || slide == ReplaySlide.SUMMARY) {
            slideProgress = 1f
            return@LaunchedEffect
        }
        slideProgress = 0f
        val totalMs = 8_500L
        val stepMs = 40L
        var elapsed = 0L
        while (elapsed < totalMs) {
            if (!paused) {
                elapsed += stepMs
                slideProgress = (elapsed.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
            }
            delay(stepMs)
        }
        if (currentIndex < slides.lastIndex) {
            direction = 1
            currentIndex++
        }
    }

    val currentSlide = slides[currentIndex.coerceIn(0, slides.lastIndex)]
    val slideGradient = remember(currentSlide) {
        when (currentSlide) {
            ReplaySlide.INTRO -> listOf(Color(0xFF1A1025), Color(0xFF0D0D14), Color(0xFF08080B))
            ReplaySlide.MINUTES -> listOf(Color(0xFF0E1F2E), Color(0xFF0B111A), Color(0xFF08080B))
            ReplaySlide.TOP_ARTIST -> listOf(Color(0xFF2B1218), Color(0xFF140B10), Color(0xFF09090C))
            ReplaySlide.TOP5_ARTISTS -> listOf(Color(0xFF211329), Color(0xFF110C16), Color(0xFF09090C))
            ReplaySlide.TOP_SONG -> listOf(Color(0xFF122620), Color(0xFF0B1412), Color(0xFF09090C))
            ReplaySlide.TOP5_SONGS -> listOf(Color(0xFF261C0E), Color(0xFF14100A), Color(0xFF09090C))
            ReplaySlide.EXPLORED -> listOf(Color(0xFF111C30), Color(0xFF0B101C), Color(0xFF08080B))
            ReplaySlide.SUMMARY -> listOf(Color(0xFF181512), Color(0xFF100E0C), Color(0xFF09090B))
        }
    }

    Dialog(
        onDismissRequest = onClosed,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }

        var dragAccum by remember { mutableFloatStateOf(0f) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(slideGradient))
                .pointerInput(currentIndex, slides.size) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragAccum > 140f) onClosed()
                            dragAccum = 0f
                        },
                        onDragCancel = { dragAccum = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            if (dragAmount > 0f) dragAccum += dragAmount
                        },
                    )
                }
                .pointerInput(currentIndex, slides.size) {
                    detectTapGestures(
                        onPress = {
                            paused = true
                            tryAwaitRelease()
                            paused = false
                        },
                        onTap = { pos ->
                            if (currentSlide == ReplaySlide.SUMMARY) return@detectTapGestures
                            val leftZone = size.width * 0.32f
                            if (pos.x < leftZone) {
                                if (currentIndex > 0) {
                                    haptics.play(SwaraHaptic.Tap)
                                    direction = -1
                                    currentIndex--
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                // Top Segmented Story Progress Bars (BitChord Replay style)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    slides.indices.forEach { idx ->
                        val targetFill = when {
                            idx < currentIndex -> 1f
                            idx == currentIndex -> slideProgress
                            else -> 0f
                        }
                        val fill by animateFloatAsState(
                            targetValue = targetFill,
                            animationSpec = tween(60, easing = LinearEasing),
                            label = "seg$idx",
                        )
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

                Spacer(Modifier.height(14.dp))

                // Top Header Bar:
                // Left = "<Bulan> <2-digit year>" (e.g. "Desember 26")
                // Right = Swara logo + "Swara" + Mute + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = shortPeriodHeader(data.stats.range, isId),
                        color = Color.White,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = (-0.3).sp,
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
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
                            )
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable {
                                    haptics.play(SwaraHaptic.Tap)
                                    muted = !muted
                                },
                        ) {
                            Icon(
                                painter = painterResource(if (muted) R.drawable.volume_off else R.drawable.volume_up),
                                contentDescription = if (muted) "Unmute" else "Mute",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable {
                                    haptics.play(SwaraHaptic.Tap)
                                    onClosed()
                                },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.close),
                                contentDescription = "Tutup",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }

                // Animated Slide Content
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = currentSlide,
                        transitionSpec = {
                            val slideIn = slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { w ->
                                if (direction >= 0) w / 4 else -w / 4
                            } + fadeIn(tween(260)) + scaleIn(tween(340), initialScale = 0.96f)
                            val slideOut = slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { w ->
                                if (direction >= 0) -w / 4 else w / 4
                            } + fadeOut(tween(200)) + scaleOut(tween(260), targetScale = 0.96f)
                            slideIn togetherWith slideOut
                        },
                        label = "swaraReplaySlide",
                    ) { slide ->
                        when (slide) {
                            ReplaySlide.INTRO -> IntroSlide(data, isId) {
                                haptics.play(SwaraHaptic.Select)
                                direction = 1
                                if (currentIndex < slides.lastIndex) currentIndex++
                            }
                            ReplaySlide.MINUTES -> MinutesSlide(data, isId)
                            ReplaySlide.TOP_ARTIST -> TopArtistSlide(data, isId)
                            ReplaySlide.TOP5_ARTISTS -> Top5ArtistsSlide(data, isId)
                            ReplaySlide.TOP_SONG -> TopSongSlide(data, isId)
                            ReplaySlide.TOP5_SONGS -> Top5SongsSlide(data, isId)
                            ReplaySlide.EXPLORED -> ExploredSlide(data, isId)
                            ReplaySlide.SUMMARY -> SummarySlide(
                                data = data,
                                isId = isId,
                                busy = busyExport,
                                onSave = {
                                    if (busyExport) return@SummarySlide
                                    busyExport = true
                                    scope.launch {
                                        val bmp = SwaraWrapShareRenderer.renderCard(
                                            context = context,
                                            stats = data.stats,
                                            userName = data.name,
                                            kind = WrapShareCardKind.FINAL_SUMMARY,
                                        )
                                        val ok = SwaraWrapShareRenderer.saveToGallery(context, bmp, "swara_${data.stats.range.year}_${data.stats.range.month}")
                                        busyExport = false
                                        TopToaster.show(
                                            text = if (ok) {
                                                if (isId) "Kartu disimpan ke Galeri" else "Saved card to Gallery"
                                            } else {
                                                if (isId) "Gagal menyimpan gambar" else "Failed to save image"
                                            },
                                            iconRes = R.drawable.ic_mochy_mark,
                                        )
                                    }
                                },
                                onShare = {
                                    if (busyExport) return@SummarySlide
                                    busyExport = true
                                    scope.launch {
                                        val bmp = SwaraWrapShareRenderer.renderCard(
                                            context = context,
                                            stats = data.stats,
                                            userName = data.name,
                                            kind = WrapShareCardKind.FINAL_SUMMARY,
                                        )
                                        val file = SwaraWrapShareRenderer.writeTempPng(context, bmp, "swara_${data.stats.range.year}_${data.stats.range.month}")
                                        busyExport = false
                                        if (file != null) {
                                            runCatching {
                                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
                                                val intent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "image/png"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(intent, fullPeriodTitle(data.stats.range, isId)))
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IntroSlide(data: RecapStoryData, isId: Boolean, onStart: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = if (isId) "Kilas balik musikmu" else "Your listening story",
            color = Color.White.copy(alpha = 0.65f),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            letterSpacing = 0.5.sp,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = fullPeriodTitle(data.stats.range, isId),
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 44.sp,
            lineHeight = 48.sp,
            letterSpacing = (-1.6).sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        data.heroSong?.thumbnailUrl?.let { thumb ->
            AsyncImage(
                model = thumb.resize(600, 600),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(190.dp)
                    .shadow(28.dp, RoundedCornerShape(26.dp))
                    .clip(RoundedCornerShape(26.dp)),
            )
            Spacer(Modifier.height(22.dp))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatPill(formatMinutes(data.stats.totalMs, isId))
            StatPill(if (isId) "${data.stats.plays} putaran" else "${data.stats.plays} plays")
        }
        Spacer(Modifier.height(28.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White)
                .clickable(onClick = onStart)
                .padding(horizontal = 26.dp, vertical = 12.dp),
        ) {
            Text(
                text = if (isId) "Ketuk untuk mulai →" else "Tap to begin →",
                color = Color.Black,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
        }
    }
}

@Composable
private fun MinutesSlide(data: RecapStoryData, isId: Boolean) {
    val mins = (data.stats.totalMs / 60_000L).coerceAtLeast(1L)
    val favDay = weekdayLabel(data.favouriteDay, isId)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = if (isId) "TOTAL WAKTU MENDENGARKAN" else "TOTAL LISTENING TIME",
            color = Color(0xFF7DD3FC),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 1.4.sp,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "$mins",
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 76.sp,
            letterSpacing = (-3).sp,
        )
        Text(
            text = if (isId) "menit bersama musik" else "minutes of music",
            color = Color.White.copy(alpha = 0.8f),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
        )
        Spacer(Modifier.height(28.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MetricRow(
                label = if (isId) "Total diputar" else "Total plays",
                value = "${data.stats.plays}",
            )
            MetricRow(
                label = if (isId) "Hari favorit" else "Favorite day",
                value = favDay,
            )
            MetricRow(
                label = if (isId) "Lagu unik" else "Unique tracks",
                value = "${data.stats.songCount}",
            )
        }
    }
}

@Composable
private fun TopArtistSlide(data: RecapStoryData, isId: Boolean) {
    val artist = data.heroArtist ?: return
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = if (isId) "ARTIS TERATAS" else "TOP ARTIST",
            color = Color(0xFFFDA4AF),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 1.4.sp,
        )
        Spacer(Modifier.height(22.dp))
        AsyncImage(
            model = artist.thumbnailUrl?.resize(600, 600),
            contentDescription = artist.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(210.dp)
                .shadow(28.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.1f)),
        )
        Spacer(Modifier.height(22.dp))
        Text(
            text = artist.name,
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 32.sp,
            lineHeight = 36.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatPill(formatMinutes(artist.playTimeMs, isId))
            StatPill(if (isId) "${artist.plays}x diputar" else "${artist.plays} plays")
        }
    }
}

@Composable
private fun Top5ArtistsSlide(data: RecapStoryData, isId: Boolean) {
    val list = data.artists.take(5)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
    ) {
        Text(
            text = if (isId) "5 ARTIS TERATAS" else "TOP 5 ARTISTS",
            color = Color(0xFFD8B4FE),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 1.4.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isId) "Suara yang paling sering menemanimu" else "The voices on repeat",
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 28.sp,
        )
        Spacer(Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            list.forEachIndexed { idx, artist ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = if (idx == 0) 0.14f else 0.07f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "${idx + 1}",
                        color = if (idx == 0) Color(0xFFD8B4FE) else Color.White.copy(alpha = 0.5f),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp,
                        modifier = Modifier.width(24.dp),
                    )
                    AsyncImage(
                        model = artist.thumbnailUrl?.resize(200, 200),
                        contentDescription = artist.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artist.name,
                            color = Color.White,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${formatMinutes(artist.playTimeMs, isId)} · ${artist.plays}x",
                            color = Color.White.copy(alpha = 0.62f),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopSongSlide(data: RecapStoryData, isId: Boolean) {
    val song = data.heroSong ?: return
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = if (isId) "LAGU TERATAS" else "TOP SONG",
            color = Color(0xFF6EE7B7),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 1.4.sp,
        )
        Spacer(Modifier.height(22.dp))
        AsyncImage(
            model = song.thumbnailUrl?.resize(600, 600),
            contentDescription = song.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(224.dp)
                .shadow(28.dp, RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.1f)),
        )
        Spacer(Modifier.height(22.dp))
        Text(
            text = song.title,
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 28.sp,
            lineHeight = 32.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = song.artistName,
            color = Color.White.copy(alpha = 0.72f),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatPill(if (isId) "${song.plays} kali diputar" else "${song.plays} plays")
            StatPill(formatMinutes(song.playTimeMs, isId))
        }
    }
}

@Composable
private fun Top5SongsSlide(data: RecapStoryData, isId: Boolean) {
    val list = data.songs.take(5)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
    ) {
        Text(
            text = if (isId) "5 LAGU TERATAS" else "TOP 5 SONGS",
            color = Color(0xFFFCD34D),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 1.4.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isId) "Soundtrack andalanmu" else "Your top soundtrack",
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
        )
        Spacer(Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            list.forEachIndexed { idx, song ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = if (idx == 0) 0.14f else 0.07f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "${idx + 1}",
                        color = if (idx == 0) Color(0xFFFCD34D) else Color.White.copy(alpha = 0.5f),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp,
                        modifier = Modifier.width(24.dp),
                    )
                    AsyncImage(
                        model = song.thumbnailUrl?.resize(200, 200),
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.1f)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            color = Color.White,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${song.artistName} · ${song.plays}x",
                            color = Color.White.copy(alpha = 0.62f),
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
}

@Composable
private fun ExploredSlide(data: RecapStoryData, isId: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = if (isId) "EKSPLORASI MUSIK" else "MUSIC EXPLORED",
            color = Color(0xFF93C5FD),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 1.4.sp,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (isId) "Seberapa luas seleramu?" else "How wide you explored",
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 30.sp,
            textAlign = TextAlign.Center,
            lineHeight = 34.sp,
        )
        Spacer(Modifier.height(26.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ExploreTile(
                count = "${data.stats.songCount}",
                label = if (isId) "Lagu" else "Songs",
                modifier = Modifier.weight(1f),
            )
            ExploreTile(
                count = "${data.stats.artistCount}",
                label = if (isId) "Artis" else "Artists",
                modifier = Modifier.weight(1f),
            )
            ExploreTile(
                count = "${data.stats.albumCount}",
                label = if (isId) "Album" else "Albums",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SummarySlide(
    data: RecapStoryData,
    isId: Boolean,
    busy: Boolean,
    onSave: () -> Unit,
    onShare: () -> Unit,
) {
    val topArtists = data.artists.take(5)
    val topSongs = data.songs.take(5)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Clean 2-column BitChord Replay Summary Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF171615))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = fullPeriodTitle(data.stats.range, isId),
                    color = Color.White,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 22.sp,
                    letterSpacing = (-0.6).sp,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mochy_mark),
                        contentDescription = "Swara",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "Swara",
                        color = Color.White.copy(alpha = 0.9f),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // 2-Column Top Artists & Top Songs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = if (isId) "ARTIS TERATAS" else "TOP ARTISTS",
                        color = Color.White.copy(alpha = 0.5f),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp,
                    )
                    topArtists.forEachIndexed { idx, a ->
                        Text(
                            text = "${idx + 1}. ${a.name}",
                            color = Color.White,
                            fontFamily = InterFontFamily,
                            fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = if (isId) "LAGU TERATAS" else "TOP SONGS",
                        color = Color.White.copy(alpha = 0.5f),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp,
                    )
                    topSongs.forEachIndexed { idx, s ->
                        Text(
                            text = "${idx + 1}. ${s.title}",
                            color = Color.White,
                            fontFamily = InterFontFamily,
                            fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.1f)))
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = if (isId) "WAKTU DENGAR" else "MINUTES",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = formatMinutes(data.stats.totalMs, isId),
                        color = Color.White,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (isId) "TOTAL PUTARAN" else "PLAYS",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${data.stats.plays}",
                        color = Color.White,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // Clean Save & Share buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.15f))
                    .clickable(enabled = !busy, onClick = onSave),
            ) {
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text(
                        text = if (isId) "Simpan" else "Save",
                        color = Color.White,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(enabled = !busy, onClick = onShare),
            ) {
                Text(
                    text = if (isId) "Bagikan" else "Share",
                    color = Color.Black,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun StatPill(text: String) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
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

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.65f),
            fontFamily = InterFontFamily,
            fontSize = 14.sp,
        )
        Text(
            text = value,
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
        )
    }
}

@Composable
private fun ExploreTile(count: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.09f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
            .padding(vertical = 20.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = count,
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 28.sp,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.65f),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
        )
    }
}

/**
 * Direct route screen for "recap" (used by HomeScreen's holiday WRAP '26 > pill).
 */
@Composable
fun SwaraWrapRouteScreen(onBack: () -> Unit) {
    val database = LocalDatabase.current
    var storyData by remember { mutableStateOf<RecapStoryData?>(null) }
    var emptyMsg by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val res = runCatching {
            RecapRepository.recapFor(database, LocalDate.now(), force = true)
        }.getOrNull()
        if (res is RecapAvailability.Ready) {
            val now = LocalDate.now()
            storyData = RecapStoryData(
                stats = res.stats,
                monthProgress = res.monthProgressPercent,
                username = "Swara",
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
            modifier = Modifier.fillMaxSize().background(StoryDark),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = Color.White)
        }
    }
}

internal val Emphasized = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f)
