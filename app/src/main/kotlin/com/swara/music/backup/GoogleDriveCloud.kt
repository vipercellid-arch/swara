// GoogleDriveCloud.kt
// Google Drive REST API v3 implementation of BackupCloud storing private backups inside appDataFolder.

package com.swara.music.backup

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.Instant

internal class GoogleDriveCloud(
    private val context: Context,
    private val accounts: CloudAccountStore,
) : BackupCloud {

    private suspend fun validToken(forceRefresh: Boolean = false): String {
        val current = accounts.current() ?: throw CloudException(CloudProblem.SignedOut)
        val now = System.currentTimeMillis()
        if (!forceRefresh && current.accessToken.isNotBlank() && (current.expiresAt == 0L || now < current.expiresAt - 60_000L)) {
            return current.accessToken
        }
        val fresh = GoogleDriveAuth.silentAccessToken(context)
        accounts.update { acc ->
            acc.copy(accessToken = fresh, expiresAt = System.currentTimeMillis() + 50L * 60L * 1000L)
        }
        return fresh
    }

    private suspend fun <T> withTokenRetry(block: (String) -> T): T {
        val token = validToken(forceRefresh = false)
        return try {
            block(token)
        } catch (e: CloudException) {
            if (e.problem == CloudProblem.Expired) {
                val refreshed = validToken(forceRefresh = true)
                block(refreshed)
            } else {
                throw e
            }
        }
    }

    private fun findExistingFileId(token: String, exactName: String): String? {
        val req = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&fields=files(id,name)&pageSize=100")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        return runCatching {
            CloudHttp.client.newCall(req).execute().use { resp ->
                if (resp.code !in 200..299) return@use null
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("files") ?: return@use null
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    if (obj.optString("name") == exactName) return@use obj.optString("id").takeIf { it.isNotBlank() }
                }
                null
            }
        }.getOrNull()
    }

    private val fileIdCachePrefs by lazy {
        context.getSharedPreferences("swara_drive_file_cache", Context.MODE_PRIVATE)
    }

    override suspend fun upload(file: File, name: String, onProgress: (Float) -> Unit): Unit = withContext(Dispatchers.IO) {
        withTokenRetry { token ->
            val cachedId = fileIdCachePrefs.getString("id_$name", null)?.takeIf { it.isNotBlank() }
            val existingId = cachedId ?: findExistingFileId(token, name)?.also {
                fileIdCachePrefs.edit().putString("id_$name", it).apply()
            }
            if (existingId != null) {
                val totalFileBytes = file.length().coerceAtLeast(1L)
                val mediaBody = object : RequestBody() {
                    override fun contentType(): MediaType = "application/zip".toMediaType()
                    override fun contentLength(): Long = file.length()
                    override fun writeTo(sink: BufferedSink) {
                        var written = 0L
                        file.source().use { src ->
                            val buf = okio.Buffer()
                            while (true) {
                                val read = src.read(buf, 262_144L)
                                if (read == -1L) break
                                sink.write(buf, read)
                                written += read
                                onProgress((written.toFloat() / totalFileBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
                val patchReq = Request.Builder()
                    .url("https://www.googleapis.com/upload/drive/v3/files/$existingId?uploadType=media&fields=id,name,size,modifiedTime")
                    .header("Authorization", "Bearer $token")
                    .patch(mediaBody)
                    .build()
                try {
                    CloudHttp.client.newCall(patchReq).execute().use { resp ->
                        if (resp.code == 404 && cachedId != null) {
                            fileIdCachePrefs.edit().remove("id_$name").apply()
                        } else {
                            checkHttp(resp.code)
                            return@withTokenRetry
                        }
                    }
                } catch (e: IOException) {
                    throw CloudException(CloudProblem.Offline, e)
                }
            }
            val boundary = "swara_drive_${System.currentTimeMillis()}"
            val metadataJson = JSONObject()
                .put("name", name)
                .put("parents", org.json.JSONArray().put("appDataFolder"))
                .toString()

            val headerPart = buildString {
                append("--").append(boundary).append("\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(metadataJson).append("\r\n")
                append("--").append(boundary).append("\r\n")
                append("Content-Type: application/zip\r\n\r\n")
            }.toByteArray(Charsets.UTF_8)
            val footerPart = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)
            val totalFileBytes = file.length().coerceAtLeast(1L)

            val body = object : RequestBody() {
                override fun contentType(): MediaType = "multipart/related; boundary=$boundary".toMediaType()
                override fun contentLength(): Long = headerPart.size + file.length() + footerPart.size
                override fun writeTo(sink: BufferedSink) {
                    sink.write(headerPart)
                    var written = 0L
                    file.source().use { src ->
                        val buf = okio.Buffer()
                        while (true) {
                            val read = src.read(buf, 262_144L)
                            if (read == -1L) break
                            sink.write(buf, read)
                            written += read
                            onProgress((written.toFloat() / totalFileBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    sink.write(footerPart)
                }
            }

            val req = Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,size,modifiedTime")
                .header("Authorization", "Bearer $token")
                .post(body)
                .build()

            try {
                CloudHttp.client.newCall(req).execute().use { resp ->
                    checkHttp(resp.code)
                    runCatching {
                        val createdId = JSONObject(resp.body?.string().orEmpty()).optString("id")
                        if (createdId.isNotBlank()) {
                            fileIdCachePrefs.edit().putString("id_$name", createdId).apply()
                        }
                    }
                }
                Unit
            } catch (e: IOException) {
                throw CloudException(CloudProblem.Offline, e)
            }
        }
    }

    override suspend fun list(): List<CloudBackupFile> = withContext(Dispatchers.IO) {
        withTokenRetry { token ->
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&fields=files(id,name,size,modifiedTime)&pageSize=100&orderBy=modifiedTime%20desc")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            try {
                CloudHttp.client.newCall(req).execute().use { resp ->
                    checkHttp(resp.code)
                    val root = JSONObject(resp.body?.string().orEmpty())
                    val arr = root.optJSONArray("files") ?: return@use emptyList()
                    buildList {
                        for (i in 0 until arr.length()) {
                            val item = arr.getJSONObject(i)
                            val name = item.optString("name")
                            if (!BackupNames.isBackup(name)) continue
                            val id = item.optString("id")
                            val size = item.optString("size").toLongOrNull() ?: item.optLong("size", 0L)
                            val modified = runCatching {
                                Instant.parse(item.optString("modifiedTime")).toEpochMilli()
                            }.getOrDefault(0L)
                            add(CloudBackupFile(id = id, name = name, bytes = size, modifiedAt = modified))
                        }
                    }
                }
            } catch (e: IOException) {
                throw CloudException(CloudProblem.Offline, e)
            }
        }
    }

    override suspend fun download(backup: CloudBackupFile, into: File, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        withTokenRetry { token ->
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/${backup.id}?alt=media")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            try {
                CloudHttp.client.newCall(req).execute().use { resp ->
                    checkHttp(resp.code)
                    val body = resp.body ?: throw CloudException(CloudProblem.NotFound)
                    val total = backup.bytes.takeIf { it > 0L } ?: body.contentLength().takeIf { it > 0L } ?: -1L
                    body.byteStream().use { input ->
                        into.outputStream().use { output ->
                            val buf = ByteArray(32 * 1024)
                            var written = 0L
                            while (true) {
                                val n = input.read(buf)
                                if (n == -1) break
                                output.write(buf, 0, n)
                                written += n
                                if (total > 0L) onProgress((written.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                    onProgress(1f)
                }
            } catch (e: IOException) {
                throw CloudException(CloudProblem.Offline, e)
            }
        }
    }

    override suspend fun delete(backup: CloudBackupFile) = withContext(Dispatchers.IO) {
        withTokenRetry { token ->
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/${backup.id}")
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
            try {
                CloudHttp.client.newCall(req).execute().use { resp ->
                    if (resp.code == 404) return@use
                    checkHttp(resp.code)
                }
            } catch (e: IOException) {
                throw CloudException(CloudProblem.Offline, e)
            }
        }
    }

    private fun checkHttp(code: Int) {
        when (code) {
            in 200..299 -> Unit
            401 -> throw CloudException(CloudProblem.Expired)
            403 -> throw CloudException(CloudProblem.Denied)
            404 -> throw CloudException(CloudProblem.NotFound)
            429 -> throw CloudException(CloudProblem.Busy)
            507 -> throw CloudException(CloudProblem.Full)
            else -> throw CloudException(CloudProblem.Busy)
        }
    }
}
