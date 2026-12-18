package com.swara.music.ui.screens.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.swara.music.R
import com.swara.music.constants.AlbumsFromLikedSongsKey
import com.swara.music.constants.DataSaverKey
import com.swara.music.constants.DataSaverMobileOnlyKey
import com.swara.music.constants.HideSettingsDescriptionsKey
import com.swara.music.constants.HideUpdateNoticeKey
import com.swara.music.constants.LarpLevelKey
import com.swara.music.constants.LarpModeKey
import com.swara.music.constants.LocalSongAutoMetadataKey
import com.swara.music.constants.LyricsOrderOverrideKey
import com.swara.music.constants.LyricsProviderOrderKey
import com.swara.music.constants.PreferredLyricsProvider
import com.swara.music.constants.PreferredLyricsProviderKey
import com.swara.music.constants.OfflineModeKey
import com.swara.music.constants.PauseSearchHistoryKey
import com.swara.music.constants.ProxyEnabledKey
import com.swara.music.constants.ProxyUrlKey
import com.swara.music.constants.SYSTEM_DEFAULT
import com.swara.music.constants.YtReportPlaysKey
import com.swara.music.core.updater.saveUpdateNotificationsSetting
import com.swara.music.i18n.AppLanguage
import com.swara.music.i18n.activityOrNull
import com.swara.music.lyrics.LyricsProviderRegistry
import com.swara.music.lyrics.YouTubeCaptionsLyricsProvider
import com.swara.music.ui.component.AppSwitch
import com.swara.music.ui.component.LocalZoomOutOverlayState
import com.swara.music.ui.component.SettingsItem
import com.swara.music.ui.component.SubSettingsScaffold
import com.swara.music.ui.component.SubSettingsSearchBar
import com.swara.music.ui.player.LarpLevel
import com.swara.music.utils.AppProxy
import com.swara.music.utils.rememberEnumPreference
import com.swara.music.utils.rememberPreference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// settings > app behaviour: the app itself, its network and your library; playback and the player's looks have their own pages now
@Composable
fun AppBehaviourSettingsScreen(navController: NavController) {
    var query by remember { mutableStateOf("") }

    SubSettingsScaffold(
        title = stringResource(R.string.settings_app_behaviour),
        onBack = { navController.navigateUp() },
        searchBar = { SubSettingsSearchBar(query = query, onQueryChange = { query = it }) },
    ) {
        // larpaspriority
        SettingsSection(title = null, items = larpItems().matching(query))
        SettingsSection(stringResource(R.string.general_app_settings), generalItems().matching(query))
        SettingsSection(stringResource(R.string.settings_section_network), networkItems(navController).matching(query))
        SettingsSection(stringResource(R.string.settings_section_library_privacy), libraryItems().matching(query))
        SettingsSection(stringResource(R.string.settings_section_lyrics), lyricsItems().matching(query))
        SettingsSection(stringResource(R.string.settings_related), relatedItems(navController).matching(query))
        Spacer(Modifier.height(140.dp))
    }
}

// there's no limit to the larp
@Composable
private fun larpItems(): List<SettingsItem> {
    val (larping, setLarping) = rememberPreference(LarpModeKey, defaultValue = false)
    val (level, setLevel) = rememberEnumPreference(LarpLevelKey, defaultValue = LarpLevel.MAXXING)
    val overlay = LocalZoomOutOverlayState.current
    // the design's plain circle, nothing drawn in it
    val blank = remember { ColorPainter(Color.Transparent) }
    val openSheet = {
        overlay.showLarpSheet(current = level) { picked ->
            setLevel(picked)
            setLarping(true)
        }
    }
    val title = stringResource(R.string.larp_mode)
    return listOf(
        // the row opens the sheet to change level too, the switch only turns it off without asking
        SettingsItem(
            title = { Text(title) },
            highlightKey = "Larp mode",
            searchText = title,
            descriptionText = if (larping) stringResource(level.title) else stringResource(R.string.larp_mode_desc),
            detail = stringResource(R.string.larp_mode_detail),
            icon = blank,
            iconShape = CircleShape,
            onClick = openSheet,
            trailingContent = {
                AppSwitch(checked = larping, onCheckedChange = { on -> if (on) openSheet() else setLarping(false) })
            },
        ),
    )
}

@Composable
private fun generalItems(): List<SettingsItem> {
    val context = LocalContext.current
    val (noticeHidden, onNoticeHidden) = rememberPreference(HideUpdateNoticeKey, defaultValue = false)
    val (hideDescriptions, onHideDescriptions) = rememberPreference(HideSettingsDescriptionsKey, defaultValue = true)
    // the launch check's notification reads its own switch, so it follows this one too
    val setNoticeHidden = { hidden: Boolean ->
        onNoticeHidden(hidden)
        saveUpdateNotificationsSetting(context, !hidden)
    }
    return listOf(
        themeModeItem(),
        uiStyleModeItem(),
        languageItem(),
        switchItem(
            key = "Disable App Updates notice",
            title = stringResource(R.string.settings_updates_notice),
            description = stringResource(R.string.settings_updates_notice_desc),
            icon = painterResource(R.drawable.update),
            checked = noticeHidden,
            onCheckedChange = setNoticeHidden,
        ),
        switchItem(
            key = "Disable description on settings",
            title = stringResource(R.string.settings_hide_descriptions),
            description = stringResource(R.string.settings_hide_descriptions_desc),
            icon = painterResource(R.drawable.info),
            checked = hideDescriptions,
            onCheckedChange = onHideDescriptions,
        ),
    )
}

// the app's own language, apart from the phone's; android 13+ keeps it in the system's per-app setting too
@Composable
private fun languageItem(): SettingsItem {
    val overlay = LocalZoomOutOverlayState.current
    val context = LocalContext.current
    val activity = remember(context) { context.activityOrNull() }
    val language = remember(context) { AppLanguage.selection(context) }
    val languageName = if (language == SYSTEM_DEFAULT) stringResource(R.string.system_default) else appLanguageNativeName(language)
    val failure = stringResource(R.string.app_language_update_failed)
    val scope = rememberCoroutineScope()
    val pick = { tag: String ->
        if (tag != language && activity != null) {
            scope.launch {
                try {
                    AppLanguage.select(activity, tag)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    Toast.makeText(context, failure, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    return SettingsItem(
        title = { Text(stringResource(R.string.app_language)) },
        highlightKey = "App language",
        descriptionText = languageName,
        searchText = stringResource(R.string.app_language),
        icon = painterResource(R.drawable.translate),
        iconShape = CircleShape,
        enabled = activity != null,
        onClick = { overlay.showAppLanguageSheet(selected = language, onSelect = { pick(it) }) },
    )
}

@Composable
private fun networkItems(navController: NavController): List<SettingsItem> {
    val (offlineMode, onOfflineModeChange) = rememberPreference(OfflineModeKey, defaultValue = false)
    val (dataSaver, onDataSaverChange) = rememberPreference(DataSaverKey, defaultValue = false)
    val (dataSaverMobileOnly, onDataSaverMobileOnlyChange) = rememberPreference(DataSaverMobileOnlyKey, defaultValue = true)
    val (proxyOn) = rememberPreference(ProxyEnabledKey, defaultValue = false)
    val (proxyAddress) = rememberPreference(ProxyUrlKey, defaultValue = "")
    return listOf(
        switchItem(
            key = "Offline mode",
            title = stringResource(R.string.settings_offline_mode),
            description = stringResource(R.string.settings_offline_mode_desc),
            icon = painterResource(R.drawable.download),
            checked = offlineMode,
            onCheckedChange = onOfflineModeChange,
        ),
        // lighter streams and still covers, for metered plans; the second switch decides whether wi-fi counts too
        switchItem(
            key = "Data saver",
            title = stringResource(R.string.settings_data_saver),
            description = stringResource(R.string.settings_data_saver_desc),
            detail = stringResource(R.string.settings_data_saver_detail),
            icon = rememberVectorPainter(Icons.Rounded.DataSaverOn),
            checked = dataSaver,
            onCheckedChange = onDataSaverChange,
        ),
        switchItem(
            key = "Data saver only on mobile data",
            title = stringResource(R.string.settings_data_saver_mobile),
            description = stringResource(R.string.settings_data_saver_mobile_desc),
            icon = rememberVectorPainter(Icons.Rounded.SignalCellularAlt),
            checked = dataSaverMobileOnly,
            onCheckedChange = onDataSaverMobileOnlyChange,
            subOptionOf = dataSaver,
        ),
        linkItem(
            key = "Proxy",
            title = stringResource(R.string.proxy),
            description = if (proxyOn && AppProxy.parseAddress(proxyAddress) != null) {
                stringResource(R.string.proxy_status_on, proxyAddress)
            } else {
                stringResource(R.string.proxy_status_off)
            },
            icon = painterResource(R.drawable.wifi_proxy),
            onClick = { navController.navigate(ProxySettingsRoute) },
        ),
    )
}

@Composable
private fun libraryItems(): List<SettingsItem> {
    val (albumsFromLikes, onAlbumsFromLikesChange) = rememberPreference(AlbumsFromLikedSongsKey, defaultValue = false)
    val (autoMetadata, onAutoMetadataChange) = rememberPreference(LocalSongAutoMetadataKey, defaultValue = true)
    val (pauseSearchHistory, onPauseSearchHistoryChange) = rememberPreference(PauseSearchHistoryKey, defaultValue = false)
    val (reportPlays, onReportPlaysChange) = rememberPreference(YtReportPlaysKey, defaultValue = true)
    return listOf(
        switchItem(
            key = "Albums from liked songs",
            title = stringResource(R.string.settings_albums_from_likes),
            description = stringResource(R.string.settings_albums_from_likes_desc),
            detail = stringResource(R.string.settings_albums_from_likes_detail),
            icon = painterResource(R.drawable.album),
            checked = albumsFromLikes,
            onCheckedChange = onAlbumsFromLikesChange,
        ),
        switchItem(
            key = "Local song auto metadata",
            title = stringResource(R.string.settings_local_auto_metadata),
            description = stringResource(R.string.settings_local_auto_metadata_desc),
            icon = painterResource(R.drawable.cached),
            checked = autoMetadata,
            onCheckedChange = onAutoMetadataChange,
        ),
        switchItem(
            key = "Pause search history",
            title = stringResource(R.string.pause_search_history),
            description = stringResource(R.string.settings_pause_search_history_desc),
            icon = painterResource(R.drawable.history),
            checked = pauseSearchHistory,
            onCheckedChange = onPauseSearchHistoryChange,
        ),
        // the same switch as sync's youtube history one, signed out it still counts the play
        switchItem(
            key = "Count plays on YouTube views",
            title = stringResource(R.string.settings_youtube_plays),
            description = stringResource(R.string.settings_youtube_plays_desc),
            detail = stringResource(R.string.settings_youtube_plays_detail),
            icon = painterResource(R.drawable.trending_up),
            checked = reportPlays,
            onCheckedChange = onReportPlaysChange,
        ),
    )
}

// lyrics normally go to whoever has the most features, this lets the user's own provider order decide instead
@Composable
private fun lyricsItems(): List<SettingsItem> {
    val (overridden, setOverridden) = rememberPreference(LyricsOrderOverrideKey, defaultValue = false)
    val (savedOrder, setSavedOrder) = rememberPreference(LyricsProviderOrderKey, defaultValue = "")
    val (preferred) = rememberEnumPreference(PreferredLyricsProviderKey, defaultValue = PreferredLyricsProvider.YOULYPLUS)
    val overlay = LocalZoomOutOverlayState.current
    // auto captions are only asked when nobody else has lyrics, so dragging them anywhere would change nothing
    val order = remember(savedOrder, preferred) {
        LyricsProviderRegistry.effectiveProviderOrder(savedOrder, preferred).filter { it != YouTubeCaptionsLyricsProvider.name }
    }
    val openSheet = {
        overlay.showLyricsProviderSortSheet(order) { sorted ->
            setSavedOrder(LyricsProviderRegistry.serializeProviderOrder(sorted))
            setOverridden(true)
        }
    }
    val title = stringResource(R.string.settings_lyrics_order_override)
    return listOf(
        // like larp mode: the row opens the sheet, turning the switch on asks for an order first, off just stops using it
        SettingsItem(
            title = { Text(title) },
            highlightKey = "Override lyrics sorting",
            searchText = title,
            descriptionText = if (overridden) {
                stringResource(R.string.settings_lyrics_order_override_on, LyricsProviderRegistry.getDisplayName(order.first()))
            } else {
                stringResource(R.string.settings_lyrics_order_override_desc)
            },
            detail = stringResource(R.string.settings_lyrics_order_override_detail),
            icon = rememberVectorPainter(Icons.AutoMirrored.Rounded.Sort),
            iconShape = CircleShape,
            onClick = openSheet,
            trailingContent = {
                AppSwitch(checked = overridden, onCheckedChange = { on -> if (on) openSheet() else setOverridden(false) })
            },
        ),
    )
}

// most of what used to sit here moved to its own page, these keep it a tap away for anyone who still looks here
@Composable
private fun relatedItems(navController: NavController): List<SettingsItem> = listOf(
    linkItem(
        key = "Playback page",
        title = stringResource(R.string.settings_playback_category),
        description = stringResource(R.string.settings_playback_link_desc),
        icon = painterResource(R.drawable.play),
        onClick = { navController.navigate(PlaybackSettingsRoute) },
    ),
    linkItem(
        key = "Now playing page",
        title = stringResource(R.string.settings_now_playing),
        description = stringResource(R.string.settings_now_playing_link_desc),
        icon = painterResource(R.drawable.lyrics),
        onClick = { navController.navigate(NowPlayingSettingsRoute) },
    ),
)


@Composable
private fun themeModeItem(): SettingsItem {
    val overlay = LocalZoomOutOverlayState.current
    val (darkMode, setDarkMode) = rememberEnumPreference(
        com.swara.music.constants.DarkModeKey,
        defaultValue = com.swara.music.ui.screens.DarkMode.ON,
    )
    val (pureBlack, setPureBlack) = rememberPreference(
        com.swara.music.constants.PureBlackKey,
        defaultValue = false,
    )
    val currentLabel = when {
        darkMode == com.swara.music.ui.screens.DarkMode.OFF -> "Mode Terang (Putih)"
        darkMode == com.swara.music.ui.screens.DarkMode.AUTO -> "Ikuti Sistem"
        else -> "Mode Gelap"
    }
    val openSheet = {
        overlay.show(frostedBlur = true, topFade = false) {
            val pal = com.swara.music.ui.theme.rememberSwaraPalette()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Tema Aplikasi",
                    color = pal.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                )
                Text(
                    text = "Pilih tampilan terang, gelap, atau ikuti pengaturan sistem.",
                    color = pal.textSecondary,
                    fontSize = 13.sp,
                )
                val options = listOf(
                    Triple("Ikuti Sistem", "Otomatis mengikuti tema perangkat", "AUTO"),
                    Triple("Mode Terang (Putih)", "Latar putih bersih dengan teks gelap kontras tinggi", "LIGHT"),
                    Triple("Mode Gelap", "Tampilan gelap nyaman di mata", "DARK"),
                )
                val activeKey = when {
                    darkMode == com.swara.music.ui.screens.DarkMode.OFF -> "LIGHT"
                    darkMode == com.swara.music.ui.screens.DarkMode.AUTO -> "AUTO"
                    else -> "DARK"
                }
                options.forEach { (title, desc, key) ->
                    val selected = key == activeKey
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) pal.accentBg else pal.cardElevated)
                            .clickable {
                                when (key) {
                                    "AUTO" -> {
                                        setDarkMode(com.swara.music.ui.screens.DarkMode.AUTO)
                                        setPureBlack(false)
                                    }
                                    "LIGHT" -> {
                                        setDarkMode(com.swara.music.ui.screens.DarkMode.OFF)
                                        setPureBlack(false)
                                    }
                                    "DARK" -> {
                                        setDarkMode(com.swara.music.ui.screens.DarkMode.ON)
                                        setPureBlack(false)
                                    }
                                    "OLED" -> {
                                        setDarkMode(com.swara.music.ui.screens.DarkMode.ON)
                                        setPureBlack(true)
                                    }
                                }
                                overlay.dismiss()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                color = if (selected) pal.accentText else pal.textPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = desc,
                                color = if (selected) pal.accentText.copy(alpha = 0.78f) else pal.textSecondary,
                                fontSize = 12.sp,
                            )
                        }
                        if (selected) {
                            Text(
                                text = "✓",
                                color = pal.accentText,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }
        }
    }
    return SettingsItem(
        title = { Text("Tema Aplikasi") },
        highlightKey = "Tema Aplikasi",
        searchText = "Tema Aplikasi Light Dark Mode Terang Gelap",
        descriptionText = currentLabel,
        icon = painterResource(R.drawable.palette),
        onClick = openSheet,
    )
}

@Composable
private fun uiStyleModeItem(): SettingsItem {
    val overlay = LocalZoomOutOverlayState.current
    val (uiMode, setUiMode) = rememberEnumPreference(
        com.swara.music.constants.UiStyleModeKey,
        defaultValue = com.swara.music.constants.UiStyleMode.BITCHORD_GLASS,
    )
    val currentLabel = if (uiMode == com.swara.music.constants.UiStyleMode.BITCHORD_GLASS) {
        "BitChord Glass (Utama)"
    } else {
        "Swara Klasik"
    }
    val openSheet = {
        overlay.show(frostedBlur = true, topFade = false) {
            val pal = com.swara.music.ui.theme.rememberSwaraPalette()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Text(
                    text = "Gaya UI Utama",
                    color = pal.textPrimary,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    fontSize = 18.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Pilih tampilan kaca buram ala BitChord atau gaya klasik Swara.",
                    color = pal.textSecondary,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(14.dp))
                listOf(
                    Triple(
                        com.swara.music.constants.UiStyleMode.BITCHORD_GLASS,
                        "BitChord Glass",
                        "Tampilan frosted glass buram & elegan ala Apple Music / BitChord (menggantikan gaya lama).",
                    ),
                    Triple(
                        com.swara.music.constants.UiStyleMode.SWARA,
                        "Swara Klasik",
                        "Tampilan gelap OLED datar dan ringan untuk hemat baterai.",
                    ),
                ).forEach { (mode, label, desc) ->
                    val selected = uiMode == mode
                    Row(
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                            .background(if (selected) pal.accentBg else pal.cardElevated)
                            .clickable {
                                setUiMode(mode)
                                overlay.dismiss()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                color = if (selected) pal.accentText else pal.textPrimary,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                fontSize = 15.sp,
                            )
                            Text(
                                text = desc,
                                color = pal.textSecondary,
                                fontSize = 12.sp,
                            )
                        }
                        if (selected) {
                            Text("✓", color = pal.accentText, fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
    return SettingsItem(
        title = { Text("Gaya UI Utama") },
        highlightKey = "Gaya UI Utama",
        searchText = "gaya ui utama bitchord glass frosted klasik tema",
        descriptionText = currentLabel,
        icon = painterResource(R.drawable.settings),
        onClick = openSheet,
    )
}
