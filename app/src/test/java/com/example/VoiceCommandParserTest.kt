package com.example

import com.example.data.AppCategory
import com.example.data.CockpitTab
import com.example.data.InstalledAppInfo
import com.example.data.VoiceAction
import com.example.data.VoiceCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandParserTest {

    private val sampleApps = listOf(
        InstalledAppInfo(
            packageName = "com.spotify.music",
            activityName = "com.spotify.music.MainActivity",
            label = "Spotify",
            category = AppCategory.MEDIA,
            icon = null
        ),
        InstalledAppInfo(
            packageName = "com.waze",
            activityName = "com.waze.FreeMapAppActivity",
            label = "Waze",
            category = AppCategory.NAVIGATION,
            icon = null
        )
    )

    @Test
    fun parsesTurkishMediaCommands() {
        assertEquals(VoiceAction.PlayMedia, VoiceCommandParser.parse("Müziği başlat"))
        assertEquals(VoiceAction.PauseMedia, VoiceCommandParser.parse("Müziği durdur"))
        assertEquals(VoiceAction.NextTrack, VoiceCommandParser.parse("Sonraki şarkı"))
        assertEquals(VoiceAction.PreviousTrack, VoiceCommandParser.parse("Önceki parça"))
    }

    @Test
    fun parsesTurkishVolumeAndNightModeCommands() {
        assertEquals(VoiceAction.VolumeUp, VoiceCommandParser.parse("Sesi artır"))
        assertEquals(VoiceAction.VolumeDown, VoiceCommandParser.parse("Sesi kıs"))
        assertEquals(VoiceAction.MuteAudio, VoiceCommandParser.parse("Sessize al"))
        assertEquals(VoiceAction.SetNightMode(true), VoiceCommandParser.parse("Gece modunu aç"))
        assertEquals(VoiceAction.SetNightMode(false), VoiceCommandParser.parse("Gece sürüş karartmasını kapat"))
    }

    @Test
    fun parsesNavigationWithDestination() {
        assertEquals(
            VoiceAction.OpenNavigation(null),
            VoiceCommandParser.parse("Navigasyonu aç")
        )
        val action = VoiceCommandParser.parse("Beni Kadıköy'e götür")
        assertTrue(action is VoiceAction.OpenNavigation)
        assertEquals("kadıköy", (action as VoiceAction.OpenNavigation).destinationQuery)
    }

    @Test
    fun parsesDynamicAppLaunchAndTabs() {
        assertEquals(
            VoiceAction.LaunchAppByName("com.spotify.music", "Spotify"),
            VoiceCommandParser.parse("Spotify aç", sampleApps)
        )
        assertEquals(
            VoiceAction.SwitchTab(CockpitTab.SETTINGS),
            VoiceCommandParser.parse("Ayarları aç")
        )
        assertEquals(
            VoiceAction.SwitchTab(CockpitTab.APPS),
            VoiceCommandParser.parse("Uygulamalar")
        )
        assertEquals(VoiceAction.OpenDialer, VoiceCommandParser.parse("Telefonu aç"))
        assertEquals(VoiceAction.ResetTrip, VoiceCommandParser.parse("Yolculuk sayacını sıfırla"))
    }
}
