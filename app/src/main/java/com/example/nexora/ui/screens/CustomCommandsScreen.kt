package com.example.nexora.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.nexora.data.db.CustomCommandEntity
import com.example.nexora.engine.InstalledAppInfo
import com.example.nexora.ui.NexoraRoutes
import com.example.nexora.ui.components.GlassCard
import com.example.nexora.ui.components.NexoraBackground
import com.example.nexora.ui.components.NexoraTopHeader
import com.example.ui.theme.GlassSurfaceElevated
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CustomCommandsScreen(
    commands: List<CustomCommandEntity>,
    installedApps: List<InstalledAppInfo>,
    onSaveCommand: (CustomCommandEntity) -> Unit,
    onToggleCommand: (CustomCommandEntity, Boolean) -> Unit,
    onDeleteCommand: (Long) -> Unit,
    onBack: (() -> Unit)? = null
) {
    var editingCommand by remember { mutableStateOf<CustomCommandEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    if (showEditor) {
        CustomCommandEditorDialog(
            initial = editingCommand,
            installedApps = installedApps,
            onDismiss = {
                showEditor = false
                editingCommand = null
            },
            onSave = { saved ->
                onSaveCommand(saved)
                showEditor = false
                editingCommand = null
            }
        )
    }

    NexoraBackground {
        Scaffold(
            containerColor = Color.Transparent,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        editingCommand = null
                        showEditor = true
                    },
                    containerColor = NexoraCyan,
                    contentColor = ObsidianBlack,
                    modifier = Modifier.testTag("add_custom_command_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add custom voice command")
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp)
                ) {
                    NexoraTopHeader(
                        title = "Custom Commands",
                        subtitle = "Create personal Hindi or English shortcuts",
                        onBack = onBack
                    )

                    if (commands.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = NexoraCyan,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "No Custom Commands Yet",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Example: When I say \"Start my work\", open Slack or WhatsApp, speak a greeting, and switch dashboard.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(commands, key = { it.id }) { cmd ->
                                GlassCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "When I say: \"${cmd.triggerPhrase}\"",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TextPrimary
                                            )
                                            if (cmd.targetAppName.isNotBlank()) {
                                                Text(
                                                    text = "Open: ${cmd.targetAppName}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = NexoraCyan
                                                )
                                            }
                                            if (cmd.spokenGreeting.isNotBlank()) {
                                                Text(
                                                    text = "Speak: \"${cmd.spokenGreeting}\"",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = TextSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (cmd.dashboardTarget.isNotBlank()) {
                                                Text(
                                                    text = "Screen: ${cmd.dashboardTarget}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = NexoraViolet
                                                )
                                            }
                                        }
                                        Switch(
                                            checked = cmd.isEnabled,
                                            onCheckedChange = { onToggleCommand(cmd, it) },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = ObsidianBlack,
                                                checkedTrackColor = NexoraCyan
                                            )
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        IconButton(
                                            onClick = {
                                                editingCommand = cmd
                                                showEditor = true
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edit custom command",
                                                tint = NexoraCyan
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteCommand(cmd.id) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Delete custom command",
                                                tint = TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomCommandEditorDialog(
    initial: CustomCommandEntity?,
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onSave: (CustomCommandEntity) -> Unit
) {
    var phrase by remember { mutableStateOf(initial?.triggerPhrase ?: "") }
    var selectedPkg by remember { mutableStateOf(initial?.targetPackage ?: "") }
    var selectedAppName by remember { mutableStateOf(initial?.targetAppName ?: "") }
    var greeting by remember { mutableStateOf(initial?.spokenGreeting ?: "") }
    var targetScreen by remember { mutableStateOf(initial?.dashboardTarget ?: "") }
    var showAppPicker by remember { mutableStateOf(false) }
    var showScreenPicker by remember { mutableStateOf(false) }

    val screenOptions = listOf(
        "" to "No screen navigation",
        NexoraRoutes.DASHBOARD to "Main Dashboard",
        NexoraRoutes.HISTORY to "Command History",
        NexoraRoutes.AUTOMATION_SETTINGS to "Automation Settings"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text(if (initial == null) "New Custom Command" else "Edit Custom Command")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    label = { Text("When I say (Hindi/English)") },
                    placeholder = { Text("e.g. Start my work") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NexoraCyan,
                        unfocusedBorderColor = SubtleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_phrase_input")
                )

                Box {
                    OutlinedButton(
                        onClick = { showAppPicker = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (selectedAppName.isBlank()) "Select App (Optional)" else "App: $selectedAppName",
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(
                        expanded = showAppPicker,
                        onDismissRequest = { showAppPicker = false },
                        modifier = Modifier.height(260.dp)
                    ) {
                        DropdownMenuItem(
                            text = { Text("None") },
                            onClick = {
                                selectedPkg = ""
                                selectedAppName = ""
                                showAppPicker = false
                            }
                        )
                        installedApps.forEach { app ->
                            DropdownMenuItem(
                                text = { Text(app.appName) },
                                onClick = {
                                    selectedPkg = app.packageName
                                    selectedAppName = app.appName
                                    showAppPicker = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = greeting,
                    onValueChange = { greeting = it },
                    label = { Text("Speak Greeting (Optional)") },
                    placeholder = { Text("e.g. Have a productive day!") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NexoraCyan,
                        unfocusedBorderColor = SubtleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_greeting_input")
                )

                Box {
                    OutlinedButton(
                        onClick = { showScreenPicker = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        val label = screenOptions.firstOrNull { it.first == targetScreen }?.second
                            ?: "Select Dashboard"
                        Text(text = label, color = TextPrimary)
                    }
                    DropdownMenu(
                        expanded = showScreenPicker,
                        onDismissRequest = { showScreenPicker = false }
                    ) {
                        screenOptions.forEach { (route, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    targetScreen = route
                                    showScreenPicker = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (phrase.isNotBlank()) {
                        onSave(
                            CustomCommandEntity(
                                id = initial?.id ?: 0,
                                triggerPhrase = phrase.trim(),
                                targetPackage = selectedPkg,
                                targetAppName = selectedAppName,
                                spokenGreeting = greeting.trim(),
                                dashboardTarget = targetScreen,
                                isEnabled = initial?.isEnabled ?: true,
                                createdAt = initial?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_custom_command_button")
            ) {
                Text("Save", color = NexoraCyan)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
