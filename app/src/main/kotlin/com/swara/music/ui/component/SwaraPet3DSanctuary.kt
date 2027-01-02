package com.swara.music.ui.component

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.Base64
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.ui.theme.SwaraThemeState
import java.io.File
import java.io.FileOutputStream

private class SwaraPetJsBridge(
    private val onPetTappedCb: () -> Unit,
    private val onSnapshotCb: (String) -> Unit,
) {
    @JavascriptInterface
    fun onPetTapped() {
        onPetTappedCb()
    }

    @JavascriptInterface
    fun onSnapshot(dataUrl: String) {
        onSnapshotCb(dataUrl)
    }
}

/**
 * Swara v2.7.7 Realtime 3D WebGL2 PBR Sanctuary Stage.
 * Renders 4 switchable 3D rooms (Ruang Tamu, Taman, Panggung, Kamar Tidur),
 * rigged 3D pets with articulated feet, 360° touch orbit + pinch zoom,
 * high-contrast Liquid Glass action buttons, and real 3D PNG snapshot sharing.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SwaraPet3DWebViewStage(
    profile: SwaraPetProfile,
    isPlaying: Boolean,
    activeRoomIdx: Int,
    onRoomChange: (Int) -> Unit,
    onPetTapped: () -> Unit,
    onFeedClick: () -> Unit,
    onCycleOutfit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val tokens = rememberSwaraGlassTokens()
    val isLight = SwaraThemeState.isLight
    val isId = isSwaraIndonesian()

    val roomKeys = remember { listOf("living", "garden", "stage", "bedroom") }
    val roomLabels = remember(isId) {
        if (isId) listOf("Ruang Tamu", "Taman", "Panggung", "Kamar Tidur")
        else listOf("Living Room", "Garden", "Stage", "Bedroom")
    }
    val safeRoomIdx = activeRoomIdx.coerceIn(0, roomKeys.lastIndex)

    var petMode by remember { mutableStateOf("idle") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageLoaded by remember { mutableStateOf(false) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var show3DShareDialog by remember { mutableStateOf(false) }

    fun evalJs(js: String) {
        webViewRef?.post {
            runCatching { webViewRef?.evaluateJavascript(js, null) }
        }
    }

    val speciesKey = remember(profile.species) {
        when {
            profile.species.name.contains("ECHO", ignoreCase = true) -> "echo"
            profile.species.name.contains("MOCHI", ignoreCase = true) -> "mochio"
            else -> "lumi"
        }
    }

    val outfitIdx = remember(profile.outfit) {
        val n = profile.outfit.name.uppercase()
        when {
            n.contains("HEADPHONE") -> 1
            n.contains("CROWN") || n.contains("MAHKOTA") -> 2
            n.contains("HAT") || n.contains("BEANIE") || n.contains("TOPI") -> 3
            n.contains("GLASS") || n.contains("SHADE") || n.contains("KACA") -> 4
            else -> 0
        }
    }

    LaunchedEffect(pageLoaded, speciesKey, safeRoomIdx, outfitIdx, isPlaying, isLight) {
        if (!pageLoaded) return@LaunchedEffect
        val themeStr = if (isLight) "light" else "dark"
        evalJs(
            "window.SwaraBridge && (" +
                "window.SwaraBridge.setTheme('$themeStr')," +
                "window.SwaraBridge.setRoom('${roomKeys[safeRoomIdx]}')," +
                "window.SwaraBridge.setPet('$speciesKey')," +
                "window.SwaraBridge.setAccessory($outfitIdx)," +
                "window.SwaraBridge.setBeat(${if (isPlaying) "true" else "false"}))"
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewRef?.removeJavascriptInterface("AndroidPetBridge")
                webViewRef?.destroy()
                webViewRef = null
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 3D Viewport Container
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .swaraLiquidGlass(shape = RoundedCornerShape(28.dp), elevated = true),
        ) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(28.dp)),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = true
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        addJavascriptInterface(
                            SwaraPetJsBridge(
                                onPetTappedCb = {
                                    post {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onPetTapped()
                                    }
                                },
                                onSnapshotCb = { dataUrl ->
                                    post {
                                        runCatching {
                                            val b64 = dataUrl.substringAfter("base64,", "")
                                            if (b64.isNotBlank()) {
                                                val bytes = Base64.decode(b64, Base64.DEFAULT)
                                                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                                if (bmp != null) {
                                                    capturedBitmap = bmp
                                                    show3DShareDialog = true
                                                }
                                            }
                                        }
                                    }
                                },
                            ),
                            "AndroidPetBridge",
                        )
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                pageLoaded = true
                            }
                        }
                        loadUrl("file:///android_asset/swara_pet_3d.html")
                        webViewRef = this
                    }
                },
            )

            // Top-left live room + pet chip
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .swaraLiquidGlass(shape = RoundedCornerShape(50), elevated = true)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "${profile.name} • Lv.${profile.level} • ${roomLabels[safeRoomIdx]}",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = tokens.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Right-side 3D Camera Zoom & Reset controls
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp),
            ) {
                SwaraGlassIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Zoom In",
                    size = 36.dp,
                    onClick = { evalJs("window.SwaraBridge && window.SwaraBridge.zoom(-1.2)") },
                )
                SwaraGlassIconButton(
                    icon = Icons.Rounded.Remove,
                    contentDescription = "Zoom Out",
                    size = 36.dp,
                    onClick = { evalJs("window.SwaraBridge && window.SwaraBridge.zoom(1.2)") },
                )
                SwaraGlassIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Reset Kamera",
                    size = 36.dp,
                    onClick = { evalJs("window.SwaraBridge && window.SwaraBridge.resetCamera()") },
                )
            }
        }

        // 4 Switchable 3D Room Tabs (Liquid Glass Pills)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            roomLabels.forEachIndexed { idx, label ->
                val selected = idx == safeRoomIdx
                val inter = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .swaraLiquidPress(inter, pressedScale = 0.94f)
                        .swaraLiquidGlass(
                            shape = RoundedCornerShape(50),
                            elevated = selected,
                            accentTint = if (selected) Color(0xFF6366F1) else null,
                        )
                        .clickable(interactionSource = inter, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            petMode = "idle"
                            onRoomChange(idx)
                            evalJs("window.SwaraBridge && window.SwaraBridge.setRoom('${roomKeys[idx]}')")
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = label,
                        fontFamily = InterFontFamily,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        color = if (selected) (if (isLight) Color(0xFF4338CA) else Color(0xFFA5B4FC)) else tokens.inkPrimary,
                    )
                }
            }
        }

        // 6 High-Contrast Liquid Glass Action Buttons (Guaranteed readable in Light & Dark Mode!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SwaraPetGlassActionButton(
                label = if (isId) "Main" else "Play",
                icon = Icons.Rounded.SportsEsports,
                active = petMode == "play",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    petMode = if (petMode == "play") "idle" else "play"
                    evalJs("window.SwaraBridge && window.SwaraBridge.setMode('$petMode')")
                    onPetTapped()
                },
            )
            SwaraPetGlassActionButton(
                label = if (isId) "Makan" else "Feed",
                icon = Icons.Rounded.Cookie,
                active = false,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    petMode = "idle"
                    evalJs("window.SwaraBridge && window.SwaraBridge.feed()")
                    onFeedClick()
                },
            )
            SwaraPetGlassActionButton(
                label = if (isId) "Tidur" else "Sleep",
                icon = Icons.Rounded.Bedtime,
                active = petMode == "sleep",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    petMode = if (petMode == "sleep") "idle" else "sleep"
                    evalJs("window.SwaraBridge && window.SwaraBridge.setMode('$petMode')")
                },
            )
            SwaraPetGlassActionButton(
                label = if (isId) "Sembunyi" else "Hide",
                icon = Icons.Rounded.VisibilityOff,
                active = petMode == "hide",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    petMode = if (petMode == "hide") "idle" else "hide"
                    evalJs("window.SwaraBridge && window.SwaraBridge.setMode('$petMode')")
                },
            )
            SwaraPetGlassActionButton(
                label = if (isId) "Aksesori" else "Outfit",
                icon = Icons.Rounded.Checkroom,
                active = false,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCycleOutfit()
                },
            )
            SwaraPetGlassActionButton(
                label = if (isId) "Bagikan" else "Share",
                icon = Icons.Rounded.Share,
                active = false,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    evalJs("window.SwaraBridge && window.SwaraBridge.captureSnapshot()")
                },
            )
        }
    }

    if (show3DShareDialog && capturedBitmap != null) {
        SwaraPet3DSnapshotShareDialog(
            bitmap = capturedBitmap!!,
            profile = profile,
            roomName = roomLabels[safeRoomIdx],
            onDismiss = { show3DShareDialog = false },
            onShare = {
                share3DSnapshotCard(context, capturedBitmap!!, profile, roomLabels[safeRoomIdx])
                show3DShareDialog = false
            },
        )
    }
}

@Composable
private fun SwaraPetGlassActionButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
) {
    val tokens = rememberSwaraGlassTokens()
    val inter = remember { MutableInteractionSource() }
    val tint = if (active) Color(0xFF6366F1) else tokens.inkPrimary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .swaraLiquidPress(inter, pressedScale = 0.93f)
            .swaraLiquidGlass(
                shape = RoundedCornerShape(18.dp),
                elevated = true,
                accentTint = if (active) Color(0xFF6366F1) else null,
            )
            .clickable(interactionSource = inter, indication = null, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 10.dp),
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp,
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
private fun SwaraPet3DSnapshotShareDialog(
    bitmap: Bitmap,
    profile: SwaraPetProfile,
    roomName: String,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
) {
    val tokens = rememberSwaraGlassTokens()
    val isId = isSwaraIndonesian()
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .swaraLiquidGlass(shape = RoundedCornerShape(28.dp), elevated = true)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (isId) "Kartu Swara Pet 3D" else "Swara Pet 3D Card",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = tokens.inkPrimary,
                )
                SwaraGlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Tutup",
                    size = 34.dp,
                    onClick = onDismiss,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, tokens.rimTop, RoundedCornerShape(22.dp)),
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = profile.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(10.dp)
                        .swaraLiquidGlass(shape = RoundedCornerShape(16.dp), elevated = true)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "${profile.name} • Lv.${profile.level}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp,
                                color = tokens.inkPrimary,
                            )
                            Text(
                                text = "$roomName • Swara v2.7.7",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                color = tokens.inkSecondary,
                            )
                        }
                        Text(
                            text = "🔥 ${profile.streakDays} Hari",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            color = Color(0xFFF59E0B),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SwaraGlassPillButton(
                    text = if (isId) "Bagikan Kartu 3D" else "Share 3D Card",
                    icon = Icons.Rounded.Share,
                    primary = true,
                    onClick = onShare,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun share3DSnapshotCard(
    context: Context,
    snapshot: Bitmap,
    profile: SwaraPetProfile,
    roomName: String,
) {
    runCatching {
        val outW = 1080
        val outH = 1350
        val card = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(card)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, outW.toFloat(), outH.toFloat(),
                intArrayOf(0xFF0F172A.toInt(), 0xFF1E1B4B.toInt(), 0xFF0B0E17.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), bgPaint)

        // Draw 3D snapshot centered in rounded frame
        val dst = RectF(64f, 110f, outW - 64f, outH - 280f)
        val path = android.graphics.Path().apply { addRoundRect(dst, 48f, 48f, android.graphics.Path.Direction.CW) }
        c.save()
        c.clipPath(path)
        c.drawBitmap(snapshot, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        c.restore()

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 54f
            isFakeBoldText = true
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textSize = 34f
        }
        c.drawText("${profile.name} • Lv.${profile.level}", 84f, outH - 175f, titlePaint)
        c.drawText("$roomName  •  🔥 ${profile.streakDays} Hari  •  Swara", 84f, outH - 115f, subPaint)

        val dir = File(context.cacheDir, "shared_pet").apply { mkdirs() }
        val file = File(dir, "swara_pet_3d_card.png")
        FileOutputStream(file).use { card.compress(Bitmap.CompressFormat.PNG, 95, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "${profile.name} (Lv.${profile.level}) di $roomName — Swara Music")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Kartu Swara Pet 3D"))
    }
}
