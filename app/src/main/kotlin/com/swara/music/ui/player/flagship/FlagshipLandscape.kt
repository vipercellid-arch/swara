// flagship player laid out sideways: square or full edge-to-edge cover from the editor, same ambient backdrop, zero overlapping controls

package com.swara.music.ui.player.flagship

import com.swara.music.ui.player.video.SwaraInlineVideoOverlay

import android.graphics.Bitmap
import android.graphics.Shader
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.request.transformations
import coil3.size.Size as CoilSize
import coil3.toBitmap
import com.swara.music.LocalAppContentObscured
import com.swara.music.LocalPlayerConnection
import com.swara.music.R
import com.swara.music.constants.BlurQuality
import com.swara.music.constants.PlayerBackgroundStyle
import com.swara.music.constants.PlayerCoverStyle
import com.swara.music.ui.component.BlurEffectCache
import com.swara.music.ui.component.DownscaledBlur
import com.swara.music.ui.component.LocalBlurQuality
import com.swara.music.ui.player.BackdropBlurTransformation
import com.swara.music.ui.player.CarouselCrossfade
import com.swara.music.ui.player.CarouselPictures
import com.swara.music.ui.player.LikeBurstState
import com.swara.music.ui.player.LikeSlot
import com.swara.music.ui.player.LocalSongCarousel
import com.swara.music.ui.player.LyricsScreen
import com.swara.music.ui.player.PlayerPage
import com.swara.music.ui.player.PlayerPageTransition
import com.swara.music.ui.player.PlayerProgressSlider
import com.swara.music.ui.player.PressScaleActionButton
import com.swara.music.ui.player.QueueScreen
import com.swara.music.ui.player.ReflectionBlurPx
import com.swara.music.ui.player.ReflectionPx
import com.swara.music.ui.player.carouselText
import com.swara.music.ui.player.customize.CoverGradientBackdrop
import com.swara.music.ui.player.customize.DiscCoverStack
import com.swara.music.ui.player.customize.PlayerBackgroundContent
import com.swara.music.ui.player.customize.isDisc
import com.swara.music.ui.player.customize.rememberWarpShader
import com.swara.music.ui.player.likeButtonTarget
import com.swara.music.ui.player.rememberTextSlots
import com.swara.music.ui.player.studio.StudioAnchors
import com.swara.music.ui.player.studio.StudioParts
import com.swara.music.ui.player.studio.StudioPieces
import com.swara.music.ui.player.studio.studioAnchor
import com.swara.music.ui.player.studio.studioCoverLayer
import com.swara.music.ui.player.studio.studioMiddleLayer
import com.swara.music.ui.player.studio.studioPiece
import com.swara.music.ui.player.studio.studioTransportLayer
import com.swara.music.ui.player.styles.styleSongSwipe
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.ui.utils.resize
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.max
import kotlin.math.roundToInt

// full cover fills up to this share of width and melts smoothly into its mirrored blurred copy on the right
internal const val LandscapeFullCoverWidthShare = 0.48f
internal const val LandscapeFullCoverAspect = 1.12f
private const val CoverFadeShare = 0.24f

// a tv is watched from across the room: the cover melts away over much more of its width, and at the bottom too
private const val TvCoverFadeShare = 0.45f
private const val TvCoverFadeDownFrom = 0.62f
private val TvTitleInset = 48.dp

// with lyrics or queue open on full cover, the cover's lower half softens under compact controls
private const val LyricsBandShare = 0.52f
private const val LyricsBandRadius = 30f

private val PanelGutter = 22.dp
private val CoverGutter = 20.dp

// the like and the menu chevron, stacked cleanly in their own column at the bottom right
private val ButtonSize = 34.dp
private val ButtonGap = 10.dp
private val SideButtonsRoom = ButtonSize + 28.dp

// what runs down the left of the player on its side
private enum class CoverLook { SQUARE, FULL, DISC, RECORD, TV_SQUARE }

// the rounded square's resting size and corner radius, shared with the landscape cover editor
internal const val LandscapeSquareHeightShare = 0.62f
internal const val LandscapeSquareWidthShare = 0.32f
internal val LandscapeSquareShape = RoundedCornerShape(22.dp)
private val PanelGap = 28.dp

// the record is laid out by its box's width and runs 1.406 of it tall, so this box fits the record to the height
private const val RecordBoxPerHeight = 1f / 1.406f

// soft shade over the ambient backdrop so white text and icons stay crisp on bright covers
private val EvenShade = Color.Black.copy(alpha = 0.18f)
private val FullPanelShade = Color.Black.copy(alpha = 0.22f)
private const val GlareShade = 0.26f

// horizontal reflection mesh columns for the full-cover blurred mirror
private const val MirrorCols = 24
private const val MirrorStrength = 0.9f
private const val MirrorFadeEnd = 0.85f

// paced to the 30 hz ambient and warp shader step so landscape backdrops don't wake 120 hz screens unnecessarily
private const val LandscapeClockWakeMs = 30L

// shared landscape cover geometry so the player and the cover editor line up pixel for pixel
internal fun landscapeCoverBounds(
    style: PlayerCoverStyle,
    maxWidth: Dp,
    maxHeight: Dp,
    startInset: Dp,
): Rect {
    val w = maxWidth.value
    val h = maxHeight.value
    val s = startInset.value
    return if (style == PlayerCoverStyle.EDGE_TO_EDGE) {
        val coverW = minOf(h * LandscapeFullCoverAspect, w * LandscapeFullCoverWidthShare)
        Rect(0f, 0f, coverW, h)
    } else {
        val side = minOf(h * LandscapeSquareHeightShare, w * LandscapeSquareWidthShare)
        val x = s + maxOf(18f, (h - side) * 0.36f)
        val y = (h - side) / 2f
        Rect(x, y, x + side, y + side)
    }
}

// the landscape flagship: squared or full cover driven by the player editor, same ambient backdrop as portrait,
// with compact controls tucking cleanly under the cover when lyrics or queue open so nothing ever overlaps
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FlagshipLandscape(
    pages: PlayerPageTransition,
    sheetShowing: Boolean,
    interactive: () -> Boolean,
    expanded: () -> Boolean,
    likeBurst: LikeBurstState,
    onChevron: () -> Unit,
    onChevronPlaced: (Rect) -> Unit,
    onSongInfo: () -> Unit,
    onSwitchLyricsSource: () -> Unit,
    transport: @Composable (Modifier) -> Unit,
    bottom: @Composable (Modifier, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    turntable: Boolean = false,
    coverStyle: PlayerCoverStyle = PlayerCoverStyle.SQUARED,
    backgroundStyle: PlayerBackgroundStyle = PlayerBackgroundStyle.AMBIENT,
    ambient: AmbientColors? = null,
    pureBlack: Boolean = false,
    editMode: Boolean = false,
    compactTransport: @Composable (Modifier) -> Unit = transport,
    studioParts: StudioParts? = null,
    studioAnchors: StudioAnchors? = null,
    studioPieces: StudioPieces? = null,
    onDoubleTapCover: ((Offset) -> Unit)? = null,
) {
    val connection = LocalPlayerConnection.current ?: return
    val swaraHaptics = com.swara.music.ui.haptics.rememberSwaraHaptics()
    val track by connection.uiState.trackInfo.collectAsState()
    val transportState by connection.uiState.transportState.collectAsState()
    val carousel = LocalSongCarousel.current
    val onTv = com.swara.music.ui.utils.isTvLayout()
    val fadeShare = if (onTv) TvCoverFadeShare else CoverFadeShare
    val tvSquare by com.swara.music.utils.rememberPreference(com.swara.music.constants.TvFlagshipSquareKey, defaultValue = false)
    val look = when {
        onTv -> if (tvSquare) CoverLook.TV_SQUARE else CoverLook.FULL
        turntable -> CoverLook.RECORD
        coverStyle == PlayerCoverStyle.EDGE_TO_EDGE -> CoverLook.FULL
        coverStyle.isDisc -> CoverLook.DISC
        else -> CoverLook.SQUARE
    }
    val handedToBar = androidx.compose.animation.core.animateFloatAsState(
        if (onTv && com.swara.music.ui.player.TvPlayerRemote.controlsShown) 1f else 0f,
        androidx.compose.animation.core.tween(420),
        label = "handedToBar",
    )
    val direction = LocalLayoutDirection.current
    val sides = WindowInsets.navigationBarsIgnoringVisibility.union(WindowInsets.displayCutout).asPaddingValues()
    val startInset = sides.calculateStartPadding(direction)
    val endInset = sides.calculateEndPadding(direction)
    val bottomInset = sides.calculateBottomPadding()

    val lyricsProgress = remember(pages) { { pages.lyricsProgress.coerceIn(0f, 1f) } }
    val queueProgress = remember(pages) { { pages.queueProgress.coerceIn(0f, 1f) } }
    val pageProgress = remember(pages) { { pages.headerProgress.coerceIn(0f, 1f) } }
    val lyricsMounted by remember(pages) {
        derivedStateOf { pages.lyricsProgress > 0.001f || pages.preparing == PlayerPage.LYRICS }
    }
    val queueMounted by remember(pages, onTv) {
        derivedStateOf { !onTv && (pages.queueProgress > 0.001f || pages.preparing == PlayerPage.QUEUE) }
    }
    val pageMounted = lyricsMounted || queueMounted
    val panelInfoShown by remember(pages) { derivedStateOf { pages.lyricsProgress < 0.999f && pages.queueProgress < 0.999f } }

    // shared paced backdrop clock for ambient and cover-gradient styles
    val warpTime = remember { mutableFloatStateOf(0f) }
    val appObscured = LocalAppContentObscured.current
    val backdropRunning by remember(sheetShowing, editMode) {
        derivedStateOf { sheetShowing && !editMode && !appObscured.value }
    }
    LaunchedEffect(backdropRunning) {
        if (!backdropRunning) return@LaunchedEffect
        var last = 0L
        while (isActive) {
            withInfiniteAnimationFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                    warpTime.floatValue = (warpTime.floatValue + dt).mod(100f)
                }
                last = now
            }
            delay(LandscapeClockWakeMs)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenHeight = maxHeight
        val screenWidth = maxWidth
        val squareSide = minOf(maxHeight * LandscapeSquareHeightShare, maxWidth * LandscapeSquareWidthShare)
        val squareStart = startInset + maxOf(18.dp, (maxHeight - squareSide) * 0.36f)
        val recordBox = maxHeight * RecordBoxPerHeight
        val leftColWidth = when (look) {
            CoverLook.FULL, CoverLook.TV_SQUARE -> minOf(maxHeight * LandscapeFullCoverAspect, maxWidth * LandscapeFullCoverWidthShare)
            CoverLook.SQUARE, CoverLook.DISC -> (squareStart + squareSide + PanelGap).coerceAtMost(maxWidth * 0.46f)
            CoverLook.RECORD -> startInset + recordBox + PanelGap / 2
        }

        // same flagship background color and style as portrait, shared across squared and full cover
        LandscapeBackdrop(
            ambient = ambient,
            backgroundStyle = backgroundStyle,
            thumbnailUrl = track.thumbnailUrl,
            pureBlack = pureBlack,
            warpTime = { warpTime.floatValue },
            animate = backdropRunning,
            onTv = onTv,
            fullCover = look == CoverLook.FULL,
            coverWidth = leftColWidth,
            fadeShare = fadeShare,
        )

        val coverStudioModifier = Modifier
            .then(if (studioAnchors != null) Modifier.studioAnchor(studioAnchors) { it.cover } else Modifier)
            .then(Modifier.studioCoverLayer(studioParts))

        val showLeftCompactControls = !onTv && (look == CoverLook.SQUARE || look == CoverLook.DISC)
        // Swara v2.2.2: On tablet landscape, raise left bottom controls ~halfway toward center so spacing under cover is symmetric
        val isTabletLandscape = maxWidth >= 600.dp && maxHeight >= 480.dp
        val leftControlsBottomPad = when {
            maxHeight < 480.dp -> 12.dp
            isTabletLandscape -> ((maxHeight - 460.dp) * 0.24f + 46.dp).coerceIn(46.dp, 88.dp)
            else -> 22.dp
        }
        val leftControlsReserve = bottomInset + leftControlsBottomPad + 162.dp
        val compactSide = minOf(
            (maxHeight - leftControlsReserve - 16.dp).coerceAtLeast(72.dp),
            maxHeight * 0.46f,
            (leftColWidth - startInset - 36.dp).coerceAtLeast(72.dp),
        )

        when (look) {
            CoverLook.SQUARE -> PhoneSquareCover(
                restSide = squareSide,
                restStart = squareStart,
                compactSide = compactSide,
                compactBottomReserve = leftControlsReserve,
                leftColWidth = leftColWidth,
                startInset = startInset,
                pageProgress = if (showLeftCompactControls) pageProgress else { { 0f } },
                thumbnailUrl = track.thumbnailUrl,
                interactive = interactive,
                editMode = editMode,
                onTap = onSongInfo,
                onDoubleTap = onDoubleTapCover,
                studioModifier = coverStudioModifier,
            )
            CoverLook.DISC -> LandscapeDiscCover(
                style = coverStyle,
                restSide = squareSide,
                restStart = squareStart,
                compactSide = compactSide,
                compactBottomReserve = leftControlsReserve,
                leftColWidth = leftColWidth,
                startInset = startInset,
                pageProgress = pageProgress,
                thumbnailUrl = track.thumbnailUrl,
                mediaId = track.mediaId,
                isPlaying = transportState.isPlaying,
                spinActive = expanded() && sheetShowing && !editMode,
                editMode = editMode,
                interactive = interactive,
                studioModifier = coverStudioModifier,
            )
            CoverLook.RECORD -> LandscapeRecord(
                width = recordBox,
                start = startInset,
                thumbnailUrl = track.thumbnailUrl,
                mediaId = track.mediaId,
                interactive = interactive,
                expanded = expanded,
                sheetShowing = sheetShowing && !editMode,
                studioModifier = coverStudioModifier,
            )
            CoverLook.FULL, CoverLook.TV_SQUARE -> LandscapeCover(
                coverWidth = leftColWidth,
                thumbnailUrl = track.thumbnailUrl,
                interactive = interactive,
                pageProgress = pageProgress,
                fadeShare = fadeShare,
                fadeDownFrom = if (onTv && look == CoverLook.FULL) TvCoverFadeDownFrom else null,
                square = look == CoverLook.TV_SQUARE,
                band = !onTv,
                editMode = editMode,
                onTap = onSongInfo,
                onDoubleTap = onDoubleTapCover,
                studioModifier = coverStudioModifier,
            )
        }

        if (onTv) {
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(
                            Brush.verticalGradient(
                                0.5f to Color.Transparent,
                                0.75f to Color.Black.copy(alpha = 0.45f),
                                1f to Color.Black.copy(alpha = 0.85f),
                            ),
                        )
                    },
            )
        }

        // Swara v2.1.12: Centered Best Part pill cleanly under the left cover when resting on Cover view
        if (panelInfoShown && !onTv) {
            val lyricsEntity by connection.currentLyrics.collectAsState(initial = null)
            val bestPartProgress by connection.progressState.collectAsState()
            val bestPartAnalysis by com.swara.music.ui.player.SwaraBestPartEngine.currentAnalysis.collectAsState()
            val durationMs = bestPartProgress.duration.takeIf { it > 0L }
                ?: connection.player.duration.takeIf { it > 0L }
                ?: 0L
            val activeMediaId = connection.player.currentMediaItem?.mediaId.orEmpty()
            androidx.compose.runtime.LaunchedEffect(activeMediaId, lyricsEntity?.lyrics, durationMs) {
                if (activeMediaId.isNotBlank() && durationMs > 45_000L) {
                    com.swara.music.ui.player.SwaraBestPartEngine.analyze(
                        mediaId = activeMediaId,
                        lrcRaw = lyricsEntity?.lyrics,
                        durationMs = durationMs,
                    )
                }
            }
            if (durationMs > 45_000L) {
                val isSquareLike = look == CoverLook.SQUARE || look == CoverLook.DISC
                val bestStart = if (isSquareLike) squareStart else startInset
                val bestWidth = if (isSquareLike) squareSide else (leftColWidth - startInset).coerceAtLeast(140.dp)
                val bestBottom = if (isSquareLike) {
                    ((screenHeight - squareSide) / 2f - 46.dp).coerceAtLeast(bottomInset + 16.dp)
                } else {
                    bottomInset + 30.dp
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = bestStart, bottom = bestBottom)
                        .width(bestWidth)
                        .graphicsLayer {
                            val p = pageProgress()
                            alpha = (1f - p * 2.4f).coerceIn(0f, 1f)
                        },
                ) {
                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable {
                                swaraHaptics.play(com.swara.music.ui.haptics.SwaraHaptic.Select)
                                val analysis = bestPartAnalysis?.takeIf { it.mediaId == activeMediaId } ?: com.swara.music.ui.player.SwaraBestPartEngine.currentAnalysis.value
                                val (targetMs, segLabel) = if (analysis != null && analysis.segments.isNotEmpty()) {
                                    com.swara.music.ui.player.SwaraBestPartEngine.nextJumpTarget(analysis, bestPartProgress.position, durationMs)
                                } else {
                                    com.swara.music.ui.player.computeBestPartMs(lyricsEntity?.lyrics, durationMs) to "Bagian Terbaik"
                                }
                                connection.seekTo(targetMs)
                                if (!connection.player.playWhenReady) connection.player.play()
                                com.swara.music.ui.component.TopToaster.show("Lompat ke $segLabel")
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        androidx.compose.material3.Icon(
                            painter = androidx.compose.ui.res.painterResource(R.drawable.ic_ph_sparkle_fill),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.94f),
                            modifier = Modifier.size(13.5.dp),
                        )
                        Text(
                            text = "Bagian Terbaik",
                            color = Color.White.copy(alpha = 0.94f),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // squared/disc with lyrics or queue open: compact seek bar + Prev/Play-Pause/Next transport + 3-button bar under left cover
        if (pageMounted && showLeftCompactControls) {
            val leftControlsWidth = (leftColWidth - startInset - 16.dp).coerceAtLeast(188.dp)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = startInset + 10.dp, bottom = bottomInset + leftControlsBottomPad)
                    .width(leftControlsWidth)
                    .graphicsLayer {
                        val p = pageProgress()
                        alpha = p
                        translationY = (1f - p) * 14.dp.toPx()
                    },
            ) {
                // Swara v2.3.0: Centered Best Part pill + Song Title/Artist + Love (#E5484D) + Seekbar + Transport + Volume + 3 Pills
                val compactLyrics by connection.currentLyrics.collectAsState(initial = null)
                val compactProgress by connection.progressState.collectAsState()
                val compactDurationMs = compactProgress.duration.takeIf { it > 0L }
                    ?: connection.player.duration.takeIf { it > 0L }
                    ?: 0L
                if (compactDurationMs > 45_000L && !onTv) {
                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable {
                                swaraHaptics.play(com.swara.music.ui.haptics.SwaraHaptic.Select)
                                val analysis = com.swara.music.ui.player.SwaraBestPartEngine.currentAnalysis.value
                                val (targetMs, segLabel) = if (analysis != null && analysis.segments.isNotEmpty()) {
                                    com.swara.music.ui.player.SwaraBestPartEngine.nextJumpTarget(analysis, compactProgress.position, compactDurationMs)
                                } else {
                                    com.swara.music.ui.player.computeBestPartMs(compactLyrics?.lyrics, compactDurationMs) to "Bagian Terbaik"
                                }
                                connection.seekTo(targetMs)
                                if (!connection.player.playWhenReady) connection.player.play()
                                com.swara.music.ui.component.TopToaster.show("Lompat ke $segLabel")
                            }
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        androidx.compose.material3.Icon(
                            painter = androidx.compose.ui.res.painterResource(R.drawable.ic_ph_sparkle_fill),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.94f),
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "Bagian Terbaik",
                            color = Color.White.copy(alpha = 0.94f),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onSongInfo),
                    ) {
                        Text(
                            text = track.title,
                            color = Color.White,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track.artist,
                            color = Color.White.copy(alpha = 0.72f),
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    PressScaleActionButton(
                        icon = if (track.liked) R.drawable.ic_untitled_heart else R.drawable.ic_untitled_heart_unfill,
                        tint = if (track.liked) Color(0xFFE5484D) else Color.White.copy(alpha = 0.88f),
                        containerColor = if (track.liked) Color(0xFFE5484D).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.14f),
                        size = 30.dp,
                        onClick = {
                            swaraHaptics.play(if (track.liked) com.swara.music.ui.haptics.SwaraHaptic.ToggleOff else com.swara.music.ui.haptics.SwaraHaptic.ToggleOn)
                            likeBurst.likeFromButton(LikeSlot.PLAYER, track.liked, connection::toggleLike)
                        },
                        modifier = Modifier.likeButtonTarget(likeBurst, LikeSlot.PLAYER),
                    )
                }
                Spacer(Modifier.height(4.dp))
                PlayerProgressSlider(
                    active = sheetShowing && pageMounted,
                    compact = true,
                )
                Spacer(Modifier.height(if (isTabletLandscape) 6.dp else 2.dp))
                FlagshipTransportRow(
                    layout = com.swara.music.constants.FlagshipTransportLayout.THREE,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(if (isTabletLandscape) 8.dp else 4.dp))
                bottom(Modifier.fillMaxWidth(), true)
            }
        }

        // full cover with lyrics or queue open: title, seek bar and compact transport stack cleanly over the softened lower cover
        if (pageMounted && look == CoverLook.FULL) {
            if (onTv) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .width(leftColWidth)
                        .padding(start = TvTitleInset, end = TvTitleInset, bottom = bottomInset + TvTitleInset)
                        .graphicsLayer {
                            val p = lyricsProgress()
                            val handed = handedToBar.value
                            alpha = p * (1f - handed)
                            translationY = (1f - p) * 24.dp.toPx() + handed * 30.dp.toPx()
                        },
                ) {
                    com.swara.music.ui.component.SwaraPlayerMiniPetOverlay(
                        isPlaying = transportState.isPlaying,
                        songTitle = track.title,
                        songArtist = track.artist,
                        alignment = Alignment.Start,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                    SongTitles(title = track.title, artist = track.artist, onClick = onSongInfo)
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .width(leftColWidth)
                        .padding(
                            start = startInset + CoverGutter,
                            end = CoverGutter + 10.dp,
                            bottom = bottomInset + 16.dp,
                        )
                        .graphicsLayer {
                            val p = pageProgress()
                            alpha = p
                            translationY = (1f - p) * 20.dp.toPx()
                        },
                ) {
                    com.swara.music.ui.component.SwaraPlayerMiniPetOverlay(
                        isPlaying = transportState.isPlaying,
                        songTitle = track.title,
                        songArtist = track.artist,
                        alignment = Alignment.Start,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                    SongTitles(title = track.title, artist = track.artist, onClick = onSongInfo, compact = true)
                    Spacer(Modifier.height(8.dp))
                    com.swara.music.ui.player.VolumeRow(listening = true)
                    Spacer(Modifier.height(8.dp))
                    bottom(Modifier.fillMaxWidth(), false)
                }
            }
        }

        // stacked like and chevron buttons in their own right-edge gutter so nothing can overlap them
        if (!onTv) CoverButtons(
            liked = track.liked,
            pageOpen = pageProgress() > 0.35f,
            likeBurst = likeBurst,
            onChevron = onChevron,
            onChevronPlaced = onChevronPlaced,
            settled = expanded,
            studioAnchors = studioAnchors,
            studioPieces = studioPieces,
            editing = editMode,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = endInset + 14.dp, bottom = bottomInset + 32.dp),
        )

        // right panel: resting title + seek + transport, or full-height lyrics/queue, with the bottom deck/bar cleanly underneath
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(start = leftColWidth, end = endInset + if (onTv) 0.dp else SideButtonsRoom)
                .padding(bottom = bottomInset + 28.dp),
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (panelInfoShown) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 24.dp, bottom = 4.dp)
                            .graphicsLayer {
                                val p = pageProgress()
                                alpha = (1f - p * 2.4f).coerceIn(0f, 1f)
                                translationY = -p * 16.dp.toPx()
                            },
                    ) {

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PanelGutter)
                                .then(if (studioAnchors != null) Modifier.studioAnchor(studioAnchors) { it.songInfo } else Modifier)
                                .then(Modifier.studioMiddleLayer(studioParts) { it.songInfo }),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                com.swara.music.ui.component.SwaraPlayerMiniPetOverlay(
                                    isPlaying = transportState.isPlaying,
                                    songTitle = track.title,
                                    songArtist = track.artist,
                                    alignment = Alignment.Start,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                                SongTitles(title = track.title, artist = track.artist, onClick = onSongInfo)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        // Live 1-line synced lyric snippet above seek bar + Translate toggle on right (matches BitChord reference)
                        if (!onTv) {
                            val lyricsEntity by connection.currentLyrics.collectAsState(initial = null)
                            val parsedLines = remember(lyricsEntity?.lyrics) {
                                val raw = lyricsEntity?.lyrics
                                if (raw.isNullOrBlank() || raw == com.swara.music.db.entities.LyricsEntity.LYRICS_NOT_FOUND) {
                                    emptyList()
                                } else {
                                    com.swara.music.lyrics.LyricsUtils.parseLyricsCached(raw)
                                }
                            }
                            if (parsedLines.isNotEmpty()) {
                                val progress by connection.progressState.collectAsState()
                                val offsetMs by connection.lyricsOffsetMs.collectAsState()
                                val nowMs = progress.position + offsetMs
                                val activeLine = remember(parsedLines, nowMs / 350L) {
                                    val idx = parsedLines.indexOfLast { it.time <= nowMs }
                                    if (idx >= 0) parsedLines[idx].text.trim() else parsedLines.firstOrNull()?.text?.trim().orEmpty()
                                }
                                                            if (activeLine.isNotBlank()) {
                                    androidx.compose.foundation.layout.Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = PanelGutter)
                                            .padding(bottom = 8.dp),
                                    ) {
                                        androidx.compose.foundation.layout.Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { pages.open(PlayerPage.LYRICS) }
                                                .padding(vertical = 2.dp),
                                        ) {
                                            androidx.compose.animation.AnimatedContent(
                                                targetState = activeLine,
                                                transitionSpec = {
                                                    (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)) +
                                                        androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(220)) { it / 2 })
                                                        .togetherWith(
                                                            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140)) +
                                                                androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(180)) { -it / 2 }
                                                        )
                                                },
                                                label = "landscapeLiveLyric",
                                                modifier = Modifier.weight(1f, fill = false),
                                            ) { lineText ->
                                                Text(
                                                    text = lineText,
                                                    color = Color.White.copy(alpha = 0.86f),
                                                    fontFamily = InterFontFamily,
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 14.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text(
                                                text = "›",
                                                color = Color.White.copy(alpha = 0.55f),
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                        // Swara v2.1.7: Like (♡) moved beside live lyric row on Cover view (Translate only shown when Lyrics is open)
                                        PressScaleActionButton(
                                            icon = if (track.liked) R.drawable.ic_untitled_heart else R.drawable.ic_untitled_heart_unfill,
                                            tint = if (track.liked) Color(0xFFE5484D) else Color.White,
                                            containerColor = if (track.liked) Color(0xFFE5484D).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.16f),
                                            size = 30.dp,
                                            onClick = {
                                                swaraHaptics.play(if (track.liked) com.swara.music.ui.haptics.SwaraHaptic.ToggleOff else com.swara.music.ui.haptics.SwaraHaptic.ToggleOn)
                                                likeBurst.likeFromButton(LikeSlot.PLAYER, track.liked, connection::toggleLike)
                                            },
                                            modifier = Modifier.likeButtonTarget(likeBurst, LikeSlot.PLAYER),
                                        )
                                    }
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PanelGutter - 12.dp)
                                .then(if (studioAnchors != null) Modifier.studioAnchor(studioAnchors) { it.slider } else Modifier)
                                .then(Modifier.studioMiddleLayer(studioParts) { it.slider }),
                        ) {
                            PlayerProgressSlider(
                                active = sheetShowing && panelInfoShown,
                                onSeekBarPlaced = { coords ->
                                    if (!editMode) studioAnchors?.capture(studioAnchors.seekBar, coords)
                                },
                                onEndTimePlaced = { coords ->
                                    if (!editMode) studioAnchors?.capture(studioAnchors.endTime, coords)
                                },
                                seekBarModifier = if (studioPieces != null) Modifier.studioPiece(studioPieces, StudioPieces.SEEK_BAR) else Modifier,
                                endTimeModifier = if (studioPieces != null) Modifier.studioPiece(studioPieces, StudioPieces.END_TIME) else Modifier,
                            )
                        }
                        if (!onTv) {
                            Spacer(Modifier.height(6.dp))
                            transport(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp)
                                    .then(if (studioAnchors != null) Modifier.studioAnchor(studioAnchors) { it.transport } else Modifier)
                                    .then(Modifier.studioTransportLayer(studioParts))
                                    .then(if (studioPieces != null) Modifier.studioPiece(studioPieces, StudioPieces.TRANSPORT) else Modifier),
                            )
                            // Swara v2.1.7: Volume slider raised directly below transport on Cover view
                            Spacer(Modifier.height(14.dp))
                            bottom(Modifier.fillMaxWidth().padding(horizontal = 10.dp), true)
                        }
                    }
                }
                val switchingTabs = lyricsMounted && queueMounted
                if (lyricsMounted) {
                    LyricsScreen(
                        onClose = { pages.close() },
                        screenHeight = screenHeight,
                        contentBottomInset = 0.dp,
                        onSwitchSource = onSwitchLyricsSource,
                        showHeader = false,
                        onCoverBackdrop = true,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = if (onTv) 0.dp else 20.dp)
                            .graphicsLayer {
                                val p = lyricsProgress()
                                alpha = ((p - 0.12f) / 0.88f).coerceIn(0f, 1f)
                                // Pure smooth crossfade between Lyrics <-> Queue; slide only when opening/closing from Cover
                                translationY = if (switchingTabs) 0f else (1f - p) * 22.dp.toPx()
                            },
                    )
                }
                if (queueMounted) {
                    QueueScreen(
                        onClose = { pages.close() },
                        contentBottomInset = 0.dp,
                        controlsClearance = 0.dp,
                        likeBurst = likeBurst,
                        showHeader = false,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 20.dp)
                            .graphicsLayer {
                                val p = queueProgress()
                                alpha = ((p - 0.12f) / 0.88f).coerceIn(0f, 1f)
                                translationY = if (switchingTabs) 0f else (1f - p) * 22.dp.toPx()
                            },
                    )
                }
            }
            // turntable keeps its record full height on the left, so keep compact transport handy above the bottom bar while a page is up
            if (!onTv && look == CoverLook.RECORD && pageMounted) {
                compactTransport(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .graphicsLayer { alpha = pageProgress() },
                )
                Spacer(Modifier.height(6.dp))
                bottom(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .graphicsLayer { alpha = pageProgress() },
                    false,
                )
            }
            // Swara v2.1.8: Right-side bottom controls removed when Lyrics/Queue is open (now anchored under left Cover)
        }
    }
}

// same flagship backdrop as portrait, plus a horizontal blurred cover mirror and seam veil for full cover mode
@Composable
private fun BoxScope.LandscapeBackdrop(
    ambient: AmbientColors?,
    backgroundStyle: PlayerBackgroundStyle,
    thumbnailUrl: String?,
    pureBlack: Boolean,
    warpTime: () -> Float,
    animate: Boolean,
    onTv: Boolean,
    fullCover: Boolean,
    coverWidth: Dp,
    fadeShare: Float,
) {
    val carousel = LocalSongCarousel.current
    if (onTv) {
        CarouselCrossfade(carousel = carousel, fallbackUrl = thumbnailUrl, modifier = Modifier.fillMaxSize()) { url ->
            BlurredCoverPicture(url = url, modifier = Modifier.fillMaxSize())
        }
    } else if (!pureBlack && thumbnailUrl != null) {
        CarouselCrossfade(carousel = carousel, fallbackUrl = thumbnailUrl, modifier = Modifier.fillMaxSize()) { url ->
            BlurredCoverPicture(url = url, modifier = Modifier.fillMaxSize())
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.28f)),
        )
    } else if (ambient != null) {
        AmbientBackdrop(colors = ambient, time = warpTime, modifier = Modifier.fillMaxSize())
    } else if (backgroundStyle != PlayerBackgroundStyle.COVER_GRADIENT) {
        PlayerBackgroundContent(
            style = backgroundStyle,
            thumbnailUrl = thumbnailUrl,
            pureBlack = pureBlack,
            modifier = Modifier.fillMaxSize(),
            animate = animate,
        )
    } else {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val bgWidth = maxWidth
            val bgHeight = maxHeight
            val warpShader = rememberWarpShader()
            CarouselCrossfade(carousel = carousel, fallbackUrl = thumbnailUrl, modifier = Modifier.fillMaxSize()) { url ->
                CoverGradientBackdrop(
                    thumbnailUrl = url,
                    width = bgWidth,
                    height = bgHeight,
                    animate = false,
                    shader = warpShader,
                    timeProvider = warpTime,
                )
            }
        }
    }

    // for full cover, copy and mirror the blurred cover across its right seam like portrait's CoverReflection + CoverVeil
    if (fullCover && !onTv && thumbnailUrl != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = (coverWidth * (1f - fadeShare)).coerceAtLeast(0.dp)),
        ) {
            CarouselPictures(carousel = carousel, fallbackUrl = thumbnailUrl, modifier = Modifier.fillMaxSize()) { url, pictureModifier ->
                HorizontalCoverReflection(
                    url = url,
                    coverWidth = coverWidth,
                    modifier = pictureModifier,
                )
            }
        }
    }

    // subtle colour-matched seam veil and glare guard so text and controls stay crisp on any cover
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val seam = ambient?.seam()
                val cw = coverWidth.toPx()
                val from = cw * (1f - fadeShare)
                val panelShadeBrush = Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.45f to FullPanelShade.copy(alpha = FullPanelShade.alpha * 0.5f),
                    1f to FullPanelShade,
                    startX = from,
                    endX = cw,
                )
                val seamVeilBrush = seam?.let { color ->
                    Brush.horizontalGradient(
                        0f to color.copy(alpha = 0f),
                        0.32f to color.copy(alpha = 0.25f),
                        1f to color.copy(alpha = 0.65f),
                        startX = from,
                        endX = size.width,
                    )
                }
                val glareBrush = Brush.horizontalGradient(
                    0f to Color.Transparent,
                    1f to Color.Black.copy(alpha = GlareShade),
                    startX = from,
                    endX = cw,
                )
                onDrawBehind {
                    if (!fullCover) {
                        drawRect(EvenShade)
                    } else {
                        seamVeilBrush?.let { drawRect(it) }
                        drawRect(panelShadeBrush)
                        val glare = ambient?.glare()?.coerceIn(0f, 1f) ?: 0f
                        if (glare > 0.004f) drawRect(glareBrush, alpha = glare)
                    }
                }
            },
    )
}

// blurred copy of the full cover flipped horizontally across its right seam and eased out into the backdrop
@Composable
private fun HorizontalCoverReflection(
    url: String?,
    coverWidth: Dp,
    modifier: Modifier = Modifier,
) {
    if (url == null) return
    val context = LocalContext.current
    val request = remember(context, url) {
        ImageRequest.Builder(context)
            .data(url.resize(ReflectionPx, ReflectionPx))
            .allowHardware(false)
            .transformations(BackdropBlurTransformation(radiusPx = ReflectionBlurPx))
            .crossfade(false)
            .size(CoilSize(ReflectionPx, ReflectionPx))
            .build()
    }
    val picture by produceState<Bitmap?>(null, request) {
        value = runCatching { context.imageLoader.execute(request).image?.toBitmap() }.getOrNull()
    }
    val mesh = remember { HorizontalReflectionMesh() }
    Spacer(
        modifier = modifier.drawBehind {
            val bitmap = picture ?: return@drawBehind
            mesh.draw(this, bitmap, coverWidth.toPx())
        },
    )
}

// reused mesh arrays so the horizontal mirror allocates nothing per draw
private class HorizontalReflectionMesh {
    private val verts = FloatArray(2 * (MirrorCols + 1) * 2)
    private val colors = IntArray(2 * (MirrorCols + 1))
    private val paint = android.graphics.Paint().apply { isFilterBitmap = true }

    fun draw(scope: DrawScope, bitmap: Bitmap, coverWidthPx: Float): Unit = with(scope) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || coverWidthPx <= 0f) return
        val bw = bitmap.width.toFloat()
        val bh = bitmap.height.toFloat()
        val fit = max(coverWidthPx / bw, h / bh)
        val srcRight = (bw + coverWidthPx / fit) / 2f
        val srcTop = (bh - h / fit) / 2f

        for (row in 0..1) {
            val v = bh * row
            val y = (v - srcTop) * fit
            for (col in 0..MirrorCols) {
                val u = bw * col / MirrorCols
                // flipped horizontally: the cover's right edge starts at x = 0 and columns further left extend rightwards
                val x = (srcRight - u) * fit
                val t = (x / (w * MirrorFadeEnd)).coerceIn(0f, 1f)
                val eased = t * t * (3f - 2f * t)
                val a = (MirrorStrength * (1f - eased) * 255f).roundToInt().coerceIn(0, 255)
                val idx = row * (MirrorCols + 1) + col
                verts[idx * 2] = x
                verts[idx * 2 + 1] = y
                colors[idx] = android.graphics.Color.argb(a, 255, 255, 255)
            }
        }
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val saved = native.save()
            native.clipRect(0f, 0f, w, h)
            native.drawBitmapMesh(bitmap, MirrorCols, 1, verts, 0, colors, 0, paint)
            native.restoreToCount(saved)
        }
    }
}

// rounded square cover that glides cleanly into a smaller upper slot when lyrics or queue open
@Composable
private fun BoxScope.PhoneSquareCover(
    restSide: Dp,
    restStart: Dp,
    compactSide: Dp,
    compactBottomReserve: Dp,
    leftColWidth: Dp,
    startInset: Dp,
    pageProgress: () -> Float,
    thumbnailUrl: String?,
    interactive: () -> Boolean,
    editMode: Boolean,
    onTap: () -> Unit,
    onDoubleTap: ((Offset) -> Unit)?,
    studioModifier: Modifier,
) {
    val connection = LocalPlayerConnection.current
    val carousel = LocalSongCarousel.current
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val playingNow by connection?.isPlaying?.collectAsState() ?: remember { androidx.compose.runtime.mutableStateOf(true) }
    val pauseCoverScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (playingNow || editMode) 1.0f else 0.92f,
        animationSpec = androidx.compose.animation.core.tween(380, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "landscapePauseScale",
    )
    Box(
        Modifier
            .layout { measurable, constraints ->
                val p = pageProgress().coerceIn(0f, 1f)
                val fullW = constraints.maxWidth.toFloat()
                val fullH = constraints.maxHeight.toFloat()
                val rSide = restSide.toPx()
                val cSide = compactSide.toPx()
                val side = (rSide + (cSide - rSide) * p).roundToInt().coerceAtLeast(1)
                val restX = restStart.toPx()
                val restY = (fullH - rSide) / 2f
                val leftInnerStart = startInset.toPx() + 14.dp.toPx()
                val leftInnerWidth = (leftColWidth.toPx() - leftInnerStart - 14.dp.toPx()).coerceAtLeast(cSide)
                val compactX = leftInnerStart + (leftInnerWidth - cSide) / 2f
                val upperAreaH = (fullH - compactBottomReserve.toPx()).coerceAtLeast(cSide + 12.dp.toPx())
                val compactY = ((upperAreaH - cSide) / 2f).coerceAtLeast(12.dp.toPx())
                val x = (restX + (compactX - restX) * p).roundToInt()
                val y = (restY + (compactY - restY) * p).roundToInt()
                val placeable = measurable.measure(Constraints.fixed(side, side))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(x.coerceIn(0, (fullW - side).roundToInt().coerceAtLeast(0)), y)
                }
            }
            .then(studioModifier)
            .graphicsLayer {
                scaleX = pauseCoverScale
                scaleY = pauseCoverScale
            }
            .shadow(22.dp, LandscapeSquareShape)
            .clip(LandscapeSquareShape)
            .onGloballyPositioned { coords[0] = it }
            .then(
                if (editMode) Modifier else Modifier.pointerInput(onTap, onDoubleTap) {
                    detectTapGestures(
                        onTap = { onTap() },
                        onDoubleTap = { pos ->
                            val c = coords[0]
                            if (c != null && c.isAttached && onDoubleTap != null) onDoubleTap(c.localToRoot(pos))
                        },
                    )
                },
            )
            .styleSongSwipe(interactive, carousel) { connection?.player },
    ) {
        val coverCtx = LocalContext.current
        // Guaranteed static cover underneath so rotating to landscape on HP never renders a blank solid-colored box
        if (!thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = remember(coverCtx, thumbnailUrl) {
                    ImageRequest.Builder(coverCtx)
                        .data(thumbnailUrl.resize(900, 900))
                        .crossfade(false)
                        .build()
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        CarouselPictures(carousel = carousel, fallbackUrl = thumbnailUrl, modifier = Modifier.fillMaxSize()) { url, pictureModifier ->
            val resolvedUrl = (url ?: thumbnailUrl)?.resize(900, 900)
            AsyncImage(
                model = remember(coverCtx, resolvedUrl) {
                    ImageRequest.Builder(coverCtx)
                        .data(resolvedUrl)
                        .crossfade(false)
                        .build()
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = pictureModifier,
            )
        }
        // Live Canvas Animation (Apple Music / Tidal / Spotify) on Tablet, TV & Phone Landscape!
        val ctx = LocalContext.current
        val trackInfo by connection?.uiState?.trackInfo?.collectAsState() ?: remember { androidx.compose.runtime.mutableStateOf(null) }
        val isPlayingNow by connection?.isPlaying?.collectAsState() ?: remember { androidx.compose.runtime.mutableStateOf(false) }
        val globalCanvasEnabled by com.swara.music.utils.rememberPreference(com.swara.music.constants.CanvasThumbnailAnimationKey, defaultValue = true)
        val perSongCanvasMap by com.swara.music.ui.player.menu.SwaraCanvasPerSongStore.overrides.collectAsState()
        val inlineVideoActive by com.swara.music.ui.player.video.SwaraInlineVideoState.hasActiveFrame.collectAsState()
        val currentMediaId = trackInfo?.mediaId.orEmpty()
        val canvasEnabled = globalCanvasEnabled && !inlineVideoActive &&
            (perSongCanvasMap[currentMediaId] ?: com.swara.music.ui.player.menu.SwaraCanvasPerSongStore.getOverride(ctx, currentMediaId)) != "off"
        val canvasWifiOnly by com.swara.music.utils.rememberPreference(com.swara.music.constants.CanvasWifiOnlyKey, defaultValue = true)
        var landscapeCanvas by remember(trackInfo?.mediaId) { androidx.compose.runtime.mutableStateOf<com.swara.music.canvas.CanvasArtwork?>(null) }

        androidx.compose.runtime.LaunchedEffect(trackInfo?.mediaId, canvasEnabled, canvasWifiOnly) {
            val info = trackInfo ?: return@LaunchedEffect
            val songId = info.mediaId.ifBlank { return@LaunchedEffect }
            if (!canvasEnabled) {
                landscapeCanvas = null
                return@LaunchedEffect
            }
            val cm = ctx.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            if (canvasWifiOnly && cm?.isActiveNetworkMetered == true) return@LaunchedEffect
            if (com.swara.music.utils.DataSaver.isActive(ctx)) return@LaunchedEffect
            com.swara.music.ui.player.CanvasArtworkPlaybackCache.get(songId)?.let {
                landscapeCanvas = it
                return@LaunchedEffect
            }
            val song = com.swara.music.ui.player.normalizeCanvasSongTitle(info.title)
            val artist = com.swara.music.ui.player.normalizeCanvasArtistName(info.artist)
            if (song.isBlank() || artist.isBlank()) return@LaunchedEffect
            val storefront = java.util.Locale.getDefault().country.takeIf { it.length == 2 }?.lowercase(java.util.Locale.ROOT) ?: "us"
            val fetched = runCatching {
                com.swara.music.ui.player.findCanvas(ctx, song, artist, info.album.ifBlank { null }, storefront)
            }.getOrNull()
            if (fetched != null) {
                com.swara.music.ui.player.CanvasArtworkPlaybackCache.put(songId, fetched)
            }
            landscapeCanvas = fetched
        }

        val animUrl = landscapeCanvas?.preferredAnimationUrl
        if (canvasEnabled && !animUrl.isNullOrBlank() && !editMode) {
            com.swara.music.ui.player.CanvasArtworkPlayer(
                primaryUrl = animUrl,
                fallbackUrl = null,
                isPlaying = isPlayingNow,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Swara v2.1.14: Inline Music Video Mode ala BitChord inside the rounded cover frame
        if (!editMode && trackInfo != null) {
            val info = trackInfo!!
            val (_, setPlayerStyle) = com.swara.music.utils.rememberEnumPreference(
                com.swara.music.constants.PlayerStyleKey,
                com.swara.music.constants.PlayerStyle.FLAGSHIP,
            )
            SwaraInlineVideoOverlay(
                mediaId = info.mediaId,
                title = info.title,
                artist = info.artist,
                isPlaying = isPlayingNow,
                onOpenFullscreen = { setPlayerStyle(com.swara.music.constants.PlayerStyle.VIDEO) },
            )
        }
    }
}

// disc cover styles rendered inside the same left-hand slot and gliding cleanly when lyrics/queue open
@Composable
private fun BoxScope.LandscapeDiscCover(
    style: PlayerCoverStyle,
    restSide: Dp,
    restStart: Dp,
    compactSide: Dp,
    compactBottomReserve: Dp,
    leftColWidth: Dp,
    startInset: Dp,
    pageProgress: () -> Float,
    thumbnailUrl: String?,
    mediaId: String,
    isPlaying: Boolean,
    spinActive: Boolean,
    editMode: Boolean,
    interactive: () -> Boolean,
    studioModifier: Modifier,
) {
    val connection = LocalPlayerConnection.current
    val carousel = LocalSongCarousel.current
    Box(
        Modifier
            .layout { measurable, constraints ->
                val p = pageProgress().coerceIn(0f, 1f)
                val fullH = constraints.maxHeight.toFloat()
                val rSide = restSide.toPx()
                val cSide = compactSide.toPx()
                val side = (rSide + (cSide - rSide) * p).roundToInt().coerceAtLeast(1)
                val restX = restStart.toPx()
                val restY = (fullH - rSide) / 2f
                val leftInnerStart = startInset.toPx() + 14.dp.toPx()
                val leftInnerWidth = (leftColWidth.toPx() - leftInnerStart - 14.dp.toPx()).coerceAtLeast(cSide)
                val compactX = leftInnerStart + (leftInnerWidth - cSide) / 2f
                val upperAreaH = (fullH - compactBottomReserve.toPx()).coerceAtLeast(cSide + 12.dp.toPx())
                val compactY = ((upperAreaH - cSide) / 2f).coerceAtLeast(12.dp.toPx())
                val x = (restX + (compactX - restX) * p).roundToInt()
                val y = (restY + (compactY - restY) * p).roundToInt()
                val placeable = measurable.measure(Constraints.fixed(side, side))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(x, y)
                }
            }
            .then(studioModifier)
            .styleSongSwipe(interactive, carousel) { connection?.player },
    ) {
        DiscCoverStack(
            style = style,
            artworkUrl = thumbnailUrl,
            mediaId = mediaId,
            isPlaying = isPlaying,
            spinActive = spinActive,
            editMode = editMode,
            carousel = carousel,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

// the Turntable on its side: the record, as tall as the screen, runs in from the left edge with its arm at its top right
@Composable
private fun BoxScope.LandscapeRecord(
    width: Dp,
    start: Dp,
    thumbnailUrl: String?,
    mediaId: String,
    interactive: () -> Boolean,
    expanded: () -> Boolean,
    sheetShowing: Boolean,
    studioModifier: Modifier,
) {
    val connection = LocalPlayerConnection.current ?: return
    val carousel = LocalSongCarousel.current
    val transport by connection.uiState.transportState.collectAsState()
    val open by remember { derivedStateOf { expanded() } }
    DiscCoverStack(
        style = PlayerCoverStyle.TURNTABLE,
        artworkUrl = thumbnailUrl,
        mediaId = mediaId,
        isPlaying = transport.isPlaying,
        spinActive = open && sheetShowing,
        editMode = false,
        carousel = carousel,
        singleSlot = true,
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(start = start)
            .width(width)
            .fillMaxHeight()
            .clipToBounds()
            .then(studioModifier)
            .styleSongSwipe(interactive, carousel) { connection.player },
    )
}

// full edge-to-edge cover down the left, fading smoothly onto its blurred mirror and flagship backdrop on the right
@Composable
private fun BoxScope.LandscapeCover(
    coverWidth: Dp,
    thumbnailUrl: String?,
    interactive: () -> Boolean,
    pageProgress: () -> Float,
    fadeShare: Float,
    fadeDownFrom: Float?,
    square: Boolean = false,
    band: Boolean = true,
    editMode: Boolean = false,
    onTap: () -> Unit = {},
    onDoubleTap: ((Offset) -> Unit)? = null,
    studioModifier: Modifier = Modifier,
) {
    val connection = LocalPlayerConnection.current
    val carousel = LocalSongCarousel.current
    if (square) {
        SquareCover(coverWidth = coverWidth, thumbnailUrl = thumbnailUrl, interactive = interactive)
        return
    }
    val coverLayer = rememberGraphicsLayer()
    val bandShown by remember { derivedStateOf { pageProgress() > 0.001f } }
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    Box(
        modifier = Modifier
            .width(coverWidth)
            .fillMaxHeight()
            .then(studioModifier)
            .onGloballyPositioned { coords[0] = it }
            .then(
                if (editMode) Modifier else Modifier.pointerInput(onTap, onDoubleTap) {
                    detectTapGestures(
                        onTap = { onTap() },
                        onDoubleTap = { pos ->
                            val c = coords[0]
                            if (c != null && c.isAttached && onDoubleTap != null) onDoubleTap(c.localToRoot(pos))
                        },
                    )
                },
            )
            .styleSongSwipe(interactive, carousel) { connection?.player }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                if (band) {
                    coverLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(coverLayer)
                } else {
                    drawContent()
                }
                val from = size.width * (1f - fadeShare)
                // smoothstep mask so the right edge melts seamlessly into the horizontal blurred mirror and backdrop
                drawRect(
                    Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.25f to Color.Black.copy(alpha = 0.08f),
                        0.55f to Color.Black.copy(alpha = 0.45f),
                        0.82f to Color.Black.copy(alpha = 0.85f),
                        1f to Color.Black,
                        startX = from,
                        endX = size.width,
                    ),
                    topLeft = Offset(from, 0f),
                    blendMode = BlendMode.DstOut,
                )
                if (fadeDownFrom != null) {
                    val top = size.height * fadeDownFrom
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.35f to Color.Black.copy(alpha = 0.15f),
                            0.7f to Color.Black.copy(alpha = 0.6f),
                            1f to Color.Black,
                            startY = top,
                            endY = size.height,
                        ),
                        topLeft = Offset(0f, top),
                        blendMode = BlendMode.DstOut,
                    )
                }
            },
    ) {
        val fullCoverCtx = LocalContext.current
        if (!thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = remember(fullCoverCtx, thumbnailUrl) {
                    ImageRequest.Builder(fullCoverCtx)
                        .data(thumbnailUrl.resize(1200, 1200))
                        .crossfade(false)
                        .build()
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        CarouselPictures(carousel = carousel, fallbackUrl = thumbnailUrl, modifier = Modifier.fillMaxSize()) { url, pictureModifier ->
            val resolvedUrl = (url ?: thumbnailUrl)?.resize(1200, 1200)
            AsyncImage(
                model = remember(fullCoverCtx, resolvedUrl) {
                    ImageRequest.Builder(fullCoverCtx)
                        .data(resolvedUrl)
                        .crossfade(false)
                        .build()
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = pictureModifier,
            )
        }
    }
    if (bandShown && band) {
        LyricsBand(coverWidth = coverWidth, coverLayer = coverLayer, pageProgress = pageProgress)
    }
}

// soft bottom frost over the full cover while lyrics or queue are open so compact title and controls read cleanly
@Composable
private fun BoxScope.LyricsBand(
    coverWidth: Dp,
    coverLayer: androidx.compose.ui.graphics.layer.GraphicsLayer,
    pageProgress: () -> Float,
) {
    val mask = remember {
        Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color.Black.copy(alpha = 0.85f), 1f to Color.Black)
    }
    val smooth = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
        LocalBlurQuality.current == BlurQuality.HIGH
    DownscaledBlur(
        radius = { BlurEffectCache.effectiveRadius(LyricsBandRadius) },
        tileMode = Shader.TileMode.CLAMP,
        mask = mask,
        growDown = if (smooth) true else null,
        modifier = Modifier
            .align(Alignment.BottomStart)
            .width(coverWidth)
            .fillMaxHeight(LyricsBandShare)
            .graphicsLayer { alpha = pageProgress() },
    ) { fullSize ->
        translate(top = fullSize.height - coverLayer.size.height.toFloat()) { drawLayer(coverLayer) }
    }
    Box(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .width(coverWidth)
            .fillMaxHeight(LyricsBandShare)
            .graphicsLayer { alpha = pageProgress() }
            .drawBehind {
                drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.5f to Color.Black.copy(alpha = 0.35f), 1f to Color.Black.copy(alpha = 0.6f)))
            },
    )
}

// the title and the artist, riding the row of songs as it slides; a tap opens the song's details
@Composable
private fun SongTitles(title: String, artist: String, onClick: () -> Unit, compact: Boolean = false) {
    val carousel = LocalSongCarousel.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
    ) {
        if (carousel == null) {
            TitleLines(title, artist, Modifier, compact)
        } else {
            for (slot in rememberTextSlots(carousel)) {
                androidx.compose.runtime.key(slot.uid) {
                    val playing = slot.step == carousel.step
                    TitleLines(
                        title = slot.title.ifEmpty { if (playing) title else "" },
                        artist = slot.artist.ifEmpty { if (playing) artist else "" },
                        modifier = Modifier.carouselText(carousel, slot),
                        compact = compact,
                    )
                }
            }
        }
    }
}

@Composable
private fun TitleLines(title: String, artist: String, modifier: Modifier, compact: Boolean = false) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            color = Color.White,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 17.sp else 22.sp,
            lineHeight = if (compact) 21.sp else 26.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = artist,
            color = Color.White.copy(alpha = 0.72f),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (compact) 13.sp else 15.sp,
            lineHeight = if (compact) 16.sp else 19.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// the like over the menu chevron, stacked at the right edge with studio anchors wired
@Composable
private fun CoverButtons(
    liked: Boolean,
    pageOpen: Boolean,
    likeBurst: LikeBurstState,
    onChevron: () -> Unit,
    onChevronPlaced: (Rect) -> Unit,
    settled: () -> Boolean,
    studioAnchors: StudioAnchors?,
    studioPieces: StudioPieces?,
    editing: Boolean,
    modifier: Modifier = Modifier,
) {
    val connection = LocalPlayerConnection.current ?: return
    val swaraHaptics = com.swara.music.ui.haptics.rememberSwaraHaptics()
    Column(
        verticalArrangement = Arrangement.spacedBy(ButtonGap),
        modifier = modifier,
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visible = pageOpen,
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)) + androidx.compose.animation.scaleIn(androidx.compose.animation.core.tween(180)),
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140)) + androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(140)),
        ) {
            PressScaleActionButton(
                icon = if (liked) R.drawable.ic_untitled_heart else R.drawable.ic_untitled_heart_unfill,
                tint = if (liked) Color(0xFFE5484D) else Color.White,
                containerColor = if (liked) Color(0xFFE5484D).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.18f),
                size = ButtonSize,
                onClick = {
                    swaraHaptics.play(if (liked) com.swara.music.ui.haptics.SwaraHaptic.ToggleOff else com.swara.music.ui.haptics.SwaraHaptic.ToggleOn)
                    likeBurst.likeFromButton(LikeSlot.LYRICS, liked, connection::toggleLike)
                },
                modifier = Modifier
                    .likeButtonTarget(likeBurst, LikeSlot.LYRICS)
                    .onGloballyPositioned { if (!editing) studioAnchors?.capture(studioAnchors.sideButton, it) }
                    .then(if (studioPieces != null) Modifier.studioPiece(studioPieces, StudioPieces.SIDE) else Modifier),
            )
        }
        PressScaleActionButton(
            icon = R.drawable.expand_less,
            tint = Color.White,
            containerColor = Color.White.copy(alpha = 0.18f),
            size = ButtonSize,
            onClick = onChevron,
            modifier = Modifier
                .onGloballyPositioned {
                    if (!editing) studioAnchors?.capture(studioAnchors.chevron, it)
                    if (settled()) onChevronPlaced(it.boundsInRoot())
                }
                .then(if (studioPieces != null) Modifier.studioPiece(studioPieces, StudioPieces.CHEVRON) else Modifier),
        )
    }
}

// the tv's whole cover as a rounded square over the blurred copy, a little above the middle so the title fits under it
@Composable
private fun BoxScope.SquareCover(coverWidth: Dp, thumbnailUrl: String?, interactive: () -> Boolean) {
    val connection = LocalPlayerConnection.current
    val carousel = LocalSongCarousel.current
    BoxWithConstraints(Modifier.width(coverWidth).fillMaxHeight()) {
        val side = minOf(maxWidth * 0.74f, maxHeight * 0.62f)
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .padding(start = TvTitleInset, bottom = 70.dp)
                .size(side)
                .shadow(28.dp, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .styleSongSwipe(interactive, carousel) { connection?.player },
        ) {
            CarouselPictures(carousel = carousel, fallbackUrl = thumbnailUrl, modifier = Modifier.fillMaxSize()) { url, pictureModifier ->
                AsyncImage(
                    model = url?.resize(900, 900),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = pictureModifier,
                )
            }
        }
    }
}
