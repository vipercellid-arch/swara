package com.swara.music.ui.player

import android.util.LruCache
import com.swara.music.lyrics.LyricsUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs

/**
 * Swara v2.7.3 Hybrid Best Part (Reff / Chorus) Detection Engine.
 *
 * Layer 1 (Primary): YouTube Most Replayed Heatmap (`heatMarkerRenderer` / `intensityScoreNormalized`)
 * Layer 2 (Secondary): Synced LRC structural chorus repetition (`[Chorus]`/`[Reff]` tags + repeated stanza shingles)
 * Layer 3 (Fallback): Golden-ratio energy heuristic (28%–42% & 66%–80%)
 */
data class BestPartSegment(
    val startMs: Long,
    val endMs: Long,
    val label: String,
    val confidence: Float,
    val source: String,
)

data class BestPartTrackAnalysis(
    val mediaId: String,
    val durationMs: Long,
    val segments: List<BestPartSegment>,
) {
    fun primaryStartMs(): Long = segments.firstOrNull()?.startMs ?: (durationMs * 0.30f).toLong()
}

object SwaraBestPartEngine {
    private val analysisCache = LruCache<String, BestPartTrackAnalysis>(128)
    private val heatmapCache = LruCache<String, List<BestPartSegment>>(128)

    private val _currentAnalysis = MutableStateFlow<BestPartTrackAnalysis?>(null)
    val currentAnalysis: StateFlow<BestPartTrackAnalysis?> = _currentAnalysis.asStateFlow()

    private val heatMarkerRegex = Regex(
        """"heatMarkerRenderer"\s*:\s*\{[^}]*?"timeRangeStartMillis"\s*:\s*"?(\d+)"?[^}]*?"markerDurationMillis"\s*:\s*"?(\d+)"?[^}]*?"heatMarkerIntensityScoreNormalized"\s*:\s*([0-9.eE+-]+)""",
    )

    suspend fun analyze(
        mediaId: String,
        lrcRaw: String?,
        durationMs: Long,
    ): BestPartTrackAnalysis {
        if (durationMs <= 15_000L) {
            val empty = BestPartTrackAnalysis(mediaId, durationMs, emptyList())
            _currentAnalysis.value = empty
            return empty
        }
        val cacheKey = "$mediaId|$durationMs|${lrcRaw?.hashCode() ?: 0}"
        analysisCache.get(cacheKey)?.let { cached ->
            _currentAnalysis.value = cached
            return cached
        }

        val result = withContext(Dispatchers.IO) {
            // Layer 1: YouTube Most Replayed Heatmap (if valid 11-char YT ID)
            val heatmapSegments = if (mediaId.length == 11 && !mediaId.startsWith("local_")) {
                fetchYouTubeHeatmapSegments(mediaId, durationMs)
            } else {
                emptyList()
            }

            // Layer 2: Synced Lyrics Structural Repetition (instant & offline-friendly)
            val lyricSegments = detectLyricsChorusSegments(lrcRaw, durationMs)

            val chosen = when {
                heatmapSegments.isNotEmpty() -> {
                    // Snap heatmap start slightly to nearest lyric line if within 4s for crisp vocal entry
                    if (lyricSegments.isNotEmpty()) {
                        snapHeatmapToLyrics(heatmapSegments, lrcRaw, durationMs)
                    } else {
                        heatmapSegments
                    }
                }
                lyricSegments.isNotEmpty() -> lyricSegments
                else -> buildHeuristicSegments(durationMs)
            }

            BestPartTrackAnalysis(
                mediaId = mediaId,
                durationMs = durationMs,
                segments = chosen,
            )
        }

        analysisCache.put(cacheKey, result)
        _currentAnalysis.value = result
        return result
    }

    /**
     * Multi-Reff Jump: if the user is already inside or near segment i, jump to segment (i + 1) % size.
     */
    fun nextJumpTarget(
        analysis: BestPartTrackAnalysis?,
        currentPosMs: Long,
        fallbackDurationMs: Long,
    ): Pair<Long, String> {
        val segs = analysis?.segments.orEmpty()
        if (segs.isEmpty()) {
            val fallback = (fallbackDurationMs * 0.30f).toLong().coerceAtLeast(0L)
            return fallback to "Bagian Terbaik"
        }
        if (segs.size == 1) {
            return segs[0].startMs to segs[0].label
        }
        val activeIdx = segs.indexOfFirst { seg ->
            currentPosMs >= (seg.startMs - 4_000L) && currentPosMs <= (seg.endMs + 2_000L)
        }
        val nextIdx = if (activeIdx >= 0) (activeIdx + 1) % segs.size else 0
        val target = segs[nextIdx]
        return target.startMs to target.label
    }

    private fun fetchYouTubeHeatmapSegments(videoId: String, durationMs: Long): List<BestPartSegment> {
        heatmapCache.get(videoId)?.let { return it }
        return runCatching {
            val conn = (URL("https://www.youtube.com/watch?v=$videoId").openConnection() as HttpURLConnection).apply {
                connectTimeout = 4_500
                readTimeout = 4_500
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            }
            val html = try {
                if (conn.responseCode in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    ""
                }
            } finally {
                conn.disconnect()
            }
            if (html.isBlank()) return emptyList()

            data class Marker(val startMs: Long, val durMs: Long, val intensity: Float)
            val markers = heatMarkerRegex.findAll(html).mapNotNull { m ->
                val start = m.groupValues[1].toLongOrNull() ?: return@mapNotNull null
                val dur = m.groupValues[2].toLongOrNull() ?: return@mapNotNull null
                val intensity = m.groupValues[3].toFloatOrNull() ?: return@mapNotNull null
                Marker(start, dur, intensity)
            }.toList()

            if (markers.size < 5) {
                heatmapCache.put(videoId, emptyList())
                return emptyList()
            }

            // Skip intro (first 12%) and outro (last 8%)
            val minMs = (durationMs * 0.12f).toLong()
            val maxMs = (durationMs * 0.92f).toLong()
            val peakCandidates = markers
                .filter { it.startMs in minMs..maxMs && it.intensity >= 0.62f }
                .sortedByDescending { it.intensity }

            val picked = mutableListOf<BestPartSegment>()
            for (cand in peakCandidates) {
                if (picked.size >= 3) break
                if (picked.any { abs(it.startMs - cand.startMs) < 18_000L }) continue
                val segStart = cand.startMs.coerceAtLeast(minMs)
                val segEnd = (cand.startMs + (cand.durMs.coerceAtLeast(14_000L)).coerceAtMost(28_000L))
                    .coerceAtMost(durationMs)
                picked.add(
                    BestPartSegment(
                        startMs = segStart,
                        endMs = segEnd,
                        label = "",
                        confidence = cand.intensity.coerceIn(0f, 1f),
                        source = "heatmap",
                    )
                )
            }

            val ordered = picked
                .sortedBy { it.startMs }
                .mapIndexed { idx, seg ->
                    val lbl = when {
                        picked.size == 1 -> "Bagian Terbaik"
                        idx == picked.lastIndex && picked.size >= 2 -> "Klimaks"
                        else -> "Reff ${idx + 1}"
                    }
                    seg.copy(label = lbl)
                }

            heatmapCache.put(videoId, ordered)
            ordered
        }.getOrElse { emptyList() }
    }

    private fun snapHeatmapToLyrics(
        segments: List<BestPartSegment>,
        lrcRaw: String?,
        durationMs: Long,
    ): List<BestPartSegment> {
        if (lrcRaw.isNullOrBlank()) return segments
        val lines = LyricsUtils.parseLyrics(lrcRaw).filter { it.text.trim().length >= 3 }
        if (lines.isEmpty()) return segments
        return segments.map { seg ->
            val nearest = lines.minByOrNull { abs(it.time - seg.startMs) }
            if (nearest != null && abs(nearest.time - seg.startMs) <= 4_500L) {
                val snappedStart = nearest.time.coerceIn(0L, durationMs)
                seg.copy(
                    startMs = snappedStart,
                    endMs = (seg.endMs).coerceAtLeast(snappedStart + 14_000L).coerceAtMost(durationMs),
                )
            } else {
                seg
            }
        }
    }

    private fun detectLyricsChorusSegments(lrcRaw: String?, durationMs: Long): List<BestPartSegment> {
        if (lrcRaw.isNullOrBlank() || durationMs <= 20_000L) return emptyList()
        val parsed = LyricsUtils.parseLyrics(lrcRaw)
            .filter { it.time in 0L..durationMs && it.text.trim().length >= 3 }
        if (parsed.size < 6) return emptyList()

        val minChorusMs = (durationMs * 0.18f).toLong()
        val maxChorusMs = (durationMs * 0.88f).toLong()

        // Direct [Chorus] / [Reff] section tags if present
        val taggedStarts = mutableListOf<Long>()
        for (i in parsed.indices) {
            val lower = parsed[i].text.lowercase()
            if (lower.contains("[chorus") || lower.contains("[reff") || lower.contains("(chorus")) {
                val target = parsed.getOrNull(i + 1)?.time ?: parsed[i].time
                if (target in minChorusMs..maxChorusMs && taggedStarts.none { abs(it - target) < 15_000L }) {
                    taggedStarts.add(target)
                }
            }
        }
        if (taggedStarts.isNotEmpty()) {
            val sorted = taggedStarts.sorted().take(3)
            return sorted.mapIndexed { idx, start ->
                val end = (start + 22_000L).coerceAtMost(durationMs)
                val lbl = when {
                    sorted.size == 1 -> "Bagian Terbaik"
                    idx == sorted.lastIndex -> "Klimaks"
                    else -> "Reff ${idx + 1}"
                }
                BestPartSegment(start, end, lbl, 0.90f, "lyrics_tag")
            }
        }

        // Normalize lines for shingle repetition
        val normLines = parsed.map { entry ->
            entry.text.lowercase()
                .replace(Regex("[^a-z0-9\\s]"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        fun jaccard(a: String, b: String): Float {
            if (a == b && a.isNotBlank()) return 1f
            val wa = a.split(' ').filter { it.length > 1 }.toSet()
            val wb = b.split(' ').filter { it.length > 1 }.toSet()
            if (wa.isEmpty() || wb.isEmpty()) return 0f
            val inter = wa.intersect(wb).size.toFloat()
            val union = wa.union(wb).size.toFloat()
            return if (union > 0f) inter / union else 0f
        }

        var bestGroup = emptyList<Int>()
        for (i in 0 until normLines.size - 2) {
            val tStart = parsed[i].time
            if (tStart < minChorusMs || tStart > maxChorusMs) continue
            val shingleA = "${normLines[i]} ${normLines[i + 1]} ${normLines[i + 2]}"
            if (shingleA.length < 18) continue

            val matches = mutableListOf(i)
            for (j in i + 3 until normLines.size - 2) {
                if (parsed[j].time - parsed[matches.last()].time < 15_000L) continue
                val shingleB = "${normLines[j]} ${normLines[j + 1]} ${normLines[j + 2]}"
                if (jaccard(shingleA, shingleB) >= 0.60f) {
                    matches.add(j)
                }
            }
            if (matches.size >= 2 && matches.size > bestGroup.size) {
                bestGroup = matches
            }
        }

        if (bestGroup.isNotEmpty()) {
            val picked = bestGroup.take(3)
            return picked.mapIndexed { idx, lineIdx ->
                val start = parsed[lineIdx].time
                val endIdx = (lineIdx + 4).coerceAtMost(parsed.lastIndex)
                val end = parsed[endIdx].time.coerceAtLeast(start + 16_000L).coerceAtMost(durationMs)
                val lbl = when {
                    picked.size == 1 -> "Bagian Terbaik"
                    idx == picked.lastIndex -> "Klimaks"
                    else -> "Reff ${idx + 1}"
                }
                BestPartSegment(start, end, lbl, 0.85f, "lyrics_repeat")
            }
        }

        return emptyList()
    }

    private fun buildHeuristicSegments(durationMs: Long): List<BestPartSegment> {
        val r1Start = (durationMs * 0.28f).toLong()
        val r1End = (durationMs * 0.42f).toLong().coerceAtMost(durationMs)
        val r2Start = (durationMs * 0.66f).toLong()
        val r2End = (durationMs * 0.80f).toLong().coerceAtMost(durationMs)
        return listOf(
            BestPartSegment(r1Start, r1End, "Reff 1", 0.55f, "heuristic"),
            BestPartSegment(r2Start, r2End, "Klimaks", 0.55f, "heuristic"),
        )
    }
}
