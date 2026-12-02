package com.example.nexora.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class TtsVoiceOption(
    val name: String,
    val displayLabel: String,
    val languageTag: String,
    val quality: Int,
    val isLocal: Boolean
)

class SpeechResponseManager(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _hindiVoiceAvailable = MutableStateFlow(false)
    val hindiVoiceAvailable: StateFlow<Boolean> = _hindiVoiceAvailable.asStateFlow()

    private val _ttsEngineName = MutableStateFlow("Default System TTS")
    val ttsEngineName: StateFlow<String> = _ttsEngineName.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<TtsVoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<TtsVoiceOption>> = _availableVoices.asStateFlow()

    private val _activeVoiceLabel = MutableStateFlow("Auto Natural Voice")
    val activeVoiceLabel: StateFlow<String> = _activeVoiceLabel.asStateFlow()

    private var tts: TextToSpeech? = null
    private var speechRate: Float = 0.98f
    private var preferredVoiceName: String = ""
    private var pendingSpeech: Triple<String, Boolean, String?>? = null
    private var focusRequest: AudioFocusRequest? = null

    init {
        initTtsEngine(preferredEngine = null, allowGoogleFallback = true)
    }

    private fun initTtsEngine(preferredEngine: String?, allowGoogleFallback: Boolean) {
        val listener = TextToSpeech.OnInitListener { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@OnInitListener
                configureAudioAttributes(engine)
                detectHindiAndCatalogVoices(engine)
                engine.setSpeechRate(speechRate)
                engine.setPitch(1.02f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                        abandonAudioFocus()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        abandonAudioFocus()
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                        abandonAudioFocus()
                    }
                })
                _ttsEngineName.value = engine.defaultEngine ?: preferredEngine ?: "System TTS"
                _isReady.value = true

                pendingSpeech?.let { (queuedText, queuedHindi, queuedFallback) ->
                    pendingSpeech = null
                    speak(queuedText, queuedHindi, queuedFallback)
                }
            } else if (allowGoogleFallback && preferredEngine == null) {
                runCatching { tts?.shutdown() }
                tts = null
                initTtsEngine(
                    preferredEngine = "com.google.android.tts",
                    allowGoogleFallback = false
                )
            } else {
                _isReady.value = false
            }
        }

        tts = if (preferredEngine != null) {
            TextToSpeech(appContext, listener, preferredEngine)
        } else {
            TextToSpeech(appContext, listener)
        }
    }

    private fun configureAudioAttributes(engine: TextToSpeech) {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        runCatching { engine.setAudioAttributes(attrs) }
    }

    private fun detectHindiAndCatalogVoices(engine: TextToSpeech) {
        val hiIn = engine.isLanguageAvailable(Locale("hi", "IN"))
        val hiGeneric = engine.isLanguageAvailable(Locale("hi"))
        val voicesList = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())

        val hasHindiVoice = voicesList.any { it.locale.language.equals("hi", ignoreCase = true) }
        _hindiVoiceAvailable.value =
            hiIn >= TextToSpeech.LANG_AVAILABLE ||
            hiGeneric >= TextToSpeech.LANG_AVAILABLE ||
            hasHindiVoice

        val filtered = voicesList
            .filter { voice ->
                val lang = voice.locale.language.lowercase(Locale.ROOT)
                lang == "hi" || lang == "en"
            }
            .sortedWith(
                compareByDescending<Voice> { scoreNaturalVoice(it, targetLang = it.locale.language) }
            )
            .distinctBy { it.name }
            .take(16)
            .map { voice ->
                val langLabel = if (voice.locale.language.equals("hi", true)) "Hindi" else "English (${voice.locale.country.ifBlank { "Global" }})"
                val qualityTag = when {
                    voice.quality >= Voice.QUALITY_VERY_HIGH -> "Natural HD"
                    voice.quality >= Voice.QUALITY_HIGH -> "High Quality"
                    else -> "Standard"
                }
                val offlineTag = if (!voice.isNetworkConnectionRequired) "Offline" else "Online"
                val shortCode = voice.name.substringAfterLast("-").take(10)
                TtsVoiceOption(
                    name = voice.name,
                    displayLabel = "$langLabel • $qualityTag ($offlineTag) [$shortCode]",
                    languageTag = voice.locale.toLanguageTag(),
                    quality = voice.quality,
                    isLocal = !voice.isNetworkConnectionRequired
                )
            }

        _availableVoices.value = filtered
    }

    private fun scoreNaturalVoice(voice: Voice, targetLang: String): Int {
        var score = voice.quality // 100..500
        if (voice.locale.language.equals(targetLang, ignoreCase = true)) score += 300
        if (!voice.isNetworkConnectionRequired) score += 160
        if (voice.locale.country.equals("IN", ignoreCase = true)) score += 90
        val nameLower = voice.name.lowercase(Locale.ROOT)
        if (nameLower.contains("local") || nameLower.contains("neural") || nameLower.contains("natural")) {
            score += 70
        }
        if (nameLower.contains("network")) score -= 40
        return score
    }

    private fun selectBestVoiceForLanguage(engine: TextToSpeech, preferHindi: Boolean): Voice? {
        val voices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        if (voices.isEmpty()) return null

        // If user explicitly picked a voice matching language, honor it first
        if (preferredVoiceName.isNotBlank()) {
            val userVoice = voices.firstOrNull { it.name == preferredVoiceName }
            if (userVoice != null) {
                val targetLang = if (preferHindi) "hi" else "en"
                if (userVoice.locale.language.equals(targetLang, ignoreCase = true) || !preferHindi) {
                    return userVoice
                }
            }
        }

        val targetLang = if (preferHindi) "hi" else "en"
        return voices
            .filter { it.locale.language.equals(targetLang, ignoreCase = true) }
            .maxByOrNull { scoreNaturalVoice(it, targetLang) }
    }

    fun setPreferredVoiceName(voiceName: String) {
        preferredVoiceName = voiceName
    }

    fun isMediaVolumeZero(): Boolean {
        val am = audioManager ?: return false
        return am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
    }

    fun ensureMinimumAudibleMediaVolumeIfZero(): Boolean {
        val am = audioManager ?: return false
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (current == 0) {
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val target = (max * 0.5f).toInt().coerceAtLeast(1)
            runCatching {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
            }
            return true
        }
        return false
    }

    fun playListeningCue(start: Boolean) {
        runCatching {
            val tone = if (start) ToneGenerator.TONE_PROP_BEEP else ToneGenerator.TONE_PROP_ACK
            val generator = ToneGenerator(AudioManager.STREAM_MUSIC, 55)
            generator.startTone(tone, 90)
            mainHandler.postDelayed({ runCatching { generator.release() } }, 150L)
        }
    }

    fun setSpeechRate(rate: Float) {
        speechRate = rate.coerceIn(0.6f, 1.6f)
        tts?.setSpeechRate(speechRate)
    }

    fun speak(
        text: String,
        preferHindi: Boolean = containsDevanagari(text),
        spokenFallback: String? = null
    ) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return

        val textToSpeak = if (containsDevanagari(trimmed) && !_hindiVoiceAvailable.value && !spokenFallback.isNullOrBlank()) {
            spokenFallback.trim()
        } else {
            trimmed
        }

        val shouldUseHindi = preferHindi && _hindiVoiceAvailable.value && containsDevanagari(textToSpeak)

        if (!_isReady.value || tts == null) {
            pendingSpeech = Triple(textToSpeak, shouldUseHindi, spokenFallback)
            return
        }
        speakInternal(textToSpeak, shouldUseHindi)
    }

    private fun speakInternal(text: String, useHindi: Boolean) {
        val engine = tts ?: return
        configureAudioAttributes(engine)
        requestAudioFocus()

        val bestVoice = selectBestVoiceForLanguage(engine, useHindi)
        if (bestVoice != null) {
            runCatching {
                engine.voice = bestVoice
                _activeVoiceLabel.value = "${bestVoice.locale.displayLanguage} (${bestVoice.locale.country.ifBlank { "Auto" }})"
            }
        } else {
            val targetLocale = if (useHindi && _hindiVoiceAvailable.value) {
                Locale("hi", "IN")
            } else {
                val enIn = Locale("en", "IN")
                if (engine.isLanguageAvailable(enIn) >= TextToSpeech.LANG_AVAILABLE) enIn else Locale.US
            }
            val langResult = engine.setLanguage(targetLocale)
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.US)
            }
        }

        engine.setSpeechRate(speechRate)
        engine.setPitch(1.02f)

        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }

        val status = engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
        if (status == TextToSpeech.ERROR) {
            _isSpeaking.value = false
            abandonAudioFocus()
        }
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .build()
            focusRequest = req
            runCatching { am.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                am.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { req -> runCatching { am.abandonAudioFocusRequest(req) } }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.abandonAudioFocus(null) }
        }
    }

    fun stop() {
        pendingSpeech = null
        runCatching { tts?.stop() }
        abandonAudioFocus()
        _isSpeaking.value = false
    }

    fun shutdown() {
        pendingSpeech = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        abandonAudioFocus()
        tts = null
        _isReady.value = false
        _isSpeaking.value = false
    }

    companion object {
        fun containsDevanagari(text: String): Boolean {
            return text.any { ch -> ch in '\u0900'..'\u097F' }
        }
    }
}
