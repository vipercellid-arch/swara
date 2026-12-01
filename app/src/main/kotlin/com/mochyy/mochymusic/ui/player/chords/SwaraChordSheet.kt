package com.mochyy.mochymusic.ui.player.chords

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import kotlinx.coroutines.delay

private enum class ChordStudioTab(val label: String) {
    LIVE("Live Chord"),
    SHEET("Lembar Chord"),
}

@Composable
fun SwaraChordStudioDialog(
    songTitle: String,
    songArtist: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current
    val isPlaying = playerConnection?.isPlaying?.collectAsState()?.value == true
    val audioSessionId = runCatching { playerConnection?.service?.player?.audioSessionId ?: 0 }.getOrDefault(0)

    var activeTab by remember { mutableStateOf(ChordStudioTab.LIVE) }
    var instrument by remember { mutableStateOf(ChordInstrument.GUITAR) }
    var transpose by remember { mutableIntStateOf(0) }
    var fontSizeSp by remember { mutableFloatStateOf(14f) }
    var autoScrollOn by remember { mutableStateOf(false) }
    var autoScrollSpeed by remember { mutableFloatStateOf(1.0f) }
    var selectedDiagramChord by remember { mutableStateOf<String?>(null) }

    val detector = remember { SwaraLiveChordDetector() }
    val liveState by detector.state.collectAsState()

    LaunchedEffect(audioSessionId) {
        if (audioSessionId > 0) detector.start(audioSessionId)
    }
    LaunchedEffect(songTitle, songArtist) {
        detector.resetSong()
    }
    DisposableEffect(Unit) {
        onDispose { detector.stop() }
    }

    var sheetLoading by remember { mutableStateOf(true) }
    var chordSheet by remember { mutableStateOf<SongChordSheet?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(songTitle, songArtist, reloadNonce) {
        sheetLoading = true
        chordSheet = SwaraChordFetcher.fetchChordSheet(context, songTitle, songArtist)
        sheetLoading = false
    }

    val sheetScrollState = rememberScrollState()
    LaunchedEffect(autoScrollOn, autoScrollSpeed, isPlaying, activeTab) {
        while (autoScrollOn && isPlaying && activeTab == ChordStudioTab.SHEET) {
            val step = (2f * autoScrollSpeed).toInt().coerceAtLeast(1)
            val next = (sheetScrollState.value + step).coerceAtMost(sheetScrollState.maxValue)
            sheetScrollState.scrollTo(next)
            if (next >= sheetScrollState.maxValue) {
                autoScrollOn = false
                break
            }
            delay(45L)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF141418))
                            .border(1.dp, Color(0xFF232326), CircleShape)
                            .clickable(onClick = onDismiss),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.close),
                            contentDescription = "Tutup",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp),
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = songTitle.ifBlank { "Chord Lagu" },
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = songArtist.ifBlank { "Swara Chord Studio" },
                            color = Color(0xFF9A9AA0),
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable {
                                if (isPlaying) playerConnection?.player?.pause() else playerConnection?.player?.play()
                            },
                    ) {
                        Icon(
                            painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                            contentDescription = if (isPlaying) "Jeda" else "Putar",
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF141418))
                            .border(1.dp, Color(0xFF232326), RoundedCornerShape(999.dp))
                            .padding(3.dp),
                    ) {
                        ChordStudioTab.entries.forEach { tab ->
                            val sel = tab == activeTab
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (sel) Color.White else Color.Transparent)
                                    .clickable { activeTab = tab }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = tab.label,
                                    color = if (sel) Color.Black else Color(0xFF9A9AA0),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF141418))
                            .border(1.dp, Color(0xFF232326), RoundedCornerShape(999.dp))
                            .padding(3.dp),
                    ) {
                        ChordInstrument.entries.forEach { inst ->
                            val sel = inst == instrument
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (sel) Color(0xFF2B2B33) else Color.Transparent)
                                    .clickable { instrument = inst }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = inst.label,
                                    color = if (sel) Color.White else Color(0xFF8E8E95),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF121216))
                        .border(1.dp, Color(0xFF232326), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Transpose: ${if (transpose > 0) "+$transpose" else "$transpose"}",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = SwaraChordTheory.capoHint(transpose),
                            color = Color(0xFF9A9AA0),
                            fontSize = 11.sp,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        SmallControlChip("−1") { if (transpose > -6) transpose-- }
                        if (transpose != 0) {
                            SmallControlChip("Reset") { transpose = 0 }
                        }
                        SmallControlChip("+1") { if (transpose < 6) transpose++ }
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (activeTab == ChordStudioTab.LIVE) {
                    LiveChordPanel(
                        liveState = liveState,
                        transpose = transpose,
                        instrument = instrument,
                        isPlaying = isPlaying,
                        onTapChord = { selectedDiagramChord = it },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    ChordSheetPanel(
                        loading = sheetLoading,
                        sheet = chordSheet,
                        transpose = transpose,
                        fontSizeSp = fontSizeSp,
                        autoScrollOn = autoScrollOn,
                        autoScrollSpeed = autoScrollSpeed,
                        scrollState = sheetScrollState,
                        onFontSizeChange = { fontSizeSp = it },
                        onToggleAutoScroll = { autoScrollOn = !autoScrollOn },
                        onSpeedChange = { autoScrollSpeed = it },
                        onTapChord = { selectedDiagramChord = it },
                        onRetry = { reloadNonce++ },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            val diagChord = selectedDiagramChord
            if (diagChord != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.76f))
                        .clickable { selectedDiagramChord = null },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFF141418))
                            .border(1.dp, Color(0xFF2B2B33), RoundedCornerShape(24.dp))
                            .clickable(enabled = false) {}
                            .padding(20.dp),
                    ) {
                        Text(
                            text = "Diagram Chord $diagChord",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Instrumen: ${instrument.label}",
                            color = Color(0xFF9A9AA0),
                            fontSize = 12.5.sp,
                        )
                        Spacer(Modifier.height(16.dp))
                        ChordDiagramCanvas(
                            chordName = diagChord,
                            instrument = instrument,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(175.dp),
                        )
                        Spacer(Modifier.height(16.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White)
                                .clickable { selectedDiagramChord = null },
                        ) {
                            Text("Tutup", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveChordPanel(
    liveState: LiveChordSnapshot,
    transpose: Int,
    instrument: ChordInstrument,
    isPlaying: Boolean,
    onTapChord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shownChord = if (liveState.currentChord == "—") "—" else SwaraChordTheory.transposeChord(liveState.currentChord, transpose)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF121216))
                .border(1.dp, Color(0xFF26262E), RoundedCornerShape(24.dp))
                .clickable(enabled = shownChord != "—") { onTapChord(shownChord) }
                .padding(vertical = 22.dp, horizontal = 18.dp),
        ) {
            Text(
                text = if (isPlaying) "LIVE CHORD REAL-TIME" else "PEMUTARAN DIJEDA",
                color = if (isPlaying) Color(0xFF4ADE80) else Color(0xFF9A9AA0),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
            Spacer(Modifier.height(8.dp))
            AnimatedContent(
                targetState = shownChord,
                transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(110)) },
                label = "heroChord",
            ) { ch ->
                Text(
                    text = ch,
                    color = Color.White,
                    fontSize = 58.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Perkiraan Nada Dasar: ${liveState.keyEstimate}",
                color = Color(0xFF9A9AA0),
                fontSize = 12.5.sp,
            )
            if (!liveState.visualizerActive) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Putar lagu untuk mulai analisis audio langsung dari ExoPlayer.",
                    color = Color(0xFF77777D),
                    fontSize = 11.5.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (liveState.recentChords.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Progresi Chord Terdeteksi", color = Color(0xFF9A9AA0), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    liveState.recentChords.forEachIndexed { idx, rawCh ->
                        val tCh = SwaraChordTheory.transposeChord(rawCh, transpose)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (idx == 0) Color.White else Color(0xFF18181E))
                                .border(1.dp, Color(0xFF2B2B33), RoundedCornerShape(12.dp))
                                .clickable { onTapChord(tCh) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = tCh,
                                color = if (idx == 0) Color.Black else Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        if (shownChord != "—") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF121216))
                    .border(1.dp, Color(0xFF232326), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Posisi Jari $shownChord (${instrument.label})",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(12.dp))
                ChordDiagramCanvas(
                    chordName = shownChord,
                    instrument = instrument,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF121216))
                .border(1.dp, Color(0xFF232326), RoundedCornerShape(18.dp))
                .padding(14.dp),
        ) {
            Text("Spektrum 12 Nada (Chromagram)", color = Color(0xFF9A9AA0), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                for (i in 0 until 12) {
                    val hFrac by animateFloatAsState(
                        targetValue = liveState.chromaBins.getOrElse(i) { 0f }.coerceIn(0.08f, 1f),
                        animationSpec = tween(120),
                        label = "chroma$i",
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height((44f * hFrac).dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White.copy(alpha = 0.25f + hFrac * 0.75f)),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = SwaraChordTheory.NOTES_SHARP[i],
                            color = Color(0xFF8E8E95),
                            fontSize = 9.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChordSheetPanel(
    loading: Boolean,
    sheet: SongChordSheet?,
    transpose: Int,
    fontSizeSp: Float,
    autoScrollOn: Boolean,
    autoScrollSpeed: Float,
    scrollState: androidx.compose.foundation.ScrollState,
    onFontSizeChange: (Float) -> Unit,
    onToggleAutoScroll: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onTapChord: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
                    Text("Mencari lembar chord & lirik…", color = Color(0xFF9A9AA0), fontSize = 13.5.sp)
                }
            }
            return
        }

        if (sheet == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Lembar chord online belum ditemukan untuk lagu ini.\nKamu tetap bisa memakai tab Live Chord Real-Time!",
                        color = Color(0xFF9A9AA0),
                        fontSize = 13.5.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 19.sp,
                    )
                    SmallControlChip("Coba Cari Lagi", onClick = onRetry)
                }
            }
            return
        }

        if (sheet.uniqueChords.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                sheet.uniqueChords.forEach { raw ->
                    val tCh = SwaraChordTheory.transposeChord(raw, transpose)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1A1A22))
                            .border(1.dp, Color(0xFF2D2D36), RoundedCornerShape(10.dp))
                            .clickable { onTapChord(tCh) }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                    ) {
                        Text(tCh, color = Color(0xFF60A5FA), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF121216))
                .border(1.dp, Color(0xFF232326), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (autoScrollOn) Color.White else Color(0xFF1E1E24))
                    .clickable(onClick = onToggleAutoScroll)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = if (autoScrollOn) "Auto-Scroll ON" else "Auto-Scroll",
                    color = if (autoScrollOn) Color.Black else Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (autoScrollOn) {
                Slider(
                    value = autoScrollSpeed,
                    onValueChange = onSpeedChange,
                    valueRange = 0.5f..2.2f,
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White),
                    modifier = Modifier.weight(1f),
                )
                Text("${String.format("%.1f", autoScrollSpeed)}x", color = Color(0xFF9A9AA0), fontSize = 11.sp)
            } else {
                Spacer(Modifier.weight(1f))
                SmallControlChip("A−") { onFontSizeChange((fontSizeSp - 1.5f).coerceAtLeast(10f)) }
                SmallControlChip("A+") { onFontSizeChange((fontSizeSp + 1.5f).coerceAtMost(22f)) }
            }
        }

        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0E0E12))
                .border(1.dp, Color(0xFF1F1F26), RoundedCornerShape(18.dp))
                .verticalScroll(scrollState)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "Sumber: ${sheet.source} · Ketuk chord di atas untuk lihat posisi jari",
                color = Color(0xFF6E6E75),
                fontSize = 11.sp,
            )
            Spacer(Modifier.height(8.dp))
            sheet.lines.forEach { line ->
                val shown = if (line.isChordLine) SwaraChordTheory.transposeLine(line.text, transpose) else line.text
                Text(
                    text = shown,
                    color = if (line.isChordLine) Color(0xFF60A5FA) else Color.White.copy(alpha = 0.90f),
                    fontSize = fontSizeSp.sp,
                    fontWeight = if (line.isChordLine) FontWeight.Bold else FontWeight.Normal,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = (fontSizeSp * 1.38f).sp,
                )
            }
            Spacer(Modifier.height(60.dp))
        }
    }
}

@Composable
private fun SmallControlChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xFF1E1E24))
            .border(1.dp, Color(0xFF2E2E38), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ChordDiagramCanvas(
    chordName: String,
    instrument: ChordInstrument,
    modifier: Modifier = Modifier,
) {
    val data = remember(chordName) { SwaraChordTheory.getDiagram(chordName) }
    if (instrument == ChordInstrument.PIANO) {
        Canvas(modifier = modifier) {
            val whiteCount = 14
            val whiteW = size.width / whiteCount
            val whiteH = size.height
            val whiteSemitones = intArrayOf(0, 2, 4, 5, 7, 9, 11)
            for (i in 0 until whiteCount) {
                val sem = whiteSemitones[i % 7]
                val active = sem in data.pianoSemitones
                val x = i * whiteW
                drawRoundRect(
                    color = if (active) Color(0xFF60A5FA) else Color(0xFFF2F2F5),
                    topLeft = Offset(x + 1.5f, 0f),
                    size = Size(whiteW - 3f, whiteH),
                    cornerRadius = CornerRadius(6f, 6f),
                )
            }
            val blackOffsets = mapOf(0 to 1, 1 to 3, 3 to 6, 4 to 8, 5 to 10)
            val blackW = whiteW * 0.62f
            val blackH = whiteH * 0.62f
            for (oct in 0 until 2) {
                blackOffsets.forEach { (whiteIdx, sem) ->
                    val x = (oct * 7 + whiteIdx + 1) * whiteW - blackW / 2f
                    val active = sem in data.pianoSemitones
                    drawRoundRect(
                        color = if (active) Color(0xFF3B82F6) else Color(0xFF141418),
                        topLeft = Offset(x, 0f),
                        size = Size(blackW, blackH),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                }
            }
        }
    } else {
        val frets = if (instrument == ChordInstrument.GUITAR) data.guitarFrets else data.ukuleleFrets
        val minPositive = frets.filter { it > 0 }.minOrNull() ?: 1
        val maxPositive = frets.filter { it > 0 }.maxOrNull() ?: 4
        val startFret = if (maxPositive > 5) minPositive else 1
        val numStrings = frets.size
        val numFrets = 5

        Canvas(modifier = modifier) {
            val padX = size.width * 0.16f
            val padTop = size.height * 0.16f
            val padBot = size.height * 0.10f
            val gridW = size.width - padX * 2f
            val gridH = size.height - padTop - padBot
            val strGap = gridW / (numStrings - 1)
            val fretGap = gridH / numFrets

            drawLine(
                color = Color.White,
                start = Offset(padX, padTop),
                end = Offset(padX + gridW, padTop),
                strokeWidth = if (startFret == 1) 6f else 2f,
            )
            for (f in 1..numFrets) {
                val y = padTop + f * fretGap
                drawLine(
                    color = Color.White.copy(alpha = 0.28f),
                    start = Offset(padX, y),
                    end = Offset(padX + gridW, y),
                    strokeWidth = 2f,
                )
            }
            for (s in 0 until numStrings) {
                val x = padX + s * strGap
                drawLine(
                    color = Color.White.copy(alpha = 0.45f),
                    start = Offset(x, padTop),
                    end = Offset(x, padTop + gridH),
                    strokeWidth = 2.2f,
                )
                val fretVal = frets[s]
                if (fretVal == 0) {
                    drawCircle(
                        color = Color(0xFF4ADE80),
                        radius = 6f,
                        center = Offset(x, padTop - 14f),
                    )
                } else if (fretVal < 0) {
                    val cy = padTop - 14f
                    drawLine(Color(0xFFFF8A80), Offset(x - 5f, cy - 5f), Offset(x + 5f, cy + 5f), 2.5f)
                    drawLine(Color(0xFFFF8A80), Offset(x + 5f, cy - 5f), Offset(x - 5f, cy + 5f), 2.5f)
                } else {
                    val rel = (fretVal - startFret + 1).coerceIn(1, numFrets)
                    val cy = padTop + (rel - 0.5f) * fretGap
                    drawCircle(
                        color = Color(0xFF60A5FA),
                        radius = (fretGap * 0.34f).coerceAtMost(14f),
                        center = Offset(x, cy),
                    )
                }
            }
        }
    }
}


/**
 * Compact inline Chord bar displayed directly above the Lyrics list when Chord Lagu (BETA) is enabled.
 * Tap any chord pill to open the compact instrument/diagram settings modal.
 */
@Composable
fun SwaraInlineChordBanner(
    songTitle: String,
    songArtist: String,
    instrument: ChordInstrument,
    transpose: Int,
    onOpenSettings: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current
    val audioSessionId = runCatching { playerConnection?.service?.player?.audioSessionId ?: 0 }.getOrDefault(0)
    val detector = remember { SwaraLiveChordDetector() }
    val liveState by detector.state.collectAsState()

    LaunchedEffect(audioSessionId) {
        if (audioSessionId > 0) detector.start(audioSessionId)
    }
    LaunchedEffect(songTitle, songArtist) {
        detector.resetSong()
    }
    DisposableEffect(Unit) {
        onDispose { detector.stop() }
    }

    val shownChord = if (liveState.currentChord == "—") "—" else SwaraChordTheory.transposeChord(liveState.currentChord, transpose)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.42f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White)
                .clickable { onOpenSettings(shownChord.takeIf { it != "—" }) }
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = shownChord,
                color = Color.Black,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Chord (${instrument.label}) · ${liveState.keyEstimate}",
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (liveState.recentChords.size > 1) {
                Text(
                    text = liveState.recentChords.take(5).joinToString("  ·  ") { SwaraChordTheory.transposeChord(it, transpose) },
                    color = Color.White.copy(alpha = 0.56f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .clickable { onOpenSettings(shownChord.takeIf { it != "—" }) }
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text("Diagram", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * Compact OLED modal for configuring Chord instrument (Guitar / Ukulele / Piano),
 * Transpose (-6..+6), and viewing the finger position diagram directly over Lyrics.
 */
@Composable
fun SwaraChordCompactSettingsDialog(
    initialChord: String?,
    instrument: ChordInstrument,
    transpose: Int,
    onInstrumentChange: (ChordInstrument) -> Unit,
    onTransposeChange: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val activeChord = initialChord?.takeIf { it.isNotBlank() && it != "—" } ?: "C"
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = true),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF141418))
                .border(1.dp, Color(0xFF2B2B33), RoundedCornerShape(24.dp))
                .padding(18.dp),
        ) {
            Text(
                text = "Pengaturan Chord (BETA)",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF0E0E12))
                    .border(1.dp, Color(0xFF232326), RoundedCornerShape(999.dp))
                    .padding(3.dp),
            ) {
                ChordInstrument.entries.forEach { inst ->
                    val sel = inst == instrument
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (sel) Color.White else Color.Transparent)
                            .clickable { onInstrumentChange(inst) }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = inst.label,
                            color = if (sel) Color.Black else Color(0xFF9A9AA0),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0E0E12))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "Transpose: ${if (transpose > 0) "+$transpose" else "$transpose"}",
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallControlChip("−1") { if (transpose > -6) onTransposeChange(transpose - 1) }
                    if (transpose != 0) SmallControlChip("0") { onTransposeChange(0) }
                    SmallControlChip("+1") { if (transpose < 6) onTransposeChange(transpose + 1) }
                }
            }

            Text(
                text = "Posisi Jari $activeChord (${instrument.label})",
                color = Color(0xFF9A9AA0),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
            )
            ChordDiagramCanvas(
                chordName = activeChord,
                instrument = instrument,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp),
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White)
                    .clickable(onClick = onDismiss),
            ) {
                Text("Selesai", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}
