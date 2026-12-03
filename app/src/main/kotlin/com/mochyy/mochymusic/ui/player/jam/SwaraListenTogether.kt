package com.mochyy.mochymusic.ui.player.jam

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.playback.queues.YouTubeQueue
import com.mochyy.mochymusic.ui.component.AppSwitch
import com.mochyy.mochymusic.ui.component.TopToaster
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
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class JamMember(
    val id: String,
    val name: String,
    val isHost: Boolean,
)

data class JamSessionUiState(
    val active: Boolean = false,
    val code: String = "",
    val isHost: Boolean = false,
    val allowGuestQueue: Boolean = true,
    val members: List<JamMember> = emptyList(),
    val busy: Boolean = false,
    val errorText: String? = null,
)

/**
 * Swara Listen Together (Dengar Bersama BETA) Engine backed by Swara's free VPS relay at
 * https://swaraapp.my.id/swara-jam. Exchanges tiny JSON track/playback metadata only.
 */
object SwaraListenTogetherEngine {
    private const val BASE_URL = "https://swaraapp.my.id/swara-jam"
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val memberId: String = UUID.randomUUID().toString().take(12)
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .writeTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    private val _state = MutableStateFlow(JamSessionUiState())
    val state: StateFlow<JamSessionUiState> = _state.asStateFlow()

    private var loopJob: Job? = null
    private var lastAppliedTrackId: String = ""

    fun startRoom(
        userName: String,
        playerConnection: PlayerConnection?,
    ) {
        if (_state.value.busy) return
        _state.value = _state.value.copy(busy = true, errorText = null)
        engineScope.launch {
            val snap = readLocalSnapshot(playerConnection)
            val payload = JSONObject().apply {
                put("memberId", memberId)
                put("name", userName.ifBlank { "Host" })
                put("trackId", snap.trackId)
                put("trackTitle", snap.title)
                put("trackArtist", snap.artist)
                put("trackThumb", snap.thumb)
                put("isPlaying", snap.isPlaying)
                put("positionMs", snap.positionMs)
            }
            val resp = postJson("/create", payload)
            val room = resp?.optJSONObject("room")
            if (room != null) {
                val code = room.optString("code", "")
                _state.value = JamSessionUiState(
                    active = code.isNotBlank(),
                    code = code,
                    isHost = true,
                    allowGuestQueue = room.optBoolean("allowGuestQueue", true),
                    members = parseMembers(room),
                    busy = false,
                )
                startLoop(userName.ifBlank { "Host" }, playerConnection)
            } else {
                _state.value = _state.value.copy(busy = false, errorText = "Gagal membuat ruang. Coba lagi sebentar.")
            }
        }
    }

    fun joinRoom(
        rawCode: String,
        userName: String,
        playerConnection: PlayerConnection?,
        notFoundMessage: String,
    ) {
        val code = rawCode.trim().uppercase()
        if (code.length < 4 || _state.value.busy) return
        _state.value = _state.value.copy(busy = true, errorText = null)
        engineScope.launch {
            val payload = JSONObject().apply {
                put("code", code)
                put("memberId", memberId)
                put("name", userName.ifBlank { "Teman" })
            }
            val resp = postJson("/join", payload)
            val room = resp?.optJSONObject("room")
            if (room != null) {
                lastAppliedTrackId = ""
                _state.value = JamSessionUiState(
                    active = true,
                    code = room.optString("code", code),
                    isHost = false,
                    allowGuestQueue = room.optBoolean("allowGuestQueue", true),
                    members = parseMembers(room),
                    busy = false,
                )
                applyRemoteToPlayer(room, playerConnection)
                startLoop(userName.ifBlank { "Teman" }, playerConnection)
            } else {
                _state.value = _state.value.copy(busy = false, errorText = notFoundMessage)
            }
        }
    }

    fun setAllowGuestQueue(allow: Boolean) {
        _state.value = _state.value.copy(allowGuestQueue = allow)
    }

    fun leaveRoom() {
        val cur = _state.value
        loopJob?.cancel()
        loopJob = null
        lastAppliedTrackId = ""
        _state.value = JamSessionUiState()
        if (cur.active && cur.code.isNotBlank()) {
            engineScope.launch {
                postJson(
                    "/leave",
                    JSONObject().apply {
                        put("code", cur.code)
                        put("memberId", memberId)
                    },
                )
            }
        }
    }

    private fun startLoop(userName: String, playerConnection: PlayerConnection?) {
        loopJob?.cancel()
        loopJob = engineScope.launch {
            while (isActive && _state.value.active) {
                val cur = _state.value
                val payload = JSONObject().apply {
                    put("code", cur.code)
                    put("memberId", memberId)
                    put("name", userName)
                }
                if (cur.isHost) {
                    val snap = readLocalSnapshot(playerConnection)
                    payload.put("trackId", snap.trackId)
                    payload.put("trackTitle", snap.title)
                    payload.put("trackArtist", snap.artist)
                    payload.put("trackThumb", snap.thumb)
                    payload.put("isPlaying", snap.isPlaying)
                    payload.put("positionMs", snap.positionMs)
                    payload.put("allowGuestQueue", cur.allowGuestQueue)
                }
                val resp = postJson("/state", payload)
                val room = resp?.optJSONObject("room")
                if (room != null) {
                    _state.value = _state.value.copy(
                        allowGuestQueue = room.optBoolean("allowGuestQueue", cur.allowGuestQueue),
                        members = parseMembers(room),
                    )
                    if (!cur.isHost) {
                        applyRemoteToPlayer(room, playerConnection)
                    }
                } else if (resp != null && resp.optString("error") == "not_found") {
                    _state.value = JamSessionUiState()
                    break
                }
                delay(if (cur.isHost) 1600L else 1400L)
            }
        }
    }

    private data class LocalSnap(
        val trackId: String,
        val title: String,
        val artist: String,
        val thumb: String,
        val isPlaying: Boolean,
        val positionMs: Long,
    )

    private suspend fun readLocalSnapshot(pc: PlayerConnection?): LocalSnap = withContext(Dispatchers.Main) {
        val info = pc?.uiState?.trackInfo?.value
        val p = pc?.player
        LocalSnap(
            trackId = info?.mediaId.orEmpty(),
            title = info?.title.orEmpty(),
            artist = info?.artist.orEmpty(),
            thumb = info?.thumbnailUrl.orEmpty(),
            isPlaying = p?.isPlaying == true,
            positionMs = p?.currentPosition?.coerceAtLeast(0L) ?: 0L,
        )
    }

    private suspend fun applyRemoteToPlayer(room: JSONObject, pc: PlayerConnection?) {
        val conn = pc ?: return
        val remoteTrackId = room.optString("trackId", "").trim()
        if (remoteTrackId.isBlank()) return
        val remotePlaying = room.optBoolean("isPlaying", false)
        val remotePos = room.optLong("positionMs", 0L)
        val updatedAt = room.optLong("updatedAt", 0L)
        val serverNow = room.optLong("serverNow", updatedAt)
        val elapsedSinceUpdate = if (remotePlaying && serverNow > updatedAt) (serverNow - updatedAt).coerceAtMost(8000L) else 0L
        val targetPos = (remotePos + elapsedSinceUpdate).coerceAtLeast(0L)

        withContext(Dispatchers.Main) {
            val currentId = conn.uiState.trackInfo.value?.mediaId.orEmpty()
            val p = conn.player
            if (remoteTrackId != currentId && remoteTrackId != lastAppliedTrackId) {
                lastAppliedTrackId = remoteTrackId
                runCatching {
                    conn.playQueue(YouTubeQueue(WatchEndpoint(videoId = remoteTrackId)))
                }
                return@withContext
            }
            if (remoteTrackId == currentId) {
                if (remotePlaying && !p.isPlaying) {
                    runCatching { p.play() }
                } else if (!remotePlaying && p.isPlaying) {
                    runCatching { p.pause() }
                }
                val drift = abs(p.currentPosition - targetPos)
                if (drift > 1300L && p.duration > 0L) {
                    runCatching { p.seekTo(targetPos.coerceAtMost(p.duration)) }
                }
            }
        }
    }

    private fun parseMembers(room: JSONObject): List<JamMember> {
        val arr = room.optJSONArray("members") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    JamMember(
                        id = o.optString("id", ""),
                        name = o.optString("name", "Teman"),
                        isHost = o.optBoolean("isHost", false),
                    ),
                )
            }
        }
    }

    private fun postJson(path: String, body: JSONObject): JSONObject? = runCatching {
        val req = Request.Builder()
            .url("$BASE_URL$path")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (raw.isBlank()) null else JSONObject(raw)
        }
    }.getOrNull()
}

/**
 * Clean Dark OLED pop-up sheet for Dengar Bersama (BETA) — 100% free of system/technical jargon.
 */
@Composable
fun SwaraListenTogetherDialog(
    playerConnection: PlayerConnection?,
    userName: String,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val jam by SwaraListenTogetherEngine.state.collectAsState()
    var joinCode by remember { mutableStateOf("") }
    val notFoundMsg = stringResource(R.string.swara_jam_room_not_found)
    val copiedMsg = stringResource(R.string.swara_jam_code_copied)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = true),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 20.dp, vertical = 22.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 430.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF141418))
                    .border(1.dp, Color(0xFF26262E), RoundedCornerShape(28.dp))
                    .clickable(enabled = false) {}
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header: Title + BETA badge + Close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.swara_jam_title),
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFFFACC15))
                                .padding(horizontal = 8.5.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.swara_jam_beta),
                                color = Color(0xFF111111),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                            )
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF23232A))
                            .clickable(onClick = onDismiss),
                    ) {
                        Text("✕", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (!jam.active) {
                    Text(
                        text = stringResource(R.string.swara_jam_subtitle),
                        color = Color(0xFFA1A1AA),
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                    )

                    // Primary Start Room button
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White)
                            .clickable(enabled = !jam.busy) {
                                SwaraListenTogetherEngine.startRoom(userName, playerConnection)
                            },
                    ) {
                        if (jam.busy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.Black)
                        } else {
                            Text(
                                text = stringResource(R.string.swara_jam_start_room),
                                color = Color.Black,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Spacer(Modifier.height(2.dp))

                    // Join Room code input + button
                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = { joinCode = it.uppercase().take(6) },
                        singleLine = true,
                        placeholder = {
                            Text(stringResource(R.string.swara_jam_code_hint), color = Color(0xFF71717A), fontSize = 13.5.sp)
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color(0xFF2A2A34),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Color.White,
                            focusedContainerColor = Color(0xFF1A1A20),
                            unfocusedContainerColor = Color(0xFF1A1A20),
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF23232A))
                            .border(1.dp, Color(0xFF34343E), RoundedCornerShape(999.dp))
                            .clickable(enabled = !jam.busy && joinCode.trim().length >= 4) {
                                SwaraListenTogetherEngine.joinRoom(joinCode, userName, playerConnection, notFoundMsg)
                            },
                    ) {
                        Text(
                            text = stringResource(R.string.swara_jam_join_room),
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    jam.errorText?.let { err ->
                        Text(
                            text = err,
                            color = Color(0xFFFF8A80),
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    // Now Playing preview inside room
                    val currentTrack = playerConnection?.mediaMetadata?.collectAsState()?.value
                    if (currentTrack != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF1A1A22))
                                .border(1.dp, Color(0xFF2A2A35), RoundedCornerShape(18.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF262632)),
                            ) {
                                androidx.compose.material3.Icon(
                                    painter = androidx.compose.ui.res.painterResource(R.drawable.ic_mochy_mark),
                                    contentDescription = null,
                                    tint = Color(0xFFFACC15),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentTrack.title,
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = currentTrack.artists.joinToString { it.name }.ifBlank { "Swara" },
                                    color = Color(0xFFA1A1AA),
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Active Room Card
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF1A1A22))
                            .border(1.dp, Color(0xFF2E2E3A), RoundedCornerShape(22.dp))
                            .padding(vertical = 18.dp, horizontal = 16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.swara_jam_room_code),
                            color = Color(0xFFA1A1AA),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = jam.code,
                            color = Color.White,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 5.sp,
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White)
                                    .clickable {
                                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Swara Room", jam.code))
                                        TopToaster.show(text = copiedMsg, iconRes = R.drawable.ic_mochy_mark)
                                    },
                            ) {
                                Text(
                                    text = stringResource(R.string.swara_jam_copy_code),
                                    color = Color.Black,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            val trackTitle = currentTrack?.title?.takeIf { it.isNotBlank() }
                            val inviteText = if (trackTitle != null) {
                                stringResource(R.string.swara_jam_invite_rich, userName, trackTitle, jam.code)
                            } else {
                                stringResource(R.string.swara_jam_invite_text, jam.code)
                            }
                            val chooserTitle = stringResource(R.string.swara_jam_invite)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xFFFACC15))
                                    .clickable {
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, inviteText)
                                        }
                                        ctx.startActivity(Intent.createChooser(send, chooserTitle))
                                    },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    androidx.compose.material3.Icon(
                                        painter = androidx.compose.ui.res.painterResource(R.drawable.share),
                                        contentDescription = null,
                                        tint = Color(0xFF111111),
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.swara_jam_invite),
                                        color = Color(0xFF111111),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                    }

                    // Listeners list with initial avatars
                    val count = jam.members.size.coerceAtLeast(1)
                    Text(
                        text = stringResource(R.string.swara_jam_listeners_count, count),
                        color = Color(0xFFD4D4D8),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        jam.members.forEach { m ->
                            val initial = m.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "S"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF1A1A22))
                                    .border(1.dp, Color(0xFF262632), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(if (m.isHost) Color(0xFFFACC15) else Color(0xFF2B2B38)),
                                    ) {
                                        Text(
                                            text = initial,
                                            color = if (m.isHost) Color(0xFF111111) else Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                    Text(
                                        text = m.name,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                }
                                if (m.isHost) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xFFFACC15).copy(alpha = 0.16f))
                                            .padding(horizontal = 9.dp, vertical = 3.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.swara_jam_host_badge),
                                            color = Color(0xFFFACC15),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (jam.isHost) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF1B1B22))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.swara_jam_allow_queue),
                                color = Color.White,
                                fontSize = 13.5.sp,
                                modifier = Modifier.weight(1f),
                            )
                            AppSwitch(
                                checked = jam.allowGuestQueue,
                                onCheckedChange = { SwaraListenTogetherEngine.setAllowGuestQueue(it) },
                            )
                        }
                    }

                    // End / Leave button
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF2B1B1E))
                            .border(1.dp, Color(0xFF54282E), RoundedCornerShape(999.dp))
                            .clickable {
                                SwaraListenTogetherEngine.leaveRoom()
                            },
                    ) {
                        Text(
                            text = stringResource(if (jam.isHost) R.string.swara_jam_end_room else R.string.swara_jam_leave_room),
                            color = Color(0xFFFFB4AB),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
