package com.vladislavvest.pumpky.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** Новогодний салют над лесом: 31 декабря, 1 и 2 января. */
object NewYear {
    /** Проверка приколов: праздник сейчас. */
    var forced = false
    fun party(d: LocalDate = LocalDate.now()): Boolean = forced || d.monthValue == 12 && d.dayOfMonth == 31 || d.monthValue == 1 && d.dayOfMonth <= 2
    /** Какой год встречаем. */
    fun year(d: LocalDate = LocalDate.now()): Int = if (d.monthValue >= 7) d.year + 1 else d.year
}

/** Залпы: каждая ракета взлетает, раскрывается и гаснет. Всё считается от времени, хранить искры не нужно. */
class Salute {
    /** [x], [y] — где раскроется, доли экрана. [kind]: шар, кольцо, ива, тыква или цифры. */
    private class Shell(val at: Float, val x: Float, val y: Float, val kind: Int, val c: Pair<Color, Color>, val r: Float, val seed: Int, val digits: List<Offset>? = null) {
        val life = if (kind == DIGITS) 5.5f else LIFE
        val end = at + RISE + life
    }
    private var shells = listOf<Shell>()
    private val soon = Chance(35f, 80f)
    private var boomAt = -100f

    fun busy(t: Float) = shells.any { t < it.end }

    /** Обычный залп: три–шесть ракет подряд. */
    fun volley(t: Float, stage: Stage) = fire(t, 3 + Random.nextInt(4), t, stage)

    /** Большой салют: волна за волной, а в конце над лесом загорается год. */
    fun show(t: Float, stage: Stage) {
        shells = emptyList()
        for (w in 0..3) fire(t + w * 4.2f, 5 + w, t, stage)
        // год ждёт, пока погаснет последняя ракета, и загорается в чистом небе
        val last = shells.maxOf { it.at } + 2.6f
        shells = shells + Shell(last, 0.5f, 0.275f, DIGITS, Color(0xFFFFE9A8) to Color(0xFFFFB142), 0.41f, 1, digits(NewYear.year()))
        boom(last + RISE, t, stage)
    }

    /** Нажали на небо: ракета летит туда. */
    fun at(x: Float, y: Float, t: Float, stage: Stage) {
        if (shells.count { t < it.at + RISE } > 4) return
        shells = shells.filter { t < it.end } + Shell(t, x, y, Random.nextInt(4), COLORS.random(), 0.17f + 0.09f * Random.nextFloat(), Random.nextInt(1000))
        boom(t + RISE, t, stage)
    }

    private fun fire(from: Float, n: Int, now: Float, stage: Stage) {
        var s = from
        val fresh = List(n) { i ->
            s += if (i == 0) 0f else 0.3f + 0.6f * Random.nextFloat()
            // по очереди слева, справа и в середине, чтобы не ложились друг на друга
            val x = listOf(0.24f, 0.74f, 0.5f)[i % 3] + 0.16f * (Random.nextFloat() - 0.5f)
            Shell(s, x, 0.10f + 0.20f * Random.nextFloat(), if (Random.nextInt(6) == 0) PUMPKIN else Random.nextInt(3), COLORS.random(), 0.17f + 0.13f * Random.nextFloat(), Random.nextInt(1000))
        }
        shells = shells.filter { now < it.end } + fresh
        boom(from + RISE, now, stage)
    }

    /** Далёкий глухой раскат, один на залп: частые хлопки надоедают. */
    private fun boom(at: Float, now: Float, stage: Stage) {
        if (at - boomAt < 6f) return
        boomAt = at
        stage.after(((at - now) * 1000).toLong().coerceAtLeast(0) + 350) { stage.sfx.salute() }
    }

    /** Сам себе хозяин: раз в минуту-другую залп, пока праздник. */
    fun tick(t: Float, dt: Float, stage: Stage) { if (soon.due(dt) && !busy(t)) volley(t, stage) }

    /** [sky] — где видно небо: искры гаснут за деревьями. */
    fun DrawScope.draw(t: Float, sky: ImageBitmap?, f: Fit) {
        if (!busy(t)) return
        drawIntoCanvas { c ->
            c.saveLayer(Rect(Offset.Zero, size), Paint().apply { blendMode = BlendMode.Plus })
            shells.forEach { if (it.kind != DIGITS) shell(it, t - it.at) }
            if (sky != null) drawImage(sky, dstOffset = IntOffset(f.left.toInt(), f.top.toInt()), dstSize = IntSize(f.width.toInt() + 1, f.height.toInt() + 1), blendMode = BlendMode.DstIn)
            c.restore()
        }
        // год виден целиком, даже если перед небом стоит избушка
        shells.forEach { if (it.kind == DIGITS) shell(it, t - it.at) }
    }

    private fun DrawScope.shell(s: Shell, u: Float) {
        if (u !in 0f..RISE + s.life) return
        val o = Offset(s.x * size.width, s.y * size.height)
        if (u < RISE) {
            // хвост ракеты
            fun way(v: Float) = (1f - v.coerceIn(0f, 1f)).let { q -> Offset(o.x + (s.x - 0.5f) * size.width * 0.12f * q + 3f * density * sin(v * 21f + s.seed), o.y + size.height * 0.5f * q * q) }
            val v = u / RISE; val a = way(v); val b = way(v - 0.14f)
            drawLine(Brush.linearGradient(listOf(Color.Transparent, Color(0xFFFFD9A0).copy(alpha = 0.75f)), b, a), b, a, 2f * density, StrokeCap.Round)
            return
        }
        val v = u - RISE
        val rad = s.r * size.width
        // вспышка подсвечивает облака
        val flash = exp(-v * 2.6f)
        drawCircle(Brush.radialGradient(listOf(s.c.first.copy(alpha = 0.42f * flash), s.c.second.copy(alpha = 0.13f * flash), Color.Transparent), o, rad * 2.1f), rad * 2.1f, o)
        val fade = 1f - smooth((v - s.life * 0.45f) / (s.life * 0.55f))
        fun reach(w: Float) = 1f - exp(-3.4f * w.coerceAtLeast(0f))
        fun fall(w: Float) = rad * (when (s.kind) { WILLOW -> 0.34f; DIGITS -> 0.012f; else -> 0.10f }) * w * w
        fun spark(dx: Float, dy: Float, i: Int, tail: Float) {
            val a = Offset(o.x + dx * rad * reach(v), o.y + dy * rad * reach(v) + fall(v))
            val w = (v - tail).coerceAtLeast(0f)
            val b = Offset(o.x + dx * rad * reach(w), o.y + dy * rad * reach(w) + fall(w))
            // в конце искры мерцают вразнобой
            val tw = if (v > 1.0f) 0.55f + 0.45f * sin(v * 23f + i * 2.7f) else 1f
            val c = if (i % 3 == 0) s.c.second else s.c.first
            val big = if (s.kind == DIGITS) 1.5f else 1f
            drawCircle(c.copy(alpha = 0.22f * fade * tw), 4.2f * big * density, a)
            drawLine(c.copy(alpha = 0.8f * fade * tw), b, a, 2.4f * density, StrokeCap.Round)
            drawCircle(Color.White.copy(alpha = 0.9f * fade * tw), 1.3f * big * density, a)
        }
        when (s.kind) {
            RING -> repeat(30) { i -> val g = i * 2 * PI.toFloat() / 30; spark(cos(g), 0.42f * sin(g) + 0.18f * cos(g), i, 0.11f) }
            PUMPKIN -> FACE.forEachIndexed { i, p -> spark(p.x, p.y, i, 0.07f) }
            DIGITS -> s.digits?.forEachIndexed { i, p -> spark(p.x, p.y, i, 0.05f) }
            else -> repeat(if (s.kind == WILLOW) 34 else 54) { i ->
                // точки на шаре, повёрнутом к нам
                val h = 1f - 2f * (i + 0.5f) / 54f; val g = i * 2.39996f + s.seed; val q = kotlin.math.sqrt((1f - h * h).coerceAtLeast(0f))
                spark(q * cos(g), if (s.kind == WILLOW) -0.35f + 0.7f * h else h, i, if (s.kind == WILLOW) 0.34f else 0.13f)
            }
        }
    }

    companion object {
        private const val RISE = 1.1f
        private const val LIFE = 2.9f
        private const val RING = 1
        private const val WILLOW = 2
        private const val PUMPKIN = 3
        private const val DIGITS = 4
        private val COLORS = listOf(
            Color(0xFFFFC46B) to Color(0xFFFF7A2F), Color(0xFF9FE8FF) to Color(0xFF4C9BFF), Color(0xFFFF9BC4) to Color(0xFFFF4F7E),
            Color(0xFFB9FFB0) to Color(0xFF43D67C), Color(0xFFE2B8FF) to Color(0xFF9A63FF), Color(0xFFFFF0B8) to Color(0xFFFFC93C),
        )

        /** Тыква с глазами и улыбкой из искр. */
        private val FACE: List<Offset> = buildList {
            repeat(34) { i -> val g = i * 2 * PI.toFloat() / 34; add(Offset(cos(g), 0.80f * sin(g) * (1f - 0.06f * cos(4 * g)))) }
            add(Offset(0.02f, -0.92f)); add(Offset(0.07f, -1.05f)); add(Offset(0.16f, -1.14f))
            for (side in intArrayOf(-1, 1)) { add(Offset(side * 0.40f, -0.34f)); add(Offset(side * 0.54f, -0.10f)); add(Offset(side * 0.26f, -0.10f)); add(Offset(side * 0.40f, -0.10f)) }
            for (i in 0..8) { val x = -0.52f + 0.13f * i; add(Offset(x, 0.24f + 0.26f * (1f - (x / 0.52f) * (x / 0.52f)) + (if (i % 2 == 1) -0.07f else 0f))) }
        }

        /** Цифры отрезками: у каждой ширина 0.6 и высота 1. */
        private val STROKES = mapOf(
            '0' to "abcdef", '1' to "bc", '2' to "abged", '3' to "abgcd", '4' to "fgbc", '5' to "afgcd", '6' to "afgedc", '7' to "abc", '8' to "abcdefg", '9' to "abcdfg",
        )
        private val PARTS = mapOf(
            'a' to (Offset(0f, 0f) to Offset(1f, 0f)), 'b' to (Offset(1f, 0f) to Offset(1f, 0.5f)), 'c' to (Offset(1f, 0.5f) to Offset(1f, 1f)), 'd' to (Offset(0f, 1f) to Offset(1f, 1f)),
            'e' to (Offset(0f, 0.5f) to Offset(0f, 1f)), 'f' to (Offset(0f, 0f) to Offset(0f, 0.5f)), 'g' to (Offset(0f, 0.5f) to Offset(1f, 0.5f)),
        )

        fun digits(year: Int): List<Offset> {
            val text = year.toString(); val wide = text.length * 0.6f + (text.length - 1) * 0.24f
            val out = ArrayList<Offset>()
            text.forEachIndexed { n, ch ->
                val x0 = n * 0.84f - wide / 2
                for (part in STROKES[ch].orEmpty()) { val (a, b) = PARTS.getValue(part); for (i in 0..6) { val p = a + (b - a) * (i / 6f); val q = Offset(x0 + p.x * 0.6f, p.y - 0.5f); if (out.none { (it - q).getDistance() < 0.04f }) out += q } }
            }
            // во весь радиус по ширине
            return out.map { Offset(it.x * 2f / wide, it.y * 2f / wide) }
        }
    }
}
