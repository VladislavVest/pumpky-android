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
import com.vladislavvest.pumpky.tr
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
    private val fly = ravenWings(res)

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
    override val ravenHome = true

    // приколы
    private var sunsetAt = -100f
    private var mimicked = 0
    private var mimicAt = -100f
    private var gust = Gust(-100f)
    private val gustSoon = Chance(30f, 80f)
    private var peekAt = -100f
    private var peeked = -1f
    private val grass by lazy { Sheet(Bitmap.createBitmap(base, 0, 1040, base.width, base.height - 1040), 0f, 1040f, 26, 12) }

    override val tricks = listOf(
        Trick(tr("Солнце садится, в траве глаза", "The sun sets, eyes in the grass")) { t, s -> sunset(t, s) },
        Trick(tr("Ворон-передразнивало каркает 3 раза", "The mimic raven caws 3 times")) { t, s -> repeat(3) { mimic(t, s) } },
        Trick(tr("Волна ветра по траве", "A wave of wind in the grass")) { t, s -> wind(if (Random.nextBoolean()) 1f else -1f, t, s) },
        Trick(tr("Фигура оборачивается сама", "The figure turns on its own")) { t, s -> peek(t, s) },
        Trick(tr("Фигура просыпается, стая закрывает экран", "The figure wakes, ravens cover the screen")) { t, s -> wake(t, s) },
    )

    private fun sunset(t: Float, stage: Stage) {
        if (t - sunsetAt in 0f..NIGHTFALL) return
        sunsetAt = t
        stage.sfx.gust(); stage.after(4_200) { stage.sfx.rustle() }; stage.after(5_200) { stage.sfx.whisper() }
    }

    /** Сколько раз нажал, столько раз он и каркнет. */
    private fun mimic(t: Float, stage: Stage) {
        if (t < mimicAt || away(t)) return
        mimicked++
        stage.sfx.knock()
        val n = mimicked
        stage.after(1_000) {
            if (mimicked != n) return@after // ещё нажимают, слушает
            mimicked = 0
            val count = n.coerceAtMost(9)
            mimicAt = t + 1f + count * CAW; mimicCount = count
            repeat(count) { i -> stage.after((i * CAW * 1000).toLong()) { stage.sfx.caw(0.9f) } }
        }
    }
    private var mimicCount = 0

    private fun wind(side: Float, t: Float, stage: Stage?) {
        if (t - gust.at in 0f..WIND / gust.speed * 0.8f) return
        gust = Gust(t, side)
        stage?.run { sfx.gust(gust.power); after((500 / gust.speed).toLong()) { sfx.rustle() } }
    }

    private fun peek(t: Float, stage: Stage) {
        if (t - peekAt in 0f..PEEK || t - wakeAt in 0f..WAKE) return
        peekAt = t
        stage.after(900) { stage.sfx.whisper() }
    }

    private fun wake(t: Float, stage: Stage) {
        if (t - wakeAt in 0f..WAKE) return
        wakeAt = t
        stage.sfx.whisper()
        stage.after((SWARM * 1000).toLong()) { if (!away(t + SWARM)) scare(t + SWARM, stage); stage.sfx.swarm() }
        stage.after(((SWARM + 0.35f) * 1000).toLong()) { stage.sfx.caw(1f) }
        stage.after(((SWARM + 2.2f) * 1000).toLong()) { stage.achieve("ravens_gaze") }
    }

    override fun hold(p: Offset, minR: Float, t: Float, stage: Stage): Boolean {
        if ((p - SUN).getDistance() > 95f) return false
        sunset(t, stage)
        return true
    }

    override fun swipe(from: Offset, to: Offset, t: Float, stage: Stage): Boolean {
        if (from.y < 1060f || to.y < 1060f || kotlin.math.abs(to.x - from.x) < 170f) return false
        wind(if (to.x > from.x) 1f else -1f, t, stage)
        return true
    }

    private fun away(t: Float) = t - scareAt in 0f..BACK

    override fun tap(p: Offset, minR: Float, t: Float, stage: Stage): Hit {
        if ((p - ravens[4].at).getDistance() < max(85f, minR) && !away(t)) { mimic(t, stage); return Hit.DONE }
        if (ravens.any { (p - it.at).getDistance() < max(it.sitting.width * 0.5f, minR) }) {
            if (away(t)) stage.sfx.caw(0.5f)
            else { scare(t, stage); stage.achieve("ravens_fly") }
            return Hit.DONE
        }
        val figure = p.y in 545f..1060f && p.x in (if (p.y < 760f) 480f else 410f)..665f
        if (figure) {
            if (t - wakeAt in 0f..WAKE) return Hit.DONE
            if (calls.hit(t)) {
                wake(t, stage)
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
        if (gustSoon.due(dt)) wind(if (Random.nextBoolean()) 1f else -1f, t, null)
        val g = gust; val gale = (t - g.at) * g.speed
        if (gale in 0f..WIND) mesh(grass, f) { i ->
            // волна бежит по траве, колосья клонятся и выпрямляются
            val x = if (g.side > 0) px[i] else base.width - px[i]
            val front = gale * 620f - 160f
            val d = x - front + (py[i] - 1040f) * (0.10f + 0.05f * g.shake)
            val width = 110f + 90f * g.power
            val push = kotlin.math.exp(-(d / width) * (d / width)) + 0.12f * g.shake * 0.6f * kotlin.math.exp(-((d + 330f) / 170f) * ((d + 330f) / 170f))
            // камни не гнутся
            var stone = 1f
            for (r in ROCKS) { val u = (px[i] - r[0]) / r[2]; val v = (py[i] - r[1]) / r[3]; stone = minOf(stone, smooth((u * u + v * v - 0.9f) / 0.8f)) }
            val hold = stone * smooth((py[i] - 1040f) / 110f) * smooth((base.height - py[i]) / 60f) * smooth(px[i] / 40f) * smooth((base.width - px[i]) / 40f)
            dx = g.side * hold * push * g.power * (46f + 10f * sin(t * 13f * g.speed + px[i] * 0.05f + g.shake))
            dy = hold * push * g.power * 14f
        }
        // минуту никто ничего не трогал: он оборачивается сам
        if (touchedAt > 0f && t - touchedAt > 60f && peeked != touchedAt) { peeked = touchedAt; peekAt = t }
        // солнце дышит жаром
        val sun = f.toScreen(256f, 898f); val r = (150f + 25f * flicker(t, 0.6f)) * f.k
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB347).copy(alpha = 0.22f), Color(0xFFFF4A1C).copy(alpha = 0.09f), Color.Transparent), sun, r), r, sun)

        val w = t - wakeAt
        val up = if (w in 0f..WAKE) smooth((w - 0.15f) / 0.9f) * (1f - smooth((w - WAKE + 1.4f) / 1.3f)) else 0f
        val q = t - peekAt
        val quiet = if (q in 0f..PEEK) smooth((q - 0.4f) / 1.8f) * (1f - smooth((q - PEEK + 1.6f) / 1.5f)) else 0f
        val turn = 0.29f * max(up, quiet) + 0.012f * sin(t * 0.7f)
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
        val shown = max(up, quiet)
        if (shown > 0.35f) gaze(f, t, ((shown - 0.35f) / 0.45f).coerceIn(0f, 1f), c, s)

        val since = t - scareAt
        ravens.forEachIndexed { i, b ->
            val out = since - 0.05f - i * 0.09f
            val back = since - 8.5f - i * 0.8f
            when {
                since !in 0f..BACK || out < 0f || back > HOME -> {
                    // передразнивает: на каждом «кар» вытягивается
                    val m = if (i == 4 && t < mimicAt) ((t - (mimicAt - mimicCount * CAW)) % CAW) / 0.35f else -1f
                    val up = if (m in 0f..1f) sin(m * PI.toFloat()) else 0f
                    if (up > 0f) sprite(b.sitting, f, b.at.x, b.y + b.sitting.height, b.sitting.width * (1f - 0.04f * up), turn = -7f * up, high = 1f + 0.16f * up)
                    else place(b.sitting, f, b.x, b.y)
                }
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
        night(f, t)
    }

    /** Солнце зашло: темнеет, и в траве один за другим загораются глаза. */
    private fun DrawScope.night(f: Fit, t: Float) {
        val s = t - sunsetAt
        if (s !in 0f..NIGHTFALL) return
        val dark = smooth(s / 3.4f) * (1f - smooth((s - NIGHTFALL + 3f) / 3f))
        val sun = f.toScreen(SUN.x, SUN.y); val r = 330f * f.k
        drawRect(Color(0xFF0A0413).copy(alpha = 0.72f * dark))
        drawCircle(Brush.radialGradient(listOf(Color(0xFF14050C).copy(alpha = 0.95f * dark), Color(0xFF14050C).copy(alpha = 0.7f * dark), Color.Transparent), sun, r), r, sun)
        LURKERS.forEachIndexed { i, e ->
            val a = smooth((s - 3.2f - i * 0.17f) / 0.5f) * (1f - smooth((s - NIGHTFALL + 3.4f + i * 0.05f) / 0.6f))
            val beat = (t + e.delay * 9f) % (2.6f + e.dur)
            val lid = if (beat < 0.2f) kotlin.math.abs(beat - 0.1f) / 0.1f else 1f
            for (j in -1..1 step 2) glowEye(f.toScreen(e.x + j * 17f * e.size, e.y), 9f * e.size * f.k, lid, a)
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

    private fun DrawScope.bird(c: Offset, k: Float, phase: Float, left: Boolean, tilt: Float, alpha: Float) = raven(fly, c, k, phase, left, tilt, alpha)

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

    override fun DrawScope.front(f: Fit, t: Float, stage: Stage) {
        swarm(t)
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
        const val NIGHTFALL = 15f
        const val CAW = 0.62f
        const val WIND = 2.6f
        const val PEEK = 6.5f
        val SUN = Offset(256f, 898f)
        val ROCKS = arrayOf(floatArrayOf(690f, 1575f, 235f, 140f), floatArrayOf(575f, 1348f, 115f, 85f), floatArrayOf(800f, 1300f, 135f, 200f), floatArrayOf(345f, 1139f, 115f, 45f))
        val LURKERS = Random(12).let { r -> List(15) { i -> Extra(110f + 720f * ((i * 0.618034f + 0.2f) % 1f), 1110f + i * 34f + r.nextFloat() * 20f, 0.55f + i / 15f * 0.8f, r.nextFloat(), r.nextFloat() * 1.8f, 0f, 1) } }
        val NECK = Offset(592f, 628f)
        val EYES = listOf(Offset(509f, 621f), Offset(525f, 632f))
        val FLOCK = Random(5).let { r -> List(11) { i -> Extra(if (i % 3 == 2) 1100f + r.nextFloat() * 200f else -200f - r.nextFloat() * 200f, -250f + r.nextFloat() * 750f, 0.26f + r.nextFloat() * 0.3f, r.nextFloat() * 0.7f, 2.2f + r.nextFloat() * 1.4f, 14f + r.nextFloat() * 6f, if (r.nextBoolean()) 1 else -1) } }
        val SWARMERS = Random(9).let { r -> List(38) { i -> Extra(0f, (i * 7 % 38) / 38f + r.nextFloat() * 0.06f, 0.34f + r.nextFloat() * 0.42f, r.nextFloat() * 0.95f, 0.9f + r.nextFloat() * 0.45f, 12f + r.nextFloat() * 6f, if (i % 2 == 0) 1 else -1) } }
    }
}
