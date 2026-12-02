package com.example.nexora.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.nexora.ui.components.GlassCard
import com.example.nexora.ui.components.NexoraBackground
import com.example.nexora.ui.components.NexoraTopHeader
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AboutScreen(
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
                        title = "About NEXORA",
                        subtitle = "Privacy-first native Android voice automation",
                        onBack = onBack
                    )
                }

                item {
                    GlassCard(elevated = true) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_nexora_orb),
                                contentDescription = "NEXORA VOICE AI Emblem",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(88.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "NEXORA VOICE AI",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME} • Native Kotlin & Jetpack Compose",
                                style = MaterialTheme.typography.labelMedium,
                                color = NexoraCyan
                            )
                        }
                    }
                }

                item {
                    GlassCard {
                        Text(
                            text = "Supported Hindi & English Commands",
                            style = MaterialTheme.typography.titleMedium,
                            color = NexoraCyan
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val examples = listOf(
                            "App Launch: \"व्हाट्सएप खोलो\" / \"Open WhatsApp\" / \"इंस्टाग्राम खोलो\"",
                            "Camera & Dialer: \"Open camera\" / \"Call 9876543210\" / \"9876543210 पर कॉल करो\"",
                            "YouTube & Web: \"Search YouTube for lo-fi music\" / \"Google पर weather सर्च करो\"",
                            "Timer & Alarm: \"Set timer for 5 minutes\" / \"Set alarm for 7:30 am\"",
                            "Flashlight: \"टॉर्च चालू करो\" / \"Turn off flashlight\"",
                            "Battery: \"बैटरी कितनी है?\" / \"Check battery status\"",
                            "Volume: \"आवाज कम करो\" / \"Increase volume\" / \"Mute\"",
                            "Date & Time: \"आज की तारीख बताओ\" / \"What time is it\"",
                            "Settings: \"सेटिंग्स खोलो\" / \"Open Wi-Fi settings\"",
                            "Accessibility: \"नीचे स्क्रॉल करो\" / \"Go back\" / \"Tap Settings\"",
                            "Capture: \"Take screenshot\" / \"स्क्रीन पढ़ो\""
                        )
                        examples.forEach { ex ->
                            Text(
                                text = "• $ex",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }

                item {
                    GlassCard {
                        Text(
                            text = "Security & Architecture Guarantees",
                            style = MaterialTheme.typography.titleMedium,
                            color = NexoraViolet
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "• Zero mandatory cloud backend or paid APIs\n• No INTERNET permission requested by NEXORA\n• Room SQLite & DataStore keep all history and custom commands strictly local\n• Banking, UPI, OTP, and password fields are excluded from automation\n• Optimized for Vivo Y05 (Android 16, 4 GB RAM)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}
