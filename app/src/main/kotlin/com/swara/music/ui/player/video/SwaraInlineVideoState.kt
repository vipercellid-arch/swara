package com.swara.music.ui.player.video

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.utils.rememberEnumPreference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared inline Music Video mode state (BitChord-style):
 * plays the matched YouTube MV directly inside the rounded album cover box
 * with quality picker (Auto..144p) + Fullscreen button, falling back cleanly
 * to the album cover / animated canvas when no MV is found.
 */
object SwaraInlineVideoState {
    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun setEnabled(on: Boolean) {
        _enabled.value = on
    }

    fun toggle() {
        _enabled.value = !_enabled.value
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
    val inlineOn by SwaraInlineVideoState.enabled.collectAsState()
    if (!inlineOn || mediaId.isBlank()) return

    val haptics = rememberSwaraHaptics()
    var showQualityMenu by remember { mutableStateOf(false) }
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

    androidx.compose.runtime.LaunchedEffect(mediaId, lookup.searching, activeVideo) {
        if (!lookup.searching && activeVideo == null) {
            com.swara.music.ui.component.TopToaster.show("Musik ini tidak memiliki video")
            SwaraInlineVideoState.setEnabled(false)
        }
    }

    // When MV exists, render silent video synced to the audio player inside the cover frame.
    // When MV does not exist, leave transparent so album cover (or animated canvas) shines through.
    if (activeVideo != null) {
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (session.hasFrame) Color.Black else Color.Transparent),
        ) {
            YouTubeVideoSurface(
                session = session,
                isPlaying = isPlaying,
                fit = { 1f },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    if (showOverlayControls && activeVideo != null) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
        ) {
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
            Box {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .clickable {
                            haptics.play(SwaraHaptic.Tap)
                            showQualityMenu = true
                        }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = qualityBadge,
                        color = Color.White,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                    )
                }
                DropdownMenu(
                    expanded = showQualityMenu,
                    onDismissRequest = { showQualityMenu = false },
                ) {
                    val opts = listOf(
                        VideoQuality.AUTO to "Auto",
                        VideoQuality.Q1080 to "FullHD 1080p",
                        VideoQuality.Q720 to "HD 720p",
                        VideoQuality.Q480 to "480p",
                        VideoQuality.Q360 to "360p",
                        VideoQuality.Q240 to "240p",
                        VideoQuality.Q144 to "144p",
                    )
                    opts.forEach { (q, label) ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (q == videoQuality) "✓ $label" else label,
                                    fontFamily = InterFontFamily,
                                    fontWeight = if (q == videoQuality) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            onClick = {
                                haptics.play(SwaraHaptic.Select)
                                setVideoQuality(q)
                                showQualityMenu = false
                            },
                        )
                    }
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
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
