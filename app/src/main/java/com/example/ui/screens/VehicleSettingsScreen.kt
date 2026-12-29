package com.example.ui.screens

import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CockpitAccentTheme
import com.example.data.CockpitBackgroundTheme
import com.example.data.CockpitDisplayScale
import com.example.data.CockpitOrientationMode
import com.example.data.CockpitPreferences
import com.example.data.DriveHubSection
import com.example.data.SpeedUnit
import com.example.ui.components.AndroidAutoPreviewDialog
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CrimsonAccent
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.LocalCockpitPalette
import com.example.ui.theme.colors
import java.util.Locale

@Composable
fun VehicleSettingsScreen(
    preferences: CockpitPreferences,
    onSaveVehicleName: (String) -> Unit,
    onSelectAccentTheme: (CockpitAccentTheme) -> Unit,
    onSelectBackgroundTheme: (CockpitBackgroundTheme) -> Unit,
    onSelectDisplayScale: (CockpitDisplayScale) -> Unit,
    onSelectOrientationMode: (CockpitOrientationMode) -> Unit,
    onSelectSpeedUnit: (SpeedUnit) -> Unit,
    onToggle24HourClock: (Boolean) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onToggleNightDimmer: () -> Unit,
    onToggleVoiceFeedback: (Boolean) -> Unit,
    onToggleWelcomeSplash: (Boolean) -> Unit = {},
    onToggleWelcomeVoice: (Boolean) -> Unit = {},
    onReplayWelcomeSplash: () -> Unit = {},
    onToggleAutoDayNight: (Boolean) -> Unit = {},
    onSelectDayBackgroundTheme: (CockpitBackgroundTheme) -> Unit = {},
    onSelectNightBackgroundTheme: (CockpitBackgroundTheme) -> Unit = {},
    onToggleMusicGlow: (Boolean) -> Unit = {},
    onToggleSpeedVolume: (Boolean) -> Unit = {},
    onBrightnessChange: (Float) -> Unit,
    onOpenSystemSetting: (String) -> Unit,
    onOpenDriveSection: (DriveHubSection) -> Unit = {},
    onOpenMediaCenter: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    var vehicleNameDraft by remember(preferences.vehicleName) { mutableStateOf(preferences.vehicleName) }
    var showAutoPreview by remember { mutableStateOf(false) }

    if (showAutoPreview) {
        AndroidAutoPreviewDialog(
            preferences = preferences,
            onDismiss = { showAutoPreview = false },
            onOpenDriveSection = onOpenDriveSection,
            onOpenMedia = onOpenMediaCenter
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isPortrait = maxHeight > maxWidth

        val renderLeftPane: @Composable (Modifier) -> Unit = { paneModifier ->
            // LEFT / TOP COLUMN: Vehicle Profile, Theme, Display & Driving Preferences
            Surface(
                modifier = paneModifier,
                shape = RoundedCornerShape(24.dp),
                color = palette.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(
                    modifier = Modifier
                        .let { if (isPortrait) it.fillMaxWidth() else it.fillMaxSize().verticalScroll(rememberScrollState()) }
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DirectionsCar,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Araç & Kokpit Ayarları",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                }

                // Vehicle Name Editor
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = vehicleNameDraft,
                        onValueChange = { vehicleNameDraft = it },
                        label = { Text("Araç / Kokpit Adı") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.border,
                            focusedContainerColor = palette.elevated,
                            unfocusedContainerColor = palette.elevated,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vehicle_name_input")
                    )
                    Button(
                        onClick = { onSaveVehicleName(vehicleNameDraft) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("save_vehicle_name_button"),
                        contentPadding = PaddingValues(horizontal = 16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Kaydet",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kaydet", style = MaterialTheme.typography.labelLarge)
                    }
                }

                // Accent Theme Picker
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Kokpit Vurgu Rengi",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CockpitAccentTheme.entries.forEach { theme ->
                            val themeColor = when (theme) {
                                CockpitAccentTheme.CYAN -> if (palette.isLight) Color(0xFF1A66CC) else CyanAccent
                                CockpitAccentTheme.AMBER -> if (palette.isLight) Color(0xFFB45309) else AmberAccent
                                CockpitAccentTheme.EMERALD -> if (palette.isLight) Color(0xFF047857) else EmeraldAccent
                                CockpitAccentTheme.CRIMSON -> if (palette.isLight) Color(0xFFBE123C) else CrimsonAccent
                            }
                            val selected = theme == preferences.accentTheme
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectAccentTheme(theme) }
                                    .testTag("theme_chip_${theme.name.lowercase()}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) themeColor.copy(alpha = 0.2f) else palette.elevated,
                                border = BorderStroke(
                                    1.5.dp,
                                    if (selected) themeColor else palette.border
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(themeColor)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = theme.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) themeColor else palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Background Color Picker (dark & light daylight options in clean rows)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Arka Plan Rengi (Koyu & Açık)",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    CockpitBackgroundTheme.entries.chunked(4).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { bgTheme ->
                                val bgColors = bgTheme.colors()
                                val selected = bgTheme == preferences.backgroundTheme
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectBackgroundTheme(bgTheme) }
                                        .testTag("bg_theme_chip_${bgTheme.name.lowercase()}"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) palette.accent.copy(alpha = 0.16f) else palette.elevated,
                                    border = BorderStroke(
                                        1.5.dp,
                                        if (selected) palette.accent else palette.border
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(bgColors.border)
                                                .padding(2.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(bgColors.background)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = bgTheme.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) palette.accent else palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            repeat(4 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                // Multimedia Screen Scale Picker
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Multimedya Ekran Ölçeği",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CockpitDisplayScale.entries.forEach { scale ->
                            val selected = scale == preferences.displayScale
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectDisplayScale(scale) }
                                    .testTag("display_scale_chip_${scale.name.lowercase()}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) palette.accent else palette.elevated,
                                border = BorderStroke(
                                    1.5.dp,
                                    if (selected) palette.accent else palette.border
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = scale.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.onAccent else palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Screen Orientation Selector (Landscape / Portrait / Auto)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Ekran Yönü",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CockpitOrientationMode.entries.forEach { mode ->
                            val selected = mode == preferences.orientationMode
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectOrientationMode(mode) }
                                    .testTag("orientation_chip_${mode.name.lowercase()}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) palette.accent else palette.elevated,
                                border = BorderStroke(
                                    1.5.dp,
                                    if (selected) palette.accent else palette.border
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = mode.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.onAccent else palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Speed Unit Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.elevated)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Hız Birimi",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SpeedUnit.entries.forEach { unit ->
                            val selected = unit == preferences.speedUnit
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectSpeedUnit(unit) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) palette.accent else palette.surface,
                                border = BorderStroke(1.dp, if (selected) palette.accent else palette.border)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = unit.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.onAccent else palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Screen Brightness Slider
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.elevated)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BrightnessHigh,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Kokpit Parlaklığı",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                        }
                        val effectiveBrightness = if (preferences.brightnessFraction < 0f) 0.85f else preferences.brightnessFraction
                        Text(
                            text = if (preferences.brightnessFraction < 0f) "Sistem" else "%${(effectiveBrightness * 100).toInt()}",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accent
                        )
                    }
                    Slider(
                        value = if (preferences.brightnessFraction < 0f) 0.85f else preferences.brightnessFraction,
                        onValueChange = onBrightnessChange,
                        valueRange = 0.15f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.border
                        )
                    )
                }

                // Toggles
                SettingSwitchRow(
                    title = "Gece Sürüş Karartması",
                    subtitle = "Karanlıkta göz yormayan yumuşak karartma katmanı",
                    checked = preferences.nightDimmerEnabled,
                    onCheckedChange = { onToggleNightDimmer() },
                    accentColor = palette.accent
                )
                SettingSwitchRow(
                    title = "Sürüş Sırasında Ekranı Açık Tut",
                    subtitle = "Kokpit açıkken ekran uyku moduna geçmez",
                    checked = preferences.keepScreenOn,
                    onCheckedChange = onToggleKeepScreenOn,
                    accentColor = palette.accent
                )
                SettingSwitchRow(
                    title = "24 Saat Formatı",
                    subtitle = "Saat göstergesinde 24 saat düzenini kullan",
                    checked = preferences.use24HourClock,
                    onCheckedChange = onToggle24HourClock,
                    accentColor = palette.accent
                )
                SettingSwitchRow(
                    title = "Sesli Geri Bildirim (TTS)",
                    subtitle = "Sesli komutlara Türkçe sesli yanıt ver",
                    checked = preferences.voiceFeedbackEnabled,
                    onCheckedChange = onToggleVoiceFeedback,
                    accentColor = palette.accent,
                    modifier = Modifier.testTag("voice_feedback_switch")
                )
                }
            }
        }

        val renderRightPane: @Composable (Modifier) -> Unit = { paneModifier ->
            // RIGHT / BOTTOM COLUMN: Android Head-Unit System Shortcuts
            Surface(
                modifier = paneModifier,
                shape = RoundedCornerShape(24.dp),
                color = palette.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(
                    modifier = Modifier
                        .let { if (isPortrait) it.fillMaxWidth() else it.fillMaxSize().verticalScroll(rememberScrollState()) }
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                Text(
                    text = "Sistem & Bağlantı Kısayolları",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
                Text(
                    text = "Araç ünitesi bağlantılarını ve varsayılan başlatıcı ayarlarını yönetin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )

                val shortcuts = listOf(
                    Triple("Bluetooth", Icons.Filled.Bluetooth, Settings.ACTION_BLUETOOTH_SETTINGS),
                    Triple("Wi-Fi Ağları", Icons.Filled.Wifi, Settings.ACTION_WIFI_SETTINGS),
                    Triple("Ses Ayarları", Icons.AutoMirrored.Filled.VolumeUp, Settings.ACTION_SOUND_SETTINGS),
                    Triple("Konum / GPS", Icons.Filled.LocationOn, Settings.ACTION_LOCATION_SOURCE_SETTINGS),
                    Triple("Ekran Ayarları", Icons.Filled.DisplaySettings, Settings.ACTION_DISPLAY_SETTINGS),
                    Triple("Varsayılan Başlatıcı", Icons.Filled.Home, Settings.ACTION_HOME_SETTINGS)
                )

                shortcuts.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { (label, icon, action) ->
                            SystemShortcutCard(
                                title = label,
                                icon = icon,
                                accentColor = palette.accent,
                                onClick = { onOpenSystemSetting(action) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("android_auto_info_card"),
                    shape = RoundedCornerShape(18.dp),
                    color = palette.accent.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DirectionsCar,
                                contentDescription = "Android Auto ve Multimedya Hazır",
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Android Multimedya & Auto",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onOpenSystemSetting(Settings.ACTION_HOME_SETTINGS) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.onAccent
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("set_default_launcher_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Home,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Ana Ekran Yap",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = { showAutoPreview = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.elevated,
                                    contentColor = palette.textPrimary
                                ),
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("android_auto_preview_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DirectionsCar,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Auto Görünümü",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Special Personalization & Smart Driving Features
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("special_features_card"),
                    shape = RoundedCornerShape(18.dp),
                    color = palette.elevated.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Özel Kokpit Özellikleri",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Button(
                                onClick = onReplayWelcomeSplash,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.onAccent
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("replay_welcome_splash_button")
                            ) {
                                Text("Açılışı Göster")
                            }
                        }

                        SettingSwitchRow(
                            title = "İmza Açılış Ekranı",
                            subtitle = "Uygulama başlarken CENGİZ TEKBAŞ animasyonunu göster",
                            checked = preferences.welcomeSplashEnabled,
                            onCheckedChange = onToggleWelcomeSplash,
                            accentColor = palette.accent
                        )
                        SettingSwitchRow(
                            title = "Sesli Karşılama",
                            subtitle = "Doğal Türkçe kadın sesiyle \"Hoş geldiniz, Cengiz Tekbaş.\" seslendir",
                            checked = preferences.welcomeVoiceEnabled,
                            onCheckedChange = onToggleWelcomeVoice,
                            accentColor = palette.accent
                        )
                        SettingSwitchRow(
                            title = "Müzikle Uyumlu Işık Şeridi",
                            subtitle = "Müzik çalarken orta kutu kenarında ritim ışığı parlar",
                            checked = preferences.musicGlowEnabled,
                            onCheckedChange = onToggleMusicGlow,
                            accentColor = palette.accent
                        )
                        SettingSwitchRow(
                            title = "Hıza Duyarlı Ses",
                            subtitle = "Araç hızlandıkça (42 / 77 / 112 km/s) sesi hafifçe artır",
                            checked = preferences.speedVolumeEnabled,
                            onCheckedChange = onToggleSpeedVolume,
                            accentColor = palette.accent
                        )
                        SettingSwitchRow(
                            title = "Otomatik Gündüz / Gece Teması",
                            subtitle = "${String.format(Locale.US, "%02d:00", preferences.dayStartHour)}–${String.format(Locale.US, "%02d:00", preferences.nightStartHour)} gündüz, sonrası gece teması",
                            checked = preferences.autoDayNightThemeEnabled,
                            onCheckedChange = onToggleAutoDayNight,
                            accentColor = palette.accent
                        )

                        if (preferences.autoDayNightThemeEnabled) {
                            Text(
                                text = "Gündüz Teması",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                            CockpitBackgroundTheme.entries.chunked(4).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowItems.forEach { bg ->
                                        val isSel = bg == preferences.dayBackgroundTheme
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onSelectDayBackgroundTheme(bg) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSel) palette.accent.copy(alpha = 0.22f) else palette.surface,
                                            border = BorderStroke(1.dp, if (isSel) palette.accent else palette.border)
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                                Text(
                                                    text = bg.displayName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isSel) palette.accent else palette.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Text(
                                text = "Gece Teması",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                            CockpitBackgroundTheme.entries.chunked(4).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowItems.forEach { bg ->
                                        val isSel = bg == preferences.nightBackgroundTheme
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { onSelectNightBackgroundTheme(bg) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSel) palette.accent.copy(alpha = 0.22f) else palette.surface,
                                            border = BorderStroke(1.dp, if (isSel) palette.accent else palette.border)
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                                Text(
                                                    text = bg.displayName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isSel) palette.accent else palette.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        if (isPortrait) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                renderLeftPane(Modifier.fillMaxWidth())
                renderRightPane(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                renderLeftPane(
                    Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                )
                renderRightPane(
                    Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.elevated)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = accentColor
            )
        )
    }
}

@Composable
private fun SystemShortcutCard(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    Surface(
        modifier = modifier
            .height(92.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = palette.elevated,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentColor,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
