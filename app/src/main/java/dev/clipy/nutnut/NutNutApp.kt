package dev.clipy.nutnut

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import dev.clipy.nutnut.data.db.MessageStatus
import dev.clipy.nutnut.data.db.TranscriptNotes
import dev.clipy.nutnut.service.AgentForegroundService
import kotlinx.coroutines.launch

class NutNutApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base.withTraditionalChinese())
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createChannel()
        container.scope.launch {
            container.db.chat().failDanglingStreams(
                status = MessageStatus.ERROR,
                suffix = TranscriptNotes.INTERRUPTED_SUFFIX,
                streaming = MessageStatus.STREAMING,
            )
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            AgentForegroundService.CHANNEL_ID,
            getString(R.string.notif_channel),
            NotificationManager.IMPORTANCE_LOW,
        )
        channel.setShowBadge(false)
        manager.createNotificationChannel(channel)
    }
}
