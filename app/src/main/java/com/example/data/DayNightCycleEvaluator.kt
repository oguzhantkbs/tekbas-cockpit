package com.example.data

import android.content.Context
import android.content.res.Configuration
import android.provider.Settings
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

data class DayNightDecision(
    val theme: CockpitBackgroundTheme,
    val isNightActive: Boolean,
    val recommendedBrightnessFraction: Float?,
    val sourceLabel: String
)

object DayNightCycleEvaluator {

    fun evaluate(
        prefs: CockpitPreferences,
        latitude: Double?,
        longitude: Double?,
        isTunnelDetected: Boolean,
        systemNightFlag: Boolean,
        manualNightLock: Boolean? = null,
        calendar: Calendar = Calendar.getInstance()
    ): DayNightDecision {
        manualNightLock?.let { night ->
            return DayNightDecision(
                theme = if (night) prefs.nightBackgroundTheme else prefs.dayBackgroundTheme,
                isNightActive = night,
                recommendedBrightnessFraction = if (night) 0.28f else null,
                sourceLabel = if (night) "Manuel Gece Kilidi" else "Manuel Gündüz Kilidi"
            )
        }

        if (!prefs.autoDayNightThemeEnabled) {
            val isLight = prefs.backgroundTheme == CockpitBackgroundTheme.LIGHT_BLUE ||
                prefs.backgroundTheme == CockpitBackgroundTheme.ICE_DAYLIGHT
            return DayNightDecision(
                theme = prefs.backgroundTheme,
                isNightActive = !isLight,
                recommendedBrightnessFraction = if (prefs.brightnessFraction >= 0f) prefs.brightnessFraction else null,
                sourceLabel = "Sabit Tema"
            )
        }

        if (systemNightFlag) {
            return DayNightDecision(
                theme = prefs.nightBackgroundTheme,
                isNightActive = true,
                recommendedBrightnessFraction = 0.26f,
                sourceLabel = "Far / ILLUMINATION Sinyali"
            )
        }

        if (isTunnelDetected) {
            return DayNightDecision(
                theme = prefs.nightBackgroundTheme,
                isNightActive = true,
                recommendedBrightnessFraction = 0.35f,
                sourceLabel = "Akıllı Tünel Modu"
            )
        }

        if (latitude != null && longitude != null) {
            computeSunriseSunsetMinutes(latitude, longitude, calendar)?.let { (sunrise, sunset) ->
                val nowMin = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
                val isDay = nowMin in sunrise until sunset
                return DayNightDecision(
                    theme = if (isDay) prefs.dayBackgroundTheme else prefs.nightBackgroundTheme,
                    isNightActive = !isDay,
                    recommendedBrightnessFraction = if (isDay) null else 0.28f,
                    sourceLabel = "GPS Gün Doğumu/Batımı"
                )
            }
        }

        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val isDay = hour in prefs.dayStartHour until prefs.nightStartHour
        return DayNightDecision(
            theme = if (isDay) prefs.dayBackgroundTheme else prefs.nightBackgroundTheme,
            isNightActive = !isDay,
            recommendedBrightnessFraction = if (isDay) null else 0.28f,
            sourceLabel = "Saat Döngüsü"
        )
    }

    fun isSystemUiNightMode(context: Context): Boolean {
        val mask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return mask == Configuration.UI_MODE_NIGHT_YES
    }

    fun tryApplyHardwareBacklight(context: Context, fraction: Float?) {
        if (fraction == null || fraction < 0f) return
        runCatching {
            if (Settings.System.canWrite(context)) {
                val sysVal = (fraction.coerceIn(0.12f, 1.0f) * 255f).toInt().coerceIn(24, 255)
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, sysVal)
            }
        }
    }

    fun computeSunriseSunsetMinutes(
        latitude: Double,
        longitude: Double,
        calendar: Calendar,
        tz: TimeZone = calendar.timeZone
    ): Pair<Int, Int>? {
        val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)
        val gamma = (2.0 * Math.PI / 365.0) * (dayOfYear - 1)
        val eqTime = 229.18 * (0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma) -
            0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma))
        val decl = 0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma) -
            0.006758 * cos(2 * gamma) + 0.000907 * sin(2 * gamma) -
            0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)

        val latRad = Math.toRadians(latitude.coerceIn(-65.0, 65.0))
        val zenithRad = Math.toRadians(90.833)
        val cosHa = (cos(zenithRad) / (cos(latRad) * cos(decl))) - (tan(latRad) * tan(decl))
        if (cosHa < -1.0 || cosHa > 1.0) return null

        val haDeg = Math.toDegrees(acos(cosHa))
        val tzOffsetMin = tz.getOffset(calendar.timeInMillis) / 60_000.0
        val sunriseLocal = floor(720.0 - 4.0 * (longitude + haDeg) - eqTime + tzOffsetMin).toInt().coerceIn(240, 660)
        val sunsetLocal = floor(720.0 - 4.0 * (longitude - haDeg) - eqTime + tzOffsetMin).toInt().coerceIn(930, 1350)
        return if (sunsetLocal > sunriseLocal + 120) sunriseLocal to sunsetLocal else null
    }
}