// ProfileScreen.kt
//
// The Mochy page. A dark header holds the profile ID card over a dot grid, with a giant MOCHY
// column sliding up the right edge. Pull the header down and it fills the screen, the card flips to
// a scratch-off barcode, and scratching it opens the month's recap (ui/screens/recap) - which hands
// back to this header when it's done. Below: listening time (into Stats), version, settings.

package com.swara.music.ui.screens.settings

import com.swara.music.ui.component.swaraLiquidGlass
import com.swara.music.ui.component.swaraLiquidPress

import androidx.compose.material3.MaterialTheme
import com.swara.music.ui.component.BlurEffectCache
import com.swara.music.ui.component.rememberDeviceTilt
import com.swara.music.ui.screens.profile.showEditProfileSheet
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import com.swara.music.LocalPlayerAwareWindowInsets
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.swara.music.BuildConfig
import com.swara.music.LocalAppContentObscured
import com.swara.music.LocalDatabase
import com.swara.music.R
import com.swara.music.ui.screens.update.showCreatorProfileSheet
import com.swara.music.ui.screens.donate.showDonateSheet
import com.swara.music.constants.InnerTubeCookieKey
import com.swara.music.constants.ProfileCardNumberKey
import com.swara.music.constants.ProfileJoinedEpochDayKey
import com.swara.music.constants.ProfilePicUriKey
import com.swara.music.constants.UsernameKey
import com.swara.music.ui.component.BlurDirection
import com.swara.music.ui.component.GlassState
import com.swara.music.ui.component.HomeContentInset
import com.swara.music.ui.component.LocalZoomOutOverlayState
import com.swara.music.ui.component.OdometerNumber
import com.swara.music.ui.component.ProgressiveGlassBackground
import com.swara.music.ui.component.glassRoot
import com.swara.music.ui.screens.profile.ProfileMorphHost
import com.swara.music.ui.screens.profile.rememberProfileMorphState
import com.swara.music.ui.screens.profile.zoomsAwayFor
import com.swara.music.ui.screens.recap.DateLong
import com.swara.music.ui.screens.recap.Emphasized
import com.swara.music.ui.screens.recap.GiantTextState
import com.swara.music.ui.screens.recap.IdCardBack
import com.swara.music.ui.screens.recap.RecapAnchors
import com.swara.music.ui.screens.recap.RecapAvailability
import com.swara.music.ui.screens.recap.RecapRepository
import com.swara.music.ui.screens.recap.RecapStoryData
import com.swara.music.ui.screens.recap.RecapStoryHost
import com.swara.music.ui.screens.recap.ScanVerdict
import com.swara.music.ui.screens.recap.ScratchState
import com.swara.music.ui.screens.recap.StoryDark
import com.swara.music.ui.screens.recap.easeOutCubic
import com.swara.music.ui.screens.recap.giantText
import com.swara.music.ui.screens.recap.lerpF
import com.swara.music.ui.screens.recap.recapBarcodeCaption
import com.swara.music.ui.screens.recap.recapBarcodePayload
import com.swara.music.ui.screens.recap.recapDots
import com.swara.music.ui.screens.recap.rememberRecapTime
import com.swara.music.core.updater.DiscordUrl
import com.swara.music.ui.screens.settings.devspace.DevAvatar
import com.swara.music.ui.screens.settings.devspace.DevPeople
import com.swara.music.ui.screens.settings.devspace.openDevUrl
import com.swara.music.ui.screens.setup.onboarding.IdCardAspect
import com.swara.music.ui.screens.update.UpdateHeadline
import com.swara.music.ui.screens.update.rememberUpdateState
import com.swara.music.ui.screens.update.showAboutSheet
import com.swara.music.ui.screens.update.showUpdateSheet
import com.swara.music.ui.theme.InterFontFamily
import com.swara.music.ui.utils.stableSystemBars
import com.swara.music.utils.rememberPreference
import com.swara.music.viewmodels.UserProfileViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import com.swara.music.ui.component.RemoteFocus
import com.swara.music.ui.component.rememberResourcePainter

private object MochyGreeting {
    private fun pick() = listOf(
        R.string.profile_greeting_hello_again,
        R.string.profile_greeting_hey,
        R.string.profile_greeting_welcome_back,
        R.string.profile_greeting_good_to_see_you,
    ).random()

    // a string id, so the greeting follows the app language
    private val greetingState = mutableIntStateOf(R.string.profile_greeting_hello_again)
    private var wasBackgrounded = false

    val currentRes: Int get() = greetingState.intValue

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> wasBackgrounded = true
                    Lifecycle.Event.ON_START -> if (wasBackgrounded) {
                        greetingState.intValue = pick()
                        wasBackgrounded = false
                    }
                    else -> Unit
                }
            },
        )
    }
}

/** Where the header is in its pull-down / scratch / recap life. */
private enum class HeaderStage { Collapsed, Pulling, Expanding, Expanded, Scanning, Invalid, Story }

private val PageCard: Color get() = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFFFFFFFF) else Color(0xFF121212)

@Composable
fun ProfileScreen(navController: NavController) {
    val database = LocalDatabase.current
    val zoomOutState = LocalZoomOutOverlayState.current
    val updateState by rememberUpdateState()
    val statusBarTop = WindowInsets.stableSystemBars.asPaddingValues().calculateTopPadding()
    val scrollState = rememberScrollState()
    val isLight = com.swara.music.ui.theme.SwaraThemeState.isLight

    val (localUsername) = rememberPreference(UsernameKey, "")
    val (innerTubeCookie) = rememberPreference(InnerTubeCookieKey, "")
    val (profilePicUri) = rememberPreference(ProfilePicUriKey, "")
    val (cardNumberPref, setCardNumber) = rememberPreference(ProfileCardNumberKey, "")
    val (joinedEpochDay, setJoinedEpochDay) = rememberPreference(ProfileJoinedEpochDayKey, -1L)

    val profile = rememberProfileMorphState()
    val profileViewModel: UserProfileViewModel = hiltViewModel()
    val cloudBackupViewModel: com.swara.music.viewmodels.CloudBackupViewModel = hiltViewModel()
    val cloudAccount by cloudBackupViewModel.account.collectAsState()

    var liveAccountName by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(innerTubeCookie) {
        if (innerTubeCookie.isBlank()) {
            liveAccountName = null
            return@LaunchedEffect
        }
        com.music.innertube.YouTube.cookie = innerTubeCookie
        com.music.innertube.YouTube.accountInfo().onSuccess { liveAccountName = it.name }
    }
    val accountName = localUsername.ifBlank { liveAccountName.orEmpty() }
    val displayName = accountName.ifBlank { stringResource(R.string.profile_greeting_fallback) }
    val totalListeningMs by remember(database) { database.totalListeningTimeMs() }.collectAsState(initial = 0L)

    LaunchedEffect(cardNumberPref, joinedEpochDay) {
        if (cardNumberPref.isBlank()) setCardNumber((10_000_000_000L + Random.nextLong(89_999_999_999L)).toString())
        if (joinedEpochDay < 0L) setJoinedEpochDay((RecapRepository.firstPlayDate(database) ?: LocalDate.now()).toEpochDay())
    }
    val cardNumber = cardNumberPref.ifBlank { "00000000000" }
    val joinedDate = if (joinedEpochDay >= 0L) LocalDate.ofEpochDay(joinedEpochDay) else LocalDate.now()
    val joinedText = stringResource(R.string.profile_joined_at, joinedDate.format(DateLong))
    val photo: Any? = profilePicUri.takeIf { it.isNotBlank() }?.let { if (it.contains("://")) it else "file://$it" }

    val openDevSpace: (Int) -> Unit = { personIndex ->
        zoomOutState.dismissAll()
        navController.navigate("developer_space?person=$personIndex")
    }
    val hasUpdate = updateState is com.swara.music.core.updater.UpdateState.Available

    val surfaceCardBg = PageCard
    val subtleBorder = if (isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.04f)
    val primaryText = MaterialTheme.colorScheme.onBackground
    val secondaryText = primaryText.copy(alpha = 0.62f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val activeFont = com.swara.music.ui.theme.activeSwaraFontFamily()
        val cardBorder = if (isLight) Color(0xFFE2E5EE) else Color.White.copy(alpha = 0.08f)

        val heroProfileCard: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(surfaceCardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(26.dp))
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(if (isLight) Color(0xFFECEEF4) else Color(0xFF23242D))
                        .border(1.5.dp, primaryText.copy(alpha = 0.14f), CircleShape)
                        .clickable { zoomOutState.showEditProfileSheet(currentName = displayName, currentPhoto = photo) },
                ) {
                    if (photo != null) {
                        coil3.compose.AsyncImage(
                            model = photo,
                            contentDescription = displayName,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            text = displayName.take(1).uppercase(),
                            style = PageTitle.copy(fontFamily = activeFont, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = primaryText),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = displayName,
                        style = PageTitle.copy(fontFamily = activeFont, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = primaryText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = joinedText,
                        style = PageTitle.copy(fontFamily = activeFont, fontSize = 12.5.sp, fontWeight = FontWeight.Normal, color = secondaryText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(primaryText)
                                .clickable { profile.open() }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.swara_profile_edit),
                                style = PageTitle.copy(
                                    fontFamily = activeFont,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.background,
                                ),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(primaryText.copy(alpha = 0.09f))
                                .border(1.dp, cardBorder, CircleShape)
                                .clickable { navController.navigate(com.swara.music.ui.screens.settings.integrations.backup.BackupRoute) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = if (cloudAccount == null && innerTubeCookie.isBlank() && localUsername.isBlank()) "Masuk Google" else "Setelan Akun",
                                style = PageTitle.copy(
                                    fontFamily = activeFont,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryText,
                                ),
                            )
                        }
                    }
                }
            }
        }

        val supportAndCreatorCards: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SwaraProfileActionRow(
                    title = stringResource(R.string.swara_about_support_qris),
                    subtitle = stringResource(R.string.swara_profile_support_sub),
                    badgeText = "",
                    badgeColor = if (isLight) Color(0xFFE5E7EB) else Color(0xFF27272A),
                    iconKind = "heart",
                    onClick = { zoomOutState.showDonateSheet() },
                )
                SwaraProfileActionRow(
                    title = stringResource(R.string.swara_profile_creator_title),
                    subtitle = stringResource(R.string.swara_profile_creator_sub),
                    badgeText = "IG",
                    badgeColor = Color(0xFF8A2BE2),
                    iconRes = R.drawable.creator_teves,
                    onClick = { zoomOutState.showCreatorProfileSheet() },
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .zoomsAwayFor(profile)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            // Swara v2.7.3: Always 1-column vertical layout in both Portrait and Landscape
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
            ) {
                Spacer(Modifier.height(statusBarTop + 18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mochy_mark),
                            contentDescription = null,
                            tint = primaryText,
                            modifier = Modifier.size(24.dp),
                        )
                        Text(
                            text = stringResource(R.string.swara_nav_profile),
                            style = PageTitle.copy(fontFamily = activeFont, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = primaryText),
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(surfaceCardBg)
                            .border(1.dp, cardBorder, CircleShape)
                            .clickable { navController.navigate("mochy_settings") },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.settings),
                            contentDescription = stringResource(R.string.profile_settings_title),
                            tint = primaryText,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                // Swara v2.7.3: Redesigned 1-Column Profile Dashboard (Portrait & Landscape)
                val petProfile = com.swara.music.ui.component.SwaraPetStore.rememberProfile()
                var showPetDialog by remember { mutableStateOf(false) }
                if (showPetDialog) {
                    com.swara.music.ui.component.SwaraPetCareDialog(
                        isPlaying = false,
                        onDismiss = { showPetDialog = false },
                    )
                }
                val isId = com.swara.music.ui.component.isSwaraIndonesian()
                val topArtistsList by profileViewModel.topArtists.collectAsState()
                val userPlaylists by profileViewModel.playlists.collectAsState()
                val recentPlayed by profileViewModel.recentSongs.collectAsState()
                val totalMin = (totalListeningMs / 60_000L).coerceAtLeast(0L)
                val totalH = totalMin / 60L
                val remM = totalMin % 60L
                val timeDisplay = if (isId) "${totalH}j ${remM}m" else "${totalH}h ${remM}m"

                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    heroProfileCard()

                    // Swara v2.7.6: Merged Total Listening Time + Live Burning Streak Pet Badge (NO Hari Ini card!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(surfaceCardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                            .clickable { navController.navigate("stats") }
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = timeDisplay,
                                style = PageTitle.copy(fontFamily = activeFont, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = primaryText),
                            )
                            Text(
                                text = if (isId) "Total Waktu Mendengarkan" else "Total Listening Time",
                                style = PageTitle.copy(fontFamily = activeFont, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = secondaryText),
                            )
                        }
                        com.swara.music.ui.component.SwaraPetLivingFlameStreakBadge(
                            profile = petProfile,
                            onClick = { showPetDialog = true },
                        )
                    }

                    // Sedang Mendengarkan / Baru Diputar
                    val latestSong = recentPlayed?.firstOrNull()
                    if (latestSong != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(surfaceCardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                                .clickable { navController.navigate("history") }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = if (isId) "Sedang Mendengarkan" else "Recently Listening",
                                style = PageTitle.copy(fontFamily = activeFont, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = primaryText),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                coil3.compose.AsyncImage(
                                    model = latestSong.song.thumbnailUrl,
                                    contentDescription = latestSong.song.title,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(primaryText.copy(alpha = 0.08f)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = latestSong.song.title,
                                        style = PageTitle.copy(fontFamily = activeFont, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = primaryText),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = latestSong.artists.joinToString { it.name }.ifBlank { "Swara" },
                                        style = PageTitle.copy(fontFamily = activeFont, fontSize = 12.sp, fontWeight = FontWeight.Normal, color = secondaryText),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    // Artis Teratas (Merged directly into Profil tab)
                    if (!topArtistsList.isNullOrEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(surfaceCardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = if (isId) "Artis Teratas" else "Top Artists",
                                style = PageTitle.copy(fontFamily = activeFont, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = primaryText),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                topArtistsList!!.take(8).forEach { artist ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .width(68.dp)
                                            .clickable { navController.navigate("artist/${artist.id}") },
                                    ) {
                                        coil3.compose.AsyncImage(
                                            model = artist.artist.thumbnailUrl,
                                            contentDescription = artist.artist.name,
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                            modifier = Modifier
                                                .size(58.dp)
                                                .clip(CircleShape)
                                                .background(primaryText.copy(alpha = 0.09f))
                                                .border(1.dp, cardBorder, CircleShape),
                                        )
                                        Text(
                                            text = artist.artist.name,
                                            style = PageTitle.copy(fontFamily = activeFont, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = primaryText),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Playlist Kamu (Merged directly into Profil tab)
                    if (!userPlaylists.isNullOrEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(surfaceCardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = if (isId) "Playlist Kamu" else "Your Playlists",
                                style = PageTitle.copy(fontFamily = activeFont, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = primaryText),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                userPlaylists!!.take(8).forEach { pl ->
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .width(104.dp)
                                            .clickable { navController.navigate("local_playlist/${pl.id}") },
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(104.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(primaryText.copy(alpha = 0.09f))
                                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            val thumb = pl.thumbnails.firstOrNull()
                                            if (!thumb.isNullOrBlank()) {
                                                coil3.compose.AsyncImage(
                                                    model = thumb,
                                                    contentDescription = pl.playlist.name,
                                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                Icon(
                                                    painter = painterResource(R.drawable.queue_music),
                                                    contentDescription = null,
                                                    tint = secondaryText,
                                                    modifier = Modifier.size(28.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = pl.playlist.name,
                                            style = PageTitle.copy(fontFamily = activeFont, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = primaryText),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Baris Navigasi Terpisah (Bilingual ID + EN)
                    SwaraProfileActionRow(
                        title = if (isId) "Riwayat" else "History",
                        subtitle = if (isId) "Lagu yang baru saja kamu putar" else "Songs you recently played",
                        badgeText = "",
                        badgeColor = Color(0xFF1E293B),
                        iconRes = R.drawable.history,
                        onClick = { navController.navigate("history") },
                    )
                    SwaraProfileActionRow(
                        title = if (isId) "Statistik" else "Stats",
                        subtitle = if (isId) "Grafik dengar Hari, Pekan, Bulan & Tahun" else "Daily, weekly, monthly & yearly listening charts",
                        badgeText = "",
                        badgeColor = Color(0xFF1E293B),
                        iconRes = R.drawable.trending_up,
                        onClick = { navController.navigate("stats") },
                    )
                    SwaraProfileActionRow(
                        title = if (isId) "Kilas Balik" else "Flashback",
                        subtitle = if (isId) "Ringkasan musik bulanan & tahunanmu" else "Your monthly & yearly music recap",
                        badgeText = "WRAP",
                        badgeColor = Color(0xFF0EA5E9),
                        iconRes = R.drawable.ic_mochy_mark,
                        onClick = { navController.navigate("recap") },
                    )
                }

                Spacer(Modifier.height(230.dp))
            }
        }

        ProfileMorphHost(
            state = profile,
            username = accountName,
            photo = photo,
            cardNumber = cardNumber,
            navController = navController,
            viewModel = profileViewModel,
        )
    }
}

private const val CardTopDp = 130f

// on its side: the card's pane takes this share of the width, the card starts under the logo and keeps room under it for the hint
private const val LandscapePaneShare = 0.46f
private val LandscapeCardTop = 92.dp
private val LandscapeHintRoom = 50.dp

// upright the header and the cards scroll as one column; on its side the header stands still at the left and the cards scroll beside it
@Composable
private fun ProfilePageLayout(
    landscape: Boolean,
    pageModifier: Modifier,
    scroll: Modifier,
    header: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    if (landscape) {
        Row(modifier = pageModifier) {
            header()
            Column(modifier = Modifier.weight(1f).fillMaxHeight().then(scroll)) { content() }
        }
    } else {
        Column(modifier = pageModifier.then(scroll)) {
            header()
            content()
        }
    }
}

// the header pane on its side: rounded on the side that faces the cards
private fun Modifier.clipEndRounded(radius: Float): Modifier = drawWithCache {
    val path = Path().apply {
        addRoundRect(
            RoundRect(
                rect = Rect(0f, 0f, size.width, size.height),
                topRight = CornerRadius(radius),
                bottomRight = CornerRadius(radius),
            ),
        )
    }
    onDrawWithContent { clipPath(path) { this@onDrawWithContent.drawContent() } }
}

/** The logo's top below the status bar: Settings and Library centre a 32dp mark in a 62dp block 18dp down. */
private val TopBarLogoTop = 32.dp

/** Inner padding every card on this page shares. */
private val CardPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp)

/** The collapsed header: inset, logo, greeting, the card, and room for the pull hint. */
private fun collapsedHeaderPx(top: Float, cardH: Float, density: Float): Float = top + CardTopDp * density + cardH + 49f * density

/** Clips to the bounds with only the bottom corners rounded, by a radius that can change every frame. */
private fun Modifier.clipBottomRounded(radius: () -> Float): Modifier = drawWithCache {
    val path = Path()
    onDrawWithContent {
        val r = radius()
        if (r <= 0.5f) {
            drawContent()
            return@onDrawWithContent
        }
        path.reset()
        path.addRoundRect(
            RoundRect(
                rect = Rect(0f, 0f, size.width, size.height),
                bottomLeft = CornerRadius(r),
                bottomRight = CornerRadius(r),
            ),
        )
        clipPath(path) { this@onDrawWithContent.drawContent() }
    }
}

private val PageTitle = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 23.sp,
    letterSpacing = (-0.6).sp,
    color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White,
)

private val MonoSmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp)

/** A big figure's size in dp: it follows the card's width, not the font-size setting, so it never overflows. */
@Composable
internal fun figureSp(dp: Float): TextUnit = with(LocalDensity.current) { dp.dp.toSp() }

/** How much the cards' figures grow or shrink from the design's 360dp-wide phone, by the width they actually get. */
private fun widthScale(cardWidthDp: Float): Float = (cardWidthDp / 320f).coerceIn(0.72f, 1.2f)

@Composable
private fun ListeningTimeCard(totalMs: Long, onViewStats: () -> Unit) {
    val totalMinutes = (totalMs / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(PageCard)
            .clickable(onClick = onViewStats)
            .padding(CardPadding),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // long hour counts ("1234h") shrink the figures a step so the label keeps its room
            val k = widthScale(maxWidth.value + 40f) * if (hours >= 1000) 0.8f else if (hours >= 100) 0.9f else 1f
            Row(verticalAlignment = Alignment.CenterVertically) {
                TimeValue(hours.toString(), stringResource(R.string.profile_unit_hour_short), k)
                Box(
                    modifier = Modifier
                        .padding(horizontal = (14 * k).dp)
                        .width(1.dp)
                        .height((34 * k).dp)
                        .background((if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White).copy(alpha = 0.4f)),
                )
                TimeValue((totalMinutes % 60).toString(), stringResource(R.string.profile_unit_minute_short), k)
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.profile_total_listening_time),
                    style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp, lineHeight = 18.sp, color = Color(0xFF8A8A8A), textAlign = TextAlign.End),
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFFE5E7EB) else Color(0xFF474747)))
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.profile_view_stats),
            style = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF8A8A8A)),
        )
    }
}

@Composable
private fun TimeValue(value: String, unit: String, k: Float) {
    Row(verticalAlignment = Alignment.Bottom) {
        OdometerNumber(
            value = value,
            fontSize = figureSp(44f * k),
            fontWeight = FontWeight.Bold,
            fontFamily = InterFontFamily,
            color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White,
            letterSpacing = (-2).sp,
        )
        Text(
            unit,
            style = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = figureSp(18f * k), color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White),
            modifier = Modifier.padding(start = 1.dp, bottom = (6 * k).dp),
        )
    }
}

@Composable
private fun VersionCard(
    updateHeadline: String?,
    onCardClick: () -> Unit,
    onPillClick: () -> Unit,
) {
    BoxWithConstraints {
        val k = widthScale(maxWidth.value)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(PageCard)
                .clickable(onClick = onCardClick)
                .padding(CardPadding),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.profile_version_about_app), style = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF9A9A9A)))
                Text(
                    // "7.1.1 build#1093" -> "7.1.1"
                    BuildConfig.VERSION_NAME.substringBefore(' '),
                    style = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = figureSp(44f * k), letterSpacing = (-2).sp, color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (updateHeadline != null) {
                    Text(updateHeadline, style = TextStyle(fontFamily = InterFontFamily, fontSize = 12.sp, color = Color(0xFF88FF76)), maxLines = 2)
                }
            }
            Spacer(Modifier.width(10.dp))
            VersionCapsule(update = updateHeadline != null, onAbout = onPillClick)
        }
    }
}

/**
 * The version card's capsule: "About app", or stringResource(R.string.profile_capsule_update) once one is out. The swap pops - the
 * capsule squashes and springs back past its size while the new word grows in on a bounce and
 * the width springs to fit it.
 */
@Composable
private fun VersionCapsule(update: Boolean, onAbout: () -> Unit) {
    val shown = if (update) "Update" else stringResource(R.string.profile_capsule_about)

    // the pop: a quick squash, then a spring that carries past full size and settles
    val pop = remember { Animatable(1f) }
    var popped by remember { mutableStateOf(false) }
    LaunchedEffect(shown) {
        // not on first showing - only when the label actually changes
        if (!popped) {
            popped = true
            return@LaunchedEffect
        }
        pop.animateTo(0.86f, tween(durationMillis = 90, easing = FastOutSlowInEasing))
        pop.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = 520f))
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            }
            .clip(CircleShape)
            .background(if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFFE5E7EE) else Color(0xFF4D4D4D))
            .clickable(onClick = onAbout)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        AnimatedContent(
            targetState = shown,
            transitionSpec = {
                // the new word grows in on a bounce as the old one shrinks away
                val enter = scaleIn(
                    animationSpec = spring(dampingRatio = 0.45f, stiffness = 420f),
                    initialScale = 0.35f,
                ) + fadeIn(tween(durationMillis = 160))
                val exit = scaleOut(
                    animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
                    targetScale = 0.35f,
                ) + fadeOut(tween(durationMillis = 120))
                // and the capsule's width springs to fit it, overshooting a touch
                (enter togetherWith exit) using SizeTransform(clip = false) { _, _ ->
                    spring(
                        dampingRatio = 0.6f,
                        stiffness = 380f,
                        visibilityThreshold = IntSize.VisibilityThreshold,
                    )
                }
            },
            contentAlignment = Alignment.Center,
            label = "versionCapsule",
        ) { label ->
            Text(
                label,
                style = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun DeveloperCard(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val spread by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "devCardSpread",
    )
    val face = 30.dp
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(PageCard)
            .clickable(interactionSource = interaction, indication = RemoteFocus, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        // room for every face at rest, 40% of a face apart; pressed they spill to the right
        Box(Modifier.size(width = face + face * 0.4f * (DevPeople.size - 1), height = face)) {
            DevPeople.forEachIndexed { i, person ->
                DevAvatar(
                    person,
                    Modifier
                        .size(face)
                        .graphicsLayer { translationX = i * face.toPx() * (0.4f + 0.35f * spread) }
                        .border(1.5.dp, PageCard, CircleShape),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(R.string.profile_meet_dev_contributors),
            style = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = (-0.6).sp, color = Color(0xFF9A9A9A)),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DiscordCard(onClick: () -> Unit) {
    val face = 30.dp
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(PageCard)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Image(
            painter = rememberResourcePainter(R.drawable.mochy_discord),
            contentDescription = stringResource(R.string.profile_discord_cd),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(face)
                .clip(CircleShape)
                .background(if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114).copy(alpha = 0.08f) else Color.White),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(R.string.profile_join_discord),
            style = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = (-0.6).sp, color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun OpenSettingsRow(onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(PageCard)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(0xFFD9D9D9)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.settings), contentDescription = null, tint = Color(0xFF232323), modifier = Modifier.size(18.dp))
        }
        Text(stringResource(R.string.profile_open_settings), style = PageTitle.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold))
    }
}


@Composable
private fun SwaraProfileActionRow(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color,
    iconRes: Int? = null,
    iconKind: String = "",
    onClick: () -> Unit,
) {
    val rowInter = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .swaraLiquidPress(rowInter, pressedScale = 0.975f)
            .swaraLiquidGlass(shape = RoundedCornerShape(22.dp), elevated = false)
            .clickable(interactionSource = rowInter, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        if (iconRes != null) {
            val isLightIcon = com.swara.music.ui.theme.SwaraThemeState.isLight
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (isLightIcon) Color(0xFFF1F5F9) else Color(0xFF1F1F24)),
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = title,
                    tint = if (isLightIcon) Color(0xFF141418) else Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            Box(
                modifier = Modifier.size(38.dp).clip(CircleShape).background(badgeColor),
                contentAlignment = Alignment.Center,
            ) {
                when (iconKind) {
                    "broadcast" -> androidx.compose.foundation.Canvas(modifier = Modifier.size(20.dp)) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 2.dp.toPx(),
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        )
                        drawCircle((if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White), radius = 2.4.dp.toPx(), center = androidx.compose.ui.geometry.Offset(cx, cy))
                        val r1 = 5.5.dp.toPx()
                        val r2 = 8.8.dp.toPx()
                        drawArc((if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White), startAngle = 140f, sweepAngle = 80f, useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(cx - r1, cy - r1), size = androidx.compose.ui.geometry.Size(r1 * 2, r1 * 2), style = stroke)
                        drawArc((if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White), startAngle = -40f, sweepAngle = 80f, useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(cx - r1, cy - r1), size = androidx.compose.ui.geometry.Size(r1 * 2, r1 * 2), style = stroke)
                        drawArc((if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White).copy(alpha = 0.78f), startAngle = 145f, sweepAngle = 70f, useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(cx - r2, cy - r2), size = androidx.compose.ui.geometry.Size(r2 * 2, r2 * 2), style = stroke)
                        drawArc((if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White).copy(alpha = 0.78f), startAngle = -35f, sweepAngle = 70f, useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(cx - r2, cy - r2), size = androidx.compose.ui.geometry.Size(r2 * 2, r2 * 2), style = stroke)
                    }
                    "blend" -> androidx.compose.foundation.Canvas(modifier = Modifier.size(20.dp)) {
                        val cy = size.height / 2f
                        val r = 4.2.dp.toPx()
                        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 2.dp.toPx(),
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        )
                        val leftX = size.width * 0.28f
                        val rightX = size.width * 0.72f
                        drawCircle((if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White), radius = r, center = androidx.compose.ui.geometry.Offset(leftX, cy), style = stroke)
                        drawCircle((if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White), radius = r, center = androidx.compose.ui.geometry.Offset(rightX, cy), style = stroke)
                        drawLine((if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White), start = androidx.compose.ui.geometry.Offset(leftX + r, cy), end = androidx.compose.ui.geometry.Offset(rightX - r, cy), strokeWidth = 2.dp.toPx())
                    }
                    "chat" -> androidx.compose.foundation.Canvas(modifier = Modifier.size(19.dp)) {
                        val w = size.width
                        val h = size.height
                        val path = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    rect = Rect(1.dp.toPx(), 1.5.dp.toPx(), w - 1.dp.toPx(), h - 4.5.dp.toPx()),
                                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                                )
                            )
                            moveTo(w * 0.28f, h - 4.5.dp.toPx())
                            lineTo(w * 0.18f, h - 1.dp.toPx())
                            lineTo(w * 0.48f, h - 4.5.dp.toPx())
                            close()
                        }
                        drawPath(path, color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White)
                    }
                    "heart" -> androidx.compose.foundation.Canvas(modifier = Modifier.size(19.dp)) {
                        val w = size.width
                        val h = size.height
                        val p = Path().apply {
                            moveTo(w / 2f, h * 0.86f)
                            cubicTo(w * 0.08f, h * 0.56f, w * 0.04f, h * 0.18f, w * 0.30f, h * 0.16f)
                            cubicTo(w * 0.43f, h * 0.15f, w * 0.50f, h * 0.27f, w * 0.50f, h * 0.32f)
                            cubicTo(w * 0.50f, h * 0.27f, w * 0.57f, h * 0.15f, w * 0.70f, h * 0.16f)
                            cubicTo(w * 0.96f, h * 0.18f, w * 0.92f, h * 0.56f, w / 2f, h * 0.86f)
                            close()
                        }
                        drawPath(p, color = Color(0xFFFF4D6D))
                    }
                    else -> Text(badgeText, color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = (if (com.swara.music.ui.theme.SwaraThemeState.isLight) Color(0xFF111114) else Color.White).copy(alpha = 0.62f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}


