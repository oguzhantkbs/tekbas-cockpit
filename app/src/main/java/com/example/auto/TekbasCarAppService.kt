package com.example.auto

import android.Manifest
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.location.LocationManager
import android.media.AudioManager
import android.net.Uri
import android.view.KeyEvent
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.data.CockpitBackgroundTheme
import com.example.data.CockpitPreferences
import com.example.data.CockpitPreferencesRepository
import com.example.data.ParkedLocation
import com.example.data.SpeedUnit
import com.example.data.SportSensorMonitor
import com.example.data.SportTelemetryState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

class TekbasCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        return if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(applicationContext)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }
    }

    override fun onCreateSession(): Session = TekbasCarSession()
}

private class TekbasCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen = TekbasAutoHomeScreen(carContext)
}

private class TekbasAutoHomeScreen(carContext: CarContext) : Screen(carContext) {

    private val repo = CockpitPreferencesRepository(carContext.applicationContext)
    private var prefs: CockpitPreferences = CockpitPreferences()
    private var scope: CoroutineScope? = null

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { s ->
                    s.launch {
                        repo.preferencesFlow.collect { latest ->
                            prefs = latest
                            invalidate()
                        }
                    }
                }
            }

            override fun onDestroy(owner: LifecycleOwner) {
                scope?.cancel()
                scope = null
            }
        })
    }

    override fun onGetTemplate(): Template {
        val parkedSummary = prefs.parkedLocation?.let { p ->
            val mins = ((System.currentTimeMillis() - p.savedAtMs) / 60_000L).coerceAtLeast(0L)
            if (mins < 60L) "Kayıtlı • $mins dk önce" else "Kayıtlı • ${mins / 60L}sa ${mins % 60L}dk"
        } ?: "Henüz kayıtlı değil"

        val bestText = prefs.bestZeroToHundredMs?.let {
            "En iyi 0–100: ${String.format(Locale.US, "%.2f", it / 1000f)} sn"
        } ?: "G-kuvveti, eğim ve 0–100 ölçümü"

        val tripCount = prefs.tripLogs.size
        val fuelCount = prefs.fuelLogs.size
        val audio = carContext.getSystemService(AudioManager::class.java)
        val vol = audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
        val maxVol = (audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)

        val listBuilder = ItemList.Builder()
            .addItem(
                Row.Builder()
                    .setTitle("Park Yeri & Arabamı Bul")
                    .addText(parkedSummary)
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(TekbasAutoParkScreen(carContext))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Spor Gösterge")
                    .addText(bestText)
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(TekbasAutoSportScreen(carContext))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Sürüş Günlüğü")
                    .addText(if (tripCount > 0) "$tripCount kayıtlı sürüş" else "Kayıtlı sürüş yok")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(TekbasAutoTripsScreen(carContext))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Yakıt & Masraf Özeti")
                    .addText(if (fuelCount > 0) "$fuelCount yakıt kaydı" else "Henüz yakıt kaydı yok")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(TekbasAutoFuelScreen(carContext))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Müzik & Hızlı Kumanda")
                    .addText("Ses: $vol / $maxVol • Oynat / Sonraki")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(TekbasAutoMediaScreen(carContext))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Kokpit Ayarları & Tema")
                    .addText("${prefs.backgroundTheme.displayName} • ${prefs.speedUnit.label}")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(TekbasAutoSettingsScreen(carContext))
                    }
                    .build()
            )

        return ListTemplate.Builder()
            .setSingleList(listBuilder.build())
            .setTitle("${prefs.topHeaderText.ifBlank { "C.TEKBAŞ" }} • Tekbaş Oto")
            .setHeaderAction(Action.APP_ICON)
            .build()
    }
}

private class TekbasAutoParkScreen(carContext: CarContext) : Screen(carContext) {

    private val repo = CockpitPreferencesRepository(carContext.applicationContext)
    private var parked: ParkedLocation? = null
    private var scope: CoroutineScope? = null

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { s ->
                    s.launch {
                        repo.preferencesFlow.collect { latest ->
                            parked = latest.parkedLocation
                            invalidate()
                        }
                    }
                }
            }

            override fun onDestroy(owner: LifecycleOwner) {
                scope?.cancel()
                scope = null
            }
        })
    }

    override fun onGetTemplate(): Template {
        val current = parked
        val paneBuilder = Pane.Builder()

        if (current != null) {
            val mins = ((System.currentTimeMillis() - current.savedAtMs) / 60_000L).coerceAtLeast(0L)
            val elapsed = if (mins < 60L) "$mins dakikadır park halinde" else "${mins / 60L} sa ${mins % 60L} dk"
            paneBuilder.addRow(
                Row.Builder()
                    .setTitle("Araç Park Konumu Kayıtlı")
                    .addText(elapsed)
                    .addText(String.format(Locale.US, "%.5f, %.5f", current.latitude, current.longitude))
                    .build()
            )
            paneBuilder.addAction(
                Action.Builder()
                    .setTitle("Arabamı Bul")
                    .setBackgroundColor(CarColor.GREEN)
                    .setOnClickListener { openDirections(current) }
                    .build()
            )
            paneBuilder.addAction(
                Action.Builder()
                    .setTitle("Güncelle")
                    .setOnClickListener { saveParkingSpot() }
                    .build()
            )
        } else {
            paneBuilder.addRow(
                Row.Builder()
                    .setTitle("Park Yeri Kayıtlı Değil")
                    .addText("Konumu kaydetmek için aşağıdaki düğmeye dokunun.")
                    .build()
            )
            paneBuilder.addAction(
                Action.Builder()
                    .setTitle("Park Kaydet")
                    .setBackgroundColor(CarColor.BLUE)
                    .setOnClickListener { saveParkingSpot() }
                    .build()
            )
        }

        return PaneTemplate.Builder(paneBuilder.build())
            .setTitle("Park Yeri & Arabamı Bul")
            .setHeaderAction(Action.BACK)
            .build()
    }

    private fun saveParkingSpot() {
        val fine = ContextCompat.checkSelfPermission(
            carContext, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            carContext, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            CarToast.makeText(carContext, "Telefonda konum izni verin", CarToast.LENGTH_LONG).show()
            return
        }
        val lm = carContext.getSystemService(LocationManager::class.java)
        val loc = runCatching {
            val gps = lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val net = lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            listOfNotNull(gps, net).maxByOrNull { it.time }
        }.getOrNull()
        if (loc == null) {
            CarToast.makeText(carContext, "GPS konumu henüz alınamadı", CarToast.LENGTH_LONG).show()
            return
        }
        val saved = ParkedLocation(loc.latitude, loc.longitude, System.currentTimeMillis())
        scope?.launch {
            repo.setParkedLocation(saved)
            CarToast.makeText(carContext, "Park yeri kaydedildi", CarToast.LENGTH_SHORT).show()
        }
    }

    private fun openDirections(spot: ParkedLocation) {
        val geoUri = Uri.parse("geo:${spot.latitude},${spot.longitude}?q=${spot.latitude},${spot.longitude}(Aracım)")
        val intent = Intent(CarContext.ACTION_NAVIGATE, geoUri)
        val started = runCatching { carContext.startCarApp(intent) }.isSuccess
        if (!started) {
            CarToast.makeText(carContext, "Araç navigasyonu açılamadı", CarToast.LENGTH_LONG).show()
        }
    }
}

private class TekbasAutoSportScreen(carContext: CarContext) : Screen(carContext) {

    private val repo = CockpitPreferencesRepository(carContext.applicationContext)
    private var sensorMonitor: SportSensorMonitor? = null
    private var sport = SportTelemetryState()
    private var bestMs: Long? = null
    private var scope: CoroutineScope? = null

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                val monitor = SportSensorMonitor(carContext.applicationContext)
                sensorMonitor = monitor
                monitor.start()
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { s ->
                    s.launch {
                        bestMs = runCatching { repo.preferencesFlow.first().bestZeroToHundredMs }.getOrNull()
                        invalidate()
                    }
                    s.launch {
                        monitor.state.collect { latest -> sport = latest }
                    }
                    s.launch {
                        while (true) {
                            delay(500L)
                            invalidate()
                        }
                    }
                }
            }

            override fun onDestroy(owner: LifecycleOwner) {
                sensorMonitor?.stop()
                sensorMonitor = null
                scope?.cancel()
                scope = null
            }
        })
    }

    override fun onGetTemplate(): Template {
        val bestLabel = bestMs?.let {
            "${String.format(Locale.US, "%.2f", it / 1000f)} sn"
        } ?: "Kayıt yok"

        val pane = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle("G-Kuvveti")
                    .addText(
                        if (sport.hasAccelerometer) {
                            "Yan ${String.format(Locale.US, "%.2f", sport.lateralG)}G • Boy ${String.format(Locale.US, "%.2f", sport.longitudinalG)}G (Pik ${String.format(Locale.US, "%.2f", sport.peakG)}G)"
                        } else {
                            "İvmeölçer sensörü yok"
                        }
                    )
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle("Eğim (Rampa / Yatış)")
                    .addText("${abs(sport.pitchDegrees).toInt()}° / ${abs(sport.rollDegrees).toInt()}°")
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle("En İyi 0–100 km/s")
                    .addText(bestLabel)
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Pik Sıfırla")
                    .setOnClickListener {
                        sensorMonitor?.resetPeakG()
                        CarToast.makeText(carContext, "Pik G sıfırlandı", CarToast.LENGTH_SHORT).show()
                        invalidate()
                    }
                    .build()
            )
            .build()

        return PaneTemplate.Builder(pane)
            .setTitle("Spor Gösterge")
            .setHeaderAction(Action.BACK)
            .build()
    }
}

private class TekbasAutoTripsScreen(carContext: CarContext) : Screen(carContext) {

    private val repo = CockpitPreferencesRepository(carContext.applicationContext)
    private var prefs: CockpitPreferences = CockpitPreferences()
    private var scope: CoroutineScope? = null

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { s ->
                    s.launch {
                        repo.preferencesFlow.collect { latest ->
                            prefs = latest
                            invalidate()
                        }
                    }
                }
            }

            override fun onDestroy(owner: LifecycleOwner) {
                scope?.cancel()
                scope = null
            }
        })
    }

    override fun onGetTemplate(): Template {
        val listBuilder = ItemList.Builder()
        val trips = prefs.tripLogs.take(6)
        if (trips.isEmpty()) {
            listBuilder.setNoItemsMessage("Henüz kayıtlı sürüş yok. Telefonda Günlük bölümünden kaydedin.")
        } else {
            trips.forEach { t ->
                val mins = t.durationSeconds / 60L
                val durText = if (mins >= 60L) "${mins / 60L}sa ${mins % 60L}dk" else "${mins}dk"
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle("${t.dateLabel} • ${String.format(Locale.US, "%.1f", t.distanceKm)} km")
                        .addText("$durText • Ort ${t.avgSpeedKmh.toInt()} • Maks ${t.maxSpeedKmh.toInt()} km/s")
                        .build()
                )
            }
        }
        return ListTemplate.Builder()
            .setSingleList(listBuilder.build())
            .setTitle("Sürüş Günlüğü")
            .setHeaderAction(Action.BACK)
            .build()
    }
}

private class TekbasAutoFuelScreen(carContext: CarContext) : Screen(carContext) {

    private val repo = CockpitPreferencesRepository(carContext.applicationContext)
    private var prefs: CockpitPreferences = CockpitPreferences()
    private var scope: CoroutineScope? = null

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { s ->
                    s.launch {
                        repo.preferencesFlow.collect { latest ->
                            prefs = latest
                            invalidate()
                        }
                    }
                }
            }

            override fun onDestroy(owner: LifecycleOwner) {
                scope?.cancel()
                scope = null
            }
        })
    }

    override fun onGetTemplate(): Template {
        val logs = prefs.fuelLogs
        val listBuilder = ItemList.Builder()

        if (logs.isEmpty()) {
            listBuilder.setNoItemsMessage("Henüz yakıt kaydı yok. Telefonda Günlük > Yakıt Ekle ile ekleyin.")
        } else {
            val totalL = logs.sumOf { it.liters.toDouble() }.toFloat()
            val totalDist = logs.sumOf { it.distanceKm.toDouble() }.toFloat()
            val avg = if (totalDist > 0f) String.format(Locale.US, "%.1f L/100 km", (totalL / totalDist) * 100f) else "--"
            val calNow = Calendar.getInstance()
            val calEntry = Calendar.getInstance()
            val monthCost = logs.filter {
                calEntry.timeInMillis = it.savedAtMs
                calEntry.get(Calendar.YEAR) == calNow.get(Calendar.YEAR) &&
                    calEntry.get(Calendar.MONTH) == calNow.get(Calendar.MONTH)
            }.sumOf { it.totalCostTl.toDouble() }.toFloat()

            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Özet: $avg")
                    .addText("Bu ay: ${String.format(Locale.US, "%.0f", monthCost)} ₺ • Toplam: ${String.format(Locale.US, "%.1f", totalL)} L")
                    .build()
            )
            logs.take(5).forEach { e ->
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle("${e.dateLabel} • ${String.format(Locale.US, "%.1f", e.liters)} L")
                        .addText("${String.format(Locale.US, "%.0f", e.totalCostTl)} ₺" + if (e.distanceKm > 0f) " • ${e.distanceKm.toInt()} km" else "")
                        .build()
                )
            }
        }

        return ListTemplate.Builder()
            .setSingleList(listBuilder.build())
            .setTitle("Yakıt & Masraf Özeti")
            .setHeaderAction(Action.BACK)
            .build()
    }
}

private class TekbasAutoMediaScreen(carContext: CarContext) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val audio = carContext.getSystemService(AudioManager::class.java)
        val vol = audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
        val maxVol = (audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
        val isPlaying = audio?.isMusicActive == true
        val statusText = if (isPlaying) "Çalıyor" else "Duraklatıldı / Beklemede"

        val pane = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle("Medya Durumu")
                    .addText("$statusText • Ses seviyesi: $vol / $maxVol")
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle("Tekbaş Oto Çalma Listesi")
                    .addText("Kabin içi ve telefon müzikleriniz için Android Auto'da Tekbaş Oto Medya uygulamasını da açabilirsiniz.")
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle(if (isPlaying) "Duraklat" else "Oynat")
                    .setBackgroundColor(CarColor.GREEN)
                    .setOnClickListener {
                        dispatchMediaKey(audio, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                        invalidate()
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Sonraki")
                    .setOnClickListener {
                        dispatchMediaKey(audio, KeyEvent.KEYCODE_MEDIA_NEXT)
                        CarToast.makeText(carContext, "Sonraki parça", CarToast.LENGTH_SHORT).show()
                        invalidate()
                    }
                    .build()
            )
            .build()

        return PaneTemplate.Builder(pane)
            .setTitle("Müzik & Hızlı Kumanda")
            .setHeaderAction(Action.BACK)
            .build()
    }

    private fun dispatchMediaKey(audio: AudioManager?, keyCode: Int) {
        if (audio == null) return
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
}

private class TekbasAutoSettingsScreen(carContext: CarContext) : Screen(carContext) {

    private val repo = CockpitPreferencesRepository(carContext.applicationContext)
    private var prefs: CockpitPreferences = CockpitPreferences()
    private var scope: CoroutineScope? = null

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { s ->
                    s.launch {
                        repo.preferencesFlow.collect { latest ->
                            prefs = latest
                            invalidate()
                        }
                    }
                }
            }

            override fun onDestroy(owner: LifecycleOwner) {
                scope?.cancel()
                scope = null
            }
        })
    }

    override fun onGetTemplate(): Template {
        val currentBg = prefs.backgroundTheme
        val listBuilder = ItemList.Builder()
            .addItem(
                Row.Builder()
                    .setTitle("Arka Plan Teması")
                    .addText("${currentBg.displayName} (değiştirmek için dokunun)")
                    .setOnClickListener {
                        val all = CockpitBackgroundTheme.entries
                        val next = all[(all.indexOf(currentBg) + 1) % all.size]
                        scope?.launch {
                            repo.setBackgroundTheme(next)
                            CarToast.makeText(carContext, "Tema: ${next.displayName}", CarToast.LENGTH_SHORT).show()
                        }
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Gece Karartması")
                    .addText(if (prefs.nightDimmerEnabled) "Açık" else "Kapalı")
                    .setOnClickListener {
                        val next = !prefs.nightDimmerEnabled
                        scope?.launch { repo.setNightDimmer(next) }
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Müzikle Uyumlu Işık Şeridi")
                    .addText(if (prefs.musicGlowEnabled) "Açık" else "Kapalı")
                    .setOnClickListener {
                        val next = !prefs.musicGlowEnabled
                        scope?.launch { repo.setMusicGlowEnabled(next) }
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Hıza Duyarlı Ses")
                    .addText(if (prefs.speedVolumeEnabled) "Açık" else "Kapalı")
                    .setOnClickListener {
                        val next = !prefs.speedVolumeEnabled
                        scope?.launch { repo.setSpeedVolumeEnabled(next) }
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Otomatik Gündüz / Gece Teması")
                    .addText(if (prefs.autoDayNightThemeEnabled) "Açık" else "Kapalı")
                    .setOnClickListener {
                        val next = !prefs.autoDayNightThemeEnabled
                        scope?.launch { repo.setAutoDayNightThemeEnabled(next) }
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Hız Birimi")
                    .addText(prefs.speedUnit.label)
                    .setOnClickListener {
                        val next = if (prefs.speedUnit == SpeedUnit.KMH) SpeedUnit.MPH else SpeedUnit.KMH
                        scope?.launch { repo.setSpeedUnit(next) }
                    }
                    .build()
            )

        return ListTemplate.Builder()
            .setSingleList(listBuilder.build())
            .setTitle("Kokpit Ayarları & Tema")
            .setHeaderAction(Action.BACK)
            .build()
    }
}
