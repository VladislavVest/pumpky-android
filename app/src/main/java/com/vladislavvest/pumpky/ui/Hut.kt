package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.Jokes
import com.vladislavvest.pumpky.tr
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Избушка на курьих ногах. Картинка лежит на гибкой сетке, поэтому дом качается и переступает, а фонарь висит и колышется.
 * Свет в окне и в фонаре гасится накладками. Все точки в пикселях картинки (hut.jpg).
 */
class HutScene(res: Resources) : Living(res, R.drawable.hut, R.drawable.hut_sky, bias = 0.41f) {
    // Сцена чуть сдвинута, чтобы на узком телефоне луна и фонарь слева оставались целыми.
    override val moon = Offset(177f, 169f)
    override val moonR = 102f
    override val shade = MoonShade(res, R.drawable.moon_hut, R.drawable.moon_hut_halo)
    override val moonLight = Color(0xFFEFE0FF) to Color(0xFFB58CF0)

    /** Кусок картинки и то, насколько каждая его точка слушается дома, лап и фонаря. */
    private class Part(val s: Sheet) {
        val body = s.weights(::bodyAt)
        val footL = s.weights { x, y -> footAt(x, y, 290f) }
        val footR = s.weights { x, y -> footAt(x, y, 580f) }
        val lamp = s.weights(::lampAt)
    }

    private val picture = Part(Sheet(base, 0f, 0f, 26, 46))
    private val lampPicture = Part(Sheet(Bitmap.createBitmap(base, 100, 500, 126, 160), 100f, 500f, 14, 16))
    private val windowOff = Part(Sheet(bitmap(R.drawable.hut_window), 552f, 450f, 8, 8))
    private val lampOff = Part(Sheet(bitmap(R.drawable.hut_lamp), 28f, 420f, 38, 40))
    private val waterOff = bitmap(R.drawable.hut_water).asImageBitmap()

    private var windowLit = true
    private var lampLit = true
    private var windowAt = -100f
    private var windowDark = 0f
    private var lampDark = 0f
    private var lampKick = -100f
    private var knockAt = -100f
    private var danceAt = -100f
    private val knocks = Taps(3)
    private var look = Offset.Zero

    // куда сейчас сдвинут дом
    private var lean = 0f; private var drop = 0f; private var liftL = 0f; private var liftR = 0f; private var swing = 0f

    // приколы
    private val witch = Witch(res)
    private val hand by lazy { Sheet(dusky(bitmap(R.drawable.folk_hand)), 0f, 0f, 6, 10) }
    private val broom by lazy { picture(R.drawable.broom) }
    private val broomGone by lazy { picture(R.drawable.broom_gone) }
    private val frogs = listOf(picture(R.drawable.frog1), picture(R.drawable.frog2))
    private var greenAt = -100f
    private var handAt = -100f
    private var handPlace = Offset(300f, 1450f)
    /** Когда рука скроется: пока водяной шутит, она ждёт. */
    private var handEnd = -100f
    private var shakenAt = -100f
    private var shakenTill = -100f
    private var tripAt = -100f
    private var trip = 0f
    private var doorAt = -100f
    private var answerFor = 0f
    private var noteAt = -100f
    override val perch = Perch(Offset(540f, 268f), 118f) { house(540f, 268f, it) }
    private var sweepAt = -100f
    private var frogPad = 0
    private var frogTo = 0
    private var frogAt = -100f
    private var clock = 0f
    private val sweepSoon = Chance(90f, 200f)

    override val tricks = listOf(
        Trick(tr("Ведьма из трубы (поймай её пальцем)", "A witch from the chimney (catch her)")) { t, s -> brew(t, s) },
        Trick(tr("Рука из болота (нажми на неё)", "The hand from the swamp (tap it)")) { t, s -> wave(Offset(300f, 1470f), t, s) },
        Trick(tr("Мухоморы: всё плывёт", "Toadstools: everything floats")) { t, s -> swim(t, s) },
        Trick(tr("Стук в дверь", "Knock on the door")) { t, s -> door(t, s) },
        Trick(tr("Записка под дверью (нажми на неё)", "A note under the door (tap it)")) { t, s -> if (!DoorNote.waiting) { DoorNote.force(); slide(t + 0.4f, s) } },
        Trick(tr("Веник метёт сам", "The broom sweeps by itself")) { t, s -> sweep(t, s) },
        Trick(tr("Лягушка прыгает", "The frog jumps")) { t, s -> leap(t, s) },
        Trick(tr("Сова на крыше (разбуди её)", "The owl on the roof (wake her)")) { t, s -> callOwl(t, s) },
        Trick(tr("Шутка №667, супер редкая", "Joke no. 667, super rare")) { t, s -> doorAt = t; s.sfx.knock(); golden(t, s) },
        Trick(tr("Луна: весь месяц за 14 секунд", "The moon: a whole month in 14 seconds")) { t, _ -> shade.demo(t) },
    )

    private fun brew(t: Float, stage: Stage) {
        if (t - greenAt in 0f..BREW || witch.busy(t)) return
        greenAt = t
        stage.sfx.whisper()
        stage.after(2_400) {
            Witch.chimney(IMAGE_W, Offset(653f, 215f), moon) { way, secs, loop -> witch.launch(clock, way, secs, loop) }
            stage.sfx.gust()
            if (Random.nextBoolean()) stage.after(1_000) { stage.sfx.laugh(0.35f) }
        }
    }

    /** Пока рука торчит, её никто не дёргает: следующая вынырнет, когда эта уйдёт под воду. */
    private fun wave(at: Offset, t: Float, stage: Stage) {
        if (t in handAt..handEnd) return
        handAt = t; handPlace = at; shakenAt = -100f; shakenTill = -100f
        stage.sfx.splash(); sinkAt(t + HAND, t, stage)
    }

    private fun sinkAt(end: Float, t: Float, stage: Stage) {
        handEnd = end
        stage.after(((end - 1f - t) * 1000).toLong()) { if (handEnd == end) stage.sfx.splash() }
    }

    private fun handScale() = 0.55f + 0.45f * (handPlace.y - 1370f) / 230f

    private fun onHand(p: Offset, minR: Float, t: Float): Boolean {
        if (t !in handAt + 0.5f..handEnd - 0.9f) return false
        val k = handScale(); val tall = hand.bmp.height * 0.87f * k
        return p.y in handPlace.y - tall - 20f..handPlace.y + 30f && kotlin.math.abs(p.x - handPlace.x) < max(hand.bmp.width / 2f * k, minR)
    }

    /** Нажали на руку: трясётся, будто её пожали, и водяной шутит. Пока шутит, новую не начинает. */
    private fun shake(t: Float, stage: Stage) {
        shakenAt = t
        stage.sfx.knock()
        if (t < shakenTill) return
        stage.sfx.splash(); stage.bump("hand")
        shakenTill = t + 0.25f + speak(Jokes.next(Jokes.Kind.HAND), t + 0.25f) { it.toScreen(handPlace.x, handPlace.y - hand.bmp.height * 0.87f * handScale() - 12f) }
        sinkAt(max(handEnd, shakenTill + 1f), t, stage)
    }

    /** Минуту всё плывёт. Ещё раз по мухомору — отпустило раньше. */
    private fun swim(t: Float, stage: Stage) {
        val left = TRIP - (t - tripAt)
        tripAt = if (left in 2f..TRIP) t - TRIP + 2f else t
        stage.sfx.whisper()
    }

    private fun door(t: Float, stage: Stage) {
        // длинный ответ можно не дочитывать, но сразу его не перебиваем
        if (t - doorAt in 0f..min(3.4f, 0.8f + answerFor)) return
        doorAt = t; val rare = kotlin.random.Random.nextInt(Jokes.RARE_ONE_IN) == 0
        if (rare) golden(t, stage) else answerFor = speak(Jokes.next(Jokes.Kind.DOOR), t + 0.8f) { house(345f, 480f, it) }
        stage.bump("door")
        if (DoorNote.knock()) slide(t + 1.6f, stage)
        stage.sfx.knock(); stage.after(260) { stage.sfx.knock() }; stage.after(750) { stage.sfx.creak() }
    }

    /** Та самая 667-я шутка, золотыми буквами. */
    private fun golden(t: Float, stage: Stage) {
        answerFor = speak(Jokes.rare, t + 0.8f, gold = true) { house(345f, 480f, it) }
        stage.after(800) { stage.sfx.gold(); stage.achieve("joke667") }
    }

    /** Из-под двери выползает записка. */
    private fun slide(at: Float, stage: Stage) {
        noteAt = at
    }

    private fun sweep(t: Float, stage: Stage) {
        if (t - sweepAt in 0f..SWEEP) return
        sweepAt = t
    }

    private fun leap(t: Float, stage: Stage) {
        if (t - frogAt in 0f..FROG) return
        frogPad = frogTo; frogTo = PADS.indices.filter { it != frogPad }.random(); frogAt = t
        stage.sfx.croak(); stage.after(1_450) { stage.sfx.splash() }
    }

    /** Рука нарисована при ярком свете, а на болоте ночь: темнее и холоднее. */
    private fun dusky(b: Bitmap): Bitmap = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888).also { out ->
        android.graphics.Canvas(out).drawBitmap(b, 0f, 0f, android.graphics.Paint().apply { colorFilter = android.graphics.PorterDuffColorFilter(0xFF8E88A8.toInt(), android.graphics.PorterDuff.Mode.MULTIPLY) })
    }

    private fun near(p: Offset, c: Offset, r: Float) = (p - c).getDistance() < r

    /** Приколы проверяем раньше дома и воды. */
    private fun prank(p: Offset, minR: Float, t: Float, stage: Stage): Boolean {
        when {
            p.x in 600f..706f && p.y in 180f..395f -> brew(t, stage)
            DoorNote.waiting && t > noteAt + 0.6f && near(p, NOTE, max(48f, minR * 1.3f)) -> { noteAt = -100f; stage.sfx.open(); DoorNote.take() }
            p.x in 298f..398f && p.y in 505f..705f -> door(t, stage)
            p.x in 405f..488f && p.y in 490f..628f -> sweep(t, stage)
            near(p, Offset(805f, 1290f), max(82f, minR)) || near(p, Offset(738f, 1370f), max(48f, minR)) || near(p, Offset(840f, 1455f), max(48f, minR)) -> swim(t, stage)
            t - frogAt !in 0f..FROG && near(p, PADS[frogTo] + Offset(0f, -22f), max(50f, minR)) -> leap(t, stage)
            p.y in 1300f..1640f && p.x in 60f..590f -> wave(Offset(p.x.coerceIn(170f, 470f), p.y.coerceIn(1370f, 1600f)), t, stage)
            else -> return false
        }
        return true
    }

    override fun grab(p: Offset, minR: Float, t: Float, stage: Stage): Boolean = witch.tap(p, minR, t, stage) { text, at, place -> speak(text, at, place = place) }

    override fun tap(p: Offset, minR: Float, t: Float, stage: Stage): Hit {
        val sfx = stage.sfx
        look = Offset(((p.x - WINDOW.x) / 300f).coerceIn(-1f, 1f), ((p.y - WINDOW.y) / 300f).coerceIn(-1f, 1f))
        if ((p - WINDOW).getDistance() < max(58f, minR)) {
            windowLit = !windowLit; windowAt = t
            sfx.light()
            if (!windowLit) stage.after(1_100) { if (!windowLit) { sfx.whisper(); stage.achieve("hut_eyes") } }
            return Hit.DONE
        }
        if ((p - LAMP).getDistance() < max(52f, minR)) { lampLit = !lampLit; lampKick = t; sfx.light(); return Hit.DONE }
        if (onHand(p, minR, t)) { shake(t, stage); return Hit.DONE }
        if (prank(p, minR, t, stage)) return Hit.DONE
        val onHouse = p.y in 200f..860f && p.x > 340f - (p.y - 200f) * 0.75f && p.x > 170f && p.x < 640f + (p.y - 200f) * 0.75f && p.x < 880f
        val onLegs = p.y in 860f..1190f && p.x in 180f..700f
        if (!onHouse && !onLegs) return Hit.NONE
        if (dancing(t)) return Hit.DONE
        knockAt = t
        sfx.knock()
        if (knocks.hit(t)) {
            danceAt = t; lampKick = t + 0.8f
            stage.after(700) { shooOwl(t + 0.7f, stage) }
            stage.achieve("hut_dance")
            sfx.creak()
            STOMPS.forEach { s -> stage.after((s * 1000).toLong()) { sfx.stomp() } }
            stage.after(1_500) { sfx.creak() }
        }
        return Hit.DONE
    }

    private fun dancing(t: Float) = t - danceAt in 0f..DANCE

    private fun pose(t: Float) {
        val d = t - danceAt
        lean = 1.1f * sin(t * 0.8f); drop = 0.9f * sin(t * 1.3f); liftL = 0f; liftR = 0f
        fun shake(at: Float, k: Float) { val s = d - at; if (s in 0f..1f) drop += k * exp(-8f * s) * sin(26f * s) }
        if (d in 0f..DANCE) {
            // присела, левая, правая, снова левая, отряхнулась
            drop += 15f * smooth(d / 0.35f) * (1f - smooth((d - 0.4f) / 0.25f))
            fun step(from: Float, to: Float) = if (d in from..to) sin((d - from) / (to - from) * Math.PI.toFloat()) else 0f
            liftL = 34f * step(0.6f, STOMPS[0]) + 24f * step(2.05f, STOMPS[2])
            liftR = 34f * step(1.32f, STOMPS[1])
            fun side(from: Float, to: Float) = smooth((d - from) / 0.3f) * (1f - smooth((d - to) / 0.35f))
            lean += 17f * side(0.5f, 1.1f) - 17f * side(1.25f, 1.85f) + 12f * side(1.98f, 2.45f)
            STOMPS.forEach { shake(it, 9f) }
            val s = d - 2.75f
            if (s > 0f) lean += 7f * exp(-3.2f * s) * sin(24f * s)
        }
        val s = t - knockAt
        if (s in 0f..1f) lean += 4f * exp(-6f * s) * sin(22f * s)
        val k = t - lampKick
        swing = 0.018f * sin(t * 1.7f) + if (k in 0f..8f) 0.085f * exp(-0.7f * k) * sin(4.2f * k) else 0f
    }

    private fun DrawScope.part(p: Part, f: Fit, alpha: Float = 1f) = mesh(p.s, f, alpha) { i ->
        val b = p.body[i]
        // пока лапа в воздухе, дом кренится в другую сторону
        dx = lean * b + swing * (py[i] - HOOK_Y) * p.lamp[i] + (liftL - liftR) * 0.15f * (p.footL[i] + p.footR[i])
        dy = drop * b + (px[i] - 500f) / 380f * lean * 0.35f * b - liftL * p.footL[i] - liftR * p.footR[i]
        if (trip > 0f) {
            // края держим на месте, чтобы не было видно, где кончается картинка
            val hold = smooth(px[i] / 90f) * smooth((941f - px[i]) / 90f) * smooth(py[i] / 90f) * smooth((1672f - py[i]) / 90f) * trip
            dx += hold * (13f * sin(clock * 1.1f + py[i] * 0.011f) + 6f * sin(clock * 1.9f + px[i] * 0.017f))
            dy += hold * 11f * sin(clock * 0.9f + px[i] * 0.012f + py[i] * 0.005f)
        }
    }

    private fun house(x: Float, y: Float, f: Fit) = f.toScreen(x + lean, y + drop + (x - 500f) / 380f * lean * 0.35f)

    override fun DrawScope.draw(f: Fit, t: Float, dt: Float) {
        pose(t)
        clock = t
        val high = t - tripAt
        trip = if (high in 0f..TRIP) smooth(high / 2.5f) * (1f - smooth((high - TRIP + 2f) / 2f)) else 0f
        windowDark += ((if (windowLit) 0f else 1f) - windowDark) * min(1f, dt * 7f)
        lampDark += ((if (lampLit) 0f else 1f) - lampDark) * min(1f, dt * 8f)
        val lamp = max(lampDark, 0.24f * flicker(t, 3.7f))
        part(picture, f)
        // под мухоморами всё плывёт, и луна на минуту снова полная
        shade.run { draw(f, moon, t, 1f - trip) }
        smoke(f, t)
        part(lampPicture, f)
        part(windowOff, f, max(windowDark, 0.2f * flicker(t, 2.3f)))
        part(lampOff, f, lamp)
        place(waterOff, f, 114f, 1260f, alpha = lamp)
        if (!windowLit || windowDark > 0.3f) eyes(f, t)
        broom(f, t, dt)
        frog(f, t)
        swampHand(f, t)
        witch.run { draw(f, t) }
        if (DoorNote.waiting) note(f, t)
        if (trip > 0f) rainbow(t)
    }

    /** Уголок бумаги под дверью: выползает и чуть светится, чтобы заметили. */
    private fun DrawScope.note(f: Fit, t: Float) {
        if (t < noteAt - 5f) noteAt = -100f // часы леса начались заново
        val out = smooth((t - noteAt) / 0.7f)
        if (out <= 0f) return
        val c = house(NOTE.x - 14f * (1f - out), NOTE.y - 26f * (1f - out), f)
        val glow = 46f * f.k * (0.85f + 0.15f * sin(t * 2.6f))
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD98A).copy(alpha = 0.34f * out), Color.Transparent), c, glow), glow, c)
        val w = 46f * f.k; val h = 27f * f.k
        rotate(-9f + 1.2f * sin(t * 1.3f), c) {
            val sheet = Path().apply { moveTo(c.x - w * 0.42f, c.y - h / 2); lineTo(c.x + w * 0.5f, c.y - h * 0.42f); lineTo(c.x + w * 0.46f, c.y + h / 2); lineTo(c.x - w / 2, c.y + h * 0.42f); close() }
            drawPath(sheet, Brush.linearGradient(listOf(Color(0xFFFFF0CC), Color(0xFFDDBB80)), Offset(c.x - w / 2, c.y - h / 2), Offset(c.x + w / 2, c.y + h / 2)), alpha = out)
            repeat(3) { i -> drawLine(Color(0xFF6B4A2A).copy(alpha = 0.7f * out), Offset(c.x - w * 0.32f, c.y + h * (0.24f * i - 0.22f)), Offset(c.x + w * (if (i == 2) 0.05f else 0.34f), c.y + h * (0.24f * i - 0.19f)), 1.7f * f.k) }
        }
    }

    /** Цвета медленно текут по экрану. */
    private fun DrawScope.rainbow(t: Float) {
        val shift = (t * 0.09f) % 1f
        val colors = List(7) { Color.hsv(((it / 6f + shift) % 1f) * 360f, 0.85f, 1f) }
        val sway = size.width * 0.5f * sin(t * 0.4f)
        drawRect(Brush.linearGradient(colors, Offset(sway, 0f), Offset(size.width - sway, size.height)), alpha = 0.42f * trip, blendMode = androidx.compose.ui.graphics.BlendMode.Overlay)
        drawRect(Brush.linearGradient(colors, Offset(size.width, 0f), Offset(0f, size.height)), alpha = 0.10f * trip)
    }

    private fun DrawScope.broom(f: Fit, t: Float, dt: Float) {
        if (sweepSoon.due(dt)) sweepAt = t
        val s = t - sweepAt
        if (s !in 0f..SWEEP) return
        val hang = house(447f, 494f, f)
        val away = smooth(s / 0.25f) * (1f - smooth((s - SWEEP + 0.15f) / 0.15f))
        drawImage(broomGone, dstOffset = IntOffset((hang.x - 35f * f.k).toInt(), hang.y.toInt()), dstSize = IntSize((70f * f.k).toInt(), (118f * f.k).toInt()), alpha = away)
        // слетел с гвоздя, метёт крыльцо, вернулся
        val go = smooth((s - 0.3f) / 0.8f) * (1f - smooth((s - SWEEP + 1.1f) / 0.9f))
        val beat = sin((s - 1.1f) * 5.06f)
        val x = 447f + (330f - 447f) * go + 46f * beat * go; val y = 612f + (727f - 612f) * go - 8f * kotlin.math.abs(beat) * go
        val p = house(x, y, f)
        sprite(broom, f, (p.x - f.left) / f.k, (p.y - f.top) / f.k, 74f + 22f * go, turn = 24f * beat * go, alpha = away)
        if (go > 0.9f) repeat(4) { i ->
            val u = (s * 1.6f + i * 0.25f) % 1f
            puff(house(x - 40f * beat * u + 12f * i - 18f, 726f - 26f * u, f), (8f + 16f * u) * f.k, i * 80f, 0.32f * (1f - u))
        }
    }

    private fun DrawScope.frog(f: Fit, t: Float) {
        val s = t - frogAt
        val from = PADS[frogPad]; val to = PADS[frogTo]
        val flip = if (s in 0f..FROG) to.x < from.x else frogTo % 2 == 1
        if (s in 0.75f..1.45f) {
            val u = (s - 0.75f) / 0.7f
            val c = Offset(from.x + (to.x - from.x) * u, from.y + (to.y - from.y) * u - 130f * sin(u * 3.1416f))
            sprite(frogs[1], f, c.x, c.y, 62f, flip = flip, turn = (if (flip) -1f else 1f) * (-30f + 60f * u), tint = SWAMP)
        } else {
            val at = if (s in 0f..0.75f) from else to
            // дышит, а перед прыжком раздувается и приседает
            val swell = if (s in 0f..0.75f) 1f + 0.10f * sin(s * 26f) * (1f - smooth((s - 0.5f) / 0.1f)) - 0.18f * smooth((s - 0.55f) / 0.15f) else 1f + 0.02f * sin(t * 2.6f)
            sprite(frogs[0], f, at.x, at.y + 2f, 50f, flip = flip, tint = SWAMP, high = swell)
        }
        val r = s - 1.42f
        if (r in 0f..1.8f) ripple(f, to, r / 1.8f)
    }

    private fun DrawScope.ripple(f: Fit, at: Offset, u: Float) = repeat(2) { i ->
        val v = u - i * 0.18f
        if (v in 0f..1f) {
            val c = f.toScreen(at.x, at.y); val rx = (40f + 90f * v) * f.k
            drawOval(Color(0xFFCDBBEF).copy(alpha = 0.35f * (1f - v)), Offset(c.x - rx, c.y - rx * 0.24f), Size(2 * rx, rx * 0.48f), style = androidx.compose.ui.graphics.drawscope.Stroke(2f * f.k))
        }
    }

    /** Рука болотника: выныривает, машет и уходит под воду. */
    private fun DrawScope.swampHand(f: Fit, t: Float) {
        val s = t - handAt
        if (s < 0f || t > handEnd) return
        val up = smooth(s / 1.1f) * (1f - smooth((t - handEnd + 1f) / 0.9f))
        val k = handScale()
        // от нажатия трясётся часто и сильно, потом успокаивается
        val z = t - shakenAt
        val jolt = if (z in 0f..1.6f) exp(-2.2f * z) * smooth(z / 0.05f) else 0f
        val w = hand.bmp.width.toFloat(); val h = hand.bmp.height.toFloat()
        val line = h * 0.87f
        fun DrawScope.arm(alpha: Float, sink: Float) = mesh(hand, f, alpha) { i ->
            val y = py[i]; val free = smooth((line - y) / line)
            val bend = free * free * 34f * sin((s - 1f) * 5.2f) * smooth((s - 1f) / 0.4f) * (1f - smooth((t - handEnd + 1.3f) / 0.4f)) * (1f - jolt) +
                jolt * (free * 46f * sin(z * 41f) + free * free * 16f * sin(z * 67f))
            dx = handPlace.x + (px[i] - w / 2 + bend) * k - px[i]
            dy = handPlace.y + (y - line + sink + jolt * free * 20f * sin(z * 53f)) * k - y
        }
        val water = f.toScreen(0f, handPlace.y).y
        ripple(f, handPlace, (s / 1.6f) % 1f)
        // круг воды с кувшинками проступает на месте, рука поднимается из него
        clipRect(top = water, bottom = size.height, left = 0f, right = size.width) { arm(up, 0f) }
        clipRect(top = 0f, bottom = water, left = 0f, right = size.width) { arm(1f, line * (1f - up)) }
    }

    /** Живой дым из трубы. */
    private fun DrawScope.smoke(f: Fit, t: Float) {
        val puffs = if (dancing(t)) 22 else 16
        repeat(puffs) { i ->
            val u = (t / 7.5f + i / puffs.toFloat()) % 1f
            val turn = i * 57f
            val x = 653f + 26f * u + 105f * u * u + (5f + 14f * u) * sin(u * 6f + i * 1.9f + t * 0.25f)
            val c = house(x, 238f - 205f * u, f)
            val r = (13f + 50f * u) * f.k
            val a = 0.34f * smooth(u / 0.10f) * (1f - smooth((u - 0.30f) / 0.70f))
            // колдовской дым поднимается от трубы вверх, потом рассеивается
            val g = t - greenAt
            val green = if (g in 0f..BREW) smooth((g - u * 1.6f) / 0.5f) * (1f - smooth((g - BREW + 1.8f - u) / 1.2f)) else 0f
            puff(c, r * (1f + 0.4f * green), turn + 40f * u * (if (i % 2 == 0) 1 else -1), a * (1f - green))
            if (green > 0f) puff(c, r * (1f + 0.4f * green), turn + 40f * u, a * 1.9f * green, POTION)
        }
    }

    /** Кто-то смотрит из тёмного окна: моргает и следит за пальцем. */
    private fun DrawScope.eyes(f: Fit, t: Float) {
        val since = t - windowAt
        val a = if (windowLit) 1f - smooth(since / 0.15f) else smooth((since - 0.9f) / 0.7f)
        if (a <= 0.01f) return
        val beat = (since - 0.9f) % 4.3f
        val lid = when {
            since < 1.6f -> smooth((since - 0.9f) / 0.7f) // приоткрываются
            beat < 0.22f -> kotlin.math.abs(beat - 0.11f) / 0.11f
            else -> 1f
        }.coerceIn(0.06f, 1f)
        for (e in EYES) {
            val c = house(e.x, e.y, f)
            val w = 11.5f * f.k; val h = 7.5f * f.k * lid
            val halo = 25f * f.k
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC23D).copy(alpha = 0.38f * a), Color(0xFFFF8A1E).copy(alpha = 0.10f * a), Color.Transparent), c, halo), halo, c)
            rotate(14f, c) {
                val eye = Path().apply { moveTo(c.x - w, c.y); quadraticTo(c.x, c.y - 2 * h, c.x + w, c.y); quadraticTo(c.x, c.y + 2 * h, c.x - w, c.y); close() }
                clipPath(eye) {
                    drawRect(Brush.radialGradient(listOf(Color(0xFFFFF3A6), Color(0xFFFFC52E), Color(0xFFE0650F)), c, w), Offset(c.x - w, c.y - w), Size(2 * w, 2 * w), alpha = a)
                    val p = Offset(c.x + look.x * w * 0.38f, c.y + look.y * h * 0.25f)
                    drawOval(Color(0xFF120803).copy(alpha = a), Offset(p.x - 1.9f * f.k, p.y - 7f * f.k), Size(3.8f * f.k, 14f * f.k))
                }
            }
        }
    }

    companion object {
        private val WINDOW = Offset(648f, 551f)
        private val LAMP = Offset(171f, 582f)
        private val NOTE = Offset(352f, 742f)
        private val EYES = listOf(Offset(629f, 562f), Offset(663f, 571f))
        private const val IMAGE_W = 941f
        private const val HOOK_Y = 528f
        private const val BREW = 9f
        private const val HAND = 6f
        private const val TRIP = 60f
        private const val SWEEP = 6f
        private const val FROG = 1.5f
        private val PADS = listOf(Offset(410f, 1413f), Offset(478f, 1502f), Offset(355f, 1592f))
        private val POTION = ColorFilter.tint(Color(0xFF6BE04A))
        private val SWAMP = ColorFilter.tint(Color(0xFF7C779A), androidx.compose.ui.graphics.BlendMode.Modulate)
        private const val DANCE = 3.8f
        /** Когда лапы топают, секунды от начала. */
        private val STOMPS = floatArrayOf(1.15f, 1.87f, 2.55f)

        /** Дом: внутри 1, к небу и вниз по ногам плавно до нуля. */
        private fun bodyAt(x: Float, y: Float): Float {
            val from = 335f - 185f * smooth((y - 280f) / 170f)
            val sides = smooth((x - from + 62f) / 62f) * smooth((938f - x) / 60f)
            val top = smooth((y - 70f) / 90f)
            val legs = 1f - smooth((y - 800f) / 290f)
            return sides * top * legs
        }

        private fun footAt(x: Float, y: Float, cx: Float): Float {
            val dx = (x - cx) / 105f
            val dy = (y - 1120f) / (if (y < 1120f) 165f else 60f)
            return exp(-dx * dx - dy * dy)
        }

        private fun lampAt(x: Float, y: Float): Float {
            if (y < HOOK_Y) return 0f
            val d = max(max(0f, 143f - x) / 40f, max(max(0f, x - 199f) / 24f, max(0f, y - 630f) / 28f))
            return 1f - smooth(d)
        }
    }
}
