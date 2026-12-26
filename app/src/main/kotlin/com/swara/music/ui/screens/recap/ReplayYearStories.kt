package com.swara.music.ui.screens.recap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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

private const val STORY_SLIDES = 6
private const val STORY_DURATION_MS = 6800

private val StoryGradients = listOf(
    listOf(Color(0xFF1A120E), Color(0xFF3A2116), Color(0xFF0E0D0D)),
    listOf(Color(0xFF0E1620), Color(0xFF1B334B), Color(0xFF0B0E12)),
    listOf(Color(0xFF1B1020), Color(0xFF3D1D3B), Color(0xFF0E0C10)),
    listOf(Color(0xFF101A16), Color(0xFF1C3D31), Color(0xFF0C100E)),
    listOf(Color(0xFF1E1410), Color(0xFF472515), Color(0xFF0E0C0B)),
    listOf(Color(0xFF111114), Color(0xFF23222A), Color(0xFF0A0A0B)),
)

/**
 * Swara Replay Stories 9:16 interaktif ala BitChord:
 * - HorizontalPager (swipe kiri/kanan)
 * - Progress bar tersegmentasi otomatis
 * - Tap kanan lanjut, tap kiri mundur, tahan untuk jeda
 * - Tombol mute & cuplikan reff otomatis via RecapSnippetPlayer
 */
@Composable
fun ReplayYearStoriesDialog(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val db = LocalDatabase.current
    val username by rememberPreference(UsernameKey, defaultValue = "Pendengar")
    val profilePic by rememberPreference(ProfilePicUriKey, defaultValue = "")
    var stats by remember { mutableStateOf<ListeningStats?>(null) }
    var loading by remember { mutableStateOf(true) }
    var muted by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val snippetPlayer = remember(context, scope) { RecapSnippetPlayer(context, scope) }
    val pagerState = rememberPagerState(pageCount = { STORY_SLIDES })
    val progress = remember { Animatable(0f) }

    DisposableEffect(Unit) {
        onDispose { snippetPlayer.release() }
    }

    LaunchedEffect(db) {
        stats = runCatching {
            val avail = RecapRepository.recapFor(db, LocalDate.now(), force = true)
            (avail as? RecapAvailability.Ready)?.stats
                ?: RecapRepository.load(db, StatsRange.yearOf(LocalDate.now()))
        }.getOrNull()
        loading = false
    }

    // Putar cuplikan reff otomatis saat di slide Lagu #1 (page 3) & tidak muted
    LaunchedEffect(pagerState.currentPage, muted, stats) {
        val topSongId = stats?.topSongs?.firstOrNull()?.id
        if (pagerState.currentPage == 3 && !muted && !topSongId.isNullOrBlank()) {
            snippetPlayer.play(topSongId)
        } else {
            snippetPlayer.stop()
        }
    }

    LaunchedEffect(pagerState.currentPage, paused, loading) {
        if (loading || paused) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(STORY_DURATION_MS, easing = LinearEasing),
        )
        if (pagerState.currentPage < STORY_SLIDES - 1) {
            pagerState.animateScrollToPage(pagerState.currentPage + 1)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val palette = StoryGradients[pagerState.currentPage % StoryGradients.size]
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(palette))
                .pointerInput(pagerState.currentPage) {
                    detectTapGestures(
                        onLongPress = { paused = true },
                        onPress = {
                            tryAwaitRelease()
                            paused = false
                        },
                        onTap = { offset ->
                            scope.launch {
                                if (offset.x < size.width * 0.34f) {
                                    if (pagerState.currentPage > 0) {
                                        pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                    }
                                } else {
                                    if (pagerState.currentPage < STORY_SLIDES - 1) {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    } else {
                                        onDismiss()
                                    }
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
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    repeat(STORY_SLIDES) { idx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.22f)),
                        ) {
                            val frac = when {
                                idx < pagerState.currentPage -> 1f
                                idx == pagerState.currentPage -> progress.value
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

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "SWARA REPLAY",
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.6.sp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stats?.range?.label ?: LocalDate.now().year.toString(),
                            color = Color(0xFFD98A4E),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable { muted = !muted },
                        ) {
                            Text(if (muted) "🔇" else "🔊", fontSize = 13.sp)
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
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    if (loading) {
                        Text(
                            text = "Menyiapkan Swara Replay...",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    } else {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                        ) { slide ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                when (slide) {
                                    0 -> ReplayIntroSlideContent(username, profilePic.ifBlank { null }, stats)
                                    1 -> ReplayTopArtistContent(stats?.topArtists?.firstOrNull())
                                    2 -> ReplayTop5ArtistsContent(stats?.topArtists?.take(5).orEmpty())
                                    3 -> ReplayTopSongContent(stats?.topSongs?.firstOrNull())
                                    4 -> ReplayTop5SongsContent(stats?.topSongs?.take(5).orEmpty())
                                    else -> ReplayCard(
                                        username = username,
                                        periodLabel = stats?.range?.label ?: LocalDate.now().year.toString(),
                                        totalMinutes = ((stats?.totalMs ?: 0L) / 60_000L).coerceAtLeast(0L),
                                        topArtist = stats?.topArtists?.firstOrNull()?.name ?: "-",
                                        topSong = stats?.topSongs?.firstOrNull()?.title ?: "-",
                                        onClick = onDismiss,
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = if (pagerState.currentPage == STORY_SLIDES - 1) {
                        "Ketuk kartu untuk tutup"
                    } else {
                        "Swipe / ketuk kanan lanjut • Tahan untuk jeda"
                    },
                    color = Color.White.copy(alpha = 0.54f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ReplayIntroSlideContent(username: String, photo: String?, stats: ListeningStats?) {
    val minutes = ((stats?.totalMs ?: 0L) / 60_000L).coerceAtLeast(0L)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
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
        Text("Hai, ${username.ifBlank { "Kamu" }}", color = Color.White.copy(alpha = 0.8f), fontSize = 16.sp)
        Text("$minutes menit", color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Black)
        Text(
            text = "${stats?.songCount ?: 0} lagu • ${stats?.artistCount ?: 0} artis menemanimu",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ReplayTopArtistContent(artist: RecapArtist?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("ARTIS #1", color = Color(0xFFD98A4E), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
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
        Text(artist?.name ?: "Belum ada data", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (artist != null) {
            Text("${artist.playTimeMs / 60_000L} menit • ${artist.plays}x diputar", color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp)
        }
    }
}

@Composable
private fun ReplayTop5ArtistsContent(artists: List<RecapArtist>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Text("Top 5 Artis", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(4.dp))
        artists.forEachIndexed { idx, artist ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text("${idx + 1}", color = if (idx == 0) Color(0xFFD98A4E) else Color.White.copy(alpha = 0.6f), fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(26.dp))
                AsyncImage(model = artist.thumbnailUrl, contentDescription = artist.name, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(artist.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${artist.playTimeMs / 60_000L} menit", color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun ReplayTopSongContent(song: RecapSong?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("LAGU #1 • CUPLIKAN REFF", color = Color(0xFFD98A4E), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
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
        Text(song?.title ?: "Belum ada data", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(song?.artistName ?: "", color = Color.White.copy(alpha = 0.72f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (song != null) {
            Text("${song.plays}x diputar • ${song.playTimeMs / 60_000L} menit", color = Color(0xFFD98A4E), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ReplayTop5SongsContent(songs: List<RecapSong>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Text("Top 5 Lagu", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(4.dp))
        songs.forEachIndexed { idx, song ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text("${idx + 1}", color = if (idx == 0) Color(0xFFD98A4E) else Color.White.copy(alpha = 0.6f), fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(26.dp))
                AsyncImage(model = song.thumbnailUrl, contentDescription = song.title, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.1f)))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(song.title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${song.plays}x • ${song.playTimeMs / 60_000L} mnt", color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp)
                }
            }
        }
    }
}
