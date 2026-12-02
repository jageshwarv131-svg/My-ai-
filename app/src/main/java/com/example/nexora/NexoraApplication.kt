package com.example.nexora

import android.app.Application
import com.example.nexora.data.db.NexoraDatabase
import com.example.nexora.data.prefs.PreferencesRepository
import com.example.nexora.data.repository.NexoraRepository
import com.example.nexora.engine.AccessibilityController
import com.example.nexora.engine.AppLauncher
import com.example.nexora.engine.AutomationManager
import com.example.nexora.engine.CommandExecutor
import com.example.nexora.engine.CommandProcessor
import com.example.nexora.engine.FlashlightController
import com.example.nexora.engine.PermissionManager
import com.example.nexora.engine.PhoneInfoManager
import com.example.nexora.engine.SpeechResponseManager
import com.example.nexora.engine.VoiceRecognitionManager
import com.example.nexora.engine.VolumeController

class AppContainer(application: Application) {
    private val database = NexoraDatabase.getInstance(application)
    private val preferencesRepository = PreferencesRepository(application)

    val repository = NexoraRepository(
        historyDao = database.commandHistoryDao(),
        customCommandDao = database.customCommandDao(),
        automationRuleDao = database.automationRuleDao(),
        preferencesRepository = preferencesRepository
    )

    val permissionManager = PermissionManager(application)
    val appLauncher = AppLauncher(application)
    val flashlightController = FlashlightController(application)
    val volumeController = VolumeController(application)
    val phoneInfoManager = PhoneInfoManager(application)
    val accessibilityController = AccessibilityController()
    val voiceRecognitionManager = VoiceRecognitionManager(application)
    val speechResponseManager = SpeechResponseManager(application)
    val commandProcessor = CommandProcessor()

    val commandExecutor = CommandExecutor(
        appLauncher = appLauncher,
        flashlightController = flashlightController,
        volumeController = volumeController,
        phoneInfoManager = phoneInfoManager,
        accessibilityController = accessibilityController,
        permissionManager = permissionManager,
        repository = repository
    )

    val automationManager = AutomationManager(
        voiceRecognitionManager = voiceRecognitionManager,
        speechResponseManager = speechResponseManager,
        commandProcessor = commandProcessor,
        commandExecutor = commandExecutor,
        permissionManager = permissionManager,
        appLauncher = appLauncher,
        flashlightController = flashlightController,
        volumeController = volumeController,
        phoneInfoManager = phoneInfoManager,
        accessibilityController = accessibilityController,
        repository = repository
    )
}

class NexoraApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
