package com.mochyy.mochymusic.ui.player.jam

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.playback.queues.YouTubeQueue
import com.mochyy.mochymusic.ui.component.AppSwitch
import com.mochyy.mochymusic.ui.component.SwaraSheetSurface
import com.mochyy.mochymusic.ui.component.TopToaster
import com.mochyy.mochymusic.ui.screens.profile.SwaraAccountStore
import com.mochyy.mochymusic.ui.screens.profile.SwaraGoogleLoginSheet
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
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class JamMember(
    val id: String,
    val name: String,
    val isHost: Boolean,
    val canQueue: Boolean = true,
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
    val allowGuestQueue: Boolean = true,
    val queuePolicy: String = "ALL",
    val allowedMemberIds: Set<String> = emptySet(),
    val members: List<JamMember> = emptyList(),
    val roomMessages: List<JamChatMessage> = emptyList(),
    val trackTitle: String = "",
    val trackArtist: String = "",
    val trackThumb: String = "",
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
    private val userId: String = UUID.randomUUID().toString().take(12)
    private var currentUserName: String = "Pendengar"
    private var lastSyncedTrackId: String = ""

    private val _state = MutableStateFlow(JamSessionUiState())
    val state: StateFlow<JamSessionUiState> = _state.asStateFlow()

    private val _publicRooms = MutableStateFlow<List<JamPublicRoom>>(emptyList())
    val publicRooms: StateFlow<List<JamPublicRoom>> = _publicRooms.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<JamChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<JamChatMessage>> = _chatMessages.asStateFlow()

    private val _onlineCount = MutableStateFlow(1)
    val onlineCount: StateFlow<Int> = _onlineCount.asStateFlow()

    private val _pendingDeepLinkCode = MutableStateFlow<String?>(null)
    val pendingDeepLinkCode: StateFlow<String?> = _pendingDeepLinkCode.asStateFlow()

    fun setPendingDeepLinkCode(code: String?) {
        val clean = code?.trim()?.uppercase()?.filter { it.isLetterOrDigit() }?.take(8)
        _pendingDeepLinkCode.value = clean?.takeIf { it.length >= 4 }
    }

    private fun get(path: String): JSONObject? = runCatching {
        val req = Request.Builder().url("$BASE_URL$path").get().build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (raw.isBlank()) null else JSONObject(raw)
        }
    }.getOrNull()

    private fun post(path: String, body: JSONObject): JSONObject? = runCatching {
        val req = Request.Builder()
            .url("$BASE_URL$path")
            .post(body.toString().toRequestBody(JSON))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (raw.isBlank()) null else JSONObject(raw)
        }
    }.getOrNull()

    fun refreshLobby() {
        scope.launch {
            get("/rooms?userId=$userId")?.let { obj ->
                if (obj.optBoolean("ok")) {
                    _onlineCount.value = obj.optInt("onlineCount", 1).coerceAtLeast(1)
                    val arr = obj.optJSONArray("rooms") ?: JSONArray()
                    _publicRooms.value = buildList {
                        for (i in 0 until arr.length()) {
                            val r = arr.optJSONObject(i) ?: continue
                            add(
                                JamPublicRoom(
                                    code = r.optString("code"),
                                    name = r.optString("name"),
                                    hostName = r.optString("hostName"),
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
            get("/chat?userId=$userId")?.let { obj ->
                if (obj.optBoolean("ok")) {
                    _onlineCount.value = obj.optInt("onlineCount", _onlineCount.value).coerceAtLeast(1)
                    val arr = obj.optJSONArray("messages") ?: JSONArray()
                    _chatMessages.value = buildList {
                        for (i in 0 until arr.length()) {
                            val m = arr.optJSONObject(i) ?: continue
                            add(
                                JamChatMessage(
                                    id = m.optString("id"),
                                    userId = m.optString("userId"),
                                    userName = m.optString("userName"),
                                    text = m.optString("text"),
                                    roomCode = m.optString("roomCode"),
                                    roomName = m.optString("roomName"),
                                    trackTitle = m.optString("trackTitle"),
                                    trackArtist = m.optString("trackArtist"),
                                    trackThumb = m.optString("trackThumb"),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    fun sendPublicChat(userName: String, text: String, shareCurrentRoom: Boolean = false) {
        val clean = text.trim()
        val s = _state.value
        if (clean.isEmpty() && (!shareCurrentRoom || !s.active)) return
        scope.launch {
            val payload = JSONObject().apply {
                put("userId", userId)
                put("userName", userName.ifBlank { "Pendengar" })
                put("text", clean)
                if (shareCurrentRoom && s.active) {
                    put("roomCode", s.code)
                    put("roomName", s.roomName)
                    put("trackTitle", s.trackTitle)
                    put("trackArtist", s.trackArtist)
                    put("trackThumb", s.trackThumb)
                }
            }
            post("/chat", payload)
            refreshLobby()
        }
    }

    fun sendRoomChat(userName: String, text: String) {
        val clean = text.trim()
        val s = _state.value
        if (clean.isEmpty() || !s.active) return
        val localMsg = JamChatMessage(
            id = "${System.currentTimeMillis()}",
            userId = userId,
            userName = userName,
            text = clean,
        )
        _state.value = s.copy(roomMessages = (s.roomMessages + localMsg).takeLast(40))
        scope.launch {
            post(
                "/room-chat",
                JSONObject().apply {
                    put("code", s.code)
                    put("userId", userId)
                    put("userName", userName)
                    put("text", clean)
                },
            )
        }
    }

    fun startHosting(
        playerConnection: PlayerConnection?,
        userName: String,
        roomName: String = "",
        isPublic: Boolean = true,
        allCanControl: Boolean = false,
        allowGuestQueue: Boolean = true,
    ) {
        currentUserName = userName.ifBlank { "Host" }
        val resolvedRoomName = roomName.trim().ifBlank { "Ruang $currentUserName" }
        scope.launch {
            _state.value = _state.value.copy(busy = true, errorText = null)
            val meta = playerConnection?.mediaMetadata?.value
            val isPlaying = withContext(Dispatchers.Main) { playerConnection?.player?.isPlaying == true }
            val pos = withContext(Dispatchers.Main) { playerConnection?.player?.currentPosition ?: 0L }
            val payload = JSONObject().apply {
                put("userId", userId)
                put("userName", currentUserName)
                put("roomName", resolvedRoomName)
                put("isPublic", isPublic)
                put("allCanControl", allCanControl)
                put("allowGuestQueue", allowGuestQueue)
                put("queuePolicy", if (allowGuestQueue) "ALL" else "HOST_ONLY")
                put("trackId", meta?.id.orEmpty())
                put("trackTitle", meta?.title.orEmpty())
                put("trackArtist", meta?.artists?.joinToString(", ") { it.name }.orEmpty())
                put("trackThumb", meta?.thumbnailUrl.orEmpty())
                put("isPlaying", isPlaying)
                put("positionMs", pos)
            }
            val res = post("/create", payload)
            val room = res?.optJSONObject("room")
            if (res?.optBoolean("ok") == true && room != null) {
                applyRoomState(room, isHost = true)
                startSyncLoop(playerConnection)
                refreshLobby()
            } else {
                _state.value = _state.value.copy(busy = false, errorText = "Gagal terhubung ke server Dengar Bersama")
            }
        }
    }

    fun joinRoom(code: String, playerConnection: PlayerConnection?, userName: String) {
        val clean = code.trim().uppercase()
        if (clean.length < 4) return
        currentUserName = userName.ifBlank { "Teman" }
        scope.launch {
            _state.value = _state.value.copy(busy = true, errorText = null)
            val payload = JSONObject().apply {
                put("code", clean)
                put("userId", userId)
                put("userName", currentUserName)
            }
            val res = post("/join", payload)
            val room = res?.optJSONObject("room")
            if (res?.optBoolean("ok") == true && room != null) {
                lastSyncedTrackId = ""
                applyRoomState(room, isHost = false)
                startSyncLoop(playerConnection)
                refreshLobby()
            } else {
                _state.value = _state.value.copy(busy = false, errorText = "Ruang $clean tidak ditemukan")
            }
        }
    }

    fun setQueuePolicy(policy: String) {
        val s = _state.value
        if (!s.isHost) return
        _state.value = s.copy(queuePolicy = policy, allowGuestQueue = policy != "HOST_ONLY")
    }

    fun toggleMemberQueueAllowed(memberId: String) {
        val s = _state.value
        if (!s.isHost) return
        val next = s.allowedMemberIds.toMutableSet()
        if (!next.add(memberId)) next.remove(memberId)
        _state.value = s.copy(allowedMemberIds = next)
    }

    fun leaveRoom() {
        val code = _state.value.code
        pollJob?.cancel()
        pollJob = null
        _state.value = JamSessionUiState()
        lastSyncedTrackId = ""
        if (code.isNotBlank()) {
            scope.launch {
                post("/leave", JSONObject().apply { put("code", code); put("userId", userId) })
                refreshLobby()
            }
        }
    }

    private fun applyRoomState(room: JSONObject, isHost: Boolean) {
        val membersArr = room.optJSONArray("members") ?: JSONArray()
        val members = buildList {
            for (i in 0 until membersArr.length()) {
                val m = membersArr.optJSONObject(i) ?: continue
                add(
                    JamMember(
                        id = m.optString("id"),
                        name = m.optString("name"),
                        isHost = m.optBoolean("isHost"),
                        canQueue = m.optBoolean("canQueue", true),
                    ),
                )
            }
        }
        val roomChatArr = room.optJSONArray("roomChat") ?: JSONArray()
        val roomMsgs = buildList {
            for (i in 0 until roomChatArr.length()) {
                val c = roomChatArr.optJSONObject(i) ?: continue
                add(JamChatMessage(c.optString("id"), c.optString("userId"), c.optString("userName"), c.optString("text")))
            }
        }
        val allowedArr = room.optJSONArray("allowedMemberIds") ?: JSONArray()
        val allowedSet = buildSet {
            for (i in 0 until allowedArr.length()) add(allowedArr.optString(i))
        }
        val policy = room.optString("queuePolicy", if (room.optBoolean("allowGuestQueue", true)) "ALL" else "HOST_ONLY")
        _state.value = _state.value.copy(
            active = true,
            code = room.optString("code"),
            roomName = room.optString("name", "Ruang Dengar Bersama"),
            isHost = isHost,
            isPublic = room.optBoolean("isPublic", true),
            allCanControl = room.optBoolean("allCanControl", false),
            allowGuestQueue = policy != "HOST_ONLY",
            queuePolicy = policy,
            allowedMemberIds = allowedSet,
            members = members,
            roomMessages = if (roomMsgs.isNotEmpty()) roomMsgs else _state.value.roomMessages,
            trackTitle = room.optString("trackTitle"),
            trackArtist = room.optString("trackArtist"),
            trackThumb = room.optString("trackThumb"),
            busy = false,
            errorText = null,
        )
    }

    private fun startSyncLoop(playerConnection: PlayerConnection?) {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive && _state.value.active) {
                val s = _state.value
                val payload = JSONObject().apply {
                    put("code", s.code)
                    put("userId", userId)
                    put("userName", currentUserName)
                    if (s.isHost && playerConnection != null) {
                        val meta = playerConnection.mediaMetadata.value
                        val isPlaying = withContext(Dispatchers.Main) { playerConnection.player.isPlaying }
                        val pos = withContext(Dispatchers.Main) { playerConnection.player.currentPosition }
                        put("trackId", meta?.id.orEmpty())
                        put("trackTitle", meta?.title.orEmpty())
                        put("trackArtist", meta?.artists?.joinToString(", ") { it.name }.orEmpty())
                        put("trackThumb", meta?.thumbnailUrl.orEmpty())
                        put("isPlaying", isPlaying)
                        put("positionMs", pos)
                        put("queuePolicy", s.queuePolicy)
                        put("allowGuestQueue", s.queuePolicy != "HOST_ONLY")
                        put("allowedMemberIds", JSONArray(s.allowedMemberIds.toList()))
                    }
                }
                val res = post("/sync", payload)
                val room = res?.optJSONObject("room")
                if (res?.optBoolean("ok") == true && room != null) {
                    applyRoomState(room, isHost = s.isHost)
                    if (!s.isHost && playerConnection != null) {
                        val trackId = room.optString("trackId")
                        val isPlaying = room.optBoolean("isPlaying")
                        val posMs = room.optLong("positionMs", 0L)
                        if (trackId.isNotBlank() && trackId != lastSyncedTrackId) {
                            lastSyncedTrackId = trackId
                            withContext(Dispatchers.Main) {
                                playerConnection.playQueue(YouTubeQueue(WatchEndpoint(videoId = trackId)))
                            }
                        } else if (trackId.isNotBlank()) {
                            withContext(Dispatchers.Main) {
                                val player = playerConnection.player
                                if (abs(player.currentPosition - posMs) > 2500L) player.seekTo(posMs)
                                if (player.isPlaying != isPlaying) {
                                    if (isPlaying) player.play() else player.pause()
                                }
                            }
                        }
                    }
                } else if (res?.optString("error") == "room_not_found") {
                    leaveRoom()
                    break
                }
                delay(3000L)
            }
        }
    }
}

/**
 * Dengar Bersama Sheet — uses permanent native SwaraSheetSurface with expand-to-fullscreen toggle.
 * Requires Swara Account login so unique @username & profile appear in rooms.
 */
@Composable
fun SwaraListenTogetherSheet(
    playerConnection: PlayerConnection?,
    onDismiss: () -> Unit,
    userName: String = "",
    initialJoinCode: String? = null,
) {
    val context = LocalContext.current
    val account by SwaraAccountStore.state.collectAsState()
    LaunchedEffect(Unit) { SwaraAccountStore.load(context) }

    if (!account.loggedIn) {
        SwaraGoogleLoginSheet(onDismiss = onDismiss)
        return
    }

    val myName = account.username.ifBlank { userName.trim().ifBlank { account.displayName.ifBlank { "Pendengar" } } }
    val ui by SwaraListenTogetherManager.state.collectAsState()
    val publicRooms by SwaraListenTogetherManager.publicRooms.collectAsState()

    var showCreateForm by remember { mutableStateOf(false) }
    var roomNameInput by remember { mutableStateOf("Ruang $myName") }
    var optShowPublic by remember { mutableStateOf(true) }
    var optAllControl by remember { mutableStateOf(false) }
    var optAllowReq by remember { mutableStateOf(true) }
    var codeInput by remember { mutableStateOf(initialJoinCode.orEmpty()) }
    var roomChatInput by remember { mutableStateOf("") }
    var showInviteQr by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        SwaraListenTogetherManager.refreshLobby()
        if (!initialJoinCode.isNullOrBlank() && !ui.active) {
            SwaraListenTogetherManager.joinRoom(initialJoinCode, playerConnection, myName)
        }
    }

    SwaraSheetSurface(
        title = if (ui.active) ui.roomName else stringResource(R.string.swara_jam_title),
        badgeText = "BETA",
        allowExpandFullScreen = true,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (ui.active) {
                var showRoomMenu by remember { mutableStateOf(false) }
                var chatExpanded by remember { mutableStateOf(true) }
                var showQueuePanel by remember { mutableStateOf(false) }
                var showRequestPanel by remember { mutableStateOf(false) }
                var requestSongInput by remember { mutableStateOf("") }

                // Top Now Playing + Overflow Room Menu
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF17171F))
                        .padding(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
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
                            text = if (ui.trackArtist.isNotBlank()) "${ui.trackArtist} · Kode ${ui.code}" else "Kode ruang ${ui.code} · ${ui.members.size} pendengar",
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
                        Text("⋯", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }

                if (showRoomMenu) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF191923))
                            .border(1.dp, Color(0xFF2B2B38), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                    ) {
                        if (ui.isHost) {
                            Text("Pengaturan Kontrol Musik", color = Color(0xFF9CA3AF), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf("ALL" to "Semua", "SELECTED" to "Terpilih", "HOST_ONLY" to "Host saja").forEach { (key, label) ->
                                    val selected = ui.queuePolicy == key
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) Color.White else Color(0xFF23232E))
                                            .clickable { SwaraListenTogetherManager.setQueuePolicy(key) }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(label, color = if (selected) Color.Black else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF2B1418))
                                .clickable { SwaraListenTogetherManager.leaveRoom() }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (ui.isHost) "Akhiri / Bubarkan Ruang" else stringResource(R.string.swara_jam_leave_room),
                                color = Color(0xFFFCA5A5),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }

                // Role label + Member Avatars with Host Crown
                Text(
                    text = if (ui.isHost) "Kamu yang mengatur musik" else "Host mengatur musik",
                    color = Color(0xFF9CA3AF),
                    fontSize = 12.sp,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                ) {
                    val displayMembers = ui.members.ifEmpty { listOf(JamMember(id = "self", name = myName, isHost = ui.isHost)) }
                    displayMembers.forEach { m ->
                        val isSelf = m.name.equals(myName, ignoreCase = true)
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.size(46.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .align(Alignment.BottomCenter)
                                        .clip(CircleShape)
                                        .background(if (m.isHost) Color(0xFF9A6B42) else Color(0xFF2A2A36)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isSelf && account.photoUri.isNotBlank()) {
                                        AsyncImage(
                                            model = if (account.photoUri.contains("://")) account.photoUri else "file://${account.photoUri}",
                                            contentDescription = m.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Text(m.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    }
                                }
                                if (m.isHost) {
                                    Text(
                                        text = "♛",
                                        color = Color(0xFFFACC15),
                                        fontSize = 14.sp,
                                        modifier = Modifier.align(Alignment.TopEnd),
                                    )
                                }
                            }
                            Text(
                                text = if (isSelf) "Kamu" else m.name.take(10),
                                color = Color(0xFFD1D5DB),
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // 4 Circular Action Buttons Row (Berikutnya, Tambah lagu, Permintaan, Undang)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    listOf(
                        Triple("≡", "Berikutnya") { showQueuePanel = !showQueuePanel; showRequestPanel = false; showInviteQr = false },
                        Triple("+", "Tambah lagu") {
                            TopToaster.show(text = "Putar lagu apa saja di Swara untuk langsung sinkron ke ruang!", iconRes = R.drawable.ic_mochy_mark)
                        },
                        Triple("♪", "Permintaan") { showRequestPanel = !showRequestPanel; showQueuePanel = false; showInviteQr = false },
                        Triple("↗", "Undang") { showInviteQr = !showInviteQr; showQueuePanel = false; showRequestPanel = false },
                    ).forEach { (sym, label, act) ->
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
                                Text(sym, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(label, color = Color(0xFFD1D5DB), fontSize = 11.5.sp)
                        }
                    }
                }

                if (showQueuePanel) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF16161F))
                            .padding(12.dp),
                    ) {
                        Text("Berikutnya di Ruang", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            text = if (ui.trackTitle.isNotBlank()) "Sedang diputar: ${ui.trackTitle} — ${ui.trackArtist}" else "Belum ada lagu dalam antrean ruang.",
                            color = Color(0xFF9CA3AF),
                            fontSize = 12.sp,
                        )
                    }
                }

                if (showRequestPanel) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF16161F))
                            .padding(12.dp),
                    ) {
                        Text("Minta Lagu ke Host", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = requestSongInput,
                                onValueChange = { requestSongInput = it.take(100) },
                                singleLine = true,
                                placeholder = { Text("Ketik judul lagu & artis...", color = Color(0xFF6B7280), fontSize = 12.5.sp) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.White, unfocusedBorderColor = Color(0xFF2B2B36),
                                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .clickable {
                                        if (requestSongInput.isNotBlank()) {
                                            SwaraListenTogetherManager.sendRoomChat(myName, "🎵 Permintaan lagu: $requestSongInput")
                                            requestSongInput = ""
                                            showRequestPanel = false
                                            TopToaster.show(text = "Permintaan lagu dikirim ke ruang", iconRes = R.drawable.ic_mochy_mark)
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Text("Kirim", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                        }
                    }
                }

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
                        Text(ui.code, color = Color(0xFFFACC15), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp)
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
                                Text("Bagikan Link", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF23232E))
                                    .clickable {
                                        SwaraListenTogetherManager.sendPublicChat(myName, "", shareCurrentRoom = true)
                                        TopToaster.show(text = "Undangan ruang dikirim ke Obrolan Umum", iconRes = R.drawable.ic_mochy_mark)
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("Kirim ke Obrolan", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                        }
                    }
                }

                // Collapsible Obrolan Ruang header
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
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Box(
                                        modifier = Modifier.size(28.dp).clip(CircleShape).background(Color(0xFF262634)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (isMineMsg && account.photoUri.isNotBlank()) {
                                            AsyncImage(
                                                model = if (account.photoUri.contains("://")) account.photoUri else "file://${account.photoUri}",
                                                contentDescription = m.userName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Text(m.userName.take(1).uppercase(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF17171F))
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Text("@${m.userName}", color = Color(0xFF9CA3AF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        Text(m.text, color = Color.White, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (showCreateForm) {
                // Create Room Form (matches video 08:05!)
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF17171F))
                        .padding(16.dp),
                ) {
                    OutlinedTextField(
                        value = roomNameInput,
                        onValueChange = { roomNameInput = it.take(40) },
                        singleLine = true,
                        label = { Text("Nama ruang", color = Color(0xFF9CA3AF)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.White, unfocusedBorderColor = Color(0xFF2B2B36),
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Tampilkan di Ruang aktif", color = Color.White, fontSize = 13.5.sp)
                        AppSwitch(checked = optShowPublic, onCheckedChange = { optShowPublic = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Semua boleh mengatur musik", color = Color.White, fontSize = 13.5.sp)
                        AppSwitch(checked = optAllControl, onCheckedChange = { optAllControl = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Anggota boleh minta lagu", color = Color.White, fontSize = 13.5.sp)
                        AppSwitch(checked = optAllowReq, onCheckedChange = { optAllowReq = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF23232E))
                                .clickable { showCreateForm = false }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Batal", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .clickable(enabled = !ui.busy) {
                                    SwaraListenTogetherManager.startHosting(
                                        playerConnection = playerConnection,
                                        userName = myName,
                                        roomName = roomNameInput,
                                        isPublic = optShowPublic,
                                        allCanControl = optAllControl,
                                        allowGuestQueue = optAllowReq,
                                    )
                                    showCreateForm = false
                                }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Buat", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        }
                    }
                }
            } else {
                // Lobby: + Buat Ruang & Gabung dengan kode & Ruang Aktif
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .clickable(enabled = !ui.busy) { showCreateForm = true }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (ui.busy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.Black, strokeWidth = 2.dp)
                    } else {
                        Text("+ ${stringResource(R.string.swara_jam_start_room)}", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(6) },
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.swara_jam_enter_code_hint), color = Color(0xFF6B7280), fontSize = 13.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.White, unfocusedBorderColor = Color(0xFF2A2A35),
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF22222C))
                            .clickable(enabled = !ui.busy && codeInput.length >= 4) {
                                SwaraListenTogetherManager.joinRoom(codeInput, playerConnection, myName)
                            }
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                    ) {
                        Text(stringResource(R.string.swara_jam_join_btn), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                ui.errorText?.let { Text(it, color = Color(0xFFF87171), fontSize = 12.sp) }

                Text(stringResource(R.string.swara_jam_active_rooms), color = Color(0xFF9CA3AF), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                if (publicRooms.isEmpty()) {
                    Text(stringResource(R.string.swara_jam_no_active_rooms), color = Color(0xFF6B7280), fontSize = 12.5.sp)
                } else {
                    publicRooms.forEach { room ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF17171E))
                                .border(1.dp, Color(0xFF24242F), RoundedCornerShape(16.dp))
                                .clickable { SwaraListenTogetherManager.joinRoom(room.code, playerConnection, myName) }
                                .padding(12.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF262633)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (room.trackThumb.isNotBlank()) {
                                    AsyncImage(model = room.trackThumb, contentDescription = room.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Text(room.hostName.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(room.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("@${room.hostName} · ${stringResource(R.string.swara_jam_listeners_count, room.listeners)}", color = Color(0xFF9CA3AF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Box(
                                modifier = Modifier.clip(CircleShape).background(Color.White).padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(stringResource(R.string.swara_jam_join_btn), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }
        }
        if (ui.active) {
            Spacer(Modifier.height(8.dp))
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
                                SwaraListenTogetherManager.sendRoomChat(myName, roomChatInput)
                                roomChatInput = ""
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

/**
 * Dedicated Full-Screen Public Chat (Obrolan Umum) separated from Dengar Bersama.
 * Requires Swara Account login + Chat Rules agreement.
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

    val myName = account.username.ifBlank { account.displayName.ifBlank { "Pendengar" } }
    val chatMessages by SwaraListenTogetherManager.chatMessages.collectAsState()
    val onlineCount by SwaraListenTogetherManager.onlineCount.collectAsState()
    val prefs = remember { context.getSharedPreferences("swara_jam_prefs", Context.MODE_PRIVATE) }
    var agreedRules by remember { mutableStateOf(prefs.getBoolean("rules_agreed", false)) }
    var chatInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        SwaraListenTogetherManager.refreshLobby()
    }

    SwaraSheetSurface(
        title = stringResource(R.string.swara_jam_tab_chat),
        subtitle = stringResource(R.string.swara_jam_online_count, onlineCount),
        allowExpandFullScreen = true,
        startFullScreen = true,
        onDismiss = onDismiss,
    ) {
        if (!agreedRules) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF16161C))
                    .border(1.dp, Color(0xFF262632), RoundedCornerShape(20.dp))
                    .padding(18.dp),
            ) {
                Text(stringResource(R.string.swara_jam_rules_title), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(stringResource(R.string.swara_jam_rules_body), color = Color(0xFFD1D5DB), fontSize = 13.sp, lineHeight = 20.sp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .clickable {
                            prefs.edit().putBoolean("rules_agreed", true).apply()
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
                val currentUi by SwaraListenTogetherManager.state.collectAsState()
                val activePubRooms by SwaraListenTogetherManager.publicRooms.collectAsState()
                chatMessages.forEach { msg ->
                    val isMine = msg.userName.equals(myName, ignoreCase = true)
                    val isMyCurrentRoom = currentUi.active && currentUi.code.equals(msg.roomCode, ignoreCase = true)
                    val isRoomStillOpen = isMyCurrentRoom || activePubRooms.any { it.code.equals(msg.roomCode, ignoreCase = true) }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF272734)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isMine && account.photoUri.isNotBlank()) {
                                AsyncImage(
                                    model = if (account.photoUri.contains("://")) account.photoUri else "file://${account.photoUri}",
                                    contentDescription = msg.userName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Text(msg.userName.take(1).uppercase(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("@${msg.userName}", color = Color(0xFF9CA3AF), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            if (msg.text.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF181822))
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                ) {
                                    Text(msg.text, color = Color.White, fontSize = 13.5.sp)
                                }
                            }
                            if (msg.roomCode.isNotBlank()) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color(0xFF181824))
                                        .border(1.dp, Color(0xFF2D2D3D), RoundedCornerShape(16.dp))
                                        .padding(12.dp),
                                ) {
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
                                                    SwaraListenTogetherManager.joinRoom(msg.roomCode, playerConnection, myName)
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
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = chatInput,
                    onValueChange = { chatInput = it.take(280) },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.swara_jam_chat_placeholder), color = Color(0xFF6B7280), fontSize = 13.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.White, unfocusedBorderColor = Color(0xFF2B2B36),
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable {
                            if (chatInput.isNotBlank()) {
                                SwaraListenTogetherManager.sendPublicChat(myName, chatInput)
                                chatInput = ""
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

@Composable
private fun JamInviteQrBox(code: String) {
    val bmp = remember(code) {
        com.mochyy.mochymusic.ui.player.share.SwaraCodeCodec.generateQrBitmap(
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
        androidx.compose.foundation.Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "QR Ruang $code",
            modifier = Modifier.fillMaxSize(),
        )
    }
}
