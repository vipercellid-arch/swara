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
    RECEIPT("Struk Swara Wrap"),
    TOP5_SONGS("Kartu 5 Lagu Teratas"),
    TOP5_ARTISTS("Kartu 5 Artis Teratas"),
}

/**
 * Merender kartu Swara Wrap (Struk PNG, Kartu 5 Lagu Teratas PNG, Kartu 5 Artis Teratas PNG)
 * beresolusi 1080×1920 bergaya dark-glass identik Swara, siap bagikan ke IG, WA, dan TikTok.
 */
object SwaraWrapShareRenderer {
    suspend fun renderCard(
        context: Context,
        stats: ListeningStats,
        userName: String,
        kind: WrapShareCardKind,
    ): Bitmap = withContext(Dispatchers.IO) {
        val w = 1080
        val h = 1920
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val markBmp = SwaraShareHelper.loadSwaraMarkBitmap(context, 48)

        when (kind) {
            WrapShareCardKind.RECEIPT -> drawReceiptCard(canvas, w, h, stats, userName, markBmp)
            WrapShareCardKind.TOP5_SONGS -> drawTop5SongsCard(canvas, w, h, stats, userName, markBmp)
            WrapShareCardKind.TOP5_ARTISTS -> drawTop5ArtistsCard(canvas, w, h, stats, userName, markBmp)
        }
        out
    }

    private fun drawBackdrop(canvas: Canvas, w: Int, h: Int) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF14151D.toInt(), 0xFF050507.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
    }

    private fun drawFooterWatermark(canvas: Canvas, w: Int, h: Int, markBmp: Bitmap?) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xEBFFFFFF.toInt()
            textSize = 36f
            typeface = Typeface.DEFAULT_BOLD
        }
        val tw = p.measureText("Swara Wrap")
        val iconSize = 42
        val gap = 14f
        val total = (if (markBmp != null) iconSize + gap else 0f) + tw
        val sx = (w - total) / 2f
        val by = h - 72f
        if (markBmp != null) {
            canvas.drawBitmap(markBmp, null, RectF(sx, by - iconSize * 0.8f, sx + iconSize, by + iconSize * 0.2f), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.drawText("Swara Wrap", sx + iconSize + gap, by, p)
        } else {
            canvas.drawText("Swara Wrap", sx, by, p)
        }
    }

    private fun drawReceiptCard(canvas: Canvas, w: Int, h: Int, stats: ListeningStats, userName: String, markBmp: Bitmap?) {
        drawBackdrop(canvas, w, h)
        val cardRect = RectF(86f, 120f, w - 86f, h - 160f)
        canvas.drawRoundRect(cardRect, 42f, 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF4F3EE.toInt() })

        val monoTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF111111.toInt()
            textSize = 46f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val monoSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF555555.toInt()
            textSize = 26f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        val monoSec = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF111111.toInt()
            textSize = 30f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val monoRow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E1E1E.toInt()
            textSize = 27f
            typeface = Typeface.MONOSPACE
        }
        val monoRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF444444.toInt()
            textSize = 26f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFBBBBBB.toInt()
            strokeWidth = 2.5f
        }

        val left = cardRect.left + 58f
        val right = cardRect.right - 58f
        var y = cardRect.top + 96f

        canvas.drawText("SWARA WRAP", w / 2f, y, monoTitle)
        y += 44f
        val dateStr = SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.getDefault()).format(Date())
        canvas.drawText("${stats.range.label} · ${userName.ifBlank { "Pendengar Swara" }}", w / 2f, y, monoSub)
        y += 36f
        canvas.drawText("Dicetak pada $dateStr", w / 2f, y, monoSub)
        y += 40f
        canvas.drawLine(left, y, right, y, dashPaint)
        y += 56f

        canvas.drawText("ARTIS TERATAS", left, y, monoSec)
        y += 48f
        stats.topArtists.take(5).forEachIndexed { idx, art ->
            val hrs = String.format(Locale.US, "%.1fj", art.playTimeMs / 3_600_000f)
            canvas.drawText(trimText("${idx + 1}. ${art.name}", monoRow, right - left - 120f), left, y, monoRow)
            canvas.drawText(hrs, right, y, monoRight)
            y += 46f
        }

        y += 22f
        canvas.drawLine(left, y, right, y, dashPaint)
        y += 56f

        canvas.drawText("LAGU TERATAS", left, y, monoSec)
        y += 48f
        stats.topSongs.take(5).forEachIndexed { idx, song ->
            canvas.drawText(trimText("${idx + 1}. ${song.title}", monoRow, right - left - 130f), left, y, monoRow)
            canvas.drawText("${song.plays}x", right, y, monoRight)
            y += 46f
        }

        y += 28f
        canvas.drawLine(left, y, right, y, dashPaint)
        y += 58f

        val totalMin = (stats.totalMs / 60_000L).coerceAtLeast(0L)
        val hours = totalMin / 60
        val mins = totalMin % 60
        canvas.drawText("TOTAL WAKTU DENGAR", left, y, monoSec)
        canvas.drawText("${hours}j ${mins}m", right, y, monoRight.apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); color = 0xFF111111.toInt() })
        y += 46f
        canvas.drawText("TOTAL PUTAR / LAGU / ARTIS", left, y, monoRow)
        canvas.drawText("${stats.plays} / ${stats.songCount} / ${stats.artistCount}", right, y, monoRight)
        y += 66f
        canvas.drawText("— AKHIR STRUK SWARA —", w / 2f, y, monoSub)

        drawFooterWatermark(canvas, w, h, markBmp)
    }

    private fun drawTop5SongsCard(canvas: Canvas, w: Int, h: Int, stats: ListeningStats, userName: String, markBmp: Bitmap?) {
        drawBackdrop(canvas, w, h)
        drawGlassHeader(canvas, w, "5 LAGU TERATAS", "${stats.range.label} · ${userName.ifBlank { "Swara" }}")

        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 36f; typeface = Typeface.DEFAULT_BOLD }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB8FFFFFF.toInt(); textSize = 26f }
        val rankP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x88FFFFFF.toInt(); textSize = 40f; typeface = Typeface.DEFAULT_BOLD }

        var y = 370f
        stats.topSongs.take(5).forEachIndexed { idx, song ->
            val card = RectF(78f, y, w - 78f, y + 230f)
            canvas.drawRoundRect(card, 34f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF15161E.toInt() })
            canvas.drawRoundRect(card, 34f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = 0x26FFFFFF })

            canvas.drawText("#${idx + 1}", card.left + 32f, card.centerY() + 14f, rankP)
            val artRect = RectF(card.left + 118f, card.top + 38f, card.left + 272f, card.top + 192f)
            val bmp = song.thumbnailUrl?.let { u -> runCatching { BitmapFactory.decodeStream(URL(u).openStream()) }.getOrNull() }
            if (bmp != null) {
                val clip = Path().apply { addRoundRect(artRect, 22f, 22f, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clip)
                canvas.drawBitmap(bmp, null, artRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                canvas.restore()
            } else {
                canvas.drawRoundRect(artRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF262632.toInt() })
            }

            val tx = artRect.right + 30f
            val maxW = card.right - tx - 32f
            canvas.drawText(trimText(song.title, titleP, maxW), tx, card.top + 96f, titleP)
            canvas.drawText(trimText(song.artistName, subP, maxW), tx, card.top + 140f, subP)
            canvas.drawText("${song.plays}x diputar", tx, card.top + 184f, Paint(subP).apply { color = 0xFF86EFAC.toInt(); textSize = 24f })
            y += 264f
        }
        drawFooterWatermark(canvas, w, h, markBmp)
    }

    private fun drawTop5ArtistsCard(canvas: Canvas, w: Int, h: Int, stats: ListeningStats, userName: String, markBmp: Bitmap?) {
        drawBackdrop(canvas, w, h)
        drawGlassHeader(canvas, w, "5 ARTIS TERATAS", "${stats.range.label} · ${userName.ifBlank { "Swara" }}")

        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 38f; typeface = Typeface.DEFAULT_BOLD }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB8FFFFFF.toInt(); textSize = 26f }
        val rankP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x88FFFFFF.toInt(); textSize = 40f; typeface = Typeface.DEFAULT_BOLD }

        var y = 370f
        stats.topArtists.take(5).forEachIndexed { idx, art ->
            val card = RectF(78f, y, w - 78f, y + 230f)
            canvas.drawRoundRect(card, 34f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF15161E.toInt() })
            canvas.drawRoundRect(card, 34f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = 0x26FFFFFF })

            canvas.drawText("#${idx + 1}", card.left + 32f, card.centerY() + 14f, rankP)
            val artRect = RectF(card.left + 118f, card.top + 38f, card.left + 272f, card.top + 192f)
            val bmp = art.thumbnailUrl?.let { u -> runCatching { BitmapFactory.decodeStream(URL(u).openStream()) }.getOrNull() }
            if (bmp != null) {
                val clip = Path().apply { addOval(artRect, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clip)
                canvas.drawBitmap(bmp, null, artRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                canvas.restore()
            } else {
                canvas.drawOval(artRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF262632.toInt() })
            }

            val tx = artRect.right + 30f
            val maxW = card.right - tx - 32f
            val mins = (art.playTimeMs / 60_000L).coerceAtLeast(1L)
            canvas.drawText(trimText(art.name, titleP, maxW), tx, card.top + 106f, titleP)
            canvas.drawText("${art.plays}x putar · $mins menit", tx, card.top + 156f, Paint(subP).apply { color = 0xFF93C5FD.toInt() })
            y += 264f
        }
        drawFooterWatermark(canvas, w, h, markBmp)
    }

    private fun drawGlassHeader(canvas: Canvas, w: Int, title: String, subtitle: String) {
        val tP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 58f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
        val sP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAAFFFFFF.toInt(); textSize = 30f; textAlign = Paint.Align.CENTER }
        canvas.drawText(title, w / 2f, 210f, tP)
        canvas.drawText(subtitle, w / 2f, 266f, sP)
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
