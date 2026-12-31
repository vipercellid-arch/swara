// SwaraEditorialLibraryGrid.kt — Swara v2.4.0 Pustaka Opsi A (Swara Editorial Grid)
package com.swara.music.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.swara.music.R
import com.swara.music.db.entities.Song
import com.swara.music.ui.screens.search.SearchHorizontalPadding
import com.swara.music.ui.theme.SwaraPalette
import com.swara.music.ui.theme.activeSwaraFontFamily
import com.swara.music.ui.theme.rememberSwaraPalette
import com.swara.music.ui.utils.resize

/**
 * Renders the approved Swara v2.4.0 Pustaka Opsi A (Swara Editorial Grid):
 * 1. Hero Card "Lagu Disukai" with 2x2 cover collage + glass Putar / Acak pills
 * 2. 2x2 Bento Grid (Playlist, Album, Artis, Tanpa Internet) with counts & cover collages
 * 3. Horizontal 3-Pill Utility Row (Cache, Musik Lokal, + Impor)
 * 4. "Baru Ditambahkan" playable song rows
 */
internal fun LazyListScope.swaraEditorialLibraryContent(
    songs: List<Song>,
    likedSongs: List<Song>,
    playlistCount: Int,
    playlistCovers: List<String?>,
    albumCount: Int,
    albumCovers: List<String?>,
    artistCount: Int,
    artistCovers: List<String?>,
    nowPlayingId: String?,
    onOpenLiked: () -> Unit,
    onPlayLiked: () -> Unit,
    onShuffleLiked: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenAlbums: () -> Unit,
    onOpenArtists: () -> Unit,
    onOpenOffline: () -> Unit,
    onOpenCache: () -> Unit,
    onOpenLocal: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenAllSongs: () -> Unit,
    onPlayRecentSong: (Song, Int) -> Unit,
    onSongMenu: (Song) -> Unit,
) {
    val heroSongs = likedSongs.ifEmpty { songs }
    val heroTitle = if (likedSongs.isNotEmpty()) "Lagu Disukai" else "Lagu kamu"
    val heroSubtitle = if (likedSongs.isNotEmpty()) {
        "${likedSongs.size} lagu disukai · ${songs.size} total"
    } else {
        "${songs.size} lagu di pustaka"
    }
    val heroCovers = heroSongs.take(4).map { it.song.thumbnailUrl }

    // 1. Hero Card "Lagu Disukai"
    item(key = "swara_editorial_hero") {
        val pal = rememberSwaraPalette()
        val font = activeSwaraFontFamily()
        val cardBg = if (pal.isLight) Color.White.copy(alpha = 0.88f) else pal.card.copy(alpha = 0.86f)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SearchHorizontalPadding, vertical = 6.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(cardBg)
                .border(1.dp, pal.cardBorder, RoundedCornerShape(24.dp))
                .clickable(onClick = onOpenLiked)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SwaraEditorialCollage(
                    urls = heroCovers,
                    size = 64.dp,
                    fallbackIcon = R.drawable.favorite,
                    pal = pal,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = heroTitle,
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = pal.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = heroSubtitle,
                        fontFamily = font,
                        fontSize = 13.sp,
                        color = pal.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.navigate_next),
                    contentDescription = null,
                    tint = pal.textMuted,
                    modifier = Modifier.size(20.dp),
                )
            }

            if (heroSongs.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(pal.accentBg)
                            .clickable(onClick = onPlayLiked)
                            .padding(vertical = 11.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.play),
                            contentDescription = null,
                            tint = pal.accentText,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Putar",
                            fontFamily = font,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = pal.accentText,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(pal.cardElevated)
                            .border(1.dp, pal.cardBorder, RoundedCornerShape(999.dp))
                            .clickable(onClick = onShuffleLiked)
                            .padding(vertical = 11.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.shuffle),
                            contentDescription = null,
                            tint = pal.textPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Acak",
                            fontFamily = font,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            color = pal.textPrimary,
                        )
                    }
                }
            }
        }
    }

    // 2. 2x2 Bento Grid (Playlist, Album, Artis, Tanpa Internet)
    item(key = "swara_editorial_bento_grid") {
        val pal = rememberSwaraPalette()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SearchHorizontalPadding, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SwaraBentoCategoryCard(
                    title = "Playlist",
                    countLabel = "$playlistCount daftar",
                    iconRes = R.drawable.queue_music,
                    covers = playlistCovers,
                    circularCovers = false,
                    pal = pal,
                    onClick = onOpenPlaylists,
                    modifier = Modifier.weight(1f),
                )
                SwaraBentoCategoryCard(
                    title = "Album",
                    countLabel = "$albumCount album",
                    iconRes = R.drawable.album,
                    covers = albumCovers,
                    circularCovers = false,
                    pal = pal,
                    onClick = onOpenAlbums,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SwaraBentoCategoryCard(
                    title = "Artis",
                    countLabel = "$artistCount artis",
                    iconRes = R.drawable.artist,
                    covers = artistCovers,
                    circularCovers = true,
                    pal = pal,
                    onClick = onOpenArtists,
                    modifier = Modifier.weight(1f),
                )
                SwaraBentoCategoryCard(
                    title = "Tanpa Internet",
                    countLabel = "Unduhan",
                    iconRes = R.drawable.download,
                    covers = emptyList(),
                    circularCovers = false,
                    pal = pal,
                    onClick = onOpenOffline,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    // 3. Horizontal 3-Pill Utility Row (Cache, Musik Lokal, + Impor)
    item(key = "swara_editorial_utility_pills") {
        val pal = rememberSwaraPalette()
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SearchHorizontalPadding, vertical = 6.dp),
        ) {
            SwaraUtilityPill(
                label = "Cache",
                iconRes = R.drawable.cached,
                pal = pal,
                onClick = onOpenCache,
                modifier = Modifier.weight(1f),
            )
            SwaraUtilityPill(
                label = "Musik Lokal",
                iconRes = R.drawable.library_music,
                pal = pal,
                onClick = onOpenLocal,
                modifier = Modifier.weight(1f),
            )
            SwaraUtilityPill(
                label = "+ Impor",
                iconRes = R.drawable.add,
                pal = pal,
                onClick = onOpenImport,
                modifier = Modifier.weight(1f),
            )
        }
    }

    // 4. "Baru Ditambahkan" Playable Rows
    if (songs.isNotEmpty()) {
        val recent = songs.take(12)
        item(key = "swara_editorial_recent_header") {
            val pal = rememberSwaraPalette()
            val font = activeSwaraFontFamily()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SearchHorizontalPadding)
                    .padding(top = 14.dp, bottom = 6.dp),
            ) {
                Text(
                    text = "Baru Ditambahkan",
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = pal.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Lihat semua",
                    fontFamily = font,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = pal.textSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenAllSongs)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        items(
            items = recent.withIndex().toList(),
            key = { (_, song) -> "editorial_recent_${song.id}" },
        ) { (index, song) ->
            val pal = rememberSwaraPalette()
            val font = activeSwaraFontFamily()
            val isActive = song.id == nowPlayingId
            val artistsText = song.artists.joinToString(", ") { it.name }.ifBlank { "Swara" }
            val rowBg = if (isActive) pal.cardElevated else Color.Transparent

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SearchHorizontalPadding - 4.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(rowBg)
                    .clickable { onPlayRecentSong(song, index) }
                    .padding(horizontal = 8.dp, vertical = 7.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(pal.cardElevated),
                ) {
                    if (!song.song.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = song.song.thumbnailUrl.resize(160, 160),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.music_note),
                            contentDescription = null,
                            tint = pal.textMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = song.song.title,
                        fontFamily = font,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        color = pal.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = artistsText,
                        fontFamily = font,
                        fontSize = 12.5.sp,
                        color = pal.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable { onSongMenu(song) },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.more_vert),
                        contentDescription = null,
                        tint = pal.textMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SwaraBentoCategoryCard(
    title: String,
    countLabel: String,
    iconRes: Int,
    covers: List<String?>,
    circularCovers: Boolean,
    pal: SwaraPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val font = activeSwaraFontFamily()
    val cardBg = if (pal.isLight) Color.White.copy(alpha = 0.88f) else pal.card.copy(alpha = 0.86f)
    val cleanCovers = covers.filterNotNull().filter { it.isNotBlank() }.take(3)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(cardBg)
            .border(1.dp, pal.cardBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(pal.cardElevated),
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = pal.textPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (cleanCovers.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                    cleanCovers.forEach { url ->
                        AsyncImage(
                            model = url.resize(96, 96),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(if (circularCovers) CircleShape else RoundedCornerShape(7.dp))
                                .border(1.dp, cardBg, if (circularCovers) CircleShape else RoundedCornerShape(7.dp)),
                        )
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = 15.5.sp,
                color = pal.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = countLabel,
                fontFamily = font,
                fontSize = 12.sp,
                color = pal.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SwaraUtilityPill(
    label: String,
    iconRes: Int,
    pal: SwaraPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val font = activeSwaraFontFamily()
    val pillBg = if (pal.isLight) Color.White.copy(alpha = 0.85f) else pal.card.copy(alpha = 0.85f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(pillBg)
            .border(1.dp, pal.cardBorder, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = pal.textPrimary,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            fontFamily = font,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = pal.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SwaraEditorialCollage(
    urls: List<String?>,
    size: Dp,
    fallbackIcon: Int,
    pal: SwaraPalette,
) {
    val clean = urls.filterNotNull().filter { it.isNotBlank() }.take(4)
    val shape = RoundedCornerShape(16.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = if (pal.isLight) {
                        listOf(Color(0xFFE0E7FF), Color(0xFFFCE7F3))
                    } else {
                        listOf(Color(0xFF312E81), Color(0xFF831843))
                    },
                ),
            ),
    ) {
        when {
            clean.size >= 4 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AsyncImage(model = clean[0].resize(120, 120), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxSize())
                        AsyncImage(model = clean[1].resize(120, 120), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxSize())
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AsyncImage(model = clean[2].resize(120, 120), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxSize())
                        AsyncImage(model = clean[3].resize(120, 120), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxSize())
                    }
                }
            }
            clean.isNotEmpty() -> {
                AsyncImage(
                    model = clean.first().resize(160, 160),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Icon(
                    painter = painterResource(fallbackIcon),
                    contentDescription = null,
                    tint = if (pal.isLight) Color(0xFF4F46E5) else Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}
