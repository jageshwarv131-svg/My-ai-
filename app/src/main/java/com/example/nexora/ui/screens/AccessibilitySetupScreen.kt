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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.nexora.service.AccessibilityStatusSnapshot
import com.example.nexora.ui.components.GlassCard
import com.example.nexora.ui.components.NexoraBackground
import com.example.nexora.ui.components.NexoraTopHeader
import com.example.nexora.ui.components.StateBadge
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AccessibilitySetupScreen(
    status: AccessibilityStatusSnapshot,
    onOpenSystemAccessibilitySettings: () -> Unit,
    onBack: () -> Unit
) {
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
                        title = "Accessibility Setup",
                        subtitle = "Manual user-approved screen automation",
                        onBack = onBack
                    )
                }

                item {
                    GlassCard(elevated = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.AccessibilityNew,
                                    contentDescription = null,
                                    tint = NexoraCyan,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "NEXORA Accessibility Service",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = status.lastActionStatus,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                            StateBadge(
                                granted = status.isConnected,
                                positiveLabel = "Active",
                                negativeLabel = "Disabled"
                            )
                        }
                    }
                }

                item {
                    GlassCard {
                        Text(
                            text = "Why Accessibility Access Is Needed",
                            style = MaterialTheme.typography.titleMedium,
                            color = NexoraCyan
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val allowedItems = listOf(
                            "Scroll up or down when you say \"Scroll down\" or \"नीचे स्क्रॉल करो\"",
                            "Navigate Back, Home, or Recents when you say \"Go back\" or \"वापस जाओ\"",
                            "Tap a visible UI button by its accessible label",
                            "Trigger the official system screenshot action on request",
                            "Read non-sensitive visible text aloud locally"
                        )
                        allowedItems.forEach { line ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = StatusSuccess,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }

                item {
                    GlassCard {
                        Text(
                            text = "Strict Security & Privacy Boundaries",
                            style = MaterialTheme.typography.titleMedium,
                            color = StatusError
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val blockedItems = listOf(
                            "Never enabled silently — you must manually toggle it in Android Settings",
                            "Never collects passwords, PINs, CVVs, or OTPs",
                            "Never automates banking, UPI, or payment confirmation screens",
                            "Zero network transmission of screen content"
                        )
                        blockedItems.forEach { line ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Icon(
                                    imageVector = Icons.Default.Block,
                                    contentDescription = null,
                                    tint = StatusError,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }

                item {
                    GlassCard {
                        Text(
                            text = "Steps on Vivo Y05 (Android 16)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "1. Tap \"Open Accessibility Settings\" below.\n2. Scroll to Downloaded Apps > NEXORA VOICE AI.\n3. Switch \"Use NEXORA VOICE AI\" ON and confirm.\n4. Note: On Android 13–16 sideloaded APKs, if the toggle is restricted, open App Info > top-right 3-dot menu > Allow restricted settings first.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onOpenSystemAccessibilitySettings,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NexoraCyan,
                                contentColor = ObsidianBlack
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("open_accessibility_settings_button")
                        ) {
                            Text(
                                text = "Open Accessibility Settings",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
    }
}
