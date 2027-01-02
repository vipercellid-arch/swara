// StatsScreen.kt — Swara v2.3.1 Tab Statistik Modern (Replay-Style + 9:16 PNG Share + Swara Wrap)

package com.swara.music.ui.screens.recap

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.rounded.Close
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.swara.music.LocalDatabase
import com.swara.music.constants.UsernameKey
import com.swara.music.ui.component.TopToaster
import com.swara.music.ui.haptics.SwaraHaptic
import com.swara.music.ui.haptics.rememberSwaraHaptics
import com.swara.music.ui.screens.poster.SwaraUnifiedShareDialog
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.ui.theme.SwaraPalette
import com.swara.music.ui.theme.rememberSwaraPalette
import com.swara.music.ui.utils.resize
import com.swara.music.ui.utils.stableSystemBars
import com.swara.music.utils.rememberPreference
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

private enum class StatsPeriodTab(val label: String) {
    WEEKLY("Mingguan"),
    MONTHLY("Bulanan"),
    YEARLY("Tahunan"),
    ALL_TIME("Sepanjang Waktu"),
}

private fun idMonthName(month: Int): String =
    Month.of(month).getDisplayName(JavaTextStyle.FULL, Locale("id", "ID"))

private fun formatMinutesLabel(ms: Long): String {
    val mins = (ms / 60_000L).coerceAtLeast(0L)
    return if (mins >= 60L) {
        val h = mins / 60L
        val m = mins % 60L
        if (m == 0L) "${h}j" else "${h}j ${m}m"
    } else {
        "$mins mnt"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(navController: NavController) {
    val pal = rememberSwaraPalette()
    val database = LocalDatabase.current
    val context = LocalContext.current
    val playerConnection = com.swara.music.LocalPlayerConnection.current
    val haptics = rememberSwaraHaptics()
    val scope = rememberCoroutineScope()
    val (username) = rememberPreference(UsernameKey, "Pendengar Swara")

    val today = remember { LocalDate.now() }
    var activeTab by rememberSaveable { mutableStateOf(StatsPeriodTab.MONTHLY) }
    var selectedYear by rememberSaveable { mutableIntStateOf(today.year) }
    var selectedMonth by rememberSaveable { mutableIntStateOf(today.monthValue) }

    var stats by remember { mutableStateOf<ListeningStats?>(null) }
    var loading by remember { mutableStateOf(true) }
    var genres by remember { mutableStateOf<List<String>>(emptyList()) }

    // Share 9:16 PNG sheet state
    var showShareDialog by remember { mutableStateOf(false) }
    var shareBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var shareBusy by remember { mutableStateOf(false) }

    LaunchedEffect(activeTab, selectedYear, selectedMonth) {
        loading = true
        val loaded = when (activeTab) {
            StatsPeriodTab.WEEKLY -> RecapRepository.loadWindow(
                db = database,
                fromDate = today.minusDays(6),
                toExclusive = today.plusDays(1),
                displayRange = StatsRange.weekOf(today.minusDays(6)),
            )
            StatsPeriodTab.MONTHLY -> RecapRepository.load(
                db = database,
                range = StatsRange(StatsRange.Kind.Month, selectedYear, selectedMonth),
            )
            StatsPeriodTab.YEARLY -> RecapRepository.load(
                db = database,
                range = StatsRange(StatsRange.Kind.Year, selectedYear, 1),
            )
            StatsPeriodTab.ALL_TIME -> {
                val first = RecapRepository.firstPlayDate(database) ?: today.minusYears(1)
                RecapRepository.loadWindow(
                    db = database,
                    fromDate = first,
                    toExclusive = today.plusDays(1),
                    displayRange = StatsRange.allTimeOf(today),
                )
            }
        }
        stats = loaded
        loading = false
        val genreShares = runCatching { RecapGenres.shares(context, loaded.topArtists) }.getOrNull()
        genres = genreShares?.map { it.name }?.take(6) ?: emptyList()
    }

    val periodSubtitle = when (activeTab) {
        StatsPeriodTab.WEEKLY -> "7 Hari Terakhir"
        StatsPeriodTab.MONTHLY -> "${idMonthName(selectedMonth)} $selectedYear"
        StatsPeriodTab.YEARLY -> "Tahun $selectedYear"
        StatsPeriodTab.ALL_TIME -> "Semua Waktu"
    }

    val topInset = WindowInsets.stableSystemBars.asPaddingValues().calculateTopPadding()

    fun openShareCard() {
        val current = stats ?: return
        if (current.isEmpty) {
            TopToaster.show("Belum ada riwayat mendengarkan untuk dibagikan")
            return
        }
        haptics.play(SwaraHaptic.Select)
        showShareDialog = true
        shareBusy = true
        scope.launch {
            shareBitmap = SwaraWrapShareRenderer.renderCard(
                context = context,
                stats = current,
                userName = username.ifBlank { "Pendengar Swara" },
                kind = WrapShareCardKind.STATS_SUMMARY,
                topGenreName = genres.firstOrNull(),
                topGenres = genres,
                highRes4k = false,
            )
            shareBusy = false
        }
    }

    val topArtUrl = stats?.topSongs?.firstOrNull()?.thumbnailUrl
        ?: stats?.topAlbums?.firstOrNull()?.thumbnailUrl
        ?: stats?.topArtists?.firstOrNull()?.thumbnailUrl

    val moodPrimary by androidx.compose.animation.animateColorAsState(
        targetValue = when (activeTab) {
            StatsPeriodTab.WEEKLY -> if (pal.isLight) Color(0xFF94A3B8) else Color(0xFF52525B)
            StatsPeriodTab.MONTHLY -> Color(0xFF6366F1)
            StatsPeriodTab.YEARLY -> Color(0xFFEC4899)
            StatsPeriodTab.ALL_TIME -> Color(0xFF14B8A6)
        },
        animationSpec = androidx.compose.animation.core.tween(480),
        label = "statsMoodPrimary",
    )
    val moodSecondary by androidx.compose.animation.animateColorAsState(
        targetValue = when (activeTab) {
            StatsPeriodTab.WEEKLY -> Color.Transparent
            StatsPeriodTab.MONTHLY -> Color(0xFF8B5CF6)
            StatsPeriodTab.YEARLY -> Color(0xFFF59E0B)
            StatsPeriodTab.ALL_TIME -> Color(0xFF3B82F6)
        },
        animationSpec = androidx.compose.animation.core.tween(480),
        label = "statsMoodSecondary",
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.bg),
    ) {
        // Swara v2.6.1: Dynamic color-mood atmospheric header gradient per period (monochrome Weekly -> vibrant Monthly/Yearly/All-Time)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
                .background(
                    Brush.verticalGradient(
                        0f to moodPrimary.copy(alpha = if (activeTab == StatsPeriodTab.WEEKLY) (if (pal.isLight) 0.08f else 0.14f) else (if (pal.isLight) 0.14f else 0.28f)),
                        0.48f to moodSecondary.copy(alpha = if (activeTab == StatsPeriodTab.WEEKLY) 0f else (if (pal.isLight) 0.06f else 0.12f)),
                        1f to Color.Transparent,
                    ),
                ),
        )
        // Swara v2.4.0: Clean Dotted-Grid Backdrop (adaptive Dark & Light Mode, replaces blurred artist photo)
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val dotColor = if (pal.isLight) {
                Color(0xFF0F172A).copy(alpha = 0.11f)
            } else {
                Color.White.copy(alpha = 0.10f)
            }
            val spacing = 18.dp.toPx()
            val radius = 1.25.dp.toPx()
            var y = spacing / 2f
            while (y < size.height) {
                var x = spacing / 2f
                while (x < size.width) {
                    drawCircle(
                        color = dotColor,
                        radius = radius,
                        center = androidx.compose.ui.geometry.Offset(x, y),
                    )
                    x += spacing
                }
                y += spacing
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(
                top = topInset + 14.dp,
                bottom = 148.dp,
                start = 20.dp,
                end = 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // 1. Top Header Bar
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(pal.card)
                                .border(1.dp, pal.cardBorder, CircleShape)
                                .clickable { navController.navigateUp() },
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Kembali",
                                tint = pal.textPrimary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "Statistik",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                color = pal.textPrimary,
                            )
                            Text(
                                text = periodSubtitle,
                                fontFamily = InterFontFamily,
                                fontSize = 12.5.sp,
                                color = pal.textSecondary,
                            )
                        }
                    }


                }
            }

            // 2. Filter 4 Periode: Mingguan | Bulanan | Tahunan | Sepanjang Waktu
            item(key = "periodTabs") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        StatsPeriodTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) pal.accentBg else pal.card)
                                    .border(1.dp, if (selected) Color.Transparent else pal.cardBorder, CircleShape)
                                    .clickable {
                                        haptics.play(SwaraHaptic.Select)
                                        activeTab = tab
                                    }
                                    .padding(horizontal = 15.dp, vertical = 9.dp),
                            ) {
                                Text(
                                    text = tab.label,
                                    fontFamily = InterFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = if (selected) pal.accentText else pal.textSecondary,
                                )
                            }
                        }
                    }

                    // Navigasi Bulan / Tahun Historis
                    if (activeTab == StatsPeriodTab.MONTHLY || activeTab == StatsPeriodTab.YEARLY) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(pal.card)
                                .border(1.dp, pal.cardBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        haptics.play(SwaraHaptic.Tick)
                                        if (activeTab == StatsPeriodTab.MONTHLY) {
                                            if (selectedMonth == 1) {
                                                selectedMonth = 12
                                                selectedYear -= 1
                                            } else {
                                                selectedMonth -= 1
                                            }
                                        } else {
                                            selectedYear -= 1
                                        }
                                    },
                            ) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Sebelumnya", tint = pal.textPrimary, modifier = Modifier.size(20.dp))
                            }
                            Text(
                                text = periodSubtitle,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = pal.textPrimary,
                            )
                            val canNext = if (activeTab == StatsPeriodTab.MONTHLY) {
                                selectedYear < today.year || (selectedYear == today.year && selectedMonth < today.monthValue)
                            } else {
                                selectedYear < today.year
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = canNext) {
                                        haptics.play(SwaraHaptic.Tick)
                                        if (activeTab == StatsPeriodTab.MONTHLY) {
                                            if (selectedMonth == 12) {
                                                selectedMonth = 1
                                                selectedYear += 1
                                            } else {
                                                selectedMonth += 1
                                            }
                                        } else {
                                            selectedYear += 1
                                        }
                                    },
                            ) {
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = "Berikutnya",
                                    tint = if (canNext) pal.textPrimary else pal.textMuted.copy(alpha = 0.4f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 3. Tombol Besar "Putar Swara Wrap" (Terpusat di Tab Statistik!)
            item(key = "wrapCta") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                colors = if (pal.isLight) {
                                    listOf(Color(0xFF0F172A), Color(0xFF1E3A5F))
                                } else {
                                    listOf(Color(0xFF1D283A), Color(0xFF0F172A))
                                },
                            ),
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                        .clickable {
                            haptics.play(SwaraHaptic.ToggleOn)
                            SwaraWrapPeriodBridge.pendingStats = stats
                            SwaraWrapPeriodBridge.pendingUserName = username.ifBlank { "Pendengar Swara" }
                            navController.navigate("recap")
                        }
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f)),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFF93C5FD),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "Putar Swara Wrap",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color.White,
                            )
                            Text(
                                text = "Kilas balik interaktif + lagu terbaik & kartu bagikan",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Putar",
                            tint = Color(0xFF0F172A),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            val s = stats
            if (loading && s == null) {
                item(key = "loading") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                    ) {
                        CircularProgressIndicator(color = pal.textPrimary, strokeWidth = 2.5.dp)
                    }
                }
            } else if (s == null || s.isEmpty) {
                item(key = "empty") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(pal.card)
                            .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
                            .padding(horizontal = 24.dp, vertical = 36.dp),
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = pal.textMuted, modifier = Modifier.size(38.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Belum ada data untuk $periodSubtitle",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = pal.textPrimary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Mulai putar musik favoritmu dan semua statistik akan dihitung otomatis secara lokal di perangkat ini.",
                            fontFamily = InterFontFamily,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = pal.textSecondary,
                        )
                    }
                }
            } else {
                // 4. Horizontal Carousel 4 Kartu Sorotan
                item(key = "highlights") {
                    val minutesTotal = (s.totalMs / 60_000L).coerceAtLeast(0L)
                    val topSong = s.topSongs.firstOrNull()
                    val topArtist = s.topArtists.firstOrNull()
                    val topAlbum = s.topAlbums.firstOrNull()

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        item(key = "hl_minutes") {
                            HighlightMetricCard(
                                pal = pal,
                                label = "MENIT DIDENGARKAN",
                                bigValue = "$minutesTotal",
                                subtitle = "${s.plays} putar · ${s.songCount} lagu · ${s.artistCount} artis",
                            )
                        }
                        if (topSong != null) {
                            item(key = "hl_song") {
                                HighlightMediaCard(
                                    pal = pal,
                                    label = "LAGU TERATAS",
                                    title = topSong.title,
                                    subtitle = "${topSong.artistName} · ${topSong.plays}x putar",
                                    imageUrl = topSong.thumbnailUrl,
                                    isCircle = false,
                                    onClick = {
                                        haptics.play(SwaraHaptic.Tap)
                                        playerConnection?.playQueue(
                                            com.swara.music.playback.queues.YouTubeQueue(
                                                endpoint = com.music.innertube.models.WatchEndpoint(videoId = topSong.id),
                                            ),
                                        )
                                    },
                                )
                            }
                        }
                        if (topArtist != null) {
                            item(key = "hl_artist") {
                                HighlightMediaCard(
                                    pal = pal,
                                    label = "ARTIS TERATAS",
                                    title = topArtist.name,
                                    subtitle = "${formatMinutesLabel(topArtist.playTimeMs)} · ${topArtist.plays} putar",
                                    imageUrl = topArtist.thumbnailUrl,
                                    isCircle = true,
                                    onClick = {
                                        haptics.play(SwaraHaptic.Tap)
                                        if (topArtist.id.isNotBlank()) navController.navigate("artist/${topArtist.id}")
                                    },
                                )
                            }
                        }
                        if (topAlbum != null) {
                            item(key = "hl_album") {
                                HighlightMediaCard(
                                    pal = pal,
                                    label = "ALBUM TERATAS",
                                    title = topAlbum.title,
                                    subtitle = topAlbum.artistName,
                                    imageUrl = topAlbum.thumbnailUrl,
                                    isCircle = false,
                                    onClick = {
                                        haptics.play(SwaraHaptic.Tap)
                                        if (topAlbum.id.isNotBlank()) navController.navigate("album/${topAlbum.id}")
                                    },
                                )
                            }
                        }
                    }
                }

                // 5. Lagu Teratas (Top 10)
                if (s.topSongs.isNotEmpty()) {
                    item(key = "topSongs") {
                        var expandTopSongs by remember { mutableStateOf(false) }
                        StatsSectionCard(pal = pal, title = "Lagu Teratas") {
                            Text(
                                text = "Tanpa kamu sadari, lagu-lagu ini yang paling sering menemanimu.",
                                fontFamily = InterFontFamily,
                                fontSize = 12.5.sp,
                                color = pal.textSecondary,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            val shownSongs = if (expandTopSongs) s.topSongs.take(10) else s.topSongs.take(5)
                            shownSongs.forEachIndexed { idx, song ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 7.dp),
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = if (idx == 0) Color(0xFF0F766E) else pal.textMuted,
                                        modifier = Modifier.width(24.dp),
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(pal.cardElevated),
                                    ) {
                                        if (!song.thumbnailUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = song.thumbnailUrl.resize(160, 160),
                                                contentDescription = song.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = pal.textMuted, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.5.sp,
                                            color = pal.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = song.artistName,
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            color = pal.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = formatMinutesLabel(song.playTimeMs),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = pal.textSecondary,
                                    )
                                }
                            }
                            if (s.topSongs.size > 5) {
                                Text(
                                    text = if (expandTopSongs) "Tampilkan lebih sedikit" else "Lihat selengkapnya",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = pal.textPrimary,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(pal.cardBorder.copy(alpha = 0.45f))
                                        .clickable { expandTopSongs = !expandTopSongs }
                                        .padding(vertical = 9.dp),
                                )
                            }
                        }
                    }
                }

                // 6. Artis Teratas (Top 10)
                if (s.topArtists.isNotEmpty()) {
                    item(key = "topArtists") {
                        var expandTopArtists by remember { mutableStateOf(false) }
                        StatsSectionCard(pal = pal, title = "Artis Teratas") {
                            Text(
                                text = "Dan ini dia artis yang paling setia menemanimu selama ini.",
                                fontFamily = InterFontFamily,
                                fontSize = 12.5.sp,
                                color = pal.textSecondary,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            val shownArtists = if (expandTopArtists) s.topArtists.take(10) else s.topArtists.take(5)
                            shownArtists.forEachIndexed { idx, artist ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 7.dp),
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = if (idx == 0) Color(0xFF0F766E) else pal.textMuted,
                                        modifier = Modifier.width(24.dp),
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(pal.cardElevated),
                                    ) {
                                        if (!artist.thumbnailUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = artist.thumbnailUrl.resize(160, 160),
                                                contentDescription = artist.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Icon(Icons.Rounded.Person, contentDescription = null, tint = pal.textMuted, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = artist.name,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.5.sp,
                                            color = pal.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${artist.plays} kali diputar",
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            color = pal.textSecondary,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = formatMinutesLabel(artist.playTimeMs),
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = pal.textSecondary,
                                    )
                                }
                            }
                            if (s.topArtists.size > 5) {
                                Text(
                                    text = if (expandTopArtists) "Tampilkan lebih sedikit" else "Lihat selengkapnya",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = pal.textPrimary,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(pal.cardBorder.copy(alpha = 0.45f))
                                        .clickable { expandTopArtists = !expandTopArtists }
                                        .padding(vertical = 9.dp),
                                )
                            }
                        }
                    }
                }

                // 7. Album Teratas (Daftar Vertikal Ringkas 1–5 seperti BitChord)
                if (s.topAlbums.isNotEmpty()) {
                    item(key = "topAlbums") {
                        var expandTopAlbums by remember { mutableStateOf(false) }
                        StatsSectionCard(pal = pal, title = "Album Teratas") {
                            val shownAlbums = if (expandTopAlbums) s.topAlbums.take(5) else s.topAlbums.take(3)
                            shownAlbums.forEachIndexed { idx, album ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 7.dp),
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = if (idx == 0) Color(0xFF0F766E) else pal.textMuted,
                                        modifier = Modifier.width(24.dp),
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(pal.cardElevated),
                                    ) {
                                        if (!album.thumbnailUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = album.thumbnailUrl.resize(180, 180),
                                                contentDescription = album.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = pal.textMuted, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = album.title,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            color = pal.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = album.artistName,
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            color = pal.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = formatMinutesLabel(album.playTimeMs),
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = pal.textPrimary,
                                        )
                                        Text(
                                            text = "${album.plays} putar",
                                            fontFamily = InterFontFamily,
                                            fontSize = 11.sp,
                                            color = pal.textMuted,
                                        )
                                    }
                                }
                            }
                            if (s.topAlbums.size > 3) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (expandTopAlbums) "Tampilkan lebih sedikit" else "Lihat selengkapnya",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = pal.textPrimary,
                                    modifier = Modifier
                                        .clickable { expandTopAlbums = !expandTopAlbums }
                                        .padding(vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                // 7b. Swara v2.6.0: Kartu Karakter Musikmu (tepat di bawah Album Teratas)
                item(key = "cosmicCharacterCard") {
                    val peakHour = remember(s.hourMs) {
                        s.hourMs.indices.maxByOrNull { s.hourMs[it] } ?: 20
                    }
                    val cosmicChar = remember(peakHour) { resolveCosmicCharacter(peakHour) }
                    SwaraCosmicCharacterCard(
                        character = cosmicChar,
                        forceDark = !pal.isLight,
                    )
                }

                // 8. Genre Teratas (Chip)
                if (genres.isNotEmpty()) {
                    item(key = "topGenres") {
                        var expandTopGenres by remember { mutableStateOf(false) }
                        val shownGenres = if (expandTopGenres) genres else genres.take(3)
                        StatsSectionCard(pal = pal, title = "Genre Teratas") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                shownGenres.forEach { genre ->
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(pal.cardElevated)
                                            .border(1.dp, pal.cardBorder, CircleShape)
                                            .padding(horizontal = 14.dp, vertical = 7.dp),
                                    ) {
                                        Text(
                                            text = genre,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.5.sp,
                                            color = pal.textPrimary,
                                        )
                                    }
                                }
                            }
                            if (genres.size > 3) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (expandTopGenres) "Tampilkan lebih sedikit" else "Lihat selengkapnya",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = pal.textPrimary,
                                    modifier = Modifier
                                        .clickable { expandTopGenres = !expandTopGenres }
                                        .padding(vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                // 9. Pola Mendengarkanmu (Grid 2x2)
                s.habits?.let { h ->
                    item(key = "habits") {
                        val dayFmt = remember { DateTimeFormatter.ofPattern("d MMM", Locale("id", "ID")) }
                        StatsSectionCard(pal = pal, title = "Pola Mendengarkanmu") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    HabitTile(pal, "Hari Aktif", "${h.activeDays} hari", Modifier.weight(1f))
                                    HabitTile(pal, "Streak Terpanjang", "${h.longestStreak} hari", Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    HabitTile(pal, "Sesi Terlama", formatMinutesLabel(h.longestSessionMs), Modifier.weight(1f))
                                    HabitTile(
                                        pal,
                                        "Hari Terbanyak",
                                        h.biggestDay?.format(dayFmt) ?: "-",
                                        Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "shareRecapBottomCta") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(pal.accentBg)
                            .clickable {
                                val current = stats ?: return@clickable
                                haptics.play(SwaraHaptic.Tap)
                                shareBitmap = null
                                showShareDialog = true
                                shareBusy = true
                                scope.launch {
                                    shareBitmap = SwaraWrapShareRenderer.renderCard(
                                        context = context,
                                        stats = current,
                                        userName = username.ifBlank { "Pendengar Swara" },
                                        kind = WrapShareCardKind.STATS_SUMMARY,
                                        topGenreName = genres.firstOrNull(),
                                        topGenres = genres,
                                        highRes4k = false,
                                    )
                                    shareBusy = false
                                }
                            }
                            .padding(vertical = 15.dp, horizontal = 18.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = pal.accentText,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Bagikan Kilas Balik",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = pal.accentText,
                        )
                    }
                }

                item(key = "localNote") {
                    Text(
                        text = "Dihitung secara lokal di perangkat ini dengan Swara.",
                        fontFamily = InterFontFamily,
                        fontSize = 11.5.sp,
                        color = pal.textMuted,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }

    if (showShareDialog) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showShareDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            BoxWithConstraints(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                    ) { showShareDialog = false },
            ) {
                val maxSheetHeight = (maxHeight * 0.90f).coerceAtLeast(360.dp)
                val maxPreviewHeight = (maxHeight * 0.56f).coerceIn(200.dp, 420.dp)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .heightIn(max = maxSheetHeight)
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(pal.card)
                        .border(1.dp, pal.cardBorder, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                        ) {}
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(pal.textMuted.copy(alpha = 0.45f)),
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Text(
                                text = "Bagikan Wrap",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = pal.textPrimary,
                            )
                            Text(
                                text = periodSubtitle,
                                fontFamily = InterFontFamily,
                                fontSize = 12.5.sp,
                                color = pal.textSecondary,
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(pal.cardElevated)
                                .clickable { showShareDialog = false },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Tutup",
                                tint = pal.textPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .heightIn(min = 190.dp, max = maxPreviewHeight)
                            .aspectRatio(9f / 16f, matchHeightConstraintsFirst = true)
                            .clip(RoundedCornerShape(20.dp))
                            .background(pal.cardElevated),
                    ) {
                        val bmp = shareBitmap
                        if (bmp != null && !bmp.isRecycled) {
                            androidx.compose.foundation.Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Pratinjau Kartu Wrap",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            CircularProgressIndicator(
                                color = pal.textPrimary,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(pal.cardElevated)
                                .border(1.dp, pal.cardBorder, CircleShape)
                                .clickable(enabled = !shareBusy) {
                                    val current = stats ?: return@clickable
                                    haptics.play(SwaraHaptic.Tap)
                                    scope.launch {
                                        shareBusy = true
                                        val bmp = SwaraWrapShareRenderer.renderCard(
                                            context = context,
                                            stats = current,
                                            userName = username,
                                            kind = WrapShareCardKind.STATS_SUMMARY,
                                            topGenreName = genres.firstOrNull(),
                                            topGenres = genres,
                                            highRes4k = true,
                                        )
                                        val saved = SwaraWrapShareRenderer.saveToGallery(context, bmp, "Swara_Wrap")
                                        shareBusy = false
                                        showShareDialog = false
                                        TopToaster.show(if (saved) "Disimpan ke Galeri." else "Gagal menyimpan gambar.")
                                    }
                                }
                                .padding(vertical = 13.dp),
                        ) {
                            Text(
                                text = if (shareBusy) "Menyiapkan..." else "Simpan",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = pal.textPrimary,
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(pal.accentBg)
                                .clickable(enabled = !shareBusy) {
                                    val current = stats ?: return@clickable
                                    haptics.play(SwaraHaptic.Tap)
                                    scope.launch {
                                        shareBusy = true
                                        val bmp = SwaraWrapShareRenderer.renderCard(
                                            context = context,
                                            stats = current,
                                            userName = username,
                                            kind = WrapShareCardKind.STATS_SUMMARY,
                                            topGenreName = genres.firstOrNull(),
                                            topGenres = genres,
                                            highRes4k = false,
                                        )
                                        val file = SwaraWrapShareRenderer.writeTempPng(context, bmp, "swara_wrap")
                                        shareBusy = false
                                        if (file != null) {
                                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "image/png"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Bagikan Wrap"))
                                        }
                                    }
                                }
                                .padding(vertical = 13.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = pal.accentText,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "Bagikan",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = pal.accentText,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun HighlightMetricCard(
    pal: SwaraPalette,
    label: String,
    bigValue: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
) {
    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .width(232.dp)
            .height(148.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1E1B4B), Color(0xFF3730A3), Color(0xFF1E3A8A)),
                ),
            )
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(16.dp),
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
            letterSpacing = 0.9.sp,
            color = Color.White.copy(alpha = 0.76f),
        )
        Text(
            text = bigValue,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 42.sp,
            color = Color.White,
            maxLines = 1,
        )
        Text(
            text = subtitle,
            fontFamily = InterFontFamily,
            fontSize = 11.5.sp,
            color = Color.White.copy(alpha = 0.80f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HighlightMediaCard(
    pal: SwaraPalette,
    label: String,
    title: String,
    subtitle: String,
    imageUrl: String?,
    isCircle: Boolean,
    onClick: (() -> Unit)? = null,
) {
    val gradientColors = when {
        label.contains("LAGU", ignoreCase = true) -> listOf(Color(0xFF881337), Color(0xFFBE123C), Color(0xFF4C0519))
        label.contains("ARTIS", ignoreCase = true) -> listOf(Color(0xFF581C87), Color(0xFF7E22CE), Color(0xFF3B0764))
        else -> listOf(Color(0xFF064E3B), Color(0xFF0F766E), Color(0xFF134E4A))
    }
    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .width(232.dp)
            .height(148.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(gradientColors))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                letterSpacing = 0.9.sp,
                color = Color.White.copy(alpha = 0.78f),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(if (isCircle) CircleShape else RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.14f)),
            ) {
                if (!imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = imageUrl.resize(160, 160),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = if (isCircle) Icons.Rounded.Person else Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Column {
            Text(
                text = title,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                fontFamily = InterFontFamily,
                fontSize = 11.5.sp,
                color = Color.White.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatsSectionCard(
    pal: SwaraPalette,
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(pal.card)
            .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
            .padding(16.dp),
    ) {
        Text(
            text = title,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            color = pal.textPrimary,
        )
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun HabitTile(
    pal: SwaraPalette,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(pal.cardElevated)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 11.5.sp,
            color = pal.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            color = pal.textPrimary,
            maxLines = 1,
        )
    }
}
