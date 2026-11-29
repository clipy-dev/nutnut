package dev.clipy.nutnut.service

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import dev.clipy.nutnut.MainActivity
import dev.clipy.nutnut.NutNutApp
import dev.clipy.nutnut.R
import android.os.Handler
import android.os.Looper

class AgentForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val sessionId = intent?.getStringExtra(EXTRA_SESSION_ID)
        val token = intent?.getIntExtra(EXTRA_GENERATION, -1) ?: -1
        val notification = buildNotification(sessionId)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (error: Exception) {
            android.util.Log.e("NutNut", "startForeground failed", error)
        }
        if (sessionId == null || token < 0) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val job = (application as NutNutApp).container.agent.ensureRunning(sessionId, token)
        if (job == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        job.invokeOnCompletion {
            Handler(Looper.getMainLooper()).post {
                val stillBusy = (application as NutNutApp).container.agent.isBusy()
                if (!stillBusy) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(sessionId: String?): android.app.Notification {
        val open = Intent(this, MainActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (sessionId != null) putExtra(EXTRA_SESSION_ID, sessionId)
        }
        val pending = PendingIntent.getActivity(
            this,
            0,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pending)
            .setColor(0xFF000080.toInt())
            .build()
    }

    companion object {
        const val CHANNEL_ID = "nutnut.agent"
        const val EXTRA_SESSION_ID = "session_id"
        const val EXTRA_GENERATION = "generation"
        private const val NOTIFICATION_ID = 1001
    }
}
