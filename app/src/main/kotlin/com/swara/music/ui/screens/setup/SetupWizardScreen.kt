package com.swara.music.ui.screens.setup

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.mutableIntStateOf
import com.swara.music.LocalDatabase
import com.swara.music.ui.component.TopToaster
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.swara.music.R
import com.swara.music.constants.CrossmixMode
import com.swara.music.constants.CrossmixModeKey
import com.swara.music.constants.DisableAiFilterKey
import com.swara.music.constants.DisableBlurKey
import com.swara.music.constants.DefaultTransitionMode
import com.swara.music.importer.account.AccountImportState
import com.swara.music.importer.account.AccountService
import com.swara.music.ui.screens.settings.importsync.onSignInTick
import com.swara.music.ui.screens.settings.importsync.CaptureWebContent
import com.swara.music.ui.screens.settings.importsync.YouTubeLoginWebContent
import com.swara.music.ui.screens.settings.importsync.clearWebSession
import com.swara.music.ui.screens.setup.onboarding.BehindScale
import com.swara.music.ui.screens.setup.onboarding.BlurCapability
import com.swara.music.ui.screens.setup.onboarding.BlurWarningPage
import com.swara.music.ui.screens.setup.onboarding.BrowserSpring
import com.swara.music.ui.screens.setup.onboarding.ImportModePage
import com.swara.music.ui.screens.setup.onboarding.LastOnePage
import com.swara.music.ui.screens.setup.onboarding.Onb
import com.swara.music.ui.screens.setup.onboarding.OnboardingArtistPickerStep
import com.swara.music.ui.screens.setup.onboarding.OnboardingBrowserSheet
import com.swara.music.ui.screens.setup.onboarding.ProfilePage
import com.swara.music.ui.screens.setup.onboarding.ProviderListPage
import com.swara.music.ui.screens.setup.onboarding.ProviderSetupPage
import com.swara.music.ui.screens.setup.onboarding.RestoringPage
import com.swara.music.ui.screens.setup.onboarding.SyncOptionsPage
import com.swara.music.ui.screens.setup.onboarding.WhatToSyncPage
import com.swara.music.utils.rememberEnumPreference
import com.swara.music.utils.rememberPreference
import com.swara.music.viewmodels.OnboardingViewModel
import com.swara.music.viewmodels.TransferStep
import com.swara.music.viewmodels.TransferViewModel
import com.swara.music.viewmodels.YouTubeSyncChoices
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.swara.music.ui.component.backdropClick
import com.swara.music.ui.component.SheetHandleRow
import com.swara.music.ui.component.SwaraGlassBackButton
import com.swara.music.ui.component.isSwaraIndonesian
import com.swara.music.ui.component.swaraLiquidGlass

private enum class Step {
    Welcome, ImportAsk, StartFreshAccount, ArtistPicker, ImportMode, Restoring, Providers, ProviderSetup, WhatToSync, SyncOptions,
    Profile, BlurWarning, LastOne,
}

/** pages that play once and move on by themselves, back never returns to them */
private val AutoSteps = setOf(Step.Restoring)

/** the onboarding flow: welcome, import or sync, sign in, playlists, profile card, hello, blur warning, last one, done */
@Composable
fun SetupWizardScreen(
    onComplete: (String, Uri?) -> Unit,
    onDrag: (Float) -> Unit,
    onDragRelease: () -> Unit,
) {
    val vm: OnboardingViewModel = hiltViewModel()
    val scope = rememberCoroutineScope()

    val history = remember { mutableStateListOf(Step.Welcome) }
    var forward by remember { mutableStateOf(true) }
    val step = history.last()

    LaunchedEffect(Unit) { vm.reset() }

    fun go(next: Step, replaceCurrent: Boolean = false) {
        forward = true
        if (replaceCurrent && history.size > 1) history.removeAt(history.lastIndex)
        history.add(next)
    }

    var showDeviceTransfer by remember { mutableStateOf(false) }

    // ---- profile ----
    var username by rememberSaveable { mutableStateOf("") }
    var profilePicUri by remember { mutableStateOf<Uri?>(null) }

    fun finishOnboarding() {
        vm.saveCard()
        vm.closeProvider()
        onComplete(username.trim(), profilePicUri)
    }
    var selectedUncroppedUri by remember { mutableStateOf<Uri?>(null) }
    var lastPickedUri by remember { mutableStateOf<Uri?>(null) }
    var prefilled by remember { mutableStateOf(false) }
    var isLeavingWelcome by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picked ->
        if (picked != null) {
            lastPickedUri = picked
            selectedUncroppedUri = picked
        }
    }
    fun openPhotoPicker() = photoPicker.launch(
        androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    )

    // ---- import ----
    var backupError by remember { mutableStateOf<String?>(null) }
    val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val error = vm.importBackup(uri)
                backupError = error
                if (error == null) finishOnboarding()
            }
        }
    }

    // ---- previous data: a whole export from the old app or another phone ----
    val transfer: TransferViewModel = hiltViewModel()
    val importStep by transfer.import.collectAsState()
    val transferManifest by transfer.manifest.collectAsState()
    var waitingForPermission by remember { mutableStateOf<Uri?>(null) }
    fun startRestoring(uri: Uri) {
        transfer.importFrom(uri)
        go(Step.Restoring)
    }
    // local songs come back through the phone's music library, so ask first; a no still imports everything else
    val audioPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        waitingForPermission?.let { uri ->
            waitingForPermission = null
            startRestoring(uri)
        }
    }
    val transferPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                transfer.check(uri)
                    .onSuccess { manifest ->
                        if (transfer.wantsAudioPermission(manifest)) {
                            waitingForPermission = uri
                            audioPermission.launch(TransferViewModel.AudioPermission)
                        } else {
                            startRestoring(uri)
                        }
                    }
                    .onFailure { backupError = it.message }
            }
        }
    }
    // a failed import goes back to the choices and says why there
    LaunchedEffect(importStep) {
        val failed = importStep as? TransferStep.Failed ?: return@LaunchedEffect
        if (step == Step.Restoring) {
            forward = false
            history.removeAt(history.lastIndex)
        }
        backupError = failed.message
        transfer.clearImport()
    }

    val session = vm.session
    val stateFlow: StateFlow<AccountImportState?> = remember(session) { session?.state ?: MutableStateFlow(null) }
    val sessionState by stateFlow.collectAsState()
    val readyFlow = remember(session) { session?.ready ?: MutableStateFlow(null) }
    val readyImport by readyFlow.collectAsState()
    var syncChoices by remember { mutableStateOf(YouTubeSyncChoices()) }

    // ---- the browser sheet ----
    val browserPresence = remember { Animatable(0f) }
    var browserShown by remember { mutableStateOf(false) }
    var browserWanted by remember { mutableStateOf(false) }

    fun openBrowser() {
        if (session == null || browserWanted) return
        browserWanted = true
        browserShown = true
        scope.launch { browserPresence.animateTo(1f, BrowserSpring) }
    }

    fun closeBrowser() {
        if (!browserWanted) return
        browserWanted = false
        scope.launch {
            browserPresence.animateTo(0f, BrowserSpring)
            if (!browserWanted) browserShown = false
        }
    }

    fun back() {
        if (history.size <= 1 || step in AutoSteps) return
        forward = false
        val leaving = history.removeAt(history.lastIndex)
        // leaving the sign-in or its playlists returns to choosing a provider, signed out of this one
        if (leaving == Step.ProviderSetup || leaving == Step.WhatToSync) {
            closeBrowser()
            vm.closeProvider()
        }
    }

    // the provider page opens its browser after a beat, once the user has read what's about to happen
    LaunchedEffect(step, session) {
        if (step != Step.ProviderSetup || session == null) return@LaunchedEffect
        delay(900)
        val state = session.state.value
        if (state is AccountImportState.SigningIn || state is AccountImportState.NeedsYouTubeSignIn) openBrowser()
    }

    // signed in and the library is read: close the browser and show the playlists
    LaunchedEffect(sessionState, step) {
        if (step == Step.ProviderSetup && sessionState is AccountImportState.Choosing) {
            closeBrowser()
            delay(250)
            go(Step.WhatToSync, replaceCurrent = true)
        }
    }

    // the picked playlists are read: the importer takes them from here, onboarding moves on
    LaunchedEffect(readyImport) {
        val parsed = readyImport ?: return@LaunchedEffect
        vm.startImport(parsed)
        session?.consumeReady()
        finishOnboarding()
    }

    // the account's own name and picture start the profile, once
    LaunchedEffect(step) {
        if (step != Step.Profile || prefilled) return@LaunchedEffect
        prefilled = true
        if (username.isBlank()) vm.accountName()?.let { username = it }
        if (profilePicUri == null) {
            val photo = vm.accountPhoto()
            if (profilePicUri == null && photo != null) profilePicUri = photo
        }
    }

    // ---- settings the last pages flip ----
    val (disableBlur, onDisableBlurChange) = rememberPreference(DisableBlurKey, defaultValue = true)
    val (crossmixMode, onCrossmixModeChange) = rememberEnumPreference(CrossmixModeKey, defaultValue = DefaultTransitionMode)
    val (disableAiFilter, onDisableAiFilterChange) = rememberPreference(DisableAiFilterKey, defaultValue = false)

    

    BackHandler(enabled = !browserWanted) {
        if (selectedUncroppedUri != null) selectedUncroppedUri = null else back()
    }

    PhotoCropperContainer(
        uri = selectedUncroppedUri,
        onDone = { cropped ->
            profilePicUri = cropped
            selectedUncroppedUri = null
        },
        onCancel = { selectedUncroppedUri = null },
        onSelectNewImage = { openPhotoPicker() },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Onb.Page),
        ) {
            // the page, receding like a covered sheet while the browser is open over it
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .graphicsLayer {
                        val p = browserPresence.value
                        val s = 1f - (1f - BehindScale) * p
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        if (p > 0f) {
                            shape = RoundedCornerShape(32.dp)
                            clip = true
                        }
                    },
            ) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val auto = targetState in AutoSteps || initialState in AutoSteps
                        when {
                            auto -> (fadeIn(tween(420)) + scaleIn(tween(520), initialScale = 0.96f)) togetherWith fadeOut(tween(260))
                            forward -> slideInHorizontally(tween(380)) { it / 3 } + fadeIn(tween(320)) togetherWith
                                slideOutHorizontally(tween(380)) { -it / 4 } + fadeOut(tween(220))
                            else -> slideInHorizontally(tween(380)) { -it / 3 } + fadeIn(tween(320)) togetherWith
                                slideOutHorizontally(tween(380)) { it / 4 } + fadeOut(tween(220))
                        }.using(SizeTransform(clip = false))
                    },
                    label = "onboardingStep",
                    modifier = Modifier.fillMaxSize(),
                ) { current ->
                    when (current) {
                        // the welcome page runs to the top of the sheet under the handle, a tap anywhere on it moves on
                        Step.Welcome -> WelcomeStep(
                            isHiding = isLeavingWelcome,
                            onNext = {
                                // a second tap while she's waving goodbye would skip a page
                                if (!isLeavingWelcome) {
                                    isLeavingWelcome = true
                                    scope.launch {
                                        delay(400)
                                        go(Step.ImportAsk)
                                        isLeavingWelcome = false
                                    }
                                }
                            },
                        )

                        Step.ImportAsk -> {
                            val onbCtx = androidx.compose.ui.platform.LocalContext.current
                            val onbDb = LocalDatabase.current
                            val onbScope = androidx.compose.runtime.rememberCoroutineScope()
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp, vertical = 48.dp),
                            ) {
                                Spacer(Modifier.height(40.dp))
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    androidx.compose.material3.Icon(
                                        painter = androidx.compose.ui.res.painterResource(R.drawable.ic_mochy_mark),
                                        contentDescription = "Swara",
                                        tint = Color.White,
                                        modifier = Modifier.size(64.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.swara_onb_listen_unlimited),
                                        color = Color.White,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        fontSize = 26.sp,
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(999.dp))
                                            .background(Color.White)
                                            .clickable { go(Step.StartFreshAccount) }
                                            .padding(vertical = 15.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Mulai Baru",
                                            color = Color.Black,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                            fontSize = 15.sp,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(999.dp))
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .border(1.dp, Color.White.copy(alpha = 0.22f), androidx.compose.foundation.shape.RoundedCornerShape(999.dp))
                                            .clickable { go(Step.ImportMode) }
                                            .padding(vertical = 14.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Sudah Punya Data Swara? Impor Data",
                                            color = Color.White,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                            fontSize = 14.5.sp,
                                        )
                                    }

                                }
                            }
                        }

                        Step.StartFreshAccount -> {
                            val isId = isSwaraIndonesian()
                            Column(
                                verticalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp, vertical = 28.dp),
                            ) {
                                SwaraGlassBackButton(onClick = ::back)

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = if (isId) "Pilih Cara Masuk" else "Choose How to Start",
                                        color = Color.White,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        fontSize = 28.sp,
                                    )
                                    Text(
                                        text = if (isId) {
                                            "Masuk dengan Google agar pustaka, playlist, statistik, & Swara Pet tersinkron otomatis ke Cloud, atau lanjut sebagai Tamu."
                                        } else {
                                            "Sign in with Google to sync your library, playlists, stats, & Swara Pet to the cloud, or continue as a Guest."
                                        },
                                        color = Color.White.copy(alpha = 0.72f),
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp,
                                    )

                                    Spacer(Modifier.height(10.dp))

                                    // Option 1: Buat Akun dengan Google
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .swaraLiquidGlass(
                                                shape = RoundedCornerShape(24.dp),
                                                elevation = 3,
                                                tintOverride = Color(0xFF4F8CFF).copy(alpha = 0.16f),
                                            )
                                            .clickable { showDeviceTransfer = true }
                                            .padding(18.dp),
                                    ) {
                                        Text(
                                            text = if (isId) "Buat Akun dengan Google" else "Create Account with Google",
                                            color = Color.White,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                            fontSize = 16.5.sp,
                                        )
                                        Text(
                                            text = if (isId) {
                                                "Sinkronisasi cloud Google Drive otomatis & pulihkan data esensial jika sudah pernah mencadangkan."
                                            } else {
                                                "Automatic Google Drive cloud sync & essential data restore if a backup exists."
                                            },
                                            color = Color.White.copy(alpha = 0.72f),
                                            fontSize = 12.5.sp,
                                            lineHeight = 17.sp,
                                        )
                                    }

                                    // Option 2: Masuk sebagai Tamu
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .swaraLiquidGlass(
                                                shape = RoundedCornerShape(24.dp),
                                                elevation = 2,
                                            )
                                            .clickable { go(Step.Profile) }
                                            .padding(18.dp),
                                    ) {
                                        Text(
                                            text = if (isId) "Masuk sebagai Tamu" else "Continue as Guest",
                                            color = Color.White,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                            fontSize = 16.5.sp,
                                        )
                                        Text(
                                            text = if (isId) {
                                                "Langsung mulai lokal tanpa akun Google. Kamu tetap bisa menghubungkan Google kapan saja di Pengaturan."
                                            } else {
                                                "Start locally right away without a Google account. You can connect Google anytime in Settings."
                                            },
                                            color = Color.White.copy(alpha = 0.68f),
                                            fontSize = 12.5.sp,
                                            lineHeight = 17.sp,
                                        )
                                    }
                                }

                                Spacer(Modifier.height(16.dp))
                            }
                        }

                        Step.ArtistPicker -> OnboardingArtistPickerStep(
                            onFinished = { finishOnboarding() },
                            onOpenImport = { go(Step.ImportMode) },
                        )

                        Step.ImportMode -> ImportModePage(
                            onDeviceTransfer = { showDeviceTransfer = true },
                            onPreviousData = {
                                backupError = null
                                transferPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                            },
                            onImport = { go(Step.Providers) },
                            onBackup = {
                                backupError = null
                                backupPicker.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream"))
                            },
                            onBack = ::back,
                            backupError = backupError,
                        )

                        Step.Restoring -> RestoringPage(step = importStep, manifest = transferManifest)

                        Step.Providers -> ProviderListPage(
                            onPick = { service ->
                                vm.startProvider(service)
                                go(Step.ProviderSetup)
                            },
                            onBack = ::back,
                        )

                        Step.ProviderSetup -> {
                            val service = session?.service ?: AccountService.SPOTIFY
                            ProviderSetupPage(
                                service = service,
                                state = sessionState,
                                browserOpen = browserWanted,
                                onOpenBrowser = ::openBrowser,
                                onRetry = {
                                    clearWebSession(service.webOrigins)
                                    session?.signInAgain()
                                    openBrowser()
                                },
                                onBack = ::back,
                            )
                        }

                        Step.WhatToSync -> WhatToSyncPage(
                            service = session?.service ?: AccountService.SPOTIFY,
                            state = sessionState,
                            onToggle = { session?.toggle(it) },
                            onSelectAll = { session?.selectAll() },
                            onSelectNone = { session?.selectNone() },
                            onConfirm = {
                                // youtube music can also stay in sync, the others just import
                                if (session?.service == AccountService.YOUTUBE_MUSIC) go(Step.SyncOptions) else session?.readSelected()
                            },
                            onCancelReading = { session?.cancelReading() },
                            onBack = ::back,
                        )

                        Step.SyncOptions -> SyncOptionsPage(
                            choices = syncChoices,
                            onChange = { syncChoices = it },
                            reading = sessionState as? AccountImportState.Reading,
                            onSync = {
                                // synced playlists come in through sync itself, linked rather than copied
                                val selected = (sessionState as? AccountImportState.Choosing)?.selected.orEmpty()
                                vm.startYouTubeSync(selected, likedId = "LM", choices = syncChoices)
                                finishOnboarding()
                            },
                            onJustImport = { session?.readSelected() },
                            onBack = { if (sessionState is AccountImportState.Reading) session?.cancelReading() else back() },
                        )

                        Step.Profile -> ProfilePage(
                            username = username,
                            onUsernameChange = { username = it },
                            photo = profilePicUri,
                            onPhotoClick = {
                                val existing = lastPickedUri
                                if (existing != null) selectedUncroppedUri = existing else openPhotoPicker()
                            },
                            cardNumber = vm.cardNumber,
                            joinedText = stringResource(R.string.profile_joined_at, vm.joinedDateText),
                            onNext = { if (username.isNotBlank()) go(Step.ArtistPicker) },
                        )

                        Step.BlurWarning -> BlurWarningPage(
                            disableBlur = disableBlur,
                            onDisableBlurChange = onDisableBlurChange,
                            detected = vm.blur?.summary,
                            onContinue = { finishOnboarding() },
                        )

                        Step.LastOne -> LastOnePage(
                            autoCrossfade = crossmixMode != CrossmixMode.OFF,
                            onAutoCrossfadeChange = { on -> onCrossmixModeChange(if (on) CrossmixMode.CROSSMIX else CrossmixMode.OFF) },
                            aiArtistFilter = !disableAiFilter,
                            onAiArtistFilterChange = { on -> onDisableAiFilterChange(!on) },
                            onNext = { finishOnboarding() },
                        )
                    }
                }
            }

            if (browserShown && session != null) {
                // dims the page behind, and a tap on that strip closes the browser
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = browserPresence.value }
                        .background(Color.Black.copy(alpha = 0.45f))
                        .backdropClick(::closeBrowser),
                )
                OnboardingBrowserSheet(
                    service = session.service,
                    presence = browserPresence,
                    onClose = ::closeBrowser,
                ) { onUrlChange, onLoadingChange, modifier ->
                    if (session.service == AccountService.YOUTUBE_MUSIC) {
                        YouTubeLoginWebContent(
                            onSignedIn = {
                                closeBrowser()
                                session.refreshYouTube()
                            },
                            onExit = ::closeBrowser,
                            onUrlChange = onUrlChange,
                            onLoadingChange = onLoadingChange,
                            modifier = modifier,
                        )
                    } else {
                        CaptureWebContent(
                            startUrl = session.service.loginUrl.orEmpty(),
                            playerOrigins = session.service.playerOrigins,
                            desktopSite = session.service.desktopSite,
                            onHeader = session::onHeader,
                            onTick = { view -> session.service.onSignInTick(view, session::onApplePageProbe, session::onCookies) },
                            onExit = ::closeBrowser,
                            onUrlChange = onUrlChange,
                            onLoadingChange = onLoadingChange,
                            modifier = modifier,
                        )
                    }
                }
            }

            if (showDeviceTransfer) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.65f)),
                ) {
                    com.swara.music.ui.screens.setup.onboarding.OnboardingCloudRestoreSheet(
                        onDismiss = { showDeviceTransfer = false },
                    )
                }
            }

            // Full-screen onboarding: no sheet handle bar needed
        }
    }
}

