package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ContactEntry
import com.example.data.repository.PhonePreferencesRepository
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun ContactsScreen(
    contacts: List<ContactEntry>,
    favorites: List<ContactEntry>,
    searchQuery: String,
    favoriteNumbers: Set<String>,
    blockedNumbers: Set<String>,
    speedDialMap: Map<Int, String>,
    hasContactsPermission: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onPlaceCall: (String) -> Unit,
    onOpenSms: (String, String?) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleBlocked: (String) -> Unit,
    onAssignSpeedDial: (Int, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val favoriteKeys = remember(favoriteNumbers) {
        favoriteNumbers.map { PhonePreferencesRepository.normalizePhoneKey(it) }.toSet()
    }
    val blockedKeys = remember(blockedNumbers) {
        blockedNumbers.map { PhonePreferencesRepository.normalizePhoneKey(it) }.toSet()
    }
    var speedDialTarget by remember { mutableStateOf<ContactEntry?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search contacts or numbers") },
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
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("contacts_search_input"),
        )

        if (favorites.isNotEmpty() && searchQuery.isBlank()) {
            Text(
                text = "Favorites",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(favorites, key = { "fav_${it.id}" }) { contact ->
                    FavoriteChipCard(
                        contact = contact,
                        onClick = { onPlaceCall(contact.primaryPhone) },
                    )
                }
            }
        }

        if (contacts.isEmpty()) {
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
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(72.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Contacts,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                    Text(
                        text = if (hasContactsPermission) "No matching contacts" else "Contacts permission required",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = if (hasContactsPermission) {
                            "Try another name or phone number."
                        } else {
                            "Grant Contacts permission above to browse and call your contacts."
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
                items(contacts, key = { it.id }) { contact ->
                    val key = PhonePreferencesRepository.normalizePhoneKey(contact.primaryPhone)
                    val isFav = contact.isStarred || key in favoriteKeys
                    val isBlocked = key in blockedKeys
                    val assignedDigit = speedDialMap.entries.firstOrNull {
                        PhonePreferencesRepository.normalizePhoneKey(it.value) == key
                    }?.key

                    ContactItemCard(
                        contact = contact,
                        isFavorite = isFav,
                        isBlocked = isBlocked,
                        speedDialDigit = assignedDigit,
                        onPlaceCall = { onPlaceCall(contact.primaryPhone) },
                        onOpenSms = { onOpenSms(contact.primaryPhone, contact.displayName) },
                        onToggleFavorite = { onToggleFavorite(contact.primaryPhone) },
                        onToggleBlocked = { onToggleBlocked(contact.primaryPhone) },
                        onOpenSpeedDialPicker = { speedDialTarget = contact },
                    )
                }
            }
        }
    }

    val target = speedDialTarget
    if (target != null) {
        SpeedDialPickerDialog(
            contact = target,
            speedDialMap = speedDialMap,
            onDismiss = { speedDialTarget = null },
            onSelectDigit = { digit ->
                onAssignSpeedDial(digit, target.primaryPhone)
                speedDialTarget = null
            },
            onClearDigit = { digit ->
                onAssignSpeedDial(digit, null)
                speedDialTarget = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FavoriteChipCard(
    contact: ContactEntry,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .width(76.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(54.dp)
                .clip(MaterialShapes.Cookie9Sided.toShape())
                .background(MaterialTheme.colorScheme.secondaryContainer),
        ) {
            Text(
                text = contact.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "#",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Text(
            text = contact.displayName,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ContactItemCard(
    contact: ContactEntry,
    isFavorite: Boolean,
    isBlocked: Boolean,
    speedDialDigit: Int?,
    onPlaceCall: () -> Unit,
    onOpenSms: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleBlocked: () -> Unit,
    onOpenSpeedDialPicker: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    ElevatedCard(
        onClick = onPlaceCall,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialShapes.Cookie9Sided.toShape())
                    .background(
                        if (isBlocked) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.primaryContainer,
                    ),
            ) {
                Text(
                    text = contact.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "#",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (isBlocked) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = contact.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (speedDialDigit != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.extraSmall,
                        ) {
                            Text(
                                text = "#$speedDialDigit",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = contact.primaryPhone,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(onClick = onOpenSms) {
                Icon(
                    imageVector = Icons.Outlined.Sms,
                    contentDescription = "Message ${contact.displayName}",
                )
            }
            IconButton(onClick = onPlaceCall) {
                Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = "Call ${contact.displayName}",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(if (isFavorite) "Unpin favorite" else "Pin to favorites") },
                        leadingIcon = {
                            Icon(
                                if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleFavorite()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Assign speed dial (2–9)") },
                        leadingIcon = { Icon(Icons.Filled.Speed, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenSpeedDialPicker()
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

@Composable
private fun SpeedDialPickerDialog(
    contact: ContactEntry,
    speedDialMap: Map<Int, String>,
    onDismiss: () -> Unit,
    onSelectDigit: (Int) -> Unit,
    onClearDigit: (Int) -> Unit,
) {
    val key = PhonePreferencesRepository.normalizePhoneKey(contact.primaryPhone)
    val currentDigit = speedDialMap.entries.firstOrNull {
        PhonePreferencesRepository.normalizePhoneKey(it.value) == key
    }?.key

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Speed Dial · ${contact.displayName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Long-press a key (2–9) on the Keypad to call immediately.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (2..5).forEach { digit ->
                        val assigned = speedDialMap[digit]
                        Surface(
                            onClick = { onSelectDigit(digit) },
                            color = if (currentDigit == digit) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 10.dp),
                            ) {
                                Text("$digit", style = MaterialTheme.typography.titleMedium)
                                if (assigned != null) {
                                    Text("Used", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (6..9).forEach { digit ->
                        val assigned = speedDialMap[digit]
                        Surface(
                            onClick = { onSelectDigit(digit) },
                            color = if (currentDigit == digit) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 10.dp),
                            ) {
                                Text("$digit", style = MaterialTheme.typography.titleMedium)
                                if (assigned != null) {
                                    Text("Used", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
        dismissButton = {
            if (currentDigit != null) {
                TextButton(onClick = { onClearDigit(currentDigit) }) {
                    Text("Remove #$currentDigit")
                }
            }
        },
    )
}
