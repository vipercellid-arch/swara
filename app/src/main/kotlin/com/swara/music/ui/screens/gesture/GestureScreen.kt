// GestureScreen.kt

package com.swara.music.ui.screens.gesture

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PhoneAndroid

import com.swara.music.ui.component.swaraScreenBackground

import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.swara.music.LocalPlayerAwareWindowInsets
import com.swara.music.LocalPlayerConnection
import com.swara.music.R
import com.swara.music.constants.HomeStyle
import com.swara.music.constants.HomeStyleKey
import com.swara.music.constants.PlayerStyle
import com.swara.music.constants.PlayerStyleKey
import com.swara.music.constants.PlaylistStyle
import com.swara.music.constants.PlaylistStyleKey
import com.swara.music.constants.SwipeLeftActionKey
import com.swara.music.constants.SwipeRightActionKey
import com.swara.music.constants.ThumbnailCornerRadiusKey
import com.swara.music.ui.component.DefaultSwipeLeft
import com.swara.music.ui.component.DefaultSwipeRight
import com.swara.music.ui.component.HomeCardCornerRadius
import com.swara.music.ui.component.LocalMenuState
import com.swara.music.ui.component.LocalPlayerBottomSheetState
import com.swara.music.ui.component.SheetIcon
import com.swara.music.ui.component.SheetOptionRow
import com.swara.music.ui.component.SongSwipeAction
import com.swara.music.ui.component.bleedHorizontally
import com.swara.music.ui.screens.audiolab.LabBackButton
import com.swara.music.ui.screens.audiolab.LabCard
import com.swara.music.ui.screens.audiolab.LabColors
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.constants.PlayerSwipeDownAnywhereKey
import com.swara.music.constants.PlayerSwipeUpFollowsKey
import com.swara.music.ui.screens.audiolab.LabToggleRow
import com.swara.music.utils.rememberEnumPreference
import com.swara.music.utils.rememberPreference
import com.swara.music.ui.utils.stableStatusBars
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import com.swara.music.ui.component.LocalSettingsScroll
import com.swara.music.ui.component.SettingsHighlight
import com.swara.music.ui.component.SettingsPlacement
import com.swara.music.ui.component.SettingsScroll
import com.swara.music.ui.component.reveal
import com.swara.music.ui.component.SubSettingsSearchBar
import com.swara.music.ui.screens.settings.BottomBarHighlightKey
import com.swara.music.ui.screens.settings.TopBarHighlightKey
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter

private val CardPadding = 20.dp

// past this the page stops widening, so a tablet reads like a wide phone; landscape spreads into two columns
private val PageMaxWidth = 680.dp
private val LandscapePageMaxWidth = 1080.dp

private val PageTitleStyle = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 34.sp,
    lineHeight = 38.sp,
    letterSpacing = (-0.04).em,
)

@Composable
fun GestureScreen(navController: NavController) = CustomisationScreen(navController)

// the customize page's parts in order, with what a search or a settings result can find each one by
private enum class CustomiseSection(@StringRes val titleRes: Int, val keys: List<String>, val words: String) {
    PERFORMANCE(R.string.swara_performance_title, listOf("Performa", "Anti Panas", "Otomatis", "Maksimal"), "performa performance auto otomatis eco anti panas thermal maksimal max haptics"),
    ICONS(R.string.app_icon_title, listOf("Ikon aplikasi", "Ubah ikon", "App icon"), "ikon icon app icon launcher ubah ganti warna logo anime outline"),
    FONT(R.string.swara_font_open_customizer, listOf("Font", "Kustomisasi font", "Open font customizer"), "font typography huruf gaya tulisan heading global import ttf otf"),
    ROUNDING(R.string.customise_cover_rounding, listOf("Cover rounding"), "cover rounding corner radius square rounded art"),
    PLAYLIST(R.string.customise_playlist_styles, listOf("Playlist styles"), "playlist styles flow classic minimal header"),
    PLAYER(R.string.customise_player_styles, listOf("Player styles"), "player styles flagship turntable ipod poster timeline lyrics editor customize"),
    HOME(R.string.customise_home_styles, listOf("Home styles"), "home styles mochyy listen now hop in hero"),
    BLUR(R.string.appearance_blur, listOf("Efek Kaca", "Glass Effects", "Liquid Glass", "Buram", "Blur", "Progressive blur", "Blur quality", "Blur strength"), "blur glass frosted progressive flat quality low high strength px"),
    ANIMATION(R.string.appearance_animation, listOf("Animation", "Animation speed"), "animation speed motion transitions off faster slower"),
    LYRICS(R.string.appearance_lyrics_animation, listOf("Lyrics animation"), "lyrics animation style 1 2 boring plain shader glow wave"),
    TOP_BAR(R.string.customise_top_bar, listOf(TopBarHighlightKey), "top bar status bar player clock battery icons hide"),
    BOTTOM_BAR(R.string.customise_bottom_bar, listOf(BottomBarHighlightKey), "bottom bar navigation bar nav buttons gesture handle back home recents player hide"),
    GESTURE(R.string.customise_gesture, listOf("Gesture", "Swipe right", "Swipe left", "Swipe down anywhere to close"), "gesture swipe left right slide songs player close down");

    // launcher icons only switch on android 8+, where launchers draw adaptive icons
    val available: Boolean get() = true

    // every word typed has to show up in the section's english words, its names, or its title in the app's language
    fun matches(query: String, shownTitle: String): Boolean {
        val words = query.trim().lowercase().split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return true
        val haystack = (this.words + " " + keys.joinToString(" ") + " " + shownTitle).lowercase()
        return words.all { it in haystack }
    }
}

// settings > customisation: adapts cleanly into a two-column layout with safe cutout insets in landscape
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomisationScreen(navController: NavController) {
    var query by remember { mutableStateOf("") }
    val statusTop = WindowInsets.stableStatusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
    val direction = LocalLayoutDirection.current
    val sideInsets = WindowInsets.navigationBarsIgnoringVisibility.union(WindowInsets.displayCutout).asPaddingValues()
    val startInset = sideInsets.calculateStartPadding(direction)
    val endInset = sideInsets.calculateEndPadding(direction)
    val titles = CustomiseSection.entries.associateWith { stringResource(it.titleRes) }
    val shown = CustomiseSection.entries.filter { it != CustomiseSection.BLUR && it.available && it.matches(query, titles.getValue(it)) }
    val scroll = rememberScrollState()
    val settingsScroll = remember(scroll, statusTop) { SettingsScroll(scroll, statusTop + 16.dp) }

    CompositionLocalProvider(LocalSettingsScroll provides settingsScroll) {
        BoxWithConstraints(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .swaraScreenBackground(showGlow = true, showDots = true)
                .verticalScroll(scroll),
        ) {
            val landscape = maxWidth > maxHeight && maxWidth >= 600.dp
            Column(
                modifier = Modifier
                    .widthIn(max = if (landscape) LandscapePageMaxWidth else PageMaxWidth)
                    .fillMaxWidth()
                    .padding(
                        start = startInset + CustomisePageMargin,
                        end = endInset + CustomisePageMargin,
                        top = statusTop + if (landscape) 12.dp else 18.dp,
                        bottom = bottomInset + 32.dp,
                    ),
            ) {
                if (landscape) {
                    // compact top bar in landscape so the search box sits beside the title instead of eating vertical space
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        LabBackButton(onBack = { navController.navigateUp() })
                        Text(
                            text = stringResource(R.string.customise_title),
                            style = PageTitleStyle.copy(fontSize = 26.sp, lineHeight = 30.sp),
                            color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF11161E) else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.widthIn(max = 320.dp).fillMaxWidth()) {
                            SubSettingsSearchBar(query = query, onQueryChange = { query = it })
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                } else {
                    LabBackButton(onBack = { navController.navigateUp() })
                    Spacer(Modifier.height(14.dp))
                    Text(text = stringResource(R.string.customise_title), style = PageTitleStyle, color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF11161E) else Color.White)
                    Spacer(Modifier.height(16.dp))
                    SubSettingsSearchBar(query = query, onQueryChange = { query = it })
                    Spacer(Modifier.height(18.dp))
                }

                SwaraThemeModeCard()
                Spacer(Modifier.height(14.dp))
                com.swara.music.ui.screens.settings.SwaraGlassAndGlowCard()
                Spacer(Modifier.height(14.dp))
                if (shown.isEmpty()) {
                    Text(
                        text = stringResource(R.string.customise_nothing_matches, query),
                        fontFamily = InterFontFamily,
                        fontSize = 15.sp,
                        color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF475569) else Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                    )
                } else if (landscape && shown.size > 1) {
                    // two balanced columns in landscape so cards use the wide screen cleanly without crowding
                    val left = shown.filterIndexed { index, _ -> index % 2 == 0 }
                    val right = shown.filterIndexed { index, _ -> index % 2 == 1 }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.weight(1f)) {
                            left.forEachIndexed { index, section ->
                                if (index > 0) SectionRule()
                                Box(Modifier.highlightTarget(section.keys)) {
                                    CustomiseSectionContent(section, bleedPager = false)
                                }
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            right.forEachIndexed { index, section ->
                                if (index > 0) SectionRule()
                                Box(Modifier.highlightTarget(section.keys)) {
                                    CustomiseSectionContent(section, bleedPager = false)
                                }
                            }
                        }
                    }
                } else {
                    shown.forEachIndexed { index, section ->
                        if (index > 0) SectionRule()
                        Box(Modifier.highlightTarget(section.keys)) {
                            CustomiseSectionContent(section, bleedPager = !landscape)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomiseSectionContent(section: CustomiseSection, bleedPager: Boolean = true) {
    val pagerBleed = if (bleedPager) Modifier.bleedHorizontally(CustomisePageMargin) else Modifier
    when (section) {
        CustomiseSection.PERFORMANCE -> SwaraPerformanceSection()
        CustomiseSection.ICONS -> IconsSection()
        CustomiseSection.FONT -> com.swara.music.ui.theme.SwaraFontCustomizerCard()
        CustomiseSection.ROUNDING -> {
            val (coverRadiusPx, onCoverRadiusChange) = rememberPreference(ThumbnailCornerRadiusKey, defaultValue = DefaultCoverRadius)
            CoverRoundingSection(
                radiusPx = coverRadiusPx,
                onRadiusChange = { next ->
                    onCoverRadiusChange(next)
                    HomeCardCornerRadius = next.dp
                },
            )
        }
        CustomiseSection.PLAYLIST -> {
            val (coverRadiusPx) = rememberPreference(ThumbnailCornerRadiusKey, defaultValue = 25f)
            val (playlistStyle, onPlaylistStyleChange) = rememberEnumPreference(PlaylistStyleKey, defaultValue = PlaylistStyle.CANVAS)
            StylePagerSection(
                category = stringResource(R.string.customise_playlist_styles),
                styles = PlaylistStyle.entries,
                selected = playlistStyle,
                nameOf = { it.displayName },
                onSelect = onPlaylistStyleChange,
                modifier = pagerBleed,
            ) { PlaylistStylePreview(style = it, coverRadius = coverRadiusPx.dp) }
        }
        CustomiseSection.PLAYER -> PlayerSection()
        CustomiseSection.HOME -> {
            val (coverRadiusPx) = rememberPreference(ThumbnailCornerRadiusKey, defaultValue = 25f)
            val (homeStyle, onHomeStyleChange) = rememberEnumPreference(HomeStyleKey, defaultValue = HomeStyle.BENTO)
            StylePagerSection(
                category = stringResource(R.string.customise_home_styles),
                styles = HomeStyle.entries,
                selected = homeStyle,
                nameOf = { it.displayName },
                onSelect = onHomeStyleChange,
                modifier = pagerBleed,
            ) { HomeStylePreview(style = it, coverRadius = coverRadiusPx.dp) }
        }
        CustomiseSection.BLUR -> BlurSection()
        CustomiseSection.ANIMATION -> AnimationSection()
        CustomiseSection.LYRICS -> LyricsStyleSection(modifier = pagerBleed)
        CustomiseSection.TOP_BAR -> TopBarSection()
        CustomiseSection.BOTTOM_BAR -> BottomBarSection()
        CustomiseSection.GESTURE -> GestureSection()
    }
}

// the player has its own editor (covering both portrait and landscape cover styles), so this card opens it directly
@Composable
private fun PlayerSection() {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current
    val playerSheetState = LocalPlayerBottomSheetState.current
    val playerStyle by rememberEnumPreference(PlayerStyleKey, defaultValue = PlayerStyle.FLAGSHIP)
    val playFirst = stringResource(R.string.customise_play_first)
    PlayerStyleCard(
        selected = playerStyle,
        onOpenEditor = {
            val hasMedia = playerConnection?.player?.currentMediaItem != null
            if (hasMedia) {
                playerSheetState?.expandSoft()
                playerConnection?.requestPlayerStudio()
            } else {
                Toast.makeText(context, playFirst, Toast.LENGTH_SHORT).show()
            }
        },
    )
}

@Composable
private fun GestureSection() {
    val (right, setRight) = rememberEnumPreference(SwipeRightActionKey, defaultValue = DefaultSwipeRight)
    val (left, setLeft) = rememberEnumPreference(SwipeLeftActionKey, defaultValue = DefaultSwipeLeft)
    Column {
        Text(
            text = stringResource(R.string.customise_gesture),
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                letterSpacing = (-0.05).em,
            ),
            color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF11161E) else Color.White,
        )
        Spacer(Modifier.height(14.dp))
        SwipeCard(
            title = stringResource(R.string.customise_swipe_right),
            subtitle = stringResource(R.string.customise_swipe_right_desc),
            toRight = true,
            action = right,
            onPick = setRight,
        )
        Spacer(Modifier.height(14.dp))
        SwipeCard(
            title = stringResource(R.string.customise_swipe_left),
            subtitle = stringResource(R.string.customise_swipe_left_desc),
            toRight = false,
            action = left,
            onPick = setLeft,
        )
        Spacer(Modifier.height(14.dp))
        PlayerGestureCard()
    }
}

// a section a search result or a related row points at scrolls into view and its outline flashes once
@Composable
private fun Modifier.highlightTarget(keys: List<String>): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val flash = remember { Animatable(0f) }
    val settingsScroll = LocalSettingsScroll.current
    val density = LocalDensity.current
    val placement = remember { SettingsPlacement() }
    LaunchedEffect(keys) {
        // watched, not keyed on: clearing the request restarted the effect and cut it off before it scrolled
        snapshotFlow { SettingsHighlight.pending }.filter { it in keys }.collect {
            SettingsHighlight.pending = null
            // let the page finish opening first, or it scrolls while still sliding in
            delay(320)
            val target = placement.coords
            if (settingsScroll != null && target != null) settingsScroll.reveal(target, density) else requester.bringIntoView()
            flash.animateTo(1f, tween(220))
            flash.animateTo(0f, tween(900))
        }
    }
    return this
        .bringIntoViewRequester(requester)
        .onPlaced { placement.coords = it }
        .drawWithContent {
            drawContent()
            val a = flash.value
            if (a > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.9f * a),
                    cornerRadius = CornerRadius(22.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
}

@Composable
private fun SectionRule() {
    HorizontalDivider(
        thickness = 1.dp,
        color = Color.White.copy(alpha = 0.1f),
        modifier = Modifier.padding(top = 18.dp, bottom = 20.dp),
    )
}

@Composable
private fun SwipeCard(
    title: String,
    subtitle: String,
    toRight: Boolean,
    action: SongSwipeAction,
    onPick: (SongSwipeAction) -> Unit,
) {
    val sheets = LocalMenuState.current
    LabCard(padding = CardPadding) {
        Text(
            title,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            letterSpacing = (-0.02).em,
            color = LabColors.Primary,
        )
        Text(
            subtitle,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = LabColors.Secondary,
            modifier = Modifier.padding(top = 2.dp),
        )
        Spacer(Modifier.height(20.dp))
        // the demo runs edge to edge, like the mock: the row slides off the card's side
        SwipePreview(action, toRight, Modifier.bleedHorizontally(CardPadding))
        Spacer(Modifier.height(20.dp))
        ActionDropdown(action) {
            sheets.show {
                ActionPicker(selected = action) { picked ->
                    onPick(picked)
                    sheets.dismiss()
                }
            }
        }
    }
}

@Composable
private fun ActionDropdown(action: SongSwipeAction, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(LabColors.Row)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
    ) {
        ActionOptionBadge(action = action)
        Crossfade(targetState = action, animationSpec = tween(180), modifier = Modifier.weight(1f), label = "swipeAction") { shown ->
            Text(
                stringResource(shown.title),
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                letterSpacing = (-0.01).em,
                color = LabColors.Primary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Icon(
            painter = painterResource(R.drawable.expand_more),
            contentDescription = null,
            tint = LabColors.Secondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ActionPicker(selected: SongSwipeAction, onPick: (SongSwipeAction) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
        SongSwipeAction.entries.forEach { option ->
            SheetOptionRow(
                title = stringResource(option.title),
                onClick = { onPick(option) },
                leading = { ActionOptionBadge(action = option) },
                trailing = {
                    if (option == selected) SheetIcon(R.drawable.check, size = 18.dp)
                },
            )
        }
    }
}

// colored circle badge so each gesture option shows its pill color in the selector and sheet
@Composable
private fun ActionOptionBadge(action: SongSwipeAction) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(action.color.copy(alpha = 0.22f)),
    ) {
        Icon(
            painter = painterResource(action.icon),
            contentDescription = null,
            tint = action.color,
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * The open player's own gestures. Out of the box only its top strip and its cover close it with a
 * swipe down, so a crooked swipe over the controls can't throw it away; this brings back closing
 * it from anywhere for those who'd rather not reach for the top of a tall phone (#121).
 */
@Composable
private fun PlayerGestureCard() {
    val (anywhere, setAnywhere) = rememberPreference(PlayerSwipeDownAnywhereKey, defaultValue = false)
    val (follows, setFollows) = rememberPreference(PlayerSwipeUpFollowsKey, defaultValue = true)
    LabCard(padding = CardPadding) {
        Text(
            stringResource(R.string.customise_player_gestures),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            letterSpacing = (-0.02).em,
            color = LabColors.Primary,
        )
        Text(
            stringResource(R.string.customise_player_gestures_desc),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = LabColors.Secondary,
            modifier = Modifier.padding(top = 2.dp),
        )
        Spacer(Modifier.height(14.dp))
        LabToggleRow(
            title = stringResource(R.string.customise_swipe_down_anywhere),
            subtitle = stringResource(R.string.customise_swipe_down_anywhere_desc),
            checked = anywhere,
            onCheckedChange = setAnywhere,
        )
        LabToggleRow(
            title = stringResource(R.string.customise_swipe_up_follows),
            subtitle = stringResource(R.string.customise_swipe_up_follows_desc),
            checked = follows,
            onCheckedChange = setFollows,
        )
    }
}


@Composable
private fun SwaraPerformanceSection() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var mode by remember { mutableStateOf(com.swara.music.utils.SwaraAppState.getPerformanceMode(context)) }
    val (_, setDisableBlur) = rememberPreference(com.swara.music.constants.DisableBlurKey, defaultValue = true)
    val (_, setElementBlur) = rememberPreference(com.swara.music.constants.ElementBlurKey, defaultValue = true)
    val (musicHaptics, setMusicHaptics) = rememberPreference(com.swara.music.constants.MusicHapticsEnabledKey, defaultValue = false)

    val options = listOf(
        "auto" to "Otomatis",
        "eco" to "Mode Ringan / Anti-Panas",
        "max" to "Performa Maksimal",
    )
    LabCard(padding = CardPadding) {
        Text(
            "Optimasi Perangkat & Suhu",
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            letterSpacing = (-0.02).em,
            color = LabColors.Primary,
        )
        Text(
            "Atur keseimbangan performa grafis dan suhu perangkat secara lokal.",
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = LabColors.Secondary,
            modifier = Modifier.padding(top = 2.dp, bottom = 14.dp),
        )
        val isLight = com.swara.music.ui.theme.SwaraThemeState.isLight
        val pillSelectedBg = if (isLight) Color(0xFF111114) else Color.White
        val pillSelectedFg = if (isLight) Color.White else Color.Black
        val pillUnselectedBg = if (isLight) Color(0xFFECEEF3) else Color(0xFF1A1A20)
        val pillUnselectedFg = if (isLight) Color(0xFF111114) else Color.White
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            options.forEach { (key, title) ->
                val sel = mode == key
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (sel) pillSelectedBg else pillUnselectedBg)
                        .clickable {
                            mode = key
                            com.swara.music.utils.SwaraAppState.setPerformanceMode(context, key)
                            val eco = com.swara.music.utils.SwaraAppState.isEcoModeActive(context)
                            com.swara.music.ui.component.BlurEffectCache.applyPerformanceMode(key, eco)
                            setDisableBlur(key == "eco")
                            setElementBlur(key != "eco")
                            com.swara.music.ui.utils.AppMotion.elementBlur = (key != "eco")
                            com.swara.music.ui.component.TopToaster.show(text = title, iconRes = R.drawable.ic_mochy_mark)
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(title, color = if (sel) pillSelectedFg else pillUnselectedFg, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(4.dp))
            val hasVibrator = remember(context) {
                val vib = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    (context.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                }
                vib?.hasVibrator() == true
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(pillUnselectedBg)
                    .clickable {
                        if (hasVibrator) {
                            setMusicHaptics(!musicHaptics)
                        } else {
                            com.swara.music.ui.component.TopToaster.show(
                                text = "Perangkat ini tidak memiliki motor getar",
                                iconRes = R.drawable.ic_mochy_mark,
                            )
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Music Haptics", color = pillUnselectedFg, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (!hasVibrator) {
                        Text(
                            "Motor getar tidak tersedia di perangkat ini",
                            color = LabColors.Secondary,
                            fontSize = 11.5.sp,
                        )
                    }
                }
                Text(
                    text = if (!hasVibrator) "N/A" else if (musicHaptics) "AKTIF" else "MATI",
                    color = if (hasVibrator && musicHaptics) (if (isLight) Color(0xFF16A34A) else Color(0xFF4ADE80)) else Color(0xFF6B7280),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                )
            }
        }
    }
}


@Composable
private fun SwaraThemeModeCard() {
    val pal = com.swara.music.ui.theme.rememberSwaraPalette()
    val (darkMode, setDarkMode) = rememberEnumPreference(
        com.swara.music.constants.DarkModeKey,
        defaultValue = com.swara.music.ui.screens.DarkMode.ON,
    )
    val (_, setPureBlack) = rememberPreference(
        com.swara.music.constants.PureBlackKey,
        defaultValue = false,
    )
    val options = listOf(
        Triple("Ikuti Sistem", com.swara.music.ui.screens.DarkMode.AUTO, "Otomatis"),
        Triple("Terang", com.swara.music.ui.screens.DarkMode.OFF, "Tonal lembut"),
        Triple("Gelap", com.swara.music.ui.screens.DarkMode.ON, "OLED nyaman"),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(pal.card)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Tema Aplikasi",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = pal.textPrimary,
            )
            Text(
                text = "Tema terang tonal anti-silau atau mode gelap penuh",
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                color = pal.textSecondary,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(pal.cardElevated)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (label, mode, _) ->
                val selected = darkMode == mode
                val icon = when (mode) {
                    com.swara.music.ui.screens.DarkMode.AUTO -> androidx.compose.material.icons.Icons.Rounded.PhoneAndroid
                    com.swara.music.ui.screens.DarkMode.OFF -> androidx.compose.material.icons.Icons.Rounded.LightMode
                    else -> androidx.compose.material.icons.Icons.Rounded.DarkMode
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) pal.accentBg else Color.Transparent)
                        .clickable {
                            setDarkMode(mode)
                            setPureBlack(false)
                        }
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) pal.accentText else pal.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (mode == com.swara.music.ui.screens.DarkMode.AUTO) "Sistem" else label,
                        fontFamily = InterFontFamily,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.5.sp,
                        color = if (selected) pal.accentText else pal.textPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
