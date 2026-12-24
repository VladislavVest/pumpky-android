package com.vladislavvest.pumpky.notify

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.tr

/** Держит музыку леса, пока тыква в работе, а экран погас. Уведомление то же самое, «тыква в работе». */
class MusicService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        instance = this
        starting = false
        show()
        if (!(application as PumpkyApp).music.wantsService) stop()
        return START_NOT_STICKY
    }

    private fun show() {
        val app = application as PumpkyApp
        val n = Notifier.ongoing(this, app.game.state)
            ?: NotificationCompat.Builder(this, "work").setSmallIcon(R.drawable.ic_notify).setContentTitle(tr("Pumpky", "Pumpky")).setSilent(true).build()
        runCatching { ServiceCompat.startForeground(this, Notifier.ONGOING_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) }
    }

    private fun stop() {
        instance = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
        val app = application as PumpkyApp
        Notifier.syncOngoing(app, app.game.state)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        private var instance: MusicService? = null
        private var starting = false
        val running: Boolean get() = instance != null

        fun refresh() { instance?.show() }

        fun sync(app: PumpkyApp) {
            val want = app.music.wantsService
            if (want && instance == null && !starting) {
                starting = true
                runCatching { ContextCompat.startForegroundService(app, Intent(app, MusicService::class.java)) }.onFailure { starting = false }
            } else if (!want) instance?.stop()
        }
    }
}
