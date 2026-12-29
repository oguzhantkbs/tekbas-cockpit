package com.example.data

import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArraySet

enum class CabinDspPreset(
    val title: String,
    val badge: String,
    val gainsMb: IntArray,
    val bassStrength: Short,
    val loudnessGainMb: Int
) {
    TOURNEO_CABIN("Tourneo Kabin", "HI-FI 32-BIT", intArrayOf(380, 150, 210, 300, 340), 480, 180),
    DEEP_BASS("Derin Bas", "BASS+ DSP", intArrayOf(680, 360, 30, 170, 260), 820, 240),
    VOCAL_CLARITY("Net Vokal", "VOKAL HD", intArrayOf(-60, 150, 460, 420, 220), 180, 160),
    STUDIO_FLAT("Stüdyo Referans", "PURE FLAT", intArrayOf(0, 0, 0, 0, 0), 0, 0);

    fun next(): CabinDspPreset {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

class CabinAudioDspManager {

    private val _activePreset = MutableStateFlow(CabinDspPreset.TOURNEO_CABIN)
    val activePreset: StateFlow<CabinDspPreset> = _activePreset.asStateFlow()

    private var boundSessionId: Int = -1
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    init {
        activeInstances.add(this)
        attachSession(latestAudioSessionId)
    }

    fun attachSession(audioSessionId: Int) {
        if (audioSessionId < 0) return
        if (boundSessionId == audioSessionId && equalizer != null) {
            applyCurrentPreset()
            return
        }
        releaseEffectsOnly()
        boundSessionId = audioSessionId

        runCatching {
            equalizer = Equalizer(10, audioSessionId).apply { enabled = true }
        }
        runCatching {
            bassBoost = BassBoost(10, audioSessionId).apply { enabled = true }
        }
        runCatching {
            loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply { enabled = true }
        }
        applyCurrentPreset()
    }

    fun setPreset(preset: CabinDspPreset) {
        _activePreset.value = preset
        applyCurrentPreset()
    }

    fun cyclePreset(): CabinDspPreset {
        val nextPreset = _activePreset.value.next()
        setPreset(nextPreset)
        return nextPreset
    }

    private fun applyCurrentPreset() {
        val preset = _activePreset.value
        runCatching {
            val eq = equalizer ?: return@runCatching
            val bands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minMb = range.getOrNull(0)?.toInt() ?: -1500
            val maxMb = range.getOrNull(1)?.toInt() ?: 1500
            for (b in 0 until bands) {
                val targetIdx = ((b.toFloat() / bands.coerceAtLeast(1)) * preset.gainsMb.size)
                    .toInt()
                    .coerceIn(0, preset.gainsMb.lastIndex)
                val level = preset.gainsMb[targetIdx].coerceIn(minMb, maxMb).toShort()
                eq.setBandLevel(b.toShort(), level)
            }
        }
        runCatching {
            val bb = bassBoost ?: return@runCatching
            if (bb.strengthSupported) {
                bb.setStrength(preset.bassStrength.coerceIn(0, 1000))
            }
        }
        runCatching {
            loudnessEnhancer?.setTargetGain(preset.loudnessGainMb)
        }
    }

    private fun releaseEffectsOnly() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
    }

    fun release() {
        activeInstances.remove(this)
        releaseEffectsOnly()
        boundSessionId = -1
    }

    companion object {
        @Volatile
        private var latestAudioSessionId: Int = 0
        private val activeInstances = CopyOnWriteArraySet<CabinAudioDspManager>()

        fun publishAudioSessionId(context: Context, sessionId: Int) {
            if (sessionId <= 0) return
            latestAudioSessionId = sessionId
            runCatching {
                val intent = Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
                    putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
                    putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                    putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                }
                context.sendBroadcast(intent)
            }
            activeInstances.forEach { it.attachSession(sessionId) }
        }
    }
}