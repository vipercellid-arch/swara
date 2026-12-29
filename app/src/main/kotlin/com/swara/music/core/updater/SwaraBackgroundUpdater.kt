package com.swara.music.core.updater

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.swara.music.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface BackgroundUpdateState {
    data object Idle : BackgroundUpdateState
    data class Downloading(val release: GithubRelease, val progress: Float) : BackgroundUpdateState
    data class ReadyToInstall(val release: GithubRelease, val file: File, val promptShown: Boolean = false) : BackgroundUpdateState
    data class Failed(val release: GithubRelease, val message: String) : BackgroundUpdateState
}

/**
 * Swara v2.1.14 Background APK Updater:
 * Downloads updates on an independent application-scoped coroutine so the user can
 * immediately close the update sheet and keep listening to music without interruption.
 * Shows live progress notifications and automatically signals a "Ready to Install" prompt
 * when the APK finishes downloading.
 */
object SwaraBackgroundUpdater {
    private const val CHANNEL_ID = "swara_bg_update_channel"
    private const val NOTIF_ID = 21140

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    private val _state = MutableStateFlow<BackgroundUpdateState>(BackgroundUpdateState.Idle)
    val state: StateFlow<BackgroundUpdateState> = _state.asStateFlow()

    fun startDownload(context: Context, release: GithubRelease) {
        val appCtx = context.applicationContext
        val current = _state.value
        if (current is BackgroundUpdateState.Downloading && current.release.version == release.version) {
            return
        }
        if (isDownloaded(appCtx, release)) {
            val file = apkFileFor(appCtx, release)
            _state.value = BackgroundUpdateState.ReadyToInstall(release, file, promptShown = false)
            postReadyNotification(appCtx, release, file)
            return
        }

        ensureChannel(appCtx)
        activeJob?.cancel()
        _state.value = BackgroundUpdateState.Downloading(release, 0f)
        postProgressNotification(appCtx, release, 0)

        activeJob = scope.launch {
            var lastNotifPct = -1
            val result = downloadApk(appCtx, release) { p ->
                val clamped = p.coerceIn(0f, 1f)
                _state.value = BackgroundUpdateState.Downloading(release, clamped)
                val pct = (clamped * 100).toInt()
                if (pct - lastNotifPct >= 5 || pct == 100) {
                    lastNotifPct = pct
                    postProgressNotification(appCtx, release, pct)
                }
            }
            result.fold(
                onSuccess = { file ->
                    _state.value = BackgroundUpdateState.ReadyToInstall(release, file, promptShown = false)
                    postReadyNotification(appCtx, release, file)
                },
                onFailure = { err ->
                    val msg = err.message ?: appCtx.getString(R.string.update_download_failed)
                    _state.value = BackgroundUpdateState.Failed(release, msg)
                    postFailedNotification(appCtx, msg)
                },
            )
        }
    }

    fun markPromptShown() {
        val cur = _state.value
        if (cur is BackgroundUpdateState.ReadyToInstall && !cur.promptShown) {
            _state.value = cur.copy(promptShown = true)
        }
    }

    fun clear() {
        _state.value = BackgroundUpdateState.Idle
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Swara Pembaruan",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Progres unduhan pembaruan Swara di latar belakang"
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun postProgressNotification(context: Context, release: GithubRelease, pct: Int) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val isId = java.util.Locale.getDefault().language.let { it.equals("id", true) || it.equals("in", true) }
        val title = if (isId) "Mengunduh Swara ${release.version}" else "Downloading Swara ${release.version}"
        val text = if (isId) "Berjalan di latar belakang · $pct%" else "Downloading in background · $pct%"
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mochy_mark)
            .setContentTitle(title)
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, pct, pct <= 0)
            .build()
        runCatching { nm.notify(NOTIF_ID, notif) }
    }

    private fun postReadyNotification(context: Context, release: GithubRelease, file: File) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val isId = java.util.Locale.getDefault().language.let { it.equals("id", true) || it.equals("in", true) }
        val title = if (isId) "Swara ${release.version} Siap Dipasang" else "Swara ${release.version} Ready to Install"
        val text = if (isId) "Ketuk untuk memasang pembaruan sekarang" else "Tap to install the update now"
        val installIntent = runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }.getOrNull()
        val pi = installIntent?.let {
            PendingIntent.getActivity(
                context,
                NOTIF_ID,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mochy_mark)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setOngoing(false)
            .apply { if (pi != null) setContentIntent(pi) }
            .build()
        runCatching { nm.notify(NOTIF_ID, notif) }
    }

    private fun postFailedNotification(context: Context, message: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val isId = java.util.Locale.getDefault().language.let { it.equals("id", true) || it.equals("in", true) }
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mochy_mark)
            .setContentTitle(if (isId) "Unduhan pembaruan gagal" else "Update download failed")
            .setContentText(message)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIF_ID, notif) }
    }
}
