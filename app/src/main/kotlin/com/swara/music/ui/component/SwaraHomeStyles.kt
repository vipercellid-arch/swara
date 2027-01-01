// SwaraHomeStyles.kt — Swara v2.6.0: 3 Gaya Beranda Baru (Bento, Showcase, Pulse)

package com.swara.music.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.swara.music.R
import com.swara.music.db.entities.Album
import com.swara.music.db.entities.LocalItem
import com.swara.music.db.entities.Playlist
import com.swara.music.db.entities.Song
import com.swara.music.ui.theme.activeSwaraFontFamily
import com.swara.music.ui.utils.stableSystemBars

private val SwaraHomeInset = 18.dp

/**
 * Opsi 1: Gaya Beranda BENTO (Editorial Bento Grid)
 * Grid asimetris 2 kolom: kiri kartu besar "Lanjutkan", kanan tumpukan kartu kaca "Lagu Disukai" & "Mix Harian".
 */
@Composable
fun SwaraBentoHomeTop(
    featuredSong: Song?,
    recentSongs: List<Song>,
    likedCount: Int,
    onPlaySong: (Song) -> Unit,
    onOpenLiked: () -> Unit,
    onShuffleMix: () -> Unit,
    modifier: Modifier = Modifier,
    currentMedia: com.swara.music.models.MediaMetadata? = null,
    isPlaying: Boolean = false,
    onTogglePlayPause: (() -> Unit)? = null,
) {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val font = activeSwaraFontFamily()
    val topInset = WindowInsets.stableSystemBars.asPaddingValues().calculateTopPadding()
    val cardBg = if (isLight) Color(0xFFFFFFFF) else Color(0xFF121212)
    val cardBorder = if (isLight) Color(0xFFE2E5EE) else Color(0xFF222222)
    val textPrimary = if (isLight) Color(0xFF101218) else Color.White
    val textSecondary = if (isLight) Color(0xFF5A6070) else Color(0xFFA1A1A6)
    val collageUrls = remember(recentSongs) {
        recentSongs.mapNotNull { it.thumbnailUrl }.distinct().take(4)
    }
    val activeTitle = currentMedia?.title ?: featuredSong?.title
    val activeArtist = currentMedia?.artists?.joinToString(", ") { it.name }
        ?: featuredSong?.artists?.joinToString(", ") { it.name }
        ?: "Swara"
    val activeThumb = currentMedia?.thumbnailUrl ?: featuredSong?.thumbnailUrl
    val isCurrentActive = currentMedia != null

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val isWideTablet = maxWidth >= 600.dp
        val heroHeight = if (isWideTablet) 244.dp else 228.dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = topInset + if (isWideTablet) 68.dp else 72.dp, start = SwaraHomeInset, end = SwaraHomeInset, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Kartu Kiri: Lanjutkan (Live-synced ke lagu aktif, sampul proporsional 1:1 di Tablet)
            Box(
                modifier = Modifier
                    .weight(if (isWideTablet) 1.05f else 1.06f)
                    .fillMaxHeight()
                    .shadow(if (isLight) 6.dp else 0.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.07f), spotColor = Color.Black.copy(alpha = 0.07f))
                    .clip(RoundedCornerShape(24.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                    .clickable(enabled = isCurrentActive || featuredSong != null) {
                        if (isCurrentActive && onTogglePlayPause != null) {
                            onTogglePlayPause()
                        } else {
                            featuredSong?.let(onPlaySong)
                        }
                    }
                    .padding(14.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.swara_home_continue),
                        fontFamily = font,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        color = textSecondary,
                    )
                    Box(
                        modifier = Modifier
                            .then(
                                if (isWideTablet) Modifier.height(132.dp).aspectRatio(1f).align(Alignment.CenterHorizontally)
                                else Modifier.fillMaxWidth().weight(1f)
                            )
                            .padding(vertical = 8.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isLight) Color(0xFFECEEF4) else Color(0xFF1A1A1A)),
                    ) {
                        if (activeThumb != null) {
                            AsyncImage(
                                model = activeThumb,
                                contentDescription = activeTitle ?: "",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = null,
                                tint = textSecondary,
                                modifier = Modifier
                                    .size(34.dp)
                                    .align(Alignment.Center),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeTitle ?: stringResource(R.string.swara_home_ready_play),
                                fontFamily = font,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = activeArtist,
                                fontFamily = font,
                                fontSize = 11.5.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (isLight) Color(0xFF101218) else Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isCurrentActive && isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.play),
                                tint = if (isLight) Color.White else Color.Black,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }

            // Kolom Kanan: 2 Kartu Kaca Bertumpuk
            Column(
                modifier = Modifier
                    .weight(0.94f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Kartu Atas: Lagu Disukai
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .shadow(if (isLight) 5.dp else 0.dp, RoundedCornerShape(22.dp), ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.06f))
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                        .clickable(onClick = onOpenLiked)
                        .padding(14.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.liked_songs),
                                fontFamily = font,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.swara_song_count_short, likedCount),
                                fontFamily = font,
                                fontSize = 11.5.sp,
                                color = textSecondary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF4D6D).copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = Color(0xFFFF4D6D),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                // Kartu Bawah: Mix Harian (Kolase 2x2)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .shadow(if (isLight) 5.dp else 0.dp, RoundedCornerShape(22.dp), ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.06f))
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                        .clickable(onClick = onShuffleMix)
                        .padding(14.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.swara_home_daily_mix),
                            fontFamily = font,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                tint = textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                val slots = if (collageUrls.isNotEmpty()) collageUrls.take(3) else listOf("", "")
                                slots.forEach { url ->
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (isLight) Color(0xFFE5E8F0) else Color(0xFF232530)),
                                    ) {
                                        if (url.isNotBlank()) {
                                            AsyncImage(
                                                model = url,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (isWideTablet) {
                // Kolom 3 Khusus Tablet Landscape: Grid Cepat 2x2 Baru Diputar
                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                        .shadow(if (isLight) 5.dp else 0.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.06f))
                        .clip(RoundedCornerShape(24.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.recently_played),
                        fontFamily = font,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val quickFour = remember(recentSongs) { recentSongs.take(4) }
                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (rowIdx in 0 until 2) {
                            Row(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                for (colIdx in 0 until 2) {
                                    val s = quickFour.getOrNull(rowIdx * 2 + colIdx)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isLight) Color(0xFFECEEF4) else Color(0xFF1A1A1A))
                                            .clickable(enabled = s != null) { s?.let(onPlaySong) },
                                    ) {
                                        if (s?.thumbnailUrl != null) {
                                            AsyncImage(
                                                model = s.thumbnailUrl,
                                                contentDescription = s.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

/**
 * Opsi 2: Gaya Beranda SHOWCASE (Cinematic Hero Spotlight)
 * Kartu Hero lebar penuh dengan sampul album, overlay kaca halus, tombol Putar + Acak, dan chip suasana.
 */
@Composable
fun SwaraShowcaseHomeTop(
    featuredSong: Song?,
    onPlayFeatured: (Song) -> Unit,
    onShuffleAll: () -> Unit,
    onMoodChipClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val font = activeSwaraFontFamily()
    val topInset = WindowInsets.stableSystemBars.asPaddingValues().calculateTopPadding()
    val chipBg = if (isLight) Color.White else Color(0xFF171820)
    val chipBorder = if (isLight) Color(0xFFE2E5EE) else Color.White.copy(alpha = 0.10f)
    val chipText = if (isLight) Color(0xFF101218) else Color.White.copy(alpha = 0.88f)
    var selectedMood by remember { mutableStateOf<String?>(null) }
    val moods = listOf(
        stringResource(R.string.swara_mood_chill),
        stringResource(R.string.swara_mood_focus),
        stringResource(R.string.swara_mood_energy),
        stringResource(R.string.swara_mood_local),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = topInset + 76.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SwaraHomeInset)
                .height(236.dp)
                .shadow(if (isLight) 10.dp else 0.dp, RoundedCornerShape(26.dp), ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.12f))
                .clip(RoundedCornerShape(26.dp))
                .background(if (isLight) Color(0xFF1E2230) else Color(0xFF14151C))
                .clickable(enabled = featuredSong != null) {
                    featuredSong?.let(onPlayFeatured)
                },
        ) {
            if (featuredSong?.thumbnailUrl != null) {
                AsyncImage(
                    model = featuredSong.thumbnailUrl,
                    contentDescription = featuredSong.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.08f),
                            0.42f to Color.Black.copy(alpha = 0.35f),
                            1f to Color.Black.copy(alpha = 0.84f),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = stringResource(R.string.swara_home_spotlight),
                        fontFamily = font,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = Color.White,
                    )
                }
                Text(
                    text = featuredSong?.title ?: stringResource(R.string.swara_home_ready_play),
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = featuredSong?.artists?.joinToString(", ") { it.name } ?: "Swara",
                    fontFamily = font,
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(enabled = featuredSong != null) {
                                featuredSong?.let(onPlayFeatured)
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.play),
                            fontFamily = font,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = Color.Black,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                            .border(0.85.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                            .clickable(onClick = onShuffleAll),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.shuffle),
                            fontFamily = font,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            color = Color.White,
                        )
                    }
                }
            }
        }

        // Chip Suasana
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = SwaraHomeInset),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            moods.forEach { mood ->
                val active = selectedMood == mood
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (active) {
                                if (isLight) Color(0xFF101218) else Color.White
                            } else {
                                chipBg
                            },
                        )
                        .border(1.dp, if (active) Color.Transparent else chipBorder, CircleShape)
                        .clickable {
                            selectedMood = if (active) null else mood
                            onMoodChipClick(mood)
                        }
                        .padding(horizontal = 15.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = mood,
                        fontFamily = font,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.5.sp,
                        color = if (active) {
                            if (isLight) Color.White else Color.Black
                        } else {
                            chipText
                        },
                    )
                }
            }
        }
    }
}

/**
 * Opsi 3: Gaya Beranda PULSE (Minimalist Quick-Play)
 * Grid 2x2 ubin kapsul putar cepat + chip pintasan + daftar Mulai Mendengarkan ultra-bersih.
 */
@Composable
fun SwaraPulseHomeTop(
    quickItems: List<LocalItem>,
    startSongs: List<Song>,
    onQuickItemClick: (LocalItem) -> Unit,
    onSongClick: (Song) -> Unit,
    onSongMenu: (Song) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenLiked: () -> Unit,
    onShuffleMix: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val font = activeSwaraFontFamily()
    val topInset = WindowInsets.stableSystemBars.asPaddingValues().calculateTopPadding()
    val tileBg = if (isLight) Color.White else Color(0xFF15161D)
    val tileBorder = if (isLight) Color(0xFFE2E5EE) else Color.White.copy(alpha = 0.08f)
    val textPrimary = if (isLight) Color(0xFF101218) else Color.White
    val textSecondary = if (isLight) Color(0xFF5A6070) else Color.White.copy(alpha = 0.60f)
    val dividerColor = if (isLight) Color(0xFFE6E8F0) else Color.White.copy(alpha = 0.07f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = topInset + 76.dp, start = SwaraHomeInset, end = SwaraHomeInset, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 2x2 Quick-Resume Pill Tiles
        val tiles = quickItems.take(4)
        if (tiles.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                tiles.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        pair.forEach { item ->
                            val thumb = when (item) {
                                is Playlist -> item.thumbnails.firstOrNull()
                                is Album -> item.thumbnailUrl
                                else -> item.thumbnailUrl
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .shadow(if (isLight) 4.dp else 0.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = 0.05f), spotColor = Color.Black.copy(alpha = 0.05f))
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(tileBg)
                                    .border(1.dp, tileBorder, RoundedCornerShape(16.dp))
                                    .clickable { onQuickItemClick(item) }
                                    .padding(horizontal = 7.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isLight) Color(0xFFECEEF4) else Color(0xFF22242E)),
                                ) {
                                    if (!thumb.isNullOrBlank()) {
                                        AsyncImage(
                                            model = thumb,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                Text(
                                    text = item.title,
                                    fontFamily = font,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // Quick Shortcut Pills
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            listOf(
                stringResource(R.string.swara_quick_downloaded) to onOpenDownloads,
                stringResource(R.string.swara_quick_favorites) to onOpenLiked,
                stringResource(R.string.swara_home_daily_mix) to onShuffleMix,
            ).forEach { (label, action) ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tileBg)
                        .border(1.dp, tileBorder, CircleShape)
                        .clickable(onClick = action)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = label,
                        fontFamily = font,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.5.sp,
                        color = textPrimary,
                    )
                }
            }
        }

        // Airy Borderless "Mulai Mendengarkan" List
        if (startSongs.isNotEmpty()) {
            Text(
                text = stringResource(R.string.home_start_listening),
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = textPrimary,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                startSongs.take(4).forEachIndexed { idx, song ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSongClick(song) }
                            .padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AsyncImage(
                            model = song.thumbnailUrl,
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (isLight) Color(0xFFECEEF4) else Color(0xFF1F212A)),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                fontFamily = font,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = song.artists.joinToString(", ") { it.name },
                                fontFamily = font,
                                fontSize = 12.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { onSongMenu(song) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = null,
                                tint = textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (idx < startSongs.take(4).lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.6.dp)
                                .background(dividerColor),
                        )
                    }
                }
            }
        }
    }
}
