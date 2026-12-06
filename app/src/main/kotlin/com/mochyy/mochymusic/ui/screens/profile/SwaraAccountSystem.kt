package com.mochyy.mochymusic.ui.screens.profile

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
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.constants.ProfilePicUriKey
import com.mochyy.mochymusic.constants.UsernameKey
import com.mochyy.mochymusic.ui.component.AppSwitch
import com.mochyy.mochymusic.ui.component.SwaraSheetSurface
import com.mochyy.mochymusic.ui.component.TopToaster
import com.mochyy.mochymusic.utils.SwaraCloudSync
import com.mochyy.mochymusic.utils.dataStore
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

data class SwaraPublicProfileData(
    val name: String = "",
    val username: String = "",
    val photoUrl: String = "",
    val joinedAt: Long = 0L,
    val showStats: Boolean = true,
    val streak: Int = 0,
    val longestStreak: Int = 0,
    val minutes30d: Int = 0,
    val plays30d: Int = 0,
    val topSongs: List<Pair<String, String>> = emptyList(),
    val topArtists: List<String> = emptyList(),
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

        if (check != null && check.has("ok") && !check.optBoolean("ok")) {
            return@withContext false to (check.optString("error").ifBlank { "Username @$clean sudah dipakai akun lain" })
        }
        persist(context, _state.value.copy(username = clean))
        true to "Username diperbarui ke @$clean"
    }

    suspend fun updatePhoto(context: Context, uri: String) {
        persist(context, _state.value.copy(photoUri = uri))
        context.dataStore.edit { prefs -> prefs[ProfilePicUriKey] = uri }
        if (uri.startsWith("http")) {
            pushProfileFieldsAsync(photoUrl = uri)
        }
    }

    fun setShowStats(context: Context, show: Boolean) {
        persist(context, _state.value.copy(showStatsOnProfile = show))
        pushProfileFieldsAsync(showStats = show)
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
                            add(o.optString("title") to o.optString("artist"))
                        }
                    }
                }
                val topArtists = buildList {
                    val arr = st?.optJSONArray("topArtists")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val a = arr.optString(i)
                            if (a.isNotBlank()) add(a)
                        }
                    }
                }
                SwaraPublicProfileData(
                    name = p.optString("name", clean),
                    username = p.optString("username", clean),
                    photoUrl = p.optString("photoUrl", ""),
                    joinedAt = p.optLong("joinedAt", System.currentTimeMillis()),
                    showStats = p.optBoolean("showStats", true),
                    streak = st?.optInt("streak", 0) ?: 0,
                    longestStreak = st?.optInt("longestStreak", 0) ?: 0,
                    minutes30d = st?.optInt("minutes30d", 0) ?: 0,
                    plays30d = st?.optInt("plays30d", 0) ?: 0,
                    topSongs = topSongs,
                    topArtists = topArtists,
                )
            }
        }.getOrNull()
    }

    suspend fun backupNow(context: Context): Boolean = withContext(Dispatchers.IO) {
        val s = _state.value
        if (!s.loggedIn) return@withContext false
        val nowStr = SimpleDateFormat("HH.mm", Locale.getDefault()).format(Date())
        runCatching {
            val payload = JSONObject().apply {
                put("token", s.token)
                put("email", s.email)
                put("name", s.displayName)
                put("username", s.username)
                put("showStats", s.showStatsOnProfile)
                put("updatedAt", System.currentTimeMillis())
            }
            val req = Request.Builder()
                .url("$API_BASE/account/profile")
                .header("Authorization", "Bearer ${s.token}")
                .post(payload.toString().toRequestBody(JSON))
                .build()
            http.newCall(req).execute().close()
        }
        SwaraCloudSync.pushMetadataSnapshot(token = s.token, email = s.email)
        persist(context, s.copy(lastBackupLabel = "hari ini, $nowStr"))
        true
    }

    suspend fun restoreNow(context: Context): SwaraCloudSync.RestoreSummary {
        val s = _state.value
        if (!s.loggedIn) return SwaraCloudSync.RestoreSummary(false)
        return SwaraCloudSync.restoreFromCloud(context, s.token, s.email)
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
    val scope = rememberCoroutineScope()
    val account by SwaraAccountStore.state.collectAsState()
    var showLoginSheet by remember { mutableStateOf(false) }
    var showEditSheet by remember { mutableStateOf(false) }

    val (dsProfilePic) = com.mochyy.mochymusic.utils.rememberPreference(ProfilePicUriKey, "")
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
                .background(Color(0xFF14141A))
                .border(1.dp, Color(0xFF23232E), RoundedCornerShape(22.dp)),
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
                            color = Color.White,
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
                            color = Color.White,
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
                                SwaraAccountStore.backupNow(context)
                                TopToaster.show(text = "Data berhasil dicadangkan ke Akun Swara", iconRes = R.drawable.ic_mochy_mark)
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
                            color = Color.White,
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
                                val res = SwaraAccountStore.restoreNow(context)
                                val msg = if (res.restored) {
                                    "Dipulihkan: ${res.historyCount} riwayat & ${res.playlistsCount} playlist"
                                } else {
                                    "Data akun sudah sinkron"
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
                        TopToaster.show(text = "Masuk sebagai ${cred.displayName}", iconRes = R.drawable.ic_mochy_mark)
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
        profile = remote ?: SwaraPublicProfileData(
            name = if (isSelf) account.displayName else fallbackName.ifBlank { username },
            username = if (isSelf) account.username else username.removePrefix("@"),
            photoUrl = if (isSelf) account.photoUri else fallbackPhotoUrl,
            joinedAt = if (isSelf) account.joinedAt else System.currentTimeMillis(),
            showStats = if (isSelf) account.showStatsOnProfile else true,
        )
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
                Text("Memuat profil...", color = Color(0xFF9CA3AF), fontSize = 13.5.sp)
            }
        } else {
            val showStats = if (isSelf) account.showStatsOnProfile else p.showStats
            val resolvedPhoto = if (isSelf && account.photoUri.isNotBlank()) account.photoUri else p.photoUrl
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
                        Text(p.name.take(1).uppercase().ifBlank { "S" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 30.sp)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(p.name.ifBlank { p.username }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text("@${p.username}", color = Color(0xFF9CA3AF), fontSize = 13.sp)
                    Text(joinedLabel, color = Color(0xFF6B7280), fontSize = 12.sp)
                }

                if (!showStats) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF17171F))
                            .padding(vertical = 18.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isSelf) "Statistik kamu tidak dibagikan" else "Statistik tidak dibagikan",
                            color = Color(0xFF9CA3AF),
                            fontSize = 13.5.sp,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF17171F))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Streak", color = Color(0xFF9CA3AF), fontSize = 13.sp)
                            Text("${p.streak} hari", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        HorizontalDivider(color = Color(0xFF24242F))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("30 hari terakhir", color = Color(0xFF9CA3AF), fontSize = 13.sp)
                            Text("${p.minutes30d} menit", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        HorizontalDivider(color = Color(0xFF24242F))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Diputar", color = Color(0xFF9CA3AF), fontSize = 13.sp)
                            Text("${p.plays30d} kali", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }

                    if (p.topSongs.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF17171F))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Lagu teratas", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            p.topSongs.take(5).forEachIndexed { idx, (title, artist) ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${idx + 1}", color = Color(0xFF9CA3AF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Column(Modifier.weight(1f)) {
                                        Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (artist.isNotBlank()) {
                                            Text(artist, color = Color(0xFF9CA3AF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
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
                Text(account.displayName.ifBlank { "Swara User" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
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
                Text(stringResource(R.string.swara_profile_change_photo), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }

            statusMsg?.let { Text(it, color = Color(0xFFFACC15), fontSize = 12.sp, textAlign = TextAlign.Center) }

            // Card 1: Ubah nama & Ubah username
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF17171F)),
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
                    .background(Color(0xFF17171F)),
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
                    .background(Color(0xFF17171F)),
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
