// LibraryHomeScreen.kt
//
// The Library tab's landing page: collapsing title + search, then All / Local / Cached / History /
// Genres / Imported. All has the import banner, Pinned, the four category cards, Recently
// added and Liked; the others are in LibraryLocalTab.kt, LibraryCachedTab.kt, LibraryMoreTabs.kt and
// LibraryImportedTab.kt. While songs download or files come in from the phone, a progress card sits
// at the top of All and Local.

package com.swara.music.ui.screens.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.swara.music.ui.menu.rememberResyncAll
import com.swara.music.LocalPlayerAwareWindowInsets
import com.swara.music.R
import com.swara.music.LocalPlayerConnection
import com.swara.music.constants.HideLibraryImportBannerKey
import com.swara.music.constants.ProfilePicUriKey
import com.swara.music.db.entities.Song
import com.swara.music.extensions.toMediaItem
import com.swara.music.models.TransferBatch
import com.swara.music.playback.queues.ListQueue
import com.swara.music.ui.component.GlassState
import com.swara.music.ui.component.LikedCover
import com.swara.music.ui.component.LocalMenuState
import com.swara.music.ui.component.navigateToTab
import com.swara.music.ui.menu.SongMenu
import com.swara.music.ui.screens.search.SearchAvatar
import com.swara.music.ui.screens.search.SearchHorizontalPadding
import com.swara.music.ui.screens.search.rememberCollapseProgress
import com.swara.music.ui.screens.settings.importsync.ImportProgressRoute
import com.swara.music.utils.rememberPreference
import com.swara.music.viewmodels.HistoryViewModel
import com.swara.music.viewmodels.LibraryHomeViewModel
import com.swara.music.viewmodels.LocalGenresViewModel
import com.swara.music.viewmodels.LibraryImportViewModel
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem

@Composable
fun LibraryHomeScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    pureBlack: Boolean = false,
) {
    val viewModel: LibraryHomeViewModel = hiltViewModel()
    val importViewModel: LibraryImportViewModel = hiltViewModel()
    val playerConnection = LocalPlayerConnection.current
    val menuState = LocalMenuState.current

    val pinnedItems by viewModel.pinnedItems.collectAsState()
    val songs by viewModel.songs.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val albums by viewModel.albums.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val likedSongs by viewModel.likedSongs.collectAsState()
    val importedSources by viewModel.importedSources.collectAsState()
    val playlistSources by viewModel.playlistSources.collectAsState()
    val importedAlbums by viewModel.importedAlbums.collectAsState()
    val importProgress by viewModel.importProgress.collectAsState()
    val downloads by importViewModel.downloads.collectAsState()
    val localImports by importViewModel.localImports.collectAsState()

    var tab by rememberSaveable { mutableStateOf(LibraryTab.All) }
    // only the open tab's shelf is collected; null while it is first read
    val shelfData = tab.shelf?.let { collectShelfTabData(viewModel, it) }
    val localActions = rememberLocalImportActions(importViewModel)

    // read inside the Cached and History tabs' rows only, so playback changes don't recompose this screen
    val nowPlaying = playerConnection?.mediaMetadata?.collectAsState()
    val isPlaying = playerConnection?.isEffectivelyPlaying?.collectAsState()

    // the History and Genres tabs only load once they're opened: one reads every play, the other every local song's genre
    val historyEvents = if (tab == LibraryTab.History) {
        hiltViewModel<HistoryViewModel>().events.collectAsState().value
    } else {
        null
    }
    val genres = if (tab == LibraryTab.Genres) {
        hiltViewModel<LocalGenresViewModel>().genres.collectAsState().value
    } else {
        null
    }

    val profilePicStr by rememberPreference(ProfilePicUriKey, defaultValue = "")
    val (hideImportBanner, onHideImportBannerChange) = rememberPreference(HideLibraryImportBannerKey, defaultValue = false)

    var query by remember { mutableStateOf(TextFieldValue()) }
    val results = remember(query.text, songs, artists, albums, playlists, tab, shelfData) {
        val q = query.text.trim()
        when {
            q.isBlank() -> emptyList()
            tab.shelf != null -> shelfData?.let { searchShelf(q, it.songs, it.artists, it.albums, it.playlists) }.orEmpty()
            else -> searchLibrary(q, songs, artists, albums, playlists)
        }
    }
    val services = remember(importedSources, playlists, playlistSources, importedAlbums) {
        importedServices(importedSources, playlists, playlistSources, importedAlbums)
    }

    val listState = rememberLazyListState()
    val glassState = remember { GlassState() }
    val collapse = rememberCollapseProgress(listState)
    val bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()

    val openImportSheet = { menuState.showLibraryImportSheet() }
    val openImportProgress = { navController.navigate(ImportProgressRoute) }
    val resyncAll = rememberResyncAll(navController)
    val openTransfer = { kind: TransferKind -> menuState.showTransferSheet(kind, importViewModel) }

    // Swara v2.1.11: Direct Swara Wrap entry inside Pustaka (Library tab)
    val wrapDatabase = com.swara.music.LocalDatabase.current
    val wrapScope = androidx.compose.runtime.rememberCoroutineScope()
    val wrapDensity = androidx.compose.ui.platform.LocalDensity.current
    val (wrapUsername) = rememberPreference(com.swara.music.constants.UsernameKey, "")
    val (wrapCardNumber) = rememberPreference(com.swara.music.constants.ProfileCardNumberKey, "")
    val (wrapJoinedEpoch) = rememberPreference(com.swara.music.constants.ProfileJoinedEpochDayKey, -1L)
    val wrapTotalMs by remember(wrapDatabase) { wrapDatabase.totalListeningTimeMs() }.collectAsState(initial = 0L)
    var wrapStory by remember { mutableStateOf<Pair<com.swara.music.ui.screens.recap.RecapStoryData, com.swara.music.ui.screens.recap.RecapAnchors>?>(null) }
    var wrapLoading by remember { mutableStateOf(false) }
    var wrapCardRect by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val wrapMonthLabel = remember {
        val now = java.time.LocalDate.now()
        val m = now.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale("id", "ID"))
            .replaceFirstChar { it.uppercase() }
        "$m ${now.year}"
    }
    val openSwaraWrap: () -> Unit = {
        if (!wrapLoading) {
            wrapLoading = true
            wrapScope.launch {
                val res = runCatching {
                    com.swara.music.ui.screens.recap.RecapRepository.recapFor(
                        wrapDatabase,
                        java.time.LocalDate.now(),
                        force = true,
                    )
                }.getOrNull()
                wrapLoading = false
                if (res is com.swara.music.ui.screens.recap.RecapAvailability.Ready) {
                    val joinedDate = if (wrapJoinedEpoch >= 0L) java.time.LocalDate.ofEpochDay(wrapJoinedEpoch) else java.time.LocalDate.now()
                    val joinedTxt = joinedDate.format(com.swara.music.ui.screens.recap.DateLong)
                    val photoVal: Any? = profilePicStr.takeIf { it.isNotBlank() }?.let { if (it.contains("://")) it else "file://$it" }
                    val fallbackRect = with(wrapDensity) {
                        androidx.compose.ui.geometry.Rect(24.dp.toPx(), 180.dp.toPx(), 340.dp.toPx(), 360.dp.toPx())
                    }
                    val anchorRect = if (wrapCardRect.width > 10f) wrapCardRect else fallbackRect
                    wrapStory = com.swara.music.ui.screens.recap.RecapStoryData(
                        stats = res.stats,
                        monthProgress = res.monthProgressPercent,
                        username = wrapUsername.ifBlank { "Swara" },
                        photo = photoVal,
                        cardNumber = wrapCardNumber.ifBlank { "00000000000" },
                        joinedText = joinedTxt,
                        joinedDate = joinedDate,
                        allTimeMs = wrapTotalMs,
                    ) to com.swara.music.ui.screens.recap.RecapAnchors(
                        expandedCard = anchorRect,
                        headerCard = anchorRect,
                        headerHeight = anchorRect.bottom,
                        topInset = with(wrapDensity) { 36.dp.toPx() },
                    )
                } else {
                    com.swara.music.ui.component.TopToaster.show(
                        text = "Putar beberapa lagu dulu untuk membuka Swara Wrap",
                        iconRes = R.drawable.ic_mochy_mark,
                    )
                }
            }
        }
    }



    BackHandler(enabled = tab != LibraryTab.All) { tab = LibraryTab.All }
    Box(modifier = modifier.fillMaxSize()) {
        LibraryScaffold(
            title = stringResource(R.string.filter_library),
            subtitle = null,
            searchPlaceholder = when (tab) {
                LibraryTab.Local -> stringResource(R.string.library_local_search)
                LibraryTab.Cached -> stringResource(R.string.library_cached_search)
                else -> stringResource(R.string.library_all_search)
            },
            query = query,
            onQueryChange = { query = it },
            listState = listState,
            glassState = glassState,
            collapseProvider = { collapse.value },
            pureBlack = pureBlack,
            trailing = {
                SearchAvatar(
                    imageUrl = profilePicStr.ifBlank { null },
                    onClick = { navController.navigateToTab("settings") },
                )
            },
            bottomInset = bottomInset,
        ) {
            if (tab != LibraryTab.All) {
                item(key = "back_to_all") {
                    Row(
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = SearchHorizontalPadding, vertical = 6.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(999.dp))
                            .background(androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { tab = LibraryTab.All }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        androidx.compose.material3.Text(
                            text = "← " + stringResource(R.string.library_tab_all),
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            fontSize = 13.sp,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            if (query.text.isNotBlank()) {
                librarySearchResults(
                    results = results,
                    query = query.text,
                    onOpen = { item ->
                        if (shelfData != null) {
                            openShelfResult(item, shelfData, navController, playerConnection)
                        } else {
                            openLibraryItem(item, navController, playerConnection, songs)
                        }
                    },
                )
                return@LibraryScaffold
            }

            when (tab) {
                LibraryTab.All -> {
                    libraryProgressCards(downloads, localImports, openTransfer)
                    item(key = "swara_wrap_entry_card") {
                        val isLight = com.swara.music.ui.theme.SwaraThemeState.isLight
                        val cardBrush = if (isLight) {
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                colors = listOf(
                                    androidx.compose.ui.graphics.Color(0xFF1D1E2C),
                                    androidx.compose.ui.graphics.Color(0xFF332854),
                                    androidx.compose.ui.graphics.Color(0xFF1E324A),
                                ),
                            )
                        } else {
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                colors = listOf(
                                    androidx.compose.ui.graphics.Color(0xFF1C192E),
                                    androidx.compose.ui.graphics.Color(0xFF2D214D),
                                    androidx.compose.ui.graphics.Color(0xFF17273C),
                                ),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = SearchHorizontalPadding, vertical = 6.dp)
                                .onGloballyPositioned { coords ->
                                    wrapCardRect = coords.boundsInRoot()
                                }
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp))
                                .background(cardBrush)
                                .clickable(onClick = openSwaraWrap)
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                        ) {
                            Row(
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Box(
                                    contentAlignment = androidx.compose.ui.Alignment.Center,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                        .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.14f)),
                                ) {
                                    val firstCover = songs.firstOrNull()?.song?.thumbnailUrl
                                    if (!firstCover.isNullOrBlank()) {
                                        coil3.compose.AsyncImage(
                                            model = firstCover,
                                            contentDescription = null,
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        androidx.compose.material3.Icon(
                                            painter = androidx.compose.ui.res.painterResource(R.drawable.ic_mochy_mark),
                                            contentDescription = null,
                                            tint = androidx.compose.ui.graphics.Color.White,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    androidx.compose.material3.Text(
                                        text = "SWARA WRAP · ${wrapMonthLabel.uppercase()}",
                                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.70f),
                                        fontSize = 10.5.sp,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                        maxLines = 1,
                                    )
                                    androidx.compose.material3.Text(
                                        text = "Kilas Balik Musikmu",
                                        color = androidx.compose.ui.graphics.Color.White,
                                        fontSize = 17.sp,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        maxLines = 1,
                                    )
                                    androidx.compose.material3.Text(
                                        text = "Artis teratas, jam puncak & struk Swara",
                                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.72f),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(androidx.compose.ui.graphics.Color.White)
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                ) {
                                    androidx.compose.material3.Text(
                                        text = if (wrapLoading) "..." else "Buka",
                                        color = androidx.compose.ui.graphics.Color(0xFF111114),
                                        fontSize = 12.5.sp,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                    item(key = "swara_library_hero") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = SearchHorizontalPadding, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // Lagu kamu hero card with Putar / Acak pills
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp))
                                    .background(androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.065f))
                                    .clickable { navController.navigate("library/songs") }
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Row(
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    androidx.compose.material3.Icon(
                                        painter = androidx.compose.ui.res.painterResource(R.drawable.library_music),
                                        contentDescription = null,
                                        tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(28.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        androidx.compose.material3.Text(
                                            text = "Lagu kamu",
                                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                            fontSize = 18.sp,
                                            maxLines = 1,
                                        )
                                        androidx.compose.material3.Text(
                                            text = "${songs.size} lagu di pustaka",
                                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                        )
                                    }
                                    androidx.compose.material3.Icon(
                                        painter = androidx.compose.ui.res.painterResource(R.drawable.navigate_next),
                                        contentDescription = null,
                                        tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                if (songs.isNotEmpty()) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                                                .background(androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
                                                .clickable {
                                                    playerConnection?.playQueue(
                                                        ListQueue(
                                                            title = "Lagu kamu",
                                                            items = songs.map { it.toMediaItem() },
                                                            startIndex = 0,
                                                        ),
                                                    )
                                                }
                                                .padding(vertical = 10.dp),
                                        ) {
                                            androidx.compose.material3.Icon(
                                                painter = androidx.compose.ui.res.painterResource(R.drawable.play),
                                                contentDescription = null,
                                                tint = androidx.compose.material3.MaterialTheme.colorScheme.surface,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            androidx.compose.material3.Text(
                                                text = "Putar",
                                                color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
                                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                                fontSize = 13.5.sp,
                                            )
                                        }
                                        Row(
                                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                                                .background(androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
                                                .clickable {
                                                    playerConnection?.playQueue(
                                                        ListQueue(
                                                            title = "Lagu kamu",
                                                            items = songs.shuffled().map { it.toMediaItem() },
                                                            startIndex = 0,
                                                        ),
                                                    )
                                                }
                                                .padding(vertical = 10.dp),
                                        ) {
                                            androidx.compose.material3.Icon(
                                                painter = androidx.compose.ui.res.painterResource(R.drawable.shuffle),
                                                contentDescription = null,
                                                tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            androidx.compose.material3.Text(
                                                text = "Acak",
                                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                                fontSize = 13.5.sp,
                                            )
                                        }
                                    }
                                }
                            }

                            // Clean flat rows (no stacked duplicate boxes)
                            val flatRows: List<Triple<String, Int, () -> Unit>> = listOf(
                                Triple("Tanpa internet", R.drawable.download, { navController.navigate("auto_playlist/downloaded") }),
                                Triple("Lagu di cache", R.drawable.cached, { tab = LibraryTab.Cached }),
                                Triple("Yang kamu simpan", R.drawable.favorite, { navController.navigate("auto_playlist/liked") }),
                                Triple("Playlist", R.drawable.queue_music, { navController.navigate("library/playlists") }),
                                Triple("Musik lokal", R.drawable.library_music, { tab = LibraryTab.Local }),
                                Triple(stringResource(R.string.swara_lib_import_music), R.drawable.add, { openImportSheet() }),
                            )
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                flatRows.forEach { (label, iconRes, action) ->
                                    Row(
                                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                            .clickable { action() }
                                            .padding(horizontal = 8.dp, vertical = 13.dp),
                                    ) {
                                        androidx.compose.material3.Icon(
                                            painter = androidx.compose.ui.res.painterResource(iconRes),
                                            contentDescription = label,
                                            tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                            modifier = Modifier.size(20.dp),
                                        )
                                        androidx.compose.material3.Text(
                                            text = label,
                                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                            fontSize = 15.sp,
                                            modifier = Modifier.weight(1f),
                                        )
                                        androidx.compose.material3.Icon(
                                            painter = androidx.compose.ui.res.painterResource(R.drawable.navigate_next),
                                            contentDescription = null,
                                            tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    libraryAllTab(
                        pinnedItems = pinnedItems,
                        songs = songs,
                        artists = artists.size,
                        artistCovers = artists.take(4).map { it.artist.thumbnailUrl },
                        albums = albums.size,
                        albumCovers = albums.take(4).map { it.album.thumbnailUrl },
                        playlists = playlists.size,
                        playlistCovers = playlists.take(2).flatMap { it.thumbnails },
                        likedSongs = likedSongs,
                        importBanner = if (importProgress.isRunning) {
                            {
                                LibraryImportBanner(
                                    progress = importProgress,
                                    onOpenSheet = openImportSheet,
                                    onOpenProgress = openImportProgress,
                                    onDismiss = { onHideImportBannerChange(true) },
                                    modifier = Modifier.padding(horizontal = SearchHorizontalPadding),
                                )
                            }
                        } else {
                            null
                        },
                        onOpen = { item -> openLibraryItem(item, navController, playerConnection, songs) },
                        onUnpin = viewModel::unpin,
                        navController = navController,
                    )
                }

                LibraryTab.Local -> {
                    val local = shelfData ?: return@LibraryScaffold
                    libraryProgressCards(downloads, localImports, openTransfer)
                    libraryLocalTab(
                        data = local,
                        hasStorageAccess = localActions.hasStorageAccess,
                        onImport = localActions::importFromPhone,
                        onScan = localActions::scanPhone,
                        onManage = {
                            menuState.showManageLocalSheet(
                                viewModel = importViewModel,
                                onRescan = localActions::rescan,
                                onAddFolder = localActions::pickFolder,
                                onRemoveFromList = { menuState.showRemoveLocalSheet(local.files, importViewModel) },
                            )
                        },
                        navController = navController,
                    )
                }

                LibraryTab.Cached -> {
                    val cached = shelfData ?: return@LibraryScaffold
                    libraryCachedTab(
                        data = cached,
                        nowPlayingId = { nowPlaying?.value?.id },
                        isPlaying = { isPlaying?.value == true },
                        onPlay = { song -> playShelf(cached, cached.songs.indexOf(song), playerConnection) },
                        onMenu = { song ->
                            menuState.show {
                                SongMenu(originalSong = song, navController = navController, onDismiss = menuState::dismiss)
                            }
                        },
                        onManage = {
                            menuState.showManageCachedSheet(
                                cachedSongs = cached.songs,
                                onClearCache = viewModel::clearCache,
                                onRemove = viewModel::removeFromCache,
                            )
                        },
                        navController = navController,
                    )
                }

                LibraryTab.History -> libraryHistoryTab(historyEvents, nowPlaying, isPlaying, playerConnection, navController)

                LibraryTab.Genres -> libraryGenresTab(genres, navController)

                LibraryTab.Imported -> libraryImportedTab(
                    importProgress = importProgress,
                    services = services,
                    onOpenImportSheet = openImportSheet,
                    onOpenImportProgress = openImportProgress,
                    onOpenSongs = { navController.navigate("library/imported/${it.key}") },
                    onOpenPlaylists = { navController.navigate("library/imported/${it.key}/playlists") },
                    onOpenAlbums = { navController.navigate("library/imported/${it.key}/albums") },
                    onManage = {
                        menuState.showManageImportsSheet(
                            sources = services.filterNot { it.isEmpty }.map { it.source },
                            viewModel = importViewModel,
                            onResyncAll = resyncAll,
                        )
                    },
                )
            }
        }

        wrapStory?.let { (data, anchors) ->
            val payload = com.swara.music.ui.screens.recap.recapBarcodePayload(data.stats.range)
            com.swara.music.ui.screens.recap.RecapStoryHost(
                data = data,
                anchors = anchors,
                payload = payload,
                caption = com.swara.music.ui.screens.recap.recapBarcodeCaption(payload, data.cardNumber),
                onCovered = {},
                onReturned = {},
                onClosed = { wrapStory = null },
            )
        }
    }
}

/** The download and local import cards; each only shows while its job runs. */
private fun LazyListScope.libraryProgressCards(
    downloads: TransferBatch,
    localImports: TransferBatch,
    onOpen: (TransferKind) -> Unit,
) {
    item(key = "progress_cards") {
        Column(modifier = Modifier.padding(horizontal = SearchHorizontalPadding)) {
            LibraryProgressCard(stringResource(TransferKind.Downloads.title), downloads, onClick = { onOpen(TransferKind.Downloads) })
            LibraryProgressCard(stringResource(TransferKind.LocalImport.title), localImports, onClick = { onOpen(TransferKind.LocalImport) })
        }
    }
}

private fun LazyListScope.libraryAllTab(
    pinnedItems: List<YTItem>,
    songs: List<Song>,
    artists: Int,
    artistCovers: List<String?>,
    albums: Int,
    albumCovers: List<String?>,
    playlists: Int,
    playlistCovers: List<String?>,
    likedSongs: List<Song>,
    importBanner: (@Composable () -> Unit)?,
    onOpen: (YTItem) -> Unit,
    onUnpin: (String) -> Unit,
    navController: NavController,
) {
    // Even in a library with nothing in it - that is when it matters most. Opens the import sheet,
    // and is the import's progress bar while one runs.
    if (importBanner != null) {
        item(key = "import_banner") {
            importBanner()
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // A completely empty library gets one honest message instead of four zero-count cards.
    if (songs.isEmpty() && albums == 0 && artists == 0 && playlists == 0 && pinnedItems.isEmpty()) {
        item(key = "empty") { LibraryEmptyState(text = stringResource(R.string.library_empty_import)) }
        return
    }

    // Pinned disappears entirely when nothing is pinned rather than showing an empty 3x3 of
    // placeholders, which on a fresh install would be the first thing on the screen.
    if (pinnedItems.isNotEmpty()) {
        item(key = "pinned_header") {
            LibrarySectionTitle(stringResource(R.string.library_pinned))
            Spacer(modifier = Modifier.height(12.dp))
            LibraryRule()
            Spacer(modifier = Modifier.height(16.dp))
        }
        item(key = "pinned_grid") {
            // Chunked rows rather than a nested lazy grid: a scrolling grid inside a scrolling
            // column has no bounded height, and nine items never needs its own scroller.
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = SearchHorizontalPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                pinnedItems.take(9).chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { item ->
                            LibraryPinnedTile(
                                thumbnailUrl = item.thumbnail,
                                sharedElementKey = com.swara.music.ui.component.coverTransitionKey(item),
                                onClick = { onOpen(item) },
                                onLongClick = { onUnpin(item.id) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        // Keeps the last row's tiles the same size as a full row's.
                        repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
            LibraryRule()
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    item(key = "categories") {
        LibraryCardGrid(
            listOf(
                LibraryCardEntry(stringResource(R.string.songs), songs.size, songs.take(4).map { it.song.thumbnailUrl }, {
                    navController.navigate("library/songs")
                }),
                LibraryCardEntry(stringResource(R.string.playlists), playlists, playlistCovers, { navController.navigate("library/playlists") }),
                LibraryCardEntry(stringResource(R.string.albums), albums, albumCovers, { navController.navigate("library/albums") }),
                LibraryCardEntry(stringResource(R.string.artists), artists, artistCovers, { navController.navigate("library/artists") }, roundCovers = true),
            ),
        )
        Spacer(modifier = Modifier.height(10.dp))
    }

    if (songs.isNotEmpty()) {
        item(key = "recently_added") {
            LibraryWideCard(
                title = stringResource(R.string.library_recently_added),
                count = songs.size,
                covers = songs.take(4).map { it.song.thumbnailUrl },
                onClick = { navController.navigate("library/added") },
                modifier = Modifier.padding(horizontal = SearchHorizontalPadding),
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
    }


}

/**
 * A song found on the Local or Cached tab plays among that tab's songs, from what is on this phone,
 * rather than as a radio that needs a connection.
 */
private fun openShelfResult(
    item: YTItem,
    shelf: ShelfTabData,
    navController: NavController,
    playerConnection: com.swara.music.playback.PlayerConnection?,
) {
    val index = if (item is SongItem) shelf.songs.indexOfFirst { it.id == item.id } else -1
    if (index < 0) {
        openLibraryItem(item, navController, playerConnection, shelf.songs)
        return
    }
    playShelf(shelf, index, playerConnection)
}

/** The shelf's songs as one queue, in the order the tab shows them, starting at [startIndex]. */
private fun playShelf(
    shelf: ShelfTabData,
    startIndex: Int,
    playerConnection: com.swara.music.playback.PlayerConnection?,
) {
    playerConnection?.playQueue(
        ListQueue(
            title = shelf.kind.label,
            items = shelf.songs.map { it.toMediaItem() },
            startIndex = startIndex.coerceAtLeast(0),
        ),
    )
}
