package com.vladislavvest.pumpky.notify

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.vladislavvest.pumpky.MainActivity
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.GameState
import com.vladislavvest.pumpky.data.Signal
import com.vladislavvest.pumpky.tr
import java.text.DateFormat
import java.util.Date

/** Уведомления: тихая строка «тыква в работе» и сигналы цели, таймера и перерыва точно в срок. */
object Notifier {
    const val ONGOING_ID = 1
    private const val SIGNAL_ID = 10
    private const val CH_WORK = "work"
    private const val CH_GOAL = "goal"
    private const val CH_ALARM = "alarm"
    private const val CH_BREAK = "break"
    private const val CH_SILENT = "silent"

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        fun ch(id: String, name: String, importance: Int, sound: Int?) = NotificationChannel(id, name, importance).apply {
            if (sound == null) setSound(null, null)
            else {
                setSound(
                    Uri.parse("android.resource://${ctx.packageName}/$sound"),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                enableVibration(true)
            }
        }
        nm.createNotificationChannels(
            listOf(
                ch(CH_WORK, tr("Тыква в работе", "Pumpkin at work"), NotificationManager.IMPORTANCE_LOW, null),
                ch(CH_GOAL, tr("Цель достигнута", "Goal reached"), NotificationManager.IMPORTANCE_HIGH, R.raw.owl),
                ch(CH_ALARM, tr("Таймер", "Timer"), NotificationManager.IMPORTANCE_HIGH, R.raw.alarm),
                ch(CH_BREAK, tr("Помидоро", "Pomodoro"), NotificationManager.IMPORTANCE_HIGH, R.raw.chime),
                ch(CH_SILENT, tr("Сигналы без звука", "Silent signals"), NotificationManager.IMPORTANCE_DEFAULT, null),
            )
        )
    }

    fun allowed(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openApp(ctx: Context) = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(ctx: Context, name: String, code: Int) = PendingIntent.getBroadcast(
        ctx, code, Intent(ctx, SignalReceiver::class.java).setAction(name), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Заводим ближайший сигнал: он сработает, даже если телефон спит или выгрузил приложение. */
    fun schedule(ctx: Context, next: Pair<Long, Signal>?) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = action(ctx, SignalReceiver.TICK, 1)
        am.cancel(pi)
        val (at, sig) = next?.takeIf { it.second != Signal.HOUR } ?: return
        runCatching {
            val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
            when {
                !exact -> am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
                sig == Signal.ALARM -> am.setAlarmClock(
                    AlarmManager.AlarmClockInfo(at - SystemClock.elapsedRealtime() + System.currentTimeMillis(), openApp(ctx)), pi,
                )
                else -> am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
            }
        }
    }

    /** Строка в шторке: какая тыква в работе и сколько уже. Время идёт само. */
    fun ongoing(ctx: Context, s: GameState): Notification? {
        val game = (ctx.applicationContext as PumpkyApp).game
        val now = SystemClock.elapsedRealtime()
        val wall = System.currentTimeMillis()
        val b = NotificationCompat.Builder(ctx, CH_WORK)
            .setSmallIcon(R.drawable.ic_notify).setColor(0xFFFF9F43.toInt())
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true).setShowWhen(true).setUsesChronometer(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp(ctx))
        s.breakUntil?.let { until ->
            return b.setContentTitle(tr("☕ Перерыв", "☕ Break")).setContentText(tr("Тыквы подождут", "Pumpkins can wait"))
                .setWhen(wall + until - now).setChronometerCountDown(true)
                .addAction(0, tr("Пропустить", "Skip"), action(ctx, SignalReceiver.RESUME, 3)).build()
        }
        val run = s.pumpkins.filter { it.running }
        val main = run.maxByOrNull { it.runSince ?: 0 } ?: return null
        val more = if (run.size > 1) tr(" и ещё ${run.size - 1}", " and ${run.size - 1} more") else ""
        val goal = s.goalSince?.takeIf { s.goalMin > 0 }?.let {
            val end = wall - now + it + s.goalMin * 60_000L - s.goalBaseMs
            tr("Цель ${s.goalMin} мин, до ", "Goal ${s.goalMin} min, until ") + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(end))
        }
        return b.setContentTitle("🎃 " + game.titleOf(s, main) + more).setContentText(goal ?: tr("Тыква в работе", "Pumpkin at work"))
            .setWhen(wall - main.ms(now))
            .addAction(0, tr("Пауза", "Pause"), action(ctx, SignalReceiver.PAUSE, 2)).build()
    }

    fun syncOngoing(ctx: Context, s: GameState) {
        if (MusicService.running) { MusicService.refresh(); return }
        val nm = NotificationManagerCompat.from(ctx)
        val n = ongoing(ctx, s)
        if (n == null) nm.cancel(ONGOING_ID)
        else if (allowed(ctx)) runCatching { nm.notify(ONGOING_ID, n) }
    }

    fun signal(ctx: Context, sig: Signal, s: GameState) {
        if (!allowed(ctx)) return
        val prefs = (ctx.applicationContext as PumpkyApp).prefs
        val silent = prefs.muted && !prefs.signalsIgnoreMute
        val (channel, title, text) = when (sig) {
            Signal.GOAL -> Triple(CH_GOAL, tr("🦉 Цель достигнута!", "🦉 Goal reached!"), tr("Сова подала знак: ${s.goalReached} мин позади.", "The owl calls: ${s.goalReached} min done."))
            Signal.ALARM -> Triple(CH_ALARM, tr("⏱️ Таймер закончился", "⏱️ Time is up"), tr("Нажми, чтобы вернуться в лес", "Tap to return to the forest"))
            Signal.BREAK_START -> Triple(CH_BREAK, tr("🍅 Помидор готов!", "🍅 Pomodoro done!"), tr("Время перерыва: ${prefs.pomoBreak} мин.", "Time for a break: ${prefs.pomoBreak} min."))
            else -> Triple(CH_BREAK, tr("☕ Перерыв окончен", "☕ Break is over"), tr("Возвращаемся к тыквам?", "Back to the pumpkins?"))
        }
        val b = NotificationCompat.Builder(ctx, if (silent) CH_SILENT else channel)
            .setSmallIcon(R.drawable.ic_notify).setColor(0xFFFF9F43.toInt())
            .setContentTitle(title).setContentText(text).setAutoCancel(true).setContentIntent(openApp(ctx))
            .setPriority(NotificationCompat.PRIORITY_HIGH).setCategory(NotificationCompat.CATEGORY_ALARM)
        if (sig == Signal.BREAK_END && s.resumeIds.isNotEmpty()) b.addAction(0, tr("Продолжить", "Continue"), action(ctx, SignalReceiver.RESUME, 3))
        val n = b.build()
        // будильник звонит, пока не посмотришь (но не дольше минуты)
        if (sig == Signal.ALARM && !silent) { n.flags = n.flags or Notification.FLAG_INSISTENT }
        runCatching { NotificationManagerCompat.from(ctx).notify(SIGNAL_ID + sig.ordinal, n) }
        if (sig == Signal.ALARM && !silent) quietLater(ctx)
    }

    /** Через минуту будильник замолкает, а само уведомление остаётся. */
    private fun quietLater(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        runCatching { am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + 60_000, action(ctx, SignalReceiver.QUIET, 4)) }
    }

    fun quietAlarm(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.activeNotifications.none { it.id == SIGNAL_ID + Signal.ALARM.ordinal }) return
        runCatching {
            NotificationManagerCompat.from(ctx).notify(
                SIGNAL_ID + Signal.ALARM.ordinal,
                NotificationCompat.Builder(ctx, CH_SILENT).setSmallIcon(R.drawable.ic_notify).setColor(0xFFFF9F43.toInt())
                    .setContentTitle(tr("⏱️ Таймер закончился", "⏱️ Time is up")).setAutoCancel(true).setContentIntent(openApp(ctx)).build(),
            )
        }
    }

    fun clearSignals(ctx: Context) {
        val nm = NotificationManagerCompat.from(ctx)
        Signal.entries.forEach { nm.cancel(SIGNAL_ID + it.ordinal) }
    }
}

class SignalReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val app = ctx.applicationContext as PumpkyApp
        when (intent.action) {
            TICK -> { app.game.tick(); app.game.changed() }
            PAUSE -> app.game.pauseAll()
            RESUME -> { app.game.resumeAfterBreak(); Notifier.clearSignals(ctx) }
            QUIET -> Notifier.quietAlarm(ctx)
        }
    }

    companion object {
        const val TICK = "com.vladislavvest.pumpky.TICK"
        const val PAUSE = "com.vladislavvest.pumpky.PAUSE"
        const val RESUME = "com.vladislavvest.pumpky.RESUME"
        const val QUIET = "com.vladislavvest.pumpky.QUIET"
    }
}
