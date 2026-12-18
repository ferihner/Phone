package com.example.telecom

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import androidx.core.app.NotificationCompat
import com.example.PhoneApplication
import com.example.R

class MyInCallService : InCallService() {

    private val trackedCalls = mutableListOf<Call>()
    private val resolvedNames = mutableMapOf<Call, String?>()

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            val app = applicationContext as? PhoneApplication ?: return
            app.container.callSessionStore.syncCalls(trackedCalls) { resolvedNames[it] }
            app.container.callSessionStore.updateCallState(call, resolvedNames[call])
            when (state) {
                Call.STATE_ACTIVE -> {
                    postCallNotification(call, isIncomingRinging = false)
                }
                Call.STATE_DISCONNECTED,
                Call.STATE_DISCONNECTING -> {
                    if (trackedCalls.size <= 1) {
                        app.container.sincorpController.onCallDisconnected()
                        cancelCallNotification()
                    }
                }
            }
        }

        override fun onDetailsChanged(call: Call, details: Call.Details) {
            val app = applicationContext as? PhoneApplication ?: return
            app.container.callSessionStore.updateCallState(call, resolvedNames[call])
        }

        override fun onConferenceableCallsChanged(call: Call, conferenceableCalls: MutableList<Call>) {
            val app = applicationContext as? PhoneApplication ?: return
            app.container.callSessionStore.syncCalls(trackedCalls) { resolvedNames[it] }
        }
    }

    private val actionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val app = applicationContext as? PhoneApplication ?: return
            when (intent.action) {
                ACTION_ANSWER_CALL -> app.container.callSessionStore.answerCall()
                ACTION_DECLINE_CALL -> app.container.callSessionStore.rejectCall()
                ACTION_SINC_CALL -> app.container.callSessionStore.triggerSincorp()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val app = applicationContext as? PhoneApplication
        app?.container?.callSessionStore?.attachService(this)

        val filter = IntentFilter().apply {
            addAction(ACTION_ANSWER_CALL)
            addAction(ACTION_DECLINE_CALL)
            addAction(ACTION_SINC_CALL)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(actionReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(actionReceiver, filter)
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        val app = applicationContext as? PhoneApplication ?: return
        val number = call.details.handle?.schemeSpecificPart.orEmpty()

        // Auto-reject incoming calls from blocked numbers
        if (call.state == Call.STATE_RINGING &&
            app.container.phonePreferencesRepository.isNumberBlocked(number)
        ) {
            call.reject(false, null)
            return
        }

        val resolvedName = app.container.contactsRepository.lookupContactName(number)
        resolvedNames[call] = resolvedName
        if (!trackedCalls.contains(call)) {
            trackedCalls.add(call)
        }

        if (trackedCalls.size == 1) {
            app.container.sincorpController.resetState()
        }
        call.registerCallback(callCallback)
        app.container.callSessionStore.syncCalls(trackedCalls) { resolvedNames[it] }

        val isRinging = call.state == Call.STATE_RINGING
        val notification = buildCallNotification(call, isIncomingRinging = isRinging)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                startForeground(
                    NOTIFICATION_ID_CALL,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL,
                )
            }.onFailure {
                postNotificationOnly(notification)
            }
        } else {
            startForeground(NOTIFICATION_ID_CALL, notification)
        }

        launchCallUi()
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        call.unregisterCallback(callCallback)
        trackedCalls.remove(call)
        resolvedNames.remove(call)

        val app = applicationContext as? PhoneApplication
        app?.container?.callSessionStore?.syncCalls(trackedCalls) { resolvedNames[it] }

        if (trackedCalls.isEmpty()) {
            app?.container?.sincorpController?.onCallDisconnected()
            cancelCallNotification()
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            postCallNotification(trackedCalls.first(), isIncomingRinging = false)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        @Suppress("DEPRECATION")
        super.onCallAudioStateChanged(audioState)
        val app = applicationContext as? PhoneApplication
        app?.container?.callSessionStore?.onCallAudioStateChanged(audioState)
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(actionReceiver) }
        trackedCalls.forEach { it.unregisterCallback(callCallback) }
        trackedCalls.clear()
        resolvedNames.clear()
        val app = applicationContext as? PhoneApplication
        app?.container?.sincorpController?.onCallDisconnected()
        app?.container?.callSessionStore?.attachService(null)
        cancelCallNotification()
        super.onDestroy()
    }

    private fun launchCallUi() {
        val intent = Intent(this, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_NO_USER_ACTION
        }
        runCatching { startActivity(intent) }
    }

    private fun postCallNotification(call: Call, isIncomingRinging: Boolean) {
        val notification = buildCallNotification(call, isIncomingRinging)
        postNotificationOnly(notification)
    }

    private fun postNotificationOnly(notification: Notification) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID_CALL, notification)
    }

    private fun cancelCallNotification() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(NOTIFICATION_ID_CALL)
    }

    private fun buildCallNotification(call: Call, isIncomingRinging: Boolean): Notification {
        val fullScreenIntent = Intent(this, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_NO_USER_ACTION
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            100,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val number = call.details.handle?.schemeSpecificPart.orEmpty()
        val title = resolvedNames[call]?.takeIf { it.isNotBlank() }
            ?: call.details.callerDisplayName?.takeIf { it.isNotBlank() }
            ?: number.ifBlank { getString(R.string.unknown_caller) }

        val channelId = if (isIncomingRinging) {
            PhoneApplication.CHANNEL_INCOMING_CALLS
        } else {
            PhoneApplication.CHANNEL_ONGOING_CALLS
        }

        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(if (isIncomingRinging) "Incoming call · $number" else "Ongoing call · $number")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setAutoCancel(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(fullScreenPendingIntent)

        if (isIncomingRinging) {
            builder.setPriority(NotificationCompat.PRIORITY_MAX)
            builder.setFullScreenIntent(fullScreenPendingIntent, true)

            val answerPending = PendingIntent.getBroadcast(
                this,
                101,
                Intent(ACTION_ANSWER_CALL).setPackage(packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val declinePending = PendingIntent.getBroadcast(
                this,
                102,
                Intent(ACTION_DECLINE_CALL).setPackage(packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val sincorpPending = PendingIntent.getBroadcast(
                this,
                103,
                Intent(ACTION_SINC_CALL).setPackage(packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            builder.addAction(0, getString(R.string.action_accept), answerPending)
            builder.addAction(0, getString(R.string.action_decline), declinePending)
            builder.addAction(0, getString(R.string.action_sincorp), sincorpPending)
        } else {
            builder.setPriority(NotificationCompat.PRIORITY_LOW)
        }

        return builder.build()
    }

    companion object {
        private const val NOTIFICATION_ID_CALL = 4101
        private const val ACTION_ANSWER_CALL = "com.example.telecom.ACTION_ANSWER_CALL"
        private const val ACTION_DECLINE_CALL = "com.example.telecom.ACTION_DECLINE_CALL"
        private const val ACTION_SINC_CALL = "com.example.telecom.ACTION_SINC_CALL"
    }
}
