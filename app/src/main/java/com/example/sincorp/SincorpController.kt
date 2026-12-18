package com.example.sincorp

import android.content.Context
import android.media.AudioManager
import android.telecom.Call
import android.telecom.VideoProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class SincorpController(
    private val context: Context,
    private val settingsRepository: SincorpSettingsRepository,
    private val injector: UplinkAudioInjector,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _playbackState = MutableStateFlow<SincorpPlaybackState>(SincorpPlaybackState.Idle)
    val playbackState: StateFlow<SincorpPlaybackState> = _playbackState.asStateFlow()

    private var activeJob: Job? = null
    private var activeCall: Call? = null
    private var activeConfig: SincorpConfig? = null
    private var mixerArmed = false

    fun startSincorpInjection(call: Call) {
        val config = settingsRepository.config.value
        if (!config.dryRunMode && (config.cachedWavPath.isBlank() || !File(config.cachedWavPath).exists())) {
            _playbackState.value = SincorpPlaybackState.Error(
                "No Sincorp audio file configured. Pick an audio clip in the Sincorp tab or enable Dry-Run Mode.",
            )
            return
        }

        activeJob?.cancel()
        activeCall = call
        activeConfig = config

        activeJob = scope.launch {
            _playbackState.value = SincorpPlaybackState.Preparing()
            try {
                // Answer the incoming call as audio-only
                if (call.state == Call.STATE_RINGING) {
                    call.answer(VideoProfile.STATE_AUDIO_ONLY)
                }

                // Wait briefly for telecom call transition to ACTIVE
                var waitedMs = 0L
                while (call.state != Call.STATE_ACTIVE && waitedMs < 3500L) {
                    if (call.state == Call.STATE_DISCONNECTED || call.state == Call.STATE_DISCONNECTING) {
                        throw CancellationException("Call disconnected before Sincorp could start")
                    }
                    delay(100L)
                    waitedMs += 100L
                }

                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                audioManager.isMicrophoneMute = true

                val enableResult = injector.enableMixerPath(config)
                if (enableResult.isFailure) {
                    throw enableResult.exceptionOrNull() ?: IllegalStateException("Failed to enable mixer path")
                }
                mixerArmed = true

                val totalSeconds = config.durationSeconds.coerceIn(5, 120)
                val countdownJob = launch {
                    for (remaining in totalSeconds downTo 1) {
                        _playbackState.value = SincorpPlaybackState.Injecting(
                            remainingSeconds = remaining,
                            totalSeconds = totalSeconds,
                            isDryRun = config.dryRunMode,
                        )
                        delay(1000L)
                    }
                }

                val playResult = injector.playWavIntoUplink(config)
                countdownJob.cancel()

                if (playResult.isFailure) {
                    throw playResult.exceptionOrNull() ?: IllegalStateException("tinyplay playback failed")
                }

                cleanupResources(config)

                when (config.postAudioAction) {
                    PostAudioAction.HANG_UP -> {
                        _playbackState.value = SincorpPlaybackState.Completed(PostAudioAction.HANG_UP)
                        call.disconnect()
                    }
                    PostAudioAction.DROP_TO_LIVE_MIC -> {
                        _playbackState.value = SincorpPlaybackState.Completed(PostAudioAction.DROP_TO_LIVE_MIC)
                    }
                }
            } catch (_: CancellationException) {
                cleanupResources(config)
                _playbackState.value = SincorpPlaybackState.Idle
            } catch (t: Throwable) {
                cleanupResources(config)
                _playbackState.value = SincorpPlaybackState.Error(t.message ?: "Sincorp uplink failed")
            }
        }
    }

    fun stopAndTalk() {
        val config = activeConfig ?: settingsRepository.config.value
        activeJob?.cancel()
        scope.launch {
            cleanupResources(config)
            _playbackState.value = SincorpPlaybackState.Completed(PostAudioAction.DROP_TO_LIVE_MIC)
        }
    }

    fun hangUp() {
        val call = activeCall
        val config = activeConfig ?: settingsRepository.config.value
        activeJob?.cancel()
        scope.launch {
            cleanupResources(config)
            call?.disconnect()
            _playbackState.value = SincorpPlaybackState.Idle
        }
    }

    fun onCallDisconnected() {
        val config = activeConfig ?: settingsRepository.config.value
        activeJob?.cancel()
        activeCall = null
        scope.launch {
            cleanupResources(config)
            _playbackState.value = SincorpPlaybackState.Idle
        }
    }

    fun resetState() {
        _playbackState.value = SincorpPlaybackState.Idle
    }

    private suspend fun cleanupResources(config: SincorpConfig) {
        withContext(NonCancellable) {
            if (mixerArmed || !config.dryRunMode) {
                injector.disableMixerPathAndStopPlayback(config)
                mixerArmed = false
            }
            runCatching {
                audioManager.isMicrophoneMute = false
            }
        }
    }
}
