package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import android.graphics.Bitmap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vladislavvest.pumpky.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Поле воронов: стая взлетает и возвращается, фигура в капюшоне просыпается, а мимо летает ворон из Crowbox. */
class RavensScene(res: Resources) : Living(res, R.drawable.ravens, R.drawable.ravens_sky, bias = 0.38f) {
    /** Ворон на своём месте. [toX], [toY] — куда улетает, [grow] — во сколько раз становится больше по пути. */
    private inner class Raven(id: Int, val x: Float, val y: Float, val toX: Float, val toY: Float, val grow: Float) {
        val sitting = bitmap(id).asImageBitmap()
        val at = Offset(x + sitting.width / 2f, y + sitting.height / 2f)
        val size = sitting.width / 150f
    }

    private val ravens = listOf(
        Raven(R.drawable.raven1, 104f, 270f, -260f, -120f, 1.7f),
        Raven(R.drawable.raven2, 352f, 124f, 60f, -330f, 1.5f),
        Raven(R.drawable.raven3, 723f, 234f, 1250f, -140f, 1.6f),
        Raven(R.drawable.raven4, 47f, 983f, -240f, 520f, 1.4f),
        Raven(R.drawable.raven5, 706f, 1014f, 80f, 300f, 0.7f),
    )
    private val fly = bitmap(R.drawable.raven_fly).asImageBitmap()

    private val cloak = Sheet(Bitmap.createBitmap(base, 320, 500, 370, 600), 320f, 500f, 24, 38)
    /** Рукав и лохмотья слева полощутся на ветру. */
    private val rags = cloak.weights { x, y -> smooth((505f - x) / 110f) * smooth((x - 322f) / 60f) * smooth((y - 720f) / 90f) * smooth((1085f - y) / 50f) }
    private val hood = cloak.weights { x, y ->
        val d = max(hypot((x - 540f) / 1.05f, y - 603f) - 58f, 0f) / 74f
        (1f - smooth(d)) * (1f - smooth((x - 565f) / 65f) * smooth((y - 590f) / 55f))
    }

    private var scareAt = -100f
    private var wakeAt = -100f
    private val calls = Taps(3)
    // Ворон из Crowbox. Время до него идёт, только пока поляна на экране: из меню его не пропустишь.
    private var wait = FIRST_WAIT
    private var flight = -1f
    private var courierSide = if (Random.nextBoolean()) 1 else -1
    private var courierY = 0.3f
    private var called = false
    private var caught = false
    private var fall = -1f
    private var fallFrom = Offset.Zero
    private var frontAt = -1f
    override val hasFlyer = true
    override var flyer: Offset? = null
        private set

    private fun away(t: Float) = t - scareAt in 0f..BACK

    override fun tap(p: Offset, minR: Float, t: Float, stage: Stage): Hit {
        if (ravens.any { (p - it.at).getDistance() < max(it.sitting.width * 0.5f, minR) }) {
            if (away(t)) stage.sfx.caw(0.5f)
            else { scare(t, stage); stage.achieve("ravens_fly") }
            return Hit.DONE
        }
        val figure = p.y in 545f..1060f && p.x in (if (p.y < 760f) 480f else 410f)..665f
        if (figure) {
            if (t - wakeAt in 0f..WAKE) return Hit.DONE
            if (calls.hit(t)) {
                wakeAt = t
                stage.sfx.whisper()
                stage.after((SWARM * 1000).toLong()) { if (!away(t + SWARM)) scare(t + SWARM, stage); stage.sfx.swarm() }
                stage.after(((SWARM + 0.35f) * 1000).toLong()) { stage.sfx.caw(1f) }
                stage.after(((SWARM + 2.2f) * 1000).toLong()) { stage.achieve("ravens_gaze") }
            } else stage.sfx.knock()
            return Hit.DONE
        }
        return if (p.y < 985f && p.x < 690f || p.y < 480f) Hit.STORM else Hit.NONE
    }

    private fun scare(t: Float, stage: Stage) {
        scareAt = t
        stage.sfx.caw(); stage.sfx.wings()
        stage.after(420) { stage.sfx.caw(0.7f) }
        stage.after(900) { stage.sfx.caw(0.45f) }
    }

    override fun DrawScope.draw(f: Fit, t: Float, dt: Float) {
        place(image, f, 0f, 0f)
        // солнце дышит жаром
        val sun = f.toScreen(256f, 898f); val r = (150f + 25f * flicker(t, 0.6f)) * f.k
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB347).copy(alpha = 0.22f), Color(0xFFFF4A1C).copy(alpha = 0.09f), Color.Transparent), sun, r), r, sun)

        val w = t - wakeAt
        val up = if (w in 0f..WAKE) smooth((w - 0.15f) / 0.9f) * (1f - smooth((w - WAKE + 1.4f) / 1.3f)) else 0f
        val turn = 0.29f * up + 0.012f * sin(t * 0.7f)
        val c = cos(turn) - 1f; val s = sin(turn)
        mesh(cloak, f) { i ->
            val a = rags[i]; val h = hood[i]
            val x = px[i]; val y = py[i]
            val far = (505f - x) / 150f
            dx = a * (3.2f * sin(t * 2.1f - far * 3f) + 1.6f * sin(t * 3.7f - far * 6f + y * 0.02f))
            dy = a * (4.2f * sin(t * 2.6f - far * 4f + y * 0.01f) + 1.8f * sin(t * 5.1f - far * 8f)) * min(1.2f, far + 0.3f)
            val ax = x - NECK.x; val ay = y - NECK.y
            dx += h * (ax * c - ay * s)
            dy += h * (ax * s + ay * c)
        }
        if (up > 0.35f) gaze(f, t, ((up - 0.35f) / 0.45f).coerceIn(0f, 1f), c, s)

        val since = t - scareAt
        ravens.forEachIndexed { i, b ->
            val out = since - 0.05f - i * 0.09f
            val back = since - 8.5f - i * 0.8f
            when {
                since !in 0f..BACK || out < 0f || back > HOME -> place(b.sitting, f, b.x, b.y)
                out < OUT -> { val u = out / OUT; path(b, f, u * u * (1.6f - 0.6f * u), t, i, true) }
                back > 0f -> { val u = 1f - back / HOME; path(b, f, u * u, t, i, false) }
            }
        }
        // вместе с ними срываются те, кого за ветвями не было видно
        if (since in 0f..4.5f) FLOCK.forEachIndexed { i, b ->
            val u = (since - b.delay) / b.dur
            if (u in 0f..1f) {
                val x = 640f + b.side * 120f + (b.x - 640f) * u; val y = 330f + (b.y - 330f) * u - 150f * sin(u * 3.1f)
                bird(f.toScreen(x, y), b.size * (0.7f + 0.8f * u) * f.k, t * b.flap + i, b.x < 640f, -8f, smooth(u / 0.08f))
            }
        }
    }

    /** Полёт от ветки до края и обратно: [u] 0 — сидит, 1 — скрылся. */
    private fun DrawScope.path(b: Raven, f: Fit, u: Float, t: Float, i: Int, leaving: Boolean) {
        val x = b.at.x + (b.toX - b.at.x) * u
        val y = b.at.y + (b.toY - b.at.y) * u - 90f * sin(min(1f, u * 1.4f) * 3.1416f) * b.size
        val left = (b.toX < b.at.x) == leaving
        // перед самой веткой парит, расправив крылья
        val phase = if (!leaving && u < 0.02f) 2f else t * (if (leaving) 17f else 12f) + i * 2.3f
        bird(f.toScreen(x, y), b.size * (1f + (b.grow - 1f) * u) * f.k, phase, left, if (leaving) -16f * (1f - u) else 6f, 1f)
    }

    private fun DrawScope.bird(c: Offset, k: Float, phase: Float, left: Boolean, tilt: Float, alpha: Float) {
        val n = ((phase % 8f) + 8f).toInt() % 8
        val d = (FRAME * k).toInt()
        scale(if (left) -1f else 1f, 1f, c) {
            rotate(tilt, c) {
                drawImage(fly, IntOffset(n % 4 * FRAME, n / 4 * FRAME), IntSize(FRAME, FRAME), IntOffset((c.x - d / 2f).toInt(), (c.y - d / 2f).toInt()), IntSize(d, d), alpha = alpha)
            }
        }
    }

    /** Под капюшоном загораются глаза. */
    private fun DrawScope.gaze(f: Fit, t: Float, a: Float, c: Float, s: Float) {
        val blink = if ((t - wakeAt) % 2.1f in 1.6f..1.72f) 0.15f else 1f
        for (e in EYES) {
            val ax = e.x - NECK.x; val ay = e.y - NECK.y
            val p = f.toScreen(e.x + ax * c - ay * s, e.y + ax * s + ay * c)
            val halo = 24f * f.k
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFF5A1F).copy(alpha = 0.55f * a), Color(0xFFFF2A00).copy(alpha = 0.15f * a), Color.Transparent), p, halo), halo, p)
            val w = 4.6f * f.k; val h = 2.7f * f.k * blink
            rotate(20f, p) {
                drawOval(Color(0xFFFF7A2E).copy(alpha = a), Offset(p.x - w, p.y - h), Size(2 * w, 2 * h))
                drawOval(Color(0xFFFFE9B0).copy(alpha = a), Offset(p.x - w * 0.5f, p.y - h * 0.6f), Size(w, h * 1.2f))
            }
        }
    }

    override fun catchFlyer(t: Float, stage: Stage) {
        if (caught || flyer == null) return
        caught = true; fall = 0f; fallFrom = flyer!!; flyer = null
        stage.sfx.caw(); stage.sfx.wings(); stage.achieve("crowbox_hello")
    }

    override fun DrawScope.front(f: Fit, t: Float, stage: Stage) {
        swarm(t)
        val dt = if (frontAt < 0f) 0f else (t - frontAt).coerceIn(0f, 0.1f)
        frontAt = t
        val k = 0.9f * f.k
        if (flight < 0f) {
            wait -= dt
            // сначала слышно, потом видно
            if (wait < 1.7f && !called) { called = true; stage.sfx.caw(0.9f); stage.after(650) { stage.sfx.caw(0.7f) } }
            if (wait <= 0f) { flight = 0f; caught = false; courierY = 0.20f + Random.nextFloat() * 0.34f; stage.sfx.wings() }
        } else {
            flight += dt
            val u = flight / COURIER
            if (u >= 1f) {
                flyer = null; flight = -1f; called = false; courierSide = -courierSide
                // поймали — вернётся не скоро, пропустили — скоро попробует ещё раз
                wait = if (caught) 70f + Random.nextFloat() * 50f else 14f + Random.nextFloat() * 10f
            } else {
                // над серединой экрана ворон зависает подольше: так его легче поймать
                val way = u + 0.075f * sin(u * 2 * PI.toFloat())
                val c = Offset(size.width * (-0.2f + 1.4f * (if (courierSide > 0) way else 1f - way)), size.height * (courierY + 0.035f * sin(u * 9f)))
                if (!caught) {
                    flyer = c
                    val halo = 120f * k
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB45A).copy(alpha = 0.30f + 0.10f * sin(t * 5f)), Color.Transparent), c, halo), halo, c)
                }
                bird(c, k, t * 11f, courierSide < 0, -4f, 1f)
                if (!caught) card(Offset(c.x + courierSide * 66f * k, c.y + 6f * k), k, 14f * sin(t * 4f) - courierSide * 10f, 1f)
            }
        }
        // поймали: скриншот падает, кружась
        if (fall in 0f..2.2f) {
            fall += dt
            card(Offset(fallFrom.x + courierSide * 66f * k + 26f * k * sin(fall * 5f), fallFrom.y + (120f * fall + 260f * fall * fall) * f.k), k, 200f * fall, 1f - smooth((fall - 1.6f) / 0.6f))
        }
    }

    /** Маленький скриншот: шапка, картинка и строчки. [c] — за что держит клюв. */
    private fun DrawScope.card(c: Offset, k: Float, tilt: Float, alpha: Float) {
        val w = 44f * k; val h = 76f * k
        rotate(tilt, c) {
            val o = Offset(c.x - w / 2, c.y - 2f * k)
            val r = CornerRadius(5f * k)
            drawRoundRect(Color(0xFFF7EFE2).copy(alpha = alpha), o, Size(w, h), r)
            drawRoundRect(Color(0xFFFF9F43).copy(alpha = alpha), Offset(o.x + 4 * k, o.y + 5 * k), Size(w - 8 * k, 7 * k), CornerRadius(2 * k))
            drawRoundRect(Color(0xFF5B7FA6).copy(alpha = alpha), Offset(o.x + 4 * k, o.y + 16 * k), Size(w - 8 * k, 28 * k), CornerRadius(2 * k))
            drawCircle(Color(0xFFFFE08A).copy(alpha = alpha), 5 * k, Offset(o.x + w * 0.7f, o.y + 25 * k))
            repeat(3) { drawRoundRect(Color(0xFF8A7F78).copy(alpha = alpha), Offset(o.x + 4 * k, o.y + (50 + it * 8) * k), Size((w - 8 * k) * (if (it == 2) 0.55f else 1f), 3.5f * k), CornerRadius(2 * k)) }
        }
    }

    /** Вороны на секунду закрывают весь экран. */
    private fun DrawScope.swarm(t: Float) {
        val s = t - wakeAt - SWARM
        if (s !in 0f..2.6f) return
        val dark = smooth((s - 0.25f) / 0.45f) * (1f - smooth((s - 1.15f) / 0.7f))
        drawRect(Color(0xFF0B0607).copy(alpha = 0.93f * dark))
        SWARMERS.forEachIndexed { i, b ->
            val u = (s - b.delay) / b.dur
            if (u in 0f..1f) {
                val x = if (b.side > 0) -0.45f + 1.9f * u else 1.45f - 1.9f * u
                val c = Offset(x * size.width, (b.y - 0.18f * sin(u * 3.1f)) * size.height)
                bird(c, b.size * size.width / FRAME * (0.8f + 0.5f * u), t * b.flap + i, b.side < 0, -8f, 1f)
            }
        }
    }

    private class Extra(val x: Float, val y: Float, val size: Float, val delay: Float, val dur: Float, val flap: Float, val side: Int)

    private companion object {
        const val FRAME = 200
        const val OUT = 2.1f; const val HOME = 2.8f
        const val BACK = 8.5f + 4 * 0.8f + HOME
        const val WAKE = 5.6f; const val SWARM = 1.5f
        const val COURIER = 9.5f
        const val FIRST_WAIT = 6f
        val NECK = Offset(592f, 628f)
        val EYES = listOf(Offset(509f, 621f), Offset(525f, 632f))
        val FLOCK = Random(5).let { r -> List(11) { i -> Extra(if (i % 3 == 2) 1100f + r.nextFloat() * 200f else -200f - r.nextFloat() * 200f, -250f + r.nextFloat() * 750f, 0.26f + r.nextFloat() * 0.3f, r.nextFloat() * 0.7f, 2.2f + r.nextFloat() * 1.4f, 14f + r.nextFloat() * 6f, if (r.nextBoolean()) 1 else -1) } }
        val SWARMERS = Random(9).let { r -> List(38) { i -> Extra(0f, (i * 7 % 38) / 38f + r.nextFloat() * 0.06f, 0.34f + r.nextFloat() * 0.42f, r.nextFloat() * 0.95f, 0.9f + r.nextFloat() * 0.45f, 12f + r.nextFloat() * 6f, if (i % 2 == 0) 1 else -1) } }
    }
}
