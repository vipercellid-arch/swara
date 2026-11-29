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
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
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
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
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
import kotlin.math.abs

/**
 * System-wide Android WindowManager Overlay v2 untuk Swara Dynamic Island & Notch:
 * - Animasi buka-tutup halus (ValueAnimator + PathInterpolator) tanpa kedipan gambar
 * - Touch listener responsif dengan hit-box lega (tidak berebut dengan panel kontrol/status bar)
 * - Indikator Isi Daya Baterai (otomatis hilang 7 detik), Senter Aktif (ketuk untuk matikan),
 *   Kamera Aktif, Notifikasi Masuk, Lirik Berjalan, dan dukungan Layar Kunci.
 */
class SwaraDynamicIslandOverlay(private val context: Context) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val cameraManager = runCatching { context.getSystemService(Context.CAMERA_SERVICE) as CameraManager }.getOrNull()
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
    private var activeTorchCameraId: String? = null
    private var lastChargingState: Boolean? = null

    private val expireRunnable = Runnable {
        val ev = SwaraDynamicIslandState.transientEvent.value
        if (ev != null && ev.expiresAtMs > 0L && System.currentTimeMillis() >= ev.expiresAtMs) {
            SwaraDynamicIslandState.postEvent(null)
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val cfg = SwaraDynamicIslandState.config.value
            if (!cfg.enabled || !cfg.showCharging) return
            when (intent?.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                    val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 0
                    lastChargingState = true
                    showTimedEvent("charging", "⚡ Mengisi daya · $pct%", "Terhubung ke pengisi daya", "#4ADE80", 7000L)
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    lastChargingState = false
                    SwaraDynamicIslandState.clearEventIfKind("charging")
                }
            }
        }
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            val cfg = SwaraDynamicIslandState.config.value
            if (!cfg.enabled || !cfg.showFlashlight) return
            if (enabled) {
                activeTorchCameraId = cameraId
                SwaraDynamicIslandState.postEvent(
                    IslandTransientEvent(
                        kind = "torch",
                        title = "🔦 Senter Aktif",
                        subtitle = "Ketuk untuk mematikan senter",
                        accentHex = "#FACC15",
                        expiresAtMs = 0L,
                    ),
                )
            } else {
                if (activeTorchCameraId == cameraId) activeTorchCameraId = null
                SwaraDynamicIslandState.clearEventIfKind("torch")
            }
        }
    }

    private val cameraCallback = object : CameraManager.AvailabilityCallback() {
        override fun onCameraUnavailable(cameraId: String) {
            val cfg = SwaraDynamicIslandState.config.value
            if (!cfg.enabled || !cfg.showCamera) return
            if (activeTorchCameraId != null) return // don't override torch event
            SwaraDynamicIslandState.postEvent(
                IslandTransientEvent(
                    kind = "camera",
                    title = "● Kamera Aktif",
                    subtitle = "Kamera sedang digunakan",
                    accentHex = "#22C55E",
                    expiresAtMs = 0L,
                ),
            )
        }

        override fun onCameraAvailable(cameraId: String) {
            SwaraDynamicIslandState.clearEventIfKind("camera")
        }
    }

    private fun dp(value: Float): Int = (value * context.resources.displayMetrics.density).toInt()

    private fun showTimedEvent(kind: String, title: String, subtitle: String, accentHex: String, durationMs: Long) {
        val exp = System.currentTimeMillis() + durationMs
        SwaraDynamicIslandState.postEvent(
            IslandTransientEvent(kind = kind, title = title, subtitle = subtitle, accentHex = accentHex, expiresAtMs = exp),
        )
        mainHandler.removeCallbacks(expireRunnable)
        mainHandler.postDelayed(expireRunnable, durationMs + 60L)
    }

    fun start() {
        if (observeJob != null) return

        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(batteryReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(batteryReceiver, filter)
            }
        }
        runCatching { cameraManager?.registerTorchCallback(torchCallback, mainHandler) }
        runCatching { cameraManager?.registerAvailabilityCallback(cameraCallback, mainHandler) }

        observeJob = scope.launch {
            combine(
                SwaraDynamicIslandState.config,
                SwaraDynamicIslandState.liveTrack,
                SwaraDynamicIslandState.transientEvent,
            ) { cfg, track, ev -> Triple(cfg, track, ev) }.collect { (cfg, track, ev) ->
                if (ev != null && ev.expiresAtMs > 0L) {
                    val remain = ev.expiresAtMs - System.currentTimeMillis()
                    if (remain <= 0L) {
                        SwaraDynamicIslandState.postEvent(null)
                        return@collect
                    } else {
                        mainHandler.removeCallbacks(expireRunnable)
                        mainHandler.postDelayed(expireRunnable, remain + 50L)
                    }
                }
                val canOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
                val hasContent = ev != null || track.title.isNotBlank()
                val shouldShow = cfg.enabled && cfg.overlayOutside && canOverlay && hasContent
                if (!shouldShow) {
                    detach()
                } else {
                    ensureAttached(cfg)
                    applyState(cfg, track, ev)
                }
            }
        }
    }

    fun stop() {
        observeJob?.cancel()
        observeJob = null
        mainHandler.removeCallbacks(expireRunnable)
        runCatching { context.unregisterReceiver(batteryReceiver) }
        runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
        runCatching { cameraManager?.unregisterAvailabilityCallback(cameraCallback) }
        mainHandler.post { detach() }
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

        // Wide & deep touch hit-box so a single light tap ALWAYS registers cleanly on HP & Tablet
        var downX = 0f
        var downY = 0f
        val slop = dp(16f).toFloat()
        val hitWrapper = FrameLayout(context).apply {
            setPadding(dp(18f), 0, dp(18f), dp(18f))
            minimumHeight = dp(56f)
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (abs(event.rawX - downX) < slop && abs(event.rawY - downY) < slop) {
                            handlePillTap()
                        }
                        true
                    }
                    else -> false
                }
            }
        }

        val pill = FrameLayout(context).apply {
            elevation = dp(14f).toFloat()
            clipToOutline = true
            clipChildren = true
        }

        // Compact Row
        val cRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10f), dp(6f), dp(10f), dp(6f))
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
        cRow.addView(cArt, LinearLayout.LayoutParams(dp(22f), dp(22f)))
        cRow.addView(cTitle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        cRow.addView(cDot, LinearLayout.LayoutParams(dp(8f), dp(8f)))

        // Expanded Column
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
                animateExpand(false)
                runCatching {
                    val launch = Intent(context, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    context.startActivity(launch)
                }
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
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            setOnClickListener { SwaraDynamicIslandState.playbackActionHandler?.invoke(IslandPlaybackAction.PREV) }
        }
        val playBtn = ImageView(context).apply {
            setImageResource(R.drawable.play)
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
        hitWrapper.addView(pill, FrameLayout.LayoutParams(dp(194f * cfg.widthScale), dp(36f), Gravity.TOP or Gravity.CENTER_HORIZONTAL))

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
        }
    }

    private fun handlePillTap() {
        val ev = SwaraDynamicIslandState.transientEvent.value
        if (ev != null && ev.kind == "torch" && activeTorchCameraId != null) {
            runCatching { cameraManager?.setTorchMode(activeTorchCameraId!!, false) }
            return
        }
        if (SwaraDynamicIslandState.liveTrack.value.title.isBlank()) {
            // Dismiss transient notification on tap
            if (ev?.kind == "notif" || ev?.kind == "charging") {
                SwaraDynamicIslandState.postEvent(null)
            }
            return
        }
        animateExpand(!expanded)
    }

    private fun animateExpand(targetExpanded: Boolean) {
        if (expanded == targetExpanded && activeAnimator == null) return
        expanded = targetExpanded
        activeAnimator?.cancel()

        val cfg = SwaraDynamicIslandState.config.value
        val hasLyric = cfg.showLyrics && SwaraDynamicIslandState.liveTrack.value.currentLyric.isNotBlank()
        val startW = dp(194f * cfg.widthScale)
        val endW = dp(316f * cfg.widthScale.coerceIn(0.85f, 1.20f))
        val startH = dp(36f)
        val endH = dp(if (hasLyric) 168f else 136f)

        val from = animProgress
        val to = if (targetExpanded) 1f else 0f
        if (targetExpanded) {
            expandedCol?.visibility = View.VISIBLE
        } else {
            compactRow?.visibility = View.VISIBLE
        }

        activeAnimator = ValueAnimator.ofFloat(from, to).apply {
            duration = 320L
            interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                animProgress = f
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

    private fun applyMorphFraction(
        cfg: DynamicIslandConfig,
        f: Float,
        startW: Int,
        endW: Int,
        startH: Int,
        endH: Int,
    ) {
        val pill = pillContainer ?: return
        val plp = pill.layoutParams as? FrameLayout.LayoutParams ?: return
        plp.width = (startW + (endW - startW) * f).toInt()
        plp.height = (startH + (endH - startH) * f).toInt()
        pill.layoutParams = plp

        val isClassic = cfg.style == IslandStyle.CLASSIC
        val corner = dp(18f + 10f * f).toFloat()
        val radii = if (isClassic) {
            floatArrayOf(0f, 0f, 0f, 0f, corner, corner, corner, corner)
        } else {
            val r = dp(99f - 71f * f).toFloat()
            floatArrayOf(r, r, r, r, r, r, r, r)
        }
        pill.background = GradientDrawable().apply {
            setColor(Color.parseColor("#FA060609"))
            cornerRadii = radii
            setStroke(dp(1f), Color.argb(42, 255, 255, 255))
        }

        compactRow?.alpha = (1f - f * 2.2f).coerceIn(0f, 1f)
        expandedCol?.alpha = ((f - 0.35f) / 0.65f).coerceIn(0f, 1f)
        val scale = 0.94f + 0.06f * f
        expandedCol?.scaleX = scale
        expandedCol?.scaleY = scale
    }

    private fun applyState(cfg: DynamicIslandConfig, track: IslandLiveTrack, ev: IslandTransientEvent?) {
        val wrapper = rootHitWrapper ?: return
        val lp = layoutParams ?: return
        lp.x = dp(cfg.offsetXDp)
        lp.y = dp(cfg.offsetYDp)
        lp.flags = buildWindowFlags(cfg)
        runCatching { wm.updateViewLayout(wrapper, lp) }

        if (ev != null) {
            compactArt?.visibility = View.GONE
            compactTitle?.text = ev.title
            compactDot?.visibility = View.VISIBLE
            compactDot?.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(runCatching { Color.parseColor(ev.accentHex) }.getOrDefault(Color.parseColor("#4ADE80")))
            }
        } else {
            compactArt?.visibility = View.VISIBLE
            val compactText = if (cfg.showLyrics && track.currentLyric.isNotBlank()) track.currentLyric else track.title
            compactTitle?.text = compactText
            compactDot?.visibility = if (cfg.showVisualizer) View.VISIBLE else View.GONE
            compactDot?.alpha = if (track.isPlaying) 1f else 0.35f
            compactDot?.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#4ADE80"))
            }
        }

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
        val startW = dp(194f * cfg.widthScale)
        val endW = dp(316f * cfg.widthScale.coerceIn(0.85f, 1.20f))
        val startH = dp(36f)
        val endH = dp(if (hasLyric) 168f else 136f)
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

    private fun detach() {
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
