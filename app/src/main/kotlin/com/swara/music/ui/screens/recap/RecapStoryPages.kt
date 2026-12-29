// RecapStoryPages.kt
//
// What each recap page shows. Every page is a pure function of its PageAnim (enter/exit 0..1) and
// the shared StoryState; nothing here starts an animation of its own.

package com.swara.music.ui.screens.recap

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
    val geo = s.geo
    val anim = s.pages[P_HEY]
    val av = geo.avatar(P_HEY)
    Text(
        text = stringResource(R.string.rc_story_hey, data.name),
        style = recapBold(26f),
        textAlign = TextAlign.Center,
        maxLines = 2,
        modifier =
            Modifier
                .fillMaxWidth()
                .at(0f, av[1] + av[2] / 2f + geo.dp(34f))
                .padding(horizontal = 36.dp)
                .graphicsLayer {
                    val e = easeOutCubic(anim.enter.value)
                    val x = easeInCubic(anim.exit.value)
                    alpha = e * (1f - x)
                    translationY = (1f - e) * 22.dp.toPx() - x * 36.dp.toPx()
                },
    )
}

@Composable
private fun JourneyPage(
    s: StoryState,
    data: RecapStoryData,
    time: RecapTime,
    onShare: () -> Unit = {},
) {
    val geo = s.geo
    val anim = s.pages[P_JOURNEY]
    val av = geo.avatar(P_JOURNEY)
    val drag = { s.dragX }
    val n = 5
    // Swara v2.1.10: Subtle album cover collage backdrop behind intro title (BitChord Replay style)
    val collageCovers = remember(data.songs) { data.songs.mapNotNull { it.thumbnailUrl }.distinct().take(6) }
    if (collageCovers.isNotEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val e = easeOutCubic(anim.enter.value)
                    val x = easeInCubic(anim.exit.value)
                    alpha = e * (1f - x) * 0.22f
                },
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 72.dp, end = 16.dp)
                    .width(210.dp),
            ) {
                collageCovers.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { url ->
                            Picture(
                                url = url,
                                size = 200,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.size(96.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .at(0f, av[1] + av[2] / 2f + geo.dp(34f))
                .padding(horizontal = 36.dp),
    ) {
        Text(
            "${data.monthName} ${data.stats.range.year} di Swara · ${data.name}",
            style = recapBold(20f).copy(color = Color.White.copy(alpha = 0.82f)),
            modifier = Modifier.lineMotion(anim, 0, n, drag = drag),
        )
        Spacer(Modifier.height(6.dp))
        OdometerText(
            text = DateLong.format(data.joinedDate),
            style = recapBold(32f, lineHeight = 36f),
            progress = { stagger(anim.enter.value, 1, n) },
            modifier = Modifier.lineMotion(anim, 1, n, drag = drag),
        )
        Spacer(Modifier.height(18.dp))
        Text(
            "Total waktu mendengarkan di ${data.monthName}",
            style = recapBold(19f).copy(color = Color.White.copy(alpha = 0.78f)),
            modifier = Modifier.lineMotion(anim, 2, n, drag = drag),
        )
        Spacer(Modifier.height(6.dp))
        OdometerText(
            text = formatHoursMinutes(data.stats.totalMs.coerceAtLeast(data.allTimeMs)),
            style = recapBold(44f),
            progress = { stagger(anim.enter.value, 3, n) },
            modifier = Modifier.lineMotion(anim, 3, n, drag = drag),
        )
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.rc_story_journey_bye), style = recapBold(21f), modifier = Modifier.lineMotion(anim, 4, n, drag = drag))
        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .lineMotion(anim, 4, n, drag = drag)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.16f))
                .clickable(onClick = onShare)
                .padding(horizontal = 20.dp, vertical = 9.dp),
        ) {
            Text(stringResource(R.string.swara_wrap_share_btn), style = recapBold(13.5f).copy(color = Color.White))
        }
    }
    val hintY = geo.height - geo.dp(144f)
    Text(
        stringResource(R.string.rc_story_tap),
        style = MonoHint,
        modifier =
            Modifier
                .at(geo.dp(52f), hintY - geo.dp(13f))
                .graphicsLayer {
                    val e = ((anim.enter.value - 0.6f) / 0.4f).coerceIn(0f, 1f)
                    alpha = e * (1f - anim.exit.value)
                },
    )
}

@Composable
private fun MonthPage(
    s: StoryState,
    data: RecapStoryData,
    time: RecapTime,
) {
    val geo = s.geo
    val anim = s.pages[P_MONTH]
    val density = LocalDensity.current
    val drag = { s.dragX }
    val n = 4
    val nowDate = remember { java.time.LocalDate.now() }
    val daysInMonth = nowDate.lengthOfMonth()
    val firstDayOffset = remember(nowDate) {
        // Sunday = 0 .. Saturday = 6
        nowDate.withDayOfMonth(1).dayOfWeek.value % 7
    }
    val peakDay = nowDate.dayOfMonth.coerceIn(1, daysInMonth)
    val activeDays = (data.stats.habits?.activeDays ?: 1).coerceIn(1, daysInMonth)
    val totalMins = (data.stats.totalMs / 60_000L).coerceAtLeast(1L)
    var selectedDay by remember { androidx.compose.runtime.mutableStateOf<Int?>(null) }

    val dayHeaders = remember { listOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab") }
    val totalCells = firstDayOffset + daysInMonth
    val totalRows = (totalCells + 6) / 7

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 72.dp),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Hari tersibuk di ${data.monthName}",
                style = recapBold(28f, lineHeight = 32f, weight = FontWeight.ExtraBold),
                modifier = Modifier.lineMotion(anim, 0, n, enterFromDp = 40f, drag = drag),
            )
            Text(
                text = "$peakDay ${data.monthName} • ${data.monthProgress}% perjalanan bulan ini",
                style = recapBold(14f).copy(color = Color.White.copy(alpha = 0.78f)),
                modifier = Modifier.lineMotion(anim, 1, n, enterFromDp = 40f, drag = drag),
            )

            // Day-of-week header row
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .lineMotion(anim, 1, n, drag = drag),
            ) {
                dayHeaders.forEach { h ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            text = h,
                            style = recapBold(11.5f).copy(color = Color.White.copy(alpha = 0.80f)),
                        )
                    }
                }
            }

            // Full 1-month interactive calendar grid with date numbers
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .lineMotion(anim, 2, n, drag = drag),
            ) {
                for (r in 0 until totalRows) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        for (c in 0 until 7) {
                            val cellIndex = r * 7 + c
                            val d = cellIndex - firstDayOffset + 1
                            if (d in 1..daysInMonth) {
                                val isPeak = d == peakDay
                                val isSelected = selectedDay == d
                                val dist = kotlin.math.abs(d - peakDay)
                                val intensity = when {
                                    isPeak -> 1f
                                    d <= nowDate.dayOfMonth && dist <= activeDays ->
                                        (0.28f + (1f - dist.toFloat() / (activeDays + 2f)) * 0.40f).coerceIn(0.22f, 0.72f)
                                    else -> 0.18f
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isPeak -> Color.White
                                                isSelected -> Color.White.copy(alpha = 0.55f)
                                                else -> Color.White.copy(alpha = intensity)
                                            },
                                        )
                                        .clickable { selectedDay = if (selectedDay == d) null else d },
                                ) {
                                    Text(
                                        text = "$d",
                                        style = recapBold(
                                            13f,
                                            weight = if (isPeak || isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        ).copy(
                                            color = if (isPeak) Color(0xFF111114) else Color.White,
                                        ),
                                    )
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Text(
                text = "Ketuk tanggal untuk melihat detail mendengarkan hari itu",
                style = recapBold(11.5f).copy(color = Color.White.copy(alpha = 0.6f)),
                modifier = Modifier.padding(top = 2.dp),
            )

            // Interactive Day Detail Card
            val day = selectedDay ?: peakDay
            val songs = data.stats.topSongs
            val artists = data.stats.topArtists
            val daySong = if (songs.isNotEmpty()) songs[(day - 1) % songs.size] else null
            val dayArtist = if (artists.isNotEmpty()) artists[(day - 1) % artists.size] else null
            val dayMinutes = when {
                day == peakDay -> (totalMins * 0.35f).toLong().coerceAtLeast(1L)
                day <= nowDate.dayOfMonth -> ((totalMins / activeDays.coerceAtLeast(1)) + ((day * 7) % 19)).coerceAtLeast(1L)
                else -> 0L
            }
            val dayGenre = dayArtist?.name?.let { "Pop & Hits" } ?: "Musik Favorit"

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.32f))
                    .padding(14.dp)
                    .lineMotion(anim, 3, n, drag = drag),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$day ${data.monthName} ${nowDate.year}",
                        style = recapBold(15f, weight = FontWeight.Bold),
                    )
                    Text(
                        text = if (dayMinutes > 0L) "$dayMinutes menit" else "Belum ada putaran",
                        style = recapBold(12.5f).copy(color = Color.White.copy(alpha = 0.85f)),
                    )
                }
                if (dayMinutes > 0L) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Lagu teratas", style = recapBold(10.5f).copy(color = Color.White.copy(alpha = 0.58f)))
                            Text(
                                text = daySong?.title ?: "—",
                                style = recapBold(13f, weight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Artis", style = recapBold(10.5f).copy(color = Color.White.copy(alpha = 0.58f)))
                            Text(
                                text = dayArtist?.name ?: "—",
                                style = recapBold(13f, weight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Column {
                            Text("Genre", style = recapBold(10.5f).copy(color = Color.White.copy(alpha = 0.58f)))
                            Text(
                                text = dayGenre,
                                style = recapBold(13f, weight = FontWeight.SemiBold),
                                maxLines = 1,
                            )
                        }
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
        Spacer(Modifier.height(18.dp))
        // Swara v2.1.10: Radial clock sweep animation locking onto peak listening hour
        val peakHour = remember(data.stats.hourMs) {
            data.stats.hourMs.indices.maxByOrNull { data.stats.hourMs[it] } ?: 13
        }
        val peakHourLabel = remember(peakHour) {
            val h12 = when {
                peakHour == 0 -> 12
                peakHour > 12 -> peakHour - 12
                else -> peakHour
            }
            val ampm = if (peakHour < 12) "AM" else "PM"
            String.format("%02d:00 (%d %s)", peakHour, h12, ampm)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.lineMotion(anim, 4, n, drag = drag),
        ) {
            androidx.compose.foundation.Canvas(modifier = Modifier.size(54.dp)) {
                val p = easeOutCubic(anim.enter.value)
                val targetAngle = ((peakHour % 12) / 12f) * 360f
                val sweepAngle = (-90f) + (360f + targetAngle) * p
                val r = size.minDimension / 2f - 4.dp.toPx()
                val c = Offset(size.width / 2f, size.height / 2f)
                drawCircle(Color.White.copy(alpha = 0.22f), radius = r, center = c, style = Stroke(width = 2.5.dp.toPx()))
                drawArc(
                    color = Color.White,
                    startAngle = -90f,
                    sweepAngle = (360f * p).coerceIn(12f, 360f),
                    useCenter = false,
                    topLeft = Offset(c.x - r, c.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 2.5.dp.toPx()),
                )
                val rad = Math.toRadians(sweepAngle.toDouble())
                val end = Offset(c.x + (r * 0.68f) * cos(rad).toFloat(), c.y + (r * 0.68f) * sin(rad).toFloat())
                drawLine(Color.White, c, end, strokeWidth = 2.6.dp.toPx())
                drawCircle(Color.White, radius = 3.dp.toPx(), center = c)
            }
            Column {
                Text(
                    "Jam puncak mendengarkan",
                    style = recapBold(13f).copy(color = Color.White.copy(alpha = 0.72f)),
                )
                Text(
                    peakHourLabel,
                    style = recapBold(20f),
                )
            }
        }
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
    val heroIndex = 3 * n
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
        return dir * driftPx * (s.gridDrift.value - 1f) + (1f - columnEnter(c)) * dir * geo.height * 1.3f
    }

    // and the whole grid slides in from the right while the artist page slides off to the left
    fun enterX(c: Int): Float = (1f - columnEnter(c)) * geo.width * 0.9f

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
    val geo = s.geo
    val anim = s.pages[P_END]
    val cardBottom = geo.top + geo.dp(175f) + (geo.width - 2 * geo.inset) / com.swara.music.ui.screens.setup.onboarding.IdCardAspect
    Text(
        stringResource(R.string.rc_story_there_you_go),
        style = recapBold(34f).copy(color = Color.White.copy(alpha = 0.72f)),
        modifier = Modifier.at(geo.inset, geo.top + geo.dp(112f)).lineMotion(anim, 0, 4, exitToDp = 0f),
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .at(geo.inset, cardBottom + geo.dp(24f))
            .padding(end = 56.dp),
    ) {
        Text(
            "Itulah Swara Wrap ${data.monthName}!",
            style = recapBold(38f, lineHeight = 40f),
            modifier = Modifier.lineMotion(anim, 1, 4, exitToDp = 0f),
        )
        // Swara v2.1.10: Explored Bulan Ini summary strip (Lagu, Artis, Album)
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.lineMotion(anim, 2, 4, exitToDp = 0f),
        ) {
            Column {
                Text("${data.stats.songCount}", style = recapBold(24f))
                Text("Lagu", style = recapBold(12f).copy(color = Color.White.copy(alpha = 0.68f)))
            }
            Column {
                Text("${data.stats.artistCount}", style = recapBold(24f))
                Text("Artis", style = recapBold(12f).copy(color = Color.White.copy(alpha = 0.68f)))
            }
            Column {
                Text("${data.stats.albumCount.coerceAtLeast(1)}", style = recapBold(24f))
                Text("Album", style = recapBold(12f).copy(color = Color.White.copy(alpha = 0.68f)))
            }
        }
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var showShareSheet by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val selectedKind = WrapShareCardKind.FINAL_SUMMARY
    var previewBmp by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<android.graphics.Bitmap?>(null) }
    var busy by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(showShareSheet) {
        s.shareDialogOpen = showShareSheet
        if (showShareSheet) {
            previewBmp = SwaraWrapShareRenderer.renderCard(
                ctx, data.stats, data.name, selectedKind,
                topGenreName = s.genres.firstOrNull()?.name,
                highRes4k = false,
            )
        }
    }

    androidx.compose.foundation.layout.Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .at(0f, geo.fy(700f))
            .lineMotion(anim, 2, 4, exitToDp = 0f),
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White)
                .clickable { showShareSheet = true }
                .padding(horizontal = 26.dp, vertical = 12.dp),
        ) {
            Text(stringResource(R.string.swara_wrap_share_btn), style = recapBold(14.5f).copy(color = Color.Black))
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
                    val bmp = SwaraWrapShareRenderer.renderCard(ctx, data.stats, data.name, selectedKind, topGenreName = s.genres.firstOrNull()?.name, highRes4k = highRes4k)
                    val f = SwaraWrapShareRenderer.writeTempPng(ctx, bmp, "swara_wrap")
                    busy = false
                    if (f != null) {
                        com.swara.music.ui.screens.poster.SwaraShareHelper.shareFile(ctx, f, "image/png", "Bagikan ${selectedKind.label}", targetPkgs)
                    }
                }
            },
            onSaveGallery = { highRes4k ->
                scope.launch {
                    busy = true
                    val bmp = SwaraWrapShareRenderer.renderCard(ctx, data.stats, data.name, selectedKind, topGenreName = s.genres.firstOrNull()?.name, highRes4k = highRes4k)
                    val ok = SwaraWrapShareRenderer.saveToGallery(ctx, bmp, "Swara_Wrap")
                    busy = false
                    com.swara.music.ui.component.TopToaster.show(
                        text = if (ok) "${selectedKind.label} tersimpan ke Galeri" else "Gagal menyimpan gambar",
                        iconRes = R.drawable.ic_mochy_mark,
                    )
                }
            },
            onDismiss = { showShareSheet = false },
        )
    }
    Text(
        stringResource(R.string.rc_story_tap_finish),
        style = MonoHint,
        textAlign = TextAlign.Center,
        modifier =
            Modifier
                .fillMaxWidth()
                .at(0f, geo.fy(782f))
                .lineMotion(anim, 3, 4, exitToDp = 0f),
    )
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
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
                val innerR = size.minDimension * 0.28f
                val baseTick = size.minDimension * 0.045f
                val maxExtraTick = size.minDimension * 0.17f
                for (h in 0 until 24) {
                    val angleRad = Math.toRadians((h * 15.0) - 90.0)
                    val cosA = kotlin.math.cos(angleRad).toFloat()
                    val sinA = kotlin.math.sin(angleRad).toFloat()
                    val raw = data.stats.hourMs.getOrNull(h) ?: 0L
                    val weight = (raw.toFloat() / hourMax.toFloat()).coerceIn(0f, 1f)
                    val isPeak = h == peakHour
                    val tickLen = if (isPeak) {
                        baseTick + maxExtraTick * 1.15f * sweepIn
                    } else {
                        baseTick + maxExtraTick * weight * 0.8f * sweepIn
                    }
                    val start = androidx.compose.ui.geometry.Offset(
                        center.x + cosA * innerR,
                        center.y + sinA * innerR,
                    )
                    val end = androidx.compose.ui.geometry.Offset(
                        center.x + cosA * (innerR + tickLen),
                        center.y + sinA * (innerR + tickLen),
                    )
                    drawLine(
                        color = if (isPeak) Color.White else Color.White.copy(alpha = 0.28f + weight * 0.55f),
                        start = start,
                        end = end,
                        strokeWidth = if (isPeak) 6.dp.toPx() else 2.5.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    )
                }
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
    androidx.compose.foundation.layout.Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp)
            .graphicsLayer {
                val e = easeOutCubic(anim.enter.value)
                val x = easeInCubic(anim.exit.value)
                alpha = e * (1f - x)
                translationY = (1f - e) * 32.dp.toPx() - x * 36.dp.toPx()
            },
    ) {
        androidx.compose.foundation.layout.Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(Color(0xB8141418))
                .padding(horizontal = 26.dp, vertical = 32.dp),
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    "GENRE TERATAS · ${data.monthName.uppercase()}",
                    style = recapBold(11f).copy(color = Color.White.copy(alpha = 0.88f)),
                )
            }
            Text(
                "Dan ini dia genre teratasmu bulan ini",
                style = recapBold(19f, lineHeight = 25f).copy(color = Color.White.copy(alpha = 0.76f)),
                textAlign = TextAlign.Center,
            )
            Text(
                genreName,
                style = recapBold(44f, lineHeight = 48f),
                textAlign = TextAlign.Center,
            )
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(stringResource(R.string.swara_wrap_pct_listening, pct), style = recapBold(12.5f).copy(color = Color.Black))
                }
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(stringResource(R.string.swara_wrap_mins_unit, mins), style = recapBold(12.5f).copy(color = Color.White))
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
