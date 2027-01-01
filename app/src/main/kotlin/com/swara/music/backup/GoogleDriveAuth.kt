// GoogleDriveAuth.kt
// Official Android Google Play Services AuthorizationClient for Google Drive appDataFolder backup.
// Bound via Package Name (com.swara.music) + SHA-1 in Google Cloud Console (zero client secret in APK).

package com.swara.music.backup

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import timber.log.Timber
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface GoogleDriveAuthResult {
    data class Authorized(val accessToken: String, val email: String) : GoogleDriveAuthResult
    data class NeedsConsent(val pendingIntent: PendingIntent) : GoogleDriveAuthResult
    data class Failed(val message: String) : GoogleDriveAuthResult
}

object GoogleDriveAuth {
    private const val DriveAppDataScope = "https://www.googleapis.com/auth/drive.appdata"
    private const val UserEmailScope = "https://www.googleapis.com/auth/userinfo.email"

    private fun buildRequest(): AuthorizationRequest =
        AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DriveAppDataScope), Scope(UserEmailScope)))
            .build()

    suspend fun authorize(context: Context): GoogleDriveAuthResult {
        return try {
            val result = suspendCancellableCoroutine<AuthorizationResult> { cont ->
                Identity.getAuthorizationClient(context)
                    .authorize(buildRequest())
                    .addOnSuccessListener { res -> if (cont.isActive) cont.resume(res) }
                    .addOnFailureListener { err -> if (cont.isActive) cont.resumeWithException(err) }
            }
            if (result.hasResolution()) {
                val pi = result.pendingIntent
                if (pi != null) {
                    GoogleDriveAuthResult.NeedsConsent(pi)
                } else {
                    GoogleDriveAuthResult.Failed("Google tidak mengembalikan layar persetujuan.")
                }
            } else {
                val token = result.accessToken
                if (token.isNullOrBlank()) {
                    GoogleDriveAuthResult.Failed("Token akses Google Drive kosong.")
                } else {
                    val email = fetchUserEmail(token) ?: "Akun Google"
                    GoogleDriveAuthResult.Authorized(token, email)
                }
            }
        } catch (t: Throwable) {
            Timber.tag("GoogleDriveAuth").w(t, "authorize failed")
            GoogleDriveAuthResult.Failed(
                t.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Gagal menghubungkan ke Google Drive. Pastikan Google Play Services aktif."
            )
        }
    }

    suspend fun handleConsentResult(context: Context, data: Intent?): GoogleDriveAuthResult {
        return try {
            val result = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (token.isNullOrBlank()) {
                GoogleDriveAuthResult.Failed("Login Google Drive dibatalkan atau token tidak diterima.")
            } else {
                val email = fetchUserEmail(token) ?: "Akun Google"
                GoogleDriveAuthResult.Authorized(token, email)
            }
        } catch (t: Throwable) {
            Timber.tag("GoogleDriveAuth").w(t, "handleConsentResult failed")
            GoogleDriveAuthResult.Failed(t.localizedMessage ?: "Persetujuan Google Drive dibatalkan.")
        }
    }

    /** Silently fetches a fresh access token when already authorized; throws CloudException(Expired) otherwise. */
    suspend fun silentAccessToken(context: Context): String {
        val result = try {
            suspendCancellableCoroutine<AuthorizationResult> { cont ->
                Identity.getAuthorizationClient(context)
                    .authorize(buildRequest())
                    .addOnSuccessListener { res -> if (cont.isActive) cont.resume(res) }
                    .addOnFailureListener { err -> if (cont.isActive) cont.resumeWithException(err) }
            }
        } catch (t: Throwable) {
            // Jangan hapus sesi Google Drive pada gangguan jaringan atau Play Services sementara
            val isNetwork = t is java.io.IOException ||
                t.cause is java.io.IOException ||
                (t is com.google.android.gms.common.api.ApiException &&
                    (t.statusCode == com.google.android.gms.common.api.CommonStatusCodes.NETWORK_ERROR ||
                     t.statusCode == com.google.android.gms.common.api.CommonStatusCodes.TIMEOUT ||
                     t.statusCode == com.google.android.gms.common.api.CommonStatusCodes.INTERRUPTED ||
                     t.statusCode == com.google.android.gms.common.api.CommonStatusCodes.INTERNAL_ERROR))
            val isAuthRevoked = t is com.google.android.gms.common.api.ApiException &&
                (t.statusCode == com.google.android.gms.common.api.CommonStatusCodes.SIGN_IN_REQUIRED ||
                 t.statusCode == com.google.android.gms.common.api.CommonStatusCodes.INVALID_ACCOUNT)
            throw CloudException(
                when {
                    isAuthRevoked -> CloudProblem.Expired
                    isNetwork -> CloudProblem.Offline
                    else -> CloudProblem.Busy
                },
                t,
            )
        }
        if (result.hasResolution()) throw CloudException(CloudProblem.Expired)
        return result.accessToken?.takeIf { it.isNotBlank() } ?: throw CloudException(CloudProblem.Busy)
    }

    private suspend fun fetchUserEmail(accessToken: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/oauth2/v3/userinfo")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            CloudHttp.client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                JSONObject(body).optString("email").takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }
}
