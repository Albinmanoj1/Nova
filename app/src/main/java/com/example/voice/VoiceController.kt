package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.ai.LanguageMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "VoiceController"

enum class VoiceListeningState {
    IDLE,
    LISTENING,
    WAKE_STANDBY,
    SPEAKING,
    ERROR
}

class VoiceController(
    context: Context,
    private val onFinalTranscript: (String) -> Unit,
    private val onWakeWordDetected: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var malayalamTtsAvailable = false

    private val _listeningState = MutableStateFlow(VoiceListeningState.IDLE)
    val listeningState: StateFlow<VoiceListeningState> = _listeningState.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _voiceStatusMessage = MutableStateFlow("")
    val voiceStatusMessage: StateFlow<String> = _voiceStatusMessage.asStateFlow()

    private val _malayalamVoiceReady = MutableStateFlow(false)
    val malayalamVoiceReady: StateFlow<Boolean> = _malayalamVoiceReady.asStateFlow()

    private var wakeModeActive = false
    private var activeWakeWords = listOf("hey nova", "ഹേ നോവ", "jarvis", "ജാർവിസ്")
    private var activeLanguageMode = LanguageMode.AUTO
    private var activeOfflinePrefer = false

    init {
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                val mlResult = tts?.isLanguageAvailable(Locale("ml", "IN")) ?: TextToSpeech.LANG_NOT_SUPPORTED
                malayalamTtsAvailable = mlResult >= TextToSpeech.LANG_AVAILABLE
                _malayalamVoiceReady.value = malayalamTtsAvailable
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _listeningState.value = VoiceListeningState.SPEAKING
                    }

                    override fun onDone(utteranceId: String?) {
                        if (_listeningState.value == VoiceListeningState.SPEAKING) {
                            _listeningState.value = VoiceListeningState.IDLE
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (_listeningState.value == VoiceListeningState.SPEAKING) {
                            _listeningState.value = VoiceListeningState.IDLE
                        }
                    }
                })
            } else {
                Log.w(TAG, "TextToSpeech init failed with status=$status")
            }
        }
    }

    fun isSpeechRecognitionAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(appContext)
    }

    fun startListening(
        languageMode: LanguageMode,
        preferOffline: Boolean,
        wakeStandby: Boolean = false,
        wakeWords: List<String> = activeWakeWords
    ) {
        activeLanguageMode = languageMode
        activeOfflinePrefer = preferOffline
        wakeModeActive = wakeStandby
        activeWakeWords = wakeWords.filter { it.isNotBlank() }.map { it.lowercase() }

        if (!isSpeechRecognitionAvailable()) {
            _listeningState.value = VoiceListeningState.ERROR
            _voiceStatusMessage.value = "Speech recognition service unavailable on this device. Use the text command bar below."
            return
        }

        try {
            tts?.stop()
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                setRecognitionListener(createRecognitionListener())
            }

            val localeTag = when (languageMode) {
                LanguageMode.MALAYALAM -> "ml-IN"
                LanguageMode.ENGLISH -> "en-IN"
                LanguageMode.AUTO -> "en-IN"
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                if (preferOffline) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }

            _partialTranscript.value = ""
            _voiceStatusMessage.value = if (wakeStandby) {
                "Hands-free wake listener active (${activeWakeWords.firstOrNull() ?: "Hey Nova"})"
            } else {
                "Listening ($localeTag)..."
            }
            _listeningState.value = if (wakeStandby) VoiceListeningState.WAKE_STANDBY else VoiceListeningState.LISTENING
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            _listeningState.value = VoiceListeningState.ERROR
            _voiceStatusMessage.value = e.localizedMessage ?: "Unable to start microphone."
        }
    }

    fun stopListening() {
        wakeModeActive = false
        _audioLevel.value = 0f
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping SpeechRecognizer", e)
        }
        _listeningState.value = VoiceListeningState.IDLE
    }

    fun speak(text: String, languageCode: String) {
        if (!ttsReady || text.isBlank()) return
        try {
            val targetLocale = if (languageCode == "ml" && malayalamTtsAvailable) {
                Locale("ml", "IN")
            } else {
                Locale("en", "IN")
            }
            tts?.language = targetLocale
            tts?.setSpeechRate(1.0f)
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nova_${System.currentTimeMillis()}")
        } catch (e: Exception) {
            Log.e(TAG, "TTS speak failed", e)
        }
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        if (_listeningState.value == VoiceListeningState.SPEAKING) {
            _listeningState.value = VoiceListeningState.IDLE
        }
    }

    private fun createRecognitionListener(): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _voiceStatusMessage.value = if (wakeModeActive) "Wake listener ready" else "Listening..."
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                // Normalize [-2..10] dB into [0f..1f] for orb animation
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _audioLevel.value = normalized
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _audioLevel.value = 0f
            }

            override fun onError(error: Int) {
                _audioLevel.value = 0f
                val message = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                    SpeechRecognizer.ERROR_NETWORK -> "Speech network error (try Offline mode or text bar)"
                    SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized"
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected"
                    else -> "Voice recognition unavailable ($error)"
                }
                if (wakeModeActive && (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)) {
                    // Continue hands-free loop quietly
                    startListening(activeLanguageMode, activeOfflinePrefer, wakeStandby = true, wakeWords = activeWakeWords)
                } else {
                    _listeningState.value = VoiceListeningState.ERROR
                    _voiceStatusMessage.value = message
                }
            }

            override fun onResults(results: Bundle?) {
                _audioLevel.value = 0f
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val best = matches.firstOrNull().orEmpty().trim()
                _partialTranscript.value = best
                if (best.isBlank()) {
                    _listeningState.value = VoiceListeningState.IDLE
                    return
                }

                if (wakeModeActive) {
                    val lower = best.lowercase()
                    val matchedWake = activeWakeWords.firstOrNull { lower.contains(it) }
                    if (matchedWake != null) {
                        val stripped = best.replace(Regex("(?i)${Regex.escape(matchedWake)}"), "").trim()
                        _listeningState.value = VoiceListeningState.IDLE
                        if (stripped.isNotBlank()) {
                            onFinalTranscript(stripped)
                        } else {
                            onWakeWordDetected(matchedWake)
                        }
                    } else {
                        startListening(activeLanguageMode, activeOfflinePrefer, wakeStandby = true, wakeWords = activeWakeWords)
                    }
                } else {
                    _listeningState.value = VoiceListeningState.IDLE
                    onFinalTranscript(best)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    _partialTranscript.value = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
    }

    fun release() {
        try {
            speechRecognizer?.destroy()
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
    }
}
