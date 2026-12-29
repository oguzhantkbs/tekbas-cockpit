package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CockpitTab
import com.example.data.IncomingCallHudState
import com.example.data.OptionalObdState
import com.example.data.SwcHudBannerState
import com.example.data.TelemetryState
import com.example.data.VoiceUiState
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LocalCockpitPalette
import com.example.ui.theme.SuccessGreen

@Composable
fun DriverNavigationRail(
    selectedTab: CockpitTab,
    onSelectTab: (CockpitTab) -> Unit,
    isVoiceListening: Boolean,
    onVoiceTrigger: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val haptic = LocalHapticFeedback.current
    val railTabs = listOf(
        CockpitTab.COCKPIT to Icons.Filled.Speed,
        CockpitTab.MEDIA to Icons.Filled.LibraryMusic,
        CockpitTab.APPS to Icons.Filled.Apps
    )

    Surface(
        modifier = modifier
            .width(84.dp)
            .fillMaxHeight(),
        color = palette.rail,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                railTabs.forEach { (tab, icon) ->
                    val selected = tab == selectedTab
                    val label = if (tab == CockpitTab.APPS) "Uygulamalar" else tab.title
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(tab)
                            }
                            .testTag("rail_tab_${tab.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) palette.accent.copy(alpha = 0.16f) else Color.Transparent,
                        border = if (selected) BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)) else null
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (selected) palette.accent else palette.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) palette.textPrimary else palette.textSecondary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Arac (Spor / Park / Gunluk) kisayolu
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectTab(CockpitTab.SETTINGS)
                        }
                        .testTag("rail_tab_vehicle"),
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Transparent
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DirectionsCar,
                            contentDescription = "Araç",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Araç",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onVoiceTrigger()
                    },
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(if (isVoiceListening) palette.accent else palette.elevated)
                        .border(1.dp, palette.accent.copy(alpha = 0.6f), CircleShape)
                        .testTag("rail_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = "Sesli Komut",
                        tint = if (isVoiceListening) Color.White else palette.accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Sesli",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
fun DriverBottomNavigationBar(
    selectedTab: CockpitTab,
    onSelectTab: (CockpitTab) -> Unit,
    isVoiceListening: Boolean,
    onVoiceTrigger: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .background(palette.rail)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(
            CockpitTab.COCKPIT to Icons.Filled.Speed,
            CockpitTab.MEDIA to Icons.Filled.LibraryMusic,
            CockpitTab.APPS to Icons.Filled.Apps
        ).forEach { (tab, icon) ->
            val selected = tab == selectedTab
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectTab(tab) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) palette.accent.copy(alpha = 0.16f) else palette.surface
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(icon, contentDescription = tab.title, tint = if (selected) palette.accent else palette.textSecondary)
                    Text(tab.title, style = MaterialTheme.typography.labelSmall, color = palette.textPrimary, maxLines = 1)
                }
            }
        }
        IconButton(
            onClick = onVoiceTrigger,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(if (isVoiceListening) palette.accent else palette.elevated)
        ) {
            Icon(Icons.Filled.Mic, contentDescription = "Sesli", tint = if (isVoiceListening) Color.White else palette.accent)
        }
    }
}

@Composable
fun TopTelemetryStatusBar(
    topHeaderText: String,
    onSaveTopHeaderText: (String) -> Unit,
    telemetry: TelemetryState,
    systemVolume: Int,
    maxVolume: Int,
    isMuted: Boolean,
    isNightActive: Boolean = true,
    obdState: OptionalObdState = OptionalObdState(),
    incomingCall: IncomingCallHudState = IncomingCallHudState(),
    swcBanner: SwcHudBannerState = SwcHudBannerState(),
    onAnswerCall: () -> Unit = {},
    onDeclineCall: () -> Unit = {},
    onCycleDayNightLock: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val statusParts = buildList {
        if (telemetry.isTunnelDetected) add("Tünel")
        else if (telemetry.isGpsFixAcquired) add("GPS")
        if (telemetry.isBluetoothEnabled) add("BT")
        if (obdState.isEnabled && obdState.isConnected) add("OBD")
        add(if (isNightActive) "Gece" else "Gündüz")
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp),
        shape = RoundedCornerShape(12.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tourneo Connect",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.elevated,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.clickable { onSaveTopHeaderText(topHeaderText) }
                ) {
                    Text(
                        text = topHeaderText.ifBlank { "C. Tekbaş" },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        maxLines = 1
                    )
                }
            }

            if (incomingCall.isRinging || incomingCall.isOngoing) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Call, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                    Text(
                        text = incomingCall.callerName.ifBlank { "Gelen Arama" },
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SuccessGreen,
                        modifier = Modifier.clickable { onAnswerCall() }
                    ) {
                        Text("Yanıtla", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ErrorRed,
                        modifier = Modifier.clickable { onDeclineCall() }
                    ) {
                        Text("Reddet", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
            } else if (swcBanner.visible) {
                Text(
                    text = swcBanner.detailText,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                    color = palette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = statusParts.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = palette.textSecondary,
                    maxLines = 1,
                    modifier = Modifier.clickable { onCycleDayNightLock() }
                )
                Text(
                    text = telemetry.currentTimeText,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 1
                )
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(36.dp).testTag("top_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Ayarlar",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun VoiceCommandHudOverlay(
    voiceState: VoiceUiState,
    onStopListening: () -> Unit,
    onCancel: () -> Unit,
    onDismissFeedback: () -> Unit,
    onExecuteQuickCommand: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val visible = voiceState.isListening || voiceState.lastActionFeedback != null
    val quickCommands = listOf("Google Maps Aç", "Müziği Başlat", "Sonraki", "Sesi Kıs", "Gece Modu", "Park Kaydet")

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier.widthIn(min = 320.dp, max = 640.dp).fillMaxWidth().testTag("voice_hud_overlay"),
            shape = RoundedCornerShape(16.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.accent)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        imageVector = if (voiceState.isListening) Icons.Filled.Mic else Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = palette.accent
                    )
                    Text(
                        text = if (voiceState.isListening) voiceState.partialText.ifBlank { "Dinleniyor..." } else voiceState.lastActionFeedback.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(
                        onClick = if (voiceState.isListening) onStopListening else onDismissFeedback,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(if (voiceState.isListening) Icons.Filled.Stop else Icons.Filled.Close, contentDescription = null, tint = palette.textSecondary)
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickCommands) { cmd ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.elevated,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.height(40.dp).clickable { onExecuteQuickCommand(cmd) }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(cmd, style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable
fun EqualizerBars(
    isPlaying: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        val heights = if (isPlaying) listOf(8.dp, 15.dp, 11.dp, 14.dp) else listOf(4.dp, 4.dp, 4.dp, 4.dp)
        heights.forEach { h ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(h)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isPlaying) accentColor else accentColor.copy(alpha = 0.35f))
            )
        }
    }
}