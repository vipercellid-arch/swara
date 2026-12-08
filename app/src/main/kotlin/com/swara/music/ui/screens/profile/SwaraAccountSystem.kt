package com.swara.music.ui.screens.profile

import android.content.Context
import android.content.Intent
import android.app.Activity
import android.content.ContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.flow.first
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import coil3.compose.AsyncImage
import com.swara.music.R
import com.swara.music.constants.ProfilePicUriKey
import com.swara.music.constants.UsernameKey
import com.swara.music.ui.component.AppSwitch
import com.swara.music.ui.component.SwaraSheetSurface
import com.swara.music.ui.component.TopToaster
import com.swara.music.utils.SwaraCloudSync
import com.swara.music.utils.dataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import androidx.compose.foundation.horizontalScroll
import com.swara.music.LocalDatabase
import com.swara.music.db.MusicDatabase
import com.swara.music.db.entities.PlaylistEntity
import com.swara.music.db.entities.SongEntity
import java.time.ZoneId
import java.time.Instant
import com.swara.music.db.entities.Event
import com.swara.music.ui.theme.rememberSwaraPalette
import org.json.JSONArray
import java.time.LocalDateTime
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit


const val SWARA_GOOGLE_WEB_CLIENT_ID =
    "710483059781-qbbqqaj5jc5jgpmccm3b65mlcv9ef3l2.apps.googleusercontent.com"

data class SwaraGoogleCredentialResult(
    val email: String,
    val displayName: String,
    val photoUrl: String,
    val idToken: String,
)

object SwaraGoogleSignInHelper {
    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    suspend fun launchOfficialPicker(context: Context): Result<SwaraGoogleCredentialResult> {
        val activity = context.findActivity() ?: return Result.failure(IllegalStateException("Activity tidak tersedia"))
        return runCatching {
            val credentialManager = CredentialManager.create(activity)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(SWARA_GOOGLE_WEB_CLIENT_ID)
                .setAutoSelectEnabled(false)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val response = credentialManager.getCredential(
                request = request,
                context = activity,
            )
            val cred = response.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                SwaraGoogleCredentialResult(
                    email = googleCred.id,
                    displayName = googleCred.displayName.orEmpty().ifBlank { googleCred.id.substringBefore("@") },
                    photoUrl = googleCred.profilePictureUri?.toString().orEmpty(),
                    idToken = googleCred.idToken,
                )
            } else {
                throw IllegalStateException("Kredensial Google tidak dikenali")
            }
        }
    }

    fun launchBrowserOAuth(context: Context) {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://swaraapp.my.id/swara-jam/auth/google/start"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}

data class SwaraPublicSong(
    val id: String = "",
    val title: String = "",
    val artist: String = "",
    val thumbnailUrl: String = "",
    val plays: Int = 0,
)

data class SwaraPublicArtist(
    val name: String = "",
    val thumbnailUrl: String = "",
    val plays: Int = 0,
)

data class SwaraPublicProfileData(
    val name: String = "",
    val username: String = "",
    val photoUrl: String = "",
    val joinedAt: Long = 0L,
    val showStats: Boolean = true,
    val monthLabel: String = "",
    val minutesMonth: Int = 0,
    val playsMonth: Int = 0,
    val topSongs: List<SwaraPublicSong> = emptyList(),
    val topArtists: List<SwaraPublicArtist> = emptyList(),
)

data class SwaraAccountState(
    val loggedIn: Boolean = false,
    val token: String = "",
    val email: String = "",
    val displayName: String = "",
    val username: String = "",
    val photoUri: String = "",
    val showStatsOnProfile: Boolean = true,
    val joinedAt: Long = 0L,
    val lastBackupLabel: String = "",
)

object SwaraAccountStore {
    private const val PREF_NAME = "swara_account_v2"
    private const val API_BASE = "https://swaraapp.my.id/swara-jam"
    private val JSON = "application/json; charset=utf-8".toMediaType()
    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow(SwaraAccountState())
    val state: StateFlow<SwaraAccountState> = _state.asStateFlow()

    fun load(context: Context) {
        val p = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        _state.value = SwaraAccountState(
            loggedIn = p.getBoolean("loggedIn", false),
            token = p.getString("token", "").orEmpty(),
            email = p.getString("email", "").orEmpty(),
            displayName = p.getString("displayName", "").orEmpty(),
            username = p.getString("username", "").orEmpty(),
            photoUri = p.getString("photoUri", "").orEmpty(),
            showStatsOnProfile = p.getBoolean("showStats", true),
            joinedAt = p.getLong("joinedAt", System.currentTimeMillis()),
            lastBackupLabel = p.getString("lastBackup", "").orEmpty(),
        )
        val cur = _state.value
        if (cur.loggedIn && cur.photoUri.isNotBlank() && !cur.photoUri.startsWith("http")) {
            bgScope.launch {
                runCatching { updatePhoto(context.applicationContext, cur.photoUri) }
            }
        }
    }

    private fun persist(context: Context, s: SwaraAccountState) {
        _state.value = s
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("loggedIn", s.loggedIn)
            .putString("token", s.token)
            .putString("email", s.email)
            .putString("displayName", s.displayName)
            .putString("username", s.username)
            .putString("photoUri", s.photoUri)
            .putBoolean("showStats", s.showStatsOnProfile)
            .putLong("joinedAt", s.joinedAt)
            .putString("lastBackup", s.lastBackupLabel)
            .apply()
    }

    suspend fun completeOAuthDeepLink(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val token = uri.getQueryParameter("token").orEmpty()
        val email = uri.getQueryParameter("email").orEmpty().trim().lowercase()
        if (email.isBlank()) return@withContext false
        val name = uri.getQueryParameter("name").orEmpty().ifBlank { email.substringBefore("@") }
        val username = uri.getQueryParameter("username").orEmpty().ifBlank {
            email.substringBefore("@").filter { it.isLetterOrDigit() || it == '_' }.take(18)
        }
        val photo = uri.getQueryParameter("photo").orEmpty()
        val showStats = uri.getQueryParameter("showStats") != "0"
        val joinedAt = uri.getQueryParameter("joinedAt")?.toLongOrNull() ?: System.currentTimeMillis()
        val nowStr = SimpleDateFormat("HH.mm", Locale.getDefault()).format(Date())

        val next = SwaraAccountState(
            loggedIn = true,
            token = token,
            email = email,
            displayName = name,
            username = username,
            photoUri = photo,
            showStatsOnProfile = showStats,
            joinedAt = joinedAt,
            lastBackupLabel = "hari ini, $nowStr",
        )
        persist(context, next)
        context.dataStore.edit { prefs ->
            prefs[UsernameKey] = name
            if (photo.isNotBlank()) prefs[ProfilePicUriKey] = photo
        }
        SwaraCloudSync.restoreFromCloud(context, token, email)
        true
    }

    suspend fun signInWithGoogleAccount(
        context: Context,
        email: String,
        displayName: String,
        desiredUsername: String = "",
        photoUri: String = "",
        idToken: String = "",
    ): Result<SwaraCloudSync.RestoreSummary> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        if (!cleanEmail.contains("@")) return@withContext Result.failure(IllegalArgumentException("Email tidak valid"))
        val cleanName = displayName.trim().ifBlank { cleanEmail.substringBefore("@") }
        val handle = desiredUsername.trim().lowercase().filter { it.isLetterOrDigit() || it == '_' }
            .ifBlank { cleanEmail.substringBefore("@").filter { it.isLetterOrDigit() || it == '_' }.take(18) }

        val serverResp = runCatching {
            val payload = JSONObject().apply {
                put("email", cleanEmail)
                put("name", cleanName)
                put("username", handle)
                if (photoUri.isNotBlank()) put("photoUrl", photoUri)
                if (idToken.isNotBlank()) put("idToken", idToken)
            }
            val req = Request.Builder()
                .url("$API_BASE/auth/google/verify")
                .post(payload.toString().toRequestBody(JSON))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (raw.isNotBlank()) JSONObject(raw) else null
            }
        }.getOrNull()

        val accObj = serverResp?.optJSONObject("account")
        val token = accObj?.optString("token").orEmpty().ifBlank { "swara_${cleanEmail.hashCode()}" }
        val finalUsername = accObj?.optString("username").orEmpty().ifBlank { handle }
        val finalName = accObj?.optString("name").orEmpty().ifBlank { cleanName }
        val serverPhoto = accObj?.optString("photoUrl").orEmpty()
        val showStats = accObj?.optBoolean("showStats", true) ?: true
        val joinedAt = accObj?.optLong("joinedAt", System.currentTimeMillis()) ?: System.currentTimeMillis()
        val nowStr = SimpleDateFormat("HH.mm", Locale.getDefault()).format(Date())

        val existingPic = runCatching { context.dataStore.data.first()[ProfilePicUriKey].orEmpty() }.getOrDefault("")
        val resolvedPhoto = serverPhoto.ifBlank { photoUri }.ifBlank { _state.value.photoUri }.ifBlank { existingPic }
        val next = _state.value.copy(
            loggedIn = true,
            token = token,
            email = cleanEmail,
            displayName = finalName,
            username = finalUsername,
            photoUri = resolvedPhoto,
            showStatsOnProfile = showStats,
            joinedAt = joinedAt,
            lastBackupLabel = "hari ini, $nowStr",
        )
        persist(context, next)
        context.dataStore.edit { prefs ->
            prefs[UsernameKey] = finalName
            if (resolvedPhoto.isNotBlank()) prefs[ProfilePicUriKey] = resolvedPhoto
        }
        val restored = SwaraCloudSync.restoreFromCloud(context, token, cleanEmail)
        Result.success(restored)
    }

    private fun pushProfileFieldsAsync(
        name: String? = null,
        photoUrl: String? = null,
        showStats: Boolean? = null,
    ) {
        val s = _state.value
        if (!s.loggedIn) return
        bgScope.launch {
            runCatching {
                val payload = JSONObject().apply {
                    put("token", s.token)
                    put("email", s.email)
                    if (name != null) put("name", name)
                    if (photoUrl != null) put("photoUrl", photoUrl)
                    if (showStats != null) put("showStats", showStats)
                }
                val req = Request.Builder()
                    .url("$API_BASE/account/profile")
                    .apply { if (s.token.isNotBlank()) header("Authorization", "Bearer ${s.token}") }
                    .post(payload.toString().toRequestBody(JSON))
                    .build()
                http.newCall(req).execute().close()
            }
        }
    }

    suspend fun updateDisplayName(context: Context, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        persist(context, _state.value.copy(displayName = clean))
        context.dataStore.edit { prefs -> prefs[UsernameKey] = clean }
        pushProfileFieldsAsync(name = clean)
    }

    suspend fun updateUsernameUnique(context: Context, rawHandle: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val clean = rawHandle.trim().lowercase().filter { it.isLetterOrDigit() || it == '_' }.take(24)
        if (clean.length < 3) return@withContext false to "Username minimal 3 karakter"
        val check = runCatching {
            val payload = JSONObject().apply {
                put("email", _state.value.email)
                put("username", clean)
            }
            val req = Request.Builder()
                .url("$API_BASE/username/claim")
                .post(payload.toString().toRequestBody(JSON))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (raw.isNotBlank()) JSONObject(raw) else null
            }
        }.getOrNull()

        if (check == null) {
            return@withContext false to "Gagal memeriksa ketersediaan username. Periksa koneksi internet."
        }
        if (!check.optBoolean("ok")) {
            return@withContext false to (check.optString("error").ifBlank { "Username @$clean sudah dipakai akun lain" })
        }
        persist(context, _state.value.copy(username = clean))
        true to "Username diperbarui ke @$clean"
    }

    suspend fun updatePhoto(context: Context, uri: String) = withContext(Dispatchers.IO) {
        val localFile: java.io.File? = when {
            uri.startsWith("content://") -> runCatching {
                val parsed = Uri.parse(uri)
                val outFile = java.io.File(context.filesDir, "swara_profile_avatar_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(parsed)?.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
                outFile.takeIf { it.exists() && it.length() > 0L }
            }.getOrNull()
            uri.startsWith("file://") -> runCatching {
                val f = java.io.File(Uri.parse(uri).path ?: "")
                f.takeIf { it.exists() && it.length() > 0L }
            }.getOrNull()
            else -> null
        }
        var finalUri = localFile?.let { Uri.fromFile(it).toString() } ?: uri
        // Compress to 320x320 JPEG (~40KB) and upload to Swara VPS so all devices see the updated avatar immediately
        if (localFile != null && _state.value.loggedIn) {
            runCatching {
                val bmp = android.graphics.BitmapFactory.decodeFile(localFile.absolutePath)
                if (bmp != null) {
                    val size = minOf(bmp.width, bmp.height).coerceAtLeast(1)
                    val x = (bmp.width - size) / 2
                    val y = (bmp.height - size) / 2
                    val square = android.graphics.Bitmap.createBitmap(bmp, x, y, size, size)
                    val scaled = android.graphics.Bitmap.createScaledBitmap(square, 320, 320, true)
                    val baos = java.io.ByteArrayOutputStream()
                    scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, baos)
                    val b64 = android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP)
                    val cur = _state.value
                    val payload = JSONObject().apply {
                        put("token", cur.token)
                        put("email", cur.email)
                        put("photoBase64", b64)
                    }
                    val req = Request.Builder()
                        .url("$API_BASE/account/avatar")
                        .apply { if (cur.token.isNotBlank()) header("Authorization", "Bearer ${cur.token}") }
                        .post(payload.toString().toRequestBody(JSON))
                        .build()
                    http.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val resObj = JSONObject(resp.body?.string().orEmpty())
                            val uploadedUrl = resObj.optString("photoUrl", "")
                            if (uploadedUrl.startsWith("http")) {
                                finalUri = uploadedUrl
                            }
                        }
                    }
                }
            }
        }
        persist(context, _state.value.copy(photoUri = finalUri))
        context.dataStore.edit { prefs -> prefs[ProfilePicUriKey] = finalUri }
        if (finalUri.startsWith("http")) {
            pushProfileFieldsAsync(photoUrl = finalUri)
        }
    }

    fun setShowStats(context: Context, show: Boolean) {
        persist(context, _state.value.copy(showStatsOnProfile = show))
        pushProfileFieldsAsync(showStats = show)
    }

    fun currentMonthLabel(): String {
        val raw = SimpleDateFormat("MMMM yyyy", Locale("id", "ID")).format(Date())
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("id", "ID")) else it.toString() }
    }

    suspend fun computeMonthlyStats(db: MusicDatabase): SwaraPublicProfileData = withContext(Dispatchers.IO) {
        val now = LocalDateTime.now()
        val label = currentMonthLabel()
        runCatching {
            val allEvents = db.events().first()
            val monthEvents = allEvents.filter {
                it.event.timestamp.year == now.year && it.event.timestamp.month == now.month
            }
            val totalMs = monthEvents.sumOf { it.event.playTime.coerceAtLeast(0L) }
            val minutes = (totalMs / 60_000L).toInt()
            val plays = monthEvents.size

            val songGroups = monthEvents.groupBy { it.song.id }
            val topSongs = songGroups.entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, List<com.swara.music.db.entities.EventWithSong>>> { it.value.size }
                        .thenByDescending { it.value.sumOf { ev -> ev.event.playTime } },
                )
                .take(5)
                .map { (_, evs) ->
                    val firstSong = evs.first().song
                    SwaraPublicSong(
                        id = firstSong.id,
                        title = firstSong.title,
                        artist = firstSong.artists.joinToString(", ") { it.name },
                        thumbnailUrl = firstSong.thumbnailUrl.orEmpty(),
                        plays = evs.size,
                    )
                }

            val artistCounts = linkedMapOf<String, Pair<String, Int>>()
            monthEvents.forEach { ev ->
                val thumbFallback = ev.song.thumbnailUrl.orEmpty()
                ev.song.artists.forEach { a ->
                    val name = a.name.trim()
                    if (name.isNotBlank()) {
                        val prev = artistCounts[name]
                        val pic = a.thumbnailUrl?.takeIf { it.isNotBlank() } ?: prev?.first?.takeIf { it.isNotBlank() } ?: thumbFallback
                        artistCounts[name] = pic to ((prev?.second ?: 0) + 1)
                    }
                }
            }
            val topArtists = artistCounts.entries
                .sortedByDescending { it.value.second }
                .take(8)
                .map { (name, pair) ->
                    SwaraPublicArtist(name = name, thumbnailUrl = pair.first, plays = pair.second)
                }

            SwaraPublicProfileData(
                monthLabel = label,
                minutesMonth = minutes,
                playsMonth = plays,
                topSongs = topSongs,
                topArtists = topArtists,
            )
        }.getOrElse {
            SwaraPublicProfileData(monthLabel = label)
        }
    }

    fun monthlyStatsToJson(st: SwaraPublicProfileData): JSONObject = JSONObject().apply {
        put("monthLabel", st.monthLabel.ifBlank { currentMonthLabel() })
        put("minutesMonth", st.minutesMonth)
        put("playsMonth", st.playsMonth)
        put("minutes30d", st.minutesMonth)
        put("plays30d", st.playsMonth)
        put(
            "topSongs",
            JSONArray().apply {
                st.topSongs.take(5).forEach { song ->
                    put(
                        JSONObject().apply {
                            put("id", song.id)
                            put("title", song.title)
                            put("artist", song.artist)
                            put("thumbnailUrl", song.thumbnailUrl)
                            put("plays", song.plays)
                        },
                    )
                }
            },
        )
        put(
            "topArtists",
            JSONArray().apply {
                st.topArtists.take(8).forEach { artist ->
                    put(
                        JSONObject().apply {
                            put("name", artist.name)
                            put("thumbnailUrl", artist.thumbnailUrl)
                            put("plays", artist.plays)
                        },
                    )
                }
            },
        )
    }

    suspend fun syncMonthlyStats(db: MusicDatabase) = withContext(Dispatchers.IO) {
        val s = _state.value
        if (!s.loggedIn) return@withContext
        val statsData = computeMonthlyStats(db)
        runCatching {
            val payload = JSONObject().apply {
                put("token", s.token)
                put("email", s.email)
                put("name", s.displayName)
                put("username", s.username)
                put("photoUrl", s.photoUri)
                put("showStats", s.showStatsOnProfile)
                put("stats", monthlyStatsToJson(statsData))
            }
            val req = Request.Builder()
                .url("$API_BASE/account/profile")
                .apply { if (s.token.isNotBlank()) header("Authorization", "Bearer ${s.token}") }
                .post(payload.toString().toRequestBody(JSON))
                .build()
            http.newCall(req).execute().close()
        }
    }

    suspend fun fetchPublicProfile(handle: String): SwaraPublicProfileData? = withContext(Dispatchers.IO) {
        val clean = handle.trim().removePrefix("@")
        if (clean.isBlank()) return@withContext null
        runCatching {
            val req = Request.Builder()
                .url("$API_BASE/profile/${Uri.encode(clean)}")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = resp.body?.string().orEmpty()
                val p = JSONObject(raw).optJSONObject("profile") ?: return@use null
                val st = p.optJSONObject("stats")
                val topSongs = buildList {
                    val arr = st?.optJSONArray("topSongs")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            add(
                                SwaraPublicSong(
                                    id = o.optString("id"),
                                    title = o.optString("title"),
                                    artist = o.optString("artist"),
                                    thumbnailUrl = o.optString("thumbnailUrl"),
                                    plays = o.optInt("plays", 0),
                                ),
                            )
                        }
                    }
                }
                val topArtists = buildList {
                    val arr = st?.optJSONArray("topArtists")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i)
                            if (obj != null) {
                                val nm = obj.optString("name")
                                if (nm.isNotBlank()) {
                                    add(
                                        SwaraPublicArtist(
                                            name = nm,
                                            thumbnailUrl = obj.optString("thumbnailUrl"),
                                            plays = obj.optInt("plays", 0),
                                        ),
                                    )
                                }
                            } else {
                                val a = arr.optString(i)
                                if (a.isNotBlank()) add(SwaraPublicArtist(name = a))
                            }
                        }
                    }
                }
                SwaraPublicProfileData(
                    name = p.optString("name", clean),
                    username = p.optString("username", clean),
                    photoUrl = p.optString("photoUrl", ""),
                    joinedAt = p.optLong("joinedAt", System.currentTimeMillis()),
                    showStats = p.optBoolean("showStats", true),
                    monthLabel = st?.optString("monthLabel", "").orEmpty().ifBlank { currentMonthLabel() },
                    minutesMonth = st?.optInt("minutesMonth", st.optInt("minutes30d", 0)) ?: 0,
                    playsMonth = st?.optInt("playsMonth", st.optInt("plays30d", 0)) ?: 0,
                    topSongs = topSongs,
                    topArtists = topArtists,
                )
            }
        }.getOrNull()
    }

    suspend fun backupNow(context: Context, db: MusicDatabase? = null): Boolean = withContext(Dispatchers.IO) {
        val s = _state.value
        if (!s.loggedIn) return@withContext false
        val nowStr = SimpleDateFormat("HH.mm", Locale.getDefault()).format(Date())

        val likedArr = JSONArray()
        val playlistsArr = JSONArray()
        val historyArr = JSONArray()
        var statsObj = JSONObject()

        if (db != null) {
            runCatching {
                val liked = db.likedSongsByRowIdAsc().first().take(300)
                liked.forEach { song ->
                    likedArr.put(
                        JSONObject().apply {
                            put("id", song.id)
                            put("title", song.title)
                            put("artist", song.artists.joinToString(", ") { it.name })
                            put("thumbnailUrl", song.thumbnailUrl.orEmpty())
                            put("duration", song.song.duration)
                        },
                    )
                }
            }
            runCatching {
                val pls = db.playlistsByCreateDateAsc().first().take(60)
                pls.forEach { pl ->
                    val plSongs = runCatching { db.playlistSongs(pl.playlist.id).first().take(150) }.getOrDefault(emptyList())
                    val sArr = JSONArray()
                    plSongs.forEach { ps ->
                        sArr.put(
                            JSONObject().apply {
                                put("id", ps.song.id)
                                put("title", ps.song.title)
                                put("artist", ps.song.artists.joinToString(", ") { it.name })
                                put("thumbnailUrl", ps.song.thumbnailUrl.orEmpty())
                                put("duration", ps.song.song.duration)
                            },
                        )
                    }
                    playlistsArr.put(
                        JSONObject().apply {
                            put("id", pl.playlist.id)
                            put("name", pl.playlist.name)
                            put("songs", sArr)
                        },
                    )
                }
            }
            runCatching {
                val evs = db.events().first().take(300)
                evs.forEach { ev ->
                    val tsMs = runCatching {
                        ev.event.timestamp.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }.getOrDefault(System.currentTimeMillis())
                    historyArr.put(
                        JSONObject().apply {
                            put("id", ev.song.id)
                            put("title", ev.song.title)
                            put("artist", ev.song.artists.joinToString(", ") { it.name })
                            put("thumbnailUrl", ev.song.thumbnailUrl.orEmpty())
                            put("duration", ev.song.song.duration)
                            put("playTime", ev.event.playTime)
                            put("timestamp", tsMs)
                        },
                    )
                }
            }
            statsObj = monthlyStatsToJson(computeMonthlyStats(db))
        }

        val profileOk = runCatching {
            val payload = JSONObject().apply {
                put("token", s.token)
                put("email", s.email)
                put("name", s.displayName)
                put("username", s.username)
                put("photoUrl", s.photoUri)
                put("showStats", s.showStatsOnProfile)
                put("stats", statsObj)
                put("updatedAt", System.currentTimeMillis())
            }
            val req = Request.Builder()
                .url("$API_BASE/account/profile")
                .apply { if (s.token.isNotBlank()) header("Authorization", "Bearer ${s.token}") }
                .post(payload.toString().toRequestBody(JSON))
                .build()
            http.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)

        val syncOk = SwaraCloudSync.pushMetadataSnapshot(
            token = s.token,
            email = s.email,
            likedSongs = likedArr,
            playlists = playlistsArr,
            history = historyArr,
            stats = statsObj,
        )
        if (syncOk || profileOk) {
            persist(context, s.copy(lastBackupLabel = "hari ini, $nowStr"))
            true
        } else {
            false
        }
    }

    suspend fun restoreNow(context: Context, db: MusicDatabase? = null): SwaraCloudSync.RestoreSummary {
        val s = _state.value
        if (!s.loggedIn) return SwaraCloudSync.RestoreSummary(false)
        val summary = SwaraCloudSync.restoreFromCloud(context, s.token, s.email)
        val meta = summary.cloudMetaJson
        if (summary.restored && db != null && meta != null) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val liked = meta.optJSONArray("likedSongs")
                    if (liked != null) {
                        for (i in 0 until liked.length()) {
                            val o = liked.optJSONObject(i) ?: continue
                            val id = o.optString("id")
                            val title = o.optString("title")
                            if (id.isNotBlank() && title.isNotBlank()) {
                                val existing = db.song(id).first()
                                if (existing == null) {
                                    db.query {
                                        insert(
                                            SongEntity(
                                                id = id,
                                                title = title,
                                                duration = o.optInt("duration", -1),
                                                thumbnailUrl = o.optString("thumbnailUrl").ifBlank { null },
                                                liked = true,
                                            ),
                                        )
                                    }
                                } else if (!existing.song.liked) {
                                    db.query { update(existing.song.toggleLike()) }
                                }
                            }
                        }
                    }
                    val pls = meta.optJSONArray("playlists")
                    if (pls != null) {
                        val existingMap = db.playlistsByCreateDateAsc().first().associateBy { it.playlist.name.lowercase() }
                        for (i in 0 until pls.length()) {
                            val o = pls.optJSONObject(i) ?: continue
                            val nm = o.optString("name").trim()
                            if (nm.isBlank()) continue
                            var targetPlId = existingMap[nm.lowercase()]?.playlist?.id
                            if (targetPlId == null) {
                                val newPl = PlaylistEntity(
                                    name = nm,
                                    bookmarkedAt = java.time.LocalDateTime.now(),
                                    lastUpdateTime = java.time.LocalDateTime.now(),
                                )
                                db.query { insert(newPl) }
                                targetPlId = newPl.id
                            }
                            val sArr = o.optJSONArray("songs")
                            if (sArr != null && targetPlId != null) {
                                val existingSongCount = runCatching { db.playlistSongs(targetPlId).first().size }.getOrDefault(0)
                                if (existingSongCount == 0) {
                                    for (j in 0 until sArr.length()) {
                                        val so = sArr.optJSONObject(j) ?: continue
                                        val sid = so.optString("id")
                                        val stitle = so.optString("title")
                                        if (sid.isNotBlank() && stitle.isNotBlank()) {
                                            if (db.song(sid).first() == null) {
                                                db.query {
                                                    insert(
                                                        SongEntity(
                                                            id = sid,
                                                            title = stitle,
                                                            duration = so.optInt("duration", -1),
                                                            thumbnailUrl = so.optString("thumbnailUrl").ifBlank { null },
                                                        ),
                                                    )
                                                }
                                            }
                                            db.query {
                                                insert(com.swara.music.db.entities.PlaylistSongMap(playlistId = targetPlId, songId = sid, position = j))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    val hist = meta.optJSONArray("history")
                    if (hist != null) {
                        val existingEvents = db.events().first()
                        val existingKeys = existingEvents.map { ev ->
                            val t = runCatching {
                                ev.event.timestamp.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() / 1000L
                            }.getOrDefault(0L)
                            "${ev.song.id}|$t|${ev.event.playTime}"
                        }.toHashSet()
                        for (i in 0 until hist.length()) {
                            val o = hist.optJSONObject(i) ?: continue
                            val id = o.optString("id")
                            val title = o.optString("title")
                            if (id.isNotBlank() && title.isNotBlank()) {
                                val existingSong = db.song(id).first()
                                if (existingSong == null) {
                                    db.query {
                                        insert(
                                            SongEntity(
                                                id = id,
                                                title = title,
                                                duration = o.optInt("duration", -1),
                                                thumbnailUrl = o.optString("thumbnailUrl").ifBlank { null },
                                                liked = false,
                                            ),
                                        )
                                    }
                                }
                                val tsMs = o.optLong("timestamp", o.optLong("ts", System.currentTimeMillis()))
                                val playTime = o.optLong("playTime", 180_000L).coerceAtLeast(1000L)
                                val key = "$id|${tsMs / 1000L}|$playTime"
                                if (existingKeys.add(key)) {
                                    val ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(tsMs), ZoneId.systemDefault())
                                    db.query {
                                        insert(
                                            Event(
                                                songId = id,
                                                timestamp = ldt,
                                                playTime = playTime,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                runCatching { syncMonthlyStats(db) }
            }
        }
        return summary
    }

    suspend fun deleteAccount(context: Context) = withContext(Dispatchers.IO) {
        val s = _state.value
        if (s.loggedIn) {
            runCatching {
                val payload = JSONObject().apply {
                    put("token", s.token)
                    put("email", s.email)
                }
                val req = Request.Builder()
                    .url("$API_BASE/account/delete")
                    .apply { if (s.token.isNotBlank()) header("Authorization", "Bearer ${s.token}") }
                    .post(payload.toString().toRequestBody(JSON))
                    .build()
                http.newCall(req).execute().close()
            }
        }
        persist(context, SwaraAccountState())
    }

    fun signOut(context: Context) {
        persist(context, SwaraAccountState())
    }
}

/**
 * Akun Swara card shown inside ProfileScreen (matches Screenshot_20261203_214548 in Dark OLED).
 */
@Composable
fun SwaraAccountProfileCard() {
    val context = LocalContext.current
    val db = LocalDatabase.current
    val scope = rememberCoroutineScope()
    val account by SwaraAccountStore.state.collectAsState()
    var showLoginSheet by remember { mutableStateOf(false) }
    var showEditSheet by remember { mutableStateOf(false) }

    val (dsProfilePic) = com.swara.music.utils.rememberPreference(ProfilePicUriKey, "")
    LaunchedEffect(Unit, dsProfilePic) {
        SwaraAccountStore.load(context)
        if (dsProfilePic.isNotBlank() && SwaraAccountStore.state.value.photoUri.isBlank()) {
            SwaraAccountStore.updatePhoto(context, dsProfilePic)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.swara_account_section_title),
            color = Color(0xFF9CA3AF),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFFF2F3F7) else Color(0xFF14141A))
                .border(1.dp, if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFFE5E7EB) else Color(0xFF23232E), RoundedCornerShape(22.dp)),
        ) {
            if (!account.loggedIn) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLoginSheet = true }
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.swara_account_sign_in_google),
                            color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.swara_account_sign_in_desc),
                            color = Color(0xFF9CA3AF),
                            fontSize = 12.sp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.swara_account_login_btn),
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                        )
                    }
                }
            } else {
                // Header: Avatar + Name + @username -> opens Edit Profile
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showEditSheet = true }
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF9A6B42)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (account.photoUri.isNotBlank()) {
                            AsyncImage(
                                model = account.photoUri,
                                contentDescription = account.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Text(
                                text = account.displayName.take(1).uppercase().ifBlank { "S" },
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                            )
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = account.displayName.ifBlank { "Swara User" },
                            color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "@${account.username.ifBlank { "user" }}",
                            color = Color(0xFF9CA3AF),
                            fontSize = 12.5.sp,
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.navigate_next),
                        contentDescription = null,
                        tint = Color(0xFF8E8E98),
                        modifier = Modifier.size(20.dp),
                    )
                }

                HorizontalDivider(color = Color(0xFF22222C))

                // Cadangkan sekarang
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch {
                                val ok = SwaraAccountStore.backupNow(context, db)
                                TopToaster.show(
                                    text = if (ok) "Data & statistik bulan ini berhasil dicadangkan" else "Gagal mencadangkan, periksa koneksi",
                                    iconRes = R.drawable.ic_mochy_mark,
                                )
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.backup),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.swara_account_backup_now),
                            color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                        )
                        if (account.lastBackupLabel.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.swara_account_last_backup, account.lastBackupLabel),
                                color = Color(0xFF9CA3AF),
                                fontSize = 12.sp,
                            )
                        }
                    }
                    Icon(
                        painter = painterResource(R.drawable.navigate_next),
                        contentDescription = null,
                        tint = Color(0xFF8E8E98),
                        modifier = Modifier.size(18.dp),
                    )
                }

                HorizontalDivider(color = Color(0xFF22222C))

                // Pulihkan dari akun
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch {
                                val res = SwaraAccountStore.restoreNow(context, db)
                                val msg = if (res.restored) {
                                    "Dipulihkan: ${res.likedCount} disukai, ${res.playlistsCount} playlist, ${res.historyCount} riwayat"
                                } else {
                                    "Belum ada cadangan ditemukan atau gagal terhubung"
                                }
                                TopToaster.show(text = msg, iconRes = R.drawable.ic_mochy_mark)
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.restore),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.swara_account_restore_now),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        painter = painterResource(R.drawable.navigate_next),
                        contentDescription = null,
                        tint = Color(0xFF8E8E98),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    if (showLoginSheet) {
        SwaraGoogleLoginSheet(onDismiss = { showLoginSheet = false })
    }
    if (showEditSheet) {
        SwaraEditProfileSheet(onDismiss = { showEditSheet = false })
    }
}

@Composable
fun SwaraGoogleLoginSheet(
    onDismiss: () -> Unit,
    onSignedIn: () -> Unit = {},
) {
    val context = LocalContext.current
    val db = LocalDatabase.current
    val scope = rememberCoroutineScope()
    val account by SwaraAccountStore.state.collectAsState()
    var error by remember { mutableStateOf<String?>(null) }
    var isLaunchingGoogle by remember { mutableStateOf(false) }

    // Auto-close sheet once deep-link OAuth succeeds
    LaunchedEffect(account.loggedIn) {
        if (account.loggedIn) {
            onSignedIn()
            onDismiss()
        }
    }

    val triggerGoogleSignIn: () -> Unit = {
        if (!isLaunchingGoogle) {
            isLaunchingGoogle = true
            error = null
            scope.launch {
                val pick = SwaraGoogleSignInHelper.launchOfficialPicker(context)
                pick.onSuccess { cred ->
                    val res = SwaraAccountStore.signInWithGoogleAccount(
                        context = context,
                        email = cred.email,
                        displayName = cred.displayName,
                        photoUri = cred.photoUrl,
                        idToken = cred.idToken,
                    )
                    isLaunchingGoogle = false
                    res.onSuccess {
                        val sum = SwaraAccountStore.restoreNow(context, db)
                        val msg = if (sum.restored && (sum.likedCount > 0 || sum.playlistsCount > 0 || sum.historyCount > 0)) {
                            "Masuk sebagai ${cred.displayName} · Dipulihkan ${sum.likedCount} disukai, ${sum.playlistsCount} playlist, ${sum.historyCount} riwayat"
                        } else {
                            "Masuk sebagai ${cred.displayName}"
                        }
                        TopToaster.show(text = msg, iconRes = R.drawable.ic_mochy_mark)
                        onSignedIn()
                        onDismiss()
                    }.onFailure { err ->
                        error = err.message ?: "Gagal masuk dengan Google"
                    }
                }.onFailure { err ->
                    isLaunchingGoogle = false
                    val msg = err.message.orEmpty()
                    if (!msg.contains("cancel", ignoreCase = true)) {
                        // Seamless official Google OAuth via browser so it works 100% on every device
                        SwaraGoogleSignInHelper.launchBrowserOAuth(context)
                    }
                }
            }
        }
    }

    SwaraSheetSurface(
        title = "",
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AsyncImage(
                model = R.drawable.swara_character,
                contentDescription = "Swara",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(164.dp)
                    .clip(RoundedCornerShape(24.dp)),
            )
            Text(
                text = stringResource(R.string.swara_login_required_title),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.swara_login_required_desc),
                color = Color(0xFF9CA3AF),
                fontSize = 13.5.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White)
                    .clickable(enabled = !isLaunchingGoogle) { triggerGoogleSignIn() }
                    .padding(vertical = 15.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isLaunchingGoogle) "..." else stringResource(R.string.swara_account_sign_in_google),
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF1D1D26))
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(android.R.string.cancel),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
            }
            error?.let { Text(it, color = Color(0xFFF87171), fontSize = 12.sp, textAlign = TextAlign.Center) }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
fun SwaraPublicProfileSheet(
    username: String,
    fallbackName: String = "",
    fallbackPhotoUrl: String = "",
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val db = LocalDatabase.current
    val pal = rememberSwaraPalette()
    val account by SwaraAccountStore.state.collectAsState()
    val isSelf = account.loggedIn && (
        username.equals(account.username, ignoreCase = true) ||
            username.equals(account.displayName, ignoreCase = true)
        )
    var profile by remember(username) { mutableStateOf<SwaraPublicProfileData?>(null) }
    var loading by remember(username) { mutableStateOf(true) }

    LaunchedEffect(username, account.showStatsOnProfile, account.displayName) {
        loading = true
        val remote = SwaraAccountStore.fetchPublicProfile(username)
        val localMonth = if (isSelf) SwaraAccountStore.computeMonthlyStats(db) else null
        if (isSelf) {
            SwaraAccountStore.syncMonthlyStats(db)
        }
        profile = if (isSelf && localMonth != null) {
            SwaraPublicProfileData(
                name = account.displayName.ifBlank { remote?.name ?: username },
                username = account.username.ifBlank { remote?.username ?: username.removePrefix("@") },
                photoUrl = account.photoUri.ifBlank { remote?.photoUrl.orEmpty() },
                joinedAt = if (account.joinedAt > 0L) account.joinedAt else (remote?.joinedAt ?: System.currentTimeMillis()),
                showStats = account.showStatsOnProfile,
                monthLabel = localMonth.monthLabel,
                minutesMonth = if (localMonth.playsMonth > 0) localMonth.minutesMonth else (remote?.minutesMonth ?: 0),
                playsMonth = if (localMonth.playsMonth > 0) localMonth.playsMonth else (remote?.playsMonth ?: 0),
                topSongs = localMonth.topSongs.ifEmpty { remote?.topSongs.orEmpty() },
                topArtists = localMonth.topArtists.ifEmpty { remote?.topArtists.orEmpty() },
            )
        } else {
            remote ?: SwaraPublicProfileData(
                name = fallbackName.ifBlank { username },
                username = username.removePrefix("@"),
                photoUrl = fallbackPhotoUrl,
                joinedAt = System.currentTimeMillis(),
                showStats = true,
                monthLabel = SwaraAccountStore.currentMonthLabel(),
            )
        }
        loading = false
    }

    val p = profile
    val joinedLabel = remember(p?.joinedAt) {
        val ts = p?.joinedAt ?: System.currentTimeMillis()
        "Bergabung " + SimpleDateFormat("MMMM yyyy", Locale("id", "ID")).format(Date(ts))
    }

    SwaraSheetSurface(
        title = "",
        onDismiss = onDismiss,
    ) {
        if (loading || p == null) {
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                Text("Memuat profil...", color = pal.textSecondary, fontSize = 13.5.sp)
            }
        } else {
            val showStats = if (isSelf) account.showStatsOnProfile else p.showStats
            val resolvedPhoto = if (isSelf && account.photoUri.isNotBlank()) account.photoUri else p.photoUrl
            val monthTitle = p.monthLabel.ifBlank { "Bulan ini" }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF9A6B42)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (resolvedPhoto.isNotBlank()) {
                        AsyncImage(
                            model = if (resolvedPhoto.contains("://")) resolvedPhoto else "file://$resolvedPhoto",
                            contentDescription = p.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(p.name.take(1).uppercase().ifBlank { "S" }, color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White, fontWeight = FontWeight.Bold, fontSize = 30.sp)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(p.name.ifBlank { p.username }, color = pal.textPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text("@${p.username}", color = pal.textSecondary, fontSize = 13.sp)
                    Text(joinedLabel, color = pal.textMuted, fontSize = 12.sp)
                }

                if (!showStats) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(pal.card)
                            .padding(vertical = 18.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isSelf) "Statistik kamu tidak dibagikan" else "Statistik tidak dibagikan",
                            color = pal.textSecondary,
                            fontSize = 13.5.sp,
                        )
                    }
                } else {
                    // Statistik Bulan Ini (Tanpa Streak)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(pal.card)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Bulan ini ($monthTitle)", color = pal.textSecondary, fontSize = 13.sp)
                            Text("${p.minutesMonth} menit", color = pal.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        }
                        HorizontalDivider(color = pal.divider)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Diputar bulan ini", color = pal.textSecondary, fontSize = 13.sp)
                            Text("${p.playsMonth} kali", color = pal.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        }
                    }

                    // Lagu Teratas Bulan Ini
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(pal.card)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Lagu teratas", color = pal.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                            Text("Bulan ini", color = pal.textMuted, fontSize = 11.5.sp)
                        }
                        if (p.topSongs.isEmpty()) {
                            Text("Belum ada lagu diputar bulan ini", color = pal.textMuted, fontSize = 12.5.sp)
                        } else {
                            p.topSongs.take(5).forEachIndexed { idx, song ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${idx + 1}",
                                        color = pal.textMuted,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(18.dp),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(pal.cardElevated),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (song.thumbnailUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = song.thumbnailUrl,
                                                contentDescription = song.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Text("♪", color = pal.textSecondary, fontSize = 16.sp)
                                        }
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            color = pal.textPrimary,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (song.artist.isNotBlank()) {
                                            Text(
                                                text = song.artist,
                                                color = pal.textSecondary,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Artis Teratas Bulan Ini
                    if (p.topArtists.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(pal.card)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Artis teratas", color = pal.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                                Text("Bulan ini", color = pal.textMuted, fontSize = 11.5.sp)
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                            ) {
                                p.topArtists.take(8).forEach { artist ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.width(68.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(CircleShape)
                                                .background(pal.cardElevated),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (artist.thumbnailUrl.isNotBlank()) {
                                                AsyncImage(
                                                    model = artist.thumbnailUrl,
                                                    contentDescription = artist.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                Text(
                                                    text = artist.name.take(1).uppercase(),
                                                    color = pal.textPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 20.sp,
                                                )
                                            }
                                        }
                                        Text(
                                            text = artist.name,
                                            color = pal.textPrimary,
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
    }
}

@Composable
fun SwaraEditProfileSheet(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val account by SwaraAccountStore.state.collectAsState()
    var editingName by remember { mutableStateOf(false) }
    var editingUsername by remember { mutableStateOf(false) }
    var showPublicPreview by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var nameDraft by remember(account.displayName) { mutableStateOf(account.displayName) }
    var usernameDraft by remember(account.username) { mutableStateOf(account.username) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                SwaraAccountStore.updatePhoto(context, uri.toString())
                TopToaster.show(text = "Foto profil diperbarui", iconRes = R.drawable.ic_mochy_mark)
            }
        }
    }

    SwaraSheetSurface(
        title = stringResource(R.string.swara_profile_sheet_title),
        allowExpandFullScreen = true,
        onDismiss = onDismiss,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF9A6B42)),
                contentAlignment = Alignment.Center,
            ) {
                if (account.photoUri.isNotBlank()) {
                    AsyncImage(
                        model = account.photoUri,
                        contentDescription = account.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = account.displayName.take(1).uppercase().ifBlank { "S" },
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(account.displayName.ifBlank { "Swara User" }, color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text("@${account.username.ifBlank { "user" }}", color = Color(0xFF9CA3AF), fontSize = 13.sp)
                if (account.email.isNotBlank()) {
                    Text(account.email, color = Color(0xFF6B7280), fontSize = 12.sp)
                }
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xFF1D1D26))
                    .clickable { photoPicker.launch("image/*") }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Text(stringResource(R.string.swara_profile_change_photo), color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }

            statusMsg?.let { Text(it, color = Color(0xFFFACC15), fontSize = 12.sp, textAlign = TextAlign.Center) }

            // Card 1: Ubah nama & Ubah username
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFFF2F3F7) else Color(0xFF17171F)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { editingName = !editingName }
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                ) {
                    Text(stringResource(R.string.swara_profile_edit_name), color = Color.White, fontSize = 14.5.sp)
                    Icon(painter = painterResource(R.drawable.navigate_next), contentDescription = null, tint = Color(0xFF6B7280), modifier = Modifier.size(18.dp))
                }
                if (editingName) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it },
                            singleLine = true,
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
                                    scope.launch {
                                        SwaraAccountStore.updateDisplayName(context, nameDraft)
                                        editingName = false
                                        statusMsg = "Nama diperbarui"
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                        ) {
                            Text(stringResource(R.string.save), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }
                HorizontalDivider(color = Color(0xFF24242F))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { editingUsername = !editingUsername }
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                ) {
                    Text(stringResource(R.string.swara_profile_edit_username), color = Color.White, fontSize = 14.5.sp)
                    Icon(painter = painterResource(R.drawable.navigate_next), contentDescription = null, tint = Color(0xFF6B7280), modifier = Modifier.size(18.dp))
                }
                if (editingUsername) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        OutlinedTextField(
                            value = usernameDraft,
                            onValueChange = { usernameDraft = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }.take(24) },
                            singleLine = true,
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
                                    scope.launch {
                                        val (ok, msg) = SwaraAccountStore.updateUsernameUnique(context, usernameDraft)
                                        statusMsg = msg
                                        if (ok) editingUsername = false
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                        ) {
                            Text(stringResource(R.string.save), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }
            }

            // Card 2: Tampilkan statistik di profil & Lihat profil publik
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFFF2F3F7) else Color(0xFF17171F)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(stringResource(R.string.swara_profile_show_stats), color = Color.White, fontSize = 14.5.sp)
                    AppSwitch(
                        checked = account.showStatsOnProfile,
                        onCheckedChange = {
                            SwaraAccountStore.setShowStats(context, it)
                            TopToaster.show(
                                text = if (it) "Statistik ditampilkan di profil publik" else "Statistik disembunyikan dari profil publik",
                                iconRes = R.drawable.ic_mochy_mark,
                            )
                        },
                    )
                }
                HorizontalDivider(color = Color(0xFF24242F))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showPublicPreview = true }
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                ) {
                    Text(stringResource(R.string.swara_profile_view_public), color = Color.White, fontSize = 14.5.sp)
                    Icon(painter = painterResource(R.drawable.navigate_next), contentDescription = null, tint = Color(0xFF6B7280), modifier = Modifier.size(18.dp))
                }
            }

            // Card 3: Keluar & Hapus akun
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFFF2F3F7) else Color(0xFF17171F)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            SwaraAccountStore.signOut(context)
                            TopToaster.show(text = "Anda telah keluar dari Akun Swara", iconRes = R.drawable.ic_mochy_mark)
                            onDismiss()
                        }
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.swara_profile_logout), color = Color(0xFFF87171), fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                }
                HorizontalDivider(color = Color(0xFF24242F))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (!confirmDelete) {
                                confirmDelete = true
                                statusMsg = "Ketuk Hapus akun sekali lagi untuk menghapus permanen dari server"
                            } else {
                                scope.launch {
                                    SwaraAccountStore.deleteAccount(context)
                                    TopToaster.show(text = "Akun Swara dihapus permanen", iconRes = R.drawable.ic_mochy_mark)
                                    onDismiss()
                                }
                            }
                        }
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (confirmDelete) "Konfirmasi Hapus Akun Permanen" else stringResource(R.string.swara_profile_delete_account),
                        color = Color(0xFFEF4444),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showPublicPreview) {
        SwaraPublicProfileSheet(
            username = account.username.ifBlank { account.displayName },
            fallbackName = account.displayName,
            fallbackPhotoUrl = account.photoUri,
            onDismiss = { showPublicPreview = false },
        )
    }
}
