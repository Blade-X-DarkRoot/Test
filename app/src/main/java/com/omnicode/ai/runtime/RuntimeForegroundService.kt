package com.omnicode.ai.runtime

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.content.pm.ServiceInfo
import androidx.core.app.ServiceCompat
import androidx.core.app.NotificationCompat
import com.omnicode.ai.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RuntimeForegroundService : Service() {
    companion object {
        const val ACTION_START = "com.omnicode.ai.runtime.START"
        const val ACTION_STOP = "com.omnicode.ai.runtime.STOP"
        private const val CHANNEL_ID = "omnicode_runtime"
        private const val NOTIFICATION_ID = 4102

        fun start(context: Context) {
            val intent = Intent(context, RuntimeForegroundService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
            else context.startService(intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, RuntimeForegroundService::class.java).setAction(ACTION_STOP))
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var runtime: LinuxRuntimeManager
    @Volatile private var bootTaskActive = false

    override fun onCreate() {
        super.onCreate()
        runtime = RuntimeManagerProvider.get(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action ?: ACTION_START) {
            ACTION_STOP -> {
                serviceScope.launch {
                    runtime.stopOpenCodeServer()
                    runtime.stopOmniRoute()
                    withContext(Dispatchers.Main) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf(startId)
                    }
                }
            }
            ACTION_START -> {
                startAsForeground()
                if (!bootTaskActive) {
                    bootTaskActive = true
                    serviceScope.launch {
                        try {
                            updateNotification("Preparing Ubuntu and bundled AI tools…")
                            val ready = runtime.installFullLinuxStack()
                            if (!ready) {
                                updateNotification("Runtime setup failed — open OmniCode AI logs")
                                bootTaskActive = false
                                return@launch
                            }
                            updateNotification("Starting OmniRoute gateway…")
                            runtime.startOmniRoute()
                            updateNotification("Starting OpenCode…")
                            runtime.startOpenCodeServer()
                            updateNotification("OmniRoute + OpenCode runtime is active")
                        } catch (e: Exception) {
                            updateNotification("Runtime error: ${e.message ?: "unknown"}")
                            runtime.appendServiceLog("[Foreground Service Error] ${e.message}")
                        } finally {
                            bootTaskActive = false
                        }
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun startAsForeground() {
        val notification = buildNotification("Starting OmniCode runtime…")
        if (Build.VERSION.SDK_INT >= 34) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, 0)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "OmniCode AI Runtime", NotificationManager.IMPORTANCE_LOW)
            channel.description = "Keeps the local Ubuntu, OmniRoute and OpenCode runtime active while OmniCode AI is in the background."
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(message: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            this, 1, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getService(
            this, 2, Intent(this, RuntimeForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("OmniCode AI Runtime")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stopPending)
            .build()
    }

    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(message))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        // Do not stop child servers just because UI/activity is closed.
        super.onDestroy()
    }
}
