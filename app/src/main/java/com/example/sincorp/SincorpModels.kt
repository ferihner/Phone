package com.example.sincorp

enum class PostAudioAction(val label: String, val description: String) {
    DROP_TO_LIVE_MIC(
        label = "Drop into live mic",
        description = "Restore mixer, unmute microphone, and keep call active",
    ),
    HANG_UP(
        label = "Hang up automatically",
        description = "Restore mixer and disconnect the call when audio finishes",
    ),
}

data class SincorpConfig(
    val sourceAudioUri: String = "",
    val sourceDisplayName: String = "",
    val cachedWavPath: String = "",
    val sampleRateHz: Int = 16000,
    val durationSeconds: Int = 30,
    val postAudioAction: PostAudioAction = PostAudioAction.DROP_TO_LIVE_MIC,
    val alsaCardId: Int = 0,
    val alsaDeviceId: Int = 0,
    val mixerControlName: String = "Incall_Music Audio Mixer MultiMedia1",
    val mixerEnableValue: String = "1",
    val mixerDisableValue: String = "0",
    val dryRunMode: Boolean = false,
) {
    val isAudioReady: Boolean
        get() = cachedWavPath.isNotBlank() || dryRunMode
}

sealed interface SincorpPlaybackState {
    data object Idle : SincorpPlaybackState
    data class Preparing(val message: String = "Routing call audio…") : SincorpPlaybackState
    data class Injecting(
        val remainingSeconds: Int,
        val totalSeconds: Int,
        val isDryRun: Boolean,
    ) : SincorpPlaybackState
    data class Completed(val actionTaken: PostAudioAction) : SincorpPlaybackState
    data class Error(val message: String) : SincorpPlaybackState
}

data class RootInspectionResult(
    val isRootGranted: Boolean,
    val cardsOutput: String,
    val pcmDevices: String,
    val mixerControls: String,
    val errorMessage: String? = null,
)
