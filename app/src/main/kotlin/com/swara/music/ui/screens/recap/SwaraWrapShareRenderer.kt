package com.swara.music.ui.screens.recap

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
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
    private val cardCache = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()

    suspend fun renderCard(
        context: Context,
        stats: ListeningStats,
        userName: String,
        kind: WrapShareCardKind,
        topGenreName: String? = null,
        highRes4k: Boolean = false,
    ): Bitmap = withContext(Dispatchers.IO) {
        val cacheKey = "${kind.name}_${stats.range.year}_${stats.range.label}_${stats.totalMs}_${stats.topSongs.firstOrNull()?.id.orEmpty()}_${highRes4k}"
        cardCache[cacheKey]?.takeIf { !it.isRecycled }?.let { return@withContext it }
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
                context, canvas, 1080, 1920, stats, userName, resolvedGenre, artistBmps, songBmps, markWhite,
            )
        }
        canvas.restore()
        cardCache[cacheKey] = out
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
        val raw = stats.range.label.trim().replaceFirstChar { if (it.isLowerCase()) it.titlecase(localeId) else it.toString() }
        val yearStr = stats.range.year.toString()
        return when {
            raw.contains(yearStr) -> raw
            raw.contains("Sepanjang", ignoreCase = true) ||
                raw.contains("Minggu", ignoreCase = true) ||
                raw.contains("Week", ignoreCase = true) ||
                raw.contains("All", ignoreCase = true) -> raw
            else -> "$raw $yearStr"
        }
    }

    private fun drawHairline(canvas: Canvas, left: Float, right: Float, y: Float) {
        canvas.drawLine(
            left,
            y,
            right,
            y,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x33FFFFFF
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
            color = 0xFFFFD6A5.toInt()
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
            color = 0xBBFFFFFF.toInt()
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
        val grad = android.graphics.LinearGradient(
            0f, 0f, w.toFloat() * 0.25f, h.toFloat(),
            intArrayOf(0xFF1F242B.toInt(), 0xFF333942.toInt(), 0xFF17191E.toInt()),
            floatArrayOf(0f, 0.5f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = grad })
        val left = 84f
        val right = w - 84f
        val period = formatPeriodLabel(stats)

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xEEFFFFFF.toInt()
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Swara Wrap • $period", left, 132f, metaPaint)
        canvas.drawText("Swara", right, 132f, brandPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 72f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = -0.025f
        }
        canvas.drawText(context.getString(R.string.swara_wrap_card_top5_artists), left, 248f, titlePaint)

        val artists = stats.topArtists.take(5)
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 86f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 46f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xAAFFFFFF.toInt()
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        var y = 390f
        val rowH = 260f
        val avatarSize = 180f
        artists.forEachIndexed { i, artist ->
            val bmp = artistBmps.getOrNull(i)
            val centerY = y + avatarSize / 2f
            numPaint.color = if (i == 0) 0xFF8FB8FF.toInt() else 0x88FFFFFF.toInt()
            canvas.drawText("${i + 1}", left, centerY + 30f, numPaint)

            val cx = left + 100f
            val avatarRect = RectF(cx, y, cx + avatarSize, y + avatarSize)
            if (bmp != null) {
                val clip = Path().apply { addOval(avatarRect, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, bmp, avatarRect); canvas.restore()
            } else {
                canvas.drawOval(avatarRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22FFFFFF })
            }
            val textX = avatarRect.right + 36f
            val maxW = right - textX
            canvas.drawText(trimText(artist.name, namePaint, maxW), textX, centerY - 2f, namePaint)
            canvas.drawText("${artist.plays}× diputar", textX, centerY + 42f, subPaint)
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
        val grad = android.graphics.LinearGradient(
            0f, 0f, w.toFloat() * 0.25f, h.toFloat(),
            intArrayOf(0xFF282B36.toInt(), 0xFF3E3548.toInt(), 0xFF19181F.toInt()),
            floatArrayOf(0f, 0.5f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = grad })
        val left = 84f
        val right = w - 84f
        val period = formatPeriodLabel(stats)

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xEEFFFFFF.toInt()
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Swara Wrap • $period", left, 132f, metaPaint)
        canvas.drawText("Swara", right, 132f, brandPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 72f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = -0.025f
        }
        canvas.drawText(context.getString(R.string.swara_wrap_card_top5_songs), left, 248f, titlePaint)

        val songs = stats.topSongs.take(5)
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 82f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val songPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 42f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xBBFFFFFF.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        var y = 390f
        val rowH = 260f
        val artSize = 180f
        songs.forEachIndexed { i, song ->
            val bmp = songBmps.getOrNull(i)
            val centerY = y + artSize / 2f
            numPaint.color = if (i == 0) 0xFF9EE493.toInt() else 0x88FFFFFF.toInt()
            canvas.drawText("${i + 1}", left, centerY + 28f, numPaint)

            val cx = left + 100f
            val artRect = RectF(cx, y, cx + artSize, y + artSize)
            if (bmp != null) {
                val clip = Path().apply { addRoundRect(artRect, 22f, 22f, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, bmp, artRect); canvas.restore()
            } else {
                canvas.drawRoundRect(artRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22FFFFFF })
            }
            val textX = artRect.right + 34f
            val maxW = right - textX
            canvas.drawText(trimText(song.title, songPaint, maxW), textX, centerY - 6f, songPaint)
            canvas.drawText(trimText(song.artistName, artistPaint, maxW), textX, centerY + 42f, artistPaint)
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
        topGenreName: String?,
        artistBitmaps: List<Bitmap?>,
        songBitmaps: List<Bitmap?>,
        markWhite: Bitmap?,
    ) {
        val left = 64f
        val right = w - 64f
        val periodLabel = formatPeriodLabel(stats)

        // Deep Swara Crimson Editorial Gradient (BitChord-inspired, Swara original)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(0xFF6B0F28.toInt(), 0xFF430A1B.toInt(), 0xFF1D060E.toInt()),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Top Header: Swara Wrap • <Period> (left) & Swara Mark + Brand (right)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 44f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(trimText("Swara Wrap • $periodLabel", headerPaint, w - 340f), left, 126f, headerPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 38f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Swara", right, 124f, brandPaint)
        if (markWhite != null) {
            val brandW = brandPaint.measureText("Swara")
            val iconRect = RectF(right - brandW - 56f, 88f, right - brandW - 14f, 130f)
            canvas.drawBitmap(markWhite, null, iconRect, Paint(Paint.FILTER_BITMAP_FLAG))
        }

        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB8FFFFFF.toInt()
            textSize = 22f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("${userName.uppercase(Locale("id", "ID"))} • PENDENGAR SWARA", left, 168f, subHeaderPaint)

        // Giant Minutes Hero
        val minutes = (stats.totalMs / 60_000L).coerceAtLeast(1L)
        val bigNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 148f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(minutes.toString(), left, 344f, bigNumPaint)

        val bigLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xE6FFFFFF.toInt()
            textSize = 26f
            letterSpacing = 0.10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("MENIT DIDENGARKAN", left, 392f, bigLabelPaint)

        val countsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB3FFFFFF.toInt()
            textSize = 25f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(
            "${stats.plays} putar • ${stats.songCount} lagu • ${stats.artistCount} artis",
            left,
            436f,
            countsPaint,
        )

        // Two-Column Section: LAGU TERATAS (left) & ARTIS TERATAS (right)
        val colGap = 36f
        val colW = (right - left - colGap) / 2f
        val rightX = left + colW + colGap
        val secLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB8FFFFFF.toInt()
            textSize = 23f
            letterSpacing = 0.10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val sectionY = 524f
        canvas.drawText("LAGU TERATAS", left, sectionY, secLabelPaint)
        canvas.drawText("ARTIS TERATAS", rightX, sectionY, secLabelPaint)

        val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFF6B8B.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val itemTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val itemSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB3FFFFFF.toInt()
            textSize = 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF.toInt() }

        val rowStep = 112f
        val rowStartY = 562f
        val thumbSize = 84f

        stats.topSongs.take(5).forEachIndexed { i, song ->
            val y = rowStartY + i * rowStep
            canvas.drawText("${i + 1}", left, y + 52f, rankPaint)
            val thumbRect = RectF(left + 36f, y, left + 36f + thumbSize, y + thumbSize)
            val bmp = songBitmaps.getOrNull(i)
            val save = canvas.save()
            val clipPath = Path().apply { addRoundRect(thumbRect, 14f, 14f, Path.Direction.CW) }
            canvas.clipPath(clipPath)
            if (bmp != null) drawCenterCropBitmap(canvas, bmp, thumbRect) else canvas.drawRect(thumbRect, placeholderPaint)
            canvas.restoreToCount(save)

            val tx = thumbRect.right + 16f
            val maxTw = (left + colW) - tx
            canvas.drawText(trimText(song.title, itemTitlePaint, maxTw), tx, y + 36f, itemTitlePaint)
            val sMin = (song.playTimeMs / 60_000L).coerceAtLeast(1L)
            canvas.drawText(trimText("${song.artistName} • $sMin mnt", itemSubPaint, maxTw), tx, y + 68f, itemSubPaint)
        }

        stats.topArtists.take(5).forEachIndexed { i, artist ->
            val y = rowStartY + i * rowStep
            canvas.drawText("${i + 1}", rightX, y + 52f, rankPaint)
            val thumbRect = RectF(rightX + 36f, y, rightX + 36f + thumbSize, y + thumbSize)
            val bmp = artistBitmaps.getOrNull(i)
            val save = canvas.save()
            val clipPath = Path().apply { addOval(thumbRect, Path.Direction.CW) }
            canvas.clipPath(clipPath)
            if (bmp != null) drawCenterCropBitmap(canvas, bmp, thumbRect) else canvas.drawRect(thumbRect, placeholderPaint)
            canvas.restoreToCount(save)

            val tx = thumbRect.right + 16f
            val maxTw = right - tx
            canvas.drawText(trimText(artist.name, itemTitlePaint, maxTw), tx, y + 36f, itemTitlePaint)
            val aMin = (artist.playTimeMs / 60_000L).coerceAtLeast(1L)
            canvas.drawText("$aMin mnt", tx, y + 68f, itemSubPaint)
        }

        // ALBUM TERATAS (3 square covers)
        val albumSecY = 1196f
        canvas.drawText("ALBUM TERATAS", left, albumSecY, secLabelPaint)
        val albums = stats.topAlbums.take(3)
        val albGap = 32f
        val albSize = (right - left - albGap * 2f) / 3f
        val albTop = albumSecY + 34f
        albums.forEachIndexed { idx, alb ->
            val ax = left + idx * (albSize + albGap)
            val rect = RectF(ax, albTop, ax + albSize, albTop + albSize)
            val save = canvas.save()
            val clipPath = Path().apply { addRoundRect(rect, 20f, 20f, Path.Direction.CW) }
            canvas.clipPath(clipPath)
            val bmp = songBitmaps.getOrNull(idx) ?: artistBitmaps.getOrNull(idx)
            if (bmp != null) drawCenterCropBitmap(canvas, bmp, rect) else canvas.drawRect(rect, placeholderPaint)
            canvas.restoreToCount(save)
            canvas.drawText(trimText(alb.title, itemTitlePaint, albSize), ax, rect.bottom + 36f, itemTitlePaint)
            canvas.drawText(trimText(alb.artistName, itemSubPaint, albSize), ax, rect.bottom + 66f, itemSubPaint)
        }

        // GENRE TERATAS pills
        val genreSecY = albTop + albSize + 136f
        canvas.drawText("GENRE TERATAS", left, genreSecY, secLabelPaint)
        val genreList = listOfNotNull(
            topGenreName?.takeIf { it.isNotBlank() },
            resolveFallbackGenre(stats),
            "Pop",
            "Indie",
        ).distinct().take(3)

        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x2EFFFFFF.toInt() }
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        var gx = left
        val gy = genreSecY + 28f
        genreList.forEach { g ->
            val tw = pillTextPaint.measureText(g)
            val pw = tw + 52f
            val ph = 60f
            val rect = RectF(gx, gy, gx + pw, gy + ph)
            canvas.drawRoundRect(rect, ph / 2f, ph / 2f, pillBgPaint)
            canvas.drawText(g, gx + 26f, gy + 40f, pillTextPaint)
            gx += pw + 18f
        }

        // Clean Local Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x99FFFFFF.toInt()
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText("Dihitung di perangkat ini dengan Swara", left, h - 72f, footerPaint)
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
