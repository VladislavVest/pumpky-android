package com.vladislavvest.pumpky

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Свой фон и свой трек. Выбранный файл копируем к себе, чтобы он не пропал, если его удалят или перенесут. */
class Own(private val app: PumpkyApp) {
    private val bgFile = File(app.filesDir, "own_bg.jpg")
    val trackFile = File(app.filesDir, "own_track")

    val forest: ImageBitmap by lazy { BitmapFactory.decodeResource(app.resources, R.drawable.forest).asImageBitmap() }

    /** Картинка вместо леса, null — обычный лес. */
    var background by mutableStateOf<ImageBitmap?>(null); private set
    var hasBackground by mutableStateOf(bgFile.exists()); private set
    var hasTrack by mutableStateOf(trackFile.exists()); private set
    var busy by mutableStateOf(false); private set

    /** Растёт с каждым новым треком: плеер понимает, что файл сменился. */
    var trackVersion = 0; private set

    init { showBackground(app.prefs.ownBg) }

    fun showBackground(on: Boolean) {
        app.prefs.ownBg = on && hasBackground
        if (!app.prefs.ownBg) { background = null; return }
        app.scope.launch {
            val b = runCatching { BitmapFactory.decodeFile(bgFile.path)?.asImageBitmap() }.getOrNull()
            withContext(Dispatchers.Main) { if (app.prefs.ownBg) background = b }
        }
    }

    fun setBackground(uri: Uri, onFail: () -> Unit) = work(onFail, {
        val bmp = decode(uri) ?: error("not an image")
        save(bgFile) { out -> bmp.compress(Bitmap.CompressFormat.JPEG, 90, out) }
        bmp.asImageBitmap()
    }) { bmp -> hasBackground = true; app.prefs.ownBg = true; background = bmp }

    fun setTrack(uri: Uri, onFail: () -> Unit) = work(onFail, {
        val tmp = File(app.filesDir, "own_track.new")
        try {
            app.contentResolver.openInputStream(uri)!!.use { i -> tmp.outputStream().use { i.copyTo(it) } }
            MediaPlayer().run { try { setDataSource(tmp.path); prepare(); check(duration != 0) } finally { release() } }
            check(tmp.renameTo(trackFile))
        } finally { tmp.delete() }
        nameOf(app, uri)
    }) { name ->
        hasTrack = true; trackVersion++
        app.prefs.ownTrackName = name; app.prefs.track = TRACK
        app.music.userTurnedOn(); app.game.changed()
    }

    private fun <T> work(onFail: () -> Unit, io: () -> T, done: (T) -> Unit) {
        if (busy) return
        busy = true
        app.scope.launch {
            val r = runCatching { withContext(Dispatchers.IO) { io() } }
            withContext(Dispatchers.Main) { busy = false; r.onSuccess(done).onFailure { onFail() } }
        }
    }

    private fun save(to: File, write: (java.io.OutputStream) -> Unit) {
        val tmp = File(to.path + ".new")
        tmp.outputStream().use(write)
        check(tmp.renameTo(to))
    }

    /** Уменьшаем под экран телефона и поворачиваем, как снято. */
    private fun decode(uri: Uri): Bitmap? {
        val cr = app.contentResolver
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, size) }
        if (size.outWidth <= 0) return null
        var sample = 1
        while (maxOf(size.outWidth, size.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val raw = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return null
        val turn = runCatching {
            when (cr.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        val k = minOf(1f, MAX_SIDE.toFloat() / maxOf(raw.width, raw.height))
        if (turn == 0f && k == 1f) return raw
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postScale(k, k); postRotate(turn) }, true)
    }

    private fun nameOf(ctx: Context, uri: Uri): String = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull()?.substringBeforeLast('.')?.trim()?.take(60).orEmpty()

    companion object {
        const val TRACK = "own"
        private const val MAX_SIDE = 2200
    }
}
