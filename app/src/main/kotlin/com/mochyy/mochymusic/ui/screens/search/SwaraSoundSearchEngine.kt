package com.mochyy.mochymusic.ui.screens.search

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.CRC32
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class SoundRecognitionResult(
    val title: String,
    val artist: String,
    val coverUrl: String? = null,
    val album: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
)

/**
 * Pure-Kotlin Shazam-compatible Acoustic Fingerprinting Engine (16 kHz Mono PCM -> 2048-pt FFT ->
 * multi-band spectral peak constellation -> Shazam binary signature -> public discovery endpoint)
 * + local recognition history storage. Zero paid API keys required.
 */
object SwaraSoundSearchEngine {
    private const val SAMPLE_RATE = 16000
    private const val FFT_SIZE = 2048
    private const val HOP_SIZE = 128
    private const val PREFS_NAME = "swara_sound_search_history"
    private const val KEY_HISTORY = "items_v1"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val hanningWindow: DoubleArray by lazy {
        DoubleArray(FFT_SIZE) { i ->
            0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))
        }
    }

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

    /**
     * Records up to [maxSeconds] of 16 kHz mono PCM from the microphone, streaming normalized
     * amplitude [0f..1f] to [onAmplitude] and status text to [onStatus], and performs progressive
     * recognition checks at 3.5s, 6.5s, and 10.0s for fast detection.
     */
    @SuppressLint("MissingPermission")
    suspend fun listenAndIdentify(
        maxSeconds: Int = 11,
        onAmplitude: (Float) -> Unit,
        onStatus: (String) -> Unit,
    ): SoundRecognitionResult? = withContext(Dispatchers.IO) {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2,
            )
        }.getOrNull() ?: runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2,
            )
        }.getOrNull()

        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder?.release() }
            return@withContext null
        }

        val maxSamples = SAMPLE_RATE * maxSeconds
        val pcmBuffer = ShortArray(maxSamples)
        var collected = 0
        val readChunk = ShortArray(1024)
        val checkpoints = listOf(
            (SAMPLE_RATE * 3.5f).toInt(),
            (SAMPLE_RATE * 6.8f).toInt(),
            (SAMPLE_RATE * 10.2f).toInt(),
        )
        var nextCheckpointIdx = 0

        try {
            recorder.startRecording()
            onStatus("Mendengarkan musik di sekitar…")
            while (currentCoroutineContext().isActive && collected < maxSamples) {
                val read = recorder.read(readChunk, 0, min(readChunk.size, maxSamples - collected))
                if (read <= 0) continue
                System.arraycopy(readChunk, 0, pcmBuffer, collected, read)
                collected += read

                // Compute smooth normalized RMS amplitude [0..1]
                var sumSq = 0.0
                for (i in 0 until read) {
                    val v = readChunk[i].toDouble() / 32768.0
                    sumSq += v * v
                }
                val rms = sqrt(sumSq / read)
                val normalized = ((rms * 6.5).coerceIn(0.0, 1.0)).toFloat()
                onAmplitude(normalized)

                if (nextCheckpointIdx < checkpoints.size && collected >= checkpoints[nextCheckpointIdx]) {
                    nextCheckpointIdx++
                    onStatus(
                        when (nextCheckpointIdx) {
                            1 -> "Menganalisis sidik jari audio…"
                            2 -> "Mencocokkan lagu, tahan sebentar…"
                            else -> "Pencocokan terakhir…"
                        },
                    )
                    val slice = pcmBuffer.copyOf(collected)
                    val match = runCatching { identifyPcm(slice) }.getOrNull()
                    if (match != null) {
                        return@withContext match
                    }
                    if (nextCheckpointIdx < checkpoints.size) {
                        onStatus("Terus mendengarkan… dekatkan ke sumber suara")
                    }
                }
            }
            if (collected >= SAMPLE_RATE * 2) {
                val slice = pcmBuffer.copyOf(collected)
                return@withContext runCatching { identifyPcm(slice) }.getOrNull()
            }
            null
        } finally {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
            onAmplitude(0f)
        }
    }

    private fun identifyPcm(samples: ShortArray): SoundRecognitionResult? {
        val signatureUri = buildShazamSignatureUri(samples) ?: return null
        val durationMs = (samples.size * 1000L) / SAMPLE_RATE
        val uuid1 = UUID.randomUUID().toString().uppercase(Locale.US)
        val uuid2 = UUID.randomUUID().toString().uppercase(Locale.US)
        val url = "https://amp.shazam.com/discovery/v5/en-US/ID/android/-/tag/$uuid1/$uuid2" +
            "?sync=true&webv3=true&sampling=true&connected=&shazamapiversion=v3&sharehub=true&hubv5minorversion=v5.1&hidelb=true&video=v3"

        val bodyJson = JSONObject().apply {
            put(
                "geolocation",
                JSONObject().apply {
                    put("altitude", 100)
                    put("latitude", -3.6554)
                    put("longitude", 128.1908)
                },
            )
            put(
                "signature",
                JSONObject().apply {
                    put("samplems", durationMs)
                    put("timestamp", System.currentTimeMillis())
                    put("uri", signatureUri)
                },
            )
            put("timestamp", System.currentTimeMillis())
            put("timezone", "Asia/Jayapura")
        }

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Dalvik/2.1.0 (Linux; U; Android 14; Pixel 8 Build/AP1A.240405.002)")
            .header("Content-Language", "en_US")
            .header("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val raw = resp.body?.string() ?: return null
            val root = JSONObject(raw)
            val track = root.optJSONObject("track") ?: return null
            val title = track.optString("title", "").trim()
            val artist = track.optString("subtitle", "").trim()
            if (title.isBlank()) return null

            val images = track.optJSONObject("images")
            val coverUrl = images?.optString("coverarthq", "")?.ifBlank { null }
                ?: images?.optString("coverart", "")?.ifBlank { null }
                ?: images?.optString("background", "")?.ifBlank { null }

            var album: String? = null
            val sections = track.optJSONArray("sections")
            if (sections != null) {
                for (i in 0 until sections.length()) {
                    val sec = sections.optJSONObject(i) ?: continue
                    val meta = sec.optJSONArray("metadata") ?: continue
                    for (j in 0 until meta.length()) {
                        val m = meta.optJSONObject(j) ?: continue
                        if (m.optString("title").equals("Album", ignoreCase = true)) {
                            album = m.optString("text", "").ifBlank { null }
                        }
                    }
                }
            }

            return SoundRecognitionResult(
                title = title,
                artist = artist,
                coverUrl = coverUrl,
                album = album,
            )
        }
    }

    // ---- Shazam-compatible Acoustic Fingerprint Signature Generator ----

    private data class FreqPeak(val fftPass: Int, val magnitude: Int, val bin: Int)

    private fun buildShazamSignatureUri(samples: ShortArray): String? {
        if (samples.size < FFT_SIZE + HOP_SIZE * 4) return null

        val ringBuf = DoubleArray(FFT_SIZE)
        var ringPos = 0
        val fftRe = DoubleArray(FFT_SIZE)
        val fftIm = DoubleArray(FFT_SIZE)

        val spreadHistory = ArrayList<DoubleArray>()
        val fftHistory = ArrayList<DoubleArray>()

        // Band 0..3 correspond to Shazam frequency bands:
        // 0: 250-520 Hz (bins 32..66), 1: 520-1450 Hz (bins 67..185),
        // 2: 1450-3500 Hz (bins 186..448), 3: 3500-5500 Hz (bins 449..704)
        val peaksByBand = Array(4) { ArrayList<FreqPeak>() }
        val bandRanges = arrayOf(32..66, 67..185, 186..448, 449..704)

        var idx = 0
        while (idx + HOP_SIZE <= samples.size) {
            for (k in 0 until HOP_SIZE) {
                ringBuf[ringPos] = samples[idx + k].toDouble()
                ringPos = (ringPos + 1) and (FFT_SIZE - 1)
            }
            idx += HOP_SIZE

            // Windowed FFT input
            for (i in 0 until FFT_SIZE) {
                val sampleIdx = (ringPos + i) and (FFT_SIZE - 1)
                fftRe[i] = ringBuf[sampleIdx] * hanningWindow[i]
                fftIm[i] = 0.0
            }
            fftInPlace(fftRe, fftIm)

            val half = FFT_SIZE / 2 + 1
            val magSq = DoubleArray(half)
            for (b in 0 until half) {
                val m = (fftRe[b] * fftRe[b] + fftIm[b] * fftIm[b]) / (1 shl 17)
                magSq[b] = if (m < 1e-10) 1e-10 else m
            }
            fftHistory.add(magSq)

            // Spectral spreading across neighboring bins & recent frames
            val spread = magSq.copyOf()
            for (b in 2 until half - 2) {
                spread[b] = max(spread[b], max(magSq[b - 1], magSq[b + 1]))
            }
            spreadHistory.add(spread)
            val passNum = fftHistory.size - 1

            // Keep spreading over past frames
            for (offset in intArrayOf(-2, -4, -7)) {
                val pIdx = passNum + offset
                if (pIdx >= 0) {
                    val prev = spreadHistory[pIdx]
                    for (b in 0 until half) {
                        if (spread[b] > prev[b]) prev[b] = spread[b]
                    }
                }
            }

            // Detect local peaks 46 frames behind current frontier
            if (passNum >= 46) {
                val targetPass = passNum - 46
                val targetFft = fftHistory[targetPass]
                val refSpread = spreadHistory[max(0, targetPass - 3)]

                for (bandIdx in bandRanges.indices) {
                    val range = bandRanges[bandIdx]
                    var bestBin = -1
                    var bestVal = 0.0
                    for (bin in range) {
                        if (bin <= 2 || bin >= half - 2) continue
                        val v = targetFft[bin]
                        if (v > 1.0 / 64.0 &&
                            v > targetFft[bin - 1] &&
                            v > targetFft[bin + 1] &&
                            v > refSpread[bin]
                        ) {
                            if (v > bestVal) {
                                bestVal = v
                                bestBin = bin
                            }
                        }
                    }
                    if (bestBin > 0) {
                        val peakMag = (ln(max(1.0 / 64.0, bestVal)) * 1477.3 + 6144.0).toInt().coerceIn(0, 65535)
                        val peakBin = (bestBin * 64).coerceIn(0, 65535)
                        peaksByBand[bandIdx].add(FreqPeak(targetPass, peakMag, peakBin))
                    }
                }
            }
        }

        val totalPeaks = peaksByBand.sumOf { it.size }
        if (totalPeaks < 8) return null

        // Encode frequency bands payload
        val contentsOut = ByteArrayOutputStream()
        for (bandIdx in 0 until 4) {
            val list = peaksByBand[bandIdx]
            if (list.isEmpty()) continue
            val bandBuf = ByteArrayOutputStream()
            var lastPass = 0
            for (pk in list) {
                val delta = pk.fftPass - lastPass
                if (delta < 0) continue
                if (delta >= 255) {
                    bandBuf.write(0xFF)
                    bandBuf.write(intToLeBytes(pk.fftPass))
                } else {
                    bandBuf.write(delta and 0xFF)
                }
                bandBuf.write(shortToLeBytes(pk.magnitude))
                bandBuf.write(shortToLeBytes(pk.bin))
                lastPass = pk.fftPass
            }
            val bandBytes = bandBuf.toByteArray()
            contentsOut.write(intToLeBytes(0x60030040 + bandIdx))
            contentsOut.write(intToLeBytes(bandBytes.size))
            contentsOut.write(bandBytes)
            val pad = (4 - (bandBytes.size % 4)) % 4
            for (p in 0 until pad) contentsOut.write(0)
        }
        val contentsBytes = contentsOut.toByteArray()

        // 48-byte Shazam Signature Header
        val header = ByteBuffer.allocate(48).order(ByteOrder.LITTLE_ENDIAN)
        header.putInt(0xCAFE2580.toInt()) // magic1
        header.putInt(0)                  // crc32 placeholder
        header.putInt(contentsBytes.size + 48 - 48) // sizeMinusHeader (filled below)
        header.putInt(0x94119C00.toInt()) // magic2
        header.putInt(0)
        header.putInt(0)
        header.putInt(0)
        header.putInt((3 shl 27))         // sampleRateId = 3 (16 kHz)
        header.putInt(0)
        header.putInt(0)
        header.putInt((samples.size + (SAMPLE_RATE * 0.24).toInt())) // numberSamples
        header.putInt((15 shl 19) or 0x40000)

        val full = ByteArray(48 + contentsBytes.size)
        val hdrArr = header.array()
        // sizeMinusHeader = total - 48 + 40? In SongRec: size_minus_header = contents.size + 8 (from byte 8)
        val sizeMinusHeader = contentsBytes.size + 40
        ByteBuffer.wrap(hdrArr, 8, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(sizeMinusHeader)
        System.arraycopy(hdrArr, 0, full, 0, 48)
        System.arraycopy(contentsBytes, 0, full, 48, contentsBytes.size)

        val crc = CRC32()
        crc.update(full, 8, full.size - 8)
        ByteBuffer.wrap(full, 4, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(crc.value.toInt())

        val b64 = Base64.encodeToString(full, Base64.NO_WRAP)
        return "data:audio/vnd.shazam.sig;base64,$b64"
    }

    private fun intToLeBytes(v: Int): ByteArray = byteArrayOf(
        (v and 0xFF).toByte(),
        ((v ushr 8) and 0xFF).toByte(),
        ((v ushr 16) and 0xFF).toByte(),
        ((v ushr 24) and 0xFF).toByte(),
    )

    private fun shortToLeBytes(v: Int): ByteArray = byteArrayOf(
        (v and 0xFF).toByte(),
        ((v ushr 8) and 0xFF).toByte(),
    )

    private fun fftInPlace(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenRe = cos(ang)
            val wLenIm = sin(ang)
            var i = 0
            while (i < n) {
                var wRe = 1.0
                var wIm = 0.0
                val half = len shr 1
                for (k in 0 until half) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + half] * wRe - im[i + k + half] * wIm
                    val vIm = re[i + k + half] * wIm + im[i + k + half] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + half] = uRe - vRe
                    im[i + k + half] = uIm - vIm
                    val nextRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextRe
                }
                i += len
            }
            len = len shl 1
        }
    }
}
