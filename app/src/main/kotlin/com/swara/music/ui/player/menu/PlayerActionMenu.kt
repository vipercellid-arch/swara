// PlayerActionMenu.kt

package com.swara.music.ui.player.menu

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.swara.music.LocalDatabase
import com.swara.music.LocalDownloadUtil
import com.swara.music.LocalPlayerConnection
import com.swara.music.R
import com.swara.music.utils.rememberPreference
import com.swara.music.constants.CanvasBestQualityKey
import com.swara.music.constants.KeepScreenOn
import com.swara.music.constants.PlayVideoBackgroundKey
import com.swara.music.constants.VideoQuality
import com.swara.music.constants.VideoQualityKey
import com.swara.music.ui.menu.songedit.SongEditSheet
import com.swara.music.ui.menu.songedit.VideoPickerSheet
import com.swara.music.ui.player.PlayerCanvasPlayback
import com.swara.music.ui.player.hasFoundVideo
import com.swara.music.ui.player.video.TrailingValue
import com.swara.music.ui.player.video.VideoQualitySheet
import com.swara.music.ui.player.video.YouTubeVideoSessions
import com.swara.music.ui.player.video.qualityLabel
import com.swara.music.playback.ExoDownloadService
import com.swara.music.ui.component.AppSwitch
import com.swara.music.ui.component.SheetActionCard
import com.swara.music.ui.component.SheetActionCardRow
import com.swara.music.ui.component.SheetDownloadCard
import com.swara.music.ui.component.SheetHeaderGap
import com.swara.music.ui.component.SheetIcon
import com.swara.music.ui.menu.AddToPlaylistDialog
import com.swara.music.ui.utils.resize
import com.swara.music.utils.rememberEnumPreference
import kotlinx.coroutines.flow.flowOf
import com.swara.music.ui.component.RemoteFocus
import com.swara.music.ui.component.sheetHandleRoom

/**
 * @param fromLyrics true when the menu was opened from the lyrics page. The lyrics tools are only
 *   meaningful there — offering "edit lyrics" or "refetch lyrics" from the player, where there may
 *   not even be lyrics on screen, is an action with no visible consequence.
 */
@Composable
fun PlayerActionMenu(
    onDismiss: () -> Unit,
    onEditPlayer: () -> Unit,
    modifier: Modifier = Modifier,
    fromLyrics: Boolean = false,

    onReveal: ((Float) -> Unit)? = null,
    // turns the player into the full video mode; no row without it
    onFullVideo: (() -> Unit)? = null,
    // opens the equalizer page; no row without it
    onEqualizer: (() -> Unit)? = null,
    // opens a page of the app for a module's row (its own page, a search)
    onOpenRoute: ((String) -> Unit)? = null,
    isLandscapeTurned: Boolean = false,
    onToggleLandscape: (() -> Unit)? = null,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val trackInfo by playerConnection.uiState.trackInfo.collectAsState()
    val context = LocalContext.current
    val density = LocalDensity.current

    val database = LocalDatabase.current
    val downloadUtil = LocalDownloadUtil.current

    // The song playing right now - what add to playlist, library and download act on.
    val currentMetadata by playerConnection.mediaMetadata.collectAsState()
    val songId = currentMetadata?.id
    val download by remember(downloadUtil, songId) {
        if (songId != null) downloadUtil.getDownload(songId) else flowOf(null)
    }.collectAsState(initial = null)
    // only a song autoplay picked is ours to stop recommending, a song you chose yourself stays as it is
    val queue by playerConnection.queueSnapshot.collectAsState()
    val isAutoplaySong = queue.items.getOrNull(queue.currentIndex)?.isAutoplay == true

    var showChoosePlaylistDialog by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showAudioDevices by remember { mutableStateOf(false) }
    var showPlaybackSpeed by remember { mutableStateOf(false) }
    var showLyricsEditor by remember { mutableStateOf(false) }
    var showLyricsProvider by remember { mutableStateOf(false) }
    var showLyricsTranslation by remember { mutableStateOf(false) }
    var showAudioFxQuick by remember { mutableStateOf(false) }
    var showLyricsOffset by remember { mutableStateOf(false) }
    var showSkinCustomise by remember { mutableStateOf(false) }
    var showVideoQuality by remember { mutableStateOf(false) }
    var showCanvasQuality by remember { mutableStateOf(false) }
    // the song as it was when the row was tapped, so a skip doesn't swap the sheet's song under you
    var songToEdit by remember { mutableStateOf<com.swara.music.models.MediaMetadata?>(null) }
    var songForVideo by remember { mutableStateOf<com.swara.music.models.MediaMetadata?>(null) }
    val videoBackgroundOn by rememberPreference(PlayVideoBackgroundKey, defaultValue = false)

    // Only touched by the lyrics section. hiltViewModel() itself is cheap, but the flows are
    // collected lazily so a menu opened from the player does no lyrics work at all.
    val lyricsMenuViewModel: com.swara.music.viewmodels.LyricsMenuViewModel = hiltViewModel()
    val lyricsMetadata by playerConnection.mediaMetadata.collectAsState()
    val lyricsEntity by playerConnection.currentLyrics.collectAsState(initial = null)

    // Shared by this menu and every sheet it opens, so they stack: the menu shrinks back and
    // peeks above "Change device output", a lyrics tool, etc. instead of being dimmed under it.
    val sheetStack = rememberMenuSheetStack()

    CompositionLocalProvider(LocalMenuSheetStack provides sheetStack) {
    val (glassModePref) = rememberPreference(com.swara.music.constants.SwaraGlassModeKey, defaultValue = "glass")
    val isGlassMode = glassModePref != "solid"
    val isLightMode = com.swara.music.ui.theme.SwaraThemeState.isLight
    val revealAnim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        revealAnim.animateTo(1f, tween(210, easing = CubicBezierEasing(0.18f, 0.9f, 0.25f, 1f)))
    }
    LaunchedEffect(revealAnim.value) {
        onReveal?.invoke(revealAnim.value)
    }
    BackHandler(onBack = onDismiss)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.22f * revealAnim.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        val panelBg = when {
            isGlassMode && isLightMode -> Color(0xFFF6F7FA).copy(alpha = 0.88f)
            isGlassMode -> Color(0xFF141416).copy(alpha = 0.84f)
            isLightMode -> Color(0xFFFFFFFF)
            else -> Color(0xFF121212)
        }
        val panelBorder = when {
            isGlassMode && isLightMode -> Color.White.copy(alpha = 0.72f)
            isGlassMode -> Color.White.copy(alpha = 0.16f)
            isLightMode -> Color(0xFFE2E6EE)
            else -> Color(0xFF222222)
        }
        CompositionLocalProvider(
            LocalMenuGlassActive provides isGlassMode,
            LocalMenuSheetClose provides onDismiss,
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(top = 56.dp, end = 14.dp, bottom = 20.dp)
                    .widthIn(min = 264.dp, max = 312.dp)
                    .fillMaxHeight(0.76f)
                    .graphicsLayer {
                        val p = revealAnim.value
                        alpha = p
                        val s = 0.90f + 0.10f * p
                        scaleX = s
                        scaleY = s
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)
                    }
                    .clip(RoundedCornerShape(24.dp))
                    .background(panelBg)
                    .border(1.dp, panelBorder, RoundedCornerShape(24.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(trackInfo.thumbnailUrl?.resize(240, 240))
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.08f)),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = trackInfo.title,
                            color = MenuOnSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = trackInfo.artist.ifBlank { stringResource(R.string.ps_menu_unknown) }.let { artist ->
                                if (trackInfo.album.isNotBlank()) {
                                    stringResource(R.string.ps_menu_by_artist_on_album, artist, trackInfo.album)
                                } else {
                                    stringResource(R.string.ps_menu_by_artist, artist)
                                }
                            },
                            color = Color(0xFFB3B3B3),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(SheetHeaderGap))

                // Opened from the lyrics page, the lyrics tools are what the menu is for, so they
                // come first and take the two big cards.
                if (fromLyrics) {
                    SheetActionCardRow {
                        SheetActionCard(
                            icon = R.drawable.translate,
                            title = stringResource(R.string.menu_ai_translation),
                            // Greyed out until the AI translation settings are filled in — an
                            // enabled button that silently does nothing is worse than a disabled
                            // one that says so.
                            enabled = false,
                            onClick = {},
                            modifier = Modifier.weight(1f),
                        )
                        SheetActionCard(
                            icon = R.drawable.edit,
                            title = stringResource(R.string.edit_lyrics),
                            onClick = { showLyricsEditor = true },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Refetch removed — picking a provider already re-fetches, so a separate
                    // button that re-ran the same query with unchanged settings had no visible
                    // outcome.
                    MenuRow(
                        icon = R.drawable.lyrics,
                        title = stringResource(R.string.video_mode_lyrics_provider),
                        onClick = { showLyricsProvider = true },
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    MenuRow(
                        icon = R.drawable.fast_forward,
                        title = stringResource(R.string.video_mode_lyrics_offset),
                        onClick = { showLyricsOffset = true },
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    MenuRow(
                        icon = R.drawable.translate,
                        title = stringResource(R.string.video_mode_lyrics_translation),
                        onClick = { showLyricsTranslation = true },
                    )


                    Spacer(modifier = Modifier.height(SectionGap))
                }


                MenuRow(
                    icon = R.drawable.equalizer,
                    title = "Efek Audio",
                    onClick = { showAudioFxQuick = true },
                )
                Spacer(modifier = Modifier.height(8.dp))

                val karaokeOn by com.swara.music.playback.audio.SwaraKaraokeState.enabled.collectAsState()
                val karaokeVocal by com.swara.music.playback.audio.SwaraKaraokeState.vocalLevel.collectAsState()
                MenuRow(
                    icon = R.drawable.mic,
                    title = stringResource(R.string.swara_karaoke_mode),
                    onClick = { com.swara.music.playback.audio.SwaraKaraokeState.setEnabled(!karaokeOn) },
                    trailing = {
                        com.swara.music.ui.component.AppSwitch(
                            checked = karaokeOn,
                            onCheckedChange = { com.swara.music.playback.audio.SwaraKaraokeState.setEnabled(it) },
                        )
                    },
                )
                if (karaokeOn) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF141416))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.swara_karaoke_vocal_level),
                                color = MenuOnSurface.copy(alpha = 0.78f),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = if (karaokeVocal <= 0.05f) stringResource(R.string.swara_karaoke_pure_instrumental) else "${(karaokeVocal * 100).toInt()}%",
                                color = MenuOnSurface,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        androidx.compose.material3.Slider(
                            value = karaokeVocal,
                            onValueChange = { com.swara.music.playback.audio.SwaraKaraokeState.setVocalLevel(it) },
                            valueRange = 0f..0.75f,
                        )
                    }
                }
                if (onToggleLandscape != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    MenuRow(
                        icon = R.drawable.ic_ph_device_rotate,
                        title = stringResource(if (isLandscapeTurned) R.string.swara_rotate_portrait else R.string.swara_rotate_landscape),
                        onClick = {
                            onToggleLandscape()
                            onDismiss()
                        },
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                // what people open this menu for most, as a two by two grid of big cards
                SheetActionCardRow {
                    SheetActionCard(
                        icon = { SheetIcon(R.drawable.radio, size = 24.dp) },
                        title = stringResource(R.string.start_radio),
                        enabled = currentMetadata != null,
                        onClick = {
                            val meta = currentMetadata ?: return@SheetActionCard
                            onDismiss()
                            playerConnection.playQueue(com.swara.music.playback.queues.YouTubeQueue.radio(meta))
                        },
                        modifier = Modifier.weight(1f),
                    )
                    SheetActionCard(
                        icon = R.drawable.playlist_add,
                        title = stringResource(R.string.add_to_playlist),
                        enabled = currentMetadata != null,
                        onClick = { showChoosePlaylistDialog = true },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                SheetActionCardRow {
                    // a song imported from the phone is already a file here; downloading it only looked it up online by name
                    if (currentMetadata?.id?.startsWith("LOCAL_") != true) SheetDownloadCard(
                        downloadState = download?.state,
                        onDownload = {
                            currentMetadata?.let { metadata ->
                                // The song has to be in the database for the download to be
                                // listed and played back from there.
                                database.transaction { insert(metadata) }
                                val request = DownloadRequest.Builder(metadata.id, metadata.id.toUri())
                                    .setCustomCacheKey(metadata.id)
                                    .setData(metadata.title.toByteArray())
                                    .build()
                                DownloadService.sendAddDownload(
                                    context, ExoDownloadService::class.java, request, false,
                                )
                            }
                        },
                        // Done, or on its way: tapping takes it back out.
                        onRemove = {
                            currentMetadata?.let { metadata ->
                                DownloadService.sendRemoveDownload(
                                    context, ExoDownloadService::class.java, metadata.id, false,
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    // opens the song share over everything: a card, its lyrics, a video with the song, or the link
                    SheetActionCard(
                        icon = R.drawable.share,
                        title = androidx.compose.ui.res.stringResource(R.string.share),
                        enabled = currentMetadata != null,
                        onClick = {
                            currentMetadata?.let { metadata ->
                                onDismiss()
                                com.swara.music.ui.player.share.song.SongShare.open(metadata)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                if (onFullVideo != null) {
                    val isId = java.util.Locale.getDefault().language.equals("in", ignoreCase = true) ||
                        java.util.Locale.getDefault().language.equals("id", ignoreCase = true)
                    Spacer(modifier = Modifier.height(SectionGap))
                    MenuRow(
                        icon = R.drawable.fullscreen,
                        title = if (isId) "Video penuh" else "Full video",
                        onClick = {
                            onDismiss()
                            onFullVideo()
                        },
                    )
                }

                var videoRowsShown = onFullVideo != null
                // with videos on, the song's video can be put right: "wrong video?" once one was found, "find video" when none was
                val videoSong = currentMetadata
                if (videoSong != null && (videoBackgroundOn || videoSong.isVideoSong)) {
                    val found = remember(videoSong.id) { hasFoundVideo(videoSong.id, videoSong.isVideoSong) }
                    Spacer(modifier = Modifier.height(if (videoRowsShown) 8.dp else SectionGap))
                    MenuRow(
                        icon = R.drawable.slow_motion_video,
                        title = androidx.compose.ui.res.stringResource(if (found) R.string.video_wrong else R.string.video_find),
                        onClick = { songForVideo = videoSong },
                    )
                    videoRowsShown = true
                }

                // how sharp the cover plays, only while it really plays something: the youtube video over it, or else its animated cover
                val canvasSide = PlayerCanvasPlayback.playingSide
                val (canvasEnabled) = rememberPreference(com.swara.music.constants.CanvasThumbnailAnimationKey, defaultValue = true)
                if (canvasSide > 0 || !canvasEnabled) {
                    val (canvasBest) = rememberPreference(CanvasBestQualityKey, defaultValue = true)
                    Spacer(modifier = Modifier.height(if (videoRowsShown) 8.dp else SectionGap))
                    MenuRow(
                        icon = R.drawable.tune,
                        title = stringResource(R.string.canvas_quality),
                        onClick = { showCanvasQuality = true },
                        trailing = { TrailingValue(canvasQualityLabel(canvasBest, canvasSide, enabled = canvasEnabled)) },
                    )
                }

                Spacer(modifier = Modifier.height(SectionGap))

                // Swara v2.7.2: Dynamic anti-duplicate with outer custom quick-action bar (Ubah Pemutar -> Ubah Menu)
                val outerMenuLayout = com.swara.music.ui.player.studio.rememberPlayerMenuLayout()
                val outerActions = remember(outerMenuLayout.slots, outerMenuLayout.side) {
                    (outerMenuLayout.slots + outerMenuLayout.side).toSet()
                }

                DeviceVolumeRow()
                // a linked tv with mochy open: play there, line it up there, or work it as a remote
                DeviceMenuRows(onDismiss = onDismiss)
                if (com.swara.music.ui.player.studio.PlayerMenuAction.SLEEP_TIMER !in outerActions) {
                    Spacer(modifier = Modifier.height(8.dp))
                    SleepTimerRow(onClick = { showSleepTimer = true })
                }
                if (com.swara.music.ui.player.studio.PlayerMenuAction.KEEP_AWAKE !in outerActions) {
                    Spacer(modifier = Modifier.height(8.dp))
                    KeepScreenOnRow()
                }
                Spacer(modifier = Modifier.height(8.dp))
                FloatingLyricsRow()
                Spacer(modifier = Modifier.height(8.dp))
                run {
                    val (notifLyrics, setNotifLyrics) = rememberPreference(com.swara.music.constants.NotificationLyricsKey, defaultValue = false)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MenuRowSurface)
                            .clickable { setNotifLyrics(!notifLyrics) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        SheetIcon(R.drawable.lyrics)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Lirik di Notifikasi",
                            color = MenuOnSurface,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        AppSwitch(
                            checked = notifLyrics,
                            onCheckedChange = setNotifLyrics,
                        )
                    }
                }
                if (com.swara.music.ui.player.studio.PlayerMenuAction.SPEED !in outerActions) {
                    Spacer(modifier = Modifier.height(8.dp))
                    MenuRow(
                        icon = R.drawable.speed,
                        title = stringResource(R.string.video_mode_speed),
                        onClick = { showPlaybackSpeed = true },
                    )
                }
                if (onEqualizer != null && com.swara.music.ui.player.studio.PlayerMenuAction.EQUALIZER !in outerActions) {
                    Spacer(modifier = Modifier.height(8.dp))
                    MenuRow(
                        icon = R.drawable.equalizer,
                        title = androidx.compose.ui.res.stringResource(R.string.player_menu_equalizer),
                        onClick = {
                            onDismiss()
                            onEqualizer()
                        },
                    )
                }

                Spacer(modifier = Modifier.height(SectionGap))

                Spacer(modifier = Modifier.height(8.dp))
                MenuRow(
                    icon = R.drawable.edit,
                    title = androidx.compose.ui.res.stringResource(R.string.song_edit_menu),
                    enabled = currentMetadata != null,
                    onClick = { songToEdit = currentMetadata },
                )
                if (isAutoplaySong) {
                    Spacer(modifier = Modifier.height(8.dp))
                    MenuRow(
                        icon = R.drawable.thumb_down,
                        title = androidx.compose.ui.res.stringResource(R.string.not_recommended_menu),
                        onClick = {
                            onDismiss()
                            playerConnection.stopRecommendingCurrent()
                        },
                    )
                }

                Spacer(modifier = Modifier.height(SectionGap))

                MenuRow(
                    icon = R.drawable.edit,
                    title = stringResource(R.string.menu_edit_player),
                    onClick = {
                        onDismiss()
                        onEditPlayer()
                    },
                )

                ModuleMenuRows(currentMetadata, onDismiss, onOpenRoute, onCustomise = { showSkinCustomise = true })
            }
            }
        }
    }

    // Outside the menu surface, like the sheets below: the picker is a sheet of its own.
    currentMetadata?.let { metadata ->
        AddToPlaylistDialog(
            isVisible = showChoosePlaylistDialog,
            onGetSong = {
                // The playlist stores the song by id; it has to exist in the database first.
                database.transaction { insert(metadata) }
                listOf(metadata.id)
            },
            onDismiss = { showChoosePlaylistDialog = false },
            // A playlist made from here starts with this song, so its cover takes the song's colours.
            topSongId = metadata.id,
            topSongArtworkUrl = metadata.thumbnailUrl,
        )
    }
    if (showSleepTimer) {
        SleepTimerSheet(onDismiss = { showSleepTimer = false })
    }
    if (showAudioDevices) {
        DeviceOutputSheet(onDismiss = { showAudioDevices = false })
    }
    if (showPlaybackSpeed) {
        PlaybackSpeedSheet(onDismiss = { showPlaybackSpeed = false })
    }
    if (showLyricsEditor) {
        LyricsEditorSheet(onDismiss = { showLyricsEditor = false })
    }
    if (showLyricsProvider) {
        LyricsProviderSheet(onDismiss = { showLyricsProvider = false })
    }
    if (showSkinCustomise) {
        SkinCustomiseSheet(onDismiss = { showSkinCustomise = false })
    }
    if (showVideoQuality) {
        VideoQualitySheet(session = YouTubeVideoSessions.showing, onDismiss = { showVideoQuality = false })
    }
    if (showCanvasQuality) {
        CanvasQualitySheet(onDismiss = { showCanvasQuality = false })
    }
    if (showLyricsOffset) {
        LyricsOffsetSheet(onDismiss = { showLyricsOffset = false })
    }
    if (showAudioFxQuick) {
        SwaraAudioFxQuickSheet(onDismiss = { showAudioFxQuick = false })
    }
    if (showLyricsTranslation) {
        LyricsTranslationSheet(onDismiss = { showLyricsTranslation = false })
    }
    songToEdit?.let { song ->
        SongEditSheet(metadata = song, onDismiss = { songToEdit = null })
    }
    songForVideo?.let { song ->
        VideoPickerSheet(
            songId = song.id,
            title = song.title,
            artist = song.artists.joinToString { it.name },
            onDismiss = { songForVideo = null },
        )
    }
    }
}

/** Space between the menu's groups of rows. It used to be a line; the sheets don't draw lines any more. */
private val SectionGap = 16.dp

@Composable
internal fun MenuRow(
    icon: Int,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    val isLight = com.swara.music.ui.theme.SwaraThemeState.isLight
    val haptics = com.swara.music.ui.haptics.rememberSwaraHaptics()
    val contentAlpha = if (enabled) 1f else if (isLight) 0.55f else 0.35f
    val rowBg = if (LocalMenuGlassActive.current) {
        if (isLight) Color.Black.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.09f)
    } else {
        MenuRowSurface
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(rowBg)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = RemoteFocus,
                onClick = {
                    haptics.play(com.swara.music.ui.haptics.SwaraHaptic.Tick)
                    onClick()
                },
            )
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        SheetIcon(icon, tint = MenuOnSurface.copy(alpha = contentAlpha))
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            color = MenuOnSurface.copy(alpha = contentAlpha),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailing?.invoke()
    }
}

/** The phone doesn't sleep while Mochy is open: for following lyrics, or a phone on a car mount. */
@Composable
private fun KeepScreenOnRow() {
    val (keepScreenOn, setKeepScreenOn) = rememberPreference(KeepScreenOn, defaultValue = false)
    MenuRow(
        icon = R.drawable.lock_open,
        title = stringResource(R.string.menu_keep_screen_on),
        onClick = { setKeepScreenOn(!keepScreenOn) },
        trailing = { AppSwitch(checked = keepScreenOn, onCheckedChange = setKeepScreenOn) },
    )
}

// the line being sung floating over other apps once mochy is out of sight
@Composable
private fun FloatingLyricsRow() {
    val (floating, setFloating) = com.swara.music.floating.rememberFloatingLyricsSwitch()
    MenuRow(
        icon = R.drawable.lyrics,
        title = androidx.compose.ui.res.stringResource(R.string.settings_floating_lyrics),
        onClick = { setFloating(!floating) },
        trailing = { AppSwitch(checked = floating, onCheckedChange = setFloating) },
    )
}

@Composable
private fun SleepTimerRow(onClick: () -> Unit) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val sleepTimer = playerConnection.service.sleepTimer

    val endsWithSongLabel = stringResource(R.string.ps_menu_ends_with_song)
    var remainingLabel by remember { mutableStateOf("") }
    LaunchedEffect(sleepTimer.triggerTime, sleepTimer.pauseWhenSongEnd, endsWithSongLabel) {
        while (true) {
            remainingLabel = when {
                sleepTimer.pauseWhenSongEnd -> endsWithSongLabel
                sleepTimer.triggerTime > 0L -> {
                    val left = sleepTimer.triggerTime - System.currentTimeMillis()
                    if (left <= 0L) "" else formatRemaining(left)
                }
                else -> ""
            }
            if (remainingLabel.isEmpty() || sleepTimer.pauseWhenSongEnd) break
            kotlinx.coroutines.delay(1000)
        }
    }
    // a paused timer doesn't count down, so it needs no ticking label
    val pausedLabel = if (sleepTimer.isPaused) {
        stringResource(R.string.sleep_timer_paused_left, formatRemaining(sleepTimer.remainingMillisWhenPaused))
    } else null

    MenuRow(
        icon = R.drawable.sleep_timer,
        title = stringResource(R.string.sleep_timer),
        onClick = onClick,
        trailing = {
            val label = pausedLabel ?: when {
                remainingLabel.isEmpty() -> null
                sleepTimer.pauseWhenSongEnd -> remainingLabel
                else -> stringResource(R.string.ps_menu_remaining, remainingLabel)
            }
            if (label != null) {
                Text(
                    text = label,
                    color = Color(0xFF9A9A9A),
                    fontSize = 12.sp,
                )
            }
        },
    )
}

internal fun formatRemaining(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

@Composable
private fun DeviceVolumeRow() {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current
    val cast = playerConnection?.service?.castConnectionHandler
    val isCasting by (cast?.isCasting ?: kotlinx.coroutines.flow.MutableStateFlow(false)).collectAsState()
    val castVolume by (cast?.castVolume ?: kotlinx.coroutines.flow.MutableStateFlow(1f)).collectAsState()
    val castDeviceName by (cast?.castDeviceName ?: kotlinx.coroutines.flow.MutableStateFlow<String?>(null)).collectAsState()
    val audioManager = remember {
        context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
    }
    val maxVolume = remember {
        audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }
    var volume by remember {
        mutableStateOf(
            audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() / maxVolume
        )
    }
    val shownVolume = if (isCasting) castVolume else volume

    val isLight = com.swara.music.ui.theme.SwaraThemeState.isLight
    val rowBg = if (LocalMenuGlassActive.current) {
        if (isLight) Color.Black.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.09f)
    } else {
        MenuRowSurface
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(rowBg)
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SheetIcon(if (isCasting) R.drawable.cast else R.drawable.volume_up)
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = if (isCasting) (castDeviceName ?: "Perangkat Cast") else (android.os.Build.MODEL ?: stringResource(R.string.ps_device_this_device)),
                color = MenuOnSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.volume_down),
                contentDescription = null,
                tint = MenuOnSurface.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp),
            )
            LineSlider(
                value = shownVolume,
                onValueChange = { next ->
                    if (isCasting && cast != null) {
                        cast.setVolume(next.coerceIn(0f, 1f))
                    } else {
                        volume = next
                        audioManager.setStreamVolume(
                            android.media.AudioManager.STREAM_MUSIC,
                            (next * maxVolume).toInt(),
                            0,
                        )
                    }
                },
                modifier = Modifier.weight(1f),
            )
            Icon(
                painter = painterResource(R.drawable.volume_up),
                contentDescription = null,
                tint = MenuOnSurface.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
