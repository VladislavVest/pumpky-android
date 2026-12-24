package com.vladislavvest.pumpky.sound

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.PowerManager
import com.vladislavvest.pumpky.Own
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.data.builtInTrack
import com.vladislavvest.pumpky.notify.MusicService

/**
 * Музыка леса. Играет, пока приложение на экране, а с погашенным экраном — только пока тыква в работе.
 * Уступает звонкам и чужой музыке: если человек уже что-то слушает, сама не включается.
 */
class Music(private val app: PumpkyApp) {
    private val am = app.getSystemService(AudioManager::class.java)
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private var player: MediaPlayer? = null
    private var loadedTrack = ""
    private var hasFocus = false

    /** Нас перебили (звонок, другой плеер, выдернули наушники). Ждём возвращения в приложение. */
    private var interrupted = false

    /** Музыка включена и должна звучать (во время звонка — на паузе, но не выключена). */
    private var active = false

    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attrs)
        .setOnAudioFocusChangeListener { change ->
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> { interrupted = false; hasFocus = true; sync() }
                AudioManager.AUDIOFOCUS_LOSS -> { interrupted = true; hasFocus = false; active = false; sync() }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> { interrupted = true; hasFocus = false; sync() } // вернулись в приложение посреди звонка: спросим заново
            }
        }.build()

    init {
        app.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { interrupted = true; active = false; sync() }
        }, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
    }

    private val ownChosen: Boolean get() = app.prefs.track == Own.TRACK && app.own.hasTrack

    /** Что играет: свой трек или встроенная мелодия. null, если играть нечего. */
    val playing: String? get() = if (ownChosen) Own.TRACK else builtInTrack(app.prefs.track)?.id

    val enabled: Boolean get() = app.prefs.run { music && !muted && volume > 0 && musicVolume > 0 } && playing != null

    /** Нужна ли музыка с погашенным экраном: тогда её держит служба с уведомлением. */
    val wantsService: Boolean get() = enabled && active && app.prefs.musicInBackground && app.game.world.anyRunning

    /** Человек сам нажал «Музыка»: включаем, даже если играет другой плеер. */
    fun userTurnedOn() { interrupted = false; hasFocus = false; sync(force = true) }

    /** Идёт заставка со своим звуком: музыка начнётся после неё. */
    private var splash = false
    fun waitForSplash(on: Boolean) { splash = on; sync() }

    /** Человек нажал «Выход»: молчим, пока он не вернётся. */
    private var gone = false
    fun leave() { gone = true; sync() }

    fun onForeground() { interrupted = false; gone = false }

    fun sync(force: Boolean = false) {
        val want = enabled && !interrupted && !splash && !gone &&
            (app.foreground || (app.prefs.musicInBackground && app.game.world.anyRunning && active))
        if (want) play(force) else pause()
        MusicService.sync(app)
    }

    private fun play(force: Boolean) {
        val playing = player?.isPlaying == true
        if (!hasFocus) {
            if (!force && !playing && am.isMusicActive) return
            hasFocus = am.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            if (!hasFocus) return
        }
        val own = ownChosen
        val track = if (own) null else builtInTrack(app.prefs.track) ?: return
        val key = track?.id ?: "own${app.own.trackVersion}"
        runCatching {
            if (player == null || loadedTrack != key) {
                player?.release()
                player = MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    setWakeMode(app, PowerManager.PARTIAL_WAKE_LOCK)
                    if (track == null) setDataSource(app.own.trackFile.path)
                    else setDataSource(app, Uri.parse("android.resource://${app.packageName}/${track.res}"))
                    isLooping = true
                    prepare()
                }
                loadedTrack = key
            }
            applyVolume()
            player?.takeIf { !it.isPlaying }?.start()
            active = true
        }.onFailure { player?.release(); player = null; active = false }
    }

    fun applyVolume() {
        val v = app.prefs.run { volume / 100f * musicVolume / 100f }
        runCatching { player?.setVolume(v, v) }
    }

    private fun pause() {
        runCatching { player?.takeIf { it.isPlaying }?.pause() }
        if (!interrupted) active = false
        if (hasFocus && !interrupted) { am.abandonAudioFocusRequest(focus); hasFocus = false }
    }
}
