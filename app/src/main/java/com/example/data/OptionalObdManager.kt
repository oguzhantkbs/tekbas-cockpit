package com.example.data

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import java.util.UUID

class OptionalObdManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onAlertMessage: (String) -> Unit
) {
    private val _state = MutableStateFlow(OptionalObdState())
    val state: StateFlow<OptionalObdState> = _state.asStateFlow()

    private val _dtcCodes = MutableStateFlow<List<String>>(emptyList())
    val dtcCodes: StateFlow<List<String>> = _dtcCodes.asStateFlow()

    private var pollJob: Job? = null
    private var lastAlertMs = 0L

    fun setEnabled(enabled: Boolean) {
        if (!enabled) {
            stop()
            _dtcCodes.value = emptyList()
            _state.value = OptionalObdState(isEnabled = false, isConnected = false)
            return
        }
        _state.update { it.copy(isEnabled = true) }
        startIfPermitted()
    }

    fun startIfPermitted() {
        if (!_state.value.isEnabled) return
        if (!hasBluetoothConnectPermission()) {
            _state.update { it.copy(isConnected = false) }
            return
        }
        if (pollJob?.isActive == true) return

        pollJob = scope.launch(Dispatchers.IO) {
            var backoffMs = 2000L
            while (isActive && _state.value.isEnabled) {
                val connected = runPollCycle()
                if (connected) {
                    backoffMs = 2000L
                    delay(1200L)
                } else {
                    _state.update { it.copy(isConnected = false) }
                    delay(backoffMs)
                    backoffMs = (backoffMs * 2L).coerceAtMost(15_000L)
                }
            }
        }
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
        _state.update { it.copy(isConnected = false, rpm = 0) }
    }

    fun clearDtcCodes() {
        if (!_state.value.isEnabled || !hasBluetoothConnectPermission()) return
        scope.launch(Dispatchers.IO) {
            val adapter = getAdapter() ?: return@launch
            val device = findElmDevice(adapter) ?: return@launch
            var socket: BluetoothSocket? = null
            try {
                socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                socket.connect()
                sendCommand(socket.outputStream, socket.inputStream, "04")
                _dtcCodes.value = emptyList()
            } catch (_: Exception) {
            } finally {
                runCatching { socket?.close() }
            }
        }
    }

    fun scanDtcCodes() {
        if (!_state.value.isEnabled || !hasBluetoothConnectPermission()) return
        scope.launch(Dispatchers.IO) {
            val adapter = getAdapter() ?: return@launch
            val device = findElmDevice(adapter) ?: return@launch
            var socket: BluetoothSocket? = null
            try {
                socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                socket.connect()
                val raw = sendCommand(socket.outputStream, socket.inputStream, "03")
                _dtcCodes.value = parseDtcResponse(raw)
            } catch (_: Exception) {
            } finally {
                runCatching { socket?.close() }
            }
        }
    }

    private suspend fun runPollCycle(): Boolean = withContext(Dispatchers.IO) {
        val adapter = getAdapter() ?: return@withContext false
        val device = findElmDevice(adapter) ?: return@withContext false
        var socket: BluetoothSocket? = null
        try {
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.connect()
            val outStream = socket.outputStream
            val inStream = socket.inputStream

            sendCommand(outStream, inStream, "ATZ")
            sendCommand(outStream, inStream, "ATE0")
            sendCommand(outStream, inStream, "ATL0")
            sendCommand(outStream, inStream, "ATSP0")

            val volts = parseVoltage(sendCommand(outStream, inStream, "AT RV"))
            val rpm = parseRpm(sendCommand(outStream, inStream, "010C")) ?: 0
            val coolant = parseCoolantTemp(sendCommand(outStream, inStream, "0105"))

            _state.update { cur ->
                cur.copy(
                    isEnabled = true,
                    isConnected = true,
                    rpm = rpm,
                    coolantTempC = coolant ?: cur.coolantTempC,
                    batteryVolts = volts ?: cur.batteryVolts
                )
            }
            evaluateAlerts(coolant, volts, rpm)
            true
        } catch (_: Exception) {
            false
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun evaluateAlerts(coolantC: Int?, volts: Float?, rpm: Int) {
        val now = System.currentTimeMillis()
        if (now - lastAlertMs < 30_000L) return
        val cur = _state.value
        if (coolantC != null && coolantC >= cur.coolantAlertLimitC) {
            lastAlertMs = now
            onAlertMessage("Dikkat, motor harareti $coolantC derece.")
        } else if (volts != null && rpm > 650 && volts < cur.voltageAlertLimitV) {
            lastAlertMs = now
            onAlertMessage("Dikkat, sarj voltaji ${String.format(Locale.US, "%.1f", volts)} volt.")
        }
    }

    private fun hasBluetoothConnectPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun getAdapter(): BluetoothAdapter? {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return bm?.adapter
    }

    private fun findElmDevice(adapter: BluetoothAdapter) = runCatching {
        adapter.bondedDevices?.firstOrNull { dev ->
            val n = dev.name.orEmpty().uppercase(Locale.US)
            n.contains("OBD") || n.contains("ELM") || n.contains("V-LINK") || n.contains("IOS-VLINK")
        }
    }.getOrNull()

    private fun sendCommand(outStream: OutputStream, inStream: InputStream, cmd: String): String {
        outStream.write((cmd + "\r").toByteArray(Charsets.US_ASCII))
        outStream.flush()
        val sb = StringBuilder()
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < 900L) {
            if (inStream.available() > 0) {
                val ch = inStream.read()
                if (ch < 0) break
                val c = ch.toChar()
                if (c == '>') break
                sb.append(c)
            } else {
                Thread.sleep(25L)
            }
        }
        return sb.toString().trim()
    }

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        fun parseRpm(raw: String): Int? {
            val tokens = extractHexBytes(raw, prefix = "410C")
            if (tokens.size < 2) return null
            return ((tokens[0] * 256) + tokens[1]) / 4
        }

        fun parseCoolantTemp(raw: String): Int? {
            val tokens = extractHexBytes(raw, prefix = "4105")
            if (tokens.isEmpty()) return null
            return tokens[0] - 40
        }

        fun parseVoltage(raw: String): Float? {
            val match = Regex("(\\d+[.,]\\d+)").find(raw) ?: return null
            return match.value.replace(',', '.').toFloatOrNull()
        }

        fun parseDtcResponse(raw: String): List<String> {
            val hexTokens = raw.uppercase(Locale.US)
                .split(Regex("[^0-9A-F]+"))
                .filter { it.length == 2 }
            val startIdx = hexTokens.indexOf("43")
            val payload = if (startIdx >= 0) hexTokens.drop(startIdx + 1) else hexTokens
            val codes = mutableListOf<String>()
            var i = 0
            while (i + 1 < payload.size) {
                val b1 = payload[i].toIntOrNull(16) ?: break
                val b2 = payload[i + 1].toIntOrNull(16) ?: break
                i += 2
                if (b1 == 0 && b2 == 0) continue
                val prefix = when ((b1 ushr 6) and 0x03) {
                    0 -> "P"
                    1 -> "C"
                    2 -> "B"
                    else -> "U"
                }
                val d1 = ((b1 ushr 4) and 0x03).toString(16).uppercase(Locale.US)
                val d2 = (b1 and 0x0F).toString(16).uppercase(Locale.US)
                val d3 = ((b2 ushr 4) and 0x0F).toString(16).uppercase(Locale.US)
                val d4 = (b2 and 0x0F).toString(16).uppercase(Locale.US)
                val code = prefix + d1 + d2 + d3 + d4
                if (code !in codes) codes.add(code)
            }
            return codes
        }

        private fun extractHexBytes(raw: String, prefix: String): List<Int> {
            val compact = raw.uppercase(Locale.US).replace(Regex("[^0-9A-F]"), "")
            val idx = compact.indexOf(prefix)
            if (idx < 0) return emptyList()
            val payload = compact.substring(idx + prefix.length)
            return payload.chunked(2)
                .take(2)
                .mapNotNull { it.toIntOrNull(16) }
        }
    }
}