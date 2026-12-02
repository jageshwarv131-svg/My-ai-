package com.example.nexora.engine

import com.example.nexora.data.db.CustomCommandEntity
import com.example.nexora.data.prefs.LanguageMode
import java.util.Locale

enum class VolumeAction {
    UP, DOWN, MUTE, UNMUTE, SET_PERCENT
}

enum class A11yAction {
    SCROLL_DOWN,
    SCROLL_UP,
    SWIPE_LEFT,
    SWIPE_RIGHT,
    GO_BACK,
    GO_HOME,
    OPEN_RECENTS,
    OPEN_NOTIFICATIONS_PANEL,
    OPEN_QUICK_SETTINGS,
    TAKE_SCREENSHOT,
    READ_SCREEN,
    TAP_LABEL,
    TYPE_TEXT,
    SEARCH_IN_APP
}

sealed class VoiceIntent {
    data class CustomMatch(val customCommand: CustomCommandEntity) : VoiceIntent()
    data class CompoundSteps(val steps: List<VoiceIntent>) : VoiceIntent()
    data class OpenApp(val appQuery: String) : VoiceIntent()
    data class WhatsAppMessage(val message: String, val phoneNumber: String? = null) : VoiceIntent()
    data class ToggleFlashlight(val turnOn: Boolean) : VoiceIntent()
    data object BatteryStatus : VoiceIntent()
    data object DateAndTime : VoiceIntent()
    data object NetworkStatus : VoiceIntent()
    data class VolumeChange(val action: VolumeAction, val percent: Int = 50) : VoiceIntent()
    data class OpenSettings(val target: SystemSettingsPage) : VoiceIntent()
    data class DialNumber(val phoneNumber: String) : VoiceIntent()
    data object OpenCamera : VoiceIntent()
    data class SearchYouTube(val query: String) : VoiceIntent()
    data class SearchWeb(val query: String) : VoiceIntent()
    data class SetTimer(val seconds: Int) : VoiceIntent()
    data class SetAlarm(val hour24: Int, val minute: Int) : VoiceIntent()
    data class AccessibilityAction(val action: A11yAction, val targetLabel: String = "") : VoiceIntent()
    data object ReadNotifications : VoiceIntent()
    data class NavigateAppScreen(val screenName: String) : VoiceIntent()
    data object EmergencyStop : VoiceIntent()
    data class Unknown(val rawText: String) : VoiceIntent()
}

data class ProcessedCommand(
    val rawText: String,
    val normalizedText: String,
    val intent: VoiceIntent,
    val preferHindiResponse: Boolean,
    val languageTag: String
)

class CommandProcessor {

    fun process(
        rawInput: String,
        languageMode: LanguageMode,
        customCommands: List<CustomCommandEntity>,
        installedApps: List<InstalledAppInfo> = emptyList()
    ): ProcessedCommand {
        val raw = rawInput.trim()
        val hasDevanagari = SpeechResponseManager.containsDevanagari(raw)
        val normalized = normalizeCommand(raw)
        val preferHindi = when (languageMode) {
            LanguageMode.HINDI -> true
            LanguageMode.ENGLISH -> hasDevanagari
            LanguageMode.AUTO_DETECT -> hasDevanagari || containsHinglishHint(normalized)
        }
        val langTag = if (hasDevanagari) "hi-IN" else if (preferHindi) "hi-EN" else "en-IN"

        val intent = matchTopLevelIntent(raw, normalized, customCommands, installedApps)
        return ProcessedCommand(
            rawText = raw,
            normalizedText = normalized,
            intent = intent,
            preferHindiResponse = preferHindi,
            languageTag = langTag
        )
    }

    fun normalizeCommand(raw: String): String {
        var text = raw
            .replace("?", " ")
            .replace("।", " ")
            .replace(",", " ")
            .replace(".", " ")
            .lowercase(Locale.ROOT)
            .trim()

        val prefixesToStrip = listOf(
            "hey nexora", "ok nexora", "hi nexora", "nexora",
            "हे नेक्सोरा", "नेक्सोरा", "please", "कृपया", "ज़रा", "जरा"
        )
        prefixesToStrip.forEach { prefix ->
            if (text.startsWith(prefix)) {
                text = text.removePrefix(prefix).trim()
            }
        }
        return text.replace(Regex("\\s+"), " ").trim()
    }

    private fun matchTopLevelIntent(
        raw: String,
        norm: String,
        customCommands: List<CustomCommandEntity>,
        installedApps: List<InstalledAppInfo>
    ): VoiceIntent {
        if (norm.isBlank()) return VoiceIntent.Unknown(raw)

        // 1. User's enabled custom commands take top priority
        val custom = customCommands.firstOrNull { cmd ->
            if (!cmd.isEnabled) return@firstOrNull false
            val trigger = normalizeCommand(cmd.triggerPhrase)
            trigger.isNotBlank() && (norm == trigger || norm.contains(trigger))
        }
        if (custom != null) {
            return VoiceIntent.CustomMatch(custom)
        }

        // 2. Compound commands like "Open Instagram and scroll down" / "व्हाट्सएप खोलो और नीचे स्क्रॉल करो"
        val compoundSplitters = listOf(" and then ", " then ", " और फिर ", " और ", " and ")
        for (splitter in compoundSplitters) {
            if (norm.contains(splitter)) {
                val parts = norm.split(splitter, limit = 2).map { it.trim() }.filter { it.isNotBlank() }
                if (parts.size == 2) {
                    val firstIntent = matchSingleIntent(parts[0], parts[0], installedApps)
                    val secondIntent = matchSingleIntent(parts[1], parts[1], installedApps)
                    if (firstIntent !is VoiceIntent.Unknown && secondIntent !is VoiceIntent.Unknown) {
                        return VoiceIntent.CompoundSteps(listOf(firstIntent, secondIntent))
                    }
                }
            }
        }

        return matchSingleIntent(raw, norm, installedApps)
    }

    private fun matchSingleIntent(
        raw: String,
        norm: String,
        installedApps: List<InstalledAppInfo>
    ): VoiceIntent {
        if (norm.isBlank()) return VoiceIntent.Unknown(raw)

        // Emergency stop / cancel
        if (norm in setOf("stop", "emergency stop", "रुक जाओ", "रुको", "बंद करो", "cancel")) {
            return VoiceIntent.EmergencyStop
        }

        // Flashlight
        val mentionsTorch = norm.containsAny("flashlight", "torch", "flash", "टॉर्च", "फ्लैश", "फ्लैशलाइट", "लाइट")
        if (mentionsTorch) {
            val turnOff = norm.containsAny("off", "band", "disable", "बंद", "ऑफ", "बुझा")
            val turnOn = norm.containsAny("on", "chalu", "start", "enable", "चालू", "ऑन", "जला")
            return when {
                turnOff && !turnOn -> VoiceIntent.ToggleFlashlight(false)
                turnOn -> VoiceIntent.ToggleFlashlight(true)
                else -> VoiceIntent.ToggleFlashlight(true)
            }
        }

        // Battery status
        if (norm.containsAny("battery", "बैटरी", "charge", "charging", "चार्ज")) {
            return VoiceIntent.BatteryStatus
        }

        // Timer & Alarm
        if (norm.containsAny("timer", "टाइमर")) {
            val num = Regex("\\b(\\d{1,3})\\b").find(norm)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (num != null) {
                val seconds = if (norm.containsAny("sec", "second", "सेकंड")) num else num * 60
                return VoiceIntent.SetTimer(seconds)
            }
        }
        if (norm.containsAny("alarm", "अलार्म")) {
            val timeMatch = Regex("\\b(\\d{1,2})(?::|\\s)(\\d{2})\\b").find(norm)
            val hourOnly = Regex("\\b(\\d{1,2})\\b").find(norm)?.groupValues?.getOrNull(1)?.toIntOrNull()
            var hour = timeMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: hourOnly
            val minute = timeMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
            if (hour != null) {
                if (norm.containsAny("pm", "शाम", "रात") && hour in 1..11) hour += 12
                if (norm.containsAny("am", "सुबह") && hour == 12) hour = 0
                if (hour in 0..23 && minute in 0..59) {
                    return VoiceIntent.SetAlarm(hour, minute)
                }
            }
        }

        // Date and time
        if (norm.containsAny("date", "time", "today", "तारीख", "समय", "टाइम", "दिनांक", "आज")) {
            return VoiceIntent.DateAndTime
        }

        // Volume control
        val mentionsVolume = norm.containsAny("volume", "sound", "audio", "आवाज", "आवाज़", "वॉल्यूम", "साउंड")
        if (mentionsVolume || norm.containsAny("mute", "unmute", "म्यूट")) {
            if (norm.containsAny("unmute", "अनम्यूट")) {
                return VoiceIntent.VolumeChange(VolumeAction.UNMUTE)
            }
            if (norm.containsAny("mute", "silent", "म्यूट", "आवाज बंद", "आवाज़ बंद")) {
                return VoiceIntent.VolumeChange(VolumeAction.MUTE)
            }
            val numberMatch = Regex("\\b(\\d{1,3})\\b").find(norm)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (numberMatch != null && numberMatch in 0..100 && norm.containsAny("set", "percent", "%", "करो", "to")) {
                return VoiceIntent.VolumeChange(VolumeAction.SET_PERCENT, numberMatch)
            }
            if (norm.containsAny("down", "decrease", "lower", "kam", "less", "कम", "घटा", "धीमी", "नीचे")) {
                return VoiceIntent.VolumeChange(VolumeAction.DOWN)
            }
            if (norm.containsAny("up", "increase", "raise", "high", "badha", "tez", "बढ़ा", "ज्यादा", "तेज", "ऊपर")) {
                return VoiceIntent.VolumeChange(VolumeAction.UP)
            }
        }

        // Dial phone number
        if (norm.containsAny("call ", "dial ", "कॉल", "डायल")) {
            val digits = raw.filter { it.isDigit() || it == '+' }
            if (digits.length >= 3) {
                return VoiceIntent.DialNumber(digits)
            }
        }

        // Send WhatsApp message
        if (norm.containsAny("whatsapp", "व्हाट्सएप", "वाट्सअप") && norm.containsAny("send ", "message ", "भेजो", "लिखो")) {
            val msg = norm
                .replace("send whatsapp message", "")
                .replace("send message on whatsapp", "")
                .replace("whatsapp par", "")
                .replace("व्हाट्सएप पर", "")
                .replace("मैसेज भेजो", "")
                .replace("भेजो", "")
                .replace("whatsapp", "")
                .replace("व्हाट्सएप", "")
                .trim()
            if (msg.isNotBlank()) {
                return VoiceIntent.WhatsAppMessage(msg)
            }
        }

        // YouTube / Google search
        if (norm.containsAny("youtube", "यूट्यूब") && norm.containsAny("search", "play", "सर्च", "चलाओ", "ढूंढो", "for", "पर")) {
            val cleanedQuery = norm
                .replace("search on youtube", "")
                .replace("search youtube for", "")
                .replace("search youtube", "")
                .replace("youtube par", "")
                .replace("youtube search", "")
                .replace("play on youtube", "")
                .replace("यूट्यूब पर", "")
                .replace("सर्च करो", "")
                .replace("चलाओ", "")
                .replace("youtube", "")
                .replace("यूट्यूब", "")
                .trim()
            if (cleanedQuery.isNotBlank()) {
                return VoiceIntent.SearchYouTube(cleanedQuery)
            }
        }

        // In-app typing / searching inside currently open app
        if (norm.startsWith("type ") || norm.startsWith("write ") || norm.startsWith("लिखो ") || norm.endsWith(" लिखो")) {
            val textToType = norm
                .removePrefix("type ")
                .removePrefix("write ")
                .removePrefix("लिखो ")
                .removeSuffix(" लिखो")
                .trim()
            if (textToType.isNotBlank()) {
                return VoiceIntent.AccessibilityAction(A11yAction.TYPE_TEXT, textToType)
            }
        }
        if (norm.containsAny("in app", "इसमें", "yahan search", "यहाँ सर्च")) {
            val query = norm
                .replace("search in app", "")
                .replace("in app", "")
                .replace("इसमें", "")
                .replace("यहाँ सर्च करो", "")
                .replace("सर्च करो", "")
                .replace("search", "")
                .trim()
            if (query.isNotBlank()) {
                return VoiceIntent.AccessibilityAction(A11yAction.SEARCH_IN_APP, query)
            }
        }

        // Web search
        if (norm.containsAny("search ", "google ", "सर्च", "गूगल पर")) {
            val cleanedQuery = norm
                .removePrefix("search google for ")
                .removePrefix("search on google ")
                .removePrefix("google search ")
                .removePrefix("search for ")
                .removePrefix("search ")
                .replace("गूगल पर", "")
                .replace("सर्च करो", "")
                .replace("सर्च", "")
                .trim()
            if (cleanedQuery.isNotBlank()) {
                return VoiceIntent.SearchWeb(cleanedQuery)
            }
        }

        // System Settings pages & Notification/Quick Settings shade
        if (norm.containsAny("quick settings", "क्विक सेटिंग्स")) {
            return VoiceIntent.AccessibilityAction(A11yAction.OPEN_QUICK_SETTINGS)
        }
        if (norm.containsAny("open notifications", "show notifications", "नोटिफिकेशन खोलो", "नोटिफिकेशन दिखाओ")) {
            return VoiceIntent.AccessibilityAction(A11yAction.OPEN_NOTIFICATIONS_PANEL)
        }
        if (norm.containsAny("settings", "सेटिंग्स", "सेटिंग", "setting")) {
            return when {
                norm.containsAny("wifi", "wi-fi", "वाईफाई", "वाई-फाई") ->
                    VoiceIntent.OpenSettings(SystemSettingsPage.WIFI)
                norm.containsAny("bluetooth", "ब्लूटूथ") ->
                    VoiceIntent.OpenSettings(SystemSettingsPage.BLUETOOTH)
                norm.containsAny("display", "brightness", "डिस्प्ले", "ब्राइटनेस") ->
                    VoiceIntent.OpenSettings(SystemSettingsPage.DISPLAY)
                norm.containsAny("sound", "volume", "साउंड") ->
                    VoiceIntent.OpenSettings(SystemSettingsPage.SOUND)
                norm.containsAny("app settings", "nexora settings", "ऐप सेटिंग") ->
                    VoiceIntent.NavigateAppScreen("settings")
                else -> VoiceIntent.OpenSettings(SystemSettingsPage.MAIN)
            }
        }

        // Network / Wi-Fi / Bluetooth info
        if (norm.containsAny("network", "internet", "wifi status", "नेटवर्क", "इंटरनेट", "वाईफाई स्टेटस")) {
            return VoiceIntent.NetworkStatus
        }

        // Accessibility Automation actions inside ANY app
        if (norm.containsAny("scroll down", "नीचे स्क्रॉल", "neeche scroll", "niche scroll", "और नीचे")) {
            return VoiceIntent.AccessibilityAction(A11yAction.SCROLL_DOWN)
        }
        if (norm.containsAny("scroll up", "ऊपर स्क्रॉल", "upar scroll", "और ऊपर")) {
            return VoiceIntent.AccessibilityAction(A11yAction.SCROLL_UP)
        }
        if (norm.containsAny("swipe left", "बाएं स्वाइप", "left swipe", "next reel", "अगली रील")) {
            return VoiceIntent.AccessibilityAction(A11yAction.SWIPE_LEFT)
        }
        if (norm.containsAny("swipe right", "दाएं स्वाइप", "right swipe")) {
            return VoiceIntent.AccessibilityAction(A11yAction.SWIPE_RIGHT)
        }
        if (norm.containsAny("go back", "back", "वापस जाओ", "वापस", "पीछे जाओ", "wapas jao")) {
            return VoiceIntent.AccessibilityAction(A11yAction.GO_BACK)
        }
        if (norm.containsAny("go home", "home screen", "होम स्क्रीन", "होम पर जाओ")) {
            return VoiceIntent.AccessibilityAction(A11yAction.GO_HOME)
        }
        if (norm.containsAny("recent apps", "recents", "रीसेंट ऐप्स")) {
            return VoiceIntent.AccessibilityAction(A11yAction.OPEN_RECENTS)
        }
        if (norm.containsAny("screenshot", "screen shot", "स्क्रीनशॉट")) {
            return VoiceIntent.AccessibilityAction(A11yAction.TAKE_SCREENSHOT)
        }
        if (norm.containsAny("read screen", "screen padho", "स्क्रीन पढ़ो", "स्क्रीन रीड")) {
            return VoiceIntent.AccessibilityAction(A11yAction.READ_SCREEN)
        }
        if (norm.startsWith("tap ") || norm.startsWith("click ") ||
            norm.contains(" पर टैप करो") || norm.contains(" दबाओ") || norm.contains(" पर क्लिक करो")
        ) {
            val label = norm
                .removePrefix("tap ")
                .removePrefix("click ")
                .replace(" पर टैप करो", "")
                .replace(" पर क्लिक करो", "")
                .replace(" दबाओ", "")
                .replace(" टैप करो", "")
                .trim()
            return VoiceIntent.AccessibilityAction(A11yAction.TAP_LABEL, label)
        }

        // Notifications
        if (norm.containsAny("notification", "notifications", "नोटिफिकेशन", "सूचना")) {
            return VoiceIntent.ReadNotifications
        }

        // In-app screen shortcuts
        if (norm.containsAny("command history", "show history", "हिस्ट्री दिखाओ", "इतिहास")) {
            return VoiceIntent.NavigateAppScreen("history")
        }
        if (norm.containsAny("custom command", "custom commands", "कस्टम कमांड")) {
            return VoiceIntent.NavigateAppScreen("custom_commands")
        }

        // Open Camera explicitly
        if (norm in setOf("camera", "कैमरा", "take photo", "फोटो खींचो", "open camera", "कैमरा खोलो")) {
            return VoiceIntent.OpenCamera
        }

        // Open installed app (Hindi & English & Hinglish patterns)
        val openAppQuery = extractOpenAppQuery(norm)
        if (!openAppQuery.isNullOrBlank()) {
            return VoiceIntent.OpenApp(openAppQuery)
        }

        // Direct installed app name match (even if user just says "WhatsApp" or "Instagram")
        val directApp = installedApps.firstOrNull { app ->
            val appLower = app.appName.lowercase(Locale.ROOT)
            appLower == norm || (appLower.length >= 4 && norm == appLower)
        }
        if (directApp != null) {
            return VoiceIntent.OpenApp(directApp.appName)
        }

        return VoiceIntent.Unknown(raw)
    }

    private fun extractOpenAppQuery(norm: String): String? {
        val englishPrefixes = listOf("open ", "launch ", "start ", "run ")
        for (prefix in englishPrefixes) {
            if (norm.startsWith(prefix)) {
                return norm.removePrefix(prefix).trim()
            }
        }
        val hindiSuffixes = listOf(" खोलो", " चलाओ", " ओपन करो", " शुरू करो", " kholo", " chalao", " open karo")
        for (suffix in hindiSuffixes) {
            if (norm.endsWith(suffix)) {
                return norm.removeSuffix(suffix).trim()
            }
        }
        if (norm.contains("खोलो")) {
            return norm.replace("खोलो", "").trim()
        }
        if (norm.contains("kholo")) {
            return norm.replace("kholo", "").trim()
        }
        if (norm.startsWith("खोलो ")) {
            return norm.removePrefix("खोलो ").trim()
        }
        return null
    }

    private fun containsHinglishHint(norm: String): Boolean {
        return norm.containsAny("kholo", "chalu", "band", "kitni", "kam karo", "badhao", "batao", "jao", "padho", "karo")
    }

    private fun String.containsAny(vararg keywords: String): Boolean =
        keywords.any { this.contains(it) }
}
