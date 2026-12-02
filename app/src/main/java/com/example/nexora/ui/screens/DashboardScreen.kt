package com.example.nexora.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.SwipeDown
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.nexora.data.db.CommandHistoryEntity
import com.example.nexora.data.prefs.LanguageMode
import com.example.nexora.data.prefs.NexoraPreferences
import com.example.nexora.engine.AssistantSessionState
import com.example.nexora.engine.InstalledAppInfo
import com.example.nexora.engine.ListeningState
import com.example.nexora.engine.PermissionAudit
import com.example.nexora.service.AccessibilityStatusSnapshot
import com.example.nexora.service.WakeWordServiceState
import com.example.nexora.ui.components.ErrorBanner
import com.example.nexora.ui.components.GlassCard
import com.example.nexora.ui.components.MicControlButton
import com.example.nexora.ui.components.NexoraBackground
import com.example.nexora.ui.components.StatusPill
import com.example.nexora.ui.components.VoiceWaveformVisualizer
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceElevated
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraViolet
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    preferences: NexoraPreferences,
    sessionState: AssistantSessionState,
    listeningState: ListeningState,
    rmsLevel: Float,
    partialText: String,
    isSpeaking: Boolean,
    ttsReady: Boolean,
    isTorchOn: Boolean,
    usingOnDeviceSpeech: Boolean,
    permissionAudit: PermissionAudit,
    accessibilityStatus: AccessibilityStatusSnapshot,
    wakeWordState: WakeWordServiceState,
    installedApps: List<InstalledAppInfo>,
    recentHistory: List<CommandHistoryEntity>,
    onMicClick: () -> Unit,
    onRetryVoice: () -> Unit,
    onDismissError: () -> Unit,
    systemVoiceDialogIntent: Intent,
    onSubmitTextCommand: (String) -> Unit,
    onLaunchInstalledApp: (InstalledAppInfo) -> Unit,
    onTestVoice: () -> Unit,
    onLanguageSelected: (LanguageMode) -> Unit,
    onToggleFlashlight: () -> Unit,
    onSpeakResponse: () -> Unit,
    onStopSpeaking: () -> Unit,
    onEmergencyStop: () -> Unit,
    onConfirmAction: () -> Unit,
    onDismissConfirmation: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onNavigateSettings: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateAccessibilitySetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    var typedCommand by remember { mutableStateOf("") }
    var showAppDrawerDialog by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (granted) onMicClick()
    }

    val systemVoiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val heard = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (heard.isNotBlank()) {
                onSubmitTextCommand(heard)
            }
        }
    }

    sessionState.pendingConfirmation?.let { pending ->
        AlertDialog(
            onDismissRequest = onDismissConfirmation,
            containerColor = GlassSurfaceElevated,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text(pending.actionTitle) },
            text = { Text(pending.actionDescription) },
            confirmButton = {
                TextButton(
                    onClick = onConfirmAction,
                    modifier = Modifier.testTag("confirm_sensitive_action_button")
                ) {
                    Text("Confirm", color = NexoraCyan)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissConfirmation) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (showAppDrawerDialog) {
        InstalledAppsPickerDialog(
            apps = installedApps,
            onDismiss = { showAppDrawerDialog = false },
            onSelectApp = { app ->
                showAppDrawerDialog = false
                onLaunchInstalledApp(app)
            }
        )
    }

    NexoraBackground(modifier = modifier) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Logo, Title & Settings shortcut
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_nexora_orb),
                                contentDescription = "NEXORA VOICE AI Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "NEXORA VOICE AI",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (usingOnDeviceSpeech) {
                                        "On-Device Speech Active"
                                    } else if (permissionAudit.speechServiceAvailable) {
                                        "System Speech Engine Ready"
                                    } else {
                                        "Speech Engine Unavailable (Type Below)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = onNavigateSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("dashboard_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "App Settings",
                                tint = TextPrimary
                            )
                        }
                    }
                }

                // 2. Assistant Status + Language Selector + Emergency Stop
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val statusColor = when {
                            listeningState is ListeningState.Listening -> NexoraCyan
                            listeningState is ListeningState.Error -> StatusError
                            wakeWordState.isRunning -> StatusSuccess
                            isSpeaking -> NexoraViolet
                            else -> TextSecondary
                        }
                        val statusText = when {
                            listeningState is ListeningState.Listening -> "Listening..."
                            listeningState is ListeningState.Processing -> "Processing..."
                            wakeWordState.isRunning -> "Wake Word: \"${wakeWordState.wakePhrase}\""
                            isSpeaking -> "Speaking..."
                            else -> sessionState.statusLabel
                        }
                        StatusPill(label = statusText, accentColor = statusColor)

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = StatusError.copy(alpha = 0.14f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onEmergencyStop)
                                .testTag("emergency_stop_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.StopCircle,
                                    contentDescription = "Emergency Stop",
                                    tint = StatusError,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Stop All",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StatusError
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Language Mode Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LanguageMode.entries.forEach { mode ->
                            val selected = preferences.languageMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onLanguageSelected(mode) },
                                label = {
                                    Text(
                                        text = mode.nativeLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = GlassSurface,
                                    labelColor = TextSecondary,
                                    selectedContainerColor = NexoraCyan.copy(alpha = 0.18f),
                                    selectedLabelColor = NexoraCyan
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = SubtleBorder.copy(alpha = 0.5f),
                                    selectedBorderColor = NexoraCyan.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.testTag("lang_chip_${mode.name.lowercase()}")
                            )
                        }
                    }
                }

                // Media volume 0% warning or TTS Test Banner
                if (sessionState.isMediaVolumeZero && preferences.ttsEnabled) {
                    item {
                        GlassCard(onClick = onTestVoice) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VolumeOff,
                                    contentDescription = null,
                                    tint = StatusWarning,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Media Volume Is Muted (0%)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = StatusWarning
                                    )
                                    Text(
                                        text = "Tap here to unmute and test Nexora's spoken voice.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Error banner if SpeechRecognizer hit an error
                if (listeningState is ListeningState.Error) {
                    item {
                        ErrorBanner(
                            message = listeningState.message,
                            onRetry = onRetryVoice,
                            onDismiss = onDismissError
                        )
                    }
                }

                // 3 & 4. Animated Voice Waveform + Large Circular Microphone Control
                item {
                    GlassCard(elevated = true) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            VoiceWaveformVisualizer(
                                listeningState = listeningState,
                                rmsLevel = rmsLevel,
                                isSpeaking = isSpeaking
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            MicControlButton(
                                listeningState = listeningState,
                                rmsLevel = rmsLevel,
                                onClick = {
                                    if (permissionAudit.microphoneGranted) {
                                        onMicClick()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = when {
                                    !permissionAudit.microphoneGranted -> "Tap mic to grant microphone permission"
                                    listeningState is ListeningState.Listening ->
                                        partialText.ifBlank { "Speak now in Hindi or English..." }
                                    listeningState is ListeningState.Processing -> "Understanding your command..."
                                    else -> "Tap mic to speak (Push-to-Talk)"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (listeningState is ListeningState.Listening) NexoraCyan else TextSecondary
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            TextButton(
                                onClick = {
                                    runCatching { systemVoiceLauncher.launch(systemVoiceDialogIntent) }
                                },
                                modifier = Modifier.testTag("system_voice_dialog_button")
                            ) {
                                Text(
                                    text = "Use System Voice Popup",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NexoraCyan.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }

                // 5 & 6. Recognized Command & Assistant Response Display + Text Input + Test Voice
                item {
                    GlassCard {
                        Text(
                            text = "RECOGNIZED COMMAND",
                            style = MaterialTheme.typography.labelSmall,
                            color = NexoraCyan
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = sessionState.lastRecognizedCommand.ifBlank { "No voice command yet" },
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (ttsReady) "NEXORA RESPONSE (VOICE ON)" else "NEXORA RESPONSE",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexoraViolet
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = onTestVoice,
                                    modifier = Modifier.testTag("test_voice_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.RecordVoiceOver,
                                        contentDescription = "Test assistant voice",
                                        tint = NexoraCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Test Voice", color = NexoraCyan)
                                }
                                IconButton(
                                    onClick = { if (isSpeaking) onStopSpeaking() else onSpeakResponse() },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("tts_replay_button")
                                ) {
                                    Icon(
                                        imageVector = if (isSpeaking) Icons.Default.Close else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = if (isSpeaking) "Stop speaking" else "Speak response",
                                        tint = NexoraCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = sessionState.lastResponseMessage,
                            style = MaterialTheme.typography.bodyLarge,
                            color = when (sessionState.lastCommandSuccess) {
                                true -> TextPrimary
                                false -> StatusWarning
                                null -> TextSecondary
                            }
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = typedCommand,
                            onValueChange = { typedCommand = it },
                            placeholder = {
                                Text(
                                    "Type command (e.g. Open YouTube / व्हाट्सएप खोलो)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        if (typedCommand.isNotBlank()) {
                                            onSubmitTextCommand(typedCommand)
                                            typedCommand = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("send_text_command_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Run text command",
                                        tint = NexoraCyan
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = {
                                if (typedCommand.isNotBlank()) {
                                    onSubmitTextCommand(typedCommand)
                                    typedCommand = ""
                                }
                            }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NexoraCyan.copy(alpha = 0.6f),
                                unfocusedBorderColor = SubtleBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                cursorColor = NexoraCyan
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("text_command_input")
                        )
                    }
                }

                // 7. Installed Apps Quick Launcher
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "OPEN INSTALLED APPS (${installedApps.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        TextButton(
                            onClick = { showAppDrawerDialog = true },
                            modifier = Modifier.testTag("browse_all_apps_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Apps,
                                contentDescription = "Browse all apps",
                                tint = NexoraCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("All Apps", color = NexoraCyan)
                        }
                    }

                    if (installedApps.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(installedApps.take(12), key = { it.packageName }) { app ->
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onLaunchInstalledApp(app) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = GlassSurface,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        SubtleBorder.copy(alpha = 0.55f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = "Open ${app.appName}",
                                            tint = NexoraViolet,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = app.appName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TextPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Accessibility status banner if off
                if (!accessibilityStatus.isConnected) {
                    item {
                        GlassCard(
                            onClick = onNavigateAccessibilitySetup,
                            modifier = Modifier.testTag("accessibility_banner_card")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = StatusWarning,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Enable Screen Automation (Optional)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Tap to manually enable Accessibility for scroll, back, tap, and screenshot commands.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // 8. Quick Actions
                item {
                    Text(
                        text = "QUICK ACTIONS",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickActionChip(
                            label = if (isTorchOn) "Torch Off" else "Torch On",
                            icon = if (isTorchOn) Icons.Default.FlashlightOff else Icons.Default.FlashlightOn,
                            onClick = onToggleFlashlight,
                            testTag = "quick_flashlight"
                        )
                        QuickActionChip(
                            label = "Camera",
                            icon = Icons.Default.CameraAlt,
                            onClick = { onSubmitTextCommand("Open camera") },
                            testTag = "quick_camera"
                        )
                        QuickActionChip(
                            label = "Battery",
                            icon = Icons.Default.BatteryStd,
                            onClick = { onSubmitTextCommand("Check battery status") },
                            testTag = "quick_battery"
                        )
                        QuickActionChip(
                            label = "Date & Time",
                            icon = Icons.Default.Schedule,
                            onClick = { onSubmitTextCommand("आज की तारीख बताओ") },
                            testTag = "quick_datetime"
                        )
                        QuickActionChip(
                            label = "Settings",
                            icon = Icons.Default.Settings,
                            onClick = { onSubmitTextCommand("Open settings") },
                            testTag = "quick_settings"
                        )
                        QuickActionChip(
                            label = "Scroll Down",
                            icon = Icons.Default.SwipeDown,
                            onClick = { onSubmitTextCommand("Scroll down") },
                            testTag = "quick_scroll"
                        )
                        QuickActionChip(
                            label = "Screenshot",
                            icon = Icons.Default.Screenshot,
                            onClick = { onSubmitTextCommand("Take screenshot") },
                            testTag = "quick_screenshot"
                        )
                    }
                }

                // 9. Recent Command History
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RECENT HISTORY",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        TextButton(
                            onClick = onNavigateHistory,
                            modifier = Modifier.testTag("view_all_history_button")
                        ) {
                            Text("View All", color = NexoraCyan)
                        }
                    }
                }

                if (recentHistory.isEmpty()) {
                    item {
                        GlassCard {
                            Text(
                                text = "No commands executed yet. Try tapping Battery, opening an app above, or speaking \"व्हाट्सएप खोलो\".",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    items(recentHistory, key = { it.id }) { item ->
                        HistoryPreviewRow(
                            entry = item,
                            onReplay = { onSubmitTextCommand(item.rawCommand) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InstalledAppsPickerDialog(
    apps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onSelectApp: (InstalledAppInfo) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        if (query.isBlank()) apps
        else apps.filter {
            it.appName.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text("Installed Launchable Apps") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                    placeholder = { Text("Search apps...", color = TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NexoraCyan,
                        unfocusedBorderColor = SubtleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(filtered, key = { it.packageName }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectApp(app) }
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open ${app.appName}",
                                tint = NexoraCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = NexoraCyan)
            }
        }
    )
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = GlassSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = NexoraCyan,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HistoryPreviewRow(
    entry: CommandHistoryEntity,
    onReplay: () -> Unit
) {
    GlassCard(onClick = onReplay) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (entry.isSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = if (entry.isSuccess) StatusSuccess else StatusWarning,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.rawCommand,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.responseMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
