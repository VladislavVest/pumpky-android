package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import com.vladislavvest.pumpky.R
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Зимняя мельница: лопасти раскручиваются, в окне мелькает силуэт, а по снегу кто-то невидимый идёт к тебе. */
class MillScene(res: Resources) : Living(res, R.drawable.mill, R.drawable.mill_sky, bias = 0.6f) {
    override val moon = Offset(738f, 271f)
    override val moonR = 46f
    override val moonLight = Color(0xFFFF9C8A) to Color(0xFFE0403A)

    private val rotor = bitmap(R.drawable.mill_rotor)
    private val rotorPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val turned = Matrix()
    private val windowOff = bitmap(R.drawable.mill_window).asImageBitmap()
    private val prints = listOf(bitmap(R.drawable.print1).asImageBitmap(), bitmap(R.drawable.print2).asImageBitmap())

    private val cloth = Sheet(Bitmap.createBitmap(base, 160, 440, 200, 420), 160f, 440f, 16, 32)
    /** Ткань держится за ветку, внизу свободна. */
    private val loose = cloth.weights { x, y ->
        val top = 497f - (x - 230f) * 0.36f
        smooth((y - top) / 330f) * smooth((x - 162f) / 34f) * smooth((358f - x) / 34f) * smooth((858f - y) / 34f)
    }

    private var angle = 0.0
    private var spin = IDLE
    private var windowAt = -100f
    private var blow = -100f
    private var walkAt = -100f
    private val steps = Taps(3)

    override fun tap(p: Offset, minR: Float, t: Float, stage: Stage): Hit {
        val sfx = stage.sfx
        if (hypot(p.x - 697f, p.y - 702f) < max(30f, minR * 0.7f)) {
            if (t - windowAt !in 0f..DARK) {
                windowAt = t
                sfx.light()
                stage.after(700) { sfx.whisper() }
                stage.after(2_300) { stage.achieve("mill_shadow") }
            }
            return Hit.DONE
        }
        if (p.x in 575f..880f && p.y in 385f..745f) { spin = min(3.4f, spin + 1.7f); sfx.creak(); return Hit.DONE }
        if (p.x in 180f..345f && p.y in 445f..840f) { blow = t; sfx.gust(); return Hit.DONE }
        val onSnow = p.y > 1010f && p.x > 300f + max(0f, 1330f - p.y) * 0.45f && p.x < 740f - max(0f, p.y - 1420f) * 0.8f
        if (onSnow) {
            if (t - walkAt in 0f..WALK) return Hit.DONE
            sfx.snow(0.35f)
            if (steps.hit(t)) {
                walkAt = t + 0.7f
                PATH.forEachIndexed { i, _ -> stage.after(((0.7f + i * PACE) * 1000).toLong()) { sfx.snow(0.15f + 0.75f * i / PATH.size) } }
                stage.after(((0.7f + PATH.size * PACE + 0.5f) * 1000).toLong()) { sfx.breath() }
                stage.after(((0.7f + PATH.size * PACE + 1.4f) * 1000).toLong()) { stage.achieve("mill_steps") }
            }
            return Hit.DONE
        }
        return Hit.NONE
    }

    override fun DrawScope.draw(f: Fit, t: Float, dt: Float) {
        place(image, f, 0f, 0f)
        window(f, t)

        // лопасти тяжёлые: раскручиваются от толчка и долго замедляются
        spin += (IDLE - spin) * min(1f, dt * 0.35f)
        angle = (angle + spin * dt) % (Math.PI * 2)
        val k = f.k * 175f / (rotor.width / 2f)
        val ca = cos(angle).toFloat() * k; val sa = sin(angle).toFloat() * k
        val h = rotor.width / 2f
        // круг лопастей виден под углом, поэтому на экране он сплюснут
        val a = AX * ca + BX * sa; val b = -AX * sa + BX * ca
        val c = AY * ca + BY * sa; val d = -AY * sa + BY * ca
        val hub = f.toScreen(743f, 542f)
        turned.setValues(floatArrayOf(a, b, hub.x - a * h - b * h, c, d, hub.y - c * h - d * h, 0f, 0f, 1f))
        drawIntoCanvas { it.nativeCanvas.drawBitmap(rotor, turned, rotorPaint) }

        val s = t - blow
        val gust = if (s in 0f..5f) smooth(s / 0.25f) * (1f - smooth((s - 1.2f) / 3.8f)) else 0f
        mesh(cloth, f) { i ->
            val w = loose[i]; val y = py[i]
            dx = w * ((4f + 15f * gust) * sin(t * (1.6f + 1.8f * gust.let { if (it > 0f) 1f else 0f }) - y * 0.016f) + 6f * gust * sin(t * 6.3f - y * 0.035f) + 13f * gust)
            dy = w * ((1.5f + 5f * gust) * sin(t * 2.3f - y * 0.02f + px[i] * 0.03f) - 14f * gust)
        }
        footprints(f, t)
    }

    /** По нажатию свет дрожит, мимо окна проходит силуэт, и окно гаснет на пару секунд. */
    private fun DrawScope.window(f: Fit, t: Float) {
        val s = t - windowAt
        val dark = if (s in 0f..DARK) when {
            s < 0.5f -> if ((s * 14f).toInt() % 2 == 0) 0.75f else 0.1f
            s < 2.1f -> 0.05f
            else -> smooth((s - 2.1f) / 0.12f) * (1f - smooth((s - DARK + 0.6f) / 0.6f))
        } else 0.22f * flicker(t, 2.9f)
        if (s in 0.5f..2.1f) {
            val u = (s - 0.5f) / 1.6f
            // на мгновение останавливается и смотрит
            val x = 684f + 27f * (if (u < 0.4f) u / 0.4f * 0.5f else if (u < 0.7f) 0.5f else 0.5f + (u - 0.7f) / 0.3f * 0.5f)
            val o = f.toScreen(690.5f, 683f); val e = f.toScreen(704f, 717f)
            clipRect(o.x, o.y, e.x, e.y) {
                val h = f.toScreen(x, 695f)
                drawOval(SHADOW, Offset(h.x - 4.2f * f.k, h.y - 5.4f * f.k), Size(8.4f * f.k, 10.8f * f.k))
                drawOval(SHADOW, Offset(h.x - 8f * f.k, h.y + 4f * f.k), Size(16f * f.k, 40f * f.k))
            }
        }
        place(windowOff, f, 662f, 660f, alpha = dark)
        val c = f.toScreen(697f, 701f); val r = 60f * f.k
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFF7A2E).copy(alpha = 0.24f * (1f - dark)), Color.Transparent), c, r), r, c)
    }

    /** Следы появляются один за другим и подходят к самому экрану. */
    private fun DrawScope.footprints(f: Fit, t: Float) {
        val s = t - walkAt
        if (s !in 0f..WALK) return
        val fade = 1f - smooth((s - WALK + 3f) / 3f)
        PATH.forEachIndexed { i, p ->
            val u = (s - i * PACE) / 0.18f
            if (u <= 0f) return@forEachIndexed
            val near = p.y > 1330f
            val img = prints[if (near) 0 else 1]
            val k = (p.y - 950f) / (if (near) 600f else 442f)
            val c = f.toScreen(p.x, p.y)
            scale(if (i % 2 == 0) 1f else -1f, 1f, c) {
                place(img, f, p.x - img.width * k / 2, p.y - img.height * k / 2, img.width * k, img.height * k, alpha = min(1f, u) * fade)
            }
        }
        // подошёл вплотную: экран на миг темнеет по краям
        val v = s - PATH.size * PACE
        if (v in 0f..3f) {
            val a = 0.75f * smooth(v / 0.7f) * (1f - smooth((v - 1.2f) / 1.6f))
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color(0xFF05060A).copy(alpha = a)), center, size.height * 0.55f))
        }
    }

    private companion object {
        const val IDLE = 0.14f
        const val DARK = 5.2f
        const val PACE = 0.52f
        const val WALK = 19f
        // оси круга лопастей на картинке
        const val AX = 70f / 165f; const val AY = 148f / 165f
        const val BX = 120f / 165f; const val BY = -89f / 165f
        val SHADOW = Color(0xF0100604)
        val PATH = listOf(
            Offset(512f, 1036f), Offset(533f, 1056f), Offset(517f, 1081f), Offset(548f, 1108f), Offset(523f, 1142f), Offset(560f, 1182f),
            Offset(612f, 1277f), Offset(575f, 1338f), Offset(628f, 1405f), Offset(545f, 1482f), Offset(480f, 1590f),
        )
    }
}
