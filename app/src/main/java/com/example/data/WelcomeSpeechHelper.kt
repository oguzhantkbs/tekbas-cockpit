package com.example.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.features.VehicleMaintenanceStore
import java.text.Normalizer
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

fun TextToSpeech.configureNaturalTurkishVoice(
    speechRate: Float = 0.96f,
    pitch: Float = 1.0f
) {
    WelcomeSpeechHelper.configureNaturalTurkishVoice(this, speechRate, pitch)
}

fun configureNaturalTurkishVoice(
    context: Context,
    tts: TextToSpeech?,
    speechRate: Float = 0.96f,
    pitch: Float = 1.0f
) {
    WelcomeSpeechHelper.configureNaturalTurkishVoice(tts, speechRate, pitch)
}

class WelcomeSpeechHelper(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val instanceCreatedMs = System.currentTimeMillis()

    private var tts: TextToSpeech? = null
    private var isReady = false
    private var ttsUnavailable = false
    private var pendingSpeech: String? = null
    private var triedFallbackEngine = false
    private var firstSessionGreetingHandled = false
    private var activeFocusRequest: AudioFocusRequest? = null

    init {
        initTts(preferGoogleEngine = isGoogleTtsAvailable(appContext))
    }

    private fun initTts(preferGoogleEngine: Boolean) {
        val listener = TextToSpeech.OnInitListener { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@OnInitListener
                configureNaturalTurkishVoice(engine, speechRate = 0.96f, pitch = 1.0f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { releaseAudioFocus() }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { releaseAudioFocus() }
                })
                isReady = true
                pendingSpeech?.let { queued ->
                    pendingSpeech = null
                    scheduleOrSpeak(queued, isInitialBootGreeting = !firstSessionGreetingHandled)
                    firstSessionGreetingHandled = true
                }
            } else if (preferGoogleEngine && !triedFallbackEngine) {
                triedFallbackEngine = true
                runCatching { tts?.shutdown() }
                tts = null
                initTts(preferGoogleEngine = false)
            } else {
                ttsUnavailable = true
                pendingSpeech?.let {
                    pendingSpeech = null
                    scheduleFallbackWelcomeChime()
                }
            }
        }

        tts = runCatching {
            if (preferGoogleEngine) {
                TextToSpeech(appContext, listener, GOOGLE_TTS_PACKAGE)
            } else {
                TextToSpeech(appContext, listener)
            }
        }.getOrElse {
            runCatching { TextToSpeech(appContext, listener) }.getOrNull()
        }
    }

    fun speakWelcome(rawDriverName: String) {
        val basePhrase = buildWelcomePhrase(rawDriverName)
        val fullPhrase = if (!firstSessionGreetingHandled) {
            val maintNote = runCatching { VehicleMaintenanceStore(appContext).getStartupVoiceNote() }.getOrNull()
            if (!maintNote.isNullOrBlank()) "$basePhrase $maintNote" else basePhrase
        } else {
            basePhrase
        }
        speakGreeting(fullPhrase)
    }

    fun speakGreeting(rawText: String) {
        val cleanSpeech = normalizeTurkishSpeechText(rawText)
        if (cleanSpeech.isBlank()) return
        if (ttsUnavailable) {
            scheduleFallbackWelcomeChime()
            firstSessionGreetingHandled = true
            return
        }
        if (isReady && tts != null) {
            val isFirst = !firstSessionGreetingHandled
            firstSessionGreetingHandled = true
            scheduleOrSpeak(cleanSpeech, isInitialBootGreeting = isFirst)
        } else {
            pendingSpeech = cleanSpeech
        }
    }

    private fun scheduleOrSpeak(text: String, isInitialBootGreeting: Boolean) {
        val delayMs = if (isInitialBootGreeting) {
            val elapsed = System.currentTimeMillis() - instanceCreatedMs
            (MCU_AMP_WAKEUP_DELAY_MS - elapsed).coerceAtLeast(350L)
        } else {
            0L
        }
        mainHandler.postDelayed({
            val engine = tts
            if (engine != null && isReady) {
                speakInternal(engine, text)
            } else {
                playWarmWelcomeChime()
            }
        }, delayMs)
    }

    private fun scheduleFallbackWelcomeChime() {
        val elapsed = System.currentTimeMillis() - instanceCreatedMs
        val delayMs = (MCU_AMP_WAKEUP_DELAY_MS - elapsed).coerceAtLeast(350L)
        mainHandler.postDelayed({ playWarmWelcomeChime() }, delayMs)
    }

    private fun requestMediaTransientFocus() {
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attrs)
                    .build()
                activeFocusRequest = req
                audioManager.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            }
            mainHandler.postDelayed({ releaseAudioFocus() }, 6_000L)
        }
    }

    private fun releaseAudioFocus() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                activeFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
        }
    }

    private fun speakInternal(engine: TextToSpeech, text: String) {
        runCatching {
            requestMediaTransientFocus()
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
                putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            }
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "tekbas_welcome_tts")
        }
    }

    private fun playWarmWelcomeChime() {
        Thread {
            runCatching {
                requestMediaTransientFocus()
                val sampleRate = 24000
                val totalSamples = (sampleRate * 0.46).toInt()
                val pcm = ShortArray(totalSamples)
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate
                    val freq = if (t < 0.20) 523.25 else 659.25
                    val localT = if (t < 0.20) t / 0.20 else (t - 0.20) / 0.26
                    val env = sin(PI * localT.coerceIn(0.0, 1.0)) * 0.28
                    pcm[i] = (sin(2.0 * PI * freq * t) * env * Short.MAX_VALUE).toInt().toShort()
                }
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(520L)
                track.release()
                releaseAudioFocus()
            }
        }.start()
    }

    fun shutdown() {
        pendingSpeech = null
        isReady = false
        releaseAudioFocus()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }

    companion object {
        const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"
        private const val MCU_AMP_WAKEUP_DELAY_MS = 2800L
        private const val TURKISH_VOWELS = "aeıioöuüAEIİOÖUÜ"
        private val TR_LOCALE: Locale = Locale.forLanguageTag("tr-TR")
        private val LEADING_INITIALS_REGEX = Regex("^[\\s]*(?:[A-Za-zÇĞİÖŞÜçğıöşü][\\s]*\\.[\\s]*)+")
        private val TOKEN_SPLIT_REGEX = Regex("[\\s.,;:|/_\\-•·]+")

        fun isGoogleTtsAvailable(context: Context): Boolean = runCatching {
            context.packageManager.getApplicationInfo(GOOGLE_TTS_PACKAGE, 0).enabled
        }.getOrDefault(false)

        fun configureNaturalTurkishVoice(
            engine: TextToSpeech?,
            speechRate: Float = 0.96f,
            pitch: Float = 1.0f
        ) {
            if (engine == null) return
            runCatching {
                val trResult = engine.setLanguage(TR_LOCALE)
                if (trResult == TextToSpeech.LANG_MISSING_DATA || trResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.forLanguageTag("tr"))
                }
            }
            runCatching {
                val voices = engine.voices
                if (voices != null) {
                    var selected: Voice? = null
                    var bestScore = Int.MIN_VALUE
                    for (v in voices) {
                        val loc = v.locale ?: continue
                        if (!loc.language.equals("tr", ignoreCase = true)) continue
                        val feats = v.features
                        if (feats != null && feats.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue
                        val offlineBonus = if (!v.isNetworkConnectionRequired) 10_000 else 0
                        val score = offlineBonus + v.quality - v.latency
                        if (score > bestScore) {
                            bestScore = score
                            selected = v
                        }
                    }
                    if (selected != null) {
                        engine.voice = selected
                    }
                }
            }
            runCatching {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                engine.setAudioAttributes(attrs)
            }
            runCatching {
                engine.setSpeechRate(speechRate)
                engine.setPitch(pitch)
            }
        }

        fun buildWelcomePhrase(rawDriverName: String): String {
            val spokenName = formatDriverNameForSpeech(rawDriverName)
            return if (spokenName.isBlank()) {
                "Hoş geldiniz."
            } else {
                "Hoş geldiniz, $spokenName."
            }
        }

        fun formatDriverNameForSpeech(rawName: String): String {
            val nfc = Normalizer.normalize(rawName.trim(), Normalizer.Form.NFC)
                .replace("\u0307", "")
            if (nfc.isBlank()) return ""

            val withoutLeadingInitials = LEADING_INITIALS_REGEX.replace(nfc, "").trim()
            if (withoutLeadingInitials.isBlank()) return ""

            val letterTokens = TOKEN_SPLIT_REGEX.split(withoutLeadingInitials)
                .map { token -> token.filter { ch -> ch.isLetter() } }
                .filter { it.isNotBlank() }

            if (letterTokens.isEmpty()) return ""

            if (letterTokens.size >= 3 &&
                letterTokens.all { it.length == 1 } &&
                letterTokens.any { tok -> TURKISH_VOWELS.contains(tok[0]) }
            ) {
                return toTurkishTitleWord(letterTokens.joinToString(""))
            }

            val fullWords = letterTokens.filter { it.length >= 2 }
            if (fullWords.isEmpty()) return ""

            return fullWords
                .map { toTurkishTitleWord(it) }
                .filter { it.isNotBlank() }
                .joinToString(" ")
        }

        fun normalizeTurkishSpeechText(rawText: String): String {
            val nfc = Normalizer.normalize(rawText.trim(), Normalizer.Form.NFC)
                .replace("\u0307", "")
            if (nfc.isBlank()) return ""

            val welcomePrefix = "hoş geldiniz"
            if (nfc.lowercase(TR_LOCALE).startsWith(welcomePrefix)) {
                val remainder = nfc.substring(welcomePrefix.length).trim(' ', ',', '.', '!', ':')
                if (remainder.none { it == '.' } || remainder.length <= 16) {
                    return buildWelcomePhrase(remainder)
                }
            }

            return nfc
                .replace("°C", " derece")
                .split(Regex("\\s+"))
                .joinToString(" ") { token ->
                    val lettersOnly = token.filter { it.isLetter() }
                    if (lettersOnly.length >= 2 &&
                        lettersOnly.all { it.isUpperCase() } &&
                        lettersOnly.any { ch -> TURKISH_VOWELS.contains(ch) }
                    ) {
                        val prefix = token.takeWhile { !it.isLetter() }
                        val suffix = token.takeLastWhile { !it.isLetter() }
                        prefix + toTurkishTitleWord(lettersOnly) + suffix
                    } else {
                        token
                    }
                }
        }

        private fun toTurkishTitleWord(word: String): String {
            val clean = word.trim()
            if (clean.isEmpty()) return ""
            if (clean.none { ch -> TURKISH_VOWELS.contains(ch) }) return ""
            val lower = clean.lowercase(TR_LOCALE)
            return lower.substring(0, 1).uppercase(TR_LOCALE) + lower.substring(1)
        }
    }
}