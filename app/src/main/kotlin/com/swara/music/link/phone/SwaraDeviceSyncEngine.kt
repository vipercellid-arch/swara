package com.swara.music.link.phone

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Swara v2.3.0 — Hubungkan Perangkat (LAN P2P Bidirectional CRDT Auto-Merge Engine)
 *
 * Menggantikan fitur Integrasi Perangkat lama:
 * 1. LWW-Register (Last-Write-Wins by updatedAtUtcMs) untuk profil & preferensi.
 * 2. OR-Set dengan Tombstones untuk lagu disukai, playlist, dan artis favorit.
 * 3. Append-Only Deduplicated Play-Event Log keyed by (songId, playedAtUtcMs, originDeviceId)
 *    sehingga dua perangkat offline (HP + Tablet) otomatis saling melengkapi data
 *    saat tersambung ke Wi-Fi yang sama tanpa duplikat dan tanpa saling menimpa.
 */
data class SwaraPlayEventRecord(
    val songId: String,
    val playedAtUtcMs: Long,
    val durationMs: Long,
    val originDeviceId: String,
) {
    val dedupKey: String get() = "$songId|$playedAtUtcMs|$originDeviceId"
}

data class SwaraSyncDelta(
    val deviceId: String,
    val deviceName: String,
    val updatedAtUtcMs: Long,
    val profileName: String = "",
    val favoriteArtists: Set<String> = emptySet(),
    val likedSongs: Map<String, Long> = emptyMap(),
    val removedLikes: Map<String, Long> = emptyMap(),
    val playEvents: List<SwaraPlayEventRecord> = emptyList(),
) {
    fun toJson(): String {
        val root = JSONObject()
        root.put("schema", 230)
        root.put("deviceId", deviceId)
        root.put("deviceName", deviceName)
        root.put("updatedAtUtcMs", updatedAtUtcMs)
        root.put("profileName", profileName)

        val artistsArr = JSONArray()
        favoriteArtists.forEach { artistsArr.put(it) }
        root.put("favoriteArtists", artistsArr)

        val likesObj = JSONObject()
        likedSongs.forEach { (k, v) -> likesObj.put(k, v) }
        root.put("likedSongs", likesObj)

        val removedObj = JSONObject()
        removedLikes.forEach { (k, v) -> removedObj.put(k, v) }
        root.put("removedLikes", removedObj)

        val eventsArr = JSONArray()
        playEvents.forEach { ev ->
            val o = JSONObject()
            o.put("songId", ev.songId)
            o.put("playedAtUtcMs", ev.playedAtUtcMs)
            o.put("durationMs", ev.durationMs)
            o.put("originDeviceId", ev.originDeviceId)
            eventsArr.put(o)
        }
        root.put("playEvents", eventsArr)
        return root.toString()
    }

    companion object {
        fun fromJson(raw: String): SwaraSyncDelta {
            val root = JSONObject(raw)
            val favs = buildSet {
                val arr = root.optJSONArray("favoriteArtists")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i, "")
                        if (s.isNotBlank()) add(s)
                    }
                }
            }
            val likes = buildMap {
                val obj = root.optJSONObject("likedSongs")
                if (obj != null) {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k, obj.optLong(k, 0L))
                    }
                }
            }
            val removed = buildMap {
                val obj = root.optJSONObject("removedLikes")
                if (obj != null) {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k, obj.optLong(k, 0L))
                    }
                }
            }
            val events = buildList {
                val arr = root.optJSONArray("playEvents")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val sid = o.optString("songId", "")
                        if (sid.isNotBlank()) {
                            add(
                                SwaraPlayEventRecord(
                                    songId = sid,
                                    playedAtUtcMs = o.optLong("playedAtUtcMs", 0L),
                                    durationMs = o.optLong("durationMs", 0L),
                                    originDeviceId = o.optString("originDeviceId", "unknown"),
                                ),
                            )
                        }
                    }
                }
            }
            return SwaraSyncDelta(
                deviceId = root.optString("deviceId", "unknown"),
                deviceName = root.optString("deviceName", "Swara Device"),
                updatedAtUtcMs = root.optLong("updatedAtUtcMs", 0L),
                profileName = root.optString("profileName", ""),
                favoriteArtists = favs,
                likedSongs = likes,
                removedLikes = removed,
                playEvents = events,
            )
        }
    }
}

data class SwaraMergeSummary(
    val mergedDelta: SwaraSyncDelta,
    val addedLikes: Int,
    val addedPlayEvents: Int,
    val addedArtists: Int,
)

object SwaraDeviceSyncEngine {

    private const val SNAPSHOT_FILE = "swara_device_sync_crdt.json"

    fun localDeviceId(context: Context): String {
        val prefs = context.getSharedPreferences("swara_device_sync", Context.MODE_PRIVATE)
        val existing = prefs.getString("device_id", null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString("device_id", created).apply()
        return created
    }

    /**
     * Deterministic CRDT-inspired bidirectional merge:
     * - Profile: LWW-Register by updatedAtUtcMs
     * - Favorite Artists: Grow-only union
     * - Liked Songs: OR-Set with tombstones (newer timestamp between add vs remove wins)
     * - Play Events: Deduplicated union keyed by (songId, playedAtUtcMs, originDeviceId)
     */
    fun mergeDeltas(local: SwaraSyncDelta, remote: SwaraSyncDelta): SwaraMergeSummary {
        val newestTime = maxOf(local.updatedAtUtcMs, remote.updatedAtUtcMs)
        val winnerProfile = if (remote.updatedAtUtcMs > local.updatedAtUtcMs && remote.profileName.isNotBlank()) {
            remote.profileName
        } else {
            local.profileName.ifBlank { remote.profileName }
        }

        val mergedArtists = local.favoriteArtists + remote.favoriteArtists
        val addedArtists = (mergedArtists.size - local.favoriteArtists.size).coerceAtLeast(0)

        val allLikeKeys = local.likedSongs.keys + remote.likedSongs.keys + local.removedLikes.keys + remote.removedLikes.keys
        val mergedLikes = LinkedHashMap<String, Long>()
        val mergedRemoved = LinkedHashMap<String, Long>()
        var addedLikes = 0
        for (songId in allLikeKeys) {
            val addTs = maxOf(local.likedSongs[songId] ?: 0L, remote.likedSongs[songId] ?: 0L)
            val remTs = maxOf(local.removedLikes[songId] ?: 0L, remote.removedLikes[songId] ?: 0L)
            if (addTs >= remTs && addTs > 0L) {
                mergedLikes[songId] = addTs
                if (songId !in local.likedSongs) addedLikes++
            } else if (remTs > 0L) {
                mergedRemoved[songId] = remTs
            }
        }

        val eventMap = LinkedHashMap<String, SwaraPlayEventRecord>()
        local.playEvents.forEach { eventMap[it.dedupKey] = it }
        var addedEvents = 0
        remote.playEvents.forEach { ev ->
            if (ev.dedupKey !in eventMap) {
                eventMap[ev.dedupKey] = ev
                addedEvents++
            }
        }

        val merged = SwaraSyncDelta(
            deviceId = local.deviceId,
            deviceName = local.deviceName,
            updatedAtUtcMs = newestTime,
            profileName = winnerProfile,
            favoriteArtists = mergedArtists,
            likedSongs = mergedLikes,
            removedLikes = mergedRemoved,
            playEvents = eventMap.values.sortedByDescending { it.playedAtUtcMs },
        )
        return SwaraMergeSummary(
            mergedDelta = merged,
            addedLikes = addedLikes,
            addedPlayEvents = addedEvents,
            addedArtists = addedArtists,
        )
    }

    fun loadLocalSnapshot(context: Context): SwaraSyncDelta {
        val file = File(context.filesDir, SNAPSHOT_FILE)
        if (file.exists()) {
            runCatching { return SwaraSyncDelta.fromJson(file.readText()) }
        }
        return SwaraSyncDelta(
            deviceId = localDeviceId(context),
            deviceName = android.os.Build.MODEL ?: "Swara Device",
            updatedAtUtcMs = System.currentTimeMillis(),
        )
    }

    fun saveLocalSnapshot(context: Context, delta: SwaraSyncDelta) {
        val file = File(context.filesDir, SNAPSHOT_FILE)
        runCatching { file.writeText(delta.toJson()) }
    }

    suspend fun syncWithPeerEndpoint(
        context: Context,
        host: String,
        port: Int,
        authToken: String?,
    ): Result<SwaraMergeSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val local = loadLocalSnapshot(context)
            val url = URL("http://$host:$port/swara-sync/merge")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 4_000
                readTimeout = 8_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                if (!authToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $authToken")
                }
            }
            conn.outputStream.use { it.write(local.toJson().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            conn.disconnect()
            require(code in 200..299 && body.isNotBlank()) { "Peer sync HTTP $code" }
            val remote = SwaraSyncDelta.fromJson(body)
            val summary = mergeDeltas(local, remote)
            saveLocalSnapshot(context, summary.mergedDelta)
            summary
        }
    }
}
