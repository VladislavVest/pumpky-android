package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.HUT_SCENE
import com.vladislavvest.pumpky.data.MILL_SCENE
import com.vladislavvest.pumpky.data.RAVENS_SCENE
import com.vladislavvest.pumpky.data.STAIRS_SCENE
import com.vladislavvest.pumpky.sound.Sfx
import kotlin.math.max
import kotlin.math.min

/** Как картинка [w]×[h] лежит на экране: заполняет его целиком, лишнее срезано. [bias] 0..1: 0 — виден левый край, 1 — правый. */
class Fit(size: Size, w: Float, h: Float, bias: Float = 0.5f) {
    val k = max(size.width / w, size.height / h)
    val width = w * k
    val height = h * k
    val left = (size.width - w * k) * bias
    val top = (size.height - h * k) / 2
    fun toScreen(x: Float, y: Float) = Offset(left + x * k, top + y * k)
    fun toImage(p: Offset) = Offset((p.x - left) / k, (p.y - top) / k)
}

fun smooth(x: Float): Float { val u = x.coerceIn(0f, 1f); return u * u * (3 - 2 * u) }

/** Что сцена может попросить у приложения: звук, достижение, сделать что-то чуть позже. */
interface Stage {
    val sfx: Sfx
    fun achieve(key: String)
    fun after(ms: Long, f: () -> Unit)
}

/** Нажатие: мимо, попали в сюрприз или в небо, откуда бьёт молния. */
enum class Hit { NONE, DONE, STORM }

/**
 * Живая сцена поляны: картинка, на которой двигаются отдельные части. Все точки внутри сцены в пикселях картинки,
 * [fit] переводит их на экран любой формы.
 */
abstract class Living(protected val res: Resources, picture: Int, sky: Int, private val bias: Float) {
    protected val base: Bitmap = bitmap(picture)
    val image: ImageBitmap = base.asImageBitmap()
    /** Где на картинке видно небо: молния бьёт только там, за деревьями и постройками. */
    val sky: ImageBitmap = bitmap(sky).asImageBitmap()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    /** Луна: место, радиус, свет ближний и дальний. */
    open val moon: Offset? = null
    open val moonR = 0f
    open val moonLight = Color(0xFFFFF6CC) to Color(0xFFF8D47A)

    fun fit(size: Size) = Fit(size, base.width.toFloat(), base.height.toFloat(), bias)

    /** [minR] — палец: ближе этого к цели, в пикселях картинки, тоже считается попаданием. */
    abstract fun tap(p: Offset, minR: Float, t: Float, stage: Stage): Hit
    abstract fun DrawScope.draw(f: Fit, t: Float, dt: Float)
    /** То, что летит перед карточками. */
    open fun DrawScope.front(f: Fit, t: Float, stage: Stage) {}

    /** Бывает ли в сцене кто-то, кого ловят на лету, даже над карточками. [flyer] — где он на экране, null — сейчас не летит. */
    open val hasFlyer = false
    open val flyer: Offset? = null
    open fun catchFlyer(t: Float, stage: Stage) {}

    protected fun bitmap(id: Int): Bitmap = BitmapFactory.decodeResource(res, id)

    /** Кусок картинки на гибкой сетке, верхний левый угол в ([x], [y]). */
    protected class Sheet(val bmp: Bitmap, x: Float, y: Float, val cols: Int, val rows: Int) {
        val n = (cols + 1) * (rows + 1)
        val px = FloatArray(n) { x + bmp.width * (it % (cols + 1)) / cols.toFloat() }
        val py = FloatArray(n) { y + bmp.height * (it / (cols + 1)) / rows.toFloat() }
        val out = FloatArray(n * 2)
        /** Насколько точка слушается движения, считаем один раз. */
        fun weights(f: (Float, Float) -> Float) = FloatArray(n) { f(px[it], py[it]) }
        /** Сдвиг текущей точки: его ставит [move]. */
        var dx = 0f; var dy = 0f
    }

    protected inline fun DrawScope.mesh(s: Sheet, f: Fit, alpha: Float = 1f, move: Sheet.(Int) -> Unit) {
        if (alpha < 0.01f) return
        for (i in 0 until s.n) {
            s.dx = 0f; s.dy = 0f
            s.move(i)
            s.out[2 * i] = f.left + (s.px[i] + s.dx) * f.k
            s.out[2 * i + 1] = f.top + (s.py[i] + s.dy) * f.k
        }
        show(s, alpha)
    }

    @PublishedApi internal fun DrawScope.show(s: Any, alpha: Float) {
        s as Sheet
        paint.alpha = (255 * min(1f, alpha)).toInt()
        drawIntoCanvas { it.nativeCanvas.drawBitmapMesh(s.bmp, s.cols, s.rows, s.out, 0, null, 0, paint) }
    }

    /** Картинка целиком, без изгибов. */
    protected fun DrawScope.place(img: ImageBitmap, f: Fit, x: Float, y: Float, w: Float = img.width.toFloat(), h: Float = img.height.toFloat(), alpha: Float = 1f, tint: ColorFilter? = null) {
        if (alpha < 0.01f) return
        val p = f.toScreen(x, y)
        drawImage(img, dstOffset = IntOffset(Math.round(p.x), Math.round(p.y)), dstSize = IntSize(Math.round(w * f.k), Math.round(h * f.k)), alpha = min(1f, alpha), colorFilter = tint)
    }

    private val puffImage by lazy { bitmap(R.drawable.puff).asImageBitmap() }

    /** Клуб дыма в точке экрана [c]. */
    protected fun DrawScope.puff(c: Offset, r: Float, turn: Float, alpha: Float) {
        if (alpha < 0.01f) return
        rotate(turn, c) { drawImage(puffImage, dstOffset = IntOffset((c.x - r).toInt(), (c.y - r).toInt()), dstSize = IntSize((2 * r).toInt(), (2 * r).toInt()), alpha = min(1f, alpha), colorFilter = SMOKE) }
    }

    /** Огонь дышит: свет чуть слабеет и разгорается. 0..1 */
    protected fun flicker(t: Float, speed: Float): Float =
        0.5f + 0.22f * kotlin.math.sin(t * speed) + 0.18f * kotlin.math.sin(t * speed * 2.7f + 1f) + 0.10f * kotlin.math.sin(t * speed * 5.3f + 2f)

    companion object {
        private val SMOKE = ColorFilter.tint(Color(0xFFAFA3C4))

        /** Сцена по её имени, null — обычный лес. */
        fun of(res: Resources, look: String): Living? = when (look) {
            HUT_SCENE -> HutScene(res)
            STAIRS_SCENE -> StairsScene(res)
            RAVENS_SCENE -> RavensScene(res)
            MILL_SCENE -> MillScene(res)
            else -> null
        }
    }
}

/** Сколько раз подряд быстро нажали. */
class Taps(private val need: Int, private val within: Float = 1.6f) {
    private var at = listOf<Float>()
    fun hit(t: Float): Boolean {
        at = at.filter { t - it in 0f..within } + t
        return (at.size >= need).also { if (it) at = emptyList() }
    }
}
