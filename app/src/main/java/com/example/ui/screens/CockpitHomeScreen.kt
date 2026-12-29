package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CabinDspPreset
import com.example.data.CockpitRightStageTab
import com.example.data.DriveHubSection
import com.example.data.HeroImageFitMode
import com.example.data.InstalledAppInfo
import com.example.data.MediaControlMode
import com.example.data.MediaUiState
import com.example.data.NavigationHudState
import com.example.data.OptionalObdState
import com.example.data.ParkedLocation
import com.example.data.SpeedUnit
import com.example.data.TelemetryState
import com.example.ui.components.EmbeddedAutomotiveMapCard
import com.example.ui.components.PassengerYouTubeContainer
import com.example.ui.theme.LocalCockpitPalette
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun CockpitHomeScreen(
    vehicleName: String,
    telemetry: TelemetryState,
    speedUnit: SpeedUnit,
    mediaState: MediaUiState,
    pinnedApps: List<InstalledAppInfo>,
    isVoiceListening: Boolean,
    topHeaderText: String = "C.TEKBAŞ",
    isMuted: Boolean = false,
    nightDimmerEnabled: Boolean = false,
    heroImagePath: String? = null,
    heroImageFitMode: HeroImageFitMode = HeroImageFitMode.COVER,
    heroImageVersion: Long = 0L,
    musicGlowEnabled: Boolean = true,
    hasParkedLocation: Boolean = false,
    parkedLocation: ParkedLocation? = null,
    speedVolumeActive: Boolean = false,
    rightStageTab: CockpitRightStageTab = CockpitRightStageTab.MAP,
    hasInitializedYoutube: Boolean = false,
    isYoutubePlayingInBg: Boolean = false,
    youtubePauseToken: Int = 0,
    showSetupBanner: Boolean = false,
    onRequestSetupPermissions: () -> Unit = {},
    onDismissSetupBanner: () -> Unit = {},
    onYoutubePlaybackChanged: (Boolean) -> Unit = {},
    onPauseBackgroundYoutube: () -> Unit = {},
    onClosePassengerYouTube: () -> Unit = {},
    navigationHud: NavigationHudState = NavigationHudState(),
    obdState: OptionalObdState = OptionalObdState(),
    activeDspPreset: CabinDspPreset = CabinDspPreset.TOURNEO_CABIN,
    onCycleDspPreset: () -> Unit = {},
    onScanUsbMusic: () -> Unit = {},
    onLaunchNearbyFuel: () -> Unit = {},
    onOpenParkedDirections: () -> Unit = {},
    onSelectRightStageTab: (CockpitRightStageTab) -> Unit = {},
    onOpenNotificationAccess: () -> Unit = {},
    onLaunchPassengerYouTube: () -> Unit = {},
    onLaunchAndroidAuto: () -> Unit = {},
    onLaunchRadio: () -> Unit = {},
    onSaveParkingLocation: () -> Unit = {},
    onSaveTopHeaderText: (String) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onToggleNightDimmer: () -> Unit = {},
    onOpenDriveHub: (DriveHubSection) -> Unit = {},
    onSaveHeroImage: (android.net.Uri) -> Unit = {},
    onSetHeroImageFitMode: (HeroImageFitMode) -> Unit = {},
    onClearHeroImage: () -> Unit = {},
    onRequestLocationPermission: () -> Unit,
    onResetTrip: () -> Unit,
    onLaunchNavigation: () -> Unit,
    onLaunchDialer: () -> Unit,
    onVoiceTrigger: () -> Unit,
    onOpenMediaCenter: () -> Unit,
    onOpenAllApps: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onSwapPinnedApps: (Int, Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val isYoutubeVisible = rightStageTab == CockpitRightStageTab.PASSENGER_YT
    val shouldMountYoutube = hasInitializedYoutube || isYoutubeVisible

    val togglePassengerStage: () -> Unit = {
        val next = if (isYoutubeVisible) CockpitRightStageTab.MAP else CockpitRightStageTab.PASSENGER_YT
        onSelectRightStageTab(next)
    }

    val unifiedStage: @Composable (Modifier) -> Unit = { stageModifier ->
        Box(modifier = stageModifier) {
            EmbeddedAutomotiveMapCard(
                telemetry = telemetry,
                navigationHud = navigationHud,
                hasParkedLocation = hasParkedLocation,
                parkedLocation = parkedLocation,
                isYoutubePlayingInBg = !isYoutubeVisible && isYoutubePlayingInBg,
                showSetupBanner = showSetupBanner,
                onRequestSetupPermissions = onRequestSetupPermissions,
                onDismissSetupBanner = onDismissSetupBanner,
                onReturnToYoutube = { onSelectRightStageTab(CockpitRightStageTab.PASSENGER_YT) },
                onPauseBackgroundYoutube = onPauseBackgroundYoutube,
                onLaunchNavigation = onLaunchNavigation,
                onLaunchNearbyFuel = onLaunchNearbyFuel,
                onSaveParkingLocation = onSaveParkingLocation,
                onOpenParkedDirections = onOpenParkedDirections,
                onOpenNotificationAccess = onOpenNotificationAccess,
                modifier = Modifier.fillMaxSize()
            )

            if (shouldMountYoutube) {
                PassengerYouTubeContainer(
                    isStageVisible = isYoutubeVisible,
                    pauseSignalToken = youtubePauseToken,
                    onYoutubePlaybackChanged = onYoutubePlaybackChanged,
                    onLaunchExternalSplit = onLaunchPassengerYouTube,
                    onBackToMap = { onSelectRightStageTab(CockpitRightStageTab.MAP) },
                    onCloseContainer = onClosePassengerYouTube,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isPortrait = maxHeight > maxWidth
        if (isPortrait) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SpeedZoneCard(
                    telemetry = telemetry,
                    speedUnit = speedUnit,
                    obdState = obdState,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onResetTrip = onResetTrip,
                    modifier = Modifier.fillMaxWidth().height(254.dp)
                )
                unifiedStage(Modifier.fillMaxWidth().weight(1f))
                MediaZoneCard(
                    mediaState = mediaState,
                    activeDspPreset = activeDspPreset,
                    musicGlowEnabled = musicGlowEnabled,
                    onCycleDspPreset = onCycleDspPreset,
                    onOpenMediaCenter = onOpenMediaCenter,
                    onTogglePlayPause = onTogglePlayPause,
                    onNextTrack = onNextTrack,
                    onPrevTrack = onPrevTrack,
                    modifier = Modifier.fillMaxWidth().height(122.dp)
                )
                QuickActionsRow(
                    isYoutubeStageOpen = isYoutubeVisible,
                    isYoutubeAudioRunning = isYoutubePlayingInBg,
                    onLaunchDialer = onLaunchDialer,
                    onTogglePassengerYouTube = togglePassengerStage,
                    onLaunchRadio = onLaunchRadio,
                    onLaunchAndroidAuto = onLaunchAndroidAuto,
                    modifier = Modifier.fillMaxWidth().height(76.dp)
                )
            }
        } else {
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SpeedZoneCard(
                    telemetry = telemetry,
                    speedUnit = speedUnit,
                    obdState = obdState,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onResetTrip = onResetTrip,
                    modifier = Modifier.weight(0.39f).fillMaxHeight()
                )
                Column(
                    modifier = Modifier.weight(0.61f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    unifiedStage(Modifier.fillMaxWidth().weight(1f))
                    MediaZoneCard(
                        mediaState = mediaState,
                        activeDspPreset = activeDspPreset,
                        musicGlowEnabled = musicGlowEnabled,
                        onCycleDspPreset = onCycleDspPreset,
                        onOpenMediaCenter = onOpenMediaCenter,
                        onTogglePlayPause = onTogglePlayPause,
                        onNextTrack = onNextTrack,
                        onPrevTrack = onPrevTrack,
                        modifier = Modifier.fillMaxWidth().height(124.dp)
                    )
                    QuickActionsRow(
                        isYoutubeStageOpen = isYoutubeVisible,
                        isYoutubeAudioRunning = isYoutubePlayingInBg,
                        onLaunchDialer = onLaunchDialer,
                        onTogglePassengerYouTube = togglePassengerStage,
                        onLaunchRadio = onLaunchRadio,
                        onLaunchAndroidAuto = onLaunchAndroidAuto,
                        modifier = Modifier.fillMaxWidth().height(78.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedZoneCard(
    telemetry: TelemetryState,
    speedUnit: SpeedUnit,
    obdState: OptionalObdState,
    onRequestLocationPermission: () -> Unit,
    onResetTrip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val speed = telemetry.speedKmh * speedUnit.multiplierFromKmh
    val maxSpeed = telemetry.maxSpeedKmh * speedUnit.multiplierFromKmh
    val arcTarget = (telemetry.speedKmh / 220f).coerceIn(0f, 1f)
    val animatedArc by animateFloatAsState(targetValue = arcTarget, animationSpec = tween(220), label = "speedArc")
    val avgSpeed = if (telemetry.tripDurationSeconds > 0L) {
        (telemetry.tripDistanceKm / (telemetry.tripDurationSeconds / 3600f)).coerceAtMost(250f)
    } else 0f

    val activeGaugeColor = when {
        telemetry.speedKmh >= 140f -> Color(0xFFEF4444)
        telemetry.speedKmh >= 120f -> Color(0xFFF59E0B)
        else -> palette.accent
    }
    val glassHighlight = Color.White.copy(alpha = if (palette.isLight) 0.55f else 0.08f)

    Surface(
        modifier = modifier.testTag("speedometer_card"),
        shape = RoundedCornerShape(18.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, glassHighlight, Color.Transparent)))
            )

            Column(
                modifier = Modifier.fillMaxSize().padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.elevated,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !telemetry.hasLocationPermission) { onRequestLocationPermission() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Explore, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                            Text(
                                text = "${telemetry.compassLabel} ${telemetry.bearingDegrees.roundToInt()}°" +
                                    (telemetry.altitudeMeters?.let { " • $it m" } ?: ""),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.textPrimary
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = palette.elevated,
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Text(
                                text = "MAKS ${maxSpeed.roundToInt()}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.textSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        IconButton(
                            onClick = onResetTrip,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(palette.elevated)
                                .testTag("reset_trip_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Sayacı Sıfırla", tint = palette.textSecondary, modifier = Modifier.size(15.dp))
                        }
                    }
                }

                Box(modifier = Modifier.size(220.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 11.dp.toPx()
                        val glowStroke = 22.dp.toPx()
                        val pad = glowStroke / 2f + 8.dp.toPx()
                        val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val outerRadius = (size.width / 2f) - 3.dp.toPx()

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    activeGaugeColor.copy(alpha = if (palette.isLight) 0.08f else 0.14f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = size.width * 0.44f
                            ),
                            radius = size.width * 0.44f,
                            center = center
                        )

                        val totalTicks = 22
                        for (i in 0..totalTicks) {
                            val frac = i / totalTicks.toFloat()
                            val angleDeg = 140f + 260f * frac
                            val angleRad = Math.toRadians(angleDeg.toDouble())
                            val isMajor = i % 2 == 0
                            val tickLen = if (isMajor) 8.dp.toPx() else 4.dp.toPx()
                            val startR = outerRadius - tickLen
                            val p1 = Offset(
                                center.x + (startR * cos(angleRad)).toFloat(),
                                center.y + (startR * sin(angleRad)).toFloat()
                            )
                            val p2 = Offset(
                                center.x + (outerRadius * cos(angleRad)).toFloat(),
                                center.y + (outerRadius * sin(angleRad)).toFloat()
                            )
                            val passed = frac <= animatedArc && animatedArc > 0.01f
                            drawLine(
                                color = if (passed) activeGaugeColor else palette.border,
                                start = p1,
                                end = p2,
                                strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        drawArc(
                            color = palette.elevated,
                            startAngle = 140f,
                            sweepAngle = 260f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(stroke, cap = StrokeCap.Round)
                        )

                        if (animatedArc > 0.005f) {
                            val sweep = 260f * animatedArc
                            drawArc(
                                color = activeGaugeColor.copy(alpha = 0.24f),
                                startAngle = 140f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(pad, pad),
                                size = arcSize,
                                style = Stroke(glowStroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = activeGaugeColor,
                                startAngle = 140f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(pad, pad),
                                size = arcSize,
                                style = Stroke(stroke, cap = StrokeCap.Round)
                            )
                            val tipRad = Math.toRadians((140f + sweep).toDouble())
                            val arcRadius = arcSize.width / 2f
                            val tipCenter = Offset(
                                center.x + (arcRadius * cos(tipRad)).toFloat(),
                                center.y + (arcRadius * sin(tipRad)).toFloat()
                            )
                            drawCircle(Color.White, radius = 3.6.dp.toPx(), center = tipCenter)
                        }
                    }

                    val scaleMarks = listOf(0, 60, 110, 160, 220)
                    scaleMarks.forEach { mark ->
                        val frac = mark / 220f
                        val rad = Math.toRadians((140f + 260f * frac).toDouble())
                        val rDp = 68f
                        Text(
                            text = mark.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textMuted.copy(alpha = 0.78f),
                            modifier = Modifier.offset(
                                x = (rDp * cos(rad)).toFloat().dp,
                                y = (rDp * sin(rad)).toFloat().dp
                            )
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = speed.roundToInt().toString(),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 74.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textPrimary
                        )
                        Text(
                            text = speedUnit.label.uppercase(Locale.US),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.sp,
                                letterSpacing = 2.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.textSecondary
                        )
                        if (obdState.isEnabled && obdState.isConnected) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = palette.accent.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "${obdState.rpm} RPM",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = palette.elevated,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetricItem(String.format(Locale.US, "%.1f km", telemetry.tripDistanceKm), "Mesafe")
                        Box(modifier = Modifier.width(1.dp).height(26.dp).background(palette.border))
                        MetricItem(formatClockShort(telemetry.tripDurationSeconds), "Süre")
                        Box(modifier = Modifier.width(1.dp).height(26.dp).background(palette.border))
                        if (obdState.isEnabled && obdState.isConnected) {
                            MetricItem("${obdState.coolantTempC ?: "--"}°C", "Hararet")
                        } else {
                            MetricItem("${avgSpeed.roundToInt()} km/s", "Ort. Hız")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricItem(value: String, label: String) {
    val palette = LocalCockpitPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
    }
}

@Composable
private fun MediaZoneCard(
    mediaState: MediaUiState,
    activeDspPreset: CabinDspPreset,
    musicGlowEnabled: Boolean,
    onCycleDspPreset: () -> Unit,
    onOpenMediaCenter: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val isPlayingNow = mediaState.isPlaying || mediaState.externalIsPlaying
    val isExternal = mediaState.controlMode == MediaControlMode.SYSTEM_MEDIA_KEYS
    val title = if (isExternal) {
        mediaState.externalTrackTitle ?: "${mediaState.externalAppName ?: "Medya Oynatıcı"} Hazır"
    } else {
        mediaState.currentTrack?.title ?: "Müzik Arşivi Hazır"
    }
    val subtitle = if (isExternal) {
        mediaState.externalArtist ?: "Harici medya oturumu bağlı"
    } else {
        mediaState.currentTrack?.artist?.let { "$it • ${mediaState.currentTrack.sourceLabel}" }
            ?: "Arşive göz atmak için karta dokunun • USB takıldığında otomatik yüklenir"
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onOpenMediaCenter() }
            .testTag("cockpit_media_card"),
        shape = RoundedCornerShape(18.dp),
        color = palette.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isPlayingNow && musicGlowEnabled) palette.accent.copy(alpha = 0.55f) else palette.border
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.border),
                    color = palette.elevated,
                    modifier = Modifier.size(62.dp)
                ) {
                    val art = mediaState.currentAlbumArt
                    if (art != null) {
                        Image(bitmap = art.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Image(painter = painterResource(id = R.drawable.default_album_art_1797536967659), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiveMiniSpectrum(isPlaying = isPlayingNow, color = palette.accent)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = palette.accent.copy(alpha = 0.16f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onCycleDspPreset() }
                        ) {
                            Text(
                                text = "${activeDspPreset.title} • ${activeDspPreset.badge}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
                            )
                        }
                        if (mediaState.durationMs > 0L) {
                            Text(
                                text = "${formatTrackTime(mediaState.positionMs)} / ${formatTrackTime(mediaState.durationMs)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = palette.textMuted
                            )
                        }
                    }
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPrevTrack,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(palette.elevated)
                    ) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = "Önceki", tint = palette.textPrimary)
                    }
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).background(palette.accent)
                    ) {
                        Icon(
                            if (isPlayingNow) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = "Oynat/Duraklat",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    IconButton(
                        onClick = onNextTrack,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(palette.elevated)
                    ) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "Sonraki", tint = palette.textPrimary)
                    }
                }
            }

            val frac = if (mediaState.durationMs > 0L) {
                (mediaState.positionMs.toFloat() / mediaState.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f
            LinearProgressIndicator(
                progress = { frac },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                color = palette.accent,
                trackColor = palette.elevated
            )
        }
    }
}

@Composable
private fun LiveMiniSpectrum(isPlaying: Boolean, color: Color) {
    val transition = rememberInfiniteTransition(label = "eqPulse")
    val p1 by transition.animateFloat(
        initialValue = 0.30f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val p2 by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val p3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq3"
    )
    val levels = if (isPlaying) listOf(p1, p2, p3, p1 * 0.85f) else listOf(0.25f, 0.25f, 0.25f, 0.25f)
    Row(
        modifier = Modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        levels.forEach { lv ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((14f * lv).coerceAtLeast(3.5f).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isPlaying) color else color.copy(alpha = 0.38f))
            )
        }
    }
}

@Composable
private fun QuickActionsRow(
    isYoutubeStageOpen: Boolean,
    isYoutubeAudioRunning: Boolean,
    onLaunchDialer: () -> Unit,
    onTogglePassengerYouTube: () -> Unit,
    onLaunchRadio: () -> Unit,
    onLaunchAndroidAuto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    data class QuickTile(
        val label: String,
        val caption: String,
        val icon: ImageVector,
        val active: Boolean,
        val action: () -> Unit
    )
    val ytCaption = when {
        isYoutubeStageOpen -> "Haritaya Geç"
        isYoutubeAudioRunning -> "Arka Planda Çalıyor"
        else -> "Dahili 720p"
    }
    val items = listOf(
        QuickTile("Telefon", "Arama & BT", Icons.Filled.Call, false, onLaunchDialer),
        QuickTile(
            if (isYoutubeStageOpen) "Canlı Harita" else "Yolcu Ekranı",
            ytCaption,
            Icons.Filled.SmartDisplay,
            isYoutubeStageOpen || isYoutubeAudioRunning,
            onTogglePassengerYouTube
        ),
        QuickTile("FM / Müzik", "Hi-Fi Arşiv", Icons.Filled.Radio, false, onLaunchRadio),
        QuickTile("Android Auto", "Zlink / Köprü", Icons.Filled.DirectionsCar, false, onLaunchAndroidAuto)
    )
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { tile ->
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(15.dp))
                    .clickable { tile.action() },
                shape = RoundedCornerShape(15.dp),
                color = if (tile.active) palette.accent.copy(alpha = 0.16f) else palette.surface,
                border = BorderStroke(1.dp, if (tile.active) palette.accent else palette.border)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (tile.active) palette.accent else palette.elevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            tile.icon,
                            contentDescription = tile.label,
                            tint = if (tile.active) Color.White else palette.accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tile.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                            color = if (tile.active) palette.accent else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            tile.caption,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun formatClockShort(sec: Long): String {
    val h = sec / 3600L
    val m = (sec % 3600L) / 60L
    return String.format(Locale.US, "%02d:%02d", h, m)
}

private fun formatTrackTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", m, s)
}