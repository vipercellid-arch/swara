// RecapStoryPages.kt
//
// What each recap page shows. Every page is a pure function of its PageAnim (enter/exit 0..1) and
// the shared StoryState; nothing here starts an animation of its own.

package com.swara.music.ui.screens.recap

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.swara.music.R
import com.swara.music.ui.component.BlurEffectCache
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.ui.utils.resize
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

// ---------------------------------------------------------------------------------------------
// Shared bits

internal fun recapBold(
    size: Float,
    lineHeight: Float = size * 1.1f,
    tracking: Float = -0.035f * size,
    weight: FontWeight = FontWeight.Bold,
) = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp,
    color = Color.White,
)

private val MonoHint = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 20.sp, color = Color.White)

private fun Modifier.at(
    x: Float,
    y: Float,
): Modifier = offset { IntOffset(x.roundToInt(), y.roundToInt()) }

/** Line [index] of [count]: rises in (or slides in from [enterFromDp]) and slides out to [exitToDp]. */
private fun Modifier.lineMotion(
    anim: PageAnim,
    index: Int,
    count: Int,
    enterFromDp: Float = 0f,
    exitToDp: Float = -110f,
    riseDp: Float = 26f,
    drag: () -> Float = { 0f },
): Modifier =
    graphicsLayer {
        val e = easeOutCubic(stagger(anim.enter.value, index, count))
        val x = easeInCubic(stagger(anim.exit.value, index, count, length = 0.7f))
        alpha = e * (1f - x)
        translationX = (1f - e) * enterFromDp.dp.toPx() + x * exitToDp.dp.toPx() + drag()
        translationY = (1f - e) * riseDp.dp.toPx()
    }

/** A page group that slides away to the left, fading as it goes, as [exit] rises. */
private fun Modifier.slideAway(exit: () -> Float): Modifier =
    graphicsLayer {
        val x = exit()
        if (x <= 0f) return@graphicsLayer
        translationX = -easeInCubic(x) * size.width * 0.6f
        alpha = 1f - easeInCubic(((x - 0.1f) / 0.9f).coerceIn(0f, 1f))
    }

/** A page group that zooms out, blurs and fades as [exit] rises. */
private fun Modifier.zoomBlurOut(exit: () -> Float): Modifier =
    graphicsLayer {
        val x = exit()
        if (x <= 0f) return@graphicsLayer
        val e = easeInOutCubic(x)
        scaleX = 1f - 0.2f * e
        scaleY = 1f - 0.2f * e
        alpha = 1f - e
        renderEffect = BlurEffectCache.element(e * 70f)
    }

@Composable
private fun visible(vararg anims: PageAnim): Boolean {
    val state = remember(*anims) { derivedStateOf { anims.any { it.enter.value > 0f && it.exit.value < 1f } } }
    return state.value
}

@Composable
private fun Picture(
    url: String?,
    size: Int,
    modifier: Modifier,
    shape: Shape,
) {
    AsyncImage(
        model = url?.resize(size, size),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        placeholder = ColorPainter(Color(0x33FFFFFF)),
        error = ColorPainter(Color(0x33FFFFFF)),
        modifier =
            modifier
                .clip(shape)
                .background(Color(0x22FFFFFF)),
    )
}

// ---------------------------------------------------------------------------------------------

@Composable
internal fun StoryPages(
    s: StoryState,
    data: RecapStoryData,
    time: RecapTime,
) {
    val p = s.pages
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var shareKind by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<WrapShareCardKind?>(null) }
    var sharePreviewBmp by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<android.graphics.Bitmap?>(null) }
    var shareBusy by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    // Swara v2.1.10: Prefetch share cards in background so tapping Bagikan opens instantly without spinner
    androidx.compose.runtime.LaunchedEffect(data.stats, data.name, s.genres) {
        val topG = s.genres.firstOrNull()?.name
        listOf(
            WrapShareCardKind.TOP5_ARTISTS,
            WrapShareCardKind.TOP5_SONGS,
            WrapShareCardKind.FINAL_SUMMARY,
            WrapShareCardKind.RECEIPT,
        ).forEach { kind ->
            runCatching {
                SwaraWrapShareRenderer.renderCard(ctx, data.stats, data.name, kind, topGenreName = topG, highRes4k = false)
            }
        }
    }

    androidx.compose.runtime.LaunchedEffect(shareKind) {
        val k = shareKind
        s.shareDialogOpen = k != null
        if (k != null) {
            sharePreviewBmp = SwaraWrapShareRenderer.renderCard(
                ctx, data.stats, data.name, k,
                topGenreName = s.genres.firstOrNull()?.name,
                highRes4k = false,
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (visible(p[P_HEY])) HeyPage(s, data)
        if (visible(p[P_JOURNEY])) JourneyPage(s, data, time) { shareKind = WrapShareCardKind.FINAL_SUMMARY }
        if (visible(p[P_MONTH])) MonthPage(s, data, time)
        if (visible(p[P_WEEKDAY])) WeekdayPage(s, data, time)
        if (data.heroArtist != null && visible(p[P_ARTISTS], p[P_ARTIST])) ArtistSequence(s, data, time)
        if (visible(p[P_SONGS], p[P_MELODY], p[P_SONG])) SongSequence(s, data, time)
        if (visible(p[P_TOP5_ARTISTS])) Top5ArtistsPage(s, data) { shareKind = WrapShareCardKind.TOP5_ARTISTS }
        if (visible(p[P_TOP5_SONGS])) Top5SongsPage(s, data) { shareKind = WrapShareCardKind.TOP5_SONGS }
        if (visible(p[P_TOP5_ALBUMS])) Top5AlbumsPage(s, data)
        if (visible(p[P_EXPLORED])) ExploredPage(s, data)
        if (visible(p[P_TOP_GENRE])) TopGenrePage(s, data)
        if (visible(p[P_TOP5_GENRES])) Top5GenresPage(s, data)
        if (visible(p[P_PERSONA])) PersonaPage(s, data)
        if (visible(p[P_RECEIPT])) ReceiptPage(s, data) { shareKind = WrapShareCardKind.RECEIPT }
        if (visible(p[P_END])) EndPage(s, data, time)

        val activeKind = shareKind
        if (activeKind != null) {
            com.swara.music.ui.screens.poster.SwaraUnifiedShareDialog(
                previewBitmap = sharePreviewBmp,
                busy = shareBusy,
                showVideoOption = false,
                headerExtra = null,
                onShareTo = { targetPkgs, highRes4k, _ ->
                    scope.launch {
                        shareBusy = true
                        val bmp = SwaraWrapShareRenderer.renderCard(ctx, data.stats, data.name, activeKind, highRes4k = highRes4k)
                        val f = SwaraWrapShareRenderer.writeTempPng(ctx, bmp, "swara_wrap")
                        shareBusy = false
                        if (f != null) {
                            com.swara.music.ui.screens.poster.SwaraShareHelper.shareFile(ctx, f, "image/png", "Bagikan ${activeKind.label}", targetPkgs)
                        }
                    }
                },
                onSaveGallery = { highRes4k ->
                    scope.launch {
                        shareBusy = true
                        val bmp = SwaraWrapShareRenderer.renderCard(ctx, data.stats, data.name, activeKind, highRes4k = highRes4k)
                        val ok = SwaraWrapShareRenderer.saveToGallery(ctx, bmp, "Swara_Wrap")
                        shareBusy = false
                        com.swara.music.ui.component.TopToaster.show(
                            text = if (ok) "${activeKind.label} tersimpan ke Galeri" else "Gagal menyimpan gambar",
                            iconRes = R.drawable.ic_mochy_mark,
                        )
                    }
                },
                onDismiss = { shareKind = null },
            )
        }
    }
}

@Composable
private fun HeyPage(
    s: StoryState,
    data: RecapStoryData,
) {
    val anim = s.pages[P_HEY]
    val enterP = easeOutCubic(anim.enter.value.coerceIn(0f, 1f))
    val exitP = easeInCubic(anim.exit.value.coerceIn(0f, 1f))
    val isEn = remember { java.util.Locale.getDefault().language.equals("en", ignoreCase = true) }
    val covers = remember(data.songs) { data.songs.mapNotNull { it.thumbnailUrl }.distinct().take(12) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = enterP * (1f - exitP) },
    ) {
        // BitChord Replay-style tilted full-bleed album cover collage band across center
        if (covers.isNotEmpty()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .graphicsLayer {
                        rotationZ = -10f
                        scaleX = 1.18f
                        scaleY = 1.18f
                        alpha = 0.55f * enterP
                    },
            ) {
                for (rowIdx in 0 until 2) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        for (colIdx in 0 until 6) {
                            val url = covers[(rowIdx * 6 + colIdx) % covers.size]
                            Picture(
                                url = url,
                                size = 180,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                            )
                        }
                    }
                }
            }
        }

        // Top header
        Text(
            text = if (isEn) "Your ${data.monthName} ${data.stats.range.year} in Swara"
            else "${data.monthName} ${data.stats.range.year} di Swara",
            style = recapBold(24f, lineHeight = 28f, weight = FontWeight.ExtraBold),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 28.dp, end = 28.dp, top = 96.dp),
        )

        // Centered bold Month + Year hero
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    val sc = 0.82f + 0.18f * easeOutBack(enterP, 1.1f)
                    scaleX = sc
                    scaleY = sc
                },
        ) {
            Text(
                text = data.monthName,
                style = recapBold(48f, lineHeight = 52f, weight = FontWeight.ExtraBold),
                textAlign = TextAlign.Center,
            )
            Text(
                text = "${data.stats.range.year}",
                style = recapBold(32f, lineHeight = 36f, weight = FontWeight.Bold).copy(color = Color.White.copy(alpha = 0.85f)),
                textAlign = TextAlign.Center,
            )
        }

        // Bottom caption
        Text(
            text = if (isEn) "Let's look back at what you played." else "Kilas balik musik yang kamu putar bulan ini.",
            style = recapBold(15f).copy(color = Color.White.copy(alpha = 0.82f)),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 28.dp, end = 28.dp, bottom = 52.dp),
        )
    }
}

@Composable
private fun JourneyPage(
    s: StoryState,
    data: RecapStoryData,
    time: RecapTime,
    onShare: () -> Unit = {},
) {
    val anim = s.pages[P_JOURNEY]
    val drag = { s.dragX }
    val n = 4
    val isEn = remember { java.util.Locale.getDefault().language.equals("en", ignoreCase = true) }
    val totalMs = data.stats.totalMs.coerceAtLeast(60_000L)
    val totalMins = (totalMs / 60_000L).coerceAtLeast(1L)
    val totalHours = (totalMs / 3_600_000L).coerceAtLeast(1L)
    val enterP = easeOutCubic(anim.enter.value.coerceIn(0f, 1f))
    val exitP = easeInCubic(anim.exit.value.coerceIn(0f, 1f))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 28.dp, end = 28.dp, top = 92.dp, bottom = 68.dp)
            .graphicsLayer { alpha = enterP * (1f - exitP) },
    ) {
        // BitChord Replay-style concentric rotating radial arcs
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val baseR = size.minDimension * 0.24f
            val rot = (time.seconds * 18.0).toFloat()
            for (k in 0 until 3) {
                val r = baseR + k * size.minDimension * 0.11f
                val startA = -90f + rot * (if (k % 2 == 0) 1f else -0.75f) + k * 70f
                val sweepA = (220f - k * 25f) * enterP
                drawArc(
                    color = Color.White.copy(alpha = 0.22f - k * 0.04f),
                    startAngle = startA,
                    sweepAngle = sweepA,
                    useCenter = false,
                    topLeft = Offset(c.x - r, c.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            }
        }

        // Top headline
        Text(
            text = if (isEn) "In ${data.monthName} you listened for"
            else "Di ${data.monthName} kamu mendengarkan selama",
            style = recapBold(24f, lineHeight = 28f, weight = FontWeight.ExtraBold),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 12.dp)
                .lineMotion(anim, 0, n, drag = drag),
        )

        // Centered massive odometer minutes
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .lineMotion(anim, 1, n, drag = drag),
        ) {
            OdometerText(
                text = "$totalMins",
                style = recapBold(64f, lineHeight = 68f, weight = FontWeight.ExtraBold),
                progress = { stagger(anim.enter.value, 1, n) },
            )
            Text(
                text = if (isEn) "minutes" else "menit",
                style = recapBold(28f, lineHeight = 32f, weight = FontWeight.Bold).copy(color = Color.White.copy(alpha = 0.80f)),
            )
        }

        // Bottom summary + Share pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .lineMotion(anim, 2, n, drag = drag),
        ) {
            Text(
                text = if (isEn) "That's $totalHours hours of music."
                else "Setara $totalHours jam penuh musik.",
                style = recapBold(15.5f).copy(color = Color.White.copy(alpha = 0.85f)),
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f))
                    .clickable(onClick = onShare)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(stringResource(R.string.swara_wrap_share_btn), style = recapBold(12.5f).copy(color = Color.White))
            }
        }
    }
}

@Composable
private fun MonthPage(
    s: StoryState,
    data: RecapStoryData,
    time: RecapTime,
) {
    val anim = s.pages[P_MONTH]
    val drag = { s.dragX }
    val n = 4
    val nowDate = remember { java.time.LocalDate.now() }
    val daysInMonth = nowDate.lengthOfMonth()
    val activeDays = (data.stats.habits?.activeDays ?: 1).coerceIn(1, daysInMonth)
    val peakDay = nowDate.dayOfMonth.coerceIn(1, daysInMonth)
    val totalMins = (data.stats.totalMs / 60_000L).coerceAtLeast(1L)
    val peakDayMins = remember(totalMins, activeDays) {
        val avg = totalMins.toFloat() / activeDays.coerceAtLeast(1)
        (avg * 1.45f).toLong().coerceIn(1L, totalMins)
    }
    val topSong = data.heroSong ?: data.stats.topSongs.firstOrNull()
    val enterP = easeOutCubic(anim.enter.value.coerceIn(0f, 1f))
    val pulse = (0.5f + 0.5f * kotlin.math.sin(time.seconds * 3.2).toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 68.dp),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .widthIn(max = 500.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // BitChord-style header: "Hari tersibukmu adalah" + big bold date
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Hari tersibukmu di ${data.monthName}",
                    style = recapBold(22f, lineHeight = 26f).copy(color = Color.White.copy(alpha = 0.85f)),
                    modifier = Modifier.lineMotion(anim, 0, n, enterFromDp = 36f, drag = drag),
                )
                Text(
                    text = "$peakDay ${data.monthName}",
                    style = recapBold(48f, lineHeight = 52f, weight = FontWeight.ExtraBold),
                    modifier = Modifier.lineMotion(anim, 0, n, enterFromDp = 44f, drag = drag),
                )
            }

            // Animated dot/square contribution matrix highlighting ONLY the peak day cleanly
            val cols = 7
            val rows = (daysInMonth + cols - 1) / cols
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .lineMotion(anim, 1, n, drag = drag),
            ) {
                for (r in 0 until rows) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        for (c in 0 until cols) {
                            val d = r * cols + c + 1
                            if (d <= daysInMonth) {
                                val isPeak = d == peakDay
                                val isActive = d <= nowDate.dayOfMonth && (kotlin.math.abs(d - peakDay) <= activeDays)
                                val cellDelay = ((d - 1).toFloat() / daysInMonth.toFloat()) * 0.45f
                                val cellP = ((enterP - cellDelay) / 0.55f).coerceIn(0f, 1f)
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .graphicsLayer {
                                            val sc = if (isPeak) (0.75f + 0.25f * cellP) * (1f + 0.06f * pulse) else (0.6f + 0.4f * cellP)
                                            scaleX = sc
                                            scaleY = sc
                                            alpha = cellP
                                        }
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isPeak -> Color.White
                                                isActive -> Color.White.copy(alpha = 0.28f)
                                                else -> Color.White.copy(alpha = 0.10f)
                                            },
                                        ),
                                ) {
                                    if (isPeak) {
                                        Text(
                                            text = "$d",
                                            style = recapBold(13f, weight = FontWeight.ExtraBold).copy(color = Color(0xFF111114)),
                                        )
                                    }
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Clean stat summary
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.lineMotion(anim, 2, n, drag = drag),
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    OdometerText(
                        text = "$peakDayMins",
                        style = recapBold(38f, weight = FontWeight.ExtraBold),
                        progress = { stagger(anim.enter.value, 2, n) },
                    )
                    Text(
                        text = " menit musik",
                        style = recapBold(24f, weight = FontWeight.Bold).copy(color = Color.White.copy(alpha = 0.88f)),
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                Text(
                    text = "dalam sehari · $activeDays hari aktif bulan ini",
                    style = recapBold(14.5f).copy(color = Color.White.copy(alpha = 0.68f)),
                )
            }

            // BitChord-style bottom top song pill card
            if (topSong != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .lineMotion(anim, 3, n, drag = drag)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    AsyncImage(
                        model = topSong.thumbnailUrl?.resize(128, 128),
                        contentDescription = topSong.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Color.White.copy(alpha = 0.12f)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Lagu paling sering diputar",
                            style = recapBold(11f).copy(color = Color.White.copy(alpha = 0.65f)),
                        )
                        Text(
                            text = topSong.title,
                            style = recapBold(14.5f, weight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = topSong.artistName,
                            style = recapBold(12f).copy(color = Color.White.copy(alpha = 0.72f)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** The month bar: a white track and a green fill that grows in, with a sheen that never stops moving. */
@Composable
private fun MonthBar(
    fraction: Float,
    progress: () -> Float,
    time: RecapTime,
    modifier: Modifier,
) {
    Spacer(
        modifier =
            modifier
                .fillMaxWidth()
                .height(46.dp)
                .drawWithCache {
                    val r = CornerRadius(size.height / 2f)
                    val fill = Brush.horizontalGradient(listOf(Color(0xFF46E68F), Color(0xFF88FF76), Color(0xFFD4FF73)))
                    onDrawBehind {
                        drawRoundRect(Color.White, cornerRadius = r)
                        val f = fraction * progress()
                        if (f <= 0.001f) return@onDrawBehind
                        val w = maxOf(size.height, size.width * f)
                        val bar = Size(w, size.height)
                        drawRoundRect(fill, size = bar, cornerRadius = r)
                        val sweep = (((time.seconds * 0.55) % 1.5) - 0.25).toFloat() * w
                        drawRoundRect(
                            Brush.linearGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent),
                                start = Offset(sweep - size.height * 1.6f, 0f),
                                end = Offset(sweep + size.height * 0.4f, size.height),
                            ),
                            size = bar,
                            cornerRadius = r,
                        )
                        drawRoundRect(
                            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), endY = size.height * 0.6f),
                            size = bar,
                            cornerRadius = r,
                        )
                        // a soft glow at the leading edge while it's still growing
                        val growing = 1f - progress()
                        if (growing > 0.01f) {
                            drawCircle(
                                Color.White,
                                radius = size.height * 0.32f,
                                center = Offset(w - size.height / 2f, size.height / 2f),
                                alpha =
                                    0.5f * growing,
                            )
                        }
                    }
                },
    )
}

@Composable
private fun WeekdayPage(
    s: StoryState,
    data: RecapStoryData,
    time: RecapTime,
) {
    val geo = s.geo
    val anim = s.pages[P_WEEKDAY]
    val av = geo.avatar(P_WEEKDAY)
    val drag = { s.dragX }
    val n = 5
    val day = DayOfWeek.of(data.favouriteDay + 1).displayName()
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .at(0f, av[1] + av[2] / 2f + geo.dp(22f))
                .padding(horizontal = 36.dp),
    ) {
        Text(
            stringResource(R.string.rc_story_weekday_at_this_time),
            style = recapBold(34f),
            modifier = Modifier.lineMotion(anim, 0, n, drag = drag),
        )
        BasicText(
            text = day.uppercase(),
            style = recapBold(62f, lineHeight = 66f, tracking = -2.4f, weight = FontWeight.ExtraBold),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 30.sp, maxFontSize = 62.sp),
            modifier = Modifier.fillMaxWidth().lineMotion(anim, 1, n, drag = drag),
        )
        Text(
            stringResource(R.string.rc_story_weekday_favourite),
            style = recapBold(22f),
            modifier = Modifier.lineMotion(anim, 2, n, drag = drag),
        )
    }
    val hoursMs = data.favouriteDayMs
    val isHours = hoursMs >= 3_600_000L
    val timeCount = if (isHours) (hoursMs / 3_600_000L).toInt() else (hoursMs / 60_000L).coerceAtLeast(1L).toInt()
    val amount = "$timeCount"
    val unitStr = if (isHours) "jam" else "menit"
    val unit = " $unitStr"
    val more = if (data.runnerUpMs > 0L) ((data.favouriteDayMs - data.runnerUpMs) * 100f / data.runnerUpMs).roundToInt() else -1
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .at(0f, geo.fy(546f))
                .padding(horizontal = 36.dp),
    ) {
        val big = recapBold(36f)
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.lineMotion(anim, 3, n, drag = drag)) {
            OdometerText(amount, big, progress = { stagger(anim.enter.value, 3, n) })
            Text(if (more >= 0) "$unit," else unit, style = big)
            if (more >= 0) {
                Spacer(Modifier.width(10.dp))
                OdometerText("$more%", big, progress = { stagger(anim.enter.value, 4, n) })
            }
        }
        Text(
            if (more >= 0) stringResource(R.string.rc_story_more_than_second) else stringResource(R.string.rc_story_nothing_close),
            style = big,
            modifier = Modifier.lineMotion(anim, 4, n, drag = drag),
        )

    }
}

// ---------------------------------------------------------------------------------------------
// Artists: the slot machine, then the reveal

@Composable
private fun ArtistSequence(
    s: StoryState,
    data: RecapStoryData,
    time: RecapTime,
) {
    val geo = s.geo
    val spinAnim = s.pages[P_ARTISTS]
    val reveal = s.pages[P_ARTIST]
    val artists = data.artists
    val hero = data.heroArtist ?: return
    val n = artists.size.coerceAtLeast(1)
    val heroIndex = 2 * n
    val d = geo.dp(229f)
    val pitch = geo.dp(254f)
    val colCx = geo.width / 2f + d / 2f
    val heroEndD = geo.dp(132f)
    val heroEndCx = geo.dp(40f) + heroEndD / 2f
    val heroEndCy = geo.fy(381f) + heroEndD / 2f
    val density = LocalDensity.current
    val discDp = with(density) { d.toDp() }

    fun heroCenter(): FloatArray {
        val m = s.heroArtist.value
        val startCy = geo.height / 2f + (heroIndex - s.spin.value) * pitch
        return floatArrayOf(lerpF(colCx, heroEndCx, m), lerpF(startCy, heroEndCy, m), lerpF(d, heroEndD, m))
    }

    // the artist page leaves sliding left, every piece of it; the covers come in from the right
    Box(modifier = Modifier.fillMaxSize().slideAway { reveal.exit.value }) {
        if (visible(spinAnim)) {
            Text(
                stringResource(R.string.rc_story_again),
                style = recapBold(48f, lineHeight = 46f),
                modifier = Modifier.at(geo.inset, geo.top + geo.dp(118f)).lineMotion(spinAnim, 0, 2, exitToDp = -140f),
            )
            Text(
                stringResource(R.string.rc_story_this_artist),
                style = recapBold(62f, lineHeight = 58f),
                modifier = Modifier.at(geo.inset, geo.fy(578f)).lineMotion(spinAnim, 1, 2, exitToDp = -140f),
            )
            // the column, endlessly climbing; the hero slot is drawn on its own below
            val first by remember { derivedStateOf { floor(s.spin.value).toInt() - 3 } }
            for (j in first..first + 6) {
                if (j == heroIndex) continue
                key(j) {
                    val artist = artists[Math.floorMod(j, n)]
                    Picture(
                        url = artist.thumbnailUrl,
                        size = 544,
                        shape = CircleShape,
                        modifier =
                            Modifier
                                .requiredSize(discDp)
                                .at(0f, 0f)
                                .graphicsLayer {
                                    val e = easeOutCubic(spinAnim.enter.value)
                                    val x = easeInCubic(spinAnim.exit.value)
                                    translationX = colCx - d / 2f + (1f - e) * geo.dp(120f) + x * geo.width * 0.6f
                                    translationY = geo.height / 2f + (j - s.spin.value) * pitch - d / 2f
                                    alpha = e * (1f - x)
                                },
                    )
                }
            }
        }

        // the highlight: rings breaking out of the chosen circle
        Spacer(
            modifier =
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val g = s.spinGlow.value
                        if (g <= 0f || g >= 1f || s.heroArtist.value > 0.6f) return@drawBehind
                        val c = heroCenter()
                        for (k in 0 until 3) {
                            val t = ((g - k * 0.16f) / 0.68f).coerceIn(0f, 1f)
                            if (t <= 0f || t >= 1f) continue
                            drawCircle(
                                Color.White,
                                radius = c[2] / 2f * (1f + 0.9f * easeOutCubic(t)),
                                center = Offset(c[0], c[1]),
                                style = Stroke(width = geo.dp(5f) * (1f - t) + 1f),
                                alpha = 0.7f * (1f - t),
                            )
                        }
                    },
        )

        if (visible(reveal)) ArtistReveal(s, hero, reveal, heroEndCx, heroEndCy, heroEndD, time)

        // the hero itself
        Picture(
            url = hero.thumbnailUrl,
            size = 544,
            shape = CircleShape,
            modifier =
                Modifier
                    .requiredSize(discDp)
                    .at(0f, 0f)
                    .graphicsLayer {
                        val c = heroCenter()
                        val pulse = 1f + 0.07f * sin(PI.toFloat() * s.spinGlow.value.coerceIn(0f, 0.5f) * 2f)
                        val k = c[2] / d * pulse
                        translationX = c[0] - d / 2f + (1f - easeOutCubic(spinAnim.enter.value)) * geo.dp(120f)
                        translationY = c[1] - d / 2f
                        scaleX = k
                        scaleY = k
                        alpha = easeOutCubic(spinAnim.enter.value)
                    },
        )
    }
}

@Composable
private fun ArtistReveal(
    s: StoryState,
    hero: RecapArtist,
    anim: PageAnim,
    cx: Float,
    cy: Float,
    d: Float,
    time: RecapTime,
) {
    val geo = s.geo
    val drag = { s.dragX }
    val n = 6
    val density = LocalDensity.current
    val song = hero.topSong

    Column(modifier = Modifier.at(geo.inset, geo.top + geo.dp(92f)).padding(end = 36.dp)) {
        Text(
            stringResource(R.string.rc_story_recognize_artist),
            style = recapBold(34f, lineHeight = 37f),
            modifier = Modifier.lineMotion(anim, 0, n, enterFromDp = 90f, drag = drag),
        )
        Text(
            stringResource(R.string.rc_story_favorite_artist),
            style = recapBold(26f, lineHeight = 28f).copy(color = Color.White.copy(alpha = 0.72f)),
            modifier = Modifier.padding(top = 4.dp).lineMotion(anim, 1, n, enterFromDp = 90f, drag = drag),
        )
    }

    // the most played song slides out from behind the photo, tilted, with its label
    if (song != null) {
        val coverD = geo.dp(80f)
        val endCx = cx + geo.dp(96f)
        val endCy = cy - geo.dp(72f)
        Picture(
            url = song.thumbnailUrl,
            size = 240,
            shape = RoundedCornerShape(16.dp),
            modifier =
                Modifier
                    .requiredSize(with(density) { coverD.toDp() })
                    .at(0f, 0f)
                    .graphicsLayer {
                        val t = stagger(anim.enter.value, 2, n)
                        val e = easeOutCubic(t)
                        translationX = lerpF(cx, endCx, e) - coverD / 2f + drag()
                        translationY = lerpF(cy, endCy, e) - coverD / 2f
                        rotationZ = CoverTilt * e
                        val k = 0.85f + 0.15f * e
                        scaleX = k
                        scaleY = k
                        alpha = (t * 2.5f).coerceAtMost(1f)
                    },
        )
        // the label sits off the cover's right edge, turned with it: the cover's own corner,
        // rotated the same way, is where it starts
        val turn = Math.toRadians(CoverTilt.toDouble())
        val ax = coverD / 2f + geo.dp(10f)
        val ay = -coverD / 2f + geo.dp(2f)
        val labelX = endCx + ax * cos(turn).toFloat() - ay * sin(turn).toFloat()
        val labelY = endCy + ax * sin(turn).toFloat() + ay * cos(turn).toFloat()
        Column(
            modifier =
                Modifier
                    .at(labelX, labelY)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        rotationZ = CoverTilt
                        val e = easeOutCubic(stagger(anim.enter.value, 3, n))
                        alpha = e
                        // slides out along its own line, from the cover
                        val back = (1f - e) * geo.dp(24f)
                        translationX = -back * cos(turn).toFloat() + drag()
                        translationY = -back * sin(turn).toFloat()
                    },
        ) {
            Text(song.title, style = recapBold(12f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(120.dp))
            Text(pluralStringResource(R.plurals.rc_story_plays, song.plays, song.plays), style = recapBold(12f))
        }
    }

    val palette = remember(s.paletteTo) { s.paletteTo.textColors() }
    Column(modifier = Modifier.at(geo.inset, cy + d / 2f + geo.dp(10f)).padding(end = 36.dp)) {
        BasicText(
            text = hero.name,
            style = recapBold(64f, lineHeight = 66f, tracking = -2.6f),
            maxLines = 2,
            autoSize = TextAutoSize.StepBased(minFontSize = 30.sp, maxFontSize = 64.sp),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .lineMotion(anim, 4, n, enterFromDp = 90f, drag = drag)
                    .gradientToWhite(
                        colors = { palette },
                        whiteness = { ((anim.enter.value - 0.62f) / 0.38f).coerceIn(0f, 1f) },
                        time = time,
                    ),
        )
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.lineMotion(anim, 5, n, enterFromDp = 90f, drag = drag)) {
            OdometerText("${hero.plays}", recapBold(26f), progress = { stagger(anim.enter.value, 5, n) })
            Text(" " + stringResource(R.string.rc_story_x_plays), style = recapBold(26f))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Songs: the tilted grid, then "Hear the melody..", then the #1 song

private const val GridTilt = -30f

// the top song's cover on the artist page leans like the song grid that follows it
private const val CoverTilt = -30f
private const val GridCols = 2
private const val GridRows = 3

@Composable
private fun SongSequence(
    s: StoryState,
    data: RecapStoryData,
    time: RecapTime,
) {
    val geo = s.geo
    val grid = s.pages[P_SONGS]
    val melody = s.pages[P_MELODY]
    val songPage = s.pages[P_SONG]
    val songs = data.songs
    val hero = data.heroSong ?: return
    val n = songs.size.coerceAtLeast(1)
    val density = LocalDensity.current
    val cover = geo.dp(163f)
    val colPitch = geo.dp(184f)
    val rowPitch = geo.dp(184f)
    val coverDp = with(density) { cover.toDp() }
    val driftPx = geo.dp(150f)
    val cx = geo.width / 2f
    val cy = geo.height / 2f
    val rad = Math.toRadians(GridTilt.toDouble())
    val cosT = cos(rad).toFloat()
    val sinT = sin(rad).toFloat()

    // grid space -> screen, about the screen centre
    fun columnEnter(c: Int): Float = easeOutCubic(stagger(grid.enter.value, c + GridCols, 2 * GridCols + 1, length = 0.7f))

    fun column(c: Int): Float {
        val dir = if (c % 2 == 0) -1f else 1f
        return dir * driftPx * (s.gridDrift.value - 1f) + (1f - columnEnter(c)) * dir * geo.dp(96f)
    }

    // gentle slide-in so covers are visible immediately on frame 0 without blank gray screen
    fun enterX(c: Int): Float = (1f - columnEnter(c)) * geo.dp(72f)

    val melodySize = geo.dp(212f)
    val melodyCx = geo.width - geo.dp(42f) - melodySize / 2f
    val melodyCy = geo.fy(229f) + melodySize / 2f
    val songCy = geo.fy(151f) + melodySize / 2f

    Box(modifier = Modifier.fillMaxSize().zoomBlurOut { songPage.exit.value }) {
        if (visible(grid)) {
            for (c in -GridCols..GridCols) {
                for (r in -GridRows..GridRows) {
                    if (c == 0 && r == 0) continue
                    val slot = (c + GridCols) * (2 * GridRows + 1) + (r + GridRows)
                    val song = songs[Math.floorMod(slot - (GridCols * (2 * GridRows + 1) + GridRows), n)]
                    key(c, r) {
                        Picture(
                            url = song.thumbnailUrl,
                            size = 240,
                            shape = RoundedCornerShape(26.dp),
                            modifier =
                                Modifier
                                    .requiredSize(coverDp)
                                    .at(0f, 0f)
                                    .graphicsLayer {
                                        val gx = c * colPitch
                                        val gy = (r + if (c % 2 != 0) 0.5f else 0f) * rowPitch + column(c)
                                        translationX = cx + gx * cosT - gy * sinT - cover / 2f + enterX(c)
                                        translationY = cy + gx * sinT + gy * cosT - cover / 2f
                                        rotationZ = GridTilt
                                        // the pick: everything else shrinks away, farthest first
                                        val dist = hypot(c.toFloat(), r.toFloat()) / 5f
                                        val p = ((s.gridPick.value - (1f - dist) * 0.35f) / 0.65f).coerceIn(0f, 1f)
                                        val k = 1f - 0.35f * easeInCubic(p)
                                        scaleX = k
                                        scaleY = k
                                        alpha = 1f - p
                                    },
                        )
                    }
                }
            }
            Column(modifier = Modifier.at(geo.inset, geo.fy(628f)).padding(end = 36.dp)) {
                Text(
                    stringResource(R.string.rc_story_might_recognize),
                    style = recapBold(40f, lineHeight = 42f),
                    modifier = Modifier.lineMotion(grid, 0, 2, enterFromDp = 120f),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    stringResource(R.string.rc_story_which_one),
                    style = recapBold(24f),
                    modifier = Modifier.lineMotion(grid, 1, 2, enterFromDp = 120f),
                )
            }
        }

        if (visible(melody)) {
            Text(
                stringResource(R.string.rc_story_hear_melody),
                style = recapBold(34f, lineHeight = 37f),
                textAlign = TextAlign.End,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .at(0f, geo.top + geo.dp(80f))
                        .padding(end = 42.dp)
                        .lineMotion(melody, 0, 2, enterFromDp = 90f, exitToDp = 60f),
            )
            Text(
                stringResource(R.string.rc_story_title_by, hero.title, hero.artistName),
                style = recapBold(30f, lineHeight = 34f),
                textAlign = TextAlign.End,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .at(0f, melodyCy + melodySize / 2f + geo.dp(18f))
                        .padding(start = 60.dp, end = 42.dp)
                        .lineMotion(melody, 1, 2, enterFromDp = 90f, exitToDp = 60f),
            )
        }

        if (visible(songPage)) SongReveal(s, hero, songPage, melodyCx, songCy, melodySize, time)

        // the hero cover: picked from the grid, then the melody cover, then up to the song page
        Picture(
            url = hero.thumbnailUrl,
            size = 544,
            shape = RoundedCornerShape(30.dp),
            modifier =
                Modifier
                    .requiredSize(with(density) { melodySize.toDp() })
                    .at(0f, 0f)
                    .graphicsLayer {
                        val m = s.heroCover.value
                        val u = s.heroCoverUp.value
                        val gy = column(0)
                        val gridCx = cx - gy * sinT
                        val gridCy = cy + gy * cosT
                        val pulse = 1f + 0.1f * sin(PI.toFloat() * s.gridPick.value)
                        val size = lerpF(cover * pulse, melodySize, m)
                        val x = lerpF(gridCx, melodyCx, m)
                        val y = lerpF(lerpF(gridCy, melodyCy, m), songCy, u)
                        translationX = x - melodySize / 2f + enterX(0) * (1f - m)
                        translationY = y - melodySize / 2f
                        scaleX = size / melodySize
                        scaleY = size / melodySize
                        rotationZ = GridTilt * (1f - m)
                        alpha = easeOutCubic(stagger(grid.enter.value, GridCols, 2 * GridCols + 1, length = 0.7f))
                    },
        )
    }
}

@Composable
private fun SongReveal(
    s: StoryState,
    hero: RecapSong,
    anim: PageAnim,
    coverCx: Float,
    coverCy: Float,
    coverSize: Float,
    time: RecapTime,
) {
    val geo = s.geo
    val density = LocalDensity.current
    val drag = { s.dragX }
    val n = 4
    val discD = geo.dp(160f)
    val discEndCx = geo.dp(47f) + discD / 2f
    val discEndCy = geo.fy(176f) + discD / 2f
    // the artist slides out from behind the cover (it's composed first, so it sits underneath)
    Picture(
        url = hero.artistThumbnailUrl ?: hero.thumbnailUrl,
        size = 400,
        shape = CircleShape,
        modifier =
            Modifier
                .requiredSize(with(density) { discD.toDp() })
                .at(0f, 0f)
                .graphicsLayer {
                    val e = easeOutCubic(stagger(anim.enter.value, 0, n, length = 0.6f))
                    translationX = lerpF(coverCx, discEndCx, e) - discD / 2f + drag()
                    translationY = lerpF(coverCy, discEndCy, e) - discD / 2f
                    val k = 0.75f + 0.25f * e
                    scaleX = k
                    scaleY = k
                    alpha = (e * 3f).coerceAtMost(1f) * 0.9f
                },
    )
    Text(
        stringResource(R.string.rc_story_title_by, hero.title, hero.artistName),
        style = recapBold(22f, lineHeight = 26f),
        textAlign = TextAlign.End,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier
                .fillMaxWidth()
                .at(0f, coverCy + coverSize / 2f + geo.dp(14f))
                .padding(start = 80.dp, end = 42.dp)
                .lineMotion(anim, 1, n, enterFromDp = -60f, drag = drag),
    )
    Column(modifier = Modifier.at(geo.dp(33f), geo.fy(456f)).padding(end = 36.dp)) {
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.lineMotion(anim, 2, n, drag = drag)) {
            OdometerText("${hero.plays}", recapBold(46f), progress = { stagger(anim.enter.value, 2, n) })
            Text(" " + stringResource(R.string.rc_story_plays_bang), style = recapBold(46f))
        }
        Text(
            stringResource(R.string.rc_story_favourite_song),
            style = recapBold(26f, lineHeight = 28f).copy(color = Color.White.copy(alpha = 0.72f)),
            modifier = Modifier.padding(top = 2.dp).lineMotion(anim, 3, n, drag = drag),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// The bill

private val Paper = Color(0xFFEEECE6)
private val Ink = Color(0xFF1B1B1B)
private val ReceiptMono =
    TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 17.sp, color = Ink, textAlign = TextAlign.Center)

/** Paper torn in a zigzag at the top and the bottom. */
private object ZigzagShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val tooth = with(density) { 44.dp.toPx() }
        val depth = with(density) { 18.dp.toPx() }
        val teeth = (size.width / tooth).roundToInt().coerceAtLeast(3)
        val step = size.width / teeth
        val path =
            Path().apply {
                moveTo(0f, depth)
                for (i in 0 until teeth) {
                    lineTo(i * step + step / 2f, 0f)
                    lineTo((i + 1) * step, depth)
                }
                lineTo(size.width, size.height - depth)
                for (i in teeth downTo 1) {
                    lineTo(i * step - step / 2f, size.height)
                    lineTo((i - 1) * step, size.height - depth)
                }
                close()
            }
        return Outline.Generic(path)
    }
}

@Composable
private fun ReceiptPage(
    s: StoryState,
    data: RecapStoryData,
    onShare: () -> Unit,
) {
    val geo = s.geo
    val anim = s.pages[P_RECEIPT]
    val density = LocalDensity.current
    Text(
        stringResource(R.string.rc_story_bill),
        style = recapBold(30f),
        modifier = Modifier.at(geo.inset, geo.top + geo.dp(82f)).lineMotion(anim, 0, 2, riseDp = 20f, exitToDp = 0f),
    )
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .at(0f, geo.fy(240f))
                .height(with(density) { (geo.height - geo.fy(240f)).toDp() })
                .graphicsLayer {
                    val e = easeOutBack(anim.enter.value.coerceIn(0f, 1f), 0.9f)
                    translationY = (1f - e) * size.height + easeInCubic(anim.exit.value) * size.height * 1.1f
                },
    ) {
        Box(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Receipt(data, Modifier.padding(start = 27.dp, end = 27.dp, top = 6.dp, bottom = 150.dp))
        }

    }
}

@Composable
private fun Receipt(
    data: RecapStoryData,
    modifier: Modifier,
) {
    val now = remember { LocalDateTime.now() }
    val dashes = "-".repeat(64)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(Paper, ZigzagShape)
                .padding(horizontal = 26.dp, vertical = 40.dp),
    ) {
        ReceiptLine(dashes)
        ReceiptLine("SWARA")
        ReceiptLine(stringResource(R.string.rc_story_receipt_recap, data.monthName))
        ReceiptLine(
            stringResource(
                R.string.rc_story_receipt_printed,
                now.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                now.format(DateTimeFormatter.ofPattern("HH:mm")),
            ),
        )
        ReceiptLine(dashes)
        Spacer(Modifier.height(18.dp))
        ReceiptHeading(stringResource(R.string.rc_story_receipt_top_artist))
        data.artists.forEachIndexed { i, a ->
            ReceiptItem(a.thumbnailUrl, CircleShape, "${i + 1}x ${a.name}", "${formatHoursDecimal(a.playTimeMs)}h")
        }
        Spacer(Modifier.height(18.dp))
        ReceiptHeading(stringResource(R.string.rc_story_receipt_top_music))
        data.songs.take(10).forEachIndexed { i, song ->
            ReceiptItem(song.thumbnailUrl, RoundedCornerShape(5.dp), "${i + 1}x ${song.title}", "${formatHoursDecimal(song.playTimeMs)}h")
        }
        Spacer(Modifier.height(36.dp))
        Text(
            stringResource(R.string.rc_story_receipt_total, formatHoursMinutes(data.stats.totalMs)),
            style = ReceiptMono.copy(textAlign = TextAlign.Start),
        )
        Text(
            stringResource(R.string.rc_story_receipt_counts, data.stats.plays, data.stats.songCount, data.stats.artistCount),
            style = ReceiptMono.copy(textAlign = TextAlign.Start, color = Ink.copy(alpha = 0.6f)),
        )
        Spacer(Modifier.height(10.dp))
        ReceiptLine(dashes)
        ReceiptLine(stringResource(R.string.rc_story_receipt_end))
        ReceiptLine(dashes)
    }
}

@Composable
private fun ReceiptLine(text: String) {
    Text(text, style = ReceiptMono, maxLines = 1, overflow = TextOverflow.Clip, softWrap = false, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun ReceiptHeading(text: String) {
    Text(text, style = recapBold(18f).copy(color = Ink), modifier = Modifier.padding(bottom = 10.dp))
}

@Composable
private fun ReceiptItem(
    url: String?,
    shape: Shape,
    title: String,
    value: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
    ) {
        AsyncImage(
            model = url?.resize(96, 96),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            placeholder = ColorPainter(Color(0xFFE53935)),
            error = ColorPainter(Color(0xFFE53935)),
            modifier = Modifier.size(18.dp).clip(shape),
        )
        Text(
            title,
            style = recapBold(13.5f, tracking = -0.2f).copy(color = Color(0xFF3A3A3A)),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text("- $value", style = recapBold(13.5f, tracking = -0.2f).copy(color = Color(0xFF3A3A3A)))
    }
}

// ---------------------------------------------------------------------------------------------

@Composable
private fun EndPage(
    s: StoryState,
    data: RecapStoryData,
    time: RecapTime,
) {
    val anim = s.pages[P_END]
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val isEn = remember { java.util.Locale.getDefault().language.equals("en", ignoreCase = true) }
    var showShareSheet by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var previewBmp by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<android.graphics.Bitmap?>(null) }
    var busy by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(showShareSheet) {
        s.shareDialogOpen = showShareSheet
        if (showShareSheet && previewBmp == null) {
            previewBmp = SwaraWrapShareRenderer.renderCard(
                ctx, data.stats, data.name, WrapShareCardKind.FINAL_SUMMARY,
                topGenreName = s.genres.firstOrNull()?.name, highRes4k = false,
            )
        }
    }

    val totalMins = (data.stats.totalMs / 60_000L).coerceAtLeast(1L)
    val topGenreName = s.genres.firstOrNull()?.name ?: "Pop"
    val enterP = easeOutCubic(anim.enter.value.coerceIn(0f, 1f))
    val exitP = easeInCubic(anim.exit.value.coerceIn(0f, 1f))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 62.dp)
            .graphicsLayer { alpha = enterP * (1f - exitP) },
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Header: Avatar + "Desember 2026 kamu"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.lineMotion(anim, 0, 4, exitToDp = 0f),
            ) {
                val heroArt = data.heroArtist?.thumbnailUrl ?: data.heroSong?.thumbnailUrl
                Picture(
                    url = heroArt,
                    size = 160,
                    shape = CircleShape,
                    modifier = Modifier.size(56.dp),
                )
                Column {
                    Text(
                        text = if (isEn) "Your ${data.monthName} ${data.stats.range.year}"
                        else "${data.monthName} ${data.stats.range.year} Kamu",
                        style = recapBold(28f, lineHeight = 32f, weight = FontWeight.ExtraBold),
                    )
                    Text(
                        text = "Swara Wrap · ${data.name}",
                        style = recapBold(13f).copy(color = Color.White.copy(alpha = 0.72f)),
                    )
                }
            }

            // 2-Column Top Artists & Top Songs (BitChord Replay Summary Card style)
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .lineMotion(anim, 1, 4, exitToDp = 0f),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (isEn) "Top artists" else "Artis teratas",
                        style = recapBold(12f).copy(color = Color.White.copy(alpha = 0.65f)),
                    )
                    data.stats.topArtists.take(5).forEachIndexed { idx, art ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${idx + 1}", style = recapBold(13.5f).copy(color = Color.White.copy(alpha = 0.55f)))
                            Text(art.name, style = recapBold(13.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (isEn) "Top songs" else "Lagu teratas",
                        style = recapBold(12f).copy(color = Color.White.copy(alpha = 0.65f)),
                    )
                    data.stats.topSongs.take(5).forEachIndexed { idx, song ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${idx + 1}", style = recapBold(13.5f).copy(color = Color.White.copy(alpha = 0.55f)))
                            Text(song.title, style = recapBold(13.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // Explored stats strip: Lagu, Artis, Album
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .lineMotion(anim, 2, 4, exitToDp = 0f),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (isEn) "Minutes listened" else "Menit didengarkan", style = recapBold(11f).copy(color = Color.White.copy(alpha = 0.65f)))
                    Text("$totalMins", style = recapBold(24f, weight = FontWeight.ExtraBold))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (isEn) "Top genre" else "Genre teratas", style = recapBold(11f).copy(color = Color.White.copy(alpha = 0.65f)))
                    Text(topGenreName, style = recapBold(22f, weight = FontWeight.ExtraBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.lineMotion(anim, 2, 4, exitToDp = 0f),
            ) {
                Text("${data.stats.songCount} ${if (isEn) "songs" else "lagu"}", style = recapBold(13.5f).copy(color = Color.White.copy(alpha = 0.80f)))
                Text("•", style = recapBold(13.5f).copy(color = Color.White.copy(alpha = 0.45f)))
                Text("${data.stats.artistCount} ${if (isEn) "artists" else "artis"}", style = recapBold(13.5f).copy(color = Color.White.copy(alpha = 0.80f)))
                Text("•", style = recapBold(13.5f).copy(color = Color.White.copy(alpha = 0.45f)))
                Text("${data.stats.plays} ${if (isEn) "plays" else "putaran"}", style = recapBold(13.5f).copy(color = Color.White.copy(alpha = 0.80f)))
            }

            // Share / Save CTA + Tap to finish
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.lineMotion(anim, 3, 4, exitToDp = 0f),
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable { showShareSheet = true }
                        .padding(horizontal = 22.dp, vertical = 11.dp),
                ) {
                    Text(
                        text = if (isEn) "Share / Save" else "Bagikan / Simpan",
                        style = recapBold(13.5f, weight = FontWeight.Bold).copy(color = Color(0xFF111114)),
                    )
                }
                Text(
                    text = stringResource(R.string.rc_story_tap_finish),
                    style = MonoHint,
                )
            }
        }
    }

    if (showShareSheet) {
        com.swara.music.ui.screens.poster.SwaraUnifiedShareDialog(
            previewBitmap = previewBmp,
            busy = busy,
            showVideoOption = false,
            headerExtra = null,
            onShareTo = { targetPkgs, highRes4k, _ ->
                scope.launch {
                    busy = true
                    val bmp = SwaraWrapShareRenderer.renderCard(
                        ctx, data.stats, data.name, WrapShareCardKind.FINAL_SUMMARY,
                        topGenreName = topGenreName, highRes4k = highRes4k,
                    )
                    val f = SwaraWrapShareRenderer.writeTempPng(ctx, bmp, "swara_wrap")
                    busy = false
                    if (f != null) {
                        com.swara.music.ui.screens.poster.SwaraShareHelper.shareFile(
                            ctx, f, "image/png", "Bagikan Swara Wrap", targetPkgs,
                        )
                    }
                }
            },
            onSaveGallery = { highRes4k ->
                scope.launch {
                    busy = true
                    val bmp = SwaraWrapShareRenderer.renderCard(
                        ctx, data.stats, data.name, WrapShareCardKind.FINAL_SUMMARY,
                        topGenreName = topGenreName, highRes4k = highRes4k,
                    )
                    val ok = SwaraWrapShareRenderer.saveToGallery(ctx, bmp, "Swara_Wrap")
                    busy = false
                    com.swara.music.ui.component.TopToaster.show(
                        text = if (ok) "Swara Wrap tersimpan ke Galeri" else "Gagal menyimpan gambar",
                        iconRes = R.drawable.ic_mochy_mark,
                    )
                }
            },
            onDismiss = { showShareSheet = false },
        )
    }
}

@Composable
private fun Top5ArtistsPage(s: StoryState, data: RecapStoryData, onShare: () -> Unit) {
    val anim = s.pages[P_TOP5_ARTISTS]
    androidx.compose.foundation.layout.Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 72.dp),
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .lineMotion(anim, 0, 3, exitToDp = -28f),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.swara_wrap_top5_artists_title), style = recapBold(32f))
            Text(stringResource(R.string.swara_wrap_top5_artists_sub, data.monthName), style = recapBold(14f).copy(color = Color.White.copy(alpha = 0.65f)))
            androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
            data.stats.topArtists.take(5).forEachIndexed { idx, art ->
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xBB15161E))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text("#${idx + 1}", style = recapBold(18f).copy(color = Color.White.copy(alpha = 0.55f)), modifier = Modifier.width(34.dp))
                    coil3.compose.AsyncImage(
                        model = art.thumbnailUrl,
                        contentDescription = art.name,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF23242E)),
                    )
                    androidx.compose.foundation.layout.Spacer(Modifier.width(14.dp))
                    Text(art.name, style = recapBold(16.5f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(onClick = onShare)
                    .padding(horizontal = 24.dp, vertical = 11.dp),
            ) {
                Text(stringResource(R.string.swara_wrap_share_top5_artists), style = recapBold(13.5f).copy(color = Color.Black))
            }
        }
    }
}

@Composable
private fun Top5SongsPage(s: StoryState, data: RecapStoryData, onShare: () -> Unit) {
    val anim = s.pages[P_TOP5_SONGS]
    androidx.compose.foundation.layout.Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 72.dp),
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .lineMotion(anim, 0, 3, exitToDp = -28f),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.swara_wrap_top5_songs_title), style = recapBold(32f))
            Text(stringResource(R.string.swara_wrap_top5_songs_sub), style = recapBold(14f).copy(color = Color.White.copy(alpha = 0.65f)))
            androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
            data.stats.topSongs.take(5).forEachIndexed { idx, song ->
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xBB15161E))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text("#${idx + 1}", style = recapBold(18f).copy(color = Color.White.copy(alpha = 0.55f)), modifier = Modifier.width(34.dp))
                    coil3.compose.AsyncImage(
                        model = song.thumbnailUrl,
                        contentDescription = song.title,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF23242E)),
                    )
                    androidx.compose.foundation.layout.Spacer(Modifier.width(14.dp))
                    androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                        Text(song.title, style = recapBold(15.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song.artistName, style = recapBold(12.5f).copy(color = Color.White.copy(alpha = 0.65f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(onClick = onShare)
                    .padding(horizontal = 24.dp, vertical = 11.dp),
            ) {
                Text(stringResource(R.string.swara_wrap_share_top5_songs), style = recapBold(13.5f).copy(color = Color.Black))
            }
        }
    }
}

@Composable
private fun PersonaPage(s: StoryState, data: RecapStoryData) {
    val anim = s.pages[P_PERSONA]
    val nonZeroBestHour = (1..23).filter { it < data.stats.hourMs.size && data.stats.hourMs[it] > 0L }
        .maxByOrNull { data.stats.hourMs[it] }
    val peakHour = nonZeroBestHour
        ?: if ((data.stats.hourMs.getOrNull(0) ?: 0L) > 0L) 0 else java.time.LocalTime.now().hour
    val peakLabel = when {
        peakHour == 0 -> "12 AM"
        peakHour < 12 -> "$peakHour AM"
        peakHour == 12 -> "12 PM"
        else -> "${peakHour - 12} PM"
    }
    val (personaTitle, personaDesc) = when (peakHour) {
        in 5..11 -> "Penikmat Pagi" to "Kamu paling sering memutar musik untuk memulai hari dengan energi positif."
        in 12..17 -> "Pengiring Produktif" to "Siang hingga sore hari adalah waktu andalanmu ditemani alunan lagu favorit."
        in 18..22 -> "Penjelajah Malam" to "Malam hari jadi momen terbaikmu menikmati lagu pilihan tanpa gangguan."
        else -> "Begadang Melodi" to "Saat dunia mulai sunyi tengah malam, Swara tetap setia menemani suasana hatimu."
    }
    val totalMins = (data.stats.totalMs / 60_000L).coerceAtLeast(1L)
    val streak = data.stats.habits?.longestStreak ?: 1
    val hourMax = (0..23).maxOfOrNull { data.stats.hourMs.getOrNull(it) ?: 0L }?.coerceAtLeast(1L) ?: 1L
    val sweepIn = easeOutCubic(anim.enter.value.coerceIn(0f, 1f))

    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 68.dp),
    ) {
        // Top heading
        Text(
            text = "Kamu paling hidup sekitar",
            style = recapBold(24f, lineHeight = 28f).copy(color = Color.White.copy(alpha = 0.92f)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 18.dp)
                .lineMotion(anim, 0, 3, exitToDp = -28f),
        )

        // Centered 24-hour radial clock dial (matches BitChord reference)
        androidx.compose.foundation.layout.Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .size(260.dp)
                .lineMotion(anim, 1, 3, exitToDp = -18f),
        ) {
            val spinProgress = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
            androidx.compose.runtime.LaunchedEffect(anim.enter.value > 0.02f) {
                if (anim.enter.value > 0.02f) {
                    spinProgress.snapTo(0f)
                    spinProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = androidx.compose.animation.core.tween(
                            durationMillis = 1250,
                            easing = androidx.compose.animation.core.CubicBezierEasing(0.16f, 0.92f, 0.22f, 1f),
                        ),
                    )
                }
            }
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val p = spinProgress.value.coerceIn(0f, 1f)
                val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
                val innerR = size.minDimension * 0.28f
                val baseTick = size.minDimension * 0.048f
                val maxExtraTick = size.minDimension * 0.175f
                val peakAngleDeg = peakHour * 15f
                // Full 360° spin + lock cleanly onto peakHour
                val currentSweepDeg = (360f + peakAngleDeg) * p
                val headDegMod = currentSweepDeg % 360f

                // Outer subtle radar track ring
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f * sweepIn),
                    radius = innerR + baseTick + maxExtraTick * 0.55f,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx()),
                )

                // Sweeping glowing arc trail
                drawArc(
                    color = Color.White.copy(alpha = (0.35f * (1f - p * 0.55f)).coerceIn(0f, 0.4f)),
                    startAngle = -90f + headDegMod - 55f,
                    sweepAngle = 55f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(center.x - innerR * 1.32f, center.y - innerR * 1.32f),
                    size = Size(innerR * 2.64f, innerR * 2.64f),
                    style = Stroke(width = 6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )

                for (h in 0 until 24) {
                    val tickDeg = h * 15f
                    val angleRad = Math.toRadians((tickDeg - 90f).toDouble())
                    val cosA = kotlin.math.cos(angleRad).toFloat()
                    val sinA = kotlin.math.sin(angleRad).toFloat()
                    val raw = data.stats.hourMs.getOrNull(h) ?: 0L
                    val weight = (raw.toFloat() / hourMax.toFloat()).coerceIn(0f, 1f)
                    val isPeak = h == peakHour
                    // Highlight ticks as the sweep hand passes over them
                    val distToHead = kotlin.math.min(
                        kotlin.math.abs(tickDeg - headDegMod),
                        360f - kotlin.math.abs(tickDeg - headDegMod),
                    )
                    val proximityBoost = ((36f - distToHead) / 36f).coerceIn(0f, 1f)
                    val lockedPeak = isPeak && p > 0.85f
                    val tickReveal = (currentSweepDeg / (tickDeg + 45f)).coerceIn(0f, 1f)
                    val tickLen = if (isPeak) {
                        baseTick + maxExtraTick * (0.35f + 0.9f * p)
                    } else {
                        baseTick + maxExtraTick * (weight * 0.78f * tickReveal + proximityBoost * 0.28f * (1f - p * 0.6f))
                    }
                    val start = androidx.compose.ui.geometry.Offset(
                        center.x + cosA * innerR,
                        center.y + sinA * innerR,
                    )
                    val end = androidx.compose.ui.geometry.Offset(
                        center.x + cosA * (innerR + tickLen),
                        center.y + sinA * (innerR + tickLen),
                    )
                    val tickAlpha = when {
                        lockedPeak -> 1f
                        isPeak -> 0.55f + 0.45f * p
                        else -> (0.20f + weight * 0.45f + proximityBoost * 0.35f).coerceIn(0.18f, 0.92f)
                    }
                    drawLine(
                        color = Color.White.copy(alpha = tickAlpha),
                        start = start,
                        end = end,
                        strokeWidth = if (lockedPeak) 6.5.dp.toPx() else if (isPeak) 5.dp.toPx() else 2.6.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    )
                }

                // Moving hand that locks directly onto peakHour
                val handRad = Math.toRadians((headDegMod - 90f).toDouble())
                val handLen = innerR + baseTick + maxExtraTick * 1.15f
                drawLine(
                    color = Color.White.copy(alpha = (0.85f * (1f - p) + 0.95f * p).coerceIn(0f, 1f)),
                    start = androidx.compose.ui.geometry.Offset(
                        center.x + kotlin.math.cos(handRad).toFloat() * (innerR * 0.88f),
                        center.y + kotlin.math.sin(handRad).toFloat() * (innerR * 0.88f),
                    ),
                    end = androidx.compose.ui.geometry.Offset(
                        center.x + kotlin.math.cos(handRad).toFloat() * handLen,
                        center.y + kotlin.math.sin(handRad).toFloat() * handLen,
                    ),
                    strokeWidth = 5.5.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
            }
            Text(
                text = peakLabel,
                style = recapBold(28f, lineHeight = 32f, weight = FontWeight.ExtraBold),
            )
        }

        // Bottom persona title & subtle one-line stats (zero stacked dark cards)
        androidx.compose.foundation.layout.Column(
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(bottom = 16.dp)
                .lineMotion(anim, 2, 3, exitToDp = 24f),
        ) {
            Text(
                text = personaTitle,
                style = recapBold(38f, lineHeight = 42f, weight = FontWeight.ExtraBold),
            )
            Text(
                text = personaDesc,
                style = recapBold(15f, lineHeight = 21f).copy(color = Color.White.copy(alpha = 0.84f)),
            )
            Text(
                text = "${totalMins} menit • ${data.stats.songCount} lagu • Streak ${streak} hari",
                style = recapBold(12.5f).copy(color = Color.White.copy(alpha = 0.65f)),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun TopGenrePage(s: StoryState, data: RecapStoryData) {
    val anim = s.pages[P_TOP_GENRE]
    val top = s.genres.firstOrNull()
    val genreName = top?.name ?: "Pop & Hits"
    val mins = ((top?.playTimeMs ?: data.stats.totalMs) / 60_000L).coerceAtLeast(1L)
    val pct = ((top?.fraction ?: 0.42f) * 100f).toInt().coerceIn(1, 100)
    val enterP = easeOutCubic(anim.enter.value.coerceIn(0f, 1f))
    val exitP = easeInCubic(anim.exit.value.coerceIn(0f, 1f))
    val wavePhase = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(anim.enter.value > 0.02f) {
        if (anim.enter.value > 0.02f) {
            wavePhase.snapTo(0f)
            wavePhase.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = 1400,
                    easing = androidx.compose.animation.core.FastOutSlowInEasing,
                ),
            )
        }
    }

    androidx.compose.foundation.layout.Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp)
            .graphicsLayer {
                alpha = enterP * (1f - exitP)
                translationY = (1f - enterP) * 28.dp.toPx() - exitP * 36.dp.toPx()
            },
    ) {
        // Animated concentric soundwave rings behind kinetic typography (no static dark box)
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension * 0.56f
            val wp = wavePhase.value
            for (k in 0 until 4) {
                val ringP = ((wp - k * 0.14f) / 0.58f).coerceIn(0f, 1f)
                if (ringP <= 0f) continue
                val r = maxR * (0.28f + 0.72f * easeOutCubic(ringP))
                drawCircle(
                    color = Color.White.copy(alpha = (0.20f * (1f - ringP * 0.65f)) * enterP),
                    radius = r,
                    center = c,
                    style = Stroke(width = (3.5f - k * 0.5f).dp.toPx()),
                )
            }
        }

        androidx.compose.foundation.layout.Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .lineMotion(anim, 0, 3, riseDp = 18f)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
                    .padding(horizontal = 16.dp, vertical = 7.dp),
            ) {
                Text(
                    "GENRE TERATAS · ${data.monthName.uppercase()}",
                    style = recapBold(11.5f).copy(color = Color.White.copy(alpha = 0.92f)),
                )
            }
            Text(
                "Suara andalanmu bulan ini",
                style = recapBold(21f, lineHeight = 26f).copy(color = Color.White.copy(alpha = 0.80f)),
                textAlign = TextAlign.Center,
                modifier = Modifier.lineMotion(anim, 1, 3, riseDp = 22f),
            )
            Text(
                genreName,
                style = recapBold(58f, lineHeight = 62f, weight = FontWeight.ExtraBold),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    val sc = 0.78f + 0.22f * easeOutBack(enterP, 1.15f)
                    scaleX = sc
                    scaleY = sc
                },
            )
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                modifier = Modifier.lineMotion(anim, 2, 3, riseDp = 24f),
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                ) {
                    Text(stringResource(R.string.swara_wrap_pct_listening, pct), style = recapBold(13f).copy(color = Color.Black))
                }
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                ) {
                    Text(stringResource(R.string.swara_wrap_mins_unit, mins), style = recapBold(13f).copy(color = Color.White))
                }
            }
        }
    }
}

@Composable
private fun Top5GenresPage(s: StoryState, data: RecapStoryData) {
    val anim = s.pages[P_TOP5_GENRES]
    val genres = s.genres.ifEmpty {
        listOf(
            GenreShare("Pop", 0.42f, (data.stats.totalMs * 0.42).toLong()),
            GenreShare("Indie", 0.24f, (data.stats.totalMs * 0.24).toLong()),
            GenreShare("R&B / Soul", 0.16f, (data.stats.totalMs * 0.16).toLong()),
            GenreShare("Alternative", 0.11f, (data.stats.totalMs * 0.11).toLong()),
            GenreShare("Acoustic", 0.07f, (data.stats.totalMs * 0.07).toLong()),
        )
    }.take(5)

    androidx.compose.foundation.layout.Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
            .graphicsLayer {
                val e = easeOutCubic(anim.enter.value)
                val x = easeInCubic(anim.exit.value)
                alpha = e * (1f - x)
                translationY = (1f - e) * 28.dp.toPx() - x * 32.dp.toPx()
            },
    ) {
        androidx.compose.foundation.layout.Column(
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp),
        ) {
            Text(
                stringResource(R.string.swara_wrap_top5_genres_title),
                style = recapBold(24f, lineHeight = 28f).copy(color = Color.White.copy(alpha = 0.78f)),
            )
            Spacer(Modifier.height(4.dp))
            genres.forEachIndexed { idx, g ->
                val pct = (g.fraction * 100f).toInt().coerceIn(1, 100)
                val mins = (g.playTimeMs / 60_000L).coerceAtLeast(1L)
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val st = easeOutCubic(stagger(anim.enter.value, idx, genres.size))
                            alpha = st
                            translationY = (1f - st) * 24.dp.toPx()
                        },
                ) {
                    Text(
                        "${idx + 1}",
                        style = recapBold(38f, lineHeight = 40f, weight = FontWeight.Light).copy(
                            color = Color.White.copy(alpha = if (idx == 0) 0.95f else 0.55f),
                        ),
                        modifier = Modifier.width(34.dp),
                    )
                    androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                        Text(
                            g.name,
                            style = recapBold(if (idx == 0) 36f else 30f, lineHeight = if (idx == 0) 40f else 34f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "$pct% · $mins menit",
                            style = recapBold(12.5f, weight = FontWeight.Medium).copy(color = Color.White.copy(alpha = 0.60f)),
                        )
                    }
                }
            }
        }
    }
}


// Swara v2.1.13: BitChord Replay-inspired Top 5 Albums / Releases slide
@Composable
private fun Top5AlbumsPage(
    s: StoryState,
    data: RecapStoryData,
) {
    val anim = s.pages[P_TOP5_ALBUMS]
    val enterP = easeOutCubic(anim.enter.value.coerceIn(0f, 1f))
    val exitP = easeInCubic(anim.exit.value.coerceIn(0f, 1f))
    val isEn = remember { java.util.Locale.getDefault().language.equals("en", ignoreCase = true) }

    // Group songs by unique artwork/release so each row represents a distinct top album/release
    val albums = remember(data.songs) {
        data.songs
            .groupBy { it.thumbnailUrl ?: "${it.artistName}:${it.title}" }
            .values
            .map { group ->
                val lead = group.maxByOrNull { it.playTimeMs } ?: group.first()
                Triple(lead, group.sumOf { it.plays }, group.sumOf { it.playTimeMs })
            }
            .sortedByDescending { it.third }
            .take(5)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 26.dp, end = 26.dp, top = 96.dp, bottom = 64.dp)
            .graphicsLayer { alpha = enterP * (1f - exitP) },
    ) {
        Text(
            text = if (isEn) "Your favorite releases" else "Album & rilisan favoritmu",
            style = recapBold(26f, lineHeight = 30f, weight = FontWeight.ExtraBold),
        )
        Spacer(Modifier.height(4.dp))
        albums.forEachIndexed { idx, (lead, totalPlays, totalMs) ->
            val rowP = ((enterP - idx * 0.10f) / 0.50f).coerceIn(0f, 1f)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = rowP
                        translationY = (1f - rowP) * 20.dp.toPx()
                    },
            ) {
                Text(
                    text = "${idx + 1}",
                    style = recapBold(26f, weight = FontWeight.Light).copy(color = Color.White.copy(alpha = 0.72f)),
                    modifier = Modifier.width(26.dp),
                )
                Picture(
                    url = lead.thumbnailUrl,
                    size = 180,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(54.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = lead.title,
                        style = recapBold(16f, weight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${lead.artistName} • ${totalPlays}x • ${(totalMs / 60_000L).coerceAtLeast(1L)} mnt",
                        style = recapBold(12.5f, weight = FontWeight.Medium).copy(color = Color.White.copy(alpha = 0.72f)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// Swara v2.1.13: BitChord Replay-inspired Discovery / Eksplorasi Bulan Ini slide
@Composable
private fun ExploredPage(
    s: StoryState,
    data: RecapStoryData,
) {
    val anim = s.pages[P_EXPLORED]
    val enterP = easeOutCubic(anim.enter.value.coerceIn(0f, 1f))
    val exitP = easeInCubic(anim.exit.value.coerceIn(0f, 1f))
    val isEn = remember { java.util.Locale.getDefault().language.equals("en", ignoreCase = true) }

    val uniqueSongs = data.songs.size.coerceAtLeast(1)
    val uniqueArtists = data.artists.size.coerceAtLeast(1)
    val uniqueAlbums = remember(data.songs) {
        data.songs.mapNotNull { it.thumbnailUrl }.distinct().size.coerceAtLeast(1)
    }

    val rows = remember(uniqueSongs, uniqueArtists, uniqueAlbums, isEn) {
        listOf(
            uniqueSongs to (if (isEn) "different songs" else "lagu berbeda"),
            uniqueArtists to (if (isEn) "different artists" else "artis berbeda"),
            uniqueAlbums to (if (isEn) "different albums" else "album & rilisan berbeda"),
        )
    }

    Column(
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 28.dp, end = 28.dp, top = 96.dp, bottom = 68.dp)
            .graphicsLayer { alpha = enterP * (1f - exitP) },
    ) {
        Text(
            text = if (isEn) "This month you explored" else "Eksplorasi musikmu bulan ini",
            style = recapBold(24f, lineHeight = 28f, weight = FontWeight.ExtraBold).copy(color = Color.White.copy(alpha = 0.88f)),
        )
        Spacer(Modifier.height(28.dp))
        rows.forEachIndexed { idx, (count, label) ->
            val p = ((enterP - idx * 0.14f) / 0.52f).coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .padding(bottom = 22.dp)
                    .graphicsLayer {
                        alpha = p
                        translationY = (1f - p) * 24.dp.toPx()
                    },
            ) {
                Text(
                    text = "${(count * p).toInt().coerceAtLeast(1)}",
                    style = recapBold(56f, lineHeight = 58f, weight = FontWeight.ExtraBold),
                )
                Text(
                    text = label,
                    style = recapBold(18f, lineHeight = 22f, weight = FontWeight.SemiBold).copy(color = Color.White.copy(alpha = 0.78f)),
                )
            }
        }
    }
}
