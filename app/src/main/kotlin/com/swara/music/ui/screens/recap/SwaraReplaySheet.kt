package com.swara.music.ui.screens.recap

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.swara.music.LocalDatabase
import com.swara.music.constants.ProfilePicUriKey
import com.swara.music.constants.UsernameKey
import com.swara.music.utils.rememberPreference
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val REPLAY_SLIDE_COUNT = 6
private const val REPLAY_SLIDE_MS = 6500

private val ReplayPalettes = listOf(
    listOf(Color(0xFF14110F), Color(0xFF2B1D14), Color(0xFF0E0E10)),
    listOf(Color(0xFF0F1620), Color(0xFF193047), Color(0xFF0C0E12)),
    listOf(Color(0xFF1A1120), Color(0xFF391D3A), Color(0xFF0E0C10)),
    listOf(Color(0xFF101916), Color(0xFF1B3A2F), Color(0xFF0C100E)),
    listOf(Color(0xFF1E1410), Color(0xFF472515), Color(0xFF0E0C0B)),
    listOf(Color(0xFF111113), Color(0xFF202026), Color(0xFF0A0A0B)),
)

/**
 * Swara Wrap / Replay Stories gaya BitChord — penuh layar, progres bar story,
 * transisi mulus, tap kiri/kanan, tahan untuk jeda, dan kartu ringkasan bersih.
 */
@Composable
fun SwaraReplayDialog(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val db = LocalDatabase.current
    val username by rememberPreference(UsernameKey, defaultValue = "Pendengar")
    val profilePic by rememberPreference(ProfilePicUriKey, defaultValue = "")
    var stats by remember { mutableStateOf<ListeningStats?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(db) {
        stats = runCatching {
            val avail = RecapRepository.recapFor(db, LocalDate.now(), force = true)
            (avail as? RecapAvailability.Ready)?.stats ?: RecapRepository.load(db, StatsRange.monthOf(LocalDate.now()))
        }.getOrNull()
        loading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        var page by remember { mutableIntStateOf(0) }
        var paused by remember { mutableStateOf(false) }
        val progress = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()

        LaunchedEffect(page, paused, loading) {
            if (loading || paused) return@LaunchedEffect
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(REPLAY_SLIDE_MS, easing = LinearEasing),
            )
            if (page < REPLAY_SLIDE_COUNT - 1) {
                page += 1
            }
        }

        val colors = ReplayPalettes[page % ReplayPalettes.size]
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(colors))
                .pointerInput(page) {
                    detectTapGestures(
                        onLongPress = { paused = true },
                        onPress = {
                            tryAwaitRelease()
                            paused = false
                        },
                        onTap = { offset ->
                            val isLeft = offset.x < size.width * 0.34f
                            if (isLeft) {
                                if (page > 0) page -= 1
                            } else {
                                if (page < REPLAY_SLIDE_COUNT - 1) {
                                    page += 1
                                } else {
                                    onDismiss()
                                }
                            }
                            scope.launch { progress.snapTo(0f) }
                        },
                    )
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                // Segmented story progress bars ala BitChord / Apple Music Replay
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    repeat(REPLAY_SLIDE_COUNT) { idx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.22f)),
                        ) {
                            val frac = when {
                                idx < page -> 1f
                                idx == page -> progress.value
                                else -> 0f
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(frac.coerceIn(0f, 1f))
                                    .background(Color.White),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Header ringkas
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "SWARA REPLAY",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stats?.range?.label ?: "Rekap",
                            color = Color(0xFFD98A4E),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(onClick = onDismiss),
                    ) {
                        Text("✕", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Konten slide dengan transisi halus
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    if (loading) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Menyiapkan Replay kamu...",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    } else {
                        AnimatedContent(
                            targetState = page,
                            transitionSpec = {
                                (fadeIn(tween(340)) + slideInHorizontally(tween(380)) { it / 6 }) togetherWith
                                    (fadeOut(tween(240)) + slideOutHorizontally(tween(320)) { -it / 8 })
                            },
                            label = "replaySlide",
                        ) { slide ->
                            when (slide) {
                                0 -> ReplayIntroSlide(
                                    username = username.ifBlank { "Kamu" },
                                    photo = profilePic.ifBlank { null },
                                    totalMs = stats?.totalMs ?: 0L,
                                    rangeLabel = stats?.range?.label ?: "Bulan Ini",
                                )
                                1 -> ReplayTopArtistSlide(
                                    artist = stats?.topArtists?.firstOrNull(),
                                )
                                2 -> ReplayTop5ArtistsSlide(
                                    artists = stats?.topArtists?.take(5).orEmpty(),
                                )
                                3 -> ReplayTopSongSlide(
                                    song = stats?.topSongs?.firstOrNull(),
                                )
                                4 -> ReplayTop5SongsSlide(
                                    songs = stats?.topSongs?.take(5).orEmpty(),
                                )
                                else -> ReplaySummarySlide(
                                    username = username.ifBlank { "Kamu" },
                                    stats = stats,
                                )
                            }
                        }
                    }
                }

                // Footer petunjuk halus
                Text(
                    text = if (page == REPLAY_SLIDE_COUNT - 1) "Ketuk untuk tutup" else "Ketuk kanan lanjut • Tahan untuk jeda",
                    color = Color.White.copy(alpha = 0.52f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ReplayIntroSlide(
    username: String,
    photo: String?,
    totalMs: Long,
    rangeLabel: String,
) {
    val minutes = (totalMs / 60_000L).coerceAtLeast(0L)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (photo != null) {
            AsyncImage(
                model = photo,
                contentDescription = username,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .border(2.dp, Color(0xFFD98A4E), CircleShape),
            )
        }
        Text(
            text = "Hai, $username",
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = "$minutes menit",
            color = Color.White,
            fontSize = 48.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 52.sp,
        )
        Text(
            text = "musik menemanimu di $rangeLabel",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ReplayTopArtistSlide(artist: RecapArtist?) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = "Artis #1 Kamu",
            color = Color(0xFFD98A4E),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
        AsyncImage(
            model = artist?.thumbnailUrl,
            contentDescription = artist?.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(180.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.5.dp, Color.White.copy(alpha = 0.25f), CircleShape),
        )
        Text(
            text = artist?.name ?: "Belum ada data",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (artist != null) {
            Text(
                text = "${artist.playTimeMs / 60_000L} menit didengarkan",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 14.sp,
            )
        }
    }
}

@Composable
private fun ReplayTop5ArtistsSlide(artists: List<RecapArtist>) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = "Top 5 Artis",
            color = Color.White,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Spacer(Modifier.height(4.dp))
        if (artists.isEmpty()) {
            Text("Putar beberapa lagu dulu untuk melihat daftar artis teratas.", color = Color.White.copy(alpha = 0.65f))
        } else {
            artists.forEachIndexed { idx, artist ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "${idx + 1}",
                        color = if (idx == 0) Color(0xFFD98A4E) else Color.White.copy(alpha = 0.6f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(26.dp),
                    )
                    AsyncImage(
                        model = artist.thumbnailUrl,
                        contentDescription = artist.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.1f)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artist.name,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${artist.playTimeMs / 60_000L} menit",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplayTopSongSlide(song: RecapSong?) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = "Lagu #1 Kamu",
            color = Color(0xFFD98A4E),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
        AsyncImage(
            model = song?.thumbnailUrl,
            contentDescription = song?.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(210.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(24.dp)),
        )
        Text(
            text = song?.title ?: "Belum ada data",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song?.artistName ?: "",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (song != null) {
            Text(
                text = "${song.plays}x diputar • ${song.playTimeMs / 60_000L} menit",
                color = Color(0xFFD98A4E),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ReplayTop5SongsSlide(songs: List<RecapSong>) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = "Top 5 Lagu",
            color = Color.White,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Spacer(Modifier.height(4.dp))
        if (songs.isEmpty()) {
            Text("Belum ada lagu yang cukup sering diputar.", color = Color.White.copy(alpha = 0.65f))
        } else {
            songs.forEachIndexed { idx, song ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "${idx + 1}",
                        color = if (idx == 0) Color(0xFFD98A4E) else Color.White.copy(alpha = 0.6f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(26.dp),
                    )
                    AsyncImage(
                        model = song.thumbnailUrl,
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.1f)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${song.plays}x • ${song.playTimeMs / 60_000L} mnt",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplaySummarySlide(
    username: String,
    stats: ListeningStats?,
) {
    val totalMinutes = ((stats?.totalMs ?: 0L) / 60_000L).coerceAtLeast(0L)
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF141210))
            .border(1.dp, Color(0xFF2D2A26), RoundedCornerShape(24.dp))
            .padding(24.dp),
    ) {
        Text(
            text = "SWARA REPLAY • ${stats?.range?.label?.uppercase() ?: "REKAP"}",
            color = Color(0xFFD98A4E),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
        )
        Text(
            text = username,
            color = Color.White,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            SummaryStat("Menit", "$totalMinutes")
            SummaryStat("Lagu Unik", "${stats?.songCount ?: 0}")
            SummaryStat("Artis Unik", "${stats?.artistCount ?: 0}")
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Artis #1: ${stats?.topArtists?.firstOrNull()?.name ?: "-"}",
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = "Lagu #1: ${stats?.topSongs?.firstOrNull()?.title ?: "-"}",
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun SummaryStat(label: String, value: String) {
    Column {
        Text(value, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White.copy(alpha = 0.56f), fontSize = 12.sp)
    }
}
