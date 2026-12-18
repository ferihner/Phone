package com.example.data.model

enum class CallTypeFilter(val label: String) {
    ALL("All"),
    MISSED("Missed"),
    INCOMING("Incoming"),
    OUTGOING("Outgoing"),
}

data class CallLogEntry(
    val id: Long,
    val number: String,
    val cachedName: String?,
    val type: Int,
    val dateMillis: Long,
    val durationSeconds: Long,
) {
    val displayTitle: String
        get() = cachedName?.takeIf { it.isNotBlank() } ?: number.ifBlank { "Unknown" }
}

data class ContactEntry(
    val id: Long,
    val lookupKey: String,
    val displayName: String,
    val primaryPhone: String,
    val allPhones: List<String> = listOf(primaryPhone),
    val photoUri: String? = null,
    val isStarred: Boolean = false,
)

data class SimAccountInfo(
    val id: String,
    val label: String,
    val slotNumber: Int,
    val handle: android.telecom.PhoneAccountHandle,
)

data class SmsThreadSummary(
    val threadId: Long,
    val address: String,
    val displayName: String?,
    val snippet: String,
    val dateMillis: Long,
    val unreadCount: Int,
) {
    val title: String
        get() = displayName?.takeIf { it.isNotBlank() } ?: address.ifBlank { "Unknown" }
}

data class SmsMessageItem(
    val id: Long,
    val threadId: Long,
    val address: String,
    val body: String,
    val dateMillis: Long,
    val isOutgoing: Boolean,
)
