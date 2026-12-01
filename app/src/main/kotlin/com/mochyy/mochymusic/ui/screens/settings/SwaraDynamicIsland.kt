package com.mochyy.mochymusic.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.lyrics.LyricsUtils
import com.mochyy.mochymusic.ui.component.SubSettingsScaffold
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

const val DynamicIslandRoute = "swara_dynamic_island"

enum class IslandStyle(val id: String, val title: String, val subtitle: String) {
    CLASSIC("classic", "Classic (Notch)", "Menempel rapi di tepi atas · Progress Bar, Suka & Lirik"),
    FLOATING("floating", "Floating (Dynamic Island)", "Melayang elegan · Geser kiri = Berikutnya, kanan = Sebelumnya"),
}

enum class IslandPlaybackAction { PREV, TOGGLE_PLAY, NEXT, TOGGLE_LIKE }

enum class IslandTapBehavior(val id: String, val label: String) {
    EXPAND("expand", "Perluas panel"),
    OPEN_APP("open_app", "Buka Swara"),
    TOGGLE_PLAY("toggle_play", "Putar / Jeda"),
}

enum class IslandLongPressBehavior(val id: String, val label: String) {
    DRAG_MOVE("drag", "Seret untuk dipindahkan"),
    OPEN_APP("open_app", "Buka Swara"),
    NEXT_TRACK("next", "Lagu berikutnya"),
}

enum class IslandAnimSpeed(val id: String, val label: String, val mult: Float) {
    NORMAL("normal", "Normal", 1.0f),
    FAST("fast", "Cepat", 0.65f),
    SMOOTH("smooth", "Halus", 1.35f),
}

data class IslandQueueItem(
    val index: Int,
    val title: String,
    val artist: String,
    val isCurrent: Boolean = false,
)

data class IslandLiveTrack(
    val title: String = "",
    val artist: String = "",
    val thumbnailUrl: String? = null,
    val isPlaying: Boolean = false,
    val currentLyric: String = "",
    val prevLyric: String = "",
    val nextLyric: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isLiked: Boolean = false,
)

data class DynamicIslandConfig(
    val enabled: Boolean = false,
    val style: IslandStyle = IslandStyle.FLOATING,
    val overlayOutside: Boolean = true,
    val widthScale: Float = 1.0f,
    val offsetYDp: Float = 32f,
    val offsetXDp: Float = 0f,
    val showVisualizer: Boolean = true,
    val showLyrics: Boolean = true,
    val showOnLockScreen: Boolean = true,
    val enableQuickSearch: Boolean = true,
    val lockPositionOnRotation: Boolean = true,
    // Perilaku (Behavior) settings
    val autoCollapseSec: Int = 4,
    val hideAfterPauseSec: Int = 60,
    val showOnlyWhenPlaying: Boolean = false,
    val tapBehavior: IslandTapBehavior = IslandTapBehavior.EXPAND,
    val longPressBehavior: IslandLongPressBehavior = IslandLongPressBehavior.DRAG_MOVE,
    val hapticFeedback: Boolean = true,
    val animSpeed: IslandAnimSpeed = IslandAnimSpeed.NORMAL,
)

internal fun formatIslandTime(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    val m = sec / 60L
    val s = sec % 60L
    return "$m:${s.toString().padStart(2, '0')}"
}

object SwaraDynamicIslandState {
    private const val PREFS = "swara_dynamic_island_prefs"
    private val _config = MutableStateFlow(DynamicIslandConfig())
    val config: StateFlow<DynamicIslandConfig> = _config

    private val _liveTrack = MutableStateFlow(IslandLiveTrack())
    val liveTrack: StateFlow<IslandLiveTrack> = _liveTrack

    private val _queueItems = MutableStateFlow<List<IslandQueueItem>>(emptyList())
    val queueItems: StateFlow<List<IslandQueueItem>> = _queueItems

    private val _systemOverlayActive = MutableStateFlow(false)
    val systemOverlayActive: StateFlow<Boolean> = _systemOverlayActive

    private val _suppressOverlay = MutableStateFlow(false)
    val suppressOverlay: StateFlow<Boolean> = _suppressOverlay

    @Volatile
    var playbackActionHandler: ((IslandPlaybackAction) -> Unit)? = null

    @Volatile
    var playQueueIndexHandler: ((Int) -> Unit)? = null

    fun setSystemOverlayActive(active: Boolean) {
        _systemOverlayActive.value = active
    }

    fun setSuppressOverlay(suppress: Boolean) {
        _suppressOverlay.value = suppress
    }

    fun updateLiveTrack(track: IslandLiveTrack) {
        _liveTrack.value = track
    }

    fun updateQueueItems(items: List<IslandQueueItem>) {
        _queueItems.value = items
    }

    fun init(context: Context) {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val styleId = sp.getString("style", IslandStyle.FLOATING.id)
        val savedY = sp.getFloat("offset_y_dp", 32f)
        val safeY = if (styleId == IslandStyle.FLOATING.id && !sp.getBoolean("migrated_v5_y", false) && savedY < 26f) {
            sp.edit().putBoolean("migrated_v5_y", true).putFloat("offset_y_dp", 32f).apply()
            32f
        } else savedY
        _config.value = DynamicIslandConfig(
            enabled = sp.getBoolean("enabled", false),
            style = IslandStyle.entries.firstOrNull { it.id == styleId } ?: IslandStyle.FLOATING,
            overlayOutside = sp.getBoolean("overlay_outside", true),
            widthScale = sp.getFloat("width_scale", 1.0f).coerceIn(0.75f, 1.45f),
            offsetYDp = safeY.coerceIn(-40f, 72f),
            offsetXDp = sp.getFloat("offset_x_dp", 0f).coerceIn(-60f, 60f),
            showVisualizer = sp.getBoolean("show_visualizer", true),
            showLyrics = sp.getBoolean("show_lyrics", true),
            showOnLockScreen = sp.getBoolean("show_lockscreen", true),
            enableQuickSearch = sp.getBoolean("enable_quick_search", true),
            lockPositionOnRotation = sp.getBoolean("lock_pos_rotation", true),
            autoCollapseSec = sp.getInt("auto_collapse_sec", 4).coerceIn(0, 15),
            hideAfterPauseSec = sp.getInt("hide_pause_sec", 60).coerceIn(10, 180),
            showOnlyWhenPlaying = sp.getBoolean("show_only_playing", false),
            tapBehavior = IslandTapBehavior.entries.firstOrNull { it.id == sp.getString("tap_beh", "") } ?: IslandTapBehavior.EXPAND,
            longPressBehavior = IslandLongPressBehavior.entries.firstOrNull { it.id == sp.getString("lp_beh", "") } ?: IslandLongPressBehavior.DRAG_MOVE,
            hapticFeedback = sp.getBoolean("haptic_fb", true),
            animSpeed = IslandAnimSpeed.entries.firstOrNull { it.id == sp.getString("anim_spd", "") } ?: IslandAnimSpeed.NORMAL,
        )
    }

    fun update(context: Context, transform: (DynamicIslandConfig) -> DynamicIslandConfig) {
        val next = transform(_config.value)
        _config.value = next
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", next.enabled)
            .putString("style", next.style.id)
            .putBoolean("overlay_outside", next.overlayOutside)
            .putFloat("width_scale", next.widthScale)
            .putFloat("offset_y_dp", next.offsetYDp)
            .putFloat("offset_x_dp", next.offsetXDp)
            .putBoolean("show_visualizer", next.showVisualizer)
            .putBoolean("show_lyrics", next.showLyrics)
            .putBoolean("show_lockscreen", next.showOnLockScreen)
            .putBoolean("enable_quick_search", next.enableQuickSearch)
            .putBoolean("lock_pos_rotation", next.lockPositionOnRotation)
            .putInt("auto_collapse_sec", next.autoCollapseSec)
            .putInt("hide_pause_sec", next.hideAfterPauseSec)
            .putBoolean("show_only_playing", next.showOnlyWhenPlaying)
            .putString("tap_beh", next.tapBehavior.id)
            .putString("lp_beh", next.longPressBehavior.id)
            .putBoolean("haptic_fb", next.hapticFeedback)
            .putString("anim_spd", next.animSpeed.id)
            .putBoolean("migrated_v5_y", true)
            .apply()
    }

    fun resetCalibration(context: Context) {
        update(context) {
            it.copy(
                widthScale = 1.0f,
                offsetYDp = if (it.style == IslandStyle.CLASSIC) 0f else 32f,
                offsetXDp = 0f,
            )
        }
    }
}

@Composable
fun DynamicIslandSettingsScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cfg by SwaraDynamicIslandState.config.collectAsState()
    val a11yActive by SwaraIslandAccessibilityService.isConnected.collectAsState()
    var hasOverlayPerm by remember {
        mutableStateOf(Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    SubSettingsScaffold(
        title = "Dynamic Island",
        onBack = { navController.navigateUp() },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            IslandToggleCard(
                title = "Aktifkan Dynamic Island",
                subtitle = "Progress bar live, tombol Suka, lirik 3-baris & antrean · Geser kiri = Berikutnya, kanan = Sebelumnya",
                checked = cfg.enabled,
                onCheckedChange = { on ->
                    SwaraDynamicIslandState.update(context) {
                        it.copy(
                            enabled = on,
                            overlayOutside = true,
                            enableQuickSearch = true,
                            showLyrics = true,
                            showVisualizer = true,
                        )
                    }
                },
            )

            // When OFF: show clean Swara-styled Activation Guide (detailed steps) instead of full settings!
            if (!cfg.enabled) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF141418))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
                        .padding(18.dp),
                ) {
                    Text("Tata Cara Aktivasi Dynamic Island", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Ikuti 3 langkah singkat berikut agar Dynamic Island & Notch Swara berjalan optimal di semua layar:",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                    )
                    ActivationStepRow(
                        step = "1",
                        title = "Nyalakan Sakelar di Atas",
                        desc = "Aktifkan sakelar Dynamic Island untuk memunculkan semua pengaturan tampilan, perilaku & kalibrasi.",
                    )
                    ActivationStepRow(
                        step = "2",
                        title = "Izinkan Tampil di Atas Aplikasi Lain (Overlay)",
                        desc = if (hasOverlayPerm) "Sudah aktif! Dynamic Island siap tampil di Home Screen & aplikasi lain."
                        else "Ketuk di sini untuk memberi izin Overlay agar kapsul tetap muncul di luar Swara.",
                        actionLabel = if (hasOverlayPerm) null else "Buka Izin Overlay",
                        onAction = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                            }
                        },
                    )
                    ActivationStepRow(
                        step = "3",
                        title = "Aktifkan di Layar Kunci (Android 13–15)",
                        desc = if (a11yActive) "Layanan Aksesibilitas sudah aktif! Dynamic Island bisa tampil di Layar Kunci."
                        else "Jika muncul pesan 'Setelan terbatas': buka Info Aplikasi → ketuk titik tiga (⋮) pojok kanan atas → pilih 'Izinkan setelan terbatas' → lalu nyalakan Aksesibilitas Swara.",
                        actionLabel = if (a11yActive) null else "Buka Info Aplikasi",
                        onAction = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                            }
                        },
                    )
                }
            }

            // When ON: show ALL settings + new Perilaku (Behavior) section!
            AnimatedVisibility(
                visible = cfg.enabled,
                enter = fadeIn(tween(240)) + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut(tween(180)) + shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "Gaya Notch & Island",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        IslandStylePreviewCard(
                            style = IslandStyle.CLASSIC,
                            selected = cfg.style == IslandStyle.CLASSIC,
                            onClick = { SwaraDynamicIslandState.update(context) { it.copy(style = IslandStyle.CLASSIC, offsetYDp = 0f) } },
                            modifier = Modifier.weight(1f),
                        )
                        IslandStylePreviewCard(
                            style = IslandStyle.FLOATING,
                            selected = cfg.style == IslandStyle.FLOATING,
                            onClick = { SwaraDynamicIslandState.update(context) { it.copy(style = IslandStyle.FLOATING, offsetYDp = 32f) } },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    IslandToggleCard(
                        title = "Tampilkan di luar aplikasi (Overlay)",
                        subtitle = if (hasOverlayPerm) {
                            "Izin aktif · Tetap tampil di Home Screen & di atas aplikasi lain"
                        } else {
                            "Ketuk untuk mengaktifkan izin Overlay agar tampil di luar Swara"
                        },
                        checked = cfg.overlayOutside && hasOverlayPerm,
                        onCheckedChange = { want ->
                            if (want && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                                SwaraDynamicIslandState.update(context) { it.copy(overlayOutside = true) }
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                                }
                            } else {
                                SwaraDynamicIslandState.update(context) { it.copy(overlayOutside = want) }
                            }
                        },
                    )

                    IslandToggleCard(
                        title = "Cari & pilih lagu berikutnya di Island",
                        subtitle = "Menampilkan tombol pencarian antrean langsung di dalam Dynamic Island",
                        checked = cfg.enableQuickSearch,
                        onCheckedChange = { on -> SwaraDynamicIslandState.update(context) { it.copy(enableQuickSearch = on) } },
                    )

                    IslandToggleCard(
                        title = "Tampilkan di Layar Kunci (Aksesibilitas)",
                        subtitle = if (a11yActive) {
                            "Aktif · Dynamic Island tampil di Layar Kunci & di atas bar notifikasi"
                        } else {
                            "Ketuk untuk mengaktifkan Layanan Aksesibilitas Swara (aktifkan 'Izinkan setelan terbatas' di Info Aplikasi jika diblokir)"
                        },
                        checked = cfg.showOnLockScreen && a11yActive,
                        onCheckedChange = { want ->
                            SwaraDynamicIslandState.update(context) { it.copy(showOnLockScreen = want) }
                            if (want && !a11yActive) {
                                runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                            }
                        },
                    )

                    if (!a11yActive) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF1A1B24))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                                .clickable {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Muncul 'Setelan terbatas' di Android 13–15?", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Ketuk di sini → buka titik tiga (⋮) pojok kanan atas → pilih 'Izinkan setelan terbatas' → lalu aktifkan Aksesibilitas Swara.",
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                )
                            }
                        }
                    }

                    // PERILAKU SECTION (matches user screenshot!)
                    Text(
                        text = "Perilaku",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF141418))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IslandSliderItem(
                            label = "Diciutkan otomatis setelah",
                            value = cfg.autoCollapseSec.toFloat(),
                            range = 0f..15f,
                            display = if (cfg.autoCollapseSec == 0) "Mati" else "${cfg.autoCollapseSec} dtk",
                        ) { v ->
                            SwaraDynamicIslandState.update(context) { it.copy(autoCollapseSec = v.roundToInt()) }
                        }
                        IslandSliderItem(
                            label = "Disembunyikan setelah dijeda selama",
                            value = cfg.hideAfterPauseSec.toFloat(),
                            range = 10f..180f,
                            display = "${cfg.hideAfterPauseSec} dtk",
                        ) { v ->
                            SwaraDynamicIslandState.update(context) { it.copy(hideAfterPauseSec = v.roundToInt()) }
                        }
                        IslandCompactToggleRow(
                            title = "Tampilkan hanya saat diputar",
                            subtitle = "Langsung disembunyikan saat pemutaran dijeda",
                            checked = cfg.showOnlyWhenPlaying,
                            onCheckedChange = { on -> SwaraDynamicIslandState.update(context) { it.copy(showOnlyWhenPlaying = on) } },
                        )
                        IslandCycleRow(
                            title = "Ketuk pada kapsul",
                            value = cfg.tapBehavior.label,
                            onClick = {
                                val list = IslandTapBehavior.entries
                                val next = list[(list.indexOf(cfg.tapBehavior) + 1) % list.size]
                                SwaraDynamicIslandState.update(context) { it.copy(tapBehavior = next) }
                            },
                        )
                        IslandCycleRow(
                            title = "Tekan lama pada kapsul",
                            value = cfg.longPressBehavior.label,
                            onClick = {
                                val list = IslandLongPressBehavior.entries
                                val next = list[(list.indexOf(cfg.longPressBehavior) + 1) % list.size]
                                SwaraDynamicIslandState.update(context) { it.copy(longPressBehavior = next) }
                            },
                        )
                        IslandCompactToggleRow(
                            title = "Umpan balik getar",
                            subtitle = "Getaran halus saat menyentuh atau menggeser kapsul",
                            checked = cfg.hapticFeedback,
                            onCheckedChange = { on -> SwaraDynamicIslandState.update(context) { it.copy(hapticFeedback = on) } },
                        )
                        IslandCycleRow(
                            title = "Animasi",
                            value = cfg.animSpeed.label,
                            onClick = {
                                val list = IslandAnimSpeed.entries
                                val next = list[(list.indexOf(cfg.animSpeed) + 1) % list.size]
                                SwaraDynamicIslandState.update(context) { it.copy(animSpeed = next) }
                            },
                        )
                    }

                    IslandToggleCard(
                        title = "Kunci posisi saat rotasi (Anti-Rotasi)",
                        subtitle = "Notch / Island tetap menempel di sisi kamera fisik meskipun tablet/HP diputar",
                        checked = cfg.lockPositionOnRotation,
                        onCheckedChange = { on -> SwaraDynamicIslandState.update(context) { it.copy(lockPositionOnRotation = on) } },
                    )

                    IslandToggleCard(
                        title = "Tampilkan lirik berjalan",
                        subtitle = "Menampilkan baris lirik aktif langsung di kapsul & panel lirik 3-baris",
                        checked = cfg.showLyrics,
                        onCheckedChange = { on -> SwaraDynamicIslandState.update(context) { it.copy(showLyrics = on) } },
                    )

                    IslandToggleCard(
                        title = "Gelombang audio animasi",
                        subtitle = "Menampilkan indikator spektrum musik bergerak saat lagu diputar",
                        checked = cfg.showVisualizer,
                        onCheckedChange = { on -> SwaraDynamicIslandState.update(context) { it.copy(showVisualizer = on) } },
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF141418))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Kalibrasi Posisi & Ukuran", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Geser ke nilai negatif jika ingin gaya Classic (Notch) menempel rapat ke tepi kamera atas.",
                                    color = Color.White.copy(alpha = 0.58f),
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                                    .clickable { SwaraDynamicIslandState.resetCalibration(context) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Text("Reset", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        IslandSliderItem("Lebar Island", cfg.widthScale, 0.75f..1.45f, "${(cfg.widthScale * 100).toInt()}%") { v ->
                            SwaraDynamicIslandState.update(context) { it.copy(widthScale = v) }
                        }
                        IslandSliderItem("Posisi vertikal (Atas-Bawah)", cfg.offsetYDp, -40f..72f, "${cfg.offsetYDp.toInt()} dp") { v ->
                            SwaraDynamicIslandState.update(context) { it.copy(offsetYDp = v) }
                        }
                        IslandSliderItem("Posisi horizontal (Kiri-Kanan)", cfg.offsetXDp, -60f..60f, "${cfg.offsetXDp.toInt()} dp") { v ->
                            SwaraDynamicIslandState.update(context) { it.copy(offsetXDp = v) }
                        }
                    }
                }
            }

            Spacer(Modifier.height(120.dp))
        }
    }
}

@Composable
private fun ActivationStepRow(
    step: String,
    title: String,
    desc: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1A1B22))
            .padding(12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(26.dp).clip(CircleShape).background(Color.White),
        ) {
            Text(step, color = Color.Black, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            Text(desc, color = Color.White.copy(alpha = 0.65f), fontSize = 11.8.sp, lineHeight = 16.sp)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .clickable(onClick = onAction)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(actionLabel, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun IslandCompactToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(vertical = 2.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color.White.copy(alpha = 0.56f), fontSize = 11.5.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = Color.White,
                uncheckedThumbColor = Color.White.copy(alpha = 0.8f),
                uncheckedTrackColor = Color(0xFF2A2A32),
            ),
        )
    }
}

@Composable
private fun IslandCycleRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1C1D25))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
        Text(value, color = Color.White.copy(alpha = 0.72f), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun IslandStylePreviewCard(
    style: IslandStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = if (selected) Color.White else Color.White.copy(alpha = 0.12f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) Color(0xFF1C1C22) else Color(0xFF121216))
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF232532), Color(0xFF14151C)))),
            contentAlignment = Alignment.TopCenter,
        ) {
            val isClassic = style == IslandStyle.CLASSIC
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .padding(top = if (isClassic) 0.dp else 12.dp)
                    .width(96.dp)
                    .height(24.dp)
                    .clip(
                        if (isClassic) RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
                        else CircleShape,
                    )
                    .background(Color.Black)
                    .padding(horizontal = 8.dp),
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFF4ADE80)))
                Text("Swara", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(style.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (selected) {
                Box(Modifier.size(18.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.check), contentDescription = null, tint = Color.Black, modifier = Modifier.size(11.dp))
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(style.subtitle, color = Color.White.copy(alpha = 0.56f), fontSize = 11.sp, lineHeight = 14.sp)
    }
}

@Composable
private fun IslandToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF141418))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = Color.White.copy(alpha = 0.58f), fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = Color.White,
                uncheckedThumbColor = Color.White.copy(alpha = 0.8f),
                uncheckedTrackColor = Color(0xFF2A2A32),
            ),
        )
    }
}

@Composable
private fun IslandSliderItem(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White.copy(alpha = 0.82f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(display, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.2f)),
        )
    }
}

/**
 * Host in-app v9 (Flagship Notch & Dynamic Island):
 * - Mematuhi seluruh setelan Perilaku (auto-collapse, sembunyi saat dijeda, ketuk, umpan balik getar, kecepatan animasi)
 * - Progress bar live, tombol Suka, lirik 3-baris & antrean
 */
@Composable
fun SwaraDynamicIslandHost(
    visible: Boolean,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cfg by SwaraDynamicIslandState.config.collectAsState()
    val systemOverlayActive by SwaraDynamicIslandState.systemOverlayActive.collectAsState()
    val queueItems by SwaraDynamicIslandState.queueItems.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    var isAppForeground by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isAppForeground = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isAppForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            SwaraDynamicIslandState.setSuppressOverlay(false)
        }
    }

    LaunchedEffect(visible, isAppForeground) {
        SwaraDynamicIslandState.setSuppressOverlay(isAppForeground && !visible)
    }

    val connection = LocalPlayerConnection.current ?: return
    val track by connection.uiState.trackInfo.collectAsState()
    val transport by connection.uiState.transportState.collectAsState()
    val lyricsEntity by connection.currentLyrics.collectAsState(initial = null)
    val lyricsOffset by connection.lyricsOffsetMs.collectAsState()

    val parsedLyrics = remember(lyricsEntity?.lyrics) {
        lyricsEntity?.lyrics?.let { LyricsUtils.parseLyrics(it) }.orEmpty()
    }
    var currentLyricLine by remember { mutableStateOf("") }
    var prevLyricLine by remember { mutableStateOf("") }
    var nextLyricLine by remember { mutableStateOf("") }
    var posMs by remember { mutableStateOf(0L) }
    var durMs by remember { mutableStateOf(0L) }

    LaunchedEffect(cfg.enabled, parsedLyrics, transport.isPlaying, track.title, track.liked, lyricsOffset) {
        if (!cfg.enabled) return@LaunchedEffect
        while (true) {
            val p = connection.player.currentPosition.coerceAtLeast(0L)
            val d = connection.player.duration.coerceAtLeast(0L)
            posMs = p
            durMs = d
            if (cfg.showLyrics && parsedLyrics.isNotEmpty()) {
                val idx = LyricsUtils.findCurrentLineIndex(parsedLyrics, p + lyricsOffset)
                currentLyricLine = parsedLyrics.getOrNull(idx)?.text.orEmpty().trim()
                prevLyricLine = parsedLyrics.getOrNull(idx - 1)?.text.orEmpty().trim()
                nextLyricLine = parsedLyrics.getOrNull(idx + 1)?.text.orEmpty().trim()
            } else {
                currentLyricLine = ""
                prevLyricLine = ""
                nextLyricLine = ""
            }
            SwaraDynamicIslandState.updateLiveTrack(
                IslandLiveTrack(
                    title = track.title,
                    artist = track.artist,
                    thumbnailUrl = track.thumbnailUrl,
                    isPlaying = transport.isPlaying,
                    currentLyric = currentLyricLine,
                    prevLyric = prevLyricLine,
                    nextLyric = nextLyricLine,
                    positionMs = p,
                    durationMs = d,
                    isLiked = track.liked,
                ),
            )
            delay(if (transport.isPlaying) 450L else 1200L)
        }
    }

    var pausedExpired by remember { mutableStateOf(false) }
    LaunchedEffect(transport.isPlaying, cfg.hideAfterPauseSec, cfg.showOnlyWhenPlaying) {
        if (transport.isPlaying) {
            pausedExpired = false
        } else if (cfg.showOnlyWhenPlaying) {
            pausedExpired = true
        } else {
            pausedExpired = false
            delay(cfg.hideAfterPauseSec * 1000L)
            pausedExpired = true
        }
    }

    val showInApp = cfg.enabled && visible && !systemOverlayActive && !pausedExpired && track.title.isNotBlank()
    var expanded by remember { mutableStateOf(false) }
    var activeSubPane by remember { mutableIntStateOf(0) }
    var dragAccumX by remember { mutableFloatStateOf(0f) }

    // Auto-collapse timer (Diciutkan otomatis setelah X dtk)
    LaunchedEffect(expanded, activeSubPane, cfg.autoCollapseSec) {
        if (expanded && activeSubPane == 0 && cfg.autoCollapseSec > 0) {
            delay(cfg.autoCollapseSec * 1000L)
            expanded = false
        }
    }

    LaunchedEffect(showInApp) {
        if (!showInApp) {
            expanded = false
            activeSubPane = 0
        }
    }

    val isClassic = cfg.style == IslandStyle.CLASSIC
    val shape = if (isClassic) {
        RoundedCornerShape(bottomStart = if (expanded) 28.dp else 20.dp, bottomEnd = if (expanded) 28.dp else 20.dp)
    } else {
        RoundedCornerShape(if (expanded) 30.dp else 999.dp)
    }
    val animMs = (240f * cfg.animSpeed.mult).roundToInt()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .offset(x = cfg.offsetXDp.dp, y = cfg.offsetYDp.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = showInApp,
            enter = fadeIn(tween(animMs)) + scaleIn(
                initialScale = 0.76f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
            ),
            exit = fadeOut(tween((animMs * 0.8f).roundToInt())) + scaleOut(targetScale = 0.78f, animationSpec = tween(animMs)),
        ) {
            Box(
                modifier = Modifier
                    .heightIn(min = 60.dp)
                    .offset { IntOffset((dragAccumX * 0.25f).coerceIn(-36f, 36f).roundToInt(), 0) }
                    .pointerInput(expanded) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (!expanded) {
                                    if (dragAccumX < -65f) {
                                        if (cfg.hapticFeedback) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        connection.player.seekToNext()
                                    } else if (dragAccumX > 65f) {
                                        if (cfg.hapticFeedback) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        connection.player.seekToPrevious()
                                    }
                                }
                                dragAccumX = 0f
                            },
                            onDragCancel = { dragAccumX = 0f },
                        ) { _, dragAmount ->
                            if (!expanded) dragAccumX += dragAmount
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        if (cfg.hapticFeedback) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        when (cfg.tapBehavior) {
                            IslandTapBehavior.EXPAND -> {
                                expanded = !expanded
                                if (!expanded) activeSubPane = 0
                            }
                            IslandTapBehavior.OPEN_APP -> onOpenPlayer()
                            IslandTapBehavior.TOGGLE_PLAY -> {
                                if (transport.isPlaying) connection.player.pause() else connection.player.play()
                            }
                        }
                    }
                    .padding(bottom = if (expanded) 0.dp else 14.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    modifier = Modifier
                        .shadow(20.dp, shape)
                        .clip(shape)
                        .background(Color(0xFA060609))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
                        .animateContentSize(
                            spring(dampingRatio = 0.66f, stiffness = Spring.StiffnessMediumLow),
                        ),
                ) {
                    AnimatedContent(
                        targetState = expanded,
                        transitionSpec = {
                            (fadeIn(tween(animMs)) + scaleIn(initialScale = 0.90f, animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium))) togetherWith
                                (fadeOut(tween((animMs * 0.7f).roundToInt())) + scaleOut(targetScale = 0.92f, animationSpec = tween(animMs)))
                        },
                        label = "swaraIslandFluidV9",
                    ) { isExp ->
                        if (!isExp) {
                            val compactText = if (cfg.showLyrics && currentLyricLine.isNotBlank()) currentLyricLine else track.title
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .width((212f * cfg.widthScale).dp)
                                    .padding(horizontal = 11.dp, vertical = if (isClassic) 7.dp else 6.5.dp),
                            ) {
                                AsyncImage(
                                    model = track.thumbnailUrl,
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(23.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF22222A)),
                                )
                                Text(
                                    text = compactText,
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (cfg.showVisualizer) {
                                    IslandMiniWave(playing = transport.isPlaying)
                                }
                            }
                        } else {
                            val progressFrac = if (durMs > 0L) (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f
                            Column(
                                modifier = Modifier
                                    .width((336f * cfg.widthScale.coerceIn(0.85f, 1.20f)).dp)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        expanded = false
                                        activeSubPane = 0
                                    },
                                ) {
                                    AsyncImage(
                                        model = track.thumbnailUrl,
                                        contentDescription = track.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF22222A)),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(track.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(track.artist, color = Color.White.copy(alpha = 0.65f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (cfg.showLyrics && currentLyricLine.isNotBlank()) {
                                            Text(currentLyricLine, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    if (cfg.showVisualizer) {
                                        IslandMiniWave(playing = transport.isPlaying)
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f))) {
                                    Box(Modifier.fillMaxWidth(progressFrac).height(3.dp).background(Color.White))
                                }
                                Row(modifier = Modifier.fillMaxWidth().padding(top = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(formatIslandTime(posMs), color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                    Text("-${formatIslandTime((durMs - posMs).coerceAtLeast(0L))}", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                }

                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        painter = painterResource(if (track.liked) R.drawable.ic_untitled_heart else R.drawable.ic_untitled_heart_unfill),
                                        contentDescription = "Suka",
                                        tint = if (track.liked) Color(0xFFF43F5E) else Color.White.copy(alpha = 0.82f),
                                        modifier = Modifier.size(22.dp).clickable { connection.toggleLike() },
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            painter = painterResource(R.drawable.skip_previous),
                                            contentDescription = "Sebelumnya",
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp).clickable { connection.player.seekToPrevious() },
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(Color.White)
                                                .clickable {
                                                    if (transport.isPlaying) connection.player.pause() else connection.player.play()
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                painter = painterResource(if (transport.isPlaying) R.drawable.pause else R.drawable.play),
                                                contentDescription = "Putar/Jeda",
                                                tint = Color.Black,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        Icon(
                                            painter = painterResource(R.drawable.skip_next),
                                            contentDescription = "Berikutnya",
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp).clickable { connection.player.seekToNext() },
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (cfg.showLyrics) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .background(if (activeSubPane == 1) Color.White else Color.White.copy(alpha = 0.14f))
                                                    .clickable { activeSubPane = if (activeSubPane == 1) 0 else 1 },
                                            ) {
                                                Text("♪", color = if (activeSubPane == 1) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        if (cfg.enableQuickSearch) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .background(if (activeSubPane == 2) Color.White else Color.White.copy(alpha = 0.14f))
                                                    .clickable { activeSubPane = if (activeSubPane == 2) 0 else 2 },
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.search_outline),
                                                    contentDescription = "Antrean",
                                                    tint = if (activeSubPane == 2) Color.Black else Color.White,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                if (activeSubPane == 1 && cfg.showLyrics) {
                                    Spacer(Modifier.height(10.dp))
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color.White.copy(alpha = 0.06f))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                    ) {
                                        if (prevLyricLine.isNotBlank()) {
                                            Text(prevLyricLine, color = Color.White.copy(alpha = 0.42f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(
                                            text = currentLyricLine.ifBlank { "Menunggu lirik sinkron…" },
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (nextLyricLine.isNotBlank()) {
                                            Text(nextLyricLine, color = Color.White.copy(alpha = 0.48f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }

                                if (activeSubPane == 2 && cfg.enableQuickSearch) {
                                    Spacer(Modifier.height(10.dp))
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.fillMaxWidth().heightIn(max = 156.dp).verticalScroll(rememberScrollState()),
                                    ) {
                                        queueItems.take(12).forEach { item ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (item.isCurrent) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f))
                                                    .clickable {
                                                        SwaraDynamicIslandState.playQueueIndexHandler?.invoke(item.index)
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(item.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(item.artist, color = Color.White.copy(alpha = 0.58f), fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IslandMiniWave(playing: Boolean) {
    val inf = rememberInfiniteTransition(label = "islandWave")
    val b1 by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b1",
    )
    val b2 by inf.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(360, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b2",
    )
    val b3 by inf.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(480, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b3",
    )
    val heights = if (playing) listOf(b1, b2, b3) else listOf(0.35f, 0.35f, 0.35f)
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(14.dp)) {
        heights.forEach { h ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((14f * h).dp)
                    .clip(CircleShape)
                    .background(Color(0xFF4ADE80)),
            )
        }
    }
}
