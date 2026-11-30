package com.mochyy.mochymusic.ui.screens.settings

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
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
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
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
import kotlin.math.abs

/**
 * System-wide Android WindowManager Overlay v4 untuk Swara Dynamic Island & Notch:
 * - Fokus kontrol musik (hanya muncul saat isPlaying == true)
 * - Otomatis sembunyi halus saat Pemutar Penuh dibuka di dalam Swara, muncul lagi saat ditutup
 * - Animasi pegas elastis saat buka/tutup + animasi masuk/keluar halus
 * - Geser kiri = Lagu Sebelumnya, Geser kanan = Lagu Berikutnya langsung di kapsul tanpa buka panel
 * - Ketuk kapsul membuka/menutup panel kontrol (tidak langsung membuka APK)
 * - Area sentuh lega & aman di bawah bar notifikasi + dukungan Layar Kunci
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
    private var compactDot: View? = null

    private var expArt: ImageView? = null
    private var expTitle: TextView? = null
    private var expArtist: TextView? = null
    private var expLyric: TextView? = null
    private var expPlayBtn: ImageView? = null

    private var layoutParams: WindowManager.LayoutParams? = null
    private var expanded = false
    private var animProgress = 0f
    private var activeAnimator: ValueAnimator? = null
    private var cachedArtUrl: String? = null
    private var cachedArtBmp: Bitmap? = null
    private var observeJob: Job? = null

    private fun dp(value: Float): Int = (value * context.resources.displayMetrics.density).toInt()

    fun start() {
        if (observeJob != null) return
        observeJob = scope.launch {
            combine(
                SwaraDynamicIslandState.config,
                SwaraDynamicIslandState.liveTrack,
                SwaraDynamicIslandState.suppressOverlay,
            ) { cfg, track, suppressed -> Triple(cfg, track, suppressed) }.collect { (cfg, track, suppressed) ->
                val canOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
                val shouldShow = cfg.enabled && cfg.overlayOutside && canOverlay && !suppressed && track.isPlaying && track.title.isNotBlank()
                if (!shouldShow) {
                    detachAnimated()
                } else {
                    ensureAttached(cfg)
                    applyState(cfg, track)
                }
            }
        }
    }

    fun stop() {
        observeJob?.cancel()
        observeJob = null
        mainHandler.post { detachImmediate() }
        scope.cancel()
    }

    private fun buildWindowFlags(cfg: DynamicIslandConfig): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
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
            elevation = dp(16f).toFloat()
            clipToOutline = true
            clipChildren = true
            scaleX = 0.72f
            scaleY = 0.72f
            alpha = 0f
        }

        var downX = 0f
        var downY = 0f
        val tapSlop = dp(16f).toFloat()
        val swipeThreshold = dp(34f).toFloat()

        val hitWrapper = FrameLayout(context).apply {
            // Generous touch padding so it is easy to tap & swipe without accidentally pulling notification bar
            setPadding(dp(24f), dp(2f), dp(24f), dp(24f))
            minimumHeight = dp(62f)
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        pill.animate().cancel()
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!expanded) {
                            val dx = event.rawX - downX
                            pill.translationX = (dx * 0.24f).coerceIn(-dp(22f).toFloat(), dp(22f).toFloat())
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        val dx = event.rawX - downX
                        val dy = event.rawY - downY
                        pill.animate().translationX(0f).setDuration(240L).setInterpolator(OvershootInterpolator(1.6f)).start()

                        if (!expanded && abs(dx) >= swipeThreshold && abs(dx) > abs(dy) * 1.2f) {
                            if (dx < 0f) {
                                SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.PREV)
                            } else {
                                SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.NEXT)
                            }
                        } else if (abs(dx) < tapSlop && abs(dy) < tapSlop) {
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
        val cDot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#4ADE80"))
            }
        }
        cRow.addView(cArt, LinearLayout.LayoutParams(dp(23f), dp(23f)))
        cRow.addView(cTitle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        cRow.addView(cDot, LinearLayout.LayoutParams(dp(8f), dp(8f)))

        val eCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            alpha = 0f
            setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
        }
        // Tapping header collapses the panel (does NOT launch APK directly)
        val eHeader = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener { animateExpand(false) }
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
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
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
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            setOnClickListener { SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.NEXT) }
        }
        eControls.addView(prevBtn, LinearLayout.LayoutParams(dp(48f), dp(42f)))
        eControls.addView(View(context), LinearLayout.LayoutParams(dp(18f), 1))
        eControls.addView(playBtn, LinearLayout.LayoutParams(dp(42f), dp(42f)))
        eControls.addView(View(context), LinearLayout.LayoutParams(dp(18f), 1))
        eControls.addView(nextBtn, LinearLayout.LayoutParams(dp(48f), dp(42f)))

        eCol.addView(eHeader, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        eCol.addView(eLyric, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        eCol.addView(eControls, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        pill.addView(cRow, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL))
        pill.addView(eCol, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        hitWrapper.addView(pill, FrameLayout.LayoutParams(dp(204f * cfg.widthScale), dp(38f), Gravity.TOP or Gravity.CENTER_HORIZONTAL))

        runCatching {
            wm.addView(hitWrapper, lp)
            rootHitWrapper = hitWrapper
            pillContainer = pill
            compactRow = cRow
            expandedCol = eCol
            compactArt = cArt
            compactTitle = cTitle
            compactDot = cDot
            expArt = eArt
            expTitle = eTitle
            expArtist = eArtist
            expLyric = eLyric
            expPlayBtn = playBtn
            SwaraDynamicIslandState.setSystemOverlayActive(true)
            pill.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(320L)
                .setInterpolator(OvershootInterpolator(1.25f))
                .start()
        }
    }

    private fun animateExpand(targetExpanded: Boolean) {
        if (expanded == targetExpanded && activeAnimator == null) return
        expanded = targetExpanded
        activeAnimator?.cancel()

        val cfg = SwaraDynamicIslandState.config.value
        val hasLyric = cfg.showLyrics && SwaraDynamicIslandState.liveTrack.value.currentLyric.isNotBlank()
        val startW = dp(204f * cfg.widthScale)
        val endW = dp(320f * cfg.widthScale.coerceIn(0.85f, 1.20f))
        val startH = dp(38f)
        val endH = dp(if (hasLyric) 168f else 138f)

        val from = animProgress
        val to = if (targetExpanded) 1f else 0f
        if (targetExpanded) expandedCol?.visibility = View.VISIBLE else compactRow?.visibility = View.VISIBLE

        activeAnimator = ValueAnimator.ofFloat(from, to).apply {
            duration = if (targetExpanded) 380L else 280L
            interpolator = if (targetExpanded) {
                // Elastic spring feel on open (matches reference video)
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
        // Allow subtle spring overshoot on dimensions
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
            setStroke(dp(1f), Color.argb(44, 255, 255, 255))
        }

        compactRow?.alpha = (1f - clampedF * 2.3f).coerceIn(0f, 1f)
        expandedCol?.alpha = ((clampedF - 0.30f) / 0.70f).coerceIn(0f, 1f)
        val scale = 0.90f + 0.10f * clampedF
        expandedCol?.scaleX = scale
        expandedCol?.scaleY = scale
    }

    private fun applyState(cfg: DynamicIslandConfig, track: IslandLiveTrack) {
        val wrapper = rootHitWrapper ?: return
        val lp = layoutParams ?: return
        lp.x = dp(cfg.offsetXDp)
        lp.y = dp(cfg.offsetYDp)
        lp.flags = buildWindowFlags(cfg)
        runCatching { wm.updateViewLayout(wrapper, lp) }

        val compactText = if (cfg.showLyrics && track.currentLyric.isNotBlank()) track.currentLyric else track.title
        compactTitle?.text = compactText
        compactDot?.visibility = if (cfg.showVisualizer) View.VISIBLE else View.GONE

        expTitle?.text = track.title
        expArtist?.text = track.artist
        if (cfg.showLyrics && track.currentLyric.isNotBlank()) {
            expLyric?.visibility = View.VISIBLE
            expLyric?.text = "♪ ${track.currentLyric}"
        } else {
            expLyric?.visibility = View.GONE
        }
        expPlayBtn?.setImageResource(if (track.isPlaying) R.drawable.pause else R.drawable.play)

        val hasLyric = cfg.showLyrics && track.currentLyric.isNotBlank()
        val startW = dp(204f * cfg.widthScale)
        val endW = dp(320f * cfg.widthScale.coerceIn(0.85f, 1.20f))
        val startH = dp(38f)
        val endH = dp(if (hasLyric) 168f else 138f)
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
        val wrapper = rootHitWrapper ?: return
        runCatching { wm.removeView(wrapper) }
        rootHitWrapper = null
        pillContainer = null
        compactRow = null
        expandedCol = null
        compactArt = null
        compactTitle = null
        compactDot = null
        expArt = null
        expTitle = null
        expArtist = null
        expLyric = null
        expPlayBtn = null
        layoutParams = null
        expanded = false
        animProgress = 0f
        SwaraDynamicIslandState.setSystemOverlayActive(false)
    }
}
