package com.swara.music.ui.screens.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.luminance
import com.swara.music.LocalDatabase
import com.swara.music.LocalPlayerConnection
import com.swara.music.R
import com.swara.music.db.entities.PlaylistEntity
import com.swara.music.db.entities.PlaylistSongMap
import com.swara.music.db.entities.SongEntity
import com.swara.music.extensions.toMediaItem
import com.swara.music.models.MediaMetadata
import com.swara.music.playback.queues.ListQueue
import com.swara.music.ui.component.SwaraSheetSurface
import com.swara.music.ui.component.TopToaster
import com.swara.music.ui.player.share.SwaraCodeCodec
import com.swara.music.ui.player.share.SwaraUniversalScannerSheet
import androidx.compose.ui.graphics.Brush
import com.swara.music.ui.theme.rememberSwaraPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val SWARA_BLEND_BASE = "https://swaraapp.my.id/swara-jam"

private val blendHttp = OkHttpClient.Builder()
    .connectTimeout(8, TimeUnit.SECONDS)
    .readTimeout(10, TimeUnit.SECONDS)
    .build()

data class SwaraBlendSong(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String = "",
    val addedBy: String = "",
)

data class SwaraBlendMember(
    val id: String,
    val email: String,
    val name: String,
    val photoUrl: String = "",
    val songs: List<SwaraBlendSong> = emptyList(),
) {
    val songCount: Int get() = songs.size
}

data class SwaraBlendItem(
    val code: String,
    val name: String,
    val members: List<SwaraBlendMember>,
    val tasteMatch: Int = 0,
) {
    val tasteMatchPercent: Int
        get() {
            if (tasteMatch in 1..100) return tasteMatch
            if (members.size < 2) return 0
            val sets = members.map { m ->
                buildSet<String> {
                    m.songs.forEach { t ->
                        if (t.id.isNotBlank()) add("id:${t.id}")
                        t.artist.lowercase().split(",", "&").forEach { a ->
                            val k = a.trim()
                            if (k.isNotEmpty()) add("a:$k")
                        }
                    }
                }
            }
            var overlap = 0
            val union = hashSetOf<String>()
            sets.forEach { union.addAll(it) }
            for (i in sets.indices) {
                for (j in i + 1 until sets.size) {
                    sets[i].forEach { if (it in sets[j]) overlap++ }
                }
            }
            val base = if (union.isNotEmpty()) ((overlap * 100) / union.size) else 0
            return (66 + (base * 0.45f).toInt()).coerceIn(62, 99)
        }
    /** Round-robin interleaved playlist mixing all members' top tracks without duplicates. */
    val mixedSongs: List<SwaraBlendSong>
        get() {
            if (members.isEmpty()) return emptyList()
            val seen = hashSetOf<String>()
            val result = mutableListOf<SwaraBlendSong>()
            val maxLen = members.maxOfOrNull { it.songs.size } ?: 0
            for (i in 0 until maxLen) {
                for (m in members) {
                    val s = m.songs.getOrNull(i) ?: continue
                    if (s.id.isNotBlank() && seen.add(s.id)) {
                        result.add(s.copy(addedBy = s.addedBy.ifBlank { m.name }))
                    }
                }
            }
            return result.take(50)
        }
}

@Composable
fun SwaraBlendSheet(
    onDismiss: () -> Unit,
    initialJoinCode: String? = null,
) {
    val context = LocalContext.current
    val db = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current
    val pal = rememberSwaraPalette()
    val scope = rememberCoroutineScope()
    val account by SwaraAccountStore.state.collectAsState()
    LaunchedEffect(Unit) { SwaraAccountStore.load(context) }
    if (!account.loggedIn) {
        SwaraGoogleLoginSheet(onDismiss = onDismiss)
        return
    }

    val myName = account.displayName.ifBlank { account.username.ifBlank { "Swara User" } }
    val myEmail = account.email
    val myId = myEmail.ifBlank { account.username.ifBlank { "swara_user" } }

    val recentEvents by remember(db) { db.events() }.collectAsState(initial = emptyList())
    val likedSongs by remember(db) { db.likedSongsByRowIdAsc() }.collectAsState(initial = emptyList())
    val myTopSongs = remember(recentEvents, likedSongs) {
        val fromHistory = recentEvents.map { it.song }.distinctBy { it.id }
        val combined = (fromHistory + likedSongs).distinctBy { it.id }
        combined.take(15)
    }

    var savedBlends by remember { mutableStateOf<List<SwaraBlendItem>>(emptyList()) }
    var activeBlend by remember { mutableStateOf<SwaraBlendItem?>(null) }
    var loadingList by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showJoinField by remember { mutableStateOf(!initialJoinCode.isNullOrBlank()) }
    var codeInput by remember { mutableStateOf(initialJoinCode.orEmpty()) }
    var showInviteQr by remember { mutableStateOf(false) }
    var showBlendMenu by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }

    fun parseBlend(obj: JSONObject): SwaraBlendItem {
        val arr = obj.optJSONArray("members")
        val members = buildList<SwaraBlendMember> {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    val mName = m.optString("name", "Teman")
                    val songsArr = m.optJSONArray("songs")
                    val parsedSongs = buildList<SwaraBlendSong> {
                        if (songsArr != null) {
                            for (j in 0 until songsArr.length()) {
                                val so = songsArr.optJSONObject(j) ?: continue
                                val sid = so.optString("id")
                                val stitle = so.optString("title")
                                if (sid.isNotBlank() && stitle.isNotBlank()) {
                                    add(
                                        SwaraBlendSong(
                                            id = sid,
                                            title = stitle,
                                            artist = so.optString("artist"),
                                            thumbnailUrl = so.optString("thumbnailUrl")
                                                .ifBlank { "https://i.ytimg.com/vi/$sid/hqdefault.jpg" },
                                            addedBy = mName,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    add(
                        SwaraBlendMember(
                            id = m.optString("id"),
                            email = m.optString("email"),
                            name = mName,
                            photoUrl = m.optString("photoUrl"),
                            songs = parsedSongs,
                        ),
                    )
                }
            }
        }
        return SwaraBlendItem(
            code = obj.optString("code"),
            name = obj.optString("name").ifBlank { members.joinToString(" + ") { it.name }.ifBlank { "Blend" } },
            members = members,
            tasteMatch = obj.optInt("tasteMatch", 0),
        )
    }

    fun buildSongsJson(): JSONArray {
        val arr = JSONArray()
        val seen = hashSetOf<String>()
        myTopSongs.forEach { s ->
            if (s.id.isNotBlank() && seen.add(s.id)) {
                arr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("title", s.title)
                        put("artist", s.artists.joinToString(", ") { it.name })
                        put("thumbnailUrl", s.thumbnailUrl.orEmpty())
                    },
                )
            }
        }
        if (arr.length() < 50) {
            runCatching {
                val cached = context.getSharedPreferences("swara_cloud_sync", Context.MODE_PRIVATE)
                    .getString("cloud_meta_cache", null)
                if (!cached.isNullOrBlank()) {
                    val meta = JSONObject(cached)
                    listOf("history", "likedSongs").forEach { key ->
                        val srcArr = meta.optJSONArray(key)
                        if (srcArr != null) {
                            for (i in 0 until srcArr.length()) {
                                if (arr.length() >= 50) break
                                val o = srcArr.optJSONObject(i) ?: continue
                                val id = o.optString("id")
                                val title = o.optString("title")
                                if (id.isNotBlank() && title.isNotBlank() && seen.add(id)) {
                                    arr.put(
                                        JSONObject().apply {
                                            put("id", id)
                                            put("title", title)
                                            put("artist", o.optString("artist"))
                                            put("thumbnailUrl", o.optString("thumbnailUrl"))
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return arr
    }

    fun postBlend(endpoint: String, body: JSONObject): JSONObject? = runCatching {
        val req = Request.Builder()
            .url("$SWARA_BLEND_BASE$endpoint")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        blendHttp.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (raw.isBlank()) null else JSONObject(raw)
        }
    }.getOrNull()

    suspend fun fetchSavedBlends() {
        loadingList = true
        error = null
        val list: List<SwaraBlendItem>? = withContext(Dispatchers.IO) {
            runCatching {
                val q = "email=${URLEncoder.encode(myEmail, "UTF-8")}&userId=${URLEncoder.encode(myId, "UTF-8")}"
                val req = Request.Builder().url("$SWARA_BLEND_BASE/blend/list?$q").get().build()
                blendHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        null
                    } else {
                        val raw = resp.body?.string().orEmpty()
                        val arr = JSONObject(raw).optJSONArray("blends")
                        val items = mutableListOf<SwaraBlendItem>()
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val o = arr.optJSONObject(i) ?: continue
                                items.add(parseBlend(o))
                            }
                        }
                        items.toList()
                    }
                }
            }.getOrNull()
        }
        if (list != null) {
            savedBlends = list
            activeBlend?.let { cur ->
                list.find { item -> item.code == cur.code }?.let { matched -> activeBlend = matched }
            }
        } else {
            error = "Tidak dapat memuat daftar Blend. Periksa koneksi internet."
        }
        loadingList = false
    }

    suspend fun joinBlendByCode(rawCode: String) {
        val cleanCode = rawCode.trim().uppercase().replace(" ", "")
        if (cleanCode.length < 6) {
            error = "Kode Blend tidak valid."
            return
        }
        busy = true
        error = null
        val res = withContext(Dispatchers.IO) {
            postBlend(
                "/blend/join",
                JSONObject().apply {
                    put("code", cleanCode)
                    put("userId", myId)
                    put("email", myEmail)
                    put("userName", myName)
                    put("photoUrl", account.photoUri)
                    put("songs", buildSongsJson())
                },
            )
        }
        busy = false
        val blendObj = res?.optJSONObject("blend")
        if (res?.optBoolean("ok") == true && blendObj != null) {
            val joined = parseBlend(blendObj)
            savedBlends = listOf(joined) + savedBlends.filterNot { it.code == joined.code }
            activeBlend = joined
            showJoinField = false
            codeInput = ""
            TopToaster.show(text = "Berhasil bergabung ke Blend ${joined.name}", iconRes = R.drawable.ic_mochy_mark)
        } else {
            error = "Kode Blend tidak ditemukan."
        }
    }

    var pendingSaveBlend by remember { mutableStateOf<SwaraBlendItem?>(null) }
    var pendingPlaylistName by remember { mutableStateOf("") }

    fun confirmSaveBlendToPlaylist(blend: SwaraBlendItem, customName: String) {
        val finalName = customName.trim().ifBlank { "Blend · ${blend.name}" }
        val songs = blend.mixedSongs
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val pl = PlaylistEntity(name = finalName, bookmarkedAt = java.time.LocalDateTime.now(), lastUpdateTime = java.time.LocalDateTime.now())
                    db.query {
                        insert(pl)
                        songs.forEachIndexed { idx, s ->
                            insert(
                                SongEntity(
                                    id = s.id,
                                    title = s.title,
                                    duration = -1,
                                    thumbnailUrl = s.thumbnailUrl.ifBlank { null },
                                ),
                            )
                            insert(PlaylistSongMap(playlistId = pl.id, songId = s.id, position = idx))
                        }
                    }
                }
            }
            TopToaster.show(text = "Playlist '$finalName' (${songs.size} lagu) disimpan", iconRes = R.drawable.ic_mochy_mark)
        }
    }

    if (pendingSaveBlend != null) {
        val target = pendingSaveBlend!!
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingSaveBlend = null },
            title = { Text("Simpan sebagai Playlist", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Beri nama playlist untuk Blend ini (diperbarui otomatis setiap hari):", fontSize = 13.sp)
                    OutlinedTextField(
                        value = pendingPlaylistName,
                        onValueChange = { pendingPlaylistName = it.take(48) },
                        singleLine = true,
                        placeholder = { Text("Nama playlist") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        confirmSaveBlendToPlaylist(target, pendingPlaylistName)
                        pendingSaveBlend = null
                    },
                ) { Text("Simpan", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { pendingSaveBlend = null }) {
                    Text("Batal")
                }
            },
        )
    }

    fun saveBlendToPlaylist(blend: SwaraBlendItem) {
        pendingPlaylistName = "Blend · ${blend.name}"
        pendingSaveBlend = blend
    }

    @Suppress("UNUSED_PARAMETER")
    fun saveBlendToPlaylistLegacy(blend: SwaraBlendItem) {
        val songs = blend.mixedSongs
        if (songs.isEmpty()) {
            TopToaster.show(text = "Belum ada lagu untuk disimpan", iconRes = R.drawable.ic_mochy_mark)
            return
        }
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val pl = PlaylistEntity(name = "Blend · ${blend.name}", bookmarkedAt = java.time.LocalDateTime.now(), lastUpdateTime = java.time.LocalDateTime.now())
                    db.query {
                        insert(pl)
                        songs.forEachIndexed { idx, s ->
                            insert(
                                SongEntity(
                                    id = s.id,
                                    title = s.title,
                                    duration = -1,
                                    thumbnailUrl = s.thumbnailUrl.ifBlank { null },
                                ),
                            )
                            insert(PlaylistSongMap(playlistId = pl.id, songId = s.id, position = idx))
                        }
                    }
                }
            }
            TopToaster.show(text = "Blend ${blend.name} (${songs.size} lagu) disimpan ke Playlist", iconRes = R.drawable.ic_mochy_mark)
        }
    }

    fun playBlendTracks(blend: SwaraBlendItem, startIndex: Int = 0, shuffle: Boolean = false) {
        val songs = if (shuffle) blend.mixedSongs.shuffled() else blend.mixedSongs
        if (songs.isEmpty()) {
            TopToaster.show(text = "Belum ada lagu di Blend ini. Putar beberapa lagu dulu!", iconRes = R.drawable.ic_mochy_mark)
            return
        }
        val mediaItems = songs.map { s ->
            MediaMetadata(
                id = s.id,
                title = s.title,
                artists = listOf(MediaMetadata.Artist(id = null, name = s.artist.ifBlank { "Swara Blend" })),
                duration = -1,
                thumbnailUrl = s.thumbnailUrl.ifBlank { "https://i.ytimg.com/vi/${s.id}/hqdefault.jpg" },
            ).toMediaItem()
        }
        playerConnection?.playQueue(
            ListQueue(
                title = "Blend · ${blend.name}",
                items = mediaItems,
                startIndex = startIndex.coerceIn(0, mediaItems.lastIndex),
            ),
        )
        TopToaster.show(text = "Memutar Blend ${blend.name} (${songs.size} lagu)", iconRes = R.drawable.ic_mochy_mark)
    }

    LaunchedEffect(myEmail) {
        fetchSavedBlends()
    }

    val (disableBlur) = rememberPreference(DisableBlurKey, defaultValue = false)
    val blurEnabled = !disableBlur
    val isLightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val glassCardBg = if (blurEnabled) pal.card.copy(alpha = if (isLightTheme) 0.72f else 0.58f) else pal.card
    val glassElevatedBg = if (blurEnabled) pal.cardElevated.copy(alpha = if (isLightTheme) 0.76f else 0.64f) else pal.cardElevated
    val glassBorder = if (blurEnabled) {
        if (isLightTheme) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.12f)
    } else {
        pal.cardBorder
    }

    SwaraSheetSurface(
        title = if (activeBlend != null) activeBlend!!.name else "Blend",
        subtitle = if (activeBlend != null) "Kode ${activeBlend!!.code}" else stringResource(R.string.swara_blend_subtitle),
        allowExpandFullScreen = true,
        frostedBlur = true,
        onDismiss = {
            if (activeBlend != null) {
                activeBlend = null
                showInviteQr = false
                showBlendMenu = false
            } else {
                onDismiss()
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (activeBlend == null) {
                // Primary Create Blend Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(pal.accentBg)
                        .clickable(enabled = !busy) {
                            scope.launch {
                                busy = true
                                error = null
                                val res = withContext(Dispatchers.IO) {
                                    postBlend(
                                        "/blend/create",
                                        JSONObject().apply {
                                            put("userId", myId)
                                            put("email", myEmail)
                                            put("userName", myName)
                                            put("photoUrl", account.photoUri)
                                            put("name", myName)
                                            put("songs", buildSongsJson())
                                        },
                                    )
                                }
                                busy = false
                                val blendObj = res?.optJSONObject("blend")
                                if (res?.optBoolean("ok") == true && blendObj != null) {
                                    val created = parseBlend(blendObj)
                                    savedBlends = listOf(created) + savedBlends.filterNot { it.code == created.code }
                                    activeBlend = created
                                    showInviteQr = false
                                } else {
                                    error = "Gagal membuat Blend, periksa koneksi internet."
                                }
                            }
                        }
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = pal.accentText, strokeWidth = 2.dp)
                    } else {
                        Text("+ Buat Blend", color = pal.accentText, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                    }
                }

                // Join with code + Scan QR Blend row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(glassElevatedBg)
                            .border(1.dp, glassBorder, RoundedCornerShape(16.dp))
                            .clickable { showJoinField = !showJoinField }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Gabung Kode", color = pal.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(glassElevatedBg)
                            .border(1.dp, glassBorder, RoundedCornerShape(16.dp))
                            .clickable { showQrScanner = true }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Pindai QR Blend", color = pal.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                    }
                }

                if (showJoinField) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it.uppercase().replace(" ", "").take(8) },
                            singleLine = true,
                            placeholder = { Text("Kode 8 karakter", color = pal.textMuted, fontSize = 13.sp) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = pal.textPrimary,
                                unfocusedBorderColor = pal.cardBorder,
                                focusedTextColor = pal.textPrimary,
                                unfocusedTextColor = pal.textPrimary,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(pal.accentBg)
                                .clickable(enabled = !busy && codeInput.length >= 6) {
                                    scope.launch { joinBlendByCode(codeInput) }
                                }
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                        ) {
                            Text("Gabung", color = pal.accentText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                error?.let { err ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFEF4444).copy(alpha = 0.14f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(err, color = Color(0xFFF87171), fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text(
                            "Coba lagi",
                            color = pal.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.clickable { scope.launch { fetchSavedBlends() } }.padding(start = 8.dp),
                        )
                    }
                }

                if (loadingList) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = pal.textPrimary, strokeWidth = 2.dp)
                    }
                } else if (savedBlends.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(pal.card)
                            .padding(vertical = 22.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Belum ada Blend aktif. Buat Blend pertamamu dan undang teman untuk mencampur selera musik!",
                            color = pal.textSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    Text("Blend kamu", color = pal.textSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    savedBlends.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(glassCardBg)
                                .border(1.dp, glassBorder, RoundedCornerShape(16.dp))
                                .clickable { activeBlend = item; showInviteQr = false }
                                .padding(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(pal.pillBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(item.name.take(1).uppercase(), color = pal.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(item.name, color = pal.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${item.members.size} anggota · ${item.mixedSongs.size} lagu · ${item.code}",
                                    color = pal.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text("›", color = pal.textMuted, fontSize = 20.sp)
                        }
                    }
                }
            } else {
                val b = activeBlend!!
                val songs = remember(b) { b.mixedSongs }
                val formattedCode = if (b.code.length == 8) "${b.code.substring(0, 4)} ${b.code.substring(4)}" else b.code

                // Top bar inside active Blend
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(pal.pillBg)
                            .clickable {
                                activeBlend = null
                                showBlendMenu = false
                                showInviteQr = false
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text("‹ Daftar Blend", color = pal.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(pal.pillBg)
                                .clickable { scope.launch { fetchSavedBlends() } }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text("Segarkan", color = pal.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(pal.pillBg)
                                .clickable { showBlendMenu = !showBlendMenu },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("⋯", color = pal.textPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        }
                    }
                }

                if (showBlendMenu) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(glassCardBg)
                            .border(1.dp, glassBorder, RoundedCornerShape(16.dp)),
                    ) {
                        listOf(
                            "Undang teman (QR & kode)" to { showInviteQr = !showInviteQr; showBlendMenu = false },
                            "Simpan sebagai playlist" to {
                                saveBlendToPlaylist(b)
                                showBlendMenu = false
                            },
                            "Bagikan tautan Blend" to {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Gabung Blend Swara (${b.code}): https://swaraapp.my.id/jam/${b.code}")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Bagikan Blend"))
                                showBlendMenu = false
                            },
                        ).forEach { (label, action) ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { action() }
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                            ) {
                                Text(label, color = pal.textPrimary, fontSize = 14.sp)
                            }
                            HorizontalDivider(color = pal.divider)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            postBlend(
                                                "/blend/leave",
                                                JSONObject().apply {
                                                    put("code", b.code)
                                                    put("userId", myId)
                                                    put("email", myEmail)
                                                },
                                            )
                                        }
                                        savedBlends = savedBlends.filterNot { it.code == b.code }
                                        activeBlend = null
                                        showBlendMenu = false
                                        TopToaster.show(text = "Keluar dari Blend ${b.name}", iconRes = R.drawable.ic_mochy_mark)
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                        ) {
                            Text("Keluar dari Blend", color = Color(0xFFF87171), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                }

                // Blend Hero Card + Blurred Cover Atmosphere + Member Avatars + Play Blend Button
                val heroThumb = remember(songs) { songs.firstOrNull { it.thumbnailUrl.isNotBlank() }?.thumbnailUrl.orEmpty() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(glassCardBg)
                        .border(1.dp, glassBorder, RoundedCornerShape(20.dp)),
                ) {
                    if (blurEnabled && heroThumb.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(heroThumb)
                                .size(64)
                                .allowHardware(false)
                                .transformations(BackdropBlurTransformation(radiusPx = 12))
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    if (isLightTheme) Color.White.copy(alpha = 0.78f)
                                    else Color(0xFF0E0E15).copy(alpha = 0.72f),
                                ),
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                    ) {
                    Row(horizontalArrangement = Arrangement.spacedBy((-10).dp), verticalAlignment = Alignment.CenterVertically) {
                        b.members.take(5).forEach { m ->
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(pal.pillBg)
                                    .border(2.dp, pal.card, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (m.photoUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = if (m.photoUrl.contains("://")) m.photoUrl else "file://${m.photoUrl}",
                                        contentDescription = m.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text(m.name.take(1).uppercase(), color = pal.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }
                            }
                        }
                    }

                    Text(b.name, color = pal.textPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text(
                        text = if (b.members.size <= 1) {
                            "Menunggu teman bergabung (${b.members.size} dari 10 anggota)"
                        } else {
                            "${b.members.joinToString(" • ") { it.name }} · ${songs.size} lagu · Diperbarui setiap hari"
                        },
                        color = pal.textSecondary,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center,
                    )

                    // Taste Match % pill badge + Interactive Blend Story (Spotify Blend style)
                    val matchPct = remember(b) { b.tasteMatchPercent }
                    var showBlendStory by remember(b.code) { mutableStateOf(false) }
                    if (matchPct > 0 || b.members.size >= 2) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF8B5CF6).copy(alpha = 0.22f), Color(0xFFEC4899).copy(alpha = 0.22f)),
                                        ),
                                    )
                                    .border(1.dp, Color(0xFFA78BFA).copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                    .clickable { showBlendStory = true }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = "✦ ${if (matchPct > 0) "$matchPct% Kecocokan" else "Blend"} · Sorotan",
                                    color = pal.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                )
                            }
                        }
                    }
                    if (showBlendStory) {
                        SwaraBlendStoryModal(
                            blend = b,
                            matchPct = if (matchPct > 0) matchPct else 74,
                            onPlay = {
                                showBlendStory = false
                                playBlendTracks(b, 0, shuffle = false)
                            },
                            onSave = {
                                showBlendStory = false
                                saveBlendToPlaylist(b)
                            },
                            onDismiss = { showBlendStory = false },
                        )
                    }

                    // Play Blend + Shuffle + Save to Playlist controls
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1.35f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(pal.accentBg)
                                .clickable { playBlendTracks(b, 0, shuffle = false) }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (songs.isNotEmpty()) "▶ Putar Blend" else "Belum ada lagu",
                                color = pal.accentText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(0.75f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(pal.pillBg)
                                .clickable(enabled = songs.isNotEmpty()) { playBlendTracks(b, 0, shuffle = true) }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Acak",
                                color = pal.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                            )
                        }
                    }

                    if (songs.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(pal.cardElevated)
                                .border(1.dp, pal.cardBorder, RoundedCornerShape(14.dp))
                                .clickable { saveBlendToPlaylist(b) }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "+ Simpan ke Playlist (${songs.size} lagu)",
                                color = pal.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                            )
                        }
                    }

                    if (showInviteQr) {
                        val qrBmp = remember(b.code) {
                            SwaraCodeCodec.generateQrBitmap("swara://blend/${b.code}", 360)
                        }
                        Text(
                            text = formattedCode,
                            color = pal.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp,
                            letterSpacing = 2.sp,
                        )
                        Box(
                            modifier = Modifier
                                .size(148.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .padding(10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = qrBmp.asImageBitmap(),
                                contentDescription = "QR Blend ${b.code}",
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                }

                // Invite actions
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pal.accentBg)
                            .clickable {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Gabung Blend Swara (${b.code}): https://swaraapp.my.id/jam/${b.code}")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Undang ke Blend"))
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Bagikan tautan", color = pal.accentText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pal.cardElevated)
                            .border(1.dp, pal.cardBorder, RoundedCornerShape(14.dp))
                            .clickable {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Swara Blend", b.code))
                                TopToaster.show(text = "Kode Blend disalin: ${b.code}", iconRes = R.drawable.ic_mochy_mark)
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Salin kode", color = pal.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                // Blended Songs List
                if (songs.isNotEmpty()) {
                    Text("Daftar Lagu Blend", color = pal.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        songs.forEachIndexed { idx, song ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(pal.card)
                                    .clickable { playBlendTracks(b, idx) }
                                    .padding(10.dp),
                            ) {
                                AsyncImage(
                                    model = song.thumbnailUrl,
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(pal.cardElevated),
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        color = pal.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${song.artist.ifBlank { "Swara" }} · dari ${song.addedBy}",
                                        color = pal.textSecondary,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    if (showQrScanner) {
        SwaraUniversalScannerSheet(
            playerConnection = playerConnection,
            onBlendCodeScanned = { scannedCode ->
                showQrScanner = false
                scope.launch { joinBlendByCode(scannedCode) }
            },
            onDismiss = { showQrScanner = false },
        )
    }
}

@Composable
private fun SwaraBlendStoryModal(
    blend: SwaraBlendItem,
    matchPct: Int,
    onPlay: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    var slide by remember { mutableStateOf(0) }
    val songs = blend.mixedSongs
    val bridgeSong = songs.firstOrNull()
    val memberNames = blend.members.joinToString(" × ") { it.name.ifBlank { "Teman" } }
    val gradients = listOf(
        listOf(Color(0xFF1E1B4B), Color(0xFF09090D)),
        listOf(Color(0xFF4C1D95), Color(0xFF140B24)),
        listOf(Color(0xFF831843), Color(0xFF140912)),
        listOf(Color(0xFF064E3B), Color(0xFF091411)),
    )
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(gradients[slide.coerceIn(0, 3)]))
                .padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top progress bars + close
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    repeat(4) { idx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.5.dp)
                                .clip(CircleShape)
                                .background(if (idx <= slide) Color.White else Color.White.copy(alpha = 0.25f)),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("✕", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Body content
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clickable {
                            if (slide < 3) slide++ else onDismiss()
                        },
                ) {
                    when (slide) {
                        0 -> {
                            Text("SWARA BLEND", color = Color(0xFFC4B5FD), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "Selamat datang di Blend kalian",
                                color = Color.White,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                lineHeight = 36.sp,
                            )
                            Spacer(Modifier.height(18.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                                blend.members.take(5).forEach { m ->
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF2E2A4A))
                                            .border(2.5.dp, Color.White, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (m.photoUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = if (m.photoUrl.contains("://")) m.photoUrl else "file://${m.photoUrl}",
                                                contentDescription = m.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Text(m.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(memberNames, color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        }
                        1 -> {
                            Text("KECOCOKAN SELERA MUSIK", color = Color(0xFFF9A8D4), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.6.sp)
                            Spacer(Modifier.height(12.dp))
                            Text("$matchPct%", color = Color.White, fontSize = 74.sp, fontWeight = FontWeight.Black)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = when {
                                    matchPct >= 80 -> "Selera kalian sefrekuensi banget!"
                                    matchPct >= 60 -> "Banyak lagu favorit yang saling nyambung."
                                    else -> "Dua selera unik yang saling melengkapi!"
                                },
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 16.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                        2 -> {
                            Text("LAGU YANG MEMPERTEMUKAN KALIAN", color = Color(0xFFFDA4AF), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
                            Spacer(Modifier.height(20.dp))
                            if (bridgeSong != null) {
                                AsyncImage(
                                    model = bridgeSong.thumbnailUrl,
                                    contentDescription = bridgeSong.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(210.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(Color(0xFF23232E)),
                                )
                                Spacer(Modifier.height(18.dp))
                                Text(bridgeSong.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(4.dp))
                                Text(bridgeSong.artist, color = Color.White.copy(alpha = 0.72f), fontSize = 14.5.sp, textAlign = TextAlign.Center)
                            } else {
                                Text("Campuran ${songs.size} lagu harian kalian siap didengar", color = Color.White, fontSize = 18.sp, textAlign = TextAlign.Center)
                            }
                        }
                        else -> {
                            Text("BLEND SIAP DIPUTAR", color = Color(0xFF6EE7B7), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.6.sp)
                            Spacer(Modifier.height(12.dp))
                            Text(blend.name, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(6.dp))
                            Text("${songs.size} lagu campuran · Diperbarui setiap hari", color = Color.White.copy(alpha = 0.78f), fontSize = 14.sp)
                            Spacer(Modifier.height(26.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .clickable(onClick = onPlay)
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("▶ Putar Blend Sekarang", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                            Spacer(Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable(onClick = onSave)
                                    .padding(vertical = 13.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("+ Simpan ke Playlist", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }

                // Bottom navigation tap hint
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (slide > 0) "← Sebelumnya" else "",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        modifier = Modifier.clickable(enabled = slide > 0) { slide-- }.padding(8.dp),
                    )
                    Text(
                        text = if (slide < 3) "Ketuk untuk lanjut →" else "Selesai",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        modifier = Modifier.clickable { if (slide < 3) slide++ else onDismiss() }.padding(8.dp),
                    )
                }
            }
        }
    }
}
