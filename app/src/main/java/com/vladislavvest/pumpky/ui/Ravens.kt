package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import android.graphics.Bitmap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.Jokes
import com.vladislavvest.pumpky.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Поле воронов: стая взлетает и возвращается, фигура в капюшоне просыпается, а мимо летает ворон из Crowbox. */
class RavensScene(res: Resources) : Living(res, R.drawable.ravens, R.drawable.ravens_sky, bias = 0.38f) {
    /** Ворон на своём месте. [toX], [toY] — куда улетает, [grow] — во сколько раз становится больше по пути. */
    private inner class Raven(id: Int, cut: Int, val x: Float, val y: Float, val toX: Float, val toY: Float, val grow: Float) {
        val sitting = bitmap(id).asImageBitmap()
        /** Без кусочков неба по краям: для наклонов и для чужих мест. */
        val clean = bitmap(cut).asImageBitmap()
        val at = Offset(x + sitting.width / 2f, y + sitting.height / 2f)
        val size = sitting.width / 150f
        /** Где он сейчас (середина картинки) и куда летит. Дома [pos] = [at]. */
        var pos = at; var vel = Offset.Zero; var lift = 0f; var from = at; var zoom = 1f
        var settled = true
    }

    private val ravens = listOf(
        Raven(R.drawable.raven1, R.drawable.raven1_cut, 104f, 270f, -260f, -120f, 1.7f),
        Raven(R.drawable.raven2, R.drawable.raven2_cut, 352f, 124f, 60f, -330f, 1.5f),
        Raven(R.drawable.raven3, R.drawable.raven3_cut, 723f, 234f, 1250f, -140f, 1.6f),
        Raven(R.drawable.raven4, R.drawable.raven4_cut, 47f, 983f, -240f, 520f, 1.4f),
        Raven(R.drawable.raven5, R.drawable.raven5_cut, 706f, 1014f, 80f, 300f, 0.7f),
    )
    private val fly = ravenWings(res)

    private val cloak = Sheet(Bitmap.createBitmap(base, 320, 500, 370, 600), 320f, 500f, 24, 38)
    /** Рукав и лохмотья слева полощутся на ветру. */
    private val rags = cloak.weights { x, y -> smooth((505f - x) / 110f) * smooth((x - 322f) / 60f) * smooth((y - 720f) / 90f) * smooth((1085f - y) / 50f) }
    private val hood = cloak.weights { x, y ->
        val d = max(hypot((x - 540f) / 1.05f, y - 603f) - 58f, 0f) / 74f
        (1f - smooth(d)) * (1f - smooth((x - 565f) / 65f) * smooth((y - 590f) / 55f))
    }

    private var scareAt = -100f
    private var wakeAt = -100f
    private val calls = Taps(3)
    private val shoos = Taps(3)
    override val ravenHome = true
    /** Сова в гостях садится на большую ветку, прямо между воронами. */
    override val perch = Perch(Offset(330f, 376f), 128f)

    // болтовня
    private var chatNo = 0
    private var chatTill = -100f
    private var talker = -1
    private var talkAt = -100f
    private var talkTill = -100f

    // дождь
    private val grumbleSoon = Chance(45f, 100f)
    private var grumbleAt = Float.MAX_VALUE
    private var wasRain = false
    private val cheerSoon = Chance(20f, 55f)

    // перо
    private val feather by lazy { picture(R.drawable.feather) }
    private val featherSoon = Chance(35f, 90f)
    private var featherAt = -100f
    private var featherX = 400f
    private var caughtAt = -100f
    private var caughtFor = 0f
    private var caughtPos = Offset.Zero

    // карусель
    private var spinAt = -100f
    private var spinTill = -100f
    private var spinDir = 1f
    private var spinC = CENTER
    private val trail = ArrayList<Offset>()
    private var trailAt = -100f

    // пугало
    private val straw by lazy { picture(R.drawable.scarecrow) }
    private val sneeze by lazy { picture(R.drawable.scarecrow_sneeze) }
    private val bald by lazy { picture(R.drawable.scarecrow_bald) }
    private val hat by lazy { picture(R.drawable.scarecrow_hat) }
    private val strawSoon = Chance(50f, 130f)
    private var strawAt = -100f
    private var strawTill = -100f
    private var sneezeAt = -100f

    // король
    private val kingSit by lazy { picture(R.drawable.king_sit) }
    private val kingCaw by lazy { picture(R.drawable.king_caw) }
    private val kingBare by lazy { picture(R.drawable.king_sit_bare) }
    private val kingCawBare by lazy { picture(R.drawable.king_caw_bare) }
    private val crown by lazy { picture(R.drawable.crown) }
    private val kingSoon = Chance(300f, 480f)
    private var kingAt = -100f
    private var kingTill = -100f
    private var decreeAt = -100f
    private var bowAt = -100f
    private var chorusAt = -100f
    private var gift: Loot? = null
    /** Что король и свита сделают дальше, по очереди. */
    private enum class Beat { BOW, CROWN, GIFT, DECREE, QUARREL }
    private val plot = ArrayDeque<Beat>()
    private var nextAt = -100f
    /** Короля ждут: сейчас стая занята. */
    private var kingWaits = false
    private var bowing = -100f
    private var kingCawAt = -100f
    private var kingHopAt = -100f
    private var cheered = true
    private var farewell = false
    // корону стащили
    private var theftAt = -100f
    private var theftStep = 0
    // ссора с совой: реплики по очереди, первым король
    private var quarrel: List<String> = emptyList()
    private var word = 0
    private var wordAt = -100f
    private var wordTill = -100f
    private var quarrelled = false
    private var kingLeft = false
    private var fussed = false

    // сова в гостях
    private var owlAt = -100f
    private var sneakAt = Float.MAX_VALUE
    private var tugAt = Float.MAX_VALUE
    private var gossipAt = Float.MAX_VALUE
    private var sneaker = 1
    private var hopAt = -100f

    // гнездо
    private val nest by lazy { picture(R.drawable.nest) }
    private val hollow by lazy { picture(R.drawable.nest_empty) }
    /** Блестяшка вне гнезда: летит вниз, лежит в траве или едет в клюве. */
    private class Loot(val kind: Int, val at: Float, val land: Offset, val rise: Float) {
        /** Сколько секунд падает: подпрыгнула вверх и вниз до травы. */
        val fall = (rise + kotlin.math.sqrt(rise * rise + 2 * GRAVITY * (land.y - NEST.y + 70f))) / GRAVITY
        var by = -1; var held = false; var since = -1f
    }
    private val spilled = mutableListOf<Loot>()
    private var spiltOf = 0
    private var spiltAt = -100f
    private var backAt = -100f
    private var wiggleAt = -100f
    /** Палец водят по ветке: последний край и когда менял сторону. */
    private var edge = 0f
    private var way = 0
    private val turns = ArrayList<Float>()
    private val treasures by lazy { picture(R.drawable.nest_items) }
    private var lootAt = -100f
    private var lootTill = -100f
    private var loot = 0
    private var fetchTill = -100f
    private var frontAt = -1f

    // приколы
    private var sunsetAt = -100f
    private var mimicked = 0
    private var mimicAt = -100f
    private var gust = Gust(-100f)
    private val gustSoon = Chance(30f, 80f)
    private var peekAt = -100f
    private var peeked = -1f
    private val grass by lazy { Sheet(Bitmap.createBitmap(base, 0, 1040, base.width, base.height - 1040), 0f, 1040f, 26, 12) }

    override val tricks = listOf(
        Trick(tr("Солнце садится, в траве глаза", "The sun sets, eyes in the grass")) { t, s -> sunset(t, s) },
        Trick(tr("Ворон-передразнивало каркает 3 раза", "The mimic raven caws 3 times")) { t, s -> repeat(3) { mimic(t, s) } },
        Trick(tr("Волна ветра по траве", "A wave of wind in the grass")) { t, s -> wind(if (Random.nextBoolean()) 1f else -1f, t, s) },
        Trick(tr("Фигура оборачивается сама", "The figure turns on its own")) { t, s -> peek(t, s) },
        Trick(tr("Фигура просыпается, стая закрывает экран", "The figure wakes, ravens cover the screen")) { t, s -> wake(t, s) },
        Trick(tr("Вороны болтают", "The ravens chat")) { t, s -> chat(Random.nextInt(4), t, s) },
        Trick(tr("Вороны ругаются на дождь", "The ravens grumble at the rain")) { t, s -> grumble(t, s) },
        Trick(tr("Вороны поздравляют с Новым годом", "The ravens wish a happy New Year")) { t, s -> congratulate(t, s) },
        Trick(tr("Падает перо (поймай его)", "A feather falls (catch it)")) { t, s -> drop(t, s) },
        Trick(tr("Сова в гостях у воронов", "An owl visits the ravens")) { t, s -> callOwl(t, s) },
        Trick(tr("Воронья карусель", "The raven carousel")) { t, s -> spin(CENTER, if (Random.nextBoolean()) 1f else -1f, t, s) },
        Trick(tr("Пугало (нажми на него)", "The scarecrow (tap him)")) { t, s -> scarecrow(t, s) },
        Trick(tr("Вороний король (нажми на него)", "The raven king (tap him)")) { t, s -> king(t, s) },
        Trick(tr("Король и сова ссорятся", "The king and the owl quarrel")) { t, s -> king(t, s); if (t in kingAt..kingTill) { plot.clear(); plot += Beat.BOW }; callOwl(t, s) },
        Trick(tr("Блестяшка из гнезда", "A shiny thing from the nest")) { t, s -> dig(t, s) },
        Trick(tr("Потрясли ветку, блестяшки сыплются", "Shake the branch, treasures fall")) { t, s -> spill(t, s) },
    )

    private fun sunset(t: Float, stage: Stage) {
        if (t - sunsetAt in 0f..NIGHTFALL) return
        sunsetAt = t
        stage.sfx.gust(); stage.after(5_200) { stage.sfx.whisper() }
    }

    /** Сколько раз нажал, столько раз он и каркнет. */
    private fun mimic(t: Float, stage: Stage) {
        if (t < mimicAt || busy(4, t)) return
        mimicked++
        stage.sfx.knock()
        val n = mimicked
        stage.after(1_000) {
            if (mimicked != n) return@after // ещё нажимают, слушает
            mimicked = 0
            val count = n.coerceAtMost(9)
            mimicAt = t + 1f + count * CAW; mimicCount = count
            repeat(count) { i -> stage.after((i * CAW * 1000).toLong()) { stage.sfx.caw(0.9f) } }
        }
    }
    private var mimicCount = 0

    private fun wind(side: Float, t: Float, stage: Stage?) {
        if (t - gust.at in 0f..WIND / gust.speed * 0.8f) return
        gust = Gust(t, side)
        stage?.run { sfx.gust(gust.power) }
    }

    private fun peek(t: Float, stage: Stage) {
        if (t - peekAt in 0f..PEEK || t - wakeAt in 0f..WAKE) return
        peekAt = t
        stage.after(900) { stage.sfx.whisper() }
    }

    private fun wake(t: Float, stage: Stage) {
        if (t - wakeAt in 0f..WAKE) return
        wakeAt = t
        stage.sfx.whisper()
        stage.after((SWARM * 1000).toLong()) { if (!away(t + SWARM)) scare(t + SWARM, stage); stage.sfx.swarm() }
        stage.after(((SWARM + 0.35f) * 1000).toLong()) { stage.sfx.caw(1f) }
        stage.after(((SWARM + 2.2f) * 1000).toLong()) { stage.achieve("ravens_gaze") }
    }

    override fun hold(p: Offset, minR: Float, t: Float, stage: Stage): Boolean {
        if ((p - SUN).getDistance() > 95f) return false
        sunset(t, stage)
        return true
    }

    override fun swipe(from: Offset, to: Offset, t: Float, stage: Stage): Boolean {
        if (from.y < 1060f || to.y < 1060f || kotlin.math.abs(to.x - from.x) < 170f) return false
        wind(if (to.x > from.x) 1f else -1f, t, stage)
        return true
    }

    private fun away(t: Float) = t - scareAt in 0f..BACK

    override fun tap(p: Offset, minR: Float, t: Float, stage: Stage): Hit {
        if (kingSits(t) && p.y in 1130f..1450f && abs(p.x - KING.x) < max(105f, minR)) { decree(t, stage); return Hit.DONE }
        if ((p - ravens[4].at).getDistance() < max(85f, minR) && !busy(4, t)) { mimic(t, stage); return Hit.DONE }
        val who = ravens.indexOfFirst { (p - (if (away(t)) it.at else it.pos)).getDistance() < max(it.sitting.width * 0.5f * it.zoom, minR) }
        if (who >= 0) {
            // одно нажатие — болтают, три подряд — улетают всей стаей
            val shoo = shoos.hit(t)
            if (away(t)) stage.sfx.caw(0.5f)
            else if (shoo) { scare(t, stage); stage.achieve("ravens_fly") }
            else if (!free(who, t)) stage.sfx.caw(0.5f)
            else if (court(t)) chat(who, t, stage, Jokes.Kind.COURT)
            else chat(who, t, stage, if (owlSits(t) && Random.nextBoolean()) Jokes.Kind.GOSSIP else Jokes.Kind.TALK)
            return Hit.DONE
        }
        if (strawUp(t) > 0.9f && p.y in 1070f..STRAW.y && abs(p.x - STRAW.x) < max(if (p.y < 1290f) 150f else 100f, minR)) { achoo(t, stage); return Hit.DONE }
        if (hypot((p.x - NEST.x) / 80f, (p.y - NEST.y + 60f) / 66f) < max(1f, minR / 70f)) { dig(t, stage); return Hit.DONE }
        val figure = p.y in 545f..1060f && p.x in (if (p.y < 760f) 480f else 410f)..665f
        if (figure) {
            if (t - wakeAt in 0f..WAKE) return Hit.DONE
            if (calls.hit(t)) {
                wake(t, stage)
            } else stage.sfx.knock()
            return Hit.DONE
        }
        return if (p.y < 985f && p.x < 690f || p.y < 480f) Hit.STORM else Hit.NONE
    }

    private fun scare(t: Float, stage: Stage) {
        ravens.forEach { it.from = it.pos; it.settled = false }
        // что несли, то уронили
        spilled.forEach { if (it.held) { it.held = false }; it.by = -1 }; gift?.let { if (it.held) gift = null }
        sneakAt = Float.MAX_VALUE; tugAt = Float.MAX_VALUE; owlAt = -100f; chorusAt = -100f
        scareAt = t; spinTill = min(spinTill, t); chatNo++; chatTill = t; talkTill = t
        stage.sfx.caw(); stage.sfx.wings()
        stage.after(1_200) { drop(t + 1.2f, stage) }
        stage.after(420) { stage.sfx.caw(0.7f) }
        stage.after(900) { stage.sfx.caw(0.45f) }
    }

    /** Ворон [i] сейчас не на своей ветке. */
    private fun busy(i: Int, t: Float) = away(t) || t < spinTill || !ravens[i].settled || ravens[i].pos != ravens[i].at

    /** Сидит спокойно и может говорить: дома, рядом с королём или отодвинувшись от совы. */
    private fun free(i: Int, t: Float) = !away(t) && t > spinTill && ravens[i].settled && spilled.isEmpty()

    // ---------- Болтовня ----------

    private fun chat(who: Int, t: Float, stage: Stage, kind: Jokes.Kind = Jokes.Kind.TALK) {
        if (t < chatTill || !free(who, t)) return
        converse(Jokes.next(kind).split(" | "), who, MATES[who], t, stage)
    }

    /** Говорят по очереди. [chatTill] — когда замолчат. */
    private fun converse(lines: List<String>, who: Int, mate: Int, t: Float, stage: Stage) {
        val no = ++chatNo
        chatTill = t + lines.sumOf { (Jokes.seconds(it) + PAUSE).toDouble() }.toFloat()
        fun say(k: Int, now: Float) {
            if (no != chatNo || k > lines.lastIndex) return
            val i = if (k % 2 == 0) who else mate
            val secs = voice(i, lines[k], now)
            stage.sfx.caw(0.35f)
            stage.after(((secs + PAUSE) * 1000).toLong()) { say(k + 1, now + secs + PAUSE) }
        }
        say(0, t)
    }

    /** Орут «С Новым годом!», иногда хором. */
    private fun congratulate(t: Float, stage: Stage): Boolean = shout(Jokes.Kind.NEWYEAR, t, stage)

    /** Пошёл дождь: отряхиваются и ворчат. false — сейчас не до того. */
    private fun grumble(t: Float, stage: Stage): Boolean = shout(Jokes.Kind.RAIN, t, stage)

    /** Подпрыгнул, каркнул и пошёл разговор. false — сейчас не до того. */
    private fun shout(kind: Jokes.Kind, t: Float, stage: Stage): Boolean {
        val who = Random.nextInt(4)
        if (t < chatTill || court(t) || owlSits(t) || !free(who, t)) return false
        hopAt = t; stage.sfx.caw(0.6f); stage.after(260) { stage.sfx.caw(0.45f) }
        converse(Jokes.next(kind).split(" | "), who, MATES[who], t + 0.2f, stage)
        return true
    }

    private fun voice(i: Int, text: String, t: Float): Float {
        val r = ravens[i]
        val secs = speak(text, t, if (i < 2 && owlSits(t)) null else { f -> f.toScreen(r.pos.x, r.pos.y + r.sitting.height / 2f * r.zoom) }) { f ->
            val c = f.toScreen(r.pos.x, r.pos.y - r.sitting.height / 2f * r.zoom - 26f)
            // шепчутся о сове, но голову ей облачком не закрывают: левый говорит над ней, верхний сбоку от себя
            if (i < 2 && owlSits(t)) Offset(c.x + (if (i == 1) 150f * f.k else 0f), min(c.y, perch.place(f).y - perch.tall * 1.34f * f.k)) else c
        }
        talker = i; talkAt = t; talkTill = t + min(secs * 0.6f, 2.4f)
        return secs
    }

    private fun hush(t: Float) { chatNo++; chatTill = t; talkTill = t }

    // ---------- Сова в гостях ----------

    /** Вороны сами: отодвинулись, шепчутся, один подкрался и дёрнул за перо, все отскочили. И снова, пока она сидит. */
    private fun visit(t: Float, stage: Stage) {
        if (!owlSits(t) || court(t) || away(t) || t < spinTill || spilled.isNotEmpty()) {
            if (owlAt > 0f) { owlAt = -100f; sneakAt = Float.MAX_VALUE; tugAt = Float.MAX_VALUE; gossipAt = Float.MAX_VALUE }
            return
        }
        if (owlAt < 0f) { owlAt = t; hopAt = t + 0.25f; gossipAt = t + 1.9f; stage.sfx.caw(0.7f); return }
        if (t > gossipAt) {
            if (!free(0, t) || !free(1, t) || t < chatTill) return
            gossipAt = Float.MAX_VALUE
            val first = Random.nextInt(2)
            converse(Jokes.next(Jokes.Kind.GOSSIP).split(" | "), first, 1 - first, t, stage)
            if (tugAt == Float.MAX_VALUE) { sneakAt = chatTill + 0.5f; tugAt = sneakAt + 2.6f }
        }
        if (t > tugAt) {
            // не долетел: в другой раз
            if (ravens[sneaker].settled) {
                stage.bump("tug")
                val secs = tugOwl(t + 0.1f, stage)
                hopAt = t + 0.35f
                stage.after(350) { stage.sfx.caw(0.9f) }
                chatTill = t + secs + 0.4f
                gossipAt = t + secs + 0.8f
                stage.after(((secs + 1f) * 1000).toLong()) { if (owlAt > 0f) { sneakAt = max(sneakAt, t + secs + 8f); tugAt = sneakAt + 2.6f } }
            }
            sneaker = 1 - sneaker; sneakAt = t + 13f; tugAt = sneakAt + 2.6f
        }
    }

    private fun sneaks(i: Int, t: Float) = i == sneaker && t > sneakAt && t < tugAt + 0.1f

    // ---------- Перо ----------

    private fun drop(t: Float, stage: Stage) {
        if (t - featherAt in 0f..FALL || t - caughtAt in 0f..caughtFor) return
        featherAt = t; featherX = 240f + 380f * Random.nextFloat()
        stage.sfx.whisper()
    }

    private fun featherPlace(t: Float): Offset { val s = t - featherAt; return Offset(featherX + 85f * sin(s * 1.35f), -90f + 1650f * s / FALL - 34f * abs(cos(s * 1.35f))) }

    override fun grab(p: Offset, minR: Float, t: Float, stage: Stage): Boolean {
        if (t - featherAt !in 0f..FALL || (p - featherPlace(t)).getDistance() > max(80f, minR * 1.5f)) return false
        val at = featherPlace(t)
        caughtPos = Offset(at.x.coerceIn(200f, 700f), at.y.coerceIn(260f, 1400f)); featherAt = -100f; caughtAt = t
        stage.sfx.firefly(); stage.bump("feather")
        // на пере пишут коротко, и слова «записка» и «дверь» тут не к месту
        caughtFor = 0.5f + speak(Jokes.next(Jokes.Kind.NOTE) { j -> NOT_HERE.none { it in j.lowercase() } }, t + 0.3f, { it.toScreen(caughtPos.x, caughtPos.y + 50f) }) { it.toScreen(caughtPos.x, caughtPos.y - 74f) }
        return true
    }

    // ---------- Карусель ----------

    private fun spin(c: Offset, dir: Float, t: Float, stage: Stage) {
        if (away(t) || t < spinTill) return
        if (spilled.isNotEmpty() || errand(t)) return
        stage.bump("spin")
        spinC = Offset(c.x.coerceIn(300f, 620f), c.y.coerceIn(260f, 760f)); spinDir = dir; spinAt = t; spinTill = t + SPIN
        chatNo++; chatTill = t; talkTill = t
        stage.sfx.caw(); stage.sfx.wings()
        stage.after(1_100) { stage.sfx.caw(0.6f) }; stage.after(4_200) { stage.sfx.caw(0.5f) }
    }

    /** Палец рисует круги: считаем, на сколько он повернул. Полный круг — и стая летит за ним. */
    override fun trace(p: Offset, t: Float, stage: Stage) {
        if (t - trailAt > 0.35f) trail.clear()
        trailAt = t
        if (trail.isEmpty() || (p - trail.last()).getDistance() > 16f) trail += p
        if (trail.size > 90) trail.removeAt(0)
        if (t < spinTill) {
            // стая держится за пальцем и кружится, пока он кружит
            spinC += (Offset(p.x.coerceIn(300f, 620f), p.y.coerceIn(260f, 760f)) - spinC) * 0.05f
            spinTill = min(max(spinTill, t + 2.6f), spinAt + 22f)
            return
        }
        if (shakes(p, t)) { spill(t, stage); trail.clear(); return }
        if (p.y > 1050f || trail.size < 8) return
        var turn = 0f
        for (i in 2..trail.lastIndex) {
            val a = trail[i - 1] - trail[i - 2]; val b = trail[i] - trail[i - 1]
            // туда-сюда — это не круг
            val d = atan2(a.x * b.y - a.y * b.x, a.x * b.x + a.y * b.y)
            if (abs(d) > 2.1f) turn = 0f else turn += d
        }
        val wide = trail.maxOf { it.x } - trail.minOf { it.x }
        if (abs(turn) < 5.6f || wide < 70f) return
        spin(Offset(trail.map { it.x }.average().toFloat(), trail.map { it.y }.average().toFloat()), if (turn > 0) 1f else -1f, t, stage)
        trail.clear()
    }

    private fun orbit(angle: Float, k: Float) = spinC + Offset(cos(angle) * 225f * k, sin(angle) * 105f * k)

    // ---------- Пугало ----------

    private fun scarecrow(t: Float, stage: Stage) {
        if (t in strawAt..strawTill) return
        strawAt = t; strawTill = t + 34f; sneezeAt = -100f
        stage.after(1_700) { stage.sfx.caw(0.5f) }
    }

    private fun strawUp(t: Float) = if (t in strawAt..strawTill) smooth((t - strawAt) / 1.3f) * (1f - smooth((t - strawTill + 1.2f) / 1.1f)) else 0f

    private fun achoo(t: Float, stage: Stage) {
        if (t - sneezeAt in 0f..SNEEZE) return
        sneezeAt = t; strawTill = max(strawTill, t + SNEEZE + 5f)
        stage.after((INHALE * 1000).toLong()) { stage.sfx.snort(); stage.sfx.gust(1f); stage.bump("scarecrow") }
        stage.after(((INHALE + 0.3f) * 1000).toLong()) { stage.sfx.caw(0.8f) }
        speak(SNEEZES.random().let { tr(it.first, it.second) }, t + INHALE) { it.toScreen(STRAW.x + 20f, 1052f) }
    }

    /** Напугались чиха или пугало уже прячется: с рук улетают. */
    private fun onArms(t: Float) = t - strawAt > 1.5f && t < strawTill - 1.4f && !(t - sneezeAt in INHALE..SNEEZE + 1.5f)

    private fun DrawScope.scarecrow(f: Fit, t: Float) {
        val up = strawUp(t)
        if (up <= 0f) return
        val s = t - sneezeAt
        val sneezing = s in INHALE..INHALE + 1.1f
        val gulp = if (s in 0f..INHALE) smooth(s / INHALE) else 0f
        val shake = if (s in INHALE..INHALE + 0.8f) (1f - (s - INHALE) / 0.8f) else 0f
        val turn = 1.3f * sin(t * 1.1f) - 6f * gulp + shake * (11f + 3f * sin(t * 45f))
        val ground = f.toScreen(0f, STRAW.y).y
        clipRect(0f, 0f, size.width, ground) {
            sprite(if (sneezing) sneeze else if (s in 0f..CARRIED) (if (s < INHALE) straw else bald) else straw, f, STRAW.x - 8f, STRAW.y + 6f + (1f - up) * 440f, STRAW_W, turn = turn, tint = DUSK, high = 1f + 0.05f * gulp - 0.04f * shake)
        }
        // трава перед ним
        val foot = f.toScreen(STRAW.x, STRAW.y + 12f)
        for (i in 0 until 34) {
            val x = (i - 16.5f) * 5.2f + 4f * sin(i * 5.1f); val h = (44f + 34f * abs(sin(i * 2.3f))) * smooth(up * 2f)
            val lean = 9f * sin(i * 1.7f) + 5f * sin(t * 1.6f + i * 0.4f)
            val a = Offset(foot.x + x * f.k, foot.y + 5f * f.k * sin(i * 3.3f))
            drawLine(BLADES[i % BLADES.size], a, a + Offset(lean * f.k, -h * f.k), (2.2f + 1.3f * abs(sin(i * 1.3f))) * f.k, StrokeCap.Round)
        }
        hatFlight(f, t, s)
    }

    /** Шляпа слетает от чиха, а ворон приносит её обратно. */
    private fun DrawScope.hatFlight(f: Fit, t: Float, s: Float) {
        if (s !in INHALE..CARRIED + 1.6f) return
        val head = Offset(STRAW.x - 5f, 1176f); val land = Offset(STRAW.x - 95f, 1512f)
        val u = ((s - INHALE) / 1.5f).coerceIn(0f, 1f)
        val back = smooth((s - PICKED) / (CARRIED - PICKED))
        val at = if (s < PICKED) Offset(head.x + (land.x - head.x) * u, head.y + (land.y - head.y) * u * u - 330f * u * (1f - u))
        else Offset(land.x + (head.x - land.x) * back, land.y + (head.y - land.y) * back - 60f * sin(back * PI.toFloat()))
        if (s < CARRIED) sprite(hat, f, at.x, at.y, 194f, turn = if (s < PICKED) -340f * u * (2f - u) - 20f * u else 4f * sin(t * 6f), tint = DUSK)
        // подлетает справа, несёт, улетает вверх
        if (s > PICKED - 1.1f) {
            val top = Offset(0f, -170f)
            val far = Offset(1080f, 900f)
            val c = when {
                s < PICKED -> { val k = 1f - smooth((s - PICKED + 1.1f) / 1.1f); land + top + (far - land) * k }
                s < CARRIED -> at + top
                else -> { val k = (s - CARRIED) / 1.6f; head + top + (Offset(-260f, 500f) - head) * k * k }
            }
            bird(f.toScreen(c.x, c.y), 0.95f * f.k, t * 15f, s < PICKED || s > CARRIED, -4f, 1f)
        }
    }

    // ---------- Король ----------

    private fun king(t: Float, stage: Stage) {
        if (t in kingAt..kingTill) return
        // к пустому полю он не полетит: подождёт, пока стая вернётся на места
        kingWaits = away(t) || t < spinTill || spilled.isNotEmpty()
        if (kingWaits) return
        // улетит, когда всё сыграно, время заранее не известно
        kingAt = t; kingTill = t + 1_000f; decreeAt = -100f; gift = null; cheered = true; quarrelled = false; quarrel = emptyList(); theftAt = -100f; kingLeft = false; hush(t)
        plot.clear(); plot += Beat.BOW; plot += listOf(Beat.CROWN, Beat.GIFT).shuffled(); plot += Beat.DECREE
        nextAt = t + GLIDE + 0.3f
        stage.sfx.caw(1f); stage.sfx.wings(); stage.after(350) { stage.sfx.caw(0.7f) }; stage.after(800) { stage.sfx.caw(0.9f) }
        stage.after(((GLIDE + 0.2f) * 1000).toLong()) { stage.sfx.caw(0.6f) }
    }

    private fun leave(t: Float, stage: Stage) {
        kingTill = t + GLIDE; farewell = true; plot.clear(); quarrel = emptyList()
        stage.sfx.caw(0.8f)
    }

    /** Кто-то из воронов при короле занят делом, и отвлекать его нельзя. */
    private fun errand(t: Float) = t - theftAt in 0f..THEFT || gift?.let { it.by >= 0 } == true

    /** Летит с короной или с подарком: рисуем поверх карточек. */
    private fun aloft(i: Int, t: Float) = !ravens[i].settled && (i == THIEF && t - theftAt in 1.4f..THEFT || gift?.by == i)

    /** Ведёт визит короля. Зовётся каждый кадр, поэтому сцена не встанет, даже если посреди неё открыли меню. */
    private fun reign(t: Float, stage: Stage) {
        if (t !in kingAt..kingTill) {
            if (farewell && t > kingTill + 0.8f) {
                farewell = false
                if (t < kingTill + 4f && free(0, t) && free(1, t) && !owlSits(t) && t > chatTill) converse(Jokes.next(Jokes.Kind.COURT).split(" | "), 0, 1, t, stage)
                else if (kingLeft && t < kingTill + 4f && free(1, t) && owlSits(t)) { gossipAt = Float.MAX_VALUE; owlAt = -100f }
            }
            return
        }
        if (t < kingAt + GLIDE || t > kingTill - GLIDE) return
        // стаю спугнули: без публики король не остаётся
        if (away(t)) { leave(t, stage); return }
        if (t < spinTill || spilled.isNotEmpty()) { nextAt = t + 0.8f; return }
        if (!cheered && t >= chorusAt) congratulate(t, stage)
        if (theftAt > kingAt) theft(t, stage)
        if (quarrel.isNotEmpty()) { squabble(t, stage); return }
        if (!quarrelled && owlSits(t) && !errand(t) && t > chorusAt + CHORUS) { quarrelled = true; hush(t); plot.addFirst(Beat.QUARREL); nextAt = min(nextAt, t + 0.3f) }
        if (t < nextAt || t < chatTill || errand(t)) return
        when (plot.removeFirstOrNull()) {
            Beat.BOW -> { bowAt = t; bowing = t; nextAt = t + 3 * BOW_STEP + 1.5f }
            Beat.CROWN -> { theftAt = t; theftStep = 0; nextAt = t + THEFT + 0.5f }
            Beat.GIFT -> { gift = Loot(Random.nextInt(kinds), t, GIFT, 0f).also { it.by = 1 }; nextAt = t + 1f; if (free(0, t)) converse(Jokes.next(Jokes.Kind.COURT).split(" | ").take(2), 0, 3, t + 0.4f, stage) }
            Beat.DECREE -> { proclaim(t, stage); nextAt = chorusAt + CHORUS + 0.4f }
            Beat.QUARREL -> { quarrel = Jokes.next(Jokes.Kind.QUARREL).split(" | "); word = -1; wordTill = t; stage.bump("quarrel") }
            null -> leave(t, stage)
        }
    }

    private fun theft(t: Float, stage: Stage) {
        val s = t - theftAt
        if (theftStep == 0 && s >= GRAB) {
            theftStep = 1; hopAt = t + 0.1f; kingCawAt = t; kingHopAt = t
            stage.sfx.caw(1f); stage.bump("crown")
            chatTill = t + 0.2f + speak(Jokes.next(Jokes.Kind.CROWN), t + 0.2f, place = ::overKing)
        } else if (theftStep == 1 && s >= 3.2f) { theftStep = 2; hopAt = t; kingCawAt = t; kingHopAt = t; stage.sfx.caw(0.9f); stage.after(200) { stage.sfx.caw(0.6f) } }
        else if (theftStep == 2 && s >= LAND) {
            // корона на месте, воришка кланяется
            theftStep = 3; kingHopAt = t; bowAt = t - THIEF * BOW_STEP; stage.sfx.light(); stage.sfx.note(19); stage.sfx.caw(0.5f)
        }
    }

    /** Король и сова спорят, а вороны вертят головами и поддакивают то одному, то другой. */
    private fun squabble(t: Float, stage: Stage) {
        if (t < wordTill) return
        word++
        if (word < quarrel.size) {
            if (!owlSits(t)) { quarrel = emptyList(); return }
            wordAt = t; wordTill = t + 0.15f
            if (word % 2 == 0) { kingCawAt = t; kingHopAt = t; stage.sfx.caw(1f); wordTill += speak(quarrel[word], t + 0.1f, place = ::overKing) }
            else wordTill += owlSpeaks(quarrel[word], t, stage)
            chatTill = wordTill
            stage.after(((wordTill - t - 0.9f) * 1000).toLong()) { stage.sfx.caw(0.45f); stage.after(250) { stage.sfx.caw(0.35f) } }
            return
        }
        // кто-то обиделся, каждый раз не тот, что в прошлый
        quarrel = emptyList(); kingLeft = !kingLeftBefore; kingLeftBefore = kingLeft
        val bye = (if (kingLeft) KING_OUT else OWL_OUT).random().let { tr(it.first, it.second) }
        hopAt = t + 0.2f
        if (kingLeft) {
            kingCawAt = t; kingHopAt = t
            val secs = speak(bye, t, place = ::overKing); chatTill = t + secs; plot.clear(); nextAt = t + secs * 0.7f; chatTill = nextAt
        } else {
            val secs = owlSpeaks(bye, t, stage); chatTill = t + secs; nextAt = chatTill
            stage.after((secs * 700).toLong()) { offendOwl(t + secs * 0.7f, stage) }
            // без неё король доскажет своё
            if (Beat.DECREE !in plot) plot += Beat.DECREE
        }
    }
    private var kingLeftBefore = Random.nextBoolean()

    override fun wakeOwl(p: Offset, minR: Float, t: Float, stage: Stage) = if (quarrel.isNotEmpty()) false else super.wakeOwl(p, minR, t, stage)

    private fun overKing(f: Fit) = f.toScreen(KING.x, 1074f)

    private fun kingSits(t: Float) = t > kingAt + GLIDE && t < kingTill - GLIDE

    private fun decree(t: Float, stage: Stage) {
        if (t - decreeAt in 0f..2.2f || t < chorusAt + CHORUS) return
        // не до указов: корону унесли или идёт спор
        if (errand(t) || quarrel.isNotEmpty()) { if (t - kingCawAt > 1f) { kingCawAt = t; kingHopAt = t; stage.sfx.caw(1f) }; return }
        plot.remove(Beat.DECREE)
        proclaim(t, stage); stage.bump("king"); nextAt = chorusAt + CHORUS + 0.4f
        stage.after(800) { stage.sfx.gold(); stage.achieve("raven_king") }
    }

    /** Указ, а в ответ вся стая хором. */
    private fun proclaim(t: Float, stage: Stage) {
        decreeAt = t; hush(t)
        stage.sfx.caw(1f)
        val secs = speak(Jokes.next(Jokes.Kind.KING), t + 0.25f, place = ::overKing)
        chorusAt = t + 0.35f + secs; chatTill = chorusAt + CHORUS; cheered = false
    }

    private fun cheer(t: Float, stage: Stage) {
        cheered = true
        speak(CHEERS.random().let { c -> tr(c.first, c.second) }, t, place = ::overKing)
        bowAt = t + CHORUS * 0.6f; hopAt = t
        for (i in 0..5) stage.after(i * 230L) { stage.sfx.caw(0.55f + 0.1f * (i % 4)) }
    }

    private fun court(t: Float) = t > kingAt + 0.4f && t < kingTill - GLIDE

    /** Где король сейчас в полёте: точка под лапами. 0 — сидит, 1 — скрылся. */
    private fun kingFlight(t: Float): Pair<Offset, Float> {
        val into = (t - kingAt) / GLIDE; val out = (t - kingTill + GLIDE) / GLIDE
        val u = if (into < 1f) (1f - into) * (1f - into) else if (out > 0f) out * out else 0f
        val far = if (into < 1f) Offset(1130f, 420f) else Offset(-240f, 260f)
        return Offset(KING.x + (far.x - KING.x) * u, KING.y + 14f + (far.y - KING.y) * u - 40f * sin(min(1f, u) * PI.toFloat())) to u
    }

    private fun DrawScope.king(f: Fit, t: Float) {
        if (t !in kingAt..kingTill) return
        val into = (t - kingAt) / GLIDE; val out = (t - kingTill + GLIDE) / GLIDE
        if (into < 1f || out > 0f) {
            // планирует из-за края и так же уходит
            val (at, u) = kingFlight(t)
            val beat = sin(t * 9f)
            sprite(kingCaw, f, at.x, at.y, KING_W * 1.41f * (1f + 0.05f * beat), flip = true, turn = 8f * u * beat, tint = DUSK, high = 1f - 0.07f * beat)
            return
        }
        // вокруг него золотой свет: свиту видно и в тёмной траве
        val lit = smooth((t - kingAt - GLIDE) / 1.2f) * smooth((kingTill - GLIDE - t) / 0.6f + 0.2f)
        val foot = f.toScreen(KING.x, KING.y)
        val glow = f.toScreen(KING.x - 10f, KING.y - 110f); val r = (330f + 14f * sin(t * 1.7f)) * f.k
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB347).copy(alpha = 0.40f * lit), Color(0xFFFF7A1C).copy(alpha = 0.16f * lit), Color.Transparent), glow, r), r, glow)
        val h = (t - kingHopAt) / 0.45f
        val hop = if (h in 0f..1f) 34f * sin(h * PI.toFloat()) else 0f
        drawOval(Color.Black.copy(alpha = 0.35f), Offset(foot.x - 62f * f.k, foot.y - 8f * f.k), Size(124f * f.k, 20f * f.k))
        val bare = bare(t)
        val left = when {
            t - theftAt in GRAB..LAND - 0.5f -> ravens[THIEF].pos.x < KING.x
            quarrel.isNotEmpty() || owlSits(t) && t > chorusAt + CHORUS -> true
            // кивает то одним, то другим
            t - bowing in 0f..3 * BOW_STEP + 1.4f -> (t - bowing) % 1.1f < 0.55f
            else -> false
        }
        val s = min(t - decreeAt, t - kingCawAt)
        if (s in 0f..1.7f && !(t - theftAt in LAND - 0.5f..THEFT)) {
            val puff = sin((s / 1.7f) * PI.toFloat())
            sprite(if (bare) kingCawBare else kingCaw, f, KING.x + (if (left) 6f else -6f), KING.y + 14f - hop, KING_W * 1.41f * (1f + 0.10f * puff), flip = left, turn = -3f * puff + 1.2f * sin(t * 38f), tint = DUSK, high = 1f + 0.06f * puff)
        } else sprite(if (bare) kingBare else kingSit, f, KING.x + (if (left) 25f else -25f), KING.y + 20f - hop, KING_W, flip = left, turn = 2.4f * sin(t * 1.3f), tint = DUSK, high = 1f + 0.022f * sin(t * 2.6f))
    }

    private fun bare(t: Float) = t - theftAt in GRAB..LAND

    /** Корона без короля: в клюве у воришки, а потом падает обратно на голову. */
    private fun DrawScope.crown(f: Fit, t: Float) {
        val s = t - theftAt
        if (s !in GRAB..LAND || t > kingTill) return
        val b = ravens[THIEF]; val home = f.toScreen(CROWN.x, CROWN.y)
        val beak = f.toScreen(b.pos.x, b.pos.y - b.lift) + Offset(if (b.vel.x < 0f) -84f else 84f, 34f) * f.k
        val back = smooth((s - DROP) / (LAND - DROP)); val out = smooth((s - GRAB) / 0.25f)
        val c = if (s > DROP) dropped + (home - dropped) * back - Offset(0f, 50f * f.k * sin(back * PI.toFloat())) else (home + (beak - home) * out).also { dropped = it }
        val w = (64f + 44f * out * (1f - back)) * f.k; val h = w * crown.height / crown.width
        rotate(if (s > DROP) 360f * back else 12f * sin(t * 9f), c) { drawImage(crown, dstOffset = IntOffset((c.x - w / 2).toInt(), (c.y - h / 2).toInt()), dstSize = IntSize(w.toInt(), h.toInt())) }
        sparkle(c, f, (t * 0.9f) % 1f)
    }
    private var dropped = Offset.Zero

    // ---------- Гнездо ----------

    private fun dig(t: Float, stage: Stage) {
        if (t < lootTill || spilled.isNotEmpty() || gift?.let { !it.held && it.since < 0f } == true) return
        val joke = Jokes.next(Jokes.Kind.NEST)
        val help = !busy(1, t) && !court(t)
        val wait = if (help) { fetchTill = t + 9f; chatNo++; chatTill = t; talkTill = t; 1.35f } else 0.15f
        loot = itemOf(joke); lootAt = t + wait
        lootTill = lootAt + 0.3f + speak(joke, lootAt + 0.3f, { it.toScreen(NEST.x, NEST.y + 14f) }) { it.toScreen(NEST.x, NEST.y - 218f) }
        if (help) fetchTill = lootTill
        stage.after((wait * 1000).toLong()) { stage.sfx.light(); stage.bump("nest") }
    }

    private val kinds get() = treasures.width / 150

    /** Палец ходит по ветке у гнезда туда-сюда. */
    private fun shakes(p: Offset, t: Float): Boolean {
        if (p.x !in 330f..760f || p.y !in 230f..500f) { way = 0; turns.clear(); return false }
        val d = p.x - edge
        if (way == 0) { edge = p.x; way = 1; return false }
        if (d * way > 0) edge = p.x else if (abs(d) > 34f) { way = -way; edge = p.x; turns += t; wiggleAt = t }
        turns.removeAll { t - it > 1.8f }
        return turns.size >= 4
    }

    private fun spill(t: Float, stage: Stage) {
        if (spilled.isNotEmpty() || away(t) || t < spinTill || t < lootTill || errand(t)) return
        turns.clear(); way = 0; hush(t); hopAt = t + 0.2f
        val n = SPREAD.size
        val all = (0 until kinds).shuffled(); val first = Random.nextInt(2)
        for (i in 0 until n) spilled += Loot(all[i % all.size], t + 0.09f * i, Offset(SPREAD[i].x + Random.nextInt(-14, 15), SPREAD[i].y), 260f + 190f * Random.nextFloat())
        spiltOf = n; spiltAt = t; wiggleAt = t
        stage.bump("spill")
        // каждая звенит по-своему, когда падает на землю
        spilled.forEachIndexed { i, l -> stage.after(((l.at + l.fall - t) * 1000).toLong()) { stage.sfx.note(CHIME[(i * 3 + first) % CHIME.size]) } }
        stage.after(700) { stage.sfx.caw(0.9f) }; stage.after(1_900) { stage.sfx.caw(0.6f) }
    }

    private fun lootPlace(l: Loot, t: Float): Offset {
        val s = t - l.at
        if (s < 0f) return Offset(NEST.x, NEST.y - 70f)
        if (s < l.fall) return Offset(NEST.x + (l.land.x - NEST.x) * s / l.fall, NEST.y - 70f - l.rise * s + GRAVITY / 2 * s * s)
        val b = (s - l.fall) / 0.42f
        return l.land - Offset(0f, if (b < 1f) 30f * sin(b * PI.toFloat()) else 0f)
    }

    /** Кому что нести. Зовётся каждый кадр. */
    private fun work(t: Float, stage: Stage) {
        val g = gift
        if (g != null && g.by >= 0 && !away(t)) step(g, 1, t, stage) { g.by = -1; bowAt = t - BOW_STEP; stage.sfx.light(); stage.sfx.note(12) }
        if (spilled.isEmpty()) return
        if (away(t)) return
        if (t > spiltAt + 2.4f) for (i in ravens.indices) if (spilled.none { it.by == i }) spilled.filter { it.by < 0 && t > it.at + it.fall + 0.3f }.minByOrNull { (it.land - ravens[i].pos).getDistance() }?.by = i
        for (l in spilled.toList()) if (l.by >= 0) step(l, l.by, t, stage) { spilled -= l; stage.sfx.light(); stage.sfx.note(CHIME[(spiltOf - spilled.size) % CHIME.size]) }
        if (spilled.isEmpty()) {
            backAt = t
            stage.after(2_600) { val now = t + 2.6f; if (backAt == t && free(0, now) && now > chatTill && !court(now)) converse(Jokes.next(Jokes.Kind.SPILL).split(" | "), 0, 1, now, stage) }
        }
    }

    /** Ворон [i] долетел: поклюёт и возьмёт, а в конце пути отдаст. */
    private fun step(l: Loot, i: Int, t: Float, stage: Stage, done: () -> Unit) {
        if (!ravens[i].settled || (ravens[i].pos - goal(i, t)).getDistance() > 2f) { l.since = -1f; return }
        if (l.since < 0f) { l.since = t; return }
        if (t - l.since < 0.4f) return
        l.since = -1f
        if (l.held) { l.held = false; done() } else { l.held = true }
    }

    private fun DrawScope.shiny(kind: Int, c: Offset, d: Float, turn: Float, alpha: Float = 1f) =
        rotate(turn, c) { drawImage(treasures, IntOffset(kind * 150, 0), IntSize(150, 150), IntOffset((c.x - d / 2).toInt(), (c.y - d / 2).toInt()), IntSize(d.toInt(), d.toInt()), alpha = alpha) }

    private fun DrawScope.loose(f: Fit, t: Float) {
        for (l in spilled) if (!l.held && t >= l.at) {
            val s = t - l.at; val p = lootPlace(l, t); val c = f.toScreen(p.x, p.y)
            shiny(l.kind, c, 66f * f.k, if (s < l.fall) s * 420f else l.fall * 420f)
            if (s > l.fall) sparkle(c + Offset(12f * f.k, -14f * f.k), f, (t * 0.7f + l.land.x * 0.01f) % 1f)
        }
        // подарок лежит у ног короля, пока он не улетел
        gift?.let { if (it.by < 0 && t < kingTill - GLIDE + 0.5f) { val c = f.toScreen(GIFT.x, GIFT.y); shiny(it.kind, c, 72f * f.k, 12f); sparkle(c + Offset(14f * f.k, -16f * f.k), f, (t * 0.6f) % 1f) } }
    }

    private fun DrawScope.sparkle(c: Offset, f: Fit, g: Float) {
        if (g > 0.3f) return
        val a = sin(g / 0.3f * PI.toFloat()); val l = 13f * f.k * a
        for (v in listOf(Offset(l, 0f), Offset(0f, l))) drawLine(Color(0xFFFFF2C4).copy(alpha = 0.85f * a), c - v, c + v, 1.6f * f.k, StrokeCap.Round)
    }

    private fun carried(i: Int): Loot? = spilled.firstOrNull { it.by == i && it.held } ?: gift?.takeIf { it.by == i && it.held }

    private fun DrawScope.nest(f: Fit, t: Float) {
        val s = t - lootAt
        if (s >= 0f && t < lootTill) {
            val up = smooth(s / 0.45f) * (1f - smooth((t - lootTill + 0.4f) / 0.4f))
            val c = f.toScreen(NEST.x, NEST.y - 60f - 105f * up)
            val r = 74f * f.k * up
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD36B).copy(alpha = 0.42f * up), Color(0xFFFF9F43).copy(alpha = 0.12f * up), Color.Transparent), c, max(r, 1f)), max(r, 1f), c)
            val d = 78f * f.k * (0.6f + 0.4f * up)
            rotate(9f * sin(t * 2.6f), c) { drawImage(treasures, IntOffset(loot * 150, 0), IntSize(150, 150), IntOffset((c.x - d / 2).toInt(), (c.y - d / 2).toInt()), IntSize(d.toInt(), d.toInt())) }
        }
        val w = t - wiggleAt
        val turn = (if (s in 0f..0.6f) 4f * sin(s * 30f) * (1f - s / 0.6f) else 0f) + (if (w in 0f..0.9f) 8f * sin(w * 26f) * (1f - w / 0.9f) else 0f)
        // высыпалось: пустое, и снова полнится с каждой принесённой
        val full = if (spilled.isEmpty()) smooth((t - backAt) / 0.5f + if (backAt < 0f) 1f else 0.4f) else if (t < spiltAt + 0.6f) 1f - smooth((t - spiltAt) / 0.6f) else 0.4f * (1f - spilled.size / spiltOf.toFloat())
        if (full < 1f) sprite(hollow, f, NEST.x, NEST.y, 150f, turn = turn, tint = DUSK)
        sprite(nest, f, NEST.x, NEST.y, 150f, turn = turn, alpha = full, tint = DUSK)
        // блестит, чтобы захотелось нажать
        if (full == 1f) sparkle(f.toScreen(NEST.x - 34f, NEST.y - 92f), f, (t * 0.45f) % 1f)
    }

    // ---------- Кто где сидит ----------

    /** Рядом с королём: точка под лапами, номер ворона. Последний и так сидит рядом, на своём камне. */
    private fun seat(i: Int) = COURT[i]

    private fun job(i: Int): Loot? = spilled.firstOrNull { it.by == i } ?: gift?.takeIf { it.by == i }

    /** Во сколько раз ворон крупнее, чем дома: внизу картинки он ближе к нам. */
    private fun size(i: Int, t: Float): Float {
        val r = ravens[i]
        val l = job(i)
        return when {
            t < spinTill -> 1f
            l != null && !l.held && l !== gift -> BIG[i] * (0.75f + 0.25f * ((l.land.y - 1150f) / 350f).coerceIn(0f, 1f))
            l != null && l === gift && l.held -> BIG[i]
            l != null -> if (i == 4) 0.55f else 1f
            court(t) && i < 4 -> BIG[i]
            else -> if (r.settled && goal(i, t) != r.at && i == 4) 0.6f else 1f
        }
    }

    /** Куда ворону [i] сейчас надо: середина картинки. */
    private fun goal(i: Int, t: Float): Offset {
        val r = ravens[i]
        val half = r.sitting.height / 2f
        val l = job(i)
        fun rim(side: Float) = Offset(NEST.x + side * 80f, NEST.y - 66f - half * (if (i == 4) 0.55f else 1f))
        return when {
            t < spinTill -> orbit(spinDir * (t - spinAt) * 2.1f + i * 1.2566f, 1f + 0.12f * sin(i * 2f))
            l != null && l === gift -> if (l.held) Offset(GIFT.x + 46f, GIFT.y + 14f - half * BIG[i]) else rim(-1f)
            l != null -> if (l.held) rim(if (i % 2 == 0) 1f else -1f) - Offset(0f, 16f * (i / 2)) else Offset(l.land.x + (if (i == 2 || i == 4) 44f else -44f), l.land.y + 10f - half * size(i, t))
            i == THIEF && t - theftAt in 0f..THEFT && court(t) -> (t - theftAt).let { s ->
                if (s < GRAB) Offset(CROWN.x - 74f, CROWN.y - 6f) else if (s < 3.2f) Offset(190f + 70f * sin(s * 5f), 790f + 50f * cos(s * 5f)) else if (s < 4.5f) Offset(640f + 70f * cos(s * 5f), 640f + 40f * sin(s * 5f)) else if (s < DROP + 0.1f) Offset(CROWN.x - 74f, CROWN.y - 70f) else Offset(seat(i).x, seat(i).y - half * BIG[i])
            }
            // проводы: летят следом
            t in kingTill - GLIDE..kingTill - 0.5f && i < 4 -> kingFlight(t).first + Offset(90f + 60f * i, -170f + 50f * (i % 2) - 20f * i)
            court(t) && i < 4 -> Offset(seat(i).x, seat(i).y - half * BIG[i])
            i == 1 && t < fetchTill -> Offset(NEST.x - 78f, NEST.y - 74f - half + 8f)
            (i == 0 && owlAt < 0f || i == 3) && onArms(t) -> { val side = if (i == 0) 1f else -1f; Offset(STRAW.x + side * 118f, 1216f - half + 6f - side * 2.7f * sin(t * 1.1f)) }
            owlAt > 0f && i < 2 -> if (sneaks(i, t)) { val near = smooth((t - sneakAt - 1.1f) / 0.9f); if (i == 1) Offset(424f - 14f * near, 418f - half) else Offset(222f + 14f * near, 390f - half) } else r.at + ASIDE[i]
            else -> r.at
        }
    }

    private fun fly(i: Int, t: Float, dt: Float) {
        val r = ravens[i]; val to = goal(i, t)
        val left = to - r.pos; val far = left.getDistance()
        val spinning = t < spinTill
        r.zoom += (size(i, t) - r.zoom) * min(1f, dt * 3.5f)
        if (!spinning && far < (if (r.settled) 9f else 4f)) { r.pos = to; r.vel = Offset.Zero; r.lift = 0f; r.settled = true; return }
        r.settled = false
        val top = if (spinning || job(i) != null || t < kingTill && t > kingAt) 900f else 480f
        val want = (left * (if (spinning) 4f else if (t in kingAt..kingTill) 3.6f else 2.8f)).let { v -> v.getDistance().let { if (it > top) v * (top / it) else v } }
        r.vel += (want - r.vel) * min(1f, dt * 6f)
        r.pos += r.vel * dt
        r.lift += ((if (spinning) 0f else min(70f, far * 0.22f)) - r.lift) * min(1f, dt * 4f)
    }

    private fun DrawScope.raven(i: Int, f: Fit, t: Float) {
        val b = ravens[i]
        val bag = carried(i)
        // отскочили от испуга: короткий взмах на месте
        val hop = (t - hopAt - i * 0.05f) / 0.6f
        val jump = b.settled && hop in 0f..1f
        if (!b.settled || jump) {
            val near = if (t < spinTill) 1f + 0.25f * (b.pos.y - spinC.y) / 105f else b.zoom
            val up = if (jump) 46f * sin(hop * PI.toFloat()) else b.lift
            val left = if (jump) b.pos.x < 330f else b.vel.x < 0f
            val c = f.toScreen(b.pos.x, b.pos.y - up)
            val k = max(b.size * near, 0.62f)
            if (bag != null) shiny(bag.kind, c + Offset((if (left) -72f else 72f) * k * f.k, 26f * k * f.k), 58f * f.k, 10f * sin(t * 7f))
            bird(c, k * f.k, t * (if (jump) 20f else 14f) + i * 2.3f, left, (-b.vel.y * 0.04f).coerceIn(-14f, 14f), 1f)
            return
        }
        // смотрит ли картинка вправо
        val right = i != 2 && i != 4
        val home = b.pos == b.at
        val owl = owlAt > 0f
        val l = job(i)
        // на кого смотрит
        val look = when {
            l != null -> if (l.held) (if (l === gift) KING.x else NEST.x) else l.land.x
            court(t) -> when {
                t - theftAt in GRAB..THEFT && i != THIEF -> ravens[THIEF].pos.x
                quarrel.isNotEmpty() -> if (word % 2 == 0) KING.x else perch.at.x
                // пока сова здесь, косятся и на неё
                owlSits(t) && (t * 0.35f + i * 0.3f) % 1f < 0.4f -> perch.at.x
                else -> KING.x
            }
            i == 1 && t < fetchTill -> NEST.x
            owl -> perch.at.x
            else -> null
        }
        val flip = look != null && (look > b.pos.x) != right
        var turn = 0f; var high = 1f; var side = 0f
        val face = if (right != flip) 1f else -1f
        if (owl && !court(t)) {
            // косится: тянется к сове и отшатывается
            val q = (t * 0.3f + i * 0.37f) % 1f
            if (q < 0.55f) { val a = sin(q / 0.55f * PI.toFloat()); turn += face * 20f * a; high += 0.10f * a }
            // клюнул за перо
            val s = t - tugAtFor(i, t)
            if (sneaks(i, t)) { turn += face * 10f; if (s in -0.45f..0.1f) { val a = sin((s + 0.45f) / 0.55f * PI.toFloat()); turn += face * 22f * a; side = face * 26f * a } }
        }
        // передразнивает: на каждом «кар» вытягивается
        val m = if (i == 4 && t < mimicAt) ((t - (mimicAt - mimicCount * CAW)) % CAW) / 0.35f else -1f
        if (m in 0f..1f) { val a = sin(m * PI.toFloat()); turn -= face * 7f * a; high += 0.16f * a }
        if (talker == i && t in talkAt..talkTill) { val a = abs(sin((t - talkAt) * 6.5f)); turn -= face * 5f * a; high += 0.09f * a }
        // хором в ответ на указ
        if (t - chorusAt in 0f..CHORUS) { val a = abs(sin((t - chorusAt) * 7f + i * 0.5f)); turn -= face * 12f * a; high += 0.17f * a }
        // поддакивают: чётные королю, нечётные сове
        if (quarrel.isNotEmpty() && i < 4) {
            val n = (t - wordTill + 1f - i * 0.12f) / 0.7f
            if (n in 0f..1f && i % 2 == word % 2) { val a = abs(sin(n * 2f * PI.toFloat())); turn += face * 24f * a; high += 0.14f * a }
            if (word % 2 == 1) turn -= face * 9f
        }
        // кланяются по очереди, низко
        val k = (t - bowAt - i * BOW_STEP) / 1.4f
        if (court(t) && k in 0f..1f) { val a = min(1f, sin(k * PI.toFloat()) * 1.5f); turn += face * 42f * a; high -= 0.10f * a }
        if (l != null && l.since > 0f || i == 1 && !home && t > lootAt && t < lootAt + 0.5f) { val a = sin(((t - (if (l != null) l.since else lootAt)) / 0.45f).coerceIn(0f, 1f) * PI.toFloat()); turn += face * 32f * a }
        val at = b.pos + Offset(side, 0f)
        if (bag != null) { val c = f.toScreen(at.x + face * 48f * b.zoom, at.y - 22f * b.zoom); shiny(bag.kind, c, 56f * f.k, 0f) }
        if (home && !flip && turn == 0f && high == 1f && abs(b.zoom - 1f) < 0.01f) place(b.sitting, f, b.x, b.y)
        else sprite(b.clean, f, at.x, at.y + b.sitting.height / 2f * b.zoom, b.sitting.width * b.zoom, flip = flip, turn = turn, high = high)
    }

    private fun tugAtFor(i: Int, t: Float) = if (sneaks(i, t)) tugAt else Float.MAX_VALUE

    /** Вместе с пятью кружат и те, кто прилетел из-за леса. */
    private fun DrawScope.carousel(f: Fit, t: Float) {
        val s = t - spinAt
        if (s < 0f || t > spinTill + 1.6f) return
        val here = smooth(s / 1.8f) * (1f - smooth((t - spinTill) / 1.6f))
        for (i in 0 until 12) {
            val k = 0.55f + 0.95f * ((i * 0.618034f) % 1f)
            val w = spinDir * s * (2.7f - 0.9f * k) + i * 2.4f
            val o = orbit(w, k); val out = spinC + (o - spinC) * (1f + 3.2f * (1f - here))
            val deep = sin(w)
            bird(f.toScreen(out.x, out.y - 26f * sin(i * 1.9f)), (0.42f + 0.16f * deep) * f.k, t * 15f + i, spinDir * deep > 0f, 0f, min(1f, here * 3f))
        }
    }

    private fun DrawScope.feather(f: Fit, t: Float) {
        val s = t - featherAt; val c = t - caughtAt
        val at: Offset; val turn: Float; val a: Float
        if (s in 0f..FALL) { 
            at = featherPlace(t); turn = 62f + 34f * cos(s * 1.35f); a = 1f - smooth((s - FALL + 1f) / 1f)
            // слабый отсвет, чтобы чёрное перо не терялось на тёмном
            val o = f.toScreen(at.x, at.y); val r = 80f * f.k
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB27A).copy(alpha = 0.22f * a), Color.Transparent), o, r), r, o)
        }
        else if (c in 0f..caughtFor) {
            at = caughtPos + Offset(0f, 5f * sin(t * 2f)); turn = 62f + 8f * sin(t * 1.7f); a = 1f - smooth((c - caughtFor + 0.5f) / 0.5f)
            val o = f.toScreen(at.x, at.y); val r = 105f * f.k
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC46B).copy(alpha = 0.4f * a), Color.Transparent), o, r), r, o)
        } else return
        val o = f.toScreen(at.x, at.y); val w = 52f * f.k; val h = w * feather.height / feather.width
        rotate(turn, o) { drawImage(feather, dstOffset = IntOffset((o.x - w / 2).toInt(), (o.y - h / 2).toInt()), dstSize = IntSize(w.toInt(), h.toInt()), alpha = a) }
    }

    override fun DrawScope.draw(f: Fit, t: Float, dt: Float) {
        place(image, f, 0f, 0f)
        if (gustSoon.due(dt)) wind(if (Random.nextBoolean()) 1f else -1f, t, null)
        val g = gust; val gale = (t - g.at) * g.speed
        if (gale in 0f..WIND) mesh(grass, f) { i ->
            // волна бежит по траве, колосья клонятся и выпрямляются
            val x = if (g.side > 0) px[i] else base.width - px[i]
            val front = gale * 620f - 160f
            val d = x - front + (py[i] - 1040f) * (0.10f + 0.05f * g.shake)
            val width = 110f + 90f * g.power
            val push = kotlin.math.exp(-(d / width) * (d / width)) + 0.12f * g.shake * 0.6f * kotlin.math.exp(-((d + 330f) / 170f) * ((d + 330f) / 170f))
            // камни не гнутся
            var stone = 1f
            for (r in ROCKS) { val u = (px[i] - r[0]) / r[2]; val v = (py[i] - r[1]) / r[3]; stone = minOf(stone, smooth((u * u + v * v - 0.9f) / 0.8f)) }
            val hold = stone * smooth((py[i] - 1040f) / 110f) * smooth((base.height - py[i]) / 60f) * smooth(px[i] / 40f) * smooth((base.width - px[i]) / 40f)
            dx = g.side * hold * push * g.power * (46f + 10f * sin(t * 13f * g.speed + px[i] * 0.05f + g.shake))
            dy = hold * push * g.power * 14f
        }
        // минуту никто ничего не трогал: он оборачивается сам
        if (touchedAt > 0f && t - touchedAt > 60f && peeked != touchedAt) { peeked = touchedAt; peekAt = t }
        // солнце дышит жаром
        val sun = f.toScreen(256f, 898f); val r = (150f + 25f * flicker(t, 0.6f)) * f.k
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB347).copy(alpha = 0.22f), Color(0xFFFF4A1C).copy(alpha = 0.09f), Color.Transparent), sun, r), r, sun)

        val w = t - wakeAt
        val up = if (w in 0f..WAKE) smooth((w - 0.15f) / 0.9f) * (1f - smooth((w - WAKE + 1.4f) / 1.3f)) else 0f
        val q = t - peekAt
        val quiet = if (q in 0f..PEEK) smooth((q - 0.4f) / 1.8f) * (1f - smooth((q - PEEK + 1.6f) / 1.5f)) else 0f
        val turn = 0.29f * max(up, quiet) + 0.012f * sin(t * 0.7f)
        val c = cos(turn) - 1f; val s = sin(turn)
        mesh(cloak, f) { i ->
            val a = rags[i]; val h = hood[i]
            val x = px[i]; val y = py[i]
            val far = (505f - x) / 150f
            dx = a * (3.2f * sin(t * 2.1f - far * 3f) + 1.6f * sin(t * 3.7f - far * 6f + y * 0.02f))
            dy = a * (4.2f * sin(t * 2.6f - far * 4f + y * 0.01f) + 1.8f * sin(t * 5.1f - far * 8f)) * min(1.2f, far + 0.3f)
            val ax = x - NECK.x; val ay = y - NECK.y
            dx += h * (ax * c - ay * s)
            dy += h * (ax * s + ay * c)
        }
        val shown = max(up, quiet)
        if (shown > 0.35f) gaze(f, t, ((shown - 0.35f) / 0.45f).coerceIn(0f, 1f), c, s)

        nest(f, t)
        king(f, t)
        loose(f, t)
        scarecrow(f, t)
        val since = t - scareAt
        if (since !in 0f..BACK) carousel(f, t)
        ravens.forEachIndexed { i, b ->
            val out = since - 0.05f - i * 0.09f
            val back = since - 8.5f - i * 0.8f
            when {
                since !in 0f..BACK || out < 0f || back > HOME -> { if (out >= 0f || since !in 0f..BACK) fly(i, t, dt); if (!aloft(i, t)) raven(i, f, t) }
                out < OUT -> { val u = out / OUT; path(b, f, u * u * (1.6f - 0.6f * u), t, i, true) }
                back > 0f -> { b.pos = b.at; b.vel = Offset.Zero; b.lift = 0f; b.zoom = 1f; b.settled = true; val u = 1f - back / HOME; path(b, f, u * u, t, i, false) }
            }
        }
        // вместе с ними срываются те, кого за ветвями не было видно
        if (since in 0f..4.5f) FLOCK.forEachIndexed { i, b ->
            val u = (since - b.delay) / b.dur
            if (u in 0f..1f) {
                val x = 640f + b.side * 120f + (b.x - 640f) * u; val y = 330f + (b.y - 330f) * u - 150f * sin(u * 3.1f)
                bird(f.toScreen(x, y), b.size * (0.7f + 0.8f * u) * f.k, t * b.flap + i, b.x < 640f, -8f, smooth(u / 0.08f))
            }
        }
        feather(f, t)
        night(f, t)
    }

    /** Солнце зашло: темнеет, и в траве один за другим загораются глаза. */
    private fun DrawScope.night(f: Fit, t: Float) {
        val s = t - sunsetAt
        if (s !in 0f..NIGHTFALL) return
        val dark = smooth(s / 3.4f) * (1f - smooth((s - NIGHTFALL + 3f) / 3f))
        val sun = f.toScreen(SUN.x, SUN.y); val r = 330f * f.k
        drawRect(Color(0xFF0A0413).copy(alpha = 0.72f * dark))
        drawCircle(Brush.radialGradient(listOf(Color(0xFF14050C).copy(alpha = 0.95f * dark), Color(0xFF14050C).copy(alpha = 0.7f * dark), Color.Transparent), sun, r), r, sun)
        LURKERS.forEachIndexed { i, e ->
            val a = smooth((s - 3.2f - i * 0.17f) / 0.5f) * (1f - smooth((s - NIGHTFALL + 3.4f + i * 0.05f) / 0.6f))
            val beat = (t + e.delay * 9f) % (2.6f + e.dur)
            val lid = if (beat < 0.2f) kotlin.math.abs(beat - 0.1f) / 0.1f else 1f
            for (j in -1..1 step 2) glowEye(f.toScreen(e.x + j * 17f * e.size, e.y), 9f * e.size * f.k, lid, a)
        }
    }

    /** Полёт от ветки до края и обратно: [u] 0 — сидит, 1 — скрылся. */
    private fun DrawScope.path(b: Raven, f: Fit, u: Float, t: Float, i: Int, leaving: Boolean) {
        val a = if (leaving) b.from else b.at
        val x = a.x + (b.toX - a.x) * u
        val y = a.y + (b.toY - a.y) * u - 90f * sin(min(1f, u * 1.4f) * 3.1416f) * b.size
        val left = (b.toX < b.at.x) == leaving
        // перед самой веткой парит, расправив крылья
        val phase = if (!leaving && u < 0.02f) 2f else t * (if (leaving) 17f else 12f) + i * 2.3f
        bird(f.toScreen(x, y), b.size * (1f + (b.grow - 1f) * u) * f.k, phase, left, if (leaving) -16f * (1f - u) else 6f, 1f)
    }

    private fun DrawScope.bird(c: Offset, k: Float, phase: Float, left: Boolean, tilt: Float, alpha: Float) = raven(fly, c, k, phase, left, tilt, alpha)

    /** Под капюшоном загораются глаза. */
    private fun DrawScope.gaze(f: Fit, t: Float, a: Float, c: Float, s: Float) {
        val blink = if ((t - wakeAt) % 2.1f in 1.6f..1.72f) 0.15f else 1f
        for (e in EYES) {
            val ax = e.x - NECK.x; val ay = e.y - NECK.y
            val p = f.toScreen(e.x + ax * c - ay * s, e.y + ax * s + ay * c)
            val halo = 24f * f.k
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFF5A1F).copy(alpha = 0.55f * a), Color(0xFFFF2A00).copy(alpha = 0.15f * a), Color.Transparent), p, halo), halo, p)
            val w = 4.6f * f.k; val h = 2.7f * f.k * blink
            rotate(20f, p) {
                drawOval(Color(0xFFFF7A2E).copy(alpha = a), Offset(p.x - w, p.y - h), Size(2 * w, 2 * h))
                drawOval(Color(0xFFFFE9B0).copy(alpha = a), Offset(p.x - w * 0.5f, p.y - h * 0.6f), Size(w, h * 1.2f))
            }
        }
    }

    override fun DrawScope.front(f: Fit, t: Float, stage: Stage) {
        // гости приходят сами
        val d = (t - frontAt).coerceIn(0f, 0.1f); frontAt = t
        // стая сорвалась с мест или всё посыпалось: сова вздрагивает
        val fuss = away(t) || t < spinTill || spilled.isNotEmpty()
        if (fuss && !fussed && owlSits(t)) { startleOwl(t, 2.2f); stage.sfx.hoot() }
        fussed = fuss
        visit(t, stage)
        work(t, stage)
        val rain = com.vladislavvest.pumpky.PumpkyApp.instance.prefs.rain > 0
        if (rain != wasRain) { wasRain = rain; grumbleAt = if (rain) t + 5f else Float.MAX_VALUE }
        if (rain && grumbleSoon.due(d)) grumbleAt = min(grumbleAt, t)
        // праздник: вороны поздравляют всех
        if (NewYear.party() || CatHat.forced) { if (cheerSoon.due(d)) congratulate(t, stage) }
        if (t > grumbleAt && grumble(t, stage)) grumbleAt = Float.MAX_VALUE
        if (featherSoon.due(d)) drop(t, stage)
        if (strawSoon.due(d)) scarecrow(t, stage)
        if (kingSoon.due(d) || kingWaits) king(t, stage)
        reign(t, stage)
        // с короной и с подарком летят поверх карточек
        for (i in 0..3) if (aloft(i, t)) raven(i, f, t)
        crown(f, t)
        swarm(t)
    }

    /** Вороны на секунду закрывают весь экран. */
    private fun DrawScope.swarm(t: Float) {
        val s = t - wakeAt - SWARM
        if (s !in 0f..2.6f) return
        val dark = smooth((s - 0.25f) / 0.45f) * (1f - smooth((s - 1.15f) / 0.7f))
        drawRect(Color(0xFF0B0607).copy(alpha = 0.93f * dark))
        SWARMERS.forEachIndexed { i, b ->
            val u = (s - b.delay) / b.dur
            if (u in 0f..1f) {
                val x = if (b.side > 0) -0.45f + 1.9f * u else 1.45f - 1.9f * u
                val c = Offset(x * size.width, (b.y - 0.18f * sin(u * 3.1f)) * size.height)
                bird(c, b.size * size.width / FRAME * (0.8f + 0.5f * u), t * b.flap + i, b.side < 0, -8f, 1f)
            }
        }
    }

    internal class Extra(val x: Float, val y: Float, val size: Float, val delay: Float, val dur: Float, val flap: Float, val side: Int)

    companion object {
        /** По каким словам в шутке узнаём блестяшку. Номер — место в nest_items.webp, всё остальное — ложка (0). */
        private val WORDS = listOf(
            5 to Regex("жемч|\\bpearl"), 6 to Regex("часы|\\bwatch\\b"), 7 to Regex("колокольч|\\bbell\\b"), 8 to Regex("шарик|\\bmarble"), 9 to Regex("монокл|\\bmonocle"),
            10 to Regex("крышк|\\bcap\\b"), 11 to Regex("напёрст|\\bthimble"), 15 to Regex("тыков|брошк|\\bbrooch|\\bpumpkin"), 14 to Regex("звезд|\\bstar\\b"), 13 to Regex("корон|\\bcrown"), 12 to Regex("пуговиц|\\bbutton"),
            4 to Regex("носок|\\bsock"), 2 to Regex("кольц|колеч|\\bring\\b"), 3 to Regex("монет|\\bcoin"), 1 to Regex("ключ|\\bkey"),
        )
        fun itemOf(joke: String): Int = joke.lowercase().let { j -> WORDS.firstOrNull { it.second in j }?.first ?: 0 }

        private const val PAUSE = 0.25f
        private const val FALL = 13f
        private const val SPIN = 8.5f
        private const val INHALE = 0.6f; private const val PICKED = 3.9f; private const val CARRIED = 5.4f; private const val SNEEZE = 7f
        private const val GLIDE = 2.4f
        private const val STRAW_W = 404f; private const val KING_W = 205f
        private val CENTER = Offset(400f, 490f)
        private const val GRAVITY = 1500f
        private const val BOW_STEP = 0.35f; private const val CHORUS = 1.9f
        /** Места у трона, под лапами: камни и кочки вокруг короля. */
        private val COURT = arrayOf(Offset(432f, 1500f), Offset(775f, 1478f), Offset(470f, 1372f), Offset(345f, 1150f))
        private val BIG = floatArrayOf(1.35f, 1.3f, 1.2f, 1.3f, 0.8f)
        /** Кто таскает корону, где она на голове, и когда её схватил, выпустил и когда она села обратно. */
        private const val THIEF = 2
        private val CROWN = Offset(583f, 1188f)
        private const val GRAB = 1.5f; private const val DROP = 5.9f; private const val LAND = 6.4f; private const val THEFT = 7.4f
        private val KING_OUT = listOf(
            "Всё! Улетаю править туда, где тихо!" to "That's it! I'm off to rule somewhere quiet!", "Обиделся! По-королевски, с мантией!" to "I am offended! Royally, cloak and all!",
            "Аудиенция окончена! Корону не трогать, я в ней!" to "The audience is over! Hands off the crown, I'm wearing it!", "Ухожу! Но последнее «кар» за мной. Кар!" to "I'm leaving! But the last caw is mine. Caw!",
            "Моё величество пошло дуться!" to "My majesty is off to sulk!",
        )
        private val OWL_OUT = listOf(
            "Угу! Лечу туда, где меня цитируют!" to "Hoo! I'm off to where they quote me!", "Моя мудрость уходит. Я с ней!" to "My wisdom is leaving. And I'm going with it!",
            "Обиделась! Подумаю об этом во сне!" to "I'm offended! I'll sleep on it!", "Всё, у меня перья от вас дыбом!" to "Enough, you've ruffled my feathers!",
            "Улетаю! Гордо и бесшумно, как умею!" to "Off I go! Proud and silent, as only I can!",
        )
        private val GIFT = Offset(668f, 1462f)
        /** Насколько отодвигаются от совы. */
        private val ASIDE = arrayOf(Offset(-42f, 4f), Offset(72f, 10f))
        /** Куда падают блестяшки. */
        private val SPREAD = listOf(Offset(300f, 1210f), Offset(520f, 1250f), Offset(410f, 1330f), Offset(610f, 1210f), Offset(230f, 1300f), Offset(560f, 1440f), Offset(330f, 1440f), Offset(690f, 1500f), Offset(470f, 1540f), Offset(200f, 1420f), Offset(640f, 1330f), Offset(380f, 1235f), Offset(270f, 1530f), Offset(745f, 1420f))
        private val CHIME = intArrayOf(12, 16, 19, 24, 14, 21, 17, 23)
        private val CHEERS = listOf("Кар! Кар! Кар-р-р!" to "Caw! Caw! Caw-w-w!", "Каррр-рош указ!" to "Caw-rrect, Your Majesty!", "Ура-кар! Ура-кар!" to "Hoo-caw! Hoo-caw!", "Слушаемся и каркаем!" to "We hear and we caw!")
        private val STRAW = Offset(290f, 1500f)
        private val KING = Offset(590f, 1424f)
        private val NEST = Offset(548f, 412f)
        /** Кто кому отвечает. */
        private val MATES = intArrayOf(1, 0, 1, 4, 3)
        private val NOT_HERE = listOf("запис", "двер", "note", "door", "стёрл", "smudge")
        private val BLADES = listOf(Color(0xFF3A241C), Color(0xFF5A3A28), Color(0xFF2C1A17), Color(0xFF70492F), Color(0xFF452B20))
        private val SNEEZES = listOf(
            "А-а-апчхи! Сено в носу" to "Aah-choo! Hay up my nose",
            "Апчхи! Ой, шляпа!" to "Achoo! Oh no, my hat!",
            "Апчхи! Простите, вороны" to "Achoo! Sorry, ravens",
            "А-апчхи! Аллергия на перья" to "Aah-choo! I'm allergic to feathers",
        )
        const val FRAME = 200
        const val OUT = 2.1f; const val HOME = 2.8f
        const val BACK = 8.5f + 4 * 0.8f + HOME
        const val WAKE = 5.6f; const val SWARM = 1.5f
        const val NIGHTFALL = 15f
        const val CAW = 0.62f
        const val WIND = 2.6f
        const val PEEK = 6.5f
        val SUN = Offset(256f, 898f)
        val ROCKS = arrayOf(floatArrayOf(690f, 1575f, 235f, 140f), floatArrayOf(575f, 1348f, 115f, 85f), floatArrayOf(800f, 1300f, 135f, 200f), floatArrayOf(345f, 1139f, 115f, 45f))
        private val LURKERS = Random(12).let { r -> List(15) { i -> Extra(110f + 720f * ((i * 0.618034f + 0.2f) % 1f), 1110f + i * 34f + r.nextFloat() * 20f, 0.55f + i / 15f * 0.8f, r.nextFloat(), r.nextFloat() * 1.8f, 0f, 1) } }
        val NECK = Offset(592f, 628f)
        val EYES = listOf(Offset(509f, 621f), Offset(525f, 632f))
        private val FLOCK = Random(5).let { r -> List(11) { i -> Extra(if (i % 3 == 2) 1100f + r.nextFloat() * 200f else -200f - r.nextFloat() * 200f, -250f + r.nextFloat() * 750f, 0.26f + r.nextFloat() * 0.3f, r.nextFloat() * 0.7f, 2.2f + r.nextFloat() * 1.4f, 14f + r.nextFloat() * 6f, if (r.nextBoolean()) 1 else -1) } }
        private val SWARMERS = Random(9).let { r -> List(38) { i -> Extra(0f, (i * 7 % 38) / 38f + r.nextFloat() * 0.06f, 0.34f + r.nextFloat() * 0.42f, r.nextFloat() * 0.95f, 0.9f + r.nextFloat() * 0.45f, 12f + r.nextFloat() * 6f, if (i % 2 == 0) 1 else -1) } }
    }
}
