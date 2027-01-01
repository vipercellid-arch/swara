package com.swara.music.ui.screens.search

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.swara.music.recognition.AudioResampler
import com.swara.music.recognition.DecodedAudio
import com.swara.music.recognition.VibraSignature
import com.music.shazamkit.Shazam
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteOrder
import kotlin.math.sqrt

data class SoundRecognitionResult(
    val title: String,
    val artist: String,
    val coverUrl: String? = null,
    val album: String? = null,
    val youtubeVideoId: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
)

/**
 * Production-grade Swara Sound Search Engine powered by the verified
 * AudioRecord (44.1 kHz PCM16) -> AudioResampler -> VibraSignature -> ShazamKit pipeline,
 * with progressive checkpoints (3.6s, 6.4s, 9.5s) and live microphone RMS amplitude streaming.
 */
object SwaraSoundSearchEngine {
    private const val RECORD_SAMPLE_RATE = 44100
    private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
    private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
    private const val PREFS_NAME = "swara_sound_search_history"
    private const val KEY_HISTORY = "items_v1"

    fun loadHistory(context: Context): List<SoundRecognitionResult> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title", "").trim()
                    if (title.isBlank()) continue
                    add(
                        SoundRecognitionResult(
                            title = title,
                            artist = o.optString("artist", ""),
                            coverUrl = o.optString("coverUrl", "").ifBlank { null },
                            album = o.optString("album", "").ifBlank { null },
                            youtubeVideoId = o.optString("ytId", "").ifBlank { null },
                            timestampMs = o.optLong("ts", System.currentTimeMillis()),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveToHistory(context: Context, item: SoundRecognitionResult) {
        val current = loadHistory(context).toMutableList()
        current.removeAll {
            it.title.equals(item.title, ignoreCase = true) &&
                it.artist.equals(item.artist, ignoreCase = true)
        }
        current.add(0, item)
        val trimmed = current.take(25)
        val arr = JSONArray()
        trimmed.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("title", r.title)
                    put("artist", r.artist)
                    put("coverUrl", r.coverUrl.orEmpty())
                    put("album", r.album.orEmpty())
                    put("ytId", r.youtubeVideoId.orEmpty())
                    put("ts", r.timestampMs)
                },
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HISTORY, arr.toString())
            .apply()
    }

    fun removeFromHistory(context: Context, item: SoundRecognitionResult) {
        val current = loadHistory(context).filterNot {
            it.title == item.title && it.artist == item.artist && it.timestampMs == item.timestampMs
        }
        val arr = JSONArray()
        current.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("title", r.title)
                    put("artist", r.artist)
                    put("coverUrl", r.coverUrl.orEmpty())
                    put("album", r.album.orEmpty())
                    put("ytId", r.youtubeVideoId.orEmpty())
                    put("ts", r.timestampMs)
                },
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HISTORY, arr.toString())
            .apply()
    }

    fun clearHistory(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_HISTORY)
            .apply()
    }

    @SuppressLint("MissingPermission")
    suspend fun listenAndIdentify(
        maxSeconds: Int = 9,
        onAmplitude: (Float) -> Unit,
        onStatus: (String) -> Unit,
    ): SoundRecognitionResult? = withContext(Dispatchers.IO) {
        val minBuf = AudioRecord.getMinBufferSize(
            RECORD_SAMPLE_RATE,
            CHANNEL_CONFIG,
            AUDIO_FORMAT,
        ).coerceAtLeast(4096)

        val audioSources = intArrayOf(
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.DEFAULT,
        )

        var recorder: AudioRecord? = null
        for (src in audioSources) {
            val candidate = runCatching {
                AudioRecord(
                    src,
                    RECORD_SAMPLE_RATE,
                    CHANNEL_CONFIG,
                    AUDIO_FORMAT,
                    minBuf * 2,
                )
            }.getOrNull()
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                recorder = candidate
                break
            } else {
                runCatching { candidate?.release() }
            }
        }

        val activeRecorder = recorder ?: return@withContext null

        val bytesPerSecond = RECORD_SAMPLE_RATE * 2 // 16-bit mono = 2 bytes/sample
        val maxBytes = bytesPerSecond * maxSeconds
        val pcmBytes = ByteArrayOutputStream(maxBytes)
        val readChunk = ByteArray(4096)

        // Swara v2.4.0: Faster progressive checkpoints (2.2s, 4.5s, 7.2s) for snappier song recognition
        val checkpointsBytes = intArrayOf(
            (bytesPerSecond * 2.2f).toInt(),
            (bytesPerSecond * 4.5f).toInt(),
            (bytesPerSecond * 7.2f).toInt(),
        )
        var nextCheckpoint = 0

        try {
            activeRecorder.startRecording()
            onStatus("Mendengarkan musik di sekitar…")

            while (currentCoroutineContext().isActive && pcmBytes.size() < maxBytes) {
                val remaining = maxBytes - pcmBytes.size()
                val toRead = minOf(readChunk.size, remaining)
                val read = activeRecorder.read(readChunk, 0, toRead)
                if (read <= 0) continue

                pcmBytes.write(readChunk, 0, read)

                // Compute smooth normalized RMS amplitude [0f..1f] from little-endian 16-bit PCM
                var sumSq = 0.0
                val sampleCount = read / 2
                if (sampleCount > 0) {
                    var i = 0
                    while (i + 1 < read) {
                        val lo = readChunk[i].toInt() and 0xFF
                        val hi = readChunk[i + 1].toInt()
                        val sample = ((hi shl 8) or lo).toShort().toDouble() / 32768.0
                        sumSq += sample * sample
                        i += 2
                    }
                    val rms = sqrt(sumSq / sampleCount)
                    val normalized = (rms * 6.8).coerceIn(0.0, 1.0).toFloat()
                    onAmplitude(normalized)
                }

                if (nextCheckpoint < checkpointsBytes.size && pcmBytes.size() >= checkpointsBytes[nextCheckpoint]) {
                    nextCheckpoint++
                    onStatus(
                        when (nextCheckpoint) {
                            1 -> "Menganalisis sidik jari audio…"
                            2 -> "Mencocokkan lagu, tahan sebentar…"
                            else -> "Pencocokan terakhir…"
                        },
                    )
                    val snapshot = pcmBytes.toByteArray()
                    val match = recognizeRawPcm(snapshot)
                    if (match != null) {
                        return@withContext match
                    }
                    if (nextCheckpoint < checkpointsBytes.size) {
                        onStatus("Terus mendengarkan… dekatkan ke sumber suara")
                    }
                }
            }

            if (pcmBytes.size() >= bytesPerSecond * 2) {
                onStatus("Menyelesaikan pencocokan…")
                return@withContext recognizeRawPcm(pcmBytes.toByteArray())
            }
            null
        } finally {
            runCatching { activeRecorder.stop() }
            runCatching { activeRecorder.release() }
            onAmplitude(0f)
        }
    }

    private suspend fun recognizeRawPcm(rawPcm44k: ByteArray): SoundRecognitionResult? {
        if (rawPcm44k.size < 4096 || ByteOrder.nativeOrder() != ByteOrder.LITTLE_ENDIAN) return null
        val alignedSize = rawPcm44k.size and 1.inv()
        val data = if (alignedSize == rawPcm44k.size) rawPcm44k else rawPcm44k.copyOf(alignedSize)

        val decoded = DecodedAudio(
            data = data,
            channelCount = 1,
            sampleRate = RECORD_SAMPLE_RATE,
            pcmEncoding = AUDIO_FORMAT,
        )

        val resampled = AudioResampler.resample(decoded, VibraSignature.REQUIRED_SAMPLE_RATE).getOrNull()
            ?: return null
        if (resampled.data.size < 2048 || resampled.data.size % 2 != 0) return null

        val signature = runCatching { VibraSignature.fromI16(resampled.data) }.getOrNull()
            ?: return null
        val sampleDurationMs = (resampled.data.size / 2L) * 1000L / VibraSignature.REQUIRED_SAMPLE_RATE

        val recognized = Shazam.recognize(signature, sampleDurationMs).getOrNull() ?: return null
        val title = recognized.title.trim()
        if (title.isBlank()) return null

        return SoundRecognitionResult(
            title = title,
            artist = recognized.artist.trim(),
            coverUrl = recognized.coverArtHqUrl?.ifBlank { null }
                ?: recognized.coverArtUrl?.ifBlank { null },
            album = recognized.album?.ifBlank { null },
            youtubeVideoId = recognized.youtubeVideoId?.ifBlank { null },
        )
    }
}
