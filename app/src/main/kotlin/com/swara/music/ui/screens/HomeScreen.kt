// HomeScreen.kt

package com.swara.music.ui.screens

import com.swara.music.ui.utils.stableSystemBars
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import com.swara.music.ui.component.GlassState
import com.swara.music.ui.component.glassRoot
import com.swara.music.ui.component.GlassPillBackground
import com.swara.music.ui.component.ProgressiveGlassBackground
import com.swara.music.ui.component.BlurDirection
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.LazyGridPrefetchStrategy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import com.swara.music.ui.component.BlurEffectCache
import com.swara.music.ui.theme.InterFontFamily
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.TransformOrigin

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import com.swara.music.constants.HomeStyle
import com.swara.music.constants.HomeStyleKey
import com.swara.music.constants.ProfilePicUriKey
import com.swara.music.constants.ThumbnailCornerRadius
import com.swara.music.db.entities.Album
import com.swara.music.db.entities.Artist
import com.swara.music.db.entities.LocalItem
import com.swara.music.db.entities.Playlist
import com.swara.music.db.entities.Song
import com.swara.music.extensions.toMediaItem
import com.swara.music.LocalPlayerAwareWindowInsets
import com.swara.music.LocalPlayerConnection
import com.swara.music.models.ArtistGroup
import com.swara.music.models.toMediaMetadata
import com.swara.music.playback.queues.ListQueue
import com.swara.music.playback.queues.YouTubeQueue
import com.swara.music.R
import com.swara.music.ui.component.ArtistListCard
import com.swara.music.ui.component.BonesHost
import com.swara.music.ui.component.coverTintBackground
import com.swara.music.ui.component.HeroCarousel
import com.swara.music.ui.component.SpeedDialSheet
import com.swara.music.ui.screens.library.openLibraryItem
import com.swara.music.ui.component.HomeCardCornerRadius
import com.swara.music.ui.component.HomeCardSpacing
import com.swara.music.ui.component.HomeContentInset
import com.swara.music.ui.component.HomeCardHighlight
import com.swara.music.ui.component.HomeCompactTopBones
import com.swara.music.ui.component.HomeCoverCard
import com.swara.music.ui.component.HomeHopInCard
import com.swara.music.ui.component.homeRowHeight
import com.swara.music.ui.component.HomeSectionBones
import com.swara.music.ui.component.HeroCarouselBones
import com.swara.music.ui.launch.launchMarkTarget
import com.swara.music.ui.launch.launchRise
import com.swara.music.ui.launch.rememberLaunchHold
import com.swara.music.ui.launch.ReportLaunchHomeComposed
import com.swara.music.ui.component.HomeSectionTitle
import com.swara.music.ui.component.HomeTrackRow
import com.swara.music.ui.component.HomeVideoCard
import com.swara.music.utils.FeedVideoKind
import com.swara.music.utils.HomeVideo
import com.swara.music.utils.rememberEnumPreference
import com.swara.music.viewmodels.HomeCategory
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.flow.drop
import com.swara.music.ui.component.LikedSongsThumbnail
import com.swara.music.ui.component.LocalBottomSheetPageState
import com.swara.music.ui.component.LocalMenuState
import com.swara.music.ui.component.PlaylistThumbnail
import com.swara.music.ui.component.RevealSeenState
import com.swara.music.ui.component.containerTransformSource
import com.swara.music.ui.component.rememberRevealSeenState
import com.swara.music.ui.component.revealOnAppear
import com.swara.music.ui.menu.AlbumMenu
import com.swara.music.ui.menu.ArtistMenu
import com.swara.music.ui.menu.SongMenu
import com.swara.music.ui.menu.YouTubeAlbumMenu
import com.swara.music.ui.menu.YouTubeArtistMenu
import com.swara.music.ui.menu.YouTubePlaylistMenu
import com.swara.music.ui.menu.YouTubeSongMenu
import com.swara.music.ui.utils.SnapLayoutInfoProvider
import com.swara.music.ui.utils.resize
import com.swara.music.utils.joinByBullet
import com.swara.music.utils.rememberPreference
import com.swara.music.viewmodels.CommunityPlaylistItem
import com.swara.music.viewmodels.HomeViewModel
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.swara.music.ui.component.navigateToTab
import com.swara.music.ui.component.HomeProfilePopoverOverlay
import com.swara.music.ui.component.EditHomeSectionsSheet
import com.swara.music.ui.component.applyCustomHomeSectionOrder
import com.swara.music.constants.HomeSectionOrderKey
import com.swara.music.constants.HomeHiddenSectionsKey

sealed class HomeSection(val id: String) {
    data object RecentlyPlayed : HomeSection("recently_played")
    data object MostPlayed : HomeSection("most_played")
    data object History : HomeSection("history")
    data object DontForgetTheseSongs : HomeSection("dont_forget_these_songs")
    data object AccountPlaylists : HomeSection("account_playlists")
    data object Pinned : HomeSection("pinned")
    data object FromTheCommunity : HomeSection("from_the_community")
    data object ArtistList : HomeSection("artist_list")
    data object AllTimeHits : HomeSection("all_time_hits")
    data object LiveShows : HomeSection("live_shows")
    data object MusicVideos : HomeSection("music_videos")
    data class Category(val categoryId: String) : HomeSection("category_$categoryId")

    data class HomePageSection(val index: Int, val title: String) : HomeSection("home_page_section_${index}_$title")
}

/** a Home row that fades and slides up the first time it scrolls into view */
private fun LazyListScope.homeItem(
    key: String,
    revealSeen: RevealSeenState,
    contentType: String,
    content: @Composable () -> Unit,
) {
    item(key = key, contentType = contentType) {
        Box(modifier = Modifier.revealOnAppear(key, revealSeen, cascade = true)) {
            content()
        }
    }
}

// a row scrolling into view prefetches 2 cards by default, but 3 to 4 are showing, so the rest composed in the frame that revealed them
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun rememberCardRowState(): LazyListState =
    rememberLazyListState(prefetchStrategy = remember { LazyListPrefetchStrategy(nestedPrefetchItemCount = 4) })

// same for the song grids, which show about two columns of three rows
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun rememberTrackGridState(): LazyGridState =
    rememberLazyGridState(prefetchStrategy = remember { LazyGridPrefetchStrategy(nestedPrefetchItemCount = 6) })

/** a horizontally scrolling row of cards, lined up with the section title. cards cascade in once. */
@Composable
private fun <T> HomeCardRow(
    rowKey: String,
    items: List<T>,
    revealSeen: RevealSeenState,
    key: (T) -> Any,
    content: @Composable (T) -> Unit,
) {
    LazyRow(
        state = rememberCardRowState(),
        contentPadding = PaddingValues(horizontal = HomeContentInset),
        horizontalArrangement = Arrangement.spacedBy(HomeCardSpacing),
    ) {
        itemsIndexed(
            items = items,
            key = { _, item -> key(item) },
            contentType = { _, _ -> rowKey },
        ) { index, item ->
            Box(
                modifier = Modifier.revealOnAppear(
                    key = "$rowKey/${key(item)}",
                    seenState = revealSeen,
                    delayMillis = min(index, 4) * 60,
                )
            ) {
                content(item)
            }
        }
    }
}

/** the paged "list" and "Rank" sections: columns of three song rows */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun <T> HomeTrackGrid(
    items: List<T>,
    state: LazyGridState,
    rowSpacing: Dp,
    columnWidth: Dp,
    key: (Int, T) -> Any,
    content: @Composable (index: Int, item: T) -> Unit,
) {
    val rows = min(3, items.size)
    val snapLayoutInfoProvider = remember(state) {
        SnapLayoutInfoProvider(lazyGridState = state, positionInLayout = { _, _ -> 0f })
    }
    LazyHorizontalGrid(
        state = state,
        rows = GridCells.Fixed(rows),
        flingBehavior = rememberSnapFlingBehavior(snapLayoutInfoProvider),
        contentPadding = PaddingValues(horizontal = HomeContentInset),
        horizontalArrangement = Arrangement.spacedBy(39.dp),
        verticalArrangement = Arrangement.spacedBy(rowSpacing),
        modifier = Modifier
            .fillMaxWidth()
            .height(homeRowHeight() * rows + rowSpacing * (rows - 1)),
    ) {
        itemsIndexed(
            items = items,
            key = key,
            contentType = { _, _ -> "home_track_grid" },
        ) { index, item ->
            Box(modifier = Modifier.width(columnWidth)) {
                content(index, item)
            }
        }
    }
}


private val HomeCardShape = RoundedCornerShape(HomeCardCornerRadius)
private val CommunityThumbShape = RoundedCornerShape(12.dp)
private val CommunityCardScrim = Brush.verticalGradient(
    colors = listOf(
        Color.Transparent,
        Color.Transparent,
        Color.Black.copy(alpha = 0.7f),
        Color.Black.copy(alpha = 0.9f),
    )
)

@Composable
fun CommunityPlaylistCard(
    item: CommunityPlaylistItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tintCovers = remember(item.songs) { item.songs.take(3).mapNotNull { it.thumbnail } }

    Card(
        modifier = modifier
            .width(276.dp)
            .height(344.dp)
            .containerTransformSource("playlist-${item.playlist.id}", coverUrl = item.playlist.thumbnail)
            .clip(HomeCardShape),
        shape = HomeCardShape,
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .coverTintBackground(tintCovers, seed = item.playlist.id)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationZ = 35f
                            scaleX = 1.3f
                            scaleY = 1.3f
                            translationX = 40.dp.toPx()
                            translationY = -30.dp.toPx()
                        }
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxSize()
                            .wrapContentSize(Alignment.Center)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item.songs.take(3).forEach { song ->
                                AsyncImage(
                                    model = song.thumbnail.resize(256, 256),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(CommunityThumbShape)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item.songs.drop(3).take(2).forEach { song ->
                                AsyncImage(
                                    model = song.thumbnail.resize(256, 256),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(CommunityThumbShape)
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(brush = CommunityCardScrim)
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 24.dp, bottom = 28.dp, end = 16.dp, top = 16.dp)
            ) {
                Text(
                    text = item.playlist.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Text(
                    text = item.playlist.songCountText ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun AllTimeHitsCard(
    item: YTItem,
    modifier: Modifier = Modifier,
) {
    val artistName = when (item) {
        is SongItem -> item.artists.joinToString(", ") { it.name }
        is AlbumItem -> item.artists?.joinToString(", ") { it.name } ?: ""
        is ArtistItem -> item.title
        is PlaylistItem -> item.author?.name ?: ""
    }

    Box(
        modifier = modifier
            .height(160.dp)
            .clip(RoundedCornerShape(HomeCardCornerRadius))
    ) {
        AsyncImage(
            model = item.thumbnail?.resize(320, 320),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                    )
                )
        )
        Text(
            text = artistName,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
private val HomeMarkWidth = 31.dp
private val HomeMarkHeight = 34.dp
private val HomeTopBarRise = 16.dp

/**
 * Home before the player service is up: the top bar, hero and bones the real Home shows while it
 * loads, in exactly the same places, so the swap to the real thing can't be seen. On a launch the
 * intro lands on this logo when it's the first one laid out.
 */
@Composable
private fun HomeShell() {
    val homeStyle by rememberEnumPreference(HomeStyleKey, defaultValue = HomeStyle.BENTO)
    val profilePicUri by rememberPreference(ProfilePicUriKey, "")
    val profileImageUrl = profilePicUri
        .takeIf { it.isNotBlank() }
        ?.let { if (it.contains("://")) it else "file://$it" }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (homeStyle == HomeStyle.SHOWCASE) {
                HeroCarouselBones(modifier = Modifier.launchRise(order = 1))
            } else {
                Spacer(Modifier.height(WindowInsets.stableSystemBars.asPaddingValues().calculateTopPadding() + 82.dp))
                BonesHost(modifier = Modifier.launchRise(order = 1)) {
                    HomeCompactTopBones(isHopIn = homeStyle == HomeStyle.PULSE)
                }
                Spacer(Modifier.height(34.dp))
            }
            BonesHost(modifier = Modifier.launchRise(order = 2)) {
                repeat(2) {
                    HomeSectionBones()
                    Spacer(modifier = Modifier.height(34.dp))
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    top = WindowInsets.stableSystemBars.asPaddingValues().calculateTopPadding() + 14.dp,
                    bottom = 16.dp,
                    start = HomeContentInset,
                    end = 30.dp
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mochy_mark),
                contentDescription = "Swara",
                tint = Color.White,
                modifier = Modifier
                    .launchMarkTarget()
                    .size(HomeMarkWidth, HomeMarkHeight)
            )
            Box(
                modifier = Modifier
                    .launchRise(order = 0, distance = HomeTopBarRise)
                    .height(44.dp),
                contentAlignment = Alignment.Center
            ) {
                if (profileImageUrl != null) {
                    AsyncImage(
                        model = profileImageUrl,
                        placeholder = painterResource(R.drawable.person),
                        error = painterResource(R.drawable.person),
                        contentDescription = stringResource(R.string.profile_label),
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.person),
                            contentDescription = stringResource(R.string.profile_label),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    navController: NavController,
    snackbarHostState: SnackbarHostState,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val menuState = LocalMenuState.current
    val bottomSheetPageState = LocalBottomSheetPageState.current
    val playerBottomSheetState = com.swara.music.ui.component.LocalPlayerBottomSheetState.current
    // the player service comes up a beat after the first frame; Home's skeleton doesn't wait for it
    val playerConnection = LocalPlayerConnection.current ?: run {
        HomeShell()
        return
    }
    val haptic = LocalHapticFeedback.current

    // read only where they're used - inside each card, track row and the hero - never out here: a
    // play/pause or a new song used to recompose the whole of Home, every row and card on screen,
    // which landed as a hitch whenever the track changed mid-scroll
    val isPlayingState = playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadataState = playerConnection.mediaMetadata.collectAsState()
    // handed to the cards as a lambda so only the active cover's indicator reads it
    val isPlayingNow: () -> Boolean = remember(isPlayingState) { { isPlayingState.value } }

    val forgottenFavorites by viewModel.forgottenFavorites.collectAsState()
    val keepListening by viewModel.keepListening.collectAsState()
    val accountPlaylists by viewModel.accountPlaylists.collectAsState()
    val localPlaylists by viewModel.localPlaylists.collectAsState()
    val libraryArtists by viewModel.libraryArtists.collectAsState()
    // playlists the user made (or imported), put forward in the hero; Play loads and queues them
    val heroScope = rememberCoroutineScope()
    val playlistPicks = remember(localPlaylists) {
        localPlaylists.orEmpty()
            .filter { it.playlist.isEditable && it.songCount > 0 && it.id != "liked" }
            .shuffled()
            .take(2)
            .map { playlist ->
                com.swara.music.ui.component.PlaylistPickItem(
                    id = playlist.id,
                    name = playlist.playlist.name,
                    thumbnailUrl = playlist.playlist.thumbnailUrl ?: playlist.thumbnails.firstOrNull(),
                ) {
                    heroScope.launch(Dispatchers.IO) {
                        val songs = viewModel.database.playlistSongs(playlist.id).first()
                            .sortedBy { it.map.position }
                            .map { it.song.toMediaItem() }
                        if (songs.isEmpty()) return@launch
                        withContext(Dispatchers.Main) {
                            playerConnection.playQueue(ListQueue(title = playlist.playlist.name, items = songs))
                        }
                    }
                }
            }
    }
    // a new install's hero: what was just imported, or else a song from each artist picked in
    // onboarding (the artists themselves if their songs couldn't be fetched)
    val starterSongs by viewModel.starterSongs.collectAsState()
    val starterItems = remember(localPlaylists, libraryArtists, starterSongs) {
        val imported = localPlaylists.orEmpty()
            .filter { it.songCount > 0 && it.id != "liked" }
            .take(5)
            .map {
                com.swara.music.ui.component.StarterItem(
                    kind = com.swara.music.ui.component.StarterItem.Kind.Playlist,
                    id = it.id,
                    title = it.playlist.name,
                    detail = "${it.songCount} songs",
                    thumbnailUrl = it.thumbnails.firstOrNull() ?: it.playlist.thumbnailUrl,
                )
            }
        val songs = starterSongs
        imported.ifEmpty {
            when {
                // still being asked for; the hero holds its bones meanwhile
                songs == null -> emptyList()
                songs.isNotEmpty() -> songs.map {
                    com.swara.music.ui.component.StarterSongItem(it.song, it.artistName, it.artistThumbnail)
                }
                else -> libraryArtists.map {
                    com.swara.music.ui.component.StarterItem(
                        kind = com.swara.music.ui.component.StarterItem.Kind.Artist,
                        id = it.id,
                        title = it.artist.name,
                        detail = "",
                        thumbnailUrl = it.artist.thumbnailUrl,
                    )
                }
            }
        }
    }
    val homePage by viewModel.homePage.collectAsState()
    val dailyDiscover by viewModel.dailyDiscover.collectAsState()
    val similarRecommendations by viewModel.similarRecommendations.collectAsState()
    val communityPlaylists by viewModel.communityPlaylists.collectAsState()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsState()
    val mostPlayedSongsForHome by viewModel.mostPlayedSongsForHome.collectAsState()
    val recentHistorySongs by viewModel.recentHistorySongs.collectAsState()
    val artistListItems by viewModel.artistListItems.collectAsState()
    val allTimeHits by viewModel.allTimeHits.collectAsState()
    val liveRow by viewModel.liveRow.collectAsState()
    val musicVideoRow by viewModel.musicVideoRow.collectAsState()
    val feedVideoKinds by viewModel.feedVideoKinds.collectAsState()
    val feedVideoRows by viewModel.feedVideoRows.collectAsState()
    val homeCategories by viewModel.homeCategories.collectAsState()

    val speedDialItems by viewModel.speedDialItems.collectAsState()
    val pinnedItems by viewModel.pinnedItems.collectAsState()
    val lastPlayedSong by viewModel.lastPlayedSong.collectAsState()

    val isLoading: Boolean by viewModel.isLoading.collectAsState()
    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    // keepListening stays null until the first local load lands, which also covers the moment
    // before load() has flipped isLoading on
    // right after a launch Home shows its bones through the intro and reveals its content after
    val launchHold = rememberLaunchHold()
    ReportLaunchHomeComposed()
    val isFirstLoad = isLoading || keepListening == null || launchHold
    val revealSeen = rememberRevealSeenState()

    // the gacha's reel: songs you play most, favourites you've drifted from, recommendations and
    // recent plays, all mixed together (only ones with a cover, so the reel never shows a blank)
    val gachaPool = remember(mostPlayedSongsForHome, forgottenFavorites, dailyDiscover, recentHistorySongs, keepListening) {
        buildList {
            mostPlayedSongsForHome?.forEach { add(it.toMediaMetadata()) }
            forgottenFavorites?.forEach { add(it.toMediaMetadata()) }
            dailyDiscover?.forEach { discover -> (discover.recommendation as? SongItem)?.let { add(it.toMediaMetadata()) } }
            recentHistorySongs?.forEach { add(it.toMediaMetadata()) }
            keepListening?.filterIsInstance<Song>()?.forEach { add(it.toMediaMetadata()) }
        }
            .filter { !it.thumbnailUrl.isNullOrEmpty() }
            .distinctBy { it.id }
    }

    val startListeningGridState = rememberTrackGridState()
    val quickPicksLazyGridState = rememberTrackGridState()
    val forgottenFavoritesLazyGridState = rememberTrackGridState()
    val homeStyle by rememberEnumPreference(HomeStyleKey, defaultValue = HomeStyle.BENTO)

    val startListeningSongs = remember(keepListening, recentHistorySongs, mostPlayedSongsForHome, forgottenFavorites) {
        buildList<Song> {
            keepListening?.filterIsInstance<Song>()?.forEach { add(it) }
            recentHistorySongs?.forEach { add(it) }
            mostPlayedSongsForHome?.forEach { add(it) }
            forgottenFavorites?.forEach { add(it) }
        }
            .distinctBy { it.id }
            .take(18)
    }

    var showPetAdoptionDialog by remember { mutableStateOf(false) }
    var showPetCareDialog by remember { mutableStateOf(false) }
    var selectedShowcaseMood by remember { mutableStateOf<String?>(null) }
    val swaraPetProfile = com.swara.music.ui.component.SwaraPetStore.rememberProfile()
    val (hideSwaraPetPref) = rememberPreference(com.swara.music.constants.HideSwaraPetKey, defaultValue = false)
    val adoptCheckContext = LocalContext.current
    val (setupCompletedForPet) = rememberPreference(com.swara.music.constants.SetupCompletedKey, defaultValue = false)
    LaunchedEffect(swaraPetProfile.adopted, hideSwaraPetPref, setupCompletedForPet) {
        val onboarded = runCatching {
            java.io.File(adoptCheckContext.noBackupFilesDir, "setup_wizard_completed").exists()
        }.getOrDefault(false)
        // Swara v2.7.6: Never auto-popup adoption after onboarding; user taps the Home card to adopt.
        if (false && setupCompletedForPet && onboarded && !swaraPetProfile.adopted && !hideSwaraPetPref) {
            showPetAdoptionDialog = false
        }
    }
    val petTickContext = LocalContext.current
    LaunchedEffect(isPlayingState.value, mediaMetadataState.value?.id, swaraPetProfile.adopted) {
        if (isPlayingState.value && swaraPetProfile.adopted) {
            while (true) {
                kotlinx.coroutines.delay(5_000L)
                com.swara.music.ui.component.SwaraPetStore.recordListeningTick(
                    context = petTickContext,
                    deltaSeconds = 5,
                    currentSongId = mediaMetadataState.value?.id,
                )
            }
        }
    }
    val quickForYouState = rememberTrackGridState()
    val variedQuickPicks: List<Song> = remember(forgottenFavorites, keepListening, startListeningSongs, mostPlayedSongsForHome, selectedShowcaseMood) {
        val base = buildList<Song> {
            forgottenFavorites?.forEach { add(it) }
            keepListening?.filterIsInstance<Song>()?.forEach { add(it) }
            startListeningSongs.forEach { add(it) }
            mostPlayedSongsForHome?.forEach { add(it) }
        }.distinctBy { it.id }
        val mood = selectedShowcaseMood
        if (mood.isNullOrBlank()) {
            base.take(12)
        } else {
            val seed = mood.hashCode()
            val keywords = when (mood) {
                "Santai" -> listOf("chill", "acoustic", "lofi", "santai", "soft", "breeze")
                "Fokus" -> listOf("piano", "instrumental", "study", "focus", "ambient")
                "Energi" -> listOf("remix", "dance", "pop", "upbeat", "rock", "party")
                "Romantis" -> listOf("love", "cinta", "hati", "romance", "forever", "sayang")
                "Galau" -> listOf("sad", "rindu", "luka", "patah", "hilang", "tangis", "alone")
                "Lokal" -> listOf("tulus", "hindia", "tiara", "yura", "mahalini", "sheila", "noah", "pamungkas", "nadin", "bernadya", "sal priadi")
                "Tidur" -> listOf("sleep", "night", "malam", "lullaby", "rain", "calm")
                else -> emptyList()
            }
            val matched = base.filter { song ->
                val hay = (song.title + " " + song.artists.joinToString(" ") { it.name }).lowercase()
                keywords.any { hay.contains(it) }
            }
            (matched + base.shuffled(kotlin.random.Random(seed))).distinctBy { it.id }.take(12)
        }
    }

    val hopInLocalItems = remember(recentlyPlayed, keepListening, localPlaylists, mostPlayedSongsForHome) {
        buildList<LocalItem> {
            recentlyPlayed?.forEach { add(it) }
            keepListening?.forEach { add(it) }
            localPlaylists?.filter { it.songCount > 0 }?.forEach { add(it) }
            mostPlayedSongsForHome?.forEach { add(it) }
        }
            .distinctBy { "${it.javaClass.simpleName}_${it.id}" }
            .take(6)
    }

    val accountName by viewModel.accountName.collectAsState()
    val accountImageUrl by viewModel.accountImageUrl.collectAsState()
    val profilePicUri by rememberPreference(ProfilePicUriKey, "")

    val localProfileImageUrl = profilePicUri
        .takeIf { it.isNotBlank() }
        ?.let { if (it.contains("://")) it else "file://$it" }
    val profileImageUrl = localProfileImageUrl ?: accountImageUrl
    var showProfilePopover by remember { mutableStateOf(false) }
    var showEditHomeSheet by remember { mutableStateOf(false) }
    var homeSectionOrderCsv by rememberPreference(HomeSectionOrderKey, defaultValue = "")
    var homeHiddenSectionsCsv by rememberPreference(HomeHiddenSectionsKey, defaultValue = "")
    val context = LocalContext.current
    val profileImageRequest = remember(context, profileImageUrl) {
        profileImageUrl?.let { imageUrl ->
            ImageRequest.Builder(context)
                .data(imageUrl)
                .diskCachePolicy(CachePolicy.ENABLED)
                .diskCacheKey(imageUrl)
                .build()
        }
    }


    val scope = rememberCoroutineScope()

    val lazylistState = rememberLazyListState()

    val carouselHeightDp = com.swara.music.ui.component.heroHeight()
    val collapseDistancePx = with(LocalDensity.current) {
        if (homeStyle == HomeStyle.SHOWCASE) carouselHeightDp.toPx() else 140.dp.toPx()
    }

    val firstItemScrollOffset by remember(collapseDistancePx) {
        derivedStateOf {
            if (lazylistState.firstVisibleItemIndex == 0) {
                lazylistState.firstVisibleItemScrollOffset.toFloat()
            } else {
                collapseDistancePx
            }
        }
    }
    val heroScrollProgress by remember(collapseDistancePx) {
        derivedStateOf {
            (firstItemScrollOffset / collapseDistancePx).coerceIn(0f, 1f)
        }
    }

    val heroScrollProgressProvider = remember { { heroScrollProgress } }
    // the compact tops' cover glow fades out as the list scrolls up under the top bar
    val topGlowVisibility = remember { { 1f - heroScrollProgress } }
    // the glass layer only switches on or off once, so reading the raw progress would redraw the list on every scroll frame
    val heroGlassActive = remember { derivedStateOf { heroScrollProgress > 0f } }

    // Home's own entry, the one a tap on its tab flags (onTabTapped only does that while Home is the
    // current page). Following the current entry instead recomposed all of Home on every navigation,
    // right in the heavy first frame of each page opening over it
    val backStackEntry = androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner.current
        as? androidx.navigation.NavBackStackEntry
    val scrollToTop = remember(backStackEntry) {
        backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)
    }?.collectAsState()

    LaunchedEffect(scrollToTop?.value) {
        if (scrollToTop?.value == true) {
            lazylistState.animateScrollToItem(0)
            backStackEntry?.savedStateHandle?.set("scrollToTop", false)
        }
    }

    LaunchedEffect(Unit) {
        // keyed on the page token as well as the scroll position: a short feed never scrolls, so
        // when the fresh token replaced the stale cached one nothing asked for the next page and
        // Home stopped after a section or two
        snapshotFlow {
            val layoutInfo = lazylistState.layoutInfo
            val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            homePage?.continuation?.takeIf { lastVisibleIndex >= layoutInfo.totalItemsCount - 3 }
        }
            .distinctUntilChanged()
            .collect { continuation ->
                if (continuation != null) viewModel.loadMoreYouTubeItems(continuation)
            }
    }

    NetworkReload(
        onReload = viewModel::refresh
    )

    // no pull to refresh: Home refreshes itself from what you play. the view model follows the
    // player for skips, and decides whether a refresh is due when the player is closed or Home
    // comes back into view
    LaunchedEffect(playerConnection) { viewModel.attachPlayer(playerConnection) }
    LaunchedEffect(playerBottomSheetState) {
        val sheet = playerBottomSheetState ?: return@LaunchedEffect
        snapshotFlow { sheet.isExpanded }
            .distinctUntilChanged()
            .drop(1)
            .collect { expanded -> if (!expanded) viewModel.onListeningBreak() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onListeningBreak() }

    val playSong: (Song) -> Unit = { song ->
        if (song.id == mediaMetadataState.value?.id) {
            playerConnection.togglePlayPause()
        } else {
            playerConnection.playQueue(YouTubeQueue.radio(song.toMediaMetadata()))
        }
    }
    val showSongMenu: (Song) -> Unit = { song ->
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        menuState.show {
            SongMenu(originalSong = song, navController = navController, onDismiss = menuState::dismiss)
        }
    }
    val openLocalPlaylist: (String) -> Unit = { id ->
        if (id == "liked") navController.navigate("auto_playlist/liked") else navController.navigate("local_playlist/$id")
    }

    // every square card on Home that comes from the library
    val localItemCard: @Composable (LocalItem) -> Unit = { localItem ->
        val (onClick, onLongClick) = when (localItem) {
            is Song -> Pair<() -> Unit, () -> Unit>({ playSong(localItem) }, { showSongMenu(localItem) })
            is Album -> Pair<() -> Unit, () -> Unit>(
                { navController.navigate("album/${localItem.id}") },
                {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuState.show {
                        AlbumMenu(originalAlbum = localItem, navController = navController, onDismiss = menuState::dismiss)
                    }
                }
            )
            is Artist -> Pair<() -> Unit, () -> Unit>(
                { navController.navigate("artist/${localItem.id}") },
                {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuState.show {
                        ArtistMenu(originalArtist = localItem, coroutineScope = scope, onDismiss = menuState::dismiss)
                    }
                }
            )
            is Playlist -> Pair<() -> Unit, () -> Unit>(
                { openLocalPlaylist(localItem.id) },
                { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
            )
        }
        val playlist = localItem as? Playlist
        HomeCoverCard(
            title = localItem.title,
            subtitle = when (localItem) {
                is Song -> localItem.artists.joinToString(", ") { it.name }
                is Album -> localItem.artists.joinToString(", ") { it.name }
                is Playlist -> pluralStringResource(R.plurals.n_song, localItem.songCount, localItem.songCount)
                is Artist -> null
            },
            // a library playlist's own thumbnailUrl is always null; its covers live in thumbnails
            thumbnailUrl = playlist?.thumbnails?.firstOrNull() ?: localItem.thumbnailUrl,
            circular = localItem is Artist,
            isActive = when (localItem) {
                is Song -> localItem.id == mediaMetadataState.value?.id
                is Album -> localItem.id == mediaMetadataState.value?.album?.id
                else -> false
            },
            isPlaying = isPlayingNow,
            sharedElementKey = when (localItem) {
                is Album -> "album-${localItem.id}"
                is Playlist -> "playlist-${localItem.id}"
                else -> null
            },
            cover = when {
                playlist == null -> null
                playlist.id == "liked" -> { size ->
                    LikedSongsThumbnail(size = size, shape = RoundedCornerShape(HomeCardCornerRadius))
                }
                else -> { size ->
                    PlaylistThumbnail(
                        thumbnails = playlist.thumbnails,
                        size = size,
                        shape = RoundedCornerShape(HomeCardCornerRadius),
                        placeHolder = {
                            Icon(
                                painter = painterResource(R.drawable.queue_music),
                                contentDescription = null,
                                tint = (if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White).copy(alpha = 0.6f),
                                modifier = Modifier.size(size / 3)
                            )
                        },
                    )
                }
            },
            modifier = Modifier.combinedClickable(
                interactionSource = null,
                indication = HomeCardHighlight,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        )
    }

    // the same card for anything that came from YouTube
    // shown over whatever sheet is up, so a speed dial tile's menu goes back to the speed dial
    val showYtItemMenu: (YTItem) -> Unit = { item ->
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        menuState.show {
            when (item) {
                is SongItem -> YouTubeSongMenu(
                    song = item,
                    navController = navController,
                    onDismiss = menuState::dismiss
                )
                is AlbumItem -> YouTubeAlbumMenu(
                    albumItem = item,
                    navController = navController,
                    onDismiss = menuState::dismiss
                )
                is ArtistItem -> YouTubeArtistMenu(
                    artist = item,
                    onDismiss = menuState::dismiss
                )
                is PlaylistItem -> YouTubePlaylistMenu(
                    playlist = item,
                    coroutineScope = scope,
                    onDismiss = menuState::dismiss,
                    onImportedPlaylist = { playlistId ->
                        navController.navigate("local_playlist/$playlistId")
                    }
                )
            }
        }
    }

    // the speed dial's covers for the hero card, and the sheet it summons
    val speedDialCovers = remember(speedDialItems) {
        speedDialItems.mapNotNull { it.thumbnail?.takeIf(String::isNotEmpty) }.distinct().take(16)
    }
    val speedDialOwner = accountName.takeUnless { it.isBlank() || it == "Guest" }
    val openSpeedDial: () -> Unit = {
        menuState.show(fullBleed = true) {
            SpeedDialSheet(
                items = viewModel.speedDialItems,
                pinnedItems = viewModel.pinnedItems,
                ownerName = speedDialOwner,
                avatarUrl = profileImageUrl,
                onOpen = { item ->
                    menuState.dismissAll()
                    openLibraryItem(item, navController, playerConnection)
                },
                onMenu = showYtItemMenu,
                onDismiss = menuState::dismissAll,
            )
        }
    }

    val ytItemCard: @Composable (YTItem) -> Unit = { item ->
        HomeCoverCard(
            title = item.title,
            subtitle = when (item) {
                is SongItem -> item.artists.joinToString(", ") { it.name }
                is AlbumItem -> joinByBullet(item.artists?.joinToString(", ") { it.name }, item.year?.toString())
                is ArtistItem -> null
                is PlaylistItem -> joinByBullet(item.author?.name, item.songCountText)
            },
            thumbnailUrl = item.thumbnail,
            circular = item is ArtistItem,
            isActive = item.id in listOf(mediaMetadataState.value?.album?.id, mediaMetadataState.value?.id),
            isPlaying = isPlayingNow,
            sharedElementKey = when (item) {
                is AlbumItem -> "album-${item.id}"
                is PlaylistItem -> "playlist-${item.id}"
                else -> null
            },
            modifier = Modifier.combinedClickable(
                interactionSource = null,
                indication = HomeCardHighlight,
                onClick = {
                    when (item) {
                        is SongItem -> playerConnection.playQueue(
                            YouTubeQueue(item.endpoint ?: WatchEndpoint(videoId = item.id), item.toMediaMetadata())
                        )
                        is AlbumItem -> navController.navigate("album/${item.id}")
                        is ArtistItem -> navController.navigate("artist/${item.id}")
                        is PlaylistItem -> when {
                            item.id == "liked" -> navController.navigate("auto_playlist/liked")
                            // a pinned library playlist keeps its local id but has no author
                            item.author?.name == "Local Playlist" || item.id.startsWith("LP") -> navController.navigate("local_playlist/${item.id}")
                            else -> navController.navigate("online_playlist/${item.id}")
                        }
                    }
                },
                onLongClick = { showYtItemMenu(item) }
            ),
        )
    }

    // the wide banner for every video row: Live Shows, Music Videos and YouTube's other video shelves.
    // a video plays as a video; the player shows it unless that's switched off in General settings
    val videoCard: @Composable (HomeVideo, Dp) -> Unit = { video, width ->
        HomeVideoCard(
            title = video.title,
            subtitle = video.subtitle,
            videoId = video.item.id,
            fallbackThumbnailUrl = video.item.thumbnail,
            width = width,
            isActive = video.item.id == mediaMetadataState.value?.id,
            isPlaying = isPlayingNow,
            modifier = Modifier.combinedClickable(
                interactionSource = null,
                indication = HomeCardHighlight,
                onClick = {
                    if (video.item.id == mediaMetadataState.value?.id) {
                        playerConnection.togglePlayPause()
                    } else {
                        playerConnection.playQueue(
                            YouTubeQueue(
                                video.item.endpoint ?: WatchEndpoint(videoId = video.item.id),
                                video.item.toMediaMetadata()
                            )
                        )
                    }
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuState.show {
                        YouTubeSongMenu(
                            song = video.item,
                            navController = navController,
                            onDismiss = menuState::dismiss
                        )
                    }
                },
            ),
        )
    }

    // each row's card is written once up here and passed straight in: a fresh lambda at the call site
    // makes every composed card recompose whenever the feed list updates, e.g. while loading more
    val communityCard: @Composable (CommunityPlaylistItem) -> Unit = { item ->
        CommunityPlaylistCard(
            item = item,
            onClick = { navController.navigate("online_playlist/${item.playlist.id}") }
        )
    }

    val artistGroupCard: @Composable (ArtistGroup) -> Unit = { group ->
        ArtistListCard(
            group = group,
            onClick = {
                group.artistId?.let {
                    com.swara.music.utils.ArtistPageCache.putPicks(it, group)
                    navController.navigate("artist/$it/similar")
                }
            },
            onItemClick = { item ->
                when (item) {
                    is SongItem -> playerConnection.playQueue(
                        YouTubeQueue(
                            item.endpoint ?: WatchEndpoint(videoId = item.id),
                            item.toMediaMetadata()
                        )
                    )
                    is AlbumItem -> navController.navigate("album/${item.id}")
                    is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
                    else -> {}
                }
            }
        )
    }

    val hitsCard: @Composable (YTItem) -> Unit = { item ->
        AllTimeHitsCard(
            item = item,
            modifier = Modifier
                .width(160.dp)
                .combinedClickable(
                    onClick = {
                        when (item) {
                            is SongItem -> playerConnection.playQueue(
                                YouTubeQueue(
                                    item.endpoint ?: WatchEndpoint(videoId = item.id),
                                    item.toMediaMetadata()
                                )
                            )
                            is AlbumItem -> navController.navigate("album/${item.id}")
                            is ArtistItem -> navController.navigate("artist/${item.id}")
                            is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
                        }
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                )
        )
    }

    // the song rows of the paged grids: Most Played numbers them, History and Don't Forget don't
    val rankedTrackRow: @Composable (Int, Song) -> Unit = { index, song ->
        HomeTrackRow(
            thumbnailUrl = song.song.thumbnailUrl,
            songId = song.id,
            title = song.song.title,
            subtitle = song.artists.joinToString(", ") { it.name },
            isActive = song.id == mediaMetadataState.value?.id,
            isPlaying = isPlayingNow,
            rank = index + 1,
            onClick = { playSong(song) },
            onLongClick = { showSongMenu(song) },
            onMoreClick = { showSongMenu(song) },
        )
    }

    val trackRow: @Composable (Int, Song) -> Unit = { _, song ->
        HomeTrackRow(
            thumbnailUrl = song.song.thumbnailUrl,
            songId = song.id,
            title = song.song.title,
            subtitle = song.artists.joinToString(", ") { it.name },
            isActive = song.id == mediaMetadataState.value?.id,
            isPlaying = isPlayingNow,
            onClick = { playSong(song) },
            onLongClick = { showSongMenu(song) },
            onMoreClick = { showSongMenu(song) },
        )
    }

    val homeSections by remember {
        derivedStateOf {
            val list = mutableListOf<HomeSection>()

            // the recommendation rows are dealt out between Home's own rows, the way Apple Music
            // and Spotify mix "because you like" shelves in with your history
            val categories = homeCategories.orEmpty()
                .filter { it.kind != com.swara.music.viewmodels.HomeCategory.Kind.NewGenre }
            var nextCategory = 0
            fun addCategories(count: Int = 1) = repeat(count) {
                categories.getOrNull(nextCategory)?.let {
                    list.add(HomeSection.Category(it.id))
                    nextCategory++
                }
            }

            val allHomePageSections = homePage?.sections.orEmpty()
                .mapIndexed { index, section -> index to section }
                .filter { (index, section) ->
                    feedVideoKinds[index] != FeedVideoKind.Live && feedVideoKinds[index] != FeedVideoKind.MusicVideos &&
                        true
                }
            val (personalizedTopSections, regularHomePageSections) = allHomePageSections.partition { (_, sec) ->
                sec.label == "Dari artis pilihanmu" || sec.label == "Album & rilisan" || sec.label == "Rekomendasi Swara"
            }

            when (homeStyle) {
                HomeStyle.SHOWCASE -> {
                    // Showcase: Editorial & visual discovery first (Artist spotlight, MV, Live, Personalized shelves)
                    personalizedTopSections.forEach { (index, section) ->
                        list.add(HomeSection.HomePageSection(index, section.title))
                    }
                    if (artistListItems?.isNotEmpty() == true) list.add(HomeSection.ArtistList)
                    addCategories()
                    if (musicVideoRow?.isNotEmpty() == true) list.add(HomeSection.MusicVideos)
                    if (liveRow?.isNotEmpty() == true) list.add(HomeSection.LiveShows)
                    addCategories()
                    if (mostPlayedSongsForHome?.isNotEmpty() == true) list.add(HomeSection.MostPlayed)
                    if (communityPlaylists?.isNotEmpty() == true) list.add(HomeSection.FromTheCommunity)
                    addCategories()
                    if (pinnedItems.isNotEmpty()) list.add(HomeSection.Pinned)
                    if (accountPlaylists?.isNotEmpty() == true || localPlaylists?.isNotEmpty() == true) list.add(HomeSection.AccountPlaylists)
                    if (forgottenFavorites?.isNotEmpty() == true) list.add(HomeSection.DontForgetTheseSongs)
                    addCategories(categories.size)
                    regularHomePageSections.forEach { (index, section) -> list.add(HomeSection.HomePageSection(index, section.title)) }
                    if (allTimeHits?.isNotEmpty() == true) list.add(HomeSection.AllTimeHits)
                    if (recentlyPlayed?.isNotEmpty() == true) list.add(HomeSection.RecentlyPlayed)
                    if (recentlyPlayed.isNullOrEmpty() && recentHistorySongs?.isNotEmpty() == true) list.add(HomeSection.History)
                }
                HomeStyle.PULSE -> {
                    // Pulse: Fast-access listening rhythm (Recent/History, Most Played, Forgotten Favorites, Pinned first)
                    if (recentlyPlayed?.isNotEmpty() == true) list.add(HomeSection.RecentlyPlayed)
                    if (recentlyPlayed.isNullOrEmpty() && recentHistorySongs?.isNotEmpty() == true) list.add(HomeSection.History)
                    if (mostPlayedSongsForHome?.isNotEmpty() == true) list.add(HomeSection.MostPlayed)
                    if (forgottenFavorites?.isNotEmpty() == true) list.add(HomeSection.DontForgetTheseSongs)
                    if (pinnedItems.isNotEmpty()) list.add(HomeSection.Pinned)
                    addCategories()
                    personalizedTopSections.forEach { (index, section) ->
                        list.add(HomeSection.HomePageSection(index, section.title))
                    }
                    if (accountPlaylists?.isNotEmpty() == true || localPlaylists?.isNotEmpty() == true) list.add(HomeSection.AccountPlaylists)
                    addCategories()
                    if (communityPlaylists?.isNotEmpty() == true) list.add(HomeSection.FromTheCommunity)
                    if (artistListItems?.isNotEmpty() == true) list.add(HomeSection.ArtistList)
                    addCategories()
                    if (allTimeHits?.isNotEmpty() == true) list.add(HomeSection.AllTimeHits)
                    if (musicVideoRow?.isNotEmpty() == true) list.add(HomeSection.MusicVideos)
                    if (liveRow?.isNotEmpty() == true) list.add(HomeSection.LiveShows)
                    addCategories(categories.size)
                    regularHomePageSections.forEach { (index, section) -> list.add(HomeSection.HomePageSection(index, section.title)) }
                }
                else -> {
                    // Bento (default): Balanced personalized showcase & community mix
                    if (mostPlayedSongsForHome?.isNotEmpty() == true) list.add(HomeSection.MostPlayed)
                    if (pinnedItems.isNotEmpty()) list.add(HomeSection.Pinned)
                    personalizedTopSections.forEach { (index, section) ->
                        list.add(HomeSection.HomePageSection(index, section.title))
                    }
                    addCategories()
                    if (communityPlaylists?.isNotEmpty() == true) list.add(HomeSection.FromTheCommunity)
                    addCategories()
                    if (liveRow?.isNotEmpty() == true) list.add(HomeSection.LiveShows)
                    addCategories()
                    if (artistListItems?.isNotEmpty() == true) list.add(HomeSection.ArtistList)
                    addCategories()
                    if (accountPlaylists?.isNotEmpty() == true || localPlaylists?.isNotEmpty() == true) list.add(HomeSection.AccountPlaylists)
                    addCategories()
                    if (forgottenFavorites?.isNotEmpty() == true) list.add(HomeSection.DontForgetTheseSongs)
                    addCategories()
                    if (musicVideoRow?.isNotEmpty() == true) list.add(HomeSection.MusicVideos)
                    addCategories(categories.size)

                    regularHomePageSections.firstOrNull()?.let { (index, section) -> list.add(HomeSection.HomePageSection(index, section.title)) }
                    if (recentlyPlayed?.isNotEmpty() == true) list.add(HomeSection.RecentlyPlayed)
                    if (recentlyPlayed.isNullOrEmpty() && recentHistorySongs?.isNotEmpty() == true) list.add(HomeSection.History)
                    if (allTimeHits?.isNotEmpty() == true) list.add(HomeSection.AllTimeHits)
                    regularHomePageSections.drop(1).forEach { (index, section) ->
                        list.add(HomeSection.HomePageSection(index, section.title))
                    }
                }
            }

            applyCustomHomeSectionOrder(
                sections = list,
                idOf = { it.id },
                savedOrderCsv = homeSectionOrderCsv,
                savedHiddenCsv = homeHiddenSectionsCsv,
            )
        }
    }

    LaunchedEffect(mostPlayedSongsForHome) {
        quickPicksLazyGridState.scrollToItem(0)
    }

    LaunchedEffect(forgottenFavorites) {
        forgottenFavoritesLazyGridState.scrollToItem(0)
    }

    val baseTypography = MaterialTheme.typography
    val homeTypography = remember(baseTypography) {
        val tightenSp = 0.6f
        fun tighten(style: androidx.compose.ui.text.TextStyle) =
            style.copy(letterSpacing = (style.letterSpacing.value - tightenSp).sp)
        baseTypography.copy(
            titleLarge = tighten(baseTypography.titleLarge),
            titleMedium = tighten(baseTypography.titleMedium),
            titleSmall = tighten(baseTypography.titleSmall),
            bodyLarge = tighten(baseTypography.bodyLarge),
            bodyMedium = tighten(baseTypography.bodyMedium),
            bodySmall = tighten(baseTypography.bodySmall),
            labelLarge = tighten(baseTypography.labelLarge),
            labelMedium = tighten(baseTypography.labelMedium),
            labelSmall = tighten(baseTypography.labelSmall),
        )
    }

    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = homeTypography,
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopStart
        ) {
            // a song column is 304 of 401 in the Figma, so the next one peeks in from the edge
            val trackColumnWidth = if (maxWidth * 0.475f >= 320.dp) maxWidth * 0.475f else maxWidth * 0.76f
            // a video banner is 314 of 402, so the next one peeks in the same way
            val videoCardWidth = minOf(maxWidth * 0.78f, 340.dp)
            val videoRowCard: @Composable (HomeVideo) -> Unit = { video -> videoCard(video, videoCardWidth) }
            val hopInColumns = if (maxWidth >= 600.dp) 3 else 2

            val hopInCard: @Composable (LocalItem, Modifier) -> Unit = { localItem, cardModifier ->
                val (onClick, onLongClick) = when (localItem) {
                    is Song -> Pair<() -> Unit, () -> Unit>({ playSong(localItem) }, { showSongMenu(localItem) })
                    is Album -> Pair<() -> Unit, () -> Unit>(
                        { navController.navigate("album/${localItem.id}") },
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuState.show {
                                AlbumMenu(originalAlbum = localItem, navController = navController, onDismiss = menuState::dismiss)
                            }
                        }
                    )
                    is Artist -> Pair<() -> Unit, () -> Unit>(
                        { navController.navigate("artist/${localItem.id}") },
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuState.show {
                                ArtistMenu(originalArtist = localItem, coroutineScope = scope, onDismiss = menuState::dismiss)
                            }
                        }
                    )
                    is Playlist -> Pair<() -> Unit, () -> Unit>(
                        { openLocalPlaylist(localItem.id) },
                        { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                    )
                }
                val playlist = localItem as? Playlist
                HomeHopInCard(
                    title = localItem.title,
                    subtitle = when (localItem) {
                        is Song -> localItem.artists.joinToString(", ") { it.name }
                        is Album -> localItem.artists.joinToString(", ") { it.name }
                        is Playlist -> pluralStringResource(R.plurals.n_song, localItem.songCount, localItem.songCount)
                        is Artist -> null
                    },
                    thumbnailUrl = playlist?.thumbnails?.firstOrNull() ?: localItem.thumbnailUrl,
                    isActive = when (localItem) {
                        is Song -> localItem.id == mediaMetadataState.value?.id
                        is Album -> localItem.id == mediaMetadataState.value?.album?.id
                        else -> false
                    },
                    isPlaying = isPlayingNow,
                    onClick = onClick,
                    onLongClick = onLongClick,
                    sharedElementKey = when (localItem) {
                        is Album -> "album-${localItem.id}"
                        is Playlist -> "playlist-${localItem.id}"
                        else -> null
                    },
                    cover = when {
                        playlist == null -> null
                        playlist.id == "liked" -> { size, shape ->
                            LikedSongsThumbnail(size = size, shape = shape)
                        }
                        else -> { size, shape ->
                            PlaylistThumbnail(
                                thumbnails = playlist.thumbnails,
                                size = size,
                                shape = shape,
                                placeHolder = {
                                    Icon(
                                        painter = painterResource(R.drawable.queue_music),
                                        contentDescription = null,
                                        tint = (if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White).copy(alpha = 0.6f),
                                        modifier = Modifier.size(size / 3)
                                    )
                                },
                            )
                        }
                    },
                    modifier = cardModifier,
                )
            }

            val homeGlassState = remember { GlassState() }

            Box(
                modifier = Modifier
                    .fillMaxSize()
            ) {
                val backgroundColor = MaterialTheme.colorScheme.background
                CompositionLocalProvider(
                    com.swara.music.ui.component.LocalGridItemPadding provides 0.dp
                ) {
                    LazyColumn(
                        modifier = Modifier.glassRoot(
                            homeGlassState,
                            isActive = { heroGlassActive.value }
                        ),
                        state = lazylistState,
                        contentPadding = PaddingValues(
                            bottom = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
                        )
                    ) {
                when (homeStyle) {
                    HomeStyle.BENTO -> {
                        item(key = "hero_bento", contentType = "hero_bento") {
                            val featured = remember(startListeningSongs, mostPlayedSongsForHome, lastPlayedSong) {
                                startListeningSongs.firstOrNull() ?: mostPlayedSongsForHome?.firstOrNull()
                            }
                            com.swara.music.ui.component.SwaraBentoHomeTop(
                                featuredSong = featured,
                                recentSongs = startListeningSongs,
                                likedCount = (mostPlayedSongsForHome?.size ?: 0).coerceAtLeast(startListeningSongs.size),
                                onPlaySong = { song ->
                                    playerConnection.playQueue(
                                        YouTubeQueue.radio(song.toMediaMetadata())
                                    )
                                },
                                onOpenLiked = { navController.navigate("auto_playlist/liked") },
                                onShuffleMix = {
                                    val localPool = (startListeningSongs + mostPlayedSongsForHome.orEmpty()).distinctBy { it.id }.shuffled()
                                    if (localPool.isNotEmpty()) {
                                        playerConnection.playQueue(
                                            ListQueue(
                                                title = "Mix Harian",
                                                items = localPool.map { it.toMediaItem() },
                                            )
                                        )
                                    } else {
                                        val feedSongs = homePage?.sections.orEmpty()
                                            .flatMap { it.items.filterIsInstance<SongItem>() }
                                            .distinctBy { it.id }
                                            .shuffled()
                                        if (feedSongs.isNotEmpty()) {
                                            playerConnection.playQueue(
                                                YouTubeQueue.radio(feedSongs.first().toMediaMetadata())
                                            )
                                        }
                                    }
                                },
                                currentMedia = mediaMetadataState.value,
                                isPlaying = isPlayingState.value,
                                onTogglePlayPause = { playerConnection.togglePlayPause() },
                                onOpenPetCare = { showPetCareDialog = true },
                                onOpenPetAdopt = { showPetAdoptionDialog = true },
                                modifier = Modifier.launchRise(order = 1),
                            )
                        }
                    }
                    HomeStyle.SHOWCASE -> {
                        item(key = "hero_showcase", contentType = "hero_showcase") {
                            val featured = remember(startListeningSongs, mostPlayedSongsForHome) {
                                startListeningSongs.firstOrNull() ?: mostPlayedSongsForHome?.firstOrNull()
                            }
                            com.swara.music.ui.component.SwaraShowcaseHomeTop(
                                featuredSong = featured,
                                onPlayFeatured = { song ->
                                    playerConnection.playQueue(
                                        YouTubeQueue.radio(song.toMediaMetadata())
                                    )
                                },
                                onShuffleAll = {
                                    val pool = (startListeningSongs + mostPlayedSongsForHome.orEmpty()).distinctBy { it.id }.shuffled()
                                    if (pool.isNotEmpty()) {
                                        playerConnection.playQueue(
                                            ListQueue(
                                                title = "Swara Showcase",
                                                items = pool.map { it.toMediaItem() },
                                            )
                                        )
                                    }
                                },
                                onMoodChipClick = { mood ->
                                    selectedShowcaseMood = mood
                                },
                                selectedMood = selectedShowcaseMood,
                                isPlaying = isPlayingState.value,
                                onOpenPetCare = { showPetCareDialog = true },
                                onOpenPetAdopt = { showPetAdoptionDialog = true },
                                modifier = Modifier.launchRise(order = 1),
                            )
                        }
                    }
                    HomeStyle.PULSE -> {
                        item(key = "hero_pulse", contentType = "hero_pulse") {
                            com.swara.music.ui.component.SwaraPulseHomeTop(
                                quickItems = hopInLocalItems,
                                startSongs = startListeningSongs,
                                onQuickItemClick = { item ->
                                    when (item) {
                                        is Song -> playerConnection.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
                                        is Album -> navController.navigate("album/${item.id}")
                                        is Playlist -> navController.navigate("local_playlist/${item.id}")
                                        else -> navController.navigate("artist/${item.id}")
                                    }
                                },
                                onSongClick = { song ->
                                    playerConnection.playQueue(YouTubeQueue.radio(song.toMediaMetadata()))
                                },
                                onSongMenu = { song ->
                                    menuState.show {
                                        SongMenu(
                                            originalSong = song,
                                            navController = navController,
                                            onDismiss = menuState::dismiss,
                                        )
                                    }
                                },
                                onOpenDownloads = { navController.navigate("auto_playlist/downloaded") },
                                onOpenLiked = { navController.navigate("auto_playlist/liked") },
                                onShuffleMix = {
                                    val localPool = (startListeningSongs + mostPlayedSongsForHome.orEmpty()).distinctBy { it.id }.shuffled()
                                    if (localPool.isNotEmpty()) {
                                        playerConnection.playQueue(
                                            ListQueue(
                                                title = "Mix Harian",
                                                items = localPool.map { it.toMediaItem() },
                                            )
                                        )
                                    } else {
                                        val feedSongs = homePage?.sections.orEmpty()
                                            .flatMap { it.items.filterIsInstance<SongItem>() }
                                            .distinctBy { it.id }
                                            .shuffled()
                                        if (feedSongs.isNotEmpty()) {
                                            playerConnection.playQueue(
                                                YouTubeQueue.radio(feedSongs.first().toMediaMetadata())
                                            )
                                        }
                                    }
                                },
                                isPlaying = isPlayingState.value,
                                onOpenPetCare = { showPetCareDialog = true },
                                onOpenPetAdopt = { showPetAdoptionDialog = true },
                                modifier = Modifier.launchRise(order = 1),
                            )
                        }
                    }
                }

                // Swara v2.7.0: Pilihan Cepat (Play For You) di paling atas Beranda + filter mood inline
                if (!launchHold && variedQuickPicks.isNotEmpty()) {
                    homeItem("pilihan_cepat_title", revealSeen, "title") {
                        HomeSectionTitle(
                            title = if (selectedShowcaseMood != null) "Pilihan Cepat · $selectedShowcaseMood" else "Pilihan Cepat",
                            onClick = if (selectedShowcaseMood != null) ({ selectedShowcaseMood = null }) else null,
                        )
                    }
                    homeItem("pilihan_cepat_grid", revealSeen, "trackGrid") {
                        if (homeStyle == HomeStyle.PULSE) {
                            HomeTrackGrid(
                                items = variedQuickPicks,
                                state = quickForYouState,
                                rowSpacing = 6.dp,
                                columnWidth = trackColumnWidth,
                                key = { _, song -> "qp_${song.id}_${selectedShowcaseMood ?: "all"}" },
                                content = rankedTrackRow,
                            )
                        } else {
                            com.swara.music.ui.component.SwaraStyleQuickPicksCatalog(
                                isShowcase = homeStyle == HomeStyle.SHOWCASE,
                                songs = variedQuickPicks,
                                onPlaySong = { song ->
                                    playerConnection.playQueue(
                                        YouTubeQueue.radio(song.toMediaMetadata())
                                    )
                                },
                            )
                        }
                    }
                    item(key = "pilihan_cepat_spacer", contentType = "spacer") {
                        Spacer(modifier = Modifier.height(18.dp))
                    }
                }

                // nothing but bones while the launch intro plays; the rows reveal once it lands
                if (!launchHold) homeSections.forEach { section ->
                    when (section) {
                        HomeSection.Pinned -> {
                            pinnedItems.takeIf { it.isNotEmpty() }?.let { items ->
                                homeItem("pinned_title", revealSeen, "title") {
                                    HomeSectionTitle(title = stringResource(R.string.library_pinned))
                                }
                                homeItem("pinned_list", revealSeen, "cardRow") {
                                    HomeCardRow("pinned", items, revealSeen, key = { it.id }, content = ytItemCard)
                                }
                            }
                        }
                        HomeSection.RecentlyPlayed -> {
                            recentlyPlayed?.takeIf { it.isNotEmpty() }?.let { items ->
                                homeItem("recently_played_title", revealSeen, "title") {
                                    HomeSectionTitle(
                                        title = stringResource(R.string.recently_played),
                                        onClick = { navController.navigate("section_detail/recently_played") }
                                    )
                                }
                                homeItem("recently_played_list", revealSeen, "cardRow") {
                                    HomeCardRow("recently_played", items, revealSeen, key = { it.id }, content = localItemCard)
                                }
                            }
                        }
                        HomeSection.MostPlayed -> {
                            mostPlayedSongsForHome?.takeIf { it.isNotEmpty() }?.let { mostPlayed ->
                                homeItem("most_played_title", revealSeen, "title") {
                                    HomeSectionTitle(
                                        title = stringResource(R.string.home_most_played),
                                        onClick = { navController.navigate("section_detail/most_played") },
                                    )
                                }
                                homeItem("most_played_list", revealSeen, "trackGrid") {
                                    if (homeStyle == HomeStyle.PULSE) {
                                        HomeTrackGrid(
                                            items = mostPlayed,
                                            state = quickPicksLazyGridState,
                                            rowSpacing = 6.dp,
                                            columnWidth = trackColumnWidth,
                                            key = { _, song -> song.id },
                                            content = rankedTrackRow,
                                        )
                                    } else {
                                        com.swara.music.ui.component.SwaraStyleQuickPicksCatalog(
                                            isShowcase = homeStyle == HomeStyle.SHOWCASE,
                                            songs = mostPlayed,
                                            onPlaySong = { song ->
                                                playerConnection.playQueue(
                                                    YouTubeQueue.radio(song.toMediaMetadata())
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        HomeSection.History -> {
                            recentHistorySongs?.takeIf { it.isNotEmpty() }?.let { history ->
                                homeItem("history_title", revealSeen, "title") {
                                    HomeSectionTitle(
                                        title = stringResource(R.string.home_history),
                                        onClick = { navController.navigate("history") }
                                    )
                                }
                                homeItem("history_list", revealSeen, "trackGrid") {
                                    HomeTrackGrid(
                                        items = history,
                                        state = rememberTrackGridState(),
                                        rowSpacing = 6.dp,
                                        columnWidth = trackColumnWidth,
                                        key = { index, song -> "history_${index}_${song.id}" },
                                        content = trackRow,
                                    )
                                }
                            }
                        }
                        HomeSection.FromTheCommunity -> {
                            communityPlaylists?.takeIf { it.isNotEmpty() }?.let { playlists ->
                                homeItem("community_playlists_title", revealSeen, "title") {
                                    HomeSectionTitle(
                                        title = stringResource(R.string.from_the_community),
                                        onClick = { navController.navigate("section_detail/from_the_community") }
                                    )
                                }
                                homeItem("community_playlists_content", revealSeen, "cardRow") {
                                    HomeCardRow("community_playlists", playlists, revealSeen, key = { it.playlist.id }, content = communityCard)
                                }
                            }
                        }
                        HomeSection.ArtistList -> {
                            artistListItems?.takeIf { it.isNotEmpty() }?.let { items ->
                                homeItem("artist_list_title", revealSeen, "title") {
                                    // just a title: each box below is its own artist's page
                                    HomeSectionTitle(title = stringResource(R.string.artist_list))
                                }
                                homeItem("artist_list_content", revealSeen, "cardRow") {
                                    HomeCardRow("artist_list", items, revealSeen, key = { "${it.artistId}_${it.artistName}" }, content = artistGroupCard)
                                }
                            }
                        }
                        HomeSection.AllTimeHits -> {
                            allTimeHits?.takeIf { it.isNotEmpty() }?.let { hits ->
                                homeItem("all_time_hits_title", revealSeen, "title") {
                                    HomeSectionTitle(
                                        title = stringResource(R.string.all_time_hits),
                                        onClick = { navController.navigate("section_detail/all_time_hits") }
                                    )
                                }
                                homeItem("all_time_hits_list", revealSeen, "cardRow") {
                                    HomeCardRow("all_time_hits", hits, revealSeen, key = { it.id }, content = hitsCard)
                                }
                            }
                        }
                        HomeSection.LiveShows, HomeSection.MusicVideos -> {
                            val isLive = section == HomeSection.LiveShows
                            (if (isLive) liveRow else musicVideoRow)?.takeIf { it.isNotEmpty() }?.let { videos ->
                                homeItem("${section.id}_title", revealSeen, "title") {
                                    HomeSectionTitle(
                                        title = stringResource(if (isLive) R.string.live_shows else R.string.music_videos_for_you),
                                        onClick = { navController.navigate("section_detail/${section.id}") }
                                    )
                                }
                                homeItem("${section.id}_list", revealSeen, "cardRow") {
                                    HomeCardRow(section.id, videos, revealSeen, key = { it.item.id }, content = videoRowCard)
                                }
                            }
                        }
                        is HomeSection.Category -> {
                            homeCategories?.firstOrNull { it.id == section.categoryId }?.let { category ->
                                homeItem("${section.id}_title", revealSeen, "title") {
                                    val title = when (category.kind) {
                                        HomeCategory.Kind.NewFromArtists -> stringResource(R.string.home_new_from_your_artists)
                                        else -> category.title
                                    }
                                    HomeSectionTitle(
                                        label = when (category.kind) {
                                            HomeCategory.Kind.BecauseYouLike -> stringResource(R.string.home_because_you_like)
                                            HomeCategory.Kind.MoreLikeArtist -> stringResource(R.string.home_more_like)
                                            HomeCategory.Kind.YourGenre -> stringResource(R.string.home_because_you_listen_to)
                                            HomeCategory.Kind.NewGenre -> stringResource(R.string.home_try_something_new)
                                            HomeCategory.Kind.NewFromArtists -> null
                                        },
                                        title = title,
                                        thumbnail = category.thumbnailUrl?.let { thumbnailUrl ->
                                            {
                                                AsyncImage(
                                                    model = thumbnailUrl.resize(90, 90),
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(
                                                            if (category.kind == HomeCategory.Kind.MoreLikeArtist) {
                                                                CircleShape
                                                            } else {
                                                                RoundedCornerShape(ThumbnailCornerRadius)
                                                            }
                                                        )
                                                )
                                            }
                                        },
                                        onClick = category.endpoint?.let { endpoint ->
                                            {
                                                if (category.kind == HomeCategory.Kind.MoreLikeArtist) {
                                                    navController.navigate("artist/${endpoint.browseId}")
                                                } else {
                                                    navController.navigate("genre/${endpoint.browseId}?params=${endpoint.params}")
                                                }
                                            }
                                        },
                                    )
                                }
                                homeItem("${section.id}_list", revealSeen, "cardRow") {
                                    HomeCardRow(section.id, category.items, revealSeen, key = { it.id }, content = ytItemCard)
                                }
                            }
                        }
                        HomeSection.AccountPlaylists -> {
                            if (!localPlaylists.isNullOrEmpty() || !accountPlaylists.isNullOrEmpty()) {
                                homeItem("account_playlists_title", revealSeen, "title") {
                                    Box {
                                        HomeSectionTitle(
                                            label = stringResource(R.string.home_your_playlists),
                                            title = accountName,
                                            thumbnail = {
                                                if (profileImageUrl != null) {
                                                    AsyncImage(
                                                        model = profileImageRequest,
                                                        placeholder = painterResource(id = R.drawable.person),
                                                        error = painterResource(id = R.drawable.person),
                                                        contentDescription = null,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .size(30.dp)
                                                            .clip(CircleShape)
                                                    )
                                                } else {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.person),
                                                        contentDescription = null,
                                                        tint = (if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White).copy(alpha = 0.69f),
                                                        modifier = Modifier.size(30.dp)
                                                    )
                                                }
                                            },
                                        )

                                    }
                                }

                                homeItem("account_playlists_list", revealSeen, "cardRow") {
                                    LazyRow(
                                        state = rememberCardRowState(),
                                        contentPadding = PaddingValues(horizontal = HomeContentInset),
                                        horizontalArrangement = Arrangement.spacedBy(HomeCardSpacing)
                                    ) {
                                        localPlaylists?.let { items ->
                                            items(items = items, key = { it.id }) { item ->
                                                localItemCard(item)
                                            }
                                        }
                                        accountPlaylists?.let { items ->
                                            items(items = items, key = { it.id }) { item ->
                                                ytItemCard(item)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        HomeSection.DontForgetTheseSongs -> {
                            forgottenFavorites?.takeIf { it.isNotEmpty() }?.let { forgottenFavorites ->
                                homeItem("forgotten_favorites_title", revealSeen, "title") {
                                    HomeSectionTitle(
                                        title = stringResource(R.string.dont_forget_these_songs),
                                        onClick = { navController.navigate("section_detail/forgotten_favorites") },
                                    )
                                }
                                homeItem("forgotten_favorites_list", revealSeen, "trackGrid") {
                                    HomeTrackGrid(
                                        items = forgottenFavorites,
                                        state = forgottenFavoritesLazyGridState,
                                        rowSpacing = 6.dp,
                                        columnWidth = trackColumnWidth,
                                        key = { _, song -> song.id },
                                        content = trackRow,
                                    )
                                }
                            }
                        }
                        is HomeSection.HomePageSection -> {
                            val sectionData = homePage?.sections?.getOrNull(section.index)
                            sectionData?.let {
                                homeItem("home_section_title_${section.id}", revealSeen, "title") {
                                    HomeSectionTitle(
                                        title = sectionData.title,
                                        label = sectionData.label,
                                        thumbnail = sectionData.thumbnail?.let { thumbnailUrl ->
                                            {
                                                val shape = if (sectionData.endpoint?.isArtistEndpoint == true) {
                                                    CircleShape
                                                } else {
                                                    RoundedCornerShape(ThumbnailCornerRadius)
                                                }
                                                AsyncImage(
                                                    model = thumbnailUrl,
                                                    contentDescription = null,
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(shape)
                                                )
                                            }
                                        },
                                        onClick = sectionData.endpoint?.let { endpoint ->
                                            {
                                                when {
                                                    endpoint.browseId == "FEmusic_moods_and_genres" ->
                                                        navController.navigate("mood_and_genres")
                                                    endpoint.params != null ->
                                                        navController.navigate("youtube_browse/${endpoint.browseId}?params=${endpoint.params}")
                                                    else ->
                                                        navController.navigate("browse/${endpoint.browseId}")
                                                }
                                            }
                                        },
                                    )
                                }

                                homeItem("home_section_list_${section.id}", revealSeen, "cardRow") {
                                    val videos = feedVideoRows[section.index]
                                    if (videos != null) {
                                        HomeCardRow(
                                            "home_section_${section.id}",
                                            videos,
                                            revealSeen,
                                            key = { it.item.id },
                                            content = videoRowCard,
                                        )
                                    } else {
                                        HomeCardRow("home_section_${section.id}", sectionData.items, revealSeen, key = { it.id }, content = ytItemCard)
                                    }
                                }
                            }
                        }
                    }

                    item(key = "section_spacer_${section.id}", contentType = "spacer") {
                        Spacer(modifier = Modifier.height(34.dp))
                    }
                }

                // only while something is really on its way; a page token alone used to leave
                // these bones up forever when the next page couldn't load
                if (launchHold || (isFirstLoad && speedDialItems.isEmpty() && keepListening.isNullOrEmpty()) || isLoadingMore) {
                    item(key = "loading_bones", contentType = "bones") {
                        BonesHost(
                            modifier = Modifier
                                .animateItem(
                                    fadeInSpec = tween(220),
                                    placementSpec = null,
                                    fadeOutSpec = tween(220),
                                )
                                .launchRise(order = 2)
                        ) {
                            repeat(2) {
                                HomeSectionBones()
                                Spacer(modifier = Modifier.height(34.dp))
                            }
                        }
                    }
                }

                item(key = "bottom_spacer", contentType = "spacer") {
                    Spacer(modifier = Modifier.height(30.dp))
                }
            }
            }

            Box(
                modifier = Modifier.fillMaxWidth()
            ) {

                val showHeroOverlay by remember { derivedStateOf { heroScrollProgressProvider() > 0.01f } }
                if (showHeroOverlay) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer { alpha = heroScrollProgressProvider().coerceIn(0f, 1f) }
                    ) {
                        ProgressiveGlassBackground(
                            state = homeGlassState,
                            maxBlurRadius = {
                                val sheetProgress = playerBottomSheetState?.progress ?: 0f
                                26f * heroScrollProgressProvider().coerceIn(0f, 1f) * (1f - sheetProgress.coerceIn(0f, 1f))
                            },
                            foundationColor = backgroundColor,
                            direction = BlurDirection.BottomToTop,

                            steps = 3,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    val progressiveBar = com.swara.music.ui.component.rememberProgressiveBlur()
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .drawWithCache {
                                // every stop is black, so the fade is built once and only its alpha follows the scroll
                                val fade = if (progressiveBar) {
                                    val topScrim = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFFFAFAFC) else Color.Black
                                    Brush.verticalGradient(
                                        0f to topScrim.copy(alpha = 0.94f),
                                        0.3f to topScrim.copy(alpha = 0.65f),
                                        0.6f to topScrim.copy(alpha = 0.30f),
                                        1f to Color.Transparent
                                    )
                                } else {
                                    val topScrim = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFFFAFAFC) else Color.Black
                                    androidx.compose.ui.graphics.SolidColor(topScrim.copy(alpha = com.swara.music.ui.component.FlatBarScrimAlpha))
                                }
                                onDrawBehind {
                                    drawRect(brush = fade, alpha = (heroScrollProgressProvider() * 1.35f).coerceIn(0f, 1f))
                                }
                            }
                    )
                }

                // Swara v2.7.2: Holiday string lights removed for a clean top header

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            top = WindowInsets.stableSystemBars.asPaddingValues().calculateTopPadding() + 8.dp,
                            bottom = 10.dp,
                            start = HomeContentInset,
                            end = 24.dp
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isScrolled by remember { derivedStateOf { heroScrollProgress > 0.5f } }
                    val topBarProgress by animateFloatAsState(
                        targetValue = if (isScrolled) 1f else 0f,
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                        label = "topBarProgress"
                    )

                    // Swara v2.2.2 Holiday & New Year Event: Realistic Santa Hat atop Swara logo (tap shuffles 20+ holiday/New Year seeds) + WRAP '26 > badge
                    val holidayHaptics = com.swara.music.ui.haptics.rememberSwaraHaptics()
                    var lastHolidaySeed by remember { mutableStateOf<String?>(null) }
                    val holidaySeeds = remember {
                        listOf(
                            "aAkMkVFwAoo", // Mariah Carey - All I Want for Christmas Is You
                            "E8gmARGvPlI", // Wham! - Last Christmas
                            "gset79KMmt0", // Sia - Snowman
                            "nlR0MkrRklg", // Ariana Grande - Santa Tell Me
                            "AN_R4pR1hck", // Andy Williams - It's the Most Wonderful Time of the Year
                            "sE3uRRFVsmc", // Michael Buble - It's Beginning to Look a Lot Like Christmas
                            "Z0ajuTaHBtM", // Bobby Helms - Jingle Bell Rock
                            "1qYz7rfgLWE", // Brenda Lee - Rockin' Around the Christmas Tree
                            "J-8VCL4uSUc", // Kelly Clarkson - Underneath the Tree
                            "LUjn3RpkcKY", // Justin Bieber - Mistletoe
                            "3Uo0JAUWijM", // ABBA - Happy New Year
                            "fJ9rUzIMcZQ", // Queen - Bohemian Rhapsody (New Year classic)
                            "yXQViqx6GMY", // Mariah Carey - All I Want for Christmas Is You (Classic)
                            "mN7LW0Y00kE", // Dean Martin - Let It Snow!
                            "Rnil5LyK_B0", // Jose Feliciano - Feliz Navidad
                            "wKhRnZZ0cJI", // Nat King Cole - The Christmas Song
                            "4YCoSF-voHY", // Laufey - Winter Wonderland
                            "s_W9k0o4c4U", // Sabrina Carpenter - A Nonsense Christmas
                            "0bhsXykXxfg", // John Lennon - Happy Xmas (War Is Over)
                            "k6zW225k_O0", // Taylor Swift - New Year's Day
                        )
                    }
                    Box(contentAlignment = Alignment.CenterStart) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.graphicsLayer {
                                alpha = (1f - topBarProgress * 2.2f).coerceIn(0f, 1f)
                                val scale = 1f - topBarProgress * 0.22f
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            },
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        holidayHaptics.play(com.swara.music.ui.haptics.SwaraHaptic.Select)
                                        val currentId = playerConnection.mediaMetadata.value?.id
                                        val homeSongIds = buildList {
                                            homePage?.sections.orEmpty().forEach { sec ->
                                                sec.items.filterIsInstance<SongItem>().forEach { add(it.id) }
                                            }
                                        }.distinct()
                                        val pool = if (homeSongIds.isNotEmpty()) homeSongIds else holidaySeeds
                                        val candidates = pool.filter { it != lastHolidaySeed && it != currentId }
                                        val seed = (candidates.ifEmpty { pool }).shuffled().first()
                                        lastHolidaySeed = seed
                                        com.swara.music.ui.component.TopToaster.show(
                                            text = "Memutar lagu acak untukmu...",
                                            iconRes = R.drawable.ic_mochy_mark,
                                        )
                                        playerConnection.playQueue(
                                            YouTubeQueue(
                                                WatchEndpoint(videoId = seed, playlistId = "RDAMVM$seed"),
                                            ),
                                        )
                                    },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_mochy_mark),
                                    contentDescription = "Swara",
                                    tint = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White,
                                    modifier = Modifier
                                        .launchMarkTarget()
                                        .size(HomeMarkWidth, HomeMarkHeight),
                                )
                                // Santa hat removed in Swara v2.3.2
                            }

                            // Swara v2.7.3: Monthly Auto-Trigger Wrap badge (days 25-31 only, abbreviated month e.g. "WRAP JAN")
                            val wrapBadgeLabel = remember {
                                val cal = java.util.Calendar.getInstance()
                                val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
                                if (day in 25..31) {
                                    val monthsShort = listOf("JAN", "FEB", "MAR", "APR", "MEI", "JUN", "JUL", "AGU", "SEP", "OKT", "NOV", "DES")
                                    val m = cal.get(java.util.Calendar.MONTH).coerceIn(0, 11)
                                    "WRAP ${monthsShort[m]}"
                                } else null
                            }
                            if (wrapBadgeLabel != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114).copy(alpha = 0.09f)
                                            else Color.White.copy(alpha = 0.16f)
                                        )
                                        .clickable {
                                            holidayHaptics.play(com.swara.music.ui.haptics.SwaraHaptic.Select)
                                            navController.navigate("recap")
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = wrapBadgeLabel,
                                        color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White,
                                        fontFamily = com.swara.music.ui.theme.activeSwaraFontFamily(),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp,
                                        letterSpacing = 0.6.sp,
                                    )
                                    Text(
                                        text = "›",
                                        color = (if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White).copy(alpha = 0.72f),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.graphicsLayer {
                                // Non-overlapping cross-fade: only appears once Swara logo + WRAP '26 have faded out
                                alpha = ((topBarProgress - 0.52f) / 0.48f).coerceIn(0f, 1f)
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.home),
                                style = TextStyle(
                                    fontFamily = com.swara.music.ui.theme.activeSwaraFontFamily(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    letterSpacing = (-0.06).em,
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .launchRise(order = 0, distance = HomeTopBarRise)
                            .graphicsLayer {
                                val scale = 1f - (topBarProgress * 0.1f)
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TransformOrigin(1f, 0.5f)
                            }
                            .height(44.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { showProfilePopover = true },
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
            val avatarBoundsModifier = Modifier
                            if (profileImageUrl != null) {
                                AsyncImage(
                                    model = profileImageRequest,
                                    placeholder = painterResource(R.drawable.person),
                                    error = painterResource(R.drawable.person),
                                    contentDescription = stringResource(R.string.profile_label),
                                    modifier = avatarBoundsModifier
                                        .size(36.dp)
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(
                                    modifier = avatarBoundsModifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.person),
                                        contentDescription = stringResource(R.string.profile_label),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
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
    if (showPetAdoptionDialog) {
        com.swara.music.ui.component.SwaraPetAdoptionDialog(
            onDismiss = { showPetAdoptionDialog = false },
            onAdopted = { showPetAdoptionDialog = false },
        )
    }
    if (showPetCareDialog) {
        com.swara.music.ui.component.SwaraPetCareDialog(
            isPlaying = isPlayingState.value,
            onDismiss = { showPetCareDialog = false },
        )
    }
    
    HomeProfilePopoverOverlay(
        visible = showProfilePopover,
        displayName = accountName.ifBlank { "Swara" },
        avatarModel = profileImageRequest,
        onDismiss = { showProfilePopover = false },
        onOpenProfile = { navController.navigateToTab("settings") },
        onOpenEditHome = { showEditHomeSheet = true },
        onOpenSettings = { navController.navigate("mochy_settings") },
    )
    EditHomeSectionsSheet(
        visible = showEditHomeSheet,
        savedOrderCsv = homeSectionOrderCsv,
        savedHiddenCsv = homeHiddenSectionsCsv,
        onSave = { orderCsv, hiddenCsv ->
            homeSectionOrderCsv = orderCsv
            homeHiddenSectionsCsv = hiddenCsv
        },
        onDismiss = { showEditHomeSheet = false },
    )
}
}
