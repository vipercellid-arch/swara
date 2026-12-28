package com.swara.music.ui.screens.recap

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.swara.music.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class WrapShareCardKind(val label: String) {
    FINAL_SUMMARY("Ringkasan Swara Wrap"),
    TOP5_ARTISTS("5 Artis Teratas"),
    TOP5_SONGS("5 Lagu Teratas"),
    RECEIPT("Struk Swara"),
}

/**
 * Renderer PNG Swara Wrap (Simple Archival Liner-Notes Style):
 * - Palet studio hangat solid (#131210 / #1B1917 / #F2EFE9 / #D98A4E) tanpa glow, blur kaca, atau kapsul miring.
 * - Tipografi sentence-case yang tenang dengan angka tabular-nums dan garis pemisah hairline 1.5px.
 */
object SwaraWrapShareRenderer {
    private const val BG_CANVAS = 0xFF131210.toInt()
    private const val BG_SURFACE = 0xFF1B1917.toInt()
    private const val BG_PLACEHOLDER = 0xFF262320.toInt()
    private const val BORDER_HAIRLINE = 0xFF2D2A26.toInt()
    private const val TEXT_PRIMARY = 0xFFF2EFE9.toInt()
    private const val TEXT_SECONDARY = 0xFFA8A29B.toInt()
    private const val TEXT_MUTED = 0xFF76706A.toInt()
    private const val ACCENT_WARM = 0xFFD98A4E.toInt()

    suspend fun renderCard(
        context: Context,
        stats: ListeningStats,
        userName: String,
        kind: WrapShareCardKind,
        topGenreName: String? = null,
        highRes4k: Boolean = false,
    ): Bitmap = withContext(Dispatchers.IO) {
        val w = if (highRes4k) 1440 else 1080
        val h = if (highRes4k) 2560 else 1920
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val scale = w / 1080f
        canvas.save()
        canvas.scale(scale, scale)

        val markWhite = loadDrawableBitmap(context, R.drawable.ic_swara_mark_white, 64)
        val artistUrls = stats.topArtists.take(5).map { it.thumbnailUrl }
        val songUrls = stats.topSongs.take(5).map { it.thumbnailUrl }

        val (artistBmps, songBmps) = coroutineScope {
            val aDef = async { artistUrls.map { u -> async { loadBitmapFast(u) } }.awaitAll() }
            val sDef = async { songUrls.map { u -> async { loadBitmapFast(u) } }.awaitAll() }
            aDef.await() to sDef.await()
        }

        val heroArtistBmp = artistBmps.firstOrNull { it != null } ?: songBmps.firstOrNull { it != null }
        val heroSongBmp = songBmps.firstOrNull { it != null } ?: artistBmps.firstOrNull { it != null }
        val resolvedGenre = topGenreName?.takeIf { it.isNotBlank() } ?: resolveFallbackGenre(stats)

        when (kind) {
            WrapShareCardKind.TOP5_ARTISTS -> drawArchivalTopArtistsCard(
                context, canvas, 1080, 1920, stats, heroArtistBmp, artistBmps, markWhite,
            )
            WrapShareCardKind.TOP5_SONGS -> drawArchivalTopSongsCard(
                context, canvas, 1080, 1920, stats, heroSongBmp, songBmps, markWhite,
            )
            WrapShareCardKind.FINAL_SUMMARY,
            WrapShareCardKind.RECEIPT,
            -> drawArchivalSummaryCard(
                context, canvas, 1080, 1920, stats, userName, resolvedGenre, heroSongBmp ?: heroArtistBmp, artistBmps, songBmps, markWhite,
            )
        }
        canvas.restore()
        out
    }

    private suspend fun loadBitmapFast(url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        val hiRes = url
            .replace(Regex("=w\\d+-h\\d+"), "=w720-h720")
            .replace(Regex("=s\\d+"), "=s720")
        val candidates = if (hiRes != url) listOf(hiRes, url) else listOf(url)
        return withTimeoutOrNull(6500L) {
            withContext(Dispatchers.IO) {
                for (candidate in candidates) {
                    val bmp = runCatching {
                        val conn = (URL(candidate).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 3500
                            readTimeout = 4500
                            instanceFollowRedirects = true
                            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                        }
                        try {
                            if (conn.responseCode in 200..299) {
                                conn.inputStream.use { BitmapFactory.decodeStream(it) }
                            } else null
                        } finally {
                            conn.disconnect()
                        }
                    }.getOrNull()
                    if (bmp != null) return@withContext bmp
                }
                null
            }
        }
    }

    private fun loadDrawableBitmap(context: Context, resId: Int, sizePx: Int): Bitmap? = runCatching {
        val d = context.getDrawable(resId) ?: return null
        val b = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        d.setBounds(0, 0, sizePx, sizePx)
        d.draw(c)
        b
    }.getOrNull()

    private fun formatPeriodLabel(stats: ListeningStats): String {
        val localeId = Locale("id", "ID")
        val month = stats.range.label.replaceFirstChar { if (it.isLowerCase()) it.titlecase(localeId) else it.toString() }
        return "$month ${stats.range.year}"
    }

    private fun drawHairline(canvas: Canvas, left: Float, right: Float, y: Float) {
        canvas.drawLine(
            left,
            y,
            right,
            y,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BORDER_HAIRLINE
                strokeWidth = 1.6f
            },
        )
    }

    private fun drawHeader(
        canvas: Canvas,
        left: Float,
        right: Float,
        title: String,
        period: String,
    ) {
        val periodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ACCENT_WARM
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 54f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            letterSpacing = -0.02f
        }
        canvas.drawText(period, left, 132f, periodPaint)
        canvas.drawText(title, left, 198f, titlePaint)
        drawHairline(canvas, left, right, 232f)
    }

    private fun drawSwaraFooter(canvas: Canvas, w: Int, h: Int, markWhite: Bitmap?, rightNote: String) {
        val left = 72f
        val right = w - 72f
        drawHairline(canvas, left, right, h - 134f)
        val y = h - 72f
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 32f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        if (markWhite != null) {
            val r = RectF(left, y - 28f, left + 34f, y + 6f)
            canvas.drawBitmap(markWhite, null, r, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.drawText("Swara", r.right + 14f, y, brandPaint)
        } else {
            canvas.drawText("Swara", left, y, brandPaint)
        }
        canvas.drawText(rightNote, right, y - 3f, notePaint)
    }

    // ============================================================================================
    // 1. TOP 5 ARTISTS — ARCHIVAL LINER NOTES
    // ============================================================================================
    private fun drawArchivalTopArtistsCard(
        context: Context,
        canvas: Canvas,
        w: Int,
        h: Int,
        stats: ListeningStats,
        heroBmp: Bitmap?,
        artistBmps: List<Bitmap?>,
        markWhite: Bitmap?,
    ) {
        canvas.drawColor(BG_CANVAS)
        val left = 72f
        val right = w - 72f
        val period = formatPeriodLabel(stats)
        drawHeader(canvas, left, right, context.getString(R.string.swara_wrap_card_top5_artists), period)

        val artists = stats.topArtists.take(5)
        val topArtist = artists.firstOrNull()

        // Hero panel for #1 Artist
        val heroCard = RectF(left, 268f, right, 820f)
        canvas.drawRoundRect(heroCard, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BG_SURFACE })
        canvas.drawRoundRect(heroCard, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.6f; color = BORDER_HAIRLINE
        })

        val artSize = 460f
        val artRect = RectF(heroCard.left + 28f, heroCard.top + 46f, heroCard.left + 28f + artSize, heroCard.top + 46f + artSize)
        if (heroBmp != null) {
            val clip = Path().apply { addRoundRect(artRect, 14f, 14f, Path.Direction.CW) }
            canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, heroBmp, artRect); canvas.restore()
        } else {
            canvas.drawRoundRect(artRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BG_PLACEHOLDER })
        }

        val infoLeft = artRect.right + 32f
        val infoMaxW = heroCard.right - infoLeft - 28f
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ACCENT_WARM
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val heroNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 44f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = -0.015f
        }
        val heroMetaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_SECONDARY
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText("01 · Teratas", infoLeft, artRect.top + 48f, tagPaint)
        if (topArtist != null) {
            canvas.drawText(trimText(topArtist.name, heroNamePaint, infoMaxW), infoLeft, artRect.top + 114f, heroNamePaint)
            canvas.drawText("${topArtist.plays} kali diputar", infoLeft, artRect.top + 162f, heroMetaPaint)
        }

        // Ranked list #1 - #5
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_SECONDARY
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }

        var y = 890f
        val rowH = 162f
        artists.forEachIndexed { i, artist ->
            val bmp = artistBmps.getOrNull(i)
            val thumb = RectF(left + 72f, y + 26f, left + 72f + 104f, y + 26f + 104f)
            canvas.drawText(String.format(Locale.US, "%02d", i + 1), left, y + 88f, numPaint.apply {
                color = if (i == 0) ACCENT_WARM else TEXT_MUTED
            })
            if (bmp != null) {
                val clip = Path().apply { addRoundRect(thumb, 10f, 10f, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, bmp, thumb); canvas.restore()
            } else {
                canvas.drawRoundRect(thumb, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BG_PLACEHOLDER })
            }
            val textX = thumb.right + 26f
            val maxNameW = right - textX - 160f
            canvas.drawText(trimText(artist.name, namePaint, maxNameW), textX, y + 88f, namePaint)
            canvas.drawText("${artist.plays}×", right, y + 88f, countPaint)
            if (i < artists.lastIndex) {
                drawHairline(canvas, left, right, y + rowH - 8f)
            }
            y += rowH
        }

        drawSwaraFooter(canvas, w, h, markWhite, period)
    }

    // ============================================================================================
    // 2. TOP 5 SONGS — ARCHIVAL TRACKLIST
    // ============================================================================================
    private fun drawArchivalTopSongsCard(
        context: Context,
        canvas: Canvas,
        w: Int,
        h: Int,
        stats: ListeningStats,
        heroBmp: Bitmap?,
        songBmps: List<Bitmap?>,
        markWhite: Bitmap?,
    ) {
        canvas.drawColor(BG_CANVAS)
        val left = 72f
        val right = w - 72f
        val period = formatPeriodLabel(stats)
        drawHeader(canvas, left, right, context.getString(R.string.swara_wrap_card_top5_songs), period)

        val songs = stats.topSongs.take(5)
        val topSong = songs.firstOrNull()

        val heroCard = RectF(left, 268f, right, 780f)
        canvas.drawRoundRect(heroCard, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BG_SURFACE })
        canvas.drawRoundRect(heroCard, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.6f; color = BORDER_HAIRLINE
        })

        val artSize = 420f
        val artRect = RectF(heroCard.left + 28f, heroCard.top + 46f, heroCard.left + 28f + artSize, heroCard.top + 46f + artSize)
        if (heroBmp != null) {
            val clip = Path().apply { addRoundRect(artRect, 14f, 14f, Path.Direction.CW) }
            canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, heroBmp, artRect); canvas.restore()
        } else {
            canvas.drawRoundRect(artRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BG_PLACEHOLDER })
        }

        val infoLeft = artRect.right + 32f
        val infoMaxW = heroCard.right - infoLeft - 28f
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ACCENT_WARM
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val heroTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 40f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = -0.015f
        }
        val heroSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_SECONDARY
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText("01 · Lagu teratas", infoLeft, artRect.top + 48f, tagPaint)
        if (topSong != null) {
            canvas.drawText(trimText(topSong.title, heroTitlePaint, infoMaxW), infoLeft, artRect.top + 112f, heroTitlePaint)
            canvas.drawText(trimText(topSong.artistName, heroSubPaint, infoMaxW), infoLeft, artRect.top + 160f, heroSubPaint)
            canvas.drawText("${topSong.plays} kali diputar", infoLeft, artRect.top + 206f, tagPaint.apply { color = TEXT_MUTED })
        }

        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 32f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_SECONDARY
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_SECONDARY
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }

        var y = 850f
        val rowH = 170f
        songs.forEachIndexed { i, song ->
            val bmp = songBmps.getOrNull(i)
            val thumb = RectF(left + 72f, y + 28f, left + 72f + 104f, y + 28f + 104f)
            canvas.drawText(String.format(Locale.US, "%02d", i + 1), left, y + 90f, numPaint.apply {
                color = if (i == 0) ACCENT_WARM else TEXT_MUTED
            })
            if (bmp != null) {
                val clip = Path().apply { addRoundRect(thumb, 10f, 10f, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, bmp, thumb); canvas.restore()
            } else {
                canvas.drawRoundRect(thumb, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BG_PLACEHOLDER })
            }
            val textX = thumb.right + 24f
            val maxW = right - textX - 130f
            canvas.drawText(trimText(song.title, titlePaint, maxW), textX, y + 72f, titlePaint)
            canvas.drawText(trimText(song.artistName, artistPaint, maxW), textX, y + 112f, artistPaint)
            canvas.drawText("${song.plays}×", right, y + 90f, countPaint)
            if (i < songs.lastIndex) {
                drawHairline(canvas, left, right, y + rowH - 8f)
            }
            y += rowH
        }

        drawSwaraFooter(canvas, w, h, markWhite, period)
    }

    // ============================================================================================
    // 3. FINAL SUMMARY — CLEAN ARCHIVAL WRAP CARD
    // ============================================================================================
    private fun drawArchivalSummaryCard(
        context: Context,
        canvas: Canvas,
        w: Int,
        h: Int,
        stats: ListeningStats,
        userName: String,
        topGenre: String,
        heroBmp: Bitmap?,
        artistBmps: List<Bitmap?>,
        songBmps: List<Bitmap?>,
        markWhite: Bitmap?,
    ) {
        canvas.drawColor(BG_CANVAS)
        val left = 72f
        val right = w - 72f
        val period = formatPeriodLabel(stats)
        val cleanName = userName.trim().ifBlank { "Pendengar Swara" }
        drawHeader(canvas, left, right, "Ringkasan $cleanName", period)

        // Top stats strip (Total Minutes + Top Genre + Hero Cover)
        val topCard = RectF(left, 268f, right, 560f)
        canvas.drawRoundRect(topCard, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BG_SURFACE })
        canvas.drawRoundRect(topCard, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.6f; color = BORDER_HAIRLINE
        })

        val coverRect = RectF(topCard.left + 26f, topCard.top + 26f, topCard.left + 266f, topCard.top + 266f)
        if (heroBmp != null) {
            val clip = Path().apply { addRoundRect(coverRect, 14f, 14f, Path.Direction.CW) }
            canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, heroBmp, coverRect); canvas.restore()
        } else {
            canvas.drawRoundRect(coverRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BG_PLACEHOLDER })
        }

        val totalMins = (stats.totalMs / 60_000L).coerceAtLeast(1L)
        val minsStr = NumberFormat.getIntegerInstance(Locale("id", "ID")).format(totalMins)
        val statX = coverRect.right + 32f
        val statMaxW = topCard.right - statX - 28f
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bigNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ACCENT_WARM
            textSize = 68f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = -0.02f
        }
        val genrePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 32f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText("Waktu mendengarkan", statX, topCard.top + 68f, labelPaint)
        canvas.drawText("$minsStr menit", statX, topCard.top + 144f, bigNumPaint)
        canvas.drawText("Genre utama: ${trimText(topGenre, genrePaint, statMaxW - 140f)}", statX, topCard.top + 216f, genrePaint)

        // Two clean archival columns: 5 Artis Teratas & 5 Lagu Teratas
        val colGap = 24f
        val colW = (right - left - colGap) / 2f
        val listTop = 602f
        val listBottom = 1710f
        val leftCol = RectF(left, listTop, left + colW, listBottom)
        val rightCol = RectF(leftCol.right + colGap, listTop, right, listBottom)

        for (c in listOf(leftCol, rightCol)) {
            canvas.drawRoundRect(c, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BG_SURFACE })
            canvas.drawRoundRect(c, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.6f; color = BORDER_HAIRLINE
            })
        }

        val colHeadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ACCENT_WARM
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rowNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val rowMainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 27f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val rowSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_SECONDARY
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        canvas.drawText("Artis teratas", leftCol.left + 26f, leftCol.top + 58f, colHeadPaint)
        drawHairline(canvas, leftCol.left + 26f, leftCol.right - 26f, leftCol.top + 82f)
        val artists = stats.topArtists.take(5)
        artists.forEachIndexed { i, a ->
            val ry = leftCol.top + 114f + i * 194f
            val ar = RectF(leftCol.left + 26f, ry, leftCol.left + 118f, ry + 92f)
            val bmp = artistBmps.getOrNull(i)
            if (bmp != null) {
                val clip = Path().apply { addRoundRect(ar, 10f, 10f, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, bmp, ar); canvas.restore()
            } else {
                canvas.drawRoundRect(ar, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BG_PLACEHOLDER })
            }
            val tx = ar.right + 18f
            val mw = leftCol.right - tx - 22f
            canvas.drawText(String.format(Locale.US, "%02d", i + 1), tx, ar.top + 26f, rowNumPaint)
            canvas.drawText(trimText(a.name, rowMainPaint, mw), tx, ar.top + 62f, rowMainPaint)
            canvas.drawText("${a.plays}× diputar", tx, ar.top + 94f, rowSubPaint)
            if (i < artists.lastIndex) {
                drawHairline(canvas, leftCol.left + 26f, leftCol.right - 26f, ry + 144f)
            }
        }

        canvas.drawText("Lagu teratas", rightCol.left + 26f, rightCol.top + 58f, colHeadPaint)
        drawHairline(canvas, rightCol.left + 26f, rightCol.right - 26f, rightCol.top + 82f)
        val songs = stats.topSongs.take(5)
        songs.forEachIndexed { i, s ->
            val ry = rightCol.top + 114f + i * 194f
            val sr = RectF(rightCol.left + 26f, ry, rightCol.left + 118f, ry + 92f)
            val bmp = songBmps.getOrNull(i)
            if (bmp != null) {
                val clip = Path().apply { addRoundRect(sr, 10f, 10f, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, bmp, sr); canvas.restore()
            } else {
                canvas.drawRoundRect(sr, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BG_PLACEHOLDER })
            }
            val tx = sr.right + 18f
            val mw = rightCol.right - tx - 22f
            canvas.drawText(String.format(Locale.US, "%02d", i + 1), tx, sr.top + 26f, rowNumPaint)
            canvas.drawText(trimText(s.title, rowMainPaint, mw), tx, sr.top + 62f, rowMainPaint)
            canvas.drawText(trimText(s.artistName, rowSubPaint, mw), tx, sr.top + 94f, rowSubPaint)
            if (i < songs.lastIndex) {
                drawHairline(canvas, rightCol.left + 26f, rightCol.right - 26f, ry + 144f)
            }
        }

        drawSwaraFooter(canvas, w, h, markWhite, "Swara Wrap · $period")
    }

    private fun resolveFallbackGenre(stats: ListeningStats): String {
        val topArtist = stats.topArtists.firstOrNull()?.name.orEmpty()
        return if (topArtist.isNotBlank()) "Pop & Hits" else "Musik Favorit"
    }

    private fun drawCenterCropBitmap(canvas: Canvas, bmp: Bitmap, dst: RectF) {
        val bw = bmp.width.toFloat().coerceAtLeast(1f)
        val bh = bmp.height.toFloat().coerceAtLeast(1f)
        val scale = maxOf(dst.width() / bw, dst.height() / bh)
        val sw = bw * scale
        val sh = bh * scale
        val dx = dst.centerX() - sw / 2f
        val dy = dst.centerY() - sh / 2f
        canvas.save()
        canvas.clipRect(dst)
        canvas.drawBitmap(bmp, null, RectF(dx, dy, dx + sw, dy + sh), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
    }

    private fun trimText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var s = text
        while (s.length > 1 && paint.measureText("$s…") > maxWidth) {
            s = s.dropLast(1)
        }
        return "$s…"
    }

    fun writeTempPng(context: Context, bitmap: Bitmap, prefix: String): File? = runCatching {
        val dir = File(context.cacheDir, "swara_share").apply { mkdirs() }
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val f = File(dir, "${prefix}_$ts.png")
        FileOutputStream(f).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        f
    }.getOrNull()

    fun saveToGallery(context: Context, bitmap: Bitmap, prefix: String): Boolean = runCatching {
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val name = "${prefix}_$ts.png"
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Swara")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Swara").apply { mkdirs() }
            val file = File(dir, name)
            FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
            true
        }
    }.getOrDefault(false)
}
