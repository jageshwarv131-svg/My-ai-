package com.example.nexora.engine

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.nexora.data.prefs.LanguageMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class ListeningState {
    data object Idle : ListeningState()
    data object Listening : ListeningState()
    data object Processing : ListeningState()
    data class Error(val code: Int, val message: String) : ListeningState()
}

data class RecognitionCapabilities(
    val isRecognitionAvailable: Boolean,
    val isOnDeviceAvailable: Boolean,
    val activeProviderDescription: String
)

class VoiceRecognitionManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var lastLanguageMode: LanguageMode = LanguageMode.AUTO_DETECT
    private var lastPreferOnDevice: Boolean = false
    private var onFinalResultCallback: ((String) -> Unit)? = null
    private var fallbackAttemptedForSession = false

    private val _listeningState = MutableStateFlow<ListeningState>(ListeningState.Idle)
    val listeningState: StateFlow<ListeningState> = _listeningState.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _usingOnDeviceEngine = MutableStateFlow(false)
    val usingOnDeviceEngine: StateFlow<Boolean> = _usingOnDeviceEngine.asStateFlow()

    fun getCapabilities(): RecognitionCapabilities {
        val standardAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        val onDeviceAvailable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        } else {
            false
        }
        val desc = when {
            onDeviceAvailable -> "On-device + System SpeechRecognizer available"
            standardAvailable -> "System SpeechRecognizer provider available"
            else -> "No inline SpeechRecognizer provider found (System Voice Dialog available)"
        }
        return RecognitionCapabilities(
            isRecognitionAvailable = standardAvailable,
            isOnDeviceAvailable = onDeviceAvailable,
            activeProviderDescription = desc
        )
    }

    fun buildSystemVoiceDialogIntent(languageMode: LanguageMode): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in Hindi or English to NEXORA")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            when (languageMode) {
                LanguageMode.HINDI -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                LanguageMode.ENGLISH -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                LanguageMode.AUTO_DETECT -> {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                    putExtra("android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES", arrayOf("en-IN", "en-US"))
                }
            }
        }
    }

    fun startListening(
        languageMode: LanguageMode,
        preferOnDevice: Boolean,
        onResult: (String) -> Unit
    ) {
        lastLanguageMode = languageMode
        lastPreferOnDevice = preferOnDevice
        onFinalResultCallback = onResult
        fallbackAttemptedForSession = false

        mainHandler.post {
            startInternal(
                languageMode = languageMode,
                forceStandardRecognizer = !preferOnDevice
            )
        }
    }

    private fun startInternal(
        languageMode: LanguageMode,
        forceStandardRecognizer: Boolean
    ) {
        val caps = getCapabilities()
        if (!caps.isRecognitionAvailable && !caps.isOnDeviceAvailable) {
            _listeningState.value = ListeningState.Error(
                code = SpeechRecognizer.ERROR_CLIENT,
                message = "No inline speech service found. Tap System Voice Mic to speak."
            )
            return
        }

        destroyInternal()

        val useOnDevice = !forceStandardRecognizer &&
            caps.isOnDeviceAvailable &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        val recognizer = runCatching {
            if (useOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                _usingOnDeviceEngine.value = true
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                _usingOnDeviceEngine.value = false
                SpeechRecognizer.createSpeechRecognizer(context)
            }
        }.getOrElse {
            _usingOnDeviceEngine.value = false
            SpeechRecognizer.createSpeechRecognizer(context)
        }

        speechRecognizer = recognizer
        _partialText.value = ""
        _rmsLevel.value = 0f

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _listeningState.value = ListeningState.Listening
            }

            override fun onBeginningOfSpeech() {
                _listeningState.value = ListeningState.Listening
            }

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                _rmsLevel.value = normalized
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _listeningState.value = ListeningState.Processing
                _rmsLevel.value = 0.1f
            }

            override fun onError(error: Int) {
                _rmsLevel.value = 0f
                // Auto-retry or fallback on busy / unavailable
                if (!fallbackAttemptedForSession &&
                    (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                        error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                        error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                        error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_SERVER)
                ) {
                    fallbackAttemptedForSession = true
                    mainHandler.postDelayed({
                        destroyInternal()
                        startInternal(languageMode = languageMode, forceStandardRecognizer = true)
                    }, 350L)
                    return
                }
                val msg = mapErrorMessage(error)
                _listeningState.value = ListeningState.Error(error, msg)
            }

            override fun onResults(results: Bundle?) {
                _rmsLevel.value = 0f
                val candidates = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                val recognized = candidates.firstOrNull()?.trim().orEmpty()
                _listeningState.value = ListeningState.Idle
                if (recognized.isBlank()) {
                    _listeningState.value = ListeningState.Error(
                        SpeechRecognizer.ERROR_NO_MATCH,
                        "Didn't catch any speech. Tap Retry or System Mic."
                    )
                } else {
                    _partialText.value = recognized
                    onFinalResultCallback?.invoke(recognized)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    _partialText.value = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)

            when (languageMode) {
                LanguageMode.HINDI -> {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
                }
                LanguageMode.ENGLISH -> {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-IN")
                }
                LanguageMode.AUTO_DETECT -> {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                    putExtra("android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES", arrayOf("en-IN", "en-US"))
                }
            }
        }

        _listeningState.value = ListeningState.Listening
        runCatching {
            recognizer.startListening(intent)
        }.onFailure { ex ->
            _listeningState.value = ListeningState.Error(
                SpeechRecognizer.ERROR_CLIENT,
                ex.localizedMessage ?: "Failed to start speech recognizer."
            )
        }
    }

    fun retry() {
        val cb = onFinalResultCallback ?: return
        startListening(lastLanguageMode, lastPreferOnDevice, cb)
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { speechRecognizer?.stopListening() }
            _rmsLevel.value = 0f
        }
    }

    fun cancelListening() {
        mainHandler.post {
            destroyInternal()
            _rmsLevel.value = 0f
            _partialText.value = ""
            _listeningState.value = ListeningState.Idle
        }
    }

    fun clearError() {
        if (_listeningState.value is ListeningState.Error) {
            _listeningState.value = ListeningState.Idle
        }
    }

    private fun destroyInternal() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    private fun mapErrorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio recording error."
        SpeechRecognizer.ERROR_CLIENT -> "Speech client reset. Try Retry or System Mic."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required to listen."
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Speech network unreachable. Try System Mic or enable offline Hindi/English voice pack."
        SpeechRecognizer.ERROR_NO_MATCH -> "Could not recognize speech clearly. Tap Retry or System Mic."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Wait a second and retry."
        SpeechRecognizer.ERROR_SERVER -> "Speech provider returned an error. Try System Mic."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap Retry when ready."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "Selected offline speech language pack unavailable. Switching to system provider or use System Mic."
        else -> "Speech recognition error (code $error)."
    }
}
