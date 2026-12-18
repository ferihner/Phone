package com.example.sms

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.telephony.TelephonyManager
import android.util.Log
import com.example.PhoneApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class RespondViaMessageService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == TelephonyManager.ACTION_RESPOND_VIA_MESSAGE) {
            val recipient = intent.data?.schemeSpecificPart
                ?.substringBefore('?')
                ?.trim()
                .orEmpty()
            val message = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()

            if (recipient.isNotBlank() && message.isNotBlank()) {
                val app = applicationContext as? PhoneApplication
                serviceScope.launch {
                    app?.container?.smsRepository?.sendSms(recipient, message)?.onFailure { err ->
                        Log.e("RespondViaMessage", "Failed quick reply to $recipient", err)
                    }
                    stopSelf(startId)
                }
            } else {
                stopSelf(startId)
            }
        } else {
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
