package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppCategory
import com.example.data.CockpitOrientationMode
import com.example.data.CockpitRightStageTab
import com.example.data.CockpitTab
import com.example.ui.CockpitViewModel
import com.example.ui.components.DriverBottomNavigationBar
import com.example.ui.components.DriverNavigationRail
import com.example.ui.components.TopTelemetryStatusBar
import com.example.ui.components.VoiceCommandHudOverlay
import com.example.ui.components.WelcomeSplashOverlay
import com.example.ui.screens.AppLauncherScreen
import com.example.ui.screens.CockpitHomeScreen
import com.example.ui.screens.DriveHubScreen
import com.example.ui.screens.MediaCenterScreen
import com.example.ui.screens.VehicleHardwareScreen
import com.example.ui.screens.VehicleSettingsScreen
import com.example.ui.theme.LocalCockpitPalette
import com.example.ui.theme.TekbasCarTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var attachedViewModel: CockpitViewModel? = null
    private var blindGestureController: com.example.features.BlindGestureController? = null
    private var onVoiceAssistKeyPressed: (() -> Unit)? = null

    private val swcHandler = Handler(Looper.getMainLooper())
    private var activeSwcKeyCode: Int = KeyEvent.KEYCODE_UNKNOWN
    private var swcLongPressFired: Boolean = false
    private var swcLongPressRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        blindGestureController = com.example.features.BlindGestureController(this) { msg -> attachedViewModel?.showGestureFeedback(msg) }

        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
        windowInsetsController.isAppearanceLightStatusBars = false
        windowInsetsController.isAppearanceLightNavigationBars = false

        setContent {
            val viewModel: CockpitViewModel = viewModel()
            attachedViewModel = viewModel
            TekbasAutomotiveApp(
                viewModel = viewModel,
                onRegisterVoiceAssistHandler = { handler -> onVoiceAssistKeyPressed = handler },
                onApplyLightBars = { isLight ->
                    windowInsetsController.isAppearanceLightStatusBars = isLight
                    windowInsetsController.isAppearanceLightNavigationBars = isLight
                },
                onApplyOrientationMode = { mode ->
                    val targetOrientation = when (mode) {
                        CockpitOrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                        CockpitOrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        CockpitOrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                    }
                    if (requestedOrientation != targetOrientation) {
                        requestedOrientation = targetOrientation
                    }
                },
                onApplyWindowSettings = { keepScreenOn, brightness ->
                    val hasKeepScreenOn = (window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
                    if (keepScreenOn != hasKeepScreenOn) {
                        if (keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    val targetBrightness = if (brightness < 0f) WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE else brightness.coerceIn(0.15f, 1.0f)
                    if (window.attributes.screenBrightness != targetBrightness) {
                        val attrs = window.attributes
                        attrs.screenBrightness = targetBrightness
                        window.attributes = attrs
                    }
                }
            )
        }
    }

    override fun dispatchTouchEvent(ev: android.view.MotionEvent?): Boolean {
        if (ev != null) {
            blindGestureController?.onDispatchTouchEvent(ev)
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val vm = attachedViewModel ?: return super.onKeyDown(keyCode, event)

        // 1) SWC Tus Tanitma Modu (Guvenli Sistem Tuslari Haric)
        if (vm.learningSwcTarget.value != null && !isProtectedSystemKey(keyCode)) {
            if (event == null || event.repeatCount == 0) {
                if (vm.onHardwareKeyCapturedForLearning(keyCode)) return true
            }
            return true
        }

        // 2) Kayitli SWC Direksiyon Kolu Kisa (<650 ms) ve Uzun (>=650 ms) Basis Motoru
        val stalk = vm.resolveSwcStalk(keyCode)
        if (stalk != null) {
            if (event == null || event.repeatCount == 0) {
                swcLongPressRunnable?.let { swcHandler.removeCallbacks(it) }
                activeSwcKeyCode = keyCode
                swcLongPressFired = false
                val runnable = Runnable {
                    if (activeSwcKeyCode == keyCode && !swcLongPressFired) {
                        swcLongPressFired = true
                        vm.executeSwcLongPress(stalk)
                    }
                }
                swcLongPressRunnable = runnable
                swcHandler.postDelayed(runnable, 650L)
            }
            return true
        }

        // 3) Standart Yedek Medya & Asistan Tuslari
        when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> { vm.togglePlayPause(); return true }
            KeyEvent.KEYCODE_MEDIA_NEXT -> { vm.nextTrack(); return true }
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> { vm.previousTrack(); return true }
            KeyEvent.KEYCODE_VOICE_ASSIST, KeyEvent.KEYCODE_SEARCH -> { onVoiceAssistKeyPressed?.invoke(); return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        val vm = attachedViewModel ?: return super.onKeyUp(keyCode, event)
        if (vm.learningSwcTarget.value != null && !isProtectedSystemKey(keyCode)) {
            return true
        }
        val stalk = vm.resolveSwcStalk(keyCode)
        if (stalk != null && activeSwcKeyCode == keyCode) {
            swcLongPressRunnable?.let { swcHandler.removeCallbacks(it) }
            swcLongPressRunnable = null
            val wasLong = swcLongPressFired
            activeSwcKeyCode = KeyEvent.KEYCODE_UNKNOWN
            swcLongPressFired = false
            if (!wasLong) {
                vm.executeSwcShortPress(stalk)
            }
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onDestroy() {
        swcLongPressRunnable?.let { swcHandler.removeCallbacks(it) }
        super.onDestroy()
    }

    private fun isProtectedSystemKey(keyCode: Int): Boolean {
        return keyCode == KeyEvent.KEYCODE_BACK ||
            keyCode == KeyEvent.KEYCODE_HOME ||
            keyCode == KeyEvent.KEYCODE_POWER ||
            keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
    }
}

@SuppressLint("UnspecifiedRegisterReceiverFlag")
@Composable
fun TekbasAutomotiveApp(
    viewModel: CockpitViewModel,
    onRegisterVoiceAssistHandler: (() -> Unit) -> Unit,
    onApplyLightBars: (Boolean) -> Unit,
    onApplyOrientationMode: (CockpitOrientationMode) -> Unit,
    onApplyWindowSettings: (keepScreenOn: Boolean, brightness: Float) -> Unit
) {
    val context = LocalContext.current
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val activeBackgroundTheme by viewModel.activeBackgroundTheme.collectAsStateWithLifecycle()
    val dayNightDecision by viewModel.dayNightDecision.collectAsStateWithLifecycle()
    val isDriveHubOpen by viewModel.isDriveHubOpen.collectAsStateWithLifecycle()
    val selectedDriveSection by viewModel.selectedDriveSection.collectAsStateWithLifecycle()
    val welcomeSplashVisible by viewModel.welcomeSplashVisible.collectAsStateWithLifecycle()
    val welcomeSplashToken by viewModel.welcomeSplashToken.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val sportTelemetry by viewModel.sportTelemetry.collectAsStateWithLifecycle()
    val zeroToHundred by viewModel.zeroToHundredState.collectAsStateWithLifecycle()
    val mediaState by viewModel.mediaState.collectAsStateWithLifecycle()
    val activeDspPreset by viewModel.activeDspPreset.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val pinnedApps by viewModel.pinnedApps.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val filteredApps by viewModel.filteredApps.collectAsStateWithLifecycle()
    val appSearchQuery by viewModel.appSearchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedAppCategory.collectAsStateWithLifecycle()
    val rightStageTab by viewModel.rightStageTab.collectAsStateWithLifecycle()
    val hasInitializedYoutube by viewModel.hasInitializedYoutube.collectAsStateWithLifecycle()
    val isYoutubeAudioPlaying by viewModel.isYoutubeAudioPlaying.collectAsStateWithLifecycle()
    val youtubePauseToken by viewModel.youtubePauseSignalToken.collectAsStateWithLifecycle()
    val navigationHud by viewModel.navigationHud.collectAsStateWithLifecycle()
    val incomingCallHud by viewModel.incomingCallHud.collectAsStateWithLifecycle()
    val swcHudBanner by viewModel.swcHudBanner.collectAsStateWithLifecycle()
    val swcBindings by viewModel.swcBindings.collectAsStateWithLifecycle()
    val learningSwcTarget by viewModel.learningSwcTarget.collectAsStateWithLifecycle()
    val obdState by viewModel.optionalObdState.collectAsStateWithLifecycle()
    val obdDtcCodes by viewModel.obdDtcCodes.collectAsStateWithLifecycle()
    val setupBannerDismissed by viewModel.setupBannerDismissed.collectAsStateWithLifecycle()

    var settingsSubPage by remember { mutableIntStateOf(0) } // 0 = Genel & Görünüm, 1 = Araç & Donanım

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val audioReadPermission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasAudioPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, audioReadPermission) == PackageManager.PERMISSION_GRANTED)
    }

    val unifiedSetupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        viewModel.onLocationPermissionResult()
        val audioOk = results[audioReadPermission] == true ||
            ContextCompat.checkSelfPermission(context, audioReadPermission) == PackageManager.PERMISSION_GRANTED
        hasAudioPermission = audioOk
        if (audioOk) {
            viewModel.scanDeviceAndUsbAudio(silentIfEmpty = true)
        }
    }

    val requestSetupPermissions: () -> Unit = {
        unifiedSetupLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                audioReadPermission
            )
        )
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            viewModel.setObdEnabled(true)
            viewModel.onBluetoothPermissionGranted()
        } else {
            coroutineScope.launch { snackbarHostState.showSnackbar("ELM327 OBD-II için Yakındaki Cihazlar (Bluetooth) izni gerekli") }
        }
    }

    val handleToggleObd: (Boolean) -> Unit = { enabled ->
        if (!enabled) {
            viewModel.setObdEnabled(false)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            viewModel.setObdEnabled(true)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.onLocationPermissionResult()
    }
    val speechPromptLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val best = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (best.isNotBlank()) viewModel.runQuickVoiceCommand(best)
        }
    }
    val startVoiceOrFallback: () -> Unit = {
        if (voiceState.isRecognitionSupported) viewModel.startVoiceListening()
        else if (viewModel.canLaunchSpeechActivity()) runCatching { speechPromptLauncher.launch(viewModel.buildSpeechFallbackIntent()) }.onFailure { viewModel.startVoiceListening() }
        else viewModel.startVoiceListening()
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { viewModel.onMicPermissionGranted(false); startVoiceOrFallback() }
        else coroutineScope.launch { snackbarHostState.showSnackbar("Sesli komut için mikrofon izni gerekli") }
    }
    val triggerVoice: () -> Unit = {
        if (voiceState.isListening) viewModel.stopVoiceListening()
        else if (viewModel.hasMicPermission()) startVoiceOrFallback()
        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    LaunchedEffect(currentTab, settingsSubPage) {
        viewModel.setHardwareSettingsVisible(currentTab == CockpitTab.SETTINGS && settingsSubPage == 1)
    }

    LaunchedEffect(voiceState.isListening) {
        onRegisterVoiceAssistHandler(triggerVoice)
        viewModel.onExternalVoiceTrigger = triggerVoice
    }
    LaunchedEffect(preferences.orientationMode) { onApplyOrientationMode(preferences.orientationMode) }
    LaunchedEffect(preferences.keepScreenOn, preferences.brightnessFraction) { onApplyWindowSettings(preferences.keepScreenOn, preferences.brightnessFraction) }
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, audioReadPermission) == PackageManager.PERMISSION_GRANTED) {
            hasAudioPermission = true
            viewModel.scanDeviceAndUsbAudio(silentIfEmpty = true)
        }
        viewModel.toastEvents.collect { snackbarHostState.showSnackbar(it) }
    }

    // Otomatik USB Bellek Tak-Calistir Dinleyicisi (Sifir Manuel Buton Felsefesi)
    DisposableEffect(context, audioReadPermission) {
        val usbReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val act = intent?.action ?: return
                if (act == Intent.ACTION_MEDIA_MOUNTED || act == Intent.ACTION_MEDIA_SCANNER_FINISHED) {
                    if (ContextCompat.checkSelfPermission(context, audioReadPermission) == PackageManager.PERMISSION_GRANTED) {
                        viewModel.scanDeviceAndUsbAudio(silentIfEmpty = true, usbHotplug = true)
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_SCANNER_FINISHED)
            addDataScheme("file")
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(usbReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(usbReceiver, filter)
            }
        }
        onDispose {
            runCatching { context.unregisterReceiver(usbReceiver) }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemVolume()
                viewModel.onLocationPermissionResult()
                hasAudioPermission = ContextCompat.checkSelfPermission(context, audioReadPermission) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = currentTab != CockpitTab.COCKPIT || isDriveHubOpen || rightStageTab == CockpitRightStageTab.PASSENGER_YT) {
        when {
            isDriveHubOpen -> viewModel.closeDriveHub()
            currentTab != CockpitTab.COCKPIT -> viewModel.navigateBackToCockpit()
            rightStageTab == CockpitRightStageTab.PASSENGER_YT -> viewModel.selectRightStageTab(CockpitRightStageTab.MAP)
        }
    }

    val showSetupBanner = !setupBannerDismissed && (!telemetry.hasLocationPermission || !hasAudioPermission)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isPortrait = maxHeight > maxWidth
        val baseDensity = LocalDensity.current
        val effectiveScale = preferences.displayScale.fixedFactor ?: 1.0f

        CompositionLocalProvider(LocalDensity provides Density(baseDensity.density * effectiveScale, baseDensity.fontScale)) {
            TekbasCarTheme(accentTheme = preferences.accentTheme, backgroundTheme = activeBackgroundTheme) {
                val palette = LocalCockpitPalette.current
                LaunchedEffect(palette.isLight) { onApplyLightBars(palette.isLight) }

                Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets(0, 0, 0, 0)
                    ) { innerPadding ->
                        val tabContent: @Composable (Modifier) -> Unit = { contentModifier ->
                            if (isDriveHubOpen) {
                                DriveHubScreen(
                                    selectedSection = selectedDriveSection,
                                    onSelectSection = viewModel::selectDriveSection,
                                    onClose = viewModel::closeDriveHub,
                                    telemetry = telemetry,
                                    sportTelemetry = sportTelemetry,
                                    zeroToHundred = zeroToHundred,
                                    parkedLocation = preferences.parkedLocation,
                                    tripLogs = preferences.tripLogs,
                                    fuelLogs = preferences.fuelLogs,
                                    onResetPeakG = viewModel::resetPeakG,
                                    onArmZeroToHundred = viewModel::armZeroToHundred,
                                    onResetZeroToHundred = viewModel::resetZeroToHundred,
                                    onSaveParkingLocation = viewModel::saveCurrentParkingLocation,
                                    onOpenParkedDirections = viewModel::openParkedCarDirections,
                                    onClearParkingLocation = viewModel::clearParkingLocation,
                                    onRequestLocationPermission = {
                                        locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                    },
                                    onSaveCurrentTrip = viewModel::saveCurrentTripToLog,
                                    onRemoveTripLog = viewModel::removeTripLog,
                                    onAddFuelLog = viewModel::addFuelLog,
                                    onRemoveFuelLog = viewModel::removeFuelLog,
                                    modifier = contentModifier
                                )
                            } else {
                                AnimatedContent(
                                    targetState = currentTab,
                                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                                    modifier = contentModifier,
                                    label = "cockpitTabTransition"
                                ) { tab ->
                                    when (tab) {
                                        CockpitTab.COCKPIT -> CockpitHomeScreen(
                                            vehicleName = preferences.vehicleName,
                                            telemetry = telemetry,
                                            speedUnit = preferences.speedUnit,
                                            mediaState = mediaState,
                                            pinnedApps = pinnedApps,
                                            isVoiceListening = voiceState.isListening,
                                            topHeaderText = preferences.topHeaderText,
                                            isMuted = mediaState.isMuted,
                                            nightDimmerEnabled = preferences.nightDimmerEnabled,
                                            heroImagePath = preferences.heroImagePath,
                                            heroImageFitMode = preferences.heroImageFitMode,
                                            heroImageVersion = preferences.heroImageVersion,
                                            musicGlowEnabled = preferences.musicGlowEnabled,
                                            hasParkedLocation = preferences.parkedLocation != null,
                                            parkedLocation = preferences.parkedLocation,
                                            speedVolumeActive = preferences.speedVolumeEnabled,
                                            rightStageTab = rightStageTab,
                                            hasInitializedYoutube = hasInitializedYoutube,
                                            isYoutubePlayingInBg = isYoutubeAudioPlaying,
                                            youtubePauseToken = youtubePauseToken,
                                            showSetupBanner = showSetupBanner,
                                            onRequestSetupPermissions = requestSetupPermissions,
                                            onDismissSetupBanner = viewModel::dismissSetupBanner,
                                            onYoutubePlaybackChanged = viewModel::onYoutubePlaybackStateChanged,
                                            onPauseBackgroundYoutube = viewModel::pauseBackgroundYoutube,
                                            onClosePassengerYouTube = viewModel::closePassengerYouTube,
                                            navigationHud = navigationHud,
                                            obdState = obdState,
                                            activeDspPreset = activeDspPreset,
                                            onCycleDspPreset = viewModel::cycleCabinDspPreset,
                                            onLaunchNearbyFuel = viewModel::launchNearbyFuelNavigation,
                                            onOpenParkedDirections = viewModel::openParkedCarDirections,
                                            onSelectRightStageTab = viewModel::selectRightStageTab,
                                            onOpenNotificationAccess = viewModel::openNotificationAccessSettings,
                                            onLaunchPassengerYouTube = viewModel::launchPassengerYouTube,
                                            onLaunchAndroidAuto = viewModel::launchAndroidAutoReceiver,
                                            onLaunchRadio = viewModel::launchRadioOrMedia,
                                            onSaveParkingLocation = viewModel::saveCurrentParkingLocation,
                                            onSaveTopHeaderText = viewModel::setTopHeaderText,
                                            onToggleMute = viewModel::toggleMute,
                                            onToggleNightDimmer = viewModel::toggleNightDimmer,
                                            onOpenDriveHub = viewModel::openDriveHub,
                                            onSaveHeroImage = viewModel::saveCustomHeroImage,
                                            onSetHeroImageFitMode = viewModel::setHeroImageFitMode,
                                            onClearHeroImage = viewModel::clearCustomHeroImage,
                                            onRequestLocationPermission = requestSetupPermissions,
                                            onResetTrip = viewModel::resetTrip,
                                            onLaunchNavigation = viewModel::launchNavigation,
                                            onLaunchDialer = viewModel::launchDialer,
                                            onVoiceTrigger = triggerVoice,
                                            onOpenMediaCenter = { viewModel.selectTab(CockpitTab.MEDIA) },
                                            onOpenAllApps = { viewModel.selectTab(CockpitTab.APPS) },
                                            onTogglePlayPause = viewModel::togglePlayPause,
                                            onNextTrack = viewModel::nextTrack,
                                            onPrevTrack = viewModel::previousTrack,
                                            onLaunchApp = viewModel::launchApp,
                                            onSwapPinnedApps = viewModel::swapPinnedApps
                                        )
                                        CockpitTab.MEDIA -> com.example.ui.screens.TekbasMediaStageWrapper(viewModel = viewModel) { MediaCenterScreen(
                                            mediaState = mediaState,
                                            installedMediaApps = installedApps.filter { it.category == AppCategory.MEDIA },
                                            onTogglePlayPause = viewModel::togglePlayPause,
                                            onPlayTrack = viewModel::playTrack,
                                            onNextTrack = viewModel::nextTrack,
                                            onPrevTrack = viewModel::previousTrack,
                                            onSeekTo = viewModel::seekTo,
                                            onToggleShuffle = viewModel::toggleShuffle,
                                            onToggleRepeat = viewModel::toggleRepeat,
                                            onSelectControlMode = viewModel::setMediaControlMode,
                                            onSetVolume = viewModel::setSystemVolume,
                                            onToggleMute = viewModel::toggleMute,
                                            onAddCustomAudioUris = viewModel::addCustomAudioUris,
                                            onRemoveCustomTrack = viewModel::removeCustomAudioTrack,
                                            onLaunchExternalApp = viewModel::launchApp
                                        ) }
                                        CockpitTab.APPS -> AppLauncherScreen(
                                            apps = filteredApps,
                                            pinnedPackages = preferences.pinnedPackages,
                                            searchQuery = appSearchQuery,
                                            selectedCategory = selectedCategory,
                                            onSearchQueryChange = viewModel::setAppSearchQuery,
                                            onSelectCategory = viewModel::setAppCategory,
                                            onLaunchApp = viewModel::launchApp,
                                            onTogglePin = viewModel::togglePinnedApp,
                                            onRefreshApps = { viewModel.loadApps(forceRefresh = true) }
                                        )
                                        CockpitTab.SETTINGS -> Column(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            com.example.ui.screens.TekbasSettingsThreeTabBar(
                                                selectedIndex = settingsSubPage,
                                                onSelectIndex = { settingsSubPage = it },
                                                viewModel = viewModel
                                            )
                                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                                if (settingsSubPage == 0) {
                                                    VehicleSettingsScreen(
                                                        preferences = preferences,
                                                        onSaveVehicleName = viewModel::setVehicleName,
                                                        onSelectAccentTheme = viewModel::setAccentTheme,
                                                        onSelectBackgroundTheme = viewModel::setBackgroundTheme,
                                                        onSelectDisplayScale = viewModel::setDisplayScale,
                                                        onSelectOrientationMode = viewModel::setOrientationMode,
                                                        onSelectSpeedUnit = viewModel::setSpeedUnit,
                                                        onToggle24HourClock = viewModel::setUse24HourClock,
                                                        onToggleKeepScreenOn = viewModel::setKeepScreenOn,
                                                        onToggleNightDimmer = viewModel::toggleNightDimmer,
                                                        onToggleVoiceFeedback = viewModel::setVoiceFeedbackEnabled,
                                                        onToggleWelcomeSplash = viewModel::setWelcomeSplashEnabled,
                                                        onToggleWelcomeVoice = viewModel::setWelcomeVoiceEnabled,
                                                        onReplayWelcomeSplash = viewModel::replayWelcomeSplash,
                                                        onToggleAutoDayNight = viewModel::setAutoDayNightThemeEnabled,
                                                        onSelectDayBackgroundTheme = viewModel::setDayBackgroundTheme,
                                                        onSelectNightBackgroundTheme = viewModel::setNightBackgroundTheme,
                                                        onToggleMusicGlow = viewModel::setMusicGlowEnabled,
                                                        onToggleSpeedVolume = viewModel::setSpeedVolumeEnabled,
                                                        onBrightnessChange = viewModel::setBrightnessFraction,
                                                        onOpenSystemSetting = viewModel::openSystemSetting,
                                                        onOpenDriveSection = viewModel::openDriveHub,
                                                        onOpenMediaCenter = { viewModel.selectTab(CockpitTab.MEDIA) }
                                                    )
                                                } else if (settingsSubPage == 1) {
                                                    VehicleHardwareScreen(
                                                        swcBindings = swcBindings,
                                                        learningTarget = learningSwcTarget,
                                                        onStartLearning = viewModel::startSwcLearning,
                                                        onCancelLearning = viewModel::cancelSwcLearning,
                                                        onResetSwcBindings = viewModel::resetSwcBindings,
                                                        sportTelemetry = sportTelemetry,
                                                        onCalibrateSensor = viewModel::calibrateInclinometerAndG,
                                                        obdState = obdState,
                                                        dtcCodes = obdDtcCodes,
                                                        onToggleObdEnabled = handleToggleObd,
                                                        onScanDtc = viewModel::scanObdDtcCodes,
                                                        onClearDtc = viewModel::clearObdDtcCodes
                                                    )
                                                } else {
                                                    com.example.ui.screens.SystemUpdateAndAssistantScreen(
                                                        viewModel = viewModel
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (isPortrait) {
                            Column(modifier = Modifier.fillMaxSize().padding(innerPadding).windowInsetsPadding(WindowInsets.safeDrawing)) {
                                Column(modifier = Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TopTelemetryStatusBar(
                                        topHeaderText = preferences.topHeaderText,
                                        onSaveTopHeaderText = viewModel::setTopHeaderText,
                                        telemetry = telemetry,
                                        systemVolume = mediaState.systemVolume,
                                        maxVolume = mediaState.maxVolume,
                                        isMuted = mediaState.isMuted,
                                        isNightActive = dayNightDecision.isNightActive,
                                        obdState = obdState,
                                        incomingCall = incomingCallHud,
                                        swcBanner = swcHudBanner,
                                        onAnswerCall = viewModel::answerIncomingCall,
                                        onDeclineCall = viewModel::declineIncomingCall,
                                        onCycleDayNightLock = viewModel::cycleManualDayNightLock,
                                        onOpenSettings = { viewModel.selectTab(CockpitTab.SETTINGS) }
                                    )
                                    tabContent(Modifier.weight(1f))
                                }
                                DriverBottomNavigationBar(selectedTab = currentTab, onSelectTab = viewModel::selectTab, isVoiceListening = voiceState.isListening, onVoiceTrigger = triggerVoice)
                            }
                        } else {
                            Row(modifier = Modifier.fillMaxSize().padding(innerPadding).windowInsetsPadding(WindowInsets.safeDrawing)) {
                                DriverNavigationRail(selectedTab = currentTab, onSelectTab = viewModel::selectTab, isVoiceListening = voiceState.isListening, onVoiceTrigger = triggerVoice)
                                Column(modifier = Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TopTelemetryStatusBar(
                                        topHeaderText = preferences.topHeaderText,
                                        onSaveTopHeaderText = viewModel::setTopHeaderText,
                                        telemetry = telemetry,
                                        systemVolume = mediaState.systemVolume,
                                        maxVolume = mediaState.maxVolume,
                                        isMuted = mediaState.isMuted,
                                        isNightActive = dayNightDecision.isNightActive,
                                        obdState = obdState,
                                        incomingCall = incomingCallHud,
                                        swcBanner = swcHudBanner,
                                        onAnswerCall = viewModel::answerIncomingCall,
                                        onDeclineCall = viewModel::declineIncomingCall,
                                        onCycleDayNightLock = viewModel::cycleManualDayNightLock,
                                        onOpenSettings = { viewModel.selectTab(CockpitTab.SETTINGS) }
                                    )
                                    tabContent(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    VoiceCommandHudOverlay(
                        voiceState = voiceState,
                        onStopListening = viewModel::stopVoiceListening,
                        onCancel = viewModel::cancelVoiceListening,
                        onDismissFeedback = viewModel::dismissVoiceFeedback,
                        onExecuteQuickCommand = viewModel::runQuickVoiceCommand,
                        modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(bottom = 16.dp)
                    )

                    if (preferences.nightDimmerEnabled) {
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))
                    }

                    WelcomeSplashOverlay(
                        visible = welcomeSplashVisible,
                        replayToken = welcomeSplashToken,
                        heroImagePath = preferences.heroImagePath,
                        heroImageFitMode = preferences.heroImageFitMode,
                        heroImageVersion = preferences.heroImageVersion,
                        onDismiss = viewModel::dismissWelcomeSplash
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionSegmentedBar(
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    val palette = LocalCockpitPalette.current
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val tabs = listOf(
                Triple(0, "Genel & Görünüm", Icons.Filled.Settings),
                Triple(1, "Araç & Donanım (SWC / OBD-II)", Icons.Filled.DirectionsCar)
            )
            tabs.forEach { (idx, title, icon) ->
                val active = selectedIndex == idx
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) palette.accent else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectIndex(idx) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (active) Color.White else palette.textSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (active) Color.White else palette.textSecondary,
                            modifier = Modifier.padding(start = 7.dp)
                        )
                    }
                }
            }
        }
    }
}