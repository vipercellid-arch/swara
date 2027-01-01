package com.swara.music.core.updater

import android.content.Context
import android.os.Environment
import java.io.File

fun getDownloadedApksDir(context: Context): File {
    return File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "mochy_updates")
}

fun getDownloadedApkCount(context: Context): Int {
    val dir = getDownloadedApksDir(context)
    if (!dir.exists() || !dir.isDirectory) return 0
    return dir.listFiles { file ->
        file.isFile && file.name.endsWith(".apk", ignoreCase = true)
    }?.size ?: 0
}

fun clearDownloadedApks(context: Context): Boolean {
    val dir = getDownloadedApksDir(context)
    if (!dir.exists() || !dir.isDirectory) return true
    var allDeleted = true
    dir.listFiles { file ->
        file.isFile && file.name.endsWith(".apk", ignoreCase = true)
    }?.forEach { file ->
        if (!file.delete()) {
            allDeleted = false
        }
    }
    return allDeleted
}

fun autoClearOldApks(context: Context) {
    val dir = getDownloadedApksDir(context)
    if (!dir.exists() || !dir.isDirectory) return
    // Keep only APKs modified in the last 5 minutes (active download), delete all older installed APKs immediately
    val fiveMinutesAgo = System.currentTimeMillis() - (5L * 60L * 1000L)
    dir.listFiles { file ->
        file.isFile && file.name.endsWith(".apk", ignoreCase = true) && file.lastModified() < fiveMinutesAgo
    }?.forEach { runCatching { it.delete() } }
}

fun autoTrimAppCache(context: Context, maxCacheMb: Long = 120L) {
    val maxBytes = maxCacheMb * 1024L * 1024L
    val targets = listOf(
        File(context.cacheDir, "image_cache"),
        File(context.cacheDir, "coil3_disk_cache"),
        File(context.cacheDir, "transfer_export"),
    )
    for (dir in targets) {
        if (!dir.exists() || !dir.isDirectory) continue
        if (dir.name == "transfer_export") {
            runCatching { dir.deleteRecursively() }
            continue
        }
        val files = dir.walkTopDown().filter { it.isFile }.toList()
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) continue
        val targetBytes = (maxBytes * 75L) / 100L
        for (f in files.sortedBy { it.lastModified() }) {
            if (total <= targetBytes) break
            val len = f.length()
            if (runCatching { f.delete() }.getOrDefault(false)) {
                total -= len
            }
        }
    }
}
