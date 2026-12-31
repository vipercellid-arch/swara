package com.swara.music.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.lerp
import com.swara.music.LocalGlassState
import com.swara.music.LocalPlayerConnection
import com.swara.music.R
import com.swara.music.extensions.toggleRepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.media3.common.Player
import com.swara.music.ui.screens.Screens
import com.swara.music.ui.utils.stableSystemBars

// where the mini player's pill sits across the screen, and whether the wide bar's one glass already lies under it
@Immutable
class MiniPillFrame(
    val start: Dp,
    val end: Dp,
    // the wide bar draws the glass, the outline and the shadow under the mini player and the tabs alike
    val merged: Boolean,
    // the wide mini player has room for a previous button beside play and next
    val withPrevious: Boolean,
    // how tall the pill is: the phone's 64dp, or the wide bar's, which shrinks on a short screen
    val height: Dp = NavBarHeight,
)

// the phone's mini player: the full width less 24dp each side, in its own glass
val PhoneMiniPill = MiniPillFrame(start = 18.dp, end = 18.dp, merged = false, withPrevious = true)

val LocalMiniPillFrame = staticCompositionLocalOf { PhoneMiniPill }

// each tab of the wide bar, as wide as the bar is tall, like the concept
private val WideTabWidth = 64.dp

// shuffle and repeat at the pill's right end, a little narrower than a tab so they read as the player's
private val WideExtraWidth = 46.dp
private const val WideExtraCount = 0

// the mini player's share of the wide bar, and the least it can shrink to on a narrow tablet
private val WideMiniWidth = 340.dp
private val WideMiniMinWidth = 240.dp

// the least room left beside the pill on either side
private val WideBarMargin = 24.dp

// the pill sits this far under the top of the bar's row, as on the phone, and the collapsed player lines up with it
val WideBarPillGap = 8.dp

// a screen shorter than this on its side gets a smaller bar, down to WideBarMinScale of it, so the pages keep their room
private val WideBarFullHeightFrom = 480.dp
private const val WideBarMinScale = 0.85f

// the wide bar: one pill centred along the bottom, the mini player on its left, the tabs, then shuffle and repeat
@Immutable
class WideBar(
    val pillStart: Dp,
    val miniWidth: Dp,
    val tabsWidth: Dp,
    // shuffle and repeat after the tabs, there only while something plays
    val extrasWidth: Dp,
    val screenWidth: Dp,
    // where the tabs sit on their own, centred, while nothing is playing
    val tabsAloneStart: Dp,
    // the pill's height and its gap to the top of the row, both shrunk together on a short screen
    val height: Dp,
    val pillGap: Dp,
) {
    // the whole row the bar takes along the bottom: the gap, the pill, and the same gap under it
    val rowHeight: Dp get() = height + pillGap * 2

    val tabsStart: Dp get() = pillStart + miniWidth
    val extrasStart: Dp get() = tabsStart + tabsWidth
    val pillWidth: Dp get() = miniWidth + tabsWidth + extrasWidth

    val miniFrame = MiniPillFrame(
        start = pillStart,
        end = screenWidth - pillStart - miniWidth,
        merged = true,
        withPrevious = true,
        height = height,
    )
}

// the wide bar's places for a screen this wide, kept clear of the side bars and the camera cutout
@Composable
fun rememberWideBar(screenWidth: Dp, screenHeight: Dp, tabCount: Int): WideBar {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val sides = WindowInsets.stableSystemBars.union(WindowInsets.displayCutout)
    val safeStart = with(density) { sides.getLeft(density, direction).toDp() }
    val safeEnd = with(density) { sides.getRight(density, direction).toDp() }
    return remember(screenWidth, screenHeight, tabCount, safeStart, safeEnd) {
        val scale = (screenHeight / WideBarFullHeightFrom).coerceIn(WideBarMinScale, 1f)
        val room = screenWidth - safeStart - safeEnd
        val tabsWidth = WideTabWidth * scale * tabCount + NavRowPadding * 2
        val extrasWidth = 0.dp
        val miniWidth = WideMiniWidth
            .coerceAtMost(room - WideBarMargin * 2 - tabsWidth - extrasWidth)
            .coerceAtLeast(WideMiniMinWidth)
        WideBar(
            pillStart = safeStart + (room - miniWidth - tabsWidth - extrasWidth) / 2,
            miniWidth = miniWidth,
            tabsWidth = tabsWidth,
            extrasWidth = extrasWidth,
            screenWidth = screenWidth,
            tabsAloneStart = safeStart + (room - tabsWidth) / 2,
            height = NavBarHeight * scale,
            pillGap = WideBarPillGap * scale,
        )
    }
}

// the wide bar's one pill of glass, under the mini player and the tabs so the two read as one; with nothing playing it shrinks onto the tabs
@Composable
fun WideBarBackground(
    bar: WideBar,
    withPlayer: () -> Float,
    pureBlack: Boolean,
    modifier: Modifier = Modifier,
) {
    val glassState = LocalGlassState.current ?: remember { GlassState() }
    val accentWash = rememberChromeAccentWash()
    // a look's glass that draws its own edge leaves mochy's hairline and shadow out
    val moduleGlass = rememberChromeModuleGlass()
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .offset { IntOffset(lerp(bar.tabsAloneStart, bar.pillStart, withPlayer()).roundToPx(), bar.pillGap.roundToPx()) }
                // the width is read while laying out, so the shrink onto the tabs never recomposes the bar
                .layout { measurable, _ ->
                    val width = lerp(bar.tabsWidth, bar.pillWidth, withPlayer()).roundToPx()
                    val height = bar.height.roundToPx()
                    val placeable = measurable.measure(Constraints.fixed(width, height))
                    layout(width, height) { placeable.place(0, 0) }
                }
                .then(if (moduleGlass?.shadow == false) Modifier else Modifier.dropShadow(NavBarShape, ChromeShadow))
                .clip(NavBarShape)
                .drawWithContent {
                    drawContent()
                    if (moduleGlass?.outline != false) drawChromeOutline(Offset.Zero, size, cornerRadius = size.height / 2f)
                },
        ) {
            FrostedChromeGlass(
                state = glassState,
                pureBlack = pureBlack,
                accentWash = accentWash,
                modifier = Modifier.fillMaxSize(),
                surface = ChromeSurface.WideBar,
            )
        }
    }
}

// the wide bar's tabs, over its glass at the pill's right end, or centred on their own while nothing is playing
@Composable
fun WideBarTabs(
    bar: WideBar,
    withPlayer: () -> Float,
    navigationItems: List<Screens>,
    // from owningTab: the tab the page on screen belongs to
    selectedTabRoute: String,
    onItemClick: (Screens, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    // a second quick tap on Search: straight into typing
    onSearchDoubleTap: (() -> Unit)? = null,
) {
    val selectedIndex = navigationItems.indexOfFirst { it.route == selectedTabRoute }
    val pill = rememberNavPill(selectedIndex)
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .offset { IntOffset(lerp(bar.tabsAloneStart, bar.tabsStart, withPlayer()).roundToPx(), bar.pillGap.roundToPx()) }
                .width(bar.tabsWidth)
                .height(bar.height)
                .padding(horizontal = NavRowPadding)
                // the wide bar's tabs sit apart from its glass, so mochy draws this pill even when the look's glass draws the nav bar's
                .navHighlight(pill, navigationItems.size)
                .navPillDrag(pill, navigationItems.size, selectedIndex) { index ->
                    navigationItems.getOrNull(index)?.let { onItemClick(it, index == selectedIndex) }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            navigationItems.forEach { screen ->
                NavTab(
                    screen = screen,
                    isSelected = screen.route == selectedTabRoute,
                    onItemClick = onItemClick,
                    onDoubleTap = onSearchDoubleTap.takeIf { screen == Screens.Search },
                )
            }
        }
    }
}

// shuffle and repeat at the pill's right end; they fade in with the player and slide in as the pill grows out of the tabs
@Composable
fun WideBarExtras(
    bar: WideBar,
    withPlayer: () -> Float,
    // with the player away the toggles aren't there at all: faded out they still sat on the last tabs and took their taps
    shown: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!shown) return
    val connection = LocalPlayerConnection.current ?: return
    // the two flows themselves, not the transport state, so a play or pause leaves the toggles alone
    val shuffle by connection.shuffleModeEnabled.collectAsState()
    val repeatMode by connection.repeatMode.collectAsState()
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .offset { IntOffset(lerp(bar.tabsAloneStart + bar.tabsWidth - bar.extrasWidth, bar.extrasStart, withPlayer()).roundToPx(), bar.pillGap.roundToPx()) }
                .width(bar.extrasWidth)
                .height(bar.height)
                .padding(end = NavRowPadding)
                .graphicsLayer { alpha = ((withPlayer() - 0.4f) / 0.6f).coerceIn(0f, 1f) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WideBarToggle(
                icon = R.drawable.shuffle,
                on = shuffle,
                label = stringResource(R.string.shuffle),
                onClick = { connection.player.shuffleModeEnabled = !connection.player.shuffleModeEnabled },
            )
            WideBarToggle(
                icon = if (repeatMode == Player.REPEAT_MODE_ONE) R.drawable.repeat_one else R.drawable.repeat,
                on = repeatMode != Player.REPEAT_MODE_OFF,
                label = stringResource(R.string.repeat),
                onClick = { connection.player.toggleRepeatMode() },
            )
        }
    }
}

// one of the pill's player toggles: bright with a dot under it while on, dim while off
@Composable
private fun RowScope.WideBarToggle(icon: Int, on: Boolean, label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(200), label = "wideBarToggle")
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .pressBounce(interaction, pressedScale = 0.85f)
            .clickable(interactionSource = interaction, indication = RemoteFocus, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier
                .size(21.dp)
                .graphicsLayer { alpha = 0.5f + 0.5f * lit },
        )
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = 15.dp)
                .size(4.dp)
                .graphicsLayer {
                    alpha = lit
                    scaleX = lit
                    scaleY = lit
                }
                .background(Color.White, CircleShape),
        )
    }
}

/**
 * Liquid Glass 3-pill inline capsule shown when scrolling down:
 * [Active Tab Circle]  [Compact Mini Player: cover + title/artist + Play/Pause]  [Search Circle]
 */
@Composable
fun LiquidGlassCollapsedRow(
    activeTabIcon: Int,
    onActiveTabClick: () -> Unit,
    onSearchClick: () -> Unit,
    onOpenPlayer: () -> Unit,
    pureBlack: Boolean,
    modifier: Modifier = Modifier,
) {
    val connection = LocalPlayerConnection.current
    val track = connection?.uiState?.trackInfo?.collectAsState()?.value
    val isPlaying = connection?.isEffectivelyPlaying?.collectAsState(initial = false)?.value == true
    val isLight = com.swara.music.ui.theme.SwaraThemeState.isLight
    val glassState = LocalGlassState.current
    val (liquidGlass) = com.swara.music.utils.rememberPreference(com.swara.music.constants.LiquidGlassKey, defaultValue = false)
    val glassOn = liquidGlass && glassState != null
    val accentWash = rememberChromeAccentWash()
    val pillBg = when {
        glassOn -> Color.Transparent
        pureBlack -> Color(0xFF141416)
        isLight -> Color(0xFFFFFFFF)
        else -> Color(0xFF242426)
    }
    val pillBorder = if (isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = if (glassOn) 0.24f else 0.14f)
    val contentTint = if (isLight) Color(0xFF14181F) else Color.White
    val subTint = if (isLight) Color(0xFF545E6E) else Color.White.copy(alpha = 0.68f)
    val pillShape = androidx.compose.foundation.shape.RoundedCornerShape(50)

    Row(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
    ) {
        // Left: Circular Active Tab Pill (Liquid Glass aware)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .dropShadow(CircleShape, ChromeShadow)
                .clip(CircleShape)
                .background(pillBg)
                .clickable(onClick = onActiveTabClick)
                .drawWithContent {
                    drawContent()
                    drawCircle(
                        color = pillBorder,
                        radius = size.minDimension / 2f - 0.5.dp.toPx(),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                    )
                },
        ) {
            if (glassOn && glassState != null) {
                FrostedChromeGlass(
                    state = glassState,
                    pureBlack = pureBlack,
                    accentWash = accentWash,
                    modifier = Modifier.matchParentSize(),
                )
            }
            Icon(
                painter = painterResource(activeTabIcon),
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier.size(22.dp),
            )
        }

        // Center: Compact Mini Player Pill (Liquid Glass aware)
        Box(
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .dropShadow(pillShape, ChromeShadow)
                .clip(pillShape)
                .background(pillBg)
                .clickable(onClick = onOpenPlayer)
                .drawWithContent {
                    drawContent()
                    drawRoundRect(
                        color = pillBorder,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                    )
                },
        ) {
            if (glassOn && glassState != null) {
                FrostedChromeGlass(
                    state = glassState,
                    pureBlack = pureBlack,
                    accentWash = accentWash,
                    modifier = Modifier.matchParentSize(),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 8.dp, end = 10.dp),
            ) {
                coil3.compose.AsyncImage(
                    model = track?.thumbnailUrl,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .background(contentTint.copy(alpha = 0.08f)),
                )
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    androidx.compose.material3.Text(
                        text = track?.title?.ifBlank { "Swara" } ?: "Swara",
                        color = contentTint,
                        fontSize = 13.5.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    androidx.compose.material3.Text(
                        text = track?.artist?.ifBlank { "Ketuk untuk memutar" } ?: "Ketuk untuk memutar",
                        color = subTint,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable {
                            connection?.player?.let { p ->
                                if (p.isPlaying) p.pause() else p.play()
                            }
                        },
                ) {
                    Icon(
                        painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                        contentDescription = null,
                        tint = contentTint,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Right: Circular Search Pill (Liquid Glass aware)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .dropShadow(CircleShape, ChromeShadow)
                .clip(CircleShape)
                .background(pillBg)
                .clickable(onClick = onSearchClick)
                .drawWithContent {
                    drawContent()
                    drawCircle(
                        color = pillBorder,
                        radius = size.minDimension / 2f - 0.5.dp.toPx(),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                    )
                },
        ) {
            if (glassOn && glassState != null) {
                FrostedChromeGlass(
                    state = glassState,
                    pureBlack = pureBlack,
                    accentWash = accentWash,
                    modifier = Modifier.matchParentSize(),
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_ph_magnifying_glass_regular),
                contentDescription = stringResource(R.string.search),
                tint = contentTint,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}
