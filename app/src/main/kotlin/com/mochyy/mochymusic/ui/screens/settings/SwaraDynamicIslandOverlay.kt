package com.mochyy.mochymusic.ui.screens.settings

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
 * System-wide Android WindowManager Overlay v5 untuk Swara Dynamic Island & Notch:
 * - Posisi aman di bawah Status/Notification Bar + FLAG_WATCH_OUTSIDE_TOUCH (mudah disentuh, anti-bentrok)
 * - Dukungan Layar Kunci (FLAG_SHOW_WHEN_LOCKED + refresh Z-order otomatis saat layar menyala)
 * - Geser Kiri = Lagu Berikutnya (NEXT), Geser Kanan = Lagu Sebelumnya (PREV)
 * - Animasi kaya: equalizer 3-bar bergerak live, morph elastis buka/tutup, animasi geser saat ganti lagu
 * - Fitur Baru: Tombol Pencarian (🔍) untuk langsung memilih lagu berikutnya dari antrean tanpa masuk APK
 */
class SwaraDynamicIslandOverlay(private val context: Context) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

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
    private var expSearchBtn: ImageView? = null
    private var queueScroll: ScrollView? = null
    private var queueListCol: LinearLayout? = null

    private var layoutParams: WindowManager.LayoutParams? = null
    private var expanded = false
    private var queueOpen = false
    private var animProgress = 0f
    private var activeAnimator: ValueAnimator? = null
    private var eqAnimator: ValueAnimator? = null
    private var cachedArtUrl: String? = null
    private var cachedArtBmp: Bitmap? = null
    private var lastTrackTitle: String = ""
    private var observeJob: Job? = null
    private var screenReceiverRegistered = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val wrapper = rootHitWrapper ?: return
            val lp = layoutParams ?: return
            // Refresh Z-order when screen wakes on Lock Screen
            mainHandler.post { runCatching { wm.updateViewLayout(wrapper, lp) } }
        }
    }

    private fun dp(value: Float): Int = (value * context.resources.displayMetrics.density).toInt()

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
        observeJob = scope.launch {
            combine(
                SwaraDynamicIslandState.config,
                SwaraDynamicIslandState.liveTrack,
                SwaraDynamicIslandState.suppressOverlay,
                SwaraDynamicIslandState.queueItems,
            ) { cfg, track, suppressed, queue -> Quad(cfg, track, suppressed, queue) }.collect { (cfg, track, suppressed, queue) ->
                val canOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
                val shouldShow = cfg.enabled && cfg.overlayOutside && canOverlay && !suppressed && track.isPlaying && track.title.isNotBlank()
                if (!shouldShow) {
                    detachAnimated()
                } else {
                    ensureAttached(cfg)
                    applyState(cfg, track, queue)
                }
            }
        }
    }

    private data class Quad(
        val cfg: DynamicIslandConfig,
        val track: IslandLiveTrack,
        val suppressed: Boolean,
        val queue: List<IslandQueueItem>,
    )

    fun stop() {
        observeJob?.cancel()
        observeJob = null
        if (screenReceiverRegistered) {
            runCatching { context.unregisterReceiver(screenReceiver) }
            screenReceiverRegistered = false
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

    private fun ensureAttached(cfg: DynamicIslandConfig) {
        if (rootHitWrapper != null) return

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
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
            y = dp(cfg.offsetYDp)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        layoutParams = lp

        val pill = FrameLayout(context).apply {
            elevation = dp(18f).toFloat()
            clipToOutline = true
            clipChildren = true
            scaleX = 0.72f
            scaleY = 0.72f
            alpha = 0f
        }

        var downX = 0f
        var downY = 0f
        val tapSlop = dp(18f).toFloat()
        val swipeThreshold = dp(32f).toFloat()

        val hitWrapper = FrameLayout(context).apply {
            setPadding(dp(24f), dp(4f), dp(24f), dp(24f))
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
                            // Geser kiri = Lagu Berikutnya (NEXT), Geser kanan = Lagu Sebelumnya (PREV)
                            if (dx < 0f) {
                                SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.NEXT)
                            } else {
                                SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.PREV)
                            }
                        } else if (abs(dx) < tapSlop && abs(dy) < tapSlop) {
                            if (expanded) queueOpen = false
                            animateExpand(!expanded)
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

        val cRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(11f), dp(6.5f), dp(11f), dp(6.5f))
        }
        val cArt = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            setBackgroundColor(Color.parseColor("#22222A"))
        }
        val cTitle = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(8f), 0, dp(8f), 0)
        }

        // Live 3-bar animated equalizer
        val eqBox = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val bars = List(3) { i ->
            View(context).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#4ADE80"))
                    cornerRadius = dp(2f).toFloat()
                }
            }.also { v ->
                val blp = LinearLayout.LayoutParams(dp(2.6f), dp(10f)).apply {
                    if (i > 0) leftMargin = dp(2f)
                }
                eqBox.addView(v, blp)
            }
        }
        cRow.addView(cArt, LinearLayout.LayoutParams(dp(23f), dp(23f)))
        cRow.addView(cTitle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        cRow.addView(eqBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(16f)))

        val eCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            alpha = 0f
            setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
        }
        val eHeader = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener {
                queueOpen = false
                animateExpand(false)
            }
        }
        val eArt = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(12f).toFloat())
                }
            }
            setBackgroundColor(Color.parseColor("#22222A"))
        }
        val eTextCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12f), 0, dp(8f), 0)
        }
        val eTitle = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val eArtist = TextView(context).apply {
            setTextColor(Color.argb(175, 255, 255, 255))
            textSize = 12f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        eTextCol.addView(eTitle)
        eTextCol.addView(eArtist)
        eHeader.addView(eArt, LinearLayout.LayoutParams(dp(46f), dp(46f)))
        eHeader.addView(eTextCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val eLyric = TextView(context).apply {
            setTextColor(Color.parseColor("#93C5FD"))
            textSize = 11.5f
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            visibility = View.GONE
            setPadding(0, dp(8f), 0, 0)
        }

        val eControls = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(12f), 0, 0)
        }
        val prevBtn = ImageView(context).apply {
            setImageResource(R.drawable.skip_previous)
            setColorFilter(Color.WHITE)
            setPadding(dp(10f), dp(8f), dp(10f), dp(8f))
            setOnClickListener { SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.PREV) }
        }
        val playBtn = ImageView(context).apply {
            setImageResource(R.drawable.pause)
            setColorFilter(Color.BLACK)
            setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
            }
            setOnClickListener { SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.TOGGLE_PLAY) }
        }
        val nextBtn = ImageView(context).apply {
            setImageResource(R.drawable.skip_next)
            setColorFilter(Color.WHITE)
            setPadding(dp(10f), dp(8f), dp(10f), dp(8f))
            setOnClickListener { SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.NEXT) }
        }
        val searchBtn = ImageView(context).apply {
            setImageResource(R.drawable.globe_search)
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
        eControls.addView(prevBtn, LinearLayout.LayoutParams(dp(44f), dp(42f)))
        eControls.addView(View(context), LinearLayout.LayoutParams(dp(14f), 1))
        eControls.addView(playBtn, LinearLayout.LayoutParams(dp(42f), dp(42f)))
        eControls.addView(View(context), LinearLayout.LayoutParams(dp(14f), 1))
        eControls.addView(nextBtn, LinearLayout.LayoutParams(dp(44f), dp(42f)))
        eControls.addView(View(context), LinearLayout.LayoutParams(dp(14f), 1))
        eControls.addView(searchBtn, LinearLayout.LayoutParams(dp(38f), dp(38f)))

        val qCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8f), 0, 0)
        }
        val qScroll = ScrollView(context).apply {
            visibility = View.GONE
            isVerticalScrollBarEnabled = false
            addView(qCol, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        }

        eCol.addView(eHeader, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        eCol.addView(eLyric, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        eCol.addView(eControls, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        eCol.addView(qScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(148f)))

        pill.addView(cRow, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL))
        pill.addView(eCol, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        hitWrapper.addView(pill, FrameLayout.LayoutParams(dp(208f * cfg.widthScale), dp(38f), Gravity.TOP or Gravity.CENTER_HORIZONTAL))

        runCatching {
            wm.addView(hitWrapper, lp)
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
            expSearchBtn = searchBtn
            queueScroll = qScroll
            queueListCol = qCol
            SwaraDynamicIslandState.setSystemOverlayActive(true)
            startEqualizerAnim()
            pill.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(340L)
                .setInterpolator(OvershootInterpolator(1.25f))
                .start()
        }
    }

    private fun startEqualizerAnim() {
        eqAnimator?.cancel()
        eqAnimator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
            duration = 1100L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                val phase = anim.animatedValue as Float
                eqBars.forEachIndexed { i, bar ->
                    val frac = (0.35 + 0.65 * abs(sin(phase + i * 1.15))).toFloat()
                    bar.scaleY = frac
                }
            }
            start()
        }
    }

    private fun computeExpandedHeight(cfg: DynamicIslandConfig): Int {
        val hasLyric = cfg.showLyrics && SwaraDynamicIslandState.liveTrack.value.currentLyric.isNotBlank()
        val base = if (hasLyric) 168f else 138f
        val extra = if (cfg.enableQuickSearch && queueOpen) 156f else 0f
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
                duration = 260L
                interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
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
            duration = if (targetExpanded) 380L else 270L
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
        lp.x = dp(cfg.offsetXDp)
        lp.y = dp(cfg.offsetYDp)
        lp.flags = buildWindowFlags(cfg)
        runCatching { wm.updateViewLayout(wrapper, lp) }

        // Smooth pop animation whenever song changes
        if (lastTrackTitle.isNotEmpty() && lastTrackTitle != track.title) {
            compactTitle?.apply {
                alpha = 0f
                translationX = dp(12f).toFloat()
                animate().alpha(1f).translationX(0f).setDuration(240L).start()
            }
            compactArt?.apply {
                scaleX = 0.8f
                scaleY = 0.8f
                animate().scaleX(1f).scaleY(1f).setDuration(260L).setInterpolator(OvershootInterpolator(1.5f)).start()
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
        expSearchBtn?.visibility = if (cfg.enableQuickSearch) View.VISIBLE else View.GONE

        // Rebuild quick queue picker rows
        queueListCol?.let { qCol ->
            qCol.removeAllViews()
            if (queue.isEmpty()) {
                qCol.addView(TextView(context).apply {
                    text = "Belum ada antrean lagu berikutnya"
                    setTextColor(Color.argb(140, 255, 255, 255))
                    textSize = 11.5f
                    setPadding(dp(4f), dp(6f), dp(4f), dp(6f))
                })
            } else {
                queue.take(12).forEach { item ->
                    val row = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(10f), dp(7f), dp(10f), dp(7f))
                        background = GradientDrawable().apply {
                            setColor(if (item.isCurrent) Color.argb(42, 255, 255, 255) else Color.argb(16, 255, 255, 255))
                            cornerRadius = dp(10f).toFloat()
                        }
                        setOnClickListener {
                            SwaraDynamicIslandState.playQueueIndexHandler?.invoke(item.index)
                            queueOpen = false
                            refreshExpandedHeight()
                        }
                    }
                    row.addView(TextView(context).apply {
                        text = item.title
                        setTextColor(Color.WHITE)
                        textSize = 12f
                        typeface = Typeface.DEFAULT_BOLD
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    row.addView(TextView(context).apply {
                        text = item.artist
                        setTextColor(Color.argb(160, 255, 255, 255))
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
        pill.animate()
            .scaleX(0.74f)
            .scaleY(0.74f)
            .alpha(0f)
            .setDuration(190L)
            .withEndAction { detachImmediate() }
            .start()
    }

    private fun detachImmediate() {
        activeAnimator?.cancel()
        activeAnimator = null
        eqAnimator?.cancel()
        eqAnimator = null
        val wrapper = rootHitWrapper ?: return
        runCatching { wm.removeView(wrapper) }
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
        expSearchBtn = null
        queueScroll = null
        queueListCol = null
        layoutParams = null
        expanded = false
        queueOpen = false
        animProgress = 0f
        SwaraDynamicIslandState.setSystemOverlayActive(false)
    }
}
