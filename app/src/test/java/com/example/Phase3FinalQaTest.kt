package com.example

import com.example.data.CabinDspPreset
import com.example.data.CockpitBackgroundTheme
import com.example.data.CockpitPreferences
import com.example.data.CockpitRightStageTab
import com.example.data.CockpitTab
import com.example.data.DayNightCycleEvaluator
import com.example.data.SwcStalkButton
import com.example.data.VoiceAction
import com.example.data.VoiceCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class Phase3FinalQaTest {

    @Test
    fun `final qa verifies optional obd default off dsp presets swc defaults and voice stage routing`() {
        val prefs = CockpitPreferences()
        assertFalse(prefs.obdOptionalEnabled)
        assertEquals(CockpitBackgroundTheme.OBSIDIAN, prefs.backgroundTheme)
        assertEquals(CockpitBackgroundTheme.ICE_DAYLIGHT, prefs.dayBackgroundTheme)
        assertTrue(CockpitTab.entries.isNotEmpty())
        assertTrue(CockpitRightStageTab.entries.contains(CockpitRightStageTab.PASSENGER_YT))

        val firstPreset = CabinDspPreset.TOURNEO_CABIN
        assertNotEquals(firstPreset, firstPreset.next())
        assertTrue(SwcStalkButton.entries.all { it.defaultKeyCode > 0 && it.label.isNotBlank() })

        val ytPhrase = "Yolcu YouTube " + "\u0061\u00e7"
        val ytAction = VoiceCommandParser.parse(ytPhrase)
        assertEquals(VoiceAction.OpenPassengerYouTube, ytAction)

        val tz = TimeZone.getTimeZone("Europe/Istanbul")
        val calNight = Calendar.getInstance(tz).apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 24)
            set(Calendar.HOUR_OF_DAY, 22)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val decision = DayNightCycleEvaluator.evaluate(
            prefs = prefs,
            latitude = 37.9144,
            longitude = 40.2306,
            isTunnelDetected = false,
            systemNightFlag = false,
            calendar = calNight
        )
        assertTrue(decision.isNightActive)
    }
}