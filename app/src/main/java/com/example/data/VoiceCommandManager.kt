package com.example.data

import com.example.data.WelcomeSpeechHelper

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.speech.RecognitionService
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

class VoiceCommandManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onCommandRecognized: (String) -> String
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false
    private var pendingSpeech: String? = null
    private var feedbackHideJob: Job? = null

    var ttsEnabled: Boolean = true

    private val _voiceState = MutableStateFlow(
        VoiceUiState(
            isRecognitionSupported = runCatching {
                SpeechRecognizer.isRecognitionAvailable(context)
            }.getOrDefault(false),
            hasMicPermission = isMicGranted()
        )
    )
    val voiceState: StateFlow<VoiceUiState> = _voiceState.asStateFlow()

    init {
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        runCatching {
            val useGoogleTts = WelcomeSpeechHelper.isGoogleTtsAvailable(context)
            val ttsInitListener = TextToSpeech.OnInitListener { status ->
                if (status == TextToSpeech.SUCCESS) {
                    WelcomeSpeechHelper.configureNaturalTurkishVoice(textToSpeech, speechRate = 0.94f, pitch = 1.06f)
                    isTtsReady = true
                    pendingSpeech?.let { queued ->
                        pendingSpeech = null
                        if (ttsEnabled) {
                            runCatching {
                                textToSpeech?.speak(queued, TextToSpeech.QUEUE_FLUSH, null, "tekbas_voice_fb")
                            }
                        }
                    }
                }
            }
            textToSpeech = if (useGoogleTts) TextToSpeech(context.applicationContext, ttsInitListener, WelcomeSpeechHelper.GOOGLE_TTS_PACKAGE) else TextToSpeech(context.applicationContext, ttsInitListener)
        }
    }

    private fun isMicGranted(): Boolean {
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun checkMicPermission(): Boolean {
        val granted = isMicGranted()
        _voiceState.update { it.copy(hasMicPermission = granted) }
        return granted
    }

    fun buildSpeechIntent(): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Türkçe komut söyleyin...")
        }
    }

    fun canLaunchSpeechActivity(): Boolean {
        return runCatching {
            buildSpeechIntent().resolveActivity(context.packageManager) != null
        }.getOrDefault(false)
    }

    fun startListening() {
        mainHandler.post {
            val hasPerm = checkMicPermission()
            if (!hasPerm) {
                showTemporaryFeedback("Mikrofon izni gerekli", speakOut = false)
                return@post
            }

            val hiddenServices = runCatching {
                val svcIntent = Intent(RecognitionService.SERVICE_INTERFACE)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.queryIntentServices(svcIntent, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.queryIntentServices(svcIntent, 0)
                }
            }.getOrDefault(emptyList())

            val preferredSvc = hiddenServices.firstOrNull {
                it.serviceInfo?.packageName == "com.google.android.tts" ||
                    it.serviceInfo?.packageName == "com.google.android.googlequicksearchbox"
            }?.serviceInfo ?: hiddenServices.firstOrNull()?.serviceInfo

            val available = preferredSvc != null ||
                runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
            _voiceState.update { it.copy(isRecognitionSupported = available) }
            if (!available) {
                showTemporaryFeedback("Cihazda ses motoru yüklü değil — hızlı komutları kullanın", speakOut = false)
                return@post
            }

            // Stop TTS if speaking before listening
            runCatching { textToSpeech?.stop() }
            feedbackHideJob?.cancel()

            destroyRecognizer()
            val recognizer = runCatching {
                if (preferredSvc != null) {
                    SpeechRecognizer.createSpeechRecognizer(
                        context,
                        ComponentName(preferredSvc.packageName, preferredSvc.name)
                    )
                } else {
                    SpeechRecognizer.createSpeechRecognizer(context)
                }
            }.getOrElse {
                runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
            }
            if (recognizer == null) {
                showTemporaryFeedback("Ses tanıma başlatılamadı — hızlı komutları kullanın", speakOut = false)
                return@post
            }
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(createListener())

            val intent = buildSpeechIntent()
            _voiceState.update {
                it.copy(
                    isListening = true,
                    rmsLevel = 0f,
                    partialText = "",
                    lastActionFeedback = null
                )
            }
            runCatching { recognizer.startListening(intent) }
                .onFailure {
                    _voiceState.update { state -> state.copy(isListening = false) }
                    showTemporaryFeedback("Ses dinleme başlatılamadı", speakOut = false)
                }
        }
    }

    fun processSpokenCommand(text: String, speakOut: Boolean = true) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        _voiceState.update {
            it.copy(
                isListening = false,
                rmsLevel = 0f,
                partialText = "",
                lastSpokenText = trimmed
            )
        }
        val feedback = onCommandRecognized(trimmed)
        showTemporaryFeedback(feedback, speakOut = speakOut)
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { speechRecognizer?.stopListening() }
            _voiceState.update { it.copy(isListening = false, rmsLevel = 0f) }
        }
    }

    fun cancelListening() {
        mainHandler.post {
            runCatching { speechRecognizer?.cancel() }
            _voiceState.update {
                it.copy(
                    isListening = false,
                    rmsLevel = 0f,
                    partialText = "",
                    lastActionFeedback = null
                )
            }
        }
    }

    fun dismissFeedback() {
        feedbackHideJob?.cancel()
        _voiceState.update { it.copy(lastActionFeedback = null) }
    }

    private fun createListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _voiceState.update { it.copy(isListening = true, partialText = "Dinleniyor...") }
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _voiceState.update { it.copy(rmsLevel = normalized) }
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _voiceState.update { it.copy(rmsLevel = 0f) }
        }

        override fun onError(error: Int) {
            val msg = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Mikrofondan ses alınamadı"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon izni gerekli"
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Çevrimiçi ses tanıma ağına ulaşılamadı"
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    "Komut algılanamadı, tekrar deneyin"
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                    "Ses servisi meşgul, tekrar deneyin"
                SpeechRecognizer.ERROR_SERVER ->
                    "Ses tanıma sunucusuna ulaşılamadı"
                else -> "Ses tanıma kullanılamıyor — hızlı komutları seçin"
            }
            _voiceState.update { it.copy(isListening = false, rmsLevel = 0f, partialText = "") }
            if (error != SpeechRecognizer.ERROR_CLIENT) {
                showTemporaryFeedback(msg, speakOut = false)
            }
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = matches?.firstOrNull().orEmpty()
            _voiceState.update {
                it.copy(
                    isListening = false,
                    rmsLevel = 0f,
                    partialText = "",
                    lastSpokenText = best
                )
            }
            if (best.isNotBlank()) {
                val feedback = onCommandRecognized(best)
                showTemporaryFeedback(feedback, speakOut = true)
            } else {
                showTemporaryFeedback("Anlayamadım, tekrar söyler misiniz?", speakOut = true)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.takeIf { it.isNotBlank() }
            if (partial != null) {
                _voiceState.update { it.copy(partialText = partial) }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun showTemporaryFeedback(message: String, speakOut: Boolean) {
        _voiceState.update { it.copy(lastActionFeedback = message) }
        if (speakOut && ttsEnabled) {
            if (isTtsReady) {
                runCatching {
                    textToSpeech?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "tekbas_voice_fb")
                }
            } else {
                pendingSpeech = message
            }
        }
        feedbackHideJob?.cancel()
        feedbackHideJob = scope.launch {
            delay(5000L)
            _voiceState.update { it.copy(lastActionFeedback = null) }
        }
    }

    private fun destroyRecognizer() {
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }

    fun release() {
        feedbackHideJob?.cancel()
        mainHandler.post { destroyRecognizer() }
        runCatching {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        }
        textToSpeech = null
    }
}