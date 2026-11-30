package com.mochyy.mochymusic.ui.screens.settings

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Layanan Aksesibilitas opsional khusus Swara Dynamic Island.
 * Memungkinkan Dynamic Island tampil di atas Layar Kunci (Keyguard) & Status Bar
 * pada Android 12–15 / HarmonyOS via TYPE_ACCESSIBILITY_OVERLAY tanpa membaca konten layar.
 */
class SwaraIslandAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Tidak membaca konten layar apa pun; murni untuk izin jendela TYPE_ACCESSIBILITY_OVERLAY
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        _isConnected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        _isConnected.value = false
        super.onDestroy()
    }

    companion object {
        @Volatile
        var instance: SwaraIslandAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected
    }
}
