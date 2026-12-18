package com.example.data.repository

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.example.data.model.SmsMessageItem
import com.example.data.model.SmsThreadSummary
import com.example.permissions.RolePermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SmsRepository(
    private val context: Context,
    private val contactsRepository: ContactsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _allMessages = MutableStateFlow<List<SmsMessageItem>>(emptyList())
    private val _threads = MutableStateFlow<List<SmsThreadSummary>>(emptyList())
    val threads: StateFlow<List<SmsThreadSummary>> = _threads.asStateFlow()

    private var observerRegistered = false
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refresh()
        }
    }

    fun ensureObserverAndRefresh() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) {
            _allMessages.value = emptyList()
            _threads.value = emptyList()
            return
        }

        if (!observerRegistered) {
            runCatching {
                context.contentResolver.registerContentObserver(
                    Telephony.Sms.CONTENT_URI,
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
                Manifest.permission.READ_SMS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPermission) {
                _allMessages.value = emptyList()
                _threads.value = emptyList()
                return@launch
            }

            val messages = mutableListOf<SmsMessageItem>()
            val unreadPerThread = mutableMapOf<Long, Int>()
            val projection = arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.THREAD_ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
                Telephony.Sms.READ,
            )

            runCatching {
                context.contentResolver.query(
                    Telephony.Sms.CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${Telephony.Sms.DATE} DESC",
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
                    val threadIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                    val addressIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                    val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                    val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                    val typeIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE)
                    val readIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.READ)

                    var count = 0
                    while (cursor.moveToNext() && count < 600) {
                        val threadId = cursor.getLong(threadIdx)
                        val type = cursor.getInt(typeIdx)
                        val isRead = cursor.getInt(readIdx) == 1
                        if (!isRead && type == Telephony.Sms.MESSAGE_TYPE_INBOX) {
                            unreadPerThread[threadId] = (unreadPerThread[threadId] ?: 0) + 1
                        }
                        messages.add(
                            SmsMessageItem(
                                id = cursor.getLong(idIdx),
                                threadId = threadId,
                                address = cursor.getString(addressIdx).orEmpty(),
                                body = cursor.getString(bodyIdx).orEmpty(),
                                dateMillis = cursor.getLong(dateIdx),
                                isOutgoing = type != Telephony.Sms.MESSAGE_TYPE_INBOX,
                            ),
                        )
                        count++
                    }
                }
            }

            _allMessages.value = messages

            val nameCache = mutableMapOf<String, String?>()
            val threadSummaries = messages
                .groupBy { msg -> if (msg.threadId > 0L) msg.threadId else msg.address.hashCode().toLong() }
                .mapNotNull { (_, group) ->
                    val latest = group.firstOrNull() ?: return@mapNotNull null
                    val addr = latest.address
                    val displayName = nameCache.getOrPut(addr) {
                        contactsRepository.lookupContactName(addr)
                    }
                    SmsThreadSummary(
                        threadId = latest.threadId,
                        address = addr,
                        displayName = displayName,
                        snippet = latest.body,
                        dateMillis = latest.dateMillis,
                        unreadCount = unreadPerThread[latest.threadId] ?: 0,
                    )
                }
                .sortedByDescending { it.dateMillis }

            _threads.value = threadSummaries
        }
    }

    fun observeThreadMessages(threadId: Long, address: String): Flow<List<SmsMessageItem>> {
        return _allMessages.map { list ->
            list.filter { item ->
                if (threadId > 0L) {
                    item.threadId == threadId
                } else {
                    item.address.equals(address, ignoreCase = true)
                }
            }.sortedBy { it.dateMillis }
        }
    }

    suspend fun sendSms(destinationAddress: String, body: String): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmedAddress = destinationAddress.trim()
        val trimmedBody = body.trim()
        if (trimmedAddress.isEmpty() || trimmedBody.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Recipient and message cannot be empty"))
        }

        val hasSendPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasSendPermission) {
            return@withContext Result.failure(SecurityException("SEND_SMS permission is required"))
        }

        return@withContext runCatching {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            } ?: error("SmsManager unavailable on this device")

            val parts = smsManager.divideMessage(trimmedBody)
            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(trimmedAddress, null, parts, null, null)
            } else {
                smsManager.sendTextMessage(trimmedAddress, null, trimmedBody, null, null)
            }

            if (RolePermissionHelper.isDefaultSms(context)) {
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, trimmedAddress)
                    put(Telephony.Sms.BODY, trimmedBody)
                    put(Telephony.Sms.DATE, System.currentTimeMillis())
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                }
                context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
            }
            refresh()
        }
    }

    fun insertIncomingSms(address: String, body: String, timestampMillis: Long) {
        if (!RolePermissionHelper.isDefaultSms(context)) return
        runCatching {
            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, timestampMillis)
                put(Telephony.Sms.READ, 0)
                put(Telephony.Sms.SEEN, 0)
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
            }
            context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
            refresh()
        }
    }

    fun markThreadRead(threadId: Long) {
        if (threadId <= 0L || !RolePermissionHelper.isDefaultSms(context)) return
        scope.launch {
            runCatching {
                val values = ContentValues().apply {
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.SEEN, 1)
                }
                context.contentResolver.update(
                    Telephony.Sms.Inbox.CONTENT_URI,
                    values,
                    "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
                    arrayOf(threadId.toString()),
                )
                refresh()
            }
        }
    }
}
