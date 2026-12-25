package com.vladislavvest.pumpky.notify

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.vladislavvest.pumpky.MainActivity
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.GameState
import com.vladislavvest.pumpky.data.Signal
import com.vladislavvest.pumpky.goalSpan
import com.vladislavvest.pumpky.hours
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
    private const val CH_REMIND = "remind"
    private const val REMIND_ID = 30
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
                ch(CH_REMIND, tr("Напоминания о делах", "Task reminders"), NotificationManager.IMPORTANCE_HIGH, R.raw.owl),
                ch(CH_SILENT, tr("Сигналы без звука", "Silent signals"), NotificationManager.IMPORTANCE_DEFAULT, null),
            )
        )
    }

    fun allowed(ctx: Context): Boolean =
        NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    /** Настройки уведомлений Pumpky на телефоне. */
    fun openSettings(ctx: Context) {
        runCatching { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private fun openApp(ctx: Context) = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(ctx: Context, name: String, code: Int, glade: Int = 0) = PendingIntent.getBroadcast(
        ctx, code + glade * 10, Intent(ctx, SignalReceiver::class.java).setAction(name).putExtra(SignalReceiver.GLADE, glade), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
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
    fun ongoing(ctx: Context): Notification? {
        val game = (ctx.applicationContext as PumpkyApp).game
        val all = game.world.glades.map { game.world.view(it.id) }
        val many = all.size > 1
        // главная — та, что запустили последней, на какой бы поляне она ни росла
        val s = all.filter { it.anyRunning }.maxByOrNull { g -> g.pumpkins.maxOf { it.runSince ?: 0 } } ?: all.firstOrNull { it.breakUntil != null } ?: return null
        val now = SystemClock.elapsedRealtime()
        val wall = System.currentTimeMillis()
        val b = NotificationCompat.Builder(ctx, CH_WORK)
            .setSmallIcon(R.drawable.ic_notify).setColor(0xFFFF9F43.toInt())
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true).setShowWhen(true).setUsesChronometer(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp(ctx))
        s.breakUntil?.takeIf { !s.anyRunning }?.let { until ->
            return b.setContentTitle(tr("☕ Перерыв", "☕ Break")).setContentText((if (many) game.gladeName(s) + " · " else "") + tr("Тыквы подождут", "Pumpkins can wait"))
                .setWhen(wall + until - now).setChronometerCountDown(true)
                .addAction(0, tr("Пропустить", "Skip"), action(ctx, SignalReceiver.RESUME, 3, s.id)).build()
        }
        val main = s.pumpkins.filter { it.running }.maxByOrNull { it.runSince ?: 0 } ?: return null
        val others = all.sumOf { g -> g.pumpkins.count { it.running } } - 1
        val more = if (others > 0) tr(" и ещё $others", " and $others more") else ""
        val goal = s.goalSince?.takeIf { s.goalMin > 0 }?.let {
            if (s.goalByWork) return@let tr("Цель: ", "Goal: ") + hours((s.goalMs(now) / 60_000).toInt()) + " / " + goalSpan(s.goalMin, true)
            val end = wall - now + it + s.goalMin * 60_000L - s.goalBaseMs
            tr("Цель ${s.goalMin} мин, до ", "Goal ${s.goalMin} min, until ") + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(end))
        }
        return b.setContentTitle("🎃 " + game.titleOf(s, main) + more).setContentText((if (many) game.gladeName(s) + " · " else "") + (goal ?: tr("Тыква в работе", "Pumpkin at work")))
            .setWhen(wall - main.ms(now))
            .addAction(0, tr("Пауза", "Pause"), action(ctx, SignalReceiver.PAUSE, 2)).build()
    }

    fun syncOngoing(ctx: Context) {
        if (MusicService.running) { MusicService.refresh(); return }
        val nm = NotificationManagerCompat.from(ctx)
        val n = ongoing(ctx)
        if (n == null) nm.cancel(ONGOING_ID)
        else if (allowed(ctx)) runCatching { nm.notify(ONGOING_ID, n) }
    }

    fun signal(ctx: Context, sig: Signal, s: GameState) {
        if (!allowed(ctx)) return
        val app = ctx.applicationContext as PumpkyApp
        val prefs = app.prefs
        val where = if (app.game.world.glades.size > 1 && sig != Signal.ALARM) app.game.gladeName(s) + ". " else ""
        val silent = prefs.muted && !prefs.signalsIgnoreMute
        val (channel, title, text) = when (sig) {
            Signal.GOAL -> Triple(CH_GOAL, tr("🦉 Цель достигнута!", "🦉 Goal reached!"), tr("Сова подала знак: ${goalSpan(s.goalReached, s.goalByWork)} позади.", "The owl calls: ${goalSpan(s.goalReached, s.goalByWork)} done."))
            Signal.ALARM -> Triple(CH_ALARM, tr("⏱️ Таймер закончился", "⏱️ Time is up"), tr("Нажми, чтобы вернуться в лес", "Tap to return to the forest"))
            Signal.BREAK_START -> Triple(CH_BREAK, tr("🍅 Помидор готов!", "🍅 Pomodoro done!"), tr("Время перерыва: ${prefs.pomoBreak} мин.", "Time for a break: ${prefs.pomoBreak} min."))
            else -> Triple(CH_BREAK, tr("☕ Перерыв окончен", "☕ Break is over"), tr("Возвращаемся к тыквам?", "Back to the pumpkins?"))
        }
        val b = NotificationCompat.Builder(ctx, if (silent) CH_SILENT else channel)
            .setSmallIcon(R.drawable.ic_notify).setColor(0xFFFF9F43.toInt())
            .setContentTitle(title).setContentText(where + text).setAutoCancel(true).setContentIntent(openApp(ctx))
            .setPriority(NotificationCompat.PRIORITY_HIGH).setCategory(NotificationCompat.CATEGORY_ALARM)
        if (sig == Signal.BREAK_END && s.resumeIds.isNotEmpty()) b.addAction(0, tr("Продолжить", "Continue"), action(ctx, SignalReceiver.RESUME, 3, s.id))
        val n = b.build()
        // будильник звонит, пока не посмотришь (но не дольше минуты)
        if (sig == Signal.ALARM && !silent) { n.flags = n.flags or Notification.FLAG_INSISTENT }
        runCatching { NotificationManagerCompat.from(ctx).notify(if (sig == Signal.ALARM) null else "glade${s.id}", SIGNAL_ID + sig.ordinal, n) }
        if (sig == Signal.ALARM && !silent) quietLater(ctx)
    }

    /** Сова напоминает о деле [p]. */
    fun remind(ctx: Context, glade: Int, p: com.vladislavvest.pumpky.data.Pumpkin) {
        if (!allowed(ctx)) return
        val app = ctx.applicationContext as PumpkyApp
        val g = app.game.world.view(glade)
        val silent = app.prefs.muted && !app.prefs.signalsIgnoreMute
        val key = glade * 1000 + p.id
        val later = PendingIntent.getBroadcast(
            ctx, 100_000 + key, Intent(ctx, SignalReceiver::class.java).setAction(SignalReceiver.LATER).putExtra(SignalReceiver.GLADE, glade).putExtra(SignalReceiver.PUMPKIN, p.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, if (silent) CH_SILENT else CH_REMIND)
            .setSmallIcon(R.drawable.ic_notify).setColor(0xFFFF9F43.toInt())
            .setContentTitle("🦉 " + app.game.titleOf(g, p)).setContentText((if (app.game.world.glades.size > 1) app.game.gladeName(g) + ". " else "") + tr("Пора. Сова напомнила, как и просили", "It's time. The owl reminds you, as asked"))
            .setAutoCancel(true).setContentIntent(openApp(ctx)).setPriority(NotificationCompat.PRIORITY_HIGH).setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(0, tr("Через 10 минут", "In 10 minutes"), later).build()
        runCatching { NotificationManagerCompat.from(ctx).notify("remind$key", REMIND_ID, n) }
    }

    fun clearRemind(ctx: Context, glade: Int, id: Int) = NotificationManagerCompat.from(ctx).cancel("remind${glade * 1000 + id}", REMIND_ID)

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
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.activeNotifications.filter { it.id >= SIGNAL_ID }.forEach { nm.cancel(it.tag, it.id) }
    }
}

class SignalReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val app = ctx.applicationContext as PumpkyApp
        when (intent.action) {
            TICK -> { app.game.tick(); app.game.changed() }
            PAUSE -> app.game.pauseEverywhere()
            RESUME -> { app.game.resumeAfterBreak(intent.getIntExtra(GLADE, 0).takeIf { app.game.world.has(it) } ?: app.game.world.current); Notifier.clearSignals(ctx) }
            LATER -> { val g = intent.getIntExtra(GLADE, 0); val id = intent.getIntExtra(PUMPKIN, 0); app.game.answer(g, id, later = 10); Notifier.clearRemind(ctx, g, id) }
            QUIET -> Notifier.quietAlarm(ctx)
            // телефон включили, перевели часы или обновили приложение: таймер надо завести заново
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED -> { app.game.tick(); app.game.changed() }
        }
    }

    companion object {
        const val GLADE = "glade"
        const val PUMPKIN = "pumpkin"
        const val LATER = "com.vladislavvest.pumpky.LATER"
        const val TICK = "com.vladislavvest.pumpky.TICK"
        const val PAUSE = "com.vladislavvest.pumpky.PAUSE"
        const val RESUME = "com.vladislavvest.pumpky.RESUME"
        const val QUIET = "com.vladislavvest.pumpky.QUIET"
    }
}
