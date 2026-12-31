// DeviceIntegrationSheet.kt — Swara v2.3.1 Hubungkan Perangkat (LAN P2P CRDT Two-Way Sync)

package com.swara.music.ui.screens.devices

import android.os.Build
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swara.music.constants.AutoDeviceSyncKey
import com.swara.music.link.AskForLocalNetwork
import com.swara.music.link.phone.LiveDevice
import com.swara.music.link.phone.PairedDevice
import com.swara.music.link.phone.SwaraDeviceSyncEngine
import com.swara.music.ui.component.LocalZoomOutOverlayState
import com.swara.music.ui.component.PopupSheetHandle
import com.swara.music.ui.component.PopupSheetState
import com.swara.music.ui.component.sheetHandleRoom
import com.swara.music.ui.haptics.SwaraHaptic
import com.swara.music.ui.haptics.rememberSwaraHaptics
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.ui.theme.rememberSwaraPalette
import com.swara.music.utils.rememberPreference
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val DeviceIntegrationRoute = "device_integration"

fun PopupSheetState.showDeviceIntegration(link: DevicesLink) {
    var sheet: PopupSheetHandle? = null
    sheet = showWithHandle(
        buttonBar = {
            val pal = rememberSwaraPalette()
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(pal.accentBg)
                    .clickable { sheet?.dismiss() }
                    .padding(vertical = 14.dp),
            ) {
                Text(
                    text = "Selesai",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    color = pal.accentText,
                )
            }
        },
    ) {
        HubungkanPerangkatContent(link = link, onTransferComplete = null)
    }
}

@Composable
fun DeviceIntegrationOpener(requests: Int) {
    val sheets = LocalZoomOutOverlayState.current
    val link = rememberDevicesLink()
    LaunchedEffect(requests) {
        if (requests > 0) sheets.showDeviceIntegration(link)
    }
}

/**
 * Layar penuh Hubungkan Perangkat untuk dipakai langsung saat Onboarding Impor Data.
 */
@Composable
fun HubungkanPerangkatSheet(
    onDismiss: () -> Unit,
    onTransferComplete: () -> Unit,
) {
    val pal = rememberSwaraPalette()
    val link = rememberDevicesLink()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Transfer dari Perangkat Lain",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = pal.textPrimary,
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(pal.cardElevated)
                    .border(1.dp, pal.cardBorder, CircleShape)
                    .clickable(onClick = onDismiss),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup",
                    tint = pal.textPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            HubungkanPerangkatContent(link = link, onTransferComplete = onTransferComplete)
        }
    }
}

@Composable
private fun ColumnScope.HubungkanPerangkatContent(
    link: DevicesLink,
    onTransferComplete: (() -> Unit)?,
) {
    val pal = rememberSwaraPalette()
    val sheets = LocalZoomOutOverlayState.current
    val haptics = rememberSwaraHaptics()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val devices by link.host.devices.collectAsState()
    val live by link.host.live.collectAsState()
    val (autoSyncWifi, setAutoSyncWifi) = rememberPreference(AutoDeviceSyncKey, defaultValue = true)

    var syncingNow by remember { mutableStateOf(false) }
    var syncStatusText by remember { mutableStateOf<String?>(null) }
    var showManualIp by remember { mutableStateOf(false) }
    var manualHost by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf("47831") }
    var manualToken by remember { mutableStateOf("") }

    AskForLocalNetwork(onGranted = { link.host.advertiseAgain() })

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        link.host.checkPeersNow()
        while (true) {
            delay(15_000)
            now = System.currentTimeMillis()
        }
    }
    val around = remember(live, now) { link.host.liveDevices(now).associateBy { it.id } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(top = if (onTransferComplete == null) sheetHandleRoom() else 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (onTransferComplete == null) {
            Text(
                text = "Hubungkan Perangkat",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = pal.textPrimary,
            )
        }

        // 1. Kartu Info Perangkat Ini
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(pal.card)
                .border(1.dp, pal.cardBorder, RoundedCornerShape(20.dp))
                .padding(16.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(pal.cardElevated),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Devices,
                    contentDescription = null,
                    tint = pal.textPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".trim(),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp,
                    color = pal.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF10B981)),
                    )
                    Text(
                        text = "Sinkronisasi LAN P2P Aktif · Tanpa Server",
                        fontFamily = InterFontFamily,
                        fontSize = 12.5.sp,
                        color = pal.textSecondary,
                    )
                }
            }
        }

        // 2. Tiga Tombol Aksi Pairing & Transfer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SyncActionTile(
                icon = Icons.Rounded.QrCodeScanner,
                label = "Pindai QR",
                modifier = Modifier.weight(1f),
                onClick = {
                    haptics.play(SwaraHaptic.Select)
                    sheets.showAddDevice(link)
                },
            )
            SyncActionTile(
                icon = Icons.Rounded.Pin,
                label = "QR & PIN",
                modifier = Modifier.weight(1f),
                onClick = {
                    haptics.play(SwaraHaptic.Select)
                    sheets.showPairCode(link, null)
                },
            )
            SyncActionTile(
                icon = Icons.Rounded.Lan,
                label = "IP Manual",
                modifier = Modifier.weight(1f),
                active = showManualIp,
                onClick = {
                    haptics.play(SwaraHaptic.Select)
                    showManualIp = !showManualIp
                },
            )
        }

        // 2b. Form Input IP Manual (Expandable)
        AnimatedVisibility(visible = showManualIp) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(pal.card)
                    .border(1.dp, pal.cardBorder, RoundedCornerShape(18.dp))
                    .padding(14.dp),
            ) {
                Text(
                    text = "Hubungkan via Alamat IP Wi-Fi Lokal",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = pal.textPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    CompactInput(
                        value = manualHost,
                        onValueChange = { manualHost = it },
                        placeholder = "IP (mis. 192.168.1.15)",
                        modifier = Modifier.weight(1.6f),
                    )
                    CompactInput(
                        value = manualPort,
                        onValueChange = { manualPort = it.filter(Char::isDigit).take(5) },
                        placeholder = "Port",
                        modifier = Modifier.weight(0.7f),
                    )
                }
                CompactInput(
                    value = manualToken,
                    onValueChange = { manualToken = it },
                    placeholder = "Token / PIN 6-digit (opsional)",
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(pal.accentBg)
                        .clickable(enabled = !syncingNow && manualHost.isNotBlank()) {
                            haptics.play(SwaraHaptic.Tap)
                            syncingNow = true
                            syncStatusText = "Menghubungkan ke ${manualHost.trim()}..."
                            scope.launch {
                                val res = SwaraDeviceSyncEngine.syncWithPeerEndpoint(
                                    context = context,
                                    host = manualHost.trim(),
                                    port = manualPort.toIntOrNull() ?: 47831,
                                    authToken = manualToken.trim(),
                                )
                                syncingNow = false
                                res.onSuccess { summary ->
                                    syncStatusText = "Berhasil digabung: +${summary.addedLikes} suka · +${summary.addedPlayEvents} riwayat · +${summary.addedArtists} artis"
                                    onTransferComplete?.invoke()
                                }.onFailure { err ->
                                    syncStatusText = "Gagal terhubung: ${err.message ?: "Pastikan kedua perangkat di Wi-Fi yang sama"}"
                                }
                            }
                        }
                        .padding(vertical = 12.dp),
                ) {
                    Text(
                        text = if (syncingNow) "Menyinkronkan..." else "Hubungkan & Gabungkan Data",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = pal.accentText,
                    )
                }
            }
        }

        // 3. Daftar Perangkat Terhubung
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "PERANGKAT TERHUBUNG (${devices.size})",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                letterSpacing = 0.8.sp,
                color = pal.textMuted,
            )
            if (devices.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pal.card)
                        .border(1.dp, pal.cardBorder, RoundedCornerShape(18.dp))
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = pal.textMuted,
                        modifier = Modifier.size(30.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Belum ada perangkat terhubung",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        color = pal.textPrimary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Hubungkan HP, Tablet, Swara TV, atau Windows di Wi-Fi yang sama untuk saling melengkapi lagu disukai, playlist, artis, & riwayat putar.",
                        fontFamily = InterFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = pal.textSecondary,
                    )
                }
            } else {
                devices.forEach { device ->
                    PairedDeviceCard(
                        device = device,
                        live = around[device.id],
                        now = now,
                        onOpen = { sheets.showDeviceSheet(link, device.id) },
                    )
                }
            }
        }

        // 4. Tombol Sinkronkan Sekarang (Two-Way CRDT Merge)
        if (around.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(pal.accentBg)
                    .clickable(enabled = !syncingNow) {
                        haptics.play(SwaraHaptic.ToggleOn)
                        syncingNow = true
                        syncStatusText = "Menyinkronkan data dua arah (CRDT) di Wi-Fi lokal..."
                        scope.launch {
                            var totalLikes = 0
                            var totalPlays = 0
                            var totalArtists = 0
                            var syncedPeers = 0
                            around.values.forEach { peer ->
                                SwaraDeviceSyncEngine.syncWithPeerEndpoint(
                                    context = context,
                                    host = peer.host,
                                    port = peer.port,
                                    authToken = peer.key,
                                ).onSuccess { summary ->
                                    syncedPeers++
                                    totalLikes += summary.addedLikes
                                    totalPlays += summary.addedPlayEvents
                                    totalArtists += summary.addedArtists
                                }
                            }
                            syncingNow = false
                            if (syncedPeers > 0) {
                                syncStatusText = "Sinkronisasi selesai ($syncedPeers perangkat): +$totalLikes suka · +$totalPlays riwayat · +$totalArtists artis"
                                onTransferComplete?.invoke()
                            } else {
                                syncStatusText = "Perangkat tujuan sedang sibuk — pastikan Swara terbuka di Wi-Fi yang sama"
                            }
                        }
                    }
                    .padding(vertical = 14.dp, horizontal = 16.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = null,
                    tint = pal.accentText,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (syncingNow) "Menyinkronkan Data..." else "Sinkronkan Sekarang (${around.size} Online)",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = pal.accentText,
                )
            }
        }

        if (!syncStatusText.isNullOrBlank()) {
            Text(
                text = syncStatusText.orEmpty(),
                fontFamily = InterFontFamily,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = pal.textSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(pal.cardElevated)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }

        // 5. Toggle Auto-Merge di Wi-Fi yang sama
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(pal.card)
                .border(1.dp, pal.cardBorder, RoundedCornerShape(18.dp))
                .clickable {
                    haptics.play(if (!autoSyncWifi) SwaraHaptic.ToggleOn else SwaraHaptic.ToggleOff)
                    setAutoSyncWifi(!autoSyncWifi)
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sinkronkan otomatis di Wi-Fi yang sama",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    color = pal.textPrimary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Saling melengkapi lagu disukai, playlist, artis favorit, dan statistik tanpa duplikat.",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = pal.textSecondary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = autoSyncWifi,
                onCheckedChange = {
                    haptics.play(if (it) SwaraHaptic.ToggleOn else SwaraHaptic.ToggleOff)
                    setAutoSyncWifi(it)
                },
            )
        }
    }
}

@Composable
private fun SyncActionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val pal = rememberSwaraPalette()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) pal.accentBg else pal.card)
            .border(1.dp, if (active) Color.Transparent else pal.cardBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) pal.accentText else pal.textPrimary,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
            color = if (active) pal.accentText else pal.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PairedDeviceCard(
    device: PairedDevice,
    live: LiveDevice?,
    now: Long,
    onOpen: () -> Unit,
) {
    val pal = rememberSwaraPalette()
    val online = live != null
    val subtitle = if (online) {
        "Wi-Fi Sama · Siap Sinkron"
    } else if (device.lastSeenAt > 0L) {
        val rel = DateUtils.getRelativeTimeSpanString(device.lastSeenAt, now, DateUtils.MINUTE_IN_MILLIS)
        "Offline · Terakhir $rel"
    } else {
        "Offline"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(pal.card)
            .border(1.dp, pal.cardBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(pal.cardElevated),
        ) {
            Icon(
                imageVector = Icons.Rounded.Devices,
                contentDescription = null,
                tint = pal.textPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = pal.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (online) Color(0xFF10B981) else pal.textMuted),
                )
                Text(
                    text = subtitle,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = if (online) Color(0xFF059669) else pal.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.MoreHoriz,
            contentDescription = "Kelola",
            tint = pal.textSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun CompactInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val pal = rememberSwaraPalette()
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(pal.cardElevated)
            .border(1.dp, pal.cardBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp),
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                fontFamily = InterFontFamily,
                fontSize = 13.sp,
                color = pal.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = InterFontFamily,
                fontSize = 13.5.sp,
                color = pal.textPrimary,
            ),
            cursorBrush = SolidColor(pal.textPrimary),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

internal fun statusOf(
    device: PairedDevice,
    live: LiveDevice?,
    steering: Boolean,
    now: Long,
): String = when {
    steering -> "Sedang tersambung"
    live != null -> "Wi-Fi sama · Siap sinkron"
    device.lastSeenAt > 0L -> {
        val rel = DateUtils.getRelativeTimeSpanString(
            device.lastSeenAt,
            now,
            DateUtils.MINUTE_IN_MILLIS,
        )
        "Offline · Terakhir $rel"
    }
    else -> "Offline"
}
