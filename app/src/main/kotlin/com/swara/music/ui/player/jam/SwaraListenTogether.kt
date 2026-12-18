package com.swara.music.ui.player.jam

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.swara.music.utils.rememberPreference
import com.swara.music.ui.player.BackdropBlurTransformation
import com.swara.music.constants.DisableBlurKey
import coil3.request.transformations
import coil3.request.allowHardware
import coil3.request.ImageRequest
import com.swara.music.R
import com.swara.music.playback.PlayerConnection
import com.swara.music.playback.queues.YouTubeQueue
import com.swara.music.playback.queues.ListQueue
import com.swara.music.models.MediaMetadata
import com.swara.music.extensions.toMediaItem
import com.swara.music.ui.component.AppSwitch
import com.swara.music.ui.component.SwaraSheetSurface
import com.swara.music.ui.component.TopToaster
import com.swara.music.ui.player.share.SwaraCodeCodec
import com.swara.music.ui.screens.profile.SwaraAccountStore
import com.swara.music.ui.screens.profile.SwaraGoogleLoginSheet
import com.swara.music.ui.screens.profile.SwaraPublicProfileSheet
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.swara.music.ui.theme.rememberSwaraPalette
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class JamMember(
    val id: String,
    val name: String,
    val isHost: Boolean,
    val canQueue: Boolean = true,
    val username: String = name,
    val photoUrl: String = "",
)

data class JamQueueTrack(
    val id: String,
    val trackId: String,
    val trackTitle: String,
    val trackArtist: String,
    val trackThumb: String,
    val durationMs: Long,
    val addedBy: String,
)

data class JamPublicRoom(
    val code: String,
    val name: String,
    val hostName: String,
    val listeners: Int,
    val trackTitle: String,
    val trackArtist: String,
    val trackThumb: String,
)

data class JamChatMessage(
    val id: String,
    val userId: String,
    val userName: String,
    val text: String,
    val ts: Long,
    val photoUrl: String = "",
    val replyToId: String = "",
    val replyToUser: String = "",
    val replyToText: String = "",
    val roomCode: String = "",
    val roomName: String = "",
    val trackTitle: String = "",
    val trackArtist: String = "",
    val trackThumb: String = "",
)

data class JamSessionUiState(
    val active: Boolean = false,
    val code: String = "",
    val roomName: String = "",
    val isHost: Boolean = false,
    val isPublic: Boolean = true,
    val allCanControl: Boolean = false,
    val allowRequests: Boolean = true,
    val allowGuestQueue: Boolean = true,
    val queuePolicy: String = "ALL",
    val followingRadio: Boolean = true,
    val remainingRequests: Int = 5,
    val members: List<JamMember> = emptyList(),
    val queue: List<JamQueueTrack> = emptyList(),
    val requests: List<JamQueueTrack> = emptyList(),
    val roomMessages: List<JamChatMessage> = emptyList(),
    val trackId: String = "",
    val trackTitle: String = "",
    val trackArtist: String = "",
    val trackThumb: String = "",
    val requestedBy: String = "",
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val isPlaying: Boolean = false,
    val busy: Boolean = false,
    val errorText: String? = null,
)

object SwaraListenTogetherManager {
    private const val BASE_URL = "https://swaraapp.my.id/swara-jam"
    private val JSON = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null
    private var chatStreamJob: Job? = null
    @Volatile private var lastRejoinAtMs: Long = 0L
    @Volatile private var lastSkipAtMs: Long = 0L
    @Volatile private var lastAutoRadioSeedId: String = ""
    @Volatile private var autoRadioBusy: Boolean = false
    private val sseHttp = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private val userId: String = UUID.randomUUID().toString().take(12)
    private var currentUserName: String = "Pendengar"
    private var currentPhotoUrl: String = ""
    private var lastSyncedTrackId: String = ""
    private var lastLocalHostTrackId: String = ""

    private val _state = MutableStateFlow(JamSessionUiState())
    val state: StateFlow<JamSessionUiState> = _state.asStateFlow()

    private val _publicRooms = MutableStateFlow<List<JamPublicRoom>>(emptyList())
    val publicRooms: StateFlow<List<JamPublicRoom>> = _publicRooms.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<JamChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<JamChatMessage>> = _chatMessages.asStateFlow()

    private val _onlineCount = MutableStateFlow(1)
    val onlineCount: StateFlow<Int> = _onlineCount.asStateFlow()

    private fun getJson(endpoint: String): JSONObject? = runCatching {
        val req = Request.Builder().url("$BASE_URL$endpoint").get().build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (raw.isBlank()) null else JSONObject(raw)
        }
    }.getOrNull()

    private fun postJson(endpoint: String, body: JSONObject): JSONObject? = runCatching {
        val req = Request.Builder()
            .url("$BASE_URL$endpoint")
            .post(body.toString().toRequestBody(JSON))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (raw.isBlank()) null else JSONObject(raw)
        }
    }.getOrNull()

    private fun parseTracks(arr: JSONArray?): List<JamQueueTrack> = buildList {
        if (arr == null) return@buildList
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            add(
                JamQueueTrack(
                    id = o.optString("id"),
                    trackId = o.optString("trackId"),
                    trackTitle = o.optString("trackTitle"),
                    trackArtist = o.optString("trackArtist"),
                    trackThumb = o.optString("trackThumb"),
                    durationMs = o.optLong("durationMs", 210000L),
                    addedBy = o.optString("addedBy"),
                ),
            )
        }
    }

    private fun parseMessages(arr: JSONArray?): List<JamChatMessage> = buildList {
        if (arr == null) return@buildList
        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            add(
                JamChatMessage(
                    id = m.optString("id"),
                    userId = m.optString("userId"),
                    userName = m.optString("userName", "Pendengar"),
                    text = m.optString("text"),
                    ts = m.optLong("ts"),
                    photoUrl = m.optString("photoUrl"),
                    replyToId = m.optString("replyToId"),
                    replyToUser = m.optString("replyToUser"),
                    replyToText = m.optString("replyToText"),
                    roomCode = m.optString("roomCode"),
                    roomName = m.optString("roomName"),
                    trackTitle = m.optString("trackTitle"),
                    trackArtist = m.optString("trackArtist"),
                    trackThumb = m.optString("trackThumb"),
                ),
            )
        }
    }

    fun refreshLobby() {
        scope.launch {
            getJson("/rooms?userId=$userId")?.let { obj ->
                if (obj.optBoolean("ok")) {
                    _onlineCount.value = obj.optInt("onlineCount", 1).coerceAtLeast(1)
                    val arr = obj.optJSONArray("rooms")
                    _publicRooms.value = buildList {
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val r = arr.optJSONObject(i) ?: continue
                                add(
                                    JamPublicRoom(
                                        code = r.optString("code"),
                                        name = r.optString("name", "Ruang Dengar Bersama"),
                                        hostName = r.optString("hostName", "Host"),
                                        listeners = r.optInt("listeners", 1),
                                        trackTitle = r.optString("trackTitle"),
                                        trackArtist = r.optString("trackArtist"),
                                        trackThumb = r.optString("trackThumb"),
                                    ),
                                )
                            }
                        }
                    }
                }
            }
            getJson("/chat?userId=$userId")?.let { obj ->
                if (obj.optBoolean("ok")) {
                    _onlineCount.value = obj.optInt("onlineCount", _onlineCount.value).coerceAtLeast(1)
                    _chatMessages.value = parseMessages(obj.optJSONArray("messages"))
                }
            }
        }
    }

    fun startPublicChatStream() {
        if (chatStreamJob?.isActive == true) return
        chatStreamJob = scope.launch {
            while (isActive) {
                runCatching {
                    val req = Request.Builder()
                        .url("$BASE_URL/chat/stream?userId=$userId")
                        .header("Accept", "text/event-stream")
                        .get()
                        .build()
                    sseHttp.newCall(req).execute().use { resp ->
                        val source = resp.body?.source() ?: return@use
                        while (isActive && !source.exhausted()) {
                            val line = source.readUtf8Line() ?: break
                            if (line.startsWith("data:")) {
                                val raw = line.removePrefix("data:").trim()
                                if (raw.startsWith("{")) {
                                    val obj = runCatching { JSONObject(raw) }.getOrNull() ?: continue
                                    val type = obj.optString("type")
                                    val online = obj.optInt("onlineCount", _onlineCount.value)
                                    if (online > 0) _onlineCount.value = online
                                    if (type == "init") {
                                        _chatMessages.value = parseMessages(obj.optJSONArray("messages"))
                                    } else if (type == "chat_message") {
                                        val mObj = obj.optJSONObject("message") ?: continue
                                        val parsed = parseMessages(JSONArray().put(mObj)).firstOrNull() ?: continue
                                        val cur = _chatMessages.value
                                        if (cur.none { it.id == parsed.id }) {
                                            _chatMessages.value = (cur + parsed).takeLast(120)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                delay(2_500L)
            }
        }
    }

    fun stopPublicChatStream() {
        chatStreamJob?.cancel()
        chatStreamJob = null
    }

    private fun maybeFillAutoRadioQueue(code: String, seedTrackId: String) {
        if (code.isBlank() || seedTrackId.isBlank()) return
        if (autoRadioBusy || lastAutoRadioSeedId == seedTrackId) return
        autoRadioBusy = true
        lastAutoRadioSeedId = seedTrackId
        scope.launch {
            try {
                val related = runCatching {
                    YouTube.next(WatchEndpoint(videoId = seedTrackId, playlistId = "RDAMVM$seedTrackId"))
                        .getOrNull()?.items.orEmpty()
                }.getOrDefault(emptyList())
                val picks = related
                    .filter { it.id.isNotBlank() && it.id != seedTrackId }
                    .distinctBy { it.id }
                    .take(45)
                if (picks.isNotEmpty()) {
                    val arr = JSONArray()
                    picks.forEach { song ->
                        arr.put(
                            JSONObject().apply {
                                put("trackId", song.id)
                                put("trackTitle", song.title)
                                put("trackArtist", song.artists.joinToString(", ") { it.name })
                                put("trackThumb", song.thumbnail)
                                put("durationMs", ((song.duration ?: 210).coerceAtLeast(30)) * 1000L)
                            },
                        )
                    }
                    val res = postJson(
                        "/room/queue/add",
                        JSONObject().apply {
                            put("code", code)
                            put("userId", userId)
                            put("userName", "Radio Otomatis")
                            put("autoRadio", true)
                            put("tracks", arr)
                        },
                    )
                    res?.optJSONObject("room")?.let { applyRoomJson(it, isHost = _state.value.isHost) }
                } else {
                    lastAutoRadioSeedId = ""
                }
            } finally {
                autoRadioBusy = false
            }
        }
    }

    fun sendPublicChat(
        userName: String,
        text: String,
        shareCurrentRoom: Boolean = false,
        photoUrl: String = "",
        replyTo: JamChatMessage? = null,
    ) {
        scope.launch {
            val s = _state.value
            val payload = JSONObject().apply {
                put("userId", userId)
                put("userName", userName.ifBlank { currentUserName })
                put("photoUrl", photoUrl.ifBlank { currentPhotoUrl })
                put("text", text.trim())
                if (replyTo != null) {
                    put("replyToId", replyTo.id)
                    put("replyToUser", replyTo.userName)
                    put("replyToText", replyTo.text.take(90))
                }
                if (shareCurrentRoom && s.active) {
                    put("roomCode", s.code)
                    put("roomName", s.roomName)
                    put("trackTitle", s.trackTitle)
                    put("trackArtist", s.trackArtist)
                    put("trackThumb", s.trackThumb)
                }
            }
            postJson("/chat", payload)
            refreshLobby()
        }
    }

    fun sendRoomChat(
        userName: String,
        text: String,
        photoUrl: String = "",
        replyTo: JamChatMessage? = null,
    ) {
        val code = _state.value.code
        if (code.isBlank() || text.isBlank()) return
        scope.launch {
            val res = postJson(
                "/room-chat",
                JSONObject().apply {
                    put("code", code)
                    put("userId", userId)
                    put("userName", userName.ifBlank { currentUserName })
                    put("photoUrl", photoUrl.ifBlank { currentPhotoUrl })
                    put("text", text.trim())
                    if (replyTo != null) {
                        put("replyToId", replyTo.id)
                        put("replyToUser", replyTo.userName)
                        put("replyToText", replyTo.text.take(90))
                    }
                },
            )
            res?.optJSONObject("room")?.let { applyRoomJson(it, _state.value.isHost) }
        }
    }

    fun requestOrAddSong(song: SongItem, userName: String, onDone: (Boolean, String) -> Unit) {
        val s = _state.value
        if (!s.active) return
        scope.launch {
            val endpoint = if (s.isHost || s.allCanControl) "/room/queue/add" else "/room/request"
            val artist = song.artists.joinToString(", ") { it.name }
            val res = postJson(
                endpoint,
                JSONObject().apply {
                    put("code", s.code)
                    put("userId", userId)
                    put("userName", userName.ifBlank { currentUserName })
                    put("trackId", song.id)
                    put("trackTitle", song.title)
                    put("trackArtist", artist)
                    put("trackThumb", song.thumbnail)
                    put("durationMs", ((song.duration ?: 210) * 1000L))
                },
            )
            val ok = res?.optBoolean("ok") == true
            res?.optJSONObject("room")?.let { applyRoomJson(it, s.isHost) }
            val msg = if (ok) {
                if (s.isHost || s.allCanControl) "Ditambahkan ke antrean: ${song.title}" else "Permintaan dikirim: ${song.title}"
            } else {
                res?.optString("error").orEmpty().ifBlank { "Gagal menambahkan lagu" }
            }
            withContext(Dispatchers.Main) { onDone(ok, msg) }
        }
    }

    fun playQueueItemNow(itemId: String, playerConnection: PlayerConnection? = null) {
        val s = _state.value
        if (!s.active || (!s.isHost && !s.allCanControl)) return
        lastSkipAtMs = System.currentTimeMillis()
        scope.launch {
            val res = postJson(
                "/room/queue/play-now",
                JSONObject().apply {
                    put("code", s.code)
                    put("userId", userId)
                    put("itemId", itemId)
                },
            )
            val roomObj = res?.optJSONObject("room")
            if (roomObj != null) {
                applyRoomJson(roomObj, s.isHost)
                val updated = _state.value
                if (updated.trackId.isNotBlank()) {
                    lastSyncedTrackId = updated.trackId
                    lastLocalHostTrackId = updated.trackId
                    val pc = playerConnection
                    if (pc != null) {
                        withContext(Dispatchers.Main) { playRoomQueueOnPlayer(pc, updated) }
                    }
                }
            }
        }
    }

    fun removeQueueItem(itemId: String) {
        val s = _state.value
        if (!s.active || (!s.isHost && !s.allCanControl)) return
        scope.launch {
            val res = postJson(
                "/room/queue/remove",
                JSONObject().apply {
                    put("code", s.code)
                    put("userId", userId)
                    put("itemId", itemId)
                },
            )
            res?.optJSONObject("room")?.let { applyRoomJson(it, s.isHost) }
        }
    }

    fun reorderQueue(fromIndex: Int, toIndex: Int) {
        val s = _state.value
        if (!s.active || (!s.isHost && !s.allCanControl)) return
        if (fromIndex == toIndex || fromIndex !in s.queue.indices || toIndex !in s.queue.indices) return
        scope.launch {
            val res = postJson(
                "/room/queue/reorder",
                JSONObject().apply {
                    put("code", s.code)
                    put("userId", userId)
                    put("fromIndex", fromIndex)
                    put("toIndex", toIndex)
                },
            )
            res?.optJSONObject("room")?.let { applyRoomJson(it, s.isHost) }
        }
    }

    fun approveRequest(requestId: String, playNext: Boolean = false) {
        val s = _state.value
        if (!s.active || (!s.isHost && !s.allCanControl)) return
        scope.launch {
            val res = postJson(
                "/room/request/approve",
                JSONObject().apply {
                    put("code", s.code)
                    put("userId", userId)
                    put("requestId", requestId)
                    put("playNext", playNext)
                },
            )
            res?.optJSONObject("room")?.let { applyRoomJson(it, true) }
        }
    }

    fun rejectRequest(requestId: String) {
        val s = _state.value
        if (!s.active || !s.isHost) return
        scope.launch {
            val res = postJson(
                "/room/request/reject",
                JSONObject().apply {
                    put("code", s.code)
                    put("userId", userId)
                    put("requestId", requestId)
                },
            )
            res?.optJSONObject("room")?.let { applyRoomJson(it, true) }
        }
    }

    private fun playRoomQueueOnPlayer(pc: PlayerConnection, st: JamSessionUiState) {
        if (st.trackId.isBlank()) return
        val items = buildList {
            add(
                MediaMetadata(
                    id = st.trackId,
                    title = st.trackTitle.ifBlank { "Swara Live" },
                    artists = listOf(MediaMetadata.Artist(id = null, name = st.trackArtist.ifBlank { "Swara" })),
                    duration = (st.durationMs / 1000L).toInt().coerceAtLeast(-1),
                    thumbnailUrl = st.trackThumb.ifBlank { null },
                ),
            )
            st.queue.forEach { q ->
                if (q.trackId.isNotBlank() && q.trackId != st.trackId) {
                    add(
                        MediaMetadata(
                            id = q.trackId,
                            title = q.trackTitle.ifBlank { q.trackId },
                            artists = listOf(MediaMetadata.Artist(id = null, name = q.trackArtist.ifBlank { "Swara" })),
                            duration = (q.durationMs / 1000L).toInt().coerceAtLeast(-1),
                            thumbnailUrl = q.trackThumb.ifBlank { null },
                        ),
                    )
                }
            }
        }
        if (items.size > 1) {
            pc.playQueue(
                ListQueue(
                    title = "Dengar Bersama · ${st.roomName.ifBlank { st.code }}",
                    items = items.map { it.toMediaItem() },
                    startIndex = 0,
                ),
            )
        } else {
            // Auto-queue via YouTube radio when host hasn't queued extra songs
            pc.playQueue(YouTubeQueue(WatchEndpoint(videoId = st.trackId)))
        }
    }

    fun skipCurrentTrack(playerConnection: PlayerConnection? = null) {
        val s = _state.value
        if (!s.active || (!s.isHost && !s.allCanControl)) return
        lastSkipAtMs = System.currentTimeMillis()
        scope.launch {
            val res = postJson(
                "/room/queue/skip",
                JSONObject().apply {
                    put("code", s.code)
                    put("userId", userId)
                },
            )
            val roomObj = res?.optJSONObject("room")
            if (roomObj != null) {
                applyRoomJson(roomObj, s.isHost)
                val updated = _state.value
                if (updated.trackId.isNotBlank()) {
                    lastSyncedTrackId = updated.trackId
                    lastLocalHostTrackId = updated.trackId
                    val pc = playerConnection
                    if (pc != null) {
                        withContext(Dispatchers.Main) {
                            playRoomQueueOnPlayer(pc, updated)
                        }
                    }
                }
            } else if (playerConnection != null) {
                // If room queue was empty, advance local auto-radio so host never gets stuck
                withContext(Dispatchers.Main) {
                    runCatching { playerConnection.player.seekToNext() }
                }
            }
        }
    }

    fun updateRoomSettings(
        roomName: String? = null,
        isPublic: Boolean? = null,
        allCanControl: Boolean? = null,
        allowRequests: Boolean? = null,
        kickUserId: String? = null,
        rotateCode: Boolean = false,
    ) {
        val s = _state.value
        if (!s.active || !s.isHost) return
        scope.launch {
            val res = postJson(
                "/room/settings",
                JSONObject().apply {
                    put("code", s.code)
                    put("userId", userId)
                    if (roomName != null) put("roomName", roomName)
                    if (isPublic != null) put("isPublic", isPublic)
                    if (allCanControl != null) put("allCanControl", allCanControl)
                    if (allowRequests != null) put("allowRequests", allowRequests)
                    if (kickUserId != null) put("kickUserId", kickUserId)
                    if (rotateCode) put("rotateCode", true)
                },
            )
            res?.optJSONObject("room")?.let { applyRoomJson(it, true) }
        }
    }

    fun setFollowingRadio(follow: Boolean, playerConnection: PlayerConnection?) {
        if (follow) lastRejoinAtMs = System.currentTimeMillis()
        _state.value = _state.value.copy(followingRadio = follow)
        if (follow && playerConnection != null) {
            val s = _state.value
            if (s.trackId.isNotBlank()) {
                scope.launch(Dispatchers.Main) {
                    val currentId = playerConnection.mediaMetadata.value?.id.orEmpty()
                    if (currentId != s.trackId) {
                        lastSyncedTrackId = s.trackId
                        playRoomQueueOnPlayer(playerConnection, s)
                        delay(700)
                    }
                    runCatching {
                        playerConnection.player.seekTo(s.positionMs.coerceAtLeast(0L))
                        if (s.isPlaying) playerConnection.player.play()
                    }
                }
            }
        }
    }

    fun createRoom(
        playerConnection: PlayerConnection?,
        hostName: String,
        roomName: String = "",
        isPublic: Boolean = true,
        allCanControl: Boolean = false,
        allowGuestQueue: Boolean = true,
        photoUrl: String = "",
    ) {
        currentUserName = hostName.ifBlank { "Host" }
        currentPhotoUrl = photoUrl
        val resolvedRoomName = roomName.trim().ifBlank { "Ruang $currentUserName" }
        scope.launch {
            _state.value = _state.value.copy(busy = true, errorText = null)
            val meta = playerConnection?.mediaMetadata?.value
            val pos = withContext(Dispatchers.Main) { playerConnection?.player?.currentPosition ?: 0L }
            val dur = withContext(Dispatchers.Main) { playerConnection?.player?.duration?.takeIf { it > 0L } ?: ((meta?.duration ?: 210) * 1000L) }
            val body = JSONObject().apply {
                put("userId", userId)
                put("userName", currentUserName)
                put("photoUrl", currentPhotoUrl)
                put("roomName", resolvedRoomName)
                put("isPublic", isPublic)
                put("allCanControl", allCanControl)
                put("allowGuestQueue", allowGuestQueue)
                put("allowRequests", allowGuestQueue)
                put("trackId", meta?.id.orEmpty())
                put("trackTitle", meta?.title.orEmpty())
                put("trackArtist", meta?.artists?.joinToString(", ") { it.name }.orEmpty())
                put("trackThumb", meta?.thumbnailUrl.orEmpty())
                put("durationMs", dur)
                put("positionMs", pos)
            }
            val res = postJson("/create", body)
            val room = res?.optJSONObject("room")
            if (res?.optBoolean("ok") == true && room != null) {
                lastLocalHostTrackId = meta?.id.orEmpty()
                lastSyncedTrackId = meta?.id.orEmpty()
                applyRoomJson(room, isHost = true, forceFollowing = true)
                startSyncLoop(playerConnection)
                refreshLobby()
            } else {
                _state.value = _state.value.copy(busy = false, errorText = "Gagal membuat ruang. Periksa koneksi internet.")
            }
        }
    }

    fun joinRoom(
        codeInput: String,
        playerConnection: PlayerConnection?,
        guestName: String,
        photoUrl: String = "",
    ) {
        val code = codeInput.trim().uppercase()
        if (code.length < 4) {
            _state.value = _state.value.copy(errorText = "Masukkan kode ruang 6 karakter")
            return
        }
        currentUserName = guestName.ifBlank { "Teman" }
        currentPhotoUrl = photoUrl
        scope.launch {
            _state.value = _state.value.copy(busy = true, errorText = null)
            val res = postJson(
                "/join",
                JSONObject().apply {
                    put("code", code)
                    put("userId", userId)
                    put("userName", currentUserName)
                    put("photoUrl", currentPhotoUrl)
                },
            )
            val room = res?.optJSONObject("room")
            if (res?.optBoolean("ok") == true && room != null) {
                lastSyncedTrackId = ""
                applyRoomJson(room, isHost = false, forceFollowing = true)
                startSyncLoop(playerConnection)
                // Immediately jump into live radio track & timestamp
                setFollowingRadio(true, playerConnection)
            } else {
                _state.value = _state.value.copy(busy = false, errorText = "Ruang $code tidak ditemukan atau sudah berakhir.")
            }
        }
    }

    fun leaveRoom(endRoom: Boolean = false) {
        val code = _state.value.code
        pollJob?.cancel()
        pollJob = null
        lastSyncedTrackId = ""
        lastLocalHostTrackId = ""
        _state.value = JamSessionUiState()
        if (code.isNotBlank()) {
            scope.launch {
                postJson(
                    "/leave",
                    JSONObject().apply {
                        put("code", code)
                        put("userId", userId)
                        put("endRoom", endRoom)
                    },
                )
                refreshLobby()
            }
        }
    }

    private fun applyRoomJson(room: JSONObject, isHost: Boolean, forceFollowing: Boolean? = null) {
        val membersArr = room.optJSONArray("members")
        val members = buildList {
            if (membersArr != null) {
                for (i in 0 until membersArr.length()) {
                    val m = membersArr.optJSONObject(i) ?: continue
                    add(
                        JamMember(
                            id = m.optString("id"),
                            name = m.optString("name", "Teman"),
                            isHost = m.optBoolean("isHost", false),
                            canQueue = m.optBoolean("canQueue", true),
                            username = m.optString("username", m.optString("name", "Teman")),
                            photoUrl = m.optString("photoUrl"),
                        ),
                    )
                }
            }
        }
        val prev = _state.value
        _state.value = JamSessionUiState(
            active = true,
            code = room.optString("code"),
            roomName = room.optString("name", "Ruang Dengar Bersama"),
            isHost = isHost,
            isPublic = room.optBoolean("isPublic", true),
            allCanControl = room.optBoolean("allCanControl", false),
            allowRequests = room.optBoolean("allowRequests", true),
            allowGuestQueue = room.optBoolean("allowGuestQueue", true),
            queuePolicy = room.optString("queuePolicy", "ALL"),
            followingRadio = forceFollowing ?: prev.followingRadio,
            remainingRequests = room.optInt("remainingRequests", prev.remainingRequests),
            members = members,
            queue = parseTracks(room.optJSONArray("queue")),
            requests = parseTracks(room.optJSONArray("requests")),
            roomMessages = parseMessages(room.optJSONArray("roomChat")),
            trackId = room.optString("trackId"),
            trackTitle = room.optString("trackTitle"),
            trackArtist = room.optString("trackArtist"),
            trackThumb = room.optString("trackThumb"),
            requestedBy = room.optString("requestedBy"),
            durationMs = room.optLong("durationMs", 0L),
            positionMs = room.optLong("positionMs", 0L),
            isPlaying = room.optBoolean("isPlaying", false),
            busy = false,
            errorText = null,
        )
    }

    private fun startSyncLoop(playerConnection: PlayerConnection?) {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive && _state.value.active) {
                val cur = _state.value
                val body = JSONObject().apply {
                    put("code", cur.code)
                    put("userId", userId)
                    put("userName", currentUserName)
                    put("photoUrl", currentPhotoUrl)
                }
                val pc = playerConnection
                val localMeta = pc?.mediaMetadata?.value
                val localIsPlaying = if (pc != null) withContext(Dispatchers.Main) { pc.player.isPlaying } else false
                val localPos = if (pc != null) withContext(Dispatchers.Main) { pc.player.currentPosition } else 0L
                val localDur = if (pc != null) withContext(Dispatchers.Main) {
                    pc.player.duration.takeIf { it > 0L } ?: ((localMeta?.duration ?: 210) * 1000L)
                } else 210000L

                // If host (or allowed controller) plays a NEW song locally while following, push it to the radio clock.
                // Never push stale track while a skip is in progress (7.5s grace window).
                val inSkipGrace = (System.currentTimeMillis() - lastSkipAtMs) < 7_500L
                val canPush = (cur.isHost || cur.allCanControl) && cur.followingRadio && !inSkipGrace
                if (canPush && localMeta != null && localMeta.id.isNotBlank() && localMeta.id != lastLocalHostTrackId && localMeta.id != cur.trackId) {
                    lastLocalHostTrackId = localMeta.id
                    lastSyncedTrackId = localMeta.id
                    body.put("pushTrack", true)
                    body.put("trackId", localMeta.id)
                    body.put("trackTitle", localMeta.title)
                    body.put("trackArtist", localMeta.artists.joinToString(", ") { it.name })
                    body.put("trackThumb", localMeta.thumbnailUrl.orEmpty())
                    body.put("durationMs", localDur)
                    body.put("positionMs", localPos)
                }

                val res = postJson("/sync", body)
                val room = res?.optJSONObject("room")
                if (room != null) {
                    applyRoomJson(room, isHost = cur.isHost)
                    val updated = _state.value
                    if (updated.active && updated.trackId.isNotBlank() && updated.queue.isEmpty()) {
                        val isLeader = updated.isHost || updated.members.firstOrNull()?.id == userId
                        if (isLeader) {
                            maybeFillAutoRadioQueue(updated.code, updated.trackId)
                        }
                    }
                    val rTrack = updated.trackId
                    val rPos = updated.positionMs
                    val rPlaying = updated.isPlaying

                    if (pc != null && rTrack.isNotBlank() && updated.followingRadio) {
                        val curLocalId = pc.mediaMetadata.value?.id.orEmpty()
                        val livePlayWhenReady = withContext(Dispatchers.Main) { pc.player.playWhenReady }
                        val liveIsPlaying = withContext(Dispatchers.Main) { pc.player.isPlaying }
                        // Respect manual pause/cut: check LIVE playWhenReady right after /sync returns so
                        // pausing never gets overwritten by auto-play!
                        val inRejoinGrace = (System.currentTimeMillis() - lastRejoinAtMs) < 5_000L
                        val inSkipWindow = (System.currentTimeMillis() - lastSkipAtMs) < 5_000L
                        if (!inRejoinGrace && !inSkipWindow && curLocalId == rTrack && (!livePlayWhenReady || !localIsPlaying) && rPlaying && lastSyncedTrackId == rTrack) {
                            _state.value = _state.value.copy(followingRadio = false)
                        } else {
                            withContext(Dispatchers.Main) {
                                if (rTrack != curLocalId) {
                                    lastSyncedTrackId = rTrack
                                    lastLocalHostTrackId = rTrack
                                    playRoomQueueOnPlayer(pc, _state.value)
                                } else if (pc.player.playWhenReady) {
                                    val drift = abs(pc.player.currentPosition - rPos)
                                    if (drift > 3_500L) {
                                        pc.player.seekTo(rPos.coerceAtLeast(0L))
                                    }
                                    if (rPlaying && !liveIsPlaying) {
                                        pc.player.play()
                                    }
                                } else if (!inRejoinGrace && !inSkipWindow) {
                                    _state.value = _state.value.copy(followingRadio = false)
                                }
                            }
                        }
                    }
                } else if (res != null && res.optString("error") == "room_not_found") {
                    _state.value = JamSessionUiState(errorText = "Ruang telah berakhir.")
                    break
                }
                delay(3_500L)
            }
        }
    }
}

@Composable
fun SwaraListenTogetherSheet(
    playerConnection: PlayerConnection?,
    onDismiss: () -> Unit,
    userName: String = "",
    initialJoinCode: String? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val account by SwaraAccountStore.state.collectAsState()
    LaunchedEffect(Unit) { SwaraAccountStore.load(context) }

    if (!account.loggedIn) {
        SwaraGoogleLoginSheet(onDismiss = onDismiss)
        return
    }

    val myName = account.username.ifBlank { account.displayName }.ifBlank { userName }.ifBlank { "Pendengar" }
    val ui by SwaraListenTogetherManager.state.collectAsState()
    val publicRooms by SwaraListenTogetherManager.publicRooms.collectAsState()

    var joinInput by remember { mutableStateOf(initialJoinCode.orEmpty()) }
    var showCreateForm by remember { mutableStateOf(false) }
    var roomNameInput by remember { mutableStateOf("Ruang $myName") }
    var optShowPublic by remember { mutableStateOf(true) }
    var optAllControl by remember { mutableStateOf(false) }
    var optAllowRequest by remember { mutableStateOf(true) }

    var showRoomMenu by remember { mutableStateOf(false) }
    var editingRoomName by remember { mutableStateOf(false) }
    var roomNameEditDraft by remember(ui.roomName) { mutableStateOf(ui.roomName) }
    var showMembersSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showRequestSearchSheet by remember { mutableStateOf(false) }
    var showHostRequestsSheet by remember { mutableStateOf(false) }
    var showInviteQr by remember { mutableStateOf(false) }
    var chatExpanded by remember { mutableStateOf(true) }
    var roomChatInput by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<JamChatMessage?>(null) }
    var viewingProfileHandle by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(Unit) {
        SwaraListenTogetherManager.refreshLobby()
        if (!initialJoinCode.isNullOrBlank() && !ui.active) {
            SwaraListenTogetherManager.joinRoom(initialJoinCode, playerConnection, myName, account.photoUri)
        }
    }

    val (disableBlur) = rememberPreference(DisableBlurKey, defaultValue = false)
    val blurEnabled = !disableBlur
    val cardGlassBg = if (blurEnabled) Color(0xFF17171F).copy(alpha = 0.62f) else Color(0xFF17171F)
    val cardGlassBorder = if (blurEnabled) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.05f)
    val chipGlassBg = if (blurEnabled) Color(0xFF23232E).copy(alpha = 0.68f) else Color(0xFF23232E)

    SwaraSheetSurface(
        title = if (ui.active) ui.roomName else stringResource(R.string.swara_jam_title),
        badgeText = if (ui.active) "${ui.members.size} pendengar" else null,
        allowExpandFullScreen = true,
        frostedBlur = true,
        onDismiss = onDismiss,
    ) {
        val roomScrollState = rememberScrollState()
        LaunchedEffect(ui.roomMessages.size) {
            if (ui.active && ui.roomMessages.isNotEmpty()) {
                roomScrollState.animateScrollTo(roomScrollState.maxValue)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(roomScrollState),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (ui.active) {
                // 1. Live Radio Now Playing Card + Blurred Cover Atmosphere + Progress + Overflow Menu
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardGlassBg)
                        .border(1.dp, cardGlassBorder, RoundedCornerShape(18.dp)),
                ) {
                    if (blurEnabled && ui.trackThumb.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(ui.trackThumb)
                                .size(64)
                                .allowHardware(false)
                                .transformations(BackdropBlurTransformation(radiusPx = 10))
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color(0xFF0E0E15).copy(alpha = 0.72f)),
                        )
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                    ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF23232E)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (ui.trackThumb.isNotBlank()) {
                                AsyncImage(
                                    model = ui.trackThumb,
                                    contentDescription = ui.trackTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Text("((•))", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = ui.trackTitle.ifBlank { "Belum ada lagu yang diputar" },
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (ui.trackArtist.isNotBlank()) {
                                    "${ui.trackArtist} · Diminta ${ui.requestedBy.ifBlank { "Host" }}"
                                } else {
                                    "Kode ruang ${ui.code} · Radio Live"
                                },
                                color = Color(0xFF9CA3AF),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF23232E))
                                .clickable { showRoomMenu = !showRoomMenu },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("⋯", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        }
                    }

                    if (ui.durationMs > 0L) {
                        var livePosMs by remember(ui.trackId, ui.positionMs, ui.isPlaying) { mutableStateOf(ui.positionMs) }
                        LaunchedEffect(ui.trackId, ui.positionMs, ui.isPlaying, ui.durationMs) {
                            livePosMs = ui.positionMs
                            if (ui.isPlaying) {
                                while (livePosMs < ui.durationMs) {
                                    delay(1_000L)
                                    livePosMs = (livePosMs + 1_000L).coerceAtMost(ui.durationMs)
                                }
                            }
                        }
                        val frac = (livePosMs.toFloat() / ui.durationMs.toFloat()).coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                            LinearProgressIndicator(
                                progress = { frac },
                                color = Color.White,
                                trackColor = Color(0xFF2B2B38),
                                modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(formatJamDuration(livePosMs), color = Color(0xFF9CA3AF), fontSize = 10.5.sp)
                                Text(formatJamDuration(ui.durationMs), color = Color(0xFF9CA3AF), fontSize = 10.5.sp)
                            }
                        }
                    }
                }

                }

                // 2. "Kamu berhenti mengikuti ruang" + "Ikuti lagi" bar (when user paused/unfollowed locally)
                if (!ui.followingRadio) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF1F1F2B))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text("Kamu berhenti mengikuti ruang", color = Color(0xFFD1D5DB), fontSize = 12.5.sp)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable {
                                    SwaraListenTogetherManager.setFollowingRadio(true, playerConnection)
                                    TopToaster.show(text = "Kembali mengikuti siaran ruang", iconRes = R.drawable.ic_mochy_mark)
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text("Ikuti lagi", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                // 3. Clean Overflow Room Menu (Host Settings + Leave/End)
                if (showRoomMenu) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF191923))
                            .border(1.dp, Color(0xFF2B2B38), RoundedCornerShape(16.dp)),
                    ) {
                        if (ui.isHost) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingRoomName = !editingRoomName }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Text("Nama ruang", color = Color.White, fontSize = 13.5.sp)
                                Text(ui.roomName, color = Color(0xFF9CA3AF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (editingRoomName) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                                ) {
                                    OutlinedTextField(
                                        value = roomNameEditDraft,
                                        onValueChange = { roomNameEditDraft = it.take(40) },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Color.White, unfocusedBorderColor = Color(0xFF2B2B36),
                                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color.White)
                                            .clickable {
                                                SwaraListenTogetherManager.updateRoomSettings(roomName = roomNameEditDraft)
                                                editingRoomName = false
                                            }
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                    ) {
                                        Text("Simpan", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                            HorizontalDivider(color = Color(0xFF252532))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text("Tampilkan di Ruang aktif", color = Color.White, fontSize = 13.5.sp)
                                AppSwitch(
                                    checked = ui.isPublic,
                                    onCheckedChange = { SwaraListenTogetherManager.updateRoomSettings(isPublic = it) },
                                )
                            }
                            HorizontalDivider(color = Color(0xFF252532))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text("Semua boleh mengatur musik", color = Color.White, fontSize = 13.5.sp)
                                AppSwitch(
                                    checked = ui.allCanControl,
                                    onCheckedChange = { SwaraListenTogetherManager.updateRoomSettings(allCanControl = it) },
                                )
                            }
                            HorizontalDivider(color = Color(0xFF252532))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text("Anggota boleh minta lagu", color = Color.White, fontSize = 13.5.sp)
                                AppSwitch(
                                    checked = ui.allowRequests,
                                    onCheckedChange = { SwaraListenTogetherManager.updateRoomSettings(allowRequests = it) },
                                )
                            }
                            HorizontalDivider(color = Color(0xFF252532))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        SwaraListenTogetherManager.updateRoomSettings(rotateCode = true)
                                        TopToaster.show(text = "Kode ruang diperbarui", iconRes = R.drawable.ic_mochy_mark)
                                        showRoomMenu = false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Text("Ganti kode ruang", color = Color.White, fontSize = 13.5.sp)
                            }
                            HorizontalDivider(color = Color(0xFF252532))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    SwaraListenTogetherManager.leaveRoom(endRoom = ui.isHost)
                                    showRoomMenu = false
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = "Keluar dari ruang",
                                color = Color(0xFFF87171),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                            )
                        }
                    }
                }

                // 4. Member Avatars Row (+N lainnya) — Tap any avatar to view Public Profile!
                val displayMembers = ui.members.ifEmpty {
                    listOf(JamMember(id = "self", name = myName, isHost = ui.isHost, username = myName, photoUrl = account.photoUri))
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                ) {
                    displayMembers.take(12).forEach { m ->
                        val isSelf = m.name.equals(myName, ignoreCase = true)
                        val avatarUrl = if (isSelf && account.photoUri.isNotBlank()) account.photoUri else m.photoUrl
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable { viewingProfileHandle = m.username to avatarUrl },
                        ) {
                            Box(modifier = Modifier.size(46.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .align(Alignment.BottomCenter)
                                        .clip(CircleShape)
                                        .background(if (m.isHost) Color(0xFF9A6B42) else Color(0xFF2A2A36)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (avatarUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = if (avatarUrl.contains("://")) avatarUrl else "file://$avatarUrl",
                                            contentDescription = m.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Text(m.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    }
                                }
                                if (m.isHost) {
                                    Text("♛", color = Color(0xFFFACC15), fontSize = 14.sp, modifier = Modifier.align(Alignment.TopEnd))
                                }
                            }
                            Text(
                                text = if (isSelf) "Kamu" else m.name.take(9),
                                color = Color(0xFFD1D5DB),
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                    }
                    if (displayMembers.size > 12 || displayMembers.isNotEmpty()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable { showMembersSheet = true },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1F1F29))
                                    .border(1.dp, Color(0xFF323242), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (displayMembers.size > 12) "+${displayMembers.size - 12}" else "${displayMembers.size}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                )
                            }
                            Text("Anggota", color = Color(0xFF9CA3AF), fontSize = 11.sp)
                        }
                    }
                }

                // 5. 4 Circular Action Buttons: Berikutnya, Minta/Tambah lagu, Permintaan (Host), Undang
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    val actions = buildList {
                        add(Triple("queue", "Berikutnya") { showQueueSheet = true })
                        add(Triple("add", if (ui.isHost || ui.allCanControl) "Tambah lagu" else "Minta lagu") { showRequestSearchSheet = true })
                        if (ui.isHost) {
                            val reqLabel = if (ui.requests.isNotEmpty()) "Permintaan (${ui.requests.size})" else "Permintaan"
                            add(Triple("requests", reqLabel) { showHostRequestsSheet = true })
                        }
                        add(Triple("invite", "Undang") { showInviteQr = !showInviteQr })
                    }
                    actions.forEach { (kind, label, act) ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.clickable { act() },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1D1D26))
                                    .border(1.dp, Color(0xFF2B2B38), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                SwaraJamActionIcon(kind = kind, tint = Color.White)
                            }
                            Text(label, color = Color(0xFFD1D5DB), fontSize = 11.5.sp)
                        }
                    }
                }

                // Invite QR Card
                if (showInviteQr) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF16161F))
                            .padding(16.dp),
                    ) {
                        Text("Undang ke ruang", color = Color(0xFF9CA3AF), fontSize = 12.sp)
                        Text(ui.code, color = Color(0xFFFACC15), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp)
                        JamInviteQrBox(code = ui.code)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .clickable {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "Gabung Dengar Bersama di Swara!\nRuang: ${ui.roomName}\nKode: ${ui.code}\nhttps://swaraapp.my.id/jam/${ui.code}",
                                            )
                                        }
                                        context.startActivity(Intent.createChooser(share, "Bagikan Ruang"))
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("Bagikan tautan", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF23232E))
                                    .clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Kode Ruang Swara", ui.code))
                                        TopToaster.show(text = "Kode ${ui.code} disalin", iconRes = R.drawable.ic_mochy_mark)
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("Salin kode", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        var sharedToChat by remember { mutableStateOf(false) }
                        LaunchedEffect(sharedToChat) {
                            if (sharedToChat) {
                                delay(3_000L)
                                sharedToChat = false
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (sharedToChat) Color(0xFF166534) else Color(0xFF23232E))
                                .clickable {
                                    SwaraListenTogetherManager.sendPublicChat(myName, "", shareCurrentRoom = true, photoUrl = account.photoUri)
                                    sharedToChat = true
                                    TopToaster.show(text = "Berhasil dikirim ke Obrolan Umum ✓", iconRes = R.drawable.ic_mochy_mark)
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SwaraRadioWaveIcon(tint = Color.White, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (sharedToChat) "Berhasil dikirim ke Obrolan umum ✓" else "Kirim ke Obrolan umum",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                )
                            }
                        }
                    }
                }

                // 6. Collapsible Room Chat (with Reply quotes & clickable avatars)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { chatExpanded = !chatExpanded }
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Obrolan ruang", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Text(if (chatExpanded) "⌄" else "⌃", color = Color(0xFF9CA3AF), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                if (chatExpanded) {
                    if (ui.roomMessages.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Belum ada pesan.", color = Color(0xFF6B7280), fontSize = 13.sp)
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ui.roomMessages.forEach { m ->
                                val isMineMsg = m.userName.equals(myName, ignoreCase = true)
                                val pic = if (isMineMsg && account.photoUri.isNotBlank()) account.photoUri else m.photoUrl
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF262634))
                                            .clickable { viewingProfileHandle = m.userName to pic },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (pic.isNotBlank()) {
                                            AsyncImage(
                                                model = if (pic.contains("://")) pic else "file://$pic",
                                                contentDescription = m.userName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Text(m.userName.take(1).uppercase(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(cardGlassBg)
                                            .border(1.dp, cardGlassBorder, RoundedCornerShape(14.dp))
                                            .clickable { replyingTo = m }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Text("@${m.userName}", color = Color(0xFF9CA3AF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        if (m.replyToUser.isNotBlank() && m.replyToText.isNotBlank()) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(0xFF22222E))
                                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                            ) {
                                                Text("@${m.replyToUser}", color = Color(0xFF9CA3AF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                Text(m.replyToText, color = Color(0xFFD1D5DB), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        Text(m.text, color = Color.White, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (showCreateForm) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = roomNameInput,
                        onValueChange = { roomNameInput = it.take(40) },
                        singleLine = true,
                        label = { Text("Nama ruang", color = Color(0xFF9CA3AF)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.White, unfocusedBorderColor = Color(0xFF2B2B36),
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Tampilkan di Ruang aktif", color = Color.White, fontSize = 14.sp)
                        AppSwitch(checked = optShowPublic, onCheckedChange = { optShowPublic = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Semua boleh mengatur musik", color = Color.White, fontSize = 14.sp)
                        AppSwitch(checked = optAllControl, onCheckedChange = { optAllControl = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Anggota boleh minta lagu", color = Color.White, fontSize = 14.sp)
                        AppSwitch(checked = optAllowRequest, onCheckedChange = { optAllowRequest = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF1E1E28))
                                .clickable { showCreateForm = false }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Batal", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .clickable(enabled = !ui.busy) {
                                    SwaraListenTogetherManager.createRoom(
                                        playerConnection = playerConnection,
                                        hostName = myName,
                                        roomName = roomNameInput,
                                        isPublic = optShowPublic,
                                        allCanControl = optAllControl,
                                        allowGuestQueue = optAllowRequest,
                                        photoUrl = account.photoUri,
                                    )
                                    showCreateForm = false
                                }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Buat", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            } else {
                // Lobby: Create Room + Join by Code + Active Public Rooms
                var showJamQrScanner by remember { mutableStateOf(false) }
                if (showJamQrScanner) {
                    com.swara.music.ui.player.share.SwaraUniversalScannerSheet(
                        playerConnection = playerConnection,
                        onRoomCodeScanned = { code ->
                            showJamQrScanner = false
                            SwaraListenTogetherManager.joinRoom(code, playerConnection, myName, account.photoUri)
                        },
                        onBlendCodeScanned = { code ->
                            showJamQrScanner = false
                            SwaraListenTogetherManager.joinRoom(code, playerConnection, myName, account.photoUri)
                        },
                        onDismiss = { showJamQrScanner = false },
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .clickable { showCreateForm = true }
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+ Buat ruang", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardGlassBg)
                        .border(1.dp, cardGlassBorder, RoundedCornerShape(14.dp))
                        .clickable { showJamQrScanner = true }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Pindai QR Ruang", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = joinInput,
                        onValueChange = { joinInput = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(6) },
                        singleLine = true,
                        placeholder = { Text("Masukkan kode ruang 6 karakter", color = Color(0xFF6B7280), fontSize = 13.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.White, unfocusedBorderColor = Color(0xFF2B2B36),
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF23232E))
                            .clickable(enabled = !ui.busy && joinInput.length >= 4) {
                                SwaraListenTogetherManager.joinRoom(joinInput, playerConnection, myName, account.photoUri)
                            }
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                    ) {
                        Text(stringResource(R.string.swara_jam_join_btn), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                ui.errorText?.let { Text(it, color = Color(0xFFF87171), fontSize = 12.sp) }

                Text("Ruang aktif", color = Color(0xFF9CA3AF), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                if (publicRooms.isEmpty()) {
                    Text("Belum ada ruang aktif. Buat ruang pertamamu!", color = Color(0xFF6B7280), fontSize = 12.5.sp)
                } else {
                    publicRooms.forEach { room ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF17171F))
                                .clickable { SwaraListenTogetherManager.joinRoom(room.code, playerConnection, myName, account.photoUri) }
                                .padding(12.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF24242F)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (room.trackThumb.isNotBlank()) {
                                    AsyncImage(model = room.trackThumb, contentDescription = room.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Text("((•))", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(room.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("@${room.hostName} · ${room.listeners} pendengar", color = Color(0xFF9CA3AF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Box(
                                modifier = Modifier.clip(CircleShape).background(Color.White).padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text("Gabung", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }
        }

        // Fixed Bottom Input Bar with imePadding() + Reply banner
        if (ui.active) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                replyingTo?.let { rep ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(chipGlassBg)
                            .border(1.dp, cardGlassBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Membalas @${rep.userName}", color = Color(0xFF9CA3AF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(rep.text, color = Color(0xFFD1D5DB), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            "✕",
                            color = Color(0xFF9CA3AF),
                            fontSize = 14.sp,
                            modifier = Modifier.clickable { replyingTo = null }.padding(4.dp),
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = roomChatInput,
                        onValueChange = { roomChatInput = it.take(240) },
                        singleLine = true,
                        placeholder = { Text("Tulis pesan", color = Color(0xFF6B7280), fontSize = 13.5.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color(0xFF2B2B36),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(if (roomChatInput.isNotBlank()) Color.White else Color(0xFF262632))
                            .clickable {
                                if (roomChatInput.isNotBlank()) {
                                    SwaraListenTogetherManager.sendRoomChat(myName, roomChatInput, account.photoUri, replyingTo)
                                    roomChatInput = ""
                                    replyingTo = null
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "↑",
                            color = if (roomChatInput.isNotBlank()) Color.Black else Color(0xFF9CA3AF),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                        )
                    }
                }
            }
        }
    }

    // Sub-sheets: Queue ("Berikutnya"), Song Request Search ("Minta lagu"), Host Requests, Members, Public Profile
    if (showQueueSheet && ui.active) {
        SwaraSheetSurface(
            title = "Berikutnya",
            badgeText = "${ui.queue.size + if (ui.trackId.isNotBlank()) 1 else 0} lagu",
            onDismiss = { showQueueSheet = false },
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (ui.trackId.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF1D1D28))
                            .padding(10.dp),
                    ) {
                        AsyncImage(
                            model = ui.trackThumb,
                            contentDescription = ui.trackTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF282836)),
                        )
                        Column(Modifier.weight(1f)) {
                            Text("Sedang diputar", color = Color(0xFFFACC15), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(ui.trackTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${ui.trackArtist} · Diminta ${ui.requestedBy}", color = Color(0xFF9CA3AF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if ((ui.isHost || ui.allCanControl) && ui.queue.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .clickable { SwaraListenTogetherManager.skipCurrentTrack(playerConnection) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text("Lewati", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
                if (ui.queue.isEmpty()) {
                    Text("Belum ada lagu berikutnya di antrean.", color = Color(0xFF9CA3AF), fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    val canEditQ = ui.isHost || ui.allCanControl
                    val qPrimaryText = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White
                    val qChipBg = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFFE5E7EE) else Color(0xFF262632)
                    val rowHeightPx = with(androidx.compose.ui.platform.LocalDensity.current) { 54.dp.toPx() }
                    var draggingIdx by remember { mutableStateOf<Int?>(null) }
                    var dragAccumPx by remember { mutableStateOf(0f) }
                    ui.queue.forEachIndexed { idx, item ->
                        val isDragging = draggingIdx == idx
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    if (isDragging) {
                                        translationY = dragAccumPx
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                    }
                                }
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isDragging) qChipBg.copy(alpha = 0.7f) else Color.Transparent)
                                .clickable(enabled = canEditQ) { SwaraListenTogetherManager.playQueueItemNow(item.id, playerConnection) }
                                .padding(vertical = 5.dp, horizontal = 2.dp),
                        ) {
                            AsyncImage(
                                model = item.trackThumb,
                                contentDescription = item.trackTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF24242F)),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(item.trackTitle, color = qPrimaryText, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${item.addedBy} · ${item.trackArtist}", color = Color(0xFF9CA3AF), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (canEditQ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(qChipBg)
                                        .pointerInput(item.id, ui.queue.size) {
                                            detectVerticalDragGestures(
                                                onDragStart = {
                                                    draggingIdx = idx
                                                    dragAccumPx = 0f
                                                },
                                                onDragEnd = {
                                                    val curIdx = draggingIdx
                                                    if (curIdx != null) {
                                                        val steps = (dragAccumPx / rowHeightPx).toInt()
                                                        val targetIdx = (curIdx + steps).coerceIn(0, ui.queue.lastIndex)
                                                        if (targetIdx != curIdx) {
                                                            SwaraListenTogetherManager.reorderQueue(curIdx, targetIdx)
                                                        }
                                                    }
                                                    draggingIdx = null
                                                    dragAccumPx = 0f
                                                },
                                                onDragCancel = {
                                                    draggingIdx = null
                                                    dragAccumPx = 0f
                                                },
                                                onVerticalDrag = { _, dragAmount ->
                                                    dragAccumPx += dragAmount
                                                },
                                            )
                                        },
                                    contentAlignment = Alignment.Center,
                                ) { Text("≡", color = qPrimaryText, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                                Box(
                                    modifier = Modifier.size(26.dp).clip(CircleShape).background(qChipBg).clickable { SwaraListenTogetherManager.removeQueueItem(item.id) },
                                    contentAlignment = Alignment.Center,
                                ) { Text("✕", color = qPrimaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRequestSearchSheet && ui.active) {
        var q by remember { mutableStateOf("") }
        var searching by remember { mutableStateOf(false) }
        var results by remember { mutableStateOf<List<SongItem>>(emptyList()) }

        LaunchedEffect(q) {
            val trimmed = q.trim()
            if (trimmed.length < 2) {
                results = emptyList()
                return@LaunchedEffect
            }
            delay(350)
            searching = true
            results = withContext(Dispatchers.IO) {
                YouTube.search(trimmed, YouTube.SearchFilter.FILTER_SONG)
                    .getOrNull()?.items.orEmpty()
                    .filterIsInstance<SongItem>()
                    .take(12)
            }
            searching = false
        }

        SwaraSheetSurface(
            title = if (ui.isHost || ui.allCanControl) "Tambah lagu" else "Minta lagu",
            subtitle = if (ui.isHost || ui.allCanControl) "Lagu langsung masuk antrean ruang" else "Sisa ${ui.remainingRequests} permintaan",
            onDismiss = { showRequestSearchSheet = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    singleLine = true,
                    placeholder = { Text("Cari lagu...", color = Color(0xFF6B7280), fontSize = 13.5.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.White, unfocusedBorderColor = Color(0xFF2B2B36),
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (searching) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    ) {
                        results.forEach { song ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF17171F))
                                    .padding(8.dp),
                            ) {
                                AsyncImage(
                                    model = song.thumbnail,
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(song.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        song.artists.joinToString(", ") { it.name },
                                        color = Color(0xFF9CA3AF),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .clickable {
                                            SwaraListenTogetherManager.requestOrAddSong(song, myName) { ok, msg ->
                                                TopToaster.show(text = msg, iconRes = R.drawable.ic_mochy_mark)
                                                if (ok) showRequestSearchSheet = false
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("+", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHostRequestsSheet && ui.active && ui.isHost) {
        SwaraSheetSurface(
            title = "Permintaan",
            badgeText = "${ui.requests.size}",
            onDismiss = { showHostRequestsSheet = false },
        ) {
            if (ui.requests.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                    Text("Belum ada permintaan lagu", color = Color(0xFF9CA3AF), fontSize = 13.5.sp)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    ui.requests.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF17171F))
                                .padding(10.dp),
                        ) {
                            AsyncImage(
                                model = item.trackThumb,
                                contentDescription = item.trackTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(item.trackTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Diminta @${item.addedBy}", color = Color(0xFF9CA3AF), fontSize = 12.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF2B181C))
                                    .clickable { SwaraListenTogetherManager.rejectRequest(item.id) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("✕", color = Color(0xFFF87171), fontWeight = FontWeight.Bold)
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .clickable {
                                        SwaraListenTogetherManager.approveRequest(item.id)
                                        TopToaster.show(text = "${item.trackTitle} masuk ke antrean", iconRes = R.drawable.ic_mochy_mark)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("✓", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMembersSheet && ui.active) {
        SwaraSheetSurface(
            title = "Anggota",
            badgeText = "${ui.members.size} pendengar",
            onDismiss = { showMembersSheet = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                ui.members.forEach { m ->
                    val isSelf = m.name.equals(myName, ignoreCase = true)
                    val pic = if (isSelf && account.photoUri.isNotBlank()) account.photoUri else m.photoUrl
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showMembersSheet = false
                                viewingProfileHandle = m.username to pic
                            }
                            .padding(vertical = 4.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF262634)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (pic.isNotBlank()) {
                                AsyncImage(
                                    model = if (pic.contains("://")) pic else "file://$pic",
                                    contentDescription = m.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Text(m.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(if (isSelf) "${m.name} (kamu)" else m.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            if (m.isHost) Text("Host", color = Color(0xFFFACC15), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        if (ui.isHost && !m.isHost) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF2B1418))
                                    .clickable { SwaraListenTogetherManager.updateRoomSettings(kickUserId = m.id) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text("Keluarkan", color = Color(0xFFFCA5A5), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }

    viewingProfileHandle?.let { (handle, photo) ->
        SwaraPublicProfileSheet(
            username = handle,
            fallbackName = handle,
            fallbackPhotoUrl = photo,
            onDismiss = { viewingProfileHandle = null },
        )
    }
}

/**
 * Dedicated Full-Screen Public Chat (Obrolan Umum) separated from Dengar Bersama.
 */
@Composable
fun SwaraPublicChatSheet(
    playerConnection: PlayerConnection?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val account by SwaraAccountStore.state.collectAsState()
    LaunchedEffect(Unit) { SwaraAccountStore.load(context) }

    if (!account.loggedIn) {
        SwaraGoogleLoginSheet(onDismiss = onDismiss)
        return
    }

    val prefs = remember { context.getSharedPreferences("swara_chat_rules", Context.MODE_PRIVATE) }
    var agreedRules by remember { mutableStateOf(prefs.getBoolean("agreed_v1", false)) }
    val chatMessages by SwaraListenTogetherManager.chatMessages.collectAsState()
    val onlineCount by SwaraListenTogetherManager.onlineCount.collectAsState()
    val currentUi by SwaraListenTogetherManager.state.collectAsState()
    val activePubRooms by SwaraListenTogetherManager.publicRooms.collectAsState()
    var chatInput by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<JamChatMessage?>(null) }
    var viewingProfileHandle by remember { mutableStateOf<Pair<String, String>?>(null) }
    val myName = account.username.ifBlank { account.displayName }.ifBlank { "Pendengar" }

    DisposableEffect(Unit) {
        SwaraListenTogetherManager.refreshLobby()
        SwaraListenTogetherManager.startPublicChatStream()
        onDispose {
            SwaraListenTogetherManager.stopPublicChatStream()
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000L)
            SwaraListenTogetherManager.refreshLobby()
        }
    }

    val (disableBlur) = rememberPreference(DisableBlurKey, defaultValue = false)
    val blurEnabled = !disableBlur
    val cardGlassBorder = if (blurEnabled) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.05f)
    val chipGlassBg = if (blurEnabled) Color(0xFF23232E).copy(alpha = 0.68f) else Color(0xFF23232E)

    SwaraSheetSurface(
        title = stringResource(R.string.swara_jam_tab_chat),
        subtitle = "$onlineCount orang online",
        allowExpandFullScreen = true,
        startFullScreen = true,
        onDismiss = onDismiss,
    ) {
        if (!agreedRules) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF17171F))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.swara_jam_rules_title), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(stringResource(R.string.swara_jam_rules_body), color = Color(0xFFD1D5DB), fontSize = 13.5.sp, lineHeight = 20.sp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .clickable {
                            prefs.edit().putBoolean("agreed_v1", true).apply()
                            agreedRules = true
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.swara_jam_rules_agree), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                chatMessages.forEach { msg ->
                    val isMine = msg.userName.equals(myName, ignoreCase = true)
                    val pic = if (isMine && account.photoUri.isNotBlank()) account.photoUri else msg.photoUrl
                    val isMyCurrentRoom = currentUi.active && currentUi.code.equals(msg.roomCode, ignoreCase = true)
                    val isRoomStillOpen = isMyCurrentRoom || activePubRooms.any { it.code.equals(msg.roomCode, ignoreCase = true) }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF272734))
                                .clickable { viewingProfileHandle = msg.userName to pic },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (pic.isNotBlank()) {
                                AsyncImage(
                                    model = if (pic.contains("://")) pic else "file://$pic",
                                    contentDescription = msg.userName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Text(msg.userName.take(1).uppercase(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "@${msg.userName}",
                                color = Color(0xFF9CA3AF),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { viewingProfileHandle = msg.userName to pic },
                            )
                            if (msg.roomCode.isNotBlank()) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color(0xFF17171F))
                                        .border(1.dp, Color(0xFF2B2B38), RoundedCornerShape(16.dp))
                                        .padding(12.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        SwaraRadioWaveIcon(tint = Color(0xFFFACC15), modifier = Modifier.size(14.dp))
                                        Text("Dengar Bersama", color = Color(0xFFD1D5DB), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text(msg.roomName.ifBlank { "Ruang ${msg.userName}" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                    if (msg.trackTitle.isNotBlank()) {
                                        Text("${msg.trackTitle} — ${msg.trackArtist}", color = Color(0xFF9CA3AF), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isMyCurrentRoom || isRoomStillOpen) Color.White else Color(0xFF262632))
                                            .clickable(enabled = isMyCurrentRoom || isRoomStillOpen) {
                                                if (isMyCurrentRoom) {
                                                    onDismiss()
                                                } else {
                                                    SwaraListenTogetherManager.joinRoom(msg.roomCode, playerConnection, myName, account.photoUri)
                                                    TopToaster.show(text = "Bergabung ke ruang ${msg.roomCode}", iconRes = R.drawable.ic_mochy_mark)
                                                    onDismiss()
                                                }
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = when {
                                                isMyCurrentRoom -> "Buka Ruang"
                                                !isRoomStillOpen -> "Ruang berakhir"
                                                else -> stringResource(R.string.swara_jam_join_btn)
                                            },
                                            color = if (isMyCurrentRoom || isRoomStillOpen) Color.Black else Color(0xFF9CA3AF),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                        )
                                    }
                                }
                            }
                            if (msg.text.isNotBlank()) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF17171F))
                                        .clickable { replyingTo = msg }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                ) {
                                    if (msg.replyToUser.isNotBlank() && msg.replyToText.isNotBlank()) {
                                        Column(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFF22222E))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        ) {
                                            Text("@${msg.replyToUser}", color = Color(0xFF9CA3AF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            Text(msg.replyToText, color = Color(0xFFD1D5DB), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    Text(msg.text, color = Color.White, fontSize = 13.5.sp)
                                }
                            }
                        }
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().imePadding().padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                replyingTo?.let { rep ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(chipGlassBg)
                            .border(1.dp, cardGlassBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Membalas @${rep.userName}", color = Color(0xFF9CA3AF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(rep.text, color = Color(0xFFD1D5DB), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("✕", color = Color(0xFF9CA3AF), modifier = Modifier.clickable { replyingTo = null }.padding(4.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = chatInput,
                        onValueChange = { chatInput = it.take(240) },
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.swara_jam_chat_placeholder), color = Color(0xFF6B7280), fontSize = 13.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.White, unfocusedBorderColor = Color(0xFF2B2B36),
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable {
                                if (chatInput.isNotBlank()) {
                                    SwaraListenTogetherManager.sendPublicChat(myName, chatInput, photoUrl = account.photoUri, replyTo = replyingTo)
                                    chatInput = ""
                                    replyingTo = null
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("↑", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    }
                }
            }
        }
    }

    viewingProfileHandle?.let { (handle, photo) ->
        SwaraPublicProfileSheet(
            username = handle,
            fallbackName = handle,
            fallbackPhotoUrl = photo,
            onDismiss = { viewingProfileHandle = null },
        )
    }
}

@Composable
private fun JamInviteQrBox(code: String) {
    val bmp = remember(code) {
        SwaraCodeCodec.generateQrBitmap(
            content = "https://swaraapp.my.id/jam/$code",
            sizePx = 320,
        )
    }
    Box(
        modifier = Modifier
            .size(152.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "QR Ruang $code",
            modifier = Modifier.fillMaxSize(),
        )
    }
}


private fun formatJamDuration(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val m = totalSec / 60
    val sec = totalSec % 60
    return "%d:%02d".format(m, sec)
}

@Composable
fun SwaraRadioWaveIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(18.dp),
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val stroke = Stroke(width = size.minDimension * 0.11f, cap = StrokeCap.Round)
        drawCircle(color = tint, radius = size.minDimension * 0.14f, center = Offset(cx, cy))
        val r1 = size.minDimension * 0.30f
        drawArc(
            color = tint,
            startAngle = -45f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(cx - r1, cy - r1),
            size = Size(r1 * 2f, r1 * 2f),
            style = stroke,
        )
        drawArc(
            color = tint,
            startAngle = 135f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(cx - r1, cy - r1),
            size = Size(r1 * 2f, r1 * 2f),
            style = stroke,
        )
        val r2 = size.minDimension * 0.45f
        drawArc(
            color = tint.copy(alpha = 0.72f),
            startAngle = -48f,
            sweepAngle = 96f,
            useCenter = false,
            topLeft = Offset(cx - r2, cy - r2),
            size = Size(r2 * 2f, r2 * 2f),
            style = stroke,
        )
        drawArc(
            color = tint.copy(alpha = 0.72f),
            startAngle = 132f,
            sweepAngle = 96f,
            useCenter = false,
            topLeft = Offset(cx - r2, cy - r2),
            size = Size(r2 * 2f, r2 * 2f),
            style = stroke,
        )
    }
}

@Composable
private fun SwaraJamActionIcon(
    kind: String,
    tint: Color,
) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val sw = 2.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round)
        when (kind) {
            "queue" -> {
                // Crisp 3-line playlist / queue bars
                drawLine(tint, Offset(w * 0.15f, h * 0.28f), Offset(w * 0.85f, h * 0.28f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.15f, h * 0.52f), Offset(w * 0.85f, h * 0.52f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.15f, h * 0.76f), Offset(w * 0.62f, h * 0.76f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            "add" -> {
                // Crisp plus icon
                drawLine(tint, Offset(w * 0.5f, h * 0.2f), Offset(w * 0.5f, h * 0.8f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.2f, h * 0.5f), Offset(w * 0.8f, h * 0.5f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            "requests" -> {
                // Crisp inbox / tray with downward arrow
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.16f, h * 0.24f),
                    size = Size(w * 0.68f, h * 0.56f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
                    style = stroke,
                )
                drawLine(tint, Offset(w * 0.5f, h * 0.36f), Offset(w * 0.5f, h * 0.64f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.38f, h * 0.52f), Offset(w * 0.5f, h * 0.64f), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.62f, h * 0.52f), Offset(w * 0.5f, h * 0.64f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            else -> {
                // Crisp share / invite nodes icon
                val left = Offset(w * 0.26f, h * 0.5f)
                val topR = Offset(w * 0.72f, h * 0.24f)
                val botR = Offset(w * 0.72f, h * 0.76f)
                drawLine(tint, left, topR, strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(tint, left, botR, strokeWidth = sw, cap = StrokeCap.Round)
                drawCircle(tint, radius = 2.6.dp.toPx(), center = left)
                drawCircle(tint, radius = 2.6.dp.toPx(), center = topR)
                drawCircle(tint, radius = 2.6.dp.toPx(), center = botR)
            }
        }
    }
}


@Composable
fun SwaraPlayerJamLivePill(
    playerConnection: PlayerConnection?,
    modifier: Modifier = Modifier,
) {
    val jamUi by SwaraListenTogetherManager.state.collectAsState()
    var showSheet by remember { mutableStateOf(false) }
    if (!jamUi.active) return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.62f))
            .border(1.dp, Color(0xFFFACC15).copy(alpha = 0.55f), CircleShape)
            .clickable { showSheet = true }
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        SwaraRadioWaveIcon(tint = Color(0xFFFACC15), modifier = Modifier.size(14.dp))
        Text(
            text = "Dengar Bersama · ${jamUi.roomName} (${jamUi.members.size})",
            color = Color.White,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }

    if (showSheet) {
        SwaraListenTogetherSheet(
            playerConnection = playerConnection,
            onDismiss = { showSheet = false },
        )
    }
}
