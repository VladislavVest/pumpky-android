package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.Jokes
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Ведьма на метле, общая для леса и избушки. Каждый раз летит иначе. Нажмёшь на неё — расхохочется,
 * вспыхнет одним из цветов и осыплется пеплом.
 */
class Witch(private val res: Resources) {
    /** Точка пути: где, какого размера. */
    class Way(val x: Float, val y: Float, val w: Float)

    private class Pic(val bmp: Bitmap) { val img = bmp.asImageBitmap() }
    private fun pic(id: Int) = Pic(BitmapFactory.decodeResource(res, id))
    private val flying by lazy { pic(R.drawable.witch_fly) }
    private val mocking by lazy { listOf(pic(R.drawable.witch_laugh), pic(R.drawable.witch_point)) }

    private var way = emptyList<Way>()
    private var from = -100f
    private var seconds = 1f
    private var bob = 0f
    /** Путь с мёртвой петлёй: летит вверх ногами, а не разворачивается. */
    private var stunt = false
    private var side = 1f

    // попались
    private var hitAt = -100f
    private var hitPlace = Offset.Zero
    private var hitW = 0f
    private var face: Pic? = null
    private var glow = COLORS[0]
    private var ash = emptyList<Ash>()

    /** Крошка пепла: место в картинке (0 — середина низа, доли ширины), цвет, когда оторвётся и как полетит. */
    private class Ash(val x: Float, val y: Float, val c: Color, val go: Float, val vx: Float, val fall: Float, val d: Float, val phase: Float)

    fun busy(t: Float) = t - from in 0f..seconds || t - hitAt in 0f..GONE

    fun launch(t: Float, points: List<Way>, secs: Float, loop: Boolean = false) {
        way = even(points); from = t; seconds = secs; stunt = loop; hitAt = -100f
        side = if (points.last().x >= points.first().x) 1f else -1f
        bob = Random.nextFloat() * 6f
        flying
    }

    private fun at(t: Float): Way {
        val u = ((t - from) / seconds).coerceIn(0f, 1f) * (way.size - 1)
        val i = min(way.size - 2, u.toInt()); val v = u - i
        val a = way[i]; val b = way[i + 1]
        return Way(a.x + (b.x - a.x) * v, a.y + (b.y - a.y) * v + a.w * 0.045f * sin(t * 2.4f + bob), a.w + (b.w - a.w) * v)
    }

    /** [say] — сказать текст с такой-то секунды над точкой экрана. */
    fun tap(p: Offset, minR: Float, t: Float, stage: Stage, say: (String, Float, (Fit) -> Offset) -> Unit): Boolean {
        if (t - hitAt in 0f..GONE) return hypot(p.x - hitPlace.x, p.y - hitPlace.y) < hitW * 0.6f
        if (t - from !in 0f..seconds) return false
        val c = at(t)
        if (hypot(p.x - c.x, p.y - c.y) > max(c.w * 0.55f, minR * 1.8f)) return false
        hitAt = t; from = -100f
        hitPlace = Offset(c.x, c.y); hitW = max(c.w * 0.85f, minR * 4f)
        face = mocking.random(); glow = COLORS.random(); ash = crumbs(face!!.bmp)
        stage.sfx.laugh(); stage.bump("witch")
        val at = Offset(c.x, c.y - hitW * 0.5f)
        say(Jokes.next(Jokes.Kind.WITCH), t + 0.7f) { it.toScreen(at.x, at.y) }
        stage.after((BURN * 1000).toLong()) { stage.sfx.ash() }
        return true
    }

    /** Разбираем картинку на крошки. Осыпается с макушки. */
    private fun crumbs(b: Bitmap): List<Ash> {
        val step = max(4, sqrt(b.width * b.height / 1500f).toInt())
        val out = ArrayList<Ash>()
        for (y in step / 2 until b.height step step) for (x in step / 2 until b.width step step) {
            val p = b.getPixel(x, y)
            if (p ushr 24 < 110) continue
            out += Ash(
                (x + (Random.nextFloat() - 0.5f) * step) / b.width - 0.5f, y / b.width.toFloat() - b.height / b.width.toFloat() / 2, Color(p),
                0.9f * y / b.height + Random.nextFloat() * 0.55f, (Random.nextFloat() - 0.5f) * 0.5f, 0.7f + Random.nextFloat() * 0.9f, step * 1.35f / b.width * (0.6f + Random.nextFloat() * 0.6f), Random.nextFloat() * 6.3f,
            )
        }
        return out
    }

    fun DrawScope.draw(f: Fit, t: Float) {
        if (t - from in 0f..seconds) fly(f, t)
        if (t - hitAt in 0f..GONE) burn(f, t - hitAt, t)
    }

    private fun DrawScope.fly(f: Fit, t: Float) {
        val u = (t - from) / seconds
        val c = at(t); val a = at(t - 0.06f); val b = at(t + 0.06f)
        val dx = b.x - a.x; val dy = b.y - a.y; val len = hypot(dx, dy) + 0.01f
        val alpha = smooth(u / 0.04f) * smooth((1f - u) / 0.04f)
        val mid = f.toScreen(c.x, c.y)
        val turn: Float; val wide: Float
        if (stunt) { turn = Math.toDegrees(kotlin.math.atan2(dy * side, dx * side).toDouble()).toFloat(); wide = side }
        else {
            // разворачивается не рывком, а боком
            val s = (dx / len * 2.2f).coerceIn(-1f, 1f)
            wide = if (abs(s) < 0.12f) 0.12f * (if (s < 0) -1f else 1f) else s
            turn = (if (s < 0) -1f else 1f) * (28f * dy / len - 5f)
        }
        // искры за метлой
        repeat(11) { i ->
            val s = (t * 1.3f + i / 11f) % 1f
            val back = at(max(from, t - 0.10f - 0.55f * s))
            val p = f.toScreen(back.x - dx / len * back.w * 0.32f, back.y - dy / len * back.w * 0.32f + back.w * (0.14f + 0.12f * s + 0.05f * sin(i * 2.1f + t * 3f)))
            drawCircle(Color(0xFFFFB84D).copy(alpha = 0.8f * (1f - s) * alpha), 0.011f * c.w * (1.2f - s) * f.k, p)
        }
        picture(flying, mid, c.w * f.k, turn, wide, alpha, Living.NIGHT)
    }

    private fun DrawScope.picture(p: Pic, c: Offset, w: Float, turn: Float, wide: Float, a: Float, tint: ColorFilter?) {
        if (a < 0.01f) return
        val h = w * p.img.height / p.img.width
        rotate(turn, c) { scale(wide, 1f, c) { drawImage(p.img, dstOffset = IntOffset((c.x - w / 2).toInt(), (c.y - h / 2).toInt()), dstSize = IntSize(w.toInt(), h.toInt()), alpha = min(1f, a), colorFilter = tint) } }
    }

    /** Хохочет в цветном огне, потом превращается в пепел и осыпается. */
    private fun DrawScope.burn(f: Fit, s: Float, t: Float) {
        val pic = face ?: return
        val c = f.toScreen(hitPlace.x, hitPlace.y); val w = hitW * f.k
        // одна мягкая вспышка на весь лес: частые вредны для глаз
        drawRect(glow.copy(alpha = 0.18f * smooth(s / 0.08f) * (1f - smooth((s - 0.10f) / 0.7f))))
        val fire = smooth(s / 0.12f) * (1f - smooth((s - BURN) / 1.3f)) * (0.85f + 0.15f * sin(t * 23f))
        val r = w * (0.75f + 0.45f * smooth(s / 0.25f))
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f * fire), glow.copy(alpha = 0.60f * fire), glow.copy(alpha = 0.16f * fire), Color.Transparent), c, r), r, c)
        val shake = Offset(sin(t * 41f), cos(t * 37f)) * (w * 0.008f)
        val grow = 0.72f + 0.28f * smooth(s / 0.22f)
        picture(pic, c + shake, w * grow, 2.5f * sin(t * 19f), 1f, smooth(s / 0.10f) * (1f - smooth((s - BURN + 0.05f) / 0.35f)), null)
        // языки цветного огня
        if (fire > 0.02f) repeat(18) { i ->
            val v = (t * (0.9f + 0.07f * (i % 5)) + i * 0.137f) % 1f
            val x = c.x + w * 0.42f * sin(i * 2.4f) * (1f - 0.4f * v) + w * 0.03f * sin(t * 9f + i); val y = c.y + w * (0.38f - 0.95f * v)
            val d = w * 0.10f * (1f - v)
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.6f * fire * (1f - v)), glow.copy(alpha = 0.7f * fire * (1f - v)), Color.Transparent), Offset(x, y), d + 1f), d + 1f, Offset(x, y))
        }
        if (s < BURN - 0.05f) return
        for (e in ash) {
            val q = s - BURN - e.go * 0.9f
            val v = max(0f, q)
            val life = 1f - smooth((v - 1.3f * e.fall) / 1.1f)
            if (life < 0.01f) continue
            val x = c.x + w * (e.x + e.vx * v * 0.55f + 0.035f * min(1f, v) * sin(v * 4f + e.phase))
            val y = c.y + w * (e.y + (0.10f * v + 0.34f * v * v) * e.fall)
            // занимается по краю цветом, потом остывает в серый
            val hot = smooth((q + 0.16f) / 0.16f) * (1f - smooth(v / 0.4f)) * (0.35f + 0.65f * (e.phase / 6.3f))
            val col = lerp(lerp(e.c, GREY, smooth((q + 0.4f) / 0.7f)), glow, hot * 0.85f)
            val d = w * e.d * (1f - 0.45f * smooth(v / 2f))
            drawRect(col.copy(alpha = life * smooth((s - BURN + 0.05f) / 0.12f)), Offset(x - d / 2, y - d / 2), Size(d, d))
        }
    }

    companion object {
        /** Сколько горит, прежде чем осыпаться, и когда всё закончилось. */
        private const val BURN = 1.15f
        private const val GONE = 6f
        private val GREY = Color(0xFF3A3638)
        private val COLORS = listOf(Color(0xFF4BE35A), Color(0xFFFF3B2E), Color(0xFFA64DFF))

        /** Сглаживаем путь и расставляем точки так, чтобы скорость была ровной. */
        private fun even(p: List<Way>): List<Way> {
            val fine = ArrayList<Way>()
            for (i in 0 until p.size - 1) {
                val a = p[max(0, i - 1)]; val b = p[i]; val c = p[i + 1]; val d = p[min(p.size - 1, i + 2)]
                for (k in 0 until 24) {
                    val u = k / 24f
                    fun g(a: Float, b: Float, c: Float, d: Float) = 0.5f * (2 * b + (c - a) * u + (2 * a - 5 * b + 4 * c - d) * u * u + (3 * b - a - 3 * c + d) * u * u * u)
                    fine += Way(g(a.x, b.x, c.x, d.x), g(a.y, b.y, c.y, d.y), g(a.w, b.w, c.w, d.w).coerceAtLeast(8f))
                }
            }
            fine += p.last()
            // маленькая — значит далеко, на экране движется медленнее
            val len = FloatArray(fine.size)
            for (i in 1 until fine.size) len[i] = len[i - 1] + hypot(fine[i].x - fine[i - 1].x, fine[i].y - fine[i - 1].y) / (60f + (fine[i].w + fine[i - 1].w) / 2)
            var j = 0
            return List(180) { n ->
                val want = len.last() * n / 179f
                while (j < fine.size - 2 && len[j + 1] < want) j++
                val v = ((want - len[j]) / (len[j + 1] - len[j]).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
                val a = fine[j]; val b = fine[j + 1]
                Way(a.x + (b.x - a.x) * v, a.y + (b.y - a.y) * v, a.w + (b.w - a.w) * v)
            }
        }

        /** Круг для мёртвой петли, вставка в путь. [side] — куда летит. */
        private fun ring(x: Float, y: Float, r: Float, w: Float, side: Float) = List(9) { i ->
            val g = 2 * PI.toFloat() * i / 8
            Way(x + side * r * sin(g) + side * 26f * i, y - r + r * cos(g), w)
        }

        private fun r(a: Float, b: Float) = a + Random.nextFloat() * (b - a)

        /** Случайный полёт через небо шириной [width], луна в [moon]. */
        fun cross(width: Float, moon: Offset, side: Float, launch: (List<Way>, Float, Boolean) -> Unit) {
            val a = if (side > 0) -260f else width + 260f; val b = width - a
            fun x(u: Float) = a + (b - a) * u
            val y = moon.y + r(-90f, 150f); val w = r(190f, 330f)
            when (Random.nextInt(6)) {
                // мимо луны, выше или ниже
                0 -> launch(listOf(Way(x(0f), y + r(-60f, 180f), w), Way(x(0.5f), moon.y + r(-30f, 40f), w * 1.05f), Way(x(1f), y + r(-200f, 60f), w)), r(4.6f, 7.5f), false)
                // мёртвая петля
                1 -> { val cx = x(r(0.38f, 0.55f)); val rr = r(120f, 175f); val cy = y + 190f; launch(listOf(Way(x(0f), cy + r(-50f, 60f), w), Way(x(0.2f), cy, w)) + ring(cx, cy, rr, w * 0.95f, side) + listOf(Way(x(0.86f), cy - 20f, w), Way(x(1f), cy - r(40f, 200f), w)), r(6.2f, 7.8f), true) }
                // волнами
                2 -> { val h = r(70f, 150f); launch(List(8) { i -> Way(x(i / 7f), y + 60f + h * (if (i % 2 == 0) 1f else -1f), w) }, r(5.6f, 7.6f), false) }
                // издалека прямо на нас
                3 -> launch(listOf(Way(moon.x - side * 60f, moon.y + 20f, 24f), Way(moon.x + side * 40f, moon.y - 40f, 60f), Way(x(0.35f), moon.y + 190f, 170f), Way(x(0.7f), moon.y + 420f, 400f), Way(x(1.15f), moon.y + 330f, 640f)), r(4.4f, 5.6f), false)
                // кружит у луны: то дальше, то ближе
                4 -> { val turns = 9; launch(listOf(Way(x(0f), y, w)) + List(turns) { i -> val g = i * PI.toFloat() / 2; Way(moon.x + side * 260f * -cos(g), moon.y + 45f * sin(g) + 12f * i, w * (0.72f + 0.26f * sin(g))) } + Way(x(1f), y - 160f, w), r(8f, 9.6f), false) }
                // ныряет к земле и взмывает
                else -> launch(listOf(Way(x(0f), moon.y - 160f, w * 0.8f), Way(x(0.3f), moon.y + 120f, w), Way(x(0.55f), moon.y + r(420f, 620f), w * 1.25f), Way(x(0.8f), moon.y + 150f, w), Way(x(1f), moon.y - 330f, w * 0.75f)), r(4.8f, 6.6f), false)
            }
        }

        /** Из трубы в [pipe]: вырывается маленькой и улетает каждый раз по-своему. */
        fun chimney(width: Float, pipe: Offset, moon: Offset, launch: (List<Way>, Float, Boolean) -> Unit) {
            val out = listOf(Way(pipe.x, pipe.y + 30f, 46f), Way(pipe.x + r(-14f, 14f), pipe.y - 60f, 80f))
            val w = r(190f, 300f)
            when (Random.nextInt(4)) {
                0 -> launch(out + listOf(Way(moon.x + 240f, moon.y - 30f, w * 0.8f), Way(moon.x, moon.y + r(-30f, 40f), w), Way(-280f, moon.y + r(-80f, 160f), w)), r(4.2f, 5.6f), false)
                1 -> launch(out + listOf(Way(pipe.x - 120f, 70f, w * 0.7f), Way(pipe.x + 60f, 40f, w * 0.8f), Way(pipe.x + 190f, 160f, w * 0.9f), Way(width + 260f, r(150f, 420f), w * 1.2f)), r(4.4f, 5.6f), false)
                // круг над крышей
                2 -> launch(out + listOf(Way(420f, 80f, w * 0.7f), Way(250f, 260f, w), Way(470f, 400f, w * 1.15f), Way(800f, 270f, w), Way(640f, 90f, w * 0.75f), Way(300f, 60f, w * 0.7f), Way(-260f, 180f, w)), r(7.4f, 9f), false)
                // прямо в экран
                else -> launch(out + listOf(Way(pipe.x - 150f, 100f, 130f), Way(420f, 330f, 260f), Way(300f, 760f, 480f), Way(-420f, 1000f, 760f)), r(4.4f, 5.4f), false)
            }
        }
    }
}
