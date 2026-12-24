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
    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val pops = intArrayOf(R.raw.pop1, R.raw.pop2, R.raw.pop3, R.raw.pop4, R.raw.pop5, R.raw.pop6, R.raw.pop7).map { pool.load(app, it, 1) }
    private val winds = intArrayOf(R.raw.wind1, R.raw.wind2).map { pool.load(app, it, 1) }
    private val click = pool.load(app, R.raw.click, 1)
    private val grow = pool.load(app, R.raw.grow, 1)
    private val golden = pool.load(app, R.raw.golden, 1)
    private val purr = pool.load(app, R.raw.purr, 1)
    private var lastPop = -1
    private var signalPlayer: MediaPlayer? = null

    private fun play(id: Int, base: Float, rate: Float = 1f) {
        val p = app.prefs
        if (!p.sfx || p.muted) return
        val v = (base * p.volume / 100f).coerceIn(0f, 1f)
        if (v > 0.001f) pool.play(id, v, v, 1, 0, rate)
    }

    fun click() = play(click, 0.16f, 0.95f + (Math.random() * 0.1).toFloat())
    fun grow() = play(grow, 0.5f)
    fun purr() = play(purr, 0.7f)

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

    fun stopSignal() {
        signalPlayer?.let { runCatching { it.release() } }
        signalPlayer = null
    }
}
