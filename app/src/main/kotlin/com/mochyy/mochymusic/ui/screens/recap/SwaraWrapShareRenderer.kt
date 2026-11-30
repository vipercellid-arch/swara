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
    TOP5_ARTISTS("5 Artis Teratas"),
    TOP5_SONGS("5 Lagu Teratas"),
    RECEIPT("Struk Swara"),
}

/**
 * Renderer PNG estetik Swara Wrap v6:
 * - Desain Hero #1 Spotlight untuk 5 Artis Teratas & 5 Lagu Teratas + daftar kaca frosted #2–#5
 * - Struk thermal bergerigi (zigzag) yang bersih, estetik & modern di atas latar ambient blur
 * - Watermark logo resmi Swara + "Swara" di bagian bawah setiap kartu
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
        val heroUrl = when (kind) {
            WrapShareCardKind.TOP5_ARTISTS -> stats.topArtists.firstOrNull()?.thumbnailUrl ?: stats.topSongs.firstOrNull()?.thumbnailUrl
            else -> stats.topSongs.firstOrNull()?.thumbnailUrl ?: stats.topArtists.firstOrNull()?.thumbnailUrl
        }
        val heroBmp = heroUrl?.let { u -> runCatching { BitmapFactory.decodeStream(URL(u).openStream()) }.getOrNull() }

        when (kind) {
            WrapShareCardKind.TOP5_ARTISTS -> drawTop5ArtistsCard(canvas, 1080, 1920, stats, userName, heroBmp, markBmp)
            WrapShareCardKind.TOP5_SONGS -> drawTop5SongsCard(canvas, 1080, 1920, stats, userName, heroBmp, markBmp)
            WrapShareCardKind.RECEIPT -> drawReceiptCard(canvas, 1080, 1920, stats, userName, heroBmp, markBmp)
        }
        canvas.restore()
        out
    }

    private fun drawAmbientBackdrop(canvas: Canvas, w: Int, h: Int, heroBmp: Bitmap?) {
        val base = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF14151E.toInt(), 0xFF060609.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), base)

        if (heroBmp != null) {
            val tiny = Bitmap.createScaledBitmap(heroBmp, 24, 24, true)
            val blurred = Bitmap.createScaledBitmap(tiny, w, h, true)
            canvas.drawBitmap(blurred, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 145 })
        }

        val vig = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                h.toFloat(),
                intArrayOf(0x9907080C.toInt(), 0x7A090A10.toInt(), 0xEB050608.toInt()),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), vig)

        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.5f, h * 0.16f, w * 0.68f, 0x33FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(w * 0.5f, h * 0.16f, w * 0.68f, halo)
    }

    private fun drawEditorialHeader(canvas: Canvas, w: Int, title: String, badgeText: String, userName: String) {
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xE6FFFFFF.toInt()
            textSize = 23f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.14f
            textAlign = Paint.Align.CENTER
        }
        val bw = badgePaint.measureText(badgeText) + 56f
        val pill = RectF((w - bw) / 2f, 92f, (w + bw) / 2f, 146f)
        canvas.drawRoundRect(pill, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFFFFF })
        canvas.drawRoundRect(pill, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f; color = 0x3AFFFFFF })
        canvas.drawText(badgeText, w / 2f, 128f, badgePaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 68f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            letterSpacing = -0.02f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB8FFFFFF.toInt()
            textSize = 28f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(title, w / 2f, 232f, titlePaint)
        canvas.drawText(userName.ifBlank { "Swara" }, w / 2f, 278f, subPaint)
    }

    private fun drawFooterWatermark(canvas: Canvas, w: Int, h: Int, markBmp: Bitmap?) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xEBFFFFFF.toInt()
            textSize = 34f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.06f
        }
        val tw = p.measureText("Swara")
        val iconSize = 40
        val gap = 14f
        val total = (if (markBmp != null) iconSize + gap else 0f) + tw
        val sx = (w - total) / 2f
        val by = h - 72f
        if (markBmp != null) {
            canvas.drawBitmap(markBmp, null, RectF(sx, by - iconSize * 0.78f, sx + iconSize, by + iconSize * 0.22f), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.drawText("Swara", sx + iconSize + gap, by, p)
        } else {
            canvas.drawText("Swara", sx, by, p)
        }
    }

    private fun drawTop5SongsCard(canvas: Canvas, w: Int, h: Int, stats: ListeningStats, userName: String, heroBmp: Bitmap?, markBmp: Bitmap?) {
        drawAmbientBackdrop(canvas, w, h, heroBmp)
        drawEditorialHeader(canvas, w, "5 Lagu Teratas", "SWARA WRAP · ${stats.range.label.uppercase()}", userName)

        val songs = stats.topSongs.take(5)
        val first = songs.firstOrNull()
        if (first != null) {
            val heroCard = RectF(76f, 326f, w - 76f, 706f)
            canvas.drawRoundRect(heroCard, 40f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x80161822.toInt() })
            canvas.drawRoundRect(heroCard, 40f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = 0x45FFFFFF })

            val artRect = RectF(heroCard.left + 38f, heroCard.top + 48f, heroCard.left + 322f, heroCard.top + 332f)
            if (heroBmp != null) {
                val clip = Path().apply { addRoundRect(artRect, 28f, 28f, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clip)
                canvas.drawBitmap(heroBmp, null, artRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                canvas.restore()
            } else {
                canvas.drawRoundRect(artRect, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF232532.toInt() })
            }

            val tx = artRect.right + 36f
            val maxW = heroCard.right - tx - 32f
            val chipRect = RectF(tx, heroCard.top + 66f, tx + 168f, heroCard.top + 114f)
            canvas.drawRoundRect(chipRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            canvas.drawText("#1 TERATAS", chipRect.centerX(), chipRect.centerY() + 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0A0A0D.toInt()
                textSize = 22f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            })

            val hTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 44f; typeface = Typeface.DEFAULT_BOLD }
            val hSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt(); textSize = 29f }
            canvas.drawText(trimText(first.title, hTitle, maxW), tx, heroCard.top + 190f, hTitle)
            canvas.drawText(trimText(first.artistName, hSub, maxW), tx, heroCard.top + 240f, hSub)
            val mins = (first.playTimeMs / 60_000L).coerceAtLeast(1L)
            canvas.drawText("$mins menit didengarkan", tx, heroCard.top + 296f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x88FFFFFF.toInt()
                textSize = 24f
            })
        }

        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 34f; typeface = Typeface.DEFAULT_BOLD }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB3FFFFFF.toInt(); textSize = 25f }
        val rankP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x80FFFFFF.toInt(); textSize = 32f; typeface = Typeface.DEFAULT_BOLD }

        var y = 746f
        songs.drop(1).forEachIndexed { i, song ->
            val card = RectF(76f, y, w - 76f, y + 216f)
            canvas.drawRoundRect(card, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x6E12131A })
            canvas.drawRoundRect(card, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f; color = 0x28FFFFFF })

            canvas.drawText("0${i + 2}", card.left + 32f, card.centerY() + 12f, rankP)
            val artRect = RectF(card.left + 112f, card.top + 36f, card.left + 256f, card.top + 180f)
            val bmp = song.thumbnailUrl?.let { u -> runCatching { BitmapFactory.decodeStream(URL(u).openStream()) }.getOrNull() }
            if (bmp != null) {
                val clip = Path().apply { addRoundRect(artRect, 20f, 20f, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clip)
                canvas.drawBitmap(bmp, null, artRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                canvas.restore()
            } else {
                canvas.drawRoundRect(artRect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF22232D.toInt() })
            }

            val tx = artRect.right + 28f
            val maxW = card.right - tx - 32f
            canvas.drawText(trimText(song.title, titleP, maxW), tx, card.centerY() - 6f, titleP)
            canvas.drawText(trimText(song.artistName, subP, maxW), tx, card.centerY() + 36f, subP)
            y += 242f
        }
        drawFooterWatermark(canvas, w, h, markBmp)
    }

    private fun drawTop5ArtistsCard(canvas: Canvas, w: Int, h: Int, stats: ListeningStats, userName: String, heroBmp: Bitmap?, markBmp: Bitmap?) {
        drawAmbientBackdrop(canvas, w, h, heroBmp)
        drawEditorialHeader(canvas, w, "5 Artis Teratas", "SWARA WRAP · ${stats.range.label.uppercase()}", userName)

        val artists = stats.topArtists.take(5)
        val first = artists.firstOrNull()
        if (first != null) {
            val heroCard = RectF(76f, 326f, w - 76f, 706f)
            canvas.drawRoundRect(heroCard, 40f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x80161822.toInt() })
            canvas.drawRoundRect(heroCard, 40f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = 0x45FFFFFF })

            val artRect = RectF(heroCard.left + 38f, heroCard.top + 48f, heroCard.left + 322f, heroCard.top + 332f)
            if (heroBmp != null) {
                val clip = Path().apply { addOval(artRect, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clip)
                canvas.drawBitmap(heroBmp, null, artRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                canvas.restore()
            } else {
                canvas.drawOval(artRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF232532.toInt() })
            }

            val tx = artRect.right + 36f
            val maxW = heroCard.right - tx - 32f
            val chipRect = RectF(tx, heroCard.top + 74f, tx + 186f, heroCard.top + 122f)
            canvas.drawRoundRect(chipRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            canvas.drawText("#1 FAVORITMU", chipRect.centerX(), chipRect.centerY() + 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0A0A0D.toInt()
                textSize = 22f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            })

            val hTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 46f; typeface = Typeface.DEFAULT_BOLD }
            canvas.drawText(trimText(first.name, hTitle, maxW), tx, heroCard.top + 206f, hTitle)
            val mins = (first.playTimeMs / 60_000L).coerceAtLeast(1L)
            canvas.drawText("$mins menit bersama", tx, heroCard.top + 260f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xB3FFFFFF.toInt()
                textSize = 26f
            })
        }

        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 36f; typeface = Typeface.DEFAULT_BOLD }
        val rankP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x80FFFFFF.toInt(); textSize = 32f; typeface = Typeface.DEFAULT_BOLD }

        var y = 746f
        artists.drop(1).forEachIndexed { i, art ->
            val card = RectF(76f, y, w - 76f, y + 216f)
            canvas.drawRoundRect(card, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x6E12131A })
            canvas.drawRoundRect(card, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f; color = 0x28FFFFFF })

            canvas.drawText("0${i + 2}", card.left + 32f, card.centerY() + 12f, rankP)
            val artRect = RectF(card.left + 112f, card.top + 36f, card.left + 256f, card.top + 180f)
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

            val tx = artRect.right + 28f
            val maxW = card.right - tx - 32f
            canvas.drawText(trimText(art.name, titleP, maxW), tx, card.centerY() + 12f, titleP)
            y += 242f
        }
        drawFooterWatermark(canvas, w, h, markBmp)
    }

    private fun drawReceiptCard(canvas: Canvas, w: Int, h: Int, stats: ListeningStats, userName: String, heroBmp: Bitmap?, markBmp: Bitmap?) {
        drawAmbientBackdrop(canvas, w, h, heroBmp)

        // Thermal zigzag receipt paper
        val cardLeft = 86f
        val cardRight = w - 86f
        val cardTop = 128f
        val cardBottom = h - 168f
        val teeth = 24
        val step = (cardRight - cardLeft) / teeth
        val toothDepth = 18f
        val paperPath = Path().apply {
            moveTo(cardLeft, cardTop + toothDepth)
            for (i in 0 until teeth) {
                lineTo(cardLeft + i * step + step / 2f, cardTop)
                lineTo(cardLeft + (i + 1) * step, cardTop + toothDepth)
            }
            lineTo(cardRight, cardBottom - toothDepth)
            for (i in teeth downTo 1) {
                lineTo(cardLeft + i * step - step / 2f, cardBottom)
                lineTo(cardLeft + (i - 1) * step, cardBottom - toothDepth)
            }
            close()
        }
        canvas.drawPath(paperPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF8F6F5F0.toInt() })

        val monoTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0E0E11.toInt()
            textSize = 46f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.10f
        }
        val monoSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF5F5F68.toInt()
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

        val left = cardLeft + 58f
        val right = cardRight - 58f
        var y = cardTop + 108f

        canvas.drawText("SWARA WRAP", w / 2f, y, monoTitle)
        y += 42f
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
        canvas.drawText("${stats.range.label.uppercase()} · ${userName.ifBlank { "SWARA" }.uppercase()}", w / 2f, y, monoSub)
        y += 34f
        canvas.drawText(dateStr, w / 2f, y, monoSub)
        y += 42f
        canvas.drawLine(left, y, right, y, dashPaint)
        y += 58f

        canvas.drawText("5 ARTIS TERATAS", left, y, monoSec)
        y += 48f
        stats.topArtists.take(5).forEachIndexed { idx, art ->
            canvas.drawText(trimText("${idx + 1}. ${art.name}", monoRow, right - left - 120f), left, y, monoRow)
            canvas.drawText("${(art.playTimeMs / 60_000L).coerceAtLeast(1L)}m", right, y, monoRight)
            y += 48f
        }

        y += 22f
        canvas.drawLine(left, y, right, y, dashPaint)
        y += 58f

        canvas.drawText("5 LAGU TERATAS", left, y, monoSec)
        y += 48f
        stats.topSongs.take(5).forEachIndexed { idx, song ->
            canvas.drawText(trimText("${idx + 1}. ${song.title}", monoRow, right - left - 120f), left, y, monoRow)
            canvas.drawText("${(song.playTimeMs / 60_000L).coerceAtLeast(1L)}m", right, y, monoRight)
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
        y += 72f
        canvas.drawText("— TERIMA KASIH TELAH MENDENGARKAN —", w / 2f, y, monoSub)

        drawFooterWatermark(canvas, w, h, markBmp)
    }

    private fun trimText(text: String, paint: Paint, maxW: Float): String {
        if (paint.measureText(text) <= maxW) return text
        var s = text
        while (s.length > 3 && paint.measureText("$s…") > maxW) s = s.dropLast(1)
        return "$s…"
    }

    fun writeTempPng(context: Context, bmp: Bitmap, prefix: String): File? = runCatching {
        val dir = File(context.cacheDir, "swara_share").apply { mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 96, it) }
        file
    }.getOrNull()

    suspend fun saveToGallery(context: Context, bmp: Bitmap, prefix: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val filename = "${prefix}_${System.currentTimeMillis()}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Swara")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
                context.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 98, it) }
                true
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Swara").apply { mkdirs() }
                FileOutputStream(File(dir, filename)).use { bmp.compress(Bitmap.CompressFormat.PNG, 98, it) }
                true
            }
        }.getOrDefault(false)
    }
}
