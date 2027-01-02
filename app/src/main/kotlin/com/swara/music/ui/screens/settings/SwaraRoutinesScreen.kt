// SwaraRoutinesScreen.kt — Swara v2.7.3: Liquid Glass Rutinitas Musik (Playlist/Album Picker + Wheel Time Picker)

package com.swara.music.ui.screens.settings

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.navigation.NavController
import com.swara.music.LocalDatabase
import com.swara.music.R
import com.swara.music.constants.AlbumSortType
import com.swara.music.constants.PlaylistSortType
import com.swara.music.ui.component.AppSwitch
import com.swara.music.ui.component.SubSettingsScaffold
import android.bluetooth.BluetoothManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import com.swara.music.ui.component.TopToaster
import com.swara.music.ui.component.isSwaraIndonesian
import com.swara.music.ui.component.swaraLiquidGlass
import com.swara.music.ui.player.menu.LocalMenuSheetClose
import com.swara.music.ui.player.menu.MenuOnSurface
import com.swara.music.ui.player.menu.MenuRowSurface
import com.swara.music.ui.player.menu.MenuSheetSurface
import com.swara.music.ui.theme.SwaraThemeState
import com.swara.music.ui.theme.activeSwaraFontFamily
import com.swara.music.ui.theme.rememberSwaraPalette
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

const val SwaraRoutinesRoute = "routines_settings"

enum class SwaraRoutineTrigger(val id: String, val label: String) {
    TIME_SCHEDULE("time", "Jadwal Waktu & Hari"),
    BLUETOOTH_HEADSET("bluetooth", "Saat Bluetooth / Headset Terhubung");

    companion object {
        fun fromId(id: String?): SwaraRoutineTrigger =
            entries.firstOrNull { it.id == id } ?: TIME_SCHEDULE
    }
}

data class SwaraRoutine(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val playlistHint: String,
    val trigger: SwaraRoutineTrigger = SwaraRoutineTrigger.TIME_SCHEDULE,
    val hour: Int = 7,
    val minute: Int = 0,
    val daysMask: Int = 0b1111111, // bit 0=Sen .. bit 6=Min
    val volumePercent: Int = 70,
    val shuffle: Boolean = true,
    val sleepTimerMinutes: Int = 0,
    val enabled: Boolean = true,
    val bluetoothDeviceName: String = "",
    val outputTarget: String = "AUTO",
) {
    fun formattedTime(): String = "%02d:%02d".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun daysSummary(): String {
        if (daysMask == 0b1111111) return "Setiap hari"
        if (daysMask == 0b0011111) return "Sen – Jum"
        if (daysMask == 0b1100000) return "Akhir pekan"
        val labels = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
        val active = labels.filterIndexed { i, _ -> (daysMask and (1 shl i)) != 0 }
        return if (active.isEmpty()) "Sekali" else active.joinToString(", ")
    }
}


private fun queryPairedAndConnectedAudioDevices(context: Context): List<String> {
    val found = LinkedHashSet<String>()
    runCatching {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        am?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.forEach { dev ->
            val t = dev.type
            if (t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                t == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= 31 && t == AudioDeviceInfo.TYPE_BLE_HEADSET) ||
                t == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                t == AudioDeviceInfo.TYPE_USB_HEADSET
            ) {
                val product = dev.productName?.toString()?.trim().orEmpty()
                if (product.isNotBlank() && !product.equals(Build.MODEL, ignoreCase = true)) {
                    found.add(product)
                }
            }
        }
    }
    runCatching {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        bm?.adapter?.bondedDevices?.forEach { dev ->
            val n = runCatching { dev.name }.getOrNull()?.trim().orEmpty()
            if (n.isNotBlank()) found.add(n)
        }
    }
    return found.toList()
}

object SwaraRoutineStore {
    const val PREF_NAME = "swara_routines_v1"
    private const val KEY_LIST = "routines_json"
    private val stateRef: MutableState<List<SwaraRoutine>?> = mutableStateOf(null)

    private fun defaultRoutines(): List<SwaraRoutine> = listOf(
        SwaraRoutine(
            id = "preset_morning",
            name = "Morning Mix",
            playlistHint = "Mix Harian",
            trigger = SwaraRoutineTrigger.TIME_SCHEDULE,
            hour = 7,
            minute = 0,
            daysMask = 0b0011111,
            volumePercent = 65,
            shuffle = true,
            sleepTimerMinutes = 0,
            enabled = false,
        ),
        SwaraRoutine(
            id = "preset_sleep",
            name = "Sleep Playlist",
            playlistHint = "Lagu yang Disukai",
            trigger = SwaraRoutineTrigger.TIME_SCHEDULE,
            hour = 22,
            minute = 30,
            daysMask = 0b1111111,
            volumePercent = 40,
            shuffle = true,
            sleepTimerMinutes = 30,
            enabled = false,
        ),
        SwaraRoutine(
            id = "preset_bluetooth",
            name = "Auto-Play Headset / Mobil",
            playlistHint = "Lanjutkan lagu terakhir",
            trigger = SwaraRoutineTrigger.BLUETOOTH_HEADSET,
            hour = 8,
            minute = 0,
            daysMask = 0b1111111,
            volumePercent = 75,
            shuffle = false,
            sleepTimerMinutes = 0,
            enabled = false,
        ),
    )

    fun load(context: Context): List<SwaraRoutine> {
        stateRef.value?.let { return it }
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_LIST, null)
        val parsed = if (raw.isNullOrBlank()) {
            defaultRoutines()
        } else {
            runCatching {
                val arr = JSONArray(raw)
                List(arr.length()) { idx ->
                    val o = arr.getJSONObject(idx)
                    SwaraRoutine(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        name = o.optString("name", "Rutinitas"),
                        playlistHint = o.optString("playlistHint", "Mix Harian"),
                        trigger = SwaraRoutineTrigger.fromId(o.optString("trigger", "time")),
                        hour = o.optInt("hour", 7),
                        minute = o.optInt("minute", 0),
                        daysMask = o.optInt("daysMask", 0b1111111),
                        volumePercent = o.optInt("volumePercent", 70),
                        shuffle = o.optBoolean("shuffle", true),
                        sleepTimerMinutes = o.optInt("sleepTimerMinutes", 0),
                        enabled = o.optBoolean("enabled", false),
                        bluetoothDeviceName = o.optString("bluetoothDeviceName", ""),
                        outputTarget = o.optString("outputTarget", "AUTO"),
                    )
                }
            }.getOrElse { defaultRoutines() }
        }
        stateRef.value = parsed
        return parsed
    }

    private fun save(context: Context, list: List<SwaraRoutine>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("name", r.name)
                    .put("playlistHint", r.playlistHint)
                    .put("trigger", r.trigger.id)
                    .put("hour", r.hour)
                    .put("minute", r.minute)
                    .put("daysMask", r.daysMask)
                    .put("volumePercent", r.volumePercent)
                    .put("shuffle", r.shuffle)
                    .put("sleepTimerMinutes", r.sleepTimerMinutes)
                    .put("enabled", r.enabled)
                    .put("bluetoothDeviceName", r.bluetoothDeviceName)
                    .put("outputTarget", r.outputTarget)
            )
        }
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LIST, arr.toString())
            .apply()
        stateRef.value = list
    }

    fun toggle(context: Context, id: String, enabled: Boolean) {
        val next = load(context).map { if (it.id == id) it.copy(enabled = enabled) else it }
        save(context, next)
    }

    fun upsert(context: Context, routine: SwaraRoutine) {
        val cur = load(context)
        val exists = cur.any { it.id == routine.id }
        val next = if (exists) cur.map { if (it.id == routine.id) routine else it } else listOf(routine) + cur
        save(context, next)
    }

    fun delete(context: Context, id: String) {
        save(context, load(context).filterNot { it.id == id })
    }

    @Composable
    fun rememberRoutines(): List<SwaraRoutine> {
        val context = LocalContext.current
        return stateRef.value ?: remember { load(context) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SwaraRoutinesScreen(navController: NavController) {
    val context = LocalContext.current
    val pal = rememberSwaraPalette()
    val font = activeSwaraFontFamily()
    val isLight = SwaraThemeState.isLight
    val routines = SwaraRoutineStore.rememberRoutines()
    var editingRoutine by remember { mutableStateOf<SwaraRoutine?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }

    SubSettingsScaffold(
        title = "Rutinitas Musik",
        onBack = { navController.navigateUp() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(pal.card)
                .border(1.dp, pal.cardBorder, RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Otomasi Pemutaran Pintar",
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = pal.textPrimary,
            )
            Text(
                text = "Atur jadwal putar musik otomatis berdasarkan waktu & hari, atau saat Bluetooth/Headset tersambung, lengkap dengan pilihan Playlist/Album, volume, acak, dan pengatur waktu tidur.",
                fontFamily = font,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = pal.textSecondary,
            )
            Spacer(Modifier.height(4.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isLight) Color(0xFF111114) else Color.White)
                    .clickable {
                        isCreatingNew = true
                        editingRoutine = SwaraRoutine(
                            name = "Rutinitas Baru",
                            playlistHint = "Mix Harian",
                            enabled = true,
                        )
                    }
                    .padding(vertical = 13.dp),
            ) {
                Text(
                    text = "+ Buat Rutinitas Baru",
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = if (isLight) Color.White else Color.Black,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            routines.forEach { routine ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .swaraLiquidGlass(shape = RoundedCornerShape(22.dp), elevation = 2)
                        .clickable {
                            isCreatingNew = false
                            editingRoutine = routine
                        }
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(pal.cardElevated),
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (routine.trigger == SwaraRoutineTrigger.BLUETOOTH_HEADSET)
                                            R.drawable.cast else R.drawable.sleep_timer
                                    ),
                                    contentDescription = null,
                                    tint = pal.textPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = routine.name,
                                    fontFamily = font,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.5.sp,
                                    color = pal.textPrimary,
                                )
                                Text(
                                    text = if (routine.trigger == SwaraRoutineTrigger.TIME_SCHEDULE) {
                                        "${routine.formattedTime()} · ${routine.daysSummary()}"
                                    } else {
                                        if (routine.bluetoothDeviceName.isNotBlank()) {
                                            "Bluetooth: ${routine.bluetoothDeviceName}"
                                        } else {
                                            if (isSwaraIndonesian()) "Pemicu: Semua Bluetooth / Headset" else "Trigger: Any Bluetooth / Headset"
                                        }
                                    },
                                    fontFamily = font,
                                    fontSize = 12.5.sp,
                                    color = pal.textSecondary,
                                )
                            }
                        }
                        AppSwitch(
                            checked = routine.enabled,
                            onCheckedChange = { on -> SwaraRoutineStore.toggle(context, routine.id, on) },
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RoutineChip(routine.playlistHint, pal.cardElevated, pal.textSecondary)
                        RoutineChip("Vol ${routine.volumePercent}%", pal.cardElevated, pal.textSecondary)
                        if (routine.shuffle) RoutineChip("Acak", pal.cardElevated, pal.textSecondary)
                        if (routine.sleepTimerMinutes > 0) {
                            RoutineChip("Tidur ${routine.sleepTimerMinutes}m", pal.cardElevated, pal.textSecondary)
                        }
                        if (routine.trigger == SwaraRoutineTrigger.TIME_SCHEDULE && routine.outputTarget != "AUTO") {
                            val outLbl = when (routine.outputTarget) {
                                "SPEAKER" -> "Speaker"
                                "BLUETOOTH" -> "Bluetooth"
                                "HEADSET" -> "Headset"
                                else -> routine.outputTarget
                            }
                            RoutineChip("Output: $outLbl", pal.cardElevated, pal.textSecondary)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(180.dp))
    }

    editingRoutine?.let { initial ->
        RoutineEditorGlassSheet(
            initial = initial,
            isNew = isCreatingNew,
            onDismiss = { editingRoutine = null },
            onDelete = if (!isCreatingNew) {
                {
                    SwaraRoutineStore.delete(context, initial.id)
                    editingRoutine = null
                    TopToaster.show("Rutinitas dihapus", iconRes = R.drawable.ic_mochy_mark)
                }
            } else null,
            onSave = { updated ->
                SwaraRoutineStore.upsert(context, updated)
                editingRoutine = null
                TopToaster.show("Rutinitas \"${updated.name}\" disimpan", iconRes = R.drawable.ic_mochy_mark)
            },
        )
    }
}

@Composable
private fun RoutineChip(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text = text, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun RoutineEditorGlassSheet(
    initial: SwaraRoutine,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (SwaraRoutine) -> Unit,
) {
    val database = LocalDatabase.current
    val playlists by remember(database) { database.playlists(PlaylistSortType.CREATE_DATE, true) }.collectAsState(initial = emptyList())
    val albums by remember(database) { database.albums(AlbumSortType.CREATE_DATE, true) }.collectAsState(initial = emptyList())

    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var playlistHint by remember(initial.id) { mutableStateOf(initial.playlistHint) }
    var trigger by remember(initial.id) { mutableStateOf(initial.trigger) }
    var hour by remember(initial.id) { mutableIntStateOf(initial.hour) }
    var minute by remember(initial.id) { mutableIntStateOf(initial.minute) }
    var daysMask by remember(initial.id) { mutableIntStateOf(initial.daysMask) }
    var volume by remember(initial.id) { mutableFloatStateOf(initial.volumePercent.toFloat()) }
    var shuffle by remember(initial.id) { mutableStateOf(initial.shuffle) }
    val ctx = LocalContext.current
    val isId = isSwaraIndonesian()
    var sleepMins by remember(initial.id) { mutableIntStateOf(initial.sleepTimerMinutes) }
    var bluetoothDeviceName by remember(initial.id) { mutableStateOf(initial.bluetoothDeviceName) }
    var outputTarget by remember(initial.id) { mutableStateOf(initial.outputTarget) }
    var btScanTick by remember { mutableIntStateOf(0) }
    val btPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) btScanTick++
    }
    val requestBtScan: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val hasPerm = androidx.core.content.ContextCompat.checkSelfPermission(
                ctx,
                android.Manifest.permission.BLUETOOTH_CONNECT,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                btScanTick++
            } else {
                btPermissionLauncher.launch(android.Manifest.permission.BLUETOOTH_CONNECT)
            }
        } else {
            btScanTick++
        }
    }
    androidx.compose.runtime.LaunchedEffect(trigger) {
        if (trigger == SwaraRoutineTrigger.BLUETOOTH_HEADSET) {
            requestBtScan()
        }
    }
    val pairedBtDevices = remember(btScanTick) { queryPairedAndConnectedAudioDevices(ctx) }
    var showTargetPicker by remember { mutableStateOf(false) }

    val font = activeSwaraFontFamily()
    val isLight = SwaraThemeState.isLight

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
    val dialogView = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.SideEffect {
        (dialogView.parent as? DialogWindowProvider)?.window?.setDimAmount(0f)
    }
    MenuSheetSurface(onDismiss = onDismiss, halfDetent = 0.86f, fullDetent = 0.94f) { _ ->
        val close = LocalMenuSheetClose.current
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 22.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                text = if (isNew) "Buat Rutinitas Musik" else "Ubah Rutinitas",
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MenuOnSurface,
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama Rutinitas") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            // Swara v2.7.3: Glass Picker Row for Playlist / Album / Mix Target (replaces manual text field)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Target Pemutaran (Playlist / Album / Mix)",
                    fontFamily = font,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MenuOnSurface.copy(alpha = 0.72f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MenuRowSurface)
                        .border(1.dp, MenuOnSurface.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                        .clickable { showTargetPicker = true }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlistHint.ifBlank { "Mix Harian" },
                            fontFamily = font,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = MenuOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Ketuk untuk memilih Playlist, Album, atau Mix",
                            fontFamily = font,
                            fontSize = 11.5.sp,
                            color = MenuOnSurface.copy(alpha = 0.60f),
                        )
                    }
                    Text(
                        text = "Pilih ›",
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MenuOnSurface.copy(alpha = 0.80f),
                    )
                }
            }

            // Trigger Selector
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SwaraRoutineTrigger.entries.forEach { t ->
                    val sel = trigger == t
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) MenuOnSurface else MenuRowSurface)
                            .clickable { trigger = t }
                            .padding(horizontal = 10.dp, vertical = 11.dp),
                    ) {
                        Text(
                            text = if (t == SwaraRoutineTrigger.TIME_SCHEDULE) "Jadwal Waktu" else "Bluetooth / Headset",
                            fontFamily = font,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                            color = if (sel) (if (isLight) Color.White else Color.Black) else MenuOnSurface,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Swara v2.7.3: Modern Wheel Time Picker + Days Picker (replaces +1 Jam / +15m buttons)
            if (trigger == SwaraRoutineTrigger.TIME_SCHEDULE) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MenuRowSurface)
                        .border(1.dp, MenuOnSurface.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                        .padding(14.dp),
                ) {
                    Text(
                        text = "Waktu Mulai · %02d:%02d".format(hour, minute),
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MenuOnSurface,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        RoutineNumberWheel(
                            range = (0..23).toList(),
                            selected = hour,
                            onSelect = { hour = it },
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = ":",
                            fontFamily = font,
                            fontWeight = FontWeight.Black,
                            fontSize = 26.sp,
                            color = MenuOnSurface,
                            modifier = Modifier.padding(horizontal = 10.dp),
                        )
                        RoutineNumberWheel(
                            range = (0..59).toList(),
                            selected = minute,
                            onSelect = { minute = it },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    // Day-of-week selector pills
                    val dayLabels = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        dayLabels.forEachIndexed { idx, lbl ->
                            val bit = 1 shl idx
                            val active = (daysMask and bit) != 0
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) MenuOnSurface else MenuOnSurface.copy(alpha = 0.08f))
                                    .clickable {
                                        daysMask = if (active) daysMask and bit.inv() else daysMask or bit
                                    }
                                    .padding(vertical = 7.dp),
                            ) {
                                Text(
                                    text = lbl,
                                    fontFamily = font,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (active) (if (isLight) Color.White else Color.Black) else MenuOnSurface.copy(alpha = 0.72f),
                                )
                            }
                        }
                    }

                    // Swara v2.7.6: Target Output Perangkat untuk Jadwal Waktu
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isId) "Target Output Audio" else "Target Audio Output",
                        fontFamily = font,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        color = MenuOnSurface.copy(alpha = 0.78f),
                    )
                    val outputOptions = listOf(
                        "AUTO" to (if (isId) "Otomatis" else "Auto"),
                        "SPEAKER" to "Speaker",
                        "BLUETOOTH" to "Bluetooth",
                        "HEADSET" to "Headset",
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        outputOptions.forEach { (code, lbl) ->
                            val selOut = outputTarget == code
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selOut) MenuOnSurface else MenuOnSurface.copy(alpha = 0.08f))
                                    .clickable { outputTarget = code }
                                    .padding(vertical = 7.dp),
                            ) {
                                Text(
                                    text = lbl,
                                    fontFamily = font,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (selOut) (if (isLight) Color.White else Color.Black) else MenuOnSurface.copy(alpha = 0.78f),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            } else {
                // Swara v2.7.6: Pilih Perangkat Bluetooth Terpasang langsung di tab Bluetooth / Headset
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MenuRowSurface)
                        .border(1.dp, MenuOnSurface.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                        .padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isId) "Pilih Perangkat Bluetooth Terpasang" else "Select Paired Bluetooth Device",
                                fontFamily = font,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MenuOnSurface,
                            )
                            Text(
                                text = if (isId) "Putar otomatis saat TWS, speaker mobil, atau headset ini tersambung." else "Auto-play when this TWS, car stereo, or headset connects.",
                                fontFamily = font,
                                fontSize = 11.5.sp,
                                color = MenuOnSurface.copy(alpha = 0.65f),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MenuOnSurface.copy(alpha = 0.10f))
                                .clickable { requestBtScan() }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = if (isId) "Pindai" else "Scan",
                                fontFamily = font,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = MenuOnSurface,
                            )
                        }
                    }

                    // Option: Any Bluetooth / Headset
                    RoutineTargetRow(
                        title = if (isId) "Semua Perangkat Bluetooth / Headset" else "Any Bluetooth / Headset Device",
                        subtitle = if (isId) "Aktif untuk perangkat audio apa pun yang terhubung" else "Trigger on any connected audio device",
                        selected = bluetoothDeviceName.isBlank(),
                        onClick = { bluetoothDeviceName = "" },
                    )

                    if (pairedBtDevices.isEmpty()) {
                        Text(
                            text = if (isId) "Belum ada perangkat Bluetooth terpasang terdeteksi. Hubungkan TWS/Bluetooth di Pengaturan HP lalu ketuk Pindai." else "No paired Bluetooth devices detected. Pair a device in Android Settings then tap Scan.",
                            fontFamily = font,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = MenuOnSurface.copy(alpha = 0.60f),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    } else {
                        pairedBtDevices.forEach { devName ->
                            RoutineTargetRow(
                                title = devName,
                                subtitle = if (isId) "Perangkat Bluetooth / Audio Terpasang" else "Paired Bluetooth / Audio Device",
                                selected = bluetoothDeviceName == devName,
                                onClick = { bluetoothDeviceName = devName },
                            )
                        }
                    }
                }
            }

            // Volume & Shuffle
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Volume Target", fontFamily = font, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MenuOnSurface)
                    Text("${volume.toInt()}%", fontFamily = font, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = MenuOnSurface)
                }
                Slider(
                    value = volume,
                    onValueChange = { volume = it },
                    valueRange = 10f..100f,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MenuRowSurface)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text("Putar Acak (Shuffle)", fontFamily = font, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MenuOnSurface)
                AppSwitch(checked = shuffle, onCheckedChange = { shuffle = it })
            }

            // Sleep Timer pills
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Pengatur Waktu Tidur", fontFamily = font, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MenuOnSurface.copy(alpha = 0.75f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(0 to "Mati", 15 to "15m", 30 to "30m", 60 to "60m").forEach { (mins, lbl) ->
                        val sel = sleepMins == mins
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (sel) MenuOnSurface else MenuRowSurface)
                                .clickable { sleepMins = mins }
                                .padding(vertical = 9.dp),
                        ) {
                            Text(
                                text = lbl,
                                fontFamily = font,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                color = if (sel) (if (isLight) Color.White else Color.Black) else MenuOnSurface,
                            )
                        }
                    }
                }
            }

            // Action Buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            ) {
                if (onDelete != null) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFEF4444).copy(alpha = 0.16f))
                            .clickable {
                                onDelete()
                                close()
                            }
                            .padding(horizontal = 18.dp, vertical = 13.dp),
                    ) {
                        Text("Hapus", fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFFEF4444))
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MenuOnSurface)
                        .clickable {
                            onSave(
                                initial.copy(
                                    name = name.trim().ifBlank { "Rutinitas Musik" },
                                    playlistHint = playlistHint.trim().ifBlank { "Mix Harian" },
                                    trigger = trigger,
                                    hour = hour,
                                    minute = minute,
                                    daysMask = daysMask,
                                    volumePercent = volume.toInt(),
                                    shuffle = shuffle,
                                    sleepTimerMinutes = sleepMins,
                                    bluetoothDeviceName = if (trigger == SwaraRoutineTrigger.BLUETOOTH_HEADSET) bluetoothDeviceName else "",
                                    outputTarget = if (trigger == SwaraRoutineTrigger.TIME_SCHEDULE) outputTarget else "BLUETOOTH",
                                )
                            )
                            close()
                        }
                        .padding(vertical = 13.dp),
                ) {
                    Text(
                        text = "Simpan Rutinitas",
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = if (isLight) Color.White else Color.Black,
                    )
                }
            }
        }
    }
    }

    if (showTargetPicker) {
        Dialog(
            onDismissRequest = { showTargetPicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
        MenuSheetSurface(onDismiss = { showTargetPicker = false }, halfDetent = 0.68f, fullDetent = 0.88f) { _ ->
            val closePicker = LocalMenuSheetClose.current
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = 6.dp, bottom = 22.dp)
                    .navigationBarsPadding(),
            ) {
                Text(
                    text = "Pilih Playlist, Album, atau Mix",
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MenuOnSurface,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                val quickMixes = listOf(
                    "Mix Harian" to "Campuran personal otomatis setiap hari",
                    "Lagu yang Disukai" to "Daftar lagu favorit yang kamu sukai",
                    "Lanjutkan lagu terakhir" to "Langsung sambung dari posisi terakhir",
                )
                quickMixes.forEach { (title, sub) ->
                    RoutineTargetRow(
                        title = title,
                        subtitle = sub,
                        selected = playlistHint == title,
                        onClick = {
                            playlistHint = title
                            closePicker()
                        },
                    )
                }
                if (playlists.isNotEmpty()) {
                    Text(
                        text = "Playlist Kamu",
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MenuOnSurface.copy(alpha = 0.65f),
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    playlists.forEach { pl ->
                        RoutineTargetRow(
                            title = pl.playlist.name,
                            subtitle = "${pl.songCount} lagu · Playlist",
                            selected = playlistHint == pl.playlist.name,
                            onClick = {
                                playlistHint = pl.playlist.name
                                closePicker()
                            },
                        )
                    }
                }
                if (albums.isNotEmpty()) {
                    Text(
                        text = "Album Tersimpan",
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MenuOnSurface.copy(alpha = 0.65f),
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    albums.take(12).forEach { alb ->
                        RoutineTargetRow(
                            title = alb.album.title,
                            subtitle = "${alb.artists.joinToString { it.name }.ifBlank { "Album" }} · Album",
                            selected = playlistHint == alb.album.title,
                            onClick = {
                                playlistHint = alb.album.title
                                closePicker()
                            },
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun RoutineTargetRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val font = activeSwaraFontFamily()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) MenuOnSurface.copy(alpha = 0.14f) else MenuRowSurface)
            .border(
                width = if (selected) 1.2.dp else 0.8.dp,
                color = if (selected) MenuOnSurface.copy(alpha = 0.45f) else MenuOnSurface.copy(alpha = 0.10f),
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MenuOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                fontFamily = font,
                fontSize = 11.5.sp,
                color = MenuOnSurface.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Text("✓", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MenuOnSurface)
        }
    }
}

@Composable
private fun RoutineNumberWheel(
    range: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val font = activeSwaraFontFamily()
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (selected - 1).coerceAtLeast(0))
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(116.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MenuOnSurface.copy(alpha = 0.06f)),
    ) {
        // Center selection band
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .height(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(MenuOnSurface.copy(alpha = 0.11f)),
        )
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(vertical = 38.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            itemsIndexed(range) { _, num ->
                val isSel = num == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clickable { onSelect(num) },
                ) {
                    Text(
                        text = "%02d".format(num),
                        fontFamily = font,
                        fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Medium,
                        fontSize = if (isSel) 22.sp else 16.sp,
                        color = if (isSel) MenuOnSurface else MenuOnSurface.copy(alpha = 0.45f),
                    )
                }
            }
        }
    }
}
