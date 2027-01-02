package com.swara.music.ui.player.menu

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swara.music.LocalPlayerConnection
import com.swara.music.R
import com.swara.music.constants.CanvasBestQualityKey
import com.swara.music.constants.CanvasThumbnailAnimationKey
import com.swara.music.ui.player.video.QualityRow
import com.swara.music.ui.screens.settings.videoSizeName
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.utils.rememberPreference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Swara v2.7.3: Per-song animated cover (Canvas) override store.
 * Modes: "off" | "best" | "light" (absent = follow global preference).
 */
object SwaraCanvasPerSongStore {
    private const val PREFS_NAME = "swara_canvas_per_song"
    private val _overrides = MutableStateFlow<Map<String, String>>(emptyMap())
    val overrides: StateFlow<Map<String, String>> = _overrides.asStateFlow()
    private var loaded = false

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val map = mutableMapOf<String, String>()
        prefs.all.forEach { (k, v) ->
            if (v is String) map[k] = v
        }
        _overrides.value = map
    }

    fun getOverride(context: Context, mediaId: String): String? {
        if (mediaId.isBlank()) return null
        ensureLoaded(context)
        return _overrides.value[mediaId]
    }

    fun setOverride(context: Context, mediaId: String, mode: String?) {
        if (mediaId.isBlank()) return
        ensureLoaded(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val next = _overrides.value.toMutableMap()
        if (mode == null) {
            next.remove(mediaId)
            prefs.edit().remove(mediaId).apply()
        } else {
            next[mediaId] = mode
            prefs.edit().putString(mediaId, mode).apply()
        }
        _overrides.value = next
    }

    fun isEnabledFor(context: Context, mediaId: String, globalEnabled: Boolean): Boolean {
        val ov = getOverride(context, mediaId) ?: return globalEnabled
        return ov != "off"
    }

    fun isBestFor(context: Context, mediaId: String, globalBest: Boolean): Boolean {
        val ov = getOverride(context, mediaId) ?: return globalBest
        return ov == "best"
    }
}

// what the animated cover row reads as: "Best · 4K", "Light", or "Mati"
@Composable
internal fun canvasQualityLabel(best: Boolean, playingSide: Int, enabled: Boolean = true): String {
    val context = LocalContext.current
    val mediaId = LocalPlayerConnection.current?.mediaMetadata?.collectAsState()?.value?.id.orEmpty()
    val overrides by SwaraCanvasPerSongStore.overrides.collectAsState()
    val ov = if (mediaId.isNotBlank()) overrides[mediaId] ?: SwaraCanvasPerSongStore.getOverride(context, mediaId) else null
    val effEnabled = when (ov) {
        "off" -> false
        "best", "light" -> true
        else -> enabled
    }
    val effBest = when (ov) {
        "best" -> true
        "light" -> false
        else -> best
    }
    if (!effEnabled) return "Mati"
    val pick = stringResource(if (effBest) R.string.canvas_quality_best else R.string.canvas_quality_light)
    return if (playingSide > 0) stringResource(R.string.canvas_quality_now, pick, videoSizeName(playingSide)) else pick
}

// the animated cover's three picks: Terbaik, Ringan, and Mati + per-song vs global toggle
@Composable
internal fun CanvasQualitySheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val mediaId = LocalPlayerConnection.current?.mediaMetadata?.collectAsState()?.value?.id.orEmpty()
    val (globalEnabled, setGlobalEnabled) = rememberPreference(CanvasThumbnailAnimationKey, defaultValue = true)
    val (globalBest, setGlobalBest) = rememberPreference(CanvasBestQualityKey, defaultValue = true)
    val overrides by SwaraCanvasPerSongStore.overrides.collectAsState()
    val currentOverride = if (mediaId.isNotBlank()) overrides[mediaId] ?: SwaraCanvasPerSongStore.getOverride(context, mediaId) else null

    var onlyThisSong by remember(mediaId, currentOverride) { mutableStateOf(currentOverride != null) }

    val activeEnabled = when (currentOverride) {
        "off" -> false
        "best", "light" -> true
        else -> globalEnabled
    }
    val activeBest = when (currentOverride) {
        "best" -> true
        "light" -> false
        else -> globalBest
    }

    MenuSheetSurface(onDismiss = onDismiss, wrapHeight = true) { _ ->
        val close = LocalMenuSheetClose.current
        fun applyPick(mode: String) {
            if (onlyThisSong && mediaId.isNotBlank()) {
                SwaraCanvasPerSongStore.setOverride(context, mediaId, mode)
            } else {
                if (mediaId.isNotBlank()) SwaraCanvasPerSongStore.setOverride(context, mediaId, null)
                when (mode) {
                    "best" -> {
                        setGlobalEnabled(true)
                        setGlobalBest(true)
                    }
                    "light" -> {
                        setGlobalEnabled(true)
                        setGlobalBest(false)
                    }
                    "off" -> {
                        setGlobalEnabled(false)
                    }
                }
            }
            close()
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(top = 4.dp, bottom = 18.dp),
        ) {
            Text(
                text = stringResource(R.string.canvas_quality),
                color = MenuOnSurface,
                fontFamily = InterFontFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp),
            )
            QualityRow(
                title = stringResource(R.string.canvas_quality_best),
                description = stringResource(R.string.canvas_quality_best_desc),
                selected = activeEnabled && activeBest,
                onClick = { applyPick("best") },
            )
            Spacer(modifier = Modifier.height(8.dp))
            QualityRow(
                title = stringResource(R.string.canvas_quality_light),
                description = stringResource(R.string.canvas_quality_light_desc),
                selected = activeEnabled && !activeBest,
                onClick = { applyPick("light") },
            )
            Spacer(modifier = Modifier.height(8.dp))
            QualityRow(
                title = "Mati",
                description = "Matikan sampul animasi dan kembali ke sampul album statis",
                selected = !activeEnabled,
                onClick = { applyPick("off") },
            )
            if (mediaId.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onlyThisSong = !onlyThisSong }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    Checkbox(
                        checked = onlyThisSong,
                        onCheckedChange = { onlyThisSong = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = MaterialTheme.colorScheme.primary,
                            uncheckedColor = MenuOnSurface.copy(alpha = 0.55f),
                        ),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Simpan hanya untuk lagu ini",
                            color = MenuOnSurface,
                            fontFamily = InterFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (onlyThisSong) "Perubahan hanya berlaku untuk lagu yang sedang diputar" else "Berlaku permanen untuk semua lagu",
                            color = MenuOnSurface.copy(alpha = 0.62f),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}
