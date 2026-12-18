package com.example.sincorp

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private val Context.sincorpDataStore: DataStore<Preferences> by preferencesDataStore(name = "sincorp_settings")

class SincorpSettingsRepository(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private object Keys {
        val SOURCE_URI = stringPreferencesKey("source_audio_uri")
        val SOURCE_NAME = stringPreferencesKey("source_display_name")
        val CACHED_WAV_PATH = stringPreferencesKey("cached_wav_path")
        val SAMPLE_RATE_HZ = intPreferencesKey("sample_rate_hz")
        val DURATION_SECONDS = intPreferencesKey("duration_seconds")
        val POST_AUDIO_ACTION = stringPreferencesKey("post_audio_action")
        val ALSA_CARD_ID = intPreferencesKey("alsa_card_id")
        val ALSA_DEVICE_ID = intPreferencesKey("alsa_device_id")
        val MIXER_CONTROL_NAME = stringPreferencesKey("mixer_control_name")
        val MIXER_ENABLE_VALUE = stringPreferencesKey("mixer_enable_value")
        val MIXER_DISABLE_VALUE = stringPreferencesKey("mixer_disable_value")
        val DRY_RUN_MODE = booleanPreferencesKey("dry_run_mode")
    }

    val config: StateFlow<SincorpConfig> = context.sincorpDataStore.data
        .map { prefs ->
            val defaults = SincorpConfig()
            val actionName = prefs[Keys.POST_AUDIO_ACTION]
            val parsedAction = PostAudioAction.entries.firstOrNull { it.name == actionName }
                ?: defaults.postAudioAction

            SincorpConfig(
                sourceAudioUri = prefs[Keys.SOURCE_URI] ?: defaults.sourceAudioUri,
                sourceDisplayName = prefs[Keys.SOURCE_NAME] ?: defaults.sourceDisplayName,
                cachedWavPath = prefs[Keys.CACHED_WAV_PATH] ?: defaults.cachedWavPath,
                sampleRateHz = prefs[Keys.SAMPLE_RATE_HZ] ?: defaults.sampleRateHz,
                durationSeconds = (prefs[Keys.DURATION_SECONDS] ?: defaults.durationSeconds).coerceIn(5, 120),
                postAudioAction = parsedAction,
                alsaCardId = prefs[Keys.ALSA_CARD_ID] ?: defaults.alsaCardId,
                alsaDeviceId = prefs[Keys.ALSA_DEVICE_ID] ?: defaults.alsaDeviceId,
                mixerControlName = prefs[Keys.MIXER_CONTROL_NAME] ?: defaults.mixerControlName,
                mixerEnableValue = prefs[Keys.MIXER_ENABLE_VALUE] ?: defaults.mixerEnableValue,
                mixerDisableValue = prefs[Keys.MIXER_DISABLE_VALUE] ?: defaults.mixerDisableValue,
                dryRunMode = prefs[Keys.DRY_RUN_MODE] ?: defaults.dryRunMode,
            )
        }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = SincorpConfig(),
        )

    suspend fun saveAudioFile(
        sourceUri: String,
        displayName: String,
        cachedWavPath: String,
        sampleRateHz: Int,
    ) {
        context.sincorpDataStore.edit { prefs ->
            prefs[Keys.SOURCE_URI] = sourceUri
            prefs[Keys.SOURCE_NAME] = displayName
            prefs[Keys.CACHED_WAV_PATH] = cachedWavPath
            prefs[Keys.SAMPLE_RATE_HZ] = sampleRateHz
        }
    }

    suspend fun clearAudioFile() {
        context.sincorpDataStore.edit { prefs ->
            prefs.remove(Keys.SOURCE_URI)
            prefs.remove(Keys.SOURCE_NAME)
            prefs.remove(Keys.CACHED_WAV_PATH)
        }
    }

    suspend fun updateDurationSeconds(seconds: Int) {
        context.sincorpDataStore.edit { prefs ->
            prefs[Keys.DURATION_SECONDS] = seconds.coerceIn(5, 120)
        }
    }

    suspend fun updatePostAudioAction(action: PostAudioAction) {
        context.sincorpDataStore.edit { prefs ->
            prefs[Keys.POST_AUDIO_ACTION] = action.name
        }
    }

    suspend fun updateAlsaSettings(
        cardId: Int,
        deviceId: Int,
        mixerControlName: String,
        enableValue: String,
        disableValue: String,
    ) {
        context.sincorpDataStore.edit { prefs ->
            prefs[Keys.ALSA_CARD_ID] = cardId.coerceAtLeast(0)
            prefs[Keys.ALSA_DEVICE_ID] = deviceId.coerceAtLeast(0)
            prefs[Keys.MIXER_CONTROL_NAME] = mixerControlName.trim()
            prefs[Keys.MIXER_ENABLE_VALUE] = enableValue.trim().ifEmpty { "1" }
            prefs[Keys.MIXER_DISABLE_VALUE] = disableValue.trim().ifEmpty { "0" }
        }
    }

    suspend fun updateDryRunMode(enabled: Boolean) {
        context.sincorpDataStore.edit { prefs ->
            prefs[Keys.DRY_RUN_MODE] = enabled
        }
    }
}
