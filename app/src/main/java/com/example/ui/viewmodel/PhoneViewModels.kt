package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.CallLog
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PhoneApplication
import com.example.data.model.CallLogEntry
import com.example.data.model.CallTypeFilter
import com.example.data.model.ContactEntry
import com.example.data.model.SimAccountInfo
import com.example.data.model.SmsMessageItem
import com.example.data.model.SmsThreadSummary
import com.example.data.repository.AppThemeMode
import com.example.data.repository.PhoneAppPreferences
import com.example.data.repository.PhonePreferencesRepository
import com.example.permissions.RoleAndPermissionStatus
import com.example.permissions.RolePermissionHelper
import com.example.sincorp.PostAudioAction
import com.example.sincorp.RootInspectionResult
import com.example.sincorp.SincorpConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PhoneMainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as PhoneApplication).container
    private val callLogRepository = container.callLogRepository
    private val contactsRepository = container.contactsRepository
    private val smsRepository = container.smsRepository
    private val preferencesRepository = container.phonePreferencesRepository

    val preferences: StateFlow<PhoneAppPreferences> = preferencesRepository.preferences

    private val _rolePermissionStatus = MutableStateFlow(RolePermissionHelper.inspectStatus(application))
    val rolePermissionStatus: StateFlow<RoleAndPermissionStatus> = _rolePermissionStatus.asStateFlow()

    private val _simAccounts = MutableStateFlow<List<SimAccountInfo>>(emptyList())
    val simAccounts: StateFlow<List<SimAccountInfo>> = _simAccounts.asStateFlow()

    private val _callTypeFilter = MutableStateFlow(CallTypeFilter.ALL)
    val callTypeFilter: StateFlow<CallTypeFilter> = _callTypeFilter.asStateFlow()

    private val _recentsSearchQuery = MutableStateFlow("")
    val recentsSearchQuery: StateFlow<String> = _recentsSearchQuery.asStateFlow()

    val allCallLogs: StateFlow<List<CallLogEntry>> = callLogRepository.callLogs

    val filteredCallLogs: StateFlow<List<CallLogEntry>> = combine(
        callLogRepository.callLogs,
        _callTypeFilter,
        _recentsSearchQuery,
        preferencesRepository.preferences,
    ) { logs, filter, query, prefs ->
        val blockedKeys = prefs.blockedNumbers.map { PhonePreferencesRepository.normalizePhoneKey(it) }.toSet()
        val q = query.trim()

        logs
            .filter { entry ->
                if (prefs.hideBlockedCalls &&
                    PhonePreferencesRepository.normalizePhoneKey(entry.number) in blockedKeys
                ) {
                    return@filter false
                }
                when (filter) {
                    CallTypeFilter.ALL -> true
                    CallTypeFilter.MISSED -> entry.type == CallLog.Calls.MISSED_TYPE ||
                        entry.type == CallLog.Calls.REJECTED_TYPE
                    CallTypeFilter.INCOMING -> entry.type == CallLog.Calls.INCOMING_TYPE
                    CallTypeFilter.OUTGOING -> entry.type == CallLog.Calls.OUTGOING_TYPE
                }
            }
            .filter { entry ->
                q.isEmpty() ||
                    entry.displayTitle.contains(q, ignoreCase = true) ||
                    entry.number.contains(q, ignoreCase = true)
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _dialerInput = MutableStateFlow("")
    val dialerInput: StateFlow<String> = _dialerInput.asStateFlow()

    val dialerMatches: StateFlow<List<ContactEntry>> = combine(
        contactsRepository.contacts,
        _dialerInput,
    ) { contacts, digits ->
        val cleaned = digits.filter { it.isDigit() }
        if (cleaned.isEmpty()) {
            emptyList()
        } else {
            contacts.filter { contact ->
                val phoneMatch = contact.allPhones.any { phone ->
                    phone.filter { it.isDigit() }.contains(cleaned)
                }
                val t9Name = toT9Digits(contact.displayName)
                val t9Match = t9Name.contains(cleaned) ||
                    contact.displayName.contains(digits, ignoreCase = true)
                phoneMatch || t9Match
            }.take(6)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _contactSearchQuery = MutableStateFlow("")
    val contactSearchQuery: StateFlow<String> = _contactSearchQuery.asStateFlow()

    val favoriteContacts: StateFlow<List<ContactEntry>> = combine(
        contactsRepository.contacts,
        preferencesRepository.preferences,
    ) { contacts, prefs ->
        val favKeys = prefs.favoriteNumbers.map { PhonePreferencesRepository.normalizePhoneKey(it) }.toSet()
        contacts.filter { contact ->
            contact.isStarred || contact.allPhones.any {
                PhonePreferencesRepository.normalizePhoneKey(it) in favKeys
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredContacts: StateFlow<List<ContactEntry>> = combine(
        contactsRepository.contacts,
        _contactSearchQuery,
    ) { contacts, query ->
        val q = query.trim()
        if (q.isEmpty()) {
            contacts
        } else {
            contacts.filter {
                it.displayName.contains(q, ignoreCase = true) ||
                    it.allPhones.any { phone -> phone.contains(q, ignoreCase = true) }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _smsSearchQuery = MutableStateFlow("")
    val smsSearchQuery: StateFlow<String> = _smsSearchQuery.asStateFlow()

    val filteredSmsThreads: StateFlow<List<SmsThreadSummary>> = combine(
        smsRepository.threads,
        _smsSearchQuery,
    ) { threads, query ->
        val q = query.trim()
        if (q.isEmpty()) {
            threads
        } else {
            threads.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.address.contains(q, ignoreCase = true) ||
                    it.snippet.contains(q, ignoreCase = true)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshRolesPermissionsAndData()
    }

    fun refreshRolesPermissionsAndData() {
        _rolePermissionStatus.value = RolePermissionHelper.inspectStatus(getApplication())
        _simAccounts.value = callLogRepository.getAvailableSimAccounts()
        contactsRepository.ensureObserverAndRefresh()
        callLogRepository.ensureObserverAndRefresh()
        smsRepository.ensureObserverAndRefresh()
    }

    fun setCallTypeFilter(filter: CallTypeFilter) {
        _callTypeFilter.value = filter
    }

    fun updateRecentsQuery(query: String) {
        _recentsSearchQuery.value = query
    }

    fun historyForNumber(number: String): List<CallLogEntry> {
        val targetKey = PhonePreferencesRepository.normalizePhoneKey(number)
        if (targetKey.isEmpty()) return emptyList()
        return allCallLogs.value.filter {
            PhonePreferencesRepository.normalizePhoneKey(it.number) == targetKey
        }
    }

    fun appendDialDigit(digit: String) {
        _dialerInput.value += digit
    }

    fun backspaceDialDigit() {
        val current = _dialerInput.value
        if (current.isNotEmpty()) {
            _dialerInput.value = current.dropLast(1)
        }
    }

    fun clearDialInput() {
        _dialerInput.value = ""
    }

    fun setDialInput(number: String) {
        _dialerInput.value = number
    }

    fun placeCall(number: String, simAccountId: String? = null): Boolean {
        val targetId = simAccountId ?: preferences.value.preferredSimAccountId
        val handle = _simAccounts.value.firstOrNull { it.id == targetId }?.handle
        return callLogRepository.placeCall(number, handle)
    }

    fun triggerSpeedDial(digit: Int): Boolean {
        val number = preferences.value.speedDialMap[digit] ?: return false
        _dialerInput.value = number
        return placeCall(number)
    }

    fun updateContactQuery(query: String) {
        _contactSearchQuery.value = query
    }

    fun updateSmsQuery(query: String) {
        _smsSearchQuery.value = query
    }

    fun observeThreadMessages(threadId: Long, address: String): Flow<List<SmsMessageItem>> {
        return smsRepository.observeThreadMessages(threadId, address)
    }

    fun markThreadRead(threadId: Long) {
        smsRepository.markThreadRead(threadId)
    }

    fun sendSms(address: String, body: String, onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = smsRepository.sendSms(address, body)
            onResult(result)
        }
    }

    fun toggleBlockedNumber(number: String) {
        viewModelScope.launch { preferencesRepository.toggleBlockedNumber(number) }
    }

    fun setHideBlockedCalls(hide: Boolean) {
        viewModelScope.launch { preferencesRepository.setHideBlockedCalls(hide) }
    }

    fun toggleFavoriteNumber(number: String) {
        viewModelScope.launch { preferencesRepository.toggleFavoriteNumber(number) }
    }

    fun setSpeedDial(digit: Int, number: String?) {
        viewModelScope.launch { preferencesRepository.setSpeedDial(digit, number) }
    }

    fun updateQuickResponses(responses: List<String>) {
        viewModelScope.launch { preferencesRepository.updateQuickResponses(responses) }
    }

    fun setDialpadTonesEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDialpadTonesEnabled(enabled) }
    }

    fun setVibrateOnRing(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setVibrateOnRing(enabled) }
    }

    fun setRingtoneUri(uri: String) {
        viewModelScope.launch { preferencesRepository.setRingtoneUri(uri) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDynamicColorEnabled(enabled) }
    }

    fun setPreferredSimAccountId(accountId: String?) {
        viewModelScope.launch { preferencesRepository.setPreferredSimAccountId(accountId) }
    }

    companion object {
        fun toT9Digits(text: String): String {
            val sb = StringBuilder(text.length)
            for (ch in text.lowercase()) {
                val mapped = when (ch) {
                    'a', 'b', 'c' -> '2'
                    'd', 'e', 'f' -> '3'
                    'g', 'h', 'i' -> '4'
                    'j', 'k', 'l' -> '5'
                    'm', 'n', 'o' -> '6'
                    'p', 'q', 'r', 's' -> '7'
                    't', 'u', 'v' -> '8'
                    'w', 'x', 'y', 'z' -> '9'
                    in '0'..'9' -> ch
                    else -> null
                }
                if (mapped != null) sb.append(mapped)
            }
            return sb.toString()
        }
    }
}

class SincorpSettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as PhoneApplication).container
    private val settingsRepo = container.sincorpSettingsRepository
    private val wavConverter = container.audioWavConverter
    private val injector = container.uplinkAudioInjector

    val config: StateFlow<SincorpConfig> = settingsRepo.config

    private val _isConverting = MutableStateFlow(false)
    val isConverting: StateFlow<Boolean> = _isConverting.asStateFlow()

    private val _isInspecting = MutableStateFlow(false)
    val isInspecting: StateFlow<Boolean> = _isInspecting.asStateFlow()

    private val _inspectionResult = MutableStateFlow<RootInspectionResult?>(null)
    val inspectionResult: StateFlow<RootInspectionResult?> = _inspectionResult.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun importAudioFile(uri: Uri) {
        viewModelScope.launch {
            _isConverting.value = true
            _statusMessage.value = "Decoding & normalizing to 16-bit PCM mono WAV…"
            val result = wavConverter.convertToMonoWav(uri, targetSampleRateHz = 16000)
            result.fold(
                onSuccess = { converted ->
                    settingsRepo.saveAudioFile(
                        sourceUri = uri.toString(),
                        displayName = converted.displayName,
                        cachedWavPath = converted.wavFile.absolutePath,
                        sampleRateHz = converted.sampleRateHz,
                    )
                    val secs = (converted.durationMs / 1000.0)
                    _statusMessage.value = "Cached ${converted.displayName} (${"%.1f".format(secs)}s · 16kHz mono WAV)"
                },
                onFailure = { error ->
                    _statusMessage.value = "Audio import failed: ${error.message}"
                },
            )
            _isConverting.value = false
        }
    }

    fun clearAudioFile() {
        viewModelScope.launch {
            settingsRepo.clearAudioFile()
            _statusMessage.value = "Cleared cached Sincorp audio"
        }
    }

    fun updateDurationSeconds(seconds: Int) {
        viewModelScope.launch {
            settingsRepo.updateDurationSeconds(seconds)
        }
    }

    fun updatePostAudioAction(action: PostAudioAction) {
        viewModelScope.launch {
            settingsRepo.updatePostAudioAction(action)
        }
    }

    fun updateDryRunMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateDryRunMode(enabled)
        }
    }

    fun saveAlsaSettings(
        cardId: Int,
        deviceId: Int,
        mixerControlName: String,
        enableValue: String,
        disableValue: String,
    ) {
        viewModelScope.launch {
            settingsRepo.updateAlsaSettings(
                cardId = cardId,
                deviceId = deviceId,
                mixerControlName = mixerControlName,
                enableValue = enableValue,
                disableValue = disableValue,
            )
            _statusMessage.value = "Saved ALSA card $cardId / device $deviceId mixer settings"
        }
    }

    fun inspectRootAudioDevices() {
        viewModelScope.launch {
            _isInspecting.value = true
            _inspectionResult.value = injector.inspectAlsaDevices()
            _isInspecting.value = false
        }
    }

    fun dismissInspectionSheet() {
        _inspectionResult.value = null
    }
}
