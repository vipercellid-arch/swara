// YouTubeVideoLookup.kt

package com.swara.music.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_OMV
import com.swara.music.LocalPlayerConnection
import com.swara.music.constants.YtVideoBackgroundLyricsSyncKey
import com.swara.music.db.entities.LyricsEntity.Companion.LYRICS_NOT_FOUND
import com.swara.music.songedit.SongEdits
import com.swara.music.utils.VideoStreams
import com.swara.music.utils.YTPlayerUtils
import com.swara.music.utils.rememberPreference

data class OfficialMusicVideo(
    val videoId: String,
    val streams: VideoStreams,
)

// a song's video and where on it the song is right now; positionAt is null when the two simply run side by side
@Immutable
class SongVideo(
    val videoId: String,
    val streams: VideoStreams,
    val positionAt: ((songPositionMs: Long) -> Long)?,
)

object YouTubeVideoUrlCache {
    private const val maxSize = 64
    private val map = LinkedHashMap<String, OfficialMusicVideo?>(maxSize, 0.75f, true)

    // a miss stays a miss, but a found video whose links ran out has to be looked up again
    @Synchronized
    fun contains(mediaId: String): Boolean =
        map.containsKey(mediaId) && map[mediaId]?.streams?.isExpired != true

    @Synchronized
    fun get(mediaId: String): OfficialMusicVideo? = map[mediaId]

    @Synchronized
    fun put(mediaId: String, video: OfficialMusicVideo?) {
        if (mediaId.isBlank()) return
        map[mediaId] = video
        while (map.size > maxSize) {
            val it = map.entries.iterator()
            if (it.hasNext()) {
                it.next()
                it.remove()
            } else {
                break
            }
        }
    }
}

suspend fun findOfficialMusicVideo(title: String, artist: String): OfficialMusicVideo? {
    val candidates = findOfficialMusicVideoCandidates(title, artist)
    for (videoId in candidates.take(3)) {
        val streams = YTPlayerUtils.resolveVideoStreams(videoId).getOrNull()
        if (streams != null) {
            return OfficialMusicVideo(videoId = videoId, streams = streams)
        }
    }
    return null
}

// a track that is a video itself plays its own stream, which lines up with the audio exactly
suspend fun ownMusicVideo(mediaId: String): OfficialMusicVideo? =
    YTPlayerUtils.resolveVideoStreams(mediaId).getOrNull()?.let { OfficialMusicVideo(mediaId, it) }

// just the official video's id, for when its captions are wanted and not its picture; misses are kept too, so a song is searched once
private val NonMvNoiseKeywords = listOf(
    "lyric", "lirik", "karaoke", "instrumental", "cover", "reaction",
    "dance practice", "choreography", "mirror", "fancam", "fan cam",
    "audio only", "sped up", "slowed", "nightcore", "8d audio",
    "remix", "mashup", "tiktok", "shorts", "teaser", "trailer",
    "piano version", "guitar cover", "ai cover",
)

private fun scoreOfficialVideoCandidate(candidate: SongItem): Int {
    val lower = candidate.title.lowercase()
    val channelLower = candidate.artists.joinToString(" ") { it.name }.lowercase()
    var score = 0
    if (candidate.musicVideoType == MUSIC_VIDEO_TYPE_OMV) score += 18
    if (lower.contains("official music video") || lower.contains("official m/v") || lower.contains("official mv")) score += 14
    if (lower.contains("official video") || lower.contains("music video")) score += 9
    if (channelLower.contains("vevo") || channelLower.contains("official") || lower.contains("vevo")) score += 8
    if (lower.contains("official live") || lower.contains("live performance")) score += 3
    if (lower.contains("performance video") || lower.contains("dance") || lower.contains("audio") || lower.contains("visualizer")) score -= 8
    return score
}

suspend fun findOfficialMusicVideoId(title: String, artist: String): String? {
    return findOfficialMusicVideoCandidates(title, artist).firstOrNull()
}

suspend fun findOfficialMusicVideoCandidates(title: String, artist: String): List<String> {
    if (title.isBlank() || artist.isBlank()) return emptyList()
    val key = "$title|$artist"
    if (OfficialVideoIdCache.contains(key)) {
        return listOfNotNull(OfficialVideoIdCache.get(key))
    }

    val cleanTitle = title
        .replace(Regex("\\s*[\\(\\[](?:feat\\.?|ft\\.?|with|remix|version|live|official)[^\\)\\]]*[\\)\\]]", RegexOption.IGNORE_CASE), "")
        .trim()
        .ifBlank { title }
    val allArtists = artist
        .split(",", "&", "feat.", "ft.", " x ", " X ", " and ", " with ")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .ifEmpty { listOf(artist.trim()) }
    val primaryArtist = allArtists.first()

    val normalizedTitle = normalizeCanvasSongTitle(cleanTitle)
    val normalizedArtists = allArtists.map { normalizeCanvasArtistName(it) }.filter { it.length >= 2 }
    val rawTitleLower = title.lowercase()

    fun isCleanCandidate(candidate: SongItem): Boolean {
        val rawCandLower = candidate.title.lowercase()
        if (NonMvNoiseKeywords.any { kw -> rawCandLower.contains(kw) && !rawTitleLower.contains(kw) }) {
            return false
        }
        val candidateTitle = normalizeCanvasSongTitle(candidate.title)
        val candidateArtist = normalizeCanvasArtistName(candidate.artists.joinToString { it.name })
        val titleMatches = candidateTitle.contains(normalizedTitle, ignoreCase = true) ||
            normalizedTitle.contains(candidateTitle, ignoreCase = true) ||
            rawCandLower.contains(cleanTitle.lowercase())
        val artistMatches = normalizedArtists.any { normArt ->
            candidateArtist.contains(normArt, ignoreCase = true) ||
                normArt.contains(candidateArtist, ignoreCase = true)
        } || allArtists.any { rawArt ->
            rawArt.length >= 2 && rawCandLower.contains(rawArt.lowercase())
        }
        return titleMatches && (artistMatches || candidate.musicVideoType == MUSIC_VIDEO_TYPE_OMV)
    }

    val officialQueryResults = YouTube.search(
        query = "$cleanTitle $primaryArtist Official Music Video",
        filter = YouTube.SearchFilter.FILTER_VIDEO,
    ).getOrNull()?.items.orEmpty().filterIsInstance<SongItem>()

    val rankedPass1 = officialQueryResults
        .filter(::isCleanCandidate)
        .sortedByDescending(::scoreOfficialVideoCandidate)

    val combined = LinkedHashSet<String>()
    rankedPass1.forEach { combined.add(it.id) }

    if (combined.size < 2) {
        val primaryResults = YouTube.search(
            query = "$cleanTitle $primaryArtist",
            filter = YouTube.SearchFilter.FILTER_VIDEO,
        ).getOrNull()?.items.orEmpty().filterIsInstance<SongItem>()

        primaryResults
            .filter(::isCleanCandidate)
            .sortedByDescending(::scoreOfficialVideoCandidate)
            .forEach { combined.add(it.id) }
    }

    val result = combined.toList()
    if (result.isNotEmpty()) {
        OfficialVideoIdCache.put(key, result.first())
    }
    return result
}

private object OfficialVideoIdCache {
    private const val maxSize = 64
    private val map = LinkedHashMap<String, String?>(maxSize, 0.75f, true)

    @Synchronized
    fun contains(key: String): Boolean = map.containsKey(key)

    @Synchronized
    fun get(key: String): String? = map[key]

    @Synchronized
    fun put(key: String, videoId: String?) {
        map[key] = videoId
        if (map.size > maxSize) map.remove(map.keys.first())
    }
}

// a song's video once found, and whether it's still being looked for
@Immutable
class SongVideoLookup(val video: SongVideo?, val searching: Boolean)

// finds the video for a song (its own when it is a video, the official one otherwise) and lines the two up; null while looking or when there is none
@Composable
fun rememberSongVideo(
    mediaId: String,
    title: String,
    artist: String,
    isVideoSong: Boolean,
    enabled: Boolean,
): SongVideo? = rememberSongVideoLookup(mediaId, title, artist, isVideoSong, enabled).video

@Composable
fun rememberSongVideoLookup(
    mediaId: String,
    title: String,
    artist: String,
    isVideoSong: Boolean,
    enabled: Boolean,
): SongVideoLookup {
    // a video picked in "select video" (or none) changes what's looked up, so it keys everything below
    val edits by SongEdits.all.collectAsState()
    val pick = edits[mediaId]?.let { if (it.noVideo) NoVideoPick else it.videoId }
    // the first song takes its video straight from the cache, so the cover's video turning into the full video mode never gaps; later songs settle first
    val firstId = remember { mediaId }
    var found by remember(mediaId, pick) {
        mutableStateOf(if (enabled && mediaId == firstId) cachedVideo(mediaId, isVideoSong) else null)
    }
    var searching by remember(mediaId, pick) { mutableStateOf(enabled && found == null) }
    LaunchedEffect(mediaId, title, artist, enabled, isVideoSong, pick) {
        if (!enabled || mediaId.isBlank()) {
            found = null
            searching = false
            return@LaunchedEffect
        }
        if (found != null) {
            searching = false
            return@LaunchedEffect
        }
        searching = true
        // skipping through songs shouldn't look up, and then start a decoder for, every song passed on the way
        delay(LookupSettleMs)
        found = lookUpVideo(mediaId, title, artist, isVideoSong)
        searching = false
    }
    val video = found
    val positionAt = if (video != null) rememberVideoTimeline(mediaId, video.videoId) else null
    val songVideo = remember(video, positionAt) { video?.let { SongVideo(it.videoId, it.streams, positionAt) } }
    return remember(songVideo, searching) { SongVideoLookup(songVideo, searching) }
}

// how long a song has to stay before its video is looked up
private const val LookupSettleMs = 500L

private const val NoVideoPick = "none"

private fun videoCacheKey(mediaId: String, isVideoSong: Boolean): String {
    val picked = SongEdits.of(mediaId)?.videoId
    return when {
        picked != null -> "pick:$picked"
        isVideoSong -> "self:$mediaId"
        else -> mediaId
    }
}

private fun cachedVideo(mediaId: String, isVideoSong: Boolean): OfficialMusicVideo? {
    if (SongEdits.of(mediaId)?.noVideo == true) return null
    val key = videoCacheKey(mediaId, isVideoSong)
    return if (YouTubeVideoUrlCache.contains(key)) YouTubeVideoUrlCache.get(key) else null
}

// what the menus offer for a song's video: "wrong video?" once one was found, "find video" when the lookup came back empty or it was turned off
fun hasFoundVideo(mediaId: String, isVideoSong: Boolean): Boolean = cachedVideo(mediaId, isVideoSong) != null

// one lookup at a time: the mini player and the full video mode both ask for the playing song, and the second finds the first's answer cached
private val lookupLock = Mutex()

internal suspend fun lookUpVideo(mediaId: String, title: String, artist: String, isVideoSong: Boolean): OfficialMusicVideo? =
    lookupLock.withLock {
        val edit = SongEdits.of(mediaId)
        if (edit?.noVideo == true) return@withLock null
        val key = videoCacheKey(mediaId, isVideoSong)
        if (YouTubeVideoUrlCache.contains(key)) return@withLock YouTubeVideoUrlCache.get(key)
        val picked = edit?.videoId
        if (picked == null && !isVideoSong && (title.isBlank() || artist.isBlank())) return@withLock null
        val resolved = when {
            picked != null -> ownMusicVideo(picked)
            isVideoSong -> ownMusicVideo(mediaId)
            else -> findOfficialMusicVideo(title, artist)
        }
        YouTubeVideoUrlCache.put(key, resolved)
        resolved
    }

// where a separately found video is for each moment of the song: a first guess from its captions, then the exact answer from listening to both
@Composable
private fun rememberVideoTimeline(mediaId: String, videoId: String): ((Long) -> Long)? {
    val playerConnection = LocalPlayerConnection.current ?: return null
    // the track's own video is already in step with it
    if (videoId == mediaId) return null
    val lyricsSyncEnabled by rememberPreference(YtVideoBackgroundLyricsSyncKey, defaultValue = true)
    val currentLyrics by playerConnection.currentLyrics.collectAsState(initial = null)

    var lyricTimeline by remember(mediaId) { mutableStateOf<LyricVideoTimeline?>(null) }
    var audioMap by remember(mediaId) { mutableStateOf<com.swara.music.lyrics.SongVideoMap?>(null) }
    LaunchedEffect(mediaId, videoId, currentLyrics?.lyrics, lyricsSyncEnabled) {
        val lyricsRaw = currentLyrics?.lyrics?.takeIf { it.isNotBlank() && it != LYRICS_NOT_FOUND }
        if (!lyricsSyncEnabled) {
            lyricTimeline = null
            audioMap = null
            return@LaunchedEffect
        }
        val timeline = if (lyricsRaw == null) {
            null
        } else {
            val key = "$mediaId|$videoId|${lyricsRaw.hashCode()}"
            if (LyricVideoTimelineCache.contains(key)) {
                LyricVideoTimelineCache.get(key)
            } else {
                val built = try {
                    buildLyricVideoTimeline(videoId, lyricsRaw)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                LyricVideoTimelineCache.put(key, built)
                built
            }
        }
        lyricTimeline = timeline
        // only listen to both audio streams when the captions couldn't line the video up
        audioMap = if (timeline == null) playerConnection.service.matchSongToVideo(mediaId, videoId) else null
    }

    return remember(lyricTimeline, audioMap) {
        audioMap?.let { map -> { songMs: Long -> map.videoMsAt(songMs) } }
            ?: lyricTimeline?.let { timeline ->
                // the lyrics' own offset counts too: it's what puts the lyrics, and so the video, on the song
                { songMs: Long -> timeline.videoMsAt(songMs + playerConnection.lyricsOffsetMs.value) }
            }
    }
}
