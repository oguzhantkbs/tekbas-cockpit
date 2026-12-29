package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.OptionalObdState
import com.example.data.SportTelemetryState
import com.example.data.SwcStalkButton
import com.example.ui.theme.LocalCockpitPalette
import java.util.Locale

@Composable
fun VehicleHardwareScreen(
    swcBindings: Map<SwcStalkButton, Int>,
    learningTarget: SwcStalkButton?,
    onStartLearning: (SwcStalkButton) -> Unit,
    onCancelLearning: () -> Unit,
    onResetSwcBindings: () -> Unit,
    sportTelemetry: SportTelemetryState,
    onCalibrateSensor: () -> Unit,
    obdState: OptionalObdState,
    dtcCodes: List<String>,
    onToggleObdEnabled: (Boolean) -> Unit,
    onScanDtc: () -> Unit,
    onClearDtc: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isPortrait = maxHeight > maxWidth
        if (isPortrait) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SwcAndCalibrationCard(
                    swcBindings = swcBindings,
                    learningTarget = learningTarget,
                    onStartLearning = onStartLearning,
                    onCancelLearning = onCancelLearning,
                    onResetSwcBindings = onResetSwcBindings,
                    sportTelemetry = sportTelemetry,
                    onCalibrateSensor = onCalibrateSensor,
                    modifier = Modifier.fillMaxWidth()
                )
                ObdDiagnosticsCard(
                    obdState = obdState,
                    dtcCodes = dtcCodes,
                    onToggleObdEnabled = onToggleObdEnabled,
                    onScanDtc = onScanDtc,
                    onClearDtc = onClearDtc,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SwcAndCalibrationCard(
                    swcBindings = swcBindings,
                    learningTarget = learningTarget,
                    onStartLearning = onStartLearning,
                    onCancelLearning = onCancelLearning,
                    onResetSwcBindings = onResetSwcBindings,
                    sportTelemetry = sportTelemetry,
                    onCalibrateSensor = onCalibrateSensor,
                    modifier = Modifier.weight(1.08f)
                )
                ObdDiagnosticsCard(
                    obdState = obdState,
                    dtcCodes = dtcCodes,
                    onToggleObdEnabled = onToggleObdEnabled,
                    onScanDtc = onScanDtc,
                    onClearDtc = onClearDtc,
                    modifier = Modifier.weight(0.92f)
                )
            }
        }
    }
}

@Composable
private fun SwcAndCalibrationCard(
    swcBindings: Map<SwcStalkButton, Int>,
    learningTarget: SwcStalkButton?,
    onStartLearning: (SwcStalkButton) -> Unit,
    onCancelLearning: () -> Unit,
    onResetSwcBindings: () -> Unit,
    sportTelemetry: SportTelemetryState,
    onCalibrateSensor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Direksiyon Kumandası (SWC)", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            Text(
                text = if (learningTarget != null) {
                    "${learningTarget.label} için direksiyon kolundaki tuşa şimdi basın..."
                } else {
                    "Kısa basış (<650 ms), uzun basış (≥650 ms) ve çağrı kontrolü"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (learningTarget != null) palette.accent else palette.textSecondary
            )

            SwcStalkButton.entries.forEach { stalk ->
                val code = swcBindings[stalk] ?: stalk.defaultKeyCode
                val isLearning = learningTarget == stalk
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.elevated,
                    border = BorderStroke(1.dp, if (isLearning) palette.accent else palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                "${stalk.label}  •  Kod: $code",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = palette.textPrimary
                            )
                            Text(
                                "Kısa: ${stalk.shortDesc} • Uzun: ${stalk.longDesc} • Çağrı: ${stalk.callDesc}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        Button(
                            onClick = { if (isLearning) onCancelLearning() else onStartLearning(stalk) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isLearning) palette.border else palette.accent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.height(42.dp)
                        ) {
                            Text(if (isLearning) "Bekleniyor..." else "Tuş Tanıt")
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onCalibrateSensor,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text("Eğim & G Sıfırla", color = palette.textPrimary)
                }
                OutlinedButton(
                    onClick = onResetSwcBindings,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text("Varsayılan SWC", color = palette.textSecondary)
                }
            }
            Text(
                text = "Canlı Duruş: Rampa ${sportTelemetry.pitchDegrees.toInt()}° • Yatış ${sportTelemetry.rollDegrees.toInt()}° (Araç düz zemindeyken sıfırlayın)",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }
    }
}

@Composable
private fun ObdDiagnosticsCard(
    obdState: OptionalObdState,
    dtcCodes: List<String>,
    onToggleObdEnabled: (Boolean) -> Unit,
    onScanDtc: () -> Unit,
    onClearDtc: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("ELM327 OBD-II (Opsiyonel)", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text(
                        if (obdState.isEnabled) {
                            if (obdState.isConnected) "ELM327 Bağlı • Canlı Telemetri Aktif" else "Adaptör Aranıyor • GPS Hız Yedekte"
                        } else {
                            "Kapalı • Sıfır Bluetooth ve arka plan yükü"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (obdState.isConnected) palette.accent else palette.textSecondary
                    )
                }
                Switch(checked = obdState.isEnabled, onCheckedChange = onToggleObdEnabled)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ObdMetricTile("Motor Devri", if (obdState.isConnected) "${obdState.rpm} RPM" else "--", Modifier.weight(1f))
                ObdMetricTile("Soğutma Suyu", obdState.coolantTempC?.let { "$it°C" } ?: "--", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ObdMetricTile("Akü / Şarj", obdState.batteryVolts?.let { String.format(Locale.US, "%.1f V", it) } ?: "--", Modifier.weight(1f))
                ObdMetricTile("Sesli Koruma", "≥${obdState.coolantAlertLimitC}°C / <${obdState.voltageAlertLimitV}V", Modifier.weight(1f))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onScanDtc,
                    enabled = obdState.isEnabled,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text("Arıza Kodu Tara")
                }
                if (dtcCodes.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onClearDtc,
                        border = BorderStroke(1.dp, palette.accent),
                        modifier = Modifier.height(46.dp)
                    ) {
                        Text("Kodları Sil", color = palette.accent)
                    }
                }
            }

            if (dtcCodes.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.accent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tespit Edilen DTC: ${dtcCodes.joinToString(", ")}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ObdMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalCockpitPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = palette.elevated,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            Text(
                value,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                color = palette.textPrimary
            )
        }
    }
}