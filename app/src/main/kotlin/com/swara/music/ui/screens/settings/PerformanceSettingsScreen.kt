package com.swara.music.ui.screens.settings

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.swara.music.LocalPlayerAwareWindowInsets
import com.swara.music.R
import com.swara.music.constants.BlurQuality
import com.swara.music.constants.BlurQualityKey
import com.swara.music.constants.DisableBlurKey
import com.swara.music.constants.ElementBlurKey
import com.swara.music.constants.EnableElementBlurAnimatorKey
import com.swara.music.constants.HighRefreshRateKey
import com.swara.music.constants.ImageQualityModeKey
import com.swara.music.constants.LiquidGlassRefractionKey
import com.swara.music.constants.PerformanceModeKey
import com.swara.music.constants.PreloadScreensKey
import com.swara.music.ui.component.BlurEffectCache
import com.swara.music.ui.component.TopToaster
import com.swara.music.ui.screens.audiolab.LabBackButton
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.ui.theme.SwaraThemeState
import com.swara.music.ui.theme.activeSwaraFontFamily
import com.swara.music.ui.theme.rememberSwaraPalette
import com.swara.music.ui.component.swaraScreenBackground
import com.swara.music.ui.utils.AppMotion
import com.swara.music.ui.utils.stableStatusBars
import com.swara.music.utils.SwaraAppState
import com.swara.music.utils.rememberEnumPreference
import com.swara.music.utils.rememberPreference
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

const val PerformanceSettingsRoute = "performance_settings"

@Composable
fun PerformanceSettingsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pal = rememberSwaraPalette()
    val isLight = SwaraThemeState.isLight
    val font = activeSwaraFontFamily()
    val statusTop = WindowInsets.stableStatusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()

    val (perfMode, setPerfMode) = rememberPreference(PerformanceModeKey, defaultValue = "auto")
    val (disableBlur, setDisableBlur) = rememberPreference(DisableBlurKey, defaultValue = false)
    val (liquidRefraction, setLiquidRefraction) = rememberPreference(LiquidGlassRefractionKey, defaultValue = true)
    val (elementBlur, setElementBlur) = rememberPreference(ElementBlurKey, defaultValue = true)
    val (elementBlurAnim, setElementBlurAnim) = rememberPreference(EnableElementBlurAnimatorKey, defaultValue = true)
    val (highRefresh, setHighRefresh) = rememberPreference(HighRefreshRateKey, defaultValue = true)
    val (preloadScreens, setPreloadScreens) = rememberPreference(PreloadScreensKey, defaultValue = true)
    val (imageQuality, setImageQuality) = rememberPreference(ImageQualityModeKey, defaultValue = "high")
    val (blurQuality, setBlurQuality) = rememberEnumPreference(BlurQualityKey, defaultValue = BlurQuality.HIGH)

    // Real-time 9-bar active visual effects meter
    val activeBars = remember(
        disableBlur,
        liquidRefraction,
        elementBlur,
        elementBlurAnim,
        highRefresh,
        preloadScreens,
        imageQuality,
        blurQuality,
    ) {
        var score = 0
        if (!disableBlur) score += 2
        if (!disableBlur && liquidRefraction && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) score += 1
        if (elementBlur) score += 1
        if (elementBlur && elementBlurAnim) score += 1
        if (highRefresh) score += 1
        if (preloadScreens) score += 1
        if (imageQuality == "high") score += 1
        if (!disableBlur && blurQuality == BlurQuality.HIGH) score += 1
        score.coerceIn(0, 9)
    }

    // Live hardware benchmark state
    var testing by remember { mutableStateOf(false) }
    var measuredFps by remember { mutableFloatStateOf(0f) }
    var totalRamGb by remember { mutableIntStateOf(0) }
    var recommendedMode by remember { mutableStateOf<String?>(null) }

    fun applyPreset(mode: String) {
        setPerfMode(mode)
        when (mode) {
            "eco" -> {
                setDisableBlur(true)
                setLiquidRefraction(false)
                setElementBlur(false)
                setElementBlurAnim(false)
                setHighRefresh(false)
                setPreloadScreens(false)
                setImageQuality("low")
                setBlurQuality(BlurQuality.LOW)
                SwaraAppState.setPerformanceMode(context, "eco")
                BlurEffectCache.applyPerformanceMode("eco", true)
                AppMotion.elementBlur = false
            }
            "balanced" -> {
                setDisableBlur(false)
                setLiquidRefraction(false)
                setElementBlur(true)
                setElementBlurAnim(false)
                setHighRefresh(true)
                setPreloadScreens(true)
                setImageQuality("balanced")
                setBlurQuality(BlurQuality.LOW)
                SwaraAppState.setPerformanceMode(context, "auto")
                BlurEffectCache.applyPerformanceMode("auto", false)
                AppMotion.elementBlur = true
            }
            "max" -> {
                setDisableBlur(false)
                setLiquidRefraction(true)
                setElementBlur(true)
                setElementBlurAnim(true)
                setHighRefresh(true)
                setPreloadScreens(true)
                setImageQuality("high")
                setBlurQuality(BlurQuality.HIGH)
                SwaraAppState.setPerformanceMode(context, "max")
                BlurEffectCache.applyPerformanceMode("max", false)
                AppMotion.elementBlur = true
            }
            "auto" -> {
                val ramGb = readTotalRamGb(context)
                val isHighTier = ramGb >= 6 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                setDisableBlur(false)
                setLiquidRefraction(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ramGb >= 6)
                setElementBlur(isHighTier)
                setElementBlurAnim(isHighTier)
                setHighRefresh(true)
                setPreloadScreens(ramGb >= 4)
                setImageQuality(if (ramGb >= 6) "high" else "balanced")
                setBlurQuality(if (isHighTier) BlurQuality.HIGH else BlurQuality.LOW)
                SwaraAppState.setPerformanceMode(context, "auto")
                BlurEffectCache.applyPerformanceMode("auto", false)
                AppMotion.elementBlur = isHighTier
            }
        }
    }

    fun markCustom() {
        if (perfMode != "custom") setPerfMode("custom")
    }

    fun runBenchmark() {
        if (testing) return
        testing = true
        scope.launch {
            val ramGb = readTotalRamGb(context)
            totalRamGb = ramGb
            val samples = mutableListOf<Long>()
            var lastNs = 0L
            repeat(55) {
                val now = withFrameNanos { it }
                if (lastNs != 0L) {
                    val dt = now - lastNs
                    if (dt in 1_000_000L..250_000_000L) samples.add(dt)
                }
                lastNs = now
            }
            val avgMs = if (samples.isNotEmpty()) samples.average() / 1_000_000.0 else 16.6
            val fps = (1000.0 / avgMs.coerceAtLeast(4.0)).toFloat().coerceIn(24f, 144f)
            measuredFps = fps
            recommendedMode = when {
                ramGb >= 8 && fps >= 56f -> "max"
                ramGb >= 4 && fps >= 48f -> "balanced"
                else -> "eco"
            }
            testing = false
        }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .swaraScreenBackground(showGlow = true, showDots = true)
            .verticalScroll(rememberScrollState()),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .padding(
                    start = 18.dp,
                    end = 18.dp,
                    top = statusTop + 16.dp,
                    bottom = bottomInset + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LabBackButton(onBack = { navController.navigateUp() })

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Performa",
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    letterSpacing = (-0.8).sp,
                    color = pal.textPrimary,
                )
                Text(
                    text = "Atur efek Liquid Glass, blur, dan efisiensi GPU sesuai kemampuan perangkatmu.",
                    fontFamily = font,
                    fontSize = 13.sp,
                    color = pal.textSecondary,
                )
            }

            // 1. 9-Bar Active Effects Meter Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(pal.card)
                    .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = pal.textPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                        Text(
                            text = "Efek Aktif",
                            fontFamily = font,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = pal.textPrimary,
                        )
                    }
                    Text(
                        text = "$activeBars / 9 · ${
                            when {
                                activeBars <= 2 -> "Sangat Ringan"
                                activeBars <= 5 -> "Seimbang"
                                activeBars <= 7 -> "Tinggi"
                                else -> "Maksimal"
                            }
                        }",
                        fontFamily = font,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        color = when {
                            activeBars <= 3 -> Color(0xFF22C55E)
                            activeBars <= 6 -> Color(0xFF38BDF8)
                            else -> Color(0xFFF59E0B)
                        },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (i in 1..9) {
                        val filled = i <= activeBars
                        val barColor by animateColorAsState(
                            targetValue = when {
                                !filled -> if (isLight) Color(0xFFE5E7EB) else Color.White.copy(alpha = 0.10f)
                                i <= 3 -> Color(0xFF22C55E)
                                i <= 6 -> Color(0xFF38BDF8)
                                else -> Color(0xFFF59E0B)
                            },
                            animationSpec = tween(220),
                            label = "perfBar$i",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(barColor),
                        )
                    }
                }
            }

            // 2. Tes Ponsel (Hardware Benchmark Card)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(pal.card)
                    .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (isLight) Color(0xFFEFF6FF) else Color(0xFF1E293B)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "Tes Ponsel",
                                fontFamily = font,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = pal.textPrimary,
                            )
                            Text(
                                text = if (measuredFps > 0f) {
                                    "${measuredFps.roundToInt()} FPS · RAM ${totalRamGb}GB · Android ${Build.VERSION.RELEASE}"
                                } else {
                                    "Ukur kelancaran frame & RAM perangkat"
                                },
                                fontFamily = font,
                                fontSize = 12.sp,
                                color = pal.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isLight) Color(0xFF111318) else Color.White)
                            .clickable(enabled = !testing) { runBenchmark() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (testing) {
                            CircularProgressIndicator(
                                color = if (isLight) Color.White else Color.Black,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Text(
                                text = if (measuredFps > 0f) "Ulangi" else "Mulai Tes",
                                fontFamily = font,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = if (isLight) Color.White else Color.Black,
                            )
                        }
                    }
                }

                val rec = recommendedMode
                if (rec != null && !testing) {
                    val recLabel = when (rec) {
                        "max" -> "Maksimal"
                        "balanced" -> "Seimbang"
                        else -> "Hemat"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isLight) Color(0xFFF0FDF4) else Color(0xFF052E16))
                            .border(1.dp, Color(0xFF22C55E).copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF22C55E),
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Rekomendasi: Mode $recLabel",
                                fontFamily = font,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = pal.textPrimary,
                            )
                        }
                        Text(
                            text = "Terapkan",
                            fontFamily = font,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = Color(0xFF22C55E),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    applyPreset(rec)
                                    TopToaster.show(text = "Mode $recLabel diterapkan", iconRes = R.drawable.ic_mochy_mark)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // 3. Mode Performa 5-Way Selector
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(pal.card)
                    .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Mode Performa",
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = pal.textPrimary,
                )
                val modes = listOf(
                    "auto" to "Otomatis",
                    "eco" to "Hemat",
                    "balanced" to "Seimbang",
                    "max" to "Maksimal",
                    "custom" to "Kustom",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    modes.forEach { (id, label) ->
                        val active = perfMode == id
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (active) {
                                        if (isLight) Color(0xFF111318) else Color.White
                                    } else {
                                        pal.cardElevated
                                    },
                                )
                                .clickable {
                                    if (id == "custom") {
                                        setPerfMode("custom")
                                    } else {
                                        applyPreset(id)
                                        TopToaster.show(text = "Mode $label aktif", iconRes = R.drawable.ic_mochy_mark)
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = label,
                                fontFamily = font,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.5.sp,
                                color = if (active) {
                                    if (isLight) Color.White else Color.Black
                                } else {
                                    pal.textPrimary
                                },
                            )
                        }
                    }
                }
            }

            // 4. Granular Visual & Engine Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(pal.card)
                    .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                PerfToggleRow(
                    title = "Liquid Glass v5 (Refraksi AGSL)",
                    subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        "Pembiasan tepi lensa kaca real-time untuk Android 13+"
                    } else {
                        "Memerlukan Android 13+ (otomatis memakai kaca halus)"
                    },
                    checked = liquidRefraction && !disableBlur,
                    enabled = !disableBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
                    onCheckedChange = {
                        setLiquidRefraction(it)
                        markCustom()
                    },
                )
                PerfDivider(pal.cardBorder)
                PerfToggleRow(
                    title = "Blur Kaca Dinamis",
                    subtitle = "Aktifkan kaca buram pada mini player, tab, dan popup",
                    checked = !disableBlur,
                    onCheckedChange = { enabled ->
                        setDisableBlur(!enabled)
                        BlurEffectCache.applyPerformanceMode(if (enabled) "auto" else "eco", !enabled)
                        markCustom()
                    },
                )
                PerfDivider(pal.cardBorder)
                PerfToggleRow(
                    title = "Blur Elemen & Lirik",
                    subtitle = "Kedalaman fokus pada baris lirik tidak aktif dan sampul",
                    checked = elementBlur,
                    onCheckedChange = {
                        setElementBlur(it)
                        AppMotion.elementBlur = it
                        markCustom()
                    },
                )
                PerfDivider(pal.cardBorder)
                PerfToggleRow(
                    title = "Animasi Blur Halus",
                    subtitle = "Transisi fokus lembut saat berpindah baris lirik",
                    checked = elementBlurAnim && elementBlur,
                    enabled = elementBlur,
                    onCheckedChange = {
                        setElementBlurAnim(it)
                        markCustom()
                    },
                )
                PerfDivider(pal.cardBorder)
                PerfToggleRow(
                    title = "Refresh Rate Tinggi (90/120Hz)",
                    subtitle = "Prioritaskan kelancaran gulir maksimal jika layar mendukung",
                    checked = highRefresh,
                    onCheckedChange = {
                        setHighRefresh(it)
                        markCustom()
                    },
                )
                PerfDivider(pal.cardBorder)
                PerfToggleRow(
                    title = "Pra-muat Halaman",
                    subtitle = "Siapkan daftar lagu di latar belakang agar perpindahan instan",
                    checked = preloadScreens,
                    onCheckedChange = {
                        setPreloadScreens(it)
                        markCustom()
                    },
                )
            }

            // 5. Image & Blur Quality Pills
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(pal.card)
                    .border(1.dp, pal.cardBorder, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = pal.textPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Kualitas Visual",
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = pal.textPrimary,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Kualitas Sampul Album",
                        fontFamily = font,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = pal.textSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("low" to "Hemat", "balanced" to "Seimbang", "high" to "Tinggi").forEach { (id, label) ->
                            val sel = imageQuality == id
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) pal.accentBg else pal.cardElevated)
                                    .clickable {
                                        setImageQuality(id)
                                        markCustom()
                                    }
                                    .padding(vertical = 9.dp),
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = font,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                    color = if (sel) pal.accentText else pal.textPrimary,
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Resolusi Blur Kaca",
                        fontFamily = font,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = pal.textSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(BlurQuality.LOW to "Ringan", BlurQuality.HIGH to "Tajam").forEach { (q, label) ->
                            val sel = blurQuality == q
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) pal.accentBg else pal.cardElevated)
                                    .clickable {
                                        setBlurQuality(q)
                                        markCustom()
                                    }
                                    .padding(vertical = 9.dp),
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = font,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                    color = if (sel) pal.accentText else pal.textPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PerfToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val pal = rememberSwaraPalette()
    val font = activeSwaraFontFamily()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = font,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = if (enabled) pal.textPrimary else pal.textMuted,
            )
            Text(
                text = subtitle,
                fontFamily = font,
                fontSize = 12.sp,
                color = pal.textSecondary,
                lineHeight = 16.sp,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF22C55E),
            ),
        )
    }
}

@Composable
private fun PerfDivider(color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.8.dp)
            .background(color),
    )
}

private fun readTotalRamGb(context: Context): Int = runCatching {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 6
    val info = ActivityManager.MemoryInfo()
    am.getMemoryInfo(info)
    ((info.totalMem / (1024.0 * 1024.0 * 1024.0)).roundToInt()).coerceAtLeast(2)
}.getOrDefault(6)
