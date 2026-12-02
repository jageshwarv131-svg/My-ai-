package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.nexora.NexoraApplication
import com.example.nexora.ui.NexoraRoutes
import com.example.nexora.ui.NexoraViewModel
import com.example.nexora.ui.screens.AboutScreen
import com.example.nexora.ui.screens.AccessibilitySetupScreen
import com.example.nexora.ui.screens.AppSettingsScreen
import com.example.nexora.ui.screens.AutomationSettingsScreen
import com.example.nexora.ui.screens.CommandHistoryScreen
import com.example.nexora.ui.screens.CustomCommandsScreen
import com.example.nexora.ui.screens.DashboardScreen
import com.example.nexora.ui.screens.OnboardingScreen
import com.example.nexora.ui.screens.PermissionManagerScreen
import com.example.nexora.ui.screens.SplashScreen
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraTheme
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private data class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {

    private val viewModel: NexoraViewModel by viewModels {
        NexoraViewModel.Factory((application as NexoraApplication).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NexoraTheme {
                NexoraAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemAudit()
        viewModel.loadInstalledApps()
    }
}

@Composable
private fun NexoraAppRoot(viewModel: NexoraViewModel) {
    val navController = rememberNavController()
    val context = LocalContext.current

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
    val listeningState by viewModel.listeningState.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.rmsLevel.collectAsStateWithLifecycle()
    val partialText by viewModel.partialText.collectAsStateWithLifecycle()
    val usingOnDeviceSpeech by viewModel.usingOnDeviceSpeech.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val ttsReady by viewModel.ttsReady.collectAsStateWithLifecycle()
    val hindiTtsAvailable by viewModel.hindiTtsAvailable.collectAsStateWithLifecycle()
    val availableVoices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val activeVoiceLabel by viewModel.activeVoiceLabel.collectAsStateWithLifecycle()
    val isTorchOn by viewModel.isTorchOn.collectAsStateWithLifecycle()
    val accessibilityStatus by viewModel.accessibilityStatus.collectAsStateWithLifecycle()
    val wakeWordState by viewModel.wakeWordState.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val recentHistory by viewModel.recentHistory.collectAsStateWithLifecycle()
    val allHistory by viewModel.allHistory.collectAsStateWithLifecycle()
    val customCommands by viewModel.customCommands.collectAsStateWithLifecycle()
    val automationRules by viewModel.automationRules.collectAsStateWithLifecycle()
    val permissionAudit by viewModel.permissionAudit.collectAsStateWithLifecycle()
    val recognitionCapabilities by viewModel.recognitionCapabilities.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.navigationRequests.collect { route ->
            if (route.isNotBlank()) {
                navController.navigate(route) {
                    launchSingleTop = true
                }
            }
        }
    }

    val topLevelTabs = listOf(
        TopLevelTab(
            route = NexoraRoutes.DASHBOARD,
            label = "Assistant",
            selectedIcon = Icons.Filled.GraphicEq,
            unselectedIcon = Icons.Outlined.GraphicEq,
            testTag = "nav_dashboard"
        ),
        TopLevelTab(
            route = NexoraRoutes.CUSTOM_COMMANDS,
            label = "Commands",
            selectedIcon = Icons.Filled.AutoAwesome,
            unselectedIcon = Icons.Outlined.AutoAwesome,
            testTag = "nav_custom_commands"
        ),
        TopLevelTab(
            route = NexoraRoutes.HISTORY,
            label = "History",
            selectedIcon = Icons.Filled.History,
            unselectedIcon = Icons.Outlined.History,
            testTag = "nav_history"
        ),
        TopLevelTab(
            route = NexoraRoutes.AUTOMATION_SETTINGS,
            label = "Automation",
            selectedIcon = Icons.Filled.Tune,
            unselectedIcon = Icons.Outlined.Tune,
            testTag = "nav_automation"
        )
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in topLevelTabs.map { it.route }

    fun launchSafe(intent: Intent) {
        runCatching { context.startActivity(intent) }
    }

    Scaffold(
        containerColor = ObsidianBlack,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = DeepSpace,
                    tonalElevation = 0.dp
                ) {
                    topLevelTabs.forEach { tab ->
                        val selected = navBackStackEntry?.destination?.hierarchy?.any {
                            it.route == tab.route
                        } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = NexoraCyan,
                                selectedTextColor = NexoraCyan,
                                indicatorColor = NexoraCyan.copy(alpha = 0.14f),
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = NexoraRoutes.SPLASH
            ) {
                composable(NexoraRoutes.SPLASH) {
                    SplashScreen(
                        onboardingCompleted = preferences.onboardingCompleted,
                        onNavigateNext = { done ->
                            val next = if (done) NexoraRoutes.DASHBOARD else NexoraRoutes.ONBOARDING
                            navController.navigate(next) {
                                popUpTo(NexoraRoutes.SPLASH) { inclusive = true }
                            }
                        }
                    )
                }

                composable(NexoraRoutes.ONBOARDING) {
                    OnboardingScreen(
                        micGranted = permissionAudit.microphoneGranted,
                        onMicPermissionResult = { viewModel.refreshSystemAudit() },
                        onFinishOnboarding = {
                            viewModel.completeOnboarding()
                            navController.navigate(NexoraRoutes.DASHBOARD) {
                                popUpTo(NexoraRoutes.ONBOARDING) { inclusive = true }
                            }
                        }
                    )
                }

                composable(NexoraRoutes.DASHBOARD) {
                    DashboardScreen(
                        preferences = preferences,
                        sessionState = sessionState,
                        listeningState = listeningState,
                        rmsLevel = rmsLevel,
                        partialText = partialText,
                        isSpeaking = isSpeaking,
                        ttsReady = ttsReady,
                        isTorchOn = isTorchOn,
                        usingOnDeviceSpeech = usingOnDeviceSpeech,
                        permissionAudit = permissionAudit,
                        accessibilityStatus = accessibilityStatus,
                        wakeWordState = wakeWordState,
                        installedApps = installedApps,
                        recentHistory = recentHistory,
                        onMicClick = { viewModel.onMicButtonTapped() },
                        onRetryVoice = { viewModel.retryVoiceListening() },
                        onDismissError = { viewModel.clearListeningError() },
                        systemVoiceDialogIntent = viewModel.buildSystemVoiceDialogIntent(),
                        onSubmitTextCommand = { viewModel.submitTextCommand(it) },
                        onLaunchInstalledApp = { app -> viewModel.launchInstalledApp(app) },
                        onTestVoice = { viewModel.testAssistantVoice() },
                        onLanguageSelected = { viewModel.setLanguageMode(it) },
                        onToggleFlashlight = { viewModel.toggleFlashlightQuick() },
                        onSpeakResponse = { viewModel.speakLastResponse() },
                        onStopSpeaking = { viewModel.stopSpeaking() },
                        onEmergencyStop = { viewModel.emergencyStop() },
                        onConfirmAction = { viewModel.confirmPendingAction() },
                        onDismissConfirmation = { viewModel.dismissPendingAction() },
                        onRefreshPermissions = { viewModel.refreshSystemAudit() },
                        onNavigateSettings = { navController.navigate(NexoraRoutes.SETTINGS) },
                        onNavigateHistory = { navController.navigate(NexoraRoutes.HISTORY) },
                        onNavigateAccessibilitySetup = {
                            navController.navigate(NexoraRoutes.ACCESSIBILITY_SETUP)
                        }
                    )
                }

                composable(NexoraRoutes.CUSTOM_COMMANDS) {
                    CustomCommandsScreen(
                        commands = customCommands,
                        installedApps = installedApps,
                        onSaveCommand = { viewModel.saveCustomCommand(it) },
                        onToggleCommand = { cmd, enabled -> viewModel.toggleCustomCommand(cmd, enabled) },
                        onDeleteCommand = { viewModel.deleteCustomCommand(it) }
                    )
                }

                composable(NexoraRoutes.HISTORY) {
                    CommandHistoryScreen(
                        history = allHistory,
                        onReplayCommand = { cmd ->
                            viewModel.submitTextCommand(cmd)
                            navController.navigate(NexoraRoutes.DASHBOARD) {
                                launchSingleTop = true
                            }
                        },
                        onDeleteItem = { viewModel.deleteHistoryItem(it) },
                        onClearAll = { viewModel.clearHistory() }
                    )
                }

                composable(NexoraRoutes.AUTOMATION_SETTINGS) {
                    AutomationSettingsScreen(
                        preferences = preferences,
                        permissionAudit = permissionAudit,
                        accessibilityStatus = accessibilityStatus,
                        wakeWordState = wakeWordState,
                        automationRules = automationRules,
                        notifications = notifications,
                        onToggleWakeWord = { enable -> viewModel.toggleWakeWordService(context, enable) },
                        onUpdateWakePhrase = { viewModel.setWakeWordPhrase(it) },
                        onToggleRule = { rule, enabled -> viewModel.toggleAutomationRule(rule, enabled) },
                        onClearNotifications = { viewModel.clearNotificationBuffer() },
                        onEmergencyStop = { viewModel.emergencyStop() },
                        onOpenAccessibilitySetup = {
                            navController.navigate(NexoraRoutes.ACCESSIBILITY_SETUP)
                        },
                        onOpenNotificationAccessSettings = {
                            launchSafe(viewModel.getPermissionManager().buildNotificationListenerSettingsIntent())
                        },
                        onRefreshPermissions = { viewModel.refreshSystemAudit() }
                    )
                }

                composable(NexoraRoutes.ACCESSIBILITY_SETUP) {
                    AccessibilitySetupScreen(
                        status = accessibilityStatus,
                        onOpenSystemAccessibilitySettings = {
                            launchSafe(viewModel.getPermissionManager().buildAccessibilitySettingsIntent())
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(NexoraRoutes.PERMISSIONS) {
                    PermissionManagerScreen(
                        audit = permissionAudit,
                        recognitionCapabilities = recognitionCapabilities,
                        onRefresh = { viewModel.refreshSystemAudit() },
                        onOpenAppSettings = {
                            launchSafe(viewModel.getPermissionManager().buildAppSettingsIntent())
                        },
                        onOpenAccessibilitySettings = {
                            launchSafe(viewModel.getPermissionManager().buildAccessibilitySettingsIntent())
                        },
                        onOpenNotificationListenerSettings = {
                            launchSafe(viewModel.getPermissionManager().buildNotificationListenerSettingsIntent())
                        },
                        onOpenBatterySettings = {
                            launchSafe(viewModel.getPermissionManager().buildBatteryOptimizationSettingsIntent())
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(NexoraRoutes.SETTINGS) {
                    AppSettingsScreen(
                        preferences = preferences,
                        recognitionCapabilities = recognitionCapabilities,
                        ttsReady = ttsReady,
                        hindiTtsAvailable = hindiTtsAvailable,
                        availableVoices = availableVoices,
                        activeVoiceLabel = activeVoiceLabel,
                        onLanguageSelected = { viewModel.setLanguageMode(it) },
                        onToggleTts = { viewModel.setTtsEnabled(it) },
                        onSpeechRateChange = { viewModel.setTtsSpeechRate(it) },
                        onSelectVoice = { viewModel.setSelectedVoiceName(it) },
                        onToggleSoundCues = { viewModel.setSoundCuesEnabled(it) },
                        onTestVoice = { viewModel.testAssistantVoice() },
                        onTogglePreferOnDevice = { viewModel.setPreferOnDeviceSpeech(it) },
                        onOpenPermissions = { navController.navigate(NexoraRoutes.PERMISSIONS) },
                        onOpenAccessibilitySetup = { navController.navigate(NexoraRoutes.ACCESSIBILITY_SETUP) },
                        onOpenAbout = { navController.navigate(NexoraRoutes.ABOUT) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(NexoraRoutes.ABOUT) {
                    AboutScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }
}
