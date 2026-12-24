package com.vladislavvest.pumpky

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.vladislavvest.pumpky.data.Prefs
import com.vladislavvest.pumpky.notify.Notifier
import com.vladislavvest.pumpky.sound.Music
import com.vladislavvest.pumpky.sound.Sfx
import com.vladislavvest.pumpky.update.Updater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class PumpkyApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var prefs: Prefs private set
    lateinit var game: Game private set
    lateinit var music: Music private set
    lateinit var sfx: Sfx private set
    lateinit var own: Own private set
    val updater by lazy { Updater(this, scope) }

    /** Приложение сейчас на экране. */
    var foreground = false
        set(v) { field = v; game.onForeground(v); sfx.syncRain() }

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = Prefs(this)
        L.apply(prefs.lang)
        sfx = Sfx(this)
        music = Music(this)
        own = Own(this)
        Notifier.createChannels(this)
        game = Game(this)
        game.begin()
        own.sync()
    }

    /** «Выход»: приложение закрыто и убрано из недавних, музыка молчит. Запущенные таймеры помнят время сами. */
    fun exit(ctx: Context) {
        game.saveNow()
        music.leave()
        var c: Context? = ctx
        while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
        (c as? android.app.Activity)?.finishAndRemoveTask()
    }

    companion object {
        lateinit var instance: PumpkyApp private set

        const val SUPPORT_URL = "https://boosty.to/vestimo/donate"
        const val FEEDBACK_URL = "https://t.me/vestimo_studio"
        const val CROWBOX_URL = "https://github.com/VladislavVest/Crowbox/releases/latest"
        const val PRIVACY_URL = "https://github.com/VladislavVest/pumpky-android/blob/main/PRIVACY.md"
        const val DESKTOP_URL = "https://github.com/VladislavVest/pumpky/releases/latest"

        fun open(ctx: Context, url: String) {
            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}
