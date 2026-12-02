package com.example.nexora.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.nexora.ui.components.GlassCard
import com.example.nexora.ui.components.NexoraBackground
import com.example.ui.theme.GlassSurfaceElevated
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

private data class OnboardingSlide(
    val title: String,
    val subtitle: String,
    val examples: List<String>,
    val icon: ImageVector
)

@Composable
fun OnboardingScreen(
    micGranted: Boolean,
    onMicPermissionResult: () -> Unit,
    onFinishOnboarding: () -> Unit
) {
    val slides = listOf(
        OnboardingSlide(
            title = "Speak Naturally in Hindi or English",
            subtitle = "NEXORA understands Hindi, English, and mixed Hinglish voice commands using Android's SpeechRecognizer and replies aloud.",
            examples = listOf(
                "\"व्हाट्सएप खोलो\"  •  \"Open WhatsApp\"",
                "\"टॉर्च चालू करो\"  •  \"Turn on flashlight\"",
                "\"बैटरी कितनी है?\"  •  \"Check battery status\""
            ),
            icon = Icons.Default.Translate
        ),
        OnboardingSlide(
            title = "Real Android Device & Screen Control",
            subtitle = "Launch apps, adjust volume, toggle flashlight, check device info, and optionally enable Accessibility for scrolling, back, and UI tapping.",
            examples = listOf(
                "Manual user-approved Accessibility setup",
                "Emergency Stop button always available",
                "Banking, UPI, OTP & password screens strictly blocked"
            ),
            icon = Icons.Default.AccessibilityNew
        ),
        OnboardingSlide(
            title = "100% Local-First & Private",
            subtitle = "No cloud servers, no account login, and no background recording. Your custom commands and history remain strictly on your device.",
            examples = listOf(
                "No unnecessary INTERNET permission",
                "Push-to-talk works independently",
                "Optional Wake Word with visible notification"
            ),
            icon = Icons.Default.Lock
        )
    )

    val pagerState = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onMicPermissionResult()
    }

    NexoraBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 580.dp)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NEXORA VOICE AI",
                        style = MaterialTheme.typography.titleMedium,
                        color = NexoraCyan
                    )
                    TextButton(
                        onClick = onFinishOnboarding,
                        modifier = Modifier.testTag("onboarding_skip_button")
                    ) {
                        Text("Skip", color = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Image(
                    painter = painterResource(id = R.drawable.img_automation_banner),
                    contentDescription = "Nexora Voice Automation Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clip(RoundedCornerShape(20.dp))
                )

                Spacer(modifier = Modifier.height(18.dp))

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { page ->
                    val slide = slides[page]
                    GlassCard(
                        modifier = Modifier.fillMaxSize(),
                        elevated = true
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(NexoraCyan.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = slide.icon,
                                    contentDescription = slide.title,
                                    tint = NexoraCyan,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = slide.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = slide.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            slide.examples.forEach { line ->
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NexoraViolet.copy(alpha = 0.95f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Page indicators
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(slides.size) { index ->
                        val active = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (active) 24.dp else 8.dp)
                                .clip(CircleShape)
                                .background(if (active) NexoraCyan else GlassSurfaceElevated)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (!micGranted) {
                    OutlinedButton(
                        onClick = { micLauncher.launch(android.Manifest.permission.RECORD_AUDIO) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("onboarding_mic_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            tint = NexoraCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Grant Microphone Access", color = TextPrimary)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Button(
                    onClick = {
                        if (pagerState.currentPage < slides.lastIndex) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        } else {
                            onFinishOnboarding()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("onboarding_next_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NexoraCyan,
                        contentColor = ObsidianBlack
                    )
                ) {
                    Text(
                        text = if (pagerState.currentPage < slides.lastIndex) "Continue" else "Launch NEXORA",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}
