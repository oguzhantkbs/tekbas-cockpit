package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.location.Location
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.view.MotionEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.NavigationHudState
import com.example.data.ParkedLocation
import com.example.data.TelemetryState
import com.example.ui.theme.LocalCockpitPalette
import kotlinx.coroutines.delay
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import java.io.File
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@SuppressLint("ClickableViewAccessibility")
@Composable
fun EmbeddedAutomotiveMapCard(
    telemetry: TelemetryState,
    navigationHud: NavigationHudState,
    hasParkedLocation: Boolean,
    parkedLocation: ParkedLocation? = null,
    isYoutubePlayingInBg: Boolean = false,
    showSetupBanner: Boolean = false,
    onRequestSetupPermissions: () -> Unit = {},
    onDismissSetupBanner: () -> Unit = {},
    onReturnToYoutube: () -> Unit = {},
    onPauseBackgroundYoutube: () -> Unit = {},
    onLaunchNavigation: () -> Unit,
    onLaunchNearbyFuel: () -> Unit,
    onSaveParkingLocation: () -> Unit,
    onOpenParkedDirections: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalCockpitPalette.current
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    val vehicleOverlay = remember { VehicleChevronOverlay() }
    var isFollowingGps by remember { mutableStateOf(true) }
    var manualZoom by remember { mutableDoubleStateOf(15.8) }
    var showToolsMenu by remember { mutableStateOf(false) }
    var manualRadarToggle by remember { mutableStateOf<Boolean?>(null) }
    var hasInternet by remember { mutableStateOf(checkInternetActive(context)) }

    LaunchedEffect(Unit) {
        while (true) {
            hasInternet = checkInternetActive(context)
            delay(6000L)
        }
    }

    val isRadarActive = manualRadarToggle ?: (!hasInternet)
    val hasValidGps = telemetry.latitude != null && telemetry.longitude != null
    val activeLat = telemetry.latitude ?: 39.0
    val activeLng = telemetry.longitude ?: 35.0

    val nightMapFilter = remember {
        ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    -0.78f, -0.08f, -0.04f, 0f, 228f,
                    -0.06f, -0.78f, -0.04f, 0f, 234f,
                    -0.08f, -0.08f, -0.70f, 0f, 244f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    val targetZoom = when {
        !isFollowingGps -> manualZoom
        !hasValidGps -> 6.2
        telemetry.speedKmh >= 90f -> 14.3
        telemetry.speedKmh >= 45f -> 15.4
        else -> 16.5
    }

    LaunchedEffect(activeLat, activeLng, telemetry.bearingDegrees, isFollowingGps, targetZoom, palette.isLight, palette.accent) {
        val mv = mapViewRef ?: return@LaunchedEffect
        val pt = GeoPoint(activeLat, activeLng)
        vehicleOverlay.position = pt
        vehicleOverlay.bearingDegrees = telemetry.bearingDegrees
        vehicleOverlay.hasGpsFix = hasValidGps
        vehicleOverlay.accentArgb = palette.accent.toArgb()
        mv.overlayManager.tilesOverlay.setColorFilter(if (palette.isLight) null else nightMapFilter)

        if (isFollowingGps) {
            if (kotlin.math.abs(mv.zoomLevelDouble - targetZoom) > 0.25) {
                mv.controller.setZoom(targetZoom)
            }
            mv.controller.animateTo(pt)
        }
        mv.invalidate()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                mapViewRef?.onPause()
                mapViewRef?.onDetach()
            }
            mapViewRef = null
        }
    }

    Surface(
        modifier = modifier.testTag("google_maps_bridge_card"),
        shape = RoundedCornerShape(18.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Box(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp))) {
            AndroidView(
                factory = { ctx ->
                    val baseDir = File(ctx.cacheDir, "osmdroid").apply { mkdirs() }
                    val tileDir = File(baseDir, "tiles").apply { mkdirs() }
                    Configuration.getInstance().apply {
                        userAgentValue = "${ctx.packageName}/2.1"
                        osmdroidBasePath = baseDir
                        osmdroidTileCache = tileDir
                    }
                    MapView(ctx).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                        isTilesScaledToDpi = true
                        controller.setZoom(if (hasValidGps) 16.0 else 6.2)
                        controller.setCenter(GeoPoint(activeLat, activeLng))
                        overlayManager.tilesOverlay.setColorFilter(if (palette.isLight) null else nightMapFilter)
                        overlays.add(vehicleOverlay)

                        var downX = 0f
                        var downY = 0f
                        setOnTouchListener { _, ev ->
                            when (ev.actionMasked) {
                                MotionEvent.ACTION_DOWN -> {
                                    downX = ev.x
                                    downY = ev.y
                                    if (showToolsMenu) showToolsMenu = false
                                }
                                MotionEvent.ACTION_MOVE -> {
                                    if (hypot(ev.x - downX, ev.y - downY) > 24f) {
                                        isFollowingGps = false
                                        manualZoom = zoomLevelDouble
                                    }
                                }
                            }
                            false
                        }
                        onResume()
                        mapViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Cevrimdisi Vektor Surus & Pusula Radari (Internet yokken ciğ gri karolar yerine otomatik acilir)
            if (isRadarActive) {
                OfflineVectorRadarOverlay(
                    telemetry = telemetry,
                    parkedLocation = parkedLocation,
                    isOfflineAuto = !hasInternet,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { if (showToolsMenu) showToolsMenu = false }
                )
            }

            // UST KATMAN: Canli Google Maps Donus HUD'u veya Durum + Dynamic Island Kapsulleri
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (navigationHud.isActive) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surface.copy(alpha = 0.95f),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(palette.accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${navigationHud.distanceText} • ${navigationHud.instructionText}".trim(' ', '•'),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = navigationHud.etaText.ifBlank { "Google Maps Yönlendirmesi" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = onLaunchNavigation,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                                    modifier = Modifier.height(40.dp).testTag("quick_nav_button")
                                ) {
                                    Text("Tam Harita")
                                }
                            }
                            LinearProgressIndicator(
                                progress = { navigationHud.progressFraction.coerceIn(0.05f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                color = palette.accent,
                                trackColor = palette.elevated
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.surface.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (hasValidGps) Color(0xFF22C55E) else Color(0xFFF59E0B))
                                )
                                Text(
                                    text = when {
                                        isRadarActive && !hasInternet -> "ÇEVRİMDIŞI RADAR • ${telemetry.compassLabel}"
                                        isRadarActive -> "SÜRÜŞ RADARI • ${telemetry.compassLabel}"
                                        hasValidGps -> "CANLI HARİTA • ${telemetry.compassLabel}"
                                        else -> "GPS BEKLENİYOR"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                            }
                        }

                        // Arka planda YouTube ses calarken beliren Dynamic Island Medya Kapsulu
                        if (isYoutubePlayingInBg) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0xFF0B0F17).copy(alpha = 0.95f),
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.SmartDisplay, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Yolcu Medya",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier.clickable { onReturnToYoutube() }
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = palette.accent.copy(alpha = 0.22f),
                                        modifier = Modifier.size(28.dp).clip(CircleShape).clickable { onPauseBackgroundYoutube() }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Filled.Pause, contentDescription = "Duraklat", tint = Color.White, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.accent,
                                        modifier = Modifier.height(28.dp).clip(RoundedCornerShape(12.dp)).clickable { onReturnToYoutube() }
                                    ) {
                                        Box(modifier = Modifier.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                                            Text("Ekran", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Tek Noktadan Apple Tarzi Ilk Kurulum Kapsulu (Izinler verildiginde bir daha asla gorunmez)
                if (showSetupBanner) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.surface.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Kokpit Hazırlığı",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "GPS hız kadranı ve otomatik USB müzik arşivi için izinleri tek dokunuşla tamamlayın.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 2
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Button(
                                    onClick = onRequestSetupPermissions,
                                    shape = RoundedCornerShape(9.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Text("Tamamla", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                }
                                IconButton(onClick = onDismissSetupBanner, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Filled.Close, contentDescription = "Gizle", tint = palette.textMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            // SAG KENAR: Radar/Harita Gecisi + Yakinlastirma + Merkezleme
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isRadarActive) palette.accent else palette.surface.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, if (isRadarActive) palette.accent else palette.border),
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            manualRadarToggle = !isRadarActive
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (isRadarActive) Icons.Filled.Map else Icons.Filled.Explore,
                            contentDescription = "Radar / Harita Görünümü",
                            tint = if (isRadarActive) Color.White else palette.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (!isRadarActive) {
                    if (!isFollowingGps) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.accent,
                            modifier = Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    isFollowingGps = true
                                    mapViewRef?.controller?.animateTo(GeoPoint(activeLat, activeLng))
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Filled.MyLocation, contentDescription = "Merkezle", tint = Color.White, modifier = Modifier.size(17.dp))
                                Text("Merkezle", color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.surface.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Column {
                            IconButton(
                                onClick = {
                                    val mv = mapViewRef ?: return@IconButton
                                    isFollowingGps = false
                                    manualZoom = (mv.zoomLevelDouble + 1.0).coerceAtMost(19.0)
                                    mv.controller.setZoom(manualZoom)
                                },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Yakınlaştır", tint = palette.textPrimary)
                            }
                            Box(modifier = Modifier.width(42.dp).height(1.dp).background(palette.border))
                            IconButton(
                                onClick = {
                                    val mv = mapViewRef ?: return@IconButton
                                    isFollowingGps = false
                                    manualZoom = (mv.zoomLevelDouble - 1.0).coerceAtLeast(4.0)
                                    mv.controller.setZoom(manualZoom)
                                },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Uzaklaştır", tint = palette.textPrimary)
                            }
                        }
                    }
                }
            }

            // SOL ALT ACILIR KONUM & PARK CAM MENUSU (5 sıkışık butonu tek zarif menüde toplar)
            AnimatedVisibility(
                visible = showToolsMenu,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = 64.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surface.copy(alpha = 0.97f),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.widthIn(min = 210.dp, max = 250.dp)
                ) {
                    Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        PopoverMenuRow("Park Yeri Kaydet", Icons.Filled.LocationOn) {
                            showToolsMenu = false
                            onSaveParkingLocation()
                        }
                        if (hasParkedLocation) {
                            PopoverMenuRow("Aracıma Yürü", Icons.Filled.MyLocation) {
                                showToolsMenu = false
                                onOpenParkedDirections()
                            }
                        }
                        PopoverMenuRow("Yakın Benzinlik", Icons.Filled.LocalGasStation) {
                            showToolsMenu = false
                            onLaunchNearbyFuel()
                        }
                        if (!navigationHud.isNotificationAccessGranted) {
                            PopoverMenuRow("Harita Dönüş Köprüsü İzni", Icons.Filled.Map) {
                                showToolsMenu = false
                                onOpenNotificationAccess()
                            }
                        }
                    }
                }
            }

            // ALT BAR: Yalnizca 2 Ferah ve Net Kontrol ("Konum & Park" + "Rota Baslat")
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (showToolsMenu) palette.accent else palette.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, if (showToolsMenu) palette.accent else palette.border),
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showToolsMenu = !showToolsMenu }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = if (showToolsMenu) Color.White else palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (hasParkedLocation) "Park & Yakıt • Kayıtlı" else "Park & Yakıt",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                            color = if (showToolsMenu) Color.White else palette.textPrimary
                        )
                    }
                }

                if (!navigationHud.isActive) {
                    Button(
                        onClick = onLaunchNavigation,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                        modifier = Modifier.height(44.dp).testTag("quick_nav_button")
                    ) {
                        Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rota Başlat", maxLines = 1, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    }
}

@Composable
private fun PopoverMenuRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    val palette = LocalCockpitPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OfflineVectorRadarOverlay(
    telemetry: TelemetryState,
    parkedLocation: ParkedLocation?,
    isOfflineAuto: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val bgColor = if (palette.isLight) Color(0xFFDCE3EE) else Color(0xFF0B1018)
    val ringColor = palette.accent.copy(alpha = if (palette.isLight) 0.24f else 0.20f)

    val parkedDistanceText = remember(telemetry.latitude, telemetry.longitude, parkedLocation) {
        val lat = telemetry.latitude
        val lng = telemetry.longitude
        if (lat != null && lng != null && parkedLocation != null) {
            val res = FloatArray(1)
            Location.distanceBetween(lat, lng, parkedLocation.latitude, parkedLocation.longitude, res)
            val m = res[0]
            if (m >= 1000f) String.format(Locale.US, "Park: %.1f km", m / 1000f) else "Park: ${m.roundToInt()} m"
        } else null
    }

    Box(modifier = modifier.background(bgColor), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxR = (minOf(size.width, size.height) * 0.36f).coerceAtLeast(48f)

            for (step in 1..3) {
                val r = maxR * (step / 3f)
                drawCircle(color = ringColor, radius = r, center = Offset(cx, cy), style = Stroke(width = 1.4.dp.toPx()))
            }

            // 12 yon kademesi
            for (i in 0 until 12) {
                val rad = Math.toRadians((i * 30.0) - telemetry.bearingDegrees.toDouble())
                val inner = maxR * 0.88f
                val p1 = Offset(cx + (inner * cos(rad)).toFloat(), cy + (inner * sin(rad)).toFloat())
                val p2 = Offset(cx + (maxR * cos(rad)).toFloat(), cy + (maxR * sin(rad)).toFloat())
                drawLine(
                    color = if (i % 3 == 0) palette.accent else ringColor,
                    start = p1,
                    end = p2,
                    strokeWidth = if (i % 3 == 0) 2.5.dp.toPx() else 1.2.dp.toPx()
                )
            }

            // Merkez arac vektor oku
            rotate(degrees = 0f, pivot = Offset(cx, cy)) {
                val s = 16.dp.toPx()
                val path = Path().apply {
                    moveTo(cx, cy - s * 1.2f)
                    lineTo(cx + s * 0.85f, cy + s)
                    lineTo(cx, cy + s * 0.45f)
                    lineTo(cx - s * 0.85f, cy + s)
                    close()
                }
                drawPath(path, color = palette.accent)
            }
        }

        Column(
            modifier = Modifier.align(Alignment.Center).padding(top = 136.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "${telemetry.compassLabel} • ${telemetry.bearingDegrees.roundToInt()}°",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                color = palette.textPrimary
            )
            val coordLine = if (telemetry.latitude != null && telemetry.longitude != null) {
                String.format(Locale.US, "%.4f° K, %.4f° D", telemetry.latitude, telemetry.longitude) +
                    (parkedDistanceText?.let { " • $it" } ?: "")
            } else if (isOfflineAuto) {
                "İnternet bağlantısı bekleniyor • GPS pusula aktif"
            } else {
                "Vektör Sürüş Radarı"
            }
            Text(
                text = coordLine,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )
        }
    }
}

private fun checkInternetActive(context: Context): Boolean = runCatching {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return@runCatching false
    val net = cm.activeNetwork ?: return@runCatching false
    val caps = cm.getNetworkCapabilities(net) ?: return@runCatching false
    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}.getOrDefault(false)

private class VehicleChevronOverlay : Overlay() {
    var position: GeoPoint = GeoPoint(39.0, 35.0)
    var bearingDegrees: Float = 0f
    var accentArgb: Int = android.graphics.Color.rgb(0, 180, 255)
    var hasGpsFix: Boolean = false

    private val screenPt = android.graphics.Point()
    private val haloPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
    }
    private val arrowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.FILL
    }
    private val arrowBorderPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        color = android.graphics.Color.WHITE
        strokeJoin = android.graphics.Paint.Join.ROUND
    }
    private val arrowPath = android.graphics.Path()

    override fun draw(canvas: android.graphics.Canvas?, mapView: MapView?, shadow: Boolean) {
        if (shadow || canvas == null || mapView == null) return
        mapView.projection.toPixels(position, screenPt)
        val cx = screenPt.x.toFloat()
        val cy = screenPt.y.toFloat()
        val density = mapView.resources.displayMetrics.density

        haloPaint.color = accentArgb
        haloPaint.alpha = if (hasGpsFix) 50 else 25
        canvas.drawCircle(cx, cy, 26f * density, haloPaint)

        ringPaint.color = accentArgb
        ringPaint.alpha = if (hasGpsFix) 155 else 85
        ringPaint.strokeWidth = 1.6f * density
        canvas.drawCircle(cx, cy, 26f * density, ringPaint)

        canvas.save()
        canvas.rotate(bearingDegrees, cx, cy)
        val r = 12.5f * density
        arrowPath.reset()
        arrowPath.moveTo(cx, cy - r * 1.18f)
        arrowPath.lineTo(cx + r * 0.84f, cy + r * 0.96f)
        arrowPath.lineTo(cx, cy + r * 0.44f)
        arrowPath.lineTo(cx - r * 0.84f, cy + r * 0.96f)
        arrowPath.close()

        arrowPaint.color = accentArgb
        canvas.drawPath(arrowPath, arrowPaint)
        arrowBorderPaint.strokeWidth = 2f * density
        canvas.drawPath(arrowPath, arrowBorderPaint)
        canvas.restore()
    }
}