// Halaman Donasi Khusus Swara — QRIS Bersih dari String Resmi ViperCell (Pop-up Kaca Buram Native Swara)

package com.swara.music.ui.screens.donate

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.swara.music.R
import com.swara.music.ui.component.PopupSheetState
import com.swara.music.ui.player.share.SwaraCodeCodec
import com.swara.music.ui.theme.rememberSwaraPalette
import java.io.File
import java.io.FileOutputStream

const val SWARA_QRIS_PAYLOAD =
    "00020101021126610014COM.GO-JEK.WWW01189360091438062475350210G8062475350303UMI51440014ID.CO.QRIS.WWW0215ID10243249327470303UMI5204573453033605802ID5920xelvyn dev, Software6005AMBON61059723162070703A0163045E10"

/** Menampilkan halaman Donasi QRIS ViperCell bersih dalam pop-up kaca buram native Swara. */
fun PopupSheetState.showDonateSheet() {
    val popup = this
    show(
        fullBleed = false,
        topFade = false,
        frostedBlur = true,
        buttonBar = {
            DonatePillButton(
                text = stringResource(R.string.swara_donate_close),
                onClick = popup::dismiss,
                quiet = true,
            )
        },
    ) {
        DonateSheetContent(onDismiss = popup::dismiss)
    }
}

@Composable
private fun DonateSheetContent(onDismiss: () -> Unit = {}) {
    val context = LocalContext.current
    val pal = rememberSwaraPalette()
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val scroll = rememberScrollState()
    var showZoomDialog by remember { mutableStateOf(false) }

    val qrBitmap = remember {
        SwaraCodeCodec.generateQrBitmap(SWARA_QRIS_PAYLOAD, 720)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scroll)
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 10.dp),
    ) {
        val donateIdle = androidx.compose.animation.core.rememberInfiniteTransition(label = "donateMascot")
        val donateFloatY by donateIdle.animateFloat(
            initialValue = -5f,
            targetValue = 5f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(2100, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "donateFloatY",
        )
        val donateTilt by donateIdle.animateFloat(
            initialValue = -2.4f,
            targetValue = 2.4f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(2900, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "donateTilt",
        )
        val donateSpark by donateIdle.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(1400, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "donateSpark",
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(136.dp)
                .graphicsLayer {
                    translationY = donateFloatY.dp.toPx()
                    rotationZ = donateTilt
                },
        ) {
            Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.donate_character),
                contentDescription = "Maskot Donasi Swara",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            Text(
                text = "✦",
                color = Color(0xFF60A5FA).copy(alpha = donateSpark),
                fontSize = 15.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 10.dp, top = 16.dp),
            )
            Text(
                text = "✦",
                color = Color(0xFFD98A4E).copy(alpha = 1.25f - donateSpark.coerceAtMost(0.9f)),
                fontSize = 13.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 10.dp, top = 22.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Dukung Swara",
            color = pal.textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(16.dp))

        // Clean White QR Card (no red poster frame)
        Box(
            modifier = Modifier
                .size(252.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White)
                .border(
                    width = 1.dp,
                    color = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(22.dp),
                )
                .clickable { showZoomDialog = true }
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = "QRIS ViperCell",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = "Nama merchant",
            color = pal.textSecondary,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "xelvyn dev, Software",
            color = pal.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Pindai dengan e-wallet atau m-banking. Nominal bebas.",
            color = pal.textSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(18.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(pal.pillBg)
                    .border(1.dp, pal.cardBorder, RoundedCornerShape(999.dp))
                    .clickable { saveCleanQrisToGallery(context, qrBitmap) }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Simpan QRIS",
                    color = pal.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(pal.accentBg)
                    .clickable { shareCleanQris(context, qrBitmap) }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Bagikan",
                    color = pal.accentText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = "Sukarela, semua fitur tetap gratis.",
            color = pal.textMuted,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
    }

    if (showZoomDialog) {
        var scale by remember { mutableFloatStateOf(1f) }
        var offsetX by remember { mutableFloatStateOf(0f) }
        var offsetY by remember { mutableFloatStateOf(0f) }

        Dialog(
            onDismissRequest = { showZoomDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { showZoomDialog = false }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 3.5f)
                            if (scale > 1f) {
                                offsetX += pan.x
                                offsetY += pan.y
                            } else {
                                offsetX = 0f
                                offsetY = 0f
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(310.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX
                            translationY = offsetY
                        }
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White)
                        .padding(18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "QRIS ViperCell Zoom",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

private fun buildExportQrisBitmap(qr: Bitmap): Bitmap {
    val w = 960
    val h = 1140
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    c.drawColor(android.graphics.Color.WHITE)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#111114")
        textSize = 46f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#52525B")
        textSize = 30f
        textAlign = Paint.Align.CENTER
    }
    c.drawText("Dukung Swara · QRIS", w / 2f, 96f, titlePaint)
    val dst = RectF(120f, 150f, w - 120f, 150f + (w - 240f))
    c.drawBitmap(qr, null, dst, null)
    c.drawText("xelvyn dev, Software", w / 2f, 965f, titlePaint)
    c.drawText("Pindai dengan e-wallet atau m-banking • Nominal bebas", w / 2f, 1020f, subPaint)
    return out
}

private fun saveCleanQrisToGallery(context: Context, qrBitmap: Bitmap) {
    runCatching {
        val exportBmp = buildExportQrisBitmap(qrBitmap)
        val fileName = "Swara_QRIS_ViperCell_${System.currentTimeMillis()}.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Swara")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    exportBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Swara")
            dir.mkdirs()
            FileOutputStream(File(dir, fileName)).use { out ->
                exportBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }
        Toast.makeText(context, "QRIS ViperCell tersimpan ke Galeri", Toast.LENGTH_SHORT).show()
    }.onFailure {
        Toast.makeText(context, "Gagal menyimpan QRIS ke Galeri", Toast.LENGTH_SHORT).show()
    }
}

private fun shareCleanQris(context: Context, qrBitmap: Bitmap) {
    runCatching {
        val exportBmp = buildExportQrisBitmap(qrBitmap)
        val cacheDir = File(context.cacheDir, "qris_share").apply { mkdirs() }
        val file = File(cacheDir, "Swara_QRIS_ViperCell.png")
        FileOutputStream(file).use { out ->
            exportBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Dukung pengembangan Swara lewat QRIS xelvyn dev, Software (nominal bebas).")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan QRIS Swara"))
    }.onFailure {
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Dukung Swara via QRIS xelvyn dev, Software: https://swaraapp.my.id/#traktir")
        }
        context.startActivity(Intent.createChooser(fallback, "Bagikan Dukungan Swara"))
    }
}
