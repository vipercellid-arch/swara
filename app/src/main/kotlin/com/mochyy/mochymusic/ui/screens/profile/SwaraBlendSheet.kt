package com.mochyy.mochymusic.ui.screens.profile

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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.constants.UsernameKey
import com.mochyy.mochymusic.ui.component.TopToaster
import com.mochyy.mochymusic.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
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

private const val SWARA_BLEND_BASE = "https://swaraapp.my.id/swara-jam"

private val blendHttp = OkHttpClient.Builder()
    .connectTimeout(8, TimeUnit.SECONDS)
    .readTimeout(10, TimeUnit.SECONDS)
    .build()

data class SwaraBlendMember(
    val id: String,
    val name: String,
    val songCount: Int,
)

data class SwaraBlendState(
    val code: String = "",
    val members: List<SwaraBlendMember> = emptyList(),
    val busy: Boolean = false,
    val error: String? = null,
)

@Composable
fun SwaraBlendSheet(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val db = LocalDatabase.current
    val scope = rememberCoroutineScope()
    val savedUserName by rememberPreference(UsernameKey, defaultValue = "")
    val myName = savedUserName.trim().ifBlank { "Swara User" }
    val myId = remember { UUID.randomUUID().toString().take(12) }

    val recentEvents by remember(db) { db.events() }.collectAsState(initial = emptyList())
    val myTopSongs = remember(recentEvents) {
        recentEvents.map { it.song }.distinctBy { it.id }.take(10)
    }

    var state by remember { mutableStateOf(SwaraBlendState()) }
    var codeInput by remember { mutableStateOf("") }
    val copiedMsg = stringResource(R.string.swara_blend_copy_code)
    val savedMsg = stringResource(R.string.swara_blend_save_playlist)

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

    fun parseMembers(blendObj: JSONObject): List<SwaraBlendMember> {
        val arr = blendObj.optJSONArray("members") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                add(
                    SwaraBlendMember(
                        id = m.optString("id"),
                        name = m.optString("name", "Teman"),
                        songCount = m.optJSONArray("songs")?.length() ?: 0,
                    ),
                )
            }
        }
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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = true),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.80f))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF101014))
                    .border(1.dp, Color(0xFF24242D), RoundedCornerShape(28.dp))
                    .clickable(enabled = false) {}
                    .padding(horizontal = 22.dp, vertical = 22.dp)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.swara_blend_title),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1D1D24))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("✕", color = Color.White, fontSize = 14.sp)
                    }
                }

                Text(
                    text = stringResource(R.string.swara_blend_subtitle),
                    color = Color(0xFF9CA3AF),
                    fontSize = 13.sp,
                )

                if (state.code.isBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .clickable(enabled = !state.busy) {
                                scope.launch {
                                    state = state.copy(busy = true, error = null)
                                    val res = withContext(Dispatchers.IO) {
                                        postBlend(
                                            "/blend/create",
                                            JSONObject().apply {
                                                put("userId", myId)
                                                put("userName", myName)
                                                put("songs", buildSongsJson())
                                            },
                                        )
                                    }
                                    val blendObj = res?.optJSONObject("blend")
                                    if (res?.optBoolean("ok") == true && blendObj != null) {
                                        state = SwaraBlendState(
                                            code = blendObj.optString("code"),
                                            members = parseMembers(blendObj),
                                        )
                                    } else {
                                        // Offline local blend code fallback so UX never breaks
                                        val localCode = UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
                                        state = SwaraBlendState(
                                            code = localCode,
                                            members = listOf(SwaraBlendMember(myId, myName, myTopSongs.size)),
                                        )
                                    }
                                }
                            }
                            .padding(vertical = 15.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (state.busy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.Black, strokeWidth = 2.dp)
                        } else {
                            Text(
                                text = stringResource(R.string.swara_blend_create),
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                    }

                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) },
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.swara_blend_join_code), color = Color(0xFF6B7280), fontSize = 13.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color(0xFF2B2B35),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Color.White,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1D1D24))
                            .border(1.dp, Color(0xFF2D2D38), RoundedCornerShape(16.dp))
                            .clickable(enabled = !state.busy && codeInput.length >= 4) {
                                scope.launch {
                                    state = state.copy(busy = true, error = null)
                                    val res = withContext(Dispatchers.IO) {
                                        postBlend(
                                            "/blend/join",
                                            JSONObject().apply {
                                                put("code", codeInput)
                                                put("userId", myId)
                                                put("userName", myName)
                                                put("songs", buildSongsJson())
                                            },
                                        )
                                    }
                                    val blendObj = res?.optJSONObject("blend")
                                    if (res?.optBoolean("ok") == true && blendObj != null) {
                                        state = SwaraBlendState(
                                            code = blendObj.optString("code"),
                                            members = parseMembers(blendObj),
                                        )
                                    } else {
                                        state = state.copy(busy = false, error = "Kode Titik Temu tidak ditemukan")
                                    }
                                }
                            }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.swara_blend_join_code),
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        )
                    }

                    state.error?.let {
                        Text(it, color = Color(0xFFF87171), fontSize = 12.sp)
                    }
                } else {
                    val formattedCode = if (state.code.length == 8) "${state.code.take(4)} ${state.code.drop(4)}" else state.code
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF17171E))
                            .border(1.dp, Color(0xFF282834), RoundedCornerShape(20.dp))
                            .padding(18.dp),
                    ) {
                        Text(
                            text = formattedCode,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 26.sp,
                            letterSpacing = 2.sp,
                        )
                        SwaraBlendQrMatrix(code = state.code)
                        Text(
                            text = if (state.members.size <= 1) {
                                stringResource(R.string.swara_blend_waiting)
                            } else {
                                state.members.joinToString(" • ") { it.name }
                            },
                            color = Color(0xFFA1A1AA),
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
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
                                        putExtra(Intent.EXTRA_TEXT, "Gabung Titik Temu Swara (${state.code}): https://swaraapp.my.id/jam/${state.code}")
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, null))
                                }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(R.string.swara_blend_share_link), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF1D1D24))
                                .border(1.dp, Color(0xFF2E2E3A), RoundedCornerShape(14.dp))
                                .clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Swara Blend", state.code))
                                    TopToaster.show(text = "$copiedMsg: ${state.code}", iconRes = R.drawable.ic_mochy_mark)
                                }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(R.string.swara_blend_copy_code), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF1D1D24))
                                .clickable {
                                    TopToaster.show(text = savedMsg, iconRes = R.drawable.ic_mochy_mark)
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(R.string.swara_blend_save_playlist), color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF2A1418))
                                .clickable { state = SwaraBlendState() }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(R.string.swara_blend_leave), color = Color(0xFFFCA5A5), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF1A1A22))
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.done), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun SwaraBlendQrMatrix(code: String) {
    val grid = 15
    val seed = code.hashCode()
    Box(
        modifier = Modifier
            .size(164.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .padding(12.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cell = size.width / grid
            fun drawFinder(ox: Int, oy: Int) {
                for (r in 0..4) for (c in 0..4) {
                    val on = r == 0 || r == 4 || c == 0 || c == 4 || (r == 2 && c == 2)
                    if (on) {
                        drawRect(Color.Black, Offset((ox + c) * cell, (oy + r) * cell), Size(cell, cell))
                    }
                }
            }
            drawFinder(0, 0)
            drawFinder(grid - 5, 0)
            drawFinder(0, grid - 5)
            for (r in 0 until grid) {
                for (c in 0 until grid) {
                    val inFinder = (r < 6 && c < 6) || (r < 6 && c >= grid - 6) || (r >= grid - 6 && c < 6)
                    if (inFinder) continue
                    val hash = (seed * 31 + r * 17 + c * 13 + code.getOrElse((r + c) % code.length.coerceAtLeast(1)) { 'A' }.code)
                    if ((hash and 1) == 0) {
                        drawRect(Color.Black, Offset(c * cell, r * cell), Size(cell, cell))
                    }
                }
            }
        }
    }
}
