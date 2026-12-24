package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.vladislavvest.pumpky.R
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** Одна молния: каждый раз другая форма, место и яркость. [power] 0..1. */
class Bolt(val start: Float, rnd: Random = Random.Default) {
    val power = rnd.nextFloat()
    /** Гром догоняет свет: яркая молния ближе, гремит раньше. */
    val thunderAfterMs = (120 + (1f - power) * 650 + rnd.nextInt(120)).toLong()
    private val second = 0.13f + rnd.nextFloat() * 0.13f
    private val secondK = 0.35f + rnd.nextFloat() * 0.5f
    private val tint = listOf(Color(0xFFF4F8FF), Color(0xFFDCE8FF), Color(0xFFE9E1FF)).random(rnd)
    /** Ветки в долях экрана: первая — ствол. */
    private val branches: List<Pair<List<Offset>, Float>> = buildList {
        val trunk = walk(Offset(0.12f + rnd.nextFloat() * 0.76f, -0.01f), 0.36f + rnd.nextFloat() * 0.2f, 0.085f, 26, rnd)
        add(trunk to 1f)
        repeat(2 + rnd.nextInt(4)) {
            val from = trunk[3 + rnd.nextInt(trunk.size - 5)]
            add(walk(from, 0.08f + rnd.nextFloat() * 0.14f, 0.09f, 13, rnd, (if (rnd.nextBoolean()) 1 else -1) * (0.10f + rnd.nextFloat() * 0.2f)) to 0.45f)
        }
    }

    private fun walk(from: Offset, len: Float, jag: Float, n: Int, rnd: Random, drift: Float = (rnd.nextFloat() - 0.5f) * 0.3f): List<Offset> {
        var p = from
        return listOf(p) + List(n) { p = Offset(p.x + drift / n + (rnd.nextFloat() - 0.5f) * jag, p.y + len / n * (0.6f + rnd.nextFloat() * 0.8f)); p }
    }

    /** Свет: удар, короткий провал, второй удар послабее, угасание. */
    fun light(t: Float): Float {
        val dt = t - start
        if (dt < 0f || dt > LIFE) return 0f
        fun hit(at: Float, k: Float) = if (dt < at) 0f else k * minOf(1f, (dt - at) / 0.035f) * exp(-(dt - at) * 7.5f)
        return minOf(1f, hit(0f, 1f) + hit(second, secondK))
    }

    fun DrawScope.drawBolt(t: Float) {
        val l = light(t)
        if (l < 0.03f) return
        branches.forEach { (pts, k) ->
            val path = Path().apply { pts.forEachIndexed { i, o -> if (i == 0) moveTo(o.x * size.width, o.y * size.height) else lineTo(o.x * size.width, o.y * size.height) } }
            val w = (1.3f + 1.7f * power) * density * (0.5f + 0.5f * k)
            fun line(m: Float, c: Color) = drawPath(path, c, style = Stroke(w * m, cap = StrokeCap.Round, join = StrokeJoin.Round))
            line(9f, Color(0xFF8FB4FF).copy(alpha = 0.10f * l * k)); line(4.5f, Color(0xFFB9D0FF).copy(alpha = 0.22f * l * k)); line(1f, Color.White.copy(alpha = l * (0.4f + 0.6f * k)))
        }
    }

    /** Вспышка на весь экран поверх всего. */
    fun DrawScope.drawFlash(t: Float) {
        val a = light(t) * (0.22f + 0.63f * power)
        if (a > 0.01f) drawRect(tint.copy(alpha = a))
    }

    companion object { const val LIFE = 1.1f }
}

/**
 * Призрак: картинка на гибкой сетке, поэтому покров и рукава колышутся по-настоящему.
 * Выплывает из-за деревьев, приближается и тает. [u] 0..1 — его путь.
 */
class GhostFigure(res: Resources) {
    private val image: Bitmap = BitmapFactory.decodeResource(res, R.drawable.ghost)
    private val verts = FloatArray((COLS + 1) * (ROWS + 1) * 2)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun DrawScope.draw(u: Float, t: Float) {
        if (u <= 0f || u >= 1f) return
        val show = when { u < 0.25f -> u / 0.25f; u > 0.74f -> (1f - u) / 0.26f; else -> 1f }.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        // мерцает, будто то здесь, то нет
        val a = show * (0.84f + 0.08f * sin(t * 4.3f) + 0.05f * sin(t * 11.7f))
        val near = u * u * (3 - 2 * u)
        val w = size.width * (0.36f + 0.50f * near)
        val h = w * image.height / image.width
        val c = Offset(size.width * (0.78f - 0.28f * near + 0.03f * sin(t * 1.1f)), size.height * (0.36f + 0.03f * near) + w * 0.035f * sin(t * 1.7f))

        val halo = w * 0.95f
        drawCircle(Brush.radialGradient(listOf(Color(0xFF9FC4F5).copy(alpha = 0.20f * a), Color(0xFF9FC4F5).copy(alpha = 0.07f * a), Color.Transparent), c, halo), halo, c)

        // уходя, вытягивается вверх, как дым
        val leave = ((u - 0.74f) / 0.26f).coerceIn(0f, 1f)
        var k = 0
        for (j in 0..ROWS) for (i in 0..COLS) {
            val x = i / COLS.toFloat() - 0.5f
            val y = j / ROWS.toFloat()
            val loose = ((y - 0.24f) / 0.76f).coerceIn(0f, 1f) // голова держится, подол свободен
            val side = kotlin.math.abs(x) * 2f
            val dx = 0.030f * sin(t * 1.0f + y * 2f) + loose * loose * (0.085f * sin(t * 1.7f - y * 6f) + 0.035f * sin(t * 3.1f - y * 11f + x * 9f)) +
                loose * side * 0.03f * sin(t * 2.2f + x * 5f)
            val dy = loose * 0.018f * sin(t * 2.4f + x * 12f) - leave * leave * (0.10f + 0.12f * (1f - y))
            verts[k++] = c.x + (x * (1f + 0.10f * leave) + dx) * w
            verts[k++] = c.y + (y - 0.34f + dy) * h
        }
        drawIntoCanvas {
            // слабый отстающий след, потом сам призрак
            paint.alpha = (255 * a * 0.16f).toInt()
            it.nativeCanvas.save(); it.nativeCanvas.translate(w * 0.045f * sin(t * 0.8f), -h * 0.012f)
            it.nativeCanvas.drawBitmapMesh(image, COLS, ROWS, verts, 0, null, 0, paint)
            it.nativeCanvas.restore()
            paint.alpha = (255 * a * 0.92f).toInt()
            it.nativeCanvas.drawBitmapMesh(image, COLS, ROWS, verts, 0, null, 0, paint)
        }
    }

    private companion object { const val COLS = 12; const val ROWS = 22 }
}
