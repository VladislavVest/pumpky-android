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
import androidx.compose.material3.Text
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

/** Кадры кота в одном листе (cat.webp), по 7 в ряд. */
private object CatSheet {
    const val W = 274; const val H = 185; const val COLS = 7
    /** Где под лапами земля. */
    const val GROUND = 171
    const val STEPS = 16
    /** Сколько пикселей листа кот проходит за один круг шагов: иначе лапы скользят. */
    const val STRIDE = 62.5f
    val TURN = 16..20
    val LICK = 21..32
    val SIT = 33..38
    val PURR = 39..46
    const val BLINK_HALF = 47; const val BLINK = 48
    const val LOOK = 20
}

/** Кадры с этого номера лежат в отдельном листе (cat_hiss.webp): кот шипит. */
private const val HISS = 100
private const val HISS_PEAK = HISS + 2

/** Чёрный кот становится золотым: тени тёплые, блики яркие. */
private val GOLD = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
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
    private fun look(sec: Float) = listOf<Shot>(CatSheet.LOOK to sec)
    private val blink = listOf<Shot>(CatSheet.BLINK_HALF to 0.05f, CatSheet.BLINK to 0.10f, CatSheet.BLINK_HALF to 0.06f)
    private val turn = CatSheet.TURN.each(0.075f)
    private val back = CatSheet.TURN.reversed().each(0.075f)

    /** Остановился, посмотрел на тебя, облизнулся (иногда дважды), пошёл дальше. */
    fun pause(): List<Shot> = turn + look(0.5f + Random.nextFloat() * 0.8f) + (if (Random.nextBoolean()) blink + look(0.4f) else emptyList()) +
        CatSheet.LICK.each(0.075f) + (if (Random.nextInt(3) == 0) look(0.25f) + CatSheet.LICK.each(0.07f) else emptyList()) +
        look(0.4f) + blink + look(0.3f + Random.nextFloat() * 0.5f) + back

    /** Увидел призрака: повернулся, выгнул спину, шерсть дыбом, шипит, пока тот не удерёт. */
    fun hiss(): List<Shot> = turn.map { it.first to 0.05f } + listOf(HISS to 0.07f, HISS + 1 to 0.07f, HISS_PEAK to 0.10f) +
        List(9) { listOf(HISS + 3 to 0.055f, HISS + 4 to 0.055f) }.flatten() + listOf(HISS_PEAK to 0.5f, HISS + 1 to 0.12f, HISS to 0.12f) +
        look(0.6f) + blink + CatSheet.LICK.each(0.075f) + back

    /** Погладили: сел, зажмурился, мурлычет. */
    fun purr(loops: Int, standing: Boolean): List<Shot> = (if (standing) emptyList() else turn.map { it.first to 0.045f }) + CatSheet.SIT.each(0.07f) +
        List(loops) { CatSheet.PURR.each(0.11f) }.flatten() + CatSheet.SIT.reversed().each(0.075f) + look(0.3f) + back
}

/** Котик гуляет по низу экрана: идёт, останавливается, облизывается. Погладь — сядет и замурлычет. */
@Composable
fun GardenCat(modifier: Modifier = Modifier, startNow: Boolean = false) {
    var walking by remember { mutableStateOf(startNow) }
    var trips by remember { mutableIntStateOf(0) }
    LaunchedEffect(trips) {
        if (!walking) { delay(if (trips == 0) 6_000L + Random.nextLong(6_000) else 45_000L + Random.nextLong(45_000)); walking = true }
    }
    if (walking) CatWalk(modifier, first = trips == 0) { walking = false; trips++ }
}

@Composable
private fun CatWalk(modifier: Modifier, first: Boolean, onGone: () -> Unit) {
    val app = PumpkyApp.instance
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    val sheet = ImageBitmap.imageResource(R.drawable.cat)
    val hissing = ImageBitmap.imageResource(R.drawable.cat_hiss)
    val gold = app.prefs.goldCat && app.game.goldCat
    val k = 0.46f * density // пиксель листа на экране
    val catW = CatSheet.W * k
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
        val stops = ArrayDeque(if (Random.nextBoolean()) listOf(0.30f + Random.nextFloat() * 0.35f) else listOf(0.24f + Random.nextFloat() * 0.14f, 0.56f + Random.nextFloat() * 0.18f))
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
                if (frame == HISS_PEAK && !Meeting.scared && Meeting.noticed) { Meeting.scared = true; app.sfx.hiss(); app.game.achieve("cat_ghost") }
                return@withFrameNanos
            }
            held = 0f
            val lap = CatSheet.STRIDE * k
            val was = (gone / lap).toInt()
            gone += dt * lap / 1.05f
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
                    val at = if (frame >= HISS) IntOffset((frame - HISS) * CatSheet.W, 0) else IntOffset(frame % CatSheet.COLS * CatSheet.W, frame / CatSheet.COLS * CatSheet.H)
                    drawImage(
                        if (frame >= HISS) hissing else sheet, at, IntSize(CatSheet.W, CatSheet.H),
                        IntOffset.Zero, IntSize(size.width.toInt(), size.height.toInt()), colorFilter = if (gold) GOLD else null, filterQuality = FilterQuality.Medium,
                    )
                }
            }
            if (petted && !hint) repeat(3) { i ->
                val u = (time - petAt - 0.5f - i * 0.25f) / 1.7f
                if (u in 0f..1f) Text("❤", Modifier.offset(((if (left) 18 else 84) + i * 9).dp, (-4 - 36 * u).dp), color = Color(0xFFFB7185).copy(alpha = if (u < 0.2f) u * 5 else 1f - (u - 0.2f) / 0.8f), fontSize = 15.sp)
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
