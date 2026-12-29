package com.example

import android.view.KeyEvent
import com.example.data.CockpitBackgroundTheme
import com.example.data.CockpitPreferences
import com.example.data.DayNightCycleEvaluator
import com.example.data.IncomingCallHudState
import com.example.data.SwcController
import com.example.data.SwcResolvedCommand
import com.example.data.SwcStalkButton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class Phase1AutomotiveCoreTest {

    @Test
    fun `dayNightEvaluator switches to Ford Carbon on headlight or tunnel signal`() {
        val prefs = CockpitPreferences(
            autoDayNightThemeEnabled = true,
            dayBackgroundTheme = CockpitBackgroundTheme.ICE_DAYLIGHT,
            nightBackgroundTheme = CockpitBackgroundTheme.OBSIDIAN
        )
        val noonCal = Calendar.getInstance(TimeZone.getTimeZone("Europe/Istanbul")).apply {
            set(2026, Calendar.JUNE, 21, 13, 0, 0)
        }

        val daylight = DayNightCycleEvaluator.evaluate(
            prefs = prefs,
            latitude = 37.9144,
            longitude = 40.2306,
            isTunnelDetected = false,
            systemNightFlag = false,
            calendar = noonCal
        )
        assertEquals(CockpitBackgroundTheme.ICE_DAYLIGHT, daylight.theme)

        val tunnel = DayNightCycleEvaluator.evaluate(
            prefs = prefs,
            latitude = 37.9144,
            longitude = 40.2306,
            isTunnelDetected = true,
            systemNightFlag = false,
            calendar = noonCal
        )
        assertTrue(tunnel.isNightActive)
        assertEquals(CockpitBackgroundTheme.OBSIDIAN, tunnel.theme)

        val sunWindow = DayNightCycleEvaluator.computeSunriseSunsetMinutes(37.9144, 40.2306, noonCal)
        assertNotNull(sunWindow)
    }

    @Test
    fun `swcController distinguishes short press, long press, key learning and incoming call`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val received = mutableListOf<SwcResolvedCommand>()
        var learnedPair: Pair<SwcStalkButton, Int>? = null

        val swc = SwcController(
            scope = scope,
            onCommand = { received.add(it) },
            onKeyLearned = { btn, code -> learnedPair = btn to code }
        )

        // 1. Short press SEEK_UP -> NextTrack
        swc.onKeyDown(KeyEvent.KEYCODE_MEDIA_NEXT, null, IncomingCallHudState())
        advanceTimeBy(200L)
        swc.onKeyUp(KeyEvent.KEYCODE_MEDIA_NEXT, IncomingCallHudState())
        assertEquals(SwcResolvedCommand.NextTrack, received.last())

        // 2. Long press (>650ms) SEEK_UP -> CycleStage
        swc.onKeyDown(KeyEvent.KEYCODE_MEDIA_NEXT, null, IncomingCallHudState())
        advanceTimeBy(700L)
        swc.onKeyUp(KeyEvent.KEYCODE_MEDIA_NEXT, IncomingCallHudState())
        assertEquals(SwcResolvedCommand.CycleStage, received.last())

        // 3. Incoming call ringing -> SEEK_UP answers call
        val ringing = IncomingCallHudState(isRinging = true, callerName = "Mehmet Kaya")
        swc.onKeyDown(KeyEvent.KEYCODE_MEDIA_NEXT, null, ringing)
        swc.onKeyUp(KeyEvent.KEYCODE_MEDIA_NEXT, ringing)
        assertEquals(SwcResolvedCommand.AnswerCall, received.last())

        // 4. Interactive stalk learning
        swc.startLearning(SwcStalkButton.MODE)
        swc.onKeyDown(295, null, IncomingCallHudState())
        assertEquals(SwcStalkButton.MODE to 295, learnedPair)
    }
}