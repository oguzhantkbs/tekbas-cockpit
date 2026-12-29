package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class CockpitHardwareStore(context: Context) {

    private val prefs = context.getSharedPreferences("tekbas_hardware_store", Context.MODE_PRIVATE)

    private val _swcBindings = MutableStateFlow(loadSwcBindings())
    val swcBindings = _swcBindings.asStateFlow()

    private val _obdEnabled = MutableStateFlow(prefs.getBoolean(KEY_OBD_ENABLED, false))
    val obdEnabled: StateFlow<Boolean> = _obdEnabled.asStateFlow()

    private val _pitchOffsetDeg = MutableStateFlow(prefs.getFloat(KEY_PITCH_OFFSET, 0f))
    val pitchOffsetDeg: StateFlow<Float> = _pitchOffsetDeg.asStateFlow()

    private val _rollOffsetDeg = MutableStateFlow(prefs.getFloat(KEY_ROLL_OFFSET, 0f))
    val rollOffsetDeg: StateFlow<Float> = _rollOffsetDeg.asStateFlow()

    private val _setupDismissed = MutableStateFlow(prefs.getBoolean(KEY_SETUP_DISMISSED, false))
    val setupDismissed: StateFlow<Boolean> = _setupDismissed.asStateFlow()

    private fun loadSwcBindings(): Map<SwcStalkButton, Int> {
        val map = linkedMapOf<SwcStalkButton, Int>()
        SwcStalkButton.entries.forEach { stalk ->
            map[stalk] = prefs.getInt("swc_${stalk.name}", stalk.defaultKeyCode)
        }
        return map
    }

    fun saveSwcBinding(stalk: SwcStalkButton, keyCode: Int) {
        val editor = prefs.edit()
        SwcStalkButton.entries.forEach { other ->
            if (other != stalk && prefs.getInt("swc_${other.name}", other.defaultKeyCode) == keyCode) {
                editor.putInt("swc_${other.name}", other.defaultKeyCode)
            }
        }
        editor.putInt("swc_${stalk.name}", keyCode).apply()
        _swcBindings.value = loadSwcBindings()
    }

    fun resetSwcBindings() {
        val editor = prefs.edit()
        SwcStalkButton.entries.forEach { stalk ->
            editor.remove("swc_${stalk.name}")
        }
        editor.apply()
        _swcBindings.value = loadSwcBindings()
    }

    fun setObdEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OBD_ENABLED, enabled).apply()
        _obdEnabled.value = enabled
    }

    fun saveInclinometerZero(rawPitchDeg: Float, rawRollDeg: Float) {
        prefs.edit()
            .putFloat(KEY_PITCH_OFFSET, rawPitchDeg)
            .putFloat(KEY_ROLL_OFFSET, rawRollDeg)
            .apply()
        _pitchOffsetDeg.value = rawPitchDeg
        _rollOffsetDeg.value = rawRollDeg
    }

    fun dismissSetupBanner() {
        prefs.edit().putBoolean(KEY_SETUP_DISMISSED, true).apply()
        _setupDismissed.value = true
    }

    companion object {
        private const val KEY_OBD_ENABLED = "obd_optional_enabled"
        private const val KEY_PITCH_OFFSET = "inclinometer_pitch_offset"
        private const val KEY_ROLL_OFFSET = "inclinometer_roll_offset"
        private const val KEY_SETUP_DISMISSED = "setup_banner_dismissed"
    }
}