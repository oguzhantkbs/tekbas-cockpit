package com.example.data

import android.view.KeyEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SwcStalkButton(val label: String, val defaultKeyCode: Int, val shortDesc: String, val longDesc: String, val callDesc: String) {
    SEEK_UP("SEEK ▲", KeyEvent.KEYCODE_MEDIA_NEXT, "Sonraki", "Harita Sahnesi", "Yanıtla"),
    SEEK_DOWN("SEEK ▼", KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Önceki", "Rota Oku", "Reddet"),
    MODE("MODE", KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Kaynak Seç", "Sesli Asistan", "Sessize Al")
}

data class SwcHudBannerState(
    val visible: Boolean = false,
    val title: String = "Direksiyon Kumandası (SWC)",
    val detailText: String = "",
    val progressFraction: Float? = null
)

sealed interface SwcResolvedCommand {
    data object NextTrack : SwcResolvedCommand
    data object PreviousTrack : SwcResolvedCommand
    data object CycleStage : SwcResolvedCommand
    data object ReadNavigationInstruction : SwcResolvedCommand
    data object CycleMediaSource : SwcResolvedCommand
    data object TriggerVoiceAssistant : SwcResolvedCommand
    data object AnswerCall : SwcResolvedCommand
    data object DeclineCall : SwcResolvedCommand
    data object ToggleMute : SwcResolvedCommand
}

class SwcController(
    private val scope: CoroutineScope,
    private val onCommand: (SwcResolvedCommand) -> Unit,
    private val onKeyLearned: (SwcStalkButton, Int) -> Unit
) {
    private val _learningTarget = MutableStateFlow<SwcStalkButton?>(null)
    val learningTarget: StateFlow<SwcStalkButton?> = _learningTarget.asStateFlow()

    private val _hudBanner = MutableStateFlow(SwcHudBannerState())
    val hudBanner: StateFlow<SwcHudBannerState> = _hudBanner.asStateFlow()

    private var customBindings: Map<SwcStalkButton, Int> = emptyMap()
    private var activeDownKey: Int? = null
    private var longConsumed = false
    private var longJob: Job? = null
    private var bannerJob: Job? = null

    fun setCustomBindings(bindings: Map<SwcStalkButton, Int>) { customBindings = bindings }
    fun startLearning(stalk: SwcStalkButton) { _learningTarget.value = stalk }
    fun cancelLearning() { _learningTarget.value = null }

    fun showBanner(detail: String, progress: Float? = null) {
        bannerJob?.cancel()
        _hudBanner.value = SwcHudBannerState(true, "Direksiyon Kumandası (SWC)", detail, progress)
        bannerJob = scope.launch {
            delay(2200L)
            _hudBanner.value = SwcHudBannerState(visible = false)
        }
    }

    fun onKeyDown(keyCode: Int, event: KeyEvent?, callState: IncomingCallHudState): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_HOME) return false
        _learningTarget.value?.let { target ->
            if (event == null || event.repeatCount == 0) {
                _learningTarget.value = null
                onKeyLearned(target, keyCode)
                showBanner("${target.label} tanımlandı (Kod: $keyCode)")
            }
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_VOICE_ASSIST || keyCode == KeyEvent.KEYCODE_SEARCH) {
            if (event == null || event.repeatCount == 0) {
                showBanner("Sesli Asistan")
                onCommand(SwcResolvedCommand.TriggerVoiceAssistant)
            }
            return true
        }
        val stalk = resolveStalk(keyCode) ?: return false
        if (event != null && event.repeatCount > 0) return true

        activeDownKey = keyCode
        longConsumed = false
        longJob?.cancel()
        longJob = scope.launch {
            delay(650L)
            if (activeDownKey == keyCode && !longConsumed) {
                longConsumed = true
                dispatch(stalk, isLong = true, callState = callState)
            }
        }
        return true
    }

    fun onKeyUp(keyCode: Int, callState: IncomingCallHudState): Boolean {
        val stalk = resolveStalk(keyCode) ?: return false
        longJob?.cancel()
        val fireShort = activeDownKey == keyCode && !longConsumed
        activeDownKey = null
        longConsumed = false
        if (fireShort) dispatch(stalk, isLong = false, callState = callState)
        return true
    }

    private fun dispatch(stalk: SwcStalkButton, isLong: Boolean, callState: IncomingCallHudState) {
        if (callState.isRinging || callState.isOngoing) {
            when (stalk) {
                SwcStalkButton.SEEK_UP -> { showBanner("Çağrı Yanıtlandı"); onCommand(SwcResolvedCommand.AnswerCall) }
                SwcStalkButton.SEEK_DOWN -> { showBanner("Çağrı Sonlandırıldı"); onCommand(SwcResolvedCommand.DeclineCall) }
                SwcStalkButton.MODE -> { showBanner("Sessize Alındı"); onCommand(SwcResolvedCommand.ToggleMute) }
            }
            return
        }
        when (stalk) {
            SwcStalkButton.SEEK_UP -> if (isLong) {
                showBanner("Uzun SEEK ▲ • Sahne Değiştir"); onCommand(SwcResolvedCommand.CycleStage)
            } else {
                showBanner("SEEK ▲ • Sonraki Parça"); onCommand(SwcResolvedCommand.NextTrack)
            }
            SwcStalkButton.SEEK_DOWN -> if (isLong) {
                showBanner("Uzun SEEK ▼ • Rota Oku"); onCommand(SwcResolvedCommand.ReadNavigationInstruction)
            } else {
                showBanner("SEEK ▼ • Önceki Parça"); onCommand(SwcResolvedCommand.PreviousTrack)
            }
            SwcStalkButton.MODE -> if (isLong) {
                showBanner("Uzun MODE • Sesli Asistan"); onCommand(SwcResolvedCommand.TriggerVoiceAssistant)
            } else {
                showBanner("MODE • Kaynak Değiştir"); onCommand(SwcResolvedCommand.CycleMediaSource)
            }
        }
    }

    private fun resolveStalk(keyCode: Int): SwcStalkButton? {
        customBindings.entries.firstOrNull { it.value == keyCode }?.let { return it.key }
        return when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_CHANNEL_UP -> SwcStalkButton.SEEK_UP
            KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_CHANNEL_DOWN -> SwcStalkButton.SEEK_DOWN
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_TV_INPUT -> SwcStalkButton.MODE
            else -> null
        }
    }
}