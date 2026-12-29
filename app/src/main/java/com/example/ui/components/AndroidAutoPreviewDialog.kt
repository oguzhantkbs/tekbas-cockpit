package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CockpitPreferences
import com.example.data.DriveHubSection
import com.example.ui.theme.LocalCockpitPalette
import java.util.Locale

private data class AutoPreviewEntry(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit
)

@Composable
fun AndroidAutoPreviewDialog(
    preferences: CockpitPreferences,
    onDismiss: () -> Unit,
    onOpenDriveSection: (DriveHubSection) -> Unit,
    onOpenMedia: () -> Unit
) {
    val palette = LocalCockpitPalette.current

    val parkedSummary = preferences.parkedLocation?.let { p ->
        val mins = ((System.currentTimeMillis() - p.savedAtMs) / 60_000L).coerceAtLeast(0L)
        if (mins < 60L) "Kayıtlı • $mins dk önce" else "Kayıtlı • ${mins / 60L}sa ${mins % 60L}dk"
    } ?: "Henüz kayıtlı değil"

    val bestText = preferences.bestZeroToHundredMs?.let {
        "En iyi 0–100: ${String.format(Locale.US, "%.2f", it / 1000f)} sn"
    } ?: "G-kuvveti, eğim ve 0–100"

    val tripText = if (preferences.tripLogs.isNotEmpty()) {
        "${preferences.tripLogs.size} kayıtlı sürüş"
    } else {
        "Kayıtlı sürüş yok"
    }

    val fuelText = if (preferences.fuelLogs.isNotEmpty()) {
        "${preferences.fuelLogs.size} yakıt kaydı"
    } else {
        "Henüz yakıt kaydı yok"
    }

    val entries = listOf(
        AutoPreviewEntry(
            icon = Icons.Filled.LocalParking,
            title = "Park Yeri & Arabamı Bul",
            subtitle = parkedSummary,
            onClick = {
                onDismiss()
                onOpenDriveSection(DriveHubSection.PARK)
            }
        ),
        AutoPreviewEntry(
            icon = Icons.Filled.Speed,
            title = "Spor Gösterge",
            subtitle = bestText,
            onClick = {
                onDismiss()
                onOpenDriveSection(DriveHubSection.SPORT)
            }
        ),
        AutoPreviewEntry(
            icon = Icons.Filled.Route,
            title = "Sürüş Günlüğü",
            subtitle = tripText,
            onClick = {
                onDismiss()
                onOpenDriveSection(DriveHubSection.JOURNAL)
            }
        ),
        AutoPreviewEntry(
            icon = Icons.Filled.LocalGasStation,
            title = "Yakıt & Masraf Özeti",
            subtitle = fuelText,
            onClick = {
                onDismiss()
                onOpenDriveSection(DriveHubSection.JOURNAL)
            }
        ),
        AutoPreviewEntry(
            icon = Icons.Filled.MusicNote,
            title = "Müzik & Hızlı Kumanda",
            subtitle = "Oynat / Duraklat / Sonraki",
            onClick = {
                onDismiss()
                onOpenMedia()
            }
        ),
        AutoPreviewEntry(
            icon = Icons.Filled.Tune,
            title = "Kokpit Ayarları & Tema",
            subtitle = "${preferences.backgroundTheme.displayName} • ${preferences.speedUnit.label} • Karartma: ${if (preferences.nightDimmerEnabled) "Açık" else "Kapalı"}",
            onClick = onDismiss
        )
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 760.dp)
                .heightIn(max = 520.dp)
                .testTag("android_auto_preview_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = palette.background,
            border = BorderStroke(1.5.dp, palette.accent.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DirectionsCar,
                                contentDescription = "Android Auto Önizleme",
                                tint = palette.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "${preferences.topHeaderText.ifBlank { "C.TEKBAŞ" }} • Tekbaş Oto",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Android Auto ekranındaki 6 canlı bölüm",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("android_auto_preview_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Kapat",
                            tint = palette.textPrimary
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                ) {
                    val useTwoColumns = maxWidth >= 500.dp
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (useTwoColumns) {
                            entries.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { entry ->
                                        AutoPreviewRow(
                                            entry = entry,
                                            accent = palette.accent,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            entries.forEach { entry ->
                                AutoPreviewRow(
                                    entry = entry,
                                    accent = palette.accent,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Herhangi bir bölüme dokunarak doğrudan tam ekran açabilirsiniz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun AutoPreviewRow(
    entry: AutoPreviewEntry,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { entry.onClick() },
        shape = RoundedCornerShape(14.dp),
        color = palette.elevated,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = entry.title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = entry.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
