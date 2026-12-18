package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Quickreply
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SimAccountInfo
import com.example.data.repository.AppThemeMode
import com.example.data.repository.PhoneAppPreferences
import com.example.permissions.RoleAndPermissionStatus
import com.example.permissions.RolePermissionHelper
import com.example.sincorp.SincorpConfig
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHubScreen(
    sincorpConfig: SincorpConfig,
    roleStatus: RoleAndPermissionStatus,
    preferences: PhoneAppPreferences,
    onBack: () -> Unit,
    onOpenSincorp: () -> Unit,
    onOpenRoles: () -> Unit,
    onOpenSoundsTheme: () -> Unit,
    onOpenBlockedNumbers: () -> Unit,
    onOpenQuickResponses: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", style = MaterialTheme.typography.headlineMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item {
                ElevatedCard(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    val clipSummary = sincorpConfig.sourceDisplayName.ifBlank {
                        if (sincorpConfig.dryRunMode) "Dry-run preview enabled" else "No audio selected"
                    }
                    ListItem(
                        headlineContent = { Text("Sincorp Audio Settings", style = MaterialTheme.typography.titleMedium) },
                        supportingContent = {
                            Text("$clipSummary · ${sincorpConfig.durationSeconds}s · ${sincorpConfig.postAudioAction.label}")
                        },
                        leadingContent = {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .clickable(onClick = onOpenSincorp)
                            .testTag("settings_sincorp_item"),
                    )
                }
            }

            item {
                ElevatedCard(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column {
                        val roleSummary = when {
                            roleStatus.allReady -> "Default Dialer & SMS active"
                            roleStatus.allRolesGranted -> "${roleStatus.missingRuntimePermissions.size} runtime permissions needed"
                            else -> "Tap to set Default Dialer & SMS roles"
                        }
                        ListItem(
                            headlineContent = { Text("Default App Roles", style = MaterialTheme.typography.titleMedium) },
                            supportingContent = { Text(roleSummary) },
                            leadingContent = {
                                Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            trailingContent = {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .clickable(onClick = onOpenRoles)
                                .testTag("settings_roles_item"),
                        )

                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                        ListItem(
                            headlineContent = { Text("Sounds, Vibration & Theme", style = MaterialTheme.typography.titleMedium) },
                            supportingContent = {
                                val dynamicLabel = if (preferences.dynamicColorEnabled) "Dynamic" else "Teal/Indigo"
                                Text("${preferences.themeMode.label} · $dynamicLabel · Dual SIM")
                            },
                            leadingContent = {
                                Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            trailingContent = {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .clickable(onClick = onOpenSoundsTheme)
                                .testTag("settings_sounds_theme_item"),
                        )

                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                        ListItem(
                            headlineContent = { Text("Call Screening & Blocking", style = MaterialTheme.typography.titleMedium) },
                            supportingContent = {
                                Text("${preferences.blockedNumbers.size} blocked number(s)")
                            },
                            leadingContent = {
                                Icon(Icons.Filled.Block, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            trailingContent = {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .clickable(onClick = onOpenBlockedNumbers)
                                .testTag("settings_blocking_item"),
                        )

                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                        ListItem(
                            headlineContent = { Text("Quick Responses", style = MaterialTheme.typography.titleMedium) },
                            supportingContent = {
                                Text("${preferences.quickResponses.size} decline-with-SMS templates")
                            },
                            leadingContent = {
                                Icon(Icons.Filled.Quickreply, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            trailingContent = {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .clickable(onClick = onOpenQuickResponses)
                                .testTag("settings_quick_responses_item"),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RolesSettingsScreen(
    roleStatus: RoleAndPermissionStatus,
    onBack: () -> Unit,
    onRequestDialerRole: () -> Unit,
    onRequestSmsRole: () -> Unit,
    onRequestRuntimePermissions: () -> Unit,
    onOpenSystemSettings: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Default App Roles") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item {
                ElevatedCard(shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("System Roles", style = MaterialTheme.typography.titleLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            if (roleStatus.isDefaultDialer) {
                                FilledTonalButton(onClick = {}, enabled = false, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Default Dialer")
                                }
                            } else {
                                Button(onClick = onRequestDialerRole, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Set Dialer")
                                }
                            }

                            if (roleStatus.isDefaultSms) {
                                FilledTonalButton(onClick = {}, enabled = false, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Default SMS")
                                }
                            } else {
                                Button(onClick = onRequestSmsRole, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Set SMS")
                                }
                            }
                        }
                    }
                }
            }

            item {
                ElevatedCard(shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Runtime Permissions", style = MaterialTheme.typography.titleLarge)
                        if (roleStatus.missingRuntimePermissions.isEmpty()) {
                            Text(
                                "All telephony, call log, contacts, SMS, audio, and notification permissions are granted.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            roleStatus.missingRuntimePermissions.forEach { perm ->
                                Text(
                                    text = "• ${RolePermissionHelper.readablePermissionLabel(perm)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = onRequestRuntimePermissions, modifier = Modifier.weight(1f)) {
                                    Text("Grant Permissions")
                                }
                                OutlinedButton(onClick = onOpenSystemSettings) {
                                    Text("App Info")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundsThemeSettingsScreen(
    preferences: PhoneAppPreferences,
    simAccounts: List<SimAccountInfo>,
    onBack: () -> Unit,
    onRingtonePicked: (String) -> Unit,
    onDialpadTonesChanged: (Boolean) -> Unit,
    onVibrateOnRingChanged: (Boolean) -> Unit,
    onThemeModeChanged: (AppThemeMode) -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit,
    onPreferredSimChanged: (String?) -> Unit,
) {
    val context = LocalContext.current
    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            onRingtonePicked(uri?.toString().orEmpty())
        }
    }

    val ringtoneTitle = remember(preferences.ringtoneUri) {
        if (preferences.ringtoneUri.isBlank()) {
            "Silent / None"
        } else {
            runCatching {
                RingtoneManager.getRingtone(context, Uri.parse(preferences.ringtoneUri))?.getTitle(context)
            }.getOrNull() ?: "System default ringtone"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sounds, Vibration & Theme") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item {
                ElevatedCard(shape = MaterialTheme.shapes.large) {
                    Column {
                        ListItem(
                            headlineContent = { Text("Incoming Call Ringtone") },
                            supportingContent = { Text(ringtoneTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingContent = { Icon(Icons.Filled.MusicNote, contentDescription = null) },
                            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable {
                                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                                    if (preferences.ringtoneUri.isNotBlank()) {
                                        putExtra(
                                            RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                                            Uri.parse(preferences.ringtoneUri),
                                        )
                                    }
                                }
                                ringtonePickerLauncher.launch(intent)
                            },
                        )

                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                        ListItem(
                            headlineContent = { Text("Dialpad Tones") },
                            supportingContent = { Text("Play DTMF audio feedback when tapping keypad keys") },
                            trailingContent = {
                                Switch(
                                    checked = preferences.dialpadTonesEnabled,
                                    onCheckedChange = onDialpadTonesChanged,
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )

                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                        ListItem(
                            headlineContent = { Text("Vibrate on Ring") },
                            supportingContent = { Text("Vibrate when an incoming call arrives") },
                            trailingContent = {
                                Switch(
                                    checked = preferences.vibrateOnRing,
                                    onCheckedChange = onVibrateOnRingChanged,
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )
                    }
                }
            }

            item {
                ElevatedCard(shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            text = "Appearance",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                        AppThemeMode.entries.forEach { mode ->
                            ListItem(
                                headlineContent = { Text(mode.label) },
                                leadingContent = {
                                    RadioButton(
                                        selected = preferences.themeMode == mode,
                                        onClick = { onThemeModeChanged(mode) },
                                    )
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier.clickable { onThemeModeChanged(mode) },
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        ListItem(
                            headlineContent = { Text("Material You Dynamic Color") },
                            supportingContent = { Text("Adapt colors from device wallpaper on Android 12+") },
                            trailingContent = {
                                Switch(
                                    checked = preferences.dynamicColorEnabled,
                                    onCheckedChange = onDynamicColorChanged,
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )
                    }
                }
            }

            item {
                ElevatedCard(shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Filled.SimCard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Dual SIM Calling Account", style = MaterialTheme.typography.titleMedium)
                        }

                        ListItem(
                            headlineContent = { Text("System default / Ask") },
                            leadingContent = {
                                RadioButton(
                                    selected = preferences.preferredSimAccountId == null,
                                    onClick = { onPreferredSimChanged(null) },
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { onPreferredSimChanged(null) },
                        )

                        if (simAccounts.isEmpty()) {
                            Text(
                                text = "No extra SIM accounts detected yet (grant Phone State permission or insert SIMs).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        } else {
                            simAccounts.forEach { sim ->
                                ListItem(
                                    headlineContent = { Text("SIM ${sim.slotNumber} · ${sim.label}") },
                                    leadingContent = {
                                        RadioButton(
                                            selected = preferences.preferredSimAccountId == sim.id,
                                            onClick = { onPreferredSimChanged(sim.id) },
                                        )
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    modifier = Modifier.clickable { onPreferredSimChanged(sim.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockedNumbersScreen(
    blockedNumbers: Set<String>,
    hideBlockedCalls: Boolean,
    onBack: () -> Unit,
    onToggleBlockedNumber: (String) -> Unit,
    onHideBlockedCallsChanged: (Boolean) -> Unit,
) {
    var newNumberInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Call Screening & Blocking") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item {
                ElevatedCard(shape = MaterialTheme.shapes.large) {
                    ListItem(
                        headlineContent = { Text("Hide Blocked Calls in Recents") },
                        supportingContent = { Text("Automatically filter out entries from blocked numbers") },
                        trailingContent = {
                            Switch(
                                checked = hideBlockedCalls,
                                onCheckedChange = onHideBlockedCallsChanged,
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }

            item {
                ElevatedCard(shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Block a Number", style = MaterialTheme.typography.titleMedium)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = newNumberInput,
                                onValueChange = { newNumberInput = it },
                                label = { Text("Phone number") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    if (newNumberInput.isNotBlank()) {
                                        onToggleBlockedNumber(newNumberInput)
                                        newNumberInput = ""
                                    }
                                },
                                enabled = newNumberInput.isNotBlank(),
                            ) {
                                Text("Block")
                            }
                        }
                    }
                }
            }

            items(blockedNumbers.toList().sorted(), key = { it }) { number ->
                ElevatedCard(shape = MaterialTheme.shapes.medium) {
                    ListItem(
                        headlineContent = {
                            Text(
                                text = number,
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                            )
                        },
                        supportingContent = { Text("Incoming calls auto-rejected") },
                        leadingContent = { Icon(Icons.Filled.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        trailingContent = {
                            IconButton(onClick = { onToggleBlockedNumber(number) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Unblock $number")
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickResponsesScreen(
    responses: List<String>,
    onBack: () -> Unit,
    onUpdateResponses: (List<String>) -> Unit,
) {
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var editingDraft by remember { mutableStateOf("") }
    var addingNew by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Quick Responses") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { onUpdateResponses(PhoneAppPreferences.DEFAULT_QUICK_RESPONSES) }) {
                        Icon(Icons.Filled.Restore, contentDescription = "Reset defaults")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item {
                Text(
                    text = "These SMS templates appear when rejecting an incoming call with a quick reply.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            itemsIndexed(responses) { index, text ->
                ElevatedCard(shape = MaterialTheme.shapes.medium) {
                    ListItem(
                        headlineContent = { Text(text) },
                        trailingContent = {
                            Row {
                                IconButton(
                                    onClick = {
                                        editingIndex = index
                                        editingDraft = text
                                    },
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit response")
                                }
                                if (responses.size > 1) {
                                    IconButton(
                                        onClick = {
                                            onUpdateResponses(responses.filterIndexed { i, _ -> i != index })
                                        },
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete response")
                                    }
                                }
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }

            item {
                FilledTonalButton(
                    onClick = {
                        editingDraft = ""
                        addingNew = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add Quick Response")
                }
            }
        }
    }

    if (editingIndex != null || addingNew) {
        AlertDialog(
            onDismissRequest = {
                editingIndex = null
                addingNew = false
            },
            title = { Text(if (addingNew) "New Quick Response" else "Edit Quick Response") },
            text = {
                OutlinedTextField(
                    value = editingDraft,
                    onValueChange = { editingDraft = it },
                    label = { Text("SMS message") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = editingDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            val updated = if (addingNew) {
                                responses + trimmed
                            } else {
                                responses.mapIndexed { i, old -> if (i == editingIndex) trimmed else old }
                            }
                            onUpdateResponses(updated)
                        }
                        editingIndex = null
                        addingNew = false
                    },
                    enabled = editingDraft.isNotBlank(),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        editingIndex = null
                        addingNew = false
                    },
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}
