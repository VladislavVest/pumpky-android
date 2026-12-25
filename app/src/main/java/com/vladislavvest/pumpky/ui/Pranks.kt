package com.vladislavvest.pumpky.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.Jokes
import com.vladislavvest.pumpky.data.Paper
import com.vladislavvest.pumpky.tr
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Приколы, которые живут на любой поляне. Кому что делать, экраны узнают отсюда. */
object Pranks {
    /** Позвали ворона, тряхнули телефон, пробила полночь, ворон идёт за шапкой: растёт на каждый раз. */
    var courier by mutableIntStateOf(0)
    var shaken by mutableIntStateOf(0)
    var midnight by mutableIntStateOf(0)
    var steal by mutableIntStateOf(0)
    var ghost by mutableIntStateOf(0)
    /** Тыква, оставшаяся без шапки. */
    var hatless by mutableStateOf<Int?>(null)
    /** Проверяем паутину: эта тыква будто забыта. */
    var dusty by mutableStateOf<Int?>(null)
    var grumble by mutableIntStateOf(0)
    /** Проверяем шапку: показать тыквы новогодними, что бы ни было выбрано. */
    var santa by mutableStateOf(false)

    /** Что ответить на название задачи. */
    enum class Word { BOO, CAT, CROWBOX }

    fun word(title: String): Word? = when (title.trim().trim('!', '.', '?').lowercase()) {
        "бу", "boo" -> Word.BOO
        "кот", "котик", "кошка", "cat", "kitty" -> Word.CAT
        "crowbox", "кроубокс" -> Word.CROWBOX
        else -> null
    }

    // ---------- Проверка приколов. В меню её нет, пока не откроют: номер версии внизу меню и пароль ----------

    /** [look] — на какой поляне показать, null — на той, что открыта. [zen] — без карточек. */
    class Test(val look: String?, val name: String, val zen: Boolean, val run: (Living?, Float, Stage) -> Unit)

    const val PASSWORD = "1031"
    var test by mutableStateOf<Test?>(null)
    var again by mutableIntStateOf(0)

    fun everywhere(): List<Test> {
        val game = PumpkyApp.instance.game
        return listOf(
            Test(null, tr("Вихрь листьев (потрясти телефон)", "Whirl of leaves (shake the phone)"), true) { _, _, _ -> shaken++ },
            Test(null, tr("Полночь: 12 ударов", "Midnight: 12 strikes"), true) { _, _, _ -> midnight++ },
            Test(null, tr("Дело «Бу»", "A task named «Boo»"), false) { _, _, s -> game.state.pumpkins.firstOrNull { !it.popped }?.let { game.react(it.id, Word.BOO) } ?: s.say(needPumpkin()) },
            Test(null, tr("Дело «Кот»", "A task named «Cat»"), true) { _, _, _ -> game.react(0, Word.CAT) },
            Test(null, tr("Ворон со скриншотом (поймай его)", "The raven with a screenshot (catch it)"), true) { _, _, _ -> game.react(0, Word.CROWBOX) },
            Test(null, tr("Кошка охотится на светлячка", "The cat hunts a firefly"), true) { _, _, _ -> CatHunt.call() },
            Test(null, tr("Скриншот ворона сразу", "The raven's screenshot right away"), true) { _, _, _ -> shot = Postcard.next() },
            Test(null, tr("Шутка за лопнутую тыкву", "A joke for a popped pumpkin"), false) { _, _, s -> s.say(Jokes.next(Jokes.Kind.POP)) },
            Test(null, tr("Лесная газета", "The forest newspaper"), true) { _, _, _ -> paper = game.samplePaper() },
            Test(null, tr("Светлячки пишут «привет»", "Fireflies spell «hi»"), true) { _, _, _ -> hello++ },
            Test(null, tr("Кошка показывает на луну", "The cat points at the moon"), true) { _, _, _ -> CatHint.asked = true; CatWish.now = true },
            Test(null, tr("Кошка даёт подсказку", "The cat gives a hint"), true) { _, _, _ -> CatHint.tell = true; CatWish.now = true },
            Test(null, tr("Кошка говорит про луну", "The cat talks about the moon"), true) { _, _, _ -> CatHint.moon = true; CatWish.now = true },
            Test(null, tr("Кошка несёт подарок (ткни в мышку)", "The cat brings a gift (tap the mouse)"), true) { _, _, _ -> CatGift.due = true },
            Test(null, tr("Падающая звезда (успей нажать)", "Shooting star (tap it in time)"), true) { _, _, _ -> star++ },
            Test(null, tr("Новогодний салют и колпак", "New Year fireworks and the hat"), true) { _, _, _ -> CatHat.forced = true; CatWish.now = true; salute++ },
            Test(null, tr("Забытая тыква ворчит", "A forgotten pumpkin grumbles"), false) { _, _, s -> game.state.pumpkins.firstOrNull { !it.popped }?.let { dusty = null; dusty = it.id; grumble++ } ?: s.say(needPumpkin()) },
            Test(null, tr("Призрак", "A ghost"), true) { _, _, _ -> ghost++ },
            Test(null, tr("Ворон крадёт шапку у тыквы", "The raven steals a pumpkin's hat"), false) { _, _, s -> if (game.state.pumpkins.any { !it.popped }) { santa = true; steal++ } else s.say(needPumpkin()) },
            Test(null, tr("Карточка «Нравится Pumpky?»", "The «Enjoying Pumpky?» card"), false) { _, _, _ -> card = Card.SUPPORT },
            Test(null, tr("Подсказка для Xiaomi", "The Xiaomi hint"), false) { _, _, _ -> card = Card.BATTERY },
        )
    }

    /** Окна, которые сами появляются редко. */
    enum class Card { SUPPORT, BATTERY }
    var card by mutableStateOf<Card?>(null)
    /** Скриншот, который принёс ворон. */
    var shot by mutableStateOf<Postcard?>(null)
    /** Предсказание из-под двери и газета, раскрытые на весь экран. */
    var note by mutableStateOf<String?>(null)
    var paper by mutableStateOf<Paper?>(null)
    /** Летит звезда; салют; поймали звезду и загадывают. */
    var star by mutableIntStateOf(0)
    var salute by mutableIntStateOf(0)
    var wish by mutableStateOf(false)
    /** Светлячки здороваются; кошка показывает на луну: луна в это время мигает. */
    var hello by mutableIntStateOf(0)
    var moonHint by mutableStateOf(false)

    private fun needPumpkin() = tr("Сначала посади тыкву", "Plant a pumpkin first")
}

/** Телефон потрясли — [onShake]. Датчик включён, только пока поляна на экране. */
@Composable
fun ShakeListener(onShake: () -> Unit) {
    val ctx = LocalContext.current
    val act by rememberUpdatedState(onShake)
    LifecycleResumeEffect(Unit) {
        val man = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = man?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            private var jolts = listOf<Long>()
            private var quietUntil = 0L
            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
            override fun onSensorChanged(e: SensorEvent) {
                val g = sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]) - SensorManager.GRAVITY_EARTH
                if (abs(g) < 11f) return
                val now = SystemClock.elapsedRealtime()
                if (now < quietUntil || jolts.isNotEmpty() && now - jolts.last() < 90) return
                // один толчок бывает и в кармане, нужны четыре за секунду
                jolts = jolts.filter { now - it < 1_100 } + now
                if (jolts.size >= 4) { jolts = emptyList(); quietUntil = now + 7_000; act() }
            }
        }
        if (sensor != null) man.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onPauseOrDispose { man?.unregisterListener(listener) }
    }
}

/** Ровно в полночь, если лес на экране. */
@Composable
fun MidnightWatch() {
    LaunchedEffect(Unit) {
        while (true) {
            val now = LocalDateTime.now()
            val next = now.toLocalDate().plusDays(1).atStartOfDay()
            val left = Duration.between(now, next).toMillis()
            // часы могли перевести, поэтому сверяемся раз в минуту
            if (left > 60_000) { delay(50_000); continue }
            delay(left)
            if (PumpkyApp.instance.foreground && LocalDateTime.now().hour == 0) Pranks.midnight++
            delay(5_000)
        }
    }
}

const val BELLS = 12
const val BELL_GAP = 2.4f

/** Сила вспышки луны через [s] секунд после первого удара. */
fun toll(s: Float): Float {
    if (s < 0f || s > BELLS * BELL_GAP + 1f) return 0f
    val n = (s / BELL_GAP).toInt().coerceAtMost(BELLS - 1)
    val v = s - n * BELL_GAP
    return smooth(v / 0.12f) * (1f - smooth((v - 0.12f) / 1.7f))
}

const val WHIRL = 8f
private val LEAVES = Random(4).let { r -> List(40) { Triple(r.nextFloat(), (it + r.nextFloat()) / 40f, r.nextFloat()) } }

/** Листья взмывают с земли, кружатся вихрем и укладываются обратно. */
fun DrawScope.whirl(s: Float) {
    if (s !in 0f..WHIRL) return
    val up = smooth(s / 1.3f) * (1f - smooth((s - 3.4f) / 2.6f))
    val fade = smooth(s / 0.4f) * (1f - smooth((s - WHIRL + 1.5f) / 1.5f))
    val eye = size.width * (0.5f + 0.13f * sin(s * 1.1f))
    LEAVES.forEachIndexed { i, (a, b, c) ->
        val high = 0.08f + 0.80f * b
        val ang = c * 6.28f + s * (4.2f + 1.6f * (1f - b)) * (0.4f + 0.6f * up)
        val r = size.width * (0.09f + 0.34f * high)
        val rest = Offset(size.width * (0.02f + 0.96f * a), size.height * (0.82f + 0.16f * c))
        // падая, покачиваются
        val sway = size.width * 0.04f * sin(s * 3f + i) * up * (1f - up) * 4f
        val x = rest.x + (eye + r * cos(ang) - rest.x) * up + sway
        val y = rest.y + (size.height * (0.92f - high) + size.width * 0.07f * sin(ang) - rest.y) * up
        val near = 0.85f + 0.25f * sin(ang) * up
        translate(x, y) {
            rotate(i * 50f + 260f * s * up + 30f * sin(s * 2f + i), Offset.Zero) {
                scale(1f - 0.6f * up * abs(cos(s * 6f + i)), 1f, Offset.Zero) { leafPicture(i, (24f + 12f * a) * near * density, fade) }
            }
        }
    }
}

/** Ворон прилетает к новогодней тыкве, снимает шапку, улетает с ней и потом возвращает. [target] — где тыква на экране. */
@Composable
fun HatThief(id: Int, target: () -> Rect?, onDone: () -> Unit) {
    val res = LocalContext.current.resources
    val fly = remember { ravenWings(res) }
    val loot = remember { BitmapFactory.decodeResource(res, R.drawable.folk_raven_hat) }
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    val mesh = remember { FloatArray(7 * 7 * 2) }
    val side = remember { if (Random.nextBoolean()) 1f else -1f }
    val clock = rememberForestClock()
    val from = remember { clock() }
    LaunchedEffect(Unit) {
        val sfx = PumpkyApp.instance.sfx
        sfx.caw(0.7f)
        delay((GRAB * 1000).toLong())
        Pranks.hatless = id; delay(300); sfx.caw()
        delay(((BACK - GRAB) * 1000).toLong() - 300)
        sfx.caw(0.6f)
        delay(((DROP - BACK) * 1000).toLong())
        Pranks.hatless = null
        delay(((END - DROP) * 1000).toLong())
        onDone()
    }
    DisposableEffect(Unit) { onDispose { Pranks.hatless = null; Pranks.santa = false } }
    Canvas(Modifier.fillMaxSize()) {
        val t = clock()
        val s = t - from
        val box = target() ?: return@Canvas
        val hat = Offset(box.center.x, box.top + box.height * 0.22f)
        // [u] 0 — у шапки, 1 — за краем экрана
        fun place(u: Float, dir: Float): Offset {
            val out = Offset(if (dir > 0) size.width * 1.25f else -size.width * 0.25f, minOf(hat.y - size.height * 0.10f, size.height * 0.12f))
            return Offset(hat.x + (out.x - hat.x) * u, hat.y + (out.y - hat.y) * u * u - size.height * 0.05f * sin(u * PI.toFloat()))
        }
        val k = 0.62f * density
        fun empty(u: Float, dir: Float, left: Boolean) { val c = place(u, dir); raven(fly, Offset(c.x, c.y - 26f * density), k, t * 12f, left, -6f, 1f) }
        fun laden(u: Float, dir: Float, left: Boolean) {
            val c = place(u, dir); val z = 0.36f * density
            val f = sin(t * 15f)
            for (j in 0..6) for (i in 0..6) {
                val x = loot.width * i / 6f; val y = loot.height * j / 6f
                val wing = smooth((150f - y) / 130f)
                val n = 2 * (j * 7 + i)
                mesh[n] = x + 10f * f * wing
                mesh[n + 1] = y + 62f * f * wing + if (x > 170f && y > 170f) 5f * sin(t * 7f) else 0f
            }
            // шапка на картинке в точке (250, 225)
            drawIntoCanvas {
                val g = it.nativeCanvas
                g.save(); g.translate(c.x, c.y); g.scale(if (left) -z else z, z); g.translate(-250f, -225f)
                g.drawBitmapMesh(loot, 6, 6, mesh, 0, null, 0, paint)
                g.restore()
            }
        }
        when {
            s < GRAB -> empty(1f - smoothOut(s / GRAB), -side, side < 0)
            s < GRAB + 2f -> laden(((s - GRAB) / 2f).let { it * it }, side, side < 0)
            s < BACK -> Unit
            s < DROP -> laden(1f - smoothOut((s - BACK) / (DROP - BACK)), side, side > 0)
            s < END -> empty(((s - DROP) / (END - DROP)).let { it * it }, -side, side > 0)
        }
    }
}

private fun smoothOut(u: Float) = 1f - (1f - u.coerceIn(0f, 1f)).let { it * it }

private const val GRAB = 1.8f
private const val BACK = 12f
private const val DROP = 14f
private const val END = 16f
