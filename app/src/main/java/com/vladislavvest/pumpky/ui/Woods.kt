package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Обычный лес: оборотень на холме, ведьма у луны, ёжик за камнем, глаза в кустах и падающие звёзды. */
class WoodsScene(res: Resources) : Living(res, R.drawable.forest, R.drawable.forest_sky, bias = 0.5f) {
    override val moon = Offset(594f, 326f)
    override val moonR = 122f

    /** Сидит и воет, стоит на задних лапах и воет, нюхает след, смотрит на тебя. */
    private val wolves by lazy { listOf(R.drawable.wolf1, R.drawable.wolf2, R.drawable.wolf3, R.drawable.wolf4).map { picture(it) } }
    private val witch = Witch(res)
    /** Смотрит, фыркает, спиной, клубком. */
    private val hogs by lazy { listOf(R.drawable.hog1, R.drawable.hog2, R.drawable.hog3, R.drawable.hog4).map { picture(it) } }

    /** Одна поза оборотня: какая, с какой секунды, где стоит. */
    private class Act(val pose: Int, val at: Float, val x: Float, val left: Boolean)
    private var wolfAt = -100f
    private var wolfActs = emptyList<Act>()
    private var wolfEnd = 0f
    private var hogAt = -100f
    private var hogScared = -100f
    private var hogStone = STONES[0]
    private var hogLeft = false
    private var hogShift = 0f
    private val hogSoon = Chance(55f, 130f)
    private var starAt = -100f
    private var starFrom = Offset(250f, 90f)
    private var starSide = 1f
    private var wished = -100f
    private var wishAt = Offset.Zero
    private val starSoon = Chance(45f, 100f)

    /** Пара глаз в кустах. [run] — куда удирает. */
    private class Eyes(val at: Offset, val size: Float, val phase: Float, val run: Float)
    private var eyes = emptyList<Eyes>()
    private var eyesAt = -100f
    private var fledAt = -100f
    private val eyesSoon = Chance(40f, 90f)

    override val tricks = listOf(
        Trick(tr("Оборотень воет на холме", "Werewolf howls on the hill")) { t, s -> howl(t, s) },
        Trick(tr("Ведьма (поймай её пальцем)", "Witch (catch her with a finger)")) { t, s -> flyBy(if (Random.nextBoolean()) 1f else -1f, t, s) },
        Trick(tr("Ёжик за камнем (нажми на него)", "Hedgehog behind the stone (tap it)")) { t, s -> peek(t, s) },
        Trick(tr("Глаза в кустах", "Eyes in the bushes")) { t, _ -> watch(t) },
        Trick(tr("Падающая звезда", "Shooting star")) { t, _ -> star(t) },
        Trick(tr("Кошка охотится на светлячка", "The cat hunts a firefly")) { _, _ -> CatHunt.call() },
        Trick(tr("Сова на камне (разбуди её)", "The owl on the stone (wake her)")) { t, s -> callOwl(t, s) },
    )

    private fun howl(t: Float, stage: Stage) {
        if (t - wolfAt in 0f..wolfEnd) return
        wolfAt = t
        // каждый раз своя сценка: пришёл, принюхался или уставился на тебя, завыл сидя или встав на задние лапы
        val acts = ArrayList<Act>()
        var s = 0f
        var x = 660f + Random.nextFloat() * 110f
        var left = Random.nextBoolean()
        fun act(pose: Int, sec: Float) { acts += Act(pose, s, x, left); s += sec }
        fun cry(pose: Int) {
            val from = s
            act(pose, 5.6f + Random.nextFloat() * 1.6f)
            stage.after(((from + 0.8f) * 1000).toLong()) { stage.sfx.howl() }
        }
        when (Random.nextInt(5)) {
            0 -> cry(0)
            1 -> { act(2, 2.6f); left = !left; cry(1) }
            2 -> { act(3, 2.4f); cry(0); act(3, 1.8f) }
            3 -> { act(2, 1.8f); x += if (left) -45f else 45f; act(2, 1.6f); cry(0) }
            else -> { cry(1); left = !left; act(3, 2.2f) }
        }
        wolfActs = acts; wolfEnd = s
    }

    private fun flyBy(side: Float, t: Float, stage: Stage) {
        // пока одна летит, вторую не зовём
        if (witch.busy(t)) return
        Witch.cross(IMAGE_W, moon, side) { way, secs, loop -> witch.launch(t, way, secs, loop) }
        stage.sfx.gust()
        if (Random.nextBoolean()) stage.after(1_700) { stage.sfx.laugh(0.35f) }
    }

    private fun hogOut(t: Float) = t - hogAt in 0f..HOG && !(hogScared > 0f && t - hogScared > FLED)

    /** [stone] — за каким камнем, null — за любым. */
    private fun peek(t: Float, stage: Stage?, stone: Stone? = null) {
        if (hogOut(t)) return
        hogAt = t; hogScared = -100f
        hogStone = stone ?: STONES.random(); hogLeft = Random.nextBoolean()
        hogShift = (Random.nextFloat() - 0.5f) * hogStone.play
        stage?.run { sfx.rustle() }
    }

    /** Нажали на ёжика: фыркнул, развернулся и спрятался. */
    private fun scareHog(t: Float, stage: Stage) {
        if (hogScared > 0f) return
        hogScared = t
        stage.sfx.snort(); stage.bump("hog"); stage.after(1_000) { stage.sfx.rustle() }
    }

    private fun watch(t: Float) {
        if (t - eyesAt in 0f..EYES && fledAt < 0f) return
        eyesAt = t; fledAt = -100f
        eyes = BUSHES.shuffled().take(2 + Random.nextInt(2)).map { Eyes(it, 0.8f + Random.nextFloat() * 0.5f, Random.nextFloat() * 4f, if (Random.nextBoolean()) 1f else -1f) }
    }

    private fun star(t: Float) {
        if (t - starAt in 0f..STAR) return
        starAt = t; starSide = if (Random.nextBoolean()) 1f else -1f
        starFrom = Offset(if (starSide > 0) 130f + Random.nextFloat() * 200f else 970f - Random.nextFloat() * 200f, 60f + Random.nextFloat() * 90f)
    }

    private fun starPlace(t: Float): Offset {
        val u = (t - starAt) / STAR
        return Offset(starFrom.x + starSide * 640f * u, starFrom.y + 330f * u + 60f * u * u)
    }

    override fun grab(p: Offset, minR: Float, t: Float, stage: Stage): Boolean = witch.tap(p, minR, t, stage) { text, at, place -> speak(text, at, place = place) }

    /** Садится на тот камень, что ближе: ёжик тогда выглядывает из-за дальнего. */
    override val perch = Perch(Offset(600f, 1684f), 176f)

    override fun tap(p: Offset, minR: Float, t: Float, stage: Stage): Hit {
        if (t - starAt in 0f..STAR && (p - starPlace(t)).getDistance() < maxOf(120f, minR * 2.4f)) {
            wishAt = starPlace(t); wished = t; starAt = -100f
            stage.sfx.firefly(); stage.say(WISHES.random().let { tr(it.first, it.second) })
            return Hit.DONE
        }
        if (t - eyesAt in 0.6f..EYES && fledAt < 0f && eyes.any { (p - it.at).getDistance() < maxOf(70f, minR * 1.6f) }) {
            fledAt = t; stage.sfx.rustle()
            return Hit.DONE
        }
        if (hogOut(t) && t - hogAt > 0.4f && abs(p.x - hogStone.x - hogShift) < maxOf(130f, minR * 1.5f) && p.y in hogStone.top - 190f..hogStone.top + 90f) { scareHog(t, stage); return Hit.DONE }
        STONES.firstOrNull { it.box.contains(p) }?.let { peek(t, stage, it); return Hit.DONE }
        return Hit.NONE
    }

    override fun hold(p: Offset, minR: Float, t: Float, stage: Stage): Boolean {
        if ((p - moon).getDistance() > moonR * 1.2f) return false
        howl(t, stage)
        return true
    }

    override fun swipe(from: Offset, to: Offset, t: Float, stage: Stage): Boolean {
        if (!crossesMoon(from, to)) return false
        flyBy(if (to.x >= from.x) 1f else -1f, t, stage)
        return true
    }

    override fun DrawScope.draw(f: Fit, t: Float, dt: Float) {
        place(image, f, 0f, 0f)
        if (starSoon.due(dt)) star(t)
        if (eyesSoon.due(dt)) watch(t)
        shootingStar(f, t)
        werewolf(f, t)
        glances(f, t)
        hog(f, t)
        if (hogSoon.due(dt)) peek(t, null)
        witch.run { draw(f, t) }
    }

    private fun DrawScope.werewolf(f: Fit, t: Float) {
        val s = t - wolfAt
        if (s !in 0f..wolfEnd) return
        val a = smooth(s / 1.1f) * (1f - smooth((s - wolfEnd + 1.2f) / 1.2f))
        val c = f.toScreen(715f, 900f); val r = 190f * f.k
        drawCircle(Brush.radialGradient(listOf(Color(0xFF9DBBFF).copy(alpha = 0.20f * a), Color.Transparent), c, r), r, c)
        wolfActs.forEachIndexed { i, act ->
            val v = s - act.at
            val next = wolfActs.getOrNull(i + 1)?.at ?: (wolfEnd + 9f)
            if (v < -0.35f || s > next + 0.35f) return@forEachIndexed
            // поза перетекает в позу
            val show = (if (i == 0) 1f else smooth((v + 0.35f) / 0.6f)) * (1f - smooth((s - next + 0.1f) / 0.45f))
            val img = wolves[act.pose]
            val pull = if (act.pose < 2) smooth((v - 0.5f) / 0.5f) * (1f - smooth((v - 4.6f) / 0.7f)) else 0f
            // нюхает: голова ходит вдоль земли; воет: тянется вверх и дрожит
            val step = if (act.pose == 2) 16f * smooth(v / 2.4f) * (if (act.left) -1f else 1f) else 0f
            val sway = if (act.pose >= 2) 1.1f * sin(t * 2.3f) else 0.6f * pull * sin(t * 17f) - 3f * pull * (if (act.left) -1f else 1f)
            sprite(img, f, act.x + step, 1000f + 4f * (1f - a), img.width * 0.80f, flip = act.left, turn = sway, alpha = a * show, tint = HILL, high = 1f + 0.035f * pull + 0.006f * sin(t * 2.1f))
        }
    }

    private fun DrawScope.glances(f: Fit, t: Float) {
        val s = t - eyesAt
        if (s !in 0f..EYES) return
        for (e in eyes) {
            val gone = if (fledAt > 0f) t - fledAt else -1f
            if (gone > 0.7f) continue
            val a = smooth((s - 0.3f * e.phase) / 0.6f) * (1f - smooth((s - EYES + 1f) / 1f)) * (if (gone > 0f) 1f - smooth((gone - 0.35f) / 0.3f) else 1f)
            val beat = (t + e.phase) % 3.1f
            val lid = if (beat < 0.2f) abs(beat - 0.1f) / 0.1f else 1f
            val dash = if (gone > 0f) gone * gone * 900f * e.run else 0f
            for (i in -1..1 step 2) glowEye(f.toScreen(e.at.x + dash + i * 15f * e.size, e.at.y - (if (gone > 0f) 40f * sin(gone * 9f) else 0f)), 8.5f * e.size * f.k, lid, a)
        }
    }

    private fun DrawScope.hog(f: Fit, t: Float) {
        if (!hogOut(t)) return
        val s = t - hogAt; val h = if (hogScared > 0f) t - hogScared else -1f
        val up = smooth(s / 0.7f) * (1f - smooth((s - HOG + 0.6f) / 0.6f)) * (if (h > 0f) 1f - smooth((h - 1.35f) / 0.5f) else 1f)
        val stone = hogStone
        val edge = Path().apply {
            // верхний край камня: всё, что ниже, прячется за ним
            stone.edge.forEachIndexed { i, q -> val p = f.toScreen(q.x, q.y); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            val r = f.toScreen(stone.edge.last().x, 1200f); val l = f.toScreen(stone.edge.first().x, 1200f)
            lineTo(r.x, r.y); lineTo(l.x, l.y); close()
        }
        clipPath(edge) {
            val sniff = if (h < 0f && s in 1f..HOG - 1f) sin(t * 13f) * (if (sin(t * 1.7f) > 0f) 1f else 0f) else 0f
            val pose = when { h < 0f -> 0; h < 0.75f -> 1; h < 0.95f -> 3; else -> 2 }
            // фыркнул — подпрыгнул, потом разворачивается и лезет обратно
            val hop = if (h in 0f..0.35f) 16f * sin(h / 0.35f * PI.toFloat()) else 0f
            val shiver = if (h in 0f..0.7f) 2.5f * sin(t * 60f) else 0f
            val x = stone.x + hogShift + 4f * sin(t * 1.3f) + shiver
            sprite(hogs[pose], f, x, stone.top + 38f + 170f * (1f - up) + sniff * 1.2f - hop, hogs[pose].width * 0.86f, flip = hogLeft, turn = 2.5f * sin(t * 1.1f) + (if (pose == 2) 5f * sin(t * 15f) else 0f), tint = DUSK)
        }
    }

    private fun DrawScope.shootingStar(f: Fit, t: Float) {
        val u = (t - starAt) / STAR
        if (u in 0f..1f) {
            val a = smooth(u / 0.12f) * (1f - smooth((u - 0.75f) / 0.25f))
            val head = starPlace(t); val tail = starPlace(t - 0.42f)
            val h = f.toScreen(head.x, head.y); val e = f.toScreen(tail.x, tail.y)
            drawLine(Brush.linearGradient(listOf(Color.Transparent, Color(0xFFBFD8FF).copy(alpha = 0.7f * a), Color.White.copy(alpha = a)), e, h), e, h, 3.6f * f.k, androidx.compose.ui.graphics.StrokeCap.Round)
            val r = 20f * f.k
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = a), Color(0xFFBFD8FF).copy(alpha = 0.35f * a), Color.Transparent), h, r), r, h)
        }
        val s = t - wished
        if (s in 0f..1.6f) repeat(18) { i ->
            val v = 1f - (1f - s / 1.6f) * (1f - s / 1.6f)
            val ang = i * 2 * PI.toFloat() / 18; val far = (60f + i * 37 % 70) * v
            drawCircle(Color(0xFFFFF3C4).copy(alpha = 1f - s / 1.6f), 4f * (1.2f - v) * f.k, f.toScreen(wishAt.x + cos(ang) * far, wishAt.y + sin(ang) * far + 40f * v * v))
        }
    }

    private companion object {
        const val IMAGE_W = 1100f
        const val HOG = 6.5f
        /** Через столько после испуга ёжика уже нет. */
        const val FLED = 2f
        const val EYES = 9f
        const val STAR = 2.4f
        val BUSHES = listOf(Offset(905f, 1020f), Offset(870f, 1130f), Offset(930f, 1480f), Offset(770f, 1530f), Offset(170f, 1490f), Offset(300f, 1010f))
        /** Камень, за которым прячется ёжик: верхний край, середина, насколько можно сдвинуться, где нажимать. */
        class Stone(val edge: List<Offset>, val x: Float, val top: Float, val play: Float, val box: androidx.compose.ui.geometry.Rect)
        val STONES = listOf(Stone(listOf(Offset(240f, 1800f), Offset(395f, 1762f), Offset(440f, 1712f), Offset(500f, 1690f), Offset(590f, 1674f), Offset(650f, 1692f), Offset(695f, 1735f), Offset(725f, 1782f), Offset(860f, 1800f)), 570f, 1674f, 90f, androidx.compose.ui.geometry.Rect(395f, 1690f, 725f, 1810f)),
            Stone(listOf(Offset(240f, 1700f), Offset(335f, 1655f), Offset(362f, 1625f), Offset(400f, 1596f), Offset(440f, 1588f), Offset(520f, 1602f), Offset(575f, 1620f), Offset(620f, 1652f), Offset(760f, 1690f)), 465f, 1588f, 70f, androidx.compose.ui.geometry.Rect(335f, 1560f, 625f, 1690f)),
        )
        val WISHES = listOf(
            "🌠 Успел! Загадай желание" to "🌠 Got it! Make a wish",
            "🌠 Желание принято, лес постарается" to "🌠 Wish received, the forest will try",
            "🌠 Поймал звезду! Теперь всё получится" to "🌠 You caught a star! It will all work out",
        )
    }
}
