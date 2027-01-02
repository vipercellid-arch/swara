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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.swara.music.constants.SwaraGlassModeKey
import com.swara.music.ui.component.isSwaraIndonesian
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
    val (glassMode) = rememberPreference(SwaraGlassModeKey, defaultValue = "glass")
    val isGlass = glassMode != "solid"
    val isId = isSwaraIndonesian()

    var clockHour by remember { mutableStateOf("17") }
    var clockMin by remember { mutableStateOf("23") }
    var clockDate by remember { mutableStateOf("Sab, 2 Jan") }
    LaunchedEffect(Unit) {
        val hFmt = SimpleDateFormat("HH", Locale.getDefault())
        val mFmt = SimpleDateFormat("mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
        while (true) {
            val now = Date()
            clockHour = hFmt.format(now)
            clockMin = mFmt.format(now)
            clockDate = dateFmt.format(now)
            delay(15_000L)
        }
    }
    val clockTime = "$clockHour:$clockMin"
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0.42f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07080C)),
    ) {
        when (style) {
            LockScreenPlayerStyle.OFF -> {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Text("Off", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (isId) "Gunakan layar kunci bawaan perangkat" else "Use default system lock screen",
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            LockScreenPlayerStyle.FLAGSHIP -> {
                // Full-bleed Album Art + HUGE Flagship Clock + Synced Lyrics + Liquid Glass Controls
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
                                0f to Color.Black.copy(alpha = 0.56f),
                                0.35f to Color.Black.copy(alpha = 0.18f),
                                0.68f to Color.Black.copy(alpha = 0.62f),
                                1f to Color.Black.copy(alpha = 0.92f),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!preview) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
                        .padding(horizontal = 24.dp, vertical = if (preview) 18.dp else 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // HUGE Flagship Depth Clock
                    Text(
                        text = clockTime,
                        color = Color.White.copy(alpha = 0.96f),
                        fontSize = if (preview) 56.sp else 78.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-2).sp,
                    )
                    Text(
                        text = clockDate,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = if (preview) 13.sp else 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.weight(1f))
                    if (showLyrics) {
                        LockScreenLyricsBlock(state = state, preview = preview)
                        Spacer(Modifier.height(14.dp))
                    }
                    LockScreenGlassTransportCard(
                        state = state,
                        isGlass = isGlass,
                        preview = preview,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipPrevious = onSkipPrevious,
                        onSkipNext = onSkipNext,
                        onToggleLike = onToggleLike,
                    )
                }
            }

            LockScreenPlayerStyle.TURNTABLE -> {
                // Realistic 3D Spinning Vinyl Record + Glossy Light Grooves + Metallic Tonearm + Liquid Glass Controls
                if (!state.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = state.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.22f,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xFF1A1E28).copy(alpha = 0.85f), Color(0xFF06070A)),
                            ),
                        ),
                )
                val infinite = rememberInfiniteTransition(label = "lockVinylSpin")
                val spin by infinite.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(tween(9500, easing = LinearEasing), RepeatMode.Restart),
                    label = "vinylAngle",
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!preview) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
                        .padding(horizontal = 22.dp, vertical = if (preview) 16.dp else 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = clockTime,
                        color = Color.White,
                        fontSize = if (preview) 48.sp else 68.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1.5).sp,
                    )
                    Text(
                        text = clockDate,
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = if (preview) 12.sp else 15.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.weight(1f))

                    // Realistic 3D Vinyl Turntable + Tonearm
                    val discSize = if (preview) 176.dp else 248.dp
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(discSize + 24.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(discSize)
                                .rotate(if (state.isPlaying || preview) spin else 0f),
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val r = size.minDimension / 2f
                                val c = Offset(size.width / 2f, size.height / 2f)
                                // Outer vinyl rim shadow + body
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        listOf(Color(0xFF1F222A), Color(0xFF0A0B0F), Color(0xFF171920)),
                                        center = c,
                                        radius = r,
                                    ),
                                    radius = r,
                                    center = c,
                                )
                                // Glossy anisotropic vinyl light reflections
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        0f to Color.Transparent,
                                        0.12f to Color.White.copy(alpha = 0.22f),
                                        0.24f to Color.Transparent,
                                        0.62f to Color.White.copy(alpha = 0.18f),
                                        0.76f to Color.Transparent,
                                    ),
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = true,
                                )
                                // Fine concentric vinyl grooves
                                for (g in 4..10) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = if (g % 2 == 0) 0.08f else 0.04f),
                                        radius = r * (0.42f + g * 0.052f),
                                        center = c,
                                        style = Stroke(width = 1.2f),
                                    )
                                }
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.20f),
                                    radius = r - 1.5f,
                                    center = c,
                                    style = Stroke(width = 2.5f),
                                )
                            }
                            // Album art center label
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(discSize * 0.39f)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1E293B))
                                    .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                            ) {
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
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF0A0B0F))
                                        .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                                )
                            }
                        }
                        // Metallic Turntable Tonearm Needle on top-right
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val pivot = Offset(size.width * 0.88f, size.height * 0.16f)
                            val elbow = Offset(size.width * 0.82f, size.height * 0.56f)
                            val needle = Offset(size.width * 0.68f, size.height * 0.68f)
                            drawCircle(Color(0xFF94A3B8), radius = 12f, center = pivot)
                            drawCircle(Color(0xFFE2E8F0), radius = 6f, center = pivot)
                            drawLine(Color(0xFFCBD5E1), pivot, elbow, strokeWidth = 6f, cap = StrokeCap.Round)
                            drawLine(Color(0xFFE2E8F0), elbow, needle, strokeWidth = 5f, cap = StrokeCap.Round)
                            drawCircle(Color(0xFF38BDF8), radius = 4f, center = needle)
                        }
                    }

                    Spacer(Modifier.weight(1f))
                    LockScreenGlassTransportCard(
                        state = state,
                        isGlass = isGlass,
                        preview = preview,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipPrevious = onSkipPrevious,
                        onSkipNext = onSkipNext,
                        onToggleLike = onToggleLike,
                    )
                }
            }

            LockScreenPlayerStyle.POSTER -> {
                // Poster Lock Screen: Circular Album Art + Curved Progress Arc + Kinetic Lyrics + Vertical Glass Controls
                if (!state.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = state.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.34f,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF0A0D12).copy(alpha = 0.68f), Color(0xFF07090D).copy(alpha = 0.92f)),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!preview) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
                        .padding(horizontal = 22.dp, vertical = if (preview) 16.dp else 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = clockTime,
                        color = Color.White,
                        fontSize = if (preview) 46.sp else 64.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(clockDate, color = Color.White.copy(alpha = 0.72f), fontSize = if (preview) 12.sp else 14.sp)
                    Spacer(Modifier.height(if (preview) 12.dp else 20.dp))

                    // Circular cover with curved arc progress indicator
                    val artSize = if (preview) 132.dp else 196.dp
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(artSize + 20.dp)) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = Stroke(width = 6f, cap = StrokeCap.Round)
                            drawArc(
                                color = Color.White.copy(alpha = 0.16f),
                                startAngle = 140f,
                                sweepAngle = 260f,
                                useCenter = false,
                                style = stroke,
                            )
                            drawArc(
                                color = Color.White,
                                startAngle = 140f,
                                sweepAngle = 260f * progress,
                                useCenter = false,
                                style = stroke,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(artSize)
                                .clip(CircleShape)
                                .background(Color(0xFF1E293B)),
                        ) {
                            if (!state.thumbnailUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = state.thumbnailUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = state.activeLyric.ifBlank { state.title.ifBlank { "Swara Music" } },
                                color = Color.White,
                                fontSize = if (preview) 18.sp else 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = if (preview) 22.sp else 30.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${state.title.ifBlank { "Swara" }} • ${state.artist.ifBlank { "Now Playing" }}",
                                color = Color.White.copy(alpha = 0.70f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        // Vertical Right-Side Liquid Glass Pill Controls
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = if (isGlass) 0.14f else 0.10f))
                                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(999.dp))
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                        ) {
                            IconButton(onClick = onSkipPrevious, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(38.dp)) {
                                Icon(
                                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            IconButton(onClick = onSkipNext, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.SkipNext, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }

            LockScreenPlayerStyle.BEDSIDE -> {
                // Bedside Lock Screen: Bold Stacked Vertical Clock + Album Card + Synced Lyrics Below
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF050608))
                        .then(if (!preview) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
                        .padding(horizontal = 24.dp, vertical = if (preview) 16.dp else 28.dp),
                ) {
                    Text(
                        text = "$clockHour\n$clockMin",
                        color = Color.White,
                        fontSize = if (preview) 52.sp else 76.sp,
                        lineHeight = if (preview) 50.sp else 72.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-2).sp,
                    )
                    Text(clockDate, color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(if (preview) 14.dp else 22.dp))

                    // Glass Track Card
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = if (isGlass) 0.12f else 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(18.dp))
                            .padding(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1E293B)),
                        ) {
                            if (!state.thumbnailUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = state.thumbnailUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(state.title.ifBlank { "Swara Music" }, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(state.artist.ifBlank { "Now Playing" }, color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Spacer(Modifier.weight(1f))
                    if (showLyrics) {
                        LockScreenLyricsBlock(state = state, preview = preview)
                        Spacer(Modifier.height(14.dp))
                    }
                    LockScreenGlassTransportCard(
                        state = state,
                        isGlass = isGlass,
                        preview = preview,
                        compact = true,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipPrevious = onSkipPrevious,
                        onSkipNext = onSkipNext,
                        onToggleLike = onToggleLike,
                    )
                }
            }
        }
    }
}

@Composable
private fun LockScreenLyricsBlock(state: LockScreenPlaybackState, preview: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.Black.copy(alpha = if (preview) 0.24f else 0.34f))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.08f)),
                ),
                shape = RoundedCornerShape(22.dp),
            )
            .padding(horizontal = if (preview) 12.dp else 18.dp, vertical = if (preview) 10.dp else 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (state.prevLyric.isNotBlank()) {
            Text(
                text = state.prevLyric,
                color = Color.White.copy(alpha = 0.50f),
                fontSize = if (preview) 11.sp else 14.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AnimatedContent(
            targetState = state.activeLyric.ifBlank { state.title.ifBlank { "Swara Synced Lyrics" } },
            transitionSpec = {
                (androidx.compose.animation.slideInVertically(tween(280)) { it / 3 } + fadeIn(tween(260))) togetherWith
                    (androidx.compose.animation.slideOutVertically(tween(220)) { -it / 3 } + fadeOut(tween(180)))
            },
            label = "lockLyricsAnim",
        ) { line ->
            Text(
                text = line,
                color = Color.White,
                fontSize = if (preview) 14.5.sp else 21.sp,
                lineHeight = if (preview) 19.sp else 27.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (state.nextLyric.isNotBlank()) {
            Text(
                text = state.nextLyric,
                color = Color.White.copy(alpha = 0.54f),
                fontSize = if (preview) 11.sp else 14.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LockScreenGlassTransportCard(
    state: LockScreenPlaybackState,
    isGlass: Boolean,
    preview: Boolean,
    compact: Boolean = false,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleLike: () -> Unit,
) {
    val shape = RoundedCornerShape(if (compact) 999.dp else 26.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = if (isGlass) 0.14f else 0.10f))
            .border(1.dp, Color.White.copy(alpha = if (isGlass) 0.28f else 0.14f), shape)
            .padding(horizontal = 16.dp, vertical = if (compact) 8.dp else 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 8.dp),
    ) {
        if (!compact) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.title.ifBlank { "Swara Music" },
                        color = Color.White,
                        fontSize = if (preview) 13.sp else 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = state.artist.ifBlank { "Swara Audio" },
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = if (preview) 11.sp else 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onToggleLike, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (state.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (state.isLiked) Color(0xFFFB7185) else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onSkipPrevious, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(if (preview) 42.dp else 52.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(onClick = onTogglePlayPause),
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = Color.Black,
                    modifier = Modifier.size(26.dp),
                )
            }
            IconButton(onClick = onSkipNext, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
fun StylesModeSegmentedPill(
    lockScreenMode: Boolean,
    onSelectLockScreen: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (!lockScreenMode) Color.White else Color.Transparent)
                .clickable { onSelectLockScreen(false) },
        ) {
            Icon(Icons.Rounded.MusicNote, contentDescription = "Player", tint = if (!lockScreenMode) Color.Black else Color.White, modifier = Modifier.size(16.dp))
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (lockScreenMode) Color.White else Color.Transparent)
                .clickable { onSelectLockScreen(true) },
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = "Lock Screen", tint = if (lockScreenMode) Color.Black else Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * Clean, zero-leak Lock Screen Style Picker with ONLY ONE bottom action row ('Ubah' | 'Terapkan').
 */
@Composable
fun LockScreenStylePickerOverlay(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isId = isSwaraIndonesian()
    val playback by LockScreenPlaybackBridge.state.collectAsState()
    val (savedStyle, setSavedStyle) = rememberEnumPreference(LockScreenPlayerStyleKey, defaultValue = LockScreenPlayerStyle.OFF)
    val (alwaysOn, setAlwaysOn) = rememberPreference(LockScreenAlwaysOnKey, defaultValue = false)
    val (showLyrics, setShowLyrics) = rememberPreference(LockScreenSyncedLyricsKey, defaultValue = true)
    var showEditOptions by remember { mutableStateOf(false) }

    val options = remember {
        listOf(
            LockScreenPlayerStyle.FLAGSHIP,
            LockScreenPlayerStyle.TURNTABLE,
            LockScreenPlayerStyle.POSTER,
            LockScreenPlayerStyle.BEDSIDE,
            LockScreenPlayerStyle.OFF,
        )
    }
    val initialPage = options.indexOf(savedStyle).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialPage) { options.size }
    val currentStyle = options[pagerState.currentPage]

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF060709))) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 66.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = currentStyle.label,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(10.dp))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                pageSpacing = 16.dp,
            ) { page ->
                val pageStyle = options[page]
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(32.dp))
                        .border(1.5.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(32.dp)),
                ) {
                    LockScreenPlayerSurface(
                        style = pageStyle,
                        state = playback,
                        showLyrics = showLyrics,
                        onTogglePlayPause = { LockScreenPlaybackBridge.onTogglePlayPause?.invoke() },
                        onSkipPrevious = { LockScreenPlaybackBridge.onSkipPrevious?.invoke() },
                        onSkipNext = { LockScreenPlaybackBridge.onSkipNext?.invoke() },
                        onToggleLike = { LockScreenPlaybackBridge.onToggleLike?.invoke() },
                        preview = true,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            // Pager dots
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                options.indices.forEach { idx ->
                    val active = idx == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .size(if (active) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) Color.White else Color.White.copy(alpha = 0.30f)),
                    )
                }
            }

            if (showEditOptions) {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(if (isId) "Lirik Sinkron di Layar Kunci" else "Synced Lyrics on Lock Screen", color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Switch(checked = showLyrics, onCheckedChange = setShowLyrics, colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = Color.White))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(if (isId) "Layar Tetap Menyala" else "Keep Screen Awake", color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Switch(checked = alwaysOn, onCheckedChange = setAlwaysOn, colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = Color.White))
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            // SINGLE clean bottom action row (NO duplicate buttons!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 30.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                        .clickable { showEditOptions = !showEditOptions },
                ) {
                    Text(if (isId) "Ubah" else "Edit", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable {
                            setSavedStyle(currentStyle)
                            if (currentStyle != LockScreenPlayerStyle.OFF && !LockScreenPlaybackBridge.isOverlayAllowed(context)) {
                                LockScreenPlaybackBridge.openOverlayPermissionSettings(context)
                            }
                            onClose()
                        },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (savedStyle == currentStyle) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        }
                        Text(if (isId) "Terapkan" else "Apply", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
