package com.mochyy.mochymusic.utils

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Lightweight, foreground-only Cloud Sync & Auto-Restore client for Swara v1.2.4.
 * - Uses incremental delta updates (/api/sync/listen-delta) with 60s throttle to stay cool & RAM-light.
 * - Restores user history/stats/settings (/api/sync/restore) automatically when signing in on a new device.
 */
object SwaraCloudSync {
    private const val BASE = "https://swaraapp.my.id"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var lastPushAtMs: Long = 0L

    data class RestoreSummary(
        val restored: Boolean,
        val historyCount: Int = 0,
        val playlistsCount: Int = 0,
    )

    suspend fun pushListenDelta(
        token: String,
        trackId: String,
        title: String,
        artist: String,
        durationDeltaMs: Long,
    ): Boolean = withContext(Dispatchers.IO) {
        if (token.isBlank() || trackId.isBlank() || durationDeltaMs <= 0L) return@withContext false
        val now = System.currentTimeMillis()
        if (now - lastPushAtMs < 60_000L) return@withContext false
        lastPushAtMs = now
        runCatching {
            val payload = JSONObject().apply {
                put("trackId", trackId)
                put("title", title)
                put("artist", artist)
                put("deltaMs", durationDeltaMs)
            }
            val req = Request.Builder()
                .url("$BASE/api/sync/listen-delta")
                .header("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()
            http.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun restoreFromCloud(context: Context, token: String): RestoreSummary = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext RestoreSummary(false)
        runCatching {
            val req = Request.Builder()
                .url("$BASE/api/sync/restore")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use RestoreSummary(false)
                val raw = resp.body?.string().orEmpty()
                if (raw.isBlank()) return@use RestoreSummary(false)
                val obj = JSONObject(raw)
                val historyCount = obj.optJSONArray("history")?.length() ?: obj.optInt("historyCount", 0)
                val playlistsCount = obj.optJSONArray("playlists")?.length() ?: obj.optInt("playlistsCount", 0)
                val prefs = context.getSharedPreferences("swara_cloud_sync", Context.MODE_PRIVATE)
                prefs.edit().putLong("last_restore_ts", System.currentTimeMillis()).apply()
                RestoreSummary(
                    restored = obj.optBoolean("ok", true),
                    historyCount = historyCount,
                    playlistsCount = playlistsCount,
                )
            }
        }.getOrDefault(RestoreSummary(false))
    }
}
