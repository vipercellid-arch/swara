package com.swara.music.ui.screens.search
import kotlinx.coroutines.delay

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.swara.music.LocalPlayerConnection
import com.swara.music.R
import com.swara.music.playback.queues.YouTubeQueue
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

private enum class SoundSearchTab(val label: String) {
    RECOGNIZE("Kenali Lagu"),
    VOICE_LYRICS("Ucapkan / Lirik"),
}

/**
 * Circular OLED Microphone button placed beside the SearchField in Swara's Search screen.
 */
@Composable
fun SwaraSoundSearchMicButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(SearchFieldHeight)
            .clip(CircleShape)
            .background(SearchColors.Field)
            .border(1.dp, SearchColors.Divider, CircleShape)
            .clickable(onClick = onClick),
    ) {
        Icon(
            painter = painterResource(R.drawable.mic),
            contentDescription = "Pengenalan Musik lagu",
            tint = SearchColors.Primary,
            modifier = Modifier.size(21.dp),
        )
    }
}

/**
 * Full-screen OLED Swara Sound Search Dialog:
 * - Mode 1: Kenali Lagu (Ambient Music Acoustic Fingerprinting)
 * - Mode 2: Ucapkan / Lirik (SpeechRecognizer ID/EN -> direct Swara search)
 * - Auto-pauses active Swara playback while listening
 * - Automatically matches recognized track on YouTube Music for 1-tap Play
 * - Local recognition history
 */
@Composable
fun SwaraSoundSearchDialog(
    navController: NavController,
    onSearchQuery: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playerConnection = LocalPlayerConnection.current

    var activeTab by remember { mutableStateOf(SoundSearchTab.RECOGNIZE) }
    var isListening by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Ketuk mikrofon untuk mulai mendengarkan") }
    var spokenPartial by remember { mutableStateOf("") }
    var amplitude by remember { mutableFloatStateOf(0f) }
    var recognized by remember { mutableStateOf<SoundRecognitionResult?>(null) }
    var matchedSong by remember { mutableStateOf<SongItem?>(null) }
    var matchingCatalog by remember { mutableStateOf(false) }
    var previewPlaying by remember { mutableStateOf(false) }
    var previewLoading by remember { mutableStateOf(false) }
    var previewProgress by remember { mutableFloatStateOf(0f) }
    var previewJob by remember { mutableStateOf<Job?>(null) }
    var previewExo by remember { mutableStateOf<androidx.media3.exoplayer.ExoPlayer?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showHistory by remember { mutableStateOf(false) }

    val history = remember { mutableStateListOf<SoundRecognitionResult>() }
    var listenJob by remember { mutableStateOf<Job?>(null) }
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var listenTrigger by remember { mutableIntStateOf(0) }

    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasAudioPerm = granted
        if (granted) {
            listenTrigger++
        } else {
            errorMessage = "Izin mikrofon diperlukan agar Swara dapat mendengarkan lagu."
        }
    }

    LaunchedEffect(Unit) {
        history.clear()
        history.addAll(SwaraSoundSearchEngine.loadHistory(context))
    }

    fun pauseSwaraIfPlaying() {
        runCatching {
            if (playerConnection?.player?.isPlaying == true) {
                playerConnection.player.pause()
            }
        }
    }

    fun stopAllListening() {
        listenJob?.cancel()
        listenJob = null
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
        isListening = false
        amplitude = 0f
        previewJob?.cancel()
        previewJob = null
        runCatching { previewExo?.release() }
        previewExo = null
        previewPlaying = false
        previewLoading = false
        previewProgress = 0f
    }

    fun stopPreviewOnly() {
        previewJob?.cancel()
        previewJob = null
        runCatching { previewExo?.release() }
        previewExo = null
        previewPlaying = false
        previewLoading = false
        previewProgress = 0f
    }

    fun toggleChorusPreview(videoId: String?) {
        if (previewPlaying || previewLoading) {
            stopPreviewOnly()
            return
        }
        val id = videoId ?: return
        pauseSwaraIfPlaying()
        stopPreviewOnly()
        previewLoading = true
        previewJob = scope.launch {
            try {
                val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
                val streamData = withContext(Dispatchers.IO) {
                    com.swara.music.utils.YTPlayerUtils.playerResponseForPlayback(
                        id,
                        audioQuality = com.swara.music.constants.AudioQuality.AUTO,
                        connectivityManager = cm,
                    ).getOrNull()
                }
                if (streamData == null) {
                    previewLoading = false
                    return@launch
                }
                val http = androidx.media3.datasource.DefaultHttpDataSource.Factory()
                    .setDefaultRequestProperties(streamData.streamHeaders)
                    .setAllowCrossProtocolRedirects(true)
                streamData.streamHeaders["User-Agent"]?.let { http.setUserAgent(it) }
                val exo = androidx.media3.exoplayer.ExoPlayer.Builder(context)
                    .setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(http))
                    .build()
                    .apply {
                        setAudioAttributes(
                            androidx.media3.common.AudioAttributes.Builder()
                                .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                                .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC)
                                .build(),
                            false,
                        )
                        repeatMode = androidx.media3.common.Player.REPEAT_MODE_OFF
                        setMediaItem(androidx.media3.common.MediaItem.fromUri(streamData.streamUrl))
                        prepare()
                        playWhenReady = true
                    }
                previewExo = exo
                // Wait briefly for duration to resolve, then jump to chorus region (~32% of track, clamped 30s..65s)
                var waited = 0
                while (exo.duration <= 0L && waited < 4000) {
                    delay(80)
                    waited += 80
                }
                val dur = exo.duration
                val chorusStartMs = if (dur > 60_000L) {
                    (dur * 0.32f).toLong().coerceIn(28_000L, 65_000L)
                } else {
                    0L
                }
                if (chorusStartMs > 0L) {
                    exo.seekTo(chorusStartMs)
                }
                previewLoading = false
                previewPlaying = true
                val previewDurationMs = 25_000L
                val startedAt = System.currentTimeMillis()
                while (previewPlaying) {
                    val elapsed = System.currentTimeMillis() - startedAt
                    previewProgress = (elapsed.toFloat() / previewDurationMs.toFloat()).coerceIn(0f, 1f)
                    if (elapsed >= previewDurationMs || exo.playbackState == androidx.media3.common.Player.STATE_ENDED) {
                        break
                    }
                    delay(60)
                }
            } finally {
                runCatching { previewExo?.release() }
                previewExo = null
                previewPlaying = false
                previewLoading = false
                previewProgress = 0f
            }
        }
    }


    fun resolveOnSwaraCatalog(res: SoundRecognitionResult) {
        matchingCatalog = true
        matchedSong = null
        scope.launch {
            val q = listOf(res.title, res.artist).filter { it.isNotBlank() }.joinToString(" ")
            val found = withContext(Dispatchers.IO) {
                runCatching {
                    YouTube.search(q, YouTube.SearchFilter.FILTER_SONG).getOrNull()
                        ?.items
                        ?.filterIsInstance<SongItem>()
                        ?.firstOrNull()
                }.getOrNull()
            }
            matchedSong = found
            matchingCatalog = false
        }
    }

    fun startRecognizeMusic() {
        if (!hasAudioPerm) {
            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        stopAllListening()
        pauseSwaraIfPlaying()
        recognized = null
        matchedSong = null
        errorMessage = null
        spokenPartial = ""
        showHistory = false
        isListening = true
        statusText = "Mendengarkan musik di sekitar…"

        listenJob = scope.launch {
            val result = SwaraSoundSearchEngine.listenAndIdentify(
                maxSeconds = 11,
                onAmplitude = { amp -> amplitude = amp },
                onStatus = { st -> statusText = st },
            )
            isListening = false
            amplitude = 0f
            if (result != null) {
                recognized = result
                statusText = "Lagu berhasil dikenali!"
                SwaraSoundSearchEngine.saveToHistory(context, result)
                history.clear()
                history.addAll(SwaraSoundSearchEngine.loadHistory(context))
                resolveOnSwaraCatalog(result)
            } else {
                errorMessage = "Belum menemukan lagu yang cocok. Dekatkan HP ke sumber suara lalu ketuk mikrofon lagi."
                statusText = "Ketuk mikrofon untuk mencoba lagi"
            }
        }
    }

    fun startVoiceLyrics() {
        if (!hasAudioPerm) {
            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            errorMessage = "Layanan pengenalan suara belum tersedia di perangkat ini."
            return
        }
        stopAllListening()
        pauseSwaraIfPlaying()
        recognized = null
        matchedSong = null
        errorMessage = null
        spokenPartial = ""
        showHistory = false
        isListening = true
        statusText = "Ucapkan judul lagu, artis, atau lirik…"

        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = sr
        sr.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    statusText = "Silakan bicara sekarang…"
                }
                override fun onBeginningOfSpeech() {
                    statusText = "Mendengarkan suaramu…"
                }
                override fun onRmsChanged(rmsdB: Float) {
                    amplitude = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                }
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() {
                    statusText = "Memproses ucapan…"
                    amplitude = 0f
                }
                override fun onError(error: Int) {
                    isListening = false
                    amplitude = 0f
                    errorMessage = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Suara belum terdengar jelas. Coba ucapkan lagi lebih dekat."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Koneksi internet dibutuhkan untuk pencarian suara."
                        else -> "Gagal mengenali suara. Ketuk mikrofon untuk mencoba lagi."
                    }
                    statusText = "Ketuk mikrofon untuk mencoba lagi"
                }
                override fun onResults(results: Bundle?) {
                    isListening = false
                    amplitude = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    if (best.isNotBlank()) {
                        spokenPartial = best
                        onDismiss()
                        onSearchQuery(best)
                    } else {
                        errorMessage = "Tidak ada kata yang terdeteksi. Coba lagi."
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!p.isNullOrBlank()) spokenPartial = p
                }
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            },
        )
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        runCatching { sr.startListening(intent) }.onFailure {
            isListening = false
            errorMessage = "Tidak dapat memulai mikrofon suara."
        }
    }

    LaunchedEffect(listenTrigger) {
        if (listenTrigger > 0) {
            if (activeTab == SoundSearchTab.RECOGNIZE) startRecognizeMusic() else startVoiceLyrics()
        }
    }

    // Auto-start listening when dialog opens if permission already granted
    LaunchedEffect(Unit) {
        if (hasAudioPerm) {
            startRecognizeMusic()
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopAllListening() }
    }

    val smoothAmp by animateFloatAsState(
        targetValue = if (isListening) amplitude.coerceIn(0.08f, 1f) else 0f,
        animationSpec = tween(120),
        label = "soundAmp",
    )

    Dialog(
        onDismissRequest = {
            stopAllListening()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(com.swara.music.ui.theme.rememberSwaraPalette().bg)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Subtle Swara OLED radial glow responding to real-time mic volume
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFFFFF).copy(alpha = 0.06f + smoothAmp * 0.14f),
                                com.swara.music.ui.theme.rememberSwaraPalette().cardElevated.copy(alpha = 0.35f),
                                com.swara.music.ui.theme.rememberSwaraPalette().bg,
                            ),
                            radius = 900f + smoothAmp * 350f,
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(com.swara.music.ui.screens.audiolab.LabColors.Card)
                            .border(1.dp, com.swara.music.ui.theme.rememberSwaraPalette().cardBorder, CircleShape)
                            .clickable {
                                stopAllListening()
                                onDismiss()
                            },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.close),
                            contentDescription = "Tutup",
                            tint = com.swara.music.ui.screens.audiolab.LabColors.Primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Text(
                        text = "Pengenalan Musik",
                        color = com.swara.music.ui.screens.audiolab.LabColors.Primary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (showHistory) com.swara.music.ui.screens.audiolab.LabColors.Primary else com.swara.music.ui.screens.audiolab.LabColors.Card)
                            .border(1.dp, com.swara.music.ui.screens.audiolab.LabColors.StageLine, CircleShape)
                            .clickable { showHistory = !showHistory },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.music_history),
                            contentDescription = "Riwayat lagu dikenali",
                            tint = if (showHistory) com.swara.music.ui.screens.audiolab.LabColors.Card else com.swara.music.ui.screens.audiolab.LabColors.Primary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (showHistory) {
                    SoundRecognitionHistoryView(
                        history = history,
                        onPick = { item ->
                            val q = listOf(item.title, item.artist).filter { it.isNotBlank() }.joinToString(" ")
                            stopAllListening()
                            onDismiss()
                            onSearchQuery(q)
                        },
                        onDelete = { item ->
                            SwaraSoundSearchEngine.removeFromHistory(context, item)
                            history.remove(item)
                        },
                        onClearAll = {
                            SwaraSoundSearchEngine.clearHistory(context)
                            history.clear()
                        },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    AnimatedContent(
                        targetState = recognized,
                        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                        modifier = Modifier.weight(1f),
                        label = "soundResult",
                    ) { result ->
                        if (result != null) {
                            val playableVideoId = matchedSong?.id ?: result.youtubeVideoId
                            val canPlayNow = playableVideoId != null && playerConnection != null
                            // Recognized Song Card — Google-style instant match in pure Swara Dark OLED UI
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(com.swara.music.ui.theme.rememberSwaraPalette().card)
                                        .border(1.dp, com.swara.music.ui.theme.rememberSwaraPalette().cardBorder, RoundedCornerShape(999.dp))
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = "LAGU DITEMUKAN",
                                        color = Color(0xFFD4D4D8),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.1.sp,
                                    )
                                }

                                Spacer(Modifier.height(16.dp))

                                Box(
                                    modifier = Modifier
                                        .size(204.dp)
                                        .clip(RoundedCornerShape(26.dp))
                                        .background(com.swara.music.ui.theme.rememberSwaraPalette().card)
                                        .border(
                                            width = if (previewPlaying) 2.dp else 1.dp,
                                            color = if (previewPlaying) com.swara.music.ui.theme.rememberSwaraPalette().textPrimary else com.swara.music.ui.theme.rememberSwaraPalette().cardBorder,
                                            shape = RoundedCornerShape(26.dp),
                                        )
                                        .clickable(enabled = playableVideoId != null) {
                                            toggleChorusPreview(playableVideoId)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val art = result.coverUrl ?: matchedSong?.thumbnail
                                    if (!art.isNullOrBlank()) {
                                        AsyncImage(
                                            model = art,
                                            contentDescription = result.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(R.drawable.music_note),
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.5f),
                                            modifier = Modifier.size(64.dp),
                                        )
                                    }
                                    // Subtle OLED Chorus Preview badge on cover
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 10.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Color.Black.copy(alpha = 0.72f))
                                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(999.dp))
                                            .padding(horizontal = 12.dp, vertical = 5.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            if (previewLoading) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(12.dp),
                                                    strokeWidth = 1.8.dp,
                                                    color = com.swara.music.ui.screens.audiolab.LabColors.Primary,
                                                )
                                                Text("Memuat reff…", color = com.swara.music.ui.screens.audiolab.LabColors.Primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            } else if (previewPlaying) {
                                                val secLeft = ((1f - previewProgress) * 25f).toInt().coerceIn(0, 25)
                                                Icon(
                                                    painter = painterResource(R.drawable.pause),
                                                    contentDescription = "Hentikan pratinjau",
                                                    tint = com.swara.music.ui.screens.audiolab.LabColors.Primary,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                                Text("Pratinjau · ${secLeft}d", color = com.swara.music.ui.screens.audiolab.LabColors.Primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            } else {
                                                Icon(
                                                    painter = painterResource(R.drawable.play),
                                                    contentDescription = "Putar pratinjau reff",
                                                    tint = com.swara.music.ui.screens.audiolab.LabColors.Primary,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                                Text("Ketuk Pratinjau", color = com.swara.music.ui.screens.audiolab.LabColors.Primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(20.dp))
                                Text(
                                    text = result.title,
                                    color = com.swara.music.ui.screens.audiolab.LabColors.Primary,
                                    fontSize = 23.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (result.artist.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = result.artist,
                                        color = Color(0xFFA1A1AA),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (!result.album.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = result.album,
                                        color = Color(0xFF71717A),
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                Spacer(Modifier.height(24.dp))

                                // Primary Play Now button (instant via Shazam youtubeVideoId or YouTube Music match)
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color.White)
                                        .clickable(enabled = !matchingCatalog || canPlayNow) {
                                            stopPreviewOnly()
                                            if (playableVideoId != null && playerConnection != null) {
                                                playerConnection.playQueue(YouTubeQueue(WatchEndpoint(videoId = playableVideoId)))
                                                onDismiss()
                                            } else {
                                                stopPreviewOnly()
                                                val q = listOf(result.title, result.artist).filter { it.isNotBlank() }.joinToString(" ")
                                                onDismiss()
                                                onSearchQuery(q)
                                            }
                                        },
                                ) {
                                    if (matchingCatalog && !canPlayNow) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.Black,
                                            )
                                            Text("Menyiapkan lagu di Swara…", color = Color.Black, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        }
                                    } else {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(
                                                painter = painterResource(R.drawable.play),
                                                contentDescription = null,
                                                tint = Color.Black,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Text(
                                                text = if (canPlayNow) "Putar Sekarang" else "Cari & Putar di Swara",
                                                color = Color.Black,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(com.swara.music.ui.screens.audiolab.LabColors.Card)
                                            .border(1.dp, com.swara.music.ui.theme.rememberSwaraPalette().cardBorder, RoundedCornerShape(999.dp))
                                            .clickable {
                                                val q = listOf(result.title, result.artist).filter { it.isNotBlank() }.joinToString(" ")
                                                onDismiss()
                                                onSearchQuery(q)
                                            },
                                    ) {
                                        Text("Lihat Semua Hasil", color = com.swara.music.ui.screens.audiolab.LabColors.Primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(com.swara.music.ui.screens.audiolab.LabColors.Card)
                                            .border(1.dp, com.swara.music.ui.theme.rememberSwaraPalette().cardBorder, RoundedCornerShape(999.dp))
                                            .clickable { startRecognizeMusic() },
                                    ) {
                                        Text("Cari Lagi", color = com.swara.music.ui.screens.audiolab.LabColors.Primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        } else {
                            // Listening / Idle Visualizer Stage
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                SoundPulseOrb(
                                    isListening = isListening,
                                    amplitude = smoothAmp,
                                    onClick = {
                                        if (isListening) {
                                            stopAllListening()
                                            statusText = "Dihentikan. Ketuk mikrofon untuk mulai lagi"
                                        } else {
                                            if (activeTab == SoundSearchTab.RECOGNIZE) startRecognizeMusic() else startVoiceLyrics()
                                        }
                                    },
                                )

                                Spacer(Modifier.height(26.dp))

                                SoundWaveBars(
                                    isListening = isListening,
                                    amplitude = smoothAmp,
                                    modifier = Modifier
                                        .fillMaxWidth(0.78f)
                                        .height(42.dp),
                                )

                                Spacer(Modifier.height(20.dp))

                                Text(
                                    text = statusText,
                                    color = com.swara.music.ui.screens.audiolab.LabColors.Primary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                )

                                if (spokenPartial.isNotBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = "“$spokenPartial”",
                                        color = com.swara.music.ui.theme.rememberSwaraPalette().textPrimary,
                                        fontSize = 15.sp,
                                        textAlign = TextAlign.Center,
                                    )
                                }

                                if (!errorMessage.isNullOrBlank()) {
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        text = errorMessage.orEmpty(),
                                        color = Color(0xFFFF8A80),
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 18.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                    )

                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundPulseOrb(
    isListening: Boolean,
    amplitude: Float,
    onClick: () -> Unit,
) {
    val inf = rememberInfiniteTransition(label = "orbPulse")
    val ring1 by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "ring1",
    )
    val ring2 by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, delayMillis = 900, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "ring2",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(210.dp),
    ) {
        if (isListening) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseR = size.minDimension * 0.28f
                val maxR = size.minDimension * (0.46f + amplitude * 0.06f)
                listOf(ring1, ring2).forEach { p ->
                    val r = baseR + (maxR - baseR) * p
                    drawCircle(
                        color = (if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF0F172A) else Color.White).copy(alpha = (1f - p) * (0.28f + amplitude * 0.25f)),
                        radius = r,
                        center = center,
                    )
                }
            }
        }

        val orbScale = 1f + if (isListening) amplitude * 0.14f else 0f
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size((116f * orbScale).dp)
                .clip(CircleShape)
                .background(if (isListening) com.swara.music.ui.theme.rememberSwaraPalette().accentBg else com.swara.music.ui.theme.rememberSwaraPalette().cardElevated)
                .border(1.5.dp, com.swara.music.ui.theme.rememberSwaraPalette().textPrimary.copy(alpha = if (isListening) 0.9f else 0.22f), CircleShape)
                .clickable(onClick = onClick),
        ) {
            Icon(
                painter = painterResource(R.drawable.mic),
                contentDescription = "Mikrofon",
                tint = if (isListening) com.swara.music.ui.theme.rememberSwaraPalette().accentText else com.swara.music.ui.theme.rememberSwaraPalette().textPrimary,
                modifier = Modifier.size(44.dp),
            )
        }
    }
}

@Composable
private fun SoundWaveBars(
    isListening: Boolean,
    amplitude: Float,
    modifier: Modifier = Modifier,
) {
    val inf = rememberInfiniteTransition(label = "waveBars")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "wavePhase",
    )

    Canvas(modifier = modifier) {
        val barCount = 24
        val gap = 6.dp.toPx()
        val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(3f)
        val centerY = size.height / 2f
        for (i in 0 until barCount) {
            val norm = (i - barCount / 2f) / (barCount / 2f)
            val envelope = (1f - norm * norm).coerceIn(0.2f, 1f)
            val wave = if (isListening) {
                val s = (sin(phase + i * 0.55f) * 0.5f + 0.5f)
                (0.18f + s * (0.35f + amplitude * 0.65f)) * envelope
            } else {
                0.14f * envelope
            }
            val barH = (size.height * wave).coerceAtLeast(6f)
            val x = i * (barW + gap)
            drawRoundRect(
                color = (if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF0F172A) else Color.White).copy(alpha = if (isListening) 0.45f + wave * 0.55f else 0.22f),
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

@Composable
private fun SoundRecognitionHistoryView(
    history: List<SoundRecognitionResult>,
    onPick: (SoundRecognitionResult) -> Unit,
    onDelete: (SoundRecognitionResult) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Riwayat Lagu Dikenali", color = com.swara.music.ui.screens.audiolab.LabColors.Primary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            if (history.isNotEmpty()) {
                Text(
                    text = "Hapus semua",
                    color = Color(0xFF9A9AA0),
                    fontSize = 12.5.sp,
                    modifier = Modifier.clickable(onClick = onClearAll),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (history.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Belum ada lagu yang dikenali.\nKetuk mikrofon untuk mulai mendeteksi lagu.",
                    color = Color(0xFF77777D),
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(history, key = { "${it.title}_${it.artist}_${it.timestampMs}" }) { item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(com.swara.music.ui.screens.audiolab.LabColors.Card)
                            .border(1.dp, com.swara.music.ui.theme.rememberSwaraPalette().cardBorder, RoundedCornerShape(16.dp))
                            .clickable { onPick(item) }
                            .padding(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(com.swara.music.ui.theme.rememberSwaraPalette().cardElevated),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!item.coverUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = item.coverUrl,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    painter = painterResource(R.drawable.music_note),
                                    contentDescription = null,
                                    tint = com.swara.music.ui.theme.rememberSwaraPalette().textSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                color = com.swara.music.ui.screens.audiolab.LabColors.Primary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.artist.isNotBlank()) {
                                Text(
                                    text = item.artist,
                                    color = Color(0xFF9A9AA0),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Icon(
                            painter = painterResource(R.drawable.close),
                            contentDescription = "Hapus",
                            tint = Color(0xFF77777D),
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { onDelete(item) },
                        )
                    }
                }
            }
        }
    }
}
