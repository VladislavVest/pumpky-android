package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.vladislavvest.pumpky.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Облик призрака. [name] идёт в достижение «Коллекционер призраков». [k] — размер рядом с остальными,
 * [loose] — где кончается голова и начинается свободная ткань, [arms] — можно ли поднимать рукава.
 */
enum class Spook(val image: Int, val k: Float, val loose: Float, val arms: Float) {
    SHROUD(R.drawable.ghost_shroud, 1f, 0.24f, 0.45f), LADY(R.drawable.ghost_lady, 0.97f, 0.36f, 0f), BOY(R.drawable.ghost_boy, 0.70f, 0.46f, 0f),
    KNIGHT(R.drawable.ghost_knight, 0.98f, 0.42f, 0f), MONK(R.drawable.ghost_monk, 0.96f, 0.34f, 0f), CAT(R.drawable.ghost_cat, 0.74f, 0.42f, 0f),
}

/** Что призрак делает на этот раз. */
enum class Haunt(val seconds: Float) {
    /** Выплывает из-за деревьев и приближается. */
    COME(6.5f),
    /** Пролетает через весь экран. */
    CROSS(6f),
    /** Поднимается из тумана внизу и тонет обратно. */
    RISE(7f),
    /** Стоит вдалеке, потом бросается на экран. */
    LUNGE(5f),
    /** Выглядывает из-за края экрана. */
    PEEK(6f),
    /** Далёкие призраки водят хоровод вокруг луны. */
    DANCE(8f),
}

/** Где и какой призрак сейчас: доли экрана. [w] — ширина, [lean] — наклон, [arms] — подняты ли руки, [fade] — тает дымом. */
private class Pose(val x: Float, val y: Float, val w: Float, val a: Float, val lean: Float = 0f, val arms: Float = 0f, val fade: Float = 0f)

/**
 * Один приход призрака: картинка на гибкой сетке, поэтому покров и рукава колышутся по-настоящему.
 * Поведение, сторона, размер, оттенок и осанка каждый раз случайные.
 */
class Ghost(res: Resources, val haunt: Haunt, seed: Int, val spook: Spook = Spook.entries[Random(seed).nextInt(Spook.entries.size)]) {
    private val r = Random(seed)
    /** В хороводе все разные, но маленькие, поэтому читаем их вчетверо меньше. */
    private val cast: List<Pair<Spook, Bitmap>> = if (haunt != Haunt.DANCE) listOf(spook to BitmapFactory.decodeResource(res, spook.image))
    else Spook.entries.map { it to BitmapFactory.decodeResource(res, it.image, BitmapFactory.Options().apply { inSampleSize = 2 }) }
    val met: List<Spook> get() = cast.map { it.first }
    private val verts = FloatArray((COLS + 1) * (ROWS + 1) * 2)
    private val side = if (r.nextBoolean()) 1f else -1f
    private val big = 0.82f + r.nextFloat() * 0.4f
    private val height = r.nextFloat()
    /** Осанка: худой и длинный или широкий, сутулый, с руками выше или ниже. */
    private val wide = 0.94f + r.nextFloat() * 0.12f
    private val tall = 0.95f + r.nextFloat() * 0.12f
    private val stoop = (r.nextFloat() - 0.5f) * 0.10f
    private val hands = r.nextFloat() * 0.16f
    private val wave = 0.55f + r.nextFloat() * 0.5f
    private val shift = r.nextFloat() * 20f
    private val tint = TINTS[r.nextInt(TINTS.size)]
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(floatArrayOf(tint.red, 0f, 0f, 0f, 0f, 0f, tint.green, 0f, 0f, 0f, 0f, 0f, tint.blue, 0f, 0f, 0f, 0f, 0f, 1f, 0f))
    }

    /** [u] 0..1 — сколько прошло. */
    fun DrawScope.draw(u: Float, t: Float, flee: Float = 0f) {
        if (u <= 0f || u >= 1f) return
        if (haunt == Haunt.DANCE) repeat(DANCERS) { show(dancer(it, u, t).fleeing(flee, t, if (it % 2 == 0) 1f else -1f), t + it * 3.1f, side, cast[it]) }
        else show(pose(u, t).fleeing(flee, t, side), t + shift, if (flee > 0.2f) side else -side, cast[0])
    }

    /** Кошка зашипела: призрак вздрагивает, вскидывает рукава и удирает вверх, петляя и уменьшаясь. */
    private fun Pose.fleeing(f: Float, t: Float, dir: Float): Pose {
        if (f <= 0f) return this
        val jolt = smooth(f / 0.10f) * (1f - smooth((f - 0.14f) / 0.12f))
        val run = ((f - 0.2f) / 0.8f).coerceIn(0f, 1f).let { it * it }
        return Pose(
            x + 0.012f * jolt * sin(t * 70f) + dir * 0.30f * run + 0.07f * run * sin(f * 26f), y - 0.03f * jolt - (y + 0.35f) * run,
            w * (1f + 0.14f * jolt) * (1f - 0.55f * run), maxOf(a, 0.75f) * (1f - smooth((f - 0.82f) / 0.18f)), lean + dir * 0.5f * run, arms + 0.34f * maxOf(jolt, 1f - smooth((f - 0.3f) / 0.4f)), fade,
        )
    }

    private fun pose(u: Float, t: Float): Pose = when (haunt) {
        Haunt.COME -> {
            val near = smooth(u)
            Pose(0.5f + side * (0.28f * (1f - near) - 0.03f * sin(t * 1.1f)), 0.30f + 0.14f * height + 0.03f * near, (0.34f + 0.48f * near) * big,
                smooth(u / 0.25f) * smooth((1f - u) / 0.26f), fade = ((u - 0.74f) / 0.26f).coerceIn(0f, 1f))
        }
        Haunt.CROSS -> Pose(0.5f + side * (0.85f - 1.7f * u), 0.24f + 0.34f * height - 0.07f * sin(u * PI.toFloat() * 2f), 0.52f * big, smooth(u / 0.1f) * smooth((1f - u) / 0.1f), lean = side * 0.42f, arms = 0.06f)
        Haunt.RISE -> {
            val up = smooth(u / 0.32f) * smooth((1f - u) / 0.30f)
            Pose(0.28f + 0.44f * height + 0.02f * sin(t * 0.9f), 1.12f - 0.56f * up, 0.66f * big, smooth(up * 2f), arms = 0.24f * smooth((u - 0.28f) / 0.2f) * up)
        }
        Haunt.LUNGE -> {
            // стоит вдалеке, моргает из темноты, потом бросок
            val go = ((u - 0.62f) / 0.26f).coerceIn(0f, 1f).let { it * it * it }
            val far = if (u < 0.62f) 0.55f + 0.35f * sin(t * 9f) * sin(t * 2.3f) else 1f
            Pose(0.5f + side * 0.24f * height * (1f - go), 0.40f + 0.10f * go, 0.20f + 1.75f * go, smooth(u / 0.18f) * far * (1f - smooth((u - 0.84f) / 0.12f)), arms = 0.30f * go)
        }
        Haunt.PEEK -> {
            val out = smooth(u / 0.22f) * (1f - smooth((u - 0.80f) / 0.12f)) * (1f - 0.45f * smooth((u - 0.36f) / 0.08f) * (1f - smooth((u - 0.52f) / 0.08f)))
            Pose(0.5f + side * (0.86f - 0.42f * out), 0.26f + 0.36f * height, 0.60f * big, smooth(out * 3f), lean = side * (0.10f + 0.34f * out), arms = 0.08f * out)
        }
        Haunt.DANCE -> dancer(0, u, t)
    }

    private fun dancer(i: Int, u: Float, t: Float): Pose {
        val ang = 2 * PI.toFloat() * i / DANCERS + side * t * 0.95f
        val deep = (1f + sin(ang)) / 2f
        return Pose(0.5f + 0.31f * kotlin.math.cos(ang), 0.30f + 0.07f * sin(ang) + 0.012f * sin(t * 3f + i), (0.15f + 0.09f * deep) * big,
            smooth((u - i * 0.03f) / 0.16f) * smooth((1f - u - i * 0.02f) / 0.18f) * (0.55f + 0.45f * deep), lean = -side * 0.22f * sin(ang), arms = 0.10f + 0.08f * sin(t * 2.2f + i * 2f))
    }

    private fun DrawScope.show(p: Pose, t: Float, face: Float, who: Pair<Spook, Bitmap>) {
        val (look, image) = who
        // мерцает, будто то здесь, то нет
        val a = p.a * (0.84f + 0.08f * sin(t * 4.3f) + 0.05f * sin(t * 11.7f))
        if (a < 0.01f) return
        val w = size.width.coerceAtMost(size.height * 0.62f) * p.w * look.k
        val h = w * tall * image.height / image.width
        val c = Offset(size.width * p.x, size.height * p.y + w * 0.035f * sin(t * 1.7f))

        val halo = w * 0.95f
        drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = 0.18f * a), tint.copy(alpha = 0.06f * a), Color.Transparent), c, halo), halo, c)

        var k = 0
        for (j in 0..ROWS) for (i in 0..COLS) {
            val x = i / COLS.toFloat() - 0.5f
            val y = j / ROWS.toFloat()
            val loose = ((y - look.loose) / (1f - look.loose)).coerceIn(0f, 1f) // голова держится, подол свободен
            val out = abs(x) * 2f
            val dx = 0.030f * sin(t * 1.0f + y * 2f) + wave * loose * loose * (0.085f * sin(t * 1.7f - y * 6f) + 0.035f * sin(t * 3.1f - y * 11f + x * 9f)) +
                loose * out * 0.03f * sin(t * 2.2f + x * 5f) + stoop * (1f - loose) * (1f - y) + p.lean * (y - 0.2f)
            // рукава: дальше от середины и ниже плеч, поднимаются вместе
            val sleeve = smooth((out - 0.34f) / 0.5f) * smooth((y - 0.16f) / 0.12f) * smooth((0.72f - y) / 0.2f)
            val lift = sleeve * look.arms * (hands + p.arms) * (1f + 0.12f * sin(t * 2.6f + x * 4f))
            val dy = wave * loose * 0.018f * sin(t * 2.4f + x * 12f) - lift - p.fade * p.fade * (0.10f + 0.12f * (1f - y))
            verts[k++] = c.x + face * ((x * wide * (1f + 0.10f * p.fade + 0.35f * lift)) + face * dx) * w
            verts[k++] = c.y + (y - 0.34f + dy) * h
        }
        drawIntoCanvas {
            // слабый отстающий след, потом сам призрак
            paint.alpha = (255 * a * 0.16f).toInt()
            it.nativeCanvas.save(); it.nativeCanvas.translate(w * (0.045f * sin(t * 0.8f) + 0.12f * p.lean), -h * 0.012f)
            it.nativeCanvas.drawBitmapMesh(image, COLS, ROWS, verts, 0, null, 0, paint)
            it.nativeCanvas.restore()
            paint.alpha = (255 * a * 0.92f).toInt()
            it.nativeCanvas.drawBitmapMesh(image, COLS, ROWS, verts, 0, null, 0, paint)
        }
    }

    companion object {
        private const val COLS = 16
        private const val ROWS = 22
        private const val DANCERS = 6
        /** Холодный, болотный, лиловый, бледный, чуть тёплый. */
        private val TINTS = listOf(Color(0xFFE6F0FF), Color(0xFFD2F5DE), Color(0xFFE8DBFF), Color(0xFFFFFFFF), Color(0xFFFFEAD6))
        private var last: Haunt? = null

        private var lastSpook: Spook? = null

        /** Новый призрак, не такой, как в прошлый раз. Тех, кого ещё не встречали, зовём чаще. */
        fun next(res: Resources, met: Set<String> = emptySet()): Ghost {
            val others = Spook.entries.filter { it != lastSpook }
            val s = (others.filter { it.name !in met }.takeIf { it.isNotEmpty() && Random.nextInt(3) > 0 } ?: others).random().also { lastSpook = it }
            val h = Haunt.entries.filter { it != last }.random().also { last = it }
            return Ghost(res, h, Random.nextInt(), s)
        }
    }
}

/** Встреча кошки с призраком: оба на одной поляне, но рисуются в разных местах. */
object Meeting {
    /** Призрак пришёл и ещё не собрался уходить: кошка может его заметить. */
    var near = false
    /** Кошка заметила, призрак завис и ждёт. */
    var noticed = false
    var scared = false
    fun reset() { near = false; noticed = false; scared = false }
}
