package com.vladislavvest.pumpky.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.res.Resources
import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.data.Moon
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Фаза луны поверх нарисованной полной: [dark] — диск без света, [halo] — небо без ореола. Обе картинки размером в четыре радиуса,
 * облако и ветки перед луной в них уже вырезаны (moon_bake.py).
 */
class MoonShade(private val res: Resources, private val dark: Int, private val halo: Int) {
    private val sky: ImageBitmap by lazy { BitmapFactory.decodeResource(res, halo).asImageBitmap() }
    private val disc: IntArray by lazy { BitmapFactory.decodeResource(res, dark).let { b -> side = b.width; IntArray(side * side).also { b.getPixels(it, 0, side, 0, 0, side, side) } } }
    private var side = 0
    private var shade: ImageBitmap? = null
    private var shadeFor = -1f
    private var checked = Long.MIN_VALUE / 2
    private var today = 0.5f
    private var demoAt = -100f
    private var full = false
    private var light = 1f

    /** Весь месяц за несколько секунд. */
    fun demo(t: Float) { demoAt = t }

    /** Насколько ярко светит: тонкий месяц слабее, в полнолуние сильнее обычного. */
    fun power(): Float = if (!PumpkyApp.instance.prefs.moonPhase) 1f else if (full) 1.7f else 0.25f + 0.75f * light

    fun DrawScope.draw(f: Fit, moon: Offset, t: Float, alpha: Float = 1f) {
        if (!PumpkyApp.instance.prefs.moonPhase) return
        val now = SystemClock.elapsedRealtime()
        if (now - checked > 60_000) { checked = now; Moon.now().let { today = it.phase; full = it.full } }
        val s = (t - demoAt) / DEMO
        val phase = if (s in 0f..1f) (today + s) % 1f else today
        val lit = (1 - cos(2 * PI.toFloat() * phase)) / 2
        light = lit
        if (lit > 0.996f || alpha < 0.01f) return
        val step = if (s in 0f..1f) 0.004f else 0.0005f
        if (shade == null || abs(phase - shadeFor) > step) { shade = paint(phase, lit); shadeFor = phase }
        val c = f.toScreen(moon.x, moon.y); val w = side * f.k
        val at = IntOffset((c.x - w / 2).toInt(), (c.y - w / 2).toInt()); val size = IntSize(w.toInt(), w.toInt())
        drawImage(sky, dstOffset = at, dstSize = size, alpha = (1f - lit) * alpha)
        shade?.let { drawImage(it, dstOffset = at, dstSize = size, alpha = alpha) }
    }

    /** Растущая светится справа, убывающая слева, граница мягкая и чуть наклонена, как в нашем небе. */
    private fun paint(phase: Float, lit: Float): ImageBitmap {
        val src = disc; val r = side / 4f; val half = side / 2f
        val out = IntArray(src.size)
        val k = cos(2 * PI.toFloat() * phase); val way = if (phase <= 0.5f) 1f else -1f
        val tc = cos(TILT); val ts = sin(TILT)
        for (y in 0 until side) for (x in 0 until side) {
            val p = src[y * side + x]; val a = p ushr 24
            if (a == 0) continue
            val dx = (x + 0.5f - half) / r; val dy = (y + 0.5f - half) / r
            val u = (dx * tc + dy * ts) * way; val v = dy * tc - dx * ts
            // к полнолунию тень уходит за край целиком
            val edge = (u - k * sqrt((1f - v * v).coerceAtLeast(0f))) / SOFT + lit
            out[y * side + x] = (p and 0xFFFFFF) or (((a * 0.96f * (1f - smooth(edge))).toInt()) shl 24)
        }
        return Bitmap.createBitmap(out, side, side, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private companion object {
        const val DEMO = 14f
        const val SOFT = 0.22f
        const val TILT = 0.21f
    }
}
