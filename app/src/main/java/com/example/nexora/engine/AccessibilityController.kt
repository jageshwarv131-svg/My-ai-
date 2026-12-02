package com.example.nexora.engine

import com.example.nexora.service.AccessibilityStatusSnapshot
import com.example.nexora.service.NexoraAccessibilityService
import kotlinx.coroutines.flow.StateFlow

class AccessibilityController {

    val statusFlow: StateFlow<AccessibilityStatusSnapshot> = NexoraAccessibilityService.status

    fun isServiceReady(): Boolean = NexoraAccessibilityService.instance != null

    fun scrollDown(blockSensitiveApps: Boolean): Result<String> {
        val service = NexoraAccessibilityService.instance ?: return notEnabledError()
        service.clearEmergencyStop()
        return service.performScroll(down = true, blockSensitiveApps = blockSensitiveApps)
    }

    fun scrollUp(blockSensitiveApps: Boolean): Result<String> {
        val service = NexoraAccessibilityService.instance ?: return notEnabledError()
        service.clearEmergencyStop()
        return service.performScroll(down = false, blockSensitiveApps = blockSensitiveApps)
    }

    fun swipeLeft(blockSensitiveApps: Boolean): Result<String> {
        val service = NexoraAccessibilityService.instance ?: return notEnabledError()
        service.clearEmergencyStop()
        return service.performHorizontalSwipe(swipeLeft = true, blockSensitiveApps = blockSensitiveApps)
    }

    fun swipeRight(blockSensitiveApps: Boolean): Result<String> {
        val service = NexoraAccessibilityService.instance ?: return notEnabledError()
        service.clearEmergencyStop()
        return service.performHorizontalSwipe(swipeLeft = false, blockSensitiveApps = blockSensitiveApps)
    }

    fun goBack(): Result<String> {
        val service = NexoraAccessibilityService.instance ?: return notEnabledError()
        service.clearEmergencyStop()
        return service.performBack()
    }

    fun goHome(): Result<String> {
        val service = NexoraAccessibilityService.instance ?: return notEnabledError()
        service.clearEmergencyStop()
        return service.performHome()
    }

    fun openRecents(): Result<String> {
        val service = NexoraAccessibilityService.instance ?: return notEnabledError()
        service.clearEmergencyStop()
        return service.performRecents()
    }

    fun openNotificationsPanel(): Result<String> {
        val service = NexoraAccessibilityService.instance ?: return notEnabledError()
        service.clearEmergencyStop()
        return service.performOpenNotificationsShade()
    }

    fun openQuickSettings(): Result<String> {
        val service = NexoraAccessibilityService.instance ?: return notEnabledError()
        service.clearEmergencyStop()
        return service.performOpenQuickSettings()
    }

    fun takeScreenshot(blockSensitiveApps: Boolean): Result<String> {
        val service = NexoraAccessibilityService.instance ?: return notEnabledError()
        service.clearEmergencyStop()
        return service.performTakeScreenshot(blockSensitiveApps = blockSensitiveApps)
    }

    fun tapElement(label: String, blockSensitiveApps: Boolean): Result<String> {
        val service = NexoraAccessibilityService.instance ?: return notEnabledError()
        service.clearEmergencyStop()
        return service.tapElementByLabel(label, blockSensitiveApps = blockSensitiveApps)
    }

    fun typeText(text: String, submit: Boolean, blockSensitiveApps: Boolean): Result<String> {
        val service = NexoraAccessibilityService.instance ?: return notEnabledError()
        service.clearEmergencyStop()
        return service.typeTextInCurrentApp(text, submitAfterTyping = submit, blockSensitiveApps = blockSensitiveApps)
    }

    fun readVisibleScreen(blockSensitiveApps: Boolean): Result<String> {
        val service = NexoraAccessibilityService.instance ?: return notEnabledError()
        service.clearEmergencyStop()
        return service.readSafeScreenSummary(blockSensitiveApps = blockSensitiveApps)
    }

    fun emergencyStop() {
        NexoraAccessibilityService.instance?.emergencyStop()
    }

    private fun notEnabledError(): Result<String> =
        Result.failure(
            IllegalStateException(
                "Nexora Accessibility Service is not enabled. Enable it manually in Android Settings > Accessibility."
            )
        )
}
