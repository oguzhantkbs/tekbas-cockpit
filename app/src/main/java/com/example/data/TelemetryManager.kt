package com.example.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TelemetryManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _telemetry = MutableStateFlow(TelemetryState())
    val telemetry: StateFlow<TelemetryState> = _telemetry.asStateFlow()

    private var clockJob: Job? = null
    private var use24HourClock: Boolean = true
    private var lastLocation: Location? = null
    private var isLocationListening = false
    private var tripStartMillis = System.currentTimeMillis()
    private var tickCount = 0

    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    private var lastCompassEmitMs = 0L
    private var lastEmittedBearing = -999f
    private val trLocale = Locale.forLanguageTag("tr-TR")
    private val timeFormat24 = SimpleDateFormat("HH:mm", trLocale)
    private val timeFormat12 = SimpleDateFormat("hh:mm a", trLocale)
    private val dateFormat = SimpleDateFormat("EEE, d MMM", trLocale)

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                val nowMs = System.currentTimeMillis()
                if (nowMs - lastCompassEmitMs < 400L) return
                if (_telemetry.value.speedKmh >= 5f) return

                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                val azimuthDeg = ((Math.toDegrees(orientationAngles[0].toDouble()) + 360.0) % 360.0).toFloat()
                val diff = kotlin.math.abs(azimuthDeg - lastEmittedBearing)
                val wrappedDiff = minOf(diff, 360f - diff)
                if (lastEmittedBearing >= 0f && wrappedDiff < 2.5f) return

                lastCompassEmitMs = nowMs
                lastEmittedBearing = azimuthDeg
                val nextLabel = bearingToTurkishCompass(azimuthDeg)
                _telemetry.update {
                    it.copy(
                        bearingDegrees = azimuthDeg,
                        compassLabel = nextLabel
                    )
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val speedKmh = if (location.hasSpeed()) (location.speed * 3.6f).coerceAtLeast(0f) else 0f
            val prev = lastLocation
            var deltaKm = 0f
            if (prev != null && location.accuracy <= 40f) {
                val meters = prev.distanceTo(location)
                if (meters in 2.5f..5000f) {
                    deltaKm = meters / 1000f
                }
            }
            lastLocation = location

            val bearing = if (location.hasBearing() && speedKmh >= 4f) {
                location.bearing
            } else {
                _telemetry.value.bearingDegrees
            }

            _telemetry.update { current ->
                current.copy(
                    speedKmh = speedKmh,
                    maxSpeedKmh = maxOf(current.maxSpeedKmh, speedKmh),
                    bearingDegrees = bearing,
                    compassLabel = bearingToTurkishCompass(bearing),
                    altitudeMeters = if (location.hasAltitude()) location.altitude.toInt() else current.altitudeMeters,
                    tripDistanceKm = current.tripDistanceKm + deltaKm,
                    isGpsFixAcquired = true,
                    latitude = location.latitude,
                    longitude = location.longitude
                )
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

        override fun onProviderEnabled(provider: String) {
            refreshLocationStatus()
        }

        override fun onProviderDisabled(provider: String) {
            refreshLocationStatus()
        }
    }

    fun start(use24Hour: Boolean) {
        use24HourClock = use24Hour
        startClockAndSystemLoop()
        startCompassSensor()
        refreshLocationStatus()
    }

    fun setClockFormat(use24Hour: Boolean) {
        use24HourClock = use24Hour
        scope.launch { updateClockAndDeviceStatus(forceDevicePoll = false) }
    }

    fun resetTrip() {
        tripStartMillis = System.currentTimeMillis()
        _telemetry.update {
            it.copy(
                tripDistanceKm = 0f,
                tripDurationSeconds = 0L,
                maxSpeedKmh = it.speedKmh
            )
        }
    }

    fun getBestCurrentLocation(): Location? {
        lastLocation?.let { return it }
        val fineGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!fineGranted && !coarseGranted) return null
        val lm = locationManager ?: return null
        return runCatching {
            val gps = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val net = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            listOfNotNull(gps, net).maxByOrNull { it.time }
        }.getOrNull()
    }

    fun refreshLocationStatus() {
        val fineGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasPermission = fineGranted || coarseGranted

        val lm = locationManager
        val gpsEnabled = if (lm != null) {
            runCatching {
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }.getOrDefault(false)
        } else {
            false
        }

        val cur = _telemetry.value
        if (cur.hasLocationPermission != hasPermission || cur.isGpsEnabled != gpsEnabled) {
            _telemetry.update {
                it.copy(
                    hasLocationPermission = hasPermission,
                    isGpsEnabled = gpsEnabled
                )
            }
        }

        if (hasPermission && !isLocationListening && lm != null) {
            try {
                if (runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                    lm.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        1000L,
                        1f,
                        locationListener,
                        Looper.getMainLooper()
                    )
                }
                if (runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                    lm.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER,
                        3000L,
                        5f,
                        locationListener,
                        Looper.getMainLooper()
                    )
                }
                isLocationListening = true
            } catch (_: Exception) {
                isLocationListening = false
            }
        }
    }

    private fun startCompassSensor() {
        runCatching {
            val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            if (rotationSensor != null) {
                sensorManager?.registerListener(
                    sensorListener,
                    rotationSensor,
                    SensorManager.SENSOR_DELAY_UI
                )
            }
        }
    }

    private fun startClockAndSystemLoop() {
        clockJob?.cancel()
        clockJob = scope.launch {
            while (true) {
                updateClockAndDeviceStatus(forceDevicePoll = (tickCount % 15 == 0))
                tickCount++
                delay(1000L)
            }
        }
    }

    private suspend fun updateClockAndDeviceStatus(forceDevicePoll: Boolean) {
        val now = Date()
        val timeText = (if (use24HourClock) timeFormat24 else timeFormat12).format(now)
        val dateText = dateFormat.format(now).replaceFirstChar { c -> c.uppercase(trLocale) }
        val elapsedSec = ((System.currentTimeMillis() - tripStartMillis) / 1000L).coerceAtLeast(0L)

        if (!forceDevicePoll) {
            val cur = _telemetry.value
            if (cur.currentTimeText != timeText || cur.currentDateText != dateText || cur.tripDurationSeconds != elapsedSec) {
                _telemetry.update {
                    it.copy(
                        currentTimeText = timeText,
                        currentDateText = dateText,
                        tripDurationSeconds = elapsedSec
                    )
                }
            }
            return
        }

        val (hasBattery, batteryPercent, isCharging, isConnected) = withContext(Dispatchers.IO) {
            val batteryIntent = runCatching {
                context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            }.getOrNull()
            val present = batteryIntent?.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true) ?: false
            val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

            val connected = runCatching {
                val cm = connectivityManager ?: return@runCatching false
                val activeNetwork = cm.activeNetwork
                val caps = cm.getNetworkCapabilities(activeNetwork)
                caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            }.getOrDefault(false)

            DevicePollResult(present, pct, charging, connected)
        }

        _telemetry.update {
            it.copy(
                currentTimeText = timeText,
                currentDateText = dateText,
                hasBattery = hasBattery,
                batteryPercent = batteryPercent,
                isCharging = isCharging,
                isNetworkConnected = isConnected,
                tripDurationSeconds = elapsedSec
            )
        }
    }

    private data class DevicePollResult(
        val hasBattery: Boolean,
        val batteryPercent: Int,
        val isCharging: Boolean,
        val isConnected: Boolean
    )

    private fun bearingToTurkishCompass(degrees: Float): String {
        val normalized = ((degrees % 360f) + 360f) % 360f
        return when {
            normalized < 22.5f || normalized >= 337.5f -> "K"
            normalized < 67.5f -> "KD"
            normalized < 112.5f -> "D"
            normalized < 157.5f -> "GD"
            normalized < 202.5f -> "G"
            normalized < 247.5f -> "GB"
            normalized < 292.5f -> "B"
            else -> "KB"
        }
    }

    fun stop() {
        clockJob?.cancel()
        runCatching { sensorManager?.unregisterListener(sensorListener) }
        if (isLocationListening) {
            runCatching { locationManager?.removeUpdates(locationListener) }
            isLocationListening = false
        }
    }
}
