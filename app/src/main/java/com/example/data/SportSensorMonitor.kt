package com.example.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

class SportSensorMonitor(context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? = if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
        null
    } else {
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }

    private val _state = MutableStateFlow(SportTelemetryState(hasAccelerometer = accelerometer != null))
    val state: StateFlow<SportTelemetryState> = _state.asStateFlow()

    private val gravity = FloatArray(3)
    private var gravityInitialized = false
    private var isListening = false
    private var rawPitchDegrees = 0f
    private var rawRollDegrees = 0f
    private var pitchOffsetDeg = 0f
    private var rollOffsetDeg = 0f

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]

            if (!gravityInitialized) {
                gravity[0] = x; gravity[1] = y; gravity[2] = z
                gravityInitialized = true
                return
            }

            val alpha = 0.88f
            gravity[0] = alpha * gravity[0] + (1f - alpha) * x
            gravity[1] = alpha * gravity[1] + (1f - alpha) * y
            gravity[2] = alpha * gravity[2] + (1f - alpha) * z

            val gConst = SensorManager.GRAVITY_EARTH
            val lateralG = ((x - gravity[0]) / gConst).coerceIn(-2.0f, 2.0f)
            val longitudinalG = (((y - gravity[1]) + (z - gravity[2]) * 0.25f) / gConst).coerceIn(-2.0f, 2.0f)
            val totalG = hypot(lateralG, longitudinalG)

            val gNormYZ = sqrt(gravity[1] * gravity[1] + gravity[2] * gravity[2]).coerceAtLeast(0.01f)
            rawPitchDegrees = Math.toDegrees(atan2(-gravity[1].toDouble(), gravity[2].toDouble())).toFloat()
            rawRollDegrees = Math.toDegrees(atan2(gravity[0].toDouble(), gNormYZ.toDouble())).toFloat()

            _state.update { cur ->
                cur.copy(
                    hasAccelerometer = true,
                    lateralG = lateralG,
                    longitudinalG = longitudinalG,
                    peakG = maxOf(cur.peakG, totalG),
                    pitchDegrees = (rawPitchDegrees - pitchOffsetDeg).coerceIn(-45f, 45f),
                    rollDegrees = (rawRollDegrees - rollOffsetDeg).coerceIn(-45f, 45f),
                    isCalibrated = abs(pitchOffsetDeg) > 0.05f || abs(rollOffsetDeg) > 0.05f
                )
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun applySavedCalibration(pitchOffset: Float, rollOffset: Float) {
        pitchOffsetDeg = pitchOffset
        rollOffsetDeg = rollOffset
        _state.update { it.copy(isCalibrated = abs(pitchOffset) > 0.05f || abs(rollOffset) > 0.05f) }
    }

    fun calibrateZeroOffset(): Pair<Float, Float> {
        pitchOffsetDeg = rawPitchDegrees
        rollOffsetDeg = rawRollDegrees
        _state.update { it.copy(pitchDegrees = 0f, rollDegrees = 0f, peakG = 0f, isCalibrated = true) }
        return pitchOffsetDeg to rollOffsetDeg
    }

    fun start() {
        if (isListening || accelerometer == null) return
        runCatching {
            sensorManager?.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
            isListening = true
        }
    }

    fun stop() {
        if (!isListening) return
        runCatching { sensorManager?.unregisterListener(listener) }
        isListening = false
    }

    fun resetPeakG() {
        _state.update { it.copy(peakG = 0f) }
    }
}