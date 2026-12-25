package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.tr
import java.time.LocalDate
import kotlin.math.sin

/** За пять дел в день кошка приносит мышку. Мышка только притворяется. */
object CatGift {
    const val POPS = 5
    var due by mutableStateOf(false)
    /** Мышка на земле: где лежит, в пикселях экрана от левого края, и в какую сторону шла кошка. */
    var mouse by mutableStateOf<Mouse?>(null)
    class Mouse(val x: Float, val left: Boolean)

    fun words(): String = tr("Мяу! ", "Meow! ") + LINES.random().let { tr(it.first, it.second) }
    private val LINES = listOf(
        "Пять дел за день! Это тебе" to "Five tasks in a day! This is for you",
        "Ты сегодня молодец. Держи, самая свежая" to "You did great today. Here, the freshest one",
        "Подарок за пять дел. Лент не было" to "A gift for five tasks. I had no ribbons",
        "Всё дела да дела... Вот, поешь" to "Working so hard... Here, eat something",
        "Премия! Выдаётся мышами" to "Your bonus! Paid in mice",
        "Горжусь тобой. И немного собой" to "I'm proud of you. And a bit of myself",
    )
    val BYE = listOf(
        "Я притворялась! Пока!" to "I was pretending! Bye!",
        "Меня тут не было!" to "I was never here!",
        "Каждый раз верит!" to "She falls for it every time!",
        "Оскар мне, пожалуйста!" to "My Oscar, please!",
        "Ой, щекотно! Побежала!" to "Hey, that tickles! Gotta run!",
    )
}

/** Новогодний колпак на кошке: с 31 декабря по 7 января. */
object CatHat {
    /** Примерка из проверки приколов. */
    var forced by mutableStateOf(false)
    val on: Boolean get() = forced || LocalDate.now().let { it.monthValue == 12 && it.dayOfMonth == 31 || it.monthValue == 1 && it.dayOfMonth <= 7 }

    /** На каждый кадр кошки: середина нижнего края колпака, наклон, 1 — анфас. Меряет hat.py. */
    private val WALK = intArrayOf(
        264,84,14,0, 264,84,14,0, 264,84,14,0, 264,85,14,0, 264,86,14,0, 264,86,14,0, 264,87,14,0, 264,87,14,0, 264,86,14,0, 264,85,14,0, 264,84,14,0, 264,84,14,0,
        264,84,14,0, 264,85,14,0, 264,86,14,0, 264,86,14,0, 264,87,14,0, 264,87,14,0, 264,86,14,0, 264,85,14,0, 264,84,14,0, 264,85,14,0, 264,85,14,0, 264,85,14,0,
        249,82,14,0, 240,87,0,1, 232,75,0,1, 219,71,0,1, 219,71,0,1, 219,71,0,1, 219,71,0,1, 219,71,0,1, 219,70,0,1, 220,71,0,1, 219,71,0,1, 216,67,0,1, 216,63,0,1, 217,57,0,1,
        213,48,-2,0, 213,48,-2,0, 213,47,-2,0, 213,47,-2,0, 213,47,-2,0, 213,48,-2,0, 213,49,-2,0, 213,50,-2,0, 213,49,-2,0,
        264,88,14,0, 271,92,14,0, 274,95,14,0, 268,95,16,0, 262,100,16,0, 256,103,14,0, 262,103,16,0, 260,103,14,0,
    )
    private val HUNT = intArrayOf(269,124,14,0, 254,131,14,0, 256,140,20,0, 251,124,16,0, 263,191,14,0, 253,161,16,0, 206,36,-6,0, 190,64,0,0)

    /** [k] — пиксель листа на экране, [o] — верхний левый угол кадра. */
    fun DrawScope.hat(side: ImageBitmap, front: ImageBitmap, frame: Int, hunting: Boolean, k: Float, o: Offset) {
        val t = if (hunting) HUNT else WALK
        val i = frame * 4
        if (i + 3 >= t.size) return
        val face = t[i + 3] == 1
        val img = if (face) front else side
        val w = (if (face) 56f else if (frame in 38..46 && !hunting) 62f else 66f) * k; val h = w * img.height / img.width
        val c = Offset(o.x + t[i] * k, o.y + t[i + 1] * k)
        rotate(t[i + 2].toFloat(), c) { drawImage(img, dstOffset = IntOffset((c.x - w / 2).toInt(), (c.y - h).toInt()), dstSize = IntSize(w.toInt(), h.toInt()), filterQuality = FilterQuality.Medium) }
    }
}

/** Мышка спит на земле. Нажал — удирает. Не трогать — дождётся, пока кошка уйдёт, и тоже удерёт. [alone] — кошка уже ушла. */
@Composable
fun GiftMouse(m: CatGift.Mouse, alone: Boolean, modifier: Modifier) {
    val app = PumpkyApp.instance
    val d = LocalDensity.current.density
    val res = androidx.compose.ui.platform.LocalContext.current.resources
    val nap = remember { BitmapFactory.decodeResource(res, R.drawable.mouse_nap).asImageBitmap() }
    val run = remember { BitmapFactory.decodeResource(res, R.drawable.mouse_run).asImageBitmap() }
    var time by remember { mutableFloatStateOf(0f) }
    var wokeAt by remember { mutableFloatStateOf(-1f) }
    var bye by remember { mutableStateOf<String?>(null) }
    fun wake(tapped: Boolean) {
        if (wokeAt >= 0f) return
        wokeAt = time
        if (tapped) { app.sfx.squeak(); app.game.achieve("mouse"); bye = CatGift.BYE.random().let { tr(it.first, it.second) } }
    }
    LaunchedEffect(alone) { if (alone) { kotlinx.coroutines.delay(5_000); wake(false) } }
    LaunchedEffect(Unit) { var from = 0L; while (true) withFrameNanos { n -> if (from == 0L) from = n; time = (n - from) / 1e9f } }
    BoxWithConstraints(modifier) {
        val wide = constraints.maxWidth.toFloat()
        val box = 92f * d
        // бежит туда, где до края дальше: так её дольше видно
        val right = m.x < wide / 2
        val s = if (wokeAt >= 0f) time - wokeAt else -1f
        val gone = if (s > 0.45f) (s - 0.45f).let { 150f * it + 60f * it * it } * d else 0f
        val x = m.x + (if (right) gone else -gone)
        LaunchedEffect(s > 0f && (x < -box || x > wide + box)) { if (s > 0f && (x < -box || x > wide + box)) CatGift.mouse = null }
        Canvas(
            Modifier.offset { IntOffset((x - box / 2).toInt(), (constraints.maxHeight - 74f * d).toInt()) }.size(92.dp, 76.dp)
                .clickable(remember { MutableInteractionSource() }, null, enabled = s < 0f) { wake(true) }.semantics { contentDescription = tr("Мышка", "Mouse") },
        ) {
            val fall = smooth(time / 0.28f)
            val ground = size.height - 2f * d
            scale(1f, 0.16f, Offset(center.x, ground)) { drawCircle(Brush.radialGradient(listOf(Color(0x80000005), Color.Transparent), Offset(center.x, ground), 30f * d), 30f * d, Offset(center.x, ground)) }
            if (s < 0.45f) {
                val w = 50f * d; val h = w * nap.height / nap.width
                // падает из пасти, потом ровно сопит. Разбудили — подскочила
                val hop = if (s > 0f) 16f * d * sin(s / 0.45f * Math.PI.toFloat()) else 0f
                val breath = 1f + 0.035f * sin(time * 2.4f)
                scale(if (m.left) 1f else -1f, breath, Offset(center.x, ground)) {
                    drawImage(nap, dstOffset = IntOffset((center.x - w / 2).toInt(), (ground - h - hop - 34f * d * (1f - fall)).toInt()), dstSize = IntSize(w.toInt(), h.toInt()), filterQuality = FilterQuality.Medium)
                }
            } else {
                val w = 62f * d; val h = w * run.height / run.width
                val p = (s - 0.45f) * 17f
                val up = 5f * d * kotlin.math.abs(sin(p))
                scale(if (right) 1f else -1f, 1f, Offset(center.x, ground)) {
                    rotate(-7f * sin(p * 2f), Offset(center.x, ground - h / 2)) {
                        drawImage(run, dstOffset = IntOffset((center.x - w / 2).toInt(), (ground - h - up).toInt()), dstSize = IntSize(w.toInt(), h.toInt()), filterQuality = FilterQuality.Medium)
                    }
                }
            }
        }
        bye?.takeIf { s in 0f..2.8f }?.let { text ->
            Box(Modifier.fillMaxSize(), contentAlignment = if (m.x < wide / 2) androidx.compose.ui.Alignment.TopStart else androidx.compose.ui.Alignment.TopEnd) { Cloud(text) }
        }
    }
}

/** Мышка в зубах идущей кошки. [mouth] — пасть на экране. */
fun DrawScope.carried(img: ImageBitmap, mouth: Offset, k: Float, t: Float) {
    val w = 40f * k; val h = w * img.height / img.width
    rotate(5f * sin(t * 5f), mouth) {
        // держит за загривок
        drawImage(img, dstOffset = IntOffset((mouth.x - w * 0.24f).toInt(), (mouth.y - h * 0.27f).toInt()), dstSize = IntSize(w.toInt(), h.toInt()), filterQuality = FilterQuality.Medium)
    }
}

// ---------- Забытая тыква ----------

private val webs = HashMap<Int, ImageBitmap>()
private fun web(res: Resources, id: Int) = webs.getOrPut(id) { BitmapFactory.decodeResource(res, id).asImageBitmap() }

/** Паутина на тыкве. [a] — насколько заросла, [ground] — земля под ней, [k] — пиксель картинки скина на экране. */
fun DrawScope.cobweb(res: Resources, a: Float, ground: Offset, k: Float, t: Float, seed: Int) {
    val drape = web(res, R.drawable.web_drape); val corner = web(res, R.drawable.web_corner)
    val on = smooth(a / 0.5f)
    val w = 246f * k; val h = w * drape.height / drape.width
    // сползает вместе с пылью, когда за дело наконец взялись
    val slip = (1f - on) * 26f * k
    rotate(1.2f * sin(t * 0.9f + seed), ground) {
        drawImage(drape, dstOffset = IntOffset((ground.x - w / 2).toInt(), (ground.y - 196f * k + slip).toInt()), dstSize = IntSize(w.toInt(), h.toInt()), alpha = 0.88f * on, filterQuality = FilterQuality.Medium)
    }
    val c = size.minDimension * 0.52f
    scale(-1f, 1f, Offset(size.width / 2, 0f)) {
        drawImage(corner, dstOffset = IntOffset((-5f * density).toInt(), (-5f * density).toInt()), dstSize = IntSize(c.toInt(), (c * corner.height / corner.width).toInt()), alpha = 0.8f * on, filterQuality = FilterQuality.Medium)
    }
    val old = smooth((a - 0.72f) / 0.2f)
    if (old > 0.01f) {
        // совсем заброшенная: поселился паучок, ездит вверх-вниз
        val sp = web(res, R.drawable.spiderling); val sw = 24f * density
        val y = size.height * (0.30f + 0.13f * sin(t * 0.55f + seed)); val x = size.width * 0.80f
        drawLine(Color(0xB3CFC7BE).copy(alpha = 0.7f * old), Offset(x, 0f), Offset(x, y), 0.8f * density)
        rotate(5f * sin(t * 1.3f + seed), Offset(x, 0f)) { drawImage(sp, IntOffset(0, 48), IntSize(sp.width, sp.height - 48), IntOffset((x - sw / 2).toInt(), y.toInt()), IntSize(sw.toInt(), (sw * (sp.height - 48) / sp.width).toInt()), alpha = old, filterQuality = FilterQuality.Medium) }
    }
}
