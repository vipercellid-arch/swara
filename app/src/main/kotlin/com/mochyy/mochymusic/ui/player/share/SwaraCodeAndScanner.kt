package com.mochyy.mochymusic.ui.player.share

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.models.MediaMetadata
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.playback.queues.YouTubeQueue
import com.mochyy.mochymusic.ui.component.SwaraSheetSurface
import com.mochyy.mochymusic.ui.component.TopToaster
import com.music.innertube.models.WatchEndpoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.Executors
import kotlin.math.abs

data class SwaraScannedTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
)

sealed interface SwaraScanTarget {
    data class Track(val track: SwaraScannedTrack) : SwaraScanTarget
    data class JamRoom(val code: String) : SwaraScanTarget
    data class Blend(val code: String) : SwaraScanTarget
    data class Unknown(val raw: String) : SwaraScanTarget
}

object SwaraCodeCodec {
    fun encodeTrackPayload(videoId: String, title: String, artist: String, thumb: String): String {
        val t = URLEncoder.encode(title.take(60), "UTF-8")
        val a = URLEncoder.encode(artist.take(50), "UTF-8")
        val img = URLEncoder.encode(thumb.take(180), "UTF-8")
        return "swara://track/$videoId?t=$t&a=$a&img=$img"
    }

    fun parseScannedText(rawInput: String): SwaraScanTarget {
        val raw = rawInput.trim()
        if (raw.isEmpty()) return SwaraScanTarget.Unknown(raw)

        // 1. Swara Track Code
        if (raw.startsWith("swara://track/", ignoreCase = true) || raw.contains("swaraapp.my.id/track/", ignoreCase = true)) {
            val uri = runCatching { Uri.parse(raw) }.getOrNull()
            val id = uri?.lastPathSegment?.trim().orEmpty()
            if (id.isNotBlank()) {
                val title = uri?.getQueryParameter("t")?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }.orEmpty().ifBlank { "Lagu Swara" }
                val artist = uri?.getQueryParameter("a")?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }.orEmpty()
                val img = uri?.getQueryParameter("img")?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }.orEmpty()
                return SwaraScanTarget.Track(SwaraScannedTrack(id, title, artist, img))
            }
        }

        // 2. YouTube / YouTube Music track link
        if (raw.contains("youtube.com/watch", ignoreCase = true) || raw.contains("youtu.be/", ignoreCase = true)) {
            val uri = runCatching { Uri.parse(raw) }.getOrNull()
            val id = uri?.getQueryParameter("v") ?: uri?.lastPathSegment.orEmpty()
            if (id.length in 6..20) {
                return SwaraScanTarget.Track(SwaraScannedTrack(id, "Lagu dari Tautan", "YouTube Music", "https://i.ytimg.com/vi/$id/hqdefault.jpg"))
            }
        }

        // 3. Dengar Bersama room code
        val jamRegex = Regex("(?:swara://jam/|swaraapp\\.my\\.id/jam/)([A-Z0-9]{6})", RegexOption.IGNORE_CASE)
        jamRegex.find(raw)?.groupValues?.getOrNull(1)?.let { code ->
            return SwaraScanTarget.JamRoom(code.uppercase())
        }

        // 4. Titik Temu Blend code
        val blendRegex = Regex("(?:swara://blend/|swaraapp\\.my\\.id/blend/)([A-Z0-9]{6,10})", RegexOption.IGNORE_CASE)
        blendRegex.find(raw)?.groupValues?.getOrNull(1)?.let { code ->
            return SwaraScanTarget.Blend(code.uppercase())
        }

        // Plain 6-char room code or 8-char blend code
        val clean = raw.uppercase().filter { it.isLetterOrDigit() }
        if (clean.length == 6 && raw.length <= 8) return SwaraScanTarget.JamRoom(clean)
        if (clean.length == 8 && raw.length <= 10) return SwaraScanTarget.Blend(clean)

        return SwaraScanTarget.Unknown(raw)
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512, fg: Int = AndroidColor.BLACK, bg: Int = AndroidColor.WHITE): Bitmap {
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (bitMatrix[x, y]) fg else bg
            }
        }
        bmp.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        return bmp
    }

    fun soundwaveHeights(seed: String, bars: Int = 27): List<Float> {
        var h = seed.hashCode().toLong()
        return List(bars) { idx ->
            h = (h * 1103515245L + 12345L) and 0x7fffffffL
            val edge = when {
                idx == 0 || idx == bars - 1 -> 0.30f
                idx == 1 || idx == bars - 2 -> 0.55f
                idx == bars / 2 -> 0.96f
                else -> 0.25f + ((abs(h.toInt()) % 72) / 100f)
            }
            edge.coerceIn(0.22f, 1f)
        }
    }

    suspend fun renderShareableSwaraCodeCard(
        context: Context,
        song: MediaMetadata,
    ): Bitmap = withContext(Dispatchers.IO) {
        val w = 1080
        val h = 1480
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(0xFF15151B.toInt(), 0xFF0A0A0E.toInt(), 0xFF1A1424.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 56f, 56f, bgPaint)

        // Cover art
        val coverSize = 840
        val coverLeft = (w - coverSize) / 2f
        val coverTop = 96f
        val coverBmp = runCatching {
            val url = song.thumbnailUrl.orEmpty()
            if (url.isNotBlank()) {
                URL(url).openStream().use { BitmapFactory.decodeStream(it) }
            } else null
        }.getOrNull()

        val coverRect = RectF(coverLeft, coverTop, coverLeft + coverSize, coverTop + coverSize)
        if (coverBmp != null) {
            val scaled = Bitmap.createScaledBitmap(coverBmp, coverSize, coverSize, true)
            val clipPath = android.graphics.Path().apply { addRoundRect(coverRect, 40f, 40f, android.graphics.Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(scaled, coverLeft, coverTop, Paint(Paint.ANTI_ALIAS_FLAG))
            canvas.restore()
        } else {
            val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF23232C.toInt() }
            canvas.drawRoundRect(coverRect, 40f, 40f, placeholderPaint)
        }

        // Title & artist
        val artistText = song.artists.joinToString(", ") { it.name }.ifBlank { "Swara Music" }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB4B4C2.toInt()
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val titleClip = if (song.title.length > 28) song.title.take(27) + "…" else song.title
        val artistClip = if (artistText.length > 36) artistText.take(35) + "…" else artistText
        canvas.drawText(titleClip, coverLeft, coverTop + coverSize + 82f, titlePaint)
        canvas.drawText(artistClip, coverLeft, coverTop + coverSize + 134f, artistPaint)

        // Swara Code strip (white rounded pill with soundwave barcode + scannable QR)
        val stripTop = coverTop + coverSize + 176f
        val stripH = 264f
        val stripRect = RectF(coverLeft, stripTop, coverLeft + coverSize, stripTop + stripH)
        val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
        canvas.drawRoundRect(stripRect, 36f, 36f, stripPaint)

        // QR inside right side of white strip
        val payload = encodeTrackPayload(song.id, song.title, artistText, song.thumbnailUrl.orEmpty())
        val qrSize = 216
        val qrBmp = generateQrBitmap(payload, qrSize, AndroidColor.BLACK, AndroidColor.WHITE)
        val qrLeft = stripRect.right - qrSize - 24f
        val qrTop = stripTop + (stripH - qrSize) / 2f
        canvas.drawBitmap(qrBmp, qrLeft, qrTop, Paint(Paint.ANTI_ALIAS_FLAG))

        // Soundwave barcode bars on left side of white strip
        val bars = soundwaveHeights(song.id, 25)
        val waveLeft = stripRect.left + 38f
        val waveRight = qrLeft - 30f
        val barAreaW = (waveRight - waveLeft).coerceAtLeast(180f)
        val step = barAreaW / bars.size
        val barW = (step * 0.56f).coerceIn(8f, 16f)
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.BLACK }
        val centerY = stripTop + stripH * 0.44f
        val maxBarH = 126f
        bars.forEachIndexed { idx, frac ->
            val bh = maxBarH * frac
            val x = waveLeft + idx * step
            canvas.drawRoundRect(
                RectF(x, centerY - bh / 2f, x + barW, centerY + bh / 2f),
                barW / 2f,
                barW / 2f,
                barPaint,
            )
        }

        // Swara Code caption under soundwave
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1F1F26.toInt()
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText("SWARA CODE  •  SCAN DI SWARA", waveLeft, stripTop + stripH - 32f, labelPaint)

        bmp
    }

    fun decodeBitmapQr(bitmap: Bitmap): String? {
        return runCatching {
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val source = RGBLuminanceSource(w, h, pixels)
            val binary = BinaryBitmap(HybridBinarizer(source))
            MultiFormatReader().decode(binary).text
        }.getOrNull()
    }
}

@Composable
fun SwaraCodeShareSheet(
    song: MediaMetadata,
    onDismiss: () -> Unit,
) {
    SwaraSheetSurface(
        title = "Swara Code",
        subtitle = "Bagikan kode lagu agar teman tinggal scan dan langsung putar",
        onDismiss = onDismiss,
    ) {
        SwaraCodeShareContent(song = song, onDone = onDismiss)
    }
}

@Composable
fun SwaraCodeShareContent(
    song: MediaMetadata,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val artistText = remember(song) { song.artists.joinToString(", ") { it.name }.ifBlank { "Swara Music" } }
    val payload = remember(song) {
        SwaraCodeCodec.encodeTrackPayload(song.id, song.title, artistText, song.thumbnailUrl.orEmpty())
    }
    val qrBitmap = remember(payload) { SwaraCodeCodec.generateQrBitmap(payload, 360) }
    val waveBars = remember(song.id) { SwaraCodeCodec.soundwaveHeights(song.id, 25) }
    var busy by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Live Preview Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF15151B))
                    .border(1.dp, Color(0xFF282834), RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AsyncImage(
                        model = song.thumbnailUrl,
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF24242E)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = artistText,
                            color = Color(0xFFA0A0AE),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // White Swara Code Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                        ) {
                            val step = size.width / waveBars.size
                            val barW = (step * 0.58f).coerceIn(3f, 7f)
                            val cy = size.height / 2f
                            waveBars.forEachIndexed { idx, f ->
                                val bh = size.height * f
                                drawRoundRect(
                                    color = Color.Black,
                                    topLeft = Offset(idx * step, cy - bh / 2f),
                                    size = Size(barW, bh),
                                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                                )
                            }
                        }
                        Text(
                            text = "SWARA CODE",
                            color = Color(0xFF1F1F26),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                        )
                    }
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Swara QR Code",
                        modifier = Modifier
                            .size(86.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF202028))
                        .clickable(enabled = !busy) {
                            busy = true
                            scope.launch {
                                val ok = saveSwaraCodeToGallery(context, song)
                                busy = false
                                TopToaster.show(
                                    text = if (ok) "Swara Code disimpan ke Galeri" else "Gagal menyimpan gambar",
                                    iconRes = R.drawable.ic_mochy_mark,
                                )
                            }
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Simpan", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .clickable(enabled = !busy) {
                            busy = true
                            scope.launch {
                                shareSwaraCodeImage(context, song)
                                busy = false
                            }
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (busy) "Menyiapkan..." else "Bagikan Gambar",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

private suspend fun saveSwaraCodeToGallery(context: Context, song: MediaMetadata): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val bmp = SwaraCodeCodec.renderShareableSwaraCodeCard(context, song)
        val safeTitle = song.title.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').take(28).ifBlank { "Track" }
        val fileName = "Swara_Code_${safeTitle}_${System.currentTimeMillis() % 10000}.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Swara")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            true
        } else {
            val dir = File(context.cacheDir, "swara_share").apply { mkdirs() }
            val file = File(dir, fileName)
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            true
        }
    }.getOrDefault(false)
}

private suspend fun shareSwaraCodeImage(context: Context, song: MediaMetadata) {
    val file = withContext(Dispatchers.IO) {
        val bmp = SwaraCodeCodec.renderShareableSwaraCodeCard(context, song)
        val safeTitle = song.title.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').take(28).ifBlank { "Track" }
        val dir = File(context.cacheDir, "swara_share").apply { mkdirs() }
        val outFile = File(dir, "Swara_Code_${safeTitle}.png")
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        outFile
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "Putar ${song.title} di Swara — scan Swara Code ini!")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Bagikan Swara Code"))
}

@Composable
fun SwaraUniversalScannerSheet(
    playerConnection: PlayerConnection?,
    onRoomCodeScanned: (String) -> Unit = {},
    onBlendCodeScanned: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCamPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCamPermission = granted
    }
    LaunchedEffect(Unit) {
        if (!hasCamPermission) permLauncher.launch(Manifest.permission.CAMERA)
    }

    var scannedTrack by remember { mutableStateOf<SwaraScannedTrack?>(null) }
    var lastHandledRaw by remember { mutableStateOf("") }

    fun handleRawResult(raw: String) {
        if (raw.isBlank() || raw == lastHandledRaw) return
        lastHandledRaw = raw
        when (val target = SwaraCodeCodec.parseScannedText(raw)) {
            is SwaraScanTarget.Track -> {
                scannedTrack = target.track
            }
            is SwaraScanTarget.JamRoom -> {
                TopToaster.show(text = "Membuka Ruang ${target.code}", iconRes = R.drawable.ic_mochy_mark)
                onRoomCodeScanned(target.code)
                onDismiss()
            }
            is SwaraScanTarget.Blend -> {
                TopToaster.show(text = "Membuka Titik Temu ${target.code}", iconRes = R.drawable.ic_mochy_mark)
                onBlendCodeScanned(target.code)
                onDismiss()
            }
            is SwaraScanTarget.Unknown -> {
                TopToaster.show(text = "Kode tidak dikenali: ${target.raw.take(36)}", iconRes = R.drawable.ic_mochy_mark)
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bmp = BitmapFactory.decodeStream(stream)
                        if (bmp != null) SwaraCodeCodec.decodeBitmapQr(bmp) else null
                    }
                }.getOrNull()
            }
            if (!decoded.isNullOrBlank()) {
                handleRawResult(decoded)
            } else {
                TopToaster.show(text = "Tidak ada Swara Code / QR ditemukan pada gambar", iconRes = R.drawable.ic_mochy_mark)
            }
        }
    }

    SwaraSheetSurface(
        title = "Pindai Swara Code & QR",
        subtitle = "Arahkan kamera ke Swara Code lagu, QR Dengar Bersama, atau QR Titik Temu",
        onDismiss = onDismiss,
        allowExpandFullScreen = true,
    ) {
        if (scannedTrack != null) {
            val tr = scannedTrack!!
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF16161C))
                    .border(1.dp, Color(0xFF2B2B36), RoundedCornerShape(22.dp))
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AsyncImage(
                    model = tr.thumbnailUrl.ifBlank { "https://i.ytimg.com/vi/${tr.videoId}/hqdefault.jpg" },
                    contentDescription = tr.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(160.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF23232C)),
                )
                Text(
                    text = tr.title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (tr.artist.isNotBlank()) {
                    Text(
                        text = tr.artist,
                        color = Color(0xFFA0A0AE),
                        fontSize = 13.5.sp,
                        textAlign = TextAlign.Center,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF24242E))
                            .clickable {
                                scannedTrack = null
                                lastHandledRaw = ""
                            }
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Pindai Lagi", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .clickable {
                                playerConnection?.playQueue(YouTubeQueue(WatchEndpoint(videoId = tr.videoId)))
                                TopToaster.show(text = "Memutar ${tr.title}", iconRes = R.drawable.ic_mochy_mark)
                                onDismiss()
                            }
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Putar Sekarang", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF0A0A0D)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (hasCamPermission) {
                        val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
                        DisposableEffect(Unit) {
                            onDispose { cameraExecutor.shutdown() }
                        }
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    val cameraProvider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.setSurfaceProvider(previewView.surfaceProvider)
                                    }
                                    val reader = MultiFormatReader()
                                    val analyzer = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                    analyzer.setAnalyzer(cameraExecutor) { imageProxy ->
                                        try {
                                            val plane = imageProxy.planes.firstOrNull()
                                            if (plane != null) {
                                                val buffer = plane.buffer
                                                val data = ByteArray(buffer.remaining())
                                                buffer.get(data)
                                                val source = PlanarYUVLuminanceSource(
                                                    data,
                                                    imageProxy.width,
                                                    imageProxy.height,
                                                    0,
                                                    0,
                                                    imageProxy.width,
                                                    imageProxy.height,
                                                    false,
                                                )
                                                val binary = BinaryBitmap(HybridBinarizer(source))
                                                val res = runCatching { reader.decodeWithState(binary) }.getOrNull()
                                                reader.reset()
                                                if (res != null && !res.text.isNullOrBlank()) {
                                                    val text = res.text
                                                    previewView.post { handleRawResult(text) }
                                                }
                                            }
                                        } finally {
                                            imageProxy.close()
                                        }
                                    }
                                    runCatching {
                                        cameraProvider.unbindAll()
                                        cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            analyzer,
                                        )
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                        // Viewfinder Corner Overlay
                        Canvas(modifier = Modifier.fillMaxSize().padding(38.dp)) {
                            val stroke = Stroke(width = 3.5.dp.toPx())
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.85f),
                                cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                                style = stroke,
                            )
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Text("Izin kamera diperlukan untuk memindai kode", color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .clickable { permLauncher.launch(Manifest.permission.CAMERA) }
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                            ) {
                                Text("Izinkan Kamera", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            }
                        }
                    }
                }

                // Gallery Scan Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1E1E26))
                        .clickable { galleryLauncher.launch("image/*") }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Pilih Gambar Swara Code / QR dari Galeri",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}
