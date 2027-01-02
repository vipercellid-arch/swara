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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import com.swara.music.ui.theme.rememberSwaraPalette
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
    onOpenPetCare: () -> Unit = {},
    onOpenPetAdopt: () -> Unit = {},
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
                // Kolom 3 Khusus Tablet Landscape: Swara Pets (menggantikan Baru Diputar)
                SwaraPetHomeCard(
                    isPlaying = isPlaying,
                    compact = false,
                    onOpenCare = onOpenPetCare,
                    onOpenAdopt = onOpenPetAdopt,
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight(),
                )
            }
        }
        if (!isWideTablet) {
            SwaraPetHomeCard(
                isPlaying = isPlaying,
                compact = true,
                onOpenCare = onOpenPetCare,
                onOpenAdopt = onOpenPetAdopt,
            )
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
    onMoodChipClick: (String?) -> Unit,
    modifier: Modifier = Modifier,
    selectedMood: String? = null,
    isPlaying: Boolean = false,
    onOpenPetCare: () -> Unit = {},
    onOpenPetAdopt: () -> Unit = {},
) {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val font = activeSwaraFontFamily()
    val topInset = WindowInsets.stableSystemBars.asPaddingValues().calculateTopPadding()
    val chipBg = if (isLight) Color.White.copy(alpha = 0.82f) else Color(0xFF171820).copy(alpha = 0.84f)
    val chipBorder = if (isLight) Color(0xFFE2E5EE) else Color.White.copy(alpha = 0.12f)
    val chipText = if (isLight) Color(0xFF101218) else Color.White.copy(alpha = 0.88f)
    val moods = listOf(
        "Semua",
        "Santai",
        "Fokus",
        "Energi",
        "Romantis",
        "Galau",
        "Lokal",
        "Tidur",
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
                .background(if (isLight) Color(0xFFE6E9F2) else Color(0xFF14151C))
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
                val active = (mood == "Semua" && selectedMood == null) || selectedMood == mood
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
                            onMoodChipClick(if (mood == "Semua" || active) null else mood)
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
        SwaraPetHomeCard(
            isPlaying = isPlaying,
            compact = true,
            onOpenCare = onOpenPetCare,
            onOpenAdopt = onOpenPetAdopt,
            modifier = Modifier.padding(horizontal = SwaraHomeInset),
        )
    }
}

/**
 * Opsi 3: Gaya Beranda PULSE v2.7.1 (Selera Kamu + Pet Strip + 2x2 Visual Mosaic + Wave Editorial)
 * Rombak total dengan identitas unik: SwaraPet di atas, pengubah selera (Akrab / Campur / Baru),
 * dek mosaik visual 2x2 dengan tombol putar, dan kartu editorial horizontal.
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
    isPlaying: Boolean = false,
    onOpenPetCare: () -> Unit = {},
    onOpenPetAdopt: () -> Unit = {},
) {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val font = activeSwaraFontFamily()
    val topInset = WindowInsets.stableSystemBars.asPaddingValues().calculateTopPadding()
    val cardBg = if (isLight) Color.White else Color(0xFF15161D)
    val cardBorder = if (isLight) Color(0xFFE2E5EE) else Color.White.copy(alpha = 0.09f)
    val textPrimary = if (isLight) Color(0xFF101218) else Color.White
    val textSecondary = if (isLight) Color(0xFF5A6070) else Color.White.copy(alpha = 0.64f)

    // 0 = Akrab, 1 = Campur, 2 = Baru
    var tasteIndex by remember { mutableStateOf(0) }
    val tasteLabels = listOf("Akrab", "Campur", "Baru")

    val hourlySeed = remember { System.currentTimeMillis() / 3_600_000L }
    val curatedSongs = remember(startSongs, tasteIndex, hourlySeed) {
        when (tasteIndex) {
            1 -> startSongs.shuffled(kotlin.random.Random(hourlySeed * 31L + 42L))
            2 -> startSongs.reversed().shuffled(kotlin.random.Random(hourlySeed * 17L + 99L))
            else -> if (startSongs.size > 4) {
                val shift = (hourlySeed % startSongs.size).toInt()
                startSongs.drop(shift) + startSongs.take(shift)
            } else startSongs
        }
    }
    val mosaicItems = remember(quickItems, tasteIndex, hourlySeed) {
        val list = when (tasteIndex) {
            1 -> quickItems.shuffled(kotlin.random.Random(hourlySeed * 29L + 77L))
            2 -> quickItems.reversed().shuffled(kotlin.random.Random(hourlySeed * 13L + 53L))
            else -> if (quickItems.size > 4) {
                val shift = (hourlySeed % quickItems.size).toInt()
                quickItems.drop(shift) + quickItems.take(shift)
            } else quickItems
        }
        list.take(4)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = topInset + 72.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Swara Pet Strip di paling atas (hidup dan langsung terlihat)
        SwaraPetHomeCard(
            isPlaying = isPlaying,
            compact = true,
            onOpenCare = onOpenPetCare,
            onOpenAdopt = onOpenPetAdopt,
            modifier = Modifier.padding(horizontal = SwaraHomeInset),
        )

        // 2. Pengubah "Selera Kamu": Akrab / Campur / Baru
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SwaraHomeInset),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Selera Kamu",
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = textPrimary,
            )
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(cardBg)
                    .border(1.dp, cardBorder, CircleShape)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                tasteLabels.forEachIndexed { idx, label ->
                    val active = tasteIndex == idx
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (active) {
                                    if (isLight) Color(0xFF101218) else Color.White
                                } else {
                                    Color.Transparent
                                },
                            )
                            .clickable { tasteIndex = idx }
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = label,
                            fontFamily = font,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.5.sp,
                            color = if (active) {
                                if (isLight) Color.White else Color.Black
                            } else {
                                textSecondary
                            },
                        )
                    }
                }
            }
        }

        // 3. Dek Mosaik Visual 2x2 dengan sampul penuh + tombol putar kaca
        if (mosaicItems.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(horizontal = SwaraHomeInset),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                mosaicItems.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { item ->
                            val thumb = when (item) {
                                is Playlist -> item.thumbnails.firstOrNull()
                                is Album -> item.thumbnailUrl
                                else -> item.thumbnailUrl
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(114.dp)
                                    .shadow(
                                        if (isLight) 6.dp else 0.dp,
                                        RoundedCornerShape(20.dp),
                                        ambientColor = Color.Black.copy(alpha = 0.08f),
                                        spotColor = Color.Black.copy(alpha = 0.08f),
                                    )
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (isLight) Color(0xFFE6E9F2) else Color(0xFF171923))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                                    .clickable { onQuickItemClick(item) },
                            ) {
                                if (!thumb.isNullOrBlank()) {
                                    AsyncImage(
                                        model = thumb,
                                        contentDescription = item.title,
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
                                                0.52f to Color.Black.copy(alpha = 0.36f),
                                                1f to Color.Black.copy(alpha = 0.84f),
                                            ),
                                        ),
                                )
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = item.title,
                                        fontFamily = font,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Color.White,
                                        maxLines = 2,
                                        lineHeight = 16.sp,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.24f))
                                            .border(0.8.dp, Color.White.copy(alpha = 0.42f), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // 4. Pintasan Cepat
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = SwaraHomeInset),
        ) {
            listOf(
                stringResource(R.string.swara_quick_downloaded) to onOpenDownloads,
                stringResource(R.string.swara_quick_favorites) to onOpenLiked,
                stringResource(R.string.swara_home_daily_mix) to onShuffleMix,
            ).forEach { (label, action) ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(cardBg)
                        .border(1.dp, cardBorder, CircleShape)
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

        // 5. Kartu Editorial Gelombang Pulse (Horizontal Cards)
        if (curatedSongs.isNotEmpty()) {
            Text(
                text = "Gelombang ${tasteLabels[tasteIndex]}",
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = textPrimary,
                modifier = Modifier.padding(horizontal = SwaraHomeInset),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = SwaraHomeInset),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                curatedSongs.take(6).forEach { song ->
                    Column(
                        modifier = Modifier
                            .width(156.dp)
                            .shadow(
                                if (isLight) 4.dp else 0.dp,
                                RoundedCornerShape(18.dp),
                                ambientColor = Color.Black.copy(alpha = 0.06f),
                                spotColor = Color.Black.copy(alpha = 0.06f),
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                            .clickable { onSongClick(song) }
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(13.dp))
                                .background(if (isLight) Color(0xFFECEEF4) else Color(0xFF20222C)),
                        ) {
                            AsyncImage(
                                model = song.thumbnailUrl,
                                contentDescription = song.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.48f))
                                    .clickable { onSongMenu(song) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = song.title,
                                fontFamily = font,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = song.artists.joinToString(", ") { it.name },
                                fontFamily = font,
                                fontSize = 11.5.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}


/**
 * Swara v2.7.2: Differentiated lower music catalog per Home Style (Bento 2-col/4-col tiles,
 * Showcase cinematic cards) so each Home Style has its own identity beyond the top hero.
 */
@Composable
fun SwaraStyleQuickPicksCatalog(
    isShowcase: Boolean,
    songs: List<com.swara.music.db.entities.Song>,
    onPlaySong: (com.swara.music.db.entities.Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (songs.isEmpty()) return
    val pal = rememberSwaraPalette()
    val font = activeSwaraFontFamily()

    if (isShowcase) {
        // Showcase: Wide cinematic horizontal cards
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = modifier.fillMaxWidth(),
        ) {
            items(songs.take(10), key = { "sc_cat_${it.id}" }) { song ->
                Box(
                    modifier = Modifier
                        .size(width = 168.dp, height = 188.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(pal.card)
                        .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
                        .clickable { onPlaySong(song) },
                ) {
                    AsyncImage(
                        model = song.song.thumbnailUrl,
                        contentDescription = song.song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.52f to Color.Black.copy(alpha = 0.22f),
                                    1f to Color.Black.copy(alpha = 0.84f),
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp),
                    ) {
                        Text(
                            text = song.song.title,
                            fontFamily = font,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = song.artists.joinToString { it.name }.ifBlank { "Swara" },
                            fontFamily = font,
                            fontSize = 11.5.sp,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    } else {
        // Bento: Compact 2-column (Phone) / 3-column (Tablet) modular Bento tiles
        BoxWithConstraints(modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            val cols = if (maxWidth >= 600.dp) 3 else 2
            val rows = songs.take(cols * 3).chunked(cols)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowSongs ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowSongs.forEach { song ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(pal.card)
                                    .border(1.dp, pal.cardBorder, RoundedCornerShape(18.dp))
                                    .clickable { onPlaySong(song) }
                                    .padding(8.dp),
                            ) {
                                AsyncImage(
                                    model = song.song.thumbnailUrl,
                                    contentDescription = song.song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.song.title,
                                        fontFamily = font,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp,
                                        color = pal.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = song.artists.joinToString { it.name }.ifBlank { "Swara" },
                                        fontFamily = font,
                                        fontSize = 11.sp,
                                        color = pal.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        if (rowSongs.size < cols) {
                            repeat(cols - rowSongs.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}
