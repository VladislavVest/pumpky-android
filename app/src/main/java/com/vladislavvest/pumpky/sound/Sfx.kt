package com.vladislavvest.pumpky.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.net.Uri
import android.os.VibrationEffect
import android.os.Vibrator
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.Signal

/** Короткие звуки леса, сигналы и вибрация. */
class Sfx(private val app: PumpkyApp) {
    private val pool = SoundPool.Builder().setMaxStreams(8).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val pops = intArrayOf(R.raw.pop1, R.raw.pop2, R.raw.pop3, R.raw.pop4, R.raw.pop5, R.raw.pop6, R.raw.pop7).map { pool.load(app, it, 1) }
    private val winds = intArrayOf(R.raw.wind1, R.raw.wind2).map { pool.load(app, it, 1) }
    private val click = pool.load(app, R.raw.click, 1)
    private val openId = pool.load(app, R.raw.open, 1)
    private val creakId = pool.load(app, R.raw.creak, 1)
    private val stompId = pool.load(app, R.raw.stomp, 1)
    private val cawId = pool.load(app, R.raw.caw, 1)
    private val wingsId = pool.load(app, R.raw.wings, 1)
    private val fireId = pool.load(app, R.raw.fire, 1)
    private val snowId = pool.load(app, R.raw.snow, 1)
    private val grow = pool.load(app, R.raw.grow, 1)
    private val hissId = pool.load(app, R.raw.hiss, 1)
    private val howlId = pool.load(app, R.raw.howl, 1)
    private val croakId = pool.load(app, R.raw.croak, 1)
    private val bellId = pool.load(app, R.raw.bell, 1)
    private val splashId = pool.load(app, R.raw.splash, 1)
    private val golden = pool.load(app, R.raw.golden, 1)
    private val purr = pool.load(app, R.raw.purr, 1)
    private val thunders = intArrayOf(R.raw.thunder1, R.raw.thunder2, R.raw.thunder3, R.raw.thunder4, R.raw.thunder5, R.raw.thunder6).map { pool.load(app, it, 1) }
    private var lastThunder = -1
    private val rainId = pool.load(app, R.raw.rain, 1)
    private var rainReady = false
    private var rainStream = 0
    private var lastPop = -1
    private var signalPlayer: MediaPlayer? = null
    private var introPlayer: MediaPlayer? = null

    init { pool.setOnLoadCompleteListener { _, id, _ -> if (id == rainId) { rainReady = true; syncRain() } } }

    /** Шум дождя: сильнее дождь, громче шум. Звучит, только пока приложение на экране. */
    fun syncRain() {
        val p = app.prefs
        val v = if (!rainReady || !app.foreground || p.muted || !p.sfx || p.rain == 0) 0f
        else ((0.10f + 0.45f * p.rain / 100f) * p.weatherVolume / 100f * p.volume / 100f).coerceIn(0f, 1f)
        if (v < 0.002f) { if (rainStream != 0) pool.stop(rainStream); rainStream = 0 }
        else if (rainStream == 0) rainStream = pool.play(rainId, v, v, 5, -1, 1f)
        else pool.setVolume(rainStream, v, v)
    }

    private fun play(id: Int, base: Float, rate: Float = 1f) {
        val p = app.prefs
        if (!p.sfx || p.muted) return
        val v = (base * p.volume / 100f).coerceIn(0f, 1f)
        if (v > 0.001f) pool.play(id, v, v, 1, 0, rate)
    }

    fun click() = play(click, 0.13f, 0.96f + (Math.random() * 0.08).toFloat())

    /** Открылся раздел или другая поляна. */
    fun open() = play(openId, 0.13f)
    fun grow() = play(grow, 0.5f)
    fun hiss() { play(hissId, 0.5f, 0.95f + (Math.random() * 0.12).toFloat()); vibrate(longArrayOf(0, 45)) }
    fun purr() = play(purr, 0.7f)

    /** Избушка: свет, скрип досок, шаг лапой, кто-то в темноте. */
    fun light() = play(click, 0.16f, 0.7f)
    fun knock() = play(stompId, 0.18f, 1.7f)
    fun creak() = play(creakId, 0.22f, 0.8f + (Math.random() * 0.3).toFloat())
    fun stomp() { play(stompId, 0.6f, 0.9f + (Math.random() * 0.2).toFloat()); vibrate(longArrayOf(0, 35)) }
    fun whisper() = play(winds.random(), 0.35f, 0.7f)

    /** Факелы. */
    fun putOut() = play(fireId, 0.35f, 1.3f)
    fun ignite() = play(fireId, 0.45f, 0.75f)

    /** Вороны: [k] — насколько близко. */
    fun caw(k: Float = 1f) = play(cawId, 0.35f * k, 0.82f + (Math.random() * 0.35).toFloat())
    fun wings() = play(wingsId, 0.5f)
    fun swarm() { play(wingsId, 0.9f, 0.8f); play(wingsId, 0.8f, 1.2f); vibrate(longArrayOf(0, 60, 60, 60, 60, 120)) }

    /** Мельница: порыв ветра, шаги по снегу, кто-то дышит рядом. */
    fun gust() = play(winds.random(), 0.45f, 0.9f)
    fun snow(k: Float) = play(snowId, 0.6f * k, 0.88f + (Math.random() * 0.2).toFloat())
    fun breath() { play(winds.random(), 0.6f, 0.5f); vibrate(longArrayOf(0, 40, 130, 60)) }

    /** Пасхалки: волк, лягушка, полночь, болото, кто-то в траве, снежок в стекло. */
    fun howl() = play(howlId, 0.75f, 0.95f + (Math.random() * 0.1).toFloat())
    fun croak() = play(croakId, 0.6f, 0.9f + (Math.random() * 0.25).toFloat())
    fun bell() = play(bellId, 0.65f)
    fun splash() = play(splashId, 0.55f, 0.85f + (Math.random() * 0.3).toFloat())
    fun rustle() = play(snowId, 0.4f, 1.5f + (Math.random() * 0.3).toFloat())
    fun thud() { play(snowId, 0.8f, 0.75f); vibrate(longArrayOf(0, 30)) }
    fun boo() { play(stompId, 0.7f, 1.2f); play(winds.random(), 0.5f, 1.3f); vibrate(longArrayOf(0, 40, 50, 40, 50, 40)) }
    fun portal() { play(winds.random(), 0.7f, 0.5f); play(golden, 0.35f, 0.6f) }

    /** Взяли карточку в руку или донесли до корзины. */
    fun lift() { click(); vibrate(longArrayOf(0, 18)) }

    fun pop(isGolden: Boolean) {
        var i = pops.indices.random()
        if (i == lastPop) i = (i + 1) % pops.size
        lastPop = i
        play(pops[i], 0.8f)
        if (isGolden) play(golden, 0.5f)
        vibrate(if (isGolden) longArrayOf(0, 30, 70, 60) else longArrayOf(0, 28))
    }

    fun firefly() {
        play(winds.random(), 0.25f)
        play(grow, 0.18f)
    }

    /** Гром: шесть записей, каждый раз чуть другая высота. [power] 0..1 — чем ярче молния, тем громче. */
    fun thunder(power: Float) {
        var i = thunders.indices.random()
        if (i == lastThunder) i = (i + 1) % thunders.size
        lastThunder = i
        // первые три записи тихие, далёкие
        play(thunders[i], ((if (i < 3) 0.7f else 0.4f) + 0.3f * power) * app.prefs.weatherVolume / 100f, 0.82f + Math.random().toFloat() * 0.3f)
    }

    fun ghost() {
        play(winds.random(), 0.7f, 0.6f)
        play(winds.random(), 0.4f, 0.8f)
    }

    private fun vibrate(pattern: LongArray) {
        if (!app.prefs.vibro) return
        @Suppress("DEPRECATION") val v = app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (v.hasVibrator()) runCatching { v.vibrate(VibrationEffect.createWaveform(pattern, -1)) }
    }

    /** Сова, будильник, помидоро: приложение на экране, поэтому играем сами, без уведомления. */
    fun signal(sig: Signal) {
        val p = app.prefs
        vibrate(longArrayOf(0, 200, 120, 200))
        if (p.muted && !p.signalsIgnoreMute) return
        stopSignal()
        val (res, vol) = when (sig) {
            Signal.GOAL -> R.raw.owl to 0.8f
            Signal.ALARM -> R.raw.alarm to 0.85f
            else -> R.raw.chime to 0.6f
        }
        runCatching {
            signalPlayer = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                setDataSource(app, Uri.parse("android.resource://${app.packageName}/$res"))
                setVolume(vol, vol)
                setOnCompletionListener { stopSignal() }
                prepare()
                start()
            }
        }
    }

    /** Звук заставки. */
    fun intro() {
        val p = app.prefs
        val v = 0.7f * p.volume / 100f
        if (!p.sfx || p.muted || v <= 0f) return
        stopIntro()
        introPlayer = runCatching { MediaPlayer.create(app, R.raw.intro) }.getOrNull()?.apply { setVolume(v, v); start() }
    }

    fun stopIntro() {
        introPlayer?.let { runCatching { it.release() } }
        introPlayer = null
    }

    fun stopSignal() {
        signalPlayer?.let { runCatching { it.release() } }
        signalPlayer = null
    }
}
