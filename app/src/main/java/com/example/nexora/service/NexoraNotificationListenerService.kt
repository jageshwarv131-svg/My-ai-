package com.example.nexora.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class CapturedNotification(
    val key: String,
    val appName: String,
    val packageName: String,
    val title: String,
    val text: String,
    val postTime: Long
)

class NexoraNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        refreshActiveNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
        _notifications.value = emptyList()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return
        val item = toSafeNotification(sbn) ?: return
        val updated = (listOf(item) + _notifications.value.filterNot { it.key == item.key }).take(15)
        _notifications.value = updated
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        _notifications.value = _notifications.value.filterNot { it.key == sbn.key }
    }

    private fun refreshActiveNotifications() {
        runCatching {
            val active = activeNotifications.orEmpty()
                .filter { it.packageName != packageName }
                .mapNotNull { toSafeNotification(it) }
                .sortedByDescending { it.postTime }
                .take(15)
            _notifications.value = active
        }
    }

    private fun toSafeNotification(sbn: StatusBarNotification): CapturedNotification? {
        if (NexoraAccessibilityService.isSensitivePackage(sbn.packageName)) return null
        val extras = sbn.notification.extras ?: return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && body.isBlank()) return null

        val combined = "$title $body".lowercase(Locale.ROOT)
        if (combined.contains("otp") || combined.contains("verification code") ||
            combined.contains("pin") || combined.contains("upi") || combined.contains("cvv")
        ) {
            return null
        }

        val appLabel = runCatching {
            val appInfo = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrElse { sbn.packageName }

        return CapturedNotification(
            key = sbn.key,
            appName = appLabel,
            packageName = sbn.packageName,
            title = title.ifBlank { appLabel },
            text = body.take(160),
            postTime = sbn.postTime
        )
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _notifications = MutableStateFlow<List<CapturedNotification>>(emptyList())
        val notifications: StateFlow<List<CapturedNotification>> = _notifications.asStateFlow()

        fun clearLocalBuffer() {
            _notifications.value = emptyList()
        }
    }
}
