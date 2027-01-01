// DeviceIntegrationSheet.kt — Swara v2.3.6 Khusus Hubungkan ke Swara TV (Kode 6 Digit dari TV)

package com.swara.music.ui.screens.devices

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sync
import org.json.JSONObject
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swara.music.link.AskForLocalNetwork
import com.swara.music.link.DeviceKind
import com.swara.music.link.LinkPeer
import com.swara.music.link.LinkWire
import com.swara.music.link.discoverPeers
import com.swara.music.link.phone.PairedDevice
import com.swara.music.ui.component.LocalZoomOutOverlayState
import com.swara.music.ui.component.PopupSheetHandle
import com.swara.music.ui.component.PopupSheetState
import com.swara.music.ui.component.sheetHandleRoom
import com.swara.music.ui.haptics.SwaraHaptic
import com.swara.music.ui.haptics.rememberSwaraHaptics
import com.swara.music.ui.theme.activeSwaraFontFamily
import com.swara.music.ui.theme.rememberSwaraPalette
import kotlinx.coroutines.Dispatchers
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
                    fontFamily = activeSwaraFontFamily(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    color = pal.accentText,
                )
            }
        },
    ) {
        HubungkanTvContent(link = link)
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

@Composable
private fun HubungkanTvContent(link: DevicesLink) {
    val context = LocalContext.current
    val pal = rememberSwaraPalette()
    val font = activeSwaraFontFamily()
    val haptics = rememberSwaraHaptics()
    val scope = rememberCoroutineScope()

    val pairedDevices by link.host.devices.collectAsState()
    val liveMap by link.host.live.collectAsState()

    var discoveredTvs by remember { mutableStateOf<List<LinkPeer>>(emptyList()) }
    var scanNonce by remember { mutableIntStateOf(0) }
    var tvCode by remember { mutableStateOf("") }
    var showManualIp by remember { mutableStateOf(false) }
    var manualIp by remember { mutableStateOf("") }

    val attempt = remember(link.host) { PairAttempt(link.host) }

    AskForLocalNetwork(onGranted = { scanNonce++ })

    // Otomatis mencari Swara TV yang sedang membuka layar kode pairing di Wi-Fi yang sama
    LaunchedEffect(scanNonce) {
        discoverPeers(context, LinkWire.PairServiceType).collect { peers ->
            discoveredTvs = peers.filter { it.kind == DeviceKind.Tv || it.kind.isTv }
                .ifEmpty { peers }
        }
    }

    val pairState = attempt.state
    val isWorking = pairState is PairUi.Working

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = sheetHandleRoom() + 4.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header khusus Swara TV
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(pal.cardElevated)
                    .border(1.dp, pal.cardBorder, RoundedCornerShape(14.dp)),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tv,
                    contentDescription = null,
                    tint = pal.textPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Hubungkan ke Swara TV",
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = pal.textPrimary,
                )
                Text(
                    text = "Masukkan kode 6 digit yang tampil di aplikasi Swara TV pada Wi-Fi yang sama.",
                    fontFamily = font,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = pal.textSecondary,
                )
            }
        }

        // Kartu Input Kode 6 Digit TV
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(pal.card)
                .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = if (discoveredTvs.isNotEmpty()) LiveGreen else pal.textSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = when {
                            discoveredTvs.isNotEmpty() -> "${discoveredTvs.size} Swara TV siap dihubungkan"
                            else -> "Mencari Swara TV di Wi-Fi ini..."
                        },
                        fontFamily = font,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = if (discoveredTvs.isNotEmpty()) LiveGreen else pal.textSecondary,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(pal.cardElevated)
                        .clickable {
                            haptics.play(SwaraHaptic.Tap)
                            scanNonce++
                        },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Muat ulang pencarian TV",
                        tint = pal.textPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // Kotak 6 digit kode TV yang elegan dan responsif
            BasicTextField(
                value = tvCode,
                onValueChange = { raw ->
                    val filtered = raw.filter(Char::isDigit).take(6)
                    tvCode = filtered
                    if (attempt.state != PairUi.Idle) attempt.reset()
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                cursorBrush = SolidColor(pal.textPrimary),
                textStyle = TextStyle(
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = pal.textPrimary,
                    textAlign = TextAlign.Center,
                    letterSpacing = 6.sp,
                ),
                decorationBox = { _ ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (idx in 0 until 6) {
                            val ch = tvCode.getOrNull(idx)?.toString() ?: ""
                            val focused = idx == tvCode.length && tvCode.length < 6
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(pal.cardElevated)
                                    .border(
                                        width = if (focused) 1.5.dp else 1.dp,
                                        color = if (focused) pal.textPrimary else pal.cardBorder,
                                        shape = RoundedCornerShape(14.dp),
                                    ),
                            ) {
                                Text(
                                    text = ch.ifEmpty { "•" },
                                    fontFamily = font,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (ch.isEmpty()) 18.sp else 22.sp,
                                    color = if (ch.isEmpty()) pal.textMuted else pal.textPrimary,
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            // Opsi cadangan IP TV manual jika router memblokir mDNS
            Text(
                text = if (showManualIp) "Sembunyikan alamat IP TV manual" else "TV tidak terdeteksi? Masukkan alamat IP TV",
                fontFamily = font,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = pal.textSecondary,
                modifier = Modifier
                    .clickable { showManualIp = !showManualIp }
                    .padding(vertical = 2.dp),
            )

            AnimatedVisibility(visible = showManualIp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(pal.cardElevated)
                        .border(1.dp, pal.cardBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    BasicTextField(
                        value = manualIp,
                        onValueChange = { manualIp = it.trim() },
                        singleLine = true,
                        cursorBrush = SolidColor(pal.textPrimary),
                        textStyle = TextStyle(
                            fontFamily = font,
                            fontSize = 14.sp,
                            color = pal.textPrimary,
                        ),
                        decorationBox = { inner ->
                            if (manualIp.isEmpty()) {
                                Text(
                                    text = "Contoh: 192.168.1.25",
                                    fontFamily = font,
                                    fontSize = 14.sp,
                                    color = pal.textMuted,
                                )
                            }
                            inner()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Pesan status pairing
            val statusText: Pair<String, Color>? = when (pairState) {
                PairUi.Idle -> null
                PairUi.Working -> "Menghubungkan ke Swara TV..." to pal.textSecondary
                PairUi.WrongCode -> "Kode 6 digit tidak cocok. Periksa kembali layar TV." to Color(0xFFE57373)
                PairUi.Full -> "Batas perangkat terhubung di TV penuh." to Color(0xFFE57373)
                PairUi.Outdated -> "Perbarui aplikasi Swara TV ke versi terbaru." to Color(0xFFE57373)
                PairUi.NoneFound -> "Belum ada Swara TV ditemukan di Wi-Fi ini. Pastikan layar kode TV terbuka atau masukkan IP TV." to Color(0xFFE57373)
                PairUi.Failed -> "Gagal terhubung ke Swara TV. Pastikan HP dan TV di Wi-Fi yang sama." to Color(0xFFE57373)
                is PairUi.Done -> "Berhasil terhubung ke ${pairState.name}!" to LiveGreen
            }
            if (statusText != null) {
                Text(
                    text = statusText.first,
                    fontFamily = font,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = statusText.second,
                )
            }

            // Tombol Hubungkan
            val canConnect = tvCode.length == 6 && !isWorking
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (canConnect) pal.accentBg else pal.cardElevated)
                    .border(1.dp, if (canConnect) Color.Transparent else pal.cardBorder, RoundedCornerShape(16.dp))
                    .clickable(enabled = canConnect) {
                        haptics.play(SwaraHaptic.Select)
                        scope.launch {
                            val targets = buildList {
                                addAll(discoveredTvs)
                                val ip = manualIp.trim()
                                if (ip.isNotBlank() && none { it.host == ip }) {
                                    add(LinkPeer(id = "manual-$ip", name = "Swara TV ($ip)", host = ip, port = LinkWire.PairPort, kind = DeviceKind.Tv))
                                }
                            }
                            withContext(Dispatchers.IO) {
                                attempt.pair(targets, tvCode)
                            }
                            if (attempt.state is PairUi.Done) {
                                tvCode = ""
                            }
                        }
                    }
                    .padding(vertical = 13.dp),
            ) {
                if (isWorking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = pal.textPrimary,
                    )
                } else {
                    Text(
                        text = "Hubungkan ke Swara TV",
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (canConnect) pal.accentText else pal.textMuted,
                    )
                }
            }
        }

        // Daftar Swara TV Terhubung
        if (pairedDevices.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SWARA TV TERHUBUNG",
                    fontFamily = font,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                    letterSpacing = 0.8.sp,
                    color = pal.textMuted,
                    modifier = Modifier.padding(start = 4.dp),
                )
                pairedDevices.forEach { dev ->
                    val liveDev = liveMap[dev.id]
                    PairedTvRow(
                        device = dev,
                        isOnline = liveDev != null,
                        onRemoteAction = { action ->
                            val target = liveDev ?: return@PairedTvRow
                            haptics.play(SwaraHaptic.Tap)
                            scope.launch {
                                link.host.tell(target, "/control", JSONObject().put("action", action))
                            }
                        },
                        onRemove = {
                            haptics.play(SwaraHaptic.Tap)
                            link.host.forget(dev.id)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PairedTvRow(
    device: PairedDevice,
    isOnline: Boolean,
    onRemoteAction: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val pal = rememberSwaraPalette()
    val font = activeSwaraFontFamily()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(pal.card)
            .border(1.dp, pal.cardBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(pal.cardElevated),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tv,
                    contentDescription = null,
                    tint = pal.textPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    fontFamily = font,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    color = pal.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isOnline) "Online · Siap dikontrol & sinkron" else "Tersambung · Menunggu TV aktif",
                    fontFamily = font,
                    fontSize = 12.sp,
                    color = if (isOnline) LiveGreen else pal.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(pal.cardElevated)
                    .clickable(onClick = onRemove),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Putuskan sambungan",
                    tint = pal.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Kontrol Remote Langsung untuk Swara TV saat online di Wi-Fi yang sama
        AnimatedVisibility(visible = isOnline) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(
                    Triple("previous", Icons.Rounded.SkipPrevious, "Sebelumnya"),
                    Triple("toggle", Icons.Rounded.PlayArrow, "Putar/Jeda"),
                    Triple("next", Icons.Rounded.SkipNext, "Berikutnya"),
                    Triple("sync", Icons.Rounded.Sync, "Sinkronkan"),
                ).forEach { (action, icon, label) ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (action == "toggle") pal.accentBg else pal.cardElevated)
                            .border(
                                1.dp,
                                if (action == "toggle") Color.Transparent else pal.cardBorder,
                                RoundedCornerShape(12.dp),
                            )
                            .clickable { onRemoteAction(action) },
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (action == "toggle") pal.accentText else pal.textPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
