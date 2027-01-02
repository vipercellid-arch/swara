package com.swara.music.ui.player.video

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swara.music.R
import com.swara.music.constants.VideoQuality
import com.swara.music.constants.VideoQualityKey
import com.swara.music.ui.haptics.SwaraHaptic
import com.swara.music.ui.haptics.rememberSwaraHaptics
import com.swara.music.ui.player.rememberSongVideoLookup
import com.swara.music.ui.player.menu.LocalMenuSheetClose
import com.swara.music.ui.player.menu.MenuOnSurface
import com.swara.music.ui.player.menu.MenuSheetSurface
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.utils.rememberEnumPreference
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared inline Music Video mode state (Swara v2.7.3 — BitChord 16:9 edge-to-edge):
 * renders Official MV in a crisp 16:9 rounded frame with ZERO top/bottom black letterbox bars,
 * Liquid Glass quality sheet (Auto..144p), and safe fallback to album cover if stream fails.
 */
object SwaraInlineVideoState {
    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _hasActiveFrame = MutableStateFlow(false)
    val hasActiveFrame: StateFlow<Boolean> = _hasActiveFrame.asStateFlow()

    fun setEnabled(on: Boolean) {
        _enabled.value = on
        if (!on) _hasActiveFrame.value = false
    }

    fun setHasActiveFrame(active: Boolean) {
        _hasActiveFrame.value = active
    }

    fun toggle() {
        val next = !_enabled.value
        _enabled.value = next
        if (!next) _hasActiveFrame.value = false
    }
}

@Composable
internal fun BoxScope.SwaraInlineVideoOverlay(
    mediaId: String,
    title: String,
    artist: String,
    isPlaying: Boolean,
    onOpenFullscreen: () -> Unit,
    showOverlayControls: Boolean = true,
) {
    val autoPlay16x9 by com.swara.music.utils.rememberPreference(com.swara.music.constants.AutoPlayInlineVideo16x9Key, defaultValue = false)
    androidx.compose.runtime.LaunchedEffect(mediaId, autoPlay16x9) {
        if (autoPlay16x9 && mediaId.isNotBlank()) SwaraInlineVideoState.setEnabled(true)
    }
    val inlineOn by SwaraInlineVideoState.enabled.collectAsState()
    if (!inlineOn || mediaId.isBlank()) return

    val haptics = rememberSwaraHaptics()
    var showQualitySheet by remember { mutableStateOf(false) }
    var streamTimedOut by remember(mediaId) { mutableStateOf(false) }
    val (videoQuality, setVideoQuality) = rememberEnumPreference(
        VideoQualityKey,
        VideoQuality.AUTO,
    )
    val lookup = rememberSongVideoLookup(
        mediaId = mediaId,
        title = title,
        artist = artist,
        isVideoSong = false,
        enabled = true,
    )
    val activeVideo = lookup.video

    DisposableEffect(mediaId) {
        onDispose { SwaraInlineVideoState.setHasActiveFrame(false) }
    }

    LaunchedEffect(mediaId, lookup.searching, activeVideo) {
        if (!lookup.searching && activeVideo == null) {
            SwaraInlineVideoState.setHasActiveFrame(false)
            com.swara.music.ui.component.TopToaster.show("Musik ini tidak memiliki video")
            SwaraInlineVideoState.setEnabled(false)
        }
    }

    if (activeVideo != null && !streamTimedOut) {
        val autoCap = when (videoQuality) {
            VideoQuality.AUTO -> 1080
            VideoQuality.Q2160 -> 2160
            VideoQuality.Q1440 -> 1440
            VideoQuality.Q1080 -> 1080
            VideoQuality.Q720 -> 720
            VideoQuality.Q480 -> 480
            VideoQuality.Q360 -> 360
            VideoQuality.Q240 -> 240
            VideoQuality.Q144 -> 144
        }
        val session = rememberYouTubeVideoSession(activeVideo.videoId)
        DriveYouTubeVideo(
            session = session,
            video = activeVideo,
            isPlaying = isPlaying,
            autoCap = autoCap,
        )

        LaunchedEffect(session.hasFrame) {
            SwaraInlineVideoState.setHasActiveFrame(session.hasFrame)
        }

        // Safe fallback: mount YouTubeVideoSurface unconditionally so ExoPlayer receives a Surface
        // immediately and decodes frame 1 cleanly (fixes deadlock where AnimatedVisibility prevented surface attach).
        LaunchedEffect(activeVideo.videoId, session.hasFrame) {
            if (!session.hasFrame) {
                delay(15_000L)
                if (!session.hasFrame) {
                    streamTimedOut = true
                    SwaraInlineVideoState.setHasActiveFrame(false)
                    com.swara.music.ui.component.TopToaster.show("Video gagal dimuat, kembali ke sampul")
                    SwaraInlineVideoState.setEnabled(false)
                }
            }
        }

        val frameAlpha by animateFloatAsState(
            targetValue = if (session.hasFrame) 1f else 0f,
            animationSpec = tween(durationMillis = 280),
            label = "inlineVideoFrameAlpha",
        )

        // Crisp 16:9 edge-to-edge rounded frame (single layer, zero top/bottom ghosting!)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .graphicsLayer { alpha = frameAlpha },
        ) {
            val videoShape = RoundedCornerShape(18.dp)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(videoShape)
                    .border(0.8.dp, Color.White.copy(alpha = 0.18f), videoShape),
            ) {
                YouTubeVideoSurface(
                    session = session,
                    isPlaying = isPlaying,
                    fit = { 0f },
                    modifier = Modifier.fillMaxSize(),
                )

                if (showOverlayControls) {
                    val qualityBadge = when (videoQuality) {
                        VideoQuality.AUTO -> "Auto"
                        VideoQuality.Q2160 -> "4K"
                        VideoQuality.Q1440 -> "2K"
                        VideoQuality.Q1080 -> "FullHD"
                        VideoQuality.Q720 -> "HD"
                        VideoQuality.Q480 -> "480p"
                        VideoQuality.Q360 -> "360p"
                        VideoQuality.Q240 -> "240p"
                        VideoQuality.Q144 -> "144p"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black.copy(alpha = 0.56f))
                                .border(0.7.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(10.dp))
                                .clickable {
                                    haptics.play(SwaraHaptic.Tap)
                                    showQualitySheet = true
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = qualityBadge,
                                color = Color.White,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black.copy(alpha = 0.56f))
                                .border(0.7.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(10.dp))
                                .clickable {
                                    haptics.play(SwaraHaptic.Select)
                                    onOpenFullscreen()
                                },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.fullscreen),
                                contentDescription = "Fullscreen",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQualitySheet) {
        SwaraVideoQualityGlassSheet(
            selected = videoQuality,
            onSelect = { q ->
                haptics.play(SwaraHaptic.Select)
                setVideoQuality(q)
            },
            onDismiss = { showQualitySheet = false },
        )
    }
}

@Composable
internal fun SwaraVideoQualityGlassSheet(
    selected: VideoQuality,
    onSelect: (VideoQuality) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = listOf(
        Triple(VideoQuality.AUTO, "Auto", "Menyesuaikan kecepatan internet secara otomatis"),
        Triple(VideoQuality.Q2160, "4K 2160p", "Ultra HD tajam untuk layar beresolusi tinggi"),
        Triple(VideoQuality.Q1440, "2K 1440p", "Quad HD jernih dan detail"),
        Triple(VideoQuality.Q1080, "FullHD 1080p", "Tajam dan seimbang untuk penggunaan harian"),
        Triple(VideoQuality.Q720, "HD 720p", "Lancar dan hemat kuota"),
        Triple(VideoQuality.Q480, "480p", "Kualitas standar, sangat stabil"),
        Triple(VideoQuality.Q360, "360p", "Hemat data untuk jaringan lambat"),
        Triple(VideoQuality.Q240, "240p", "Sangat ringan"),
        Triple(VideoQuality.Q144, "144p", "Ultra hemat data"),
    )
    MenuSheetSurface(onDismiss = onDismiss, wrapHeight = true) { _ ->
        val close = LocalMenuSheetClose.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 4.dp, bottom = 18.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                text = "Kualitas video",
                color = MenuOnSurface,
                fontFamily = InterFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp),
            )
            options.forEachIndexed { idx, (q, label, desc) ->
                QualityRow(
                    title = label,
                    description = desc,
                    selected = q == selected,
                    onClick = {
                        onSelect(q)
                        close()
                    },
                )
                if (idx < options.lastIndex) {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}
