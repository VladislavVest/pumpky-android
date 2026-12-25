package com.vladislavvest.pumpky.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.Feats
import com.vladislavvest.pumpky.data.Hints
import com.vladislavvest.pumpky.data.Jokes
import com.vladislavvest.pumpky.data.Moon
import com.vladislavvest.pumpky.owlHint
import com.vladislavvest.pumpky.tr
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Сколько раз котика погладили. Каждое 5–8-е поглаживание вместо сердечек — «Поддержи автора». */
object CatMood {
    private var pets = 0
    private var until = 5 + Random.nextInt(4)
    fun pet(): Boolean {
        if (++pets < until) return false
        pets = 0; until = 5 + Random.nextInt(4)
        return true
    }
}

/** Кадры кота в одном листе (cat.webp), по 8 в ряд. Кота нарисовал vlad, лист собирает cat_bake.py. */
private object CatSheet {
    const val W = 316; const val H = 204; const val COLS = 8
    /** Где под лапами земля. */
    const val GROUND = 205
    const val STEPS = 20
    /** Сколько пикселей листа кот проходит за один круг шагов: иначе лапы скользят. */
    const val STRIDE = 118.7f
    /** Встал и повернул голову. */
    val TURN = 20..26
    const val LOOK = 27
    const val BLINK_HALF = 28; const val BLINK = 29
    val LICK = listOf(30, 31, 32, 33, 32, 33, 32, 31, 34)
    val SIT = 35..38
    val PURR = 39..46
    val ARCH = 47..49
    const val ARCHED = 50
    const val HISS_PEAK = 51
}

/** Новичку, который не нашёл ни одного секрета, кошка один раз показывает на луну. */
object CatHint {
    var asked = false
    /** Попросили подсказку про пасхалку. */
    var tell = false
    /** Попросили сказать, какая сегодня луна. */
    var moon = false
}

/** Просьбы коту со стороны: позвали по имени. */
object CatWish {
    var now by mutableStateOf(false)
}

/**
 * Охота на светлячка. Кошка замечает того, на которого нажали: крадётся, припадает, гонится, прыгает, промахивается и смотрит ему вслед.
 * Светлячок живёт в лесу (Forest.kt), а куда ему лететь, решает кошка: [at] — точка на экране.
 */
object CatHunt {
    var on = false
    /** Кошка на виду и ничем не занята. */
    var ready = false
    var at = Offset.Zero
    /** Как резво светлячок слушается: уворачивается быстро, дразнит лениво. */
    var pull = 4f
    /** Кошку попросили начать. */
    internal var asked = false

    fun start(): Boolean { if (on || !ready) return false; asked = true; return true }
    /** Позвать кошку и сразу начать, как только она выйдет. */
    fun call() { if (!on) { asked = true; CatWish.now = true } }
}

/** Позы охоты (cat_hunt.webp), по 4 в ряд: четыре — бег, крадётся, припала, прыжок, сидит и смотрит вверх. */
private object HuntSheet {
    const val W = 324; const val H = 250; const val GROUND = 246
    const val STALK = 4; const val CROUCH = 5; const val LEAP = 6; const val SIT = 7
}

/** Чёрный кот становится золотым: тени тёплые, блики яркие. */
private val GOLD_FUR = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    0.75f, 1.35f, 0.20f, 0f, 104f,
    0.55f, 1.15f, 0.15f, 0f, 58f,
    0.10f, 0.35f, 0.30f, 0f, 6f,
    0f, 0f, 0f, 1f, 0f,
)))

private const val MOON_HINT = 7f

/** Кадр и сколько секунд его держать. */
private typealias Shot = Pair<Int, Float>

/** Что кот делает, когда не идёт: очередь кадров. Очередь кончилась — пошёл дальше. */
private object CatActs {
    private fun IntProgression.each(sec: Float): List<Shot> = map { it to sec }
    private fun List<Int>.shots(sec: Float): List<Shot> = map { it to sec }
    private fun look(sec: Float) = listOf<Shot>(CatSheet.LOOK to sec)
    private val blink = listOf<Shot>(CatSheet.BLINK_HALF to 0.05f, CatSheet.BLINK to 0.10f, CatSheet.BLINK_HALF to 0.06f)
    private val turn = CatSheet.TURN.each(0.055f)
    private val back = CatSheet.TURN.reversed().each(0.055f)

    /** Остановился, посмотрел на тебя, облизнулся (иногда дважды), пошёл дальше. */
    fun pause(): List<Shot> = turn + look(0.5f + Random.nextFloat() * 0.8f) + (if (Random.nextBoolean()) blink + look(0.4f) else emptyList()) +
        CatSheet.LICK.shots(0.09f) + (if (Random.nextInt(3) == 0) look(0.3f) + CatSheet.LICK.shots(0.085f) else emptyList()) +
        look(0.4f) + blink + look(0.3f + Random.nextFloat() * 0.5f) + back

    /** Увидел призрака: повернулся, выгнул спину, шерсть дыбом, шипит, пока тот не удерёт. */
    fun hiss(): List<Shot> = (20..23).each(0.04f) + CatSheet.ARCH.each(0.055f) + listOf<Shot>(CatSheet.ARCHED to 0.28f, CatSheet.HISS_PEAK to 0.05f) +
        List(9) { listOf<Shot>(52 to 0.055f, 53 to 0.055f) }.flatten() + listOf<Shot>(54 to 0.35f, CatSheet.HISS_PEAK to 0.06f, CatSheet.ARCHED to 0.6f) +
        CatSheet.ARCH.reversed().each(0.07f) + (24..26).each(0.055f) + look(0.6f) + blink + CatSheet.LICK.shots(0.09f) + back

    /** Села, смотрит на тебя и рассказывает [sec] секунд. */
    fun tell(sec: Float): List<Shot> = turn + CatSheet.SIT.each(0.05f) + (CatSheet.SIT.last to sec) + CatSheet.SIT.reversed().each(0.055f) + look(0.3f) + blink + back

    /** Светлячок ускользнул: оглянулся на тебя, облизнулся, будто так и надо. */
    fun missed(): List<Shot> = turn + look(1.1f) + blink + look(0.5f) + blink + CatSheet.LICK.shots(0.09f) + back

    /** Погладили: сел, зажмурился, мурлычет. */
    fun purr(loops: Int, standing: Boolean): List<Shot> = (if (standing) emptyList() else turn.map { it.first to 0.035f }) + CatSheet.SIT.each(0.05f) +
        List(loops) { CatSheet.PURR.each(0.17f) }.flatten() + CatSheet.SIT.reversed().each(0.055f) + look(0.3f) + back
}

/** Котик гуляет по низу экрана: идёт, останавливается, облизывается. Погладь — сядет и замурлычет. */
@Composable
fun GardenCat(zen: Boolean, modifier: Modifier = Modifier, startNow: Boolean = false, lowest: () -> Float = { 0f }) {
    var walking by remember { mutableStateOf(startNow) }
    var trips by remember { mutableIntStateOf(0) }
    LaunchedEffect(trips) {
        if (!walking) { delay(if (trips == 0) 6_000L + Random.nextLong(6_000) else 45_000L + Random.nextLong(45_000)); walking = true }
    }
    // подарок не ждёт следующей прогулки
    LaunchedEffect(CatGift.due, walking) { if (CatGift.due && !walking) { delay(3_500); walking = true } }
    LaunchedEffect(CatWish.now) { if (CatWish.now) { CatWish.now = false; walking = true } }
    CatGift.mouse?.let { m -> androidx.compose.runtime.key(m) { GiftMouse(m, !walking, modifier.fillMaxWidth().height(140.dp)) } }
    if (walking) CatWalk(zen, modifier, first = trips == 0, lowest = lowest) { walking = false; trips++ }
}

@Composable
private fun CatWalk(zen: Boolean, modifier: Modifier, first: Boolean, lowest: () -> Float, onGone: () -> Unit) {
    val app = PumpkyApp.instance
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    val sheet = ImageBitmap.imageResource(R.drawable.cat)
    val gold = app.prefs.goldCat && app.game.goldCat
    val k = 0.44f * density // пиксель листа на экране
    val catW = CatSheet.W * k
    val hatOn = CatHat.on
    val hats = if (hatOn) ImageBitmap.imageResource(R.drawable.hat_side) to ImageBitmap.imageResource(R.drawable.hat_front) else null
    val prey = ImageBitmap.imageResource(R.drawable.mouse_hang)
    var carries by remember { mutableStateOf(false) } // мышка в зубах
    val poses = ImageBitmap.imageResource(R.drawable.cat_hunt)
    // иногда сама замечает светлячка в пути
    val whim = remember { if (!first && Random.nextInt(3) == 0) 0.28f + Random.nextFloat() * 0.3f else 9f }
    var left by remember { mutableStateOf(!first && Random.nextBoolean()) } // идёт справа налево
    var pose by remember { mutableIntStateOf(-1) } // кадр охоты, -1 — не охотится
    var high by remember { mutableFloatStateOf(0f) } // прыжок, px
    var wiggle by remember { mutableFloatStateOf(0f) }
    var floor by remember { mutableFloatStateOf(0f) } // где земля на экране
    var screen by remember { mutableFloatStateOf(0f) }
    var gone by remember { mutableFloatStateOf(0f) } // пройдено, px
    var frame by remember { mutableIntStateOf(0) }
    var time by remember { mutableFloatStateOf(0f) }
    var petAt by remember { mutableFloatStateOf(-10f) }
    var hint by remember { mutableStateOf(false) }
    var advice by remember { mutableStateOf<String?>(null) }
    /** Облачко над кошкой, а не сбоку: рядом лежит мышка. */
    var adviceHigh by remember { mutableStateOf(false) }
    var adviceTill by remember { mutableFloatStateOf(0f) }
    val acts = remember { ArrayDeque<Shot>() }

    LaunchedEffect(Unit) {
        if (Feats.blackCatDay(LocalDate.now())) app.game.achieve("black_cat")
        var brave = false // собирается шипеть
        // одна-две остановки в пути
        val stops = ArrayDeque(if (Random.nextBoolean()) listOf(0.30f + Random.nextFloat() * 0.35f) else listOf(0.24f + Random.nextFloat() * 0.14f, 0.56f + Random.nextFloat() * 0.18f))
        var last = 0L
        var held = 0f
        // охота: когда началась, когда побежала, прыгнула и села
        var h = -1f; var ran = -1f; var leapt = -1f; var sat = -1f
        var whimsy = whim
        var shown = -1f
        val teach = CatHint.asked || !CatGift.due && app.game.missesSecrets()
        CatHint.asked = false
        var taught = !teach
        // подсказка про пасхалку: не на каждой прогулке, не в фокусе и только если облачко не ляжет на тыквы
        carries = !teach && CatGift.due
        if (carries) { CatGift.due = false; whimsy = 99f; stops.clear() }
        val told = CatHint.tell && !carries; CatHint.tell = false
        if (!told && !teach && !app.prefs.focus) app.prefs.catHintIn -= 1
        var tell = told || !teach && !carries && !CatHint.moon && !app.prefs.focus && app.prefs.catHintIn <= 0
        // про луну говорит примерно на каждой пятой прогулке, если не занята подсказкой
        val asked = CatHint.moon && !carries; CatHint.moon = false
        var moonTalk = asked || !tell && !carries && !teach && !app.prefs.focus && app.prefs.moonPhase && !first && Random.nextInt(5) == 0
        try {
        while (screen == 0f || gone < screen + catW) withFrameNanos { n ->
            val dt = if (last == 0L) 0f else ((n - last) / 1e9f).coerceAtMost(0.1f)
            last = n
            time += dt
            val seen = screen > 0f && gone > catW * 0.9f && gone < screen - catW * 0.2f
            if (Meeting.near && !Meeting.noticed && seen && time - petAt > 3.2f) { Meeting.noticed = true; brave = true }
            val busy = Meeting.noticed || brave || time - petAt < 3.2f
            CatHunt.ready = seen && !busy && !carries && h < 0f && gone < screen - catW * 0.1f
            if (CatHunt.ready && !CatHunt.on && (CatHunt.asked || gone > whimsy * (screen + catW))) {
                whimsy = 99f; CatHunt.asked = false; CatHunt.on = true; CatHunt.ready = false; acts.clear(); held = 0f
                h = time; ran = -1f; leapt = -1f; sat = -1f
                // туда, где больше места для погони
                val x = if (left) screen - gone else gone - catW
                val toLeft = x + catW / 2 > screen / 2
                if (toLeft != left) { left = toLeft; gone = if (left) screen - x else x + catW }
            }
            if (!taught && CatHunt.ready && !CatHunt.on && gone > (screen + catW) * 0.5f) { taught = true; acts.clear(); shown = time; app.prefs.moonHint = true; Pranks.moonHint = true; app.sfx.purr() }
            if (shown >= 0f) {
                CatHunt.ready = false
                pose = HuntSheet.SIT; wiggle = 0f
                if (time - shown > MOON_HINT) { shown = -1f; pose = -1; Pranks.moonHint = false; stops.clear() }
                return@withFrameNanos
            }
            if (h >= 0f) {
                val s = time - h; val dir = if (left) -1f else 1f; val dp = density
                val x = if (left) screen - gone else gone - catW
                val nose = x + catW * (if (left) 0.06f else 0.94f)
                fun lead(ahead: Float, up: Float, pull: Float) { CatHunt.at = Offset((nose + dir * ahead * dp).coerceIn(10f * dp, screen - 10f * dp), floor - up * dp); CatHunt.pull = pull }
                when {
                    s < 0.7f -> { pose = -1; frame = 0; lead(70f, 96f, 3.2f) } // замерла, увидела
                    s < 2.1f -> { // крадётся короткими шажками
                        pose = HuntSheet.STALK; val p = (s - 0.7f) / 0.35f
                        gone += dt * 34f * dp * (if (p % 1f < 0.55f) 1.5f else 0.2f); wiggle = 0.8f * sin(p * 6.28f)
                        lead(62f, 62f + 8f * sin(time * 5f), 3.6f)
                    }
                    s < 2.95f -> { pose = HuntSheet.CROUCH; wiggle = 1.5f * sin(s * 24f) * smooth((s - 2.1f) / 0.3f); lead(56f, 48f + 9f * sin(time * 6f), 4f) }
                    leapt < 0f -> {
                        if (ran < 0f) ran = time
                        val r = time - ran; wiggle = 0f
                        pose = (r / 0.085f).toInt() % 4
                        gone += dt * 240f * dp * smooth(r / 0.25f + 0.3f)
                        lead(48f + 16f * sin(time * 7f), 58f + 24f * sin(time * 9f), 11f)
                        // бежит, пока впереди есть место
                        if (r > 0.65f && gone > screen - 105f * dp || r > 3f) leapt = time
                    }
                    time - leapt < 0.14f -> { pose = HuntSheet.CROUCH; lead(34f, 92f, 9f) }
                    time - leapt < 0.86f -> {
                        pose = HuntSheet.LEAP; val u = (time - leapt - 0.14f) / 0.72f
                        high = 62f * dp * 4f * u * (1f - u); gone += dt * 62f * dp; wiggle = 16f * smooth((u - 0.55f) / 0.45f)
                        lead(if (u < 0.35f) 6f else 2f, if (u < 0.35f) 128f else 205f, 9f) // выскользнул из-под лап
                    }
                    sat < 0f -> { pose = 2; high = 0f; wiggle = 0f; if (time - leapt > 1.0f) { sat = time; app.sfx.paws() }; lead(4f, 215f, 5f) }
                    time - sat < 3.2f -> {
                        pose = HuntSheet.SIT; val u = time - sat
                        CatHunt.at = Offset((nose + dir * (12f + 34f * sin(u * 2.6f)) * dp).coerceIn(10f * dp, screen - 10f * dp), floor - (215f + 24f * u + 22f * cos(u * 2.6f)) * dp); CatHunt.pull = 5f
                    }
                    else -> { pose = -1; h = -1f; CatHunt.on = false; acts += CatActs.missed(); stops.clear() }
                }
                return@withFrameNanos
            }
            // донесла до середины, положила и ждёт похвалы
            if (carries && !busy && acts.isEmpty() && screen > 0f && gone > (screen + catW) * 0.5f) {
                carries = false
                val x = if (left) screen - gone else gone - catW
                CatGift.mouse = CatGift.Mouse(if (left) x + 14f * k else x + catW - 14f * k, left)
                val text = CatGift.words(); val secs = Jokes.seconds(text) + 2f
                if (zen || lowest() < floor - 170f * density) { advice = text; adviceHigh = true; adviceTill = time + secs + 0.7f } else app.game.say(text)
                acts += CatActs.tell(secs); stops.clear(); held = 0f; app.sfx.purr()
            }
            if (tell && !busy && acts.isEmpty() && screen > 0f && gone > catW * 1.03f) {
                tell = false
                val look = Pranks.test?.look ?: app.game.state.look
                val seen = app.prefs.catHints.split(',').filter { it.isNotEmpty() }
                val h = if (told || zen || lowest() < floor - 80f * density) Hints.pick(app.game.world.stats, look, seen) else null
                if (h != null) {
                    val text = tr("Мяу! ", "Meow! ") + Hints.place(h, look).let { it + (if (h.riddle) owlHint(h.key) else Hints.easy(h.key)).let { s -> if (it.isEmpty()) s.replaceFirstChar(Char::uppercase) else s.replaceFirstChar(Char::lowercase) } }
                    advice = text; adviceHigh = false; val secs = Jokes.seconds(text) + 2f; adviceTill = time + secs + 0.7f
                    app.prefs.catHints = (seen - h.key + h.key).joinToString(","); app.prefs.catHintIn = 3 + Random.nextInt(3)
                    acts += CatActs.tell(secs); stops.clear(); held = 0f; app.sfx.purr()
                }
            }
            if (moonTalk && !busy && acts.isEmpty() && screen > 0f && gone > catW * 1.03f) {
                moonTalk = false
                if (asked || zen || lowest() < floor - 80f * density) {
                    val text = Moon.now().meow(Random.nextInt(3))
                    advice = text; adviceHigh = false; val secs = Jokes.seconds(text) + 2f; adviceTill = time + secs + 0.7f
                    acts += CatActs.tell(secs); stops.clear(); held = 0f; app.sfx.purr()
                }
            }
            if (acts.isNotEmpty()) {
                held += dt
                while (acts.isNotEmpty() && held >= acts.first().second) { held -= acts.first().second; acts.removeFirst() }
                frame = acts.firstOrNull()?.first ?: 0
                if (frame == CatSheet.HISS_PEAK && !Meeting.scared && Meeting.noticed) { Meeting.scared = true; app.sfx.hiss(); app.game.achieve("cat_ghost") }
                return@withFrameNanos
            }
            held = 0f
            val lap = CatSheet.STRIDE * k
            val was = (gone / lap).toInt()
            gone += dt * lap / 1.25f
            if (brave && (gone / lap).toInt() != was) { brave = false; gone = (gone / lap).toInt() * lap; acts += CatActs.hiss() }
            // останавливается только на целом шаге, чтобы лапы не прыгали
            else if (screen > 0f && stops.isNotEmpty() && gone > stops.first() * (screen + catW) && (gone / lap).toInt() != was) {
                stops.removeFirst(); gone = (gone / lap).toInt() * lap; acts += CatActs.pause()
            }
            frame = acts.firstOrNull()?.first ?: ((gone / lap % 1f) * CatSheet.STEPS).toInt() % CatSheet.STEPS
        }
        } finally { CatHunt.on = false; CatHunt.ready = false; Pranks.moonHint = false }
        onGone()
    }

    BoxWithConstraints(modifier.fillMaxWidth().height(140.dp).onGloballyPositioned { floor = it.boundsInRoot().bottom - (CatSheet.H - CatSheet.GROUND) * k }) {
        screen = constraints.maxWidth.toFloat()
        val x = if (left) screen - gone else gone - catW
        val petted = time - petAt < 3.2f
        Box(
            Modifier.align(Alignment.BottomStart).offset { IntOffset(x.toInt(), 0) }.size((catW / density).dp, (CatSheet.H * k / density).dp)
                .clickable(remember { MutableInteractionSource() }, null, enabled = !petted && !carries && !Meeting.noticed && pose < 0) {
                    hint = CatMood.pet()
                    petAt = time
                    val standing = acts.isNotEmpty()
                    advice = null
                    acts.clear(); acts += CatActs.purr(if (hint) 4 else 2, standing)
                    app.sfx.purr()
                    app.game.bump("pet")
                }
        ) {
            Canvas(Modifier.size((catW / density).dp, (CatSheet.H * k / density).dp)) {
                val ground = CatSheet.GROUND * k
                // тень под лапами
                scale(1f, 0.09f, Offset(size.width * 0.52f, ground)) {
                    drawCircle(Brush.radialGradient(listOf(Color(0x99000005), Color(0x4D000005), Color.Transparent), Offset(size.width * 0.52f, ground), size.width * 0.36f), size.width * 0.36f, Offset(size.width * 0.52f, ground))
                }
                scale(if (left) -1f else 1f, 1f, Offset(size.width / 2, 0f)) {
                    if (pose >= 0) {
                        val w = HuntSheet.W * k; val tall = HuntSheet.H * k; val x = (size.width - w) / 2; val y = ground - HuntSheet.GROUND * k - high
                        rotate(wiggle, Offset(size.width / 2, ground - high - 30f * k)) {
                            drawImage(poses, IntOffset(pose % 4 * HuntSheet.W, pose / 4 * HuntSheet.H), IntSize(HuntSheet.W, HuntSheet.H), IntOffset(x.toInt(), y.toInt()), IntSize(w.toInt(), tall.toInt()), colorFilter = if (gold) GOLD_FUR else null, filterQuality = FilterQuality.Medium)
                            hats?.let { (a, b) -> CatHat.run { hat(a, b, pose, true, k, Offset(x, y)) } }
                        }
                        return@scale
                    }
                    val at = IntOffset(frame % CatSheet.COLS * CatSheet.W, frame / CatSheet.COLS * CatSheet.H)
                    // мышку рисуем первой: морда закрывает загривок, и видно, что она в зубах
                    if (carries) carried(prey, Offset(289f * k, 103f * k), k, time)
                    drawImage(
                        sheet, at, IntSize(CatSheet.W, CatSheet.H),
                        IntOffset.Zero, IntSize(size.width.toInt(), size.height.toInt()), colorFilter = if (gold) GOLD_FUR else null, filterQuality = FilterQuality.Medium,
                    )
                    hats?.let { (a, b) -> CatHat.run { hat(a, b, frame, false, k, Offset.Zero) } }
                }
            }
            if (petted && !hint) repeat(3) { i ->
                val u = (time - petAt - 0.5f - i * 0.25f) / 1.7f
                if (u in 0f..1f) Text("❤", Modifier.offset(((if (left) 18 else 84) + i * 9).dp, (-4 - 36 * u).dp), color = Color(0xFFFB7185).copy(alpha = if (u < 0.2f) u * 5 else 1f - (u - 0.2f) / 0.8f), fontSize = 15.sp)
            }
        }
        if (Pranks.moonHint) Text(
            if (zen) tr("Мяу! Потрогай луну. Лучше три раза", "Meow! Touch the moon. Three times is best") else tr("Мяу! Спрячь тыквы ёлочкой и потрогай луну", "Meow! Hide the pumpkins and touch the moon"), color = Pal.Gold, style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp).clip(RoundedCornerShape(50)).background(Color(0xF00A0E18)).border(1.dp, Color(0x8CFFB142), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 8.dp),
        )
        // облачко сбоку от кошки, на её же высоте; нажатия сквозь него проходят
        advice?.takeIf { time < adviceTill && !Meeting.noticed && !petted }?.let {
            val edge = ((if (left) screen - x else x + catW) / density).dp
            // справа внизу в «просто лес» стоит круглая кнопка возврата карточек
            if (adviceHigh) Box(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = (CatSheet.H * k / density).dp + 10.dp), contentAlignment = Alignment.BottomCenter) { Cloud(it) }
            else Box(Modifier.fillMaxSize().padding(start = if (left) 10.dp else edge, end = if (left) edge else if (zen) 76.dp else 10.dp, bottom = 14.dp), contentAlignment = if (left) Alignment.BottomEnd else Alignment.BottomStart) {
                Text(
                    it, color = Pal.Gold, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xF00A0E18)).border(1.dp, Color(0x8CFFB142), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        if (hint && time - petAt < 4.5f) {
            val shape = RoundedCornerShape(50)
            Text(
                tr("Поддержи автора 🧡", "Support the author 🧡"), color = Color(0xFFFDBA74), style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 92.dp).clip(shape).background(Color(0xE0140C06))
                    .border(1.dp, Color(0xB3FB923C), shape).clickable { PumpkyApp.open(ctx, PumpkyApp.SUPPORT_URL) }.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}
