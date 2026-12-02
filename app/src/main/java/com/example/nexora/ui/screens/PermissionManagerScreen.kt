package com.example.nexora.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.nexora.engine.PermissionAudit
import com.example.nexora.engine.RecognitionCapabilities
import com.example.nexora.ui.components.GlassCard
import com.example.nexora.ui.components.NexoraBackground
import com.example.nexora.ui.components.NexoraTopHeader
import com.example.nexora.ui.components.StateBadge
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import androidx.compose.material3.MaterialTheme

@Composable
fun PermissionManagerScreen(
    audit: PermissionAudit,
    recognitionCapabilities: RecognitionCapabilities,
    onRefresh: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onBack: () -> Unit
) {
    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefresh() }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefresh() }

    val btLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefresh() }

    NexoraBackground {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    NexoraTopHeader(
                        title = "Permission Manager",
                        subtitle = "Transparent least-privilege Android permissions",
                        onBack = onBack
                    )
                }

                item {
                    PermissionItemCard(
                        title = "Microphone (RECORD_AUDIO)",
                        description = "Required for voice command recognition via SpeechRecognizer.",
                        granted = audit.microphoneGranted,
                        actionLabel = if (audit.microphoneGranted) "App Info" else "Grant Mic",
                        testTag = "perm_mic_button",
                        onAction = {
                            if (audit.microphoneGranted) onOpenAppSettings()
                            else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    )
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    item {
                        PermissionItemCard(
                            title = "Post Notifications",
                            description = "Required only if you enable the optional Wake Word foreground service notification.",
                            granted = audit.notificationGranted,
                            actionLabel = if (audit.notificationGranted) "App Info" else "Grant",
                            testTag = "perm_notif_button",
                            onAction = {
                                if (audit.notificationGranted) onOpenAppSettings()
                                else notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        )
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    item {
                        PermissionItemCard(
                            title = "Bluetooth Status (BLUETOOTH_CONNECT)",
                            description = "Optional permission to report whether Bluetooth is currently on or off.",
                            granted = audit.bluetoothConnectGranted,
                            actionLabel = if (audit.bluetoothConnectGranted) "App Info" else "Grant",
                            testTag = "perm_bt_button",
                            onAction = {
                                if (audit.bluetoothConnectGranted) onOpenAppSettings()
                                else btLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            }
                        )
                    }
                }

                item {
                    PermissionItemCard(
                        title = "Accessibility Service",
                        description = "Optional manual permission for scroll, back, home, screenshot, and UI label taps.",
                        granted = audit.accessibilityEnabled,
                        actionLabel = "Accessibility Settings",
                        testTag = "perm_a11y_button",
                        onAction = onOpenAccessibilitySettings
                    )
                }

                item {
                    PermissionItemCard(
                        title = "Notification Listener Access",
                        description = "Optional manual permission to read recent non-sensitive notifications locally.",
                        granted = audit.notificationListenerEnabled,
                        actionLabel = "Notification Settings",
                        testTag = "perm_listener_button",
                        onAction = onOpenNotificationListenerSettings
                    )
                }

                item {
                    PermissionItemCard(
                        title = "Battery Optimization Exemption",
                        description = "Optional on Vivo devices if you want Wake Word foreground mode not to be killed early.",
                        granted = audit.batteryOptimizationIgnored,
                        actionLabel = "Battery Settings",
                        testTag = "perm_battery_button",
                        onAction = onOpenBatterySettings
                    )
                }

                item {
                    GlassCard {
                        Text(
                            text = "Speech Engine Capability Check",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = recognitionCapabilities.activeProviderDescription,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StateBadge(
                                granted = recognitionCapabilities.isRecognitionAvailable,
                                positiveLabel = "Provider Ready",
                                negativeLabel = "No Provider"
                            )
                            StateBadge(
                                granted = recognitionCapabilities.isOnDeviceAvailable,
                                positiveLabel = "On-Device Ready",
                                negativeLabel = "No Offline Model"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionItemCard(
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            StateBadge(granted = granted, positiveLabel = "Granted", negativeLabel = "Not Set")
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onAction,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag(testTag)
        ) {
            Text(text = actionLabel, color = NexoraCyan)
        }
    }
}
