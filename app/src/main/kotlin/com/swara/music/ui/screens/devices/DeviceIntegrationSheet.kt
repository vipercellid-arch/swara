// DeviceIntegrationSheet.kt — Swara v2.3.2 Hubungkan Perangkat (100% Sinkronisasi Data P2P LAN)

package com.swara.music.ui.screens.devices

import android.graphics.Bitmap
import android.os.Build
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.swara.music.constants.AutoDeviceSyncKey
import com.swara.music.link.AskForLocalNetwork
import com.swara.music.link.LinkWire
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    BackHandler(onBack = onDismiss)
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
    val syncProgress by SwaraDeviceSyncEngine.progress.collectAsState()
    val (autoSyncWifi, setAutoSyncWifi) = rememberPreference(AutoDeviceSyncKey, defaultValue = true)

    var showQrCard by remember { mutableStateOf(true) }
    var showManualConnect by remember { mutableStateOf(false) }
    var pinCode by remember { mutableStateOf(SwaraDeviceSyncEngine.sessionPin(context)) }
    var localIp by remember { mutableStateOf("") }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var manualHost by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf(LinkWire.PhonePort.toString()) }
    var manualPin by remember { mutableStateOf("") }
    var syncingNow by remember { mutableStateOf(false) }
    var syncStatusText by remember { mutableStateOf<String?>(null) }
    var showQrScanner by remember { mutableStateOf(false) }

    AskForLocalNetwork(onGranted = { link.host.advertiseAgain() })

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        link.host.checkPeersNow()
        localIp = withContext(Dispatchers.IO) { SwaraDeviceSyncEngine.localLanIpv4() }
        while (true) {
            delay(15_000)
            now = System.currentTimeMillis()
        }
    }

    val activePort = remember(link.host.port) {
        if (link.host.port > 0) link.host.port else LinkWire.PhonePort
    }

    LaunchedEffect(pinCode, localIp, activePort) {
        val payload = SwaraDeviceSyncEngine.buildQrPayload(context, activePort)
        qrBitmap = withContext(Dispatchers.Default) { generateSyncQrBitmap(payload, 520) }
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

        // 1. Kartu Info Perangkat Ini (bersih, selaras tema terang & gelap)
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
                            .background(if (localIp.isNotBlank()) Color(0xFF10B981) else pal.textMuted),
                    )
                    Text(
                        text = if (localIp.isNotBlank()) "Wi-Fi Siap · $localIp:$activePort" else "Sambungkan ke Wi-Fi yang sama",
                        fontFamily = InterFontFamily,
                        fontSize = 12.5.sp,
                        color = pal.textSecondary,
                    )
                }
            }
        }

        // 2. Dua Tab Aksi Cepat: QR & PIN Perangkat Ini | Hubungkan via IP & PIN
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SyncActionTile(
                icon = Icons.Rounded.QrCode2,
                label = "Kode QR",
                modifier = Modifier.weight(1f),
                active = showQrCard,
                onClick = {
                    haptics.play(SwaraHaptic.Select)
                    showQrCard = true
                    showManualConnect = false
                },
            )
            SyncActionTile(
                icon = Icons.Rounded.Lan,
                label = "Hubungkan",
                modifier = Modifier.weight(1f),
                active = showManualConnect,
                onClick = {
                    haptics.play(SwaraHaptic.Select)
                    showManualConnect = true
                    showQrCard = false
                },
            )
        }

        // 2a. Kartu QRIS-Style Besar + PIN 6 Digit
        AnimatedVisibility(visible = showQrCard) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(pal.card)
                    .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
                    .padding(18.dp),
            ) {
                Text(
                    text = "Kode QR & PIN Perangkat Ini",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = pal.textPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Masukkan alamat IP & PIN di bawah ini dari perangkat Swara lain pada Wi-Fi yang sama untuk saling melengkapi data.",
                    fontFamily = InterFontFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = pal.textSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))

                // Bingkai QR Putih Bersih ala QRIS
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(216.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White)
                        .border(1.dp, Color(0xFFE2E4EC), RoundedCornerShape(22.dp))
                        .padding(14.dp),
                ) {
                    val bmp = qrBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Kode QR Sinkronisasi Swara",
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // PIN 6 Digit Besar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(pal.cardElevated)
                        .border(1.dp, pal.cardBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = pinCode.chunked(3).joinToString(" "),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp,
                        letterSpacing = 3.sp,
                        color = pal.textPrimary,
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(pal.card)
                            .clickable {
                                haptics.play(SwaraHaptic.Tap)
                                pinCode = SwaraDeviceSyncEngine.regeneratePin(context)
                            },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Acak PIN Baru",
                            tint = pal.textPrimary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        }

        // 2b. Hubungkan via Pindai QR Kamera atau Pilih Perangkat Otomatis di Wi-Fi yang Sama
        AnimatedVisibility(visible = showManualConnect) {
            val discoveredPeers = remember(around) { around.values.sortedBy { it.name.lowercase() } }
            var selectedPeer by remember { mutableStateOf<LiveDevice?>(null) }

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(pal.card)
                    .border(1.dp, pal.cardBorder, RoundedCornerShape(20.dp))
                    .padding(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hubungkan ke Perangkat Swara",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp,
                            color = pal.textPrimary,
                        )
                        Text(
                            text = "Pindai kode QR atau pilih perangkat yang terdeteksi di Wi-Fi yang sama.",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            color = pal.textSecondary,
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(pal.cardElevated)
                            .clickable {
                                haptics.play(SwaraHaptic.Tap)
                                link.host.advertiseAgain()
                                link.host.checkPeersNow()
                            },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Cari Perangkat",
                            tint = pal.textPrimary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }

                // Tombol utama: Pindai QR Kamera langsung
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(pal.accentBg)
                        .clickable(enabled = !syncingNow) {
                            haptics.play(SwaraHaptic.Tap)
                            showQrScanner = true
                        }
                        .padding(vertical = 13.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = pal.accentText,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Pindai Kode QR",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = pal.accentText,
                    )
                }

                // Daftar perangkat otomatis di Wi-Fi yang sama
                Text(
                    text = "PERANGKAT DI WI-FI INI (${discoveredPeers.size})",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp,
                    color = pal.textMuted,
                )

                if (discoveredPeers.isEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(pal.cardElevated)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = null,
                            tint = pal.textMuted,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Mencari perangkat Swara lain di Wi-Fi ini... Pastikan Swara terbuka di HP, Tablet, atau Swara TV tujuan.",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = pal.textSecondary,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        discoveredPeers.forEach { peer ->
                            val isSelected = selectedPeer?.id == peer.id
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) pal.accentBg.copy(alpha = 0.14f) else pal.cardElevated)
                                    .border(
                                        1.dp,
                                        if (isSelected) pal.accentBg else pal.cardBorder,
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable {
                                        haptics.play(SwaraHaptic.Select)
                                        selectedPeer = peer
                                        manualHost = peer.host
                                        manualPort = peer.port.toString()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Devices,
                                    contentDescription = null,
                                    tint = pal.textPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = peer.name,
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = pal.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${peer.host} · Ketuk untuk masukkan PIN",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.5.sp,
                                        color = pal.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                // Input PIN hanya muncul saat perangkat di Wi-Fi dipilih
                AnimatedVisibility(visible = selectedPeer != null) {
                    val target = selectedPeer
                    if (target != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Masukkan PIN 6 digit dari ${target.name}:",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                color = pal.textPrimary,
                            )
                            CompactInput(
                                value = manualPin,
                                onValueChange = { manualPin = it.filter(Char::isDigit).take(6) },
                                placeholder = "PIN 6 digit",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(pal.accentBg)
                                    .clickable(enabled = !syncingNow && manualPin.length == 6) {
                                        haptics.play(SwaraHaptic.Tap)
                                        syncingNow = true
                                        syncStatusText = "Menghubungkan ke ${target.name}..."
                                        scope.launch {
                                            val res = SwaraDeviceSyncEngine.syncWithPeerEndpoint(
                                                context = context,
                                                database = link.database,
                                                host = target.host,
                                                port = target.port,
                                                pinCode = manualPin.trim(),
                                            )
                                            syncingNow = false
                                            res.onSuccess { summary ->
                                                selectedPeer = null
                                                manualPin = ""
                                                link.host.checkPeersNow()
                                                syncStatusText = "Berhasil digabung: +${summary.addedLikes} suka · +${summary.addedPlayEvents} riwayat · +${summary.addedArtists} artis"
                                                onTransferComplete?.invoke()
                                            }.onFailure { err ->
                                                syncStatusText = err.message ?: "PIN salah atau gagal terhubung. Coba lagi."
                                            }
                                        }
                                    }
                                    .padding(vertical = 13.dp),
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
                }
            }
        }

        if (showQrScanner) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { showQrScanner = false },
                properties = androidx.compose.ui.window.DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false,
                ),
            ) {
                com.swara.music.ui.player.share.SwaraUniversalScannerSheet(
                    playerConnection = null,
                    onRawQrScanned = { raw ->
                        val parsed = android.net.Uri.parse(raw.trim())
                        val qrHost = parsed.getQueryParameter("host")
                        val qrPin = parsed.getQueryParameter("pin")
                        val qrPort = parsed.getQueryParameter("port")?.toIntOrNull() ?: LinkWire.PhonePort
                        if (!qrHost.isNullOrBlank() && !qrPin.isNullOrBlank()) {
                            showQrScanner = false
                            manualHost = qrHost
                            manualPort = qrPort.toString()
                            manualPin = qrPin.filter(Char::isDigit).take(6)
                            syncingNow = true
                            syncStatusText = "QR terbaca! Menghubungkan ke $qrHost..."
                            scope.launch {
                                val res = SwaraDeviceSyncEngine.syncWithPeerEndpoint(
                                    context = context,
                                    database = link.database,
                                    host = qrHost,
                                    port = qrPort,
                                    pinCode = manualPin,
                                )
                                syncingNow = false
                                res.onSuccess { summary ->
                                    link.host.checkPeersNow()
                                    syncStatusText = "Terhubung & digabung: +${summary.addedLikes} suka · +${summary.addedPlayEvents} riwayat · +${summary.addedArtists} artis"
                                    onTransferComplete?.invoke()
                                }.onFailure { err ->
                                    syncStatusText = err.message ?: "Gagal terhubung via QR. Pastikan Wi-Fi sama."
                                }
                            }
                            true
                        } else {
                            false
                        }
                    },
                    onDismiss = { showQrScanner = false },
                )
            }
        }

        // 3. Progress Bar Sinkronisasi Live
        AnimatedVisibility(visible = syncProgress.active || syncingNow) {
            val animProgress by animateFloatAsState(
                targetValue = syncProgress.fraction.coerceIn(0.08f, 1f),
                label = "syncProgress",
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(pal.card)
                    .border(1.dp, pal.cardBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = syncProgress.stageLabel.ifBlank { "Menyinkronkan data..." },
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = pal.textPrimary,
                    )
                    Text(
                        text = "${(animProgress * 100).toInt()}%",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        color = pal.textSecondary,
                    )
                }
                LinearProgressIndicator(
                    progress = { animProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = pal.accentBg,
                    trackColor = pal.cardElevated,
                )
            }
        }

        // 4. Daftar Perangkat Terhubung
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
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = pal.textMuted,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Belum ada perangkat tersimpan",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        color = pal.textPrimary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Gunakan QR & PIN di atas pada HP, Tablet, atau Swara TV di Wi-Fi yang sama untuk saling melengkapi lagu disukai, artis favorit, dan riwayat putar.",
                        fontFamily = InterFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = pal.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                devices.forEach { device ->
                    PairedDeviceCard(
                        device = device,
                        live = around[device.id],
                        now = now,
                        onOpen = {
                            sheets.showSyncDeviceManageSheet(
                                link = link,
                                deviceId = device.id,
                                onSyncResult = { msg -> syncStatusText = msg },
                            )
                        },
                    )
                }
            }
        }

        // 5. Tombol Sinkronkan Sekarang (Two-Way DB Merge)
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
                        syncStatusText = "Menyinkronkan data dua arah di Wi-Fi lokal..."
                        scope.launch {
                            var totalLikes = 0
                            var totalPlays = 0
                            var totalArtists = 0
                            var syncedPeers = 0
                            var lastErr: String? = null
                            around.values.forEach { peer ->
                                SwaraDeviceSyncEngine.syncWithPeerEndpoint(
                                    context = context,
                                    database = link.database,
                                    host = peer.host,
                                    port = peer.port,
                                    authToken = peer.key,
                                ).onSuccess { summary ->
                                    syncedPeers++
                                    totalLikes += summary.addedLikes
                                    totalPlays += summary.addedPlayEvents
                                    totalArtists += summary.addedArtists
                                }.onFailure { err ->
                                    lastErr = err.message
                                }
                            }
                            syncingNow = false
                            if (syncedPeers > 0) {
                                syncStatusText = "Sinkronisasi selesai ($syncedPeers perangkat): +$totalLikes suka · +$totalPlays riwayat · +$totalArtists artis"
                                onTransferComplete?.invoke()
                            } else {
                                syncStatusText = lastErr ?: "Pastikan Swara terbuka di perangkat tujuan pada Wi-Fi yang sama"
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
                color = pal.textPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(pal.cardElevated)
                    .border(1.dp, pal.cardBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 11.dp),
            )
        }

        // 6. Toggle Auto-Merge di Wi-Fi yang sama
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
                    text = "Saling melengkapi lagu disukai, artis favorit, dan riwayat putar tanpa duplikat.",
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

/**
 * Sheet kelola perangkat terhubung (100% sinkronisasi data, tanpa kendali jarak jauh).
 */
private fun PopupSheetState.showSyncDeviceManageSheet(
    link: DevicesLink,
    deviceId: String,
    onSyncResult: (String) -> Unit,
) {
    var handle: PopupSheetHandle? = null
    handle = showWithHandle(
        buttonBar = {
            val pal = rememberSwaraPalette()
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(pal.cardElevated)
                    .clickable { handle?.dismiss() }
                    .padding(vertical = 13.dp),
            ) {
                Text(
                    text = "Tutup",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = pal.textPrimary,
                )
            }
        },
    ) {
        val pal = rememberSwaraPalette()
        val devices by link.host.devices.collectAsState()
        val device = devices.firstOrNull { it.id == deviceId }
        val context = LocalContext.current
        val scope = rememberCoroutineScope()

        if (device == null) {
            LaunchedEffect(Unit) { handle?.dismiss() }
            return@showWithHandle
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = sheetHandleRoom(), bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = device.name,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = pal.textPrimary,
            )

            // Toggle izinkan sinkronisasi pustaka
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(pal.card)
                    .border(1.dp, pal.cardBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sinkronisasi Pustaka & Riwayat",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = pal.textPrimary,
                    )
                    Text(
                        text = "Saling melengkapi lagu disukai, artis favorit, dan riwayat putar.",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = pal.textSecondary,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = device.mirrorLibrary,
                    onCheckedChange = { enabled ->
                        link.host.update(device.id) { it.copy(mirrorLibrary = enabled) }
                    },
                )
            }

            // Tombol Sinkronkan dengan Perangkat Ini
            val deviceHost = device.host
            if (!deviceHost.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(pal.accentBg)
                        .clickable {
                            scope.launch {
                                val res = SwaraDeviceSyncEngine.syncWithPeerEndpoint(
                                    context = context,
                                    database = link.database,
                                    host = deviceHost,
                                    port = if (device.port > 0) device.port else LinkWire.PhonePort,
                                    authToken = device.key,
                                )
                                res.onSuccess { s ->
                                    onSyncResult("Tersinkron dengan ${device.name}: +${s.addedLikes} suka · +${s.addedPlayEvents} riwayat · +${s.addedArtists} artis")
                                }.onFailure { err ->
                                    onSyncResult("Gagal sinkron dengan ${device.name}: ${err.message}")
                                }
                                handle?.dismiss()
                            }
                        }
                        .padding(vertical = 13.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        tint = pal.accentText,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Sinkronkan Sekarang",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = pal.accentText,
                    )
                }
            }

            // Tombol Putuskan Perangkat
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFEF4444).copy(alpha = 0.14f))
                    .clickable {
                        link.host.forget(device.id)
                        handle?.dismiss()
                    }
                    .padding(vertical = 12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = Color(0xFFEF4444),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Putuskan Perangkat",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    color = Color(0xFFEF4444),
                )
            }
        }
    }
}

private fun generateSyncQrBitmap(content: String, sizePx: Int): Bitmap? {
    return runCatching {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix[x, y]) 0xFF111114.toInt() else 0xFFFFFFFF.toInt()
            }
        }
        Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }.getOrNull()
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
            .padding(vertical = 13.dp, horizontal = 8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) pal.accentText else pal.textPrimary,
            modifier = Modifier.size(21.dp),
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
    keyboardType: KeyboardType = KeyboardType.Text,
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
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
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
