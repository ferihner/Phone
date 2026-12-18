package com.example.data.repository

import android.content.Context
import android.media.RingtoneManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.phonePrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "phone_preferences")

enum class AppThemeMode(val label: String) {
    DARK("Dark (Expressive)"),
    SYSTEM("Follow system"),
    LIGHT("Light"),
}

data class PhoneAppPreferences(
    val blockedNumbers: Set<String> = emptySet(),
    val hideBlockedCalls: Boolean = false,
    val favoriteNumbers: Set<String> = emptySet(),
    val speedDialMap: Map<Int, String> = emptyMap(),
    val quickResponses: List<String> = DEFAULT_QUICK_RESPONSES,
    val dialpadTonesEnabled: Boolean = true,
    val vibrateOnRing: Boolean = true,
    val ringtoneUri: String = "",
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val dynamicColorEnabled: Boolean = true,
    val preferredSimAccountId: String? = null,
) {
    companion object {
        val DEFAULT_QUICK_RESPONSES = listOf(
            "Can't talk right now. What's up?",
            "I'll call you right back.",
            "In a meeting — please send a text.",
            "On my way!",
        )
    }
}

class PhonePreferencesRepository(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val BLOCKED_NUMBERS = stringSetPreferencesKey("blocked_numbers")
        val HIDE_BLOCKED_CALLS = booleanPreferencesKey("hide_blocked_calls")
        val FAVORITE_NUMBERS = stringSetPreferencesKey("favorite_numbers")
        val SPEED_DIAL_JSON = stringPreferencesKey("speed_dial_json")
        val QUICK_RESPONSES_JSON = stringPreferencesKey("quick_responses_json")
        val DIALPAD_TONES = booleanPreferencesKey("dialpad_tones_enabled")
        val VIBRATE_ON_RING = booleanPreferencesKey("vibrate_on_ring")
        val RINGTONE_URI = stringPreferencesKey("ringtone_uri")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        val PREFERRED_SIM_ID = stringPreferencesKey("preferred_sim_account_id")
    }

    val preferences: StateFlow<PhoneAppPreferences> = context.phonePrefsDataStore.data
        .map { prefs ->
            val speedDial = prefs[Keys.SPEED_DIAL_JSON]?.let { raw ->
                runCatching { json.decodeFromString<Map<Int, String>>(raw) }.getOrNull()
            } ?: emptyMap()

            val quickReplies = prefs[Keys.QUICK_RESPONSES_JSON]?.let { raw ->
                runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
            }?.takeIf { it.isNotEmpty() } ?: PhoneAppPreferences.DEFAULT_QUICK_RESPONSES

            val themeMode = prefs[Keys.THEME_MODE]?.let { raw ->
                AppThemeMode.entries.firstOrNull { it.name == raw }
            } ?: AppThemeMode.DARK

            val defaultRingtone = runCatching {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)?.toString().orEmpty()
            }.getOrDefault("")

            PhoneAppPreferences(
                blockedNumbers = prefs[Keys.BLOCKED_NUMBERS] ?: emptySet(),
                hideBlockedCalls = prefs[Keys.HIDE_BLOCKED_CALLS] ?: false,
                favoriteNumbers = prefs[Keys.FAVORITE_NUMBERS] ?: emptySet(),
                speedDialMap = speedDial,
                quickResponses = quickReplies,
                dialpadTonesEnabled = prefs[Keys.DIALPAD_TONES] ?: true,
                vibrateOnRing = prefs[Keys.VIBRATE_ON_RING] ?: true,
                ringtoneUri = prefs[Keys.RINGTONE_URI] ?: defaultRingtone,
                themeMode = themeMode,
                dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR] ?: true,
                preferredSimAccountId = prefs[Keys.PREFERRED_SIM_ID]?.takeIf { it.isNotBlank() },
            )
        }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = PhoneAppPreferences(),
        )

    fun isNumberBlocked(number: String): Boolean {
        val normalized = normalizePhoneKey(number)
        if (normalized.isEmpty()) return false
        return preferences.value.blockedNumbers.any { normalizePhoneKey(it) == normalized }
    }

    fun isFavorite(number: String): Boolean {
        val normalized = normalizePhoneKey(number)
        if (normalized.isEmpty()) return false
        return preferences.value.favoriteNumbers.any { normalizePhoneKey(it) == normalized }
    }

    suspend fun toggleBlockedNumber(number: String) {
        val cleaned = number.trim()
        val normalized = normalizePhoneKey(cleaned)
        if (normalized.isEmpty()) return
        context.phonePrefsDataStore.edit { prefs ->
            val current = prefs[Keys.BLOCKED_NUMBERS] ?: emptySet()
            val existing = current.firstOrNull { normalizePhoneKey(it) == normalized }
            prefs[Keys.BLOCKED_NUMBERS] = if (existing != null) {
                current - existing
            } else {
                current + cleaned
            }
        }
    }

    suspend fun setHideBlockedCalls(hide: Boolean) {
        context.phonePrefsDataStore.edit { prefs ->
            prefs[Keys.HIDE_BLOCKED_CALLS] = hide
        }
    }

    suspend fun toggleFavoriteNumber(number: String) {
        val cleaned = number.trim()
        val normalized = normalizePhoneKey(cleaned)
        if (normalized.isEmpty()) return
        context.phonePrefsDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_NUMBERS] ?: emptySet()
            val existing = current.firstOrNull { normalizePhoneKey(it) == normalized }
            prefs[Keys.FAVORITE_NUMBERS] = if (existing != null) {
                current - existing
            } else {
                current + cleaned
            }
        }
    }

    suspend fun setSpeedDial(digit: Int, number: String?) {
        if (digit !in 2..9) return
        context.phonePrefsDataStore.edit { prefs ->
            val current = prefs[Keys.SPEED_DIAL_JSON]?.let { raw ->
                runCatching { json.decodeFromString<Map<Int, String>>(raw) }.getOrNull()
            }?.toMutableMap() ?: mutableMapOf()
            if (number.isNullOrBlank()) {
                current.remove(digit)
            } else {
                current[digit] = number.trim()
            }
            prefs[Keys.SPEED_DIAL_JSON] = json.encodeToString(current)
        }
    }

    suspend fun updateQuickResponses(responses: List<String>) {
        val sanitized = responses.map { it.trim() }.filter { it.isNotEmpty() }
        context.phonePrefsDataStore.edit { prefs ->
            prefs[Keys.QUICK_RESPONSES_JSON] = json.encodeToString(
                sanitized.ifEmpty { PhoneAppPreferences.DEFAULT_QUICK_RESPONSES },
            )
        }
    }

    suspend fun setDialpadTonesEnabled(enabled: Boolean) {
        context.phonePrefsDataStore.edit { prefs ->
            prefs[Keys.DIALPAD_TONES] = enabled
        }
    }

    suspend fun setVibrateOnRing(enabled: Boolean) {
        context.phonePrefsDataStore.edit { prefs ->
            prefs[Keys.VIBRATE_ON_RING] = enabled
        }
    }

    suspend fun setRingtoneUri(uri: String) {
        context.phonePrefsDataStore.edit { prefs ->
            prefs[Keys.RINGTONE_URI] = uri
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.phonePrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.phonePrefsDataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setPreferredSimAccountId(accountId: String?) {
        context.phonePrefsDataStore.edit { prefs ->
            if (accountId.isNullOrBlank()) {
                prefs.remove(Keys.PREFERRED_SIM_ID)
            } else {
                prefs[Keys.PREFERRED_SIM_ID] = accountId
            }
        }
    }

    companion object {
        fun normalizePhoneKey(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            return if (digits.length > 10) digits.takeLast(10) else digits
        }
    }
}
