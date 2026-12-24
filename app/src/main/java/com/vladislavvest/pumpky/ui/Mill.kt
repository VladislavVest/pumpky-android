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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.Jokes
import com.vladislavvest.pumpky.tr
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

    private var windowAt = -100f
    private var gust = Gust(-100f)
    private val gustSoon = Chance(25f, 70f)
    private var walkAt = -100f
    private val steps = Taps(3)

    private var angle = 0.0
    private var spin = IDLE

    // приколы
    /** Целый, в трещинах, рушится, куча снега. */
    private val snowmen by lazy { listOf(R.drawable.snowman1, R.drawable.snowman2, R.drawable.snowman3, R.drawable.snowman4).map { picture(it) } }
    private val hat by lazy { picture(R.drawable.snowman_hat) }
    private val clump by lazy { picture(R.drawable.splat) }
    private val shoves = Taps(5, within = 6f)
    private var tornAt = -100f
    private var tornAngle = 0.0
    private var tornSpin = 0f
    private val wing = android.graphics.Path().apply { moveTo(256f, 256f); lineTo(150f, 0f); lineTo(330f, 0f); close() }
    private val flying = Matrix()
    /** Снежок: откуда, куда на экране (доли), насколько большой, быстрый и крученый, и своя клякса. */
    private class Ball(val at: Float, val from: Offset, val to: Offset, val size: Float, val secs: Float, val arc: Float, val curve: Float, val spin: Float, val splat: List<Spot>)
    private var balls = emptyList<Ball>()
    private var signAt = -100f
    private var signText = listOf("", "")
    override val perch = Perch(Offset(292f, 316f), 150f, reads = true)
    private var smokeAt = -100f
    private var crumbled = -100f
    private val signSoon = Chance(80f, 170f)
    private var night = false

    /** Где стоит снеговик: с каждым приходом на поляну всё ближе. 0 — ещё нет. */
    private var snow: Int = 0

    /** Поляну открыли заново. [near] — какой шаг снеговик сделал в этот раз. */
    fun arrive(near: Int, dark: Boolean) { snow = near; night = dark; crumbled = -100f }

    override val tricks = listOf(
        Trick(tr("Лопасть отрывается и улетает", "A blade breaks off and flies away")) { t, s -> tear(t, s) },
        Trick(tr("Снеговик ближе (жми ↻, потом на него)", "The snowman comes closer (tap ↻, then him)")) { _, s -> snow = snow % SNOWMEN.size + 1; crumbled = -100f; s.sfx.snow(0.5f) },
        Trick(tr("Снежок в экран", "Snowball at the screen")) { t, s -> snowball(Offset(330f + 280f * kotlin.random.Random.nextFloat(), 1450f), t, s) },
        Trick(tr("Дым из трубы пустого дома", "Smoke from the empty house")) { t, _ -> if (t - smokeAt !in 0f..20f) smokeAt = t },
        Trick(tr("Табличка на заборе", "The sign on the fence")) { t, s -> sign(t, s) },
        Trick(tr("Порыв ветра", "A gust of wind")) { t, s -> blow(t, s) },
        Trick(tr("Следы идут к тебе", "Footprints come to you")) { t, s -> walk(t, s) },
        Trick(tr("Сова с газетой (отвлеки её)", "The owl with a newspaper (distract her)")) { t, s -> callOwl(t, s, reading = true) },
    )

    private fun tear(t: Float, stage: Stage) {
        if (t - tornAt in 0f..TORN) return
        tornAt = t; tornAngle = angle; tornSpin = spin.coerceAtLeast(1.4f)
        stage.sfx.stomp(); stage.sfx.creak(); stage.after(250) { stage.sfx.gust() }; stage.after(1_500) { stage.sfx.gust() }
    }

    private fun snowball(from: Offset, t: Float, stage: Stage) {
        balls = balls.filter { t - it.at in 0f..it.secs + STUCK }
        if (balls.size >= 4 || balls.any { t - it.at < 0.35f }) return
        val r = kotlin.random.Random
        val size = 0.55f + 0.9f * r.nextFloat(); val secs = 0.65f + 0.75f * r.nextFloat()
        balls = balls + Ball(
            t, from, Offset(0.22f + 0.56f * r.nextFloat(), 0.20f + 0.42f * r.nextFloat()), size, secs, 0.03f + 0.20f * r.nextFloat(), (r.nextFloat() - 0.5f) * 0.5f,
            (if (r.nextBoolean()) 1f else -1f) * (250f + 600f * r.nextFloat()), splash(r),
        )
        stage.sfx.snow(0.4f + 0.3f * size); stage.after((secs * 1000).toLong()) { stage.sfx.thud() }
    }

    /** Клякса: середина плотная, дальше комки мельче и реже, брызги летят в случайную сторону. */
    private fun splash(r: kotlin.random.Random): List<Spot> {
        val core = 14 + r.nextInt(12); val drops = 12 + r.nextInt(20)
        val dir = r.nextFloat() * 6.28f; val long = 0.2f + 0.7f * r.nextFloat(); val wide = 0.75f + 0.4f * r.nextFloat()
        return List(core + drops) { i ->
            val far = if (i < core) 125f * kotlin.math.sqrt(r.nextFloat()) else 80f + 230f * r.nextFloat() * r.nextFloat() + 60f * (i % 3)
            val ang = i * 2.4f + r.nextFloat()
            // брызги вытянуты туда, куда летел снежок
            val push = 1f + long * cos(ang - dir)
            Spot(far * push * cos(ang) * wide, far * push * sin(ang), if (i < core) 110f + 80f * r.nextFloat() else 16f + 66f * r.nextFloat(), 0.3f + 1.8f * r.nextFloat())
        }
    }

    private fun blow(t: Float, stage: Stage?) {
        if (t - gust.at in 0f..1.2f) return
        gust = Gust(t)
        stage?.sfx?.gust(gust.power)
    }

    private fun sign(t: Float, stage: Stage?) {
        if (t - signAt in 0f..SIGN) return
        signAt = t; signText = Jokes.next(Jokes.Kind.SIGN).split(" | ").let { listOf(it.first(), it.last()) }
        stage?.run { sfx.knock(); after(5_200) { sfx.knock() } }
    }

    private fun walk(t: Float, stage: Stage) {
        val sfx = stage.sfx
        walkAt = t + 0.7f
        PATH.forEachIndexed { i, _ -> stage.after(((0.7f + i * PACE) * 1000).toLong()) { sfx.snow(0.15f + 0.75f * i / PATH.size) } }
        stage.after(((0.7f + PATH.size * PACE + 0.5f) * 1000).toLong()) { sfx.breath() }
        stage.after(((0.7f + PATH.size * PACE + 1.4f) * 1000).toLong()) { stage.achieve("mill_steps") }
    }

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
        if (p.x in 575f..880f && p.y in 385f..745f) { spin = min(3.4f, spin + 1.7f); sfx.creak(); if (shoves.hit(t)) tear(t, stage); return Hit.DONE }
        if (p.x in 180f..345f && p.y in 445f..840f) { blow(t, stage); return Hit.DONE }
        SNOWMEN.getOrNull(snow - 1)?.let { m ->
            if (crumbled < 0f && kotlin.math.abs(p.x - m.x) < m.w * 0.36f && p.y in m.y - m.w * 0.95f..m.y) { crumbled = t; stage.bump("snowman"); speak(Jokes.next(Jokes.Kind.SNOWMAN), t + 2.3f) { it.toScreen(m.x, m.y - m.w * 0.58f) }; stage.sfx.creak(); stage.after(850) { stage.sfx.thud() }; stage.after(1_350) { stage.sfx.snow(1f) }; return Hit.DONE }
        }
        if (p.x in 600f..860f && p.y in 810f..1000f) { sign(t, stage); return Hit.DONE }
        val onSnow = p.y > 1010f && p.x > 300f + max(0f, 1330f - p.y) * 0.45f && p.x < 740f - max(0f, p.y - 1420f) * 0.8f
        if (onSnow) {
            if (t - walkAt in 0f..WALK) return Hit.DONE
            sfx.snow(0.35f)
            if (steps.hit(t)) {
                walk(t, stage)
            }
            return Hit.DONE
        }
        if (p.y > 1120f) { snowball(p, t, stage); return Hit.DONE }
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
        val torn = t - tornAt
        drawIntoCanvas {
            val n = it.nativeCanvas
            n.save()
            n.concat(turned)
            // без оторванной лопасти, пока та не вернётся
            if (torn in 0f..TORN) n.clipOutPath(wing)
            n.drawBitmap(rotor, 0f, 0f, rotorPaint)
            n.restore()
            if (torn in 0f..TORN && torn > TORN - 1.2f) {
                n.save(); n.concat(turned); n.clipPath(wing)
                rotorPaint.alpha = (255 * smooth((torn - TORN + 1.2f) / 1.2f)).toInt(); n.drawBitmap(rotor, 0f, 0f, rotorPaint); rotorPaint.alpha = 255
                n.restore()
            }
        }
        smoke(f, t)
        if (signSoon.due(dt)) sign(t, null)
        board(f, t)

        if (gustSoon.due(dt)) blow(t, null)
        val g = gust; val s = (t - g.at) * g.speed
        val gust = if (s in 0f..5f) g.power * smooth(s / 0.25f) * (1f - smooth((s - 1.2f) / 3.8f)) else 0f
        mesh(cloth, f) { i ->
            val w = loose[i]; val y = py[i]
            dx = w * ((4f + 15f * gust) * sin(t * (1.6f + 1.8f * gust.let { if (it > 0f) 1f else 0f }) - y * 0.016f) + 6f * gust * sin(t * 6.3f * g.speed - y * 0.035f + g.shake) + 14f * gust * g.side)
            dy = w * ((1.5f + 5f * gust) * sin(t * 2.3f - y * 0.02f + px[i] * 0.03f) - 14f * gust)
        }
        footprints(f, t)
        snowman(f, t)
    }

    override fun DrawScope.front(f: Fit, t: Float, stage: Stage) {
        // лопасть кувыркается прямо на зрителя и пролетает мимо
        val u = (t - tornAt) / FLIGHT
        if (u in 0f..1f) {
            val v = u * u * (1.5f - 0.5f * u)
            val c = f.toScreen(743f - 520f * v, 542f - 330f * sin(v * 3.0f) + 720f * v * v)
            val k = f.k * 0.68f * (0.55f + 3.4f * v * v)
            drawIntoCanvas {
                val n = it.nativeCanvas
                flying.reset(); flying.setTranslate(-240f, -120f); flying.postScale(k, k * (0.55f + 0.45f * cos(t * 5f)).coerceAtLeast(0.15f)); flying.postRotate(Math.toDegrees(tornAngle).toFloat() - 420f * v * tornSpin); flying.postTranslate(c.x, c.y)
                n.save(); n.concat(flying); n.clipPath(wing); rotorPaint.alpha = (255 * (1f - smooth((u - 0.9f) / 0.1f))).toInt(); n.drawBitmap(rotor, 0f, 0f, rotorPaint); rotorPaint.alpha = 255; n.restore()
            }
        }
        snowballFlight(f, t)
    }

    /** Комок снега из атласа брызг. */
    private fun DrawScope.lump(c: Offset, d: Float, turn: Float, a: Float) = rotate(turn, c) {
        drawImage(clump, androidx.compose.ui.unit.IntOffset(4 * 96, 3 * 96), androidx.compose.ui.unit.IntSize(96, 96), androidx.compose.ui.unit.IntOffset((c.x - d / 2).toInt(), (c.y - d / 2).toInt()), androidx.compose.ui.unit.IntSize(d.toInt(), d.toInt()), alpha = a, colorFilter = SNOWY)
    }.let { }

    private fun DrawScope.snowballFlight(f: Fit, t: Float) = balls.forEach { b ->
        val s = t - b.at
        val aim = Offset(size.width * b.to.x, size.height * b.to.y)
        if (s in 0f..b.secs) {
            val u = s / b.secs; val a = f.toScreen(b.from.x, b.from.y)
            val roll = smooth(u / 0.38f); val go = ((u - 0.38f) / 0.62f).coerceIn(0f, 1f)
            val c = Offset(a.x + (aim.x - a.x) * go + size.width * b.curve * sin(go * 3.1416f), a.y + (aim.y - a.y) * go - size.height * b.arc * sin(go * 3.1416f))
            lump(c, (24f + 24f * roll + 290f * go * go) * b.size * f.k, b.spin * u, 1f)
        } else if (s in b.secs..b.secs + STUCK) {
            // шлёпнулся в стекло, подтаял и пополз вниз
            val v = s - b.secs; val a = 1f - smooth((v - STUCK + 1.6f) / 1.6f); val pop = b.size * (0.7f + 0.3f * smooth(v / 0.07f))
            b.splat.forEachIndexed { i, e ->
                lump(Offset(aim.x + e.x * f.k * pop, aim.y + e.y * f.k * pop + 9f * e.z * v * v * f.k), e.w * f.k * pop, i * 67f, a * (if (i == 0) 0.96f else 0.92f))
            }
        }
    }

    private class Spot(val x: Float, val y: Float, val w: Float, val z: Float = 1f)

    /** Снеговик стоит, пока на него не смотришь. Нажмёшь: треснет, развалится, а куча снега ещё полежит и растает. */
    private fun DrawScope.snowman(f: Fit, t: Float) {
        val m = SNOWMEN.getOrNull(snow - 1) ?: return
        val s = if (crumbled > 0f) t - crumbled else -1f
        if (s > PILE + 2f) { snow = 0; return }
        val w = m.w * 1.26f; val ground = m.y + w * 0.03f
        fun stage(i: Int, a: Float, dx: Float = 0f, turn: Float = 0f, high: Float = 1f) = sprite(snowmen[i], f, m.x + dx, ground, w, turn = turn, alpha = a, tint = FROST, high = high)
        if (s < 0f) { stage(0, 1f); return }
        // дрожит и трещит, всё сильнее
        val shake = smooth(s / 0.7f) * w * 0.012f * sin(t * 47f)
        if (s < 0.12f) stage(0, 1f, shake)
        if (s < 0.95f) stage(1, smooth(s / 0.10f), shake, turn = 3.5f * smooth((s - 0.3f) / 0.6f))
        // рушится: верх съезжает вниз
        if (s in 0.85f..1.75f) stage(2, smooth((s - 0.85f) / 0.10f) * (1f - smooth((s - 1.5f) / 0.25f)), high = 1.04f - 0.26f * smooth((s - 0.9f) / 0.7f))
        if (s > 1.35f) stage(3, smooth((s - 1.35f) / 0.3f) * (1f - smooth((s - PILE) / 2f)), high = 0.92f + 0.08f * smooth((s - 1.35f) / 0.3f) - 0.35f * smooth((s - PILE) / 2f))
        // шляпа подлетает, кувыркается и садится на кучу
        val v = (s - 0.85f) / 0.75f
        if (v in 0f..1f) {
            val c = f.toScreen(m.x + w * (-0.12f - 0.05f * sin(v * 3.14f)), ground - w * (0.70f - 0.45f * v * v + 0.22f * sin(v * 3.14f)))
            val d = w * 0.36f * f.k
            rotate(-340f * v, c) { drawImage(hat, dstOffset = androidx.compose.ui.unit.IntOffset((c.x - d / 2).toInt(), (c.y - d / 2).toInt()), dstSize = androidx.compose.ui.unit.IntSize(d.toInt(), d.toInt()), alpha = 1f - smooth((v - 0.85f) / 0.15f), colorFilter = FROST) }
        }
        // отлетают комья, поднимается снежная пыль
        repeat(12) { i ->
            val u = (s - 0.25f - 0.09f * (i % 8)) / (0.8f + 0.05f * (i % 5))
            if (u !in 0f..1f) return@repeat
            val side = if (i % 2 == 0) 1f else -1f
            lump(f.toScreen(m.x + side * w * (0.15f + 0.028f * i * u), ground - w * (0.62f - 0.045f * i) * (1f - u * u) - w * 0.18f * sin(u * 3.14f)), w * (0.035f + 0.012f * (i * 5 % 4)) * f.k, i * 50f + s * 260f, 1f - smooth((u - 0.8f) / 0.2f))
        }
        repeat(8) { i ->
            val u = (s - 1.0f - 0.04f * i) / 1.8f
            if (u in 0f..1f) puff(f.toScreen(m.x + (i - 3.5f) * w * 0.11f * (1f + 0.8f * u), ground - w * (0.05f + 0.16f * u)), w * (0.10f + 0.20f * u) * f.k, i * 47f + 30f * u, 0.5f * smooth(u / 0.1f) * (1f - smooth(u)), DUST)
        }
    }

    /** Из трубы идёт дым, хотя в доме никого. По ночам сам, днём по просьбе. */
    private fun DrawScope.smoke(f: Fit, t: Float) {
        val s = t - smokeAt
        val a = if (night) 1f else if (s in 0f..20f) smooth(s / 2f) * (1f - smooth((s - 17f) / 3f)) else return
        repeat(11) { i ->
            val u = (t / 8f + i / 11f) % 1f
            puff(f.toScreen(625f - 20f * u - 70f * u * u + 6f * sin(u * 7f + i), 532f - 150f * u), (6f + 30f * u) * f.k, i * 63f + 40f * u, 0.36f * a * smooth(u / 0.1f) * (1f - smooth((u - 0.3f) / 0.7f)))
        }
    }

    /** На заборе дощечка: сначала «Уходи», потом «Шучу». */
    private fun DrawScope.board(f: Fit, t: Float) {
        val s = t - signAt
        if (s !in 0f..SIGN) return
        val a = smooth(s / 0.5f) * (1f - smooth((s - SIGN + 0.6f) / 0.6f))
        val flip = if (s in 5f..5.5f) kotlin.math.abs(cos((s - 5f) / 0.5f * Math.PI.toFloat())) else 1f
        val c = f.toScreen(728f, 915f); val w = 196f * f.k
        // крупно, если влезает в строку, иначе мельче и в две
        val text = signText[if (s < 5.25f) 0 else 1]
        var big = 41f
        var rows: List<String>
        while (true) { letters.textSize = big * f.k; rows = wrap(text, w * 0.90f); if (rows.size <= (if (big > 31f) 1 else 2) && rows.all { letters.measureText(it) <= w * 0.92f } || big < 19f) break; big -= 1.5f }
        val h = (if (rows.size > 1) 26f + big * 1.12f * rows.size else 62f) * f.k * flip.coerceAtLeast(0.05f)
        rotate(-7f + 1.5f * sin(t * 1.7f), c) {
            val o = Offset(c.x - w / 2, c.y - h / 2)
            drawRoundRect(Color(0xFF0B0908).copy(alpha = 0.6f * a), Offset(o.x + 4f * f.k, o.y + 6f * f.k), Size(w, h), androidx.compose.ui.geometry.CornerRadius(6f * f.k))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF6E5A48), Color(0xFF46382D)), o.y, o.y + h), o, Size(w, h), androidx.compose.ui.geometry.CornerRadius(6f * f.k), alpha = a)
            repeat(4) { i -> drawLine(Color(0xFF2B211A).copy(alpha = 0.7f * a), Offset(o.x + 8f * f.k, o.y + h * (0.2f + 0.2f * i)), Offset(o.x + w - (8f + 13f * (i % 3)) * f.k, o.y + h * (0.22f + 0.19f * i)), 1.4f * f.k) }
            drawLine(Color(0xFFDCE3F2).copy(alpha = 0.85f * a), Offset(o.x + 4f * f.k, o.y), Offset(o.x + w - 4f * f.k, o.y), 5f * f.k, androidx.compose.ui.graphics.StrokeCap.Round)
            if (flip > 0.5f) {
                letters.color = android.graphics.Color.argb((255 * a).toInt(), 246, 226, 190)
                drawIntoCanvas { g -> rows.forEachIndexed { i, l -> g.nativeCanvas.drawText(l, c.x, c.y + (big * 0.34f + big * 1.12f * (i - (rows.size - 1) / 2f)) * f.k, letters) } }
            }
        }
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
        const val TORN = 26f
        const val FLIGHT = 2.3f
        const val STUCK = 4.2f
        const val SIGN = 8.5f
        /** Комок снега белее, чем в атласе. */
        val SNOWY = androidx.compose.ui.graphics.ColorFilter.lighting(Color(0xFFD8E0EE), Color(0xFF3C4048))
        val FROST = androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFFA3A5B8), androidx.compose.ui.graphics.BlendMode.Modulate)
        val SNOWMEN = listOf(Spot(452f, 1000f, 44f), Spot(405f, 1062f, 84f), Spot(650f, 1175f, 165f), Spot(320f, 1335f, 300f), Spot(560f, 1660f, 620f))
        /** Сколько лежит куча снега. */
        const val PILE = 7f
        val DUST = androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFFDDE4F2))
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

/** Снеговик делает шаг, только когда на мельницу долго не смотрели. Подошёл вплотную — в следующий раз его нет. */
internal object Snowman {
    private var at = -1_000_000L
    fun step(now: Int, save: (Int) -> Unit): Int {
        val t = android.os.SystemClock.elapsedRealtime()
        if (t - at < 60_000) { at = t; return now }
        at = t
        return ((now + 1) % 6).also(save)
    }
}
