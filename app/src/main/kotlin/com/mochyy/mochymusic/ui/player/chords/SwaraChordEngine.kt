package com.mochyy.mochymusic.ui.player.chords

import android.content.Context
import android.media.audiofx.Visualizer
import androidx.datastore.preferences.core.booleanPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.File
import java.net.URLEncoder
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Preference key controlling visibility of the Chord feature across Swara Player & Lyrics.
 * Default is FALSE (only appears when explicitly enabled by the user in Settings > Now Playing).
 */
val ShowChordsFeatureKey = booleanPreferencesKey("swara_show_chords")

enum class ChordInstrument(val label: String) {
    GUITAR("Gitar"),
    UKULELE("Ukulele"),
    PIANO("Piano"),
}

data class LiveChordSnapshot(
    val currentChord: String = "—",
    val keyEstimate: String = "Mendeteksi…",
    val confidence: Float = 0f,
    val recentChords: List<String> = emptyList(),
    val chromaBins: FloatArray = FloatArray(12),
    val visualizerActive: Boolean = false,
)

data class ChordSheetLine(
    val isChordLine: Boolean,
    val text: String,
    val chords: List<String> = emptyList(),
)

data class SongChordSheet(
    val title: String,
    val artist: String,
    val source: String,
    val detectedKey: String,
    val lines: List<ChordSheetLine>,
    val uniqueChords: List<String>,
)

data class ChordDiagramData(
    val name: String,
    val guitarFrets: IntArray,    // 6 strings E A D G B e (-1 = mute, 0 = open, >0 = fret)
    val ukuleleFrets: IntArray,   // 4 strings G C E A
    val pianoSemitones: List<Int>, // 0..11 pitch classes (C=0..B=11)
)

/**
 * Music theory engine: Chord parser, semitone transposer (-6..+6), Capo helper,
 * and fingerings for Guitar (6 strings), Ukulele (4 strings), and Piano keys.
 */
object SwaraChordTheory {
    val NOTES_SHARP = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val FLAT_TO_SHARP = mapOf(
        "Db" to "C#", "Eb" to "D#", "Gb" to "F#", "Ab" to "G#", "Bb" to "A#",
        "Cb" to "B", "Fb" to "E",
    )

    val CHORD_TOKEN_REGEX = Regex(
        """(?<![A-Za-z0-9#b])([A-G](?:#|b)?(?:maj7|maj9|min7|min|m7|m9|m6|m|7|9|6|sus4|sus2|dim7|dim|aug|add9|5)?(?:/[A-G](?:#|b)?)?)(?![A-Za-z0-9#b])""",
    )

    fun noteToIndex(note: String): Int {
        val norm = FLAT_TO_SHARP[note] ?: note
        return NOTES_SHARP.indexOf(norm)
    }

    fun transposeNote(note: String, semitones: Int): String {
        val idx = noteToIndex(note)
        if (idx < 0) return note
        val next = ((idx + semitones) % 12 + 12) % 12
        return NOTES_SHARP[next]
    }

    fun transposeChord(chord: String, semitones: Int): String {
        if (semitones == 0) return chord
        val parts = chord.split("/")
        val main = parts[0]
        val m = Regex("""^([A-G](?:#|b)?)(.*)$""").matchEntire(main) ?: return chord
        val root = transposeNote(m.groupValues[1], semitones)
        val suffix = m.groupValues[2]
        return if (parts.size == 2) {
            "$root$suffix/${transposeNote(parts[1], semitones)}"
        } else {
            "$root$suffix"
        }
    }

    fun transposeLine(line: String, semitones: Int): String {
        if (semitones == 0) return line
        return CHORD_TOKEN_REGEX.replace(line) { mr ->
            transposeChord(mr.value, semitones)
        }
    }

    fun capoHint(semitones: Int): String = when {
        semitones == 0 -> "Nada Asli (Tanpa Capo)"
        semitones < 0 -> "Capo Fret ${-semitones} (bentuk lebih mudah)"
        else -> "Transpose +$semitones semitone"
    }

    fun isLikelyChordLine(rawLine: String): Boolean {
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty() || trimmed.length > 110) return false
        if (trimmed.startsWith("[") && trimmed.endsWith("]")) return false
        val tokens = trimmed.split(Regex("""\s+""")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return false
        val chordCount = tokens.count { tok ->
            val clean = tok.trim('(', ')', '|', '-', '.', ',')
            clean.isNotEmpty() && CHORD_TOKEN_REGEX.matches(clean)
        }
        return chordCount > 0 && chordCount.toFloat() / tokens.size >= 0.65f
    }

    fun extractChordsFromLine(rawLine: String): List<String> {
        return CHORD_TOKEN_REGEX.findAll(rawLine).map { it.value }.toList()
    }

    fun getDiagram(chordName: String): ChordDiagramData {
        val clean = chordName.substringBefore("/").trim()
        val m = Regex("""^([A-G](?:#|b)?)(.*)$""").matchEntire(clean)
        val rootStr = m?.groupValues?.get(1) ?: "C"
        val suffix = m?.groupValues?.get(2) ?: ""
        val rootIdx = noteToIndex(rootStr).coerceAtLeast(0)

        val intervals = when {
            suffix.startsWith("maj7") -> listOf(0, 4, 7, 11)
            suffix.startsWith("m7") || suffix.startsWith("min7") -> listOf(0, 3, 7, 10)
            suffix.startsWith("m") && !suffix.startsWith("maj") -> listOf(0, 3, 7)
            suffix.startsWith("7") -> listOf(0, 4, 7, 10)
            suffix.startsWith("sus4") -> listOf(0, 5, 7)
            suffix.startsWith("sus2") -> listOf(0, 2, 7)
            suffix.startsWith("dim") -> listOf(0, 3, 6)
            suffix.startsWith("aug") -> listOf(0, 4, 8)
            else -> listOf(0, 4, 7)
        }
        val pianoKeys = intervals.map { (rootIdx + it) % 12 }

        val normRoot = NOTES_SHARP[rootIdx]
        val key = "$normRoot$suffix"
        val guitarMap = mapOf(
            "C" to intArrayOf(-1, 3, 2, 0, 1, 0),
            "Cm" to intArrayOf(-1, 3, 5, 5, 4, 3),
            "C7" to intArrayOf(-1, 3, 2, 3, 1, 0),
            "Cmaj7" to intArrayOf(-1, 3, 2, 0, 0, 0),
            "D" to intArrayOf(-1, -1, 0, 2, 3, 2),
            "Dm" to intArrayOf(-1, -1, 0, 2, 3, 1),
            "D7" to intArrayOf(-1, -1, 0, 2, 1, 2),
            "Dm7" to intArrayOf(-1, -1, 0, 2, 1, 1),
            "E" to intArrayOf(0, 2, 2, 1, 0, 0),
            "Em" to intArrayOf(0, 2, 2, 0, 0, 0),
            "E7" to intArrayOf(0, 2, 0, 1, 0, 0),
            "Em7" to intArrayOf(0, 2, 0, 0, 0, 0),
            "F" to intArrayOf(1, 3, 3, 2, 1, 1),
            "Fm" to intArrayOf(1, 3, 3, 1, 1, 1),
            "Fmaj7" to intArrayOf(-1, -1, 3, 2, 1, 0),
            "G" to intArrayOf(3, 2, 0, 0, 0, 3),
            "Gm" to intArrayOf(3, 5, 5, 3, 3, 3),
            "G7" to intArrayOf(3, 2, 0, 0, 0, 1),
            "A" to intArrayOf(-1, 0, 2, 2, 2, 0),
            "Am" to intArrayOf(-1, 0, 2, 2, 1, 0),
            "A7" to intArrayOf(-1, 0, 2, 0, 2, 0),
            "Am7" to intArrayOf(-1, 0, 2, 0, 1, 0),
            "B" to intArrayOf(-1, 2, 4, 4, 4, 2),
            "Bm" to intArrayOf(-1, 2, 4, 4, 3, 2),
            "B7" to intArrayOf(-1, 2, 1, 2, 0, 2),
            "F#m" to intArrayOf(2, 4, 4, 2, 2, 2),
            "C#m" to intArrayOf(-1, 4, 6, 6, 5, 4),
            "G#m" to intArrayOf(4, 6, 6, 4, 4, 4),
            "A#" to intArrayOf(-1, 1, 3, 3, 3, 1),
        )
        val guitar = guitarMap[key] ?: run {
            val fret = ((rootIdx - 4) + 12) % 12
            val f = if (fret == 0) 12 else fret
            if (suffix.startsWith("m") && !suffix.startsWith("maj")) {
                intArrayOf(f, f + 2, f + 2, f, f, f)
            } else if (suffix.startsWith("7")) {
                intArrayOf(f, f + 2, f, f + 1, f, f)
            } else {
                intArrayOf(f, f + 2, f + 2, f + 1, f, f)
            }
        }

        val ukeMap = mapOf(
            "C" to intArrayOf(0, 0, 0, 3),
            "Cm" to intArrayOf(0, 3, 3, 3),
            "C7" to intArrayOf(0, 0, 0, 1),
            "D" to intArrayOf(2, 2, 2, 0),
            "Dm" to intArrayOf(2, 2, 1, 0),
            "D7" to intArrayOf(2, 2, 2, 3),
            "E" to intArrayOf(4, 4, 4, 2),
            "Em" to intArrayOf(0, 4, 3, 2),
            "F" to intArrayOf(2, 0, 1, 0),
            "Fm" to intArrayOf(1, 0, 1, 3),
            "G" to intArrayOf(0, 2, 3, 2),
            "Gm" to intArrayOf(0, 2, 3, 1),
            "G7" to intArrayOf(0, 2, 1, 2),
            "A" to intArrayOf(2, 1, 0, 0),
            "Am" to intArrayOf(2, 0, 0, 0),
            "A7" to intArrayOf(0, 1, 0, 0),
            "B" to intArrayOf(4, 3, 2, 2),
            "Bm" to intArrayOf(4, 2, 2, 2),
            "F#m" to intArrayOf(2, 1, 2, 0),
        )
        val uke = ukeMap[key] ?: run {
            val f = rootIdx.coerceIn(1, 9)
            if (suffix.startsWith("m") && !suffix.startsWith("maj")) {
                intArrayOf(f, f + 3, f + 3, f + 3)
            } else {
                intArrayOf(f, f, f, f + 3)
            }
        }

        return ChordDiagramData(
            name = chordName,
            guitarFrets = guitar,
            ukuleleFrets = uke,
            pianoSemitones = pianoKeys,
        )
    }
}

/**
 * Real-time On-Device Chromagram DSP Chord Detector attached directly to ExoPlayer's
 * audioSessionId via Android Visualizer API (zero microphone required, works over Bluetooth/headsets).
 */
class SwaraLiveChordDetector {
    private val _state = MutableStateFlow(LiveChordSnapshot())
    val state: StateFlow<LiveChordSnapshot> = _state

    private var visualizer: Visualizer? = null
    private val smoothChroma = FloatArray(12)
    private val keyAccumulator = FloatArray(12)
    private val recent = ArrayDeque<String>()
    private var lastConfirmedChord: String = "—"
    private var candidateChord: String = "—"
    private var candidateCount: Int = 0

    private val templates: List<Pair<String, FloatArray>> by lazy {
        buildList {
            for (r in 0 until 12) {
                val root = SwaraChordTheory.NOTES_SHARP[r]
                add(root to makeTemplate(r, listOf(0, 4, 7)))
                add("${root}m" to makeTemplate(r, listOf(0, 3, 7)))
                add("${root}7" to makeTemplate(r, listOf(0, 4, 7, 10)))
                add("${root}m7" to makeTemplate(r, listOf(0, 3, 7, 10)))
            }
        }
    }

    private fun makeTemplate(root: Int, intervals: List<Int>): FloatArray {
        val v = FloatArray(12)
        intervals.forEachIndexed { i, sem ->
            v[(root + sem) % 12] = if (i == 0) 1.25f else 1.0f
        }
        val norm = sqrt(v.sumOf { (it * it).toDouble() }).toFloat().coerceAtLeast(1e-5f)
        for (i in 0 until 12) v[i] /= norm
        return v
    }

    fun start(audioSessionId: Int) {
        stop()
        if (audioSessionId <= 0) return
        runCatching {
            val vis = Visualizer(audioSessionId)
            val range = Visualizer.getCaptureSizeRange()
            val captureSize = range.getOrElse(1) { 1024 }.coerceAtMost(1024)
            vis.captureSize = captureSize
            vis.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, samplingRate: Int) = Unit
                    override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                        if (fft != null && fft.size >= 16) {
                            processFft(fft, samplingRate / 1000.0)
                        }
                    }
                },
                (Visualizer.getMaxCaptureRate() / 3).coerceIn(2000, 8000),
                false,
                true,
            )
            vis.enabled = true
            visualizer = vis
            _state.value = _state.value.copy(visualizerActive = true)
        }.onFailure {
            _state.value = _state.value.copy(visualizerActive = false)
        }
    }

    fun resetSong() {
        smoothChroma.fill(0f)
        keyAccumulator.fill(0f)
        recent.clear()
        lastConfirmedChord = "—"
        candidateChord = "—"
        candidateCount = 0
        _state.value = LiveChordSnapshot(visualizerActive = visualizer != null)
    }

    fun stop() {
        runCatching {
            visualizer?.enabled = false
            visualizer?.release()
        }
        visualizer = null
    }

    private fun processFft(fft: ByteArray, sampleRateHz: Double) {
        val sr = if (sampleRateHz in 8000.0..96000.0) sampleRateHz else 44100.0
        val n = fft.size
        val rawChroma = FloatArray(12)
        var totalEnergy = 0f

        val numBins = n / 2
        for (k in 2 until numBins) {
            val freq = k * sr / n
            if (freq < 65.0 || freq > 2200.0) continue
            val re = fft[2 * k].toFloat()
            val im = fft[2 * k + 1].toFloat()
            val mag = sqrt(re * re + im * im)
            if (mag < 2.0f) continue
            val midi = 69.0 + 12.0 * (ln(freq / 440.0) / ln(2.0))
            val pitchClass = ((midi.roundToInt() % 12) + 12) % 12
            rawChroma[pitchClass] += mag
            totalEnergy += mag
        }

        if (totalEnergy < 12f) return

        var maxBin = 1e-4f
        for (i in 0 until 12) {
            smoothChroma[i] = smoothChroma[i] * 0.72f + rawChroma[i] * 0.28f
            keyAccumulator[i] += rawChroma[i] * 0.02f
            if (smoothChroma[i] > maxBin) maxBin = smoothChroma[i]
        }

        val normChroma = FloatArray(12) { smoothChroma[it] / maxBin }
        val vecLen = sqrt(normChroma.sumOf { (it * it).toDouble() }).toFloat().coerceAtLeast(1e-5f)

        var bestName = "—"
        var bestScore = 0f
        for ((name, tpl) in templates) {
            var dot = 0f
            for (i in 0 until 12) dot += (normChroma[i] / vecLen) * tpl[i]
            if (dot > bestScore) {
                bestScore = dot
                bestName = name
            }
        }

        if (bestScore >= 0.62f) {
            if (bestName == candidateChord) {
                candidateCount++
            } else {
                candidateChord = bestName
                candidateCount = 1
            }
            if (candidateCount >= 2 && candidateChord != lastConfirmedChord) {
                lastConfirmedChord = candidateChord
                if (recent.firstOrNull() != lastConfirmedChord) {
                    recent.addFirst(lastConfirmedChord)
                    while (recent.size > 10) recent.removeLast()
                }
            }
        }

        var bestKey = "Mendeteksi…"
        val keySum = keyAccumulator.sum()
        if (keySum > 40f) {
            var topIdx = 0
            for (i in 1 until 12) {
                if (keyAccumulator[i] > keyAccumulator[topIdx]) topIdx = i
            }
            val majorThird = keyAccumulator[(topIdx + 4) % 12]
            val minorThird = keyAccumulator[(topIdx + 3) % 12]
            val root = SwaraChordTheory.NOTES_SHARP[topIdx]
            bestKey = if (minorThird > majorThird * 1.12f) "${root}m" else "$root Mayor"
        }

        _state.value = LiveChordSnapshot(
            currentChord = lastConfirmedChord,
            keyEstimate = bestKey,
            confidence = bestScore.coerceIn(0f, 1f),
            recentChords = recent.toList(),
            chromaBins = normChroma,
            visualizerActive = true,
        )
    }
}

/**
 * Multi-source Online Chord & Lyrics Fetcher (Indonesian + International) with local JSON disk cache.
 */
object SwaraChordFetcher {
    private const val UA = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    suspend fun fetchChordSheet(
        context: Context,
        title: String,
        artist: String,
    ): SongChordSheet? = withContext(Dispatchers.IO) {
        val cleanTitle = title.replace(Regex("""\([^)]*\)|\[[^\]]*]"""), "").trim()
        val cleanArtist = artist.split(",", "&", "feat.", "ft.").firstOrNull()?.trim().orEmpty()
        val cacheKey = "${cleanTitle}_${cleanArtist}".lowercase().replace(Regex("""[^a-z0-9]+"""), "_").take(80)
        val cacheDir = File(context.cacheDir, "swara_chords").apply { mkdirs() }
        val cacheFile = File(cacheDir, "$cacheKey.json")

        if (cacheFile.exists() && cacheFile.length() > 30) {
            runCatching {
                val obj = JSONObject(cacheFile.readText())
                val rawBody = obj.optString("body", "")
                if (rawBody.isNotBlank()) {
                    return@withContext parseRawChordText(
                        title = cleanTitle,
                        artist = cleanArtist,
                        source = obj.optString("source", "Cache Lokal"),
                        rawBody = rawBody,
                    )
                }
            }
        }

        val query = listOf(cleanArtist, cleanTitle).filter { it.isNotBlank() }.joinToString(" ")

        val fromChordTela = runCatching { fetchFromChordTela(query) }.getOrNull()
        if (fromChordTela != null) {
            saveCache(cacheFile, fromChordTela.first, fromChordTela.second)
            return@withContext parseRawChordText(cleanTitle, cleanArtist, fromChordTela.first, fromChordTela.second)
        }

        val fromEChords = runCatching { fetchFromEChords(query) }.getOrNull()
        if (fromEChords != null) {
            saveCache(cacheFile, fromEChords.first, fromEChords.second)
            return@withContext parseRawChordText(cleanTitle, cleanArtist, fromEChords.first, fromEChords.second)
        }

        null
    }

    private fun saveCache(file: File, source: String, body: String) {
        runCatching {
            val o = JSONObject().apply {
                put("source", source)
                put("body", body)
            }
            file.writeText(o.toString())
        }
    }

    private fun fetchFromChordTela(query: String): Pair<String, String>? {
        val enc = URLEncoder.encode(query, "UTF-8")
        val searchUrl = "https://www.chordtela.com/search?q=$enc"
        val doc = Jsoup.connect(searchUrl).userAgent(UA).timeout(8000).get()
        val firstLink = doc.select("a[href*='chordtela.com/20']").firstOrNull()?.attr("abs:href")
            ?: doc.select("h2 a[href], h3 a[href]").firstOrNull {
                val h = it.attr("abs:href")
                h.contains("chordtela.com/") && !h.contains("/search")
            }?.attr("abs:href")
            ?: return null

        val page = Jsoup.connect(firstLink).userAgent(UA).timeout(8000).get()
        val pre = page.select("pre").firstOrNull()?.wholeText()?.trim() ?: return null
        if (pre.length < 40) return null
        return "ChordTela" to pre
    }

    private fun fetchFromEChords(query: String): Pair<String, String>? {
        val enc = URLEncoder.encode(query, "UTF-8")
        val searchUrl = "https://www.e-chords.com/search-all/$enc"
        val doc = Jsoup.connect(searchUrl).userAgent(UA).timeout(8000).get()
        val firstLink = doc.select("a[href*='/chords/']").firstOrNull()?.attr("abs:href") ?: return null
        val page = Jsoup.connect(firstLink).userAgent(UA).timeout(8000).get()
        val pre = page.select("#core, pre.core, pre").firstOrNull()?.wholeText()?.trim() ?: return null
        if (pre.length < 40) return null
        return "E-Chords" to pre
    }

    private fun parseRawChordText(
        title: String,
        artist: String,
        source: String,
        rawBody: String,
    ): SongChordSheet {
        val allChords = LinkedHashSet<String>()
        val parsed = rawBody.replace("\r\n", "\n").split("\n").map { line ->
            val isChord = SwaraChordTheory.isLikelyChordLine(line)
            val found = if (isChord) SwaraChordTheory.extractChordsFromLine(line) else emptyList()
            allChords.addAll(found)
            ChordSheetLine(isChordLine = isChord, text = line, chords = found)
        }
        val firstChord = allChords.firstOrNull() ?: "—"
        return SongChordSheet(
            title = title,
            artist = artist,
            source = source,
            detectedKey = firstChord,
            lines = parsed,
            uniqueChords = allChords.toList(),
        )
    }
}
