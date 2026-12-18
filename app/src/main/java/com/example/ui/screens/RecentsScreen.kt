package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.provider.CallLog
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CallLogEntry
import com.example.data.model.CallTypeFilter
import com.example.data.model.SimAccountInfo
import com.example.data.repository.PhonePreferencesRepository
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MissedCallRed
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentsScreen(
    callLogs: List<CallLogEntry>,
    selectedFilter: CallTypeFilter,
    searchQuery: String,
    blockedNumbers: Set<String>,
    favoriteNumbers: Set<String>,
    simAccounts: List<SimAccountInfo>,
    hasCallLogPermission: Boolean,
    historyProvider: (String) -> List<CallLogEntry>,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (CallTypeFilter) -> Unit,
    onPlaceCall: (String, String?) -> Unit,
    onOpenSms: (String, String?) -> Unit,
    onToggleBlocked: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val blockedKeys = remember(blockedNumbers) {
        blockedNumbers.map { PhonePreferencesRepository.normalizePhoneKey(it) }.toSet()
    }
    val favoriteKeys = remember(favoriteNumbers) {
        favoriteNumbers.map { PhonePreferencesRepository.normalizePhoneKey(it) }.toSet()
    }
    var selectedEntryForDetails by remember { mutableStateOf<CallLogEntry?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search call history or numbers") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("recents_search_input"),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(CallTypeFilter.entries) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(filter.label) },
                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                )
            }
        }

        if (callLogs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(72.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                    Text(
                        text = if (hasCallLogPermission) "No recent calls" else "Call log permission required",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = if (hasCallLogPermission) {
                            "Incoming, outgoing, and missed calls will appear here."
                        } else {
                            "Grant Call Log permission above to view your call history."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(callLogs, key = { it.id }) { entry ->
                    val isBlocked = PhonePreferencesRepository.normalizePhoneKey(entry.number) in blockedKeys
                    CallLogItemCard(
                        entry = entry,
                        isBlocked = isBlocked,
                        onOpenDetails = { selectedEntryForDetails = entry },
                        onPlaceCall = { onPlaceCall(entry.number, null) },
                        onOpenSms = { onOpenSms(entry.number, entry.cachedName) },
                        onToggleBlocked = { onToggleBlocked(entry.number) },
                        onCopyNumber = { copyToClipboard(context, entry.number) },
                    )
                }
            }
        }
    }

    val detailsEntry = selectedEntryForDetails
    if (detailsEntry != null) {
        val numberKey = PhonePreferencesRepository.normalizePhoneKey(detailsEntry.number)
        val isBlocked = numberKey in blockedKeys
        val isFavorite = numberKey in favoriteKeys
        val historyList = remember(detailsEntry.number, callLogs) {
            historyProvider(detailsEntry.number).ifEmpty { listOf(detailsEntry) }
        }

        CallDetailsBottomSheet(
            entry = detailsEntry,
            history = historyList,
            isBlocked = isBlocked,
            isFavorite = isFavorite,
            simAccounts = simAccounts,
            onDismiss = { selectedEntryForDetails = null },
            onPlaceCall = { simId ->
                selectedEntryForDetails = null
                onPlaceCall(detailsEntry.number, simId)
            },
            onOpenSms = {
                selectedEntryForDetails = null
                onOpenSms(detailsEntry.number, detailsEntry.cachedName)
            },
            onCopyNumber = { copyToClipboard(context, detailsEntry.number) },
            onToggleBlocked = { onToggleBlocked(detailsEntry.number) },
            onToggleFavorite = { onToggleFavorite(detailsEntry.number) },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CallLogItemCard(
    entry: CallLogEntry,
    isBlocked: Boolean,
    onOpenDetails: () -> Unit,
    onPlaceCall: () -> Unit,
    onOpenSms: () -> Unit,
    onToggleBlocked: () -> Unit,
    onCopyNumber: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isMissed = entry.type == CallLog.Calls.MISSED_TYPE || entry.type == CallLog.Calls.REJECTED_TYPE
    val directionIcon = when (entry.type) {
        CallLog.Calls.OUTGOING_TYPE -> Icons.AutoMirrored.Filled.CallMade
        CallLog.Calls.MISSED_TYPE,
        CallLog.Calls.REJECTED_TYPE -> Icons.AutoMirrored.Filled.CallMissed
        else -> Icons.AutoMirrored.Filled.CallReceived
    }
    val relativeTime = DateUtils.getRelativeTimeSpanString(
        entry.dateMillis,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    ).toString()

    ElevatedCard(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                onClick = onOpenDetails,
                onLongClick = { menuExpanded = true },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = when {
                    isBlocked -> MaterialTheme.colorScheme.errorContainer
                    isMissed -> MissedCallRed.copy(alpha = 0.14f)
                    else -> MaterialTheme.colorScheme.primaryContainer
                },
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isBlocked) Icons.Filled.Block else directionIcon,
                        contentDescription = null,
                        tint = when {
                            isBlocked -> MaterialTheme.colorScheme.onErrorContainer
                            isMissed -> MissedCallRed
                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = entry.displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isMissed || isBlocked) MissedCallRed else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isBlocked) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.extraSmall,
                        ) {
                            Text(
                                text = "Blocked",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                val durationLabel = if (entry.durationSeconds > 0) " · ${entry.durationSeconds}s" else ""
                Text(
                    text = "$relativeTime$durationLabel",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(onClick = onPlaceCall) {
                Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = "Call ${entry.displayTitle}",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "More actions for ${entry.displayTitle}",
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Call history details") },
                        leadingIcon = { Icon(Icons.Filled.History, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenDetails()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Send message") },
                        leadingIcon = { Icon(Icons.Outlined.Sms, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenSms()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Copy number") },
                        leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onCopyNumber()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isBlocked) "Unblock number" else "Block number") },
                        leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onToggleBlocked()
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallDetailsBottomSheet(
    entry: CallLogEntry,
    history: List<CallLogEntry>,
    isBlocked: Boolean,
    isFavorite: Boolean,
    simAccounts: List<SimAccountInfo>,
    onDismiss: () -> Unit,
    onPlaceCall: (String?) -> Unit,
    onOpenSms: () -> Unit,
    onCopyNumber: () -> Unit,
    onToggleBlocked: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    var copiedFeedback by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.displayTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = entry.number,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (isFavorite) "Remove favorite" else "Add to favorites",
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Primary Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { onPlaceCall(null) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Call")
                }
                FilledTonalButton(
                    onClick = onOpenSms,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SMS")
                }
            }

            if (simAccounts.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(simAccounts, key = { it.id }) { sim ->
                        AssistChip(
                            onClick = { onPlaceCall(sim.id) },
                            label = { Text("Call via SIM ${sim.slotNumber} (${sim.label})") },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onCopyNumber()
                        copiedFeedback = true
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (copiedFeedback) "Copied" else "Copy")
                }
                OutlinedButton(
                    onClick = onToggleBlocked,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBlocked) "Unblock" else "Block")
                }
            }

            HorizontalDivider()

            Text(
                text = "Call History (${history.size})",
                style = MaterialTheme.typography.titleMedium,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(history, key = { it.id }) { item ->
                    val typeText = when (item.type) {
                        CallLog.Calls.OUTGOING_TYPE -> "Outgoing"
                        CallLog.Calls.MISSED_TYPE -> "Missed"
                        CallLog.Calls.REJECTED_TYPE -> "Rejected"
                        else -> "Incoming"
                    }
                    val formattedTime = DateFormat.format("MMM d, h:mm a", Date(item.dateMillis)).toString()
                    val durationText = if (item.durationSeconds > 0) "${item.durationSeconds}s" else "0s"

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(typeText, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = formattedTime,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = durationText,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun copyToClipboard(context: Context, number: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Phone number", number))
}
