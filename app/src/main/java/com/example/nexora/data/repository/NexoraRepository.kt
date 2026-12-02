package com.example.nexora.data.repository

import com.example.nexora.data.db.AutomationRuleDao
import com.example.nexora.data.db.AutomationRuleEntity
import com.example.nexora.data.db.CommandHistoryDao
import com.example.nexora.data.db.CommandHistoryEntity
import com.example.nexora.data.db.CustomCommandDao
import com.example.nexora.data.db.CustomCommandEntity
import com.example.nexora.data.prefs.LanguageMode
import com.example.nexora.data.prefs.NexoraPreferences
import com.example.nexora.data.prefs.PreferencesRepository
import kotlinx.coroutines.flow.Flow

class NexoraRepository(
    private val historyDao: CommandHistoryDao,
    private val customCommandDao: CustomCommandDao,
    private val automationRuleDao: AutomationRuleDao,
    private val preferencesRepository: PreferencesRepository
) {
    val preferences: Flow<NexoraPreferences> = preferencesRepository.preferences
    val allHistory: Flow<List<CommandHistoryEntity>> = historyDao.getAllHistory()
    val recentHistory: Flow<List<CommandHistoryEntity>> = historyDao.getRecentHistory(4)
    val customCommands: Flow<List<CustomCommandEntity>> = customCommandDao.getAllCustomCommands()
    val automationRules: Flow<List<AutomationRuleEntity>> = automationRuleDao.getAllRules()

    suspend fun ensureDefaultAutomationRules() {
        automationRuleDao.insertAllIgnore(
            listOf(
                AutomationRuleEntity(
                    ruleKey = RULE_BLOCK_SENSITIVE_APPS,
                    title = "Block Banking, UPI & OTP Automation",
                    description = "Prevents accessibility gestures or screen reading on payment, banking, password, and OTP screens.",
                    isEnabled = true,
                    requiresConfirmation = false
                ),
                AutomationRuleEntity(
                    ruleKey = RULE_CONFIRM_SCREEN_ACTIONS,
                    title = "Confirm Sensitive Voice Actions",
                    description = "Asks confirmation before tapping UI labels, capturing screenshots, or reading notifications.",
                    isEnabled = true,
                    requiresConfirmation = true
                ),
                AutomationRuleEntity(
                    ruleKey = RULE_SPEAK_FEEDBACK,
                    title = "Bilingual Spoken Feedback",
                    description = "Speaks real action status in Hindi or English using Android TextToSpeech.",
                    isEnabled = true,
                    requiresConfirmation = false
                )
            )
        )
    }

    suspend fun logCommand(entry: CommandHistoryEntity) {
        historyDao.insert(entry)
    }

    suspend fun deleteHistoryItem(id: Long) = historyDao.deleteById(id)

    suspend fun clearHistory() = historyDao.clearAll()

    suspend fun getEnabledCustomCommands(): List<CustomCommandEntity> =
        customCommandDao.getEnabledCustomCommandsSnapshot()

    suspend fun saveCustomCommand(command: CustomCommandEntity) {
        customCommandDao.insert(command)
    }

    suspend fun updateCustomCommand(command: CustomCommandEntity) {
        customCommandDao.update(command)
    }

    suspend fun deleteCustomCommand(id: Long) {
        customCommandDao.deleteById(id)
    }

    suspend fun toggleAutomationRule(rule: AutomationRuleEntity, enabled: Boolean) {
        automationRuleDao.upsert(rule.copy(isEnabled = enabled))
    }

    suspend fun isRuleEnabled(ruleKey: String, default: Boolean = true): Boolean {
        return automationRuleDao.getRuleByKey(ruleKey)?.isEnabled ?: default
    }

    suspend fun setLanguageMode(mode: LanguageMode) = preferencesRepository.setLanguageMode(mode)
    suspend fun setOnboardingCompleted(done: Boolean) = preferencesRepository.setOnboardingCompleted(done)
    suspend fun setTtsEnabled(enabled: Boolean) = preferencesRepository.setTtsEnabled(enabled)
    suspend fun setTtsSpeechRate(rate: Float) = preferencesRepository.setTtsSpeechRate(rate)
    suspend fun setSelectedVoiceName(voiceName: String) = preferencesRepository.setSelectedVoiceName(voiceName)
    suspend fun setSoundCuesEnabled(enabled: Boolean) = preferencesRepository.setSoundCuesEnabled(enabled)
    suspend fun setWakeWordEnabled(enabled: Boolean) = preferencesRepository.setWakeWordEnabled(enabled)
    suspend fun setWakeWordPhrase(phrase: String) = preferencesRepository.setWakeWordPhrase(phrase)
    suspend fun setPreferOnDeviceSpeech(prefer: Boolean) = preferencesRepository.setPreferOnDeviceSpeech(prefer)
    suspend fun setConfirmSensitiveActions(confirm: Boolean) = preferencesRepository.setConfirmSensitiveActions(confirm)

    companion object {
        const val RULE_BLOCK_SENSITIVE_APPS = "block_sensitive_apps"
        const val RULE_CONFIRM_SCREEN_ACTIONS = "confirm_screen_actions"
        const val RULE_SPEAK_FEEDBACK = "speak_feedback"
    }
}
