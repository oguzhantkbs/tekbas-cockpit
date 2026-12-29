package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppCategory
import com.example.data.CabinAudioDspManager
import com.example.data.CabinDspPreset
import com.example.data.CockpitAccentTheme
import com.example.data.CockpitBackgroundTheme
import com.example.data.CockpitDisplayScale
import com.example.data.CockpitHardwareStore
import com.example.data.CockpitLiveBridgeBus
import com.example.data.CockpitOrientationMode
import com.example.data.CockpitPreferences
import com.example.data.CockpitPreferencesRepository
import com.example.data.CockpitRightStageTab
import com.example.data.CockpitTab
import com.example.data.DayNightCycleEvaluator
import com.example.data.DayNightDecision
import com.example.data.DriveHubSection
import com.example.data.FuelLogEntry
import com.example.data.HeroImageFitMode
import com.example.data.InstalledAppInfo
import com.example.data.InstalledAppsRepository
import com.example.data.MediaControlMode
import com.example.data.MediaTrack
import com.example.data.MediaUiState
import com.example.data.OptionalObdManager
import com.example.data.OptionalObdState
import com.example.data.ParkedLocation
import com.example.data.SpeedUnit
import com.example.data.SportSensorMonitor
import com.example.data.SportTelemetryState
import com.example.data.SwcHudBannerState
import com.example.data.SwcStalkButton
import com.example.data.TekbasMediaController
import com.example.data.TelemetryManager
import com.example.data.TelemetryState
import com.example.data.TripLogEntry
import com.example.data.UsbFolderScanner
import com.example.data.VoiceAction
import com.example.data.VoiceCommandManager
import com.example.data.VoiceCommandParser
import com.example.data.VoiceUiState
import com.example.data.WelcomeSpeechHelper
import com.example.data.ZeroToHundredPhase
import com.example.data.ZeroToHundredState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

class CockpitViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = CockpitPreferencesRepository(application)
    private val hardwareStore = CockpitHardwareStore(application)
    private val appsRepo = InstalledAppsRepository(application)
    private val mediaController = TekbasMediaController(application, viewModelScope)
    private val dspManager = CabinAudioDspManager()
    private val telemetryManager = TelemetryManager(application, viewModelScope)
    private val sportSensorMonitor = SportSensorMonitor(application)
    private val welcomeSpeechHelper = WelcomeSpeechHelper(application)
    val otaManager = com.example.features.OtaUpdateAndDiagnosticsManager(application, viewModelScope)
    val quickNavHelper = com.example.features.QuickDestinationAndParkingHelper(application)
    val maintenanceStore = com.example.features.VehicleMaintenanceStore(application)
    val usbFolderManager = com.example.features.UsbAudioFolderManager(application)
    private val _whisperModeActive = MutableStateFlow(false)
    val whisperModeActive: StateFlow<Boolean> = _whisperModeActive.asStateFlow()
    private var preWhisperVolume: Int? = null

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val toastEvents = _toastEvents.asSharedFlow()

    private val obdManager = OptionalObdManager(application, viewModelScope) { alertMessage ->
        _toastEvents.tryEmit(alertMessage)
        if (preferences.value.voiceFeedbackEnabled) {
            welcomeSpeechHelper.speakGreeting(alertMessage)
        }
    }

    private val voiceManager = VoiceCommandManager(application, viewModelScope) { spokenText ->
        executeVoiceCommand(spokenText)
    }

    var onExternalVoiceTrigger: (() -> Unit)? = null

    private val _currentTab = MutableStateFlow(CockpitTab.COCKPIT)
    val currentTab: StateFlow<CockpitTab> = _currentTab.asStateFlow()

    private val _rightStageTab = MutableStateFlow(CockpitRightStageTab.MAP)
    val rightStageTab: StateFlow<CockpitRightStageTab> = _rightStageTab.asStateFlow()

    private val _hasInitializedYoutube = MutableStateFlow(false)
    val hasInitializedYoutube: StateFlow<Boolean> = _hasInitializedYoutube.asStateFlow()

    private val _isYoutubeAudioPlaying = MutableStateFlow(false)
    val isYoutubeAudioPlaying: StateFlow<Boolean> = _isYoutubeAudioPlaying.asStateFlow()

    private val _youtubePauseSignalToken = MutableStateFlow(0)
    val youtubePauseSignalToken: StateFlow<Int> = _youtubePauseSignalToken.asStateFlow()

    private val _learningSwcTarget = MutableStateFlow<SwcStalkButton?>(null)
    val learningSwcTarget: StateFlow<SwcStalkButton?> = _learningSwcTarget.asStateFlow()

    private val _isHardwareSettingsVisible = MutableStateFlow(false)

    private val _isDriveHubOpen = MutableStateFlow(false)
    val isDriveHubOpen: StateFlow<Boolean> = _isDriveHubOpen.asStateFlow()

    private val _selectedDriveSection = MutableStateFlow(DriveHubSection.SPORT)
    val selectedDriveSection: StateFlow<DriveHubSection> = _selectedDriveSection.asStateFlow()

    private val _welcomeSplashVisible = MutableStateFlow(false)
    val welcomeSplashVisible: StateFlow<Boolean> = _welcomeSplashVisible.asStateFlow()

    private val _welcomeSplashToken = MutableStateFlow(0)
    val welcomeSplashToken: StateFlow<Int> = _welcomeSplashToken.asStateFlow()

    private val _zeroToHundredState = MutableStateFlow(ZeroToHundredState())
    val zeroToHundredState: StateFlow<ZeroToHundredState> = _zeroToHundredState.asStateFlow()

    private val _manualNightLock = MutableStateFlow<Boolean?>(null)
    val manualNightLock: StateFlow<Boolean?> = _manualNightLock.asStateFlow()

    private val _currentHour = MutableStateFlow(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))

    private var splashEvaluated = false
    private var speedVolumeBaseLevel: Int? = null
    private var lastSpeedBoostStep: Int = 0
    private var zeroToHundredStartMs: Long = 0L
    private var zeroToHundredJob: Job? = null
    private var lastSyncedAudioUris: List<String>? = null
    private var lastSyncedHiddenIds: Set<String>? = null

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _appSearchQuery = MutableStateFlow("")
    val appSearchQuery: StateFlow<String> = _appSearchQuery.asStateFlow()

    private val _selectedAppCategory = MutableStateFlow(AppCategory.ALL)
    val selectedAppCategory: StateFlow<AppCategory> = _selectedAppCategory.asStateFlow()

    val preferences: StateFlow<CockpitPreferences> = prefsRepo.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CockpitPreferences()
    )

    val telemetry: StateFlow<TelemetryState> = telemetryManager.telemetry

    val sportTelemetry: StateFlow<SportTelemetryState> = combine(
        sportSensorMonitor.state,
        hardwareStore.pitchOffsetDeg,
        hardwareStore.rollOffsetDeg
    ) { raw, pOff, rOff ->
        raw.copy(
            pitchDegrees = raw.pitchDegrees - pOff,
            rollDegrees = raw.rollDegrees - rOff
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SportTelemetryState())

    val swcBindings = hardwareStore.swcBindings
    val setupBannerDismissed: StateFlow<Boolean> = hardwareStore.setupDismissed

    val mediaState: StateFlow<MediaUiState> = mediaController.uiState
    val activeDspPreset: StateFlow<CabinDspPreset> = dspManager.activePreset
    val voiceState: StateFlow<VoiceUiState> = voiceManager.voiceState

    val navigationHud = CockpitLiveBridgeBus.navigationHud
    val incomingCallHud = CockpitLiveBridgeBus.incomingCallHud

    private val _swcHudBanner = MutableStateFlow(SwcHudBannerState())
    val swcHudBanner: StateFlow<SwcHudBannerState> = _swcHudBanner.asStateFlow()

    val optionalObdState: StateFlow<OptionalObdState> = obdManager.state
    val obdDtcCodes: StateFlow<List<String>> = obdManager.dtcCodes

    val dayNightDecision: StateFlow<DayNightDecision> = combine(
        preferences,
        telemetry,
        _manualNightLock
    ) { p, t, lock ->
        val sysNight = DayNightCycleEvaluator.isSystemUiNightMode(getApplication())
        DayNightCycleEvaluator.evaluate(
            prefs = p,
            latitude = t.latitude,
            longitude = t.longitude,
            isTunnelDetected = t.isTunnelDetected,
            systemNightFlag = sysNight,
            manualNightLock = lock
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DayNightDecision(CockpitBackgroundTheme.OBSIDIAN, true, null, "Başlangıç")
    )

    val activeBackgroundTheme: StateFlow<CockpitBackgroundTheme> = combine(
        preferences,
        _currentHour,
        dayNightDecision
    ) { prefs, hour, decision ->
        if (prefs.autoDayNightThemeEnabled || _manualNightLock.value != null) {
            decision.theme
        } else {
            val isDaytime = hour in prefs.dayStartHour until prefs.nightStartHour
            if (isDaytime) prefs.dayBackgroundTheme else prefs.nightBackgroundTheme
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CockpitBackgroundTheme.OBSIDIAN)

    val pinnedApps: StateFlow<List<InstalledAppInfo>> = combine(
        _installedApps,
        preferences
    ) { apps, prefs ->
        val pinnedSet = prefs.pinnedPackages
        if (pinnedSet.isEmpty()) {
            apps.filter {
                it.category == AppCategory.NAVIGATION ||
                    it.category == AppCategory.MEDIA ||
                    it.category == AppCategory.COMMUNICATION
            }.take(8).ifEmpty { apps.take(8) }
        } else {
            val byPkg = apps.associateBy { it.packageName }
            val ordered = prefs.pinnedPackagesOrder.filter { it in pinnedSet }.distinct()
            val missing = pinnedSet.filterNot { it in ordered }
            (ordered + missing).mapNotNull { byPkg[it] }.take(8)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredApps: StateFlow<List<InstalledAppInfo>> = combine(
        _installedApps,
        _appSearchQuery,
        _selectedAppCategory,
        preferences
    ) { apps, query, category, prefs ->
        apps.filter { app ->
            val matchesCategory = when (category) {
                AppCategory.ALL -> true
                AppCategory.FAVORITES -> app.packageName in prefs.pinnedPackages
                else -> app.category == category
            }
            val matchesQuery = query.isBlank() ||
                app.label.contains(query.trim(), ignoreCase = true) ||
                app.packageName.contains(query.trim(), ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        telemetryManager.start(use24Hour = true)
        loadApps()
        if (hardwareStore.obdEnabled.value) {
            obdManager.setEnabled(true)
        }

        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                telemetryManager.setClockFormat(prefs.use24HourClock)
                if (lastSyncedAudioUris != prefs.customAudioUris || lastSyncedHiddenIds != prefs.hiddenBuiltInTrackIds) {
                    lastSyncedAudioUris = prefs.customAudioUris
                    lastSyncedHiddenIds = prefs.hiddenBuiltInTrackIds
                    mediaController.syncPlaylist(prefs.customAudioUris, prefs.hiddenBuiltInTrackIds)
                }
                voiceManager.ttsEnabled = prefs.voiceFeedbackEnabled
                _zeroToHundredState.update { it.copy(bestMs = prefs.bestZeroToHundredMs) }

                if (!splashEvaluated) {
                    splashEvaluated = true
                    if (prefs.welcomeSplashEnabled) {
                        _welcomeSplashToken.update { it + 1 }
                        _welcomeSplashVisible.value = true
                        if (prefs.welcomeVoiceEnabled) {
                            welcomeSpeechHelper.speakWelcome(prefs.topHeaderText.ifBlank { prefs.driverDisplayName })
                        }
                    }
                }
            }
        }

        viewModelScope.launch {
            telemetry.collect { t ->
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                if (_currentHour.value != hour) _currentHour.value = hour
                handleSpeedSensitiveVolume(t.speedKmh)
                handleZeroToHundredSpeedTick(t.speedKmh)
                quickNavHelper.onSpeedTick(t.speedKmh)
                maintenanceStore.onSpeedTick(t.speedKmh)
            }
        }
    }

    fun selectTab(tab: CockpitTab) {
        _isDriveHubOpen.value = false
        if (tab != CockpitTab.SETTINGS) {
            _learningSwcTarget.value = null
            updateSensorSubscription(driveHub = false, hwSettings = false)
        }
        _currentTab.value = tab
    }

    fun setHardwareSettingsVisible(visible: Boolean) {
        if (!visible) _learningSwcTarget.value = null
        updateSensorSubscription(driveHub = _isDriveHubOpen.value, hwSettings = visible)
    }

    private fun updateSensorSubscription(driveHub: Boolean, hwSettings: Boolean) {
        _isHardwareSettingsVisible.value = hwSettings
        if (driveHub || hwSettings) sportSensorMonitor.start() else sportSensorMonitor.stop()
    }

    fun selectRightStageTab(stage: CockpitRightStageTab) {
        if (stage == CockpitRightStageTab.PASSENGER_YT) {
            _hasInitializedYoutube.value = true
        }
        _rightStageTab.value = stage
    }

    fun openPassengerYouTubeInCockpit() {
        _isDriveHubOpen.value = false
        _currentTab.value = CockpitTab.COCKPIT
        _hasInitializedYoutube.value = true
        _rightStageTab.value = CockpitRightStageTab.PASSENGER_YT
    }

    fun onYoutubePlaybackStateChanged(playing: Boolean) {
        _isYoutubeAudioPlaying.value = playing
        if (playing && mediaState.value.isPlaying) {
            mediaController.togglePlayPause()
        }
    }

    fun pauseBackgroundYoutube() {
        _youtubePauseSignalToken.update { it + 1 }
        _isYoutubeAudioPlaying.value = false
    }

    fun closePassengerYouTube() {
        pauseBackgroundYoutube()
        _hasInitializedYoutube.value = false
        _rightStageTab.value = CockpitRightStageTab.MAP
    }

    fun dismissSetupBanner() {
        hardwareStore.dismissSetupBanner()
    }

    // === OPSIYONEL ELM327 OBD-II VE KALIBRASYON ===
    fun setObdEnabled(enabled: Boolean) {
        hardwareStore.setObdEnabled(enabled)
        obdManager.setEnabled(enabled)
        _toastEvents.tryEmit(if (enabled) "ELM327 OBD-II aktif edildi" else "OBD-II kapatıldı (0 arka plan yükü)")
    }

    fun onBluetoothPermissionGranted() {
        obdManager.startIfPermitted()
    }

    fun scanObdDtcCodes() {
        obdManager.scanDtcCodes()
        _toastEvents.tryEmit("ELM327 üzerinden arıza kodu (DTC) taranıyor...")
    }

    fun clearObdDtcCodes() {
        obdManager.clearDtcCodes()
        _toastEvents.tryEmit("Arıza kodları temizleme komutu gönderildi")
    }

    fun calibrateInclinometerAndG() {
        val raw = sportSensorMonitor.state.value
        hardwareStore.saveInclinometerZero(raw.pitchDegrees, raw.rollDegrees)
        sportSensorMonitor.resetPeakG()
        _toastEvents.tryEmit("Eğim açısı ve G-sensörü sıfırlandı")
    }

    // === SWC DIREKSIYON KUMANDASI OGRENME & KISA / 650ms UZUN BASIS ===
    fun startSwcLearning(target: SwcStalkButton) {
        _learningSwcTarget.value = target
    }

    fun cancelSwcLearning() {
        _learningSwcTarget.value = null
    }

    fun resetSwcBindings() {
        _learningSwcTarget.value = null
        hardwareStore.resetSwcBindings()
        _toastEvents.tryEmit("Direksiyon kumandası varsayılan tuşlara sıfırlandı")
    }

    fun onHardwareKeyCapturedForLearning(keyCode: Int): Boolean {
        val target = _learningSwcTarget.value ?: return false
        hardwareStore.saveSwcBinding(target, keyCode)
        _learningSwcTarget.value = null
        _toastEvents.tryEmit("${target.label} tuşu tanımlandı (Kod: $keyCode)")
        return true
    }

    fun resolveSwcStalk(keyCode: Int): SwcStalkButton? {
        return swcBindings.value.entries.firstOrNull { it.value == keyCode }?.key
    }

    fun executeSwcShortPress(stalk: SwcStalkButton) {
        val tr = Locale.forLanguageTag("tr-TR")
        val callRule = stalk.callDesc.lowercase(tr)
        if (callRule.contains("yanıt") || callRule.contains("ac") || callRule.contains("kabul")) {
            if (CockpitLiveBridgeBus.answerIncomingCall()) {
                _toastEvents.tryEmit("${stalk.label}: Çağrı yanıtlandı")
                return
            }
        } else if (callRule.contains("red") || callRule.contains("kapat")) {
            if (CockpitLiveBridgeBus.declineIncomingCall()) {
                _toastEvents.tryEmit("${stalk.label}: Çağrı reddedildi")
                return
            }
        }

        val desc = stalk.shortDesc.lowercase(tr)
        when {
            desc.contains("sonraki") || desc.contains("ileri") -> nextTrack()
            desc.contains("önceki") || desc.contains("onceki") || desc.contains("geri") -> previousTrack()
            desc.contains("oynat") || desc.contains("duraklat") -> togglePlayPause()
            desc.contains("kaynak") || desc.contains("mod") || desc.contains("sahne") -> cycleCockpitModeFromSwc()
            stalk.defaultKeyCode == KeyEvent.KEYCODE_MEDIA_NEXT || stalk.ordinal == 0 -> nextTrack()
            stalk.defaultKeyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS || stalk.ordinal == 1 -> previousTrack()
            else -> togglePlayPause()
        }
    }

    fun executeSwcLongPress(stalk: SwcStalkButton) {
        val tr = Locale.forLanguageTag("tr-TR")
        val callRule = stalk.callDesc.lowercase(tr)
        if (callRule.contains("red") && CockpitLiveBridgeBus.declineIncomingCall()) {
            _toastEvents.tryEmit("${stalk.label}: Çağrı reddedildi")
            return
        }

        val desc = stalk.longDesc.lowercase(tr)
        when {
            desc.contains("sesli") || desc.contains("mikrofon") || desc.contains("asistan") -> {
                onExternalVoiceTrigger?.invoke()
            }
            desc.contains("sessiz") || desc.contains("mute") -> {
                toggleMute()
                _toastEvents.tryEmit("${stalk.label}: Ses durumu değiştirildi")
            }
            desc.contains("ileri") || desc.contains("10") -> {
                val dur = mediaState.value.durationMs
                if (dur > 0L) {
                    seekTo((mediaState.value.positionMs + 10_000L).coerceAtMost(dur))
                    _toastEvents.tryEmit("${stalk.label}: +10 sn ileri sarıldı")
                } else {
                    nextTrack()
                }
            }
            desc.contains("geri") || desc.contains("başa") -> {
                if (mediaState.value.durationMs > 0L) {
                    seekTo((mediaState.value.positionMs - 10_000L).coerceAtLeast(0L))
                    _toastEvents.tryEmit("${stalk.label}: -10 sn geri sarıldı")
                } else {
                    previousTrack()
                }
            }
            desc.contains("harita") || desc.contains("navigasyon") -> {
                selectTab(CockpitTab.COCKPIT)
                selectRightStageTab(CockpitRightStageTab.MAP)
                _toastEvents.tryEmit("${stalk.label}: Canlı Harita")
            }
            stalk.ordinal == 0 -> {
                val dur = mediaState.value.durationMs
                if (dur > 0L) seekTo((mediaState.value.positionMs + 10_000L).coerceAtMost(dur)) else nextTrack()
                _toastEvents.tryEmit("${stalk.label} (Uzun): +10 sn")
            }
            stalk.ordinal == 1 -> {
                seekTo((mediaState.value.positionMs - 10_000L).coerceAtLeast(0L))
                _toastEvents.tryEmit("${stalk.label} (Uzun): -10 sn")
            }
            else -> {
                onExternalVoiceTrigger?.invoke()
            }
        }
    }

    private fun cycleCockpitModeFromSwc() {
        if (_currentTab.value != CockpitTab.COCKPIT) {
            selectTab(CockpitTab.COCKPIT)
            _toastEvents.tryEmit("Kokpit ekranı")
        } else {
            val nextStage = if (_rightStageTab.value == CockpitRightStageTab.MAP) {
                CockpitRightStageTab.PASSENGER_YT
            } else {
                CockpitRightStageTab.MAP
            }
            selectRightStageTab(nextStage)
            _toastEvents.tryEmit("Sahne: ${nextStage.title}")
        }
    }

    fun cycleCabinDspPreset() {
        val next = dspManager.cyclePreset()
        _toastEvents.tryEmit("Akustik Profil: ${next.title} (${next.badge})")
    }

    fun scanDeviceAndUsbAudio(silentIfEmpty: Boolean = true, usbHotplug: Boolean = false) {
        viewModelScope.launch {
            val folders = UsbFolderScanner.scanFolders(getApplication())
            val discoveredUris = folders
                .flatMap { it.tracks }
                .mapNotNull { it.contentUriString }
                .distinct()
            if (discoveredUris.isNotEmpty()) {
                val existing = preferences.value.customAudioUris.toSet()
                val newlyAddedCount = discoveredUris.count { it !in existing }
                prefsRepo.addCustomAudioUris(discoveredUris)
                if (usbHotplug || newlyAddedCount > 0 || !silentIfEmpty) {
                    _toastEvents.tryEmit("Müzik arşivi güncellendi (${discoveredUris.size} parça)")
                }
            } else if (!silentIfEmpty) {
                _toastEvents.tryEmit("Cihazda veya USB bellekte müzik dosyası bulunamadı")
            }
        }
    }

    fun launchNearbyFuelNavigation() {
        val app = getApplication<Application>()
        val mapsFuelIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=benzin+istasyonu")).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val genericFuelIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=benzin+istasyonu")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!runCatching { app.startActivity(mapsFuelIntent) }.isSuccess &&
            !runCatching { app.startActivity(genericFuelIntent) }.isSuccess
        ) {
            launchNavigation()
        }
    }

    fun navigateBackToCockpit() {
        _isDriveHubOpen.value = false
        updateSensorSubscription(driveHub = false, hwSettings = false)
        _currentTab.value = CockpitTab.COCKPIT
    }

    fun openDriveHub(section: DriveHubSection = DriveHubSection.SPORT) {
        _selectedDriveSection.value = section
        _isDriveHubOpen.value = true
        updateSensorSubscription(driveHub = true, hwSettings = _isHardwareSettingsVisible.value)
    }

    fun selectDriveSection(section: DriveHubSection) {
        _selectedDriveSection.value = section
    }

    fun closeDriveHub() {
        _isDriveHubOpen.value = false
        updateSensorSubscription(driveHub = false, hwSettings = _isHardwareSettingsVisible.value)
    }

    fun dismissWelcomeSplash() {
        _welcomeSplashVisible.value = false
    }

    fun replayWelcomeSplash() {
        _welcomeSplashToken.update { it + 1 }
        _welcomeSplashVisible.value = true
        if (preferences.value.welcomeVoiceEnabled) {
            welcomeSpeechHelper.speakWelcome(preferences.value.topHeaderText.ifBlank { preferences.value.driverDisplayName })
        }
    }

    fun cycleManualDayNightLock() {
        _manualNightLock.value = when (_manualNightLock.value) {
            null -> !dayNightDecision.value.isNightActive
            true -> false
            false -> null
        }
        val msg = when (_manualNightLock.value) {
            true -> "Gece teması kilitlendi"
            false -> "Gündüz teması kilitlendi"
            null -> "Otomatik Gece/Gündüz döngüsü aktif"
        }
        _toastEvents.tryEmit(msg)
    }

    fun answerIncomingCall() {
        if (!CockpitLiveBridgeBus.answerIncomingCall()) launchDialer()
    }

    fun declineIncomingCall() {
        if (!CockpitLiveBridgeBus.declineIncomingCall()) CockpitLiveBridgeBus.clearIncomingCall()
    }

    fun openNotificationAccessSettings() = openSystemSetting(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    fun launchPassengerYouTube() {
        if (!appsRepo.launchPassengerYouTube()) _toastEvents.tryEmit("Harici YouTube uygulaması bulunamadı")
    }

    fun launchAndroidAutoReceiver() {
        val receiver = appsRepo.findAndroidAutoReceiverApp(_installedApps.value)
        if (receiver != null && appsRepo.launchApp(receiver)) return
        selectTab(CockpitTab.SETTINGS)
        _toastEvents.tryEmit("Zlink / Tlink / HUR bulunamadı; Ayarlar açıldı")
    }

    fun launchRadioOrMedia() {
        if (!appsRepo.launchRadio(_installedApps.value)) selectTab(CockpitTab.MEDIA)
    }

    fun loadApps(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            val apps = appsRepo.loadInstalledApps(forceRefresh = forceRefresh)
            _installedApps.value = apps
            val defaultPins = apps.filter {
                it.category == AppCategory.NAVIGATION ||
                    it.category == AppCategory.MEDIA ||
                    it.category == AppCategory.COMMUNICATION
            }.take(8).map { it.packageName }.ifEmpty { apps.take(8).map { it.packageName } }
            prefsRepo.setPinnedPackagesIfEmpty(defaultPins)
        }
    }

    fun setAppSearchQuery(query: String) { _appSearchQuery.value = query }
    fun setAppCategory(category: AppCategory) { _selectedAppCategory.value = category }
    fun togglePinnedApp(packageName: String) { viewModelScope.launch { prefsRepo.togglePinnedPackage(packageName) } }

    fun swapPinnedApps(indexA: Int, indexB: Int) {
        val visible = pinnedApps.value.map { it.packageName }.toMutableList()
        if (indexA !in visible.indices || indexB !in visible.indices || indexA == indexB) return
        val tmp = visible[indexA]
        visible[indexA] = visible[indexB]
        visible[indexB] = tmp
        val extras = preferences.value.pinnedPackagesOrder.filter {
            it in preferences.value.pinnedPackages && it !in visible
        } + preferences.value.pinnedPackages.filterNot {
            it in visible || it in preferences.value.pinnedPackagesOrder
        }
        viewModelScope.launch { prefsRepo.setPinnedPackagesOrder(visible + extras) }
    }

    fun launchApp(app: InstalledAppInfo) { if (!appsRepo.launchApp(app)) _toastEvents.tryEmit("${app.label} başlatılamadı") }
    fun launchNavigation() { if (!appsRepo.launchNavigation()) _toastEvents.tryEmit("Google Maps bulunamadı") }
    fun showGestureFeedback(message: String) {
        _toastEvents.tryEmit(message)
    }

    fun toggleWhisperMode() {
        val currentVol = mediaState.value.systemVolume
        val maxVol = mediaState.value.maxVolume.coerceAtLeast(1)
        if (!_whisperModeActive.value) {
            preWhisperVolume = currentVol
            _whisperModeActive.value = true
            val target = (maxVol * 0.20f).toInt().coerceAtLeast(1)
            mediaController.setSystemVolume(target)
            _toastEvents.tryEmit("Sohbet / Gişe modu aktif (%20 ses)")
        } else {
            _whisperModeActive.value = false
            val restore = (preWhisperVolume ?: (maxVol / 2)).coerceIn(1, maxVol)
            preWhisperVolume = null
            speedVolumeBaseLevel = (restore - lastSpeedBoostStep).coerceAtLeast(0)
            mediaController.setSystemVolume(restore)
            _toastEvents.tryEmit("Ses seviyesi normale döndü")
        }
    }

    fun startQuickHomeNavigation(): Boolean {
        val ok = quickNavHelper.startQuickNavigation(com.example.features.QuickDestinationAndParkingHelper.SLOT_HOME)
        if (!ok) {
            _toastEvents.tryEmit("Ev konumu kayıtlı değil — Güncelleme & Asistan sekmesinden tek tuşla kaydedin")
        }
        return ok
    }

    fun openHeadUnitFileManager() {
        if (!com.example.integrations.McuHeadUnitBridge.openSystemFileManager(getApplication())) {
            _toastEvents.tryEmit("Teyp dosya yöneticisi bulunamadı")
        }
    }

    fun importUsbFolderToPlayer(folder: com.example.features.ExternalUsbFolder) {
        _toastEvents.tryEmit("'${folder.name}' klasörü (${folder.tracks.size} parça) arşive bağlanıyor...")
        usbFolderManager.pinFolderAndIndexMediaStore(folder) {
            scanDeviceAndUsbAudio(silentIfEmpty = false)
        }
        scanDeviceAndUsbAudio(silentIfEmpty = true)
    }

    fun launchDialer() {
        if (!appsRepo.launchDialer(_installedApps.value)) {
            if (appsRepo.openSystemSetting(Settings.ACTION_BLUETOOTH_SETTINGS)) {
                _toastEvents.tryEmit("Telefon uygulaması bulunamadı, Bluetooth ayarları açılıyor")
            } else {
                _toastEvents.tryEmit("Telefon veya Bluetooth uygulaması açılamadı")
            }
        }
    }
    fun openSystemSetting(action: String = Settings.ACTION_SETTINGS) { if (!appsRepo.openSystemSetting(action)) _toastEvents.tryEmit("Sistem ayarları açılamadı") }
    fun onLocationPermissionResult() = telemetryManager.refreshLocationStatus()
    fun resetTrip() { telemetryManager.resetTrip(); _toastEvents.tryEmit("Yolculuk sayacı sıfırlandı") }

    fun togglePlayPause() {
        val startingPlayback = !(mediaState.value.isPlaying || mediaState.value.externalIsPlaying)
        if (startingPlayback && _isYoutubeAudioPlaying.value) {
            pauseBackgroundYoutube()
        }
        mediaController.togglePlayPause()
    }

    fun playTrack(track: MediaTrack) {
        if (_isYoutubeAudioPlaying.value) {
            pauseBackgroundYoutube()
        }
        mediaController.playTrack(track)
    }

    fun nextTrack() = mediaController.nextTrack()
    fun previousTrack() = mediaController.previousTrack()
    fun seekTo(ms: Long) = mediaController.seekTo(ms)
    fun toggleShuffle() = mediaController.toggleShuffle()
    fun toggleRepeat() = mediaController.toggleRepeat()
    fun setMediaControlMode(mode: MediaControlMode) = mediaController.setControlMode(mode)
    fun setSystemVolume(level: Int) {
        mediaController.setSystemVolume(level)
        if (preferences.value.speedVolumeEnabled) {
            speedVolumeBaseLevel = (level - lastSpeedBoostStep).coerceIn(0, mediaState.value.maxVolume)
        }
    }
    fun toggleMute() = mediaController.toggleMute()
    fun refreshSystemVolume() = mediaController.refreshSystemVolume()

    fun addCustomAudioUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            prefsRepo.addCustomAudioUris(uris.map { it.toString() })
            _toastEvents.tryEmit(if (uris.size == 1) "Ses dosyası eklendi" else "${uris.size} ses dosyası eklendi")
        }
    }

    fun removeCustomAudioTrack(track: MediaTrack) {
        mediaController.removeTrackImmediately(track)
        viewModelScope.launch {
            if (track.isBuiltIn) prefsRepo.hideBuiltInTrack(track.id)
            else track.contentUriString?.let { prefsRepo.removeCustomAudioUri(it) }
            _toastEvents.tryEmit("\"${track.title}\" listeden kaldırıldı")
        }
    }

    fun setVehicleName(name: String) { viewModelScope.launch { prefsRepo.setVehicleName(name); _toastEvents.tryEmit("Araç profili güncellendi") } }
    fun setTopHeaderText(text: String) { viewModelScope.launch { prefsRepo.setTopHeaderText(text); _toastEvents.tryEmit("Üst yazı güncellendi") } }
    fun setAccentTheme(theme: CockpitAccentTheme) { viewModelScope.launch { prefsRepo.setAccentTheme(theme) } }
    fun setBackgroundTheme(theme: CockpitBackgroundTheme) { _manualNightLock.value = null; viewModelScope.launch { prefsRepo.setBackgroundTheme(theme) } }
    fun setDisplayScale(scale: CockpitDisplayScale) { viewModelScope.launch { prefsRepo.setDisplayScale(scale) } }
    fun setOrientationMode(mode: CockpitOrientationMode) { viewModelScope.launch { prefsRepo.setOrientationMode(mode) } }
    fun setSpeedUnit(unit: SpeedUnit) { viewModelScope.launch { prefsRepo.setSpeedUnit(unit) } }
    fun setUse24HourClock(use24h: Boolean) { viewModelScope.launch { prefsRepo.setUse24HourClock(use24h) } }
    fun setKeepScreenOn(keepOn: Boolean) { viewModelScope.launch { prefsRepo.setKeepScreenOn(keepOn) } }
    fun toggleNightDimmer() { viewModelScope.launch { prefsRepo.setNightDimmer(!preferences.value.nightDimmerEnabled) } }
    fun setVoiceFeedbackEnabled(enabled: Boolean) { viewModelScope.launch { prefsRepo.setVoiceFeedbackEnabled(enabled) } }
    fun setBrightnessFraction(fraction: Float) {
        DayNightCycleEvaluator.tryApplyHardwareBacklight(getApplication(), fraction)
        viewModelScope.launch { prefsRepo.setBrightnessFraction(fraction) }
    }
    fun setHeroImageFitMode(mode: HeroImageFitMode) { viewModelScope.launch { prefsRepo.setHeroImageFitMode(mode) } }
    fun setWelcomeSplashEnabled(enabled: Boolean) { viewModelScope.launch { prefsRepo.setWelcomeSplashEnabled(enabled) } }
    fun setWelcomeVoiceEnabled(enabled: Boolean) { viewModelScope.launch { prefsRepo.setWelcomeVoiceEnabled(enabled) } }
    fun setAutoDayNightThemeEnabled(enabled: Boolean) { _manualNightLock.value = null; viewModelScope.launch { prefsRepo.setAutoDayNightThemeEnabled(enabled) } }
    fun setDayBackgroundTheme(theme: CockpitBackgroundTheme) { viewModelScope.launch { prefsRepo.setDayBackgroundTheme(theme) } }
    fun setNightBackgroundTheme(theme: CockpitBackgroundTheme) { viewModelScope.launch { prefsRepo.setNightBackgroundTheme(theme) } }
    fun setMusicGlowEnabled(enabled: Boolean) { viewModelScope.launch { prefsRepo.setMusicGlowEnabled(enabled) } }
    fun setSpeedVolumeEnabled(enabled: Boolean) {
        if (enabled) {
            speedVolumeBaseLevel = mediaState.value.systemVolume
            lastSpeedBoostStep = 0
        } else {
            speedVolumeBaseLevel?.let { if (lastSpeedBoostStep > 0) mediaController.setSystemVolume(it) }
            speedVolumeBaseLevel = null
            lastSpeedBoostStep = 0
        }
        viewModelScope.launch { prefsRepo.setSpeedVolumeEnabled(enabled) }
    }

    private fun handleSpeedSensitiveVolume(speedKmh: Float) {
        if (!preferences.value.speedVolumeEnabled || mediaState.value.isMuted || _whisperModeActive.value) return
        val currentVol = mediaState.value.systemVolume
        val maxVol = mediaState.value.maxVolume.coerceAtLeast(1)
        val base = speedVolumeBaseLevel?.let { savedBase ->
            val expected = (savedBase + lastSpeedBoostStep).coerceIn(0, maxVol)
            if (currentVol != expected) {
                (currentVol - lastSpeedBoostStep).coerceIn(0, maxVol).also { speedVolumeBaseLevel = it }
            } else {
                savedBase
            }
        } ?: currentVol.also { speedVolumeBaseLevel = it }
        val targetBoost = when {
            speedKmh >= 112f -> 3
            speedKmh >= 77f -> if (lastSpeedBoostStep >= 3 && speedKmh >= 104f) 3 else 2
            speedKmh >= 42f -> if (lastSpeedBoostStep >= 2 && speedKmh >= 69f) 2 else 1
            speedKmh < 34f -> 0
            else -> lastSpeedBoostStep
        }
        if (targetBoost != lastSpeedBoostStep) {
            lastSpeedBoostStep = targetBoost
            mediaController.setSystemVolume((base + targetBoost).coerceIn(0, mediaState.value.maxVolume))
        }
    }

    fun resetPeakG() = sportSensorMonitor.resetPeakG()

    fun armZeroToHundred() {
        zeroToHundredJob?.cancel()
        zeroToHundredStartMs = 0L
        _zeroToHundredState.update { it.copy(phase = ZeroToHundredPhase.ARMED, elapsedMs = 0L) }
        _toastEvents.tryEmit("0–100 ölçümü hazır: Harekete geçince başlar")
    }

    fun resetZeroToHundred() {
        zeroToHundredJob?.cancel()
        zeroToHundredStartMs = 0L
        _zeroToHundredState.update { it.copy(phase = ZeroToHundredPhase.IDLE, elapsedMs = 0L) }
    }

    private fun handleZeroToHundredSpeedTick(speedKmh: Float) {
        val current = _zeroToHundredState.value
        when (current.phase) {
            ZeroToHundredPhase.ARMED -> if (speedKmh >= 3f) {
                zeroToHundredStartMs = System.currentTimeMillis()
                _zeroToHundredState.update { it.copy(phase = ZeroToHundredPhase.RUNNING, elapsedMs = 0L) }
                zeroToHundredJob?.cancel()
                zeroToHundredJob = viewModelScope.launch {
                    while (_zeroToHundredState.value.phase == ZeroToHundredPhase.RUNNING) {
                        _zeroToHundredState.update { it.copy(elapsedMs = (System.currentTimeMillis() - zeroToHundredStartMs).coerceAtLeast(0L)) }
                        delay(50L)
                    }
                }
            }
            ZeroToHundredPhase.RUNNING -> if (speedKmh >= 100f) {
                zeroToHundredJob?.cancel()
                val finalMs = (System.currentTimeMillis() - zeroToHundredStartMs).coerceAtLeast(100L)
                val prevBest = current.bestMs
                val newBest = if (prevBest == null || finalMs < prevBest) finalMs else prevBest
                _zeroToHundredState.value = ZeroToHundredState(ZeroToHundredPhase.FINISHED, finalMs, newBest)
                if (newBest != prevBest) viewModelScope.launch { prefsRepo.setBestZeroToHundredMs(newBest) }
                _toastEvents.tryEmit("0–100 tamamlandı: ${String.format(Locale.US, "%.2f", finalMs / 1000f)} sn")
            }
            else -> Unit
        }
    }

    fun saveCurrentParkingLocation() {
        val loc = telemetryManager.getBestCurrentLocation()
        val lat = loc?.latitude ?: telemetry.value.latitude
        val lng = loc?.longitude ?: telemetry.value.longitude
        if (lat == null || lng == null) {
            _toastEvents.tryEmit("Konum alınamadı. GPS sinyali veya konum iznini kontrol edin")
            return
        }
        viewModelScope.launch {
            prefsRepo.setParkedLocation(ParkedLocation(lat, lng, System.currentTimeMillis()))
            _toastEvents.tryEmit("Park yeri kaydedildi")
        }
    }

    fun openParkedCarDirections() {
        val parked = preferences.value.parkedLocation ?: run { _toastEvents.tryEmit("Önce park yerini kaydedin"); return }
        val app = getApplication<Application>()
        val navIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${parked.latitude},${parked.longitude}&mode=w"))
            .apply { setPackage("com.google.android.apps.maps"); addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:${parked.latitude},${parked.longitude}?q=${parked.latitude},${parked.longitude}(Aracım)"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!runCatching { app.startActivity(navIntent) }.isSuccess && !runCatching { app.startActivity(geoIntent) }.isSuccess) {
            _toastEvents.tryEmit("Google Maps uygulaması bulunamadı")
        }
    }

    fun clearParkingLocation() { viewModelScope.launch { prefsRepo.setParkedLocation(null); _toastEvents.tryEmit("Park kaydı temizlendi") } }

    fun saveCurrentTripToLog() {
        val t = telemetry.value
        if (t.tripDistanceKm < 0.05f && t.tripDurationSeconds < 10L) {
            _toastEvents.tryEmit("Kaydetmek için önce kısa bir sürüş yapın")
            return
        }
        val avgSpeed = if (t.tripDurationSeconds > 0L) (t.tripDistanceKm / (t.tripDurationSeconds / 3600f)).coerceAtMost(350f) else 0f
        val dateStr = SimpleDateFormat("d MMM HH:mm", Locale.forLanguageTag("tr-TR")).format(Date())
        viewModelScope.launch {
            prefsRepo.addTripLog(TripLogEntry(UUID.randomUUID().toString(), System.currentTimeMillis(), dateStr, t.tripDistanceKm, t.tripDurationSeconds, avgSpeed, t.maxSpeedKmh))
            _toastEvents.tryEmit("Sürüş günlüğe kaydedildi")
        }
    }

    fun removeTripLog(id: String) { viewModelScope.launch { prefsRepo.removeTripLog(id) } }

    fun addFuelLog(liters: Float, totalCostTl: Float, distanceKm: Float) {
        if (liters <= 0f || totalCostTl <= 0f) { _toastEvents.tryEmit("Litre ve tutar sıfırdan büyük olmalı"); return }
        val dateStr = SimpleDateFormat("d MMM", Locale.forLanguageTag("tr-TR")).format(Date())
        viewModelScope.launch {
            prefsRepo.addFuelLog(FuelLogEntry(UUID.randomUUID().toString(), System.currentTimeMillis(), dateStr, liters, totalCostTl, distanceKm.coerceAtLeast(0f)))
            _toastEvents.tryEmit("Yakıt kaydı eklendi")
        }
    }

    fun removeFuelLog(id: String) { viewModelScope.launch { prefsRepo.removeFuelLog(id) } }

    fun saveCustomHeroImage(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val cr = app.contentResolver
                    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
                    val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
                    var sampleSize = 1
                    while (maxDim / sampleSize > 1024) sampleSize *= 2
                    val bitmap = cr.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sampleSize })
                    } ?: return@runCatching null
                    val usePng = bitmap.hasAlpha()
                    val destFile = File(app.filesDir, if (usePng) "tekbas_hero_custom.png" else "tekbas_hero_custom.jpg")
                    FileOutputStream(destFile).use { out ->
                        bitmap.compress(if (usePng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 92, out)
                    }
                    bitmap.recycle()
                    destFile.absolutePath
                }.getOrNull()
            }
            if (savedPath != null) {
                prefsRepo.setHeroImage(savedPath, System.currentTimeMillis())
                _toastEvents.tryEmit("Görsel güncellendi")
            } else {
                _toastEvents.tryEmit("Görsel okunamadı")
            }
        }
    }

    fun clearCustomHeroImage() {
        val app = getApplication<Application>()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { File(app.filesDir, "tekbas_hero_custom.png").delete() }
                runCatching { File(app.filesDir, "tekbas_hero_custom.jpg").delete() }
            }
            prefsRepo.setHeroImage(null, System.currentTimeMillis())
            _toastEvents.tryEmit("Varsayılan görsele dönüldü")
        }
    }

    fun hasMicPermission(): Boolean = voiceManager.checkMicPermission()
    fun onMicPermissionGranted(startImmediately: Boolean = true) { if (voiceManager.checkMicPermission() && startImmediately) voiceManager.startListening() }
    fun startVoiceListening() = voiceManager.startListening()
    fun stopVoiceListening() = voiceManager.stopListening()
    fun cancelVoiceListening() = voiceManager.cancelListening()
    fun dismissVoiceFeedback() = voiceManager.dismissFeedback()
    fun canLaunchSpeechActivity(): Boolean = voiceManager.canLaunchSpeechActivity()
    fun buildSpeechFallbackIntent() = voiceManager.buildSpeechIntent()
    fun runQuickVoiceCommand(commandText: String) = voiceManager.processSpokenCommand(commandText, speakOut = true)

    private fun executeVoiceCommand(spokenText: String): String {
        val low = spokenText.lowercase(Locale.forLanguageTag("tr-TR"))
        if ("eve git" in low || "ev rotası" in low || "evime git" in low) {
            return if (startQuickHomeNavigation()) "Ev rotası başlatılıyor" else "Ev konumu henüz kaydedilmemiş"
        }
        if ("sohbet" in low || "gişe" in low) {
            toggleWhisperMode()
            return if (_whisperModeActive.value) "Sohbet modu açıldı" else "Ses normale döndü"
        }
        if ("güncellemeyi kontrol" in low || "güncelleme kontrol" in low) {
            otaManager.checkForUpdates()
            return "Güncellemeler kontrol ediliyor"
        }
        return when (val action = VoiceCommandParser.parse(spokenText, _installedApps.value)) {
        is VoiceAction.OpenNavigation -> if (appsRepo.launchNavigation(action.destinationQuery)) "Tamam, Google Maps açılıyor" else "Google Maps bulunamadı"
        VoiceAction.OpenDialer -> if (appsRepo.launchDialer(_installedApps.value)) "Tamam, arıyorum" else "Telefon açılamadı"
        VoiceAction.OpenRadio -> { launchRadioOrMedia(); "Tamam, radyoya bağlanıyorum" }
        VoiceAction.OpenBluetooth -> { openSystemSetting(Settings.ACTION_BLUETOOTH_SETTINGS); "Bluetooth ayarları açılıyor" }
        VoiceAction.OpenWifi -> { openSystemSetting(Settings.ACTION_WIFI_SETTINGS); "Wi-Fi ayarları açılıyor" }
        VoiceAction.OpenAndroidAutoBridge -> { launchAndroidAutoReceiver(); "Oto ekranı açılıyor" }
        VoiceAction.OpenPassengerYouTube -> { openPassengerYouTubeInCockpit(); "Yolcu ekranı açıldı" }
        VoiceAction.CalibrateInclinometer -> { calibrateInclinometerAndG(); "Eğim ve G sensörü sıfırlandı" }
        VoiceAction.PlayMedia -> { if (!mediaState.value.isPlaying) togglePlayPause(); "Müzik başlatılıyor" }
        VoiceAction.PauseMedia -> {
            if (_isYoutubeAudioPlaying.value) pauseBackgroundYoutube()
            if (mediaState.value.isPlaying) togglePlayPause()
            "Medya duraklatıldı"
        }
        VoiceAction.NextTrack -> { nextTrack(); "Sonraki parça" }
        VoiceAction.PreviousTrack -> { previousTrack(); "Önceki parça" }
        VoiceAction.ToggleShuffle -> { toggleShuffle(); "Karışık çalma değiştirildi" }
        VoiceAction.ToggleRepeat -> { toggleRepeat(); "Tekrar modu değiştirildi" }
        VoiceAction.VolumeUp -> { setSystemVolume((mediaState.value.systemVolume + 2).coerceAtMost(mediaState.value.maxVolume)); "Ses artırıldı" }
        VoiceAction.VolumeDown -> { setSystemVolume((mediaState.value.systemVolume - 2).coerceAtLeast(0)); "Ses kısıldı" }
        VoiceAction.MuteAudio -> { setSystemVolume(0); "Ses kapatıldı" }
        VoiceAction.UnmuteAudio -> { toggleMute(); "Ses açıldı" }
        is VoiceAction.OpenDriveSection -> { openDriveHub(action.section); "Tamam, ${action.section.title} açılıyor" }
        is VoiceAction.SwitchRightStage -> { selectRightStageTab(action.stage); "Tamam, ${action.stage.title} sahnesi" }
        is VoiceAction.SwitchTab -> { selectTab(action.tab); "Tamam, ${action.tab.title}" }
        is VoiceAction.SetNightMode -> { _manualNightLock.value = action.enabled ?: !dayNightDecision.value.isNightActive; "Tema güncellendi" }
        VoiceAction.ResetTrip -> { resetTrip(); "Sayaç sıfırlandı" }
        VoiceAction.AskTime -> "Saat ${telemetry.value.currentTimeText}"
        VoiceAction.AskDate -> "Bugün ${telemetry.value.currentDateText}"
        VoiceAction.AskSpeed -> "Hızınız ${telemetry.value.speedKmh.toInt()} km/s"
        is VoiceAction.LaunchAppByName -> {
            val app = _installedApps.value.firstOrNull { it.packageName == action.packageName }
            if (app != null && appsRepo.launchApp(app)) "${action.label} açılıyor" else "${action.label} açılamadı"
        }
        is VoiceAction.Unknown -> "Anlayamadım, tekrar söyler misiniz?"
    }
    }

    override fun onCleared() {
        super.onCleared()
        zeroToHundredJob?.cancel()
        obdManager.stop()
        sportSensorMonitor.stop()
        welcomeSpeechHelper.shutdown()
        telemetryManager.stop()
        dspManager.release()
        mediaController.release()
        voiceManager.release()
    }
}