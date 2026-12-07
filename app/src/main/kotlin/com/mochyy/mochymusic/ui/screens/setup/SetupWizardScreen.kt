package com.mochyy.mochymusic.ui.screens.setup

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
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.ui.component.TopToaster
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
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.constants.CrossmixMode
import com.mochyy.mochymusic.constants.CrossmixModeKey
import com.mochyy.mochymusic.constants.DisableAiFilterKey
import com.mochyy.mochymusic.constants.DisableBlurKey
import com.mochyy.mochymusic.constants.DefaultTransitionMode
import com.mochyy.mochymusic.importer.account.AccountImportState
import com.mochyy.mochymusic.importer.account.AccountService
import com.mochyy.mochymusic.ui.screens.settings.importsync.onSignInTick
import com.mochyy.mochymusic.ui.screens.settings.importsync.CaptureWebContent
import com.mochyy.mochymusic.ui.screens.settings.importsync.YouTubeLoginWebContent
import com.mochyy.mochymusic.ui.screens.settings.importsync.clearWebSession
import com.mochyy.mochymusic.ui.screens.setup.onboarding.BehindScale
import com.mochyy.mochymusic.ui.screens.setup.onboarding.BlurCapability
import com.mochyy.mochymusic.ui.screens.setup.onboarding.BlurWarningPage
import com.mochyy.mochymusic.ui.screens.setup.onboarding.BrowserSpring
import com.mochyy.mochymusic.ui.screens.setup.onboarding.CardInfo
import com.mochyy.mochymusic.ui.screens.setup.onboarding.DoneStep
import com.mochyy.mochymusic.ui.screens.setup.onboarding.HelloCardStep
import com.mochyy.mochymusic.ui.screens.setup.onboarding.ImportAskPage
import com.mochyy.mochymusic.ui.screens.setup.onboarding.ImportModePage
import com.mochyy.mochymusic.ui.screens.setup.onboarding.LastOnePage
import com.mochyy.mochymusic.ui.screens.setup.onboarding.Onb
import com.mochyy.mochymusic.ui.screens.setup.onboarding.OnboardingBrowserSheet
import com.mochyy.mochymusic.ui.screens.setup.onboarding.ProfilePage
import com.mochyy.mochymusic.ui.screens.setup.onboarding.ProviderListPage
import com.mochyy.mochymusic.ui.screens.setup.onboarding.ProviderSetupPage
import com.mochyy.mochymusic.ui.screens.setup.onboarding.RestoringPage
import com.mochyy.mochymusic.ui.screens.setup.onboarding.SyncOptionsPage
import com.mochyy.mochymusic.ui.screens.setup.onboarding.WhatToSyncPage
import com.mochyy.mochymusic.utils.rememberEnumPreference
import com.mochyy.mochymusic.utils.rememberPreference
import com.mochyy.mochymusic.viewmodels.OnboardingViewModel
import com.mochyy.mochymusic.viewmodels.TransferStep
import com.mochyy.mochymusic.viewmodels.TransferViewModel
import com.mochyy.mochymusic.viewmodels.YouTubeSyncChoices
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.mochyy.mochymusic.ui.component.backdropClick
import com.mochyy.mochymusic.ui.component.SheetHandleRow

private enum class Step {
    Welcome, ImportAsk, ImportMode, Restoring, Providers, ProviderSetup, WhatToSync, SyncOptions,
    Profile, Hello, BlurWarning, LastOne, Done,
}

/** pages that play once and move on by themselves, back never returns to them */
private val AutoSteps = setOf(Step.Hello, Step.Done, Step.Restoring)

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

    // ---- profile ----
    var username by rememberSaveable { mutableStateOf("") }
    var profilePicUri by remember { mutableStateOf<Uri?>(null) }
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
                if (error == null) run { vm.saveCard(); go(Step.Done) }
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
        run { vm.saveCard(); go(Step.Done) }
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
    val (disableBlur, onDisableBlurChange) = rememberPreference(DisableBlurKey, defaultValue = false)
    val (crossmixMode, onCrossmixModeChange) = rememberEnumPreference(CrossmixModeKey, defaultValue = DefaultTransitionMode)
    val (disableAiFilter, onDisableAiFilterChange) = rememberPreference(DisableAiFilterKey, defaultValue = false)

    val card = CardInfo(username = username, photo = profilePicUri, cardNumber = vm.cardNumber, joinedText = stringResource(R.string.profile_joined_at, vm.joinedDateText))

    fun afterHello(): Step = Step.Done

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
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .background(Onb.Page),
        ) {
            // the page, receding like a covered sheet while the browser is open over it
            Box(
                modifier = Modifier
                    .fillMaxSize()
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
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(999.dp))
                                            .background(Color.White)
                                            .clickable {
                                                onbScope.launch {
                                                    val pick = com.mochyy.mochymusic.ui.screens.profile.SwaraGoogleSignInHelper.launchOfficialPicker(onbCtx)
                                                    pick.onSuccess { cred ->
                                                        val res = com.mochyy.mochymusic.ui.screens.profile.SwaraAccountStore.signInWithGoogleAccount(
                                                            context = onbCtx,
                                                            email = cred.email,
                                                            displayName = cred.displayName,
                                                            photoUri = cred.photoUrl,
                                                            idToken = cred.idToken,
                                                        )
                                                        if (res.isSuccess) {
                                                            val sum = com.mochyy.mochymusic.ui.screens.profile.SwaraAccountStore.restoreNow(onbCtx, onbDb)
                                                            if (sum.restored && (sum.likedCount > 0 || sum.playlistsCount > 0 || sum.historyCount > 0)) {
                                                                TopToaster.show(
                                                                    text = "Dipulihkan: ${sum.likedCount} disukai · ${sum.playlistsCount} playlist · ${sum.historyCount} riwayat",
                                                                    iconRes = R.drawable.ic_mochy_mark,
                                                                )
                                                            }
                                                            vm.saveCard()
                                                            go(Step.Done)
                                                        }
                                                    }.onFailure { err ->
                                                        if (!err.message.orEmpty().contains("cancel", ignoreCase = true)) {
                                                            com.mochyy.mochymusic.ui.screens.profile.SwaraGoogleSignInHelper.launchBrowserOAuth(onbCtx)
                                                        }
                                                    }
                                                }
                                            }
                                            .padding(vertical = 15.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.swara_account_sign_in_google),
                                            color = Color.Black,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                            fontSize = 15.sp,
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.swara_onb_skip),
                                        color = Color(0xFF9CA3AF),
                                        fontSize = 14.sp,
                                        modifier = Modifier
                                            .clickable { vm.saveCard(); go(Step.Done) }
                                            .padding(vertical = 8.dp, horizontal = 16.dp),
                                    )
                                }
                            }
                            val onbAcc by com.mochyy.mochymusic.ui.screens.profile.SwaraAccountStore.state.collectAsState()
                            LaunchedEffect(onbAcc.loggedIn) {
                                if (onbAcc.loggedIn) {
                                    vm.saveCard()
                                    go(Step.Done)
                                }
                            }
                        }

                        Step.ImportMode -> ImportModePage(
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
                                run { vm.saveCard(); go(Step.Done) }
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
                            onNext = { if (username.isNotBlank()) go(Step.Hello) },
                        )

                        Step.Hello -> HelloCardStep(
                            card = card,
                            onProbe = vm::onBlurProbe,
                            onFinished = {
                                go(afterHello(), replaceCurrent = true)
                            },
                        )

                        Step.BlurWarning -> BlurWarningPage(
                            disableBlur = disableBlur,
                            onDisableBlurChange = onDisableBlurChange,
                            detected = vm.blur?.summary,
                            onContinue = { go(Step.Done) },
                        )

                        Step.LastOne -> LastOnePage(
                            autoCrossfade = crossmixMode != CrossmixMode.OFF,
                            onAutoCrossfadeChange = { on -> onCrossmixModeChange(if (on) CrossmixMode.CROSSMIX else CrossmixMode.OFF) },
                            aiArtistFilter = !disableAiFilter,
                            onAiArtistFilterChange = { on -> onDisableAiFilterChange(!on) },
                            onNext = { go(Step.Done) },
                        )

                        Step.Done -> SwaraWelcomeMultiLangStep(
                            onFinished = {
                                vm.saveCard()
                                vm.closeProvider()
                                val accNow = com.mochyy.mochymusic.ui.screens.profile.SwaraAccountStore.state.value
                                val finalName = accNow.displayName.ifBlank { username.trim() }
                                val finalPhoto: Uri? = accNow.photoUri.takeIf { it.isNotBlank() }?.let { raw ->
                                    runCatching { Uri.parse(raw) }.getOrNull()
                                } ?: profilePicUri
                                onComplete(finalName, finalPhoto)
                            },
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

            // the onboarding sheet's own handle; dragging it only rubber-bands the sheet, so its bar never turns into an arrow
            SheetHandleRow(
                bend = { 0f },
                fade = { Onb.Page },
                modifier = Modifier
                    .height(40.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, amount ->
                                change.consume()
                                onDrag(amount)
                            },
                            onDragEnd = onDragRelease,
                            onDragCancel = onDragRelease,
                        )
                    },
            )
        }
    }
}

@Composable
private fun SwaraWelcomeMultiLangStep(
    onFinished: () -> Unit,
) {
    val greetings = remember {
        listOf(
            "Selamat datang",
            "Welcome",
            "ようこそ",
            "환영합니다",
            "欢迎",
            "Bonjour",
            "Hola",
            "Hallo",
            "Ciao",
            "Olá",
            "مرحباً",
            "Привет",
        )
    }
    var idx by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1650L)
            idx = (idx + 1) % greetings.size
        }
    }
    val (disableBlur) = rememberPreference(DisableBlurKey, defaultValue = false)
    val (blurStrengthPx) = rememberPreference(com.mochyy.mochymusic.constants.BlurStrengthPxKey, defaultValue = 25f)
    val blurEnabled = !disableBlur
    val elementBlurOn = com.mochyy.mochymusic.ui.component.rememberElementBlurAvailable() && blurEnabled
    val density = androidx.compose.ui.platform.LocalDensity.current

    // Slow drifting ambient glow positions for the frosted welcome atmosphere
    val infinite = androidx.compose.animation.core.rememberInfiniteTransition(label = "swara_welcome_aura")
    val driftX by infinite.animateFloat(
        initialValue = -0.18f,
        targetValue = 0.18f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(5200, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "aura_x",
    )
    val driftY by infinite.animateFloat(
        initialValue = -0.14f,
        targetValue = 0.14f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(6400, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "aura_y",
    )

    // Soft element-blur pulse whenever the greeting word morphs to the next language
    val wordBlurRadius = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(idx, elementBlurOn) {
        if (elementBlurOn) {
            wordBlurRadius.snapTo(14f * (blurStrengthPx / 25f).coerceIn(0.6f, 1.5f))
            wordBlurRadius.animateTo(0f, tween(420, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        } else {
            wordBlurRadius.snapTo(0f)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07070B))
            .clickable { onFinished() },
    ) {
        // 1. Ambient blurred aura orbs behind the welcome glass surface (respects DisableBlurKey & BlurStrengthPxKey)
        if (blurEnabled) {
            val auraBlurPx = with(density) { (48.dp.toPx() * (blurStrengthPx / 25f)).coerceIn(22f, 92f) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                            renderEffect = androidx.compose.ui.graphics.BlurEffect(
                                auraBlurPx,
                                auraBlurPx,
                                androidx.compose.ui.graphics.TileMode.Decal,
                            )
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .size(280.dp)
                        .align(Alignment.Center)
                        .graphicsLayer {
                            translationX = driftX * 260f - 70f
                            translationY = driftY * 220f - 110f
                        }
                        .background(
                            androidx.compose.ui.graphics.Brush.radialGradient(
                                listOf(Color(0xFF6366F1).copy(alpha = 0.42f), Color.Transparent),
                            ),
                            androidx.compose.foundation.shape.CircleShape,
                        ),
                )
                Box(
                    modifier = Modifier
                        .size(260.dp)
                        .align(Alignment.Center)
                        .graphicsLayer {
                            translationX = -driftX * 240f + 85f
                            translationY = -driftY * 200f + 95f
                        }
                        .background(
                            androidx.compose.ui.graphics.Brush.radialGradient(
                                listOf(Color(0xFFEC4899).copy(alpha = 0.30f), Color.Transparent),
                            ),
                            androidx.compose.foundation.shape.CircleShape,
                        ),
                )
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .align(Alignment.Center)
                        .graphicsLayer {
                            translationX = driftY * 140f
                            translationY = -driftX * 160f
                        }
                        .background(
                            androidx.compose.ui.graphics.Brush.radialGradient(
                                listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                            ),
                            androidx.compose.foundation.shape.CircleShape,
                        ),
                )
            }
        }

        // 2. Center frosted emblem + multi-language greeting with element-blur morph
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .background(
                        color = if (blurEnabled) Color.White.copy(alpha = 0.09f) else Color(0xFF16161E),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = if (blurEnabled) 0.18f else 0.08f),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    painter = androidx.compose.ui.res.painterResource(R.drawable.ic_mochy_mark),
                    contentDescription = "Swara",
                    tint = Color.White,
                    modifier = Modifier.size(54.dp),
                )
            }

            AnimatedContent(
                targetState = greetings[idx],
                transitionSpec = {
                    (fadeIn(tween(420)) + slideInVertically(tween(420)) { it / 3 })
                        .togetherWith(fadeOut(tween(320)) + slideOutVertically(tween(320)) { -it / 3 })
                },
                label = "swara_welcome_multilang",
            ) { word ->
                Text(
                    text = word,
                    color = Color.White,
                    fontSize = 36.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    letterSpacing = (-0.8).sp,
                    modifier = Modifier.graphicsLayer {
                        val r = wordBlurRadius.value
                        if (elementBlurOn && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && r > 0.5f) {
                            renderEffect = com.mochyy.mochymusic.ui.component.BlurEffectCache.get(
                                r,
                                android.graphics.Shader.TileMode.DECAL,
                            )
                        }
                    },
                )
            }
        }

        // 3. Bottom frosted glass pill hint
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 52.dp)
                .background(
                    color = if (blurEnabled) Color.White.copy(alpha = 0.10f) else Color(0xFF171720),
                    shape = androidx.compose.foundation.shape.CircleShape,
                )
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = if (blurEnabled) 0.16f else 0.08f),
                    shape = androidx.compose.foundation.shape.CircleShape,
                )
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(
                text = "Ketuk di mana saja untuk mulai",
                color = Color(0xFFE5E7EB),
                fontSize = 13.5.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            )
        }
    }
}
