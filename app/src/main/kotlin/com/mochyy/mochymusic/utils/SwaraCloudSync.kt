package com.mochyy.mochymusic.utils

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Lightweight Metadata-Only Cloud Sync & Auto-Restore client for Swara v1.2.7.
 * Stores ONLY JSON metadata on server (zero audio files).
 */
object SwaraCloudSync {
    private const val BASE = "https://swaraapp.my.id/swara-jam"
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
        val likedCount: Int = 0,
        val blendsCount: Int = 0,
        val cloudMetaJson: JSONObject? = null,
    )

    suspend fun pushMetadataSnapshot(
        token: String,
        email: String,
        likedSongs: JSONArray = JSONArray(),
        playlists: JSONArray = JSONArray(),
        history: JSONArray = JSONArray(),
        stats: JSONObject = JSONObject(),
    ): Boolean = withContext(Dispatchers.IO) {
        if (token.isBlank() && email.isBlank()) return@withContext false
        runCatching {
            val payload = JSONObject().apply {
                put("token", token)
                put("email", email)
                put("likedSongs", likedSongs)
                put("playlists", playlists)
                put("history", history)
                put("stats", stats)
            }
            val req = Request.Builder()
                .url("$BASE/account/sync")
                .apply { if (token.isNotBlank()) header("Authorization", "Bearer $token") }
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()
            http.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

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
            val historyItem = JSONObject().apply {
                put("id", trackId)
                put("title", title)
                put("artist", artist)
                put("ts", now)
            }
            val payload = JSONObject().apply {
                put("token", token)
                put("history", JSONArray().put(historyItem))
            }
            val req = Request.Builder()
                .url("$BASE/account/sync")
                .header("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()
            http.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun restoreFromCloud(context: Context, token: String, email: String = ""): RestoreSummary = withContext(Dispatchers.IO) {
        if (token.isBlank() && email.isBlank()) return@withContext RestoreSummary(false)
        runCatching {
            val payload = JSONObject().apply {
                put("token", token)
                put("email", email)
            }
            val req = Request.Builder()
                .url("$BASE/account/restore")
                .apply { if (token.isNotBlank()) header("Authorization", "Bearer $token") }
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use RestoreSummary(false)
                val raw = resp.body?.string().orEmpty()
                if (raw.isBlank()) return@use RestoreSummary(false)
                val obj = JSONObject(raw)
                val meta = obj.optJSONObject("cloudMeta") ?: obj
                val historyCount = meta.optJSONArray("history")?.length() ?: 0
                val playlistsCount = meta.optJSONArray("playlists")?.length() ?: 0
                val likedCount = meta.optJSONArray("likedSongs")?.length() ?: 0
                val blendsCount = obj.optJSONArray("blends")?.length() ?: 0
                val prefs = context.getSharedPreferences("swara_cloud_sync", Context.MODE_PRIVATE)
                prefs.edit()
                    .putLong("last_restore_ts", System.currentTimeMillis())
                    .putString("cloud_meta_cache", meta.toString())
                    .apply()
                RestoreSummary(
                    restored = obj.optBoolean("ok", true),
                    historyCount = historyCount,
                    playlistsCount = playlistsCount,
                    likedCount = likedCount,
                    blendsCount = blendsCount,
                    cloudMetaJson = meta,
                )
            }
        }.getOrDefault(RestoreSummary(false))
    }
}
