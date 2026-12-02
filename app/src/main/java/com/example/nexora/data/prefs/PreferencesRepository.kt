package com.example.nexora.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nexoraDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexora_prefs")

data class NexoraPreferences(
    val languageMode: LanguageMode = LanguageMode.AUTO_DETECT,
    val onboardingCompleted: Boolean = false,
    val ttsEnabled: Boolean = true,
    val ttsSpeechRate: Float = 0.98f,
    val selectedVoiceName: String = "",
    val soundCuesEnabled: Boolean = true,
    val wakeWordEnabled: Boolean = false,
    val wakeWordPhrase: String = "Hey Nexora",
    val preferOnDeviceSpeech: Boolean = false,
    val confirmSensitiveActions: Boolean = true
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE_MODE = stringPreferencesKey("language_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val TTS_SPEECH_RATE = floatPreferencesKey("tts_speech_rate")
        val SELECTED_VOICE_NAME = stringPreferencesKey("selected_voice_name")
        val SOUND_CUES_ENABLED = booleanPreferencesKey("sound_cues_enabled")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val WAKE_WORD_PHRASE = stringPreferencesKey("wake_word_phrase")
        val PREFER_ON_DEVICE_SPEECH = booleanPreferencesKey("prefer_on_device_speech")
        val CONFIRM_SENSITIVE_ACTIONS = booleanPreferencesKey("confirm_sensitive_actions")
    }

    val preferences: Flow<NexoraPreferences> = context.nexoraDataStore.data.map { prefs ->
        val mode = prefs[Keys.LANGUAGE_MODE]?.let { raw ->
            runCatching { LanguageMode.valueOf(raw) }.getOrNull()
        } ?: LanguageMode.AUTO_DETECT

        NexoraPreferences(
            languageMode = mode,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            ttsSpeechRate = (prefs[Keys.TTS_SPEECH_RATE] ?: 0.98f).coerceIn(0.6f, 1.6f),
            selectedVoiceName = prefs[Keys.SELECTED_VOICE_NAME] ?: "",
            soundCuesEnabled = prefs[Keys.SOUND_CUES_ENABLED] ?: true,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            wakeWordPhrase = prefs[Keys.WAKE_WORD_PHRASE] ?: "Hey Nexora",
            preferOnDeviceSpeech = prefs[Keys.PREFER_ON_DEVICE_SPEECH] ?: false,
            confirmSensitiveActions = prefs[Keys.CONFIRM_SENSITIVE_ACTIONS] ?: true
        )
    }

    suspend fun setLanguageMode(mode: LanguageMode) {
        context.nexoraDataStore.edit { it[Keys.LANGUAGE_MODE] = mode.name }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.nexoraDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.nexoraDataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setTtsSpeechRate(rate: Float) {
        context.nexoraDataStore.edit { it[Keys.TTS_SPEECH_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setSelectedVoiceName(voiceName: String) {
        context.nexoraDataStore.edit { it[Keys.SELECTED_VOICE_NAME] = voiceName }
    }

    suspend fun setSoundCuesEnabled(enabled: Boolean) {
        context.nexoraDataStore.edit { it[Keys.SOUND_CUES_ENABLED] = enabled }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.nexoraDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setWakeWordPhrase(phrase: String) {
        val sanitized = phrase.trim().ifBlank { "Hey Nexora" }
        context.nexoraDataStore.edit { it[Keys.WAKE_WORD_PHRASE] = sanitized }
    }

    suspend fun setPreferOnDeviceSpeech(prefer: Boolean) {
        context.nexoraDataStore.edit { it[Keys.PREFER_ON_DEVICE_SPEECH] = prefer }
    }

    suspend fun setConfirmSensitiveActions(confirm: Boolean) {
        context.nexoraDataStore.edit { it[Keys.CONFIRM_SENSITIVE_ACTIONS] = confirm }
    }
}
