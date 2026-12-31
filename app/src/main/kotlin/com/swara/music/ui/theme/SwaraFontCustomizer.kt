package com.swara.music.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.swara.music.LocalDatabase
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.datastore.preferences.core.edit
import com.swara.music.R
import com.swara.music.constants.SwaraGlobalBoldKey
import com.swara.music.constants.SwaraGlobalFontKey
import com.swara.music.constants.SwaraGlobalItalicKey
import com.swara.music.constants.SwaraGlobalLightKey
import com.swara.music.constants.SwaraHeadingBoldKey
import com.swara.music.constants.SwaraHeadingFontKey
import com.swara.music.constants.SwaraHeadingItalicKey
import com.swara.music.constants.SwaraHeadingLightKey
import com.swara.music.constants.SwaraImportedFontNameKey
import com.swara.music.constants.SwaraImportedFontPathKey
import com.swara.music.constants.SwaraSubHeadingBoldKey
import com.swara.music.constants.SwaraSubHeadingFontKey
import com.swara.music.constants.SwaraSubHeadingItalicKey
import com.swara.music.constants.SwaraSubHeadingLightKey
import com.swara.music.ui.component.SwaraSheetSurface
import com.swara.music.ui.component.TopToaster
import com.swara.music.utils.dataStore
import com.swara.music.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipInputStream

const val FONT_SAME_AS_GLOBAL = "SAME_AS_GLOBAL"
const val FONT_INTER = "INTER"
const val FONT_SYSTEM = "SYSTEM"
const val FONT_SERIF = "SERIF"
const val FONT_MONOSPACE = "MONOSPACE"
const val FONT_BBH_BARTLE = "BBH_BARTLE"
const val FONT_IMPORTED = "IMPORTED"

data class SwaraFontOption(
    val id: String,
    val label: String,
    val supportsBold: Boolean,
    val supportsItalic: Boolean,
    val supportsLight: Boolean,
)

private val BuiltInFontOptions = listOf(
    SwaraFontOption(FONT_INTER, "Inter", supportsBold = true, supportsItalic = false, supportsLight = true),
    SwaraFontOption(FONT_SYSTEM, "System", supportsBold = true, supportsItalic = true, supportsLight = true),
    SwaraFontOption(FONT_SERIF, "Serif", supportsBold = true, supportsItalic = true, supportsLight = false),
    SwaraFontOption(FONT_MONOSPACE, "Monospace", supportsBold = false, supportsItalic = false, supportsLight = false),
    SwaraFontOption(FONT_BBH_BARTLE, "BBH Bartle", supportsBold = false, supportsItalic = false, supportsLight = false),
)

data class SwaraRoleFontSpec(
    val fontId: String,
    val bold: Boolean,
    val italic: Boolean,
    val light: Boolean,
)

data class SwaraFontConfig(
    val heading: SwaraRoleFontSpec = SwaraRoleFontSpec(FONT_SAME_AS_GLOBAL, bold = true, italic = false, light = false),
    val subHeading: SwaraRoleFontSpec = SwaraRoleFontSpec(FONT_SAME_AS_GLOBAL, bold = false, italic = false, light = false),
    val global: SwaraRoleFontSpec = SwaraRoleFontSpec(FONT_INTER, bold = false, italic = false, light = false),
    val importedName: String = "",
    val importedPath: String = "",
)

object SwaraImportedFontCache {
    private var cachedPath: String = ""
    private var cachedFamily: FontFamily? = null

    fun resolve(path: String): FontFamily? {
        if (path.isBlank()) return null
        if (path == cachedPath && cachedFamily != null) return cachedFamily
        val file = File(path)
        if (!file.exists() || !file.canRead()) return null
        return runCatching {
            val tf = Typeface.createFromFile(file)
            FontFamily(tf).also {
                cachedPath = path
                cachedFamily = it
            }
        }.getOrNull()
    }
}

fun resolveFontFamily(fontId: String, importedPath: String, fallback: FontFamily = DefaultInterFamily): FontFamily =
    when (fontId) {
        FONT_INTER -> DefaultInterFamily
        FONT_SYSTEM -> FontFamily.Default
        FONT_SERIF -> FontFamily.Serif
        FONT_MONOSPACE -> FontFamily.Monospace
        FONT_BBH_BARTLE -> bbhBartle
        FONT_IMPORTED -> SwaraImportedFontCache.resolve(importedPath) ?: fallback
        else -> fallback
    }

private fun optionFor(fontId: String, importedName: String): SwaraFontOption {
    if (fontId == FONT_IMPORTED) {
        return SwaraFontOption(
            id = FONT_IMPORTED,
            label = importedName.ifBlank { "Custom Font" },
            supportsBold = true,
            supportsItalic = true,
            supportsLight = false,
        )
    }
    return BuiltInFontOptions.firstOrNull { it.id == fontId } ?: BuiltInFontOptions.first()
}

private fun SwaraRoleFontSpec.resolvedWeight(defaultWeight: FontWeight, opt: SwaraFontOption): FontWeight = when {
    bold && opt.supportsBold -> FontWeight.Bold
    light && opt.supportsLight -> FontWeight.Light
    else -> defaultWeight
}

private fun SwaraRoleFontSpec.resolvedStyle(opt: SwaraFontOption): FontStyle =
    if (italic && opt.supportsItalic) FontStyle.Italic else FontStyle.Normal

@Composable
fun rememberSwaraFontConfig(): SwaraFontConfig {
    val (hFont) = rememberPreference(SwaraHeadingFontKey, defaultValue = FONT_SAME_AS_GLOBAL)
    val (hBold) = rememberPreference(SwaraHeadingBoldKey, defaultValue = true)
    val (hItalic) = rememberPreference(SwaraHeadingItalicKey, defaultValue = false)
    val (hLight) = rememberPreference(SwaraHeadingLightKey, defaultValue = false)

    val (sFont) = rememberPreference(SwaraSubHeadingFontKey, defaultValue = FONT_SAME_AS_GLOBAL)
    val (sBold) = rememberPreference(SwaraSubHeadingBoldKey, defaultValue = false)
    val (sItalic) = rememberPreference(SwaraSubHeadingItalicKey, defaultValue = false)
    val (sLight) = rememberPreference(SwaraSubHeadingLightKey, defaultValue = false)

    val (gFont) = rememberPreference(SwaraGlobalFontKey, defaultValue = FONT_INTER)
    val (gBold) = rememberPreference(SwaraGlobalBoldKey, defaultValue = false)
    val (gItalic) = rememberPreference(SwaraGlobalItalicKey, defaultValue = false)
    val (gLight) = rememberPreference(SwaraGlobalLightKey, defaultValue = false)

    val (impName) = rememberPreference(SwaraImportedFontNameKey, defaultValue = "")
    val (impPath) = rememberPreference(SwaraImportedFontPathKey, defaultValue = "")

    return remember(hFont, hBold, hItalic, hLight, sFont, sBold, sItalic, sLight, gFont, gBold, gItalic, gLight, impName, impPath) {
        SwaraFontConfig(
            heading = SwaraRoleFontSpec(hFont, hBold, hItalic, hLight),
            subHeading = SwaraRoleFontSpec(sFont, sBold, sItalic, sLight),
            global = SwaraRoleFontSpec(gFont, gBold, gItalic, gLight),
            importedName = impName,
            importedPath = impPath,
        )
    }
}

fun buildSwaraTypography(config: SwaraFontConfig): Typography {
    val globalFamily = resolveFontFamily(config.global.fontId, config.importedPath)
    val globalOpt = optionFor(config.global.fontId, config.importedName)
    val gWeight = config.global.resolvedWeight(FontWeight.SemiBold, globalOpt)
    val gStyle = config.global.resolvedStyle(globalOpt)

    val headingId = if (config.heading.fontId == FONT_SAME_AS_GLOBAL) config.global.fontId else config.heading.fontId
    val headingFamily = resolveFontFamily(headingId, config.importedPath, globalFamily)
    val headingOpt = optionFor(headingId, config.importedName)
    val hWeight = config.heading.resolvedWeight(FontWeight.Bold, headingOpt)
    val hStyle = config.heading.resolvedStyle(headingOpt)

    val subId = if (config.subHeading.fontId == FONT_SAME_AS_GLOBAL) config.global.fontId else config.subHeading.fontId
    val subFamily = resolveFontFamily(subId, config.importedPath, globalFamily)
    val subOpt = optionFor(subId, config.importedName)
    val sWeight = config.subHeading.resolvedWeight(FontWeight.SemiBold, subOpt)
    val sStyle = config.subHeading.resolvedStyle(subOpt)

    val ls = (-0.04).em
    return Typography(
        displayLarge = TextStyle(fontFamily = headingFamily, fontWeight = hWeight, fontStyle = hStyle, fontSize = 57.sp, lineHeight = 64.sp, letterSpacing = ls),
        displayMedium = TextStyle(fontFamily = headingFamily, fontWeight = hWeight, fontStyle = hStyle, fontSize = 45.sp, lineHeight = 52.sp, letterSpacing = ls),
        displaySmall = TextStyle(fontFamily = headingFamily, fontWeight = hWeight, fontStyle = hStyle, fontSize = 36.sp, lineHeight = 44.sp, letterSpacing = ls),
        headlineLarge = TextStyle(fontFamily = headingFamily, fontWeight = hWeight, fontStyle = hStyle, fontSize = 32.sp, lineHeight = 40.sp, letterSpacing = ls),
        headlineMedium = TextStyle(fontFamily = headingFamily, fontWeight = hWeight, fontStyle = hStyle, fontSize = 28.sp, lineHeight = 36.sp, letterSpacing = ls),
        headlineSmall = TextStyle(fontFamily = headingFamily, fontWeight = hWeight, fontStyle = hStyle, fontSize = 24.sp, lineHeight = 32.sp, letterSpacing = ls),
        titleLarge = TextStyle(fontFamily = subFamily, fontWeight = sWeight, fontStyle = sStyle, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = ls),
        titleMedium = TextStyle(fontFamily = subFamily, fontWeight = sWeight, fontStyle = sStyle, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = ls),
        titleSmall = TextStyle(fontFamily = subFamily, fontWeight = sWeight, fontStyle = sStyle, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = ls),
        bodyLarge = TextStyle(fontFamily = globalFamily, fontWeight = gWeight, fontStyle = gStyle, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = ls),
        bodyMedium = TextStyle(fontFamily = globalFamily, fontWeight = gWeight, fontStyle = gStyle, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = ls),
        bodySmall = TextStyle(fontFamily = globalFamily, fontWeight = gWeight, fontStyle = gStyle, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = ls),
        labelLarge = TextStyle(fontFamily = globalFamily, fontWeight = gWeight, fontStyle = gStyle, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = ls),
        labelMedium = TextStyle(fontFamily = globalFamily, fontWeight = gWeight, fontStyle = gStyle, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = ls),
        labelSmall = TextStyle(fontFamily = globalFamily, fontWeight = gWeight, fontStyle = gStyle, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = ls),
    )
}

/**
 * Sleek "Open font customizer" card shown in Settings -> Customisation right below App Icon.
 */
@Composable
fun SwaraFontCustomizerCard() {
    val config = rememberSwaraFontConfig()
    var showDialog by remember { mutableStateOf(false) }

    val activeGlobalLabel = optionFor(config.global.fontId, config.importedName).label
    val hasCustomRoles = config.heading.fontId != FONT_SAME_AS_GLOBAL || config.subHeading.fontId != FONT_SAME_AS_GLOBAL
    val roleSuffix = stringResource(if (hasCustomRoles) R.string.swara_font_custom_roles else R.string.swara_font_default_roles)
    val previewFamily = resolveFontFamily(config.global.fontId, config.importedPath)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(rememberSwaraPalette().card)
            .border(1.dp, rememberSwaraPalette().cardBorder, RoundedCornerShape(22.dp))
            .clickable { showDialog = true }
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Text(
            text = "Aa",
            fontFamily = previewFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            color = rememberSwaraPalette().textPrimary,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.swara_font_open_customizer),
                fontFamily = previewFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.5.sp,
                color = rememberSwaraPalette().textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "$activeGlobalLabel · $roleSuffix",
                fontFamily = previewFamily,
                fontSize = 12.5.sp,
                color = rememberSwaraPalette().textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            painter = painterResource(R.drawable.navigate_next),
            contentDescription = null,
            tint = Color(0xFF9CA3AF),
            modifier = Modifier.size(20.dp),
        )
    }

    if (showDialog) {
        SwaraFontCustomizerDialog(
            config = config,
            onDismiss = { showDialog = false },
        )
    }
}

private enum class FontRoleTarget { HEADING, SUB_HEADING, GLOBAL }

@Composable
private fun SwaraFontCustomizerDialog(
    config: SwaraFontConfig,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickerTarget by remember { mutableStateOf<FontRoleTarget?>(null) }

    val globalFamily = resolveFontFamily(config.global.fontId, config.importedPath)
    val globalOpt = optionFor(config.global.fontId, config.importedName)

    val headingId = if (config.heading.fontId == FONT_SAME_AS_GLOBAL) config.global.fontId else config.heading.fontId
    val headingFamily = resolveFontFamily(headingId, config.importedPath, globalFamily)
    val headingOpt = optionFor(headingId, config.importedName)

    val subId = if (config.subHeading.fontId == FONT_SAME_AS_GLOBAL) config.global.fontId else config.subHeading.fontId
    val subFamily = resolveFontFamily(subId, config.importedPath, globalFamily)
    val subOpt = optionFor(subId, config.importedName)

    val importFailedMsg = stringResource(R.string.swara_font_import_failed)
    val importTooBigMsg = stringResource(R.string.swara_font_import_too_big)
    val importSuccessMsg = stringResource(R.string.swara_font_import_success)

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val target = pickerTarget ?: FontRoleTarget.GLOBAL
        scope.launch {
            val result = importCustomFont(ctx, uri)
            when (result) {
                is ImportFontResult.Success -> {
                    ctx.dataStore.edit { prefs ->
                        prefs[SwaraImportedFontNameKey] = result.displayName
                        prefs[SwaraImportedFontPathKey] = result.savedPath
                        when (target) {
                            FontRoleTarget.HEADING -> prefs[SwaraHeadingFontKey] = FONT_IMPORTED
                            FontRoleTarget.SUB_HEADING -> prefs[SwaraSubHeadingFontKey] = FONT_IMPORTED
                            FontRoleTarget.GLOBAL -> prefs[SwaraGlobalFontKey] = FONT_IMPORTED
                        }
                    }
                    pickerTarget = null
                    TopToaster.show(text = importSuccessMsg, iconRes = R.drawable.ic_mochy_mark)
                }
                ImportFontResult.TooLarge -> TopToaster.show(text = importTooBigMsg, iconRes = R.drawable.ic_mochy_mark)
                ImportFontResult.Invalid -> TopToaster.show(text = importFailedMsg, iconRes = R.drawable.ic_mochy_mark)
            }
        }
    }

    SwaraSheetSurface(
        title = stringResource(R.string.swara_font_open_customizer),
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
                // Live Preview Header (Hello + Recently played + 3 mini album cards)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(rememberSwaraPalette().bg)
                        .border(1.dp, rememberSwaraPalette().cardBorder, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.swara_font_preview_hello),
                        fontFamily = headingFamily,
                        fontWeight = config.heading.resolvedWeight(FontWeight.Bold, headingOpt),
                        fontStyle = config.heading.resolvedStyle(headingOpt),
                        fontSize = 28.sp,
                        color = rememberSwaraPalette().textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.swara_font_preview_recent),
                        fontFamily = subFamily,
                        fontWeight = config.subHeading.resolvedWeight(FontWeight.SemiBold, subOpt),
                        fontStyle = config.subHeading.resolvedStyle(subOpt),
                        fontSize = 14.sp,
                        color = Color(0xFFB4B4BE),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val db = LocalDatabase.current
                        val recentEvents by remember(db) { db.events() }.collectAsState(initial = emptyList())
                        val recentSongs = remember(recentEvents) {
                            recentEvents.map { it.song }.distinctBy { it.id }.take(3)
                        }
                        val samples = listOf(
                            Triple("Midnight Echo", "Swara Sessions", listOf(Color(0xFF283747), Color(0xFF111827))),
                            Triple("Velvet Horizon", "Acoustic Live", listOf(Color(0xFF4A235A), Color(0xFF1C1326))),
                            Triple("Golden Hour", "Indie Chill", listOf(Color(0xFF5D4037), Color(0xFF1F1612))),
                        )
                        for (idx in 0 until 3) {
                            val realSong = recentSongs.getOrNull(idx)
                            val title = realSong?.title ?: samples[idx].first
                            val artist = realSong?.artists?.joinToString(", ") { it.name }?.takeIf { it.isNotBlank() } ?: samples[idx].second
                            val thumb = realSong?.thumbnailUrl
                            val colors = samples[idx].third
                            Column(modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Brush.linearGradient(colors)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (!thumb.isNullOrBlank()) {
                                        AsyncImage(
                                            model = thumb,
                                            contentDescription = title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mochy_mark),
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.8f),
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = title,
                                    fontFamily = globalFamily,
                                    fontWeight = config.global.resolvedWeight(FontWeight.SemiBold, globalOpt),
                                    fontStyle = config.global.resolvedStyle(globalOpt),
                                    fontSize = 11.sp,
                                    color = rememberSwaraPalette().textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = artist,
                                    fontFamily = globalFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontStyle = config.global.resolvedStyle(globalOpt),
                                    fontSize = 9.5.sp,
                                    color = Color(0xFF8E8E98),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Scrollable Role Cards
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FontRoleCard(
                        title = stringResource(R.string.swara_font_role_heading),
                        selectedLabel = if (config.heading.fontId == FONT_SAME_AS_GLOBAL) {
                            "${optionFor(config.global.fontId, config.importedName).label} · Global"
                        } else {
                            optionFor(config.heading.fontId, config.importedName).label
                        },
                        previewFamily = headingFamily,
                        spec = config.heading,
                        option = headingOpt,
                        onOpenPicker = { pickerTarget = FontRoleTarget.HEADING },
                        onReset = {
                            scope.launch {
                                ctx.dataStore.edit {
                                    it[SwaraHeadingFontKey] = FONT_SAME_AS_GLOBAL
                                    it[SwaraHeadingBoldKey] = true
                                    it[SwaraHeadingItalicKey] = false
                                    it[SwaraHeadingLightKey] = false
                                }
                            }
                        },
                        onToggleBold = {
                            scope.launch {
                                ctx.dataStore.edit {
                                    val next = !config.heading.bold
                                    it[SwaraHeadingBoldKey] = next
                                    if (next) it[SwaraHeadingLightKey] = false
                                }
                            }
                        },
                        onToggleItalic = {
                            scope.launch { ctx.dataStore.edit { it[SwaraHeadingItalicKey] = !config.heading.italic } }
                        },
                        onToggleLight = {
                            scope.launch {
                                ctx.dataStore.edit {
                                    val next = !config.heading.light
                                    it[SwaraHeadingLightKey] = next
                                    if (next) it[SwaraHeadingBoldKey] = false
                                }
                            }
                        },
                    )

                    FontRoleCard(
                        title = stringResource(R.string.swara_font_role_subheading),
                        selectedLabel = if (config.subHeading.fontId == FONT_SAME_AS_GLOBAL) {
                            "${optionFor(config.global.fontId, config.importedName).label} · Global"
                        } else {
                            optionFor(config.subHeading.fontId, config.importedName).label
                        },
                        previewFamily = subFamily,
                        spec = config.subHeading,
                        option = subOpt,
                        onOpenPicker = { pickerTarget = FontRoleTarget.SUB_HEADING },
                        onReset = {
                            scope.launch {
                                ctx.dataStore.edit {
                                    it[SwaraSubHeadingFontKey] = FONT_SAME_AS_GLOBAL
                                    it[SwaraSubHeadingBoldKey] = false
                                    it[SwaraSubHeadingItalicKey] = false
                                    it[SwaraSubHeadingLightKey] = false
                                }
                            }
                        },
                        onToggleBold = {
                            scope.launch {
                                ctx.dataStore.edit {
                                    val next = !config.subHeading.bold
                                    it[SwaraSubHeadingBoldKey] = next
                                    if (next) it[SwaraSubHeadingLightKey] = false
                                }
                            }
                        },
                        onToggleItalic = {
                            scope.launch { ctx.dataStore.edit { it[SwaraSubHeadingItalicKey] = !config.subHeading.italic } }
                        },
                        onToggleLight = {
                            scope.launch {
                                ctx.dataStore.edit {
                                    val next = !config.subHeading.light
                                    it[SwaraSubHeadingLightKey] = next
                                    if (next) it[SwaraSubHeadingBoldKey] = false
                                }
                            }
                        },
                    )

                    FontRoleCard(
                        title = stringResource(R.string.swara_font_role_global),
                        selectedLabel = optionFor(config.global.fontId, config.importedName).label,
                        previewFamily = globalFamily,
                        spec = config.global,
                        option = globalOpt,
                        onOpenPicker = { pickerTarget = FontRoleTarget.GLOBAL },
                        onReset = {
                            scope.launch {
                                ctx.dataStore.edit {
                                    it[SwaraGlobalFontKey] = FONT_INTER
                                    it[SwaraGlobalBoldKey] = false
                                    it[SwaraGlobalItalicKey] = false
                                    it[SwaraGlobalLightKey] = false
                                }
                            }
                        },
                        onToggleBold = {
                            scope.launch {
                                ctx.dataStore.edit {
                                    val next = !config.global.bold
                                    it[SwaraGlobalBoldKey] = next
                                    if (next) it[SwaraGlobalLightKey] = false
                                }
                            }
                        },
                        onToggleItalic = {
                            scope.launch { ctx.dataStore.edit { it[SwaraGlobalItalicKey] = !config.global.italic } }
                        },
                        onToggleLight = {
                            scope.launch {
                                ctx.dataStore.edit {
                                    val next = !config.global.light
                                    it[SwaraGlobalLightKey] = next
                                    if (next) it[SwaraGlobalBoldKey] = false
                                }
                            }
                        },
                    )
                }

                // Done button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(rememberSwaraPalette().accentBg)
                        .clickable(onClick = onDismiss),
                ) {
                    Text(
                        text = stringResource(R.string.swara_font_done),
                        color = rememberSwaraPalette().accentText,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

    // Nested Font Picker Sheet
    pickerTarget?.let { target ->
        val currentId = when (target) {
            FontRoleTarget.HEADING -> config.heading.fontId
            FontRoleTarget.SUB_HEADING -> config.subHeading.fontId
            FontRoleTarget.GLOBAL -> config.global.fontId
        }
        val titleRes = when (target) {
            FontRoleTarget.HEADING -> R.string.swara_font_pick_heading
            FontRoleTarget.SUB_HEADING -> R.string.swara_font_pick_subheading
            FontRoleTarget.GLOBAL -> R.string.swara_font_pick_global
        }
        SwaraFontPickerDialog(
            title = stringResource(titleRes),
            allowSameAsGlobal = target != FontRoleTarget.GLOBAL,
            globalLabel = optionFor(config.global.fontId, config.importedName).label,
            selectedFontId = currentId,
            importedName = config.importedName,
            importedPath = config.importedPath,
            onImportClick = {
                fontPickerLauncher.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream", "*/*"))
            },
            onSelect = { chosenId ->
                scope.launch {
                    ctx.dataStore.edit { prefs ->
                        when (target) {
                            FontRoleTarget.HEADING -> prefs[SwaraHeadingFontKey] = chosenId
                            FontRoleTarget.SUB_HEADING -> prefs[SwaraSubHeadingFontKey] = chosenId
                            FontRoleTarget.GLOBAL -> prefs[SwaraGlobalFontKey] = chosenId
                        }
                    }
                    pickerTarget = null
                }
            },
            onDismiss = { pickerTarget = null },
        )
    }
}

@Composable
private fun FontRoleCard(
    title: String,
    selectedLabel: String,
    previewFamily: FontFamily,
    spec: SwaraRoleFontSpec,
    option: SwaraFontOption,
    onOpenPicker: () -> Unit,
    onReset: () -> Unit,
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onToggleLight: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(rememberSwaraPalette().card)
            .border(1.dp, rememberSwaraPalette().cardBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = rememberSwaraPalette().textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(rememberSwaraPalette().cardElevated)
                    .clickable(onClick = onReset),
            ) {
                Icon(
                    painter = painterResource(R.drawable.refresh),
                    contentDescription = null,
                    tint = Color(0xFFD4D4DC),
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        // Selector dropdown row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(rememberSwaraPalette().cardElevated)
                .border(1.dp, rememberSwaraPalette().cardBorder, RoundedCornerShape(13.dp))
                .clickable(onClick = onOpenPicker)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = selectedLabel,
                fontFamily = previewFamily,
                color = rememberSwaraPalette().textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painter = painterResource(R.drawable.expand_more),
                contentDescription = null,
                tint = Color(0xFFA1A1AA),
                modifier = Modifier.size(18.dp),
            )
        }

        // B / I / L Style toggle chips (only shown for supported styles)
        if (option.supportsBold || option.supportsItalic || option.supportsLight) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (option.supportsBold) {
                    StyleToggleChip(label = "B", active = spec.bold, bold = true, onClick = onToggleBold)
                }
                if (option.supportsItalic) {
                    StyleToggleChip(label = "I", active = spec.italic, italic = true, onClick = onToggleItalic)
                }
                if (option.supportsLight) {
                    StyleToggleChip(label = "L", active = spec.light, light = true, onClick = onToggleLight)
                }
            }
        }
    }
}

@Composable
private fun StyleToggleChip(
    label: String,
    active: Boolean,
    bold: Boolean = false,
    italic: Boolean = false,
    light: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 38.dp, height = 30.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) rememberSwaraPalette().accentBg else rememberSwaraPalette().cardElevated)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            color = if (active) rememberSwaraPalette().accentText else rememberSwaraPalette().textSecondary,
            fontSize = 13.sp,
            fontWeight = when {
                bold -> FontWeight.ExtraBold
                light -> FontWeight.Light
                else -> FontWeight.SemiBold
            },
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        )
    }
}

@Composable
private fun SwaraFontPickerDialog(
    title: String,
    allowSameAsGlobal: Boolean,
    globalLabel: String,
    selectedFontId: String,
    importedName: String,
    importedPath: String,
    onImportClick: () -> Unit,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = true),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 20.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(rememberSwaraPalette().card)
                    .border(1.dp, rememberSwaraPalette().cardBorder, RoundedCornerShape(24.dp))
                    .clickable(enabled = false) {}
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = title, color = rememberSwaraPalette().textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = stringResource(R.string.swara_font_import_desc),
                    color = rememberSwaraPalette().textSecondary,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(4.dp))

                // Import font row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(rememberSwaraPalette().cardElevated)
                        .border(1.dp, rememberSwaraPalette().cardBorder, RoundedCornerShape(14.dp))
                        .clickable(onClick = onImportClick)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_upload_font),
                        contentDescription = null,
                        tint = rememberSwaraPalette().textPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.swara_font_import_title),
                            color = rememberSwaraPalette().textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.swara_font_import_desc),
                            color = rememberSwaraPalette().textSecondary,
                            fontSize = 11.5.sp,
                        )
                    }
                }

                // Imported font entry if present
                if (importedPath.isNotBlank() && File(importedPath).exists()) {
                    val fam = resolveFontFamily(FONT_IMPORTED, importedPath)
                    FontPickerOptionRow(
                        label = importedName.ifBlank { "Custom Font" },
                        subtitle = stringResource(R.string.swara_font_imported_tag),
                        family = fam,
                        selected = selectedFontId == FONT_IMPORTED,
                        onClick = { onSelect(FONT_IMPORTED) },
                    )
                }

                if (allowSameAsGlobal) {
                    FontPickerOptionRow(
                        label = stringResource(R.string.swara_font_same_as_global),
                        subtitle = globalLabel,
                        family = resolveFontFamily(FONT_INTER, importedPath),
                        selected = selectedFontId == FONT_SAME_AS_GLOBAL,
                        onClick = { onSelect(FONT_SAME_AS_GLOBAL) },
                    )
                }

                BuiltInFontOptions.forEach { opt ->
                    val fam = resolveFontFamily(opt.id, importedPath)
                    val caps = buildList {
                        if (opt.supportsBold) add("Bold")
                        if (opt.supportsItalic) add("Italic")
                        if (opt.supportsLight) add("Light")
                    }.ifEmpty { listOf("Regular") }.joinToString(", ")
                    FontPickerOptionRow(
                        label = opt.label,
                        subtitle = stringResource(R.string.swara_font_builtin_tag, caps),
                        family = fam,
                        selected = selectedFontId == opt.id,
                        onClick = { onSelect(opt.id) },
                    )
                }

                // Swara v2.3.6: Tombol Download Font (.ttf / .otf)
                val dlContext = LocalContext.current
                val dlPal = rememberSwaraPalette()
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(dlPal.cardElevated)
                        .border(1.dp, dlPal.cardBorder, RoundedCornerShape(14.dp))
                        .clickable {
                            runCatching {
                                val intent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://fonts.google.com"),
                                )
                                dlContext.startActivity(intent)
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.download),
                        contentDescription = null,
                        tint = dlPal.textPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Download Font",
                            color = dlPal.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Cari & unduh font .ttf / .otf / .zip gratis dari Google Fonts lalu impor di atas",
                            color = dlPal.textSecondary,
                            fontSize = 11.5.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FontPickerOptionRow(
    label: String,
    subtitle: String,
    family: FontFamily,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) rememberSwaraPalette().cardElevated else rememberSwaraPalette().card)
            .border(1.dp, if (selected) rememberSwaraPalette().textPrimary.copy(alpha = 0.45f) else rememberSwaraPalette().cardBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Text(
            text = "Aa",
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = rememberSwaraPalette().textPrimary,
            modifier = Modifier.width(34.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontFamily = family,
                color = rememberSwaraPalette().textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = rememberSwaraPalette().textSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Icon(
                painter = painterResource(R.drawable.check),
                contentDescription = null,
                tint = rememberSwaraPalette().textPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private sealed interface ImportFontResult {
    data class Success(val displayName: String, val savedPath: String) : ImportFontResult
    data object TooLarge : ImportFontResult
    data object Invalid : ImportFontResult
}

private suspend fun importCustomFont(context: Context, uri: Uri): ImportFontResult = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        var fileName = "CustomFont.ttf"
        var fileSize = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) fileName = c.getString(nameIdx) ?: fileName
                if (sizeIdx >= 0) fileSize = c.getLong(sizeIdx)
            }
        }
        val maxBytes = 25L * 1024L * 1024L
        if (fileSize > maxBytes) return@withContext ImportFontResult.TooLarge
        val lower = fileName.lowercase()
        val isZip = lower.endsWith(".zip") || resolver.getType(uri)?.contains("zip", ignoreCase = true) == true
        if (!isZip && !lower.endsWith(".ttf") && !lower.endsWith(".otf")) {
            return@withContext ImportFontResult.Invalid
        }
        val outDir = File(context.filesDir, "swara_fonts").apply { mkdirs() }
        var total = 0L
        var resolvedName = fileName
        val outFile: File

        if (isZip) {
            // Swara v2.5.0: Auto-extract best .ttf/.otf from Google Fonts / DaFont .zip archives
            val candidates = mutableListOf<Pair<String, ByteArray>>()
            resolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val name = entry.name
                        val base = name.substringAfterLast('/')
                        val lowBase = base.lowercase()
                        if (!entry.isDirectory &&
                            !name.contains("__MACOSX", ignoreCase = true) &&
                            !base.startsWith("._") &&
                            (lowBase.endsWith(".ttf") || lowBase.endsWith(".otf"))
                        ) {
                            val bytes = zis.readBytes()
                            if (bytes.size in 100..(12 * 1024 * 1024)) {
                                candidates += base to bytes
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: return@withContext ImportFontResult.Invalid

            val best = candidates.firstOrNull { it.first.contains("regular", ignoreCase = true) }
                ?: candidates.firstOrNull { !it.first.contains("italic", ignoreCase = true) }
                ?: candidates.firstOrNull()
                ?: return@withContext ImportFontResult.Invalid

            resolvedName = best.first
            val ext = if (best.first.lowercase().endsWith(".otf")) ".otf" else ".ttf"
            outFile = File(outDir, "imported_${System.currentTimeMillis()}$ext")
            outFile.writeBytes(best.second)
            total = best.second.size.toLong()
        } else {
            val ext = if (lower.endsWith(".otf")) ".otf" else ".ttf"
            outFile = File(outDir, "imported_${System.currentTimeMillis()}$ext")
            resolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output ->
                    val buf = ByteArray(16384)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) {
                            outFile.delete()
                            return@withContext ImportFontResult.TooLarge
                        }
                        output.write(buf, 0, read)
                    }
                }
            } ?: return@withContext ImportFontResult.Invalid
        }

        // Verify Android can parse this font file before saving
        val tf = runCatching { Typeface.createFromFile(outFile) }.getOrNull()
        if (tf == null || tf == Typeface.DEFAULT) {
            if (total < 100L) {
                outFile.delete()
                return@withContext ImportFontResult.Invalid
            }
        }
        val cleanName = resolvedName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim().ifBlank { "Custom Font" }
        ImportFontResult.Success(cleanName, outFile.absolutePath)
    }.getOrElse { ImportFontResult.Invalid }
}
