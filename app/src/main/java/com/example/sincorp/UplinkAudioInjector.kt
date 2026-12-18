package com.example.sincorp

import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

interface UplinkAudioInjector {
    suspend fun checkRootAccess(): Boolean
    suspend fun inspectAlsaDevices(): RootInspectionResult
    suspend fun enableMixerPath(config: SincorpConfig): Result<Unit>
    suspend fun playWavIntoUplink(config: SincorpConfig): Result<Unit>
    suspend fun disableMixerPathAndStopPlayback(config: SincorpConfig): Result<Unit>
}

class LibsuUplinkAudioInjector : UplinkAudioInjector {

    override suspend fun checkRootAccess(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val shell = Shell.getShell()
            shell.isRoot
        }.getOrDefault(false)
    }

    override suspend fun inspectAlsaDevices(): RootInspectionResult = withContext(Dispatchers.IO) {
        val shell = Shell.getShell()
        if (!shell.isRoot) {
            return@withContext RootInspectionResult(
                isRootGranted = false,
                cardsOutput = "",
                pcmDevices = "",
                mixerControls = "",
                errorMessage = "Root access was not granted by Magisk/KernelSU. Enable Dry-Run Mode to test UI flows on non-rooted devices.",
            )
        }

        val cards = Shell.cmd("cat /proc/asound/cards 2>&1").exec().out.joinToString("\n")
        val pcm = Shell.cmd("cat /proc/asound/pcm 2>&1").exec().out.joinToString("\n")
        val mixer = Shell.cmd(
            "tinymix 2>&1 | grep -iE 'incall|voice|uplink|tx|multimedia|afe|mixer' | head -n 80",
        ).exec().out.joinToString("\n").ifBlank {
            Shell.cmd("tinymix 2>&1 | head -n 60").exec().out.joinToString("\n")
        }

        RootInspectionResult(
            isRootGranted = true,
            cardsOutput = cards.ifBlank { "(empty)" },
            pcmDevices = pcm.ifBlank { "(empty)" },
            mixerControls = mixer.ifBlank { "tinymix not found in PATH or returned no output" },
        )
    }

    override suspend fun enableMixerPath(config: SincorpConfig): Result<Unit> = withContext(Dispatchers.IO) {
        if (config.dryRunMode) return@withContext Result.success(Unit)
        runCatching {
            val shell = Shell.getShell()
            if (!shell.isRoot) error("Root shell unavailable (grant su in Magisk/KernelSU)")
            val control = shellEscape(config.mixerControlName)
            val value = shellEscape(config.mixerEnableValue)
            if (config.mixerControlName.isBlank()) return@runCatching

            val cmd = "tinymix -D ${config.alsaCardId} $control $value 2>/dev/null || tinymix $control $value"
            val result = Shell.cmd(cmd).exec()
            if (!result.isSuccess) {
                val err = result.err.joinToString(" ").ifBlank { result.out.joinToString(" ") }
                error("tinymix enable failed: $err")
            }
        }
    }

    override suspend fun playWavIntoUplink(config: SincorpConfig): Result<Unit> = withContext(Dispatchers.IO) {
        if (config.dryRunMode) {
            delay(config.durationSeconds * 1000L)
            return@withContext Result.success(Unit)
        }
        runCatching {
            val shell = Shell.getShell()
            if (!shell.isRoot) error("Root shell unavailable")
            val wavFile = File(config.cachedWavPath)
            if (!wavFile.exists() || wavFile.length() <= 44L) {
                error("Cached Sincorp WAV missing at ${config.cachedWavPath}")
            }
            val wavPath = shellEscape(wavFile.absolutePath)
            val duration = config.durationSeconds.coerceIn(5, 120)
            val cmd = "timeout ${duration}s tinyplay $wavPath -D ${config.alsaCardId} -d ${config.alsaDeviceId}"
            val result = Shell.cmd(cmd).exec()
            // `timeout` exits with 124 when it terminates tinyplay cleanly at duration limit.
            if (!result.isSuccess && result.code != 124) {
                val err = result.err.joinToString(" ").ifBlank { result.out.joinToString(" ") }
                error("tinyplay failed (exit ${result.code}): $err")
            }
        }
    }

    override suspend fun disableMixerPathAndStopPlayback(config: SincorpConfig): Result<Unit> = withContext(Dispatchers.IO) {
        if (config.dryRunMode) return@withContext Result.success(Unit)
        runCatching {
            val shell = Shell.getShell()
            if (!shell.isRoot) return@runCatching
            val control = shellEscape(config.mixerControlName)
            val disableVal = shellEscape(config.mixerDisableValue)
            val killCmd = "pkill -f tinyplay 2>/dev/null || killall tinyplay 2>/dev/null || true"
            val resetMixerCmd = if (config.mixerControlName.isNotBlank()) {
                "tinymix -D ${config.alsaCardId} $control $disableVal 2>/dev/null || tinymix $control $disableVal 2>/dev/null || true"
            } else {
                "true"
            }
            Shell.cmd(killCmd, resetMixerCmd).exec()
            Unit
        }
    }

    private fun shellEscape(value: String): String {
        return "'" + value.replace("'", "'\\''") + "'"
    }
}

class DryRunUplinkAudioInjector : UplinkAudioInjector {
    override suspend fun checkRootAccess(): Boolean = false

    override suspend fun inspectAlsaDevices(): RootInspectionResult = RootInspectionResult(
        isRootGranted = false,
        cardsOutput = "0 [dryrun-audio]: Simulated Card",
        pcmDevices = "00-00: Simulated Voice Uplink : playback 1",
        mixerControls = "Incall_Music Audio Mixer MultiMedia1: 0 (Dry-Run)",
    )

    override suspend fun enableMixerPath(config: SincorpConfig): Result<Unit> = Result.success(Unit)

    override suspend fun playWavIntoUplink(config: SincorpConfig): Result<Unit> {
        delay(config.durationSeconds * 1000L)
        return Result.success(Unit)
    }

    override suspend fun disableMixerPathAndStopPlayback(config: SincorpConfig): Result<Unit> = Result.success(Unit)
}
