package com.example.sms

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.PhoneApplication
import com.example.R

class SmsDeliverReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val grouped = linkedMapOf<String, StringBuilder>()
        var latestTimestamp = System.currentTimeMillis()
        for (sms in messages) {
            val sender = sms.displayOriginatingAddress ?: sms.originatingAddress.orEmpty()
            val body = sms.displayMessageBody ?: sms.messageBody.orEmpty()
            latestTimestamp = sms.timestampMillis.takeIf { it > 0L } ?: latestTimestamp
            grouped.getOrPut(sender) { StringBuilder() }.append(body)
        }

        val app = context.applicationContext as? PhoneApplication ?: return
        grouped.forEach { (sender, bodyBuilder) ->
            val fullBody = bodyBuilder.toString()
            app.container.smsRepository.insertIncomingSms(
                address = sender,
                body = fullBody,
                timestampMillis = latestTimestamp,
            )
            postSmsNotification(context, app, sender, fullBody)
        }
    }

    private fun postSmsNotification(
        context: Context,
        app: PhoneApplication,
        sender: String,
        body: String,
    ) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val contactName = app.container.contactsRepository.lookupContactName(sender)
        val title = contactName?.takeIf { it.isNotBlank() } ?: sender.ifBlank { "New Message" }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_SMS_ADDRESS, sender)
            putExtra(MainActivity.EXTRA_SMS_DISPLAY_NAME, contactName)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            sender.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, PhoneApplication.CHANNEL_SMS_MESSAGES)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(sender.hashCode(), notification)
    }
}
