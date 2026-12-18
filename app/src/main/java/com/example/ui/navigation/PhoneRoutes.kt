package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object RecentsRoute

@Serializable
object KeypadRoute

@Serializable
object ContactsRoute

@Serializable
object MessagesRoute

@Serializable
data class SmsThreadRoute(
    val threadId: Long,
    val address: String,
    val displayName: String? = null,
)

@Serializable
object SettingsRoute

@Serializable
object SincorpRoute

@Serializable
object RolesSettingsRoute

@Serializable
object SoundsThemeSettingsRoute

@Serializable
object BlockedNumbersRoute

@Serializable
object QuickResponsesRoute
