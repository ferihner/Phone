package com.example.permissions

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat

data class RoleAndPermissionStatus(
    val isDefaultDialer: Boolean = false,
    val isDefaultSms: Boolean = false,
    val missingRuntimePermissions: List<String> = emptyList(),
) {
    val allRolesGranted: Boolean get() = isDefaultDialer && isDefaultSms
    val allReady: Boolean get() = allRolesGranted && missingRuntimePermissions.isEmpty()
}

object RolePermissionHelper {

    fun requiredRuntimePermissions(): List<String> = buildList {
        add(Manifest.permission.CALL_PHONE)
        add(Manifest.permission.READ_PHONE_STATE)
        add(Manifest.permission.READ_CALL_LOG)
        add(Manifest.permission.WRITE_CALL_LOG)
        add(Manifest.permission.READ_CONTACTS)
        add(Manifest.permission.SEND_SMS)
        add(Manifest.permission.RECEIVE_SMS)
        add(Manifest.permission.READ_SMS)
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun inspectStatus(context: Context): RoleAndPermissionStatus {
        val isDialer = isDefaultDialer(context)
        val isSms = isDefaultSms(context)
        val missing = requiredRuntimePermissions().filter { permission ->
            ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
        }
        return RoleAndPermissionStatus(
            isDefaultDialer = isDialer,
            isDefaultSms = isSms,
            missingRuntimePermissions = missing,
        )
    }

    fun isDefaultDialer(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
        } else {
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecomManager?.defaultDialerPackage == context.packageName
        }
    }

    fun isDefaultSms(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
        } else {
            Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
        }
    }

    fun createRequestDialerRoleIntent(context: Context): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
            } else {
                null
            }
        } else {
            Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
                putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
            }
        }
    }

    fun createRequestSmsRoleIntent(context: Context): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_SMS)) {
                roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS)
            } else {
                null
            }
        } else {
            Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).apply {
                putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.packageName)
            }
        }
    }

    fun createAppSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun readablePermissionLabel(permission: String): String = when (permission) {
        Manifest.permission.CALL_PHONE -> "Make & manage phone calls"
        Manifest.permission.READ_PHONE_STATE -> "Read phone & SIM state"
        Manifest.permission.READ_CALL_LOG -> "Read call history"
        Manifest.permission.WRITE_CALL_LOG -> "Update call history"
        Manifest.permission.READ_CONTACTS -> "Read contacts"
        Manifest.permission.SEND_SMS -> "Send SMS messages"
        Manifest.permission.RECEIVE_SMS -> "Receive SMS messages"
        Manifest.permission.READ_SMS -> "Read SMS conversations"
        Manifest.permission.RECORD_AUDIO -> "Microphone mute & call audio state"
        Manifest.permission.POST_NOTIFICATIONS -> "Incoming call & SMS notifications"
        else -> permission.substringAfterLast('.')
    }
}
