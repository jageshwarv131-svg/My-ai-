package com.example.nexora.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class AccessibilityStatusSnapshot(
    val isConnected: Boolean = false,
    val currentPackage: String = "",
    val isSensitiveScreenBlocked: Boolean = false,
    val lastActionStatus: String = "Idle",
    val isEmergencyStopped: Boolean = false
)

class NexoraAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _status.value = _status.value.copy(
            isConnected = true,
            lastActionStatus = "Accessibility service connected",
            isEmergencyStopped = false
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg.isNotBlank()) {
            val blocked = isSensitivePackage(pkg)
            _status.value = _status.value.copy(
                isConnected = true,
                currentPackage = pkg,
                isSensitiveScreenBlocked = blocked
            )
        }
    }

    override fun onInterrupt() {
        _status.value = _status.value.copy(
            lastActionStatus = "Accessibility interrupted by system"
        )
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        _status.value = AccessibilityStatusSnapshot(
            isConnected = false,
            lastActionStatus = "Accessibility service disconnected"
        )
        return super.onUnbind(intent)
    }

    fun performScroll(down: Boolean, blockSensitiveApps: Boolean): Result<String> {
        guardSensitiveScreen(blockSensitiveApps)?.let { return Result.failure(IllegalStateException(it)) }

        val root = rootInActiveWindow
        if (root != null) {
            val scrollable = findFirstScrollableNode(root)
            if (scrollable != null) {
                val action = if (down) {
                    AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                } else {
                    AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                }
                val ok = scrollable.performAction(action)
                if (ok) {
                    updateStatus(if (down) "Scrolled down" else "Scrolled up")
                    return Result.success(if (down) "Scrolled down" else "Scrolled up")
                }
            }
        }

        val metrics = resources.displayMetrics
        val centerX = metrics.widthPixels * 0.5f
        val startY = if (down) metrics.heightPixels * 0.72f else metrics.heightPixels * 0.30f
        val endY = if (down) metrics.heightPixels * 0.28f else metrics.heightPixels * 0.74f

        val path = Path().apply {
            moveTo(centerX, startY)
            lineTo(centerX, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 280L))
            .build()

        val dispatched = dispatchGesture(gesture, null, null)
        return if (dispatched) {
            val msg = if (down) "Scrolled down" else "Scrolled up"
            updateStatus(msg)
            Result.success(msg)
        } else {
            Result.failure(IllegalStateException("Could not dispatch scroll gesture on current screen."))
        }
    }

    fun performHorizontalSwipe(swipeLeft: Boolean, blockSensitiveApps: Boolean): Result<String> {
        guardSensitiveScreen(blockSensitiveApps)?.let { return Result.failure(IllegalStateException(it)) }

        val metrics = resources.displayMetrics
        val centerY = metrics.heightPixels * 0.5f
        val startX = if (swipeLeft) metrics.widthPixels * 0.82f else metrics.widthPixels * 0.18f
        val endX = if (swipeLeft) metrics.widthPixels * 0.18f else metrics.widthPixels * 0.82f

        val path = Path().apply {
            moveTo(startX, centerY)
            lineTo(endX, centerY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 260L))
            .build()

        val dispatched = dispatchGesture(gesture, null, null)
        return if (dispatched) {
            val msg = if (swipeLeft) "Swiped left" else "Swiped right"
            updateStatus(msg)
            Result.success(msg)
        } else {
            Result.failure(IllegalStateException("Could not swipe on current screen."))
        }
    }

    fun performBack(): Result<String> {
        val ok = performGlobalAction(GLOBAL_ACTION_BACK)
        return if (ok) {
            updateStatus("Navigated back")
            Result.success("Navigated back")
        } else {
            Result.failure(IllegalStateException("System rejected global Back action."))
        }
    }

    fun performHome(): Result<String> {
        val ok = performGlobalAction(GLOBAL_ACTION_HOME)
        return if (ok) {
            updateStatus("Navigated home")
            Result.success("Navigated home")
        } else {
            Result.failure(IllegalStateException("System rejected global Home action."))
        }
    }

    fun performRecents(): Result<String> {
        val ok = performGlobalAction(GLOBAL_ACTION_RECENTS)
        return if (ok) {
            updateStatus("Opened recent apps")
            Result.success("Opened recent apps")
        } else {
            Result.failure(IllegalStateException("Could not open recent apps."))
        }
    }

    fun performOpenNotificationsShade(): Result<String> {
        val ok = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
        return if (ok) {
            updateStatus("Opened notifications panel")
            Result.success("Opened notifications panel")
        } else {
            Result.failure(IllegalStateException("Could not open notifications panel."))
        }
    }

    fun performOpenQuickSettings(): Result<String> {
        val ok = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
        return if (ok) {
            updateStatus("Opened quick settings")
            Result.success("Opened quick settings")
        } else {
            Result.failure(IllegalStateException("Could not open quick settings."))
        }
    }

    fun performTakeScreenshot(blockSensitiveApps: Boolean): Result<String> {
        guardSensitiveScreen(blockSensitiveApps)?.let { return Result.failure(IllegalStateException(it)) }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return Result.failure(UnsupportedOperationException("Screenshot action requires Android 9 or higher."))
        }
        val ok = performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
        return if (ok) {
            updateStatus("Screenshot triggered via system action")
            Result.success("Screenshot captured")
        } else {
            Result.failure(IllegalStateException("Screen capture was blocked by current window or OS."))
        }
    }

    fun tapElementByLabel(label: String, blockSensitiveApps: Boolean): Result<String> {
        guardSensitiveScreen(blockSensitiveApps)?.let { return Result.failure(IllegalStateException(it)) }
        val rawQuery = label.trim()
        if (rawQuery.isEmpty()) {
            return Result.failure(IllegalArgumentException("No target element label provided."))
        }

        val root = rootInActiveWindow
            ?: return Result.failure(IllegalStateException("Active window is unavailable."))

        val candidates = expandLabelAliases(rawQuery)
        for (query in candidates) {
            val matches = root.findAccessibilityNodeInfosByText(query).orEmpty()
                .ifEmpty { findNodesByContentDescriptionOrText(root, query) }

            for (node in matches) {
                if (node.isPassword) continue
                val clickableNode = findClickableAncestor(node)
                if (clickableNode != null && clickableNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    updateStatus("Tapped \"$rawQuery\"")
                    return Result.success("Tapped $rawQuery")
                }
            }
        }
        return Result.failure(IllegalStateException("No clickable button matching \"$rawQuery\" found on screen."))
    }

    fun typeTextInCurrentApp(
        textToType: String,
        submitAfterTyping: Boolean,
        blockSensitiveApps: Boolean
    ): Result<String> {
        guardSensitiveScreen(blockSensitiveApps)?.let { return Result.failure(IllegalStateException(it)) }
        val cleanText = textToType.trim()
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("No text provided to type."))
        }

        val root = rootInActiveWindow
            ?: return Result.failure(IllegalStateException("Active app window is unavailable."))

        val focusedInput = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?.takeIf { it.isEditable && !it.isPassword }
            ?: findFirstEditableNode(root)
            ?: return Result.failure(
                IllegalStateException("No editable non-password input field is open on this screen. Tap a text box first.")
            )

        if (focusedInput.isPassword) {
            return Result.failure(IllegalStateException("Blocked for security: password fields cannot be automated."))
        }

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, cleanText)
        }
        focusedInput.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val setOk = focusedInput.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (!setOk) {
            return Result.failure(IllegalStateException("Current app rejected text input via Accessibility."))
        }

        if (submitAfterTyping) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                focusedInput.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            }
            // Also check for Send / Search button if present
            listOf("send", "search", "submit", "go", "भेजें", "सर्च").forEach { btnLabel ->
                val matches = findNodesByContentDescriptionOrText(root, btnLabel)
                val clickable = matches.firstNotNullOfOrNull { findClickableAncestor(it) }
                if (clickable != null && clickable != focusedInput) {
                    clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    updateStatus("Typed \"$cleanText\" & submitted")
                    return Result.success("Typed $cleanText")
                }
            }
        }

        updateStatus("Typed \"$cleanText\"")
        return Result.success("Typed $cleanText")
    }

    fun readSafeScreenSummary(blockSensitiveApps: Boolean): Result<String> {
        guardSensitiveScreen(blockSensitiveApps)?.let { return Result.failure(IllegalStateException(it)) }
        val root = rootInActiveWindow
            ?: return Result.failure(IllegalStateException("No readable window content right now."))

        val collected = mutableListOf<String>()
        collectSafeText(root, collected, maxItems = 14)

        val filtered = collected
            .map { it.trim() }
            .filter { it.length in 2..120 }
            .filterNot { looksLikeSensitiveSecret(it) }
            .distinct()

        return if (filtered.isEmpty()) {
            Result.failure(IllegalStateException("No non-sensitive visible text found on this screen."))
        } else {
            val summary = filtered.take(8).joinToString(". ")
            updateStatus("Read ${filtered.size} visible labels safely")
            Result.success(summary)
        }
    }

    fun emergencyStop() {
        _status.value = _status.value.copy(
            isEmergencyStopped = true,
            lastActionStatus = "Emergency stop triggered by user"
        )
    }

    fun clearEmergencyStop() {
        _status.value = _status.value.copy(isEmergencyStopped = false)
    }

    private fun guardSensitiveScreen(blockSensitiveApps: Boolean): String? {
        if (_status.value.isEmergencyStopped) {
            return "Automation is paused after Emergency Stop."
        }
        if (!blockSensitiveApps) return null
        val pkg = rootInActiveWindow?.packageName?.toString().orEmpty()
        if (pkg.isNotBlank() && isSensitivePackage(pkg)) {
            return "Blocked for your security: banking, payment, UPI, or authenticator screen ($pkg) cannot be automated."
        }
        return null
    }

    private fun updateStatus(message: String) {
        _status.value = _status.value.copy(lastActionStatus = message)
    }

    private fun findFirstScrollableNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findFirstScrollableNode(child)
            if (found != null) return found
        }
        return null
    }

    private fun findFirstEditableNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isEditable && node.isEnabled && !node.isPassword) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findFirstEditableNode(child)
            if (found != null) return found
        }
        return null
    }

    private fun findNodesByContentDescriptionOrText(
        root: AccessibilityNodeInfo,
        query: String
    ): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        val q = query.lowercase(Locale.ROOT)
        fun walk(node: AccessibilityNodeInfo) {
            val text = node.text?.toString()?.lowercase(Locale.ROOT).orEmpty()
            val desc = node.contentDescription?.toString()?.lowercase(Locale.ROOT).orEmpty()
            if (text.contains(q) || desc.contains(q)) {
                result.add(node)
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { walk(it) }
            }
        }
        walk(root)
        return result
    }

    private fun findClickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 6) {
            if (current.isClickable && current.isEnabled) return current
            current = current.parent
            depth++
        }
        return null
    }

    private fun expandLabelAliases(query: String): List<String> {
        val lower = query.lowercase(Locale.ROOT)
        val extra = when (lower) {
            "सर्च", "खोजो" -> listOf("search", "खोजें")
            "भेजो", "सेंड" -> listOf("send", "भेजें")
            "लाइक" -> listOf("like")
            "चलाओ", "प्ले" -> listOf("play")
            "रोको", "पॉज़" -> listOf("pause", "stop")
            "अगला", "नेक्स्ट" -> listOf("next")
            "सेटिंग्स" -> listOf("settings")
            else -> emptyList()
        }
        return listOf(query) + extra
    }

    private fun collectSafeText(
        node: AccessibilityNodeInfo,
        out: MutableList<String>,
        maxItems: Int
    ) {
        if (out.size >= maxItems) return
        if (node.isPassword) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        if (text.isNotEmpty() && !looksLikeSensitiveSecret(text)) {
            out.add(text)
        } else if (desc.isNotEmpty() && !looksLikeSensitiveSecret(desc)) {
            out.add(desc)
        }
        for (i in 0 until node.childCount) {
            if (out.size >= maxItems) break
            node.getChild(i)?.let { collectSafeText(it, out, maxItems) }
        }
    }

    companion object {
        @Volatile
        var instance: NexoraAccessibilityService? = null
            private set

        private val _status = MutableStateFlow(AccessibilityStatusSnapshot())
        val status: StateFlow<AccessibilityStatusSnapshot> = _status.asStateFlow()

        private val sensitivePackageKeywords = listOf(
            "bank", "upi", "paytm", "phonepe", "paisa", "gpay", "bhim",
            "cred", "razorpay", "paypal", "wallet", "authenticator", "otp",
            "password", "keychain", "credential", "netbanking", "sbi", "hdfc",
            "icici", "axis", "kotak"
        )

        fun isSensitivePackage(packageName: String): Boolean {
            val lower = packageName.lowercase(Locale.ROOT)
            return sensitivePackageKeywords.any { lower.contains(it) }
        }

        private fun looksLikeSensitiveSecret(text: String): Boolean {
            val lower = text.lowercase(Locale.ROOT)
            if (lower.contains("otp") || lower.contains("pin") || lower.contains("cvv") ||
                lower.contains("password") || lower.contains("passcode") || lower.contains("mpin")
            ) {
                return true
            }
            if (text.matches(Regex("^[•*●]{3,}$"))) return true
            if (text.matches(Regex("^\\d{4,8}$"))) return true
            return false
        }
    }
}
