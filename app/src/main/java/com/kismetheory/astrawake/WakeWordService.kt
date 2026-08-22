package com.kismetheory.astrawake

import ai.picovoice.porcupinemanager.PorcupineManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

class WakeWordService : Service() {
    private lateinit var preferences: AstraPreferences
    private var porcupineManager: PorcupineManager? = null

    override fun onCreate() {
        super.onCreate()
        preferences = AstraPreferences(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopListening()
            stopSelf()
            return START_NOT_STICKY
        }

        ServiceCompat.startForeground(
            this,
            LISTENING_NOTIFICATION_ID,
            listeningNotification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            },
        )
        startListening()
        return START_NOT_STICKY
    }

    private fun startListening() {
        if (porcupineManager != null) return
        if (preferences.accessKey.isBlank() || preferences.modelPath.isBlank()) {
            reportState(false, "Add an AccessKey and .ppn model first")
            stopSelf()
            return
        }

        try {
            porcupineManager = PorcupineManager.Builder()
                .setAccessKey(preferences.accessKey)
                .setKeywordPath(preferences.modelPath)
                .setSensitivity(preferences.sensitivity)
                .build(applicationContext) { _ -> onWakeWordDetected() }
                .also { it.start() }
            preferences.listening = true
            reportState(true, null)
        } catch (exception: Exception) {
            reportState(false, exception.message ?: "Could not start wake-word detection")
            stopListening()
            stopSelf()
        }
    }

    private fun onWakeWordDetected() {
        sendBroadcast(Intent(ACTION_HIT).setPackage(packageName))
        notificationManager().notify(HANDOFF_NOTIFICATION_ID, handoffNotification())

        // Android may block an activity launch when the app is not visible. Try the
        // direct handoff, then keep a notification action as the reliable fallback.
        try {
            startActivity(AssistantLauncher.intent())
        } catch (_: Exception) { /* The notification remains available for a tap. */ }
    }

    private fun stopListening() {
        try {
            porcupineManager?.stop()
        } catch (_: Exception) {
            // The engine may already have released AudioRecord.
        }
        porcupineManager?.delete()
        porcupineManager = null
        preferences.listening = false
        reportState(false, null)
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        stopListening()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun listeningNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_mic)
        .setContentTitle("Astra wake word is active")
        .setContentText("Listening locally for “${preferences.phrase}”")
        .setOngoing(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .addAction(0, "Stop", stopPendingIntent())
        .build()

    private fun handoffNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_mic)
        .setContentTitle("${preferences.phrase} detected")
        .setContentText("Tap to open your default assistant")
        .setAutoCancel(true)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setContentIntent(AssistantLauncher.pendingIntent(this))
        .build()

    private fun stopPendingIntent() = android.app.PendingIntent.getService(
        this,
        1,
        Intent(this, WakeWordService::class.java).setAction(ACTION_STOP),
        android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
    )

    private fun reportState(active: Boolean, error: String?) {
        sendBroadcast(
            Intent(ACTION_STATE)
                .setPackage(packageName)
                .putExtra(EXTRA_ACTIVE, active)
                .putExtra(EXTRA_ERROR, error),
        )
    }

    private fun createNotificationChannel() {
        notificationManager().createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Wake-word listening",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = "Shows when Astra is using the microphone" },
        )
    }

    private fun notificationManager() = getSystemService(NotificationManager::class.java)

    companion object {
        const val ACTION_STATE = "com.kismetheory.astrawake.STATE"
        const val ACTION_HIT = "com.kismetheory.astrawake.HIT"
        const val EXTRA_ACTIVE = "active"
        const val EXTRA_ERROR = "error"
        const val ACTION_STOP = "com.kismetheory.astrawake.STOP"
        private const val CHANNEL_ID = "astra_listening"
        private const val LISTENING_NOTIFICATION_ID = 10
        private const val HANDOFF_NOTIFICATION_ID = 11
    }
}
