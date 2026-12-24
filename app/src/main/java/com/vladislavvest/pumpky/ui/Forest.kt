package com.vladislavvest.pumpky.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.detectTapGestures
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.data.Shape
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Лес живёт дальше, когда переходишь между экранами: листья и снег не начинаются заново. */
private var forestTime = 20f

/** Часы леса в секундах. На слабых телефонах хватает ~30 кадров, батарея целее. */
@Composable
fun rememberForestClock(): () -> Float {
    var t by remember { mutableFloatStateOf(forestTime) }
    LaunchedEffect(Unit) {
        val from = if (forestTime > 7_200f) 20f else forestTime
        var start = 0L
        var last = 0L
        while (true) withFrameNanos { n ->
            if (start == 0L) start = n
            if (n - last >= 30_000_000L) { last = n; t = from + (n - start) / 1e9f; forestTime = t }
        }
    }
    return { t }
}

/** Светлячок летает по кругу, как в Pumpky на компьютере. По нажатию вспыхивает и ускоряется. */
private class Firefly(i: Int) {
    val points = PATHS[i % PATHS.size]
    val lap = 21f + (i * 5) % 13
    var progress = (i * 0.23f) % 1f
    val size = listOf(6f, 7f, 8f, 7.5f, 6.5f, 8.5f)[i % 6] * 0.5f
    val phase = i * 1.7f
    var boostUntil = 0f
    var burstAt = -10f
    var speed = 1f
    var theme = 0
    var pos = Offset.Zero

    companion object {
        // доли экрана
        val PATHS = listOf(
            listOf(0.10f to 0.73f, 0.35f to 0.30f, 0.80f to 0.24f, 0.88f to 0.70f, 0.45f to 0.84f),
            listOf(0.85f to 0.26f, 0.55f to 0.62f, 0.16f to 0.44f, 0.40f to 0.18f, 0.72f to 0.78f),
            listOf(0.18f to 0.22f, 0.68f to 0.34f, 0.92f to 0.56f, 0.28f to 0.76f),
            listOf(0.60f to 0.80f, 0.12f to 0.56f, 0.48f to 0.25f, 0.86f to 0.45f),
        )
    }
}

private val BURSTS = listOf(
    Color(0xFFFFF5BE) to Color(0xFFFFC452), Color(0xFFA5F3FC) to Color(0xFF38BDF8),
    Color(0xFFFFBE76) to Color(0xFFF97316), Color(0xFFFEF08A) to Color(0xFFFACC15),
)

/** Плавная замкнутая кривая через точки (Catmull–Rom). */
private fun loop(pts: List<Pair<Float, Float>>, t: Float): Offset {
    val n = pts.size
    val s = ((t % 1f) + 1f) % 1f * n
    val i = floor(s).toInt() % n
    val u = s - floor(s)
    fun f(a: Float, b: Float, c: Float, d: Float) =
        0.5f * (2 * b + (-a + c) * u + (2 * a - 5 * b + 4 * c - d) * u * u + (-a + 3 * b - 3 * c + d) * u * u * u)
    val a = pts[(i - 1 + n) % n]; val b = pts[i]; val c = pts[(i + 1) % n]; val d = pts[(i + 2) % n]
    return Offset(f(a.first, b.first, c.first, d.first), f(a.second, b.second, c.second, d.second))
}

private class Leaf(val i: Int, rnd: Random, k: Float = 1f) {
    val x = 0.06f + rnd.nextFloat() * 0.88f
    val dur = 13f + rnd.nextFloat() * 9f
    val delay = i * 3.7f + rnd.nextFloat() * 3f
    val sway = 0.05f + rnd.nextFloat() * 0.07f
    val spin = if (rnd.nextBoolean()) 1f else -1f
    val size = (16f + rnd.nextFloat() * 8f) * k
}

private class Flake(i: Int, rnd: Random) {
    /** Ближние крупнее, быстрее и летят перед карточками. */
    val near = i % 2 == 0
    val x = rnd.nextFloat()
    val dur = (if (near) 8f else 14f) + rnd.nextFloat() * 8f
    val delay = rnd.nextFloat() * 26f
    val drift = rnd.nextFloat() * 0.16f - 0.08f
    val r = if (near) 1.9f + rnd.nextFloat() * 1.9f else 1f + rnd.nextFloat() * 1f
    val wave = 4f + rnd.nextFloat() * 6f
}

/** Картинки листиков и лепестков (прозрачный фон, черенок вниз). Пока список пуст, лист рисуется кистью. */
private val LEAF_ART = intArrayOf()
private val PETAL_ART = intArrayOf()
private val leafImages by lazy { LEAF_ART.map(::art) }
private val petalImages by lazy { PETAL_ART.map(::art) }
private fun art(id: Int): ImageBitmap = ImageBitmap.imageResource(PumpkyApp.instance.resources, id)

/** Искра от костра: поднимается, петляет, мигает и гаснет. */
private class Spark(val i: Int, rnd: Random) {
    val x = rnd.nextFloat()
    val dur = 5f + rnd.nextFloat() * 6f
    val delay = rnd.nextFloat() * 11f
    val top = 0.35f + rnd.nextFloat() * 0.65f
    val drift = rnd.nextFloat() * 0.24f - 0.12f
    val wave = 1.2f + rnd.nextFloat() * 1.8f
    val r = 0.8f + rnd.nextFloat() * rnd.nextFloat() * 2.2f
    val blink = 5f + rnd.nextFloat() * 9f
}

private val LEAF_COLORS = Color(0xFFFF9F43) to Color(0xFFD35400)
private val PETAL_COLORS = Color(0xFFFBCFE8) to Color(0xFFF472B6)
private val LEAF = Path().apply { moveTo(-1f, 0f); cubicTo(-0.55f, -0.62f, 0.35f, -0.62f, 1f, 0f); cubicTo(0.55f, 0.62f, -0.35f, 0.62f, -1f, 0f); close() }

/** Доля картинки, где стоит луна (forest.jpg). */
private const val MOON_X = 0.54f
private const val MOON_Y = 0.157f
private const val IMG_W = 1100f
private const val IMG_H = 2079f

private fun moonAt(size: Size, living: Living?): Pair<Offset, Float> {
    if (living != null) {
        val f = living.fit(size)
        return living.moon?.let { f.toScreen(it.x, it.y) to living.moonR * f.k } ?: (Offset.Zero to 0f)
    }
    val k = maxOf(size.width / IMG_W, size.height / IMG_H)
    return Offset(size.width / 2 + (MOON_X - 0.5f) * IMG_W * k, size.height / 2 + (MOON_Y - 0.5f) * IMG_H * k) to 122f * k
}

/**
 * Живой лес: луна дышит светом, туман, листики, лепестки, снег, дождь и светлячки, которых можно трогать.
 * [dim] — насколько притушить лес под карточками. [front] — погода летит и перед карточками (в меню мешает читать). [onTap] — нажали на пустое место.
 */
@Composable
fun ForestScene(dim: Float, modifier: Modifier = Modifier, front: Boolean = true, onTap: () -> Unit = {}, content: @Composable BoxScope.() -> Unit) {
    val app = PumpkyApp.instance
    val prefs = app.prefs
    val clock = rememberForestClock()
    val scope = rememberCoroutineScope()
    val own = app.own.background
    val look = app.game.state.look
    val living = remember(own != null, look) { if (own == null) app.own.living(look) else null }
    val stage = remember {
        object : Stage {
            override val sfx get() = app.sfx
            override fun achieve(key: String) = app.game.achieve(key)
            override fun after(ms: Long, f: () -> Unit) { scope.launch { delay(ms); f() } }
        }
    }
    val scene = own ?: living?.image ?: app.own.forest
    val flies = remember(prefs.fireflies) { List(prefs.fireflies) { Firefly(it) } }
    val leaves = remember(prefs.leaves) { Random(7).let { r -> List(prefs.leaves) { Leaf(it, r) } } }
    val petals = remember(prefs.petals) { Random(23).let { r -> List(prefs.petals * 2) { Leaf(it, r, 0.62f) } } }
    val snow = remember(prefs.snow) { Random(11).let { r -> List(prefs.snow * 12) { Flake(it, r) } } }
    val sparks = remember(prefs.sparks) { Random(31).let { r -> List(prefs.sparks * 8) { Spark(it, r) } } }
    val raining = prefs.rain > 0
    val rain = Rain.shared
    val drops = remember(raining, scene) { if (raining) Rain.looks(scene) else emptyList() }
    val moonTaps = remember { Taps(3) }
    val caught = remember { ArrayDeque<Float>() }
    var bolt by remember { mutableStateOf<Bolt?>(null) }
    var last by remember { mutableFloatStateOf(0f) }
    var livingLast by remember { mutableFloatStateOf(0f) }
    var ghost by remember { mutableStateOf<Ghost?>(null) }

    LaunchedEffect(prefs.rain, prefs.snow, prefs.leaves, prefs.sparks) {
        if (front && prefs.rain > 0 && prefs.snow > 0 && prefs.leaves > 0 && prefs.sparks > 0) app.game.achieve("elements")
    }
    LaunchedEffect(prefs.rain, prefs.muted, prefs.sfx, prefs.volume, prefs.weatherVolume) { app.sfx.syncRain() }

    Box(
        modifier.fillMaxSize().background(Pal.Night).pointerInput(flies, onTap, own, living) {
            detectTapGestures { p ->
                val t = clock()
                val near = flies.minByOrNull { hypot(it.pos.x - p.x, it.pos.y - p.y) }
                val screen = Size(size.width.toFloat(), size.height.toFloat())
                val (moon, r) = moonAt(screen, living)
                if (near != null && hypot(near.pos.x - p.x, near.pos.y - p.y) < 34.dp2px(density)) {
                    near.burstAt = t; near.boostUntil = t + 2.2f; near.theme = BURSTS.indices.random()
                    app.sfx.firefly()
                    caught += t; while (caught.first() < t - 60f) caught.removeFirst()
                    if (caught.size >= 10) app.game.achieve("flies10")
                } else {
                    fun strike() {
                        // чаще трёх вспышек в секунду нельзя: вредно для глаз
                        if (bolt.let { it != null && t - it.start in 0f..0.4f }) return
                        val b = Bolt(t); bolt = b
                        app.game.bump("bolt")
                        scope.launch { delay(b.thunderAfterMs); app.sfx.thunder(b.power) }
                    }
                    if (own == null && r > 0f && hypot(moon.x - p.x, moon.y - p.y) < maxOf(r * 1.2f, 30.dp2px(density))) {
                        strike()
                        // пасхалка: три быстрых нажатия на луну
                        if (moonTaps.hit(t)) { ghost = Ghost.next(app.resources).also { app.game.metGhost(it.haunt.name) } }
                    } else {
                        val f = living?.fit(screen)
                        when (if (f == null) Hit.NONE else living.tap(f.toImage(p), 26.dp2px(density) / f.k, t, stage)) {
                            Hit.NONE -> onTap()
                            Hit.STORM -> strike()
                            Hit.DONE -> {}
                        }
                    }
                }
            }
        }
    ) {
        if (living == null) Image(scene, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Canvas(Modifier.fillMaxSize()) {
            val t = clock()
            living?.run { draw(fit(size), t, (t - livingLast).coerceIn(0f, 0.1f)) }
            livingLast = t
            if (own == null) { moonGlow(t, living); mist(t) }
            bolt?.run { drawBolt(t, if (own != null) null else living?.sky ?: app.own.forestSky, living?.fit(size) ?: Fit(size, IMG_W, IMG_H)) }
            snow.forEach { if (!it.near || !front) flake(it, t) }
            leaves.forEachIndexed { i, l -> if (i % 2 == 1 || !front) leaf(l, t, LEAF_COLORS) }
            petals.forEachIndexed { i, l -> if (i % 2 == 1 || !front) leaf(l, t, PETAL_COLORS) }
            sparks.forEach { if (it.i % 2 == 1 || !front) spark(it, t) }
        }
        if (dim > 0f) Box(Modifier.fillMaxSize().background(Color(0xFF070910).copy(alpha = dim)))
        content()
        // погода и светлячки поверх карточек, но нажатия не перехватывают
        Canvas(Modifier.fillMaxSize()) {
            val t = clock()
            val dt = (t - last).coerceIn(0f, 0.1f)
            last = t
            if (front) {
                leaves.forEachIndexed { i, l -> if (i % 2 == 0) leaf(l, t, LEAF_COLORS) }
                petals.forEachIndexed { i, l -> if (i % 2 == 0) leaf(l, t, PETAL_COLORS) }
                snow.forEach { if (it.near) flake(it, t) }
                sparks.forEach { if (it.i % 2 == 0) spark(it, t) }
            }
            if (front) living?.run { front(fit(size), t, stage) }
            flies.forEach { fly(it, t, dt) }
            if (raining && front) { rain.step(minOf(dt, 0.05f), size.width / density, size.height / density, prefs.rain); rain.run { draw(t, drops) } }
        }
        // кого-то можно поймать прямо поверх карточек
        if (front && living?.hasFlyer == true) {
            val half = with(LocalDensity.current) { FLYER.toPx() / 2 }
            Box(Modifier.offset {
                clock()
                living.flyer?.let { IntOffset((it.x - half).toInt(), (it.y - half).toInt()) } ?: IntOffset(-9999, -9999)
            }.size(FLYER).pointerInput(living) { detectTapGestures { living.catchFlyer(clock(), stage) } })
        }
        ghost?.let { g -> key(g) { GhostVisit(g, clock) { if (ghost === g) ghost = null } } }
        if (bolt != null) Canvas(Modifier.fillMaxSize()) { val t = clock(); bolt?.run { drawFlash(t) } }
    }
}

/** Место для пальца вокруг летящего ворона. */
private val FLYER = 132.dp

private fun Int.dp2px(density: Float) = this * density

private fun DrawScope.moonGlow(t: Float, living: Living?) {
    val (c, r) = moonAt(size, living)
    if (r <= 0f) return
    val (near, far) = living?.moonLight ?: (Color(0xFFFFF6CC) to Color(0xFFF8D47A))
    val b = 0.5f - 0.5f * cos(t * 2 * PI.toFloat() / 7f)
    val rad = r * (1.55f + 0.5f * b)
    drawCircle(Brush.radialGradient(listOf(near.copy(alpha = 0.12f + 0.2f * b), far.copy(alpha = 0.06f + 0.08f * b), Color.Transparent), c, rad), rad, c)
}

private fun DrawScope.mist(t: Float) {
    fun cloud(x: Float, y: Float, rx: Float, ry: Float, color: Color, a: Float) {
        val c = Offset(x * size.width, y * size.height)
        val r = rx * size.width
        scale(1f, ry * size.height / r, c) {
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = a), color.copy(alpha = a * 0.4f), Color.Transparent), c, r), r, c)
        }
    }
    val a = 0.5f - 0.5f * cos(t * 2 * PI.toFloat() / 14f)
    val b = 0.5f - 0.5f * cos(t * 2 * PI.toFloat() / 31f)
    cloud(0.15f + 0.16f * a, 0.80f, 0.70f, 0.12f, Color(0xFFCDE2F8), 0.06f + 0.12f * a)
    cloud(0.85f - 0.18f * b, 0.84f, 0.80f, 0.13f, Color(0xFFB9D4F0), 0.05f + 0.13f * b)
    cloud(0.50f + 0.12f * b, 0.95f, 0.75f, 0.11f, Color(0xFFD7EAFC), 0.05f + 0.09f * a)
}

private fun DrawScope.leaf(l: Leaf, t: Float, colors: Pair<Color, Color>) {
    if (t < l.delay) return
    val u = ((t - l.delay) / l.dur) % 1f
    val a = when { u < 0.06f -> u / 0.06f; u > 0.8f -> (1f - u) / 0.2f; else -> 1f } * 0.9f
    val x = (l.x + l.sway * sin(u * 9f)) * size.width
    val y = -0.02f * size.height + u * size.height * 1.02f
    val r = l.size * density / 2
    val images = if (colors === LEAF_COLORS) leafImages else petalImages
    if (images.isNotEmpty()) {
        val img = images[l.i % images.size]
        val h = r * 2.6f; val w = h * img.width / img.height
        translate(x, y) {
            // качается в воздухе: то ребром, то плашмя
            rotate(l.spin * (u * 380f + 28f * sin(u * 17f)), Offset.Zero) {
                scale(0.35f + 0.65f * kotlin.math.abs(cos(u * 11f + l.i)), 1f, Offset.Zero) {
                    drawImage(img, dstOffset = IntOffset((-w / 2).toInt(), (-h / 2).toInt()), dstSize = IntSize(w.toInt(), h.toInt()), alpha = a)
                }
            }
        }
        return
    }
    val (c1, c2) = colors
    translate(x, y) {
        rotate(l.spin * u * 620f, Offset.Zero) {
            scale(r, r * (0.45f + 0.55f * kotlin.math.abs(cos(u * 14f))), Offset.Zero) {
                drawPath(LEAF, Brush.linearGradient(listOf(c1, c2), Offset(-1f, -0.6f), Offset(1f, 0.6f)), alpha = a)
                drawLine(c2.copy(alpha = a * 0.9f), Offset(-0.8f, 0f), Offset(0.8f, 0f), 0.09f)
            }
        }
    }
}

/** Мягкая снежинка: рисуем один раз, дальше только двигаем. */
private val flakeImage by lazy {
    ImageBitmap(48, 48).also { img ->
        androidx.compose.ui.graphics.Canvas(img).drawCircle(Offset(24f, 24f), 24f, androidx.compose.ui.graphics.Paint().apply {
            shader = androidx.compose.ui.graphics.RadialGradientShader(Offset(24f, 24f), 24f, listOf(Color.White, Color.White.copy(alpha = 0.92f), Color(0xFFE8F2FF).copy(alpha = 0.35f), Color.Transparent), listOf(0f, 0.38f, 0.66f, 1f))
        })
    }
}

private fun DrawScope.flake(f: Flake, t: Float) {
    val u = ((t + f.delay) / f.dur) % 1f
    val a = when { u < 0.08f -> u / 0.08f; u > 0.9f -> (1f - u) / 0.1f; else -> 1f } * 0.8f
    val c = Offset((f.x + f.drift * u + 0.02f * sin(u * f.wave * 3f + f.delay)) * size.width, u * size.height)
    val d = (f.r * 3.2f * density).toInt()
    drawImage(flakeImage, dstOffset = IntOffset((c.x - d / 2f).toInt(), (c.y - d / 2f).toInt()), dstSize = IntSize(d, d), alpha = a)
}

/** Уголёк со свечением: светлый, рыжий и остывающий красный. */
private val sparkImages by lazy {
    listOf(Color(0xFFFFE2A0) to Color(0xFFFFA136), Color(0xFFFFB04A) to Color(0xFFFF6A1A), Color(0xFFFF7A33) to Color(0xFFE0310C)).map { (core, glow) ->
        ImageBitmap(48, 48).also { img ->
            androidx.compose.ui.graphics.Canvas(img).drawCircle(Offset(24f, 24f), 24f, androidx.compose.ui.graphics.Paint().apply {
                shader = androidx.compose.ui.graphics.RadialGradientShader(Offset(24f, 24f), 24f, listOf(Color(0xFFFFF6DC), core, glow.copy(alpha = 0.42f), glow.copy(alpha = 0.12f), Color.Transparent), listOf(0f, 0.16f, 0.30f, 0.58f, 1f))
            })
        }
    }
}

private fun DrawScope.spark(s: Spark, t: Float) {
    val life = (t + s.delay) / s.dur
    val u = life % 1f
    // каждый раз поднимается в новом месте
    val x0 = (s.x + floor(life) * 0.381966f) % 1f
    val up = u * (1.25f - 0.25f * u)
    val x = (x0 + s.drift * u + 0.035f * sin(u * s.wave * 6f + s.delay) + 0.010f * sin(t * 3.1f + s.i)) * size.width
    val y = (1.02f - up * s.top * 1.02f) * size.height
    val a = smooth(u / 0.08f) * smooth((1f - u) / 0.35f) * (0.72f + 0.28f * sin(t * s.blink + s.i))
    val d = s.r * (1f - 0.45f * u) * 9f * density
    val img = sparkImages[if (u < 0.35f) 0 else if (u < 0.7f) 1 else 2]
    drawImage(img, dstOffset = IntOffset((x - d / 2).toInt(), (y - d / 2).toInt()), dstSize = IntSize(d.toInt(), d.toInt()), alpha = a.coerceIn(0f, 1f), blendMode = BlendMode.Plus)
}

private fun DrawScope.fly(f: Firefly, t: Float, dt: Float) {
    f.speed += if (t < f.boostUntil) (3.2f - f.speed) * minOf(1f, dt * 6.5f) else (1f - f.speed) * minOf(1f, dt * 0.85f)
    f.progress = (f.progress + dt / f.lap * f.speed) % 1f
    val p = loop(f.points, f.progress)
    f.pos = Offset(p.x * size.width, p.y * size.height)
    val since = t - f.burstAt
    val burst = when { since < 1.4f -> 0.85f + 0.15f * sin(since * 14f); since < 3.2f -> 1f - (since - 1.4f) / 1.8f; else -> 0f }.coerceIn(0f, 1f)
    val calm = 0.62f + 0.38f * sin(t * 0.9f + f.phase)
    val r = f.size * density * (1f + 1.4f * burst)
    val (c1, c2) = if (burst > 0f) BURSTS[f.theme] else Color(0xFFFFE58F) to Color(0xFFFFB142)
    val a = maxOf(calm, burst)
    val halo = r * (4.5f + 2.5f * burst)
    drawCircle(Brush.radialGradient(listOf(c2.copy(alpha = 0.55f * a), c2.copy(alpha = 0.14f * a), Color.Transparent), f.pos, halo), halo, f.pos)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFFBEB).copy(alpha = a), c1.copy(alpha = a)), f.pos, r), r, f.pos)
}

// ---------- Брызги тыквы, искры, комбо ----------

class Burst(val center: Offset, val splat: com.vladislavvest.pumpky.data.Splat, val golden: Boolean, val combo: Int, power: Int) {
    class Bit(val dx: Float, val dy: Float, val size: Float, val color: Color, val rot: Float, val dur: Float, val sq: Float)

    var start = -1f
    val pw = minOf(10, power + (combo - 1).coerceAtLeast(0) * 2)
    val bits = run {
        val n = 13 + (pw - 1) * 5
        val spread = splat.spread * (1 + (pw - 1) * 0.34f) * 0.72f
        val dur = splat.seconds + (pw - 1) * 0.08f
        List(n) { i ->
            val ang = 2 * PI.toFloat() * i / n + Random.nextFloat() * 0.55f - 0.275f
            val dist = spread * 0.58f + Random.nextFloat() * spread * 0.95f
            Bit(
                cos(ang) * dist, sin(ang) * dist - (6 + (pw - 1) * 2.2f),
                (if (i % 7 == 0) 8f else 8f + Random.nextFloat() * 11f) * (1 + (pw - 1) * 0.1f) * 0.8f,
                Color(if (i % 7 == 0) splat.accent else splat.colors[i % splat.colors.size]),
                Random.nextFloat() * 180f, dur + Random.nextFloat() * 0.6f - 0.3f, 0.72f + Random.nextFloat() * 0.28f,
            )
        }
    }
    val life = splat.seconds + 1.2f
}

/** Слой эффектов поверх всего. Рисует, только пока есть что рисовать. */
@Composable
fun BurstLayer(bursts: MutableList<Burst>, modifier: Modifier = Modifier) {
    if (bursts.isEmpty()) return
    val clock = rememberFxClock()
    LaunchedEffect(bursts.size) {
        while (bursts.isNotEmpty()) { kotlinx.coroutines.delay(500); val t = clock(); bursts.removeAll { it.start >= 0 && t - it.start > it.life } }
    }
    Canvas(modifier.fillMaxSize()) {
        val t = clock()
        bursts.forEach { b ->
            if (b.start < 0) b.start = t
            val dt = t - b.start
            b.bits.forEach { bit ->
                val u = dt / bit.dur
                if (u >= 1f) return@forEach
                val fly = 1f - (1f - (u / 0.18f).coerceAtMost(1f)).let { it * it * it }
                val sink = if (u > 0.18f) (u - 0.18f) / 0.82f * 12f else 0f
                val alpha = if (u < 0.65f) 0.97f else 0.97f * (1f - (u - 0.65f) / 0.35f)
                val r = bit.size * density / 2 * (0.3f + 0.7f * fly) * (if (u > 0.65f) 1f - 0.35f * (u - 0.65f) / 0.35f else 1f)
                val c = b.center + Offset(bit.dx * fly * density, (bit.dy * fly + sink) * density)
                rotate(bit.rot, c) { drawOval(bit.color.copy(alpha = alpha.coerceIn(0f, 1f)), Offset(c.x - r, c.y - r * bit.sq), Size(r * 2, r * 2 * bit.sq)) }
            }
            if (b.golden && dt < 1.4f) repeat(14) { i ->
                val e = 1f - (1f - dt / 1.4f).let { it * it }
                val a = i * 2 * PI.toFloat() / 14
                val d = (46f + (i * 37 % 30)) * density * e
                drawCircle(Color(0xFFFDE047).copy(alpha = 1f - dt / 1.4f), 3.4f * density * (1.1f - e * 0.8f), b.center + Offset(cos(a) * d, sin(a) * d))
            }
        }
    }
}

@Composable
private fun rememberFxClock(): () -> Float {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { var s = 0L; while (true) withFrameNanos { if (s == 0L) s = it; t = (it - s) / 1e9f } }
    return { t }
}

// ---------- Летучие мыши и привидение ----------

private val BAT_L = "M17 9 C12 2 6 2 0 6 C4 7 5 10 4 13 C8 10 12 11 15 12 Z"
private val BAT_R = "M17 9 C22 2 28 2 34 6 C30 7 29 10 30 13 C26 10 22 11 19 12 Z"

/** Стая летучих мышей: цель достигнута или лопнула последняя тыква. */
@Composable
fun Bats(onDone: () -> Unit) {
    val clock = rememberFxClock()
    val wings = remember { listOf(BAT_L, BAT_R).map { Shape(it, 0xFF0B0F1A, 0x668EA2C4, 0.7f) }.pieces() }
    val bats = remember { List(8) { floatArrayOf(Random.nextFloat() * 0.25f + 0.62f, 0.3f + Random.nextFloat() * 0.4f, 0.2f + Random.nextFloat() * 0.25f, 1.3f + Random.nextFloat() * 1.1f, it * 0.18f + Random.nextFloat() * 0.2f) } }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(6000); onDone() }
    Canvas(Modifier.fillMaxSize()) {
        val t = clock()
        bats.forEach { (y0, x1, y1, sc, delay) ->
            val u = (t - delay) / 3.8f
            if (u <= 0f || u >= 1f) return@forEach
            val v = 1 - u
            val x = (v * v * -0.15f + 2 * v * u * x1 + u * u * 1.2f) * size.width
            val y = (v * v * y0 + 2 * v * u * y1 + u * u * -0.08f) * size.height
            val flap = 0.3f + 0.7f * cos(t * 17f + delay * 9)
            translate(x, y) {
                scale(sc * density, sc * density, Offset.Zero) {
                    scale(1f, flap, Offset(17f, 9f)) { drawPieces(wings) }
                    drawOval(Color(0xFF111827), Offset(14f, 6f), Size(6f, 8f))
                    drawCircle(Color(0xFFF87171), 0.8f, Offset(16f, 8.5f)); drawCircle(Color(0xFFF87171), 0.8f, Offset(18f, 8.5f))
                }
            }
        }
    }
}

private operator fun FloatArray.component5() = this[4]

/** Ход прихода: обычно идёт сам, но если кошка заметила призрака, он замирает, а потом удирает. */
private class Visit(private val start: Float) {
    var u = 0f; private set
    var flee = 0f; private set
    var over = false; private set
    private var last = start
    private var held = 0f

    fun step(t: Float, seconds: Float): Float {
        val dt = (t - last).coerceIn(0f, 0.25f)
        last = t
        if (Meeting.scared) {
            flee += dt / 1.7f
            if (flee >= 1f) over = true
            return u
        }
        // к кошке, которая так и не зашипела, призрак не привязан навсегда
        if (Meeting.noticed && u >= HOLD && held < 8f) held += dt else u += dt / seconds
        Meeting.near = u in 0.14f..HOLD
        if (u >= 1f) over = true
        return u
    }

    private companion object { const val HOLD = 0.58f }
}

@Composable
private fun GhostVisit(ghost: Ghost, clock: () -> Float, onDone: () -> Unit) {
    val on = remember { Visit(clock()) }
    LaunchedEffect(Unit) {
        val sfx = PumpkyApp.instance.sfx
        sfx.ghost()
        var roared = ghost.haunt != Haunt.LUNGE
        while (!on.over) {
            delay(50)
            if (!roared && on.u > 0.64f) { roared = true; sfx.ghost() }
        }
        onDone()
    }
    DisposableEffect(Unit) { Meeting.reset(); onDispose { Meeting.reset() } }
    Canvas(Modifier.fillMaxSize()) {
        val t = clock()
        val u = on.step(t, ghost.haunt.seconds)
        if (on.over) return@Canvas
        ghost.run { draw(u, t, on.flee) }
    }
}

@Composable
fun rememberBursts() = remember { mutableStateListOf<Burst>() }
