package com.example.telecom

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.VideoProfile
import com.example.MainActivity
import com.example.sincorp.SincorpController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ActiveCallUiState(
    val callerName: String?,
    val callerNumber: String,
    val callState: Int,
    val connectTimeMillis: Long,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isOnHold: Boolean = false,
    val canHold: Boolean = false,
    val hasSecondCall: Boolean = false,
    val secondaryCallerLabel: String? = null,
    val canMergeCalls: Boolean = false,
) {
    val displayTitle: String
        get() = callerName?.takeIf { it.isNotBlank() } ?: callerNumber.ifBlank { "Unknown" }
}

class CallSessionStore(
    private val context: Context,
    private val sincorpController: SincorpController,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _uiState = MutableStateFlow<ActiveCallUiState?>(null)
    val uiState: StateFlow<ActiveCallUiState?> = _uiState.asStateFlow()

    private var currentCall: Call? = null
    private var secondaryCall: Call? = null
    private var inCallService: InCallService? = null
    private val resolvedNames = mutableMapOf<Call, String?>()

    fun attachService(service: InCallService?) {
        inCallService = service
    }

    fun syncCalls(calls: List<Call>, nameResolver: (Call) -> String?) {
        calls.forEach { call ->
            if (!resolvedNames.containsKey(call)) {
                resolvedNames[call] = nameResolver(call)
            }
        }
        resolvedNames.keys.retainAll(calls.toSet())

        if (calls.isEmpty()) {
            currentCall = null
            secondaryCall = null
            _uiState.value = null
            return
        }

        // Prefer ringing or active call as primary
        val primary = calls.firstOrNull { it.state == Call.STATE_RINGING }
            ?: calls.firstOrNull { it.state == Call.STATE_ACTIVE }
            ?: calls.firstOrNull { it.state == Call.STATE_DIALING || it.state == Call.STATE_CONNECTING }
            ?: calls.first()

        val other = calls.firstOrNull { it != primary }
        currentCall = primary
        secondaryCall = other

        publishState(primary, other)
    }

    fun updateCallState(call: Call, resolvedName: String?) {
        resolvedNames[call] = resolvedName ?: resolvedNames[call]
        val primary = currentCall ?: return
        publishState(primary, secondaryCall)
    }

    private fun publishState(primary: Call, other: Call?) {
        val number = primary.details.handle?.schemeSpecificPart.orEmpty()
        val callerDisplay = resolvedNames[primary]
            ?.takeIf { it.isNotBlank() }
            ?: primary.details.callerDisplayName?.takeIf { it.isNotBlank() }
        val state = primary.state
        val caps = primary.details.callCapabilities
        val canHold = (caps and Call.Details.CAPABILITY_HOLD) != 0 ||
            (caps and Call.Details.CAPABILITY_SUPPORT_HOLD) != 0 ||
            state == Call.STATE_ACTIVE || state == Call.STATE_HOLDING

        val secondaryLabel = other?.let { sec ->
            resolvedNames[sec]?.takeIf { it.isNotBlank() }
                ?: sec.details.callerDisplayName?.takeIf { it.isNotBlank() }
                ?: sec.details.handle?.schemeSpecificPart.orEmpty().ifBlank { "Call 2" }
        }
        val canMerge = other != null && (
            primary.conferenceableCalls.contains(other) ||
                (caps and Call.Details.CAPABILITY_MERGE_CONFERENCE) != 0
            )

        _uiState.value = ActiveCallUiState(
            callerName = callerDisplay,
            callerNumber = number,
            callState = state,
            connectTimeMillis = primary.details.connectTimeMillis,
            isMuted = audioManager.isMicrophoneMute,
            isSpeakerOn = isSpeakerCurrentlyOn(),
            isOnHold = state == Call.STATE_HOLDING,
            canHold = canHold,
            hasSecondCall = other != null,
            secondaryCallerLabel = secondaryLabel,
            canMergeCalls = canMerge || other != null,
        )
    }

    fun onCallAudioStateChanged(audioState: CallAudioState?) {
        if (audioState == null) return
        _uiState.update { prev ->
            prev?.copy(
                isMuted = audioState.isMuted,
                isSpeakerOn = audioState.route == CallAudioState.ROUTE_SPEAKER,
            )
        }
    }

    fun answerCall() {
        currentCall?.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    fun rejectCall() {
        currentCall?.reject(false, null)
    }

    fun rejectWithMessage(message: String) {
        val text = message.trim()
        if (text.isEmpty()) {
            rejectCall()
        } else {
            currentCall?.reject(true, text)
        }
    }

    fun disconnectCall() {
        sincorpController.hangUp()
        currentCall?.disconnect()
    }

    fun triggerSincorp() {
        val call = currentCall ?: return
        sincorpController.startSincorpInjection(call)
    }

    fun stopSincorpAndTalk() {
        sincorpController.stopAndTalk()
        _uiState.update { it?.copy(isMuted = false) }
    }

    fun hangUpSincorp() {
        sincorpController.hangUp()
    }

    fun toggleMute() {
        val target = !(uiState.value?.isMuted ?: audioManager.isMicrophoneMute)
        inCallService?.setMuted(target)
        audioManager.isMicrophoneMute = target
        _uiState.update { it?.copy(isMuted = target) }
    }

    fun toggleSpeaker() {
        val nextSpeaker = !(uiState.value?.isSpeakerOn ?: isSpeakerCurrentlyOn())
        val service = inCallService
        if (service != null) {
            val route = if (nextSpeaker) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE
            service.setAudioRoute(route)
        } else {
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = nextSpeaker
        }
        _uiState.update { it?.copy(isSpeakerOn = nextSpeaker) }
    }

    fun toggleHold() {
        val call = currentCall ?: return
        if (call.state == Call.STATE_HOLDING) {
            call.unhold()
        } else {
            call.hold()
        }
    }

    fun addCall() {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_DIAL
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_KEYPAD, true)
        }
        runCatching { context.startActivity(intent) }
    }

    fun mergeOrSwapCalls() {
        val primary = currentCall ?: return
        val secondary = secondaryCall ?: return
        if (primary.conferenceableCalls.contains(secondary)) {
            primary.conference(secondary)
        } else if ((primary.details.callCapabilities and Call.Details.CAPABILITY_MERGE_CONFERENCE) != 0) {
            primary.mergeConference()
        } else {
            if (secondary.state == Call.STATE_HOLDING) {
                secondary.unhold()
            } else {
                primary.hold()
            }
        }
    }

    fun playDtmfTone(digit: Char) {
        val call = currentCall ?: return
        call.playDtmfTone(digit)
        call.stopDtmfTone()
    }

    private fun isSpeakerCurrentlyOn(): Boolean {
        val serviceRoute = inCallService?.callAudioState?.route
        if (serviceRoute != null) {
            return serviceRoute == CallAudioState.ROUTE_SPEAKER
        }
        @Suppress("DEPRECATION")
        return audioManager.isSpeakerphoneOn
    }
}
