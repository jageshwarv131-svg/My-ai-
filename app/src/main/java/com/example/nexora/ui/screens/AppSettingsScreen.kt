package com.example.nexora.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.nexora.data.prefs.LanguageMode
import com.example.nexora.data.prefs.NexoraPreferences
import com.example.nexora.engine.RecognitionCapabilities
import com.example.nexora.engine.TtsVoiceOption
import com.example.nexora.ui.components.GlassCard
import com.example.nexora.ui.components.NexoraBackground
import com.example.nexora.ui.components.NexoraTopHeader
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun AppSettingsScreen(
    preferences: NexoraPreferences,
    recognitionCapabilities: RecognitionCapabilities,
    ttsReady: Boolean,
    hindiTtsAvailable: Boolean,
    availableVoices: List<TtsVoiceOption>,
    activeVoiceLabel: String,
    onLanguageSelected: (LanguageMode) -> Unit,
    onToggleTts: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onSelectVoice: (String) -> Unit,
    onToggleSoundCues: (Boolean) -> Unit,
    onTestVoice: () -> Unit,
    onTogglePreferOnDevice: (Boolean) -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAccessibilitySetup: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit
) {
    var showVoicePicker by remember { mutableStateOf(false) }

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
                        title = "App Settings",
                        subtitle = "Voice language, Natural Human Voice, and privacy controls",
                        onBack = onBack
                    )
                }

                item {
                    GlassCard {
                        Text(
                            text = "Recognition Language",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Choose Hindi, English, or Auto Detect for mixed bilingual voice commands.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LanguageMode.entries.forEach { mode ->
                                val selected = preferences.languageMode == mode
                                FilterChip(
                                    selected = selected,
                                    onClick = { onLanguageSelected(mode) },
                                    label = { Text(mode.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = GlassSurface,
                                        labelColor = TextSecondary,
                                        selectedContainerColor = NexoraCyan.copy(alpha = 0.18f),
                                        selectedLabelColor = NexoraCyan
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = SubtleBorder,
                                        selectedBorderColor = NexoraCyan.copy(alpha = 0.5f)
                                    )
                                )
                            }
                        }
                    }
                }

                item {
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Spoken Voice Feedback (TTS)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = when {
                                        !ttsReady -> "TextToSpeech engine unavailable"
                                        hindiTtsAvailable -> "Active: $activeVoiceLabel • Hindi & English ready"
                                        else -> "Active: $activeVoiceLabel • English/Hinglish voice active"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = preferences.ttsEnabled,
                                onCheckedChange = onToggleTts,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBlack,
                                    checkedTrackColor = NexoraCyan
                                ),
                                modifier = Modifier.testTag("settings_tts_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Natural Human Voice",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box {
                            val selectedLabel = availableVoices
                                .firstOrNull { it.name == preferences.selectedVoiceName }
                                ?.displayLabel
                                ?: "Auto Best Natural Voice (HD Local)"
                            OutlinedButton(
                                onClick = { showVoicePicker = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = selectedLabel,
                                    color = NexoraCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            DropdownMenu(
                                expanded = showVoicePicker,
                                onDismissRequest = { showVoicePicker = false },
                                modifier = Modifier.height(260.dp)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Auto Best Natural Voice (Recommended)") },
                                    onClick = {
                                        onSelectVoice("")
                                        showVoicePicker = false
                                    }
                                )
                                availableVoices.forEach { voice ->
                                    DropdownMenuItem(
                                        text = { Text(voice.displayLabel) },
                                        onClick = {
                                            onSelectVoice(voice.name)
                                            showVoicePicker = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Speech Rate: ${(preferences.ttsSpeechRate * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        Slider(
                            value = preferences.ttsSpeechRate,
                            onValueChange = onSpeechRateChange,
                            valueRange = 0.6f..1.5f,
                            colors = SliderDefaults.colors(
                                thumbColor = NexoraCyan,
                                activeTrackColor = NexoraCyan
                            )
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = onTestVoice,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("settings_test_voice_button")
                        ) {
                            Text("Test Assistant Voice Now", color = NexoraCyan)
                        }
                    }
                }

                item {
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mic Listening Sound Cues",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Plays a short audio chime when listening starts and completes.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = preferences.soundCuesEnabled,
                                onCheckedChange = onToggleSoundCues,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBlack,
                                    checkedTrackColor = NexoraCyan
                                )
                            )
                        }
                    }
                }

                item {
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Prefer On-Device Speech Recognition",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (recognitionCapabilities.isOnDeviceAvailable) {
                                        "On-device recognizer is detected; if an offline Hindi/English pack is missing, Nexora automatically falls back to system speech recognition."
                                    } else {
                                        "Uses the installed system SpeechRecognizer provider for reliable Hindi and English voice recognition."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = preferences.preferOnDeviceSpeech,
                                onCheckedChange = onTogglePreferOnDevice,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBlack,
                                    checkedTrackColor = NexoraCyan
                                )
                            )
                        }
                    }
                }

                item {
                    SettingsNavCard(
                        title = "Permission Manager",
                        subtitle = "Inspect & manage Microphone, Notifications, Accessibility & Battery",
                        testTag = "settings_permissions_nav",
                        onClick = onOpenPermissions
                    )
                }

                item {
                    SettingsNavCard(
                        title = "Accessibility Setup Guide",
                        subtitle = "Manual setup steps & security boundaries for Vivo / Android 16",
                        testTag = "settings_accessibility_nav",
                        onClick = onOpenAccessibilitySetup
                    )
                }

                item {
                    SettingsNavCard(
                        title = "About NEXORA VOICE AI",
                        subtitle = "Supported Hindi & English commands, privacy architecture, version info",
                        testTag = "settings_about_nav",
                        onClick = onOpenAbout
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsNavCard(
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    GlassCard(onClick = onClick, modifier = Modifier.testTag(testTag)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = title,
                tint = NexoraCyan
            )
        }
    }
}
