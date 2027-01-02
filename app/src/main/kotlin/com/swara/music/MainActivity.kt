// MainActivity.kt

package com.swara.music

import androidx.compose.foundation.layout.Spacer

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import com.swara.music.ui.component.LocalSharedTransitionScope
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.areNavigationBarsVisible
import androidx.compose.foundation.layout.areStatusBarsVisible
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import com.swara.music.ui.utils.isWideLayout
import com.swara.music.link.isTelevision
import com.swara.music.ui.utils.stableStatusBars
import com.swara.music.ui.utils.stableSystemBars
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.swara.music.R
import com.swara.music.constants.AppBarHeight
import com.swara.music.constants.DarkModeKey
import com.swara.music.ui.utils.defaultMotionEnter
import com.swara.music.ui.utils.defaultMotionExit
import com.swara.music.ui.theme.ForceDarkTheme
import com.swara.music.constants.DefaultOpenTabKey
import com.swara.music.constants.CropAlbumArtKey
import com.swara.music.constants.GridItemsSizeKey
import com.swara.music.constants.GridItemSize
import com.swara.music.constants.SwipeToSongKey
import com.swara.music.constants.DisableScreenshotKey
import com.swara.music.constants.DynamicThemeKey
import com.swara.music.constants.EnableHighRefreshRateKey
import com.swara.music.constants.MiniPlayerBottomSpacing
import com.swara.music.constants.MiniPlayerHeight
import com.swara.music.constants.NavigationBarHeight
import com.swara.music.constants.SlimNavBarHeight
import com.swara.music.constants.SlimNavBarKey
import com.swara.music.constants.StopMusicOnTaskClearKey

import com.swara.music.core.updater.getAutoUpdateCheckSetting
import com.swara.music.core.updater.isNewerVersion
import com.swara.music.core.updater.saveUpdateAvailableState
import com.swara.music.core.updater.getUpdateNotificationsSetting
import android.util.Log
import androidx.compose.ui.platform.LocalContext
import com.swara.music.ui.component.GlassState
import com.swara.music.ui.component.glassRoot
import com.swara.music.constants.PauseListenHistoryKey
import com.swara.music.constants.PauseSearchHistoryKey
import com.swara.music.constants.PureBlackKey
import com.swara.music.constants.SelectedThemeColorKey
import com.swara.music.db.MusicDatabase
import com.swara.music.db.entities.SearchHistory
import com.swara.music.extensions.toEnum
import com.swara.music.models.toMediaMetadata
import com.swara.music.playback.DownloadUtil
import com.swara.music.playback.MusicService
import com.swara.music.playback.MusicService.MusicBinder
import com.swara.music.playback.PlayerConnection
import com.swara.music.playback.queues.YouTubeQueue
import com.swara.music.ui.component.AppNavigationBar
import com.swara.music.ui.component.navigateToTab
import com.swara.music.ui.component.onTabTapped
import com.swara.music.ui.component.LocalBottomSheetPageState
import com.swara.music.ui.component.LocalMenuState
import com.swara.music.ui.component.BottomSheetState
import com.swara.music.ui.component.rememberBottomSheetState
import com.swara.music.ui.component.shimmer.ShimmerTheme
import com.swara.music.ui.menu.YouTubeSongMenu
import com.swara.music.ui.player.BottomSheetPlayer
import com.swara.music.ui.screens.Screens
import com.swara.music.ui.screens.search.requestSearchFocus
import com.swara.music.ui.screens.search.searchRoute
import com.swara.music.ui.screens.navigationBuilder
import com.swara.music.ui.screens.DarkMode
import com.swara.music.ui.screens.NavigationTab
import com.swara.music.ui.theme.ColorSaver
import com.swara.music.ui.theme.DefaultThemeColor
import com.swara.music.ui.theme.MochyTheme
import com.swara.music.ui.theme.extractThemeColor
import com.swara.music.ui.utils.appBarScrollBehavior
import com.swara.music.ui.utils.resetHeightOffset
import com.swara.music.ui.utils.handOffToLaunchIntro
import com.swara.music.ui.launch.LaunchGate
import com.swara.music.ui.launch.LaunchIntroOverlay
import com.swara.music.ui.launch.LaunchIntroState
import com.swara.music.ui.launch.LocalLaunchIntro
import com.swara.music.ui.launch.launchRise
import com.swara.music.LocalDatabase
import com.swara.music.LocalDownloadUtil
import com.swara.music.utils.SyncUtils
import com.swara.music.utils.dataStore
import com.swara.music.utils.get
import com.swara.music.utils.rememberEnumPreference
import com.swara.music.utils.rememberPreference
import com.swara.music.utils.reportException
import com.valentinilk.shimmer.LocalShimmerTheme
import dagger.hilt.android.AndroidEntryPoint
import com.swara.music.ui.screens.setup.SetupWizardContainer
import kotlinx.coroutines.Dispatchers
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject

private const val BackgroundZoomOnExpand = true

@Suppress("DEPRECATION", "ASSIGNED_BUT_NEVER_ACCESSED_VARIABLE")

private const val SETUP_MARKER_FILE = "setup_wizard_completed"

private fun hasOnboardedOnThisInstall(context: android.content.Context): Boolean {
    if (runCatching { java.io.File(context.noBackupFilesDir, SETUP_MARKER_FILE).exists() }.getOrDefault(false)) {
        return true
    }

    if (isUpgradedInstall(context)) {
        markOnboardedOnThisInstall(context)
        return true
    }
    return false
}

/** True when this package has been updated in place at least once, i.e. it is not a fresh install. */
private fun isUpgradedInstall(context: android.content.Context): Boolean =
    runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        info.lastUpdateTime > info.firstInstallTime
    }.getOrDefault(false)

// also called by the import once it has swapped the old library in, so onboarding doesn't show again
internal fun markOnboardedOnThisInstall(context: android.content.Context) {
    runCatching { java.io.File(context.noBackupFilesDir, SETUP_MARKER_FILE).createNewFile() }
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.swara.music.i18n.AppLanguage.wrapActivityContext(newBase))
    }
    companion object {
        private const val ACTION_SEARCH = "com.swara.music.action.SEARCH"
        private const val ACTION_LIBRARY = "com.swara.music.action.LIBRARY"
    }

    @Inject
    lateinit var database: MusicDatabase

    @Inject
    lateinit var downloadUtil: DownloadUtil

    @Inject
    lateinit var syncUtils: SyncUtils

    // made only when first used, so a phone with nothing paired never builds it on the way in
    @Inject
    lateinit var phoneLink: dagger.Lazy<com.swara.music.link.phone.PhoneLinkHost>

    private lateinit var navController: NavHostController
    private var pendingIntent: Intent? = null

    private var playerConnection by mutableStateOf<PlayerConnection?>(null)

    /** Bumped when launched from an update notification; the composition opens the version sheet. */
    private var openUpdateRequests by mutableStateOf(0)

    // the device link's notification asks for its sheet through this
    private var openDevicesRequests by mutableStateOf(0)

    /** A fresh launch from the launcher plays the launch intro (ui/launch/LaunchIntro.kt). */
    private var introRequested = false

    // keeps the app's animation speed following android's own animation scale while we're open
    private var systemScaleObserver: android.database.ContentObserver? = null
    private var introPlays = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service is MusicBinder) {
                try {
                    connectTo(service)
                    Timber.tag("MainActivity").d("PlayerConnection created successfully")
                } catch (e: Exception) {
                    Timber.tag("MainActivity").e(e, "Failed to create PlayerConnection")

                    lifecycleScope.launch {
                        delay(500)
                        try {
                            connectTo(service)
                        } catch (e2: Exception) {
                            Timber.tag("MainActivity").e(e2, "Failed to create PlayerConnection on retry")
                        }
                    }
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            com.swara.music.link.LinkPlayer.release(playerConnection)
            playerConnection?.dispose()
            playerConnection = null
        }
    }

    // each return to the app binds again, release the connection it replaces or its listener and poller keep running
    private fun connectTo(binder: MusicBinder) {
        val previous = playerConnection
        playerConnection = PlayerConnection(this, binder, database, lifecycleScope).also {
            // the retry above can land after onStop, so it starts resting if the app is already hidden
            it.isUiVisible.value = lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
            // another phone steering this one plays through it
            com.swara.music.link.LinkPlayer.connection = it
        }
        com.swara.music.link.LinkPlayer.release(previous)
        previous?.dispose()
    }

    override fun onStart() {
        super.onStart()
        playerConnection?.isUiVisible?.value = true
        // paired phones are checked on, and a steered device asked what it plays, only while mochy is on screen
        if (!isTelevision()) phoneLink.get().appShown()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1000)
            }
        }

        bindService(
            Intent(this, MusicService::class.java),
            serviceConnection,
            BIND_AUTO_CREATE
        )
    }

    override fun onStop() {
        playerConnection?.isUiVisible?.value = false
        if (!isTelevision()) phoneLink.get().appHidden()
        unbindService(serviceConnection)
        super.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
        systemScaleObserver?.let { contentResolver.unregisterContentObserver(it) }
        systemScaleObserver = null
        if (dataStore.get(StopMusicOnTaskClearKey, false) &&
            playerConnection?.isPlaying?.value == true &&
            isFinishing
        ) {
            stopService(Intent(this, MusicService::class.java))
            unbindService(serviceConnection)
        }
        // the service outlives us, so take our listener off its player or a recreate leaves the old one firing
        com.swara.music.link.LinkPlayer.release(playerConnection)
        playerConnection?.dispose()
        playerConnection = null
        // closed for good while the music plays on: the covers decoded for this screen have nothing left to show on
        if (isFinishing) coil3.SingletonImageLoader.get(this).memoryCache?.clear()
    }

    // home can show the same playlist in two rows, so the card under the finger claims the page's grow animation before the tap lands
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            com.swara.music.ui.component.claimContainerTransformAt(androidx.compose.ui.geometry.Offset(ev.x, ev.y))
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == com.swara.music.ui.screens.update.ActionOpenUpdate) {
            openUpdateRequests++
            return
        }
        if (::navController.isInitialized) {
            handleDeepLinkIntent(intent, navController)
        } else {
            pendingIntent = intent
        }
    }

    @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().handOffToLaunchIntro { introPlays }
        super.onCreate(savedInstanceState)
        // a tv that opens the phone app from an old shortcut gets the big-screen one instead
        if (savedInstanceState == null && intent?.action == Intent.ACTION_MAIN && isTelevision()) {
            startActivity(Intent(this, com.swara.music.ui.tv.TvActivity::class.java))
            finish()
            return
        }
        introRequested = savedInstanceState == null && intent?.action == Intent.ACTION_MAIN
        if (introRequested) LaunchGate.begin() else LaunchGate.skip()
        // kept in step with the icon in use, in case it was switched some way other than customisation
        com.swara.music.utils.AppIcons.syncSplash(this)
        // the first start after an import says so once the intro is out of the way
        com.swara.music.importer.transfer.TransferRestore.takeRestoredNote(this)?.let { note ->
            lifecycleScope.launch {
                LaunchGate.awaitIntro()
                com.swara.music.ui.component.TopToaster.show(note, iconRes = R.drawable.backup, durationMs = 5000L)
            }
        }
        if (savedInstanceState == null && intent?.action == com.swara.music.ui.screens.update.ActionOpenUpdate) {
            openUpdateRequests++
        }

        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LTR
        WindowCompat.setDecorFitsSystemWindows(window, false)
        // upright unless landscape is unlocked in Experimental; set before the first frame, so it never opens sideways and then turns
        if (!isTelevision()) {
            com.swara.music.ui.utils.WindowTurning.setUnlocked(this, dataStore[com.swara.music.constants.LandscapeUnlockedKey] == true)
        }
        systemScaleObserver = com.swara.music.ui.utils.AppMotion.followSystemScale(this)
        moveOffOldLyricsShaderSwitch()
        followLookSettings()

        lifecycleScope.launch {
            dataStore.data
                .map { it[DisableScreenshotKey] ?: false }
                .distinctUntilChanged()
                .collectLatest {
                    if (it) {
                        window.setFlags(
                            WindowManager.LayoutParams.FLAG_SECURE,
                            WindowManager.LayoutParams.FLAG_SECURE,
                        )
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
        }

        // our own animation scale goes into the window's recomposer, so the customize speed and the off switch reach every animation
        val motionRecomposer = window.decorView.createLifecycleAwareWindowRecomposer(
            com.swara.music.ui.utils.AppMotion.durationScale,
            lifecycle,
        )
        setContent(parent = motionRecomposer) {
            val isOfficialApk = remember { com.swara.music.utils.SwaraIntegrityGuard.isOfficialRelease(this@MainActivity) }
            if (!isOfficialApk) {
                com.swara.music.utils.SwaraIntegrityGuard.UnofficialBuildOverlay()
                return@setContent
            }
            mochyApp(
                playerConnection = playerConnection,
                database = database,
                downloadUtil = downloadUtil,
                syncUtils = syncUtils,
            )
        }
    }

    @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
    @OptIn(ExperimentalMaterial3Api::class, androidx.compose.animation.ExperimentalSharedTransitionApi::class)
    @Composable
    private fun mochyApp(
        playerConnection: PlayerConnection?,
        database: MusicDatabase,
        downloadUtil: DownloadUtil,
        syncUtils: SyncUtils,
    ) {
        val enableDynamicTheme by rememberPreference(DynamicThemeKey, defaultValue = true)
        val enableHighRefreshRate by rememberPreference(EnableHighRefreshRateKey, defaultValue = true)
        val context = LocalContext.current

        LaunchedEffect(Unit) {
            if (getAutoUpdateCheckSetting(context)) {

                delay(2000L)
                // Same cached lookup the version sheet and home prompt use (this app's own
                // releases - the old checker here queried another project's repo). Launch-time
                // only: nothing about updates runs in the background.
                val channel = com.swara.music.core.updater.updateChannel(context)
                val release = com.swara.music.core.updater.getLatestRelease(channel).getOrNull()
                val isAvailable = release != null &&
                    com.swara.music.core.updater.isNewerThanInstalled(release.version)
                saveUpdateAvailableState(context, isAvailable)

                if (release != null && isAvailable && getUpdateNotificationsSetting(context)) {
                    // At most three reminders per release (now, +2 weeks, +3 months).
                    com.swara.music.ui.screens.update.maybeNotifyUpdate(context, release)
                }
            }
        }

        // "Keep screen on" (the player's menu, or a chevron button): the phone doesn't sleep while
        // Mochy is on screen. A window flag only holds while the app is in front, which is the point.
        val keepScreenOn by rememberPreference(com.swara.music.constants.KeepScreenOn, defaultValue = false)
        val rootView = androidx.compose.ui.platform.LocalView.current
        DisposableEffect(keepScreenOn) {
            rootView.keepScreenOn = keepScreenOn
            onDispose { rootView.keepScreenOn = false }
        }

        LaunchedEffect(enableHighRefreshRate) {
            val window = this@MainActivity.window
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val layoutParams = window.attributes
                if (enableHighRefreshRate) {
                    layoutParams.preferredDisplayModeId = highRefreshModeId()
                } else {
                    val modes = window.windowManager.defaultDisplay.supportedModes
                    val mode60 = modes.firstOrNull { kotlin.math.abs(it.refreshRate - 60f) < 1f }
                        ?: modes.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }

                    if (mode60 != null) {
                        layoutParams.preferredDisplayModeId = mode60.modeId
                    }
                }
                window.attributes = layoutParams
            } else {
                val params = window.attributes
                if (enableHighRefreshRate) {
                    params.preferredRefreshRate = 0f
                    params.preferredDisplayModeId = highRefreshModeId()
                } else {
                    params.preferredRefreshRate = 60f
                    params.preferredDisplayModeId = 0
                }
                window.attributes = params
            }
        }

        val darkModePref by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.ON)
        val systemInDark = androidx.compose.foundation.isSystemInDarkTheme()
        val useDarkTheme = when (darkModePref) {
            DarkMode.ON -> true
            DarkMode.OFF -> false
            DarkMode.AUTO -> systemInDark
        }

        LaunchedEffect(useDarkTheme) {
            setSystemBarAppearance(useDarkTheme)
        }

        val pureBlackEnabled by rememberPreference(PureBlackKey, defaultValue = false)
        // Pure black only makes sense on top of the dark scheme; forcing it in light mode
        // paints a black background under light-mode colours and the app looks dark on a
        // phone set to light.
        val pureBlack = pureBlackEnabled && useDarkTheme

        val (selectedThemeColorInt) = rememberPreference(SelectedThemeColorKey, defaultValue = DefaultThemeColor.toArgb())
        val selectedThemeColor = Color(selectedThemeColorInt)

        var themeColor by rememberSaveable(stateSaver = ColorSaver) {
            mutableStateOf(selectedThemeColor)
        }
        var ambientCoverColor by rememberSaveable(stateSaver = ColorSaver) {
            mutableStateOf(Color(0xFF3B82F6))
        }

        LaunchedEffect(selectedThemeColor) {
            if (!enableDynamicTheme) {
                themeColor = selectedThemeColor
            }
        }

        // the launch intro waits for this, so the whole app doesn't recompose for a new colour
        // scheme halfway through it
        var themeSettled by remember { mutableStateOf(false) }

        LaunchedEffect(playerConnection, enableDynamicTheme, selectedThemeColor) {
            val playerConnection = playerConnection
            if (playerConnection == null) {
                themeColor = selectedThemeColor
                if (!enableDynamicTheme) themeSettled = true
                return@LaunchedEffect
            }

            playerConnection.service.currentMediaMetadata.collectLatest { song ->
                if (song?.thumbnailUrl != null) {
                    withContext(Dispatchers.IO) {
                        try {
                            val result = imageLoader.execute(
                                ImageRequest.Builder(this@MainActivity)
                                    .data(song.thumbnailUrl)
                                    .allowHardware(false)
                                    .memoryCachePolicy(CachePolicy.ENABLED)
                                    .diskCachePolicy(CachePolicy.ENABLED)
                                    .networkCachePolicy(CachePolicy.ENABLED)
                                    .crossfade(false)
                                    .build()
                            )
                            val extracted = result.image?.toBitmap()?.extractThemeColor()
                            if (extracted != null) {
                                ambientCoverColor = extracted
                                themeColor = if (enableDynamicTheme) extracted else selectedThemeColor
                            } else {
                                themeColor = selectedThemeColor
                            }
                        } catch (e: Exception) {
                            themeColor = selectedThemeColor
                        }
                    }
                } else {
                    themeColor = selectedThemeColor
                }
                themeSettled = true
            }
        }

        MochyTheme(
            darkTheme = useDarkTheme,
            pureBlack = pureBlack,
        ) {
            val (swaraGlassMode) = rememberPreference(com.swara.music.constants.SwaraGlassModeKey, defaultValue = "glass")
            val (swaraGlassClarity) = rememberPreference(com.swara.music.constants.SwaraGlassClarityKey, defaultValue = 0.55f)
            LaunchedEffect(ambientCoverColor, swaraGlassMode, swaraGlassClarity) {
                com.swara.music.ui.theme.SwaraThemeState.ambientGlowColor = ambientCoverColor
                com.swara.music.ui.theme.SwaraThemeState.glassMode = swaraGlassMode
                com.swara.music.ui.theme.SwaraThemeState.glassClarity = swaraGlassClarity
            }
            // Swara v2.7.4: Silent startup auto-pull disabled — restore is strictly user-confirmed from Setelan Akun
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (pureBlack) Color.Black else MaterialTheme.colorScheme.surface)
            ) {
                val glassState = remember { GlassState() }
                val hideAppChrome = remember { mutableStateOf(false) }
                val detailAccentColor = remember { mutableStateOf<Color?>(null) }
                val focusManager = LocalFocusManager.current
                val density = LocalDensity.current
                val cutoutInsets = WindowInsets.displayCutout

                @OptIn(ExperimentalLayoutApi::class)
                val windowsInsets = WindowInsets.systemBarsIgnoringVisibility
                val bottomInset = with(density) { windowsInsets.getBottom(density).toDp() }

                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val (previousTab, setPreviousTab) = rememberSaveable { mutableStateOf("home") }

                val navigationItems = remember {
                        Screens.MainScreens
                }
                val (slimNav) = rememberPreference(SlimNavBarKey, defaultValue = false)
                // flipped in Experimental while the app is open: it starts (or stops) turning right away
                val (landscapeUnlocked) = rememberPreference(com.swara.music.constants.LandscapeUnlockedKey, defaultValue = false)
                val (swaraUiHapticsEnabled) = rememberPreference(com.swara.music.constants.SwaraUiHapticsEnabledKey, defaultValue = true)
                LaunchedEffect(swaraUiHapticsEnabled) {
                    com.swara.music.ui.haptics.SwaraHapticsSettings.enabled = swaraUiHapticsEnabled
                }
                LaunchedEffect(landscapeUnlocked) {
                    if (!isTelevision()) com.swara.music.ui.utils.WindowTurning.setUnlocked(this@MainActivity, landscapeUnlocked)
                }

                val defaultOpenTab = remember {
                    dataStore[DefaultOpenTabKey].toEnum<NavigationTab>(defaultValue = NavigationTab.HOME)
                }
                val tabOpenedFromShortcut = remember {
                    when (intent?.action) {
                        ACTION_SEARCH -> NavigationTab.SEARCH
                        ACTION_LIBRARY -> NavigationTab.SEARCH
                        else -> null
                    }
                }

                // the intro flies the splash mark into Home's logo, so it plays only when Home is first
                val launchIntro = remember {
                    val plays = introRequested && (tabOpenedFromShortcut ?: defaultOpenTab) == NavigationTab.HOME
                    introPlays = plays
                    if (introRequested && !plays) LaunchGate.skip()
                    // an anime icon's splash shows the icon itself, so the intro bounces out of it; every other launch starts from the bare mark
                    val icon = com.swara.music.utils.AppIcons.launchedFrom(intent)?.takeIf(com.swara.music.utils.AppIcons::splashShows)
                    LaunchIntroState(plays, icon)
                }

                val topLevelScreens = remember {
                    listOf(
                        Screens.Home.route,
                        "settings",
                    )
                }

                // the state itself, never read here: the sideways search pane writes it on every keystroke, and a read at this level recomposed the whole app per key
                val queryState = rememberSaveable(stateSaver = TextFieldValue.Saver) {
                    mutableStateOf(TextFieldValue())
                }
                val onQueryChange: (TextFieldValue) -> Unit = remember(queryState) { { queryState.value = it } }

                val onSearch: (String) -> Unit = remember {
                    { searchQuery ->
                        if (searchQuery.isNotEmpty()) {
                            navController.navigate(searchRoute(searchQuery))

                            if (dataStore[PauseSearchHistoryKey] != true) {
                                lifecycleScope.launch(Dispatchers.IO) {
                                    database.query {
                                        insert(SearchHistory(query = searchQuery))
                                    }
                                }
                            }
                        }
                    }
                }

                val currentRoute by remember {
                    derivedStateOf { navBackStackEntry?.destination?.route }
                }

                // the tab lit in the bar is read off the back stack every time, never remembered:
                // a page belongs to the tab page under it, however it was reached
                val backStack by navController.currentBackStack.collectAsState()
                val selectedTabRoute by remember(navigationItems) {
                    derivedStateOf { com.swara.music.ui.component.owningTab(backStack, navigationItems) }
                }
                val tabOwnership = remember(navigationItems) {
                    com.swara.music.ui.component.TabOwnership(navigationItems)
                }
                // every page's tab is noted while it's on the stack, so the slide still knows it
                // after a tab switch has saved the page away
                SideEffect { tabOwnership.update(backStack) }

                val inSearchScreen by remember {
                    derivedStateOf {
                        currentRoute?.startsWith("search/") == true
                    }
                }
                // "module/page" while one of a module's pages is open, so a look's own bar can keep it as a tab
                val currentModulePage by remember {
                    derivedStateOf {
                        navBackStackEntry?.takeIf { false }
                            ?.arguments?.let { "${it.getString("id")}/${it.getString("page")}" }
                    }
                }
                // a phone on its side or a tablet: the mini player and the tabs share one pill along the bottom
                // Swara v2.1.7: Use stacked Two-Pill vertical Liquid Glass navigation on tablet & wide screens (matches BitChord reference)
                val wideBar: com.swara.music.ui.component.WideBar? = null
                val navOuterWidth = maxWidth.coerceAtMost(460.dp)
                val alignedSideInset = ((maxWidth - navOuterWidth) / 2f + 24.dp).coerceAtLeast(24.dp)
                val miniPill = wideBar?.miniFrame ?: com.swara.music.ui.component.MiniPillFrame(
                    start = alignedSideInset,
                    end = alignedSideInset,
                    merged = false,
                    withPrevious = true,
                )

                // the row the tabs take along the bottom: the wide bar's shrinks with a short screen
                val navRowHeight = wideBar?.rowHeight ?: NavigationBarHeight
                val navPadding = if (slimNav && wideBar == null) SlimNavBarHeight else navRowHeight

                val playerBottomSheetState = rememberBottomSheetState(
                    dismissedBound = 0.dp,
                    collapsedBound = if (wideBar != null) {
                        // level with the tabs, in the same pill
                        bottomInset + navPadding - wideBar.pillGap
                    } else {
                        bottomInset + navPadding + MiniPlayerHeight
                    },
                    expandedBound = maxHeight,
                )

                PlayerSystemBarsSync(playerBottomSheetState)

                val sharedBarRow = wideBar != null
                val playerAwareWindowInsets = remember(
                    bottomInset,
                    navRowHeight,
                    playerBottomSheetState.isDismissed,
                    sharedBarRow,
                ) {
                    var bottom = bottomInset + navRowHeight
                    // in the wide bar the mini player shares the tabs' row, so it takes no room of its own
                    if (!playerBottomSheetState.isDismissed && !sharedBarRow) bottom += MiniPlayerHeight
                    windowsInsets
                        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                        .add(WindowInsets(top = AppBarHeight, bottom = bottom))
                }
                val topAppBarScrollBehavior = appBarScrollBehavior(
                    canScroll = {
                        !inSearchScreen &&
                            (playerBottomSheetState.isCollapsed || playerBottomSheetState.isDismissed)
                    },
                )

                LaunchedEffect(navBackStackEntry) {
                    if (inSearchScreen) {
                        // navigation already decoded it, see searchRoute
                        val searchQuery = navBackStackEntry?.arguments?.getString("query").orEmpty()
                        onQueryChange(
                            TextFieldValue(
                                searchQuery,
                                TextRange(searchQuery.length)
                            )
                        )
                    } else if (navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }) {
                        onQueryChange(TextFieldValue())
                    }

                    if (navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }) {
                        if (navigationItems.fastAny { it.route == previousTab }) {
                            topAppBarScrollBehavior.state.resetHeightOffset()
                        }
                    }

                    topAppBarScrollBehavior.state.resetHeightOffset()

                    navController.currentBackStackEntry?.destination?.route?.let {
                        setPreviousTab(it)
                    }
                }

                LaunchedEffect(playerConnection) {
                    val player = playerConnection?.player ?: return@LaunchedEffect
                    if (player.currentMediaItem == null) {
                        if (!playerBottomSheetState.isDismissed) {
                            playerBottomSheetState.dismiss()
                        }
                    } else {
                        if (playerBottomSheetState.isDismissed) {
                            playerBottomSheetState.collapseSoft()
                        }
                    }
                }

                // Swara v2.7.2: Permanently prevent Mini-Player from staying stuck in isDismissed
                // when playback starts/resumes from Home hero card, search, or any transition.
                val activeMetaForSheet = playerConnection?.mediaMetadata?.collectAsState()?.value
                val isPlayingForSheet = playerConnection?.isPlaying?.collectAsState()?.value ?: false
                LaunchedEffect(activeMetaForSheet?.id, isPlayingForSheet) {
                    if ((activeMetaForSheet != null || isPlayingForSheet) && playerBottomSheetState.isDismissed) {
                        playerBottomSheetState.collapseSoft()
                    }
                }

                DisposableEffect(playerConnection, playerBottomSheetState) {
                    val player = playerConnection?.player ?: return@DisposableEffect onDispose { }
                    val listener = object : Player.Listener {
                        override fun onMediaItemTransition(
                            mediaItem: MediaItem?,
                            reason: Int,
                        ) {
                            if (mediaItem != null && playerBottomSheetState.isDismissed) {
                                playerBottomSheetState.collapseSoft()
                            }
                        }
                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            if (isPlaying && player.currentMediaItem != null && playerBottomSheetState.isDismissed) {
                                playerBottomSheetState.collapseSoft()
                            }
                        }
                    }
                    player.addListener(listener)
                    onDispose {
                        player.removeListener(listener)
                    }
                }

                var shouldShowTopBar by rememberSaveable { mutableStateOf(false) }

                LaunchedEffect(navBackStackEntry) {
                    val currentRoute = navBackStackEntry?.destination?.route
                    shouldShowTopBar = currentRoute in topLevelScreens &&
                        currentRoute != "settings" &&

                        currentRoute != Screens.Search.route &&
                        currentRoute != Screens.Home.route
                }

                val coroutineScope = rememberCoroutineScope()
                var sharedSong: SongItem? by remember {
                    mutableStateOf(null)
                }
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(Unit) {
                    if (pendingIntent != null) {
                        handleDeepLinkIntent(pendingIntent!!, navController)
                        pendingIntent = null
                    } else {
                        handleDeepLinkIntent(intent, navController)
                    }
                }

                DisposableEffect(Unit) {
                    val listener = Consumer<Intent> { intent ->
                        handleDeepLinkIntent(intent, navController)
                    }

                    addOnNewIntentListener(listener)
                    onDispose { removeOnNewIntentListener(listener) }
                }

                val currentTitleRes = remember(navBackStackEntry) {
                    when (navBackStackEntry?.destination?.route) {
                        Screens.Home.route -> R.string.music
                        Screens.Search.route -> R.string.search
                        else -> null
                    }
                }

                val pauseListenHistory by rememberPreference(PauseListenHistoryKey, defaultValue = false)
                // only whether there's any history at all: the count itself grows with every song played, and collecting it here recomposed the whole app on each song change
                val hasEvents by remember(database) { database.eventCount().map { it > 0 }.distinctUntilChanged() }.collectAsState(initial = true)
                val showHistoryButton = remember(pauseListenHistory, hasEvents) {
                    !(pauseListenHistory && !hasEvents)
                }

                val baseBg = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer

                val cropAlbumArt by rememberPreference(CropAlbumArtKey, false)
                val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
                val blurQuality by rememberEnumPreference(
                    com.swara.music.constants.BlurQualityKey,
                    com.swara.music.ui.component.DefaultBlurQuality,
                )
                val swipeToSong by rememberPreference(SwipeToSongKey, false)

                val setupCompleted by rememberPreference(com.swara.music.constants.SetupCompletedKey, false)
                var forceShowSetup by remember { mutableStateOf(false) }
                // Seeded once per process: a restored backup can say setup is done on an
                // install that has never actually shown the wizard. Kept as state because
                // finishing the wizard writes the marker and must dismiss it right away.
                var onboardedHere by remember { mutableStateOf(hasOnboardedOnThisInstall(context)) }


                CompositionLocalProvider(
                    LocalDatabase provides database,
                    LocalContentColor provides if (useDarkTheme && pureBlack) Color.White else MaterialTheme.colorScheme.onSurface,
                    com.swara.music.ui.component.LocalPlayerBottomSheetState provides playerBottomSheetState,

                    LocalPlayerConnection provides playerConnection,
                    LocalGlassState provides glassState,
                    LocalHideAppChrome provides hideAppChrome,
                    LocalDetailAccentColor provides detailAccentColor,
                    LocalArtworkColor provides themeColor,
                    LocalPlayerAwareWindowInsets provides playerAwareWindowInsets,
                    LocalDownloadUtil provides downloadUtil,
                    LocalShimmerTheme provides ShimmerTheme,
                    LocalSyncUtils provides syncUtils,
                    LocalCropAlbumArt provides cropAlbumArt,
                    LocalGridItemSize provides gridItemSize,
                    LocalSwipeToSong provides swipeToSong,
                    LocalLaunchIntro provides launchIntro,
                    com.swara.music.ui.component.LocalBlurQuality provides blurQuality,
                ) {
                    com.swara.music.ui.component.PopupSheetHost(
                        states = listOf(
                            com.swara.music.ui.component.LocalMenuState.current,
                            com.swara.music.ui.component.LocalBottomSheetPageState.current,
                            com.swara.music.ui.component.LocalZoomOutOverlayState.current,
                        ),
                    ) {
                    SwaraLocalHost(navController = navController, onOpenDeviceIntegration = { openDevicesRequests++ })
                    com.swara.music.ui.screens.devices.DeviceIntegrationOpener(requests = openDevicesRequests)
                    // a phone paired before android 17 can't reach its devices until it's allowed on the wi-fi again
                    val linkPaired = remember { !isTelevision() && com.swara.music.link.phone.PhoneLinkHost.hasPairedDevices(this@MainActivity) }
                    com.swara.music.link.AskForLocalNetwork(wanted = linkPaired, onGranted = { phoneLink.get().advertiseAgain() })
                    com.swara.music.ui.screens.update.UpdateNotificationOpener(
                        requests = openUpdateRequests,
                        onOpenDevSpace = { personIndex ->
                            navController.navigate("developer_space?person=$personIndex")
                        },
                    )
                        var welcomeModalName by remember { mutableStateOf<String?>(null) }
                        SetupWizardContainer(
                            isVisible = !setupCompleted || !onboardedHere || forceShowSetup,
                            onSetupCompleted = { username, uri ->
                                markOnboardedOnThisInstall(context)
                                onboardedHere = true
                                welcomeModalName = username.trim().ifBlank { "Sahabat Swara" }
                                coroutineScope.launch(Dispatchers.IO) {
                                    val savedUriStr = uri?.let { com.swara.music.ui.screens.profile.ProfileStore.copyPhoto(context, it) }.orEmpty()

                                    dataStore.updateData { prefs ->
                                        prefs.toMutablePreferences().apply {
                                            set(com.swara.music.constants.SetupCompletedKey, true)
                                            set(com.swara.music.constants.UsernameKey, username)
                                            if (savedUriStr.isNotEmpty()) {
                                                set(com.swara.music.constants.ProfilePicUriKey, savedUriStr)
                                            }
                                        }
                                    }
                                }
                                forceShowSetup = false
                            }
                        ) {
                            welcomeModalName?.let { welcomed ->
                                val isLightWelcome = com.swara.music.ui.theme.SwaraThemeState.isLight
                                androidx.compose.ui.window.Dialog(
                                    onDismissRequest = { welcomeModalName = null },
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(28.dp))
                                            .background(if (isLightWelcome) Color(0xF0FFFFFF) else Color(0xEB151822))
                                            .border(
                                                1.dp,
                                                if (isLightWelcome) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.16f),
                                                RoundedCornerShape(28.dp),
                                            )
                                            .padding(horizontal = 24.dp, vertical = 26.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_mochy_mark),
                                            contentDescription = null,
                                            tint = if (isLightWelcome) Color(0xFF111114) else Color.White,
                                            modifier = Modifier.size(34.dp),
                                        )
                                        Text(
                                            text = "Selamat Datang, $welcomed",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp,
                                            color = if (isLightWelcome) Color(0xFF111114) else Color.White,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        )
                                        Text(
                                            text = "Semua ruang musik, lirik, dan pengalaman Swara sudah siap untukmu.",
                                            fontSize = 13.5.sp,
                                            color = (if (isLightWelcome) Color(0xFF111114) else Color.White).copy(alpha = 0.70f),
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(CircleShape)
                                                .background(if (isLightWelcome) Color(0xFF111114) else Color.White)
                                                .clickable { welcomeModalName = null }
                                                .padding(vertical = 12.dp),
                                        ) {
                                            Text(
                                                text = "Mulai Mendengarkan",
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                color = if (isLightWelcome) Color.White else Color(0xFF111114),
                                            )
                                        }
                                    }
                                }
                            }
                            val scrollCollapseTarget = remember { mutableFloatStateOf(0f) }
                        LaunchedEffect(selectedTabRoute, currentRoute) {
                            scrollCollapseTarget.floatValue = 0f
                        }
                        val navScrollCollapse by animateFloatAsState(
                            targetValue = scrollCollapseTarget.floatValue,
                            animationSpec = spring(dampingRatio = 0.90f, stiffness = 380f),
                            label = "navScrollCollapse",
                        )
                        val navCollapseConnection = remember {
                            object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                                private var dragAcc = 0f

                                override fun onPostScroll(
                                    consumed: androidx.compose.ui.geometry.Offset,
                                    available: androidx.compose.ui.geometry.Offset,
                                    source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
                                ): androidx.compose.ui.geometry.Offset {
                                    val dy = consumed.y
                                    if (dy == 0f) return androidx.compose.ui.geometry.Offset.Zero
                                    if ((dy < 0f && dragAcc > 0f) || (dy > 0f && dragAcc < 0f)) {
                                        dragAcc = 0f
                                    }
                                    dragAcc += dy
                                    if (dragAcc < -42f && scrollCollapseTarget.floatValue < 0.5f) {
                                        scrollCollapseTarget.floatValue = 1f
                                        dragAcc = 0f
                                    } else if (dragAcc > 28f && scrollCollapseTarget.floatValue > 0.5f) {
                                        scrollCollapseTarget.floatValue = 0f
                                        dragAcc = 0f
                                    }
                                    return androidx.compose.ui.geometry.Offset.Zero
                                }
                            }
                        }
                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            topBar = {
                                AnimatedVisibility(
                                    visible = shouldShowTopBar,
                                    enter = fadeIn(animationSpec = tween(durationMillis = 300)),
                                    exit = fadeOut(animationSpec = tween(durationMillis = 200))
                                ) {
                                    Row {
                                        val profilePicStr by rememberPreference(com.swara.music.constants.ProfilePicUriKey, "")
                                        TopAppBar(
                                            navigationIcon = {},
                                            title = {
                                                Text(
                                                    text = currentTitleRes?.let { stringResource(it) } ?: "",
                                                    style = MaterialTheme.typography.titleLarge.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 24.sp
                                                    ),
                                                )
                                            },
                                            actions = {
                                                if (showHistoryButton) {
                                                    IconButton(onClick = { navController.navigate("history") }) {
                                                        if (profilePicStr.isNotEmpty()) {
                                                            coil3.compose.AsyncImage(
                                                                model = if (profilePicStr.startsWith("file://")) profilePicStr else "file://$profilePicStr",
                                                                contentDescription = stringResource(R.string.profile_label),
                                                                modifier = Modifier
                                                                    .size(32.dp)
                                                                    .clip(CircleShape),
                                                                contentScale = ContentScale.Crop
                                                            )
                                                        } else {
                                                            Icon(
                                                                painter = painterResource(R.drawable.music_history),
                                                                contentDescription = stringResource(R.string.history)
                                                            )
                                                        }
                                                    }
                                                }
                                            },
                                            scrollBehavior = topAppBarScrollBehavior,
                                            colors = TopAppBarDefaults.topAppBarColors(
                                                containerColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer,
                                                scrolledContainerColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer,
                                                titleContentColor = MaterialTheme.colorScheme.onSurface,
                                                actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.windowInsetsPadding(
                                                cutoutInsets.only(WindowInsetsSides.Start + WindowInsetsSides.End)
                                            )
                                        )
                                    }
                                }
                            },
                            bottomBar = {
                                val onNavItemClick: (Screens, Boolean) -> Unit = remember(navController, coroutineScope, topAppBarScrollBehavior, playerBottomSheetState) {
                                    { screen: Screens, isSelected: Boolean ->
                                        if (playerBottomSheetState.isExpanded) {
                                            playerBottomSheetState.collapseSoft()
                                        }
                                        navController.onTabTapped(screen, isSelected) {
                                            coroutineScope.launch {
                                                topAppBarScrollBehavior.state.resetHeightOffset()
                                            }
                                        }
                                    }
                                }

                                // Two quick taps on Search open its field, ready to type. (A hold used
                                // to open song recognition, whose page is gone: it crashed the app.)
                                val onSearchDoubleTap: () -> Unit = remember(navController) {
                                    { navController.requestSearchFocus() }
                                }

                                val navBarTotalHeight = bottomInset + navRowHeight

                                if (currentRoute != "wrapped" && currentRoute != "update") {

                                    val detailAccent = LocalDetailAccentColor.current.value
                                    val isLightNow = com.swara.music.ui.theme.SwaraThemeState.isLight
                                    val navScrimTint by androidx.compose.animation.animateColorAsState(
                                        targetValue = detailAccent ?: if (isLightNow) MaterialTheme.colorScheme.background else Color.Black,
                                        animationSpec = tween(350),
                                        label = "navScrimTint"
                                    )

                                    Box {

                                        // Swara v2.7.2: Bottom white fog behind bottom nav removed (progressive blur top header only)

                                        if (!hideAppChrome.value) {
                                        // the bar slides away as the player opens, every piece of it together
                                        val barMotion = Modifier
                                            .align(Alignment.BottomCenter)
                                            .widthIn(max = 460.dp)
                                            .launchRise(order = 3)
                                            .height(bottomInset + navPadding)
                                            .graphicsLayer {
                                                val progress = playerBottomSheetState.progress.coerceIn(0f, 1f)
                                                val sc = navScrollCollapse * (1f - progress)
                                                // Smooth Liquid Glass morph into the 3-pill inline capsule on scroll down
                                                val smoothSc = (sc * sc * (3f - 2f * sc)).coerceIn(0f, 1f)
                                                translationY = navBarTotalHeight.toPx() * progress + (smoothSc * 14.dp.toPx())
                                                scaleX = 1f - (smoothSc * 0.06f)
                                                scaleY = 1f - (smoothSc * 0.06f)
                                                alpha = (1f - progress / 0.55f).coerceIn(0f, 1f) * (1f - smoothSc * 1.65f).coerceIn(0f, 1f)
                                            }
                                        // the wide pill shrinks onto the tabs while nothing is playing, read while laying out
                                        val withPlayer = animateFloatAsState(
                                            targetValue = if (playerBottomSheetState.isDismissed) 0f else 1f,
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
                                            label = "wideBarWithPlayer",
                                        )
                                        val withPlayerNow = remember(withPlayer) { { withPlayer.value } }

                                        if (wideBar != null) {
                                            com.swara.music.ui.component.WideBarBackground(
                                                bar = wideBar,
                                                withPlayer = withPlayerNow,
                                                pureBlack = pureBlack,
                                                modifier = barMotion.fillMaxWidth(),
                                            )
                                        }

                                        CompositionLocalProvider(com.swara.music.ui.component.LocalMiniPillFrame provides miniPill) {
                                            BottomSheetPlayer(
                                                state = playerBottomSheetState,
                                                navController = navController,
                                                pureBlack = pureBlack,
                                                // Swara v2.1.7: Fade collapsed Mini Player as LiquidGlassCollapsedRow morphs in (no double mini player)
                                                modifier = Modifier
                                                    .launchRise(order = 3)
                                                    .graphicsLayer {
                                                        val progress = playerBottomSheetState.progress.coerceIn(0f, 1f)
                                                        if (progress < 0.14f && navScrollCollapse > 0.01f) {
                                                            val openShare = (progress / 0.14f).coerceIn(0f, 1f)
                                                            val collapsedFade = (1f - navScrollCollapse * 1.8f).coerceIn(0f, 1f)
                                                            alpha = collapsedFade + (1f - collapsedFade) * openShare
                                                        }
                                                    },
                                            )
                                        }

                                        if (wideBar != null) {
                                            com.swara.music.ui.component.WideBarTabs(
                                                bar = wideBar,
                                                withPlayer = withPlayerNow,
                                                navigationItems = navigationItems,
                                                selectedTabRoute = selectedTabRoute,
                                                onItemClick = onNavItemClick,
                                                onSearchDoubleTap = onSearchDoubleTap,
                                                modifier = barMotion.fillMaxWidth(),
                                            )
                                        } else {
                                            AppNavigationBar(
                                                navigationItems = navigationItems,
                                                currentRoute = currentRoute,
                                                selectedTabRoute = selectedTabRoute,
                                                onItemClick = onNavItemClick,
                                                pureBlack = pureBlack,
                                                slimNav = slimNav,
                                                onSearchDoubleTap = onSearchDoubleTap,
                                                currentPage = currentModulePage,
                                                onOpenRoute = { route ->
                                                    if (playerBottomSheetState.isExpanded) playerBottomSheetState.collapseSoft()
                                                    navController.navigateToTab(route)
                                                },
                                                obscured = { playerBottomSheetState.progress > 0.001f },
                                                modifier = barMotion,
                                            )
                                        }
                                        // Dynamic Liquid Glass 3-pill collapsed bar revealed smoothly on scroll down
                                        val activeScreenIcon = remember(selectedTabRoute, navigationItems) {
                                            navigationItems.firstOrNull { it.route == selectedTabRoute }?.iconIdActive
                                                ?: R.drawable.ic_ph_house_fill
                                        }
                                        if (navScrollCollapse > 0.04f && !playerBottomSheetState.isExpanded) {
                                            com.swara.music.ui.component.LiquidGlassCollapsedRow(
                                                activeTabIcon = activeScreenIcon,
                                                onActiveTabClick = {
                                                    scrollCollapseTarget.floatValue = 0f
                                                },
                                                onSearchClick = {
                                                    scrollCollapseTarget.floatValue = 0f
                                                    navController.navigateToTab(Screens.Search.route)
                                                },
                                                onOpenPlayer = {
                                                    if (!playerBottomSheetState.isDismissed) {
                                                        playerBottomSheetState.expandSoft()
                                                    }
                                                },
                                                pureBlack = pureBlack,
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .widthIn(max = 460.dp)
                                                    .fillMaxWidth()
                                                    .padding(bottom = bottomInset + 8.dp)
                                                    .graphicsLayer {
                                                        val progress = playerBottomSheetState.progress.coerceIn(0f, 1f)
                                                        val raw = ((navScrollCollapse - 0.08f) / 0.92f).coerceIn(0f, 1f)
                                                        val show = (raw * raw * (3f - 2f * raw)) * (1f - progress)
                                                        alpha = show
                                                        translationY = (1f - show) * 10.dp.toPx()
                                                        scaleX = 0.95f + 0.05f * show
                                                        scaleY = 0.95f + 0.05f * show
                                                    },
                                            )
                                        }
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(navCollapseConnection)
                                .nestedScroll(topAppBarScrollBehavior.nestedScrollConnection)
                        ) {
                            Row(Modifier.fillMaxSize()) {
                                Box(
                                    Modifier
                                        .weight(1f)

                                        .graphicsLayer {
                                            val p = if (BackgroundZoomOnExpand) {
                                                playerBottomSheetState.progress.coerceIn(0f, 1f)
                                            } else 0f
                                            if (p > 0.001f) {
                                                val scale = 1f - 0.06f * p
                                                scaleX = scale
                                                scaleY = scale

                                                alpha = ((1f - p) / 0.25f).coerceIn(0f, 1f)
                                                // While the player slides over it the app behind
                                                // doesn't change, but the zoom made it redraw in
                                                // full every frame - every image, every text glyph
                                                // re-rasterised at the new scale, its own glass
                                                // blurs. Kept in a layer, it is drawn once and the
                                                // zoom and fade move that. Not once the player is
                                                // fully open: at alpha 0 it isn't drawn at all.
                                                if (p < 0.999f) {
                                                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                                                }
                                            }

                                        }
                                ) {

                                    // from the moment the player starts to open, not only once it's
                                    // all the way up. While the sheet moves, the app behind is kept
                                    // in one cached layer (above); anything still animating in it -
                                    // the hero's video, the gacha's drift, the playing bars - made
                                    // that whole layer render again on each of its frames, all
                                    // through the open and the close
                                    val appContentObscured = remember(playerBottomSheetState) {
                                        derivedStateOf { playerBottomSheetState.progress > 0.001f }
                                    }
                                    SharedTransitionLayout {
                                    CompositionLocalProvider(
                                        LocalSharedTransitionScope provides this,
                                        LocalAppContentObscured provides appContentObscured,
                                        // a module page standing in for one of mochy's opens things the way the page it replaces would
                                    ) {
                                    // the settings list stays at the left of a wide screen while its pages open beside it
                                    val settingsPane = isWideLayout() &&
                                        com.swara.music.ui.screens.settings.showsSettingsPane(backStack, currentRoute)
                                    // one glass capture for both panes so the bar frosts what's under it, clear of a sideways phone's side nav bar (its shown size, so hiding it moves nothing)
                                    Row(
                                        Modifier
                                            .fillMaxSize()
                                            .windowInsetsPadding(WindowInsets.stableSystemBars.only(WindowInsetsSides.Horizontal))
                                            .glassRoot(glassState, isActive = { true })
                                    ) {
                                    if (settingsPane) {
                                        com.swara.music.ui.screens.settings.SettingsListPane(
                                            navController = navController,
                                            selectedRoute = com.swara.music.ui.screens.settings.settingsPaneSelection(backStack),
                                        )
                                    }
                                    // on its side the search field and its history stay at the left while the categories or results change beside it
                                    if (com.swara.music.ui.utils.isLandscapeLayout() &&
                                        com.swara.music.ui.screens.search.showsSearchPane(currentRoute)
                                    ) {
                                        com.swara.music.ui.screens.search.SearchSidePane(
                                            navController = navController,
                                            currentRoute = currentRoute,
                                            query = queryState,
                                            onQueryChange = onQueryChange,
                                            pureBlack = pureBlack,
                                        )
                                    }
                                    NavHost(
                                        navController = navController,
                                        startDestination = when (tabOpenedFromShortcut ?: defaultOpenTab) {
                                            NavigationTab.HOME -> Screens.Home
                                            NavigationTab.SEARCH -> Screens.Search
                                            else -> Screens.Home
                                        }.route,

                                        // each page slides by the tab it belongs to, not by its own route: an
                                        // album open in the Library moves like the Library when you switch tabs
                                        enterTransition = {
                                            defaultMotionEnter {
                                                val stack = navController.currentBackStack.value
                                                val currentRouteIndex = tabOwnership.indexOf(targetState, stack)
                                                val previousRouteIndex = tabOwnership.indexOf(initialState, stack)

                                                if (currentRouteIndex == -1 || currentRouteIndex >= previousRouteIndex)
                                                    slideInHorizontally { it / 8 } + fadeIn(tween(200))
                                                else
                                                    slideInHorizontally { -it / 8 } + fadeIn(tween(200))
                                            }
                                        },

                                        exitTransition = {
                                            defaultMotionExit {
                                                val stack = navController.currentBackStack.value
                                                val currentRouteIndex = tabOwnership.indexOf(initialState, stack)
                                                val targetRouteIndex = tabOwnership.indexOf(targetState, stack)

                                                if (targetRouteIndex == -1 || targetRouteIndex >= currentRouteIndex)
                                                    slideOutHorizontally { -it / 8 } + fadeOut(tween(200))
                                                else
                                                    slideOutHorizontally { it / 8 } + fadeOut(tween(200))
                                            }
                                        },

                                        popEnterTransition = {
                                            defaultMotionEnter {
                                                val stack = navController.currentBackStack.value
                                                val currentRouteIndex = tabOwnership.indexOf(targetState, stack)
                                                val previousRouteIndex = tabOwnership.indexOf(initialState, stack)

                                                if (previousRouteIndex != -1 && previousRouteIndex < currentRouteIndex)
                                                    slideInHorizontally { it / 8 } + fadeIn(tween(200))
                                                else
                                                    slideInHorizontally { -it / 8 } + fadeIn(tween(200))
                                            }
                                        },

                                        popExitTransition = {
                                            defaultMotionExit {
                                                val stack = navController.currentBackStack.value
                                                val currentRouteIndex = tabOwnership.indexOf(initialState, stack)
                                                val targetRouteIndex = tabOwnership.indexOf(targetState, stack)

                                                if (currentRouteIndex != -1 && currentRouteIndex < targetRouteIndex)
                                                    slideOutHorizontally { -it / 8 } + fadeOut(tween(200))
                                                else
                                                    slideOutHorizontally { it / 8 } + fadeOut(tween(200))
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        navigationBuilder(
                                            navController = navController,
                                            scrollBehavior = topAppBarScrollBehavior,
                                            activity = this@MainActivity,
                                            snackbarHostState = snackbarHostState
                                        )
                                    }
                                    }
                                    }
                                    }
                                }
                            }
                        }
                    }
                    }

                    val zoomSheetState = com.swara.music.ui.component.LocalZoomOutOverlayState.current

                    // action feedback ("Added to Queue", "Undo"...) drops in over the sheets too
                    com.swara.music.ui.component.TopToastHost()

                    // "share song" from any menu opens here, over the app and the player
                    com.swara.music.ui.player.share.song.SongShareHost()

                    // Swara v2.1.14: Auto-show frosted-glass "Siap Dipasang" prompt when background APK download finishes
                    val bgUpdateState by com.swara.music.core.updater.SwaraBackgroundUpdater.state.collectAsState()
                    val bgUpdateCtx = LocalContext.current
                    LaunchedEffect(bgUpdateState) {
                        val ready = bgUpdateState as? com.swara.music.core.updater.BackgroundUpdateState.ReadyToInstall
                        if (ready != null && !ready.promptShown) {
                            com.swara.music.core.updater.SwaraBackgroundUpdater.markPromptShown()
                            zoomSheetState.show(
                                frostedBlur = true,
                                buttonBar = {
                                    com.swara.music.ui.screens.update.SheetPrimaryButton(
                                        text = "Pasang Sekarang",
                                        onClick = {
                                            zoomSheetState.dismiss()
                                            com.swara.music.core.updater.installApk(bgUpdateCtx, ready.file)
                                        },
                                    )
                                },
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 14.dp, bottom = 8.dp),
                                ) {
                                    Text(
                                        text = "Pembaruan Siap Dipasang",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Swara ${ready.release.version} selesai diunduh di latar belakang. Ketuk Pasang Sekarang untuk memperbarui.",
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    HomeUpdatePrompt(currentRoute = currentRoute)

                    sharedSong?.let { song ->
                        playerConnection?.let {
                            Dialog(
                                onDismissRequest = { sharedSong = null },
                                properties = DialogProperties(usePlatformDefaultWidth = false),
                            ) {
                                Surface(
                                    modifier = Modifier.padding(24.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    color = AlertDialogDefaults.containerColor,
                                    tonalElevation = AlertDialogDefaults.TonalElevation,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        YouTubeSongMenu(
                                            song = song,
                                            navController = navController,
                                            onDismiss = { sharedSong = null },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    LaunchIntroOverlay(
                        state = launchIntro,
                        essentialsReady = playerConnection != null && themeSettled,
                    )

                }
            }
        }
    }

    // fastest mode at the current screen size; android 15+ needs it too, left alone it kept lyrics and the turntable at 60hz on 120hz phones
    @Suppress("DEPRECATION")
    private fun highRefreshModeId(): Int {
        return try {
            val display = window.windowManager.defaultDisplay
            val current = display.mode
            display.supportedModes
                .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
                .maxByOrNull { it.refreshRate }
                ?.modeId ?: 0
        } catch (e: Exception) {
            0
        }
    }

    // reads the sheet state here, so its flips don't recompose the whole app root
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun PlayerSystemBarsSync(state: BottomSheetState) {
        // The open player hides the navigation bar: gone once the sheet sits at the top,
        // back as soon as it heads down - not whenever it stops sitting exactly at the top
        // (a resize it is catching up with), which brought the bar back over the open player.
        val playerOpen = state.isExpanded
        val playerHeadingDown = !state.isExpandedOrExpanding
        // the status bar goes too when customize's top bar is off, on every player style
        val (statusBarShown) = rememberPreference(com.swara.music.constants.PlayerStatusBarKey, defaultValue = com.swara.music.constants.PlayerStatusBarDefault)
        // the full video mode fills the screen sideways, a status bar down one side of it would cut into the picture
        val (playerStyle) = com.swara.music.utils.rememberEnumPreference(
            com.swara.music.constants.PlayerStyleKey,
            com.swara.music.constants.PlayerStyle.FLAGSHIP,
        )
        // and the bedside is a clock on the nightstand, a row of notifications over it would only glow in the dark
        val portrait = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT
        // on its side the phone has little height to spare, so every style gets the whole of it
        val hideStatusBar = !statusBarShown || playerStyle == com.swara.music.constants.PlayerStyle.VIDEO || playerStyle.isBedside
        // customize's bottom bar brings the navigation bar back, except where it would cut into the video or glow by the bed
        val (navBarShown) = rememberPreference(com.swara.music.constants.PlayerNavBarKey, defaultValue = com.swara.music.constants.PlayerNavBarDefault)
        val hideNavBar = !navBarShown || playerStyle == com.swara.music.constants.PlayerStyle.VIDEO || playerStyle.isBedside
        // Back in the app (from Home, the recents, a dialog) it's hidden again: with
        // gesture navigation a swipe from the bottom brings it back for good (see
        // playerNavBarBehavior).
        val windowFocused = LocalWindowInfo.current.isWindowFocused
        val globalHideNavBar = !navBarShown || (playerOpen && hideNavBar)
        val globalHideStatusBar = !statusBarShown || ((state.isExpanded || (state.isExpandedOrExpanding && state.progress > StatusBarLeavesAt)) && hideStatusBar)
        LaunchedEffect(globalHideNavBar, windowFocused) {
            val controller = WindowCompat.getInsetsController(window, window.decorView.rootView)
            if (globalHideNavBar) {
                controller.systemBarsBehavior = window.playerNavBarBehavior()
                controller.hide(WindowInsetsCompat.Type.navigationBars())
            } else {
                controller.show(WindowInsetsCompat.Type.navigationBars())
            }
        }
        LaunchedEffect(globalHideStatusBar, windowFocused) {
            val controller = WindowCompat.getInsetsController(window, window.decorView.rootView)
            if (globalHideStatusBar) {
                controller.systemBarsBehavior = window.playerNavBarBehavior()
                controller.hide(WindowInsetsCompat.Type.statusBars())
            } else {
                controller.show(WindowInsetsCompat.Type.statusBars())
            }
        }
        LaunchedEffect(hideStatusBar, portrait) {
            window.drawUnderCutout(!portrait || hideStatusBar)
        }
        val navBarsShown = WindowInsets.areNavigationBarsVisible
        LaunchedEffect(globalHideNavBar, navBarsShown) {
            if (!globalHideNavBar || !navBarsShown) return@LaunchedEffect
            delay(2_500)
            WindowCompat.getInsetsController(window, window.decorView.rootView)
                .hide(WindowInsetsCompat.Type.navigationBars())
        }
        val statusBarsShown = WindowInsets.areStatusBarsVisible
        LaunchedEffect(globalHideStatusBar, statusBarsShown) {
            if (!globalHideStatusBar || !statusBarsShown) return@LaunchedEffect
            delay(2_500)
            WindowCompat.getInsetsController(window, window.decorView.rootView)
                .hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    // copies the animation, element blur and cover rounding settings where draw code and the animation scale read them, the moment they're saved
    private fun followLookSettings() {
        lifecycleScope.launch {
            dataStore.data
                .map { prefs ->
                    LookSettings(
                        animations = prefs[com.swara.music.constants.EnableElementBlurAnimatorKey] ?: true,
                        speed = prefs[com.swara.music.constants.AnimationSpeedKey] ?: 1f,
                        elementBlur = prefs[com.swara.music.constants.ElementBlurKey] ?: true,
                        coverRadius = prefs[com.swara.music.constants.ThumbnailCornerRadiusKey] ?: 25f,
                    )
                }
                .distinctUntilChanged()
                .collect { look ->
                    com.swara.music.ui.utils.AppMotion.enabled = look.animations
                    com.swara.music.ui.utils.AppMotion.speed = look.speed
                    com.swara.music.ui.utils.AppMotion.elementBlur = look.elementBlur
                    val r = look.coverRadius.coerceIn(0f, 45f)
                    com.swara.music.ui.component.HomeCardCornerRadius = r.dp
                    com.swara.music.constants.GridThumbnailCornerRadius = (r * 0.6f).coerceIn(0f, 28f).dp
                    com.swara.music.constants.ThumbnailCornerRadius = (r * 0.35f).coerceIn(0f, 16f).dp
                }
        }
    }

    private data class LookSettings(val animations: Boolean, val speed: Float, val elementBlur: Boolean, val coverRadius: Float)

    // people who had the old lyrics shader switch off land on the matching shaderless lyric style, once
    private fun moveOffOldLyricsShaderSwitch() {
        if (dataStore[com.swara.music.constants.LyricsWaveAnimationKey] != false) return
        lifecycleScope.launch(Dispatchers.IO) {
            dataStore.edit { prefs ->
                if (prefs[com.swara.music.constants.LyricsWaveAnimationKey] != false) return@edit
                val stored = prefs[com.swara.music.constants.LyricsMotionStyleKey]
                val style = com.swara.music.constants.LyricsMotionStyle.entries.firstOrNull { it.name == stored }
                    ?: com.swara.music.constants.LyricsMotionStyle.MOTION
                prefs[com.swara.music.constants.LyricsMotionStyleKey] = style.withoutShader.name
                prefs.remove(com.swara.music.constants.LyricsWaveAnimationKey)
            }
        }
    }

    /** Audio files shared to Mochy from another app or a file manager are imported as local songs. */
    private fun importSharedAudio(intent: Intent): Boolean {
        if (intent.action != Intent.ACTION_SEND && intent.action != Intent.ACTION_SEND_MULTIPLE) return false
        val uris = if (intent.action == Intent.ACTION_SEND) {
            listOfNotNull(androidx.core.content.IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, android.net.Uri::class.java))
        } else {
            androidx.core.content.IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, android.net.Uri::class.java).orEmpty()
        }
        if (uris.isEmpty()) return false
        // handled once: the activity being recreated would otherwise import them again
        intent.action = null
        intent.removeExtra(Intent.EXTRA_STREAM)
        lifecycle.coroutineScope.launch {
            var done = 0
            for (uri in uris) {
                try {
                    com.swara.music.importer.importSharedAudio(applicationContext, database, uri)
                    done++
                } catch (e: Exception) {
                    reportException(e)
                }
            }
            com.swara.music.ui.component.TopToaster.show(
                if (done == 0) "Couldn't import that" else "Imported $done song${if (done != 1) "s" else ""} to Mochy",
            )
        }
        return true
    }

    private fun handleDeepLinkIntent(intent: Intent, navController: NavHostController) {
        // the device link's notification opens its sheet
        if (intent.action == com.swara.music.link.phone.PhoneLinkService.ActionOpenTvLink) {
            intent.action = null
            openDevicesRequests++
            return
        }
        if (importSharedAudio(intent)) return
        val uri = intent.data ?: intent.extras?.getString(Intent.EXTRA_TEXT)?.toUri() ?: return
        intent.data = null
        intent.removeExtra(Intent.EXTRA_TEXT)
        val coroutineScope = lifecycle.coroutineScope



        when (val path = uri.pathSegments.firstOrNull()) {
            "playlist" -> uri.getQueryParameter("list")?.let { playlistId ->
                if (playlistId.startsWith("OLAK5uy_")) {
                    coroutineScope.launch(Dispatchers.IO) {
                        YouTube.albumSongs(playlistId).onSuccess { songs ->
                            songs.firstOrNull()?.album?.id?.let { browseId ->
                                withContext(Dispatchers.Main) {
                                    navController.navigate("album/$browseId")
                                }
                            }
                        }.onFailure { reportException(it) }
                    }
                } else {
                    navController.navigate("online_playlist/$playlistId")
                }
            }

            "browse" -> uri.lastPathSegment?.let { browseId ->
                navController.navigate("album/$browseId")
            }

            "channel", "c" -> uri.lastPathSegment?.let { artistId ->
                navController.navigate("artist/$artistId")
            }

            "search" -> {
                uri.getQueryParameter("q")?.let {
                    navController.navigate(searchRoute(it))
                }
            }

            else -> {
                val videoId = when {
                    path == "watch" -> uri.getQueryParameter("v")
                    uri.host == "youtu.be" -> uri.pathSegments.firstOrNull()
                    else -> null
                }

                val playlistId = uri.getQueryParameter("list")

                if (videoId != null) {
                    coroutineScope.launch(Dispatchers.IO) {
                        YouTube.queue(listOf(videoId), playlistId).onSuccess { queue ->
                            withContext(Dispatchers.Main) {
                                playerConnection?.playQueue(
                                    YouTubeQueue(
                                        WatchEndpoint(videoId = queue.firstOrNull()?.id, playlistId = playlistId),
                                        queue.firstOrNull()?.toMediaMetadata()
                                    )
                                )
                            }
                        }.onFailure {
                            reportException(it)
                        }
                    }
                } else if (playlistId != null) {
                    coroutineScope.launch(Dispatchers.IO) {
                        YouTube.queue(null, playlistId).onSuccess { queue ->
                            val firstItem = queue.firstOrNull()
                            withContext(Dispatchers.Main) {
                                playerConnection?.playQueue(
                                    YouTubeQueue(
                                        WatchEndpoint(videoId = firstItem?.id, playlistId = playlistId),
                                        firstItem?.toMediaMetadata()
                                    )
                                )
                            }
                        }.onFailure {
                            reportException(it)
                        }
                    }
                }
            }
        }
    }

    @SuppressLint("ObsoleteSdkInt")
    private fun setSystemBarAppearance(isDark: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView.rootView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            window.statusBarColor = (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            window.navigationBarColor = (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
        }
    }
}

val LocalDatabase = staticCompositionLocalOf<MusicDatabase> { error("No database provided") }
val LocalPlayerConnection = staticCompositionLocalOf<PlayerConnection?> { error("No PlayerConnection provided") }
val LocalGlassState = staticCompositionLocalOf<GlassState?> { null }

/**
 * True while the app's screens are entirely covered (the player fully open). Animations that run
 * on their own forever - a playing indicator's bars, Home's hero video and gacha drift - wait it
 * out instead of drawing frames nobody can see. Only provided around the app's screens; the player
 * itself never sees it set.
 */
val LocalAppContentObscured = staticCompositionLocalOf<androidx.compose.runtime.State<Boolean>> { AppContentNeverObscured }

private object AppContentNeverObscured : androidx.compose.runtime.State<Boolean> {
    override val value: Boolean get() = false
}

val LocalHideAppChrome = staticCompositionLocalOf { mutableStateOf(false) }

private const val UpdateSnoozeWindowMillis = 24L * 60L * 60L * 1000L

@Composable
private fun HomeUpdatePrompt(currentRoute: String?) {
    if (currentRoute != null && currentRoute != Screens.Home.route && currentRoute != Screens.Library.route && currentRoute != Screens.Search.route) return
    val (noticeHidden) = rememberPreference(com.swara.music.constants.HideUpdateNoticeKey, defaultValue = false)
    if (noticeHidden) return

    val updateState by com.swara.music.ui.screens.update.rememberUpdateState()
    val (snoozedAt, setSnoozedAt) = rememberPreference(
        com.swara.music.constants.UpdatePromptSnoozedAtKey,
        defaultValue = 0L,
    )
    val (userName) = rememberPreference(com.swara.music.constants.UsernameKey, "")

    var dismissed by rememberSaveable { mutableStateOf(false) }

    val release = (updateState as? com.swara.music.core.updater.UpdateState.Available)?.release
    val ctx = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(release?.tag) {
        if (release != null) {
            com.swara.music.ui.screens.update.maybeNotifyUpdate(ctx, release)
        }
    }
    val snoozeExpired = System.currentTimeMillis() - snoozedAt > UpdateSnoozeWindowMillis
    val bgUpdateState by com.swara.music.core.updater.SwaraBackgroundUpdater.state.collectAsState()
    val alreadyDownloadingOrReady = release != null && (
        bgUpdateState is com.swara.music.core.updater.BackgroundUpdateState.Downloading ||
            bgUpdateState is com.swara.music.core.updater.BackgroundUpdateState.ReadyToInstall ||
            com.swara.music.core.updater.isDownloaded(ctx, release)
        )

    if (release != null && snoozeExpired && !dismissed && !alreadyDownloadingOrReady) {
        com.swara.music.ui.screens.update.UpdatePromptSheet(
            release = release,
            userName = userName,
            onSnooze = {
                setSnoozedAt(System.currentTimeMillis())
                dismissed = true
            },
            onDismiss = { dismissed = true },
        )
    }
}
val LocalPlayerAwareWindowInsets = staticCompositionLocalOf<WindowInsets> { error("No WindowInsets provided") }
val LocalDownloadUtil = staticCompositionLocalOf<DownloadUtil> { error("No DownloadUtil provided") }
val LocalSyncUtils = staticCompositionLocalOf<SyncUtils> { error("No SyncUtils provided") }
val LocalCropAlbumArt = compositionLocalOf { false }
val LocalGridItemSize = compositionLocalOf { GridItemSize.BIG }
val LocalSwipeToSong = compositionLocalOf { false }
val LocalIsPlayerExpanded = compositionLocalOf { false }

/**
 * Colour extracted from the current track's artwork.
 *
 * Exposed so Material 3 surfaces in the player can be seeded from the music rather than the device
 * wallpaper - which is the whole point of the M3 player styles.
 */
val LocalArtworkColor = androidx.compose.runtime.compositionLocalOf { DefaultThemeColor }

val LocalDetailAccentColor = staticCompositionLocalOf<androidx.compose.runtime.MutableState<Color?>> {
    androidx.compose.runtime.mutableStateOf(null)
}

/**
 * How the navigation bar hidden under the open player comes back. The transient mode (a swipe
 * shows it over the player for a moment) is the nicer one, but with gesture navigation the system
 * turns the back gesture off while a bar is hidden that way: the first back swipe only brought the
 * bar in, and for many the open player looked impossible to close. The default mode keeps the
 * back gesture working with the bar hidden, so gesture navigation gets that one; buttons (a bar
 * you can tap) keep the transient mode. Gesture navigation is told apart by the bar having
 * nothing tappable in it - known for certain from Android 11, where the hidden bar's insets can
 * be read.
 */
// how far open the player is when its status bar starts sliding away
private const val StatusBarLeavesAt = 0.82f

// with the status bar hidden android 9 to 14 paints a notched phone's camera strip black unless the window may draw there
private fun android.view.Window.drawUnderCutout(on: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
    val mode = if (on) {
        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    } else {
        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
    }
    if (attributes.layoutInDisplayCutoutMode == mode) return
    attributes = attributes.apply { layoutInDisplayCutoutMode = mode }
}

private fun android.view.Window.playerNavBarBehavior(): Int {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val tappable = androidx.core.view.ViewCompat.getRootWindowInsets(decorView)
            ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.tappableElement())
        if (tappable != null && tappable.left == 0 && tappable.right == 0 && tappable.bottom == 0) {
            return WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        }
    }
    return WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
}


@Composable
private fun SwaraLocalHost(
    navController: NavHostController,
    onOpenDeviceIntegration: () -> Unit,
) {
    val setupCompleted by rememberPreference(com.swara.music.constants.SetupCompletedKey, false)

    val recapTick by com.swara.music.utils.SwaraAppState.recapTrigger.collectAsState()
    LaunchedEffect(recapTick, setupCompleted) {
        if (recapTick > 0 && setupCompleted) {
            runCatching { navController.navigate(Screens.Settings.route) { launchSingleTop = true } }
        }
    }

    val deviceTick by com.swara.music.utils.SwaraAppState.deviceIntegrationTrigger.collectAsState()
    LaunchedEffect(deviceTick) {
        if (deviceTick > 0) {
            com.swara.music.utils.SwaraAppState.consumeDeviceIntegration()
            onOpenDeviceIntegration()
        }
    }
}
