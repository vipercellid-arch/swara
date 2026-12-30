// the first onboarding page: the mochy girl showing off her phone over drifting welcomes, a tap anywhere moves on

package com.swara.music.ui.screens.setup

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import com.swara.music.utils.rememberPreference
import com.swara.music.ui.component.glassRoot
import com.swara.music.ui.component.GlassState
import com.swara.music.ui.component.GlassPillBackground
import com.swara.music.constants.DisableBlurKey
import androidx.compose.foundation.border
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.swara.music.LocalAppContentObscured
import com.swara.music.R
import com.swara.music.ui.screens.update.showCreatorProfileSheet
import com.swara.music.ui.screens.donate.showDonateSheet
import androidx.compose.ui.draw.clip
import com.swara.music.ui.component.damageBoundary
import com.swara.music.ui.screens.setup.onboarding.OnbTitleTracking
import com.swara.music.ui.screens.setup.welcome.WelcomeColors
import com.swara.music.ui.screens.setup.welcome.WelcomeDots
import com.swara.music.ui.screens.setup.welcome.WelcomeWords
import com.swara.music.ui.utils.AppMotion
import com.swara.music.ui.utils.HighRefreshWhile
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.max
import kotlin.math.min

@Composable
fun WelcomeStep(isHiding: Boolean, onNext: () -> Unit) {
    val clock = rememberWelcomeClock()
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
    val leave by animateFloatAsState(
        targetValue = if (isHiding) 1f else 0f,
        animationSpec = tween(380, easing = FastOutSlowInEasing),
        label = "welcomeLeave",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(WelcomeColors.Page)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = stringResource(R.string.next),
                role = Role.Button,
                onClick = onNext,
            )
            // everything here moves every frame; bounded, it never makes the app behind the sheet repaint
            .damageBoundary(),
    ) {
        val layout = remember(maxWidth, maxHeight) { welcomeLayout(maxWidth, maxHeight) }
        val u = layout.unit
        val welcomeGlass = remember { GlassState() }
        val (disableBlur) = rememberPreference(DisableBlurKey, defaultValue = false)
        val glassActive = !disableBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassRoot(welcomeGlass, isActive = { glassActive }),
        ) {
            WelcomeDots(layout.dots)
            WelcomeWords(clock.seconds, layout.wordsSize, layout.wordsTop)

            val welcomeIdle = androidx.compose.animation.core.rememberInfiniteTransition(label = "welcomeMascot")
            val bobY by welcomeIdle.animateFloat(
                initialValue = -7f,
                targetValue = 7f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                    animation = tween(2200, easing = FastOutSlowInEasing),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
                ),
                label = "bobY",
            )
            val swayDeg by welcomeIdle.animateFloat(
                initialValue = -2.2f,
                targetValue = 2.2f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                    animation = tween(3100, easing = FastOutSlowInEasing),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
                ),
                label = "swayDeg",
            )
            val pulseScale by welcomeIdle.animateFloat(
                initialValue = 0.985f,
                targetValue = 1.025f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                    animation = tween(1800, easing = FastOutSlowInEasing),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
                ),
                label = "pulseScale",
            )
            val noteRise by welcomeIdle.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                    animation = tween(2600, easing = FastOutSlowInEasing),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Restart,
                ),
                label = "noteRise",
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-64).dp)
                    .graphicsLayer {
                        translationY = leave * 56.dp.toPx() + bobY.dp.toPx()
                        rotationZ = swayDeg
                        scaleX = pulseScale
                        scaleY = pulseScale
                        alpha = enter.value * (1f - leave)
                    },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(168.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF3B82F6).copy(alpha = 0.28f),
                                    Color(0xFF1E293B).copy(alpha = 0.55f),
                                    Color(0xFF0B0E14).copy(alpha = 0.85f),
                                ),
                            ),
                        )
                        .border(
                            1.5.dp,
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.42f),
                                    Color(0xFF60A5FA).copy(alpha = 0.22f),
                                    Color.White.copy(alpha = 0.08f),
                                ),
                            ),
                            androidx.compose.foundation.shape.CircleShape,
                        ),
                ) {
                    androidx.compose.material3.Icon(
                        painter = androidx.compose.ui.res.painterResource(R.drawable.ic_mochy_mark),
                        contentDescription = "Swara",
                        tint = Color.White,
                        modifier = Modifier.size(84.dp),
                    )
                }
                Text(
                    text = "♪",
                    color = Color(0xFF60A5FA),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 44.dp, top = 28.dp)
                        .graphicsLayer {
                            translationY = -noteRise * 28.dp.toPx()
                            alpha = (1f - noteRise).coerceIn(0f, 1f)
                        },
                )
                Text(
                    text = "♫",
                    color = Color(0xFF93C5FD),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 48.dp, top = 56.dp)
                        .graphicsLayer {
                            translationY = -((noteRise + 0.45f) % 1f) * 24.dp.toPx()
                            alpha = (1f - ((noteRise + 0.45f) % 1f)).coerceIn(0f, 1f)
                        },
                )
            }
        }

        // the bottom of the art melts into the page under the closing line
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(layout.fadeHeight)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.55f to WelcomeColors.Page.copy(alpha = 0.86f),
                        1f to WelcomeColors.Page,
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .padding(start = layout.titleStart, top = layout.titleTop)
                .graphicsLayer {
                    alpha = enter.value * (1f - leave)
                    translationY = (1f - enter.value) * 18.dp.toPx()
                },
        ) {
            Text(
                text = stringResource(R.string.welcome_to),
                color = Color(0xFFA7A7A7),
                fontSize = (26f * u).sp,
                lineHeight = (30f * u).sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = OnbTitleTracking,
            )
            Text(
                text = stringResource(R.string.app_name),
                color = Color.White,
                fontSize = (58f * u).sp,
                lineHeight = (60f * u).sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = OnbTitleTracking,
            )
        }

        val overlayState = com.swara.music.ui.component.LocalZoomOutOverlayState.current
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = layout.titleStart, end = 24.dp, bottom = 30.dp)
                .graphicsLayer { alpha = enter.value * (1f - leave) },
        ) {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 18.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .border(1.dp, Color.White.copy(alpha = if (glassActive) 0.18f else 0.10f), androidx.compose.foundation.shape.CircleShape)
                        .clickable { overlayState.showCreatorProfileSheet() },
                ) {
                    if (glassActive) {
                        GlassPillBackground(
                            state = welcomeGlass,
                            blurRadius = { 22f },
                            tint = Color.White.copy(alpha = 0.12f),
                            foundationColor = Color(0xFF14141A).copy(alpha = 0.45f),
                            tileMode = android.graphics.Shader.TileMode.CLAMP,
                            bleed = true,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .then(if (!glassActive) Modifier.background(Color.White.copy(alpha = 0.12f)) else Modifier)
                            .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                    ) {
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(R.drawable.creator_teves),
                            contentDescription = "Xelvyn",
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape),
                        )
                        Text(
                            text = "Xelvyn (@xel_vyn)",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .border(1.dp, Color.White.copy(alpha = if (glassActive) 0.18f else 0.10f), androidx.compose.foundation.shape.CircleShape)
                        .clickable { overlayState.showDonateSheet() },
                ) {
                    if (glassActive) {
                        GlassPillBackground(
                            state = welcomeGlass,
                            blurRadius = { 22f },
                            tint = Color.White.copy(alpha = 0.12f),
                            foundationColor = Color(0xFF14141A).copy(alpha = 0.45f),
                            tileMode = android.graphics.Shader.TileMode.CLAMP,
                            bleed = true,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .then(if (!glassActive) Modifier.background(Color.White.copy(alpha = 0.12f)) else Modifier)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Donasi QRIS",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.welcome_lets_listen),
                color = Color(0xFFD0D0D0),
                fontSize = (23f * u).sp,
                lineHeight = (27f * u).sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = OnbTitleTracking,
            )
            Text(
                text = stringResource(R.string.welcome_tap_anywhere),
                color = Color(0xFF8C8C8C),
                fontSize = (14f * u).sp,
                lineHeight = (18f * u).sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

// the page's one clock: each frame it moves the girl, then the rings and words read the same time
private class WelcomeClock {
    val seconds = mutableFloatStateOf(0f)
    val girl = GirlMotion()
    var running by mutableStateOf(false)
        private set

    suspend fun run() {
        running = true
        try {
            var last = -1L
            var t = seconds.floatValue
            while (true) {
                withFrameNanos { now ->
                    // a stall only counts as a short step, so nothing leaps forward after a hitch
                    if (last >= 0L) t += ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                    last = now
                    girl.update(t)
                    seconds.floatValue = t
                }
            }
        } finally {
            running = false
        }
    }
}

// runs only while someone can see it: not under the player, not in the background, not with animations off
@Composable
private fun rememberWelcomeClock(): WelcomeClock {
    val clock = remember { WelcomeClock() }
    val obscured = LocalAppContentObscured.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(clock, obscured, lifecycle) {
        combine(snapshotFlow { !obscured.value && AppMotion.enabled }, lifecycle.currentStateFlow) { free, state ->
            free && state.isAtLeast(Lifecycle.State.STARTED)
        }
            .distinctUntilChanged()
            .collectLatest { visible -> if (visible) clock.run() }
    }
    // android 15+ drops draw-only animation to 60hz unless something asks, and this should glide at 120
    HighRefreshWhile { clock.running }
    return clock
}

// where everything sits, from one size unit so a tablet gets the same picture scaled up
private class WelcomeLayout(
    val unit: Float,
    val titleStart: Dp,
    val titleTop: Dp,
    val girlLeft: Dp,
    val girlTop: Dp,
    val girlWidth: Dp,
    val girlHeight: Dp,
    val wordsSize: Dp,
    val wordsTop: Dp,
    val dots: Dp,
    val fadeHeight: Dp,
)

// tall windows get the phone design; wide ones (tablets, foldables, landscape) put the girl on the right
private fun welcomeLayout(width: Dp, height: Dp): WelcomeLayout {
    val w = width.value
    val h = height.value
    val shape = GirlArt.FrameWidth / GirlArt.FrameHeight
    if (w / h < 0.9f) {
        val u = min(w / 393f, h / 820f).coerceIn(0.8f, 1.9f)
        val titleTop = max(64f, 76f * u)
        // big like a wallpaper: she spans the width and is cropped at the hips, under the title
        val girlTop = max(titleTop + 98f * u, h * 0.25f)
        val girlHeight = min(w * 1.08f / shape, (h - girlTop) * 1.12f)
        val girlWidth = girlHeight * shape
        return WelcomeLayout(
            unit = u,
            titleStart = max(24f, 36f * u).dp,
            titleTop = titleTop.dp,
            girlLeft = (w * 0.985f - girlWidth * GirlArt.FingertipsAcross).dp,
            girlTop = girlTop.dp,
            girlWidth = girlWidth.dp,
            girlHeight = girlHeight.dp,
            wordsSize = (128f * u).dp,
            wordsTop = (h * 0.235f).dp,
            dots = (17.5f * u).dp,
            fadeHeight = (h * 0.3f).dp,
        )
    }
    val u = min(w / 900f, h / 520f).coerceIn(0.7f, 1.8f)
    val girlWidth = min(h * 1.16f * shape, w * 0.62f)
    return WelcomeLayout(
        unit = u,
        titleStart = (48f * u).dp,
        titleTop = max(56f, h * 0.16f).dp,
        girlLeft = (w * 0.975f - girlWidth * GirlArt.FingertipsAcross).coerceAtLeast(w * 0.4f).dp,
        girlTop = max(8f, h * 0.02f).dp,
        girlWidth = girlWidth.dp,
        girlHeight = (girlWidth / shape).dp,
        wordsSize = (128f * u).dp,
        wordsTop = (h * 0.06f).dp,
        dots = (17.5f * u).dp,
        fadeHeight = (h * 0.26f).dp,
    )
}
