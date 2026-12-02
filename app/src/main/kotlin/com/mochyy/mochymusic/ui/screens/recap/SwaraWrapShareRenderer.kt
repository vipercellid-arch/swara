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
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.utils.SwaraAppState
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
import java.time.LocalDate
import java.util.Date
import java.util.Locale

enum class WrapShareCardKind(val label: String) {
    TEMPLATE_CHECKERED("Editorial"),
    TEMPLATE_CASSETTE("Retro"),
    TOP5_ARTISTS("5 Artis Teratas"),
    TOP5_SONGS("5 Lagu Teratas"),
    RECEIPT("Struk Swara"),
}

/**
 * Renderer PNG Swara Wrap Mingguan v1.0.17:
 * - Fast timeout-protected parallel image loading (fixes "Menyiapkan..." hang on Top 5 Artists)
 * - Template 1 (Editorial Checkered): framed Top Artist #1 + bold vertical year + 2-column Top 5 + Minutes & Genre + Swara logo
 * - Template 2 (Retro Cassette Gradient): pastel gradient + weekly range + Cassette & Persona + 2-column circular Artists & square Tracks + Swara logo
 * - Dedicated Top 5 Artists & Top 5 Songs spotlight cards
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

        val markWhite = loadDrawableBitmap(context, R.drawable.ic_swara_mark_white, 56)
        val markDark = loadDrawableBitmap(context, R.drawable.ic_swara_mark_dark, 56)

        val artistUrls = stats.topArtists.take(5).map { it.thumbnailUrl }
        val songUrls = stats.topSongs.take(5).map { it.thumbnailUrl }

        val (artistBmps, songBmps) = coroutineScope {
            val aDef = async {
                artistUrls.map { u -> async { loadBitmapFast(u) } }.awaitAll()
            }
            val sDef = async {
                songUrls.map { u -> async { loadBitmapFast(u) } }.awaitAll()
            }
            aDef.await() to sDef.await()
        }

        val heroArtistBmp = artistBmps.firstOrNull { it != null } ?: songBmps.firstOrNull { it != null }
        val heroSongBmp = songBmps.firstOrNull { it != null } ?: artistBmps.firstOrNull { it != null }

        when (kind) {
            WrapShareCardKind.TEMPLATE_CHECKERED -> drawEditorialCheckeredTemplate(
                canvas, 1080, 1920, stats, heroArtistBmp, markDark,
            )
            WrapShareCardKind.TEMPLATE_CASSETTE -> drawRetroCassetteTemplate(
                canvas, 1080, 1920, stats, artistBmps, songBmps, markDark,
            )
            WrapShareCardKind.TOP5_ARTISTS -> drawTop5ArtistsCard(
                canvas, 1080, 1920, stats, userName, heroArtistBmp, artistBmps, markWhite,
            )
            WrapShareCardKind.TOP5_SONGS -> drawTop5SongsCard(
                canvas, 1080, 1920, stats, userName, heroSongBmp, songBmps, markWhite,
            )
            WrapShareCardKind.RECEIPT -> drawEditorialCheckeredTemplate(
                canvas, 1080, 1920, stats, heroArtistBmp, markDark,
            )
        }
        canvas.restore()
        out
    }

    private suspend fun loadBitmapFast(url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        return withTimeoutOrNull(4200L) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 3000
                        readTimeout = 3500
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Mozilla/5.0")
                    }
                    try {
                        if (conn.responseCode in 200..299) {
                            conn.inputStream.use { stream ->
                                BitmapFactory.decodeStream(stream)
                            }
                        } else {
                            null
                        }
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull()
            }
        }
    }

    private fun loadDrawableBitmap(context: Context, resId: Int, sizePx: Int): Bitmap? = runCatching {
        val raw = BitmapFactory.decodeResource(context.resources, resId) ?: return@runCatching null
        Bitmap.createScaledBitmap(raw, sizePx, sizePx, true)
    }.getOrNull()

    // ============================================================================================
    // TEMPLATE 1: EDITORIAL CHECKERED (Framed Top Artist #1 + Vertical Year + 2-Col Top 5 + Swara)
    // ============================================================================================
    private fun drawEditorialCheckeredTemplate(
        canvas: Canvas,
        w: Int,
        h: Int,
        stats: ListeningStats,
        heroArtistBmp: Bitmap?,
        markDark: Bitmap?,
    ) {
        val paper = 0xFFF4F3EE.toInt()
        val ink = 0xFF121214.toInt()
        val muted = 0xFF4F4F56.toInt()
        val gold = 0xFFE5BF0A.toInt()
        canvas.drawColor(paper)

        // Checkered geometric backdrop behind top artist frame
        val checkTop = 0f
        val checkBottom = 920f
        val tile = 78f
        val darkTile = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF18181B.toInt() }
        val lightTile = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paper }
        var row = 0
        var cy = checkTop
        while (cy < checkBottom) {
            var col = 0
            var cx = 220f
            while (cx < w) {
                val isDark = (row + col) % 2 == 0
                canvas.drawRect(cx, cy, cx + tile, (cy + tile).coerceAtMost(checkBottom), if (isDark) darkTile else lightTile)
                cx += tile
                col++
            }
            cy += tile
            row++
        }

        // Bold stylized vertical Month Name on the left edge (auto-sized to fit cleanly)
        val monthLabel = stats.range.label.uppercase(Locale("id", "ID")).ifBlank { "SWARA" }
        var monthSize = 188f
        val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = -0.04f
            textSize = monthSize
        }
        while (monthSize > 86f && measurePaint.measureText(monthLabel) > 790f) {
            monthSize -= 6f
            measurePaint.textSize = monthSize
        }
        val monthFill = Paint(measurePaint).apply { color = gold }
        val monthStroke = Paint(measurePaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = ink
        }
        canvas.save()
        canvas.translate(182f, 52f)
        canvas.rotate(90f)
        canvas.drawText(monthLabel, 0f, 0f, monthFill)
        canvas.drawText(monthLabel, 0f, 0f, monthStroke)
        canvas.restore()

        // Diagonal accent line across bottom of checkered area
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            strokeWidth = 4.5f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(0f, 895f, w.toFloat(), 895f, linePaint)

        // Framed large Top Artist #1 portrait
        val frameRect = RectF(224f, 82f, 976f, 834f)
        canvas.drawRect(frameRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1DB954.toInt() })
        if (heroArtistBmp != null) {
            drawCenterCropBitmap(canvas, heroArtistBmp, frameRect)
        } else {
            canvas.drawRect(frameRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF23252C.toInt() })
            val init = stats.topArtists.firstOrNull()?.name?.take(1)?.uppercase() ?: "S"
            canvas.drawText(
                init,
                frameRect.centerX(),
                frameRect.centerY() + 86f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 240f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                },
            )
        }
        canvas.drawRect(frameRect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = ink
        })

        // Two-column Top Artists & Top Songs
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 31f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val itemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 38f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val leftX = 82f
        val rightX = 564f
        val colW = 446f
        val listTop = 1002f

        canvas.drawText("Artis Teratas", leftX, listTop, labelPaint)
        canvas.drawText("Lagu Teratas", rightX, listTop, labelPaint)

        val artists = stats.topArtists.take(5)
        val songs = stats.topSongs.take(5)
        for (i in 0 until 5) {
            val rowY = listTop + 72f + i * 68f
            artists.getOrNull(i)?.let { a ->
                canvas.drawText("${i + 1}  ${trimText(a.name, itemPaint, colW - 44f)}", leftX, rowY, itemPaint)
            }
            songs.getOrNull(i)?.let { s ->
                canvas.drawText("${i + 1}  ${trimText(s.title, itemPaint, colW - 44f)}", rightX, rowY, itemPaint)
            }
        }

        // Minutes Listened & Top Genre / Peak Day
        val statTop = 1484f
        val bigStatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 68f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = -0.02f
        }
        val totalMins = (stats.totalMs / 60_000L).coerceAtLeast(1L)
        val minsFormatted = NumberFormat.getIntegerInstance(Locale("id", "ID")).format(totalMins)
        canvas.drawText("Menit Didengar", leftX, statTop, labelPaint)
        canvas.drawText(minsFormatted, leftX, statTop + 82f, bigStatPaint)

        val topPersona = resolveTopPersonaLabel(stats)
        canvas.drawText("Persona Musik", rightX, statTop, labelPaint)
        val fitPersonaPaint = Paint(bigStatPaint)
        while (fitPersonaPaint.textSize > 34f && fitPersonaPaint.measureText(topPersona) > colW) {
            fitPersonaPaint.textSize -= 2f
        }
        canvas.drawText(topPersona, rightX, statTop + 76f, fitPersonaPaint)

        // Bottom branding: Official Swara dark mark + "Swara" + Weekly Period Range (zero Spotify)
        val footY = 1806f
        val swaraTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 42f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        if (markDark != null) {
            val iconCircle = RectF(leftX, footY - 60f, leftX + 74f, footY + 14f)
            canvas.drawOval(iconCircle, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink })
            val whiteMark = Bitmap.createBitmap(markDark.width, markDark.height, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(markDark.width * markDark.height)
            markDark.getPixels(pixels, 0, markDark.width, 0, 0, markDark.width, markDark.height)
            for (idx in pixels.indices) {
                val a = (pixels[idx] ushr 24) and 0xFF
                pixels[idx] = (a shl 24) or 0xFFFFFF
            }
            whiteMark.setPixels(pixels, 0, markDark.width, 0, 0, markDark.width, markDark.height)
            val insetRect = RectF(iconCircle.left + 12f, iconCircle.top + 12f, iconCircle.right - 12f, iconCircle.bottom - 12f)
            canvas.drawBitmap(whiteMark, null, insetRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.drawText("Swara", iconCircle.right + 18f, footY - 8f, swaraTextPaint)
        } else {
            canvas.drawText("Swara", leftX, footY - 8f, swaraTextPaint)
        }

        val weekLabel = "${stats.range.label.uppercase(Locale("id", "ID"))} ${stats.range.year}"
        val periodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            letterSpacing = 0.06f
        }
        canvas.drawText("SWARA WRAP · $weekLabel", w - 82f, footY - 12f, periodPaint)
    }

    // ============================================================================================
    // TEMPLATE 2: RETRO CASSETTE GRADIENT (Pastel + Weekly Date + Persona + 2-Col Photos + Swara)
    // ============================================================================================
    private fun drawRetroCassetteTemplate(
        canvas: Canvas,
        w: Int,
        h: Int,
        stats: ListeningStats,
        artistBmps: List<Bitmap?>,
        songBmps: List<Bitmap?>,
        markDark: Bitmap?,
    ) {
        // Dreamy pastel multi-stop gradient (soft indigo -> sky blue -> sage green -> warm lavender)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(0xFF9BB4E8.toInt(), 0xFFB8C7EE.toInt(), 0xFFA2C9B7.toInt(), 0xFF9BB7E2.toInt()),
                floatArrayOf(0f, 0.35f, 0.72f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Soft warm corner glows
        canvas.drawCircle(w * 0.88f, h * 0.14f, 440f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.88f, h * 0.14f, 440f, 0x99F3D7F0.toInt(), 0x00F3D7F0, Shader.TileMode.CLAMP)
        })
        canvas.drawCircle(w * 0.2f, h * 0.86f, 480f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.2f, h * 0.86f, 480f, 0x8899D18B.toInt(), 0x0099D18B, Shader.TileMode.CLAMP)
        })

        val ink = 0xFF14151B.toInt()
        val subInk = 0xFF2B2D38.toInt()

        // Top-left Weekly Swara Wrap date
        val weekDate = "${stats.range.label} ${stats.range.year}"
        canvas.drawText(
            weekDate,
            64f,
            190f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 48f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            },
        )
        canvas.drawText(
            "Swara Wrap",
            64f,
            238f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = subInk
                textSize = 27f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            },
        )

        // Retro Cassette + Headphones vector emblem (left side below date)
        drawRetroCassetteEmblem(canvas, 250f, 540f)

        // Right-side Music Persona
        val (personaTitle, personaDesc) = resolvePersonaCopy(stats)
        val pX = 534f
        canvas.drawText(
            "Karakter musikku",
            pX,
            436f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = subInk
                textSize = 28f
            },
        )
        canvas.drawText(
            trimText(personaTitle, Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 42f; typeface = Typeface.DEFAULT_BOLD }, 480f),
            pX,
            492f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 42f
                typeface = Typeface.DEFAULT_BOLD
            },
        )
        drawWrappedText(
            canvas,
            personaDesc,
            pX,
            548f,
            480f,
            36f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = subInk
                textSize = 26f
            },
            maxLines = 4,
        )

        // Two-column Top Artists (circular photos) & Top Tracks (square covers)
        val colTop = 948f
        val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 40f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rowNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val leftX = 64f
        val rightX = 552f
        canvas.drawText("Artis teratas", leftX, colTop, headPaint)
        canvas.drawText("Lagu teratas", rightX, colTop, headPaint)

        val artists = stats.topArtists.take(5)
        val songs = stats.topSongs.take(5)
        val thumbSize = 112f
        val rowPitch = 132f

        for (i in 0 until 5) {
            val ry = colTop + 44f + i * rowPitch
            // Left: circular artist photo + name
            artists.getOrNull(i)?.let { a ->
                val aRect = RectF(leftX, ry, leftX + thumbSize, ry + thumbSize)
                val bmp = artistBmps.getOrNull(i)
                if (bmp != null) {
                    val clip = Path().apply { addOval(aRect, Path.Direction.CW) }
                    canvas.save()
                    canvas.clipPath(clip)
                    drawCenterCropBitmap(canvas, bmp, aRect)
                    canvas.restore()
                } else {
                    canvas.drawOval(aRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF282B36.toInt() })
                    canvas.drawText(
                        a.name.take(1).uppercase(),
                        aRect.centerX(),
                        aRect.centerY() + 14f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.WHITE; textSize = 40f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
                        },
                    )
                }
                canvas.drawText(trimText(a.name, rowNamePaint, 344f), aRect.right + 18f, aRect.centerY() + 10f, rowNamePaint)
            }

            // Right: square song cover + title
            songs.getOrNull(i)?.let { s ->
                val sRect = RectF(rightX, ry, rightX + thumbSize, ry + thumbSize)
                val bmp = songBmps.getOrNull(i)
                if (bmp != null) {
                    val clip = Path().apply { addRoundRect(sRect, 14f, 14f, Path.Direction.CW) }
                    canvas.save()
                    canvas.clipPath(clip)
                    drawCenterCropBitmap(canvas, bmp, sRect)
                    canvas.restore()
                } else {
                    canvas.drawRoundRect(sRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF282B36.toInt() })
                }
                canvas.drawText(trimText(s.title, rowNamePaint, 340f), sRect.right + 18f, sRect.centerY() + 10f, rowNamePaint)
            }
        }

        // Total time bottom-left above Swara logo
        val totalMins = (stats.totalMs / 60_000L).coerceAtLeast(1L)
        val minsFormatted = NumberFormat.getIntegerInstance(Locale("id", "ID")).format(totalMins)
        canvas.drawText(
            "Total waktu",
            leftX,
            1704f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 36f; typeface = Typeface.DEFAULT_BOLD },
        )
        canvas.drawText(
            "$minsFormatted menit",
            leftX,
            1758f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = subInk; textSize = 34f },
        )

        // Official Swara logo + "Swara" bottom-left (replacing YouTube Music!)
        val footY = 1852f
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 42f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        if (markDark != null) {
            val circle = RectF(leftX, footY - 52f, leftX + 62f, footY + 10f)
            canvas.drawOval(circle, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink })
            val whiteMark = Bitmap.createBitmap(markDark.width, markDark.height, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(markDark.width * markDark.height)
            markDark.getPixels(pixels, 0, markDark.width, 0, 0, markDark.width, markDark.height)
            for (idx in pixels.indices) {
                val a = (pixels[idx] ushr 24) and 0xFF
                pixels[idx] = (a shl 24) or 0xFFFFFF
            }
            whiteMark.setPixels(pixels, 0, markDark.width, 0, 0, markDark.width, markDark.height)
            val inner = RectF(circle.left + 10f, circle.top + 10f, circle.right - 10f, circle.bottom - 10f)
            canvas.drawBitmap(whiteMark, null, inner, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.drawText("Swara", circle.right + 14f, footY - 6f, brandPaint)
        } else {
            canvas.drawText("Swara", leftX, footY - 6f, brandPaint)
        }
    }

    private fun drawRetroCassetteEmblem(canvas: Canvas, cx: Float, cy: Float) {
        // Decorative retro triangle accent behind cassette
        val tri = Path().apply {
            moveTo(cx + 120f, cy - 170f)
            lineTo(cx - 155f, cy + 40f)
            lineTo(cx + 135f, cy + 165f)
            close()
        }
        canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx - 150f, cy - 170f, cx + 140f, cy + 165f, 0xFFFF4D94.toInt(), 0xFF42E8C8.toInt(), Shader.TileMode.CLAMP)
        })

        // Cassette body tilted slightly
        canvas.save()
        canvas.rotate(-14f, cx, cy + 40f)
        val body = RectF(cx - 148f, cy - 36f, cx + 148f, cy + 144f)
        canvas.drawRoundRect(body, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1A1696.toInt() })
        canvas.drawRoundRect(body, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 5f; color = 0xFF0E0C44.toInt()
        })
        // Cassette pastel label
        val label = RectF(body.left + 22f, body.top + 22f, body.right - 22f, body.top + 114f)
        canvas.drawRoundRect(label, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(label.left, label.top, label.right, label.bottom, 0xFFFEE58A.toInt(), 0xFFF7A8D8.toInt(), Shader.TileMode.CLAMP)
        })
        // Tape window + two reels
        val win = RectF(label.left + 32f, label.top + 28f, label.right - 32f, label.bottom - 18f)
        canvas.drawRoundRect(win, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF141418.toInt() })
        canvas.drawCircle(win.left + 44f, win.centerY(), 17f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawCircle(win.right - 44f, win.centerY(), 17f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawCircle(win.left + 44f, win.centerY(), 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF141418.toInt() })
        canvas.drawCircle(win.right - 44f, win.centerY(), 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF141418.toInt() })
        canvas.restore()

        // Retro orange headphones resting on top
        val band = RectF(cx - 108f, cy - 160f, cx + 108f, cy + 40f)
        canvas.drawArc(band, 195f, 150f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 14f; color = 0xFF232532.toInt(); strokeCap = Paint.Cap.ROUND
        })
        canvas.drawCircle(cx - 98f, cy - 58f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF8811.toInt() })
        canvas.drawCircle(cx - 32f, cy - 36f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF9B26.toInt() })
    }

    // ============================================================================================
    // SPOTLIGHT CARDS: TOP 5 SONGS & TOP 5 ARTISTS (Non-blocking, uses pre-fetched bitmaps!)
    // ============================================================================================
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
                0f, 0f, 0f, h.toFloat(),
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
        val iconSize = 42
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

    private fun drawTop5SongsCard(
        canvas: Canvas,
        w: Int,
        h: Int,
        stats: ListeningStats,
        userName: String,
        heroBmp: Bitmap?,
        songBmps: List<Bitmap?>,
        markBmp: Bitmap?,
    ) {
        val weekLabel = "${stats.range.label.uppercase(Locale("id", "ID"))} ${stats.range.year}"
        drawAmbientBackdrop(canvas, w, h, heroBmp)
        drawEditorialHeader(canvas, w, "5 Lagu Teratas", "SWARA WRAP · $weekLabel", userName)

        val songs = stats.topSongs.take(5)
        val first = songs.firstOrNull()
        if (first != null) {
            val heroCard = RectF(76f, 326f, w - 76f, 706f)
            canvas.drawRoundRect(heroCard, 40f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x80161822.toInt() })
            canvas.drawRoundRect(heroCard, 40f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = 0x45FFFFFF })

            val artRect = RectF(heroCard.left + 38f, heroCard.top + 48f, heroCard.left + 322f, heroCard.top + 332f)
            val b0 = songBmps.firstOrNull() ?: heroBmp
            if (b0 != null) {
                val clip = Path().apply { addRoundRect(artRect, 28f, 28f, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, b0, artRect); canvas.restore()
            } else {
                canvas.drawRoundRect(artRect, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF232532.toInt() })
            }

            val tx = artRect.right + 36f
            val maxW = heroCard.right - tx - 32f
            val chipRect = RectF(tx, heroCard.top + 66f, tx + 168f, heroCard.top + 114f)
            canvas.drawRoundRect(chipRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            canvas.drawText("#1 TERATAS", chipRect.centerX(), chipRect.centerY() + 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0A0A0D.toInt(); textSize = 22f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
            })

            val hTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 44f; typeface = Typeface.DEFAULT_BOLD }
            val hSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt(); textSize = 29f }
            canvas.drawText(trimText(first.title, hTitle, maxW), tx, heroCard.top + 190f, hTitle)
            canvas.drawText(trimText(first.artistName, hSub, maxW), tx, heroCard.top + 240f, hSub)
            val mins = (first.playTimeMs / 60_000L).coerceAtLeast(1L)
            canvas.drawText("$mins menit didengarkan", tx, heroCard.top + 296f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x88FFFFFF.toInt(); textSize = 24f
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
            val bmp = songBmps.getOrNull(i + 1)
            if (bmp != null) {
                val clip = Path().apply { addRoundRect(artRect, 20f, 20f, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, bmp, artRect); canvas.restore()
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

    private fun drawTop5ArtistsCard(
        canvas: Canvas,
        w: Int,
        h: Int,
        stats: ListeningStats,
        userName: String,
        heroBmp: Bitmap?,
        artistBmps: List<Bitmap?>,
        markBmp: Bitmap?,
    ) {
        val weekLabel = "${stats.range.label.uppercase(Locale("id", "ID"))} ${stats.range.year}"
        drawAmbientBackdrop(canvas, w, h, heroBmp)
        drawEditorialHeader(canvas, w, "5 Artis Teratas", "SWARA WRAP · $weekLabel", userName)

        val artists = stats.topArtists.take(5)
        val first = artists.firstOrNull()
        if (first != null) {
            val heroCard = RectF(76f, 326f, w - 76f, 706f)
            canvas.drawRoundRect(heroCard, 40f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x80161822.toInt() })
            canvas.drawRoundRect(heroCard, 40f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = 0x45FFFFFF })

            val artRect = RectF(heroCard.left + 38f, heroCard.top + 48f, heroCard.left + 322f, heroCard.top + 332f)
            val b0 = artistBmps.firstOrNull() ?: heroBmp
            if (b0 != null) {
                val clip = Path().apply { addOval(artRect, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, b0, artRect); canvas.restore()
            } else {
                canvas.drawOval(artRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF232532.toInt() })
            }

            val tx = artRect.right + 36f
            val maxW = heroCard.right - tx - 32f
            val chipRect = RectF(tx, heroCard.top + 74f, tx + 186f, heroCard.top + 122f)
            canvas.drawRoundRect(chipRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            canvas.drawText("#1 FAVORITMU", chipRect.centerX(), chipRect.centerY() + 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF0A0A0D.toInt(); textSize = 22f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
            })

            val hTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 46f; typeface = Typeface.DEFAULT_BOLD }
            val mins = (first.playTimeMs / 60_000L).coerceAtLeast(1L)
            canvas.drawText(trimText(first.name, hTitle, maxW), tx, heroCard.top + 206f, hTitle)
            canvas.drawText("$mins menit bulan ini", tx, heroCard.top + 266f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xB3FFFFFF.toInt(); textSize = 26f
            })
        }

        val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 35f; typeface = Typeface.DEFAULT_BOLD }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xA8FFFFFF.toInt(); textSize = 24f }
        val rankP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x80FFFFFF.toInt(); textSize = 32f; typeface = Typeface.DEFAULT_BOLD }

        var y = 746f
        artists.drop(1).forEachIndexed { i, artist ->
            val card = RectF(76f, y, w - 76f, y + 216f)
            canvas.drawRoundRect(card, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x6E12131A })
            canvas.drawRoundRect(card, 32f, 32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f; color = 0x28FFFFFF })

            canvas.drawText("0${i + 2}", card.left + 32f, card.centerY() + 12f, rankP)
            val artRect = RectF(card.left + 112f, card.top + 36f, card.left + 256f, card.top + 180f)
            val bmp = artistBmps.getOrNull(i + 1)
            if (bmp != null) {
                val clip = Path().apply { addOval(artRect, Path.Direction.CW) }
                canvas.save(); canvas.clipPath(clip); drawCenterCropBitmap(canvas, bmp, artRect); canvas.restore()
            } else {
                canvas.drawOval(artRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF22232D.toInt() })
            }

            val tx = artRect.right + 28f
            val maxW = card.right - tx - 32f
            val mins = (artist.playTimeMs / 60_000L).coerceAtLeast(1L)
            canvas.drawText(trimText(artist.name, nameP, maxW), tx, card.centerY() - 4f, nameP)
            canvas.drawText("$mins menit didengarkan", tx, card.centerY() + 36f, subP)
            y += 242f
        }
        drawFooterWatermark(canvas, w, h, markBmp)
    }

    private fun resolvePeakHour(stats: ListeningStats): Int {
        val nonZeroBest = (1..23).filter { it < stats.hourMs.size && stats.hourMs[it] > 0L }
            .maxByOrNull { stats.hourMs[it] }
        if (nonZeroBest != null) return nonZeroBest
        val zeroVal = stats.hourMs.getOrNull(0) ?: 0L
        return if (zeroVal > 0L) 0 else java.time.LocalTime.now().hour
    }

    private fun resolvePersonaCopy(stats: ListeningStats): Pair<String, String> = when (resolvePeakHour(stats)) {
        in 5..11 -> "Penikmat Pagi" to "Kamu paling sering menyalakan Swara di pagi hari untuk memulai aktivitas penuh energi."
        in 12..17 -> "Pengiring Produktif" to "Siang hingga sore hari adalah waktu andalanmu ditemani alunan musik favorit."
        in 18..22 -> "Penjelajah Senja" to "Malam hari jadi momen terbaikmu menikmati lagu-lagu pilihan tanpa gangguan."
        else -> "Begadang Melodi" to "Saat dunia mulai sunyi tengah malam, Swara tetap setia menemani suasana hatimu."
    }

    private fun resolveTopPersonaLabel(stats: ListeningStats): String = resolvePersonaCopy(stats).first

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

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint,
        maxLines: Int,
    ) {
        val words = text.split(" ")
        var line = ""
        var y = startY
        var count = 0
        for (w in words) {
            val cand = if (line.isEmpty()) w else "$line $w"
            if (paint.measureText(cand) <= maxWidth) {
                line = cand
            } else {
                canvas.drawText(line, x, y, paint)
                count++
                if (count >= maxLines) return
                y += lineHeight
                line = w
            }
        }
        if (line.isNotEmpty() && count < maxLines) {
            canvas.drawText(line, x, y, paint)
        }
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
