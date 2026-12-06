package com.mochyy.mochymusic.ui.screens.profile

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.ui.component.SwaraSheetSurface
import com.mochyy.mochymusic.ui.component.TopToaster
import com.mochyy.mochymusic.ui.player.share.SwaraCodeCodec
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

data class SwaraBlendMember(
    val id: String,
    val email: String,
    val name: String,
    val songCount: Int,
)

data class SwaraBlendItem(
    val code: String,
    val name: String,
    val members: List<SwaraBlendMember>,
)

@Composable
fun SwaraBlendSheet(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val db = LocalDatabase.current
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
    val myTopSongs = remember(recentEvents) {
        recentEvents.map { it.song }.distinctBy { it.id }.take(10)
    }

    var savedBlends by remember { mutableStateOf<List<SwaraBlendItem>>(emptyList()) }
    var activeBlend by remember { mutableStateOf<SwaraBlendItem?>(null) }
    var loadingList by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showJoinField by remember { mutableStateOf(false) }
    var codeInput by remember { mutableStateOf("") }
    var showInviteQr by remember { mutableStateOf(false) }
    var showBlendMenu by remember { mutableStateOf(false) }

    fun parseBlend(obj: JSONObject): SwaraBlendItem {
        val arr = obj.optJSONArray("members")
        val members = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    add(
                        SwaraBlendMember(
                            id = m.optString("id"),
                            email = m.optString("email"),
                            name = m.optString("name", "Teman"),
                            songCount = m.optJSONArray("songs")?.length() ?: 0,
                        ),
                    )
                }
            }
        }
        return SwaraBlendItem(
            code = obj.optString("code"),
            name = obj.optString("name").ifBlank { members.joinToString(" + ") { it.name }.ifBlank { "Blend" } },
            members = members,
        )
    }

    fun buildSongsJson(): JSONArray {
        val arr = JSONArray()
        myTopSongs.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("artist", s.artists.joinToString(", ") { it.name })
                },
            )
        }
        return arr
    }

    suspend fun fetchSavedBlends() {
        loadingList = true
        val list = withContext(Dispatchers.IO) {
            runCatching {
                val q = "email=${URLEncoder.encode(myEmail, "UTF-8")}&userId=${URLEncoder.encode(myId, "UTF-8")}"
                val req = Request.Builder().url("$SWARA_BLEND_BASE/blend/list?$q").get().build()
                blendHttp.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    val arr = JSONObject(raw).optJSONArray("blends")
                    buildList {
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val o = arr.optJSONObject(i) ?: continue
                                add(parseBlend(o))
                            }
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }
        savedBlends = list
        loadingList = false
    }

    LaunchedEffect(myEmail) {
        fetchSavedBlends()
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

    SwaraSheetSurface(
        title = if (activeBlend != null) activeBlend!!.name else "Blend",
        subtitle = if (activeBlend != null) "Kode ${activeBlend!!.code}" else stringResource(R.string.swara_blend_subtitle),
        allowExpandFullScreen = true,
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
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (activeBlend == null) {
                // Primary Create Blend Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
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
                                    showInviteQr = true
                                } else {
                                    error = "Gagal membuat Blend, periksa koneksi internet."
                                }
                            }
                        }
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.Black, strokeWidth = 2.dp)
                    } else {
                        Text("+ Buat Blend", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                    }
                }

                // Toggle Join with Code
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1A1A22))
                        .clickable { showJoinField = !showJoinField }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.swara_blend_join_code), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                }

                if (showJoinField) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) },
                            singleLine = true,
                            placeholder = { Text("Masukkan kode 8 karakter", color = Color(0xFF6B7280), fontSize = 13.sp) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.White,
                                unfocusedBorderColor = Color(0xFF2B2B35),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                cursorColor = Color.White,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .clickable(enabled = !busy && codeInput.length >= 6) {
                                    scope.launch {
                                        busy = true
                                        error = null
                                        val res = withContext(Dispatchers.IO) {
                                            postBlend(
                                                "/blend/join",
                                                JSONObject().apply {
                                                    put("code", codeInput)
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
                                            codeInput = ""
                                            showJoinField = false
                                        } else {
                                            error = "Kode Blend tidak ditemukan"
                                        }
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 15.dp),
                        ) {
                            Text("Gabung", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                error?.let { Text(it, color = Color(0xFFF87171), fontSize = 12.sp) }

                // Saved Blends List (synced from account on server)
                if (loadingList) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    }
                } else if (savedBlends.isEmpty()) {
                    Text(
                        text = "Belum ada Blend. Ketuk + Buat Blend untuk membuat campuran lagu dengan teman.",
                        color = Color(0xFF9CA3AF),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedBlends.forEach { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF17171F))
                                    .clickable {
                                        activeBlend = item
                                        showInviteQr = false
                                        showBlendMenu = false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF2563EB)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(item.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = if (item.members.size <= 1) "Menunggu teman bergabung" else "${item.members.size} anggota · ${item.members.joinToString(", ") { it.name }}",
                                        color = Color(0xFF9CA3AF),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text("›", color = Color(0xFF6B7280), fontSize = 20.sp)
                            }
                        }
                    }
                }
            } else {
                val b = activeBlend!!
                val formattedCode = if (b.code.length == 8) "${b.code.take(4)} ${b.code.drop(4)}" else b.code

                // Top Blend Header with Back & Overflow Menu (...)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF1E1E28))
                            .clickable {
                                activeBlend = null
                                showBlendMenu = false
                                showInviteQr = false
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text("‹ Daftar Blend", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E1E28))
                            .clickable { showBlendMenu = !showBlendMenu },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("⋯", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                }

                if (showBlendMenu) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF181822))
                            .border(1.dp, Color(0xFF2B2B38), RoundedCornerShape(16.dp)),
                    ) {
                        listOf(
                            "Undang teman" to { showInviteQr = true; showBlendMenu = false },
                            "Simpan sebagai playlist" to {
                                TopToaster.show(text = "Blend ${b.name} disimpan ke Playlist", iconRes = R.drawable.ic_mochy_mark)
                                showBlendMenu = false
                            },
                            "Bagikan kartu" to {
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
                                Text(label, color = Color.White, fontSize = 14.sp)
                            }
                            HorizontalDivider(color = Color(0xFF252532))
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

                // Blend Hero Card
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF17171E))
                        .border(1.dp, Color(0xFF282834), RoundedCornerShape(20.dp))
                        .padding(18.dp),
                ) {
                    Text(b.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text(
                        text = if (b.members.size <= 1) "Menunggu teman bergabung (${b.members.size} dari 10 anggota)" else b.members.joinToString(" • ") { it.name },
                        color = Color(0xFF9CA3AF),
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center,
                    )

                    if (showInviteQr || b.members.size <= 1) {
                        val qrBmp = remember(b.code) {
                            SwaraCodeCodec.generateQrBitmap("https://swaraapp.my.id/jam/${b.code}", 320)
                        }
                        Text(
                            text = formattedCode,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp,
                            letterSpacing = 2.sp,
                        )
                        Box(
                            modifier = Modifier
                                .size(156.dp)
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

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .clickable {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Gabung Blend Swara (${b.code}): https://swaraapp.my.id/jam/${b.code}")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Undang ke Blend"))
                            }
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Bagikan tautan", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF1D1D24))
                            .border(1.dp, Color(0xFF2E2E3A), RoundedCornerShape(14.dp))
                            .clickable {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Swara Blend", b.code))
                                TopToaster.show(text = "Kode Blend disalin: ${b.code}", iconRes = R.drawable.ic_mochy_mark)
                            }
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Salin kode", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
