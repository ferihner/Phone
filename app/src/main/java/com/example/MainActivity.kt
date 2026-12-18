package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.permissions.RolePermissionHelper
import com.example.ui.components.RoleSetupBanner
import com.example.ui.navigation.BlockedNumbersRoute
import com.example.ui.navigation.ContactsRoute
import com.example.ui.navigation.KeypadRoute
import com.example.ui.navigation.MessagesRoute
import com.example.ui.navigation.QuickResponsesRoute
import com.example.ui.navigation.RecentsRoute
import com.example.ui.navigation.RolesSettingsRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.SincorpRoute
import com.example.ui.navigation.SmsThreadRoute
import com.example.ui.navigation.SoundsThemeSettingsRoute
import com.example.ui.screens.BlockedNumbersScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.KeypadScreen
import com.example.ui.screens.MessagesInboxScreen
import com.example.ui.screens.QuickResponsesScreen
import com.example.ui.screens.RecentsScreen
import com.example.ui.screens.RolesSettingsScreen
import com.example.ui.screens.SettingsHubScreen
import com.example.ui.screens.SincorpSettingsScreen
import com.example.ui.screens.SmsThreadScreen
import com.example.ui.screens.SoundsThemeSettingsScreen
import com.example.ui.theme.PhoneTheme
import com.example.ui.viewmodel.PhoneMainViewModel
import com.example.ui.viewmodel.SincorpSettingsViewModel

private data class TopLevelDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TOP_LEVEL_DESTINATIONS = listOf(
    TopLevelDestination(
        route = RecentsRoute,
        label = "Recents",
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_recents",
    ),
    TopLevelDestination(
        route = KeypadRoute,
        label = "Keypad",
        selectedIcon = Icons.Filled.Dialpad,
        unselectedIcon = Icons.Outlined.Dialpad,
        testTag = "nav_keypad",
    ),
    TopLevelDestination(
        route = ContactsRoute,
        label = "Contacts",
        selectedIcon = Icons.Filled.Contacts,
        unselectedIcon = Icons.Outlined.Contacts,
        testTag = "nav_contacts",
    ),
    TopLevelDestination(
        route = MessagesRoute,
        label = "Messages",
        selectedIcon = Icons.Filled.Sms,
        unselectedIcon = Icons.Outlined.Sms,
        testTag = "nav_messages",
    ),
)

class MainActivity : ComponentActivity() {

    private var pendingLaunchIntent: Intent? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingLaunchIntent = intent

        val prefsRepo = (application as PhoneApplication).container.phonePreferencesRepository

        setContent {
            val prefs by prefsRepo.preferences.collectAsStateWithLifecycle()

            PhoneTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.dynamicColorEnabled,
            ) {
                PhoneMainApp(
                    initialIntent = pendingLaunchIntent,
                    onConsumeIntent = { pendingLaunchIntent = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingLaunchIntent = intent
    }

    companion object {
        const val EXTRA_SMS_ADDRESS = "extra_sms_address"
        const val EXTRA_SMS_DISPLAY_NAME = "extra_sms_display_name"
        const val EXTRA_OPEN_KEYPAD = "extra_open_keypad"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneMainApp(
    initialIntent: Intent?,
    onConsumeIntent: () -> Unit,
    mainViewModel: PhoneMainViewModel = viewModel(),
    sincorpViewModel: SincorpSettingsViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val preferences by mainViewModel.preferences.collectAsStateWithLifecycle()
    val roleStatus by mainViewModel.rolePermissionStatus.collectAsStateWithLifecycle()
    val simAccounts by mainViewModel.simAccounts.collectAsStateWithLifecycle()
    val callLogs by mainViewModel.filteredCallLogs.collectAsStateWithLifecycle()
    val callFilter by mainViewModel.callTypeFilter.collectAsStateWithLifecycle()
    val recentsQuery by mainViewModel.recentsSearchQuery.collectAsStateWithLifecycle()
    val dialerInput by mainViewModel.dialerInput.collectAsStateWithLifecycle()
    val dialerMatches by mainViewModel.dialerMatches.collectAsStateWithLifecycle()
    val contacts by mainViewModel.filteredContacts.collectAsStateWithLifecycle()
    val favoriteContacts by mainViewModel.favoriteContacts.collectAsStateWithLifecycle()
    val contactQuery by mainViewModel.contactSearchQuery.collectAsStateWithLifecycle()
    val smsThreads by mainViewModel.filteredSmsThreads.collectAsStateWithLifecycle()
    val smsQuery by mainViewModel.smsSearchQuery.collectAsStateWithLifecycle()

    val sincorpConfig by sincorpViewModel.config.collectAsStateWithLifecycle()
    val isConverting by sincorpViewModel.isConverting.collectAsStateWithLifecycle()
    val isInspecting by sincorpViewModel.isInspecting.collectAsStateWithLifecycle()
    val statusMessage by sincorpViewModel.statusMessage.collectAsStateWithLifecycle()
    val inspectionResult by sincorpViewModel.inspectionResult.collectAsStateWithLifecycle()

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        mainViewModel.refreshRolesPermissionsAndData()
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        mainViewModel.refreshRolesPermissionsAndData()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mainViewModel.refreshRolesPermissionsAndData()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(initialIntent) {
        val intent = initialIntent ?: return@LaunchedEffect
        val action = intent.action
        val data = intent.data
        when {
            intent.hasExtra(MainActivity.EXTRA_SMS_ADDRESS) -> {
                val addr = intent.getStringExtra(MainActivity.EXTRA_SMS_ADDRESS).orEmpty()
                val name = intent.getStringExtra(MainActivity.EXTRA_SMS_DISPLAY_NAME)
                if (addr.isNotBlank()) {
                    navController.navigate(SmsThreadRoute(threadId = -1L, address = addr, displayName = name))
                }
            }
            intent.getBooleanExtra(MainActivity.EXTRA_OPEN_KEYPAD, false) -> {
                navController.navigate(KeypadRoute) {
                    launchSingleTop = true
                }
            }
            (action == Intent.ACTION_DIAL || action == Intent.ACTION_VIEW) && data?.scheme == "tel" -> {
                mainViewModel.setDialInput(data.schemeSpecificPart.orEmpty())
                navController.navigate(KeypadRoute) {
                    launchSingleTop = true
                }
            }
            action == Intent.ACTION_DIAL -> {
                navController.navigate(KeypadRoute) {
                    launchSingleTop = true
                }
            }
            action == Intent.ACTION_SENDTO && data?.scheme in setOf("sms", "smsto", "mms", "mmsto") -> {
                val addr = data?.schemeSpecificPart?.substringBefore('?').orEmpty()
                if (addr.isNotBlank()) {
                    navController.navigate(SmsThreadRoute(threadId = -1L, address = addr))
                } else {
                    navController.navigate(MessagesRoute)
                }
            }
        }
        onConsumeIntent()
    }

    val isTopLevelScreen = currentDestination == null ||
        currentDestination.hasRoute<RecentsRoute>() ||
        currentDestination.hasRoute<KeypadRoute>() ||
        currentDestination.hasRoute<ContactsRoute>() ||
        currentDestination.hasRoute<MessagesRoute>()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                if (isTopLevelScreen) {
                    TopAppBar(
                        title = {
                            Text(
                                text = "Phone",
                                style = MaterialTheme.typography.headlineMedium,
                            )
                        },
                        actions = {
                            IconButton(
                                onClick = { navController.navigate(SettingsRoute) },
                                modifier = Modifier.testTag("top_bar_settings_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Open Settings",
                                )
                            }
                        },
                    )
                }
            },
            bottomBar = {
                if (!useNavRail && isTopLevelScreen) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        TOP_LEVEL_DESTINATIONS.forEach { dest ->
                            val selected = isDestinationSelected(currentDestination, dest.route)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(navController, dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail && isTopLevelScreen) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        TOP_LEVEL_DESTINATIONS.forEach { dest ->
                            val selected = isDestinationSelected(currentDestination, dest.route)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(navController, dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    if (isTopLevelScreen) {
                        RoleSetupBanner(
                            status = roleStatus,
                            onRequestDialerRole = {
                                RolePermissionHelper.createRequestDialerRoleIntent(context)?.let {
                                    roleLauncher.launch(it)
                                }
                            },
                            onRequestSmsRole = {
                                RolePermissionHelper.createRequestSmsRoleIntent(context)?.let {
                                    roleLauncher.launch(it)
                                }
                            },
                            onRequestRuntimePermissions = {
                                val missing = roleStatus.missingRuntimePermissions
                                if (missing.isNotEmpty()) {
                                    permissionsLauncher.launch(missing.toTypedArray())
                                }
                            },
                            onOpenSettings = {
                                context.startActivity(RolePermissionHelper.createAppSettingsIntent(context))
                            },
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = RecentsRoute,
                        ) {
                            composable<RecentsRoute> {
                                RecentsScreen(
                                    callLogs = callLogs,
                                    selectedFilter = callFilter,
                                    searchQuery = recentsQuery,
                                    blockedNumbers = preferences.blockedNumbers,
                                    favoriteNumbers = preferences.favoriteNumbers,
                                    simAccounts = simAccounts,
                                    hasCallLogPermission = android.Manifest.permission.READ_CALL_LOG !in roleStatus.missingRuntimePermissions,
                                    historyProvider = mainViewModel::historyForNumber,
                                    onSearchQueryChange = mainViewModel::updateRecentsQuery,
                                    onSelectFilter = mainViewModel::setCallTypeFilter,
                                    onPlaceCall = { number, simId -> mainViewModel.placeCall(number, simId) },
                                    onOpenSms = { addr, name ->
                                        navController.navigate(SmsThreadRoute(-1L, addr, name))
                                    },
                                    onToggleBlocked = mainViewModel::toggleBlockedNumber,
                                    onToggleFavorite = mainViewModel::toggleFavoriteNumber,
                                )
                            }

                            composable<KeypadRoute> {
                                KeypadScreen(
                                    dialerInput = dialerInput,
                                    matches = dialerMatches,
                                    speedDialMap = preferences.speedDialMap,
                                    simAccounts = simAccounts,
                                    preferredSimId = preferences.preferredSimAccountId,
                                    dialpadTonesEnabled = preferences.dialpadTonesEnabled,
                                    onDigit = mainViewModel::appendDialDigit,
                                    onBackspace = mainViewModel::backspaceDialDigit,
                                    onClear = mainViewModel::clearDialInput,
                                    onSelectMatch = mainViewModel::setDialInput,
                                    onTriggerSpeedDial = { digit -> mainViewModel.triggerSpeedDial(digit) },
                                    onPlaceCall = { number, simId -> mainViewModel.placeCall(number, simId) },
                                    onOpenSms = { addr ->
                                        navController.navigate(SmsThreadRoute(-1L, addr, null))
                                    },
                                )
                            }

                            composable<ContactsRoute> {
                                ContactsScreen(
                                    contacts = contacts,
                                    favorites = favoriteContacts,
                                    searchQuery = contactQuery,
                                    favoriteNumbers = preferences.favoriteNumbers,
                                    blockedNumbers = preferences.blockedNumbers,
                                    speedDialMap = preferences.speedDialMap,
                                    hasContactsPermission = android.Manifest.permission.READ_CONTACTS !in roleStatus.missingRuntimePermissions,
                                    onSearchQueryChange = mainViewModel::updateContactQuery,
                                    onPlaceCall = { mainViewModel.placeCall(it) },
                                    onOpenSms = { addr, name ->
                                        navController.navigate(SmsThreadRoute(-1L, addr, name))
                                    },
                                    onToggleFavorite = mainViewModel::toggleFavoriteNumber,
                                    onToggleBlocked = mainViewModel::toggleBlockedNumber,
                                    onAssignSpeedDial = mainViewModel::setSpeedDial,
                                )
                            }

                            composable<MessagesRoute> {
                                MessagesInboxScreen(
                                    threads = smsThreads,
                                    searchQuery = smsQuery,
                                    hasSmsPermission = android.Manifest.permission.READ_SMS !in roleStatus.missingRuntimePermissions,
                                    onSearchQueryChange = mainViewModel::updateSmsQuery,
                                    onOpenThread = { thread ->
                                        navController.navigate(
                                            SmsThreadRoute(
                                                threadId = thread.threadId,
                                                address = thread.address,
                                                displayName = thread.displayName,
                                            ),
                                        )
                                    },
                                    onComposeMessage = { recipient, body ->
                                        mainViewModel.sendSms(recipient, body) { result ->
                                            if (result.isSuccess) {
                                                navController.navigate(SmsThreadRoute(-1L, recipient, null))
                                            }
                                        }
                                    },
                                )
                            }

                            composable<SmsThreadRoute> { entry ->
                                val route = entry.toRoute<SmsThreadRoute>()
                                val messages by mainViewModel
                                    .observeThreadMessages(route.threadId, route.address)
                                    .collectAsStateWithLifecycle(initialValue = emptyList())

                                LaunchedEffect(route.threadId) {
                                    if (route.threadId > 0L) {
                                        mainViewModel.markThreadRead(route.threadId)
                                    }
                                }

                                SmsThreadScreen(
                                    address = route.address,
                                    displayName = route.displayName,
                                    messages = messages,
                                    onBack = { navController.popBackStack() },
                                    onPlaceCall = { mainViewModel.placeCall(it) },
                                    onSendMessage = { body, onResult ->
                                        mainViewModel.sendSms(route.address, body, onResult)
                                    },
                                )
                            }

                            composable<SettingsRoute> {
                                SettingsHubScreen(
                                    sincorpConfig = sincorpConfig,
                                    roleStatus = roleStatus,
                                    preferences = preferences,
                                    onBack = { navController.popBackStack() },
                                    onOpenSincorp = { navController.navigate(SincorpRoute) },
                                    onOpenRoles = { navController.navigate(RolesSettingsRoute) },
                                    onOpenSoundsTheme = { navController.navigate(SoundsThemeSettingsRoute) },
                                    onOpenBlockedNumbers = { navController.navigate(BlockedNumbersRoute) },
                                    onOpenQuickResponses = { navController.navigate(QuickResponsesRoute) },
                                )
                            }

                            composable<SincorpRoute> {
                                SincorpSettingsScreen(
                                    config = sincorpConfig,
                                    isConverting = isConverting,
                                    isInspecting = isInspecting,
                                    statusMessage = statusMessage,
                                    inspectionResult = inspectionResult,
                                    onImportAudioUri = sincorpViewModel::importAudioFile,
                                    onClearAudio = sincorpViewModel::clearAudioFile,
                                    onDurationChanged = sincorpViewModel::updateDurationSeconds,
                                    onPostAudioActionChanged = sincorpViewModel::updatePostAudioAction,
                                    onDryRunChanged = sincorpViewModel::updateDryRunMode,
                                    onSaveAlsaSettings = sincorpViewModel::saveAlsaSettings,
                                    onInspectRootAudio = sincorpViewModel::inspectRootAudioDevices,
                                    onDismissInspection = sincorpViewModel::dismissInspectionSheet,
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            composable<RolesSettingsRoute> {
                                RolesSettingsScreen(
                                    roleStatus = roleStatus,
                                    onBack = { navController.popBackStack() },
                                    onRequestDialerRole = {
                                        RolePermissionHelper.createRequestDialerRoleIntent(context)?.let {
                                            roleLauncher.launch(it)
                                        }
                                    },
                                    onRequestSmsRole = {
                                        RolePermissionHelper.createRequestSmsRoleIntent(context)?.let {
                                            roleLauncher.launch(it)
                                        }
                                    },
                                    onRequestRuntimePermissions = {
                                        val missing = roleStatus.missingRuntimePermissions
                                        if (missing.isNotEmpty()) {
                                            permissionsLauncher.launch(missing.toTypedArray())
                                        }
                                    },
                                    onOpenSystemSettings = {
                                        context.startActivity(RolePermissionHelper.createAppSettingsIntent(context))
                                    },
                                )
                            }

                            composable<SoundsThemeSettingsRoute> {
                                SoundsThemeSettingsScreen(
                                    preferences = preferences,
                                    simAccounts = simAccounts,
                                    onBack = { navController.popBackStack() },
                                    onRingtonePicked = mainViewModel::setRingtoneUri,
                                    onDialpadTonesChanged = mainViewModel::setDialpadTonesEnabled,
                                    onVibrateOnRingChanged = mainViewModel::setVibrateOnRing,
                                    onThemeModeChanged = mainViewModel::setThemeMode,
                                    onDynamicColorChanged = mainViewModel::setDynamicColorEnabled,
                                    onPreferredSimChanged = mainViewModel::setPreferredSimAccountId,
                                )
                            }

                            composable<BlockedNumbersRoute> {
                                BlockedNumbersScreen(
                                    blockedNumbers = preferences.blockedNumbers,
                                    hideBlockedCalls = preferences.hideBlockedCalls,
                                    onBack = { navController.popBackStack() },
                                    onToggleBlockedNumber = mainViewModel::toggleBlockedNumber,
                                    onHideBlockedCallsChanged = mainViewModel::setHideBlockedCalls,
                                )
                            }

                            composable<QuickResponsesRoute> {
                                QuickResponsesScreen(
                                    responses = preferences.quickResponses,
                                    onBack = { navController.popBackStack() },
                                    onUpdateResponses = mainViewModel::updateQuickResponses,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun isDestinationSelected(
    destination: androidx.navigation.NavDestination?,
    route: Any,
): Boolean {
    if (destination == null) return false
    return when (route) {
        is RecentsRoute -> destination.hasRoute<RecentsRoute>()
        is KeypadRoute -> destination.hasRoute<KeypadRoute>()
        is ContactsRoute -> destination.hasRoute<ContactsRoute>()
        is MessagesRoute -> destination.hasRoute<MessagesRoute>()
        else -> false
    }
}

private fun navigateToTopLevel(
    navController: androidx.navigation.NavHostController,
    route: Any,
) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
