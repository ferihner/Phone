package com.example.data.repository

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import com.example.data.model.CallLogEntry
import com.example.data.model.SimAccountInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CallLogRepository(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _callLogs = MutableStateFlow<List<CallLogEntry>>(emptyList())
    val callLogs: StateFlow<List<CallLogEntry>> = _callLogs.asStateFlow()

    private var observerRegistered = false
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refresh()
        }
    }

    fun ensureObserverAndRefresh() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG,
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            _callLogs.value = emptyList()
            return
        }

        if (!observerRegistered) {
            runCatching {
                context.contentResolver.registerContentObserver(
                    CallLog.Calls.CONTENT_URI,
                    true,
                    observer,
                )
                observerRegistered = true
            }
        }
        refresh()
    }

    fun refresh() {
        scope.launch {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CALL_LOG,
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPermission) {
                _callLogs.value = emptyList()
                return@launch
            }

            val items = mutableListOf<CallLogEntry>()
            val projection = arrayOf(
                CallLog.Calls._ID,
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
            )
            runCatching {
                context.contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${CallLog.Calls.DATE} DESC",
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(CallLog.Calls._ID)
                    val numberIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
                    val nameIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
                    val typeIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE)
                    val dateIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DATE)
                    val durationIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION)

                    var count = 0
                    while (cursor.moveToNext() && count < 250) {
                        items.add(
                            CallLogEntry(
                                id = cursor.getLong(idIdx),
                                number = cursor.getString(numberIdx).orEmpty(),
                                cachedName = cursor.getString(nameIdx),
                                type = cursor.getInt(typeIdx),
                                dateMillis = cursor.getLong(dateIdx),
                                durationSeconds = cursor.getLong(durationIdx),
                            ),
                        )
                        count++
                    }
                }
            }
            _callLogs.value = items
        }
    }

    fun getAvailableSimAccounts(): List<SimAccountInfo> {
        val hasPhoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPhoneState) return emptyList()

        val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            ?: return emptyList()

        return runCatching {
            telecomManager.callCapablePhoneAccounts.mapIndexed { index, handle ->
                val account = telecomManager.getPhoneAccount(handle)
                val label = account?.label?.toString()?.takeIf { it.isNotBlank() }
                    ?: "SIM ${index + 1}"
                SimAccountInfo(
                    id = handle.id,
                    label = label,
                    slotNumber = index + 1,
                    handle = handle,
                )
            }
        }.getOrDefault(emptyList())
    }

    fun placeCall(rawNumber: String, phoneAccountHandle: PhoneAccountHandle? = null): Boolean {
        val sanitized = rawNumber.trim()
        if (sanitized.isEmpty()) return false
        val telUri = Uri.fromParts("tel", sanitized, null)
        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCallPermission) {
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            if (telecomManager != null) {
                val extras = Bundle().apply {
                    if (phoneAccountHandle != null) {
                        putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, phoneAccountHandle)
                    }
                }
                val placed = runCatching {
                    telecomManager.placeCall(telUri, extras)
                    true
                }.getOrDefault(false)
                if (placed) return true
            }
        }

        val dialIntent = Intent(Intent.ACTION_DIAL, telUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(dialIntent)
            true
        }.getOrDefault(false)
    }
}
