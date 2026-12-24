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

    private val wolf by lazy { picture(R.drawable.folk_wolf) }
    private val witch by lazy { picture(R.drawable.folk_witch) }
    private val hedgehog by lazy { picture(R.drawable.folk_hedgehog) }

    private var wolfAt = -100f
    private var witchAt = -100f
    private var witchSide = 1f
    private var hogAt = -100f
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
        Trick(tr("Ведьма у луны", "Witch by the moon")) { t, s -> flyBy(1f, t, s) },
        Trick(tr("Ёжик за камнем", "Hedgehog behind the stone")) { t, s -> peek(t, s) },
        Trick(tr("Глаза в кустах", "Eyes in the bushes")) { t, _ -> watch(t) },
        Trick(tr("Падающая звезда", "Shooting star")) { t, _ -> star(t) },
        Trick(tr("Кот гонится за светлячком", "The cat chases a firefly")) { _, _ -> CatWish.hunt = true; CatWish.now = true },
    )

    private fun howl(t: Float, stage: Stage) {
        if (t - wolfAt in 0f..HOWL) return
        wolfAt = t
        stage.after(1_300) { stage.sfx.howl() }
    }

    private fun flyBy(side: Float, t: Float, stage: Stage) {
        if (t - witchAt in 0f..WITCH) return
        witchAt = t; witchSide = side
        stage.sfx.gust(); stage.after(1_900) { stage.sfx.caw(0.5f) }
    }

    private fun peek(t: Float, stage: Stage) {
        if (t - hogAt in 0f..HOG) return
        hogAt = t
        stage.sfx.rustle(); stage.after(3_900) { stage.sfx.rustle() }
    }

    private fun watch(t: Float) {
        eyesAt = t; fledAt = -100f
        eyes = BUSHES.shuffled().take(2 + Random.nextInt(2)).map { Eyes(it, 0.8f + Random.nextFloat() * 0.5f, Random.nextFloat() * 4f, if (Random.nextBoolean()) 1f else -1f) }
    }

    private fun star(t: Float) {
        starAt = t; starSide = if (Random.nextBoolean()) 1f else -1f
        starFrom = Offset(if (starSide > 0) 130f + Random.nextFloat() * 200f else 970f - Random.nextFloat() * 200f, 60f + Random.nextFloat() * 90f)
    }

    private fun starPlace(t: Float): Offset {
        val u = (t - starAt) / STAR
        return Offset(starFrom.x + starSide * 640f * u, starFrom.y + 330f * u + 60f * u * u)
    }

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
        if (abs(p.x - 520f) < 210f && p.y in 1590f..1800f) { peek(t, stage); return Hit.DONE }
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
        val w = t - witchAt
        if (w in 0f..WITCH) witch(this, f, w / WITCH, t)
    }

    private fun witch(d: DrawScope, f: Fit, u: Float, t: Float) = d.run {
        // мимо луны, чуть замедляясь перед ней
        val way = u + 0.05f * sin(u * 2 * PI.toFloat())
        val x = if (witchSide > 0) -200f + 1500f * way else 1300f - 1500f * way
        val c = Offset(x, 330f - 60f * sin(u * PI.toFloat()) + 16f * sin(t * 2.4f))
        sprite(witch, f, c.x, c.y + 130f, 300f, flip = witchSide < 0, turn = witchSide * (-6f + 5f * sin(t * 2.4f + 1f)), tint = NIGHT)
        // искры за метлой
        repeat(9) { i ->
            val s = (t * 1.3f + i / 9f) % 1f
            val p = f.toScreen(c.x - witchSide * (140f + 210f * s), c.y + 105f + 30f * s + 14f * sin(i * 2.1f + t * 3f))
            drawCircle(Color(0xFFFFB84D).copy(alpha = 0.8f * (1f - s)), 3.2f * (1.2f - s) * f.k, p)
        }
    }

    private fun DrawScope.werewolf(f: Fit, t: Float) {
        val s = t - wolfAt
        if (s !in 0f..HOWL) return
        val a = smooth(s / 1.1f) * (1f - smooth((s - HOWL + 1.4f) / 1.4f))
        val c = f.toScreen(715f, 900f); val r = 190f * f.k
        drawCircle(Brush.radialGradient(listOf(Color(0xFF9DBBFF).copy(alpha = 0.20f * a), Color.Transparent), c, r), r, c)
        // набрал воздух, запрокинул голову
        val pull = smooth((s - 1.0f) / 0.5f) * (1f - smooth((s - 5.2f) / 0.6f))
        sprite(wolf, f, 715f, 1000f + 4f * (1f - a), 200f * (1f - 0.02f * pull), turn = -4f * pull + 0.6f * pull * sin(t * 17f), alpha = a, tint = HILL, high = 1f + 0.05f * pull)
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
        val s = t - hogAt
        if (s !in 0f..HOG) return
        val up = smooth(s / 0.7f) * (1f - smooth((s - HOG + 0.6f) / 0.6f))
        val edge = Path().apply {
            // верхний край переднего камня: всё, что ниже, прячется за ним
            STONE.forEachIndexed { i, q -> val p = f.toScreen(q.x, q.y); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            val r = f.toScreen(STONE.last().x, 1300f); val l = f.toScreen(STONE.first().x, 1300f)
            lineTo(r.x, r.y); lineTo(l.x, l.y); close()
        }
        clipPath(edge) {
            val sniff = if (s in 1f..HOG - 1f) sin(t * 13f) * (if (sin(t * 1.7f) > 0f) 1f else 0f) else 0f
            sprite(hedgehog, f, 575f + 5f * sin(t * 1.3f), 1712f + 150f * (1f - up) + sniff * 1.2f, 190f, turn = 2.5f * sin(t * 1.1f), tint = DUSK)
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
        const val HOWL = 7.5f
        const val WITCH = 6.5f
        const val HOG = 4.6f
        const val EYES = 9f
        const val STAR = 2.4f
        val BUSHES = listOf(Offset(905f, 1020f), Offset(870f, 1130f), Offset(930f, 1480f), Offset(770f, 1530f), Offset(170f, 1490f), Offset(300f, 1010f))
        val STONE = listOf(Offset(240f, 1800f), Offset(395f, 1762f), Offset(440f, 1712f), Offset(500f, 1690f), Offset(590f, 1674f), Offset(650f, 1692f), Offset(695f, 1735f), Offset(725f, 1782f), Offset(860f, 1800f))
        val WISHES = listOf(
            "🌠 Успел! Загадай желание" to "🌠 Got it! Make a wish",
            "🌠 Желание принято, лес постарается" to "🌠 Wish received, the forest will try",
            "🌠 Поймал звезду! Теперь всё получится" to "🌠 You caught a star! It will all work out",
        )
    }
}
