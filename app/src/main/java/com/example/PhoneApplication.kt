package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.example.data.repository.CallLogRepository
import com.example.data.repository.ContactsRepository
import com.example.data.repository.PhonePreferencesRepository
import com.example.data.repository.SmsRepository
import com.example.sincorp.AudioWavConverter
import com.example.sincorp.LibsuUplinkAudioInjector
import com.example.sincorp.SincorpController
import com.example.sincorp.SincorpSettingsRepository
import com.example.sincorp.UplinkAudioInjector
import com.example.telecom.CallSessionStore
import com.topjohnwu.superuser.Shell

class AppContainer(application: Application) {
    val contactsRepository = ContactsRepository(application)
    val callLogRepository = CallLogRepository(application)
    val smsRepository = SmsRepository(application, contactsRepository)
    val phonePreferencesRepository = PhonePreferencesRepository(application)
    val sincorpSettingsRepository = SincorpSettingsRepository(application)
    val audioWavConverter = AudioWavConverter(application)
    val uplinkAudioInjector: UplinkAudioInjector = LibsuUplinkAudioInjector()
    val sincorpController = SincorpController(
        context = application,
        settingsRepository = sincorpSettingsRepository,
        injector = uplinkAudioInjector,
    )
    val callSessionStore = CallSessionStore(
        context = application,
        sincorpController = sincorpController,
    )
}

class PhoneApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        configureLibsu()
        createNotificationChannels()
        container = AppContainer(this)
    }

    private fun configureLibsu() {
        Shell.enableVerboseLogging = BuildConfig.DEBUG
        Shell.setDefaultBuilder(
            Shell.Builder.create()
                .setFlags(Shell.FLAG_MOUNT_MASTER)
                .setTimeout(10),
        )
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return

        val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val ringtoneAudioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val incomingChannel = NotificationChannel(
            CHANNEL_INCOMING_CALLS,
            getString(R.string.incoming_call_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Full-screen incoming phone calls"
            setSound(ringtoneUri, ringtoneAudioAttrs)
            enableVibration(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        val ongoingChannel = NotificationChannel(
            CHANNEL_ONGOING_CALLS,
            getString(R.string.ongoing_call_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Active call status and Sincorp uplink indicator"
            setSound(null, null)
        }

        val smsChannel = NotificationChannel(
            CHANNEL_SMS_MESSAGES,
            getString(R.string.sms_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Incoming SMS messages"
            enableVibration(true)
        }

        manager.createNotificationChannels(listOf(incomingChannel, ongoingChannel, smsChannel))
    }

    companion object {
        const val CHANNEL_INCOMING_CALLS = "incoming_calls_channel"
        const val CHANNEL_ONGOING_CALLS = "ongoing_calls_channel"
        const val CHANNEL_SMS_MESSAGES = "sms_messages_channel"
    }
}
