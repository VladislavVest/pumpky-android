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
    private val pool = SoundPool.Builder().setMaxStreams(16).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val pops = intArrayOf(R.raw.pop1, R.raw.pop2, R.raw.pop3, R.raw.pop4, R.raw.pop5, R.raw.pop6, R.raw.pop7).map { pool.load(app, it, 1) }
    private val winds = intArrayOf(R.raw.wind1, R.raw.wind2).map { pool.load(app, it, 1) }
    private val click = pool.load(app, R.raw.click, 1)
    private val creakId = pool.load(app, R.raw.creak, 1)
    private val stompId = pool.load(app, R.raw.stomp, 1)
    private val cawId = pool.load(app, R.raw.caw, 1)
    private val wingsId = pool.load(app, R.raw.wings, 1)
    private val fireId = pool.load(app, R.raw.fire, 1)
    private val snowId = pool.load(app, R.raw.snow, 1)
    private val pawsId = pool.load(app, R.raw.paws, 1)
    private val grow = pool.load(app, R.raw.grow, 1)
    private val hissId = pool.load(app, R.raw.hiss, 1)
    private val howls = Deck(R.raw.howl1, R.raw.howl2, R.raw.howl3, R.raw.howl4)
    private val croaks = Deck(R.raw.croak1, R.raw.croak2, R.raw.croak3, R.raw.croak4, R.raw.croak5)
    private val laughs = Deck(R.raw.laugh1, R.raw.laugh2, R.raw.laugh3, R.raw.laugh4)
    private val snortId = pool.load(app, R.raw.snort, 1)
    private val bonesId = pool.load(app, R.raw.bones, 1)
    private val squeakId = pool.load(app, R.raw.squeak, 1)
    private val noteId = pool.load(app, R.raw.note, 1)
    private val bellId = pool.load(app, R.raw.bell, 1)
    private val splashes = Deck(R.raw.water1, R.raw.water2)
    private val golden = pool.load(app, R.raw.golden, 1)
    private val owlId = pool.load(app, R.raw.owl, 1)
    private val purr = pool.load(app, R.raw.purr, 1)
    private val thunders = intArrayOf(R.raw.thunder1, R.raw.thunder2, R.raw.thunder3, R.raw.thunder4, R.raw.thunder5, R.raw.thunder6).map { pool.load(app, it, 1) }
    private var lastThunder = -1
    /** Два куска одного дождя разной длины, слева и справа: повтор не заметен. */
    private val rainIds = intArrayOf(R.raw.rain_a, R.raw.rain_b).map { pool.load(app, it, 1) }
    private val rainReady = booleanArrayOf(false, false)
    private val rainStreams = intArrayOf(0, 0)
    private var lastPop = -1
    private var signalPlayer: MediaPlayer? = null
    private var introPlayer: MediaPlayer? = null

    init { pool.setOnLoadCompleteListener { _, id, _ -> val i = rainIds.indexOf(id); if (i >= 0) { rainReady[i] = true; syncRain() } } }

    /** Несколько записей одного звука: подряд одна и та же не звучит. */
    private inner class Deck(vararg res: Int) {
        private val ids = res.map { pool.load(app, it, 1) }
        private var last = -1
        fun next(): Int { last = ids.indices.filter { it != last }.random(); return ids[last] }
    }

    /** Шум дождя. Громкость своя и от силы дождя не зависит. Звучит, только пока приложение на экране. */
    fun syncRain() {
        val p = app.prefs
        val v = if (!app.foreground || p.muted || !p.sfx || p.rain == 0) 0f else (0.9f * p.rainVolume / 100f * p.forestVolume / 100f * p.volume / 100f).coerceIn(0f, 1f)
        rainIds.forEachIndexed { i, id ->
            val l = if (i == 0) v else v * 0.45f; val r = if (i == 0) v * 0.45f else v
            if (v < 0.002f || !rainReady[i]) { if (rainStreams[i] != 0) pool.stop(rainStreams[i]); rainStreams[i] = 0 }
            else if (rainStreams[i] == 0) rainStreams[i] = pool.play(id, l, r, 5, -1, 1f)
            else pool.setVolume(rainStreams[i], l, r)
        }
    }

    private fun play(id: Int, base: Float, rate: Float = 1f, button: Boolean = false) {
        val p = app.prefs
        if (!p.sfx || p.muted) return
        val v = (base * p.volume / 100f * (if (button) p.clickVolume else p.forestVolume) / 100f).coerceIn(0f, 1f)
        if (v > 0.001f) pool.play(id, v, v, 1, 0, rate)
    }

    private var triedAt = 0L
    /** Ползунок двигают: сразу слышно, что получится. */
    fun tryButtons() { val now = android.os.SystemClock.uptimeMillis(); if (now - triedAt > 110) { triedAt = now; click() } }
    fun tryForest() { syncRain(); val now = android.os.SystemClock.uptimeMillis(); if (now - triedAt > 450) { triedAt = now; caw() } }

    fun click() = play(click, 0.32f, 0.95f + (Math.random() * 0.1).toFloat(), button = true)

    /** Открылся раздел или другая поляна. */
    fun open() = play(click, 0.32f, 0.8f + (Math.random() * 0.06).toFloat(), button = true)
    fun grow() = play(grow, 0.5f)
    fun hiss() { play(hissId, 0.5f, 0.95f + (Math.random() * 0.12).toFloat()); vibrate(longArrayOf(0, 45)) }
    fun purr() = play(purr, 0.7f)

    /** Избушка: свет, скрип досок, шаг лапой, кто-то в темноте. */
    fun light() = play(click, 0.18f, 0.68f)
    fun knock() = play(stompId, 0.18f, 1.7f)
    fun creak() = play(creakId, 0.09f, 0.92f + (Math.random() * 0.14).toFloat())
    fun stomp() { play(stompId, 0.6f, 0.9f + (Math.random() * 0.2).toFloat()); vibrate(longArrayOf(0, 35)) }
    fun whisper() = play(winds.random(), 0.35f, 0.7f)

    /** Факелы. */
    fun putOut() = play(fireId, 0.35f, 1.3f)
    fun ignite() = play(fireId, 0.45f, 0.75f)

    /** Вороны: [k] — насколько близко. */
    fun caw(k: Float = 1f) = play(cawId, 0.35f * k, 0.82f + (Math.random() * 0.35).toFloat())
    private var flappedAt = -WINGS_REST
    /** Крылья слышно только на взлёте всей стаи и редко. Одинокий ворон и сова летают бесшумно. */
    fun wings() {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - flappedAt < WINGS_REST) return
        flappedAt = now
        play(wingsId, 0.2f, 0.92f + (Math.random() * 0.12).toFloat())
    }
    /** Вороны закрывают весь экран. */
    fun swarm() { play(wingsId, 0.32f, 0.8f); vibrate(longArrayOf(0, 60, 60, 60, 60, 120)) }

    /** Мельница: порыв ветра, шаги по снегу, кто-то дышит рядом. */
    fun gust(power: Float = 0.6f) = play(winds.random(), 0.2f + 0.42f * power, 0.72f + 0.4f * power + (Math.random() * 0.12).toFloat())
    fun snow(k: Float) = play(snowId, 0.42f * k, 0.88f + (Math.random() * 0.2).toFloat())
    fun breath() { play(winds.random(), 0.6f, 0.5f); vibrate(longArrayOf(0, 40, 130, 60)) }

    /** Пасхалки: волк, лягушка, полночь, болото, кто-то в траве, снежок в стекло. */
    fun howl(k: Float = 1f) = play(howls.next(), 0.7f * k, 0.93f + (Math.random() * 0.14).toFloat())
    fun croak() = play(croaks.next(), 0.55f, 0.92f + (Math.random() * 0.18).toFloat())
    fun laugh(k: Float = 1f) = play(laughs.next(), 0.7f * k, 0.93f + (Math.random() * 0.14).toFloat())
    /** Рассыпалась пеплом. */
    fun ash() { play(fireId, 0.5f, 0.8f); play(winds.random(), 0.3f, 1.2f) }
    fun snort() = play(snortId, 0.75f, 0.92f + (Math.random() * 0.2).toFloat())
    fun bones() = play(bonesId, 0.6f, 0.9f + (Math.random() * 0.2).toFloat())
    fun squeak() = play(squeakId, 0.4f, 0.9f + (Math.random() * 0.2).toFloat())
    /** Каменная ступенька. [semitones] — сколько полутонов от «до» второй октавы, от -12 до 12. */
    fun note(semitones: Int) = play(noteId, 0.55f, Math.pow(2.0, semitones / 12.0).toFloat())
    /** Сова на ветке ухает тише, чем когда зовёт к цели. */
    fun hoot() = play(owlId, 0.32f, 0.95f + (Math.random() * 0.1).toFloat())
    /** Выпало что-то редкое. */
    fun gold() = play(golden, 0.5f)
    fun bell() = play(bellId, 0.65f)
    /** Болото у избушки: две записи по очереди. */
    fun splash() = play(splashes.next(), 0.5f, 0.94f + (Math.random() * 0.12).toFloat())
    /** Кошка приземлилась: глухо и очень тихо, без хруста. */
    fun paws() = play(pawsId, 0.18f, 0.92f + (Math.random() * 0.16).toFloat())
    fun thud() { play(snowId, 0.6f, 0.75f); vibrate(longArrayOf(0, 30)) }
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
        play(thunders[i], ((if (i < 3) 0.7f else 0.4f) + 0.3f * power) * app.prefs.thunderVolume / 100f, 0.82f + Math.random().toFloat() * 0.3f)
    }

    /** Далёкий салют: глухой раскат грома, едва слышно. */
    fun salute() = play(thunders[(0..2).random()], 0.34f * app.prefs.thunderVolume / 100f, 1.15f + (Math.random() * 0.2).toFloat())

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
            Signal.GOAL, Signal.REMIND -> R.raw.owl to 0.8f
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
        val v = 0.7f * p.volume / 100f * p.forestVolume / 100f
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

    private companion object {
        /** Не чаще, чем раз в столько миллисекунд. */
        const val WINGS_REST = 40_000L
    }
}
