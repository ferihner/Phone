package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sincorp.PostAudioAction
import com.example.sincorp.RootInspectionResult
import com.example.sincorp.SincorpConfig
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SincorpSettingsScreen(
    config: SincorpConfig,
    isConverting: Boolean,
    isInspecting: Boolean,
    statusMessage: String?,
    inspectionResult: RootInspectionResult?,
    onImportAudioUri: (Uri) -> Unit,
    onClearAudio: () -> Unit,
    onDurationChanged: (Int) -> Unit,
    onPostAudioActionChanged: (PostAudioAction) -> Unit,
    onDryRunChanged: (Boolean) -> Unit,
    onSaveAlsaSettings: (cardId: Int, deviceId: Int, mixerControl: String, enableVal: String, disableVal: String) -> Unit,
    onInspectRootAudio: () -> Unit,
    onDismissInspection: () -> Unit,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onImportAudioUri(uri)
        }
    }

    var cardIdText by remember(config.alsaCardId) { mutableStateOf(config.alsaCardId.toString()) }
    var deviceIdText by remember(config.alsaDeviceId) { mutableStateOf(config.alsaDeviceId.toString()) }
    var mixerControlText by remember(config.mixerControlName) { mutableStateOf(config.mixerControlName) }
    var mixerEnableText by remember(config.mixerEnableValue) { mutableStateOf(config.mixerEnableValue) }
    var mixerDisableText by remember(config.mixerDisableValue) { mutableStateOf(config.mixerDisableValue) }

    LaunchedEffect(config) {
        cardIdText = config.alsaCardId.toString()
        deviceIdText = config.alsaDeviceId.toString()
        mixerControlText = config.mixerControlName
        mixerEnableText = config.mixerEnableValue
        mixerDisableText = config.mixerDisableValue
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sincorp Audio") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("sincorp_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Settings")
                    }
                },
            )
        },
        modifier = modifier,
    ) { innerPadding ->
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
    ) {
        if (!statusMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }

        // 1. Audio Source Card
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AudioFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Uplink Audio Clip", style = MaterialTheme.typography.titleLarge)
                    }

                    Text(
                        text = "Pick an .mp3, .wav, or .m4a file. Phone decodes and normalizes it locally into a 16-bit PCM mono WAV ready for tinyplay.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (config.cachedWavPath.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.GraphicEq, contentDescription = null)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = config.sourceDisplayName.ifBlank { "sincorp_uplink.wav" },
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${config.sampleRateHz} Hz · Mono 16-bit PCM",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    )
                                }
                                IconButton(onClick = onClearAudio) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove cached audio")
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            audioPickerLauncher.launch(arrayOf("audio/*"))
                        },
                        enabled = !isConverting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sincorp_pick_audio_button"),
                    ) {
                        if (isConverting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Converting to Mono WAV…")
                        } else {
                            Text(if (config.cachedWavPath.isBlank()) "Select Audio File" else "Replace Audio File")
                        }
                    }
                }
            }
        }

        // 2. Duration & Post-Audio Action Card
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Injection Duration", style = MaterialTheme.typography.titleLarge)
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text(
                                text = "${config.durationSeconds}s",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Slider(
                        value = config.durationSeconds.toFloat(),
                        onValueChange = { onDurationChanged(it.roundToInt().coerceIn(5, 120)) },
                        valueRange = 5f..120f,
                        modifier = Modifier.testTag("sincorp_duration_slider"),
                    )

                    Text("When Audio Finishes", style = MaterialTheme.typography.titleMedium)

                    PostAudioAction.entries.forEach { action ->
                        Surface(
                            onClick = { onPostAudioActionChanged(action) },
                            shape = MaterialTheme.shapes.medium,
                            color = if (config.postAudioAction == action) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = config.postAudioAction == action,
                                    onClick = { onPostAudioActionChanged(action) },
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(action.label, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = action.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dry-Run Preview Mode", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Simulates Sincorp countdown on non-rooted devices without calling su",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = config.dryRunMode,
                            onCheckedChange = onDryRunChanged,
                            modifier = Modifier.testTag("sincorp_dry_run_switch"),
                        )
                    }
                }
            }
        }

        // 3. ALSA Card / Device / TinyMix Control Card + Inspector
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ALSA & TinyMix Routing", style = MaterialTheme.typography.titleLarge)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = cardIdText,
                            onValueChange = { cardIdText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Card ID (-D)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = deviceIdText,
                            onValueChange = { deviceIdText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Device ID (-d)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    OutlinedTextField(
                        value = mixerControlText,
                        onValueChange = { mixerControlText = it },
                        label = { Text("TinyMix Control Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = mixerEnableText,
                            onValueChange = { mixerEnableText = it },
                            label = { Text("Enable Value") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = mixerDisableText,
                            onValueChange = { mixerDisableText = it },
                            label = { Text("Reset Value") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                onSaveAlsaSettings(
                                    cardIdText.toIntOrNull() ?: 0,
                                    deviceIdText.toIntOrNull() ?: 0,
                                    mixerControlText,
                                    mixerEnableText,
                                    mixerDisableText,
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sincorp_save_alsa_button"),
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save ALSA")
                        }

                        OutlinedButton(
                            onClick = onInspectRootAudio,
                            enabled = !isInspecting,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sincorp_inspect_root_button"),
                        ) {
                            if (isInspecting) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Inspect Root")
                        }
                    }
                }
            }
        }
    }

    if (inspectionResult != null) {
        ModalBottomSheet(onDismissRequest = onDismissInspection) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (inspectionResult.isRootGranted) {
                        "Root Audio Hardware Inspector"
                    } else {
                        "Root Access Unavailable"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                )

                if (!inspectionResult.errorMessage.isNullOrBlank()) {
                    Text(
                        text = inspectionResult.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    InspectorBlock(title = "/proc/asound/cards", content = inspectionResult.cardsOutput)
                    InspectorBlock(title = "/proc/asound/pcm", content = inspectionResult.pcmDevices)
                    InspectorBlock(title = "tinymix (uplink / voice matches)", content = inspectionResult.mixerControls)
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
    }
}

@Composable
private fun InspectorBlock(title: String, content: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = content,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}
