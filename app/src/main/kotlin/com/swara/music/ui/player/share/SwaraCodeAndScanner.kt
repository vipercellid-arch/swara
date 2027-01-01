package com.swara.music.ui.player.share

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.EncodeHintType
import com.google.zxing.DecodeHintType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.blur
import com.swara.music.R
import com.swara.music.models.MediaMetadata
import com.swara.music.playback.PlayerConnection
import com.swara.music.playback.queues.YouTubeQueue
import com.swara.music.ui.component.SwaraSheetSurface
import com.swara.music.ui.component.TopToaster
import com.music.innertube.YouTube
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
import kotlin.math.roundToInt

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

/**
 * Swara Code v2 — Pure Soundwave Barcode Codec (Spotify-Code style, zero QR box, zero caption text).
 * Encodes an 11-char YouTube videoId (66 bits) into 29 discrete 8-level vertical bars:
 *   [3 sync bars: 0, 7, 3] + [22 payload bars (66 bits)] + [2 checksum bars (6 bits)] + [2 end sync bars: 7, 0]
 * Also retains QR generation/decoding for Dengar Bersama & Blend invitations.
 */
object SwaraCodeCodec {
    private const val YT_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    private const val TOTAL_BARS = 29

    fun encodeVideoIdToLevels(videoId: String): IntArray {
        val padded = videoId.take(11).padEnd(11, '_')
        val bits = IntArray(66)
        for (i in 0 until 11) {
            val v = YT_ALPHABET.indexOf(padded[i]).coerceAtLeast(0)
            for (b in 0 until 6) {
                bits[i * 6 + b] = (v shr (5 - b)) and 1
            }
        }
        val payload = IntArray(22) { idx ->
            (bits[idx * 3] shl 2) or (bits[idx * 3 + 1] shl 1) or bits[idx * 3 + 2]
        }
        var cs1 = 0
        var cs2 = 0
        for (i in payload.indices) {
            cs1 = (cs1 + payload[i] * (i + 1)) and 7
            cs2 = (cs2 xor payload[i]) and 7
        }
        val levels = IntArray(TOTAL_BARS)
        levels[0] = 0
        levels[1] = 7
        levels[2] = 3
        for (i in 0 until 22) levels[3 + i] = payload[i]
        levels[25] = cs1
        levels[26] = cs2
        levels[27] = 7
        levels[28] = 0
        return levels
    }

    fun decodeLevelsToVideoId(levels: IntArray): String? {
        if (levels.size != TOTAL_BARS) return null
        if (levels[0] > 1 || levels[1] < 6 || levels[27] < 6 || levels[28] > 1) return null
        val payload = IntArray(22) { levels[3 + it].coerceIn(0, 7) }
        var cs1 = 0
        var cs2 = 0
        for (i in payload.indices) {
            cs1 = (cs1 + payload[i] * (i + 1)) and 7
            cs2 = (cs2 xor payload[i]) and 7
        }
        if (cs1 != levels[25] || cs2 != levels[26]) return null
        val bits = IntArray(66)
        for (i in 0 until 22) {
            val v = payload[i]
            bits[i * 3] = (v shr 2) and 1
            bits[i * 3 + 1] = (v shr 1) and 1
            bits[i * 3 + 2] = v and 1
        }
        val sb = StringBuilder(11)
        for (i in 0 until 11) {
            var v = 0
            for (b in 0 until 6) v = (v shl 1) or bits[i * 6 + b]
            sb.append(YT_ALPHABET[v and 63])
        }
        return sb.toString()
    }

    fun levelToFraction(level: Int): Float = 0.22f + (level.coerceIn(0, 7) / 7f) * 0.76f

    fun soundwaveHeights(videoId: String): List<Float> =
        encodeVideoIdToLevels(videoId).map { levelToFraction(it) }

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
                    .ifBlank { "https://i.ytimg.com/vi/$id/hqdefault.jpg" }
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

        // 3. Dengar Bersama room code (6 chars)
        val jamRegex = Regex("(?:swara://jam/|swaraapp\\.my\\.id/jam/)([A-Z0-9]{6})(?:$|[^A-Z0-9])", RegexOption.IGNORE_CASE)
        jamRegex.find(raw)?.groupValues?.getOrNull(1)?.let { code ->
            return SwaraScanTarget.JamRoom(code.uppercase())
        }

        // 4. Blend code (8 chars)
        val blendRegex = Regex("(?:swara://blend/|swaraapp\\.my\\.id/(?:blend|jam)/)([A-Z0-9]{8})(?:$|[^A-Z0-9])", RegexOption.IGNORE_CASE)
        blendRegex.find(raw)?.groupValues?.getOrNull(1)?.let { code ->
            return SwaraScanTarget.Blend(code.uppercase())
        }

        val clean = raw.uppercase().filter { it.isLetterOrDigit() }
        if (clean.length == 6 && raw.length <= 8) return SwaraScanTarget.JamRoom(clean)
        if (clean.length == 8 && raw.length <= 10) return SwaraScanTarget.Blend(clean)

        return SwaraScanTarget.Unknown(raw)
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512, fg: Int = AndroidColor.BLACK, bg: Int = AndroidColor.WHITE): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
            EncodeHintType.MARGIN to 2,
        )
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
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

    /**
     * Robust Swara Code v3 Soundwave Decoder:
     * Adaptive luminance + component width filter (skips Swara logo circle) + sliding 29-bar window
     * with 1-bar fuzzy error tolerance verified by dual 6-bit checksums.
     */
    fun decodeSwaraWaveBarcode(bitmap: Bitmap): String? {
        fun tryDecodeRegion(src: Bitmap): String? {
            val maxDim = 1080
            val scale = if (src.width > maxDim || src.height > maxDim) {
                maxDim.toFloat() / maxOf(src.width, src.height)
            } else 1f
            val w = (src.width * scale).roundToInt().coerceAtLeast(100)
            val h = (src.height * scale).roundToInt().coerceAtLeast(60)
            val bmp = if (scale < 1f) Bitmap.createScaledBitmap(src, w, h, true) else src
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)

            fun lum(c: Int): Int {
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                return (r * 30 + g * 59 + b * 11) / 100
            }

            // Collect all candidate bright horizontal strips (white pill background)
            val rowBright = IntArray(h)
            for (y in 0 until h) {
                var bright = 0
                val off = y * w
                for (x in 0 until w step 2) {
                    if (lum(pixels[off + x]) > 175) bright++
                }
                rowBright[y] = bright * 2
            }

            val bands = mutableListOf<Pair<Int, Int>>()
            var curStart = -1
            for (y in 0 until h) {
                if (rowBright[y] > w * 0.35) {
                    if (curStart < 0) curStart = y
                } else if (curStart >= 0) {
                    val len = y - curStart
                    if (len >= 24 && len <= h * 0.65) bands.add(curStart to (y - 1))
                    curStart = -1
                }
            }
            if (curStart >= 0) {
                val len = h - curStart
                if (len >= 24 && len <= h * 0.65) bands.add(curStart to (h - 1))
            }

            // Try bands from bottom up (Swara Code strip is placed at bottom of card)
            for ((bStart, bEnd) in bands.asReversed()) {
                val bandH = bEnd - bStart + 1
                val midY = (bStart + bEnd) / 2
                var leftX = 0
                while (leftX < w && lum(pixels[midY * w + leftX]) < 155) leftX++
                var rightX = w - 1
                while (rightX > leftX && lum(pixels[midY * w + rightX]) < 155) rightX--
                if (rightX - leftX < 80) continue

                // Adaptive threshold inside this strip
                var minL = 255
                var maxL = 0
                for (y in (bStart + 2)..(bEnd - 2) step 2) {
                    val off = y * w
                    for (x in leftX..rightX step 3) {
                        val l = lum(pixels[off + x])
                        if (l < minL) minL = l
                        if (l > maxL) maxL = l
                    }
                }
                if (maxL - minL < 60) continue
                val thresh = (minL + maxL) / 2

                val colH = IntArray(rightX - leftX + 1)
                for (x in leftX..rightX) {
                    var topD = -1
                    var botD = -1
                    for (y in (bStart + 2)..(bEnd - 2)) {
                        if (lum(pixels[y * w + x]) < thresh) {
                            if (topD < 0) topD = y
                            botD = y
                        }
                    }
                    colH[x - leftX] = if (topD >= 0) (botD - topD + 1) else 0
                }

                // Extract vertical bar components (filter out wide logo circle on the left)
                val comps = mutableListOf<Triple<Int, Int, Int>>() // start, width, height
                var cStart = -1
                var cMax = 0
                for (i in colH.indices) {
                    if (colH[i] >= bandH * 0.08f) {
                        if (cStart < 0) {
                            cStart = i
                            cMax = colH[i]
                        } else if (colH[i] > cMax) {
                            cMax = colH[i]
                        }
                    } else if (cStart >= 0) {
                        val cw = i - cStart
                        if (cw >= 2 && cw <= bandH * 0.28f) {
                            comps.add(Triple(cStart, cw, cMax))
                        }
                        cStart = -1
                        cMax = 0
                    }
                }
                if (cStart >= 0) {
                    val cw = colH.size - cStart
                    if (cw >= 2 && cw <= bandH * 0.28f) comps.add(Triple(cStart, cw, cMax))
                }

                if (comps.size < TOTAL_BARS) continue

                // Sliding 29-bar window check
                for (offset in (comps.size - TOTAL_BARS) downTo 0) {
                    val bars = comps.subList(offset, offset + TOTAL_BARS)
                    val minH = (bars[0].third + bars[TOTAL_BARS - 1].third) / 2f
                    val maxH = (bars[1].third + bars[TOTAL_BARS - 2].third) / 2f
                    if (maxH <= minH + 4f) continue

                    val levels = IntArray(TOTAL_BARS) { idx ->
                        val norm = ((bars[idx].third - minH) / (maxH - minH)).coerceIn(0f, 1f)
                        (norm * 7f).roundToInt().coerceIn(0, 7)
                    }
                    decodeLevelsToVideoId(levels)?.let { return "swara://track/$it" }

                    // 1-bar fuzzy correction (+/-1 level) for JPEG-compressed gallery screenshots
                    for (idx in 3 until 27) {
                        val orig = levels[idx]
                        for (delta in intArrayOf(-1, 1)) {
                            val cand = orig + delta
                            if (cand in 0..7) {
                                levels[idx] = cand
                                decodeLevelsToVideoId(levels)?.let { return "swara://track/$it" }
                            }
                        }
                        levels[idx] = orig
                    }
                }
            }
            return null
        }

        return runCatching {
            tryDecodeRegion(bitmap)?.let { return@runCatching it }
            // Also try bottom 35% crop (exact location of Swara Code strip in shared cards)
            if (bitmap.height > 200) {
                val cropY = (bitmap.height * 0.62f).toInt().coerceIn(0, bitmap.height - 60)
                val cropped = Bitmap.createBitmap(bitmap, 0, cropY, bitmap.width, bitmap.height - cropY)
                tryDecodeRegion(cropped)?.let { return@runCatching it }
            }
            null
        }.getOrNull()
    }

    private fun extractCoverTintColor(bmp: Bitmap?): Int {
        if (bmp == null) return 0xFF2B2240.toInt()
        return runCatching {
            val small = Bitmap.createScaledBitmap(bmp, 16, 16, true)
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0L
            for (y in 0 until small.height) {
                for (x in 0 until small.width) {
                    val p = small.getPixel(x, y)
                    rSum += AndroidColor.red(p)
                    gSum += AndroidColor.green(p)
                    bSum += AndroidColor.blue(p)
                    count++
                }
            }
            if (count == 0L) 0xFF2B2240.toInt()
            else AndroidColor.rgb((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt())
        }.getOrDefault(0xFF2B2240.toInt())
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val r = (AndroidColor.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (AndroidColor.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (AndroidColor.blue(color) * factor).toInt().coerceIn(0, 255)
        return AndroidColor.rgb(r, g, b)
    }

    private fun tryDecodeQr(bitmap: Bitmap): String? {
        return runCatching {
            val w = bitmap.width
            val h = bitmap.height
            if (w <= 0 || h <= 0) return@runCatching null
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val source = RGBLuminanceSource(w, h, pixels)
            val binary = BinaryBitmap(HybridBinarizer(source))
            val hints = mapOf(DecodeHintType.TRY_HARDER to true)
            MultiFormatReader().decode(binary, hints).text
        }.getOrNull()
    }

    fun decodeBitmapAny(bitmap: Bitmap): String? {
        return tryDecodeQr(bitmap) ?: decodeSwaraWaveBarcode(bitmap)
    }

}

@Composable
fun SwaraUniversalScannerSheet(
    playerConnection: PlayerConnection?,
    onRoomCodeScanned: (String) -> Unit = {},
    onBlendCodeScanned: (String) -> Unit = {},
    onRawQrScanned: ((String) -> Boolean)? = null,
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
        if (onRawQrScanned?.invoke(raw) == true) return
        when (val target = SwaraCodeCodec.parseScannedText(raw)) {
            is SwaraScanTarget.Track -> {
                scannedTrack = target.track
                if (target.track.title == "Lagu Swara" || target.track.artist.isBlank()) {
                    scope.launch {
                        val resolved = withContext(Dispatchers.IO) {
                            runCatching {
                                YouTube.next(WatchEndpoint(videoId = target.track.videoId)).getOrNull()?.items?.firstOrNull()
                            }.getOrNull()
                        }
                        if (resolved != null) {
                            scannedTrack = target.track.copy(
                                title = resolved.title,
                                artist = resolved.artists.joinToString(", ") { it.name },
                                thumbnailUrl = resolved.thumbnail.ifBlank { target.track.thumbnailUrl },
                            )
                        }
                    }
                }
            }
            is SwaraScanTarget.JamRoom -> {
                TopToaster.show(text = "Membuka Ruang ${target.code}", iconRes = R.drawable.ic_mochy_mark)
                onRoomCodeScanned(target.code)
                onDismiss()
            }
            is SwaraScanTarget.Blend -> {
                TopToaster.show(text = "Membuka Blend ${target.code}", iconRes = R.drawable.ic_mochy_mark)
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
                        if (bmp != null) SwaraCodeCodec.decodeBitmapAny(bmp) else null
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
        title = stringResource(R.string.swara_scanner_title),
        subtitle = stringResource(R.string.swara_scanner_hint),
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
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF0A0A0D)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (hasCamPermission) {
                        val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
                        val boundProviderRef = remember { java.util.concurrent.atomic.AtomicReference<ProcessCameraProvider?>(null) }
                        val disposedFlag = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
                        DisposableEffect(Unit) {
                            onDispose {
                                disposedFlag.set(true)
                                runCatching { boundProviderRef.getAndSet(null)?.unbindAll() }
                                runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }
                                runCatching { cameraExecutor.shutdownNow() }
                            }
                        }
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx).apply {
                                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                }
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    if (disposedFlag.get()) return@addListener
                                    val cameraProvider = runCatching { cameraProviderFuture.get() }.getOrNull() ?: return@addListener
                                    if (disposedFlag.get()) {
                                        runCatching { cameraProvider.unbindAll() }
                                        return@addListener
                                    }
                                    boundProviderRef.set(cameraProvider)
                                    val targetRot = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
                                    val preview = Preview.Builder()
                                        .setTargetRotation(targetRot)
                                        .build()
                                        .also {
                                            it.setSurfaceProvider(previewView.surfaceProvider)
                                        }
                                    val reader = MultiFormatReader()
                                    val analyzer = ImageAnalysis.Builder()
                                        .setTargetRotation(targetRot)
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
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val side = (size.minDimension * 0.68f).coerceAtMost(260.dp.toPx())
                            val left = (size.width - side) / 2f
                            val top = (size.height - side) / 2f
                            val stroke = Stroke(width = 3.5.dp.toPx())
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.88f),
                                topLeft = androidx.compose.ui.geometry.Offset(left, top),
                                size = androidx.compose.ui.geometry.Size(side, side),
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

                // Gallery Scan + Universal Manual Code Input (Blend & Dengar Bersama)
                var showManualCode by remember { mutableStateOf(false) }
                var manualCode by remember { mutableStateOf("") }
                var openManualJamCode by remember { mutableStateOf<String?>(null) }
                var openManualBlendCode by remember { mutableStateOf<String?>(null) }

                if (openManualJamCode != null) {
                    val jc = openManualJamCode!!
                    com.swara.music.ui.player.jam.SwaraListenTogetherSheet(
                        playerConnection = com.swara.music.LocalPlayerConnection.current,
                        initialJoinCode = jc,
                        onDismiss = {
                            openManualJamCode = null
                            onDismiss()
                        },
                    )
                }
                if (openManualBlendCode != null) {
                    val bc = openManualBlendCode!!
                    com.swara.music.ui.screens.profile.SwaraBlendSheet(
                        initialJoinCode = bc,
                        onDismiss = {
                            openManualBlendCode = null
                            onDismiss()
                        },
                    )
                }

                if (showManualCode) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        androidx.compose.material3.OutlinedTextField(
                            value = manualCode,
                            onValueChange = { manualCode = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) },
                            singleLine = true,
                            placeholder = { Text("Kode Blend (8) / Ruang (6)", color = Color(0xFF9CA3AF), fontSize = 12.5.sp) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .clickable(enabled = manualCode.length >= 6) {
                                    val clean = manualCode.trim().uppercase()
                                    if (clean.length == 6) {
                                        onRoomCodeScanned(clean)
                                        openManualJamCode = clean
                                    } else {
                                        onBlendCodeScanned(clean)
                                        openManualBlendCode = clean
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 15.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Buka", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF1E1E26))
                            .clickable { galleryLauncher.launch("image/*") }
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.swara_scanner_pick_photo),
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF1E1E26))
                            .clickable { showManualCode = !showManualCode }
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Masukkan kode",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                        )
                    }
                }
            }
        }
    }
}
