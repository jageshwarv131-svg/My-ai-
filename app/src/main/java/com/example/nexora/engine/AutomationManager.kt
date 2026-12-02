package com.example.nexora.engine

import com.example.nexora.data.db.CommandHistoryEntity
import com.example.nexora.data.prefs.NexoraPreferences
import com.example.nexora.data.repository.NexoraRepository
import com.example.nexora.service.WakeWordForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class AssistantSessionState(
    val statusLabel: String = "Ready",
    val lastRecognizedCommand: String = "",
    val lastResponseMessage: String = "Tap the mic and speak in Hindi or English.",
    val lastSpokenFallback: String? = "Tap the mic and speak in Hindi or English.",
    val lastCommandSuccess: Boolean? = null,
    val isMediaVolumeZero: Boolean = false,
    val pendingConfirmation: ExecutionOutcome.NeedsConfirmation? = null
)

class AutomationManager(
    val voiceRecognitionManager: VoiceRecognitionManager,
    val speechResponseManager: SpeechResponseManager,
    val commandProcessor: CommandProcessor,
    val commandExecutor: CommandExecutor,
    val permissionManager: PermissionManager,
    val appLauncher: AppLauncher,
    val flashlightController: FlashlightController,
    val volumeController: VolumeController,
    val phoneInfoManager: PhoneInfoManager,
    val accessibilityController: AccessibilityController,
    val repository: NexoraRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _sessionState = MutableStateFlow(
        AssistantSessionState(
            isMediaVolumeZero = speechResponseManager.isMediaVolumeZero()
        )
    )
    val sessionState: StateFlow<AssistantSessionState> = _sessionState.asStateFlow()

    private val _navigationRequests = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val navigationRequests: SharedFlow<String> = _navigationRequests.asSharedFlow()

    init {
        scope.launch {
            repository.ensureDefaultAutomationRules()
        }
        scope.launch {
            repository.preferences.collect { prefs ->
                speechResponseManager.setSpeechRate(prefs.ttsSpeechRate)
                speechResponseManager.setPreferredVoiceName(prefs.selectedVoiceName)
            }
        }
        scope.launch {
            WakeWordForegroundService.wakeEvents.collect { trailingCommand ->
                if (trailingCommand.isNotBlank()) {
                    handleRecognizedOrTypedCommand(trailingCommand)
                } else {
                    startPushToTalk()
                }
            }
        }
    }

    fun refreshVolumeStatus() {
        _sessionState.value = _sessionState.value.copy(
            isMediaVolumeZero = speechResponseManager.isMediaVolumeZero()
        )
    }

    fun startPushToTalk() {
        if (!permissionManager.isMicrophoneGranted()) {
            _sessionState.value = _sessionState.value.copy(
                statusLabel = "Microphone Permission Needed",
                lastResponseMessage = "Please grant Microphone permission so Nexora can listen to your voice.",
                lastSpokenFallback = "Please grant Microphone permission so Nexora can listen to your voice.",
                lastCommandSuccess = false
            )
            return
        }
        speechResponseManager.stop()
        scope.launch {
            val prefs = repository.preferences.first()
            if (prefs.soundCuesEnabled) {
                speechResponseManager.playListeningCue(start = true)
                // Let the brief beep finish & release audio path cleanly before opening mic
                delay(140L)
            } else {
                delay(60L)
            }
            _sessionState.value = _sessionState.value.copy(
                statusLabel = "Listening (${prefs.languageMode.nativeLabel})",
                isMediaVolumeZero = speechResponseManager.isMediaVolumeZero()
            )
            voiceRecognitionManager.startListening(
                languageMode = prefs.languageMode,
                preferOnDevice = prefs.preferOnDeviceSpeech
            ) { recognizedText ->
                if (prefs.soundCuesEnabled) {
                    speechResponseManager.playListeningCue(start = false)
                }
                handleRecognizedOrTypedCommand(recognizedText)
            }
        }
    }

    fun retryVoiceRecognition() {
        if (!permissionManager.isMicrophoneGranted()) return
        speechResponseManager.stop()
        _sessionState.value = _sessionState.value.copy(statusLabel = "Retrying...")
        voiceRecognitionManager.retry()
    }

    fun stopOrCancelListening() {
        voiceRecognitionManager.cancelListening()
        speechResponseManager.stop()
        _sessionState.value = _sessionState.value.copy(statusLabel = "Ready")
    }

    fun emergencyStopAll() {
        voiceRecognitionManager.cancelListening()
        speechResponseManager.stop()
        accessibilityController.emergencyStop()
        _sessionState.value = _sessionState.value.copy(
            statusLabel = "Emergency Stopped",
            pendingConfirmation = null,
            lastResponseMessage = "Emergency stop triggered. Voice recognition, speech output, and accessibility actions halted.",
            lastSpokenFallback = "Emergency stop triggered.",
            lastCommandSuccess = true
        )
    }

    fun handleRecognizedOrTypedCommand(rawCommand: String) {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) return

        scope.launch {
            val prefs: NexoraPreferences = repository.preferences.first()
            val customCommands = repository.getEnabledCustomCommands()
            val installedApps = appLauncher.getLaunchableApps()
            val processed = commandProcessor.process(
                rawInput = trimmed,
                languageMode = prefs.languageMode,
                customCommands = customCommands,
                installedApps = installedApps
            )

            _sessionState.value = _sessionState.value.copy(
                statusLabel = "Executing...",
                lastRecognizedCommand = trimmed,
                pendingConfirmation = null,
                isMediaVolumeZero = speechResponseManager.isMediaVolumeZero()
            )

            val outcome = commandExecutor.execute(processed, bypassConfirmation = false)
            applyOutcome(processed, outcome, prefs)
        }
    }

    fun launchInstalledAppDirect(app: InstalledAppInfo) {
        scope.launch {
            val prefs = repository.preferences.first()
            val res = appLauncher.launchByPackage(app.packageName, app.appName)
            val msg = if (res.success) "Opening ${res.appName} for you." else (res.errorMessage ?: "Failed to launch ${app.appName}.")
            _sessionState.value = _sessionState.value.copy(
                statusLabel = if (res.success) "Completed" else "Action Failed",
                lastRecognizedCommand = "Open ${app.appName}",
                lastResponseMessage = msg,
                lastSpokenFallback = msg,
                lastCommandSuccess = res.success
            )
            repository.logCommand(
                CommandHistoryEntity(
                    rawCommand = "Open ${app.appName}",
                    normalizedCommand = "open ${app.appName.lowercase()}",
                    intentType = "OPEN_APP",
                    responseMessage = msg,
                    isSuccess = res.success,
                    languageTag = "en-IN"
                )
            )
            if (prefs.ttsEnabled) {
                speechResponseManager.speak(msg, preferHindi = false, spokenFallback = msg)
            }
        }
    }

    fun previewVoiceOption(voiceName: String) {
        speechResponseManager.ensureMinimumAudibleMediaVolumeIfZero()
        refreshVolumeStatus()
        speechResponseManager.setPreferredVoiceName(voiceName)
        val isHindiVoice = voiceName.lowercase().startsWith("hi")
        val sample = if (isHindiVoice) {
            "नमस्ते! मैं नेक्सोरा हूँ। बताइए, मैं आपके फोन में क्या मदद करूँ?"
        } else {
            "Hello! I am Nexora, your voice assistant. How can I help you today?"
        }
        speechResponseManager.speak(
            text = sample,
            preferHindi = isHindiVoice,
            spokenFallback = "Hello! I am Nexora, your voice assistant. How can I help you today?"
        )
    }

    fun testAssistantVoice() {
        speechResponseManager.ensureMinimumAudibleMediaVolumeIfZero()
        refreshVolumeStatus()
        val msg = if (speechResponseManager.hindiVoiceAvailable.value) {
            "नमस्ते! मैं नेक्सोरा वॉइस एआई हूँ। आपकी प्राकृतिक आवाज बिल्कुल ठीक काम कर रही है।"
        } else {
            "Hello! I am Nexora Voice AI. Your natural assistant voice output is working clearly."
        }
        val fallback = "Hello! I am Nexora Voice AI. Your natural assistant voice output is working clearly."
        _sessionState.value = _sessionState.value.copy(
            lastResponseMessage = msg,
            lastSpokenFallback = fallback,
            lastCommandSuccess = true
        )
        speechResponseManager.speak(
            text = msg,
            preferHindi = speechResponseManager.hindiVoiceAvailable.value,
            spokenFallback = fallback
        )
    }

    fun confirmPendingAction() {
        val pending = _sessionState.value.pendingConfirmation ?: return
        scope.launch {
            val prefs = repository.preferences.first()
            _sessionState.value = _sessionState.value.copy(
                pendingConfirmation = null,
                statusLabel = "Executing confirmed action..."
            )
            val outcome = commandExecutor.execute(pending.processedCommand, bypassConfirmation = true)
            applyOutcome(pending.processedCommand, outcome, prefs)
        }
    }

    fun dismissPendingAction() {
        val pending = _sessionState.value.pendingConfirmation ?: return
        _sessionState.value = _sessionState.value.copy(
            pendingConfirmation = null,
            statusLabel = "Cancelled",
            lastResponseMessage = "Action \"${pending.actionTitle}\" cancelled.",
            lastSpokenFallback = "Action cancelled.",
            lastCommandSuccess = false
        )
    }

    fun speakLastResponse() {
        speechResponseManager.ensureMinimumAudibleMediaVolumeIfZero()
        refreshVolumeStatus()
        val msg = _sessionState.value.lastResponseMessage
        if (msg.isNotBlank()) {
            speechResponseManager.speak(
                text = msg,
                spokenFallback = _sessionState.value.lastSpokenFallback
            )
        }
    }

    private suspend fun applyOutcome(
        processed: ProcessedCommand,
        outcome: ExecutionOutcome,
        prefs: NexoraPreferences
    ) {
        when (outcome) {
            is ExecutionOutcome.NeedsConfirmation -> {
                _sessionState.value = _sessionState.value.copy(
                    statusLabel = "Awaiting Confirmation",
                    pendingConfirmation = outcome,
                    lastResponseMessage = outcome.actionDescription,
                    lastSpokenFallback = outcome.actionTitle,
                    lastCommandSuccess = null
                )
                if (prefs.ttsEnabled) {
                    speechResponseManager.speak(
                        text = outcome.actionTitle,
                        preferHindi = processed.preferHindiResponse,
                        spokenFallback = outcome.actionTitle
                    )
                }
            }
            is ExecutionOutcome.Completed -> {
                val mediaZero = speechResponseManager.isMediaVolumeZero()
                _sessionState.value = _sessionState.value.copy(
                    statusLabel = if (outcome.success) "Completed" else "Action Failed",
                    lastResponseMessage = outcome.responseMessage,
                    lastSpokenFallback = outcome.spokenFallback,
                    lastCommandSuccess = outcome.success,
                    isMediaVolumeZero = mediaZero,
                    pendingConfirmation = null
                )

                repository.logCommand(
                    CommandHistoryEntity(
                        rawCommand = processed.rawText,
                        normalizedCommand = processed.normalizedText,
                        intentType = outcome.intentType,
                        responseMessage = outcome.responseMessage,
                        isSuccess = outcome.success,
                        languageTag = processed.languageTag
                    )
                )

                val speakRuleEnabled = repository.isRuleEnabled(
                    NexoraRepository.RULE_SPEAK_FEEDBACK,
                    true
                )
                if (prefs.ttsEnabled && speakRuleEnabled) {
                    speechResponseManager.speak(
                        text = outcome.responseMessage,
                        preferHindi = processed.preferHindiResponse,
                        spokenFallback = outcome.spokenFallback
                    )
                }

                outcome.navigateRoute?.let { route ->
                    _navigationRequests.emit(route)
                }
            }
        }
    }
}
