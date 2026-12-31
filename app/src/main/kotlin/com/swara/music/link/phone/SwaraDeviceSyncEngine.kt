package com.swara.music.link.phone

import android.content.Context
import android.os.Build
import com.swara.music.constants.FavoriteArtistsSeedKey
import com.swara.music.db.MusicDatabase
import com.swara.music.db.entities.ArtistEntity
import com.swara.music.db.entities.Event
import com.swara.music.db.entities.SongEntity
import com.swara.music.utils.dataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URL
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import kotlin.random.Random

/**
 * Swara v2.3.2 — Hubungkan Perangkat (LAN P2P Bidirectional Room Database Sync Engine)
 *
 * 100% sinkronisasi data dua arah langsung ke Room MusicDatabase (tanpa kendali jarak jauh):
 * - Lagu disukai (beserta metadata judul, thumbnail, durasi, album)
 * - Artis favorit (bookmarked + seed onboarding)
 * - Riwayat putar (Event deduplikasi berdasarkan songId + timestamp)
 * - Nama profil (Last-Write-Wins)
 */
data class SwaraSyncSongMeta(
    val id: String,
    val title: String,
    val duration: Int = -1,
    val thumbnailUrl: String? = null,
    val albumName: String? = null,
    val likedAtMs: Long = 0L,
)

data class SwaraSyncArtistMeta(
    val id: String,
    val name: String,
    val thumbnailUrl: String? = null,
)

data class SwaraPlayEventRecord(
    val songId: String,
    val songTitle: String = "",
    val songThumbnailUrl: String? = null,
    val playedAtUtcMs: Long,
    val durationMs: Long,
    val originDeviceId: String,
) {
    val dedupKey: String get() = "$songId|${playedAtUtcMs / 2000L}"
}

data class SwaraSyncProgress(
    val active: Boolean = false,
    val fraction: Float = 0f,
    val stageLabel: String = "",
)

data class SwaraSyncDelta(
    val deviceId: String,
    val deviceName: String,
    val updatedAtUtcMs: Long,
    val profileName: String = "",
    val favoriteArtists: Set<String> = emptySet(),
    val artistMeta: Map<String, SwaraSyncArtistMeta> = emptyMap(),
    val likedSongs: Map<String, Long> = emptyMap(),
    val songMeta: Map<String, SwaraSyncSongMeta> = emptyMap(),
    val removedLikes: Map<String, Long> = emptyMap(),
    val playEvents: List<SwaraPlayEventRecord> = emptyList(),
) {
    fun toJson(): String {
        val root = JSONObject()
        root.put("schema", 232)
        root.put("deviceId", deviceId)
        root.put("deviceName", deviceName)
        root.put("updatedAtUtcMs", updatedAtUtcMs)
        root.put("profileName", profileName)

        val artistsArr = JSONArray()
        favoriteArtists.forEach { artistsArr.put(it) }
        root.put("favoriteArtists", artistsArr)

        val artistMetaArr = JSONArray()
        artistMeta.values.forEach { a ->
            artistMetaArr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    if (a.thumbnailUrl != null) put("thumbnailUrl", a.thumbnailUrl)
                },
            )
        }
        root.put("artistMeta", artistMetaArr)

        val likesObj = JSONObject()
        likedSongs.forEach { (k, v) -> likesObj.put(k, v) }
        root.put("likedSongs", likesObj)

        val songMetaArr = JSONArray()
        songMeta.values.forEach { s ->
            songMetaArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("duration", s.duration)
                    if (s.thumbnailUrl != null) put("thumbnailUrl", s.thumbnailUrl)
                    if (s.albumName != null) put("albumName", s.albumName)
                    put("likedAtMs", s.likedAtMs)
                },
            )
        }
        root.put("songMeta", songMetaArr)

        val removedObj = JSONObject()
        removedLikes.forEach { (k, v) -> removedObj.put(k, v) }
        root.put("removedLikes", removedObj)

        val eventsArr = JSONArray()
        playEvents.take(1500).forEach { ev ->
            eventsArr.put(
                JSONObject().apply {
                    put("songId", ev.songId)
                    put("songTitle", ev.songTitle)
                    if (ev.songThumbnailUrl != null) put("songThumbnailUrl", ev.songThumbnailUrl)
                    put("playedAtUtcMs", ev.playedAtUtcMs)
                    put("durationMs", ev.durationMs)
                    put("originDeviceId", ev.originDeviceId)
                },
            )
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
            val aMeta = buildMap {
                val arr = root.optJSONArray("artistMeta")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("id", "")
                        val name = o.optString("name", "")
                        if (id.isNotBlank() && name.isNotBlank()) {
                            put(
                                id,
                                SwaraSyncArtistMeta(
                                    id = id,
                                    name = name,
                                    thumbnailUrl = o.optString("thumbnailUrl", "").ifBlank { null },
                                ),
                            )
                        }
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
            val sMeta = buildMap {
                val arr = root.optJSONArray("songMeta")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("id", "")
                        if (id.isNotBlank()) {
                            put(
                                id,
                                SwaraSyncSongMeta(
                                    id = id,
                                    title = o.optString("title", "Lagu Swara"),
                                    duration = o.optInt("duration", -1),
                                    thumbnailUrl = o.optString("thumbnailUrl", "").ifBlank { null },
                                    albumName = o.optString("albumName", "").ifBlank { null },
                                    likedAtMs = o.optLong("likedAtMs", 0L),
                                ),
                            )
                        }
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
                                    songTitle = o.optString("songTitle", ""),
                                    songThumbnailUrl = o.optString("songThumbnailUrl", "").ifBlank { null },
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
                deviceName = root.optString("deviceName", "Perangkat Swara"),
                updatedAtUtcMs = root.optLong("updatedAtUtcMs", 0L),
                profileName = root.optString("profileName", ""),
                favoriteArtists = favs,
                artistMeta = aMeta,
                likedSongs = likes,
                songMeta = sMeta,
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
    private val syncMutex = Mutex()
    private val _progress = MutableStateFlow(SwaraSyncProgress())
    val progress: StateFlow<SwaraSyncProgress> = _progress.asStateFlow()

    @Volatile
    private var cachedSessionPin: String? = null

    fun sessionPin(context: Context): String {
        cachedSessionPin?.let { return it }
        val prefs = context.getSharedPreferences("swara_device_sync", Context.MODE_PRIVATE)
        val existing = prefs.getString("session_pin", null)
        if (!existing.isNullOrBlank() && existing.length == 6 && existing.all(Char::isDigit)) {
            cachedSessionPin = existing
            return existing
        }
        return regeneratePin(context)
    }

    fun regeneratePin(context: Context): String {
        val pin = Random.nextInt(100_000, 999_999).toString()
        cachedSessionPin = pin
        context.getSharedPreferences("swara_device_sync", Context.MODE_PRIVATE)
            .edit()
            .putString("session_pin", pin)
            .apply()
        return pin
    }

    fun localDeviceId(context: Context): String {
        val prefs = context.getSharedPreferences("swara_device_sync", Context.MODE_PRIVATE)
        val existing = prefs.getString("device_id", null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString("device_id", created).apply()
        return created
    }

    fun localLanIpv4(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            interfaces
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { addr ->
                    addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress
                }
                ?.hostAddress
                .orEmpty()
        }.getOrDefault("")
    }

    fun buildQrPayload(context: Context, port: Int): String {
        val ip = localLanIpv4()
        val pin = sessionPin(context)
        val model = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        return "swara://sync?host=$ip&port=$port&pin=$pin&name=${java.net.URLEncoder.encode(model, "UTF-8")}"
    }

    fun loadLocalSnapshot(context: Context): SwaraSyncDelta {
        val file = File(context.filesDir, SNAPSHOT_FILE)
        if (file.exists()) {
            runCatching { return SwaraSyncDelta.fromJson(file.readText()) }
        }
        return SwaraSyncDelta(
            deviceId = localDeviceId(context),
            deviceName = Build.MODEL ?: "Perangkat Swara",
            updatedAtUtcMs = System.currentTimeMillis(),
        )
    }

    fun saveLocalSnapshot(context: Context, delta: SwaraSyncDelta) {
        val file = File(context.filesDir, SNAPSHOT_FILE)
        runCatching { file.writeText(delta.toJson()) }
    }

    /**
     * Membaca snapshot NYATA langsung dari Room MusicDatabase (lagu disukai, artis, riwayat putar)
     * lalu menggabungkannya dengan cache lokal agar tidak ada data yang terlewat.
     */
    suspend fun buildLiveSnapshot(context: Context, database: MusicDatabase): SwaraSyncDelta =
        withContext(Dispatchers.IO) {
            val devId = localDeviceId(context)
            val zone = ZoneId.systemDefault()
            val cached = loadLocalSnapshot(context)

            val likedMap = LinkedHashMap<String, Long>(cached.likedSongs)
            val songMetaMap = LinkedHashMap<String, SwaraSyncSongMeta>(cached.songMeta)
            runCatching {
                val likedList = database.likedSongsByRowIdAsc().first()
                likedList.forEach { song ->
                    val s = song.song
                    val ts = s.likedDate?.atZone(zone)?.toInstant()?.toEpochMilli()
                        ?: System.currentTimeMillis()
                    likedMap[s.id] = maxOf(likedMap[s.id] ?: 0L, ts)
                    songMetaMap[s.id] = SwaraSyncSongMeta(
                        id = s.id,
                        title = s.title,
                        duration = s.duration,
                        thumbnailUrl = s.thumbnailUrl,
                        albumName = s.albumName,
                        likedAtMs = ts,
                    )
                }
            }

            val artistIds = LinkedHashSet<String>(cached.favoriteArtists)
            val artistMetaMap = LinkedHashMap<String, SwaraSyncArtistMeta>(cached.artistMeta)
            runCatching {
                val artists = database.allArtistsByPlayTime().first()
                artists.filter { it.artist.bookmarkedAt != null }.forEach { a ->
                    val ent = a.artist
                    artistIds.add(ent.id)
                    artistMetaMap[ent.id] = SwaraSyncArtistMeta(
                        id = ent.id,
                        name = ent.name,
                        thumbnailUrl = ent.thumbnailUrl,
                    )
                }
            }
            runCatching {
                val prefs = context.dataStore.data.first()
                val seed = prefs[FavoriteArtistsSeedKey].orEmpty()
                seed.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { raw ->
                    artistIds.add(raw)
                }
            }

            val eventsMap = LinkedHashMap<String, SwaraPlayEventRecord>()
            cached.playEvents.forEach { eventsMap[it.dedupKey] = it }
            runCatching {
                val dbEvents = database.events().first().take(1200)
                dbEvents.forEach { ews ->
                    val ev = ews.event
                    val s = ews.song.song
                    val ts = ev.timestamp.atZone(zone)?.toInstant()?.toEpochMilli() ?: 0L
                    if (ts > 0L) {
                        val rec = SwaraPlayEventRecord(
                            songId = ev.songId,
                            songTitle = s.title,
                            songThumbnailUrl = s.thumbnailUrl,
                            playedAtUtcMs = ts,
                            durationMs = ev.playTime,
                            originDeviceId = devId,
                        )
                        eventsMap[rec.dedupKey] = rec
                        if (s.id !in songMetaMap) {
                            songMetaMap[s.id] = SwaraSyncSongMeta(
                                id = s.id,
                                title = s.title,
                                duration = s.duration,
                                thumbnailUrl = s.thumbnailUrl,
                                albumName = s.albumName,
                            )
                        }
                    }
                }
            }

            SwaraSyncDelta(
                deviceId = devId,
                deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Perangkat Swara" },
                updatedAtUtcMs = System.currentTimeMillis(),
                profileName = cached.profileName,
                favoriteArtists = artistIds,
                artistMeta = artistMetaMap,
                likedSongs = likedMap,
                songMeta = songMetaMap,
                removedLikes = cached.removedLikes,
                playEvents = eventsMap.values.sortedByDescending { it.playedAtUtcMs }.take(1500),
            )
        }

    fun mergeDeltas(local: SwaraSyncDelta, remote: SwaraSyncDelta): SwaraMergeSummary {
        val newestTime = maxOf(local.updatedAtUtcMs, remote.updatedAtUtcMs)
        val winnerProfile = if (remote.updatedAtUtcMs > local.updatedAtUtcMs && remote.profileName.isNotBlank()) {
            remote.profileName
        } else {
            local.profileName.ifBlank { remote.profileName }
        }

        val mergedArtists = local.favoriteArtists + remote.favoriteArtists
        val mergedArtistMeta = LinkedHashMap(local.artistMeta).apply { putAll(remote.artistMeta) }
        val addedArtists = (mergedArtists.size - local.favoriteArtists.size).coerceAtLeast(0)

        val mergedSongMeta = LinkedHashMap(local.songMeta).apply { putAll(remote.songMeta) }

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
            artistMeta = mergedArtistMeta,
            likedSongs = mergedLikes,
            songMeta = mergedSongMeta,
            removedLikes = mergedRemoved,
            playEvents = eventMap.values.sortedByDescending { it.playedAtUtcMs }.take(1500),
        )
        return SwaraMergeSummary(
            mergedDelta = merged,
            addedLikes = addedLikes,
            addedPlayEvents = addedEvents,
            addedArtists = addedArtists,
        )
    }

    /**
     * Menerapkan hasil gabungan dua arah langsung ke Room MusicDatabase (aman terhadap Foreign Key!).
     */
    suspend fun applyMergedDeltaToDatabase(
        context: Context,
        database: MusicDatabase,
        localBefore: SwaraSyncDelta,
        merged: SwaraSyncDelta,
    ) = withContext(Dispatchers.IO) {
        val zone = ZoneId.systemDefault()

        // 1. Pastikan semua SongEntity yang disukai atau ada di event tersedia di tabel `song`
        val newLikeIds = merged.likedSongs.keys - localBefore.likedSongs.keys
        for (songId in newLikeIds) {
            runCatching {
                val meta = merged.songMeta[songId]
                val likedTime = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(merged.likedSongs[songId] ?: System.currentTimeMillis()),
                    zone,
                )
                val existing = database.song(songId).first()?.song
                if (existing != null) {
                    if (!existing.liked) {
                        database.update(existing.copy(liked = true, likedDate = likedTime))
                    }
                } else {
                    database.insert(
                        SongEntity(
                            id = songId,
                            title = meta?.title?.ifBlank { "Lagu Swara" } ?: "Lagu Swara",
                            duration = meta?.duration ?: -1,
                            thumbnailUrl = meta?.thumbnailUrl,
                            albumName = meta?.albumName,
                            liked = true,
                            likedDate = likedTime,
                            inLibrary = likedTime,
                        ),
                    )
                }
            }
        }

        // 2. Masukkan artis baru yang belum ada di DB
        val newArtistIds = merged.favoriteArtists - localBefore.favoriteArtists
        for (artistId in newArtistIds) {
            runCatching {
                val meta = merged.artistMeta[artistId]
                if (artistId.startsWith("UC") && meta != null) {
                    val existing = database.getArtistById(artistId)
                    if (existing == null) {
                        database.insert(
                            ArtistEntity(
                                id = meta.id,
                                name = meta.name,
                                thumbnailUrl = meta.thumbnailUrl,
                                channelId = meta.id,
                                bookmarkedAt = LocalDateTime.now(),
                            ),
                        )
                    } else if (existing.bookmarkedAt == null) {
                        database.update(existing.copy(bookmarkedAt = LocalDateTime.now()))
                    }
                }
            }
        }

        // 3. Masukkan riwayat putar (Event) yang baru — pastikan SongEntity induk ada dulu
        val existingKeys = localBefore.playEvents.mapTo(HashSet()) { it.dedupKey }
        val newEvents = merged.playEvents.filter { it.dedupKey !in existingKeys }.take(400)
        for (ev in newEvents) {
            runCatching {
                val existingSong = database.song(ev.songId).first()?.song
                if (existingSong == null) {
                    val meta = merged.songMeta[ev.songId]
                    database.insert(
                        SongEntity(
                            id = ev.songId,
                            title = ev.songTitle.ifBlank { meta?.title ?: "Lagu Swara" },
                            duration = meta?.duration ?: -1,
                            thumbnailUrl = ev.songThumbnailUrl ?: meta?.thumbnailUrl,
                            albumName = meta?.albumName,
                        ),
                    )
                }
                val ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(ev.playedAtUtcMs), zone)
                database.insert(
                    Event(
                        songId = ev.songId,
                        timestamp = ldt,
                        playTime = ev.durationMs.coerceAtLeast(1_000L),
                    ),
                )
            }
        }

        saveLocalSnapshot(context, merged)
    }

    suspend fun syncWithPeerEndpoint(
        context: Context,
        database: MusicDatabase,
        host: String,
        port: Int,
        authToken: String? = null,
        pinCode: String? = null,
    ): Result<SwaraMergeSummary> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            runCatching {
                _progress.value = SwaraSyncProgress(true, 0.18f, "Menyiapkan data lokal...")
                val local = buildLiveSnapshot(context, database)

                _progress.value = SwaraSyncProgress(true, 0.45f, "Menghubungkan ke $host...")
                val url = URL("http://$host:$port/swara-sync/merge")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 5_000
                    readTimeout = 12_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    if (!authToken.isNullOrBlank()) {
                        setRequestProperty("Authorization", "Bearer $authToken")
                    }
                    if (!pinCode.isNullOrBlank()) {
                        setRequestProperty("X-Swara-Pin", pinCode.trim())
                    }
                }
                conn.outputStream.use { it.write(local.toJson().toByteArray(Charsets.UTF_8)) }

                _progress.value = SwaraSyncProgress(true, 0.72f, "Menerima & menggabungkan data...")
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                conn.disconnect()
                require(code in 200..299 && body.isNotBlank()) {
                    when (code) {
                        401 -> "PIN atau izin perangkat tidak cocok"
                        403 -> "Sinkronisasi pustaka dinonaktifkan di perangkat tujuan"
                        else -> "Gagal terhubung (HTTP $code)"
                    }
                }

                val remote = SwaraSyncDelta.fromJson(body)
                val summary = mergeDeltas(local, remote)

                _progress.value = SwaraSyncProgress(true, 0.90f, "Menyimpan ke database Swara...")
                applyMergedDeltaToDatabase(context, database, local, summary.mergedDelta)

                _progress.value = SwaraSyncProgress(false, 1f, "Selesai")
                summary
            }.also {
                if (it.isFailure) {
                    _progress.value = SwaraSyncProgress(false, 0f, "")
                }
            }
        }
    }
}
