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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.FOREST_SCENE
import com.vladislavvest.pumpky.data.HUT_SCENE
import com.vladislavvest.pumpky.data.Jokes
import com.vladislavvest.pumpky.data.MILL_SCENE
import com.vladislavvest.pumpky.data.RAVENS_SCENE
import com.vladislavvest.pumpky.data.STAIRS_SCENE
import com.vladislavvest.pumpky.sound.Sfx
import com.vladislavvest.pumpky.tr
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
    /** Посчитать для достижений и газеты. */
    fun bump(key: String)
    /** Короткая надпись внизу экрана. */
    fun say(text: String)
    fun after(ms: Long, f: () -> Unit)
}

/** Прикол, который можно запустить сразу с экрана проверки. */
class Trick(val name: String, val run: (t: Float, stage: Stage) -> Unit)

/** Случайность раз в [from]..[to] секунд. Время идёт, только пока сцена на экране. */
class Chance(private val from: Float, private val to: Float) {
    private var left = next()
    private fun next() = from + kotlin.random.Random.nextFloat() * (to - from)
    fun due(dt: Float): Boolean {
        left -= dt
        return (left <= 0f).also { if (it) left = next() }
    }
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
    /** Фаза по календарю: есть не на всех полянах. */
    open val shade: MoonShade? = null
    open val moonLight = Color(0xFFFFF6CC) to Color(0xFFF8D47A)

    fun fit(size: Size) = Fit(size, base.width.toFloat(), base.height.toFloat(), bias)

    /** [minR] — палец: ближе этого к цели, в пикселях картинки, тоже считается попаданием. */
    abstract fun tap(p: Offset, minR: Float, t: Float, stage: Stage): Hit
    abstract fun DrawScope.draw(f: Fit, t: Float, dt: Float)
    /** Кто-то пролетает прямо под пальцем: спрашиваем раньше светлячков и луны. */
    open fun grab(p: Offset, minR: Float, t: Float, stage: Stage): Boolean = false

    /** То, что летит перед карточками. */
    open fun DrawScope.front(f: Fit, t: Float, stage: Stage) {}

    /** Сюда ворон со скриншотом прилетает сам. */
    open val ravenHome = false

    /** Палец подержали или провели им от [from] до [to]. true — сцена ответила. */
    open fun hold(p: Offset, minR: Float, t: Float, stage: Stage): Boolean = false
    open fun swipe(from: Offset, to: Offset, t: Float, stage: Stage): Boolean = false
    /** Палец едет по лесу и сейчас в точке [p]. */
    open fun trace(p: Offset, t: Float, stage: Stage) {}
    /** Когда экрана касались в последний раз. */
    var touchedAt = -1f
    open val tricks: List<Trick> = emptyList()
    /** Всё, что можно показать на этой сцене: её приколы и туман. */
    val shows: List<Trick> get() = tricks + Trick(tr("Наплывает туман", "Fog rolls in")) { t, _ -> fog.roll(t) }

    /** Свой туман у каждой сцены. */
    lateinit var fog: Fog
        private set

    /** Провели пальцем через луну. */
    protected fun crossesMoon(from: Offset, to: Offset): Boolean {
        val m = moon ?: return false
        val d = to - from
        val len = d.getDistance()
        if (len < moonR * 1.1f) return false
        val u = (((m.x - from.x) * d.x + (m.y - from.y) * d.y) / (len * len)).coerceIn(0f, 1f)
        return (Offset(from.x + d.x * u, from.y + d.y * u) - m).getDistance() < moonR * 0.8f
    }

    protected fun picture(id: Int): ImageBitmap = bitmap(id).asImageBitmap()

    /** Фигура шириной [w], стоит на точке ([x], [ground]). [high] — вытянуть по высоте. */
    protected fun DrawScope.sprite(img: ImageBitmap, f: Fit, x: Float, ground: Float, w: Float, flip: Boolean = false, turn: Float = 0f, alpha: Float = 1f, tint: ColorFilter? = null, high: Float = 1f) {
        if (alpha < 0.01f) return
        val foot = f.toScreen(x, ground)
        val sw = w * f.k; val sh = sw * img.height / img.width * high
        rotate(turn, foot) {
            scale(if (flip) -1f else 1f, 1f, foot) {
                drawImage(img, dstOffset = IntOffset((foot.x - sw / 2).toInt(), (foot.y - sh).toInt()), dstSize = IntSize(sw.toInt(), sh.toInt()), alpha = min(1f, alpha), colorFilter = tint)
            }
        }
    }

    /** Один светящийся глаз. [lid] 0 — закрыт. */
    protected fun DrawScope.glowEye(c: Offset, r: Float, lid: Float, a: Float) {
        if (a < 0.01f) return
        drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFFFFC23D).copy(alpha = 0.40f * a), Color.Transparent), c, r * 3f), r * 3f, c)
        val h = r * 0.72f * lid.coerceIn(0.08f, 1f)
        drawOval(Color(0xFFFFD24A).copy(alpha = a), Offset(c.x - r, c.y - h), Size(2 * r, 2 * h))
        drawOval(Color(0xFF120803).copy(alpha = a), Offset(c.x - r * 0.2f, c.y - h * 0.92f), Size(r * 0.4f, h * 1.84f))
    }

    // ---------- Кто-то говорит ----------

    private class Speech(val text: String, val at: Float, val secs: Float, val under: ((Fit) -> Offset)?, val gold: Boolean, val place: (Fit) -> Offset)
    private var speech: Speech? = null

    /**
     * Сказать [text] с секунды [at]. [place] — точка экрана, над которой висит облачко, [under] — под какой, если сверху тесно.
     * [gold] — золотыми буквами. Возвращает, сколько секунд его читать.
     */
    protected fun speak(text: String, at: Float, under: ((Fit) -> Offset)? = null, gold: Boolean = false, place: (Fit) -> Offset): Float =
        (Jokes.seconds(text) + if (gold) 3f else 0f).also { speech = Speech(text, at, it, under, gold, place) }

    /** Облачко поверх карточек, чтобы шутку было видно. */
    fun DrawScope.talk(f: Fit, t: Float) {
        val s = speech ?: return
        val u = t - s.at
        if (u > s.secs || u < -10f) { speech = null; return }
        if (u >= 0f) bubble(s.text, s.place(f), s.under?.invoke(f), smooth(u / 0.2f) * (1f - smooth((u - s.secs + 0.3f) / 0.3f)), if (s.gold) t else null)
    }

    /** [gold] — время для переливов золота, null — обычные буквы. Реплика в облачке, длинная переносится. [c] — середина нижней строки. */
    private fun DrawScope.bubble(text: String, c: Offset, under: Offset?, a: Float, gold: Float?) {
        if (a < 0.01f) return
        letters.textSize = 13f * density; letters.color = android.graphics.Color.argb((255 * a).toInt(), 253, 224, 160)
        val rows = wrap(text, min(250f * density, size.width - 44f * density))
        val step = 17.5f * density
        val w = rows.maxOf { letters.measureText(it) } + 26f * density; val h = step * rows.size + 11f * density
        val x = c.x.coerceIn(w / 2 + 6f * density, max(w / 2 + 6f * density, size.width - w / 2 - 6f * density))
        val high = c.y + 14f * density - h; val edge = 64f * density
        val top = if (high >= edge) high else if (under != null) max(under.y + 10f * density, edge) else edge
        val r = androidx.compose.ui.geometry.CornerRadius(min(h / 2, 15f * density))
        if (gold != null) {
            val glow = Offset(x, top + h / 2); val wide = w * 0.8f
            drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFFFFC93C).copy(alpha = (0.42f + 0.12f * kotlin.math.sin(gold * 3f)) * a), Color.Transparent), glow, wide), wide, glow)
            // блик бежит по буквам
            val run = x - w + 2.2f * w * ((gold * 0.4f) % 1f)
            letters.shader = android.graphics.LinearGradient(run - w * 0.35f, top, run + w * 0.35f, top + h, intArrayOf(0xFFFFB300.toInt(), 0xFFFFF8D6.toInt(), 0xFFFFB300.toInt()), null, android.graphics.Shader.TileMode.CLAMP)
        }
        drawRoundRect(Color(0xFF0A0E18).copy(alpha = 0.93f * a), Offset(x - w / 2, top), Size(w, h), r)
        drawRoundRect((if (gold != null) Color(0xFFFFD54A) else Color(0xFFFFB142).copy(alpha = 0.55f)).let { it.copy(alpha = it.alpha * a) }, Offset(x - w / 2, top), Size(w, h), r, style = androidx.compose.ui.graphics.drawscope.Stroke(if (gold != null) 2f * density else density))
        drawIntoCanvas { g -> rows.forEachIndexed { i, l -> g.nativeCanvas.drawText(l, x, top + step * i + 18.3f * density, letters) } }
        letters.shader = null
    }

    /** Разбить по словам так, чтобы строка была не шире [w] при нынешнем размере букв. */
    protected fun wrap(text: String, w: Float): List<String> {
        val out = mutableListOf("")
        for (word in text.split(' ')) {
            val longer = if (out.last().isEmpty()) word else out.last() + " " + word
            if (out.last().isEmpty() || letters.measureText(longer) <= w) out[out.lastIndex] = longer else out += word
        }
        return out
    }

    // ---------- Сова ----------

    /** Где сова садится: точка под лапами на экране, рост в пикселях картинки, null — сюда она не прилетает. */
    protected open val perch: Perch? = null
    private val owl by lazy { Owl(res) }

    fun DrawScope.owl(f: Fit, t: Float, dt: Float, stage: Stage) { val p = perch ?: return; owl.run { draw(f, p, t, dt, stage) } }
    open fun wakeOwl(p: Offset, minR: Float, t: Float, stage: Stage): Boolean {
        val home = perch ?: return false
        return owl.tap(p, home, minR, t, stage) { text, at -> speak(text, at, home::place) { f -> home.place(f) - Offset(0f, home.tall * 1.34f * f.k) } }
    }
    protected fun owlSits(t: Float) = perch != null && owl.sits(t)
    protected fun startleOwl(t: Float, secs: Float) = owl.startle(t, secs)
    protected fun offendOwl(t: Float, stage: Stage) = owl.leave(t, stage, angry = true)
    /** Сова отвечает. Возвращает, сколько секунд это читать. */
    protected fun owlSpeaks(text: String, t: Float, stage: Stage): Float {
        val home = perch ?: return 0f
        stage.sfx.hoot()
        return speak(text, t + 0.1f, home::place) { f -> home.place(f) - Offset(0f, home.tall * 1.34f * f.k) }.also { owl.startle(t, it) }
    }
    /** Сову дёрнули за перо. Возвращает, сколько секунд она ворчит. */
    protected fun tugOwl(t: Float, stage: Stage): Float {
        val home = perch ?: return 0f
        stage.sfx.hoot()
        val secs = speak(Jokes.next(Jokes.Kind.TUG), t + 0.25f, home::place) { f -> home.place(f) - Offset(0f, home.tall * 1.34f * f.k) }
        owl.startle(t, secs)
        return secs
    }
    protected fun callOwl(t: Float, stage: Stage, reading: Boolean = false) = owl.come(t, stage, reading)
    /** Согнали с места: возмущённо улетает. */
    protected fun shooOwl(t: Float, stage: Stage) = owl.leave(t, stage, angry = true)

    protected val letters = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = runCatching { androidx.core.content.res.ResourcesCompat.getFont(com.vladislavvest.pumpky.PumpkyApp.instance, R.font.comfortaa) }.getOrNull() ?: android.graphics.Typeface.DEFAULT_BOLD
    }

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

    /** [dye] — перекрасить картинку. */
    protected inline fun DrawScope.mesh(s: Sheet, f: Fit, alpha: Float = 1f, dye: android.graphics.ColorFilter? = null, move: Sheet.(Int) -> Unit) {
        if (alpha < 0.01f) return
        for (i in 0 until s.n) {
            s.dx = 0f; s.dy = 0f
            s.move(i)
            s.out[2 * i] = f.left + (s.px[i] + s.dx) * f.k
            s.out[2 * i + 1] = f.top + (s.py[i] + s.dy) * f.k
        }
        show(s, alpha, dye)
    }

    @PublishedApi internal fun DrawScope.show(s: Any, alpha: Float, dye: android.graphics.ColorFilter?) {
        s as Sheet
        paint.alpha = (255 * min(1f, alpha)).toInt()
        paint.colorFilter = dye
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
    protected fun DrawScope.puff(c: Offset, r: Float, turn: Float, alpha: Float, tint: ColorFilter = SMOKE) {
        if (alpha < 0.01f) return
        rotate(turn, c) { drawImage(puffImage, dstOffset = IntOffset((c.x - r).toInt(), (c.y - r).toInt()), dstSize = IntSize((2 * r).toInt(), (2 * r).toInt()), alpha = min(1f, alpha), colorFilter = tint) }
    }

    /** Огонь дышит: свет чуть слабеет и разгорается. 0..1 */
    protected fun flicker(t: Float, speed: Float): Float =
        0.5f + 0.22f * kotlin.math.sin(t * speed) + 0.18f * kotlin.math.sin(t * speed * 2.7f + 1f) + 0.10f * kotlin.math.sin(t * speed * 5.3f + 2f)

    companion object {
        /** Ночной свет на дневных картинках: чуть темнее и холоднее. */
        val NIGHT = ColorFilter.tint(Color(0xFFB4BCE6), androidx.compose.ui.graphics.BlendMode.Modulate)
        val DUSK = ColorFilter.tint(Color(0xFFB9A8B4), androidx.compose.ui.graphics.BlendMode.Modulate)
        val HILL = ColorFilter.tint(Color(0xFF7888C0), androidx.compose.ui.graphics.BlendMode.Modulate)
        private val SMOKE = ColorFilter.tint(Color(0xFFAFA3C4))

        /** Сцена по её имени, null — своя картинка. */
        fun of(res: Resources, look: String): Living? = make(res, look)?.also { it.fog = Fog.of(res, look) }

        private fun make(res: Resources, look: String): Living? = when (look) {
            FOREST_SCENE -> WoodsScene(res)
            HUT_SCENE -> HutScene(res)
            STAIRS_SCENE -> StairsScene(res)
            RAVENS_SCENE -> RavensScene(res)
            MILL_SCENE -> MillScene(res)
            else -> null
        }
    }
}

/** Порыв ветра: каждый раз своя сила, скорость и сторона. [secs] — сколько длится. */
class Gust(val at: Float, val side: Float = if (kotlin.random.Random.nextBoolean()) 1f else -1f) {
    val power = 0.35f + 0.9f * kotlin.random.Random.nextFloat()
    val speed = 0.65f + 0.8f * kotlin.random.Random.nextFloat()
    val shake = kotlin.random.Random.nextFloat() * 6f
}

/** Летучая мышь из трёх кадров (bats.webp): крылья вверх, в стороны, вниз. [c] — середина тела. */
internal fun DrawScope.bat(sheet: ImageBitmap, c: Offset, k: Float, phase: Float, turn: Float, alpha: Float) {
    val n = intArrayOf(0, 1, 2, 1)[((phase % 4f) + 4f).toInt() % 4]
    val w = (200 * k).toInt(); val h = (150 * k).toInt()
    if (w < 2 || alpha < 0.01f) return
    rotate(turn, c) { drawImage(sheet, IntOffset(n * 200, 0), IntSize(200, 150), IntOffset((c.x - w / 2f).toInt(), (c.y - h * 0.52f).toInt()), IntSize(w, h), alpha = min(1f, alpha), colorFilter = Living.HILL) }
}

/** Сколько раз подряд быстро нажали. */
class Taps(private val need: Int, private val within: Float = 1.6f) {
    private var at = listOf<Float>()
    fun hit(t: Float): Boolean {
        at = at.filter { t - it in 0f..within } + t
        return (at.size >= need).also { if (it) at = emptyList() }
    }
}
