package com.mochyy.mochymusic.ui.screens.settings

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Opsional: meneruskan pratinjau notifikasi masuk (pesan/chat) ke Swara Dynamic Island
 * selama 6 detik ketika pengguna mengaktifkan opsi "Notifikasi Masuk di Dynamic Island".
 */
class SwaraNotificationListenerService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val cfg = SwaraDynamicIslandState.config.value
        if (!cfg.enabled || !cfg.showNotifications) return
        if (sbn.packageName == packageName || sbn.isOngoing) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val display = if (title.isNotBlank() && text.isNotBlank()) "$title: $text" else title.ifBlank { text }
        SwaraDynamicIslandState.postEvent(
            IslandTransientEvent(
                kind = "notif",
                title = "🔔 $display",
                subtitle = text,
                accentHex = "#60A5FA",
                expiresAtMs = System.currentTimeMillis() + 6000L,
            ),
        )
    }
}
