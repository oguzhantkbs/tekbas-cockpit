package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.cockpitDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tekbas_cockpit_prefs"
)

class CockpitPreferencesRepository(private val context: Context) {

    private object Keys {
        val VEHICLE_NAME = stringPreferencesKey("vehicle_name")
        val TOP_HEADER_TEXT = stringPreferencesKey("top_header_text")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val BACKGROUND_THEME = stringPreferencesKey("background_theme")
        val DISPLAY_SCALE = stringPreferencesKey("display_scale")
        val ORIENTATION_MODE = stringPreferencesKey("orientation_mode")
        val SPEED_UNIT = stringPreferencesKey("speed_unit")
        val USE_24H_CLOCK = booleanPreferencesKey("use_24h_clock")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val NIGHT_DIMMER = booleanPreferencesKey("night_dimmer")
        val VOICE_FEEDBACK = booleanPreferencesKey("voice_feedback")
        val BRIGHTNESS_FRACTION = floatPreferencesKey("brightness_fraction")
        val PINNED_PACKAGES = stringSetPreferencesKey("pinned_packages")
        val PINNED_ORDER = stringPreferencesKey("pinned_packages_order")
        val CUSTOM_AUDIO_URIS = stringPreferencesKey("custom_audio_uris_joined")
        val HIDDEN_BUILTIN_TRACK_IDS = stringSetPreferencesKey("hidden_builtin_track_ids")
        val HERO_IMAGE_PATH = stringPreferencesKey("hero_image_path")
        val HERO_IMAGE_FIT_MODE = stringPreferencesKey("hero_image_fit_mode")
        val HERO_IMAGE_VERSION = longPreferencesKey("hero_image_version")
        val WELCOME_SPLASH_ENABLED = booleanPreferencesKey("welcome_splash_enabled")
        val WELCOME_VOICE_ENABLED = booleanPreferencesKey("welcome_voice_enabled")
        val AUTO_DAY_NIGHT_ENABLED = booleanPreferencesKey("auto_day_night_enabled")
        val DAY_BG_THEME = stringPreferencesKey("day_bg_theme")
        val NIGHT_BG_THEME = stringPreferencesKey("night_bg_theme")
        val DAY_START_HOUR = stringPreferencesKey("day_start_hour")
        val NIGHT_START_HOUR = stringPreferencesKey("night_start_hour")
        val MUSIC_GLOW_ENABLED = booleanPreferencesKey("music_glow_enabled")
        val SPEED_VOLUME_ENABLED = booleanPreferencesKey("speed_volume_enabled")
        val PARKED_LOCATION_JSON = stringPreferencesKey("parked_location_json")
        val BEST_ZERO_TO_HUNDRED_MS = longPreferencesKey("best_zero_to_hundred_ms")
        val TRIP_LOGS_JSON = stringPreferencesKey("trip_logs_json")
        val FUEL_LOGS_JSON = stringPreferencesKey("fuel_logs_json")
    }

    val preferencesFlow: Flow<CockpitPreferences> = context.cockpitDataStore.data.map { prefs ->
        val themeName = prefs[Keys.ACCENT_THEME]
        val accentTheme = CockpitAccentTheme.entries.firstOrNull { it.name == themeName }
            ?: CockpitAccentTheme.CYAN

        val bgThemeName = prefs[Keys.BACKGROUND_THEME]
        val backgroundTheme = CockpitBackgroundTheme.entries.firstOrNull { it.name == bgThemeName }
            ?: CockpitBackgroundTheme.OBSIDIAN

        val scaleName = prefs[Keys.DISPLAY_SCALE]
        val displayScale = CockpitDisplayScale.entries.firstOrNull { it.name == scaleName }
            ?: CockpitDisplayScale.AUTO

        val orientationName = prefs[Keys.ORIENTATION_MODE]
        val orientationMode = CockpitOrientationMode.entries.firstOrNull { it.name == orientationName }
            ?: CockpitOrientationMode.AUTO

        val unitName = prefs[Keys.SPEED_UNIT]
        val speedUnit = SpeedUnit.entries.firstOrNull { it.name == unitName }
            ?: SpeedUnit.KMH

        val urisRaw = prefs[Keys.CUSTOM_AUDIO_URIS].orEmpty()
        val urisList = decodeCustomAudioUris(urisRaw)

        val heroFitName = prefs[Keys.HERO_IMAGE_FIT_MODE]
        val heroImageFitMode = HeroImageFitMode.entries.firstOrNull { it.name == heroFitName }
            ?: HeroImageFitMode.COVER
        val heroPath = prefs[Keys.HERO_IMAGE_PATH]?.takeIf { it.isNotBlank() }

        CockpitPreferences(
            vehicleName = prefs[Keys.VEHICLE_NAME]?.takeIf { it.isNotBlank() } ?: "Tekbaş Kokpit",
            topHeaderText = prefs[Keys.TOP_HEADER_TEXT]?.takeIf { it.isNotBlank() } ?: "C.TEKBAŞ",
            accentTheme = accentTheme,
            backgroundTheme = backgroundTheme,
            displayScale = displayScale,
            orientationMode = orientationMode,
            speedUnit = speedUnit,
            use24HourClock = prefs[Keys.USE_24H_CLOCK] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            nightDimmerEnabled = prefs[Keys.NIGHT_DIMMER] ?: false,
            voiceFeedbackEnabled = prefs[Keys.VOICE_FEEDBACK] ?: true,
            brightnessFraction = prefs[Keys.BRIGHTNESS_FRACTION]?.coerceIn(0.15f, 1.0f) ?: -1f,
            pinnedPackages = prefs[Keys.PINNED_PACKAGES] ?: emptySet(),
            pinnedPackagesOrder = decodeStringList(prefs[Keys.PINNED_ORDER].orEmpty()).ifEmpty {
                (prefs[Keys.PINNED_PACKAGES] ?: emptySet()).toList()
            },
            customAudioUris = urisList,
            hiddenBuiltInTrackIds = prefs[Keys.HIDDEN_BUILTIN_TRACK_IDS] ?: emptySet(),
            heroImagePath = heroPath,
            heroImageFitMode = heroImageFitMode,
            heroImageVersion = prefs[Keys.HERO_IMAGE_VERSION] ?: 0L,
            welcomeSplashEnabled = prefs[Keys.WELCOME_SPLASH_ENABLED] ?: true,
            welcomeVoiceEnabled = prefs[Keys.WELCOME_VOICE_ENABLED] ?: true,
            autoDayNightThemeEnabled = prefs[Keys.AUTO_DAY_NIGHT_ENABLED] ?: false,
            dayBackgroundTheme = CockpitBackgroundTheme.entries.firstOrNull {
                it.name == prefs[Keys.DAY_BG_THEME]
            } ?: CockpitBackgroundTheme.ICE_DAYLIGHT,
            nightBackgroundTheme = CockpitBackgroundTheme.entries.firstOrNull {
                it.name == prefs[Keys.NIGHT_BG_THEME]
            } ?: CockpitBackgroundTheme.OBSIDIAN,
            dayStartHour = prefs[Keys.DAY_START_HOUR]?.toIntOrNull()?.coerceIn(4, 11) ?: 7,
            nightStartHour = prefs[Keys.NIGHT_START_HOUR]?.toIntOrNull()?.coerceIn(16, 23) ?: 19,
            musicGlowEnabled = prefs[Keys.MUSIC_GLOW_ENABLED] ?: true,
            speedVolumeEnabled = prefs[Keys.SPEED_VOLUME_ENABLED] ?: false,
            parkedLocation = decodeParkedLocation(prefs[Keys.PARKED_LOCATION_JSON]),
            bestZeroToHundredMs = prefs[Keys.BEST_ZERO_TO_HUNDRED_MS]?.takeIf { it > 0L },
            tripLogs = decodeTripLogs(prefs[Keys.TRIP_LOGS_JSON]),
            fuelLogs = decodeFuelLogs(prefs[Keys.FUEL_LOGS_JSON])
        )
    }

    suspend fun setVehicleName(name: String) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.VEHICLE_NAME] = name.trim().ifBlank { "Tekbaş Kokpit" }
        }
    }

    suspend fun setTopHeaderText(text: String) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.TOP_HEADER_TEXT] = text.trim().ifBlank { "C.TEKBAŞ" }
        }
    }

    suspend fun setAccentTheme(theme: CockpitAccentTheme) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.ACCENT_THEME] = theme.name
        }
    }

    suspend fun setBackgroundTheme(theme: CockpitBackgroundTheme) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_THEME] = theme.name
        }
    }

    suspend fun setDisplayScale(scale: CockpitDisplayScale) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_SCALE] = scale.name
        }
    }

    suspend fun setOrientationMode(mode: CockpitOrientationMode) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.ORIENTATION_MODE] = mode.name
        }
    }

    suspend fun setSpeedUnit(unit: SpeedUnit) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.SPEED_UNIT] = unit.name
        }
    }

    suspend fun setUse24HourClock(use24h: Boolean) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.USE_24H_CLOCK] = use24h
        }
    }

    suspend fun setKeepScreenOn(keepOn: Boolean) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.KEEP_SCREEN_ON] = keepOn
        }
    }

    suspend fun setNightDimmer(enabled: Boolean) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.NIGHT_DIMMER] = enabled
        }
    }

    suspend fun setVoiceFeedbackEnabled(enabled: Boolean) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.VOICE_FEEDBACK] = enabled
        }
    }

    suspend fun setBrightnessFraction(fraction: Float) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.BRIGHTNESS_FRACTION] = fraction.coerceIn(0.15f, 1.0f)
        }
    }

    suspend fun togglePinnedPackage(packageName: String) {
        context.cockpitDataStore.edit { prefs ->
            val currentSet = prefs[Keys.PINNED_PACKAGES] ?: emptySet()
            val currentOrder = decodeStringList(prefs[Keys.PINNED_ORDER].orEmpty())
                .ifEmpty { currentSet.toList() }
                .filter { it in currentSet }
                .toMutableList()
            if (packageName in currentSet) {
                prefs[Keys.PINNED_PACKAGES] = currentSet - packageName
                currentOrder.removeAll { it == packageName }
            } else {
                prefs[Keys.PINNED_PACKAGES] = currentSet + packageName
                if (packageName !in currentOrder) {
                    currentOrder.add(packageName)
                }
            }
            prefs[Keys.PINNED_ORDER] = encodeStringList(currentOrder)
        }
    }

    suspend fun setPinnedPackagesIfEmpty(defaults: List<String>) {
        context.cockpitDataStore.edit { prefs ->
            if (!prefs.contains(Keys.PINNED_PACKAGES) && defaults.isNotEmpty()) {
                val cleaned = defaults.distinct()
                prefs[Keys.PINNED_PACKAGES] = cleaned.toSet()
                prefs[Keys.PINNED_ORDER] = encodeStringList(cleaned)
            }
        }
    }

    suspend fun setPinnedPackagesOrder(orderedPackages: List<String>) {
        val cleaned = orderedPackages.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.PINNED_ORDER] = encodeStringList(cleaned)
            if (cleaned.isNotEmpty()) {
                val existingSet = prefs[Keys.PINNED_PACKAGES] ?: emptySet()
                prefs[Keys.PINNED_PACKAGES] = existingSet + cleaned.toSet()
            }
        }
    }

    private fun encodeStringList(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeStringList(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw.trim())
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotBlank()) add(v)
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun addCustomAudioUri(uriString: String) {
        addCustomAudioUris(listOf(uriString))
    }

    suspend fun addCustomAudioUris(uriStrings: List<String>) {
        if (uriStrings.isEmpty()) return
        context.cockpitDataStore.edit { prefs ->
            val existing = decodeCustomAudioUris(prefs[Keys.CUSTOM_AUDIO_URIS].orEmpty()).toMutableList()
            uriStrings.forEach { raw ->
                val cleaned = raw.trim()
                if (cleaned.isNotBlank() && cleaned !in existing) {
                    existing.add(cleaned)
                }
            }
            prefs[Keys.CUSTOM_AUDIO_URIS] = encodeCustomAudioUris(existing)
        }
    }

    suspend fun removeCustomAudioUri(uriString: String) {
        val target = uriString.trim()
        context.cockpitDataStore.edit { prefs ->
            val updated = decodeCustomAudioUris(prefs[Keys.CUSTOM_AUDIO_URIS].orEmpty())
                .filterNot { it.trim() == target }
            prefs[Keys.CUSTOM_AUDIO_URIS] = encodeCustomAudioUris(updated)
        }
    }

    private fun encodeCustomAudioUris(uris: List<String>): String {
        val arr = JSONArray()
        uris.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeCustomAudioUris(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val trimmed = raw.trim()
        if (trimmed.startsWith("[")) {
            val parsed = runCatching {
                val arr = JSONArray(trimmed)
                buildList {
                    for (i in 0 until arr.length()) {
                        val v = arr.optString(i).trim()
                        if (v.isNotBlank()) add(v)
                    }
                }
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return raw.split("|").map { it.trim() }.filter { it.isNotBlank() }
    }

    suspend fun hideBuiltInTrack(trackId: String) {
        context.cockpitDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_BUILTIN_TRACK_IDS] ?: emptySet()
            prefs[Keys.HIDDEN_BUILTIN_TRACK_IDS] = current + trackId
        }
    }

    suspend fun restoreAllBuiltInTracks() {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.HIDDEN_BUILTIN_TRACK_IDS] = emptySet()
        }
    }

    suspend fun setHeroImage(path: String?, version: Long) {
        context.cockpitDataStore.edit { prefs ->
            if (path.isNullOrBlank()) {
                prefs.remove(Keys.HERO_IMAGE_PATH)
            } else {
                prefs[Keys.HERO_IMAGE_PATH] = path
            }
            prefs[Keys.HERO_IMAGE_VERSION] = version
        }
    }

    suspend fun setHeroImageFitMode(mode: HeroImageFitMode) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.HERO_IMAGE_FIT_MODE] = mode.name
        }
    }

    suspend fun setWelcomeSplashEnabled(enabled: Boolean) {
        context.cockpitDataStore.edit { prefs -> prefs[Keys.WELCOME_SPLASH_ENABLED] = enabled }
    }

    suspend fun setWelcomeVoiceEnabled(enabled: Boolean) {
        context.cockpitDataStore.edit { prefs -> prefs[Keys.WELCOME_VOICE_ENABLED] = enabled }
    }

    suspend fun setAutoDayNightThemeEnabled(enabled: Boolean) {
        context.cockpitDataStore.edit { prefs -> prefs[Keys.AUTO_DAY_NIGHT_ENABLED] = enabled }
    }

    suspend fun setDayBackgroundTheme(theme: CockpitBackgroundTheme) {
        context.cockpitDataStore.edit { prefs -> prefs[Keys.DAY_BG_THEME] = theme.name }
    }

    suspend fun setNightBackgroundTheme(theme: CockpitBackgroundTheme) {
        context.cockpitDataStore.edit { prefs -> prefs[Keys.NIGHT_BG_THEME] = theme.name }
    }

    suspend fun setDayNightHours(dayStart: Int, nightStart: Int) {
        context.cockpitDataStore.edit { prefs ->
            prefs[Keys.DAY_START_HOUR] = dayStart.coerceIn(4, 11).toString()
            prefs[Keys.NIGHT_START_HOUR] = nightStart.coerceIn(16, 23).toString()
        }
    }

    suspend fun setMusicGlowEnabled(enabled: Boolean) {
        context.cockpitDataStore.edit { prefs -> prefs[Keys.MUSIC_GLOW_ENABLED] = enabled }
    }

    suspend fun setSpeedVolumeEnabled(enabled: Boolean) {
        context.cockpitDataStore.edit { prefs -> prefs[Keys.SPEED_VOLUME_ENABLED] = enabled }
    }

    suspend fun setParkedLocation(location: ParkedLocation?) {
        context.cockpitDataStore.edit { prefs ->
            if (location == null) {
                prefs.remove(Keys.PARKED_LOCATION_JSON)
            } else {
                val obj = JSONObject().apply {
                    put("lat", location.latitude)
                    put("lng", location.longitude)
                    put("ts", location.savedAtMs)
                    put("label", location.label)
                }
                prefs[Keys.PARKED_LOCATION_JSON] = obj.toString()
            }
        }
    }

    suspend fun setBestZeroToHundredMs(ms: Long?) {
        context.cockpitDataStore.edit { prefs ->
            if (ms == null || ms <= 0L) {
                prefs.remove(Keys.BEST_ZERO_TO_HUNDRED_MS)
            } else {
                prefs[Keys.BEST_ZERO_TO_HUNDRED_MS] = ms
            }
        }
    }

    suspend fun addTripLog(entry: TripLogEntry) {
        context.cockpitDataStore.edit { prefs ->
            val current = decodeTripLogs(prefs[Keys.TRIP_LOGS_JSON]).toMutableList()
            current.add(0, entry)
            prefs[Keys.TRIP_LOGS_JSON] = encodeTripLogs(current.take(30))
        }
    }

    suspend fun removeTripLog(id: String) {
        context.cockpitDataStore.edit { prefs ->
            val updated = decodeTripLogs(prefs[Keys.TRIP_LOGS_JSON]).filterNot { it.id == id }
            prefs[Keys.TRIP_LOGS_JSON] = encodeTripLogs(updated)
        }
    }

    suspend fun addFuelLog(entry: FuelLogEntry) {
        context.cockpitDataStore.edit { prefs ->
            val current = decodeFuelLogs(prefs[Keys.FUEL_LOGS_JSON]).toMutableList()
            current.add(0, entry)
            prefs[Keys.FUEL_LOGS_JSON] = encodeFuelLogs(current.take(40))
        }
    }

    suspend fun removeFuelLog(id: String) {
        context.cockpitDataStore.edit { prefs ->
            val updated = decodeFuelLogs(prefs[Keys.FUEL_LOGS_JSON]).filterNot { it.id == id }
            prefs[Keys.FUEL_LOGS_JSON] = encodeFuelLogs(updated)
        }
    }

    private fun decodeParkedLocation(raw: String?): ParkedLocation? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            ParkedLocation(
                latitude = obj.getDouble("lat"),
                longitude = obj.getDouble("lng"),
                savedAtMs = obj.getLong("ts"),
                label = obj.optString("label", "Kayıtlı Park Yeri")
            )
        }.getOrNull()
    }

    private fun encodeTripLogs(entries: List<TripLogEntry>): String {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("ts", e.savedAtMs)
                    put("date", e.dateLabel)
                    put("dist", e.distanceKm.toDouble())
                    put("dur", e.durationSeconds)
                    put("avg", e.avgSpeedKmh.toDouble())
                    put("max", e.maxSpeedKmh.toDouble())
                }
            )
        }
        return arr.toString()
    }

    private fun decodeTripLogs(raw: String?): List<TripLogEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        TripLogEntry(
                            id = o.getString("id"),
                            savedAtMs = o.getLong("ts"),
                            dateLabel = o.getString("date"),
                            distanceKm = o.getDouble("dist").toFloat(),
                            durationSeconds = o.getLong("dur"),
                            avgSpeedKmh = o.getDouble("avg").toFloat(),
                            maxSpeedKmh = o.getDouble("max").toFloat()
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeFuelLogs(entries: List<FuelLogEntry>): String {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("ts", e.savedAtMs)
                    put("date", e.dateLabel)
                    put("liters", e.liters.toDouble())
                    put("cost", e.totalCostTl.toDouble())
                    put("dist", e.distanceKm.toDouble())
                }
            )
        }
        return arr.toString()
    }

    private fun decodeFuelLogs(raw: String?): List<FuelLogEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        FuelLogEntry(
                            id = o.getString("id"),
                            savedAtMs = o.getLong("ts"),
                            dateLabel = o.getString("date"),
                            liters = o.getDouble("liters").toFloat(),
                            totalCostTl = o.getDouble("cost").toFloat(),
                            distanceKm = o.getDouble("dist").toFloat()
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
