package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.Jokes
import com.vladislavvest.pumpky.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** Место для совы. [at] — под лапами в пикселях картинки, [tall] — её рост там же. [sway] — если место само двигается. */
class Perch(val at: Offset, val tall: Float, val flip: Boolean = false, val reads: Boolean = false, private val sway: ((Fit) -> Offset)? = null) {
    fun place(f: Fit): Offset = sway?.invoke(f) ?: f.toScreen(at.x, at.y)
}

/**
 * Сова прилетает сама, садится и дремлет. Нажмёшь — просыпается и говорит мудрость.
 * Разбудишь три раза подряд — обидится и улетит. Иногда вместо сна читает газету.
 */
class Owl(res: Resources) {
    private val sheet by lazy { BitmapFactory.decodeResource(res, R.drawable.owl).asImageBitmap() }
    private var comeAt = -100f
    private var goAt = -100f
    private var stay = 0f
    private var side = 1f
    private var reading = false
    private var wokeAt = -100f
    private var talkFor = 0f
    private var pokes = 0
    private val soon = Chance(70f, 160f)

    private fun here(t: Float) = comeAt > 0f && t >= comeAt && !(goAt > 0f && t > goAt + OUT)

    fun sits(t: Float) = here(t) && goAt < 0f && t > comeAt + IN

    fun come(t: Float, stage: Stage, read: Boolean) {
        if (here(t)) return
        comeAt = t; goAt = -100f; wokeAt = -100f; pokes = 0; reading = read
        stay = 45f + Random.nextFloat() * 35f; side = if (Random.nextBoolean()) 1f else -1f
        stage.sfx.wings()
    }

    fun leave(t: Float, stage: Stage, angry: Boolean = false) {
        if (!here(t) || goAt > 0f) return
        goAt = t; side = if (Random.nextBoolean()) 1f else -1f
        stage.sfx.wings(); if (angry) stage.sfx.hoot()
    }

    /** Дёрнули за перо: просыпается и возмущается, но не улетает. */
    fun startle(t: Float, secs: Float) { if (sits(t)) { wokeAt = t; talkFor = secs; stay = max(stay, t - comeAt + 24f) } }

    /** [say] — сказать текст с такой-то секунды, вернёт, сколько его читать. */
    fun tap(p: Offset, perch: Perch, minR: Float, t: Float, stage: Stage, say: (String, Float) -> Float): Boolean {
        if (!here(t) || goAt > 0f || t < comeAt + IN) return false
        val h = perch.tall
        if (abs(p.x - perch.at.x) > max(h * 0.42f, minR * 1.2f) || p.y !in perch.at.y - max(h * 1.1f, minR * 2f)..perch.at.y + minR * 0.5f) return false
        // просыпается не сразу: дай договорить хотя бы начало
        if (t - wokeAt < 1.4f) return true
        pokes = if (t - wokeAt < talkFor + 4f) pokes + 1 else 1
        wokeAt = t; stay = max(stay, t - comeAt + 25f)
        if (pokes >= 3) {
            talkFor = say(OFFENDED.random().let { tr(it.first, it.second) }, t + 0.2f)
            stage.after(900) { leave(t + 0.9f, stage, angry = true) }
        } else {
            stage.sfx.hoot(); stage.bump("owl")
            talkFor = 0.6f + say(Jokes.next(Jokes.Kind.OWL), t + 0.6f)
        }
        return true
    }

    fun DrawScope.draw(f: Fit, perch: Perch, t: Float, dt: Float, stage: Stage) {
        if (!here(t)) { if (soon.due(dt)) come(t, stage, perch.reads && Random.nextInt(5) < 2); return }
        if (goAt < 0f && t - comeAt > stay) leave(t, stage)
        val home = perch.place(f)
        val k = perch.tall / BODY * f.k
        val out = if (goAt > 0f) (t - goAt) / OUT else -1f
        val into = (t - comeAt) / IN
        if (out >= 0f || into < 1f) {
            // издалека к месту или с места в небо, плавно
            val u = if (out >= 0f) out * out * (1.6f - 0.6f * out) else (1f - into).let { it * it }
            val far = Offset(if (side > 0) size.width + 160f * k else -160f * k, home.y - size.height * 0.24f)
            val c = Offset(home.x + (far.x - home.x) * u, home.y - 108f * k * (1f - u) + (far.y - home.y) * u - size.height * 0.05f * sin(u * PI.toFloat()))
            // взмах: крылья то выше, то ниже
            val beat = sin(t * (if (out >= 0f) 17f else 13f))
            cell(FLY, c + Offset(0f, H * k / 2 - 5f * k * beat), k, if (out >= 0f) side < 0 else side > 0, 1f + 0.13f * beat, 4f * beat)
            return
        }
        val woke = t - wokeAt
        val nap = t - comeAt - IN
        val pose = when {
            woke < 0.55f -> SURPRISED
            woke < talkFor -> if (woke < 2.4f || woke % 5f < 1.3f) WING else LOOK
            wokeAt > 0f && woke < talkFor + 3f -> LOOK
            reading -> READ
            nap < 2.2f || nap % 13f in 11.4f..12.7f -> LOOK
            else -> DOZE
        }
        // дышит, а разбуженная вздрагивает
        val breath = 1f + 0.012f * sin(t * (if (pose == DOZE) 1.5f else 2.3f)) + if (woke in 0f..0.3f) 0.07f * sin(woke / 0.3f * PI.toFloat()) else 0f
        cell(pose, home + Offset(0f, (H - GROUND) * k), k, perch.flip, breath, if (pose == DOZE) 1.6f * sin(t * 0.7f) else 0f)
    }

    /** [foot] — середина нижнего края клетки. */
    private fun DrawScope.cell(n: Int, foot: Offset, k: Float, flip: Boolean, high: Float, turn: Float) {
        val w = (W * k).toInt(); val h = (H * k * high).toInt()
        rotate(turn, foot) {
            scale(if (flip) -1f else 1f, 1f, foot) {
                drawImage(sheet, IntOffset(n % 3 * W, n / 3 * H), IntSize(W, H), IntOffset((foot.x - w / 2f).toInt(), (foot.y - h).toInt()), IntSize(w, h), colorFilter = Living.NIGHT)
            }
        }
    }

    private companion object {
        /** Клетка листа owl.webp, 3 на 2, и рост совы в ней. Собирает owl_bake.py. */
        const val W = 284; const val H = 240; const val GROUND = 234; const val BODY = 218f
        const val LOOK = 0; const val DOZE = 1; const val SURPRISED = 2; const val WING = 3; const val FLY = 4; const val READ = 5
        const val IN = 2.6f
        const val OUT = 2.2f
        val OFFENDED = listOf(
            "Угу-у-у! Всё, у мудрости перерыв" to "Hoo-oo! Wisdom is on a break",
            "Третий раз! Лечу туда, где спят" to "Third time! Off to where people sleep",
            "Мудрость кончилась. Перья тоже нервные" to "Out of wisdom. And patience",
            "Я сова, а не кнопка! Угу!" to "I'm an owl, not a button! Hoo!",
        )
    }
}
