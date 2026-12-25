package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.ColorMatrixColorFilter
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.Jokes
import com.vladislavvest.pumpky.tr
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Старая лестница. Факелы гасятся и меняют цвет, ступени поют, из арки летят мыши; погасишь все огни, и наверху появится кто-то с фонарём. */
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
        /** Цвет огня: 0 — обычный, дальше [FLAMES]. */
        var hue = 0
        var tinted = 0f
        /** Задуло сквозняком: сам разгорится в этот миг. */
        var relight = -1f
    }

    private val torches = listOf(
        Torch(R.drawable.flame3, 333f, 440f, 520f, 45f, R.drawable.torch3, 43f, 285f, 0.0f),
        Torch(R.drawable.flame4, 662f, 508f, 584f, 42f, R.drawable.torch4, 430f, 382f, 2.1f),
        Torch(R.drawable.flame1, 120f, 736f, 864f, 76f, R.drawable.torch1, 0f, 308f, 4.4f),
        Torch(R.drawable.flame2, 764f, 892f, 1036f, 78f, R.drawable.torch2, 106f, 419f, 1.2f),
    )
    /** Стоит, наклоняется, поклонился, машет рукой. */
    private val guests by lazy { listOf(R.drawable.guest1, R.drawable.guest2, R.drawable.guest3, R.drawable.guest4).map { picture(it) } }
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
    // в глаз ткнули: зажмурился, заругался. С третьего раза смотрит весь лес
    private var eyeTill = -100f
    private var pokeAt = -100f
    private var pokes = 0
    private var crowdAt = -100f
    private val rollSoon = Chance(60f, 140f)

    // ступени поют
    private val sung = FloatArray(BANDS.size) { -100f }
    // мыши из арки
    private val bats by lazy { picture(R.drawable.bats) }
    private class Bat(val go: Float, val dur: Float, val bend: Offset, val to: Offset, val size: Float, val flap: Float, val phase: Float)
    private var batsAt = -100f
    private var flock = emptyList<Bat>()
    // паук на паутинке
    private val spider by lazy { picture(R.drawable.spider) }
    private var spiderAt = -100f
    private var spiderLow = 420f
    private var spiderFled = -100f
    private val spiderSoon = Chance(50f, 120f)
    // скелет за валуном
    private val bones by lazy { listOf(R.drawable.bones1, R.drawable.bones2, R.drawable.bones4).map { picture(it) } }
    private val headless by lazy { SkullArt(bitmap(R.drawable.bones3)) }
    private var bonesAt = -100f
    private var headAt = -100f
    private val bonesSoon = Chance(70f, 150f)
    // сквозняк
    private val draughtSoon = Chance(60f, 140f)
    private var windAt = -100f
    /** Кого задует этим порывом. */
    private var windFor: Torch? = null
    private var windLeaves = emptyList<Blown>()
    /** Лист в порыве: когда вылетел из арки, куда и насколько близко пролетит. */
    private class Blown(val i: Int, val go: Float, val dur: Float, val to: Offset, val bend: Float, val size: Float, val spin: Float)
    override val perch = Perch(Offset(322f, 152f), 138f)
    private var clock = 0f

    override val tricks = listOf(
        Trick(tr("Портал в арке", "Portal in the arch")) { t, s -> open(t, s) },
        Trick(tr("Тыква катится по ступеням", "A pumpkin rolls down the steps")) { t, s -> roll(t, s) },
        Trick(tr("Дерево открывает глаз (ткни в него)", "The tree opens an eye (poke it)")) { t, s -> stare(EYE, t, s) },
        Trick(tr("Глаз зовёт всех посмотреть", "The eye calls everyone to look")) { t, s -> stare(EYE, t, s); s.after(900) { pokes = 2; poke(clock, s) } },
        Trick(tr("Ступени поют (нажимай на них)", "The steps sing (tap them)")) { t, s -> TUNE.forEachIndexed { i, (n, at) -> s.after((at * 1000).toLong()) { sing(n, clock, s) } } },
        Trick(tr("Мыши вылетают из арки", "Bats fly out of the arch")) { t, s -> burst(t, s) },
        Trick(tr("Паук спускается (нажми на него)", "A spider comes down (tap it)")) { t, _ -> weave(t) },
        Trick(tr("Скелет за валуном (нажми на него)", "A skeleton behind the boulder (tap it)")) { t, s -> rise(t, s) },
        Trick(tr("Цветной огонь (держи палец на факеле)", "Coloured fire (hold a finger on a torch)")) { t, s -> torches.forEachIndexed { i, o -> if (o.lit) o.hue = i % FLAMES.size + 1 }; s.sfx.ignite() },
        Trick(tr("Ветер из арки гасит факел", "Wind from the arch blows out a torch")) { t, s -> draught(t, s) },
        Trick(tr("Гость с фонарём приходит и кланяется", "The lantern guest comes and bows")) { t, s ->
            if (seen > 0.05f || torches.none { it.lit }) return@Trick
            torches.forEach { it.lit = false; it.changed = t }; darkAt = t - 1.6f; bowed = false; climb = 0; s.sfx.putOut()
            s.after(3_500) { bow(t + 3.5f, s) }
        },
        Trick(tr("Сова на ветке (разбуди её)", "The owl on the branch (wake her)")) { t, s -> callOwl(t, s) },
    )

    /** Ступенька загорается и звучит. Чем выше, тем выше нота. */
    private fun sing(i: Int, t: Float, stage: Stage) {
        sung[i] = t
        stage.sfx.note(SCALE[i % SCALE.size])
    }

    private fun burst(t: Float, stage: Stage) {
        if (t - batsAt in 0f..BATS) return
        batsAt = t
        flock = List(13) { i ->
            val side = if (i % 2 == 0) 1f else -1f
            Bat(Random.nextFloat() * 1.3f, 1.9f + Random.nextFloat() * 1.3f, Offset(509f + side * (60f + 260f * Random.nextFloat()), 330f + 420f * Random.nextFloat()),
                Offset(470f + side * (560f + 250f * Random.nextFloat()), -150f + 1100f * Random.nextFloat()), 0.9f + 1.5f * Random.nextFloat(), 15f + 6f * Random.nextFloat(), Random.nextFloat() * 6f)
        }
        stage.sfx.squeak(); stage.sfx.wings(); stage.after(600) { stage.sfx.squeak() }
    }

    private fun weave(t: Float) {
        if (spiderOut(t)) return
        spiderAt = t; spiderFled = -100f; spiderLow = 330f + Random.nextFloat() * 190f
    }
    private fun spiderOut(t: Float) = t - spiderAt in 0f..SPIDER && !(spiderFled > 0f && t - spiderFled > 1.2f)
    /** На какой высоте паук: спускается рывками, внизу покачивается. */
    private fun spiderY(t: Float): Float {
        val s = t - spiderAt
        val down = smooth(s / 3.6f) + 0.03f * sin(s * 5f) * (1f - smooth(s / 3.6f))
        val back = smooth((s - SPIDER + 3f) / 3f)
        val y = 60f + (spiderLow - 60f) * down * (1f - back) + 5f * sin(t * 1.4f)
        return if (spiderFled > 0f) y + 14f * sin(min(1f, (t - spiderFled) / 0.18f) * 3.14f) - 620f * smooth((t - spiderFled - 0.12f) / 0.9f) else y
    }

    private fun rise(t: Float, stage: Stage?) {
        if (t - bonesAt in 0f..bonesEnd()) return
        bonesAt = t; headAt = -100f
        stage?.run { sfx.bones() }
    }
    /** Пока держит голову в руках, не прячется. */
    private fun bonesEnd() = if (headAt > 0f) headAt - bonesAt + HEAD + 1.6f else BONES

    /** Из арки вырывается ветер с листьями и туманом, пламя клонится, и один факел гаснет. Через несколько секунд разгорится сам. */
    private fun draught(t: Float, stage: Stage) {
        if (t - windAt in 0f..WIND || torches.any { !it.lit } || t - portalAt in 0f..PORTAL) return
        windAt = t; windFor = torches.random()
        windLeaves = List(20) { i ->
            val a = 0.25f + 2.64f * ((i * 0.618f) % 1f)
            Blown(i, Random.nextFloat() * 1.5f, 1.2f + Random.nextFloat() * 0.9f, Offset(509f + 900f * kotlin.math.cos(a), 560f + 1250f * sin(a) * (0.55f + 0.45f * Random.nextFloat())), (Random.nextFloat() - 0.5f) * 260f, 34f + 44f * Random.nextFloat(), (if (Random.nextBoolean()) 1f else -1f) * (200f + 400f * Random.nextFloat()))
        }
        stage.sfx.gust(0.9f); stage.after(500) { stage.sfx.whisper() }; stage.after(900) { stage.sfx.gust(0.5f) }
    }

    /** С какой силой дует у точки [p]: порыв доходит до дальних факелов чуть позже. */
    private fun wind(p: Offset, t: Float): Float {
        val s = t - windAt - (p - Offset(509f, 500f)).getDistance() / 1700f
        return if (s !in 0f..WIND) 0f else smooth(s / 0.3f) * (1f - smooth((s - 1.5f) / 1.1f)) * (0.85f + 0.15f * sin(t * 17f))
    }

    private fun DrawScope.blast(f: Fit, t: Float) {
        val s = t - windAt
        if (s !in 0f..WIND + 0.6f) return
        // туман валит из арки и расползается вниз по ступеням
        repeat(16) { i ->
            val u = (s - i * 0.12f) / 1.7f
            if (u !in 0f..1f) return@repeat
            val side = sin(i * 2.4f); val v = 1f - (1f - u) * (1f - u)
            puff(f.toScreen(509f + side * (45f + 380f * v), 500f + 60f * sin(i * 1.7f) + (330f + 240f * ((i * 0.37f) % 1f)) * v), (55f + 190f * v) * f.k, i * 53f + 90f * u, 0.42f * smooth(u / 0.12f) * (1f - smooth((u - 0.25f) / 0.75f)), HAZE)
        }
        // струи ветра
        repeat(9) { i ->
            val u = (s - 0.05f - i * 0.17f) / 0.75f
            if (u !in 0f..1f) return@repeat
            val a = 0.35f + 2.44f * ((i * 0.618f) % 1f)
            fun at(v: Float) = f.toScreen(509f + 700f * v * kotlin.math.cos(a) + 24f * sin(v * 7f + i), 500f + 900f * v * sin(a) * 0.8f + 14f * sin(v * 9f + i))
            val way = Path(); val from = (u - 0.28f).coerceAtLeast(0f)
            for (n in 0..10) at(from + (u - from) * n / 10f).let { if (n == 0) way.moveTo(it.x, it.y) else way.lineTo(it.x, it.y) }
            drawPath(way, Color(0xFFDDEBFF).copy(alpha = 0.20f * smooth(u / 0.2f) * (1f - smooth((u - 0.5f) / 0.5f))), style = Stroke(3.2f * f.k * (0.6f + u), cap = StrokeCap.Round))
        }
        for (l in windLeaves) {
            val u = (s - l.go) / l.dur
            if (u !in 0f..1f) continue
            val v = u * u * (1.5f - 0.5f * u)
            val c = f.toScreen(509f + (l.to.x - 509f) * v + l.bend * sin(u * 3.14f), 480f + (l.to.y - 480f) * v + 18f * sin(u * 11f + l.i))
            translate(c.x, c.y) { rotate(l.i * 40f + l.spin * u, Offset.Zero) { scale(0.4f + 0.6f * kotlin.math.abs(sin(u * 9f + l.i)), 1f, Offset.Zero) { leafPicture(l.i, l.size * (0.35f + 1.5f * v) * f.k, smooth(u / 0.08f) * (1f - smooth((u - 0.9f) / 0.1f))) } } }
        }
    }

    override fun DrawScope.front(f: Fit, t: Float, stage: Stage) {
        if (draughtSoon.due((t - frontLast).coerceIn(0f, 0.1f))) draught(t, stage)
        frontLast = t
        val o = windFor
        if (o != null && t - windAt > 1.15f) {
            windFor = null
            if (o.lit) { o.lit = false; o.changed = t; o.relight = t + 7f + Random.nextFloat() * 3f; stage.sfx.putOut() }
        }
    }
    private var frontLast = 0f

    private fun open(t: Float, stage: Stage) {
        if (t - portalAt in 0f..PORTAL) return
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
        if (t in eyeAt..eyeTill) {
            if (t - eyeAt > 0.6f && t < eyeTill - 0.5f && (p - EYE).getDistance() < 95f) poke(t, stage)
            return
        }
        eyeAt = t; eyeTill = t + LOOK; pokes = 0; pokeAt = -100f
        stage.sfx.creak()
    }

    /** Ткнули прямо в открытый глаз. */
    private fun poke(t: Float, stage: Stage) {
        if (t - pokeAt < 1.3f || t - crowdAt in 0f..CROWD) return
        pokeAt = t; pokes++
        stage.sfx.knock()
        val third = pokes % 3 == 0
        val secs = speak(if (third) tr("Ну всё. Ребята, смотрите, кто тут тычет!", "That's it. Everyone, look who's here!") else Jokes.next(Jokes.Kind.EYE), t + 0.45f) { it.toScreen(EYE.x + 40f, EYE.y - 80f) }
        eyeTill = max(eyeTill, t + secs + 1.4f)
        if (third) { crowdAt = t + 1.3f; eyeTill = crowdAt + CROWD; stage.after(1_300) { stage.sfx.whisper(); stage.achieve("tree_eye") } }
    }

    /** Из темноты разом смотрят десятки глаз, моргают и гаснут. */
    private fun DrawScope.crowd(f: Fit, t: Float) {
        val s = t - crowdAt
        if (s !in 0f..CROWD) return
        CROWD_EYES.forEachIndexed { i, e ->
            val on = 0.09f * i
            val a = smooth((s - on) / 0.25f) * (1f - smooth((s - CROWD + 0.35f) / 0.3f))
            // все моргают вместе, один всегда опаздывает
            val b = s - (if (i == 5) 0.35f else 0f)
            val lid = if (b in 2.6f..2.84f) abs(b - 2.72f) / 0.12f else if (b in 3.1f..3.34f) abs(b - 3.22f) / 0.12f else 1f
            val r = e[2] * f.k; val c = f.toScreen(e[0], e[1])
            glowEye(Offset(c.x - r * 1.35f, c.y), r, lid * a, a); glowEye(Offset(c.x + r * 1.35f, c.y), r, lid * a, a)
        }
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

    /** Подержал палец на горящем факеле: огонь меняет цвет. */
    override fun hold(p: Offset, minR: Float, t: Float, stage: Stage): Boolean {
        val o = torches.filter { (p - it.at).getDistance() < max(it.high * 0.62f, minR) }.minByOrNull { (p - it.at).getDistance() } ?: return false
        if (!o.lit) return false
        o.hue = (o.hue + 1) % (FLAMES.size + 1)
        stage.sfx.ignite()
        return true
    }

    override fun grab(p: Offset, minR: Float, t: Float, stage: Stage): Boolean {
        if (!spiderOut(t) || spiderFled > 0f || (p - Offset(WEB_X, spiderY(t) + 25f)).getDistance() > max(70f, minR * 1.3f)) return false
        spiderFled = t
        return true
    }

    override fun tap(p: Offset, minR: Float, t: Float, stage: Stage): Hit {
        if (t - rollAt in 0f..ROLL && rolling(t).let { (c, w, _) -> (p - Offset(c.x, c.y - w * 0.4f)).getDistance() < max(w * 0.6f, minR * 1.4f) }) {
            if (t - hopAt > 0.6f) { hopAt = t; stage.sfx.pop(false) }
            return Hit.DONE
        }
        if (seen > 0.6f && p.x in 440f..610f && p.y in 470f..650f) { bow(t, stage); return Hit.DONE }
        if (t - bonesAt in 0f..bonesEnd() && p.x in 60f..400f && p.y in 880f..1170f) {
            if (t - bonesAt > 0.8f && headAt < 0f) { headAt = t; stage.bump("skull"); speak(Jokes.next(Jokes.Kind.SKELETON), t + 1.7f) { it.toScreen(232f, 850f) }; stage.sfx.bones(); stage.after(2_600) { stage.sfx.bones() }; stage.after(5_700) { stage.sfx.knock() } }
            return Hit.DONE
        }
        // у факела ловим и пламя, и чашу
        val torch = torches.filter { (p - it.at).getDistance() < max(it.high * 0.62f, minR) }.minByOrNull { (p - it.at).getDistance() }
        if (torch == null) {
            if (torches.any { it.lit } && p.x in 440f..585f && p.y in 310f..625f) { burst(t, stage); return Hit.DONE }
            BANDS.indices.firstOrNull { i -> BANDS[i].let { p.y >= it[0] && p.y < it[1] && p.x in it[2]..it[3] } }?.let { sing(it, t, stage); return Hit.DONE }
            if (p.x in 50f..390f && p.y in 1090f..1330f) { rise(t, stage); return Hit.DONE }
            if (p.x in 90f..350f && p.y in 520f..790f || (p - EYE).getDistance() < max(90f, minR)) { stare(p, t, stage); return Hit.DONE }
            return Hit.NONE
        }
        torch.lit = !torch.lit; torch.changed = t
        if (torch.relight > 0f) { torch.relight = -1f; if (torch.lit) { stage.sfx.ignite(); return Hit.DONE } }
        if (!torch.lit) { torch.hue = 0; torches.forEach { it.relight = -1f } }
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
        clock = t
        for (o in torches) {
            if (o.relight in 0f..t) { o.relight = -1f; o.lit = true; o.changed = t }
            o.tinted += ((if (o.hue > 0) 1f else 0f) - o.tinted) * min(1f, dt * 5f)
            o.dark += ((if (o.lit) 0f else 1f) - o.dark) * min(1f, dt * (if (o.lit) 4f else 6f))
            place(o.off, f, o.offX, o.offY, alpha = max(o.dark, 0.30f * flicker(t + o.phase * 7, 4.3f + o.phase * 0.3f)))
        }
        if (t - portalAt in 0f..PORTAL) portal(f, t)
        steps(f, t)
        if (spiderSoon.due(dt)) weave(t)
        if (bonesSoon.due(dt)) rise(t, null)
        val ready = torches.none { it.lit } && t - darkAt > 1.6f && !(bowed && t - bowAt > 5.4f)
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
        hurt(f, t)
        crowd(f, t)
        skeleton(f, t)
        flight(f, t)
        dangle(f, t)
        blast(f, t)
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
        val s = t - eyeAt; val end = eyeTill - eyeAt
        if (s < 0f || s > end) return
        val u = t - pokeAt
        // от тычка резко зажмурился, потом щурится и наливается красным
        val squint = if (u !in 0f..4f) 1f else if (u < 0.75f) 1f - smooth(u / 0.08f) else 0.55f * smooth((u - 0.75f) / 0.2f) + 0.45f * smooth((u - 2.6f) / 1.2f)
        val sore = if (u in 0f..6f) smooth(u / 0.3f) * (1f - smooth((u - 3.5f) / 2.5f)) else 0f
        val jolt = if (u in 0f..0.6f) (1f - u / 0.6f) * 5f * sin(u * 60f) else 0f
        val blink = if (s % 1.9f in 1.4f..1.62f) kotlin.math.abs(s % 1.9f - 1.51f) / 0.11f else 1f
        val open = smooth(s / 0.7f) * (1f - smooth((s - end + 0.5f) / 0.5f)) * min(blink, squint)
        val c = f.toScreen(EYE.x + jolt, EYE.y); val w = 27f * f.k; val h = 14f * f.k * open
        rotate(27f, c) {
            fun almond(w: Float, h: Float) = Path().apply { moveTo(c.x - w, c.y); cubicTo(c.x - w * 0.5f, c.y - 1.5f * h, c.x + w * 0.4f, c.y - 1.4f * h, c.x + w, c.y); cubicTo(c.x + w * 0.4f, c.y + 1.2f * h, c.x - w * 0.5f, c.y + 1.2f * h, c.x - w, c.y); close() }
            val lids = smooth(s / 0.5f) * (1f - smooth((s - end + 0.4f) / 0.4f))
            // кора вокруг глаза темнеет и собирается в складки
            scale(1f, 0.62f, c) { drawCircle(Brush.radialGradient(0f to Color(0xFF050303).copy(alpha = 0.92f * lids), 0.55f to Color(0xFF0B0705).copy(alpha = 0.72f * lids), 1f to Color.Transparent, center = c, radius = w * 1.75f), w * 1.75f, c) }
            for (n in 1..2) drawPath(almond(w * (1.06f + 0.16f * n), h * (1.05f + 0.30f * n) + 2.4f * n * f.k), Color(0xFF6A4730).copy(alpha = lids * 0.55f / n), style = Stroke((2.6f - 0.6f * n) * f.k))
            if (h > 0.8f * f.k) {
                clipPath(almond(w, h)) {
                    drawRect(Brush.radialGradient(listOf(Color(0xFFB08A4C), Color(0xFF6B4A24), Color(0xFF1F1209)), c, w), Offset(c.x - w, c.y - w), Size(2 * w, 2 * w))
                    val e = Offset(c.x + look.x * w * 0.36f, c.y + look.y * h * 0.3f); val r = 13.5f * f.k
                    drawCircle(Brush.radialGradient(0f to Color(0xFFFFD257), 0.55f to Color(0xFFE07A18), 0.9f to Color(0xFF5A2106), 1f to Color(0xFF1C0A03), center = e, radius = r), r, e)
                    if (sore > 0.01f) drawRect(Color(0xFFE0301C).copy(alpha = 0.42f * sore), Offset(c.x - w, c.y - w), Size(2 * w, 2 * w))
                    drawOval(Color(0xFF070302), Offset(e.x - 2.9f * f.k, e.y - 11.5f * f.k), Size(5.8f * f.k, 23f * f.k))
                    drawCircle(Color.White.copy(alpha = 0.75f), 1.9f * f.k, Offset(e.x - 4.4f * f.k, e.y - 4.6f * f.k))
                    drawRect(Brush.verticalGradient(listOf(Color(0xE6000000), Color.Transparent), c.y - 1.2f * h, c.y + 0.1f * h), Offset(c.x - w, c.y - w), Size(2 * w, w + 0.1f * h))
                }
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFA530).copy(alpha = 0.22f * open), Color.Transparent), c, w * 1.6f), w * 1.6f, c)
            }
        }
    }

    /** После тычка: слеза и кусочки коры. */
    private fun DrawScope.hurt(f: Fit, t: Float) {
        val u = t - pokeAt
        if (u !in 0f..3f) return
        repeat(9) { i ->
            val v = u - 0.03f * i
            if (v !in 0f..1.1f) return@repeat
            val side = (i - 4) * 26f + 12f * sin(i * 3.7f)
            val c = f.toScreen(EYE.x + side * (0.5f + v), EYE.y - 90f * v + 330f * v * v)
            rotate(v * 300f * (if (i % 2 == 0) 1f else -1f) + i * 40f, c) { drawRect(Color(0xFF5B402A).copy(alpha = 1f - smooth((v - 0.7f) / 0.4f)), Offset(c.x - 5f * f.k, c.y - 2.4f * f.k), Size((7f + 4f * (i % 3)) * f.k, 4.8f * f.k)) }
        }
        val w = u - 1.0f
        if (w in 0f..1.6f) {
            val r = 6.5f * f.k * smooth(w / 0.4f); val c = f.toScreen(EYE.x - 14f, EYE.y + 14f + 95f * max(0f, w - 0.45f) * max(0f, w - 0.45f) + 8f * w); val a = 1f - smooth((w - 1.25f) / 0.35f)
            val drop = Path().apply { moveTo(c.x, c.y - 2.1f * r); cubicTo(c.x + 0.3f * r, c.y - 1.1f * r, c.x + r, c.y - 0.6f * r, c.x + r, c.y); cubicTo(c.x + r, c.y + 1.3f * r, c.x - r, c.y + 1.3f * r, c.x - r, c.y); cubicTo(c.x - r, c.y - 0.6f * r, c.x - 0.3f * r, c.y - 1.1f * r, c.x, c.y - 2.1f * r); close() }
            if (r > 0.3f) { drawPath(drop, Brush.linearGradient(listOf(Color(0xFFFFE2A8), Color(0xFFD98A2B)), Offset(c.x - r, c.y - 2 * r), Offset(c.x + r, c.y + r)), alpha = a * 0.9f); drawCircle(Color.White.copy(alpha = 0.8f * a), r * 0.24f, Offset(c.x - r * 0.35f, c.y - r * 0.1f)) }
        }
    }

    private fun DrawScope.fire(o: Torch, f: Fit, t: Float) {
        val live = 1f - o.dark
        if (live > 0.02f) {
            val c = f.toScreen(o.at.x, o.at.y - o.high * 0.2f)
            val r = o.high * (1.25f + 0.2f * flicker(t + o.phase, 5f)) * f.k
            val warm = 1f - o.tinted; val cold = FLAMES[(o.hue - 1).coerceAtLeast(0)]
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFA63D).copy(alpha = 0.22f * live * warm), Color(0xFFFF6A00).copy(alpha = 0.07f * live * warm), Color.Transparent), c, r), r, c)
            if (o.tinted > 0.02f) drawCircle(Brush.radialGradient(listOf(cold.copy(alpha = 0.42f * live * o.tinted), cold.copy(alpha = 0.13f * live * o.tinted), Color.Transparent), c, r * 1.35f), r * 1.35f, c)
            // волны бегут по огню снизу вверх: у чаши он держится, кончик пляшет
            val tall = live * (0.94f + 0.16f * sin(t * 6.1f + o.phase) * sin(t * 2.3f + o.phase * 2))
            // ветер из арки прижимает пламя в сторону от неё
            val blow = wind(o.at, t); val lean = 1.25f * blow * (if (o.at.x > 509f) 1f else -1f)
            mesh(o.flame, f, min(1f, live * 1.6f), if (o.hue > 0) DYES[o.hue - 1] else null) { i ->
                val h = ((o.bottom - py[i]) / o.high).coerceIn(0f, 1f)
                val loose = h.pow(1.25f)
                dx = o.w * loose * (lean + 0.17f * sin(t * 7.4f - h * 5.5f + o.phase) + 0.08f * sin(t * 13.1f - h * 11f + o.phase * 3))
                dy = h * o.high * (1f - tall + 0.38f * blow) + o.high * loose * 0.05f * sin(t * 11f + px[i] * 0.2f)
            }
            repeat(5) { i -> // искры
                val u = (t * (0.45f + 0.09f * i) + i * 0.37f + o.phase) % 1f
                val p = f.toScreen(o.at.x + o.w * (0.30f * sin(i * 2.4f + o.phase) + 0.22f * sin(u * 7f + i)), o.bottom - o.high * (0.35f + 1.15f * u))
                drawCircle((if (o.hue > 0) FLAMES[o.hue - 1] else Color(0xFFFFB14A)).copy(alpha = live * (1f - u) * min(1f, u * 6f)), o.w * 0.016f * (1.3f - u * 0.6f) * f.k, p)
            }
        }
        val gone = t - o.changed
        if (!o.lit && gone in 0f..3.4f) repeat(6) { i -> // дымок от погашенного
            val u = (gone - i * 0.22f) / 2.2f
            if (u in 0f..1f) puff(f.toScreen(o.at.x + o.w * 0.25f * sin(u * 5f + i), o.bottom - o.high * (0.2f + 1.3f * u)), o.w * (0.18f + 0.5f * u) * f.k, i * 60f + u * 50f, 0.4f * smooth(u / 0.15f) * (1f - u))
        }
    }

    /** Гость в арке: проступает из тумана, фонарь светит. На поклон отвечает поклоном и машет рукой. */
    private fun DrawScope.visitor(f: Fit, t: Float) {
        val a = smooth(seen)
        val b = if (bowed) t - bowAt else -1f
        // стоит, наклоняется, кланяется, выпрямляется, машет
        val pose = when { b < 0.15f -> 0; b < 0.42f -> 1; b < 1.75f -> 2; b < 2.05f -> 1; b < 2.5f -> 0; b < 4.6f -> 3; else -> 0 }
        val k = 150f * (0.90f + 0.10f * a) / guests[0].height
        val img = guests[pose]; val w = img.width * k; val high = img.height * k
        val sway = if (pose == 3) 2.6f * sin((b - 2.5f) * 7.5f) else 0.5f * sin(t * 1.1f)
        sprite(img, f, 520f, 640f, w, turn = sway, alpha = a, high = 1f + 0.008f * sin(t * 1.7f))
        val l = LIGHTS[pose]
        val c = f.toScreen(520f - w / 2 + w * l.x, 640f - high + high * l.y)
        val glow = (64f + 9f * flicker(t, 4f)) * f.k
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC163).copy(alpha = 0.50f * a), Color(0xFFFF9327).copy(alpha = 0.16f * a), Color.Transparent), c, glow), glow, c)
        // свет фонаря на ступенях
        val s = f.toScreen(500f, 642f); val r = 74f * f.k
        drawOval(Brush.radialGradient(listOf(Color(0xFFFFB04D).copy(alpha = 0.20f * a), Color.Transparent), s, r), Offset(s.x - r, s.y - r * 0.28f), Size(2 * r, 0.7f * r))
    }

    /** Ступенька, на которую нажали, вспыхивает, и от неё поднимаются искры. */
    private fun DrawScope.steps(f: Fit, t: Float) = BANDS.forEachIndexed { i, b ->
        val s = t - sung[i]
        if (s !in 0f..1.6f) return@forEachIndexed
        val a = smooth(s / 0.06f) * (1f - smooth((s - 0.15f) / 1.4f))
        val c = Color.hsv(28f + 300f * i / BANDS.size, 0.62f, 1f)
        val mid = f.toScreen((b[2] + b[3]) / 2, (b[0] + b[1]) / 2)
        val w = (b[3] - b[2]) * 0.62f * f.k; val h = (b[1] - b[0]) * 0.75f * f.k
        scale(1f, h / w, mid) { drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.55f * a), c.copy(alpha = 0.22f * a), Color.Transparent), mid, w), w, mid, blendMode = androidx.compose.ui.graphics.BlendMode.Plus) }
        repeat(9) { n ->
            val u = (s / 1.6f).coerceIn(0f, 1f); val x = b[2] + (b[3] - b[2]) * (0.1f + 0.8f * ((n * 0.618f + i * 0.31f) % 1f))
            drawCircle(c.copy(alpha = 0.9f * (1f - u)), 3.4f * (1.2f - u) * f.k, f.toScreen(x + 9f * sin(u * 6f + n), b[0] + 12f - (50f + 13f * (n % 4)) * u))
        }
    }

    private fun DrawScope.flight(f: Fit, t: Float) {
        val s = t - batsAt
        if (s !in 0f..BATS) return
        for (b in flock) {
            val u = (s - b.go) / b.dur
            if (u !in 0f..1f) continue
            val v = u * u * (1.6f - 0.6f * u); val w = 1f - v
            val x = w * w * 509f + 2 * w * v * b.bend.x + v * v * b.to.x + 14f * sin(t * 5f + b.phase); val y = w * w * 450f + 2 * w * v * b.bend.y + v * v * b.to.y + 16f * sin(t * 6.3f + b.phase * 2)
            bat(bats, f.toScreen(x, y), b.size * (0.10f + 1.0f * v) * f.k, t * b.flap + b.phase, 9f * sin(t * 4f + b.phase), smooth(u / 0.06f))
        }
    }

    private fun DrawScope.dangle(f: Fit, t: Float) {
        if (!spiderOut(t)) return
        val y = spiderY(t); val sway = 9f * sin(t * 0.9f) * (y / 420f).coerceIn(0f, 1f)
        val top = f.toScreen(WEB_X, 0f); val c = f.toScreen(WEB_X + sway, y)
        if (c.y < -60f * f.k) return
        drawLine(Color(0xFFDCE6F5).copy(alpha = 0.38f), Offset(top.x, min(0f, top.y)), c, 1.5f * f.k)
        // перебирает лапами, когда удирает
        val hurry = if (spiderFled > 0f) 5f * sin(t * 40f) else 2f * sin(t * 2.2f)
        val w = 92f * f.k; val h = w * spider.height / spider.width
        rotate(hurry, c) { drawImage(spider, dstOffset = IntOffset((c.x - w / 2).toInt(), (c.y - 3f * f.k).toInt()), dstSize = IntSize(w.toInt(), h.toInt()), colorFilter = NIGHT) }
    }

    /** Поднимается из-за валуна, машет, подпирает щёки. Нажмёшь — голова отлетает, он её ловит и надевает обратно. */
    private fun DrawScope.skeleton(f: Fit, t: Float) {
        val s = t - bonesAt; val end = bonesEnd()
        if (s !in 0f..end) return
        val up = smooth(s / 0.8f) * (1f - smooth((s - end + 0.8f) / 0.8f))
        val hill = Path().apply {
            BOULDER.forEachIndexed { i, q -> val p = f.toScreen(q.x, q.y); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            val r = f.toScreen(420f, 700f); val l = f.toScreen(0f, 700f)
            lineTo(r.x, r.y); lineTo(l.x, l.y); close()
        }
        val h = if (headAt > 0f) t - headAt else -1f
        val x = 232f; val ground = 1152f + 250f * (1f - up)
        val k = 1.12f
        clipPath(hill) {
            if (h in 0f..HEAD) {
                val art = headless
                val left = x - art.w * k / 2; val top = ground - art.h * k
                place(art.body, f, left, top, art.w * k, art.h * k, tint = DUSK)
                // голова: взлетела, упала в руки, он её подержал и надел
                val neck = Offset(art.skull.x, art.skull.y + 66f)
                val fly = h / 1.5f; val put = smooth((h - 4.6f) / 0.9f)
                val lift = if (fly < 1f) 210f * 4f * fly * (1f - fly) else 0f
                val held = smooth((h - 1.3f) / 0.4f) * (1f - put)
                val cx = left + (art.skull.x + (neck.x - art.skull.x) * maxOf(held, put)) * k + 7f * held * sin(h * 6f); val cy = top + (art.skull.y + 44f * maxOf(held, put)) * k - lift
                val c = f.toScreen(cx, cy)
                val hw = art.head.width * k * f.k; val hh = art.head.height * k * f.k
                rotate(if (fly < 1f) 720f * fly * (1.2f - 0.2f * fly) else 14f * held * sin(h * 5f), c) { drawImage(art.head, dstOffset = IntOffset((c.x - hw / 2).toInt(), (c.y - hh / 2).toInt()), dstSize = IntSize(hw.toInt(), hh.toInt()), colorFilter = DUSK) }
            } else {
                val v = if (h > HEAD) h - HEAD + 1.2f else s
                val pose = if (h > HEAD) 2 else when { v < 1.5f -> 0; v < 5f -> 1; else -> 2 }
                val img = bones[pose]
                sprite(img, f, x, ground, img.width * k, turn = if (pose == 1) 2.4f * sin(v * 7f) else 1.2f * sin(t * 1.6f), tint = DUSK, high = 1f + 0.01f * sin(t * 2.2f))
            }
        }
    }

    /** Скелет с отлетевшей головой: голова и тело отдельно. */
    private class SkullArt(b: Bitmap) {
        val w = b.width.toFloat(); val h = b.height.toFloat()
        /** Середина черепа на картинке. */
        val skull: Offset
        val head: ImageBitmap
        val body: ImageBitmap
        init {
            val n = b.width; val px = IntArray(n * b.height); b.getPixels(px, 0, n, 0, 0, n, b.height)
            // череп висит отдельно от рук и рёбер: обходим его от верхней точки
            val mine = BooleanArray(px.size); val queue = ArrayDeque<Int>()
            fun solid(i: Int) = px[i] ushr 24 > 150
            for (y in 0 until b.height) { val i = (0 until n).firstOrNull { solid(y * n + it) } ?: continue; queue += y * n + i; mine[y * n + i] = true; break }
            while (queue.isNotEmpty()) { val i = queue.removeFirst(); for (j in intArrayOf(i - 1, i + 1, i - n, i + n)) if (j in px.indices && !mine[j] && solid(j) && j / n < b.height * 0.36f) { mine[j] = true; queue += j } }
            repeat(2) { val was = mine.copyOf(); for (i in px.indices) if (was[i]) for (j in intArrayOf(i - 1, i + 1, i - n, i + n)) if (j in px.indices) mine[j] = true }
            var l = n; var r = 0; var t = b.height; var d = 0
            for (i in px.indices) if (mine[i]) { l = min(l, i % n); r = max(r, i % n); t = min(t, i / n); d = max(d, i / n) }
            val top = IntArray(px.size) { if (mine[it]) px[it] else 0 }
            head = Bitmap.createBitmap(top, l + t * n, n, r - l + 1, d - t + 1, Bitmap.Config.ARGB_8888).asImageBitmap()
            // дымок между шеей и головой уходит вместе с головой
            body = Bitmap.createBitmap(IntArray(px.size) { if (mine[it] || it / n < d + 34 && it % n in l - 4..r + 4 && px[it] ushr 24 < 235) 0 else px[it] }, n, b.height, Bitmap.Config.ARGB_8888).asImageBitmap()
            skull = Offset((l + r) / 2f, (t + d) / 2f)
        }
    }

    private companion object {
        const val PORTAL = 14f
        const val WIND = 2.7f
        val HAZE = androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFFBFD0EA))
        const val BATS = 5f
        const val SPIDER = 14f
        const val WEB_X = 620f
        const val BONES = 9f
        /** Сколько длится весь фокус с головой. */
        const val HEAD = 6f
        /** Цвета огня и то, как перекрасить нарисованное пламя. */
        val FLAMES = listOf(Color(0xFF47F06A), Color(0xFF46A8FF), Color(0xFFB45CFF))
        val DYES = FLAMES.map { c ->
            // яркость пламени остаётся, цвет меняется, середина светлая
            fun row(k: Float) = floatArrayOf(0.30f * k, 0.85f * k + 0.10f, 0.25f, 0f, 26f * k)
            ColorMatrixColorFilter(row(c.red) + row(c.green) + row(c.blue) + floatArrayOf(0f, 0f, 0f, 1f, 0f))
        }
        /** Ступени снизу вверх: верх, низ, левый и правый край. */
        val BANDS = listOf(
            floatArrayOf(1600f, 1672f, 270f, 650f), floatArrayOf(1485f, 1600f, 290f, 790f), floatArrayOf(1385f, 1485f, 300f, 755f), floatArrayOf(1305f, 1385f, 350f, 770f), floatArrayOf(1235f, 1305f, 375f, 715f),
            floatArrayOf(1172f, 1235f, 335f, 660f), floatArrayOf(1118f, 1172f, 285f, 600f), floatArrayOf(1066f, 1118f, 250f, 550f), floatArrayOf(1022f, 1066f, 232f, 520f), floatArrayOf(982f, 1022f, 255f, 515f),
            floatArrayOf(946f, 982f, 290f, 525f), floatArrayOf(915f, 946f, 340f, 545f), floatArrayOf(885f, 915f, 385f, 570f), floatArrayOf(850f, 885f, 440f, 630f), floatArrayOf(800f, 850f, 500f, 690f),
            floatArrayOf(750f, 800f, 560f, 740f), floatArrayOf(690f, 750f, 570f, 720f), floatArrayOf(635f, 690f, 480f, 690f),
        )
        /** До, ре, ми… две октавы, потом сначала верхние ноты. В полутонах от «до» второй октавы. */
        val SCALE = intArrayOf(-12, -10, -8, -7, -5, -3, -1, 0, 2, 4, 5, 7, 9, 11, 12, 12, 12, 12)
        /** Начало мелодии «В лесу родилась ёлочка»: ступень и когда нажать. */
        val TUNE = listOf(4 to 0f, 9 to 0.45f, 9 to 0.9f, 8 to 1.35f, 9 to 1.8f, 7 to 2.25f, 4 to 2.7f, 4 to 3.15f, 4 to 3.9f, 9 to 4.35f, 9 to 4.8f, 10 to 5.25f, 8 to 5.7f, 11 to 6.15f)
        /** Верх левого валуна: скелет выглядывает из-за него. */
        val BOULDER = listOf(Offset(0f, 1135f), Offset(15f, 1125f), Offset(60f, 1100f), Offset(140f, 1105f), Offset(230f, 1130f), Offset(300f, 1160f), Offset(350f, 1200f), Offset(420f, 1290f))
        const val ROLL = 6.2f
        const val LOOK = 5.5f
        /** Сколько смотрит весь лес. */
        const val CROWD = 5f
        /** Где в темноте прячутся глаза: место и размер. */
        val CROWD_EYES = listOf(
            floatArrayOf(62f, 742f, 9f), floatArrayOf(300f, 756f, 8f), floatArrayOf(128f, 806f, 7f), floatArrayOf(196f, 590f, 8f), floatArrayOf(330f, 640f, 7f), floatArrayOf(60f, 585f, 10f),
            floatArrayOf(236f, 838f, 7f), floatArrayOf(44f, 846f, 8f), floatArrayOf(760f, 620f, 8f), floatArrayOf(850f, 720f, 10f), floatArrayOf(800f, 860f, 9f), floatArrayOf(885f, 560f, 7f), floatArrayOf(700f, 540f, 7f),
        )
        val EYE = Offset(203f, 676f)
        /** Где фонарь у гостя в каждой позе, в долях картинки. */
        val LIGHTS = listOf(Offset(0.234f, 0.41f), Offset(0.458f, 0.41f), Offset(0.41f, 0.64f), Offset(0.224f, 0.47f))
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
