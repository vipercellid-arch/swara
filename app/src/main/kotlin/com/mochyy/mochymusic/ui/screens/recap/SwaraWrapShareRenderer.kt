package com.mochyy.mochymusic.ui.screens.recap

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.mochyy.mochymusic.ui.screens.poster.SwaraShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class WrapShareCardKind(val label: String) {
    RECEIPT("Struk Swara"),
    TOP5_SONGS("5 Lagu Teratas"),
    TOP5_ARTISTS("5 Artis Teratas"),
}

/**
 * Redesign elegan kartu PNG Swara Wrap v5:
 * - Latar ambient gelap bergradien halus + kilau lembut dari warna sampul teratas
 * - Kartu frosted-glass tipis & tipografi editorial bersih tanpa angka hijau mencolok
 * - Watermark logo resmi Swara + "Swara" di bagian bawah
 */
object SwaraWrapShareRenderer {
    suspend fun renderCard(
        context: Context,
        stats: ListeningStats,
        userName: String,
        kind: WrapShareCardKind,
        highRes4k: Boolean = false,
    ): Bitmap = withContext(Dispatchers.IO) {
        val w = if (highRes4k) 1440 else 1080
        val h = if (highRes4k) 2560 else 1920
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val scale = w / 1080f
        canvas.save()
        canvas.scale(scale, scale)

        val markBmp = SwaraShareHelper.loadSwaraMarkBitmap(context, 44)
        val heroUrl = stats.topSongs.firstOrNull()?.thumbnailUrl ?: stats.topArtists.firstOrNull()?.thumbnailUrl
        val heroBmp = heroUrl?.let { u -> runCatching { BitmapFactory.decodeStream(URL(u).openStream()) }.getOrNull() }

        when (kind) {
            WrapShareCardKind.RECEIPT -> drawReceiptCard(canvas, 1080, 1920, stats, userName, heroBmp, markBmp)
            WrapShareCardKind.TOP5_SONGS -> drawTop5SongsCard(canvas, 1080, 1920, stats, userName, heroBmp, markBmp)
            WrapShareCardKind.TOP5_ARTISTS -> drawTop5ArtistsCard(canvas, 1080, 1920, stats, userName, heroBmp, markBmp)
        }
        canvas.restore()
        out
    }

    private fun drawAmbientBackdrop(canvas: Canvas, w: Int, h: Int, heroBmp: Bitmap?) {
        // Deep obsidian gradient
        val base = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF14151E.toInt(), 0xFF060609.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), base)

        // Subtle blurred ambient cover wash
        if (heroBmp != null) {
            val tiny = Bitmap.createScaledBitmap(heroBmp, 24, 24, true)
            val blurred = Bitmap.createScaledBitmap(tiny, w, h, true)
            canvas.drawBitmap(blurred, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 115 })
        }

        // Elegant dark editorial vignette
        val vig = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                h.toFloat(),
                intArrayOf(0xAA07080C.toInt(), 0x8808090E.toInt(), 0xE6050608.toInt()),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), vig)

        // Soft top-center glow halo
        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.5f, h * 0.14f, w * 0.65f, 0x26FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(w * 0.5f, h * 0.14f, w * 0.65f, halo)
    }

    private fun drawFooterWatermark(canvas: Canvas, w: Int, h: Int, markBmp: Bitmap?) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xE8FFFFFF.toInt()
            textSize = 34f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.06f
        }
        val tw = p.measureText("Swara")
        val iconSize = 40
        val gap = 14f
        val total = (if (markBmp != null) iconSize + gap else 0f) + tw
        val sx = (w - total) / 2f
        val by = h - 78f
        if (markBmp != null) {
            canvas.drawBitmap(markBmp, null, RectF(sx, by - iconSize * 0.78f, sx + iconSize, by + iconSize * 0.22f), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.drawText("Swara", sx + iconSize + gap, by, p)
        } else {
            canvas.drawText("Swara", sx, by, p)
        }
    }

    private fun drawReceiptCard(canvas: Canvas, w: Int, h: Int, stats: ListeningStats, userName: String, heroBmp: Bitmap?, markBmp: Bitmap?) {
        drawAmbientBackdrop(canvas, w, h, heroBmp)

        val cardRect = RectF(86f, 130f, w - 86f, h - 165f)
        canvas.drawRoundRect(cardRect, 44f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF5F6F5F0.toInt() })

        val monoTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0E0E11.toInt()
            textSize = 44f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        val monoSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF66666E.toInt()
            textSize = 25f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        val monoSec = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF111116.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.05f
        }
        val monoRow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E1E24.toInt()
            textSize = 26f
            typeface = Typeface.MONOSPACE
        }
        val monoRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF55555E.toInt()
            textSize = 25f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFCCCCCC.toInt(); strokeWidth = 2f }

        val left = cardRect.left + 60f
        val right = cardRect.right - 60f
        var y = cardRect.top + 102f

        canvas.drawText("SWARA WRAP", w / 2f, y, monoTitle)
        y += 42f
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
        canvas.drawText("${stats.range.label.uppercase()} · ${userName.ifBlank { "SWARA" }.uppercase()}", w / 2f, y, monoSub)
        y += 34f
        canvas.drawText(dateStr, w / 2f, y, monoSub)
        y += 42f
        canvas.drawLine(left, y, right, y, dashPaint)
        y += 58f

        canvas.drawText("ARTIS TERATAS", left, y, monoSec)
        y += 48f
        stats.topArtists.take(5).forEachIndexed { idx, art ->
            canvas.drawText(trimText("${idx + 1}. ${art.name}", monoRow, right - left - 100f), left, y, monoRow)
            y += 48f
        }

        y += 22f
        canvas.drawLine(left, y, right, y, dashPaint)
        y += 58f

        canvas.drawText("LAGU TERATAS", left, y, monoSec)
        y += 48f
        stats.topSongs.take(5).forEachIndexed { idx, song ->
            canvas.drawText(trimText("${idx + 1}. ${song.title}", monoRow, right - left - 60f), left, y, monoRow)
            y += 48f
        }

        y += 28f
        canvas.drawLine(left, y, right, y, dashPaint)
        y += 60f

        val totalMin = (stats.totalMs / 60_000L).coerceAtLeast(0L)
        canvas.drawText("TOTAL WAKTU DENGAR", left, y, monoSec)
        canvas.drawText("${totalMin / 60}j ${totalMin % 60}m", right, y, Paint(monoRight).apply { color = 0xFF111116.toInt(); typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) })
        y += 46f
        canvas.drawText("LAGU · ARTIS", left, y, monoRow)
        canvas.drawText("${stats.songCount} · ${stats.artistCount}", right, y, monoRight)
        y += 76f
        canvas.drawText("— SWARA —", w / 2f, y, monoSub)

        drawFooterWatermark(canvas, w, h, markBmp)
    }

    private fun drawTop5SongsCard(canvas: Canvas, w: Int, h: Int, stats: ListeningStats, userName: String, heroBmp: Bitmap?, markBmp: Bitmap?) {
        drawAmbientBackdrop(canvas, w, h, heroBmp)
        drawEditorialHeader(canvas, w, "Lagu Teratas", "${stats.range.label} · ${userName.ifBlank { "Swara" }}")

        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 36f; typeface = Typeface.DEFAULT_BOLD }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB8FFFFFF.toInt(); textSize = 26f }
        val rankP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66FFFFFF; textSize = 34f; typeface = Typeface.DEFAULT_BOLD }

        var y = 390f
        stats.topSongs.take(5).forEachIndexed { idx, song ->
            val card = RectF(78f, y, w - 78f, y + 220f)
            canvas.drawRoundRect(card, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x6612131A })
            canvas.drawRoundRect(card, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f; color = 0x28FFFFFF })

            canvas.drawText("0${idx + 1}", card.left + 32f, card.centerY() + 12f, rankP)
            val artRect = RectF(card.left + 114f, card.top + 36f, card.left + 262f, card.top + 184f)
            val bmp = song.thumbnailUrl?.let { u -> runCatching { BitmapFactory.decodeStream(URL(u).openStream()) }.getOrNull() }
            if (bmp != null) {
                val clip = Path().apply { addRoundRect(artRect, 22f, 22f, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clip)
                canvas.drawBitmap(bmp, null, artRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                canvas.restore()
            } else {
                canvas.drawRoundRect(artRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF22232D.toInt() })
            }

            val tx = artRect.right + 30f
            val maxW = card.right - tx - 32f
            canvas.drawText(trimText(song.title, titleP, maxW), tx, card.centerY() - 6f, titleP)
            canvas.drawText(trimText(song.artistName, subP, maxW), tx, card.centerY() + 38f, subP)
            y += 252f
        }
        drawFooterWatermark(canvas, w, h, markBmp)
    }

    private fun drawTop5ArtistsCard(canvas: Canvas, w: Int, h: Int, stats: ListeningStats, userName: String, heroBmp: Bitmap?, markBmp: Bitmap?) {
        drawAmbientBackdrop(canvas, w, h, heroBmp)
        drawEditorialHeader(canvas, w, "Artis Teratas", "${stats.range.label} · ${userName.ifBlank { "Swara" }}")

        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 38f; typeface = Typeface.DEFAULT_BOLD }
        val rankP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66FFFFFF; textSize = 34f; typeface = Typeface.DEFAULT_BOLD }

        var y = 390f
        stats.topArtists.take(5).forEachIndexed { idx, art ->
            val card = RectF(78f, y, w - 78f, y + 220f)
            canvas.drawRoundRect(card, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x6612131A })
            canvas.drawRoundRect(card, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f; color = 0x28FFFFFF })

            canvas.drawText("0${idx + 1}", card.left + 32f, card.centerY() + 12f, rankP)
            val artRect = RectF(card.left + 114f, card.top + 36f, card.left + 262f, card.top + 184f)
            val bmp = art.thumbnailUrl?.let { u -> runCatching { BitmapFactory.decodeStream(URL(u).openStream()) }.getOrNull() }
            if (bmp != null) {
                val clip = Path().apply { addOval(artRect, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clip)
                canvas.drawBitmap(bmp, null, artRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                canvas.restore()
            } else {
                canvas.drawOval(artRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF22232D.toInt() })
            }

            val tx = artRect.right + 30f
            val maxW = card.right - tx - 32f
            canvas.drawText(trimText(art.name, titleP, maxW), tx, card.centerY() + 14f, titleP)
            y += 252f
        }
        drawFooterWatermark(canvas, w, h, markBmp)
    }

    private fun drawEditorialHeader(canvas: Canvas, w: Int, title: String, subtitle: String) {
        val kP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x88FFFFFF.toInt(); textSize = 24f; textAlign = Paint.Align.CENTER; letterSpacing = 0.2f }
        val tP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 64f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
        val sP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAAFFFFFF.toInt(); textSize = 28f; textAlign = Paint.Align.CENTER }
        canvas.drawText("SWARA WRAP", w / 2f, 162f, kP)
        canvas.drawText(title, w / 2f, 238f, tP)
        canvas.drawText(subtitle, w / 2f, 292f, sP)
    }

    private fun trimText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) end--
        return text.substring(0, end) + "…"
    }

    suspend fun writeTempPng(context: Context, bmp: Bitmap, prefix: String): File? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "wrap").apply { mkdirs() }
            val f = File(dir, "${prefix}_${System.currentTimeMillis()}.png")
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            f
        }.getOrNull()
    }

    suspend fun saveToGallery(context: Context, bmp: Bitmap, prefix: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "${prefix}_${System.currentTimeMillis()}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Swara")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
                context.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Swara")
                if (!dir.exists()) dir.mkdirs()
                FileOutputStream(File(dir, fileName)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            true
        }.getOrDefault(false)
    }
}
