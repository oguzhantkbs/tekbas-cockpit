package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w960dp-h540dp-land")
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `main activity launches and navigates across all tabs`() {
    composeTestRule.waitUntil(timeoutMillis = 5000) {
      composeTestRule.onAllNodesWithText("CENGİZ TEKBAŞ").fetchSemanticsNodes().isNotEmpty()
    }
    // Dismiss signature welcome splash if shown on cold launch
    val splashNodes = composeTestRule.onAllNodesWithTag("welcome_splash_overlay").fetchSemanticsNodes()
    if (splashNodes.isNotEmpty()) {
      composeTestRule.onNodeWithTag("welcome_splash_overlay").performClick()
      composeTestRule.waitForIdle()
    }

    composeTestRule.onAllNodesWithText("C.TEKBAŞ").onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("CENGİZ TEKBAŞ").onFirst().assertIsDisplayed()
    composeTestRule.onNodeWithTag("top_header_edit_box").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hero_image_edit_button").performClick()
    composeTestRule.onNodeWithTag("hero_pick_image_button").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("Kapat").onFirst().performClick()
    composeTestRule.onNodeWithTag("quick_nav_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_voice_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rail_voice_button").assertIsDisplayed()

    // Test new DriveHub (Spor, Park, Günlük)
    composeTestRule.onNodeWithTag("home_drive_chip_sport").performClick()
    composeTestRule.onNodeWithTag("drive_hub_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sport_0_100_arm_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("drive_hub_tab_park").performClick()
    composeTestRule.onNodeWithTag("drive_hub_tab_journal").performClick()
    composeTestRule.onNodeWithTag("journal_save_trip_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("fuel_add_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("drive_hub_back_button").performClick()

    composeTestRule.onNodeWithTag("rail_tab_media").performClick()
    composeTestRule.onNodeWithTag("media_play_pause_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("add_audio_file_button").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("Çalma listesi boş").onFirst().assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithTag("remove_track_builtin_gece").fetchSemanticsNodes().isEmpty())

    composeTestRule.onNodeWithTag("rail_tab_apps").performClick()
    composeTestRule.onNodeWithTag("apps_search_input").assertIsDisplayed()

    composeTestRule.onNodeWithTag("rail_tab_settings").performClick()
    composeTestRule.onNodeWithTag("bg_theme_chip_light_blue").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("bg_theme_chip_royal_gold").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("orientation_chip_portrait").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("voice_feedback_switch").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("android_auto_info_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("set_default_launcher_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("android_auto_preview_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("android_auto_preview_dialog").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("Park Yeri & Arabamı Bul").onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("Müzik & Hızlı Kumanda").onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("Kokpit Ayarları & Tema").onFirst().assertIsDisplayed()
    composeTestRule.onNodeWithTag("android_auto_preview_close").performClick()
    composeTestRule.onNodeWithTag("special_features_card").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `android auto media service and metadata are registered`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pm = context.packageManager
    @Suppress("DEPRECATION")
    val appInfo = pm.getApplicationInfo(context.packageName, android.content.pm.PackageManager.GET_META_DATA)
    val carAppDescRes = appInfo.metaData?.getInt("com.google.android.gms.car.application", 0) ?: 0
    assertTrue("Expected com.google.android.gms.car.application meta-data", carAppDescRes != 0)

    val mediaBrowserIntent = android.content.Intent("android.media.browse.MediaBrowserService")
      .setPackage(context.packageName)
    @Suppress("DEPRECATION")
    val services = pm.queryIntentServices(mediaBrowserIntent, 0)
    assertTrue("Expected exported MediaBrowserService for Android Auto", services.isNotEmpty())

    val carAppIntent = android.content.Intent("androidx.car.app.CarAppService")
      .setPackage(context.packageName)
    @Suppress("DEPRECATION")
    val carAppServices = pm.queryIntentServices(carAppIntent, 0)
    assertTrue("Expected exported CarAppService for Android Auto", carAppServices.isNotEmpty())

    val minCarApi = appInfo.metaData?.getInt("androidx.car.app.minCarApiLevel", 0) ?: 0
    assertTrue("Expected androidx.car.app.minCarApiLevel >= 1", minCarApi >= 1)
  }
}
