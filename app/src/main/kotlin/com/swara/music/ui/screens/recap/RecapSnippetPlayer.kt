// RecapSnippetPlayer.kt
//
// Dual-deck pre-buffered snippet player for Swara Wrap (adapted from BitChord YearClipPlayer).
// Pre-resolves and buffers the opening track to STATE_READY at its chorus offset during the
// brief loading screen so Slide 1 starts playing instantaneously with zero network/buffer lag,
// and primes upcoming slide tracks in the background for seamless crossfades.

package com.swara.music.ui.screens.recap

import android.content.Context
import android.net.ConnectivityManager
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.swara.music.constants.AudioQuality
import com.swara.music.utils.YTPlayerUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

internal class RecapSnippetPlayer(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private data class ResolvedClip(
        val streamUrl: String,
        val streamHeaders: Map<String, String>,
    )

    private val clipCache = ConcurrentHashMap<String, ResolvedClip>()

    private var activePlayer: ExoPlayer? = null
    private var playingId: String? = null

    private var primedPlayer: ExoPlayer? = null
    private var primedId: String? = null
    private var primeJob: Job? = null

    private var playJob: Job? = null
    private var muteJob: Job? = null
    private var isMuted = false
    private var isHeld = false
    private var released = false

    private suspend fun resolveClip(songId: String): ResolvedClip? {
        clipCache[songId]?.let { return it }
        val resolved = withContext(Dispatchers.IO) {
            runCatching {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                YTPlayerUtils.playerResponseForPlayback(
                    songId,
                    audioQuality = AudioQuality.AUTO,
                    connectivityManager = cm,
                ).getOrNull()
            }.getOrNull()
        } ?: return null
        return ResolvedClip(
            streamUrl = resolved.streamUrl,
            streamHeaders = resolved.streamHeaders,
        ).also { clipCache[songId] = it }
    }

    private fun buildExoPlayer(clip: ResolvedClip): ExoPlayer {
        val http = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(clip.streamHeaders)
            .setAllowCrossProtocolRedirects(true)
        clip.streamHeaders["User-Agent"]?.let { http.setUserAgent(it) }
        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(http))
            .build()
            .apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    false,
                )
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                setMediaItem(MediaItem.fromUri(clip.streamUrl))
                prepare()
                playWhenReady = false
            }
    }

    private val chorusStartCache = java.util.concurrent.ConcurrentHashMap<String, Long>()

    private suspend fun resolveBestPartStartMs(songId: String, durMs: Long): Long {
        chorusStartCache[songId]?.let { return it }
        val analyzed = runCatching {
            withTimeoutOrNull(1_800L) {
                com.swara.music.ui.player.SwaraBestPartEngine.analyze(songId, null, durMs)
            }
        }.getOrNull()
        val best = analyzed?.primaryStartMs()?.takeIf { it in 8_000L..(durMs - 10_000L).coerceAtLeast(8_000L) }
        val fallback = when {
            durMs >= 120_000L -> (durMs * 0.32).toLong().coerceIn(42_000L, 75_000L)
            durMs >= 30_000L -> (durMs * 0.25).toLong().coerceIn(10_000L, 38_000L)
            else -> 0L
        }
        return (best ?: fallback).also { if (it > 0L) chorusStartCache[songId] = it }
    }

    private suspend fun seekToChorus(exo: ExoPlayer, songId: String? = null) {
        val durMs = exo.duration.takeIf { it > 0L } ?: 0L
        val reffMs = if (!songId.isNullOrBlank() && durMs > 15_000L) {
            resolveBestPartStartMs(songId, durMs)
        } else {
            when {
                durMs >= 120_000L -> (durMs * 0.32).toLong().coerceIn(42_000L, 75_000L)
                durMs >= 30_000L -> (durMs * 0.25).toLong().coerceIn(10_000L, 38_000L)
                else -> 0L
            }
        }
        if (reffMs > 0L) {
            exo.seekTo(reffMs)
        }
    }

    /**
     * Resolves stream metadata concurrently for up to 3 candidate tracks and pre-buffers the first
     * playable track into [primedPlayer] sought to its chorus before Slide 1 opens.
     */
    suspend fun preload(songIds: List<String>, maxWaitMs: Long = 6_000L) {
        if (released) return
        val unique = songIds.filter { it.isNotBlank() }.distinct().take(10)
        if (unique.isEmpty()) return

        // Priority 1: resolve and fully buffer the opening track (including post-seek STATE_READY)
        // BEFORE launching background resolves for remaining slides so bandwidth isn't contended.
        val firstId = unique.first()
        withTimeoutOrNull(maxWaitMs) {
            val firstClip = resolveClip(firstId) ?: return@withTimeoutOrNull
            if (released) return@withTimeoutOrNull

            // Kick off remaining tracks in background now that primary clip URL is resolved
            val rest = unique.drop(1)
            if (rest.isNotEmpty()) {
                scope.launch {
                    coroutineScope {
                        rest.map { id -> async { resolveClip(id) } }.awaitAll()
                    }
                }
            }

            withContext(Dispatchers.Main) {
                if (released) return@withContext
                primedPlayer?.let { runCatching { it.release() } }
                val exo = buildExoPlayer(firstClip)
                primedPlayer = exo
                primedId = firstId
                while (!released && exo.playbackState != Player.STATE_READY && exo.playbackState != Player.STATE_ENDED) {
                    delay(20L)
                }
                if (!released && exo.playbackState == Player.STATE_READY) {
                    seekToChorus(exo, firstId)
                    // Wait for ExoPlayer to finish buffering at the chorus offset so Frame 1 is instant
                    delay(24L)
                    while (!released && exo.playbackState != Player.STATE_READY && exo.playbackState != Player.STATE_ENDED) {
                        delay(20L)
                    }
                    delay(40L)
                }
            }
        }
    }

    /** Pre-buffers [nextSongId] silently in the standby deck so slide transitions have zero lag. */
    fun primeNext(nextSongId: String?) {
        if (released || nextSongId.isNullOrBlank()) return
        if (nextSongId == playingId || nextSongId == primedId) return
        primeJob?.cancel()
        primeJob = scope.launch {
            val clip = resolveClip(nextSongId) ?: return@launch
            if (released || nextSongId == playingId) return@launch
            primedPlayer?.let { runCatching { it.release() } }
            primedPlayer = null
            primedId = null
            val exo = buildExoPlayer(clip)
            primedPlayer = exo
            primedId = nextSongId
            val ready = withTimeoutOrNull(4_500L) {
                while (!released && exo.playbackState != Player.STATE_READY && exo.playbackState != Player.STATE_ENDED) {
                    delay(30L)
                }
                exo.playbackState == Player.STATE_READY
            } ?: false
            if (ready && !released && primedPlayer === exo) {
                seekToChorus(exo, nextSongId)
            }
        }
    }

    /** Starts [songId] immediately from primed standby deck if ready, or resolves & crossfades smoothly. */
    fun play(songId: String, fadeInMs: Long = 450L) {
        if (released || songId.isBlank()) return
        val existing = activePlayer
        if (songId == playingId && existing != null &&
            existing.playbackState != Player.STATE_IDLE &&
            existing.playbackState != Player.STATE_ENDED
        ) {
            existing.playWhenReady = !isHeld
            if (!isMuted) {
                scope.launch { fade(existing, to = 1f, durationMs = 220L) }
            }
            return
        }

        playingId = songId
        playJob?.cancel()
        val previous = activePlayer
        activePlayer = null
        previous?.let { retire(it, 380L) }

        // Fast-path: already pre-buffered in standby deck!
        val standby = primedPlayer
        if (standby != null && primedId == songId) {
            primedPlayer = null
            primedId = null
            primeJob?.cancel()
            activePlayer = standby
            playJob = scope.launch {
                val ready = if (standby.playbackState == Player.STATE_READY) {
                    true
                } else {
                    withTimeoutOrNull(3_500L) {
                        while (!released && standby.playbackState != Player.STATE_READY && standby.playbackState != Player.STATE_ENDED) {
                            delay(24L)
                        }
                        standby.playbackState == Player.STATE_READY
                    } ?: false
                }
                if (!ready || released || playingId != songId) {
                    runCatching { standby.release() }
                    if (activePlayer === standby) activePlayer = null
                    return@launch
                }
                if (standby.currentPosition < 500L) {
                    seekToChorus(standby, songId)
                }
                standby.volume = 0f
                standby.playWhenReady = !isHeld
                if (!isMuted) {
                    fade(standby, to = 1f, durationMs = fadeInMs)
                }
            }
            return
        }

        playJob = scope.launch {
            val clip = resolveClip(songId) ?: run {
                if (playingId == songId) playingId = null
                return@launch
            }
            if (released || playingId != songId) return@launch
            val exo = buildExoPlayer(clip)
            activePlayer = exo
            val ready = withTimeoutOrNull(5_500L) {
                while (!released && exo.playbackState != Player.STATE_READY && exo.playbackState != Player.STATE_ENDED) {
                    delay(30L)
                }
                exo.playbackState == Player.STATE_READY
            } ?: false
            if (!ready || released || playingId != songId) {
                if (!ready && playingId == songId) playingId = null
                runCatching { exo.release() }
                if (activePlayer === exo) activePlayer = null
                return@launch
            }
            seekToChorus(exo, songId)
            exo.playWhenReady = !isHeld
            withTimeoutOrNull(2_000L) {
                while (!released && !isHeld && !exo.isPlaying) delay(24L)
            }
            if (!released && playingId == songId && !isMuted) {
                fade(exo, to = 1f, durationMs = fadeInMs)
            }
        }
    }

    /** Instantaneous hold-to-pause / Share-sheet pause without losing buffer or position. */
    fun setHeld(paused: Boolean) {
        if (released || isHeld == paused) return
        isHeld = paused
        activePlayer?.playWhenReady = !paused
    }

    /** Smooth mute/unmute ramp without tearing down the buffered stream. */
    fun setMuted(muted: Boolean) {
        if (released || isMuted == muted) return
        isMuted = muted
        val p = activePlayer ?: return
        muteJob?.cancel()
        muteJob = scope.launch {
            fade(p, to = if (muted) 0f else 1f, durationMs = 180L)
        }
    }

    /** Fades whatever is playing out and lets it go. */
    fun stop(fadeOutMs: Long = 650L) {
        playingId = null
        playJob?.cancel()
        val current = activePlayer ?: return
        activePlayer = null
        retire(current, fadeOutMs)
    }

    private fun retire(p: ExoPlayer, fadeOutMs: Long) {
        scope.launch {
            try {
                fade(p, to = 0f, durationMs = fadeOutMs)
            } finally {
                runCatching { p.release() }
            }
        }
    }

    fun release() {
        released = true
        playJob?.cancel()
        primeJob?.cancel()
        muteJob?.cancel()
        runCatching { activePlayer?.release() }
        runCatching { primedPlayer?.release() }
        activePlayer = null
        primedPlayer = null
        primedId = null
        playingId = null
    }

    private suspend fun fade(p: ExoPlayer, to: Float, durationMs: Long) {
        val from = runCatching { p.volume }.getOrDefault(0f)
        val steps = (durationMs / 16L).coerceAtLeast(1L)
        for (i in 1..steps) {
            if (released) return
            val t = i.toFloat() / steps
            val eased = if (to > from) t * t else 1f - (1f - t) * (1f - t)
            runCatching { p.volume = from + (to - from) * eased }
            delay(16L)
        }
        if (!released) {
            runCatching { p.volume = to }
        }
    }
}
