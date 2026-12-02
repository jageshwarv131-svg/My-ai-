package com.example.nexora.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.nexora.AppContainer
import com.example.nexora.data.db.AutomationRuleEntity
import com.example.nexora.data.db.CommandHistoryEntity
import com.example.nexora.data.db.CustomCommandEntity
import com.example.nexora.data.prefs.LanguageMode
import com.example.nexora.data.prefs.NexoraPreferences
import com.example.nexora.engine.AssistantSessionState
import com.example.nexora.engine.InstalledAppInfo
import com.example.nexora.engine.ListeningState
import com.example.nexora.engine.PermissionAudit
import com.example.nexora.engine.RecognitionCapabilities
import com.example.nexora.engine.TtsVoiceOption
import com.example.nexora.service.AccessibilityStatusSnapshot
import com.example.nexora.service.CapturedNotification
import com.example.nexora.service.NexoraNotificationListenerService
import com.example.nexora.service.WakeWordForegroundService
import com.example.nexora.service.WakeWordServiceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NexoraViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val automationManager = container.automationManager
    private val repository = container.repository

    val preferences: StateFlow<NexoraPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NexoraPreferences())

    val sessionState: StateFlow<AssistantSessionState> = automationManager.sessionState
    val listeningState: StateFlow<ListeningState> = automationManager.voiceRecognitionManager.listeningState
    val rmsLevel: StateFlow<Float> = automationManager.voiceRecognitionManager.rmsLevel
    val partialText: StateFlow<String> = automationManager.voiceRecognitionManager.partialText
    val usingOnDeviceSpeech: StateFlow<Boolean> = automationManager.voiceRecognitionManager.usingOnDeviceEngine
    val isSpeaking: StateFlow<Boolean> = automationManager.speechResponseManager.isSpeaking
    val ttsReady: StateFlow<Boolean> = automationManager.speechResponseManager.isReady
    val hindiTtsAvailable: StateFlow<Boolean> = automationManager.speechResponseManager.hindiVoiceAvailable
    val availableVoices: StateFlow<List<TtsVoiceOption>> = automationManager.speechResponseManager.availableVoices
    val activeVoiceLabel: StateFlow<String> = automationManager.speechResponseManager.activeVoiceLabel
    val isTorchOn: StateFlow<Boolean> = automationManager.flashlightController.isTorchOn
    val accessibilityStatus: StateFlow<AccessibilityStatusSnapshot> = automationManager.accessibilityController.statusFlow
    val wakeWordState: StateFlow<WakeWordServiceState> = WakeWordForegroundService.state
    val notifications: StateFlow<List<CapturedNotification>> = NexoraNotificationListenerService.notifications
    val navigationRequests = automationManager.navigationRequests

    val recentHistory: StateFlow<List<CommandHistoryEntity>> = repository.recentHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allHistory: StateFlow<List<CommandHistoryEntity>> = repository.allHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customCommands: StateFlow<List<CustomCommandEntity>> = repository.customCommands
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val automationRules: StateFlow<List<AutomationRuleEntity>> = repository.automationRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _permissionAudit = MutableStateFlow(automationManager.permissionManager.audit())
    val permissionAudit: StateFlow<PermissionAudit> = _permissionAudit.asStateFlow()

    private val _recognitionCapabilities = MutableStateFlow(
        automationManager.voiceRecognitionManager.getCapabilities()
    )
    val recognitionCapabilities: StateFlow<RecognitionCapabilities> = _recognitionCapabilities.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    init {
        refreshSystemAudit()
        loadInstalledApps()
    }

    fun refreshSystemAudit() {
        _permissionAudit.value = automationManager.permissionManager.audit()
        _recognitionCapabilities.value = automationManager.voiceRecognitionManager.getCapabilities()
        automationManager.refreshVolumeStatus()
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = automationManager.appLauncher.getLaunchableApps()
        }
    }

    fun onMicButtonTapped() {
        when (listeningState.value) {
            is ListeningState.Listening,
            is ListeningState.Processing -> automationManager.stopOrCancelListening()
            is ListeningState.Error,
            is ListeningState.Idle -> automationManager.startPushToTalk()
        }
    }

    fun retryVoiceListening() = automationManager.retryVoiceRecognition()
    fun cancelVoiceListening() = automationManager.stopOrCancelListening()
    fun clearListeningError() = automationManager.voiceRecognitionManager.clearError()
    fun submitTextCommand(command: String) = automationManager.handleRecognizedOrTypedCommand(command)
    fun launchInstalledApp(app: InstalledAppInfo) = automationManager.launchInstalledAppDirect(app)
    fun testAssistantVoice() = automationManager.testAssistantVoice()
    fun confirmPendingAction() = automationManager.confirmPendingAction()
    fun dismissPendingAction() = automationManager.dismissPendingAction()
    fun speakLastResponse() = automationManager.speakLastResponse()
    fun stopSpeaking() = automationManager.speechResponseManager.stop()
    fun emergencyStop() = automationManager.emergencyStopAll()

    fun toggleFlashlightQuick() = submitTextCommand(
        if (isTorchOn.value) "Turn off flashlight" else "Turn on flashlight"
    )

    fun setLanguageMode(mode: LanguageMode) {
        viewModelScope.launch { repository.setLanguageMode(mode) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { repository.setOnboardingCompleted(true) }
    }

    fun setTtsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setTtsEnabled(enabled) }
        if (!enabled) automationManager.speechResponseManager.stop()
    }

    fun setTtsSpeechRate(rate: Float) {
        viewModelScope.launch { repository.setTtsSpeechRate(rate) }
    }

    fun setSelectedVoiceName(voiceName: String) {
        viewModelScope.launch { repository.setSelectedVoiceName(voiceName) }
        if (voiceName.isNotBlank()) {
            automationManager.previewVoiceOption(voiceName)
        } else {
            automationManager.testAssistantVoice()
        }
    }

    fun buildSystemVoiceDialogIntent() =
        automationManager.voiceRecognitionManager.buildSystemVoiceDialogIntent(preferences.value.languageMode)

    fun setSoundCuesEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setSoundCuesEnabled(enabled) }
    }

    fun setPreferOnDeviceSpeech(prefer: Boolean) {
        viewModelScope.launch { repository.setPreferOnDeviceSpeech(prefer) }
    }

    fun setConfirmSensitiveActions(confirm: Boolean) {
        viewModelScope.launch { repository.setConfirmSensitiveActions(confirm) }
    }

    fun setWakeWordPhrase(phrase: String) {
        viewModelScope.launch { repository.setWakeWordPhrase(phrase) }
    }

    fun toggleWakeWordService(context: Context, enable: Boolean) {
        viewModelScope.launch {
            repository.setWakeWordEnabled(enable)
            if (enable) {
                WakeWordForegroundService.start(context)
            } else {
                WakeWordForegroundService.stop(context)
            }
        }
    }

    fun toggleAutomationRule(rule: AutomationRuleEntity, enabled: Boolean) {
        viewModelScope.launch { repository.toggleAutomationRule(rule, enabled) }
    }

    fun saveCustomCommand(command: CustomCommandEntity) {
        viewModelScope.launch { repository.saveCustomCommand(command) }
    }

    fun toggleCustomCommand(command: CustomCommandEntity, enabled: Boolean) {
        viewModelScope.launch { repository.updateCustomCommand(command.copy(isEnabled = enabled)) }
    }

    fun deleteCustomCommand(id: Long) {
        viewModelScope.launch { repository.deleteCustomCommand(id) }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteHistoryItem(id) }
    }

    fun clearHistory() {
        viewModelScope.launch { repository.clearHistory() }
    }

    fun clearNotificationBuffer() {
        NexoraNotificationListenerService.clearLocalBuffer()
    }

    fun getPermissionManager() = automationManager.permissionManager

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NexoraViewModel(container) as T
        }
    }
}
