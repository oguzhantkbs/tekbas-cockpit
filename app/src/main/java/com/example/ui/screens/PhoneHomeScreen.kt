package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DriveHubSection
import com.example.data.HeroImageFitMode
import com.example.data.MediaUiState
import com.example.data.TelemetryState
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.LocalCockpitPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Tailored portrait Home Screen (Launcher) layout optimized for tall FHD+ phones
 * such as Redmi 12 (6.79", 1080×2460, 20.5:9).
 */
@Composable
fun PhoneHomeScreen(
    topHeaderText: String,
    telemetry: TelemetryState,
    mediaState: MediaUiState,
    isVoiceListening: Boolean,
    isMuted: Boolean,
    nightDimmerEnabled: Boolean,
    heroImagePath: String?,
    heroImageFitMode: HeroImageFitMode,
    heroImageVersion: Long,
    musicGlowEnabled: Boolean,
    hasParkedLocation: Boolean,
    onSaveTopHeaderText: (String) -> Unit,
    onToggleMute: () -> Unit,
    onToggleNightDimmer: () -> Unit,
    onOpenImageOptions: () -> Unit,
    onOpenDriveHub: (DriveHubSection) -> Unit,
    onLaunchNavigation: () -> Unit,
    onLaunchDialer: () -> Unit,
    onVoiceTrigger: () -> Unit,
    onOpenMediaCenter: () -> Unit,
    onOpenAllApps: () -> Unit,
    pinnedAppsSection: @Composable (Modifier) -> Unit,
    driveHubRow: @Composable (Modifier) -> Unit,
    mediaCard: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val haptic = LocalHapticFeedback.current
    var showNameDialog by remember { mutableStateOf(false) }

    val customBitmap by produceState(
        initialValue = null as ImageBitmap?,
        key1 = heroImagePath,
        key2 = heroImageVersion
    ) {
        value = if (heroImagePath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(heroImagePath)
                    if (!file.exists()) return@runCatching null
                    BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Minimal Phone Top Control Strip (Brand Name + Wi-Fi + Dimmer + Mute)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showNameDialog = true }
                    .testTag("top_header_edit_box")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                    )
                    Text(
                        text = topHeaderText.ifBlank { "C.TEKBAŞ" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = ChakraPetchFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.surface.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (telemetry.isNetworkConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                            contentDescription = if (telemetry.isNetworkConnected) "Ağ Bağlı" else "Çevrimdışı",
                            tint = if (telemetry.isNetworkConnected) palette.accent else palette.textMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleNightDimmer()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (nightDimmerEnabled) palette.accentSecondary.copy(alpha = 0.22f)
                            else palette.surface.copy(alpha = 0.82f)
                        )
                        .testTag("phone_dimmer_button")
                ) {
                    Icon(
                        imageVector = if (nightDimmerEnabled) Icons.Filled.Brightness4 else Icons.Filled.BrightnessHigh,
                        contentDescription = "Gece Karartması",
                        tint = if (nightDimmerEnabled) palette.accentSecondary else palette.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleMute()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (isMuted) MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                            else palette.surface.copy(alpha = 0.82f)
                        )
                        .testTag("phone_mute_button")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Sesi Kapat / Aç",
                        tint = if (isMuted) MaterialTheme.colorScheme.error else palette.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // 2. Hero Clock, Date & Signature Photo Card
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color.Transparent,
            border = BorderStroke(
                width = if (musicGlowEnabled && mediaState.isPlaying) 2.dp else 1.2.dp,
                color = if (musicGlowEnabled && mediaState.isPlaying) palette.accent else palette.speedCardBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(RoundedCornerShape(28.dp))
                .clickable { onOpenImageOptions() }
                .testTag("center_hero_card")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.speedCardSurface,
                                palette.speedCardSurfaceEnd
                            )
                        )
                    )
            ) {
                val bmp = customBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Özel Kapak Görseli",
                        contentScale = if (heroImageFitMode == HeroImageFitMode.EMBLEM) {
                            ContentScale.Fit
                        } else {
                            ContentScale.Crop
                        },
                        alpha = if (heroImageFitMode == HeroImageFitMode.EMBLEM) 0.42f else 0.34f,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.vehicle_telemetry_car_1797536967223),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.24f,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    palette.speedCardSurfaceEnd.copy(alpha = 0.85f),
                                    palette.speedCardSurface.copy(alpha = 0.45f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = telemetry.currentTimeText,
                            style = TextStyle(
                                fontFamily = ChakraPetchFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 58.sp,
                                letterSpacing = 1.5.sp
                            ),
                            color = palette.textPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = telemetry.currentDateText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = palette.textSecondary,
                            maxLines = 1
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CENGİZ TEKBAŞ",
                            style = TextStyle(
                                fontFamily = ChakraPetchFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                letterSpacing = 2.4.sp
                            ),
                            color = palette.accent
                        )
                        IconButton(
                            onClick = onOpenImageOptions,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("hero_image_edit_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(palette.surface.copy(alpha = 0.78f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = "Kapak Görselini Değiştir",
                                    tint = palette.accent,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Sleek Search & Turkish Voice Command Bar
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.surface.copy(alpha = 0.92f),
            border = BorderStroke(
                width = if (isVoiceListening) 1.5.dp else 1.dp,
                color = if (isVoiceListening) palette.accent else palette.border
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(22.dp))
                .clickable { onOpenAllApps() }
                .testTag("phone_search_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Uygulama Ara",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = if (isVoiceListening) "Dinleniyor..." else "Uygulama ara veya sesli komut ver",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isVoiceListening) palette.accent else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onVoiceTrigger()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (isVoiceListening) palette.accent else palette.accent.copy(alpha = 0.16f)
                        )
                        .testTag("quick_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = "Sesli Komut",
                        tint = if (isVoiceListening) palette.onAccent else palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // 4. Four Thumb-Friendly Quick Action Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PhoneQuickActionTile(
                icon = Icons.Filled.Call,
                label = "Telefon",
                accent = palette.accent,
                onClick = onLaunchDialer,
                modifier = Modifier
                    .weight(1f)
                    .testTag("phone_quick_dialer")
            )
            PhoneQuickActionTile(
                icon = Icons.Filled.Navigation,
                label = "Harita",
                accent = palette.accentSecondary,
                onClick = onLaunchNavigation,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_nav_button")
            )
            PhoneQuickActionTile(
                icon = Icons.Filled.LibraryMusic,
                label = "Medya",
                accent = palette.accent,
                onClick = onOpenMediaCenter,
                modifier = Modifier
                    .weight(1f)
                    .testTag("phone_quick_media")
            )
            PhoneQuickActionTile(
                icon = Icons.Filled.LocationOn,
                label = "Park",
                accent = if (hasParkedLocation) palette.accent else palette.accentSecondary,
                onClick = { onOpenDriveHub(DriveHubSection.PARK) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("phone_quick_park")
            )
        }

        // 5. Reorderable 8-Slot Quick Apps Grid (2×4)
        pinnedAppsSection(
            Modifier
                .fillMaxWidth()
                .height(214.dp)
        )

        // 6. Compact Live Media Player Card
        mediaCard(Modifier.fillMaxWidth())

        // 7. Drive & Telemetry Shortcuts (Spor, Park, Günlük)
        driveHubRow(Modifier.fillMaxWidth())

        Spacer(modifier = Modifier.height(4.dp))
    }

    if (showNameDialog) {
        var draft by remember { mutableStateOf(topHeaderText) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            containerColor = palette.surface,
            title = {
                Text("Ana Ekran İsmi", color = palette.textPrimary)
            },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(24) },
                    label = { Text("Üst başlık") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = draft.trim().ifBlank { "C.TEKBAŞ" }
                        onSaveTopHeaderText(cleaned)
                        showNameDialog = false
                    }
                ) {
                    Text("Kaydet", color = palette.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) {
                    Text("İptal", color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun PhoneQuickActionTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    Surface(
        modifier = modifier
            .height(74.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        color = palette.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
