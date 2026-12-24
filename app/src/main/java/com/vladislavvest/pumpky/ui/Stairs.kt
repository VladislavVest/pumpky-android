package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.tr
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Старая лестница. Четыре факела гасятся и зажигаются; погасишь все, и наверху появится кто-то с фонарём. */
class StairsScene(res: Resources) : Living(res, R.drawable.stairs, R.drawable.stairs_sky, bias = 0.56f) {
    override val moon = Offset(798f, 134f)
    override val moonR = 67f
    override val moonLight = Color(0xFFEAF3FF) to Color(0xFF8FB8F0)

    /** [flame] — язык огня на сетке, [off] — как всё вокруг выглядит без этого факела. */
    private inner class Torch(flameId: Int, val x: Float, val top: Float, val bottom: Float, val w: Float, offId: Int, val offX: Float, val offY: Float, val phase: Float) {
        val flame = Sheet(bitmap(flameId), x, top, 5, 12)
        val off = bitmap(offId).asImageBitmap()
        val high = bottom - top
        val at = Offset(x + w / 2, bottom - high * 0.15f)
        var lit = true
        var dark = 0f
        var changed = -100f
    }

    private val torches = listOf(
        Torch(R.drawable.flame3, 333f, 440f, 520f, 45f, R.drawable.torch3, 43f, 285f, 0.0f),
        Torch(R.drawable.flame4, 662f, 508f, 584f, 42f, R.drawable.torch4, 430f, 382f, 2.1f),
        Torch(R.drawable.flame1, 120f, 736f, 864f, 76f, R.drawable.torch1, 0f, 308f, 4.4f),
        Torch(R.drawable.flame2, 764f, 892f, 1036f, 78f, R.drawable.torch2, 106f, 419f, 1.2f),
    )
    private val guest = bitmap(R.drawable.guest).asImageBitmap()
    private val lantern = bitmap(R.drawable.lantern).asImageBitmap()
    private var darkAt = -100f
    private var seen = 0f

    // приколы
    private val lamp by lazy { picture(R.drawable.skin_jack) }
    /** Сколько факелов уже зажгли в верном порядке, -1 — сбились или не начинали. */
    private var climb = -1
    private var portalAt = -100f
    private var bowAt = -100f
    private var bowed = false
    private var rollAt = -100f
    private var hopAt = -100f
    private var eyeAt = -100f
    private var look = Offset.Zero
    private val rollSoon = Chance(60f, 140f)

    override val tricks = listOf(
        Trick(tr("Портал в арке", "Portal in the arch")) { t, s -> open(t, s) },
        Trick(tr("Тыква катится по ступеням", "A pumpkin rolls down the steps")) { t, s -> roll(t, s) },
        Trick(tr("Дерево открывает глаз", "The tree opens an eye")) { t, s -> stare(EYE, t, s) },
        Trick(tr("Гость с фонарём приходит и кланяется", "The lantern guest comes and bows")) { t, s ->
            torches.forEach { it.lit = false; it.changed = t }; darkAt = t - 1.6f; bowed = false; climb = 0; s.sfx.putOut()
            s.after(3_500) { bow(t + 3.5f, s) }
        },
    )

    private fun open(t: Float, stage: Stage) {
        portalAt = t
        stage.sfx.portal(); stage.after(1_200) { stage.sfx.gust() }
        stage.say(tr("Портал открыт. Кто-то его ждал", "The portal is open. Someone was waiting for it"))
    }

    private fun roll(t: Float, stage: Stage?) {
        if (t - rollAt in 0f..ROLL) return
        rollAt = t; hopAt = -100f
        if (stage != null) repeat(8) { i -> stage.after(500L + i * 680) { stage.sfx.snow(0.25f + 0.09f * i) } }
    }

    private fun stare(p: Offset, t: Float, stage: Stage) {
        look = Offset(((p.x - EYE.x) / 120f).coerceIn(-1f, 1f), ((p.y - EYE.y) / 120f).coerceIn(-1f, 1f))
        if (t - eyeAt in 0f..LOOK) return
        eyeAt = t
        stage.sfx.creak()
    }

    private fun bow(t: Float, stage: Stage) {
        if (bowed) return
        bowed = true; bowAt = t
        stage.after(900) { stage.sfx.whisper() }
    }

    /** Где тыква сейчас: место, ширина, поворот. */
    private fun rolling(t: Float): Triple<Offset, Float, Float> {
        val u = ((t - rollAt) / ROLL).coerceIn(0f, 1f) * (STEPS.size - 1)
        val i = min(STEPS.size - 2, u.toInt()); val v = u - i
        val a = STEPS[i]; val b = STEPS[i + 1]
        val k = 0.16f + 0.55f * ((a.y + (b.y - a.y) * v) - 640f) / 1100f
        // со ступеньки на ступеньку подскакивает
        val hop = 42f * k * 4f * v * (1f - v) + if (t - hopAt in 0f..0.6f) 260f * k * sin((t - hopAt) / 0.6f * 3.14f) else 0f
        return Triple(Offset(a.x + (b.x - a.x) * v, a.y + (b.y - a.y) * v - hop), 300f * k, (t - rollAt) * 210f)
    }

    override fun tap(p: Offset, minR: Float, t: Float, stage: Stage): Hit {
        if (t - rollAt in 0f..ROLL && rolling(t).let { (c, w, _) -> (p - Offset(c.x, c.y - w * 0.4f)).getDistance() < max(w * 0.6f, minR * 1.4f) }) {
            if (t - hopAt > 0.6f) { hopAt = t; stage.sfx.pop(false) }
            return Hit.DONE
        }
        if (seen > 0.6f && !bowed && p.x in 470f..590f && p.y in 490f..650f) { bow(t, stage); return Hit.DONE }
        // у факела ловим и пламя, и чашу
        val torch = torches.filter { (p - it.at).getDistance() < max(it.high * 0.62f, minR) }.minByOrNull { (p - it.at).getDistance() }
        if (torch == null) {
            if (p.x in 90f..350f && p.y in 520f..790f || (p - EYE).getDistance() < max(90f, minR)) { stare(p, t, stage); return Hit.DONE }
            return Hit.NONE
        }
        torch.lit = !torch.lit; torch.changed = t
        if (torch.lit) stage.sfx.ignite() else stage.sfx.putOut()
        if (torches.none { it.lit }) {
            darkAt = t; bowed = false; climb = 0
            stage.after(1_700) { if (torches.none { it.lit }) stage.sfx.whisper() }
            stage.after(3_000) { if (torches.none { it.lit }) stage.achieve("stairs_guest") }
        }
        if (torch.lit && climb >= 0) {
            climb = if (torches.indexOf(torch) == ORDER[climb]) climb + 1 else -1
            if (climb == ORDER.size) { climb = -1; stage.after(700) { open(t + 0.7f, stage) } }
        } else if (!torch.lit && torches.any { it.lit }) climb = -1
        return Hit.DONE
    }

    override fun DrawScope.draw(f: Fit, t: Float, dt: Float) {
        place(image, f, 0f, 0f)
        for (o in torches) {
            o.dark += ((if (o.lit) 0f else 1f) - o.dark) * min(1f, dt * (if (o.lit) 4f else 6f))
            place(o.off, f, o.offX, o.offY, alpha = max(o.dark, 0.30f * flicker(t + o.phase * 7, 4.3f + o.phase * 0.3f)))
        }
        if (t - portalAt in 0f..PORTAL) portal(f, t)
        val ready = torches.none { it.lit } && t - darkAt > 1.6f && !(bowed && t - bowAt > 2.4f)
        seen += ((if (ready) 1f else 0f) - seen) * min(1f, dt * (if (ready) 0.9f else 5f))
        if (seen > 0.01f) visitor(f, t)
        torches.forEach { fire(it, f, t) }
        // подсказка: у факела, который надо зажечь следующим, дымок не кончается
        if (climb in 0..3) torches[ORDER[climb]].let { o ->
            if (!o.lit && t - o.changed > 2f) repeat(4) { i ->
                val u = (t * 0.45f + i * 0.25f) % 1f
                puff(f.toScreen(o.at.x + o.w * 0.3f * sin(u * 5f + i), o.bottom - o.high * (0.2f + 1.5f * u)), o.w * (0.2f + 0.5f * u) * f.k, i * 70f + u * 60f, 0.55f * smooth(u / 0.15f) * (1f - u))
            }
        }
        treeEye(f, t)
        if (rollSoon.due(dt)) roll(t, null)
        if (t - rollAt in 0f..ROLL) {
            val (c, w, turn) = rolling(t)
            val a = smooth((t - rollAt) / 0.4f) * (1f - smooth((t - rollAt - ROLL + 0.3f) / 0.3f))
            val at = f.toScreen(c.x, c.y); val r = w * 0.46f * f.k; val mid = Offset(at.x, at.y - r)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFA63D).copy(alpha = 0.34f * a), Color.Transparent), mid, r * 2.6f), r * 2.6f, mid)
            rotate(turn, mid) {
                val sw = w * f.k; val sh = sw * lamp.height / lamp.width
                drawImage(lamp, dstOffset = IntOffset((mid.x - sw / 2).toInt(), (mid.y - sh * 0.60f).toInt()), dstSize = IntSize(sw.toInt(), sh.toInt()), alpha = a)
            }
        }
    }

    /** Арку затягивает светящийся водоворот. */
    private fun DrawScope.portal(f: Fit, t: Float) {
        val s = t - portalAt
        val a = smooth(s / 1.2f) * (1f - smooth((s - PORTAL + 1.5f) / 1.5f))
        val c = f.toScreen(509f, 470f)
        val arch = Path().apply {
            ARCH.forEachIndexed { i, q -> val p = f.toScreen(q.x, q.y); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            close()
        }
        clipPath(arch) {
            val r = 175f * f.k
            drawRect(Brush.radialGradient(listOf(Color(0xFFE9FFFF), Color(0xFF63E3FF), Color(0xFF4B5BFF), Color(0xFF3A1379)), c, r), alpha = 0.88f * a)
            // рукава закручиваются к середине
            repeat(5) { arm ->
                val way = Path()
                for (i in 0..26) {
                    val v = i / 26f; val ang = arm * 1.2566f + v * 4.6f - t * 1.9f
                    val q = Offset(c.x + r * v * kotlin.math.cos(ang) * 0.62f, c.y + r * v * sin(ang))
                    if (i == 0) way.moveTo(q.x, q.y) else way.lineTo(q.x, q.y)
                }
                drawPath(way, Color.White.copy(alpha = 0.30f * a), style = Stroke(11f * f.k, cap = StrokeCap.Round))
                drawPath(way, Color(0xFFD7F7FF).copy(alpha = 0.55f * a), style = Stroke(3f * f.k, cap = StrokeCap.Round))
            }
        }
        val glow = 330f * f.k
        drawCircle(Brush.radialGradient(listOf(Color(0xFF6FD6FF).copy(alpha = 0.34f * a), Color(0xFF6A5BFF).copy(alpha = 0.12f * a), Color.Transparent), c, glow), glow, c)
        val low = f.toScreen(535f, 720f); val lr = 190f * f.k
        drawOval(Brush.radialGradient(listOf(Color(0xFF7FDCFF).copy(alpha = 0.30f * a), Color.Transparent), low, lr), Offset(low.x - lr, low.y - lr * 0.5f), Size(2 * lr, lr))
        // искры затягивает внутрь
        repeat(26) { i ->
            val u = (t * (0.28f + 0.02f * (i % 5)) + i * 0.137f) % 1f; val v = 1f - u
            val ang = i * 2.4f + u * 3f
            drawCircle(Color(0xFFBFF3FF).copy(alpha = a * smooth(u / 0.2f) * smooth(v / 0.15f)), 3.4f * f.k * (0.4f + v), f.toScreen(509f + 300f * v * kotlin.math.cos(ang), 480f + 260f * v * sin(ang)))
        }
    }

    /** На старом корне открывается глаз и следит за пальцем. */
    private fun DrawScope.treeEye(f: Fit, t: Float) {
        val s = t - eyeAt
        if (s !in 0f..LOOK) return
        val blink = if (s % 1.9f in 1.4f..1.62f) kotlin.math.abs(s % 1.9f - 1.51f) / 0.11f else 1f
        val open = smooth(s / 0.7f) * (1f - smooth((s - LOOK + 0.5f) / 0.5f)) * blink
        val c = f.toScreen(EYE.x, EYE.y); val w = 27f * f.k; val h = 14f * f.k * open
        rotate(27f, c) {
            fun almond(w: Float, h: Float) = Path().apply { moveTo(c.x - w, c.y); cubicTo(c.x - w * 0.5f, c.y - 1.5f * h, c.x + w * 0.4f, c.y - 1.4f * h, c.x + w, c.y); cubicTo(c.x + w * 0.4f, c.y + 1.2f * h, c.x - w * 0.5f, c.y + 1.2f * h, c.x - w, c.y); close() }
            val lids = smooth(s / 0.5f) * (1f - smooth((s - LOOK + 0.4f) / 0.4f))
            // кора вокруг глаза темнеет и собирается в складки
            scale(1f, 0.62f, c) { drawCircle(Brush.radialGradient(0f to Color(0xFF050303).copy(alpha = 0.92f * lids), 0.55f to Color(0xFF0B0705).copy(alpha = 0.72f * lids), 1f to Color.Transparent, center = c, radius = w * 1.75f), w * 1.75f, c) }
            for (n in 1..2) drawPath(almond(w * (1.06f + 0.16f * n), h * (1.05f + 0.30f * n) + 2.4f * n * f.k), Color(0xFF6A4730).copy(alpha = lids * 0.55f / n), style = Stroke((2.6f - 0.6f * n) * f.k))
            if (h > 0.8f * f.k) {
                clipPath(almond(w, h)) {
                    drawRect(Brush.radialGradient(listOf(Color(0xFFB08A4C), Color(0xFF6B4A24), Color(0xFF1F1209)), c, w), Offset(c.x - w, c.y - w), Size(2 * w, 2 * w))
                    val e = Offset(c.x + look.x * w * 0.36f, c.y + look.y * h * 0.3f); val r = 13.5f * f.k
                    drawCircle(Brush.radialGradient(0f to Color(0xFFFFD257), 0.55f to Color(0xFFE07A18), 0.9f to Color(0xFF5A2106), 1f to Color(0xFF1C0A03), center = e, radius = r), r, e)
                    drawOval(Color(0xFF070302), Offset(e.x - 2.9f * f.k, e.y - 11.5f * f.k), Size(5.8f * f.k, 23f * f.k))
                    drawCircle(Color.White.copy(alpha = 0.75f), 1.9f * f.k, Offset(e.x - 4.4f * f.k, e.y - 4.6f * f.k))
                    drawRect(Brush.verticalGradient(listOf(Color(0xE6000000), Color.Transparent), c.y - 1.2f * h, c.y + 0.1f * h), Offset(c.x - w, c.y - w), Size(2 * w, w + 0.1f * h))
                }
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFA530).copy(alpha = 0.22f * open), Color.Transparent), c, w * 1.6f), w * 1.6f, c)
            }
        }
    }

    private fun DrawScope.fire(o: Torch, f: Fit, t: Float) {
        val live = 1f - o.dark
        if (live > 0.02f) {
            val c = f.toScreen(o.at.x, o.at.y - o.high * 0.2f)
            val r = o.high * (1.25f + 0.2f * flicker(t + o.phase, 5f)) * f.k
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFA63D).copy(alpha = 0.22f * live), Color(0xFFFF6A00).copy(alpha = 0.07f * live), Color.Transparent), c, r), r, c)
            // волны бегут по огню снизу вверх: у чаши он держится, кончик пляшет
            val tall = live * (0.94f + 0.16f * sin(t * 6.1f + o.phase) * sin(t * 2.3f + o.phase * 2))
            mesh(o.flame, f, min(1f, live * 1.6f)) { i ->
                val h = ((o.bottom - py[i]) / o.high).coerceIn(0f, 1f)
                val loose = h.pow(1.25f)
                dx = o.w * loose * (0.17f * sin(t * 7.4f - h * 5.5f + o.phase) + 0.08f * sin(t * 13.1f - h * 11f + o.phase * 3))
                dy = h * o.high * (1f - tall) + o.high * loose * 0.05f * sin(t * 11f + px[i] * 0.2f)
            }
            repeat(5) { i -> // искры
                val u = (t * (0.45f + 0.09f * i) + i * 0.37f + o.phase) % 1f
                val p = f.toScreen(o.at.x + o.w * (0.30f * sin(i * 2.4f + o.phase) + 0.22f * sin(u * 7f + i)), o.bottom - o.high * (0.35f + 1.15f * u))
                drawCircle(Color(0xFFFFB14A).copy(alpha = live * (1f - u) * min(1f, u * 6f)), o.w * 0.016f * (1.3f - u * 0.6f) * f.k, p)
            }
        }
        val gone = t - o.changed
        if (!o.lit && gone in 0f..3.4f) repeat(6) { i -> // дымок от погашенного
            val u = (gone - i * 0.22f) / 2.2f
            if (u in 0f..1f) puff(f.toScreen(o.at.x + o.w * 0.25f * sin(u * 5f + i), o.bottom - o.high * (0.2f + 1.3f * u)), o.w * (0.18f + 0.5f * u) * f.k, i * 60f + u * 50f, 0.4f * smooth(u / 0.15f) * (1f - u))
        }
    }

    /** Гость в арке: проступает из тумана, фонарь покачивается. */
    private fun DrawScope.visitor(f: Fit, t: Float) {
        val a = smooth(seen)
        // кланяется и тает
        val b = if (bowed) t - bowAt else -1f
        val nod = if (b > 0f) smooth(b / 0.6f) * (1f - 0.6f * smooth((b - 1.2f) / 0.6f)) else 0f
        val high = 128f * (0.90f + 0.10f * a) * (1f - 0.20f * nod) // будто сделал шаг вперёд
        val w = high * guest.width / guest.height
        val x = 528f - w * 0.62f - 8f * nod; val y = 634f - high + 0.8f * sin(t * 1.1f)
        val hand = f.toScreen(x + w * 0.24f, y + high * 0.40f)
        val body = f.toScreen(x + w * 0.62f, y + high * 0.30f)
        place(guest, f, x, y, w, high, alpha = a)
        drawLine(Color(0xFF0B1018).copy(alpha = a), body, hand, 3.4f * f.k)
        val swing = 9f * sin(t * 1.5f) + 22f * nod
        val lw = 17f * f.k; val lh = lw * lantern.height / lantern.width
        rotate(swing, hand) {
            val c = Offset(hand.x, hand.y + lh * 0.6f)
            val glow = (58f + 8f * flicker(t, 4f)) * f.k
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC163).copy(alpha = 0.50f * a), Color(0xFFFF9327).copy(alpha = 0.16f * a), Color.Transparent), c, glow), glow, c)
            place(lantern, f, (hand.x - lw / 2 - f.left) / f.k, (hand.y - f.top) / f.k, lw / f.k, lh / f.k, alpha = a)
        }
        // свет фонаря на ступенях
        val s = f.toScreen(500f, 640f); val r = 70f * f.k
        drawOval(Brush.radialGradient(listOf(Color(0xFFFFB04D).copy(alpha = 0.20f * a), Color.Transparent), s, r), Offset(s.x - r, s.y - r * 0.28f), androidx.compose.ui.geometry.Size(2 * r, 0.7f * r))
    }

    private companion object {
        const val PORTAL = 14f
        const val ROLL = 6.2f
        const val LOOK = 5.5f
        val EYE = Offset(203f, 676f)
        /** Снизу вверх, будто поднимаешься: правый нижний, левый нижний, правый верхний, левый верхний. */
        val ORDER = intArrayOf(3, 2, 1, 0)
        val STEPS = listOf(Offset(540f, 640f), Offset(600f, 690f), Offset(640f, 750f), Offset(565f, 830f), Offset(480f, 900f), Offset(420f, 985f), Offset(400f, 1070f), Offset(440f, 1180f), Offset(480f, 1300f), Offset(500f, 1430f), Offset(480f, 1580f), Offset(460f, 1840f))
        /** Проём арки. */
        val ARCH = listOf(
            446f to 580f, 446f to 400f, 449f to 400f, 456f to 390f, 459f to 376f, 446f to 377f, 449f to 355f, 457f to 335f, 471f to 317f, 494f to 309f, 519f to 317f,
            544f to 335f, 564f to 360f, 574f to 382f, 577f to 400f, 565f to 416f, 576f to 432f, 579f to 560f, 567f to 564f, 566f to 575f, 549f to 580f, 547f to 605f,
            534f to 612f, 529f to 627f, 466f to 621f, 457f to 615f, 457f to 592f,
        ).map { Offset(it.first, it.second) }
    }
}
