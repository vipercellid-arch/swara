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
    STATS_SUMMARY("Ringkasan Statistik"),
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
        topGenres: List<String> = emptyList(),
        highRes4k: Boolean = false,
    ): Bitmap = withContext(Dispatchers.IO) {
        val cacheKey = "${kind.name}_${stats.range.kind.name}_${stats.range.year}_${stats.range.label}_${stats.totalMs}_${stats.topSongs.firstOrNull()?.id.orEmpty()}_${highRes4k}"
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
        val albumUrls = if (kind == WrapShareCardKind.STATS_SUMMARY) {
            stats.topAlbums.take(3).map { it.thumbnailUrl }
        } else {
            emptyList()
        }

        val (artistBmps, songBmps, albumBmps) = coroutineScope {
            val aDef = async { artistUrls.map { u -> async { loadBitmapFast(u) } }.awaitAll() }
            val sDef = async { songUrls.map { u -> async { loadBitmapFast(u) } }.awaitAll() }
            val alDef = async { albumUrls.map { u -> async { loadBitmapFast(u) } }.awaitAll() }
            Triple(aDef.await(), sDef.await(), alDef.await())
        }

        val heroArtistBmp = artistBmps.firstOrNull { it != null } ?: songBmps.firstOrNull { it != null }
        val heroSongBmp = songBmps.firstOrNull { it != null } ?: artistBmps.firstOrNull { it != null }
        val resolvedGenre = topGenreName?.takeIf { it.isNotBlank() } ?: topGenres.firstOrNull() ?: resolveFallbackGenre(stats)
        val resolvedGenres = if (topGenres.isNotEmpty()) topGenres.take(4) else listOf(resolvedGenre)

        when (kind) {
            WrapShareCardKind.TOP5_ARTISTS -> drawArchivalTopArtistsCard(
                context, canvas, 1080, 1920, stats, heroArtistBmp, artistBmps, markWhite,
            )
            WrapShareCardKind.TOP5_SONGS -> drawArchivalTopSongsCard(
                context, canvas, 1080, 1920, stats, heroSongBmp, songBmps, markWhite,
            )
            WrapShareCardKind.STATS_SUMMARY -> drawStatsCrimsonCard(
                canvas, 1080, 1920, stats, resolvedGenres, artistBmps, songBmps, albumBmps, markWhite,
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
        val left = 72f
        val right = w - 72f
        val periodLabel = formatPeriodLabel(stats)
        val minutes = (stats.totalMs / 60_000L).coerceAtLeast(1L)
        val topGenre = topGenreName?.takeIf { it.isNotBlank() } ?: resolveFallbackGenre(stats)

        // Full-Bleed Editorial Poster v2.7.1: #1 Artist Hero Banner + Deep Emerald-Slate Body (zero empty top gap)
        val nf = NumberFormat.getIntegerInstance(Locale("id", "ID"))
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat() * 0.25f, h.toFloat(),
                intArrayOf(0xFF0A141E.toInt(), 0xFF0B2E3C.toInt(), 0xFF06131C.toInt()),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Full-bleed top hero collage banner (0..640px)
        val heroBannerH = 640f
        val heroRect = RectF(0f, 0f, w.toFloat(), heroBannerH)
        val heroBmp = artistBitmaps.firstOrNull { it != null } ?: songBitmaps.firstOrNull { it != null }
        if (heroBmp != null) {
            drawCenterCropBitmap(canvas, heroBmp, heroRect)
        }
        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, heroBannerH,
                intArrayOf(0x55000000, 0x770A141E, 0xFF0A141E.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(heroRect, scrimPaint)

        // Top-left: "SWARA WRAP · <Periode>"
        val topLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF9DF7E5.toInt()
            textSize = 30f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(trimText("SWARA WRAP · ${periodLabel.uppercase(Locale.ROOT)}", topLabelPaint, w - 340f), left, 108f, topLabelPaint)

        // Top-right: Swara logo + brand
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Swara", right, 108f, brandPaint)
        if (markWhite != null) {
            val brandW = brandPaint.measureText("Swara")
            val iconRect = RectF(right - brandW - 50f, 76f, right - brandW - 12f, 114f)
            canvas.drawBitmap(markWhite, null, iconRect, Paint(Paint.FILTER_BITMAP_FLAG))
        }

        // Hero Artist #1 Title resting cleanly on bottom of banner
        val heroTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val heroTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 78f
            letterSpacing = -0.025f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val heroSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB8FFFFFF.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val topArtistName = stats.topArtists.firstOrNull()?.name ?: periodLabel
        canvas.drawText("ARTIS #1 · $periodLabel", left, 472f, heroTagPaint)
        canvas.drawText(trimText(topArtistName, heroTitlePaint, right - left), left, 558f, heroTitlePaint)
        canvas.drawText(
            "${nf.format(stats.plays)} putaran · ${nf.format(stats.songCount)} lagu · ${nf.format(stats.artistCount)} artis",
            left,
            608f,
            heroSubPaint,
        )

        drawHairline(canvas, left, right, 654f)

        // Two-Column Clean List: 5 Artis Teratas (left) | 5 Lagu Teratas (right)
        val colGap = 44f
        val colW = (right - left - colGap) / 2f
        val rightX = left + colW + colGap

        val secLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF9DF7E5.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val colHeaderY = 724f
        canvas.drawText("5 Artis Teratas", left, colHeaderY, secLabelPaint)
        canvas.drawText("5 Lagu Teratas", rightX, colHeaderY, secLabelPaint)

        val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x77FFFFFF.toInt()
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val itemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val rowStep = 104f
        val rowStartY = 812f
        stats.topArtists.take(5).forEachIndexed { i, artist ->
            val y = rowStartY + i * rowStep
            canvas.drawText("${i + 1}", left, y, rankPaint)
            canvas.drawText(trimText(artist.name, itemPaint, colW - 44f), left + 44f, y, itemPaint)
        }
        stats.topSongs.take(5).forEachIndexed { i, song ->
            val y = rowStartY + i * rowStep
            canvas.drawText("${i + 1}", rightX, y, rankPaint)
            canvas.drawText(trimText(song.title, itemPaint, colW - 44f), rightX + 44f, y, itemPaint)
        }

        // Bottom Stats Row: Menit Mendengarkan (left) & Genre Teratas (right)
        drawHairline(canvas, left, right, 1384f)

        val statLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB3FFFFFF.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val statValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 82f
            letterSpacing = -0.02f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val statY = 1480f
        canvas.drawText("Menit Mendengarkan", left, statY, statLabelPaint)
        canvas.drawText(nf.format(minutes), left, statY + 102f, statValPaint)

        canvas.drawText("Genre Teratas", rightX, statY, statLabelPaint)
        canvas.drawText(trimText(topGenre, statValPaint, colW), rightX, statY + 102f, statValPaint)

        drawSwaraFooter(canvas, w, h, markWhite, "swaraapp.my.id")
    }

    // ============================================================================================
    // 4. STATS SCREEN SUMMARY — RICH CRIMSON/BURGUNDY CARD (BitChord-inspired)
    // ============================================================================================
    private fun drawStatsCrimsonCard(
        canvas: Canvas,
        w: Int,
        h: Int,
        stats: ListeningStats,
        genres: List<String>,
        artistBitmaps: List<Bitmap?>,
        songBitmaps: List<Bitmap?>,
        albumBitmaps: List<Bitmap?>,
        markWhite: Bitmap?,
    ) {
        val left = 68f
        val right = w - 68f
        val periodLabel = formatPeriodLabel(stats)
        val minutes = (stats.totalMs / 60_000L).coerceAtLeast(0L)
        val nf = NumberFormat.getIntegerInstance(Locale("id", "ID"))

        // Rich Crimson / Burgundy to Obsidian Dark Gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat() * 0.35f, h.toFloat(),
                intArrayOf(0xFF6B1426.toInt(), 0xFF3A0B18.toInt(), 0xFF14060A.toInt()),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Top Bar: Period + Swara Brand
        val periodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFB4C2.toInt()
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(trimText("Kilas Balik • $periodLabel", periodPaint, w - 320f), left, 114f, periodPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Swara", right, 114f, brandPaint)
        if (markWhite != null) {
            val brandW = brandPaint.measureText("Swara")
            val iconRect = RectF(right - brandW - 50f, 82f, right - brandW - 12f, 120f)
            canvas.drawBitmap(markWhite, null, iconRect, Paint(Paint.FILTER_BITMAP_FLAG))
        }

        // Hero Minutes Listened
        val heroSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val heroNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 96f
            letterSpacing = -0.03f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("Menit Mendengarkan", left, 198f, heroSubPaint)
        canvas.drawText(nf.format(minutes), left, 294f, heroNumPaint)
        val metaLine = "${nf.format(stats.plays)} putaran • ${nf.format(stats.songCount)} lagu • ${nf.format(stats.artistCount)} artis"
        canvas.drawText(metaLine, left, 344f, heroSubPaint)

        drawHairline(canvas, left, right, 384f)

        // 2-Column Rich List: Lagu Teratas (left, square covers) | Artis Teratas (right, circle avatars)
        val colGap = 40f
        val colW = (right - left - colGap) / 2f
        val rightX = left + colW + colGap

        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFB4C2.toInt()
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("Lagu Teratas", left, 444f, secPaint)
        canvas.drawText("Artis Teratas", rightX, 444f, secPaint)

        val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x88FFFFFF.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 27f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subItemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xA8FFFFFF.toInt()
            textSize = 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x28FFFFFF.toInt() }

        val rowStep = 122f
        val rowStartY = 486f
        val thumbSize = 84f

        stats.topSongs.take(5).forEachIndexed { i, song ->
            val top = rowStartY + i * rowStep
            canvas.drawText("${i + 1}", left, top + 52f, rankPaint)
            val artRect = RectF(left + 36f, top, left + 36f + thumbSize, top + thumbSize)
            val save = canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(artRect, 16f, 16f, Path.Direction.CW) })
            val bmp = songBitmaps.getOrNull(i)
            if (bmp != null) drawCenterCropBitmap(canvas, bmp, artRect) else canvas.drawRect(artRect, placeholderPaint)
            canvas.restoreToCount(save)

            val tx = artRect.right + 18f
            val maxTw = left + colW - tx
            canvas.drawText(trimText(song.title, titlePaint, maxTw), tx, top + 38f, titlePaint)
            canvas.drawText(trimText(song.artistName, subItemPaint, maxTw), tx, top + 68f, subItemPaint)
        }

        stats.topArtists.take(5).forEachIndexed { i, artist ->
            val top = rowStartY + i * rowStep
            canvas.drawText("${i + 1}", rightX, top + 52f, rankPaint)
            val avRect = RectF(rightX + 36f, top, rightX + 36f + thumbSize, top + thumbSize)
            val save = canvas.save()
            canvas.clipPath(Path().apply { addOval(avRect, Path.Direction.CW) })
            val bmp = artistBitmaps.getOrNull(i)
            if (bmp != null) drawCenterCropBitmap(canvas, bmp, avRect) else canvas.drawOval(avRect, placeholderPaint)
            canvas.restoreToCount(save)

            val tx = avRect.right + 18f
            val maxTw = right - tx
            canvas.drawText(trimText(artist.name, titlePaint, maxTw), tx, top + 38f, titlePaint)
            val artistMins = (artist.playTimeMs / 60_000L).coerceAtLeast(1L)
            canvas.drawText("$artistMins mnt", tx, top + 68f, subItemPaint)
        }

        // Album Teratas (3-cover row)
        var cursorY = rowStartY + 5 * rowStep + 22f
        if (stats.topAlbums.isNotEmpty()) {
            drawHairline(canvas, left, right, cursorY)
            cursorY += 54f
            canvas.drawText("Album Teratas", left, cursorY, secPaint)
            cursorY += 26f
            val albumCount = minOf(3, stats.topAlbums.size)
            val gap = 24f
            val cardW = (right - left - gap * 2f) / 3f
            val coverSize = minOf(cardW, 250f)
            for (i in 0 until albumCount) {
                val alb = stats.topAlbums[i]
                val ax = left + i * (cardW + gap)
                val rect = RectF(ax, cursorY, ax + coverSize, cursorY + coverSize)
                val save = canvas.save()
                canvas.clipPath(Path().apply { addRoundRect(rect, 22f, 22f, Path.Direction.CW) })
                val bmp = albumBitmaps.getOrNull(i)
                if (bmp != null) drawCenterCropBitmap(canvas, bmp, rect) else canvas.drawRect(rect, placeholderPaint)
                canvas.restoreToCount(save)
                canvas.drawText(trimText(alb.title, titlePaint, coverSize), ax, rect.bottom + 34f, titlePaint)
                canvas.drawText(trimText(alb.artistName, subItemPaint, coverSize), ax, rect.bottom + 62f, subItemPaint)
            }
            cursorY += coverSize + 96f
        }

        // Genre Teratas Chips
        val chipY = minOf(cursorY + 24f, h - 220f)
        canvas.drawText("Genre Teratas", left, chipY, secPaint)
        val chipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFFFFF.toInt() }
        val chipBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x44FFFFFF.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val chipText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 25f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        var cx = left
        val cyTop = chipY + 24f
        val chipH = 56f
        genres.take(4).forEach { g ->
            val label = trimText(g, chipText, 240f)
            val tw = chipText.measureText(label)
            val cw = tw + 44f
            if (cx + cw <= right) {
                val r = RectF(cx, cyTop, cx + cw, cyTop + chipH)
                canvas.drawRoundRect(r, 28f, 28f, chipBg)
                canvas.drawRoundRect(r, 28f, 28f, chipBorder)
                canvas.drawText(label, cx + 22f, cyTop + 37f, chipText)
                cx += cw + 16f
            }
        }

        drawSwaraFooter(canvas, w, h, markWhite, "swaraapp.my.id")
    }

    internal fun resolveFallbackGenre(stats: ListeningStats): String {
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
