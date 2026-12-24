package com.vladislavvest.pumpky.ui

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Капля на стекле. Размеры и скорости в dp, как в Pumpky для компьютера. */
class Drop {
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
    var r = 0f
    var look = 0
    var alpha = 1f
    var stick = 0f
    var sliding = false
    var gravity = 0f
    var phase = 0f; var freq = 0f; var amp = 0f
    /** Куда каплю тянет вбок: меняется по дороге, поэтому путь у каждой свой. */
    var lean = 0f; var leanFor = 0f
    var sinceBead = 0f; var nextBead = 0f
    var age = 0f
    val trail = ArrayDeque<Offset>()
}

/** След: мелкие бусинки, которые остаются за каплей и высыхают. */
class Bead(val x: Float, val y: Float, val r: Float, val look: Int, val life: Float) { var age = 0f }

/**
 * Дождь на стекле: капли висят, срываются, виляют, останавливаются, сливаются с теми, что на пути,
 * и оставляют за собой след.
 */
class Rain(private val rnd: Random = Random.Default) {
    val drops = ArrayList<Drop>()
    val beads = ArrayList<Bead>()
    private class Streak(rnd: Random, k: Float) {
        val x = rnd.nextFloat() * 1.25f
        val len = 45f + rnd.nextFloat() * (65f + k * 60f)
        val dur = 1.05f - k * 0.45f + rnd.nextFloat() * 0.5f
        val shift = rnd.nextFloat() * 3f
        val w = 0.7f + rnd.nextFloat() * (0.8f + k * 0.8f)
        val a = 0.10f + k * 0.16f + rnd.nextFloat() * 0.09f
        val slant = 0.10f + rnd.nextFloat() * 0.09f
    }
    private var streaks = emptyList<Streak>()
    private var power = -1

    private fun rf(a: Float, b: Float) = a + rnd.nextFloat() * (b - a)

    private fun spawn(d: Drop, w: Float, h: Float, k: Float, first: Boolean) {
        val big = rnd.nextFloat() < 0.22f + k * 0.14f
        val tiny = !big && rnd.nextFloat() < 0.5f
        d.r = if (big) rf(5.6f, 8.6f + k * 1.8f) else if (tiny) rf(1.3f, 2.7f) else rf(3f, 5.4f)
        d.x = rf(4f, w - 4f)
        d.y = if (first) rf(0f, h * 0.95f) else rf(-6f, h * 0.7f)
        d.vx = 0f; d.vy = 0f; d.sliding = false
        d.look = rnd.nextInt(LOOKS)
        d.alpha = if (tiny) rf(0.45f, 0.75f) else rf(0.8f, 1f)
        d.gravity = if (big) rf(125f, 295f + k * 140f) else rf(42f, 137f + k * 90f)
        d.stick = if (big) rf(0.3f, 2.4f - k) else if (tiny) rf(6f, 22f) else rf(1.5f, 9f - k * 3f)
        d.phase = rf(0f, 6.28f); d.freq = rf(1.8f, 6.6f); d.amp = if (big) rf(0.5f, 1.9f) else rf(0.3f, 1.2f)
        d.lean = rf(-1f, 1f); d.leanFor = rf(0.2f, 0.9f)
        d.sinceBead = 0f; d.nextBead = rf(8f, 26f); d.age = if (first) 1f else 0f
        d.trail.clear()
    }

    /** [w], [h] — экран в dp, [p] — сила 0..100. */
    fun step(dt: Float, w: Float, h: Float, p: Int) {
        val k = p / 100f
        if (p != power) {
            power = p
            streaks = List((k * 34).toInt()) { Streak(rnd, k) }
            val n = if (p == 0) 0 else maxOf(10, (k * 74).toInt())
            while (drops.size > n) drops.removeAt(drops.lastIndex)
            while (drops.size < n) drops += Drop().also { spawn(it, w, h, k, first = true) }
            if (p == 0) beads.clear()
        }
        for (d in drops) {
            d.age += dt
            if (!d.sliding) {
                d.stick -= dt
                if (d.stick <= 0f) { d.sliding = true; d.vy = rf(10f, 34f + k * 30f) }
                continue
            }
            d.vy = (d.vy + d.gravity * dt * (0.7f + k * 0.6f)) * (1f - 0.55f * dt)
            d.leanFor -= dt
            if (d.leanFor <= 0f) { d.lean = rf(-1f, 1f) * (if (rnd.nextInt(4) == 0) 2.4f else 1f); d.leanFor = rf(0.12f, 0.8f) }
            d.phase += d.freq * dt
            d.vx += (d.lean * 95f + sin(d.phase) * d.amp * 30f) * dt
            d.vx *= 1f - 3.2f * dt
            d.x += d.vx * dt
            d.y += d.vy * dt
            d.trail.addLast(Offset(d.x, d.y))
            while (d.trail.size > 14) d.trail.removeFirst()
            d.sinceBead += d.vy * dt
            if (d.r > 2.2f && d.sinceBead > d.nextBead && beads.size < 130) {
                d.sinceBead = 0f; d.nextBead = rf(5f, 24f)
                beads += Bead(d.x + rf(-0.8f, 0.8f), d.y - d.r * 1.5f, rf(0.5f, 0.32f * d.r), rnd.nextInt(LOOKS), rf(2.5f, 7f))
                d.r *= 0.988f
            }
            // притормозила на стекле
            if (rnd.nextFloat() < 0.35f * dt * (1.4f - k)) { d.sliding = false; d.vy = 0f; d.vx = 0f; d.stick = rf(0.2f, 1.3f); d.trail.clear() }
            // слилась с теми, что на пути
            for (o in drops) if (o !== d && o.r <= d.r && abs(o.x - d.x) < (o.r + d.r) * 0.85f && abs(o.y - d.y) < o.r + d.r) {
                d.r = minOf(11f, kotlin.math.cbrt(d.r * d.r * d.r + o.r * o.r * o.r))
                d.vx += (o.x - d.x) * 5f; d.vy *= 1.06f
                spawn(o, w, h, k, first = false)
            }
            beads.removeAll { abs(it.x - d.x) < d.r && it.y > d.y && it.y - d.y < d.r }
            if (d.y > h + 30f || d.x < -20f || d.x > w + 20f) spawn(d, w, h, k, first = false)
        }
        beads.forEach { it.age += dt }
        beads.removeAll { it.age > it.life }
    }

    fun DrawScope.draw(t: Float, looks: List<ImageBitmap>) {
        streaks.forEach { s ->
            val u = ((t + s.shift) / s.dur) % 1f
            val len = s.len * density
            val y = -len + u * (size.height + len * 2)
            val a = Offset(s.x * size.width - y * s.slant, y)
            val b = Offset(a.x - len * s.slant, y + len)
            drawLine(Brush.linearGradient(listOf(Color.Transparent, Color(0xFFD6ECFF).copy(alpha = s.a), Color.Transparent), a, b), a, b, s.w * density, StrokeCap.Round)
        }
        fun put(x: Float, y: Float, rx: Float, ry: Float, look: Int, a: Float) {
            // рисунок капли занимает 80% картинки
            val w = (rx * 2.5f * density).toInt().coerceAtLeast(2); val h = (ry * 2.5f * density).toInt().coerceAtLeast(2)
            drawImage(looks[look], dstOffset = IntOffset((x * density - w / 2f).toInt(), (y * density - h / 2f).toInt()), dstSize = IntSize(w, h), alpha = a)
        }
        beads.forEach { b -> val left = 1f - b.age / b.life; put(b.x, b.y, b.r * (0.6f + 0.4f * left), b.r * (0.6f + 0.4f * left), b.look, minOf(1f, left * 2.5f) * 0.8f) }
        drops.forEach { d ->
            if (d.sliding && d.trail.size > 2) for (i in 1 until d.trail.size) {
                val u = i / d.trail.size.toFloat()
                drawLine(Color(0xFFDCEBFA).copy(alpha = 0.10f * u * d.alpha), d.trail[i - 1] * density, d.trail[i] * density, d.r * 1.25f * density * (0.4f + 0.6f * u), StrokeCap.Butt)
            }
            val stretch = if (d.sliding) 1.12f + minOf(0.4f, d.vy / 650f) else 1.08f
            val grow = minOf(1f, d.age * 4f)
            put(d.x, d.y, d.r * grow / (0.6f + stretch * 0.4f), d.r * grow * stretch, d.look, d.alpha)
        }
    }

    companion object {
        const val LOOKS = 7

        /** Один дождь на все экраны: переходишь между ними, а капли на месте. */
        val shared = Rain()
        private var made: Pair<ImageBitmap, List<ImageBitmap>>? = null

        /**
         * Готовые рисунки капель. Настоящая капля — маленькая линза: в ней виден лес вверх ногами,
         * верхний край тёмный, нижний светится. Рисуем один раз, потом только двигаем.
         */
        fun looks(scene: ImageBitmap): List<ImageBitmap> = made?.takeIf { it.first === scene }?.second ?: paint(scene).also { made = scene to it }

        private fun paint(scene: ImageBitmap): List<ImageBitmap> {
            val s = 80f
            val c = s / 2
            val src = scene.asAndroidBitmap()
            val rnd = Random(3)
            return List(LOOKS) { n ->
                val out = Bitmap.createBitmap(s.toInt(), s.toInt(), Bitmap.Config.ARGB_8888)
                val cv = Canvas(out)
                val r = s * 0.4f
                // форма: неровный круг, книзу чуть тяжелее
                val p1 = rnd.nextFloat() * 6.28f; val p2 = rnd.nextFloat() * 6.28f
                val k = if (n < 2) 0.02f else 0.05f + rnd.nextFloat() * 0.05f
                val path = Path()
                for (i in 0..48) {
                    val a = 2 * PI.toFloat() * i / 48
                    val rr = r * (1f - k + k * sin(a * 2 + p1) * 0.8f + k * sin(a * 3 + p2) * 0.6f)
                    val x = c + cos(a) * rr * (if (sin(a) < 0) 1f - 0.16f * -sin(a) else 1f); val y = c + sin(a) * rr
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                // мягкая тень
                cv.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x50000008; maskFilter = BlurMaskFilter(4f, BlurMaskFilter.Blur.NORMAL) })
                val layer = Bitmap.createBitmap(s.toInt(), s.toInt(), Bitmap.Config.ARGB_8888)
                Canvas(layer).apply {
                    val m = Matrix()
                    val z = s / minOf(src.width, src.height) * (0.9f + 0.35f * rnd.nextFloat())
                    m.postScale(-z, -z)
                    m.postTranslate(c + src.width * z * (0.35f + 0.3f * rnd.nextFloat()), c + src.height * z * (0.28f + 0.2f * rnd.nextFloat()))
                    drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG))
                    drawColor(0x1ED8ECFF)
                    drawPaint(Paint().apply { shader = LinearGradient(0f, c - r, 0f, c + r, intArrayOf(0x8C02040A.toInt(), 0x1002040A, 0x5CDCEEFF), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP) })
                    drawPaint(Paint().apply { shader = RadialGradient(c, c + r * 0.06f, r * 1.02f, intArrayOf(0, 0, 0x73060A14), floatArrayOf(0f, 0.68f, 1f), Shader.TileMode.CLAMP) })
                }
                cv.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = android.graphics.BitmapShader(layer, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) })
                val shine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE6FFFFFF.toInt(); maskFilter = BlurMaskFilter(1.6f, BlurMaskFilter.Blur.NORMAL) }
                cv.save(); cv.rotate(-32f, c, c)
                cv.drawOval(c - r * 0.24f, c - r * 0.70f, c + r * 0.16f, c - r * 0.50f, shine)
                cv.restore()
                cv.drawArc(c - r * 0.76f, c - r * 0.76f, c + r * 0.76f, c + r * 0.76f, 35f, 85f, false, Paint(shine).apply { color = 0x8CEAF6FF.toInt(); style = Paint.Style.STROKE; strokeWidth = 3f })
                layer.recycle()
                out.asImageBitmap()
            }
        }
    }
}
