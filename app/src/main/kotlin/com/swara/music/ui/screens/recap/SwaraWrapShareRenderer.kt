package com.swara.music.ui.screens.recap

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
 * Renderer PNG Swara Wrap v1.2.1:
 * - TOP5_ARTISTS: Gaya kapsul vertikal miring bertumpuk halus (1-5) di atas latar foto Artis #1 buram seperti kaca (frosted glass)
 * - TOP5_SONGS: Gaya daftar editorial (#1-#5) + kolase kipas 5 cover album di bawah, latar cover Lagu #1 buram seperti kaca
 * - FINAL_SUMMARY: 1 kartu ringkasan final langsung jadi (tanpa opsi pilih template) berisi 5 Artis Teratas, 5 Lagu Teratas, Total Menit bulan itu, & Top Genre di atas latar frosted glass + logo resmi Swara
 */
object SwaraWrapShareRenderer {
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
            WrapShareCardKind.TOP5_ARTISTS -> drawCapsuleTop5ArtistsCard(
                context,
                canvas, 1080, 1920, stats, heroArtistBmp, artistBmps, markWhite,
            )
            WrapShareCardKind.TOP5_SONGS -> drawFanCollageTop5SongsCard(
                context,
                canvas, 1080, 1920, stats, heroSongBmp, songBmps, markWhite,
            )
            WrapShareCardKind.FINAL_SUMMARY,
            WrapShareCardKind.RECEIPT,
            -> drawFinalSummaryGlassCard(
                context,
                canvas, 1080, 1920, stats, userName, resolvedGenre, heroArtistBmp, artistBmps, songBmps, markWhite,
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
        val raw = BitmapFactory.decodeResource(context.resources, resId) ?: return@runCatching null
        Bitmap.createScaledBitmap(raw, sizePx, sizePx, true)
    }.getOrNull()

    /** Frosted glass blurred artwork backdrop matching Swara Dark OLED aesthetic */
    private fun drawFrostedGlassBackdrop(canvas: Canvas, w: Int, h: Int, heroBmp: Bitmap?) {
        canvas.drawColor(0xFF0A0A0E.toInt())
        if (heroBmp != null) {
            // Two-stage blur for authentic frosted-glass silkiness
            val tiny1 = Bitmap.createScaledBitmap(heroBmp, 36, 64, true)
            val tiny2 = Bitmap.createScaledBitmap(tiny1, 18, 32, true)
            val blurred = Bitmap.createScaledBitmap(tiny2, w, h, true)
            canvas.drawBitmap(
                blurred,
                0f,
                0f,
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 195 },
            )
        }
        // Rich dark frosted-glass gradient veil
        val veil = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(0xC207070B.toInt(), 0x7A090A10.toInt(), 0xB8080A0F.toInt(), 0xEE050609.toInt()),
                floatArrayOf(0f, 0.32f, 0.72f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), veil)

        // Subtle frosted glass light sheen
        val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.78f, h * 0.22f, w * 0.72f, 0x2AFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(w * 0.78f, h * 0.22f, w * 0.72f, sheen)
    }

    private fun drawSwaraFooter(canvas: Canvas, w: Int, h: Int, markWhite: Bitmap?, periodText: String) {
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xF2FFFFFF.toInt()
            textSize = 36f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.04f
        }
        val periodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xA8FFFFFF.toInt()
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.12f
            textAlign = Paint.Align.RIGHT
        }
        val y = h - 72f
        val leftX = 76f
        if (markWhite != null) {
            val r = RectF(leftX, y - 34f, leftX + 42f, y + 8f)
            canvas.drawBitmap(markWhite, null, r, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.drawText("Swara", r.right + 14f, y, brandPaint)
        } else {
            canvas.drawText("Swara", leftX, y, brandPaint)
        }
        canvas.drawText(periodText, w - 76f, y - 4f, periodPaint)
    }

    private fun drawSwaraFooterCentered(canvas: Canvas, w: Int, h: Int, markWhite: Bitmap?) {
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xF2FFFFFF.toInt()
            textSize = 36f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.04f
        }
        val textW = brandPaint.measureText("Swara")
        val iconSize = if (markWhite != null) 42f else 0f
        val gap = if (markWhite != null) 14f else 0f
        val totalW = iconSize + gap + textW
        val startX = (w - totalW) / 2f
        val y = h - 72f
        if (markWhite != null) {
            val r = RectF(startX, y - 34f, startX + iconSize, y + 8f)
            canvas.drawBitmap(markWhite, null, r, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.drawText("Swara", r.right + gap, y, brandPaint)
        } else {
            canvas.drawText("Swara", startX, y, brandPaint)
        }
    }

    // ============================================================================================
    // 1. TOP 5 ARTISTS — AIRBUDS CAPSULE STACK + FROSTED GLASS TOP ARTIST BACKDROP
    // ============================================================================================
    private fun drawCapsuleTop5ArtistsCard(
        context: Context,
        canvas: Canvas,
        w: Int,
        h: Int,
        stats: ListeningStats,
        heroBmp: Bitmap?,
        artistBmps: List<Bitmap?>,
        markWhite: Bitmap?,
    ) {
        drawFrostedGlassBackdrop(canvas, w, h, heroBmp)

        val monthText = "${stats.range.label.uppercase(Locale("id", "ID"))} ${stats.range.year}"
        // Top header bar
        val topBrand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val topPeriod = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB8FFFFFF.toInt()
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            letterSpacing = 0.08f
        }
        canvas.drawText(
            context.getString(R.string.swara_wrap_card_top5_artists),
            78f,
            196f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xE6FFFFFF.toInt()
                textSize = 44f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                letterSpacing = 0.16f
            },
        )

        val artists = stats.topArtists.take(5)
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 148f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB8FFFFFF.toInt()
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        // Draw overlapping slightly-tilted vertical capsules from #1 to #5
        val capW = 244f
        val capH = 336f
        val capLeft = 204f
        val startY = 308f
        val pitchY = 264f

        artists.forEachIndexed { idx, artist ->
            val cyTop = startY + idx * pitchY
            val capRect = RectF(capLeft, cyTop, capLeft + capW, cyTop + capH)

            // Huge bold rank number to the left of capsule
            canvas.drawText("${idx + 1}", 82f, capRect.centerY() + 48f, numPaint)

            // Tilted vertical capsule with subtle frosted border & drop shadow
            canvas.save()
            canvas.rotate(8f, capRect.centerX(), capRect.centerY())
            val clip = Path().apply { addRoundRect(capRect, capW / 2f, capW / 2f, Path.Direction.CW) }
            canvas.drawRoundRect(
                RectF(capRect.left, capRect.top + 8f, capRect.right, capRect.bottom + 8f),
                capW / 2f,
                capW / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 },
            )
            val bmp = artistBmps.getOrNull(idx)
            if (bmp != null) {
                canvas.save()
                canvas.clipPath(clip)
                drawCenterCropBitmap(canvas, bmp, capRect)
                canvas.restore()
            } else {
                canvas.drawRoundRect(capRect, capW / 2f, capW / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF22242E.toInt() })
                canvas.drawText(
                    artist.name.take(1).uppercase(),
                    capRect.centerX(),
                    capRect.centerY() + 34f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE; textSize = 96f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
                    },
                )
            }
            canvas.drawRoundRect(capRect, capW / 2f, capW / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 3f; color = 0x44FFFFFF
            })
            canvas.restore()

            // Artist name & listens/minutes to the right
            val textX = capRect.right + 44f
            val maxW = w - textX - 58f
            val mins = (artist.playTimeMs / 60_000L).coerceAtLeast(1L)
            canvas.drawText(trimText(artist.name, namePaint, maxW), textX, capRect.centerY() - 8f, namePaint)
            canvas.drawText(context.getString(R.string.swara_wrap_card_mins_listened, mins), textX, capRect.centerY() + 42f, subPaint)
        }

        drawSwaraFooterCentered(canvas, w, h, markWhite)
    }

    // ============================================================================================
    // 2. TOP 5 SONGS — EDITORIAL LIST + BOTTOM FAN COLLAGE + FROSTED GLASS TOP SONG BACKDROP
    // ============================================================================================
    private fun drawFanCollageTop5SongsCard(
        context: Context,
        canvas: Canvas,
        w: Int,
        h: Int,
        stats: ListeningStats,
        heroBmp: Bitmap?,
        songBmps: List<Bitmap?>,
        markWhite: Bitmap?,
    ) {
        drawFrostedGlassBackdrop(canvas, w, h, heroBmp)

        val monthText = "${stats.range.label.uppercase(Locale("id", "ID"))} ${stats.range.year}"
        canvas.drawText(
            context.getString(R.string.swara_wrap_card_my_top5_songs),
            w / 2f,
            214f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 70f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                letterSpacing = -0.02f
            },
        )

        val songs = stats.topSongs.take(5)
        val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 54f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 39f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 29f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val startY = 392f
        val rowPitch = 192f
        val thumbSize = 140f

        songs.forEachIndexed { idx, song ->
            val y = startY + idx * rowPitch
            canvas.drawText("#${idx + 1}", 64f, y + thumbSize * 0.62f, rankPaint)

            val artRect = RectF(186f, y, 186f + thumbSize, y + thumbSize)
            val bmp = songBmps.getOrNull(idx)
            if (bmp != null) {
                val clip = Path().apply { addRoundRect(artRect, 14f, 14f, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, bmp, artRect); canvas.restore()
            } else {
                canvas.drawRoundRect(artRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF232530.toInt() })
            }
            canvas.drawRoundRect(artRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 2f; color = 0x4DFFFFFF
            })

            val tx = artRect.right + 30f
            val maxW = w - tx - 56f
            canvas.drawText(trimText(song.title, titlePaint, maxW), tx, y + thumbSize * 0.44f, titlePaint)
            canvas.drawText(trimText(song.artistName, artistPaint, maxW), tx, y + thumbSize * 0.78f, artistPaint)
        }

        // Bottom Fanned Album Collage (5 tilted album covers across bottom edge)
        val fanCentersX = floatArrayOf(110f, 326f, 540f, 756f, 972f)
        val fanAngles = floatArrayOf(7f, -4f, 5f, -7f, 6f)
        val fanSize = 278f
        val fanBaseY = 1714f
        for (i in 0 until 5) {
            val bmp = songBmps.getOrNull(i) ?: heroBmp
            val cx = fanCentersX[i]
            val rect = RectF(cx - fanSize / 2f, fanBaseY - fanSize / 2f, cx + fanSize / 2f, fanBaseY + fanSize / 2f)
            canvas.save()
            canvas.rotate(fanAngles[i], cx, fanBaseY)
            canvas.drawRect(
                RectF(rect.left - 4f, rect.top - 4f, rect.right + 4f, rect.bottom + 4f),
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 },
            )
            if (bmp != null) {
                drawCenterCropBitmap(canvas, bmp, rect)
            } else {
                canvas.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1F212B.toInt() })
            }
            canvas.restore()
        }

        // Subtle dark vignette at very bottom so Swara watermark stays razor-sharp over the collage
        canvas.drawRect(
            0f, h - 180f, w.toFloat(), h.toFloat(),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, h - 180f, 0f, h.toFloat(), 0x00000000, 0xCC06060A.toInt(), Shader.TileMode.CLAMP)
            },
        )
        drawSwaraFooterCentered(canvas, w, h, markWhite)
    }

    // ============================================================================================
    // 3. FINAL SUMMARY — 1 DIRECT CARD (5 ARTISTS + 5 SONGS + TOTAL MINUTES + TOP GENRE + GLASS)
    // ============================================================================================
    private fun drawFinalSummaryGlassCard(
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
        drawFrostedGlassBackdrop(canvas, w, h, heroBmp)

        val monthText = "${stats.range.label.uppercase(Locale("id", "ID"))} ${stats.range.year}"
        val leftX = 72f

        // Header pill + Hero Spotlight
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 23f; typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.14f
        }
        val badgeText = "SWARA WRAP · $monthText"
        val bw = badgePaint.measureText(badgeText) + 52f
        val pill = RectF(leftX, 86f, leftX + bw, 138f)
        canvas.drawRoundRect(pill, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFFFFF })
        canvas.drawRoundRect(pill, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f; color = 0x45FFFFFF })
        canvas.drawText(badgeText, pill.left + 26f, pill.centerY() + 8f, badgePaint)

        // Hero Frosted Glass Card with Top Artist #1 Photo + Name + User
        val heroCard = RectF(leftX, 174f, w - leftX, 558f)
        canvas.drawRoundRect(heroCard, 40f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x6E12131B })
        canvas.drawRoundRect(heroCard, 40f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = 0x3DFFFFFF })

        val photoRect = RectF(heroCard.left + 32f, heroCard.top + 32f, heroCard.left + 352f, heroCard.bottom - 32f)
        if (heroBmp != null) {
            val clip = Path().apply { addRoundRect(photoRect, 28f, 28f, Path.Direction.CW) }
            canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, heroBmp, photoRect); canvas.restore()
        } else {
            canvas.drawRoundRect(photoRect, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF232532.toInt() })
        }

        val hx = photoRect.right + 34f
        val hMaxW = heroCard.right - hx - 30f
        canvas.drawText(context.getString(R.string.swara_wrap_card_top_artist_month), hx, heroCard.top + 104f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xA8FFFFFF.toInt(); textSize = 23f; typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.12f
        })
        val topArtistName = stats.topArtists.firstOrNull()?.name ?: userName.ifBlank { "Swara" }
        val heroTitleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 52f; typeface = Typeface.DEFAULT_BOLD }
        while (heroTitleP.textSize > 34f && heroTitleP.measureText(topArtistName) > hMaxW) heroTitleP.textSize -= 2f
        canvas.drawText(trimText(topArtistName, heroTitleP, hMaxW), hx, heroCard.top + 178f, heroTitleP)

        val topSongTitle = stats.topSongs.firstOrNull()?.title.orEmpty()
        if (topSongTitle.isNotBlank()) {
            canvas.drawText(context.getString(R.string.swara_wrap_card_top_song_prefix, trimText(topSongTitle, Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 27f }, hMaxW - 105f)), hx, heroCard.top + 236f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xCCFFFFFF.toInt(); textSize = 27f
            })
        }
        canvas.drawText(context.getString(R.string.swara_wrap_card_recap_by, userName.ifBlank { "Swara" }), hx, heroCard.bottom - 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x8CFFFFFF.toInt(); textSize = 25f
        })

        // Two-Column Frosted Glass Lists: Top 5 Artists (left) & Top 5 Songs (right)
        val colGap = 24f
        val colW = (w - leftX * 2 - colGap) / 2f
        val listCardTop = 594f
        val listCardBottom = 1358f
        val leftCard = RectF(leftX, listCardTop, leftX + colW, listCardBottom)
        val rightCard = RectF(leftCard.right + colGap, listCardTop, w - leftX, listCardBottom)

        for (c in listOf(leftCard, rightCard)) {
            canvas.drawRoundRect(c, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x6E12131B })
            canvas.drawRoundRect(c, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f; color = 0x33FFFFFF })
        }

        val colHead = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB8FFFFFF.toInt(); textSize = 26f; typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.08f }
        val rowText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 29f; typeface = Typeface.DEFAULT_BOLD }
        val rowSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99FFFFFF.toInt(); textSize = 22f }

        canvas.drawText(context.getString(R.string.swara_wrap_card_top5_artists), leftCard.left + 28f, leftCard.top + 58f, colHead)
        canvas.drawText(context.getString(R.string.swara_wrap_card_top5_songs), rightCard.left + 28f, rightCard.top + 58f, colHead)

        val artists = stats.topArtists.take(5)
        val songs = stats.topSongs.take(5)
        val thumb = 92f
        val pitch = 132f
        val itemStart = listCardTop + 88f

        for (i in 0 until 5) {
            val ry = itemStart + i * pitch
            // Artist row
            artists.getOrNull(i)?.let { a ->
                val ar = RectF(leftCard.left + 28f, ry, leftCard.left + 28f + thumb, ry + thumb)
                val bmp = artistBmps.getOrNull(i)
                if (bmp != null) {
                    val clip = Path().apply { addOval(ar, Path.Direction.CW) }
                    canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, bmp, ar); canvas.restore()
                } else {
                    canvas.drawOval(ar, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF252734.toInt() })
                }
                val tx = ar.right + 18f
                val mw = leftCard.right - tx - 22f
                canvas.drawText("${i + 1}. ${trimText(a.name, rowText, mw - 38f)}", tx, ar.centerY() - 2f, rowText)
                val m = (a.playTimeMs / 60_000L).coerceAtLeast(1L)
                canvas.drawText(context.getString(R.string.swara_wrap_mins_unit, m), tx, ar.centerY() + 30f, rowSub)
            }
            // Song row
            songs.getOrNull(i)?.let { s ->
                val sr = RectF(rightCard.left + 28f, ry, rightCard.left + 28f + thumb, ry + thumb)
                val bmp = songBmps.getOrNull(i)
                if (bmp != null) {
                    val clip = Path().apply { addRoundRect(sr, 16f, 16f, Path.Direction.CW) }
                    canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, bmp, sr); canvas.restore()
                } else {
                    canvas.drawRoundRect(sr, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF252734.toInt() })
                }
                val tx = sr.right + 18f
                val mw = rightCard.right - tx - 22f
                canvas.drawText("${i + 1}. ${trimText(s.title, rowText, mw - 38f)}", tx, sr.centerY() - 2f, rowText)
                canvas.drawText(trimText(s.artistName, rowSub, mw), tx, sr.centerY() + 30f, rowSub)
            }
        }

        // Bottom Stats Frosted Glass Row: Total Menit Didengar & Genre Teratas
        val statTop = 1396f
        val statBottom = 1666f
        val statLeft = RectF(leftX, statTop, leftX + colW, statBottom)
        val statRight = RectF(statLeft.right + colGap, statTop, w - leftX, statBottom)
        for (c in listOf(statLeft, statRight)) {
            canvas.drawRoundRect(c, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x7A141620 })
            canvas.drawRoundRect(c, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f; color = 0x3AFFFFFF })
        }

        val totalMins = (stats.totalMs / 60_000L).coerceAtLeast(1L)
        val minsStr = NumberFormat.getIntegerInstance(Locale("id", "ID")).format(totalMins)
        canvas.drawText(context.getString(R.string.swara_wrap_card_mins_head), statLeft.left + 32f, statLeft.top + 66f, colHead)
        canvas.drawText(minsStr, statLeft.left + 32f, statLeft.top + 164f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 78f; typeface = Typeface.DEFAULT_BOLD; letterSpacing = -0.02f
        })
        canvas.drawText(context.getString(R.string.swara_wrap_card_mins_in, stats.range.label), statLeft.left + 32f, statLeft.bottom - 38f, rowSub)

        canvas.drawText(context.getString(R.string.swara_wrap_card_top_genre), statRight.left + 32f, statRight.top + 66f, colHead)
        val genrePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 62f; typeface = Typeface.DEFAULT_BOLD; letterSpacing = -0.02f
        }
        val maxGW = statRight.width() - 64f
        while (genrePaint.textSize > 32f && genrePaint.measureText(topGenre) > maxGW) {
            genrePaint.textSize -= 2f
        }
        canvas.drawText(trimText(topGenre, genrePaint, maxGW), statRight.left + 32f, statRight.top + 162f, genrePaint)
        canvas.drawText(context.getString(R.string.swara_wrap_card_fav_month), statRight.left + 32f, statRight.bottom - 38f, rowSub)

        drawSwaraFooter(canvas, w, h, markWhite, "SWARA WRAP · $monthText")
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
