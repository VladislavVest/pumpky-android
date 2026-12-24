package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import com.vladislavvest.pumpky.R
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Избушка на курьих ногах. Картинка лежит на гибкой сетке, поэтому дом качается и переступает, а фонарь висит и колышется.
 * Свет в окне и в фонаре гасится накладками. Все точки в пикселях картинки (hut.jpg).
 */
class HutScene(res: Resources) : Living(res, R.drawable.hut, R.drawable.hut_sky, bias = 0.41f) {
    // Сцена чуть сдвинута, чтобы на узком телефоне луна и фонарь слева оставались целыми.
    override val moon = Offset(177f, 169f)
    override val moonR = 102f
    override val moonLight = Color(0xFFEFE0FF) to Color(0xFFB58CF0)

    /** Кусок картинки и то, насколько каждая его точка слушается дома, лап и фонаря. */
    private class Part(val s: Sheet) {
        val body = s.weights(::bodyAt)
        val footL = s.weights { x, y -> footAt(x, y, 290f) }
        val footR = s.weights { x, y -> footAt(x, y, 580f) }
        val lamp = s.weights(::lampAt)
    }

    private val picture = Part(Sheet(base, 0f, 0f, 26, 46))
    private val lampPicture = Part(Sheet(Bitmap.createBitmap(base, 100, 500, 126, 160), 100f, 500f, 14, 16))
    private val windowOff = Part(Sheet(bitmap(R.drawable.hut_window), 552f, 450f, 8, 8))
    private val lampOff = Part(Sheet(bitmap(R.drawable.hut_lamp), 28f, 420f, 38, 40))
    private val waterOff = bitmap(R.drawable.hut_water).asImageBitmap()

    private var windowLit = true
    private var lampLit = true
    private var windowAt = -100f
    private var windowDark = 0f
    private var lampDark = 0f
    private var lampKick = -100f
    private var knockAt = -100f
    private var danceAt = -100f
    private val knocks = Taps(3)
    private var look = Offset.Zero

    // куда сейчас сдвинут дом
    private var lean = 0f; private var drop = 0f; private var liftL = 0f; private var liftR = 0f; private var swing = 0f

    override fun tap(p: Offset, minR: Float, t: Float, stage: Stage): Hit {
        val sfx = stage.sfx
        look = Offset(((p.x - WINDOW.x) / 300f).coerceIn(-1f, 1f), ((p.y - WINDOW.y) / 300f).coerceIn(-1f, 1f))
        if ((p - WINDOW).getDistance() < max(58f, minR)) {
            windowLit = !windowLit; windowAt = t
            sfx.light()
            if (!windowLit) stage.after(1_100) { if (!windowLit) { sfx.whisper(); stage.achieve("hut_eyes") } }
            return Hit.DONE
        }
        if ((p - LAMP).getDistance() < max(52f, minR)) { lampLit = !lampLit; lampKick = t; sfx.light(); return Hit.DONE }
        val onHouse = p.y in 200f..860f && p.x > 340f - (p.y - 200f) * 0.75f && p.x > 170f && p.x < 640f + (p.y - 200f) * 0.75f && p.x < 880f
        val onLegs = p.y in 860f..1190f && p.x in 180f..700f
        if (!onHouse && !onLegs) return Hit.NONE
        if (dancing(t)) return Hit.DONE
        knockAt = t
        sfx.knock()
        if (knocks.hit(t)) {
            danceAt = t; lampKick = t + 0.8f
            stage.achieve("hut_dance")
            sfx.creak()
            STOMPS.forEach { s -> stage.after((s * 1000).toLong()) { sfx.stomp() } }
            stage.after(1_500) { sfx.creak() }
        }
        return Hit.DONE
    }

    private fun dancing(t: Float) = t - danceAt in 0f..DANCE

    private fun pose(t: Float) {
        val d = t - danceAt
        lean = 1.1f * sin(t * 0.8f); drop = 0.9f * sin(t * 1.3f); liftL = 0f; liftR = 0f
        fun shake(at: Float, k: Float) { val s = d - at; if (s in 0f..1f) drop += k * exp(-8f * s) * sin(26f * s) }
        if (d in 0f..DANCE) {
            // присела, левая, правая, снова левая, отряхнулась
            drop += 15f * smooth(d / 0.35f) * (1f - smooth((d - 0.4f) / 0.25f))
            fun step(from: Float, to: Float) = if (d in from..to) sin((d - from) / (to - from) * Math.PI.toFloat()) else 0f
            liftL = 34f * step(0.6f, STOMPS[0]) + 24f * step(2.05f, STOMPS[2])
            liftR = 34f * step(1.32f, STOMPS[1])
            fun side(from: Float, to: Float) = smooth((d - from) / 0.3f) * (1f - smooth((d - to) / 0.35f))
            lean += 17f * side(0.5f, 1.1f) - 17f * side(1.25f, 1.85f) + 12f * side(1.98f, 2.45f)
            STOMPS.forEach { shake(it, 9f) }
            val s = d - 2.75f
            if (s > 0f) lean += 7f * exp(-3.2f * s) * sin(24f * s)
        }
        val s = t - knockAt
        if (s in 0f..1f) lean += 4f * exp(-6f * s) * sin(22f * s)
        val k = t - lampKick
        swing = 0.018f * sin(t * 1.7f) + if (k in 0f..8f) 0.085f * exp(-0.7f * k) * sin(4.2f * k) else 0f
    }

    private fun DrawScope.part(p: Part, f: Fit, alpha: Float = 1f) = mesh(p.s, f, alpha) { i ->
        val b = p.body[i]
        // пока лапа в воздухе, дом кренится в другую сторону
        dx = lean * b + swing * (py[i] - HOOK_Y) * p.lamp[i] + (liftL - liftR) * 0.15f * (p.footL[i] + p.footR[i])
        dy = drop * b + (px[i] - 500f) / 380f * lean * 0.35f * b - liftL * p.footL[i] - liftR * p.footR[i]
    }

    private fun house(x: Float, y: Float, f: Fit) = f.toScreen(x + lean, y + drop + (x - 500f) / 380f * lean * 0.35f)

    override fun DrawScope.draw(f: Fit, t: Float, dt: Float) {
        pose(t)
        windowDark += ((if (windowLit) 0f else 1f) - windowDark) * min(1f, dt * 7f)
        lampDark += ((if (lampLit) 0f else 1f) - lampDark) * min(1f, dt * 8f)
        val lamp = max(lampDark, 0.24f * flicker(t, 3.7f))
        part(picture, f)
        smoke(f, t)
        part(lampPicture, f)
        part(windowOff, f, max(windowDark, 0.2f * flicker(t, 2.3f)))
        part(lampOff, f, lamp)
        place(waterOff, f, 114f, 1260f, alpha = lamp)
        if (!windowLit || windowDark > 0.3f) eyes(f, t)
    }

    /** Живой дым из трубы. */
    private fun DrawScope.smoke(f: Fit, t: Float) {
        val puffs = if (dancing(t)) 22 else 16
        repeat(puffs) { i ->
            val u = (t / 7.5f + i / puffs.toFloat()) % 1f
            val turn = i * 57f
            val x = 653f + 26f * u + 105f * u * u + (5f + 14f * u) * sin(u * 6f + i * 1.9f + t * 0.25f)
            val c = house(x, 238f - 205f * u, f)
            val r = (13f + 50f * u) * f.k
            val a = 0.34f * smooth(u / 0.10f) * (1f - smooth((u - 0.30f) / 0.70f))
            puff(c, r, turn + 40f * u * (if (i % 2 == 0) 1 else -1), a)
        }
    }

    /** Кто-то смотрит из тёмного окна: моргает и следит за пальцем. */
    private fun DrawScope.eyes(f: Fit, t: Float) {
        val since = t - windowAt
        val a = if (windowLit) 1f - smooth(since / 0.15f) else smooth((since - 0.9f) / 0.7f)
        if (a <= 0.01f) return
        val beat = (since - 0.9f) % 4.3f
        val lid = when {
            since < 1.6f -> smooth((since - 0.9f) / 0.7f) // приоткрываются
            beat < 0.22f -> kotlin.math.abs(beat - 0.11f) / 0.11f
            else -> 1f
        }.coerceIn(0.06f, 1f)
        for (e in EYES) {
            val c = house(e.x, e.y, f)
            val w = 11.5f * f.k; val h = 7.5f * f.k * lid
            val halo = 25f * f.k
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC23D).copy(alpha = 0.38f * a), Color(0xFFFF8A1E).copy(alpha = 0.10f * a), Color.Transparent), c, halo), halo, c)
            rotate(14f, c) {
                val eye = Path().apply { moveTo(c.x - w, c.y); quadraticTo(c.x, c.y - 2 * h, c.x + w, c.y); quadraticTo(c.x, c.y + 2 * h, c.x - w, c.y); close() }
                clipPath(eye) {
                    drawRect(Brush.radialGradient(listOf(Color(0xFFFFF3A6), Color(0xFFFFC52E), Color(0xFFE0650F)), c, w), Offset(c.x - w, c.y - w), Size(2 * w, 2 * w), alpha = a)
                    val p = Offset(c.x + look.x * w * 0.38f, c.y + look.y * h * 0.25f)
                    drawOval(Color(0xFF120803).copy(alpha = a), Offset(p.x - 1.9f * f.k, p.y - 7f * f.k), Size(3.8f * f.k, 14f * f.k))
                }
            }
        }
    }

    companion object {
        private val WINDOW = Offset(648f, 551f)
        private val LAMP = Offset(171f, 582f)
        private val EYES = listOf(Offset(629f, 562f), Offset(663f, 571f))
        private const val HOOK_Y = 528f
        private const val DANCE = 3.8f
        /** Когда лапы топают, секунды от начала. */
        private val STOMPS = floatArrayOf(1.15f, 1.87f, 2.55f)

        /** Дом: внутри 1, к небу и вниз по ногам плавно до нуля. */
        private fun bodyAt(x: Float, y: Float): Float {
            val from = 335f - 185f * smooth((y - 280f) / 170f)
            val sides = smooth((x - from + 62f) / 62f) * smooth((938f - x) / 60f)
            val top = smooth((y - 70f) / 90f)
            val legs = 1f - smooth((y - 800f) / 290f)
            return sides * top * legs
        }

        private fun footAt(x: Float, y: Float, cx: Float): Float {
            val dx = (x - cx) / 105f
            val dy = (y - 1120f) / (if (y < 1120f) 165f else 60f)
            return exp(-dx * dx - dy * dy)
        }

        private fun lampAt(x: Float, y: Float): Float {
            if (y < HOOK_Y) return 0f
            val d = max(max(0f, 143f - x) / 40f, max(max(0f, x - 199f) / 24f, max(0f, y - 630f) / 28f))
            return 1f - smooth(d)
        }
    }
}
