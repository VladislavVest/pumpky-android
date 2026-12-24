package com.vladislavvest.pumpky.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.Feats
import com.vladislavvest.pumpky.tr
import kotlinx.coroutines.delay
import java.time.LocalDate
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

/** Просьбы коту со стороны: позвали по имени или светлячок поманил. */
object CatWish {
    var now by mutableStateOf(false)
    var hunt = false
}

/** Чёрный кот становится золотым: тени тёплые, блики яркие. */
private val GOLD_FUR = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    0.75f, 1.35f, 0.20f, 0f, 104f,
    0.55f, 1.15f, 0.15f, 0f, 58f,
    0.10f, 0.35f, 0.30f, 0f, 6f,
    0f, 0f, 0f, 1f, 0f,
)))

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

    /** Догонял светлячка, а тот улетел вверх: остановился, посмотрел, облизнулся. */
    fun missed(): List<Shot> = turn + look(1.1f) + blink + look(0.5f) + blink + CatSheet.LICK.shots(0.09f) + back

    /** Погладили: сел, зажмурился, мурлычет. */
    fun purr(loops: Int, standing: Boolean): List<Shot> = (if (standing) emptyList() else turn.map { it.first to 0.035f }) + CatSheet.SIT.each(0.05f) +
        List(loops) { CatSheet.PURR.each(0.17f) }.flatten() + CatSheet.SIT.reversed().each(0.055f) + look(0.3f) + back
}

/** Котик гуляет по низу экрана: идёт, останавливается, облизывается. Погладь — сядет и замурлычет. */
@Composable
fun GardenCat(modifier: Modifier = Modifier, startNow: Boolean = false) {
    var walking by remember { mutableStateOf(startNow) }
    var trips by remember { mutableIntStateOf(0) }
    LaunchedEffect(trips) {
        if (!walking) { delay(if (trips == 0) 6_000L + Random.nextLong(6_000) else 45_000L + Random.nextLong(45_000)); walking = true }
    }
    LaunchedEffect(CatWish.now) { if (CatWish.now) { CatWish.now = false; walking = true } }
    if (walking) CatWalk(modifier, first = trips == 0) { walking = false; trips++ }
}

@Composable
private fun CatWalk(modifier: Modifier, first: Boolean, onGone: () -> Unit) {
    val app = PumpkyApp.instance
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    val sheet = ImageBitmap.imageResource(R.drawable.cat)
    val gold = app.prefs.goldCat && app.game.goldCat
    val k = 0.44f * density // пиксель листа на экране
    val catW = CatSheet.W * k
    val hunt = remember { (CatWish.hunt || !first && Random.nextInt(6) == 0).also { CatWish.hunt = false } } // бежит за светлячком
    var lost by remember { mutableFloatStateOf(-1f) } // когда светлячок ускользнул
    val left = remember { !first && Random.nextBoolean() } // идёт справа налево
    var screen by remember { mutableFloatStateOf(0f) }
    var gone by remember { mutableFloatStateOf(0f) } // пройдено, px
    var frame by remember { mutableIntStateOf(0) }
    var time by remember { mutableFloatStateOf(0f) }
    var petAt by remember { mutableFloatStateOf(-10f) }
    var hint by remember { mutableStateOf(false) }
    val acts = remember { ArrayDeque<Shot>() }

    LaunchedEffect(Unit) {
        if (Feats.blackCatDay(LocalDate.now())) app.game.achieve("black_cat")
        var brave = false // собирается шипеть
        // одна-две остановки в пути
        val stops = ArrayDeque(if (Random.nextBoolean()) listOf(0.30f + Random.nextFloat() * 0.35f) else listOf(0.24f + Random.nextFloat() * 0.14f, 0.56f + Random.nextFloat() * 0.18f)).also { if (hunt) it.clear() }
        var last = 0L
        var held = 0f
        while (screen == 0f || gone < screen + catW) withFrameNanos { n ->
            val dt = if (last == 0L) 0f else ((n - last) / 1e9f).coerceAtMost(0.1f)
            last = n
            time += dt
            val seen = screen > 0f && gone > catW * 0.9f && gone < screen - catW * 0.2f
            if (Meeting.near && !Meeting.noticed && seen && time - petAt > 3.2f) { Meeting.noticed = true; brave = true }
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
            // за светлячком почти бежит
            gone += dt * lap / (if (hunt && lost < 0f) 0.62f else 1.25f)
            if (hunt && lost < 0f && screen > 0f && gone > 0.62f * (screen + catW) && (gone / lap).toInt() != was) { lost = time; gone = (gone / lap).toInt() * lap; acts += CatActs.missed() }
            if (brave && (gone / lap).toInt() != was) { brave = false; gone = (gone / lap).toInt() * lap; acts += CatActs.hiss() }
            // останавливается только на целом шаге, чтобы лапы не прыгали
            else if (screen > 0f && stops.isNotEmpty() && gone > stops.first() * (screen + catW) && (gone / lap).toInt() != was) {
                stops.removeFirst(); gone = (gone / lap).toInt() * lap; acts += CatActs.pause()
            }
            frame = acts.firstOrNull()?.first ?: ((gone / lap % 1f) * CatSheet.STEPS).toInt() % CatSheet.STEPS
        }
        onGone()
    }

    BoxWithConstraints(modifier.fillMaxWidth().height(140.dp)) {
        screen = constraints.maxWidth.toFloat()
        val x = if (left) screen - gone else gone - catW
        val petted = time - petAt < 3.2f
        Box(
            Modifier.align(Alignment.BottomStart).offset { IntOffset(x.toInt(), 0) }.size((catW / density).dp, (CatSheet.H * k / density).dp)
                .clickable(remember { MutableInteractionSource() }, null, enabled = !petted && !Meeting.noticed) {
                    hint = CatMood.pet()
                    petAt = time
                    val standing = acts.isNotEmpty()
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
                    val at = IntOffset(frame % CatSheet.COLS * CatSheet.W, frame / CatSheet.COLS * CatSheet.H)
                    drawImage(
                        sheet, at, IntSize(CatSheet.W, CatSheet.H),
                        IntOffset.Zero, IntSize(size.width.toInt(), size.height.toInt()), colorFilter = if (gold) GOLD_FUR else null, filterQuality = FilterQuality.Medium,
                    )
                }
            }
            if (petted && !hint) repeat(3) { i ->
                val u = (time - petAt - 0.5f - i * 0.25f) / 1.7f
                if (u in 0f..1f) Text("❤", Modifier.offset(((if (left) 18 else 84) + i * 9).dp, (-4 - 36 * u).dp), color = Color(0xFFFB7185).copy(alpha = if (u < 0.2f) u * 5 else 1f - (u - 0.2f) / 0.8f), fontSize = 15.sp)
            }
        }
        if (hunt && (lost < 0f || time - lost < 2.6f)) Canvas(Modifier.matchParentSize()) {
            // светлячок держится у самого носа, а потом взмывает вверх
            val up = if (lost < 0f) 0f else smooth((time - lost) / 2.6f)
            val nose = x + catW * (if (left) 0.06f else 0.94f)
            val c = Offset(nose + (if (left) -1 else 1) * (26f + 12f * sin(time * 3.1f) - 40f * up) * density, size.height - (74f + 13f * sin(time * 4.7f) + 210f * up) * density)
            val a = (1f - smooth((up - 0.7f) / 0.3f)) * (0.8f + 0.2f * sin(time * 9f))
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC452).copy(alpha = 0.55f * a), Color(0xFFFFB142).copy(alpha = 0.14f * a), Color.Transparent), c, 17f * density), 17f * density, c)
            drawCircle(Color(0xFFFFFBEB).copy(alpha = a), 3f * density, c)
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
