package com.example.nexora.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.nexora.data.db.AutomationRuleEntity
import com.example.nexora.data.prefs.NexoraPreferences
import com.example.nexora.engine.PermissionAudit
import com.example.nexora.service.AccessibilityStatusSnapshot
import com.example.nexora.service.CapturedNotification
import com.example.nexora.service.WakeWordServiceState
import com.example.nexora.ui.components.GlassCard
import com.example.nexora.ui.components.NexoraBackground
import com.example.nexora.ui.components.NexoraTopHeader
import com.example.nexora.ui.components.StateBadge
import com.example.nexora.ui.components.StatusPill
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AutomationSettingsScreen(
    preferences: NexoraPreferences,
    permissionAudit: PermissionAudit,
    accessibilityStatus: AccessibilityStatusSnapshot,
    wakeWordState: WakeWordServiceState,
    automationRules: List<AutomationRuleEntity>,
    notifications: List<CapturedNotification>,
    onToggleWakeWord: (Boolean) -> Unit,
    onUpdateWakePhrase: (String) -> Unit,
    onToggleRule: (AutomationRuleEntity, Boolean) -> Unit,
    onClearNotifications: () -> Unit,
    onEmergencyStop: () -> Unit,
    onOpenAccessibilitySetup: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var wakePhraseInput by remember(preferences.wakeWordPhrase) {
        mutableStateOf(preferences.wakeWordPhrase)
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (granted) onToggleWakeWord(true)
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
    }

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
                        title = "Automation & Wake Word",
                        subtitle = "Manage hands-free listening, Accessibility & rules",
                        onBack = onBack
                    )
                }

                item {
                    Image(
                        painter = painterResource(id = R.drawable.img_automation_banner),
                        contentDescription = "Nexora Automation Engine",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                }

                // Emergency Stop Control
                item {
                    GlassCard(elevated = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Emergency Automation Stop",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StatusError
                                )
                                Text(
                                    text = "Immediately halts active voice listening, TTS speech, and accessibility gestures.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Button(
                                onClick = onEmergencyStop,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StatusError,
                                    contentColor = TextPrimary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("automation_emergency_stop")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.StopCircle,
                                    contentDescription = "Emergency Stop",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Stop")
                            }
                        }
                    }
                }

                // Wake Word Foreground Service Card
                item {
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = NexoraCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Optional Wake Word Mode",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = wakeWordState.statusText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Switch(
                                checked = wakeWordState.isRunning,
                                onCheckedChange = { enable ->
                                    if (!enable) {
                                        onToggleWakeWord(false)
                                    } else if (!permissionAudit.microphoneGranted) {
                                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !permissionAudit.notificationGranted
                                        ) {
                                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        onToggleWakeWord(true)
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBlack,
                                    checkedTrackColor = NexoraCyan
                                ),
                                modifier = Modifier.testTag("wake_word_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        StatusPill(
                            label = if (wakeWordState.isRunning) {
                                "FOREGROUND MIC SERVICE ACTIVE"
                            } else {
                                "BACKGROUND LISTENING OFF"
                            },
                            accentColor = if (wakeWordState.isRunning) StatusSuccess else TextSecondary
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Battery & Privacy Note: Wake word uses an explicit Foreground Service with a persistent notification and cycles Android's SpeechRecognizer. It increases battery usage and respects Android background limits. Push-to-talk always works without enabling this.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = wakePhraseInput,
                                onValueChange = { wakePhraseInput = it },
                                label = { Text("Wake Phrase") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NexoraCyan,
                                    unfocusedBorderColor = SubtleBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { onUpdateWakePhrase(wakePhraseInput) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text("Save", color = NexoraCyan)
                            }
                        }
                    }
                }

                // Accessibility Service Card
                item {
                    GlassCard(onClick = onOpenAccessibilitySetup) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccessibilityNew,
                                    contentDescription = null,
                                    tint = NexoraViolet,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Accessibility Controller",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = accessibilityStatus.lastActionStatus,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                            StateBadge(
                                granted = accessibilityStatus.isConnected,
                                positiveLabel = "Enabled",
                                negativeLabel = "Setup"
                            )
                        }
                    }
                }

                // Optional Notification Listener Card
                item {
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = StatusWarning,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Notification Reader (Optional)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Reads non-sensitive notifications locally on voice command. Never uploaded.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                            StateBadge(
                                granted = permissionAudit.notificationListenerEnabled,
                                positiveLabel = "Granted",
                                negativeLabel = "Off"
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onOpenNotificationAccessSettings,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("open_notification_access_button")
                            ) {
                                Text("Notification Access Settings", color = NexoraCyan)
                            }
                            if (notifications.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = onClearNotifications,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Clear (${notifications.size})", color = TextSecondary)
                                }
                            }
                        }
                    }
                }

                // Safety & Automation Rules from Room
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = NexoraCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "SAFETY & AUTOMATION RULES",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                }

                items(automationRules, key = { it.ruleKey }) { rule ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = rule.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = rule.isEnabled,
                                onCheckedChange = { onToggleRule(rule, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBlack,
                                    checkedTrackColor = NexoraCyan
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
