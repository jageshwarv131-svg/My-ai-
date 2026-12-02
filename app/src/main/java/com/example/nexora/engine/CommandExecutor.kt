package com.example.nexora.engine

import com.example.nexora.data.repository.NexoraRepository
import com.example.nexora.service.NexoraNotificationListenerService
import kotlinx.coroutines.delay

sealed class ExecutionOutcome {
    data class Completed(
        val success: Boolean,
        val intentType: String,
        val responseMessage: String,
        val spokenFallback: String? = null,
        val navigateRoute: String? = null
    ) : ExecutionOutcome()

    data class NeedsConfirmation(
        val processedCommand: ProcessedCommand,
        val actionTitle: String,
        val actionDescription: String
    ) : ExecutionOutcome()
}

class CommandExecutor(
    private val appLauncher: AppLauncher,
    private val flashlightController: FlashlightController,
    private val volumeController: VolumeController,
    private val phoneInfoManager: PhoneInfoManager,
    private val accessibilityController: AccessibilityController,
    private val permissionManager: PermissionManager,
    private val repository: NexoraRepository
) {

    suspend fun execute(
        command: ProcessedCommand,
        bypassConfirmation: Boolean = false
    ): ExecutionOutcome {
        val confirmSensitive = !bypassConfirmation &&
            repository.isRuleEnabled(NexoraRepository.RULE_CONFIRM_SCREEN_ACTIONS, true)
        val blockSensitiveApps = repository.isRuleEnabled(
            NexoraRepository.RULE_BLOCK_SENSITIVE_APPS,
            true
        )

        if (confirmSensitive && isSensitiveIntent(command.intent)) {
            val (title, desc) = describeConfirmation(command.intent, command.preferHindiResponse)
            return ExecutionOutcome.NeedsConfirmation(
                processedCommand = command,
                actionTitle = title,
                actionDescription = desc
            )
        }

        return executeSingleOrCompound(
            intent = command.intent,
            hi = command.preferHindiResponse,
            blockSensitiveApps = blockSensitiveApps
        )
    }

    private suspend fun executeSingleOrCompound(
        intent: VoiceIntent,
        hi: Boolean,
        blockSensitiveApps: Boolean
    ): ExecutionOutcome {
        if (intent is VoiceIntent.CompoundSteps) {
            val messages = mutableListOf<String>()
            val fallbacks = mutableListOf<String>()
            var allOk = true

            intent.steps.forEachIndexed { idx, step ->
                val stepOutcome = executeSingleOrCompound(step, hi, blockSensitiveApps)
                if (stepOutcome is ExecutionOutcome.Completed) {
                    if (!stepOutcome.success) allOk = false
                    messages += stepOutcome.responseMessage
                    fallbacks += (stepOutcome.spokenFallback ?: stepOutcome.responseMessage)
                    if (idx == 0 && step is VoiceIntent.OpenApp && stepOutcome.success) {
                        // Allow the launched app window to settle before running follow-up in-app action
                        delay(900L)
                    }
                }
            }
            return ExecutionOutcome.Completed(
                success = allOk,
                intentType = "COMPOUND_ACTION",
                responseMessage = messages.joinToString(" "),
                spokenFallback = fallbacks.joinToString(" ")
            )
        }

        return when (intent) {
            is VoiceIntent.CustomMatch -> executeCustomCommand(intent, hi)

            is VoiceIntent.OpenApp -> {
                val res = appLauncher.findAndLaunchApp(intent.appQuery)
                if (res.success) {
                    val en = "Sure, opening ${res.appName} for you."
                    ExecutionOutcome.Completed(
                        success = true,
                        intentType = "OPEN_APP",
                        responseMessage = if (hi) "जी बिल्कुल, ${res.appName} खोल रही हूँ।" else en,
                        spokenFallback = en
                    )
                } else {
                    val err = res.errorMessage ?: "Could not open app."
                    ExecutionOutcome.Completed(
                        success = false,
                        intentType = "OPEN_APP",
                        responseMessage = err,
                        spokenFallback = err
                    )
                }
            }

            is VoiceIntent.WhatsAppMessage -> {
                val res = appLauncher.sendWhatsAppMessage(intent.message, intent.phoneNumber)
                if (res.success) {
                    val en = "Opening ${res.appName} to send your message."
                    ExecutionOutcome.Completed(
                        true,
                        "WHATSAPP_MESSAGE",
                        if (hi) "आपका मैसेज भेजने के लिए ${res.appName} खोल रही हूँ।" else en,
                        spokenFallback = en
                    )
                } else {
                    ExecutionOutcome.Completed(
                        false,
                        "WHATSAPP_MESSAGE",
                        res.errorMessage ?: "Could not open WhatsApp."
                    )
                }
            }

            is VoiceIntent.OpenCamera -> {
                val res = phoneInfoManager.openCamera()
                res.fold(
                    onSuccess = {
                        val en = "Opening Camera now."
                        ExecutionOutcome.Completed(
                            true,
                            "OPEN_CAMERA",
                            if (hi) "कैमरा खोल रही हूँ।" else en,
                            spokenFallback = en
                        )
                    },
                    onFailure = { err ->
                        val fallback = appLauncher.findAndLaunchApp("camera")
                        if (fallback.success) {
                            val en = "Opening ${fallback.appName}."
                            ExecutionOutcome.Completed(
                                true,
                                "OPEN_CAMERA",
                                if (hi) "${fallback.appName} खोल रही हूँ।" else en,
                                spokenFallback = en
                            )
                        } else {
                            ExecutionOutcome.Completed(
                                false,
                                "OPEN_CAMERA",
                                err.localizedMessage ?: "Camera unavailable."
                            )
                        }
                    }
                )
            }

            is VoiceIntent.DialNumber -> {
                val res = phoneInfoManager.openDialer(intent.phoneNumber)
                res.fold(
                    onSuccess = { num ->
                        val en = "Opening phone dialer for $num."
                        ExecutionOutcome.Completed(
                            true,
                            "DIAL_NUMBER",
                            if (hi) "$num के लिए डायलर खोल रही हूँ।" else en,
                            spokenFallback = en
                        )
                    },
                    onFailure = { err ->
                        ExecutionOutcome.Completed(
                            false,
                            "DIAL_NUMBER",
                            err.localizedMessage ?: "Could not open dialer."
                        )
                    }
                )
            }

            is VoiceIntent.SearchYouTube -> {
                val res = phoneInfoManager.searchYouTube(intent.query)
                res.fold(
                    onSuccess = { q ->
                        val en = "Searching YouTube for $q."
                        ExecutionOutcome.Completed(
                            true,
                            "YOUTUBE_SEARCH",
                            if (hi) "यूट्यूब पर $q खोज रही हूँ।" else en,
                            spokenFallback = en
                        )
                    },
                    onFailure = { err ->
                        ExecutionOutcome.Completed(false, "YOUTUBE_SEARCH", err.localizedMessage ?: "YouTube search failed.")
                    }
                )
            }

            is VoiceIntent.SearchWeb -> {
                val res = phoneInfoManager.searchWeb(intent.query)
                res.fold(
                    onSuccess = { q ->
                        val en = "Searching the web for $q."
                        ExecutionOutcome.Completed(
                            true,
                            "WEB_SEARCH",
                            if (hi) "$q के लिए वेब सर्च खोल रही हूँ।" else en,
                            spokenFallback = en
                        )
                    },
                    onFailure = { err ->
                        ExecutionOutcome.Completed(false, "WEB_SEARCH", err.localizedMessage ?: "Web search failed.")
                    }
                )
            }

            is VoiceIntent.SetTimer -> {
                val res = phoneInfoManager.setTimer(intent.seconds)
                res.fold(
                    onSuccess = { sec ->
                        val label = if (sec >= 60 && sec % 60 == 0) "${sec / 60} minutes" else "$sec seconds"
                        val en = "Setting a timer for $label."
                        ExecutionOutcome.Completed(
                            true,
                            "SET_TIMER",
                            if (hi) "$label का टाइमर सेट कर रही हूँ।" else en,
                            spokenFallback = en
                        )
                    },
                    onFailure = { err ->
                        ExecutionOutcome.Completed(false, "SET_TIMER", err.localizedMessage ?: "Could not set timer.")
                    }
                )
            }

            is VoiceIntent.SetAlarm -> {
                val res = phoneInfoManager.setAlarm(intent.hour24, intent.minute)
                res.fold(
                    onSuccess = { (h, m) ->
                        val formatted = String.format("%02d:%02d", h, m)
                        val en = "Setting your alarm for $formatted."
                        ExecutionOutcome.Completed(
                            true,
                            "SET_ALARM",
                            if (hi) "$formatted का अलार्म सेट कर रही हूँ।" else en,
                            spokenFallback = en
                        )
                    },
                    onFailure = { err ->
                        ExecutionOutcome.Completed(false, "SET_ALARM", err.localizedMessage ?: "Could not set alarm.")
                    }
                )
            }

            is VoiceIntent.ToggleFlashlight -> {
                val res = flashlightController.setFlashlight(intent.turnOn)
                res.fold(
                    onSuccess = { on ->
                        val en = if (on) "Flashlight is now on." else "Flashlight is now off."
                        val msg = if (hi) {
                            if (on) "टॉर्च चालू कर दी गई है।" else "टॉर्च बंद कर दी गई है।"
                        } else en
                        ExecutionOutcome.Completed(true, "FLASHLIGHT", msg, spokenFallback = en)
                    },
                    onFailure = { err ->
                        ExecutionOutcome.Completed(
                            false,
                            "FLASHLIGHT",
                            err.localizedMessage ?: "Flashlight action failed."
                        )
                    }
                )
            }

            is VoiceIntent.BatteryStatus -> {
                val snap = phoneInfoManager.getBatteryStatus()
                val en = if (snap.levelPercent < 0) {
                    "Battery level is unavailable from system telemetry."
                } else {
                    val chargeText = if (snap.isCharging) "and charging via ${snap.chargeSource}" else "and not charging"
                    "Your battery is at ${snap.levelPercent} percent, $chargeText."
                }
                val msg = if (snap.levelPercent < 0) {
                    en
                } else if (hi) {
                    val chargeText = if (snap.isCharging) "और फोन चार्ज हो रहा है (${snap.chargeSource})" else "और फोन चार्ज नहीं हो रहा है"
                    "आपके फोन की बैटरी ${snap.levelPercent} प्रतिशत है, $chargeText।"
                } else {
                    en
                }
                ExecutionOutcome.Completed(snap.levelPercent >= 0, "BATTERY_STATUS", msg, spokenFallback = en)
            }

            is VoiceIntent.DateAndTime -> {
                val msg = phoneInfoManager.getFormattedDateTime(hi)
                val en = phoneInfoManager.getFormattedDateTime(false)
                ExecutionOutcome.Completed(true, "DATE_TIME", msg, spokenFallback = en)
            }

            is VoiceIntent.NetworkStatus -> {
                val net = phoneInfoManager.getNetworkStatus()
                val stateEn = if (net.isConnected) "connected via ${net.transportLabel}" else "currently offline"
                val en = "You are $stateEn, and Bluetooth is ${net.bluetoothSummary}."
                val msg = if (hi) {
                    val state = if (net.isConnected) "कनेक्टेड (${net.transportLabel})" else "ऑफलाइन"
                    "नेटवर्क स्टेटस: $state, और ब्लूटूथ ${net.bluetoothSummary} है।"
                } else {
                    en
                }
                ExecutionOutcome.Completed(true, "NETWORK_STATUS", msg, spokenFallback = en)
            }

            is VoiceIntent.VolumeChange -> executeVolume(intent, hi)

            is VoiceIntent.OpenSettings -> {
                val res = phoneInfoManager.openSettingsPage(intent.target)
                res.fold(
                    onSuccess = { label ->
                        val en = "Opening $label."
                        ExecutionOutcome.Completed(
                            true,
                            "OPEN_SETTINGS",
                            if (hi) "$label खोल रही हूँ।" else en,
                            spokenFallback = en
                        )
                    },
                    onFailure = { err ->
                        ExecutionOutcome.Completed(
                            false,
                            "OPEN_SETTINGS",
                            err.localizedMessage ?: "Failed to open settings."
                        )
                    }
                )
            }

            is VoiceIntent.AccessibilityAction -> executeAccessibility(intent, blockSensitiveApps, hi)

            is VoiceIntent.ReadNotifications -> executeReadNotifications(hi)

            is VoiceIntent.NavigateAppScreen -> {
                val en = "Opening that section for you."
                ExecutionOutcome.Completed(
                    success = true,
                    intentType = "NAVIGATE",
                    responseMessage = if (hi) "वह स्क्रीन खोल रही हूँ।" else en,
                    spokenFallback = en,
                    navigateRoute = intent.screenName
                )
            }

            is VoiceIntent.EmergencyStop -> {
                accessibilityController.emergencyStop()
                val en = "Emergency stop activated. All automation is paused."
                ExecutionOutcome.Completed(
                    success = true,
                    intentType = "EMERGENCY_STOP",
                    responseMessage = if (hi) "सभी ऑटोमेशन रोक दिए गए हैं।" else en,
                    spokenFallback = en
                )
            }

            is VoiceIntent.Unknown -> {
                val en = "Sorry, I didn't catch a supported action for \"${intent.rawText}\". Try saying Open YouTube, Turn on flashlight, Check battery, or Scroll down."
                val msg = if (hi) {
                    "माफ कीजिए, \"${intent.rawText}\" समझ नहीं आया। बोलकर देखें: व्हाट्सएप खोलो, टॉर्च चालू करो, बैटरी कितनी है, या नीचे स्क्रॉल करो।"
                } else {
                    en
                }
                ExecutionOutcome.Completed(false, "UNKNOWN", msg, spokenFallback = en)
            }

            is VoiceIntent.CompoundSteps -> ExecutionOutcome.Completed(false, "UNKNOWN", "")
        }
    }

    private fun executeCustomCommand(
        intent: VoiceIntent.CustomMatch,
        hi: Boolean
    ): ExecutionOutcome {
        val cmd = intent.customCommand
        val notes = mutableListOf<String>()
        var allSuccess = true

        if (cmd.targetPackage.isNotBlank()) {
            val launchRes = appLauncher.launchByPackage(cmd.targetPackage, cmd.targetAppName)
            if (launchRes.success) {
                notes += "Opened ${launchRes.appName}"
            } else {
                allSuccess = false
                notes += (launchRes.errorMessage ?: "Could not open ${cmd.targetAppName}")
            }
        }

        if (cmd.spokenGreeting.isNotBlank()) {
            notes += cmd.spokenGreeting
        }

        val route = cmd.dashboardTarget.takeIf { it.isNotBlank() }
        val enFallback = if (notes.isNotEmpty()) notes.joinToString(". ") else "Executed custom command ${cmd.triggerPhrase}."
        val finalMsg = if (notes.isNotEmpty()) {
            notes.joinToString(". ")
        } else if (hi) {
            "कस्टम कमांड \"${cmd.triggerPhrase}\" चला दिया गया है।"
        } else {
            enFallback
        }

        return ExecutionOutcome.Completed(
            success = allSuccess,
            intentType = "CUSTOM_COMMAND",
            responseMessage = finalMsg,
            spokenFallback = enFallback,
            navigateRoute = route
        )
    }

    private fun executeVolume(intent: VoiceIntent.VolumeChange, hi: Boolean): ExecutionOutcome {
        val res = when (intent.action) {
            VolumeAction.UP -> volumeController.volumeUp()
            VolumeAction.DOWN -> volumeController.volumeDown()
            VolumeAction.MUTE -> volumeController.setMute(true)
            VolumeAction.UNMUTE -> volumeController.setMute(false)
            VolumeAction.SET_PERCENT -> volumeController.setVolumePercent(intent.percent)
        }
        return res.fold(
            onSuccess = { vol ->
                val en = "Media volume is now at ${vol.percent} percent."
                val msg = if (hi) {
                    "मीडिया वॉल्यूम अब ${vol.percent}% (${vol.current}/${vol.max}) पर है।"
                } else {
                    "Media volume is now at ${vol.percent}% (${vol.current}/${vol.max})."
                }
                ExecutionOutcome.Completed(true, "VOLUME", msg, spokenFallback = en)
            },
            onFailure = { err ->
                ExecutionOutcome.Completed(
                    false,
                    "VOLUME",
                    err.localizedMessage ?: "Failed to adjust volume."
                )
            }
        )
    }

    private fun executeAccessibility(
        intent: VoiceIntent.AccessibilityAction,
        blockSensitiveApps: Boolean,
        hi: Boolean
    ): ExecutionOutcome {
        if (!permissionManager.isAccessibilityServiceEnabled()) {
            val en = "Accessibility service is off. Please enable NEXORA VOICE AI in Android Accessibility Settings to control other apps."
            val msg = if (hi) {
                "किसी भी ऐप के अंदर काम करने के लिए कृपया Android Accessibility Settings में NEXORA VOICE AI को चालू करें।"
            } else en
            return ExecutionOutcome.Completed(false, "ACCESSIBILITY", msg, spokenFallback = en)
        }

        val result = when (intent.action) {
            A11yAction.SCROLL_DOWN -> accessibilityController.scrollDown(blockSensitiveApps)
            A11yAction.SCROLL_UP -> accessibilityController.scrollUp(blockSensitiveApps)
            A11yAction.SWIPE_LEFT -> accessibilityController.swipeLeft(blockSensitiveApps)
            A11yAction.SWIPE_RIGHT -> accessibilityController.swipeRight(blockSensitiveApps)
            A11yAction.GO_BACK -> accessibilityController.goBack()
            A11yAction.GO_HOME -> accessibilityController.goHome()
            A11yAction.OPEN_RECENTS -> accessibilityController.openRecents()
            A11yAction.OPEN_NOTIFICATIONS_PANEL -> accessibilityController.openNotificationsPanel()
            A11yAction.OPEN_QUICK_SETTINGS -> accessibilityController.openQuickSettings()
            A11yAction.TAKE_SCREENSHOT -> accessibilityController.takeScreenshot(blockSensitiveApps)
            A11yAction.READ_SCREEN -> accessibilityController.readVisibleScreen(blockSensitiveApps)
            A11yAction.TAP_LABEL -> accessibilityController.tapElement(intent.targetLabel, blockSensitiveApps)
            A11yAction.TYPE_TEXT -> accessibilityController.typeText(intent.targetLabel, submit = false, blockSensitiveApps)
            A11yAction.SEARCH_IN_APP -> accessibilityController.typeText(intent.targetLabel, submit = true, blockSensitiveApps)
        }

        return result.fold(
            onSuccess = { detail ->
                ExecutionOutcome.Completed(true, "ACCESSIBILITY_${intent.action.name}", detail, spokenFallback = detail)
            },
            onFailure = { err ->
                ExecutionOutcome.Completed(
                    false,
                    "ACCESSIBILITY_${intent.action.name}",
                    err.localizedMessage ?: "Accessibility action failed."
                )
            }
        )
    }

    private fun executeReadNotifications(hi: Boolean): ExecutionOutcome {
        if (!permissionManager.isNotificationListenerEnabled()) {
            val en = "Notification Access is not granted. Enable NEXORA VOICE AI in Notification Access settings first."
            val msg = if (hi) {
                "नोटिफिकेशन पढ़ने के लिए कृपया Notification Access अनुमति दें।"
            } else en
            return ExecutionOutcome.Completed(false, "NOTIFICATIONS", msg, spokenFallback = en)
        }
        val list = NexoraNotificationListenerService.notifications.value
        if (list.isEmpty()) {
            val en = "There are no non-sensitive notifications in your local queue right now."
            val msg = if (hi) {
                "अभी कोई नया नोटिफिकेशन नहीं है।"
            } else en
            return ExecutionOutcome.Completed(true, "NOTIFICATIONS", msg, spokenFallback = en)
        }
        val summary = list.take(3).joinToString(" | ") { "${it.appName}: ${it.title} - ${it.text}" }
        return ExecutionOutcome.Completed(true, "NOTIFICATIONS", summary, spokenFallback = summary)
    }

    private fun isSensitiveIntent(intent: VoiceIntent): Boolean = when (intent) {
        is VoiceIntent.AccessibilityAction -> intent.action in setOf(
            A11yAction.TAKE_SCREENSHOT,
            A11yAction.READ_SCREEN,
            A11yAction.TAP_LABEL,
            A11yAction.TYPE_TEXT,
            A11yAction.SEARCH_IN_APP
        )
        is VoiceIntent.ReadNotifications -> true
        is VoiceIntent.CompoundSteps -> intent.steps.any { isSensitiveIntent(it) }
        else -> false
    }

    private fun describeConfirmation(intent: VoiceIntent, hi: Boolean): Pair<String, String> {
        return when (intent) {
            is VoiceIntent.ReadNotifications -> if (hi) {
                "नोटिफिकेशन पढ़ें?" to "Nexora आपके डिवाइस के हालिया गैर-संवेदनशील नोटिफिकेशन पढ़ेगा।"
            } else {
                "Read Notifications?" to "Allow Nexora to read your recent non-sensitive notifications aloud locally?"
            }
            is VoiceIntent.AccessibilityAction -> when (intent.action) {
                A11yAction.TAKE_SCREENSHOT -> if (hi) {
                    "स्क्रीनशॉट लें?" to "सिस्टम स्क्रीनशॉट क्रिया चलाने की पुष्टि करें।"
                } else {
                    "Capture Screenshot?" to "Confirm triggering the official Android system screenshot action."
                }
                A11yAction.READ_SCREEN -> if (hi) {
                    "स्क्रीन टेक्स्ट पढ़ें?" to "Nexora वर्तमान स्क्रीन से सुरक्षित टेक्स्ट पढ़ेगा।"
                } else {
                    "Read Visible Screen?" to "Nexora will read non-sensitive text on screen, excluding passwords and banking apps."
                }
                A11yAction.TYPE_TEXT, A11yAction.SEARCH_IN_APP -> if (hi) {
                    "ऐप में टेक्स्ट लिखें?" to "\"${intent.targetLabel}\" टाइप करने की पुष्टि करें।"
                } else {
                    "Type In Active App?" to "Confirm typing \"${intent.targetLabel}\" into the focused non-password field."
                }
                else -> if (hi) {
                    "स्क्रीन एलिमेंट पर टैप करें?" to "\"${intent.targetLabel}\" पर टैप करने की पुष्टि करें।"
                } else {
                    "Tap Screen Control?" to "Confirm tapping \"${intent.targetLabel}\" via Accessibility."
                }
            }
            else -> "Confirm Action" to "Proceed with this voice action?"
        }
    }
}
