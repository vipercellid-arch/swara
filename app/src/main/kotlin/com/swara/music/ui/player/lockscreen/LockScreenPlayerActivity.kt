package com.swara.music.ui.player.lockscreen

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.swara.music.constants.LockScreenAlwaysOnKey
import com.swara.music.constants.LockScreenPlayerStyle
import com.swara.music.constants.LockScreenPlayerStyleKey
import com.swara.music.constants.LockScreenSyncedLyricsKey
import com.swara.music.ui.player.bedside.canShowOnLockScreen
import com.swara.music.ui.player.bedside.openLockScreenAccess
import com.swara.music.utils.dataStore
import com.swara.music.utils.rememberEnumPreference
import com.swara.music.utils.rememberPreference
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LockScreenPlaybackState(
    val title: String = "",
    val artist: String = "",
    val thumbnailUrl: String? = null,
    val isPlaying: Boolean = false,
    val isLiked: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val prevLyric: String = "",
    val activeLyric: String = "",
    val nextLyric: String = "",
)

object LockScreenPlaybackBridge {
    private val _state = MutableStateFlow(LockScreenPlaybackState())
    val state: StateFlow<LockScreenPlaybackState> = _state.asStateFlow()

    @Volatile var onTogglePlayPause: (() -> Unit)? = null
    @Volatile var onSkipNext: (() -> Unit)? = null
    @Volatile var onSkipPrevious: (() -> Unit)? = null
    @Volatile var onToggleLike: (() -> Unit)? = null

    fun update(transform: (LockScreenPlaybackState) -> LockScreenPlaybackState) {
        _state.value = transform(_state.value)
    }

    fun isOverlayAllowed(context: Context): Boolean {
        val overlayOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else true
        return overlayOk && canShowOnLockScreen(context)
    }

    fun openOverlayPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return
        }
        openLockScreenAccess(context)
    }

    fun launchIfEligible(context: Context) {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km?.isKeyguardLocked != true) return
        if (!_state.value.isPlaying) return
        val prefs = runCatching { runBlocking { context.dataStore.data.first() } }.getOrNull()
        val styleName = prefs?.get(LockScreenPlayerStyleKey) ?: LockScreenPlayerStyle.OFF.name
        if (styleName == LockScreenPlayerStyle.OFF.name) return
        runCatching {
            val intent = Intent(context, LockScreenPlayerActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION,
                )
            }
            context.startActivity(intent)
        }
    }
}

class LockScreenPlayerActivity : ComponentActivity() {
    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT) {
                finish()
                overridePendingTransition(0, 0)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }

        val prefs = runCatching { runBlocking { dataStore.data.first() } }.getOrNull()
        val keepAwake = prefs?.get(LockScreenAlwaysOnKey) ?: false
        if (keepAwake) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(unlockReceiver, IntentFilter(Intent.ACTION_USER_PRESENT), RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(unlockReceiver, IntentFilter(Intent.ACTION_USER_PRESENT))
            }
        }

        setContent {
            val playback by LockScreenPlaybackBridge.state.collectAsState()
            val (style) = rememberEnumPreference(LockScreenPlayerStyleKey, defaultValue = LockScreenPlayerStyle.FLAGSHIP)
            val (showLyrics) = rememberPreference(LockScreenSyncedLyricsKey, defaultValue = true)
            LockScreenPlayerSurface(
                style = style,
                state = playback,
                showLyrics = showLyrics,
                onTogglePlayPause = { LockScreenPlaybackBridge.onTogglePlayPause?.invoke() },
                onSkipPrevious = { LockScreenPlaybackBridge.onSkipPrevious?.invoke() },
                onSkipNext = { LockScreenPlaybackBridge.onSkipNext?.invoke() },
                onToggleLike = { LockScreenPlaybackBridge.onToggleLike?.invoke() },
                onDismiss = {
                    finish()
                    overridePendingTransition(0, 0)
                },
            )
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(unlockReceiver) }
        super.onDestroy()
    }
}

@Composable
fun LockScreenPlayerSurface(
    style: LockScreenPlayerStyle,
    state: LockScreenPlaybackState,
    showLyrics: Boolean,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleLike: () -> Unit,
    onDismiss: () -> Unit = {},
    preview: Boolean = false,
) {
    var clockTime by remember { mutableStateOf("") }
    var clockDate by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
        while (true) {
            val now = Date()
            clockTime = timeFmt.format(now)
            clockDate = dateFmt.format(now)
            delay(15_000L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (style == LockScreenPlayerStyle.FLAGSHIP) {
            if (!state.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = state.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.55f),
                                0.35f to Color.Black.copy(alpha = 0.15f),
                                0.65f to Color.Black.copy(alpha = 0.78f),
                                1.0f to Color.Black.copy(alpha = 0.96f),
                            ),
                        ),
                    ),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF1A1E24), Color.Black),
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!preview) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
                .padding(horizontal = if (preview) 16.dp else 26.dp, vertical = if (preview) 14.dp else 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = clockTime.ifEmpty { "15:50" },
                color = Color.White,
                fontSize = if (preview) 28.sp else 54.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-1).sp,
            )
            Text(
                text = clockDate.ifEmpty { "Sab, 2 Jan" },
                color = Color.White.copy(alpha = 0.72f),
                fontSize = if (preview) 11.sp else 15.sp,
                fontWeight = FontWeight.Medium,
            )

            if (style == LockScreenPlayerStyle.TURNTABLE) {
                Spacer(Modifier.weight(1f))
                val infinite = rememberInfiniteTransition(label = "lockTurntable")
                val spin by infinite.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
                    label = "lockVinylSpin",
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(if (preview) 140.dp else 250.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xFF28282C), Color(0xFF0C0C0E), Color(0xFF1E1E22), Color(0xFF09090B)),
                            ),
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .rotate(if (state.isPlaying || preview) spin else 0f),
                ) {
                    AsyncImage(
                        model = state.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(if (preview) 56.dp else 102.dp)
                            .clip(CircleShape)
                            .border(2.dp, Color.Black, CircleShape),
                    )
                    Box(
                        modifier = Modifier
                            .size(if (preview) 10.dp else 16.dp)
                            .clip(CircleShape)
                            .background(Color.Black),
                    )
                }
                Spacer(Modifier.weight(1f))
            } else {
                Spacer(Modifier.weight(1f))
            }

            if (showLyrics && style == LockScreenPlayerStyle.FLAGSHIP &&
                (state.activeLyric.isNotBlank() || preview)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (preview) 10.dp else 20.dp),
                    verticalArrangement = Arrangement.spacedBy(if (preview) 3.dp else 6.dp),
                ) {
                    val prev = state.prevLyric.ifBlank { if (preview) "Even when the times get rough" else "" }
                    val curr = state.activeLyric.ifBlank { if (preview) "And I will be with you 'til the end of time" else "" }
                    val next = state.nextLyric.ifBlank { if (preview) "Nothing can stand in our way" else "" }
                    if (prev.isNotBlank()) {
                        Text(
                            text = prev,
                            color = Color.White.copy(alpha = 0.42f),
                            fontSize = if (preview) 10.sp else 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    AnimatedContent(
                        targetState = curr,
                        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                        label = "lockActiveLyric",
                    ) { line ->
                        Text(
                            text = line,
                            color = Color.White,
                            fontSize = if (preview) 13.sp else 21.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = if (preview) 16.sp else 26.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (next.isNotBlank()) {
                        Text(
                            text = next,
                            color = Color.White.copy(alpha = 0.42f),
                            fontSize = if (preview) 10.sp else 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.title.ifBlank { "Swara Music" },
                        color = Color.White,
                        fontSize = if (preview) 13.sp else 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = state.artist.ifBlank { "Sedang diputar" },
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = if (preview) 10.sp else 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier.size(if (preview) 28.dp else 44.dp),
                ) {
                    Icon(
                        imageVector = if (state.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (state.isLiked) Color(0xFFFF4D6D) else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(if (preview) 16.dp else 24.dp),
                    )
                }
            }

            Spacer(Modifier.height(if (preview) 8.dp else 16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (preview) 14.dp else 28.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onSkipPrevious, modifier = Modifier.size(if (preview) 30.dp else 52.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(if (preview) 22.dp else 36.dp),
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(if (preview) 38.dp else 64.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                        .clickable(onClick = onTogglePlayPause),
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(if (preview) 22.dp else 36.dp),
                    )
                }
                IconButton(onClick = onSkipNext, modifier = Modifier.size(if (preview) 30.dp else 52.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(if (preview) 22.dp else 36.dp),
                    )
                }
            }

            if (!preview) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Ketuk untuk tutup • Buka kunci untuk lanjut",
                    color = Color.White.copy(alpha = 0.36f),
                    fontSize = 11.sp,
                    modifier = Modifier.clickable(onClick = onDismiss).padding(vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
fun LockScreenStylePickerOverlay(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var savedStyle by rememberEnumPreference(LockScreenPlayerStyleKey, defaultValue = LockScreenPlayerStyle.OFF)
    var alwaysOn by rememberPreference(LockScreenAlwaysOnKey, defaultValue = false)
    var syncedLyrics by rememberPreference(LockScreenSyncedLyricsKey, defaultValue = true)
    val playback by LockScreenPlaybackBridge.state.collectAsState()
    val options = remember { listOf(LockScreenPlayerStyle.FLAGSHIP, LockScreenPlayerStyle.TURNTABLE, LockScreenPlayerStyle.OFF) }
    val pagerState = rememberPagerState(initialPage = options.indexOf(savedStyle).coerceAtLeast(0)) { options.size }
    var showEditSheet by remember { mutableStateOf(false) }
    val overlayAllowed = remember(context, showEditSheet) { LockScreenPlaybackBridge.isOverlayAllowed(context) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 74.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 36.dp, vertical = 12.dp),
                pageSpacing = 18.dp,
            ) { page ->
                val item = options[page]
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(30.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(30.dp))
                        .background(Color(0xFF101216)),
                ) {
                    if (item == LockScreenPlayerStyle.OFF) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.10f)),
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                            Spacer(Modifier.height(14.dp))
                            Text("Off", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Gunakan layar kunci bawaan perangkat",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        LockScreenPlayerSurface(
                            style = item,
                            state = playback,
                            showLyrics = syncedLyrics,
                            onTogglePlayPause = {},
                            onSkipPrevious = {},
                            onSkipNext = {},
                            onToggleLike = {},
                            preview = true,
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.padding(vertical = 10.dp),
            ) {
                options.forEachIndexed { idx, _ ->
                    Box(
                        modifier = Modifier
                            .size(if (pagerState.currentPage == idx) 7.dp else 5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (pagerState.currentPage == idx) 1f else 0.32f)),
                    )
                }
            }

            val current = options[pagerState.currentPage]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = if (current != LockScreenPlayerStyle.OFF) 0.14f else 0.06f))
                        .clickable(enabled = current != LockScreenPlayerStyle.OFF) { showEditSheet = true },
                ) {
                    Text(
                        "Edit",
                        color = Color.White.copy(alpha = if (current != LockScreenPlayerStyle.OFF) 1f else 0.35f),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.22f))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                        .clickable {
                            savedStyle = current
                            onClose()
                        },
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }

            if (!overlayAllowed && current != LockScreenPlayerStyle.OFF) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(50))
                        .clickable { LockScreenPlaybackBridge.openOverlayPermissionSettings(context) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Text("Izinkan di atas layar kunci", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        if (showEditSheet) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { showEditSheet = false },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(Color(0xFF16181D))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .clickable(enabled = false) {}
                        .navigationBarsPadding()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("Layar Kunci", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.07f))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Always on", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(
                                "Biarkan layar tetap menyala saat pemutar layar kunci tampil",
                                color = Color.White.copy(alpha = 0.62f),
                                fontSize = 12.sp,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = alwaysOn,
                            onCheckedChange = { alwaysOn = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = Color.White),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.07f))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Lirik sinkron", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(
                                "Tampilkan lirik berjalan otomatis di layar kunci Flagship",
                                color = Color.White.copy(alpha = 0.62f),
                                fontSize = 12.sp,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = syncedLyrics,
                            onCheckedChange = { syncedLyrics = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = Color.White),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StylesModeSegmentedPill(
    lockScreenMode: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.12f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 34.dp, height = 28.dp)
                .clip(RoundedCornerShape(50))
                .background(if (!lockScreenMode) Color.White.copy(alpha = 0.24f) else Color.Transparent)
                .clickable { onSelect(false) },
        ) {
            Icon(Icons.Rounded.MusicNote, contentDescription = "Player Styles", tint = Color.White, modifier = Modifier.size(16.dp))
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 34.dp, height = 28.dp)
                .clip(RoundedCornerShape(50))
                .background(if (lockScreenMode) Color.White.copy(alpha = 0.24f) else Color.Transparent)
                .clickable { onSelect(true) },
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = "Lock Screen Styles", tint = Color.White, modifier = Modifier.size(15.dp))
        }
    }
}
