package com.example.data

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap

enum class CockpitTab(val title: String) {
    COCKPIT("Kokpit"),
    MEDIA("Medya"),
    APPS("Uyg."),
    SETTINGS("Ayarlar")
}

enum class CockpitRightStageTab(val title: String) {
    MAP("Harita"),
    MEDIA("Medya"),
    PASSENGER_YT("Yolcu YT"),
    OBD_SPORT("OBD/Spor")
}

enum class CockpitAccentTheme(val displayName: String) {
    CYAN("Ford Buz Mavisi"),
    AMBER("Kehribar"),
    EMERALD("Zümrüt"),
    CRIMSON("Sport Kırmızı")
}

enum class CockpitBackgroundTheme(val displayName: String) {
    OBSIDIAN("Ford Karbon"),
    MIDNIGHT_BLUE("Gece Mavisi"),
    CARBON_GRAPHITE("Karbon Gri"),
    DEEP_EMERALD("Koyu Zümrüt"),
    BORDEAUX_NIGHT("Bordo Gece"),
    LIGHT_BLUE("Açık Mavi"),
    ICE_DAYLIGHT("Yansımasız Gündüz"),
    ROYAL_GOLD("Altın")
}

enum class CockpitDisplayScale(val displayName: String, val fixedFactor: Float?) {
    AUTO("Otomatik", null),
    COMPACT("Kompakt", 0.85f),
    STANDARD("Standart", 1.0f),
    LARGE("Büyük", 1.15f)
}

enum class CockpitOrientationMode(val displayName: String) {
    LANDSCAPE("Yatay"),
    PORTRAIT("Dikey"),
    AUTO("Otomatik")
}

enum class SpeedUnit(val label: String, val multiplierFromKmh: Float) {
    KMH("km/s", 1f),
    MPH("mph", 0.621371f)
}

enum class HeroImageFitMode(val label: String) {
    COVER("Fotoğraf"),
    EMBLEM("Amblem")
}

enum class AppCategory(val label: String) {
    ALL("Tümü"),
    FAVORITES("Favoriler"),
    NAVIGATION("Navigasyon"),
    MEDIA("Medya"),
    COMMUNICATION("İletişim")
}

data class InstalledAppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val category: AppCategory,
    val icon: ImageBitmap?
)

enum class MediaControlMode(val label: String) {
    INTERNAL_PLAYER("Tekbaş Oynatıcı"),
    SYSTEM_MEDIA_KEYS("Harici Medya")
}

data class MediaTrack(
    val id: String,
    val title: String,
    val artist: String,
    val sourceLabel: String,
    val durationMs: Long,
    val rawResId: Int? = null,
    val contentUriString: String? = null,
    val isBuiltIn: Boolean = false
)

data class MediaUiState(
    val tracks: List<MediaTrack> = emptyList(),
    val currentTrack: MediaTrack? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffle: Boolean = false,
    val isRepeat: Boolean = false,
    val controlMode: MediaControlMode = MediaControlMode.INTERNAL_PLAYER,
    val systemVolume: Int = 6,
    val maxVolume: Int = 15,
    val isMuted: Boolean = false,
    val currentAlbumArt: Bitmap? = null,
    val statusNote: String? = null,
    val externalTrackTitle: String? = null,
    val externalArtist: String? = null,
    val externalAppName: String? = null,
    val externalIsPlaying: Boolean = false
)

data class OptionalObdState(
    val isEnabled: Boolean = false,
    val isConnected: Boolean = false,
    val rpm: Int = 0,
    val coolantTempC: Int? = null,
    val batteryVolts: Float? = null,
    val instantFuelL100: Float? = null,
    val coolantAlertLimitC: Int = 98,
    val voltageAlertLimitV: Float = 13.0f
)

data class TelemetryState(
    val speedKmh: Float = 0f,
    val maxSpeedKmh: Float = 0f,
    val bearingDegrees: Float = 0f,
    val compassLabel: String = "K",
    val altitudeMeters: Int? = null,
    val tripDistanceKm: Float = 0f,
    val tripDurationSeconds: Long = 0L,
    val hasLocationPermission: Boolean = false,
    val isGpsEnabled: Boolean = false,
    val isGpsFixAcquired: Boolean = false,
    val isTunnelDetected: Boolean = false,
    val isBluetoothEnabled: Boolean = true,
    val hasBattery: Boolean = true,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val isNetworkConnected: Boolean = false,
    val currentTimeText: String = "--:--",
    val currentDateText: String = "---",
    val latitude: Double? = null,
    val longitude: Double? = null
)

enum class DriveHubSection(val title: String) {
    SPORT("Spor"),
    PARK("Park"),
    JOURNAL("Günlük")
}

data class ParkedLocation(
    val latitude: Double,
    val longitude: Double,
    val savedAtMs: Long,
    val label: String = "Kayıtlı Park Yeri"
)

data class SportTelemetryState(
    val hasAccelerometer: Boolean = false,
    val lateralG: Float = 0f,
    val longitudinalG: Float = 0f,
    val peakG: Float = 0f,
    val pitchDegrees: Float = 0f,
    val rollDegrees: Float = 0f,
    val isCalibrated: Boolean = false
)

enum class ZeroToHundredPhase(val label: String) {
    IDLE("Hazır"),
    ARMED("Kalkış Bekleniyor"),
    RUNNING("Ölçülüyor"),
    FINISHED("Tamamlandı")
}

data class ZeroToHundredState(
    val phase: ZeroToHundredPhase = ZeroToHundredPhase.IDLE,
    val elapsedMs: Long = 0L,
    val bestMs: Long? = null
)

data class TripLogEntry(
    val id: String,
    val savedAtMs: Long,
    val dateLabel: String,
    val distanceKm: Float,
    val durationSeconds: Long,
    val avgSpeedKmh: Float,
    val maxSpeedKmh: Float
)

data class FuelLogEntry(
    val id: String,
    val savedAtMs: Long,
    val dateLabel: String,
    val liters: Float,
    val totalCostTl: Float,
    val distanceKm: Float
)

data class VoiceUiState(
    val isListening: Boolean = false,
    val rmsLevel: Float = 0f,
    val partialText: String = "",
    val lastSpokenText: String = "",
    val lastActionFeedback: String? = null,
    val isRecognitionSupported: Boolean = true,
    val hasMicPermission: Boolean = false
)

data class CockpitPreferences(
    val vehicleName: String = "Ford Tourneo Connect",
    val driverDisplayName: String = "CENGİZ TEKBAŞ",
    val topHeaderText: String = "C.TEKBAŞ",
    val accentTheme: CockpitAccentTheme = CockpitAccentTheme.CYAN,
    val backgroundTheme: CockpitBackgroundTheme = CockpitBackgroundTheme.OBSIDIAN,
    val displayScale: CockpitDisplayScale = CockpitDisplayScale.AUTO,
    val orientationMode: CockpitOrientationMode = CockpitOrientationMode.AUTO,
    val speedUnit: SpeedUnit = SpeedUnit.KMH,
    val use24HourClock: Boolean = true,
    val keepScreenOn: Boolean = true,
    val nightDimmerEnabled: Boolean = false,
    val voiceFeedbackEnabled: Boolean = true,
    val brightnessFraction: Float = -1f,
    val pinnedPackages: Set<String> = emptySet(),
    val pinnedPackagesOrder: List<String> = emptyList(),
    val customAudioUris: List<String> = emptyList(),
    val hiddenBuiltInTrackIds: Set<String> = emptySet(),
    val heroImagePath: String? = null,
    val heroImageFitMode: HeroImageFitMode = HeroImageFitMode.COVER,
    val heroImageVersion: Long = 0L,
    val welcomeSplashEnabled: Boolean = true,
    val welcomeVoiceEnabled: Boolean = true,
    val autoDayNightThemeEnabled: Boolean = true,
    val dayBackgroundTheme: CockpitBackgroundTheme = CockpitBackgroundTheme.ICE_DAYLIGHT,
    val nightBackgroundTheme: CockpitBackgroundTheme = CockpitBackgroundTheme.OBSIDIAN,
    val dayStartHour: Int = 7,
    val nightStartHour: Int = 19,
    val musicGlowEnabled: Boolean = true,
    val speedVolumeEnabled: Boolean = false,
    val obdOptionalEnabled: Boolean = false,
    val swcKeyCodes: Map<SwcStalkButton, Int> = emptyMap(),
    val pitchZeroOffsetDeg: Float = 0f,
    val rollZeroOffsetDeg: Float = 0f,
    val parkedLocation: ParkedLocation? = null,
    val bestZeroToHundredMs: Long? = null,
    val tripLogs: List<TripLogEntry> = emptyList(),
    val fuelLogs: List<FuelLogEntry> = emptyList()
)