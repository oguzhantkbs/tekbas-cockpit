package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DriveHubSection
import com.example.data.FuelLogEntry
import com.example.data.ParkedLocation
import com.example.data.SportTelemetryState
import com.example.data.TelemetryState
import com.example.data.TripLogEntry
import com.example.data.ZeroToHundredPhase
import com.example.data.ZeroToHundredState
import com.example.ui.theme.LocalCockpitPalette
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

@Composable
fun DriveHubScreen(
    selectedSection: DriveHubSection,
    onSelectSection: (DriveHubSection) -> Unit,
    onClose: () -> Unit,
    telemetry: TelemetryState,
    sportTelemetry: SportTelemetryState,
    zeroToHundred: ZeroToHundredState,
    parkedLocation: ParkedLocation?,
    tripLogs: List<TripLogEntry>,
    fuelLogs: List<FuelLogEntry>,
    onResetPeakG: () -> Unit,
    onArmZeroToHundred: () -> Unit,
    onResetZeroToHundred: () -> Unit,
    onSaveParkingLocation: () -> Unit,
    onOpenParkedDirections: () -> Unit,
    onClearParkingLocation: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onSaveCurrentTrip: () -> Unit,
    onRemoveTripLog: (String) -> Unit,
    onAddFuelLog: (liters: Float, totalCostTl: Float, distanceKm: Float) -> Unit,
    onRemoveFuelLog: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current

    BackHandler(onBack = onClose)

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("drive_hub_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header row with back button and 3 vibrant section chips
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = palette.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, palette.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(palette.elevated)
                        .testTag("drive_hub_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kokpite Dön",
                        tint = palette.textPrimary
                    )
                }

                DriveHubSection.entries.forEach { section ->
                    val isSelected = section == selectedSection
                    val chipColor = when (section) {
                        DriveHubSection.SPORT -> if (palette.isLight) Color(0xFFB91C1C) else Color(0xFFFF5252)
                        DriveHubSection.PARK -> if (palette.isLight) Color(0xFF0369A1) else Color(0xFF38BDF8)
                        DriveHubSection.JOURNAL -> if (palette.isLight) Color(0xFF047857) else Color(0xFF00E676)
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectSection(section) }
                            .testTag("drive_hub_tab_${section.name.lowercase()}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) chipColor.copy(alpha = 0.2f) else palette.elevated,
                        border = BorderStroke(
                            1.25.dp,
                            if (isSelected) chipColor else palette.border
                        )
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = when (section) {
                                    DriveHubSection.SPORT -> Icons.Filled.Speed
                                    DriveHubSection.PARK -> Icons.Filled.DirectionsCar
                                    DriveHubSection.JOURNAL -> Icons.Filled.LocalGasStation
                                },
                                contentDescription = section.title,
                                tint = if (isSelected) chipColor else palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
                                ),
                                color = if (isSelected) chipColor else palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        when (selectedSection) {
            DriveHubSection.SPORT -> SportGaugesSection(
                telemetry = telemetry,
                sport = sportTelemetry,
                zeroToHundred = zeroToHundred,
                onResetPeakG = onResetPeakG,
                onArmZeroToHundred = onArmZeroToHundred,
                onResetZeroToHundred = onResetZeroToHundred,
                modifier = Modifier.weight(1f)
            )
            DriveHubSection.PARK -> ParkFinderSection(
                telemetry = telemetry,
                parkedLocation = parkedLocation,
                onSaveParkingLocation = onSaveParkingLocation,
                onOpenParkedDirections = onOpenParkedDirections,
                onClearParkingLocation = onClearParkingLocation,
                onRequestLocationPermission = onRequestLocationPermission,
                modifier = Modifier.weight(1f)
            )
            DriveHubSection.JOURNAL -> JournalAndFuelSection(
                telemetry = telemetry,
                tripLogs = tripLogs,
                fuelLogs = fuelLogs,
                onSaveCurrentTrip = onSaveCurrentTrip,
                onRemoveTripLog = onRemoveTripLog,
                onAddFuelLog = onAddFuelLog,
                onRemoveFuelLog = onRemoveFuelLog,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SportGaugesSection(
    telemetry: TelemetryState,
    sport: SportTelemetryState,
    zeroToHundred: ZeroToHundredState,
    onResetPeakG: () -> Unit,
    onArmZeroToHundred: () -> Unit,
    onResetZeroToHundred: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val sportAccent = if (palette.isLight) Color(0xFFB91C1C) else Color(0xFFFF5252)

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // G-Force Card
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "G-Kuvveti",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            TextButton(onClick = onResetPeakG) {
                                Text(
                                    text = "Pik: ${String.format(Locale.US, "%.2f", sport.peakG)}G",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = sportAccent
                                )
                            }
                        }

                        Box(
                            modifier = Modifier.size(136.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val ringColor = palette.border
                            val accentCol = palette.accent
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val maxR = size.minDimension / 2f - 8f
                                listOf(0.35f, 0.68f, 1.0f).forEach { frac ->
                                    drawCircle(
                                        color = ringColor.copy(alpha = 0.65f),
                                        radius = maxR * frac,
                                        center = Offset(cx, cy),
                                        style = Stroke(width = 2f)
                                    )
                                }
                                drawLine(ringColor, Offset(cx - maxR, cy), Offset(cx + maxR, cy), 1.5f)
                                drawLine(ringColor, Offset(cx, cy - maxR), Offset(cx, cy + maxR), 1.5f)

                                val dotX = cx + (sport.lateralG.coerceIn(-1.5f, 1.5f) / 1.5f) * maxR
                                val dotY = cy - (sport.longitudinalG.coerceIn(-1.5f, 1.5f) / 1.5f) * maxR
                                drawCircle(
                                    color = sportAccent.copy(alpha = 0.3f),
                                    radius = 20f,
                                    center = Offset(dotX, dotY)
                                )
                                drawCircle(
                                    color = if (sport.hasAccelerometer) sportAccent else accentCol,
                                    radius = 10f,
                                    center = Offset(dotX, dotY)
                                )
                            }
                        }

                        Text(
                            text = if (sport.hasAccelerometer) {
                                "Yan ${String.format(Locale.US, "%.2f", sport.lateralG)}G  •  Boy ${String.format(Locale.US, "%.2f", sport.longitudinalG)}G"
                            } else {
                                "Bu cihazda ivmeölçer sensörü algılanmadı"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                }

                // Inclinometer & Altitude Card
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Eğim & Rakım",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.align(Alignment.Start)
                        )

                        Box(
                            modifier = Modifier.size(122.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val borderCol = palette.border
                            val horizonCol = palette.accent
                            val bgInner = palette.elevated
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val r = size.minDimension / 2f - 6f
                                drawCircle(color = bgInner, radius = r, center = Offset(cx, cy))
                                drawCircle(color = borderCol, radius = r, center = Offset(cx, cy), style = Stroke(3f))
                                rotate(degrees = -sport.rollDegrees, pivot = Offset(cx, cy)) {
                                    val pitchShift = (sport.pitchDegrees / 45f) * (r * 0.6f)
                                    drawLine(
                                        color = horizonCol,
                                        start = Offset(cx - r * 0.78f, cy + pitchShift),
                                        end = Offset(cx + r * 0.78f, cy + pitchShift),
                                        strokeWidth = 6f,
                                        cap = StrokeCap.Round
                                    )
                                }
                                drawCircle(
                                    color = palette.textPrimary,
                                    radius = 5f,
                                    center = Offset(cx, cy)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            MetricPill("Rampa", "${abs(sport.pitchDegrees).toInt()}°", palette.accent)
                            MetricPill("Yatış", "${abs(sport.rollDegrees).toInt()}°", sportAccent)
                            MetricPill("Rakım", telemetry.altitudeMeters?.let { "$it m" } ?: "--", palette.accentSecondary)
                        }
                    }
                }
            }
        }

        // 0-100 km/h GPS Timer
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = palette.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Timer, contentDescription = null, tint = sportAccent)
                            Text(
                                text = "0–100 km/s Kronometre",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                        }
                        Text(
                            text = "${zeroToHundred.phase.label}  •  Anlık: ${telemetry.speedKmh.toInt()} km/s",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        Text(
                            text = "En İyi: ${zeroToHundred.bestMs?.let { "${String.format(Locale.US, "%.2f", it / 1000f)} sn" } ?: "Kayıt yok"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (palette.isLight) Color(0xFF047857) else SuccessGreen
                        )
                    }

                    Text(
                        text = "${String.format(Locale.US, "%.2f", zeroToHundred.elapsedMs / 1000f)} sn",
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = when (zeroToHundred.phase) {
                            ZeroToHundredPhase.RUNNING -> sportAccent
                            ZeroToHundredPhase.FINISHED -> if (palette.isLight) Color(0xFF047857) else SuccessGreen
                            else -> palette.textPrimary
                        }
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onArmZeroToHundred,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = sportAccent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sport_0_100_arm_button")
                        ) {
                            Text("Başlat")
                        }
                        OutlinedButton(
                            onClick = onResetZeroToHundred,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Sıfırla", color = palette.textPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParkFinderSection(
    telemetry: TelemetryState,
    parkedLocation: ParkedLocation?,
    onSaveParkingLocation: () -> Unit,
    onOpenParkedDirections: () -> Unit,
    onClearParkingLocation: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val parkColor = if (palette.isLight) Color(0xFF0369A1) else Color(0xFF38BDF8)

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(parkedLocation) {
        if (parkedLocation != null) {
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(15_000L)
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = palette.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(parkColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.DirectionsCar,
                        contentDescription = null,
                        tint = parkColor,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Text(
                    text = if (parkedLocation != null) "Araç Park Konumu Kayıtlı" else "Park Yeri Henüz Kaydedilmedi",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.textPrimary
                )

                if (parkedLocation != null) {
                    val elapsedMinutes = ((nowMs - parkedLocation.savedAtMs) / 60_000L).coerceAtLeast(0L)
                    val elapsedText = if (elapsedMinutes < 60L) {
                        "$elapsedMinutes dakikadır park halinde"
                    } else {
                        "${elapsedMinutes / 60L} sa ${elapsedMinutes % 60L} dk süredir park halinde"
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = parkColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, parkColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = elapsedText,
                            style = MaterialTheme.typography.titleMedium,
                            color = parkColor,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "Koordinat: %.5f, %.5f", parkedLocation.latitude, parkedLocation.longitude),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                } else {
                    Text(
                        text = if (telemetry.hasLocationPermission) {
                            "Aracınızı park ettiğinizde aşağıdaki düğmeyle konumu kaydedin."
                        } else {
                            "Park yerini kaydetmek için konum izni vermeniz gerekir."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!telemetry.hasLocationPermission) {
                    Button(
                        onClick = onRequestLocationPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WarningAmber,
                            contentColor = Color(0xFF1A1200)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Konum İzni Ver")
                    }
                } else {
                    Button(
                        onClick = onSaveParkingLocation,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = parkColor,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("park_save_button")
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Park Kaydet")
                    }
                }

                if (parkedLocation != null) {
                    Button(
                        onClick = onOpenParkedDirections,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (palette.isLight) Color(0xFF047857) else SuccessGreen,
                            contentColor = if (palette.isLight) Color.White else Color(0xFF042215)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("park_find_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Arabamı Bul")
                    }

                    OutlinedButton(
                        onClick = onClearParkingLocation,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("park_clear_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Temizle", tint = palette.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun JournalAndFuelSection(
    telemetry: TelemetryState,
    tripLogs: List<TripLogEntry>,
    fuelLogs: List<FuelLogEntry>,
    onSaveCurrentTrip: () -> Unit,
    onRemoveTripLog: (String) -> Unit,
    onAddFuelLog: (liters: Float, totalCostTl: Float, distanceKm: Float) -> Unit,
    onRemoveFuelLog: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val journalColor = if (palette.isLight) Color(0xFF047857) else Color(0xFF00E676)
    var showAddFuelDialog by remember { mutableStateOf(false) }

    val totalFuelLiters = remember(fuelLogs) { fuelLogs.sumOf { it.liters.toDouble() }.toFloat() }
    val totalDistanceLogged = remember(fuelLogs) { fuelLogs.sumOf { it.distanceKm.toDouble() }.toFloat() }
    val avgConsumption = if (totalDistanceLogged > 0f) (totalFuelLiters / totalDistanceLogged) * 100f else null
    val currentMonthCost = remember(fuelLogs) {
        val calNow = Calendar.getInstance()
        val calEntry = Calendar.getInstance()
        fuelLogs.filter { entry ->
            calEntry.timeInMillis = entry.savedAtMs
            calEntry.get(Calendar.YEAR) == calNow.get(Calendar.YEAR) &&
                calEntry.get(Calendar.MONTH) == calNow.get(Calendar.MONTH)
        }.sumOf { it.totalCostTl.toDouble() }.toFloat()
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // Active Trip + Summary
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = palette.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Aktif Sürüş Özeti",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.1f", telemetry.tripDistanceKm)} km  •  ${formatDuration(telemetry.tripDurationSeconds)}  •  Maks ${telemetry.maxSpeedKmh.toInt()} km/s",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Button(
                        onClick = onSaveCurrentTrip,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = journalColor,
                            contentColor = Color(0xFF042215)
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("journal_save_trip_button")
                    ) {
                        Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kaydet")
                    }
                }
            }
        }

        // Fuel Summary Row
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = palette.surface.copy(alpha = 0.94f),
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
                            text = "Yakıt & Masraf Takibi",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Button(
                            onClick = { showAddFuelDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("fuel_add_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Yakıt Ekle")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryBox(
                            label = "Ort. Tüketim",
                            value = avgConsumption?.let { "${String.format(Locale.US, "%.1f", it)} L/100" } ?: "--",
                            color = journalColor,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryBox(
                            label = "Aylık Masraf",
                            value = "${String.format(Locale.US, "%.0f", currentMonthCost)} ₺",
                            color = palette.accentSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryBox(
                            label = "Toplam Yakıt",
                            value = "${String.format(Locale.US, "%.1f", totalFuelLiters)} L",
                            color = palette.accent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Fuel entries
        if (fuelLogs.isNotEmpty()) {
            item {
                Text(
                    text = "Yakıt Kayıtları",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
            }
            items(fuelLogs, key = { "fuel_${it.id}" }) { entry ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.elevated,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.LocalGasStation, contentDescription = null, tint = palette.accentSecondary)
                            Column {
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", entry.liters)} L  •  ${String.format(Locale.US, "%.0f", entry.totalCostTl)} ₺",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = buildString {
                                        append(entry.dateLabel)
                                        if (entry.distanceKm > 0f) {
                                            val lPer100 = (entry.liters / entry.distanceKm) * 100f
                                            append("  •  ${entry.distanceKm.toInt()} km  •  ${String.format(Locale.US, "%.1f", lPer100)} L/100")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        IconButton(onClick = { onRemoveFuelLog(entry.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Sil", tint = palette.textMuted)
                        }
                    }
                }
            }
        }

        // Trip log entries
        item {
            Text(
                text = "Kaydedilen Sürüşler (${tripLogs.size})",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
        }
        if (tripLogs.isEmpty()) {
            item {
                Text(
                    text = "Henüz kayıtlı sürüş yok. Yolculuk sonunda \"Kaydet\" düğmesine dokunun.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        } else {
            items(tripLogs, key = { "trip_${it.id}" }) { trip ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.elevated,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.Explore, contentDescription = null, tint = journalColor)
                            Column {
                                Text(
                                    text = "${trip.dateLabel}  •  ${String.format(Locale.US, "%.1f", trip.distanceKm)} km",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "${formatDuration(trip.durationSeconds)}  •  Ort ${trip.avgSpeedKmh.toInt()}  •  Maks ${trip.maxSpeedKmh.toInt()} km/s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        IconButton(onClick = { onRemoveTripLog(trip.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Sil", tint = palette.textMuted)
                        }
                    }
                }
            }
        }
    }

    if (showAddFuelDialog) {
        AddFuelLogDialog(
            onDismiss = { showAddFuelDialog = false },
            onSave = { liters, cost, dist ->
                onAddFuelLog(liters, cost, dist)
                showAddFuelDialog = false
            }
        )
    }
}

@Composable
private fun AddFuelLogDialog(
    onDismiss: () -> Unit,
    onSave: (liters: Float, totalCostTl: Float, distanceKm: Float) -> Unit
) {
    val palette = LocalCockpitPalette.current
    var litersText by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("") }
    var distText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text("Yakıt Kaydı Ekle", color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.border,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    focusedLabelColor = palette.accent,
                    unfocusedLabelColor = palette.textSecondary
                )
                OutlinedTextField(
                    value = litersText,
                    onValueChange = { litersText = it.replace(',', '.') },
                    label = { Text("Litre (ör. 40.5)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it.replace(',', '.') },
                    label = { Text("Toplam Tutar ₺ (ör. 1850)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = distText,
                    onValueChange = { distText = it.replace(',', '.') },
                    label = { Text("Yapılan Km (opsiyonel, ör. 520)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal", color = palette.textSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val l = litersText.toFloatOrNull() ?: 0f
                    val c = costText.toFloatOrNull() ?: 0f
                    val d = distText.toFloatOrNull() ?: 0f
                    if (l > 0f && c > 0f) onSave(l, c, d)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                )
            ) {
                Text("Ekle")
            }
        }
    )
}

@Composable
private fun MetricPill(label: String, value: String, color: Color) {
    val palette = LocalCockpitPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

@Composable
private fun SummaryBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val palette = LocalCockpitPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = palette.elevated,
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted, maxLines = 1)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1
            )
        }
    }
}

private fun formatDuration(seconds: Long): String {
    val mins = seconds / 60L
    val hrs = mins / 60L
    return if (hrs > 0L) "${hrs}sa ${mins % 60L}dk" else "${mins}dk ${seconds % 60L}sn"
}
