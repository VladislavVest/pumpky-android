package com.vladislavvest.pumpky.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.vladislavvest.pumpky.L
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Светлячки слетаются со всех сторон, складываются в слово «привет», мерцают и разлетаются. */
class Swarm(val at: Float) {
    /** [x], [y] — место в слове: ширина слова 1, середина в нуле. */
    private class Dot(val x: Float, val y: Float, val from: Offset, val to: Offset, val late: Float, val phase: Float, val size: Float)

    /** Буквы одной линией, высота 1, верх в нуле. */
    private val lines: List<Path> = if (L.en) listOf(
        line(0f, -0.5f, 0f, 1f), Path().apply { moveTo(0f, 0.38f); cubicTo(0.12f, -0.08f, 0.66f, -0.1f, 0.66f, 0.42f); lineTo(0.66f, 1f) },
        line(1.15f, 0.05f, 1.15f, 1f), line(1.15f, -0.4f, 1.15f, -0.38f),
    ) else listOf(
        line(0f, 1f, 0f, 0f, 0.66f, 0f, 0.66f, 1f),
        line(1.1f, 0f, 1.1f, 1.5f), arc(1.1f, 0f, 1.82f, 1f, 200f, 320f),
        line(2.26f, 0f, 2.26f, 1f, 2.92f, 0f, 2.92f, 1f),
        line(3.36f, 1f, 3.36f, 0f), arc(3.12f, 0f, 3.86f, 0.48f, -90f, 180f), arc(3.02f, 0.48f, 3.98f, 1f, -90f, 180f),
        line(4.34f, 0.5f, 5.06f, 0.5f), arc(4.34f, 0f, 5.06f, 1f, 0f, -315f),
        line(5.36f, 0f, 6.12f, 0f), line(5.74f, 0f, 5.74f, 1f),
    )

    private val dots: List<Dot> = run {
        val spots = ArrayList<Offset>()
        for (p in lines) PathMeasure().let { m ->
            m.setPath(p, false)
            val n = (m.length / 0.135f).toInt().coerceAtLeast(1)
            for (i in 0..n) m.getPosition(m.length * i / n).let { o -> if (spots.none { (it - o).getDistance() < 0.07f }) spots += o }
        }
        val w = spots.maxOf { it.x }
        fun edge(): Offset { val a = Random.nextFloat() * 6.283f; return Offset(0.5f + 0.85f * cos(a), 0.5f + 0.75f * sin(a)) }
        val wide = if (L.en) 2.6f else w
        spots.map { Dot((it.x - w / 2) / wide, (it.y - 0.5f) / wide, edge(), edge(), Random.nextFloat(), Random.nextFloat() * 6.28f, 0.8f + 0.4f * Random.nextFloat()) }
    }

    fun over(t: Float) = t - at > LIFE

    fun DrawScope.draw(t: Float) {
        val s = t - at
        if (s !in 0f..LIFE) return
        val wide = minOf(size.width * 0.80f, 420f * density)
        val c = Offset(size.width / 2, size.height * 0.40f)
        // вокруг слова темнеет, иначе за тыквами его не прочесть
        val dusk = 0.62f * smooth((s - 1.2f) / 1.5f) * (1f - smooth((s - HOLD) / 1.5f))
        if (dusk > 0f) drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.35f to Color(0xFF050914).copy(alpha = dusk), 0.65f to Color(0xFF050914).copy(alpha = dusk), 1f to Color.Transparent, startY = c.y - wide * 0.55f, endY = c.y + wide * 0.6f), Offset(0f, c.y - wide * 0.55f), androidx.compose.ui.geometry.Size(size.width, wide * 1.15f))
        for (d in dots) {
            val come = smooth((s - d.late * 1.6f) / 2.6f); val go = smooth((s - HOLD - d.late * 1.2f) / 2.6f)
            val spot = Offset(c.x + d.x * wide + 1.3f * density * sin(t * 1.7f + d.phase), c.y + d.y * wide + 1.3f * density * sin(t * 2.1f + d.phase * 2))
            val a = Offset(d.from.x * size.width, d.from.y * size.height); val b = Offset(d.to.x * size.width, d.to.y * size.height)
            // летят не по прямой, а петляя
            val loose = (1f - come) + go
            val p = a + (spot - a) * come + (b - spot) * go + Offset(26f * sin(t * 2.3f + d.phase), 22f * sin(t * 2.9f + d.phase * 3)) * (density * loose.coerceIn(0f, 1f))
            val glow = (0.62f + 0.38f * sin(t * 3.1f + d.phase)) * smooth(s / 0.8f) * (1f - smooth((s - LIFE + 1f) / 1f))
            val r = 2.3f * density * d.size; val halo = r * 4.2f
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB142).copy(alpha = 0.42f * glow), Color(0xFFFFB142).copy(alpha = 0.10f * glow), Color.Transparent), p, halo), halo, p)
            drawCircle(Color(0xFFFFF1B8).copy(alpha = glow), r, p)
        }
    }

    private companion object {
        const val HOLD = 11f
        const val LIFE = 15f
        fun line(vararg p: Float) = Path().apply { moveTo(p[0], p[1]); for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1]) }
        fun arc(l: Float, t: Float, r: Float, b: Float, start: Float, sweep: Float) = Path().apply { addArc(Rect(l, t, r, b), start, sweep) }
    }
}
