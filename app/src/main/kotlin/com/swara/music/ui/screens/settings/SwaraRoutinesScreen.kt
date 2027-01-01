// SwaraRoutinesScreen.kt — Swara v2.7.2 Fitur Baru: Rutinitas Musik (Jadwal & Pemicu Bluetooth/Headset)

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.swara.music.R
import com.swara.music.ui.component.AppSwitch
import com.swara.music.ui.component.SubSettingsScaffold
import com.swara.music.ui.component.TopToaster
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

object SwaraRoutineStore {
    const val PREF_NAME = "swara_routines_v1"
    private const val KEY_LIST = "routines_json"
    private val stateRef: MutableState<List<SwaraRoutine>?> = mutableStateOf(null)

    private fun defaultRoutines(): List<SwaraRoutine> = listOf(
        SwaraRoutine(
            id = "preset_morning",
            name = "Morning Mix",
            playlistHint = "Mix Harian & Lagu Favorit",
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
            playlistHint = "Lagu Santai & Akustik",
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
        // Intro Glass Banner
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
                text = "Atur jadwal putar musik otomatis berdasarkan waktu & hari, atau saat Bluetooth/Headset tersambung, lengkap dengan volume, acak, dan pengatur waktu tidur.",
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
                        .clip(RoundedCornerShape(22.dp))
                        .background(pal.card)
                        .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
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
                                        "Pemicu: Bluetooth / Headset"
                                    },
                                    fontFamily = font,
                                    fontSize = 12.5.sp,
                                    color = pal.textSecondary,
                                )
                            }
                        }
                        AppSwitch(
                            checked = routine.enabled,
                            onCheckedChange = { on ->
                                SwaraRoutineStore.toggle(context, routine.id, on)
                                TopToaster.show(
                                    text = if (on) "Rutinitas \"${routine.name}\" aktif" else "Rutinitas \"${routine.name}\" dimatikan",
                                    iconRes = R.drawable.ic_mochy_mark,
                                )
                            },
                        )
                    }

                    // Chips summary: playlist, volume, shuffle, sleep timer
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
                    }
                }
            }
        }

        Spacer(Modifier.height(180.dp))
    }

    editingRoutine?.let { initial ->
        RoutineEditorDialog(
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
private fun RoutineEditorDialog(
    initial: SwaraRoutine,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (SwaraRoutine) -> Unit,
) {
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var playlistHint by remember(initial.id) { mutableStateOf(initial.playlistHint) }
    var trigger by remember(initial.id) { mutableStateOf(initial.trigger) }
    var hour by remember(initial.id) { mutableIntStateOf(initial.hour) }
    var minute by remember(initial.id) { mutableIntStateOf(initial.minute) }
    var volume by remember(initial.id) { mutableFloatStateOf(initial.volumePercent.toFloat()) }
    var shuffle by remember(initial.id) { mutableStateOf(initial.shuffle) }
    var sleepMins by remember(initial.id) { mutableIntStateOf(initial.sleepTimerMinutes) }
    val pal = rememberSwaraPalette()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = pal.card,
        title = {
            Text(
                text = if (isNew) "Buat Rutinitas Musik" else "Ubah Rutinitas",
                fontWeight = FontWeight.Bold,
                color = pal.textPrimary,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Rutinitas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = playlistHint,
                    onValueChange = { playlistHint = it },
                    label = { Text("Playlist / Mix Target") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SwaraRoutineTrigger.entries.forEach { t ->
                        val sel = trigger == t
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (sel) pal.textPrimary else pal.cardElevated)
                                .clickable { trigger = t }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (t == SwaraRoutineTrigger.TIME_SCHEDULE) "Jadwal Jam" else "Bluetooth",
                                color = if (sel) pal.bg else pal.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                if (trigger == SwaraRoutineTrigger.TIME_SCHEDULE) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Jam Putar: %02d:%02d".format(hour, minute), color = pal.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { hour = (hour + 1) % 24 }) { Text("+1 Jam") }
                            TextButton(onClick = { minute = (minute + 15) % 60 }) { Text("+15m") }
                        }
                    }
                }
                Column {
                    Text("Volume Target: ${volume.toInt()}%", color = pal.textPrimary, fontSize = 12.5.sp)
                    Slider(value = volume, onValueChange = { volume = it }, valueRange = 10f..100f)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Mode Acak (Shuffle)", color = pal.textPrimary, fontSize = 13.sp)
                    AppSwitch(checked = shuffle, onCheckedChange = { shuffle = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Sleep Timer: ${if (sleepMins == 0) "Mati" else "${sleepMins} menit"}", color = pal.textPrimary, fontSize = 13.sp)
                    TextButton(onClick = {
                        val steps = listOf(0, 15, 30, 45, 60)
                        val idx = steps.indexOf(sleepMins)
                        sleepMins = steps[(idx + 1) % steps.size]
                    }) { Text("Ubah") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    initial.copy(
                        name = name.trim().ifBlank { "Rutinitas Musik" },
                        playlistHint = playlistHint.trim().ifBlank { "Mix Harian" },
                        trigger = trigger,
                        hour = hour,
                        minute = minute,
                        volumePercent = volume.toInt(),
                        shuffle = shuffle,
                        sleepTimerMinutes = sleepMins,
                    )
                )
            }) {
                Text("Simpan", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Hapus", color = Color(0xFFEF4444))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Batal")
                }
            }
        },
    )
}
