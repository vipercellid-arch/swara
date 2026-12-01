package com.mochyy.mochymusic.ui.screens.settings

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.Surface
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.mochyy.mochymusic.MainActivity
import com.mochyy.mochymusic.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * System-wide Overlay v6 untuk Swara Dynamic Island & Notch:
 * - TETAP tampil saat Pause, Buffering, atau Ganti Lagu (hanya hilang jika aplikasi ditutup atau Pemutar Penuh dibuka)
 * - Mendukung TYPE_ACCESSIBILITY_OVERLAY (jika Layanan Aksesibilitas Swara aktif) agar 100% tampil di LAYAR KUNCI & di atas Status Bar pada Android 12–15 / HarmonyOS
 * - Anti-reset scroll pada daftar Pencarian Lagu Berikutnya (hanya rebuild saat antrean berubah, bukan saat lirik berubah)
 * - Otomatis menyesuaikan posisi saat rotasi layar (Portrait <-> Landscape) via ComponentCallbacks
 * - Geser Kiri = Lagu Berikutnya (NEXT), Geser Kanan = Lagu Sebelumnya (PREV)
 * - Animasi meluncur masuk/keluar tepi atas + jelly spring bounce + equalizer 3-bar live
 */
class SwaraDynamicIslandOverlay(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var activeWm: WindowManager? = null
    private var attachedWithA11y = false
    private var rootHitWrapper: FrameLayout? = null
    private var pillContainer: FrameLayout? = null
    private var compactRow: LinearLayout? = null
    private var expandedCol: LinearLayout? = null

    private var compactArt: ImageView? = null
    private var compactTitle: TextView? = null
    private var eqContainer: LinearLayout? = null
    private var eqBars: List<View> = emptyList()

    private var expArt: ImageView? = null
    private var expTitle: TextView? = null
    private var expArtist: TextView? = null
    private var expLyric: TextView? = null
    private var expPlayBtn: ImageView? = null
    private var expLikeBtn: ImageView? = null
    private var expSearchBtn: ImageView? = null
    private var expProgressFill: View? = null
    private var expProgressTrack: FrameLayout? = null
    private var expTimeStart: TextView? = null
    private var expTimeEnd: TextView? = null
    private var queueScroll: ScrollView? = null
    private var queueListCol: LinearLayout? = null

    private var layoutParams: WindowManager.LayoutParams? = null
    private var expanded = false
    private var queueOpen = false
    private var isPlayingNow = false
    private var animProgress = 0f
    private var activeAnimator: ValueAnimator? = null
    private var eqAnimator: ValueAnimator? = null
    private var cachedArtUrl: String? = null
    private var cachedArtBmp: Bitmap? = null
    private var lastTrackTitle: String = ""
    private var lastRenderedQueue: List<IslandQueueItem> = emptyList()
    private var pausedAtMs: Long = 0L
    private var pauseCheckRunnable: Runnable? = null
    private var autoCollapseRunnable: Runnable? = null
    private var observeJob: Job? = null
    private var screenReceiverRegistered = false
    private var configCallbackRegistered = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val wrapper = rootHitWrapper ?: return
            val lp = layoutParams ?: return
            mainHandler.post { runCatching { activeWm?.updateViewLayout(wrapper, lp) } }
        }
    }

    private val configCallback = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            mainHandler.post {
                val cfg = SwaraDynamicIslandState.config.value
                val wrapper = rootHitWrapper ?: return@post
                val lp = layoutParams ?: return@post
                applyGravityAndPosition(cfg, lp)
                runCatching { activeWm?.updateViewLayout(wrapper, lp) }
            }
        }

        override fun onLowMemory() = Unit
    }

    private fun dp(value: Float): Int = (value * context.resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    private fun currentRotation(): Int = runCatching {
        (activeWm ?: (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager)).defaultDisplay.rotation
    }.getOrDefault(Surface.ROTATION_0)

    private fun applyGravityAndPosition(cfg: DynamicIslandConfig, lp: WindowManager.LayoutParams) {
        if (!cfg.lockPositionOnRotation) {
            lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            lp.x = dp(cfg.offsetXDp)
            lp.y = dp(cfg.offsetYDp)
            return
        }
        // Pin to the physical top camera edge regardless of tablet/phone rotation!
        when (currentRotation()) {
            Surface.ROTATION_90 -> {
                lp.gravity = Gravity.START or Gravity.CENTER_VERTICAL
                lp.x = dp(cfg.offsetYDp.coerceAtLeast(0f))
                lp.y = dp(cfg.offsetXDp)
            }
            Surface.ROTATION_270 -> {
                lp.gravity = Gravity.END or Gravity.CENTER_VERTICAL
                lp.x = dp(cfg.offsetYDp.coerceAtLeast(0f))
                lp.y = dp(cfg.offsetXDp)
            }
            Surface.ROTATION_180 -> {
                lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                lp.x = dp(cfg.offsetXDp)
                lp.y = dp(cfg.offsetYDp.coerceAtLeast(0f))
            }
            else -> {
                lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                lp.x = dp(cfg.offsetXDp)
                lp.y = dp(cfg.offsetYDp)
            }
        }
    }

    private fun computeSafeY(cfg: DynamicIslandConfig): Int = dp(cfg.offsetYDp)

    fun start() {
        if (observeJob != null) return
        if (!screenReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    context.registerReceiver(screenReceiver, filter)
                }
                screenReceiverRegistered = true
            }
        }
        if (!configCallbackRegistered) {
            runCatching {
                context.applicationContext.registerComponentCallbacks(configCallback)
                configCallbackRegistered = true
            }
        }
        observeJob = scope.launch {
            combine(
                SwaraDynamicIslandState.config,
                SwaraDynamicIslandState.liveTrack,
                SwaraDynamicIslandState.suppressOverlay,
                SwaraDynamicIslandState.queueItems,
                SwaraIslandAccessibilityService.isConnected,
            ) { cfg, track, suppressed, queue, a11yConnected ->
                StateSnapshot(cfg, track, suppressed, queue, a11yConnected)
            }.collect { snap ->
                val canOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
                val hasPerm = canOverlay || snap.a11yConnected
                if (snap.track.isPlaying) {
                    pausedAtMs = 0L
                    pauseCheckRunnable?.let { mainHandler.removeCallbacks(it) }
                } else if (pausedAtMs == 0L) {
                    pausedAtMs = System.currentTimeMillis()
                    pauseCheckRunnable?.let { mainHandler.removeCallbacks(it) }
                    val r = Runnable {
                        val c = SwaraDynamicIslandState.config.value
                        if (!SwaraDynamicIslandState.liveTrack.value.isPlaying && !c.showOnlyWhenPlaying) {
                            detachAnimated()
                        }
                    }
                    pauseCheckRunnable = r
                    mainHandler.postDelayed(r, snap.cfg.hideAfterPauseSec * 1000L)
                }
                val pauseExpired = !snap.track.isPlaying && (
                    snap.cfg.showOnlyWhenPlaying ||
                    (pausedAtMs > 0L && System.currentTimeMillis() - pausedAtMs >= snap.cfg.hideAfterPauseSec * 1000L)
                )
                val shouldShow = snap.cfg.enabled && snap.cfg.overlayOutside && hasPerm && !snap.suppressed && !pauseExpired && snap.track.title.isNotBlank()
                if (!shouldShow) {
                    detachAnimated()
                } else {
                    val wantA11y = snap.a11yConnected && SwaraIslandAccessibilityService.instance != null
                    if (rootHitWrapper != null && attachedWithA11y != wantA11y) {
                        detachImmediate()
                    }
                    ensureAttached(snap.cfg, wantA11y)
                    applyState(snap.cfg, snap.track, snap.queue)
                }
            }
        }
    }

    private data class StateSnapshot(
        val cfg: DynamicIslandConfig,
        val track: IslandLiveTrack,
        val suppressed: Boolean,
        val queue: List<IslandQueueItem>,
        val a11yConnected: Boolean,
    )

    fun stop() {
        observeJob?.cancel()
        observeJob = null
        if (screenReceiverRegistered) {
            runCatching { context.unregisterReceiver(screenReceiver) }
            screenReceiverRegistered = false
        }
        if (configCallbackRegistered) {
            runCatching { context.applicationContext.unregisterComponentCallbacks(configCallback) }
            configCallbackRegistered = false
        }
        mainHandler.post { detachImmediate() }
        scope.cancel()
    }

    private fun buildWindowFlags(cfg: DynamicIslandConfig): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        if (cfg.showOnLockScreen) {
            @Suppress("DEPRECATION")
            flags = flags or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
        }
        return flags
    }

    private fun ensureAttached(cfg: DynamicIslandConfig, useA11y: Boolean) {
        if (rootHitWrapper != null) return

        val hostCtx: Context = if (useA11y) {
            SwaraIslandAccessibilityService.instance ?: context
        } else {
            context
        }
        val wm = hostCtx.getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val type = when {
            useA11y && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1 ->
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ->
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else -> {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }
        }

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            buildWindowFlags(cfg),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = dp(cfg.offsetXDp)
            y = computeSafeY(cfg)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        layoutParams = lp

        val pill = FrameLayout(hostCtx).apply {
            elevation = dp(18f).toFloat()
            clipToOutline = true
            clipChildren = true
            scaleX = 0.72f
            scaleY = 0.72f
            translationY = -dp(36f).toFloat()
            alpha = 0f
        }

        var downX = 0f
        var downY = 0f
        val tapSlop = dp(18f).toFloat()
        val swipeThreshold = dp(32f).toFloat()

        val hitWrapper = FrameLayout(hostCtx).apply {
            setPadding(dp(24f), 0, dp(24f), dp(24f))
            minimumHeight = dp(64f)
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_OUTSIDE -> {
                        if (expanded) {
                            queueOpen = false
                            animateExpand(false)
                        }
                        false
                    }
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        pill.animate().cancel()
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!expanded) {
                            val dx = event.rawX - downX
                            pill.translationX = (dx * 0.25f).coerceIn(-dp(24f).toFloat(), dp(24f).toFloat())
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        val dx = event.rawX - downX
                        val dy = event.rawY - downY
                        pill.animate().translationX(0f).setDuration(240L).setInterpolator(OvershootInterpolator(1.6f)).start()

                        if (!expanded && abs(dx) >= swipeThreshold && abs(dx) > abs(dy) * 1.15f) {
                            if (dx < 0f) {
                                SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.NEXT)
                            } else {
                                SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.PREV)
                            }
                        } else if (abs(dx) < tapSlop && abs(dy) < tapSlop) {
                            val cfgNow = SwaraDynamicIslandState.config.value
                            if (cfgNow.hapticFeedback) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            when (cfgNow.tapBehavior) {
                                IslandTapBehavior.EXPAND -> {
                                    if (expanded) queueOpen = false
                                    animateExpand(!expanded)
                                }
                                IslandTapBehavior.OPEN_APP -> runCatching {
                                    context.startActivity(Intent(context, MainActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                    })
                                }
                                IslandTapBehavior.TOGGLE_PLAY -> SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.TOGGLE_PLAY)
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        pill.animate().translationX(0f).setDuration(200L).start()
                        true
                    }
                    else -> false
                }
            }
        }

        val cRow = LinearLayout(hostCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(11f), dp(6.5f), dp(11f), dp(6.5f))
        }
        val cArt = ImageView(hostCtx).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            setBackgroundColor(Color.parseColor("#22222A"))
        }
        val cTitle = TextView(hostCtx).apply {
            setTextColor(Color.WHITE)
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(8f), 0, dp(8f), 0)
        }

        val eqBox = LinearLayout(hostCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val bars = List(3) { i ->
            View(hostCtx).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#4ADE80"))
                    cornerRadius = dp(2f).toFloat()
                }
            }.also { v ->
                val blp = LinearLayout.LayoutParams(dp(2.6f), dp(11f)).apply {
                    if (i > 0) leftMargin = dp(2f)
                }
                eqBox.addView(v, blp)
            }
        }
        cRow.addView(cArt, LinearLayout.LayoutParams(dp(23f), dp(23f)))
        cRow.addView(cTitle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        cRow.addView(eqBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(16f)))

        val eCol = LinearLayout(hostCtx).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            alpha = 0f
            setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
        }
        val eHeader = LinearLayout(hostCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener {
                queueOpen = false
                animateExpand(false)
            }
        }
        val eArt = ImageView(hostCtx).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(12f).toFloat())
                }
            }
            setBackgroundColor(Color.parseColor("#22222A"))
        }
        val eTextCol = LinearLayout(hostCtx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12f), 0, dp(8f), 0)
        }
        val eTitle = TextView(hostCtx).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val eArtist = TextView(hostCtx).apply {
            setTextColor(Color.argb(175, 255, 255, 255))
            textSize = 12f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        eTextCol.addView(eTitle)
        eTextCol.addView(eArtist)
        eHeader.addView(eArt, LinearLayout.LayoutParams(dp(46f), dp(46f)))
        eHeader.addView(eTextCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val eLyric = TextView(hostCtx).apply {
            setTextColor(Color.parseColor("#93C5FD"))
            textSize = 11.5f
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            visibility = View.GONE
            setPadding(0, dp(8f), 0, 0)
        }

        val eControls = LinearLayout(hostCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(12f), 0, 0)
        }
        val progTrack = FrameLayout(hostCtx).apply {
            background = GradientDrawable().apply {
                setColor(Color.argb(56, 255, 255, 255))
                cornerRadius = dp(2f).toFloat()
            }
        }
        val progFill = View(hostCtx).apply {
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(2f).toFloat()
            }
        }
        progTrack.addView(progFill, FrameLayout.LayoutParams(dp(1f), dp(3f)))

        val timeRow = LinearLayout(hostCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(3f), 0, 0)
        }
        val tStart = TextView(hostCtx).apply {
            text = "0:00"
            setTextColor(Color.argb(155, 255, 255, 255))
            textSize = 10f
        }
        val tEnd = TextView(hostCtx).apply {
            text = "-0:00"
            setTextColor(Color.argb(155, 255, 255, 255))
            textSize = 10f
            gravity = Gravity.END
        }
        timeRow.addView(tStart, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        timeRow.addView(tEnd, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val likeBtn = ImageView(hostCtx).apply {
            setImageResource(R.drawable.ic_untitled_heart_unfill)
            setColorFilter(Color.WHITE)
            setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
            setOnClickListener { SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.TOGGLE_LIKE) }
        }
        val prevBtn = ImageView(hostCtx).apply {
            setImageResource(R.drawable.skip_previous)
            setColorFilter(Color.WHITE)
            setPadding(dp(10f), dp(8f), dp(10f), dp(8f))
            setOnClickListener { SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.PREV) }
        }
        val playBtn = ImageView(hostCtx).apply {
            setImageResource(R.drawable.pause)
            setColorFilter(Color.BLACK)
            setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
            }
            setOnClickListener { SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.TOGGLE_PLAY) }
        }
        val nextBtn = ImageView(hostCtx).apply {
            setImageResource(R.drawable.skip_next)
            setColorFilter(Color.WHITE)
            setPadding(dp(10f), dp(8f), dp(10f), dp(8f))
            setOnClickListener { SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.NEXT) }
        }
        val searchBtn = ImageView(hostCtx).apply {
            setImageResource(R.drawable.search_outline)
            setColorFilter(Color.WHITE)
            setPadding(dp(9f), dp(9f), dp(9f), dp(9f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(38, 255, 255, 255))
            }
            setOnClickListener {
                queueOpen = !queueOpen
                refreshExpandedHeight()
            }
        }
        eControls.addView(likeBtn, LinearLayout.LayoutParams(dp(38f), dp(38f)))
        eControls.addView(View(hostCtx), LinearLayout.LayoutParams(dp(8f), 1))
        eControls.addView(prevBtn, LinearLayout.LayoutParams(dp(42f), dp(42f)))
        eControls.addView(View(hostCtx), LinearLayout.LayoutParams(dp(14f), 1))
        eControls.addView(playBtn, LinearLayout.LayoutParams(dp(42f), dp(42f)))
        eControls.addView(View(hostCtx), LinearLayout.LayoutParams(dp(14f), 1))
        eControls.addView(nextBtn, LinearLayout.LayoutParams(dp(44f), dp(42f)))
        eControls.addView(View(hostCtx), LinearLayout.LayoutParams(dp(14f), 1))
        eControls.addView(searchBtn, LinearLayout.LayoutParams(dp(38f), dp(38f)))

        val qCol = LinearLayout(hostCtx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8f), 0, 0)
        }
        val qScroll = ScrollView(hostCtx).apply {
            visibility = View.GONE
            isVerticalScrollBarEnabled = false
            addView(qCol, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        }

        eCol.addView(eHeader, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        eCol.addView(eLyric, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        val progLp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3f)).apply { topMargin = dp(10f) }
        eCol.addView(progTrack, progLp)
        eCol.addView(timeRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        eCol.addView(eControls, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        eCol.addView(qScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(164f)))

        pill.addView(cRow, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL))
        pill.addView(eCol, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        hitWrapper.addView(pill, FrameLayout.LayoutParams(dp(208f * cfg.widthScale), dp(38f), Gravity.TOP or Gravity.CENTER_HORIZONTAL))

        runCatching {
            wm.addView(hitWrapper, lp)
            activeWm = wm
            attachedWithA11y = useA11y
            rootHitWrapper = hitWrapper
            pillContainer = pill
            compactRow = cRow
            expandedCol = eCol
            compactArt = cArt
            compactTitle = cTitle
            eqContainer = eqBox
            eqBars = bars
            expArt = eArt
            expTitle = eTitle
            expArtist = eArtist
            expLyric = eLyric
            expPlayBtn = playBtn
            expLikeBtn = likeBtn
            expProgressTrack = progTrack
            expProgressFill = progFill
            expTimeStart = tStart
            expTimeEnd = tEnd
            expSearchBtn = searchBtn
            queueScroll = qScroll
            queueListCol = qCol
            lastRenderedQueue = emptyList()
            SwaraDynamicIslandState.setSystemOverlayActive(true)
            startEqualizerAnim()
            // Fluid jelly slide-down-from-top entrance animation
            pill.animate()
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(380L)
                .setInterpolator(OvershootInterpolator(1.3f))
                .start()
        }
    }

    private fun startEqualizerAnim() {
        eqAnimator?.cancel()
        pauseCheckRunnable?.let { mainHandler.removeCallbacks(it) }
        autoCollapseRunnable?.let { mainHandler.removeCallbacks(it) }
        eqAnimator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
            duration = 1050L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                val phase = anim.animatedValue as Float
                eqBars.forEachIndexed { i, bar ->
                    val frac = if (isPlayingNow) {
                        (0.32 + 0.68 * abs(sin(phase + i * 1.15))).toFloat()
                    } else {
                        0.28f
                    }
                    bar.scaleY = frac
                }
            }
            start()
        }
    }

    private fun computeExpandedHeight(cfg: DynamicIslandConfig): Int {
        val hasLyric = cfg.showLyrics && SwaraDynamicIslandState.liveTrack.value.currentLyric.isNotBlank()
        val base = if (hasLyric) 202f else 172f
        val extra = if (cfg.enableQuickSearch && queueOpen) 172f else 0f
        return dp(base + extra)
    }

    private fun refreshExpandedHeight() {
        val cfg = SwaraDynamicIslandState.config.value
        queueScroll?.visibility = if (cfg.enableQuickSearch && queueOpen) View.VISIBLE else View.GONE
        expSearchBtn?.apply {
            setColorFilter(if (queueOpen) Color.BLACK else Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (queueOpen) Color.WHITE else Color.argb(38, 255, 255, 255))
            }
        }
        if (expanded) {
            val pill = pillContainer ?: return
            val plp = pill.layoutParams as? FrameLayout.LayoutParams ?: return
            val targetH = computeExpandedHeight(cfg)
            val fromH = plp.height
            ValueAnimator.ofInt(fromH, targetH).apply {
                duration = 280L
                interpolator = PathInterpolator(0.28f, 1.24f, 0.56f, 1f)
                addUpdateListener { a ->
                    plp.height = a.animatedValue as Int
                    pill.layoutParams = plp
                }
                start()
            }
        }
    }

    private fun animateExpand(targetExpanded: Boolean) {
        if (expanded == targetExpanded && activeAnimator == null) return
        expanded = targetExpanded
        if (!expanded) queueOpen = false
        queueScroll?.visibility = if (expanded && queueOpen) View.VISIBLE else View.GONE
        activeAnimator?.cancel()

        val cfg = SwaraDynamicIslandState.config.value
        val startW = dp(208f * cfg.widthScale)
        val endW = dp(324f * cfg.widthScale.coerceIn(0.85f, 1.20f))
        val startH = dp(38f)
        val endH = computeExpandedHeight(cfg)

        val from = animProgress
        val to = if (targetExpanded) 1f else 0f
        if (targetExpanded) expandedCol?.visibility = View.VISIBLE else compactRow?.visibility = View.VISIBLE

        activeAnimator = ValueAnimator.ofFloat(from, to).apply {
            duration = ((if (targetExpanded) 400f else 280f) * cfg.animSpeed.mult).toLong()
            interpolator = if (targetExpanded) {
                PathInterpolator(0.32f, 1.32f, 0.56f, 1f)
            } else {
                PathInterpolator(0.22f, 1f, 0.36f, 1f)
            }
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                animProgress = f.coerceIn(0f, 1f)
                applyMorphFraction(cfg, f, startW, endW, startH, endH)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    compactRow?.visibility = if (expanded) View.GONE else View.VISIBLE
                    expandedCol?.visibility = if (expanded) View.VISIBLE else View.GONE
                    activeAnimator = null
                    autoCollapseRunnable?.let { mainHandler.removeCallbacks(it) }
                    if (expanded && !queueOpen && cfg.autoCollapseSec > 0) {
                        val r = Runnable { if (expanded && !queueOpen) animateExpand(false) }
                        autoCollapseRunnable = r
                        mainHandler.postDelayed(r, cfg.autoCollapseSec * 1000L)
                    }
                }
            })
            start()
        }
    }

    private fun applyMorphFraction(cfg: DynamicIslandConfig, rawF: Float, startW: Int, endW: Int, startH: Int, endH: Int) {
        val pill = pillContainer ?: return
        val plp = pill.layoutParams as? FrameLayout.LayoutParams ?: return
        val clampedF = rawF.coerceIn(0f, 1f)
        plp.width = (startW + (endW - startW) * rawF).toInt().coerceAtLeast(startW)
        plp.height = (startH + (endH - startH) * rawF).toInt().coerceAtLeast(startH)
        pill.layoutParams = plp

        val isClassic = cfg.style == IslandStyle.CLASSIC
        val corner = dp(20f + 10f * clampedF).toFloat()
        val radii = if (isClassic) {
            floatArrayOf(0f, 0f, 0f, 0f, corner, corner, corner, corner)
        } else {
            val r = dp(99f - 69f * clampedF).toFloat()
            floatArrayOf(r, r, r, r, r, r, r, r)
        }
        pill.background = GradientDrawable().apply {
            setColor(Color.parseColor("#FA060609"))
            cornerRadii = radii
            setStroke(dp(1f), Color.argb(46, 255, 255, 255))
        }

        compactRow?.alpha = (1f - clampedF * 2.3f).coerceIn(0f, 1f)
        expandedCol?.alpha = ((clampedF - 0.30f) / 0.70f).coerceIn(0f, 1f)
        val scale = 0.90f + 0.10f * clampedF
        expandedCol?.scaleX = scale
        expandedCol?.scaleY = scale
    }

    private fun applyState(cfg: DynamicIslandConfig, track: IslandLiveTrack, queue: List<IslandQueueItem>) {
        val wrapper = rootHitWrapper ?: return
        val lp = layoutParams ?: return
        isPlayingNow = track.isPlaying

        val prevG = lp.gravity
        val prevX = lp.x
        val prevY = lp.y
        val prevF = lp.flags
        applyGravityAndPosition(cfg, lp)
        lp.flags = buildWindowFlags(cfg)
        if (lp.gravity != prevG || lp.x != prevX || lp.y != prevY || lp.flags != prevF) {
            runCatching { activeWm?.updateViewLayout(wrapper, lp) }
        }

        if (lastTrackTitle.isNotEmpty() && lastTrackTitle != track.title) {
            compactTitle?.apply {
                alpha = 0f
                translationX = dp(14f).toFloat()
                animate().alpha(1f).translationX(0f).setDuration(260L).start()
            }
            compactArt?.apply {
                scaleX = 0.78f
                scaleY = 0.78f
                animate().scaleX(1f).scaleY(1f).setDuration(280L).setInterpolator(OvershootInterpolator(1.5f)).start()
            }
        }
        lastTrackTitle = track.title

        val compactText = if (cfg.showLyrics && track.currentLyric.isNotBlank()) track.currentLyric else track.title
        compactTitle?.text = compactText
        eqContainer?.visibility = if (cfg.showVisualizer) View.VISIBLE else View.GONE

        expTitle?.text = track.title
        expArtist?.text = track.artist
        if (cfg.showLyrics && track.currentLyric.isNotBlank()) {
            expLyric?.visibility = View.VISIBLE
            expLyric?.text = "♪ ${track.currentLyric}"
        } else {
            expLyric?.visibility = View.GONE
        }
        expPlayBtn?.setImageResource(if (track.isPlaying) R.drawable.pause else R.drawable.play)
        expLikeBtn?.apply {
            setImageResource(if (track.isLiked) R.drawable.ic_untitled_heart else R.drawable.ic_untitled_heart_unfill)
            setColorFilter(if (track.isLiked) Color.parseColor("#F43F5E") else Color.WHITE)
        }
        expTimeStart?.text = formatIslandTime(track.positionMs)
        expTimeEnd?.text = "-${formatIslandTime((track.durationMs - track.positionMs).coerceAtLeast(0L))}"
        expProgressTrack?.let { tr ->
            val trackW = if (tr.width > 0) tr.width else dp(288f)
            val frac = if (track.durationMs > 0L) (track.positionMs.toFloat() / track.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
            expProgressFill?.layoutParams = FrameLayout.LayoutParams((trackW * frac).toInt().coerceAtLeast(dp(2f)), dp(3f))
        }
        expSearchBtn?.visibility = if (cfg.enableQuickSearch) View.VISIBLE else View.GONE

        // Rebuild queue list ONLY when queue actually changes (NEVER on lyric ticks -> zero scroll jump & 100% reliable taps!)
        if (queue != lastRenderedQueue) {
            lastRenderedQueue = queue
            rebuildQueueViews(queue)
        }

        val startW = dp(208f * cfg.widthScale)
        val endW = dp(324f * cfg.widthScale.coerceIn(0.85f, 1.20f))
        val startH = dp(38f)
        val endH = computeExpandedHeight(cfg)
        if (activeAnimator == null) {
            applyMorphFraction(cfg, if (expanded) 1f else 0f, startW, endW, startH, endH)
        }
        loadArtIfNeeded(track.thumbnailUrl)
    }

    private fun rebuildQueueViews(queue: List<IslandQueueItem>) {
        val qCol = queueListCol ?: return
        val ctx = qCol.context
        qCol.removeAllViews()
        if (queue.isEmpty()) {
            qCol.addView(TextView(ctx).apply {
                text = "Belum ada antrean lagu berikutnya"
                setTextColor(Color.argb(145, 255, 255, 255))
                textSize = 11.5f
                setPadding(dp(4f), dp(6f), dp(4f), dp(6f))
            })
            return
        }
        queue.take(14).forEach { item ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(11f), dp(8f), dp(11f), dp(8f))
                background = GradientDrawable().apply {
                    setColor(if (item.isCurrent) Color.argb(46, 255, 255, 255) else Color.argb(18, 255, 255, 255))
                    cornerRadius = dp(12f).toFloat()
                }
                setOnClickListener {
                    SwaraDynamicIslandState.playQueueIndexHandler?.invoke(item.index)
                }
            }
            row.addView(TextView(ctx).apply {
                text = if (item.isCurrent) "▶ ${item.title}" else item.title
                setTextColor(Color.WHITE)
                textSize = 12.2f
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            row.addView(TextView(ctx).apply {
                text = item.artist
                setTextColor(Color.argb(165, 255, 255, 255))
                textSize = 10.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            val rlp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(5f)
            }
            qCol.addView(row, rlp)
        }
    }

    private fun loadArtIfNeeded(url: String?) {
        if (url.isNullOrBlank()) {
            cachedArtUrl = null
            cachedArtBmp = null
            compactArt?.setImageDrawable(null)
            expArt?.setImageDrawable(null)
            return
        }
        if (url == cachedArtUrl && cachedArtBmp != null) {
            compactArt?.setImageBitmap(cachedArtBmp)
            expArt?.setImageBitmap(cachedArtBmp)
            return
        }
        cachedArtUrl = url
        scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = URL(url).openConnection().apply {
                        connectTimeout = 5000
                        readTimeout = 5000
                    }
                    conn.getInputStream().use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
            }
            if (bmp != null && cachedArtUrl == url) {
                cachedArtBmp = bmp
                compactArt?.setImageBitmap(bmp)
                expArt?.setImageBitmap(bmp)
            }
        }
    }

    private fun detachAnimated() {
        val pill = pillContainer
        if (rootHitWrapper == null || pill == null) {
            detachImmediate()
            return
        }
        activeAnimator?.cancel()
        activeAnimator = null
        pill.animate().cancel()
        // Smooth slide-up-to-top exit animation when Full Player opens
        pill.animate()
            .translationY(-dp(36f).toFloat())
            .scaleX(0.72f)
            .scaleY(0.72f)
            .alpha(0f)
            .setDuration(220L)
            .setInterpolator(PathInterpolator(0.3f, 0f, 0.8f, 0.15f))
            .withEndAction { detachImmediate() }
            .start()
    }

    private fun detachImmediate() {
        activeAnimator?.cancel()
        activeAnimator = null
        eqAnimator?.cancel()
        eqAnimator = null
        val wrapper = rootHitWrapper ?: return
        runCatching { activeWm?.removeView(wrapper) }
        activeWm = null
        attachedWithA11y = false
        rootHitWrapper = null
        pillContainer = null
        compactRow = null
        expandedCol = null
        compactArt = null
        compactTitle = null
        eqContainer = null
        eqBars = emptyList()
        expArt = null
        expTitle = null
        expArtist = null
        expLyric = null
        expPlayBtn = null
        expLikeBtn = null
        expProgressTrack = null
        expProgressFill = null
        expTimeStart = null
        expTimeEnd = null
        expSearchBtn = null
        queueScroll = null
        queueListCol = null
        layoutParams = null
        expanded = false
        queueOpen = false
        lastRenderedQueue = emptyList()
        animProgress = 0f
        SwaraDynamicIslandState.setSystemOverlayActive(false)
    }
}
