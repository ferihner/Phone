package com.example.telecom

import android.app.KeyguardManager
import android.os.Build
import android.os.Bundle
import android.telecom.Call
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddIcCall
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quickreply
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PhoneApplication
import com.example.sincorp.SincorpConfig
import com.example.sincorp.SincorpPlaybackState
import com.example.ui.theme.CallAcceptGreen
import com.example.ui.theme.CallDeclineRed
import com.example.ui.theme.CallOnAcceptGreen
import com.example.ui.theme.CallOnDeclineRed
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PhoneMotionTokens
import com.example.ui.theme.PhoneTheme
import com.example.ui.theme.SincorpBlue
import com.example.ui.theme.SincorpOnBlue
import kotlinx.coroutines.delay

class IncomingCallActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenDisplay()
        enableEdgeToEdge()

        val app = application as PhoneApplication
        val callSessionStore = app.container.callSessionStore
        val sincorpController = app.container.sincorpController
        val settingsRepo = app.container.sincorpSettingsRepository
        val prefsRepo = app.container.phonePreferencesRepository

        setContent {
            val prefs by prefsRepo.preferences.collectAsStateWithLifecycle()

            PhoneTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.dynamicColorEnabled,
            ) {
                val callState by callSessionStore.uiState.collectAsStateWithLifecycle()
                val sincorpState by sincorpController.playbackState.collectAsStateWithLifecycle()
                val sincorpConfig by settingsRepo.config.collectAsStateWithLifecycle()

                LaunchedEffect(callState) {
                    val state = callState
                    if (state == null || state.callState == Call.STATE_DISCONNECTED) {
                        delay(450L)
                        if (callSessionStore.uiState.value == null ||
                            callSessionStore.uiState.value?.callState == Call.STATE_DISCONNECTED
                        ) {
                            finish()
                        }
                    }
                }

                IncomingCallScreen(
                    callState = callState,
                    sincorpState = sincorpState,
                    sincorpConfig = sincorpConfig,
                    quickResponses = prefs.quickResponses,
                    onAccept = { callSessionStore.answerCall() },
                    onDecline = { callSessionStore.rejectCall() },
                    onRejectWithSms = { msg -> callSessionStore.rejectWithMessage(msg) },
                    onTriggerSincorp = { callSessionStore.triggerSincorp() },
                    onStopAndTalk = { callSessionStore.stopSincorpAndTalk() },
                    onHangUp = { callSessionStore.disconnectCall() },
                    onToggleMute = { callSessionStore.toggleMute() },
                    onToggleSpeaker = { callSessionStore.toggleSpeaker() },
                    onToggleHold = { callSessionStore.toggleHold() },
                    onAddCall = { callSessionStore.addCall() },
                    onMergeCalls = { callSessionStore.mergeOrSwapCalls() },
                    onDtmfDigit = { callSessionStore.playDtmfTone(it) },
                )
            }
        }
    }

    private fun configureLockScreenDisplay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(KeyguardManager::class.java)
            keyguardManager?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun IncomingCallScreen(
    callState: ActiveCallUiState?,
    sincorpState: SincorpPlaybackState,
    sincorpConfig: SincorpConfig,
    quickResponses: List<String>,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onRejectWithSms: (String) -> Unit,
    onTriggerSincorp: () -> Unit,
    onStopAndTalk: () -> Unit,
    onHangUp: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleHold: () -> Unit,
    onAddCall: () -> Unit,
    onMergeCalls: () -> Unit,
    onDtmfDigit: (Char) -> Unit,
) {
    var showInCallKeypad by remember { mutableStateOf(false) }
    var showQuickReplySheet by remember { mutableStateOf(false) }
    var customReplyText by remember { mutableStateOf("") }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(callState?.callState, callState?.connectTimeMillis) {
        while (callState?.callState == Call.STATE_ACTIVE || callState?.callState == Call.STATE_HOLDING) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val isSincorpActive = sincorpState is SincorpPlaybackState.Preparing ||
        sincorpState is SincorpPlaybackState.Injecting

    val backgroundGradient = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.22f),
            MaterialTheme.colorScheme.surface,
        ),
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundGradient)
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                CallStatusPill(callState = callState, sincorpState = sincorpState, nowMillis = nowMillis)

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(vertical = 8.dp),
                ) {
                    CallerVisualOrb(
                        displayTitle = callState?.displayTitle ?: "Phone Call",
                        isRinging = callState?.callState == Call.STATE_RINGING,
                        sincorpState = sincorpState,
                    )

                    Text(
                        text = callState?.displayTitle ?: "Call Ended",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (!callState?.callerNumber.isNullOrBlank()) {
                        Text(
                            text = callState?.callerNumber.orEmpty(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (callState?.hasSecondCall == true && !callState.secondaryCallerLabel.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text(
                                text = "On other line: ${callState.secondaryCallerLabel}",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }

                    if (sincorpState is SincorpPlaybackState.Error) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = sincorpState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }

                    if (sincorpState is SincorpPlaybackState.Completed) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(
                                text = "Sincorp finished · ${sincorpState.actionTaken.label}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = Triple(callState?.callState, isSincorpActive, showInCallKeypad),
                    label = "call_controls_transition",
                ) { (state, sincorpRunning, keypadVisible) ->
                    when {
                        sincorpRunning -> {
                            SincorpActiveControls(
                                onStopAndTalk = onStopAndTalk,
                                onHangUp = onHangUp,
                            )
                        }
                        state == Call.STATE_RINGING -> {
                            RingingActionCluster(
                                sincorpConfig = sincorpConfig,
                                onAccept = onAccept,
                                onDecline = onDecline,
                                onQuickReply = { showQuickReplySheet = true },
                                onTriggerSincorp = onTriggerSincorp,
                            )
                        }
                        keypadVisible -> {
                            InCallDtmfSection(
                                onDigit = onDtmfDigit,
                                onHideKeypad = { showInCallKeypad = false },
                                onHangUp = onHangUp,
                            )
                        }
                        else -> {
                            ActiveCallControls(
                                isMuted = callState?.isMuted == true,
                                isSpeakerOn = callState?.isSpeakerOn == true,
                                isOnHold = callState?.isOnHold == true,
                                canMergeCalls = callState?.canMergeCalls == true,
                                onToggleMute = onToggleMute,
                                onToggleSpeaker = onToggleSpeaker,
                                onToggleHold = onToggleHold,
                                onAddCall = onAddCall,
                                onMergeCalls = onMergeCalls,
                                onShowKeypad = { showInCallKeypad = true },
                                onHangUp = onHangUp,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQuickReplySheet) {
        ModalBottomSheet(onDismissRequest = { showQuickReplySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Decline with Quick Reply",
                    style = MaterialTheme.typography.headlineMedium,
                )
                quickResponses.forEach { template ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ListItem(
                            headlineContent = { Text(template) },
                            trailingContent = {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send reply")
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable {
                                showQuickReplySheet = false
                                onRejectWithSms(template)
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = customReplyText,
                        onValueChange = { customReplyText = it },
                        placeholder = { Text("Write custom SMS reply…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    FilledIconButton(
                        onClick = {
                            if (customReplyText.isNotBlank()) {
                                val msg = customReplyText
                                showQuickReplySheet = false
                                onRejectWithSms(msg)
                            }
                        },
                        enabled = customReplyText.isNotBlank(),
                        modifier = Modifier.size(52.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send custom reply")
                    }
                }
            }
        }
    }
}

@Composable
private fun CallStatusPill(
    callState: ActiveCallUiState?,
    sincorpState: SincorpPlaybackState,
    nowMillis: Long,
) {
    val label = when {
        sincorpState is SincorpPlaybackState.Preparing -> "SINCORP · ARMING UPLINK"
        sincorpState is SincorpPlaybackState.Injecting -> {
            val suffix = if (sincorpState.isDryRun) " (DRY RUN)" else ""
            "SINCORP ACTIVE · ${sincorpState.remainingSeconds}s$suffix"
        }
        callState == null -> "DISCONNECTED"
        callState.callState == Call.STATE_RINGING -> "INCOMING CALL"
        callState.callState == Call.STATE_HOLDING -> "ON HOLD"
        callState.callState == Call.STATE_DIALING || callState.callState == Call.STATE_CONNECTING -> "DIALING…"
        callState.callState == Call.STATE_ACTIVE -> {
            val elapsedSec = if (callState.connectTimeMillis > 0L) {
                ((nowMillis - callState.connectTimeMillis) / 1000L).coerceAtLeast(0L)
            } else {
                0L
            }
            val mins = elapsedSec / 60L
            val secs = elapsedSec % 60L
            "CONNECTED · %02d:%02d".format(mins, secs)
        }
        callState.callState == Call.STATE_DISCONNECTED -> "CALL ENDED"
        else -> "CALL IN PROGRESS"
    }

    val containerColor by animateColorAsState(
        targetValue = when (sincorpState) {
            is SincorpPlaybackState.Injecting,
            is SincorpPlaybackState.Preparing -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = PhoneMotionTokens.expressiveEffect(),
        label = "status_pill_color",
    )

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CallerVisualOrb(
    displayTitle: String,
    isRinging: Boolean,
    sincorpState: SincorpPlaybackState,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ring_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isRinging) 1.08f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_scale",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(156.dp),
    ) {
        when (sincorpState) {
            is SincorpPlaybackState.Injecting -> {
                val progress = (sincorpState.remainingSeconds.toFloat() / sincorpState.totalSeconds.coerceAtLeast(1).toFloat())
                    .coerceIn(0f, 1f)
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.size(152.dp),
                    strokeWidth = 10.dp,
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.secondaryContainer,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = "Sincorp audio injecting",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${sincorpState.remainingSeconds}s",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            is SincorpPlaybackState.Preparing -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(144.dp),
                    strokeWidth = 8.dp,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Icon(
                    imageVector = Icons.Filled.RecordVoiceOver,
                    contentDescription = "Arming Sincorp",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(40.dp),
                )
            }
            else -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(132.dp)
                        .scale(pulseScale)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                    val initials = displayTitle
                        .trim()
                        .split(" ")
                        .filter { it.isNotBlank() }
                        .take(2)
                        .joinToString("") { it.first().uppercaseChar().toString() }
                        .ifBlank { "#" }
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun RingingActionCluster(
    sincorpConfig: SincorpConfig,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onQuickReply: () -> Unit,
    onTriggerSincorp: () -> Unit,
) {
    var sincorpPressed by remember { mutableStateOf(false) }
    val sincorpCorner by animateDpAsState(
        targetValue = if (sincorpPressed) 26.dp else 44.dp,
        animationSpec = PhoneMotionTokens.expressiveSpatial(),
        label = "sincorp_morph_corner",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Top of Triangle: Blue Circular Sincorp Button
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                onClick = {
                    sincorpPressed = true
                    onTriggerSincorp()
                },
                shape = RoundedCornerShape(sincorpCorner),
                color = SincorpBlue,
                contentColor = SincorpOnBlue,
                modifier = Modifier
                    .size(88.dp)
                    .testTag("sincorp_incoming_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = "Sincorp audio injection",
                        modifier = Modifier.size(38.dp),
                    )
                }
            }
            Text(
                text = "Sincorp",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            val clipLabel = sincorpConfig.sourceDisplayName.ifBlank {
                if (sincorpConfig.dryRunMode) "Dry-run preview" else "No audio selected"
            }
            Text(
                text = "${sincorpConfig.durationSeconds}s · $clipLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Bottom of Triangle: Green Accept & Red Decline Circular Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = onAccept,
                    shape = CircleShape,
                    color = CallAcceptGreen,
                    contentColor = CallOnAcceptGreen,
                    modifier = Modifier
                        .size(88.dp)
                        .testTag("accept_call_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = "Accept call",
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }
                Text(
                    text = "Accept",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = onDecline,
                    shape = CircleShape,
                    color = CallDeclineRed,
                    contentColor = CallOnDeclineRed,
                    modifier = Modifier
                        .size(88.dp)
                        .testTag("decline_call_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.CallEnd,
                            contentDescription = "Decline call",
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }
                Text(
                    text = "Decline",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // Quick-Reply SMS pill below the triangle
        OutlinedButton(
            onClick = onQuickReply,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("quick_reply_incoming_button"),
        ) {
            Icon(Icons.Filled.Quickreply, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Reply with SMS")
        }
    }
}

@Composable
private fun SincorpActiveControls(
    onStopAndTalk: () -> Unit,
    onHangUp: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FilledTonalButton(
            onClick = onStopAndTalk,
            shape = RoundedCornerShape(36.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier
                .weight(1.2f)
                .height(68.dp)
                .testTag("stop_and_talk_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.Mic,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Stop & Talk",
                style = MaterialTheme.typography.titleMedium,
            )
        }

        Button(
            onClick = onHangUp,
            shape = RoundedCornerShape(36.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CallDeclineRed,
                contentColor = CallOnDeclineRed,
            ),
            modifier = Modifier
                .weight(1f)
                .height(68.dp)
                .testTag("sincorp_hang_up_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.CallEnd,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Hang Up",
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun ActiveCallControls(
    isMuted: Boolean,
    isSpeakerOn: Boolean,
    isOnHold: Boolean,
    canMergeCalls: Boolean,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleHold: () -> Unit,
    onAddCall: () -> Unit,
    onMergeCalls: () -> Unit,
    onShowKeypad: () -> Unit,
    onHangUp: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            CallTogglePill(
                icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                label = if (isMuted) "Unmute" else "Mute",
                active = isMuted,
                onClick = onToggleMute,
                testTag = "incall_mute_button",
            )
            CallTogglePill(
                icon = Icons.Filled.Dialpad,
                label = "Keypad",
                active = false,
                onClick = onShowKeypad,
                testTag = "incall_keypad_button",
            )
            CallTogglePill(
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                label = "Speaker",
                active = isSpeakerOn,
                onClick = onToggleSpeaker,
                testTag = "incall_speaker_button",
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            CallTogglePill(
                icon = if (isOnHold) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                label = if (isOnHold) "Resume" else "Hold",
                active = isOnHold,
                onClick = onToggleHold,
                testTag = "incall_hold_button",
            )
            CallTogglePill(
                icon = Icons.Filled.AddIcCall,
                label = "Add call",
                active = false,
                onClick = onAddCall,
                testTag = "incall_add_call_button",
            )
            CallTogglePill(
                icon = Icons.AutoMirrored.Filled.CallMerge,
                label = "Merge",
                active = canMergeCalls,
                enabled = canMergeCalls,
                onClick = onMergeCalls,
                testTag = "incall_merge_button",
            )
        }

        Button(
            onClick = onHangUp,
            shape = RoundedCornerShape(36.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CallDeclineRed,
                contentColor = CallOnDeclineRed,
            ),
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(66.dp)
                .testTag("end_call_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.CallEnd,
                contentDescription = "End call",
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "End Call",
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun CallTogglePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            color = when {
                !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                active -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.surfaceVariant
            },
            contentColor = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                active -> MaterialTheme.colorScheme.onPrimary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier
                .size(60.dp)
                .testTag(testTag),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(26.dp))
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            },
        )
    }
}

@Composable
private fun InCallDtmfSection(
    onDigit: (Char) -> Unit,
    onHideKeypad: () -> Unit,
    onHangUp: () -> Unit,
) {
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
        listOf('*', '0', '#'),
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                row.forEach { digit ->
                    Surface(
                        onClick = { onDigit(digit) },
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(width = 76.dp, height = 52.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = digit.toString(),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                ),
                            )
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FilledTonalButton(
                onClick = onHideKeypad,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
            ) {
                Text("Hide")
            }
            Button(
                onClick = onHangUp,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CallDeclineRed,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
            ) {
                Icon(Icons.Filled.CallEnd, contentDescription = "Hang up")
            }
        }
    }
}
