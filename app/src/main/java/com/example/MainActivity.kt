package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.AppLanguage
import com.example.domain.PermissionRequestReason
import com.example.ui.components.ConfirmationSheet
import com.example.ui.components.PermissionExplanationDialog
import com.example.ui.navigation.AppRoutes
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MarwatVoiceTheme
import com.example.viewmodel.AssistantViewModel
import com.example.viewmodel.NavigationEvent

private data class NavTab(
    val route: String,
    val labelUrdu: String,
    val labelEnglish: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_TABS = listOf(
    NavTab(AppRoutes.HOME, "Home", "Home", Icons.Rounded.Mic, Icons.Outlined.Mic),
    NavTab(AppRoutes.CONTACTS, "Contacts", "Contacts", Icons.Rounded.Contacts, Icons.Outlined.Contacts),
    NavTab(AppRoutes.APPS, "Apps", "Apps", Icons.Rounded.Apps, Icons.Outlined.Apps),
    NavTab(AppRoutes.HISTORY, "History", "History", Icons.Rounded.History, Icons.Outlined.History),
    NavTab(AppRoutes.SETTINGS, "Settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            val viewModel: AssistantViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            MarwatVoiceTheme(largeText = uiState.settings.largeTextEnabled) {
                MarwatAssistantApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun MarwatAssistantApp(viewModel: AssistantViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.HOME
    val isUrdu = state.settings.language == AppLanguage.ROMAN_URDU

    var lastRequestedPermission by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val requested = lastRequestedPermission
        lastRequestedPermission = null
        if (requested != null) {
            viewModel.onPermissionResult(requested, granted)
        } else {
            viewModel.refreshPermissionStates()
        }
    }

    // Refresh permission and SIM states whenever user returns from App Settings
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionStates()
                viewModel.refreshInstalledApps()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Voice-driven navigation events
    LaunchedEffect(Unit) {
        viewModel.navEvents.collect { event ->
            when (event) {
                is NavigationEvent.GoTo -> {
                    navController.navigate(event.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp
                    ) {
                        NAV_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val label = if (isUrdu) tab.labelUrdu else tab.labelEnglish
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                modifier = Modifier.testTag("nav_tab_${tab.route}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        NAV_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val label = if (isUrdu) tab.labelUrdu else tab.labelEnglish
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                modifier = Modifier.testTag("rail_tab_${tab.route}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.HOME,
                        enterTransition = {
                            fadeIn(tween(180)) + scaleIn(initialScale = 0.985f, animationSpec = tween(180))
                        },
                        exitTransition = { fadeOut(tween(130)) }
                    ) {
                        composable(AppRoutes.HOME) {
                            HomeScreen(
                                state = state,
                                onMicClick = viewModel::onMicButtonClicked,
                                onTypedCommandChanged = viewModel::onTypedCommandChanged,
                                onSubmitTypedCommand = viewModel::submitTypedCommand,
                                onExampleClick = viewModel::runExampleOrHistoryCommand,
                                onReplayVoice = viewModel::speakCurrentReply,
                                onStopVoice = viewModel::stopSpeaking,
                                onQuickCall = { navigateToTab(AppRoutes.CONTACTS) },
                                onQuickWhatsApp = { navigateToTab(AppRoutes.CONTACTS) },
                                onQuickSms = { navigateToTab(AppRoutes.CONTACTS) },
                                onQuickAlarm = viewModel::triggerQuickAlarmPrompt,
                                onQuickTorch = viewModel::toggleTorchDirect,
                                onQuickApps = { navigateToTab(AppRoutes.APPS) },
                                onSelectSuggestedContact = viewModel::onContactSuggestionSelected,
                                onDismissSuggestions = viewModel::dismissContactSuggestions,
                                onDismissBanner = viewModel::dismissStatusBanner
                            )
                        }
                        composable(AppRoutes.CONTACTS) {
                            ContactsScreen(
                                state = state,
                                onSearchChanged = viewModel::onContactsSearchChanged,
                                onRequestContactsPermission = viewModel::requestContactsLoad,
                                onOpenSettings = viewModel::openAppSettings,
                                onCallClick = viewModel::initiateCallForContact,
                                onWhatsAppClick = viewModel::initiateWhatsAppForContact,
                                onSmsClick = viewModel::initiateSmsForContact
                            )
                        }
                        composable(AppRoutes.APPS) {
                            AppsScreen(
                                state = state,
                                onRefreshApps = viewModel::refreshInstalledApps,
                                onOpenApp = viewModel::openAppFromGrid,
                                onToggleTorch = viewModel::toggleTorchDirect,
                                onDeleteReminder = viewModel::deleteReminder,
                                formatTime = viewModel::formatTime12
                            )
                        }
                        composable(AppRoutes.HISTORY) {
                            HistoryScreen(
                                state = state,
                                onReplayCommand = { cmd ->
                                    navigateToTab(AppRoutes.HOME)
                                    viewModel.runExampleOrHistoryCommand(cmd)
                                },
                                onDeleteItem = viewModel::deleteHistoryItem,
                                onClearAll = viewModel::clearAllHistory
                            )
                        }
                        composable(AppRoutes.SETTINGS) {
                            SettingsScreen(
                                state = state,
                                onSelectSim = viewModel::setDefaultSim,
                                onSelectLanguage = viewModel::setLanguage,
                                onSelectVoicePreference = viewModel::setVoicePreference,
                                onPreviewVoice = viewModel::previewVoice,
                                onToggleVoiceReply = viewModel::setVoiceReplyEnabled,
                                onToggleLargeText = viewModel::setLargeTextEnabled,
                                onRequestPermission = viewModel::showPermissionRationale,
                                onOpenAppSettings = viewModel::openAppSettings
                            )
                        }
                    }
                }
            }
        }
    }

    // Confirmation Bottom Sheet (Call / WhatsApp / SMS / Alarm)
    state.pendingConfirmation?.let { pending ->
        ConfirmationSheet(
            pending = pending,
            simOptions = state.simOptions,
            language = state.settings.language,
            onSelectContact = viewModel::selectConfirmationContact,
            onSelectSim = viewModel::selectConfirmationSim,
            onMessageChanged = viewModel::updateConfirmationMessage,
            onConfirmCall = viewModel::confirmCall,
            onConfirmWhatsApp = viewModel::confirmWhatsApp,
            onConfirmSms = viewModel::confirmSms,
            onConfirmAlarm = viewModel::confirmAlarm,
            onDismiss = viewModel::dismissConfirmation
        )
    }

    // Friendly Roman Urdu / English Runtime Permission Dialog
    state.permissionRationale?.let { reason ->
        val androidPermission = when (reason) {
            PermissionRequestReason.RecordAudio -> Manifest.permission.RECORD_AUDIO
            PermissionRequestReason.ReadContacts -> Manifest.permission.READ_CONTACTS
            PermissionRequestReason.CallPhone -> Manifest.permission.CALL_PHONE
            PermissionRequestReason.ReadPhoneState -> Manifest.permission.READ_PHONE_STATE
            PermissionRequestReason.PostNotifications -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Manifest.permission.POST_NOTIFICATIONS
                } else {
                    Manifest.permission.READ_PHONE_STATE
                }
            }
        }

        PermissionExplanationDialog(
            reason = reason,
            language = state.settings.language,
            onAllowClick = {
                lastRequestedPermission = androidPermission
                permissionLauncher.launch(androidPermission)
            },
            onOpenSettingsClick = {
                viewModel.dismissPermissionRationale()
                viewModel.openAppSettings()
            },
            onDismiss = viewModel::dismissPermissionRationale
        )
    }
}
