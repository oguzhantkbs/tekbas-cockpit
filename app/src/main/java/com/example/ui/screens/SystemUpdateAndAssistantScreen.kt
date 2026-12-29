package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.CrashGuard
import com.example.features.ExternalUsbFolder
import com.example.features.OtaUpdateAndDiagnosticsManager
import com.example.features.QuickDestinationAndParkingHelper
import com.example.integrations.McuHeadUnitBridge
import com.example.ui.CockpitViewModel
import com.example.ui.theme.LocalCockpitPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun TekbasSettingsThreeTabBar(
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    viewModel: CockpitViewModel
) {
    val palette = LocalCockpitPalette.current
    val accent = MaterialTheme.colorScheme.primary
    val otaState by viewModel.otaManager.state.collectAsStateWithLifecycle()
    val hasBadge = otaState.updateAvailable || viewModel.maintenanceStore.getDueAlerts().isNotEmpty()

    val tabs = listOf(
        "Genel & Görünüm",
        "Araç & Donanım (SWC / OBD)",
        "Güncelleme & Asistan"
    )

    Surface(
        modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(16.dp),
        color = palette.elevated,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabs.forEachIndexed { index, label ->
                val selected = selectedIndex == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) accent else Color.Transparent)
                        .clickable { onSelectIndex(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) palette.onAccent else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (index == 2 && hasBadge) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) palette.onAccent else Color(0xFFFFB300))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TekbasMediaStageWrapper(
    viewModel: CockpitViewModel,
    content: @Composable () -> Unit
) {
    val palette = LocalCockpitPalette.current
    val accent = MaterialTheme.colorScheme.primary
    val context = LocalContext.current
    val whisperActive by viewModel.whisperModeActive.collectAsStateWithLifecycle()
    var showUsbDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            color = palette.elevated,
            border = BorderStroke(1.dp, palette.border)
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.weight(1.15f).fillMaxHeight().clip(RoundedCornerShape(10.dp))
                        .clickable { showUsbDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("USB Müzik Klasörleri", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, maxLines = 1)
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(10.dp))
                        .clickable { viewModel.openHeadUnitFileManager() },
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Teyp Dosya Yöneticisi", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary, maxLines = 1)
                    }
                }

                Surface(
                    modifier = Modifier.weight(0.95f).fillMaxHeight().clip(RoundedCornerShape(10.dp))
                        .clickable { viewModel.toggleWhisperMode() },
                    shape = RoundedCornerShape(10.dp),
                    color = if (whisperActive) accent else Color.Transparent,
                    border = BorderStroke(1.dp, if (whisperActive) accent else palette.border)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.VolumeDown,
                            contentDescription = null,
                            tint = if (whisperActive) palette.onAccent else palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (whisperActive) "Sohbet Açık (Normale Dön)" else "Sohbet / Gişe Kıs",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (whisperActive) FontWeight.Bold else FontWeight.Medium,
                            color = if (whisperActive) palette.onAccent else palette.textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            content()
        }
    }

    if (showUsbDialog) {
        UsbFolderPickerDialog(
            viewModel = viewModel,
            onDismiss = { showUsbDialog = false }
        )
    }
}

@Composable
fun SystemUpdateAndAssistantScreen(viewModel: CockpitViewModel) {
    val palette = LocalCockpitPalette.current
    val accent = MaterialTheme.colorScheme.primary
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val otaState by viewModel.otaManager.state.collectAsStateWithLifecycle()
    var showServerConfig by remember { mutableStateOf(false) }
    var sourceInput by remember(otaState.updateSource) { mutableStateOf(otaState.updateSource) }
    var qrTitle by remember { mutableStateOf<String?>(null) }
    var qrContent by remember { mutableStateOf<String?>(null) }
    var showBtPicker by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }

    val maint = viewModel.maintenanceStore
    val nav = viewModel.quickNavHelper

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // SOL SÜTUN: SİSTEM GÜNCELLEME (OTA & USB) + OĞUL TEŞHİS & DONANIM KÖPRÜSÜ
        Surface(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            shape = RoundedCornerShape(20.dp),
            color = palette.elevated,
            border = BorderStroke(1.dp, palette.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Sistem Güncelleme",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Sürüm: ${otaState.currentVersionName} • Uzaktan & USB Destekli",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                    OutlinedButton(onClick = { showServerConfig = !showServerConfig }) {
                        Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (showServerConfig) "Gizle" else "Oğul Ayarı")
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = palette.background.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = otaState.statusMessage,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = palette.textPrimary
                        )
                        otaState.remoteVersionLabel?.let { ver ->
                            Text(
                                text = "Bulunan Paket: $ver",
                                style = MaterialTheme.typography.bodyMedium,
                                color = accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        otaState.releaseNotes?.takeIf { it.isNotBlank() }?.let { notes ->
                            Text(
                                text = notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (otaState.isDownloading) {
                            LinearProgressIndicator(
                                progress = { (otaState.downloadProgress / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                color = accent
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { viewModel.otaManager.checkForUpdates() },
                        enabled = !otaState.isChecking && !otaState.isDownloading,
                        modifier = Modifier.weight(1f).height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccent)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (otaState.isChecking) "Kontrol Ediliyor..." else "Güncellemeyi Kontrol Et",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (otaState.updateAvailable || !otaState.readyLocalApkPath.isNullOrBlank()) {
                        Button(
                            onClick = { viewModel.otaManager.downloadAndInstall() },
                            enabled = !otaState.isDownloading,
                            modifier = Modifier.weight(0.85f).height(54.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1E9E5A),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (otaState.readyLocalApkPath != null) "Şimdi Kur" else "İndir ve Kur",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (showServerConfig) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.background.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Uzaktan Güncelleme Kaynağı (GitHub 'kullanici/repo', version.json veya .apk linki)",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textSecondary
                            )
                            OutlinedTextField(
                                value = sourceInput,
                                onValueChange = { sourceInput = it },
                                placeholder = { Text("Örn: tekbas/cockpit-pro veya https://.../version.json") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.otaManager.saveUpdateSource(sourceInput) },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Kaynağı Kaydet")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val report = viewModel.otaManager.buildDiagnosticPayload()
                                        clipboard.setText(AnnotatedString(report))
                                        qrTitle = "Cihaz & Hata Teşhis QR Raporu"
                                        qrContent = report
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Teşhis QR Göster")
                                }
                                OutlinedButton(
                                    onClick = {
                                        CrashGuard.clearCrash(context)
                                        viewModel.showGestureFeedback("Hata günlüğü temizlendi")
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Log Temizle")
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Teyp Donanım Köprüleri",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showBtPicker = true },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Bluetooth, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("BT Telefon Seç", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { viewModel.openHeadUnitFileManager() },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Dosya Yöneticisi", maxLines = 1)
                    }
                }
            }
        }

        // SAĞ SÜTUN: TEK DOKUNUŞ ROTALAR (EVE GİT & OTO PARK QR) + BAKIM HATIRLATICI
        Surface(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            shape = RoundedCornerShape(20.dp),
            color = palette.elevated,
            border = BorderStroke(1.dp, palette.border)
        ) {
            key(refreshTick) {
                val alerts = maint.getDueAlerts()
                val homeSaved = nav.hasSavedDestination(QuickDestinationAndParkingHelper.SLOT_HOME)
                val secondSaved = nav.hasSavedDestination(QuickDestinationAndParkingHelper.SLOT_SECOND)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Hızlı Rota & Otomatik Park",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (homeSaved) viewModel.startQuickHomeNavigation()
                                else if (nav.saveCurrentGpsAsDestination(QuickDestinationAndParkingHelper.SLOT_HOME)) {
                                    refreshTick++
                                    viewModel.showGestureFeedback("Mevcut konum EV olarak kaydedildi")
                                } else viewModel.showGestureFeedback("GPS konumu bekleniyor")
                            },
                            modifier = Modifier.weight(1f).height(54.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccent)
                        ) {
                            Icon(Icons.Default.Home, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (homeSaved) "Eve Git" else "Burayı Ev Kaydet", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                if (nav.saveCurrentGpsAsDestination(QuickDestinationAndParkingHelper.SLOT_HOME)) {
                                    refreshTick++
                                    viewModel.showGestureFeedback("Ev konumu güncellendi")
                                } else viewModel.showGestureFeedback("GPS sinyali alınamadı")
                            },
                            modifier = Modifier.height(54.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Ev Güncelle")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (secondSaved) {
                                    if (!nav.startQuickNavigation(QuickDestinationAndParkingHelper.SLOT_SECOND)) {
                                        viewModel.showGestureFeedback("Harita uygulaması bulunamadı")
                                    }
                                } else if (nav.saveCurrentGpsAsDestination(QuickDestinationAndParkingHelper.SLOT_SECOND)) {
                                    refreshTick++
                                    viewModel.showGestureFeedback("2. Hızlı Nokta kaydedildi")
                                } else viewModel.showGestureFeedback("GPS konumu bekleniyor")
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Navigation, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (secondSaved) "2. Noktaya Git" else "2. Nokta Kaydet")
                        }

                        OutlinedButton(
                            onClick = {
                                nav.saveCurrentAsParkedNow()
                                refreshTick++
                                val url = nav.getLastParkedShareUrl()
                                if (url != null) {
                                    qrTitle = "Son Park Yeri & Yol Yardım Konumu"
                                    qrContent = url
                                } else {
                                    viewModel.showGestureFeedback("Henüz geçerli GPS konumu yok")
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Park & Konum QR")
                        }
                    }

                    Text(
                        text = "Son Park: ${nav.getLastParkedSummary()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )

                    // ARAÇ BAKIM, MUAYENE VE SİGORTA KARTI
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.background.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Bakım • Muayene • Sigorta",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Sayaç: ${maint.totalOdometerKm.toInt()} km",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = accent
                                )
                            }

                            if (alerts.isNotEmpty()) {
                                Text(
                                    text = alerts.joinToString(" • "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFB300)
                                )
                            } else {
                                val oilTxt = if (maint.nextOilChangeKm > 0f) "${(maint.nextOilChangeKm - maint.totalOdometerKm).toInt()} km kaldı" else "Ayarlanmadı"
                                val inspTxt = formatDateOrEmpty(maint.inspectionDateMillis)
                                val insTxt = formatDateOrEmpty(maint.insuranceDateMillis)
                                Text(
                                    text = "Yağ: $oilTxt  |  Muayene: $inspTxt  |  Sigorta: $insTxt",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        maint.nextOilChangeKm = maint.totalOdometerKm + 10_000f
                                        refreshTick++
                                        viewModel.showGestureFeedback("Yağ bakımı +10.000 km olarak kuruldu")
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) { Text("+10B Yağ", maxLines = 1) }

                                OutlinedButton(
                                    onClick = {
                                        val base = maint.inspectionDateMillis.takeIf { it > System.currentTimeMillis() } ?: System.currentTimeMillis()
                                        maint.inspectionDateMillis = base + TimeUnit.DAYS.toMillis(365)
                                        refreshTick++
                                        viewModel.showGestureFeedback("Muayene tarihi +1 yıl eklendi")
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) { Text("+1Y Muayene", maxLines = 1) }

                                OutlinedButton(
                                    onClick = {
                                        val base = maint.insuranceDateMillis.takeIf { it > System.currentTimeMillis() } ?: System.currentTimeMillis()
                                        maint.insuranceDateMillis = base + TimeUnit.DAYS.toMillis(365)
                                        refreshTick++
                                        viewModel.showGestureFeedback("Sigorta tarihi +1 yıl eklendi")
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) { Text("+1Y Sigorta", maxLines = 1) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (qrContent != null) {
        QrDiagnosticDialog(
            title = qrTitle ?: "QR Kod",
            payload = qrContent!!,
            onDismiss = { qrContent = null }
        )
    }

    if (showBtPicker) {
        BluetoothAppSelectorDialog(
            onDismiss = { showBtPicker = false },
            onSelected = { pkg, label ->
                McuHeadUnitBridge.saveBluetoothPackage(context, pkg)
                showBtPicker = false
                viewModel.showGestureFeedback("Telefon tuşu '$label' uygulamasına bağlandı")
            }
        )
    }
}

private fun formatDateOrEmpty(ms: Long): String {
    if (ms <= 0L) return "Yok"
    return SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(ms))
}

@Composable
private fun kotlin.Any?.letKeyDummy() {}

@Composable
private fun key(tick: Int, content: @Composable () -> Unit) {
    androidx.compose.runtime.key(tick) { content() }
}

@Composable
private fun QrDiagnosticDialog(
    title: String,
    payload: String,
    onDismiss: () -> Unit
) {
    val palette = LocalCockpitPalette.current
    val qrBitmap = remember(payload) {
        OtaUpdateAndDiagnosticsManager.generateQrBitmap(payload, 420)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.elevated,
            border = BorderStroke(1.dp, palette.border)
        ) {
            Column(
                modifier = Modifier.padding(20.dp).width(460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Kapat",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(24.dp).clickable { onDismiss() }
                    )
                }

                if (qrBitmap != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        modifier = Modifier.size(230.dp)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "QR",
                            modifier = Modifier.fillMaxSize().padding(10.dp)
                        )
                    }
                }

                Text(
                    text = payload,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 7,
                    overflow = TextOverflow.Ellipsis
                )

                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Kapat")
                }
            }
        }
    }
}

@Composable
private fun BluetoothAppSelectorDialog(
    onDismiss: () -> Unit,
    onSelected: (String?, String) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalCockpitPalette.current
    val candidates = remember { McuHeadUnitBridge.findBluetoothCandidates(context) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.elevated,
            border = BorderStroke(1.dp, palette.border)
        ) {
            Column(
                modifier = Modifier.padding(18.dp).width(440.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Araç Bluetooth Telefon Uygulamasını Seçin",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                LazyColumn(
                    modifier = Modifier.height(240.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .clickable { onSelected(null, "Otomatik MCU Algılama") },
                            shape = RoundedCornerShape(12.dp),
                            color = palette.background.copy(alpha = 0.5f)
                        ) {
                            Text(
                                text = "Otomatik Algıla (Önerilen)",
                                modifier = Modifier.padding(14.dp),
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    items(candidates) { (pkg, label) ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .clickable { onSelected(pkg, label) },
                            shape = RoundedCornerShape(12.dp),
                            color = palette.background.copy(alpha = 0.5f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(label, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text(pkg, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            }
                        }
                    }
                }
                OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Vazgeç")
                }
            }
        }
    }
}

@Composable
private fun UsbFolderPickerDialog(
    viewModel: CockpitViewModel,
    onDismiss: () -> Unit
) {
    val palette = LocalCockpitPalette.current
    val accent = MaterialTheme.colorScheme.primary
    val scope = rememberCoroutineScope()
    var isScanning by remember { mutableStateOf(true) }
    var folders by remember { mutableStateOf<List<ExternalUsbFolder>>(emptyList()) }

    LaunchedEffect(Unit) {
        folders = withContext(Dispatchers.IO) {
            viewModel.usbFolderManager.scanAllAudioFolders()
        }
        isScanning = false
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.elevated,
            border = BorderStroke(1.dp, palette.border)
        ) {
            Column(
                modifier = Modifier.padding(18.dp).width(540.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "USB & Harici Müzik Klasörleri",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Kapat",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(26.dp).clickable { onDismiss() }
                    )
                }

                if (isScanning) {
                    Text("Takılı USB bellekler ve müzik klasörleri taranıyor...", color = palette.textSecondary)
                } else if (folders.isEmpty()) {
                    Text(
                        text = "USB bellekte ses klasörü bulunamadı (.mp3 / .flac / .m4a). İsterseniz Teyp Dosya Yöneticisi ile açabilirsiniz.",
                        color = palette.textSecondary
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(270.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(folders) { folder ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = palette.background.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text(
                                            text = "${folder.name} (${folder.tracks.size} Parça)",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = folder.path,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.importUsbFolderToPlayer(folder)
                                            onDismiss()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccent)
                                    ) {
                                        Text("Listeye Bağla", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.openHeadUnitFileManager()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Teyp Dosya Yöneticisini Aç")
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                isScanning = true
                                folders = withContext(Dispatchers.IO) {
                                    viewModel.usbFolderManager.scanAllAudioFolders()
                                }
                                isScanning = false
                            }
                        },
                        modifier = Modifier.weight(0.7f)
                    ) {
                        Text("Yeniden Tara")
                    }
                }
            }
        }
    }
}