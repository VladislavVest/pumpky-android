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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.data.Shape
import com.vladislavvest.pumpky.tr
import kotlinx.coroutines.delay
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

private const val OUT = 0x808EA2C4
private val TAIL = Shape("M10 22 C2 18 0 8 6 4", stroke = 0xFF0B0F1A, width = 4f)
private val BODY = listOf(
    Shape("M10 25 A20 10 0 1 0 50 25 A20 10 0 1 0 10 25 Z", 0xFF0B0F1A, OUT, 0.8f),
    Shape("M48 12 L49 3 L55 10 Z M56 10 L61 3 L62 12 Z", 0xFF0B0F1A, OUT, 0.8f),
    Shape("M45 18 A9 9 0 1 0 63 18 A9 9 0 1 0 45 18 Z", 0xFF0B0F1A, OUT, 0.8f),
    Shape("M30 20 C38 17 44 16 50 20 L48 30 L32 32 Z", 0xFF0B0F1A),
)

/** Котик время от времени гуляет по низу экрана. Погладь — сядет и замурлычет. */
@Composable
fun GardenCat(modifier: Modifier = Modifier, startNow: Boolean = false) {
    val app = PumpkyApp.instance
    val ctx = LocalContext.current
    var walking by remember { mutableStateOf(startNow) }
    var trips by remember { mutableIntStateOf(0) }
    LaunchedEffect(trips) {
        if (!walking) { delay(if (trips == 0) 25_000L + Random.nextLong(30_000) else 180_000L + Random.nextLong(180_000)); walking = true }
    }
    if (!walking) return
    var x by remember { mutableFloatStateOf(0f) } // 0..1 дорога через экран
    var step by remember { mutableFloatStateOf(0f) }
    var sitUntil by remember { mutableFloatStateOf(0f) }
    var hint by remember { mutableStateOf(false) }
    val sitting = step < sitUntil
    LaunchedEffect(Unit) {
        var last = 0L
        while (x < 1f) withFrameNanos { n ->
            val dt = if (last == 0L) 0f else ((n - last) / 1e9f).coerceAtMost(0.1f)
            last = n
            step += dt
            if (step >= sitUntil) x += dt / 24f
        }
        walking = false; trips++
    }
    val tail = remember { listOf(TAIL).pieces() }
    val body = remember { BODY.pieces() }
    BoxWithConstraints(modifier.fillMaxWidth().height(96.dp)) {
        val w = constraints.maxWidth
        Box(
            Modifier.align(Alignment.BottomStart)
                .offset { val cw = 82.dp.roundToPx(); IntOffset((-cw + (w + cw) * x).toInt(), 0) }
                .size(82.dp, 52.dp)
                .clickable(remember { MutableInteractionSource() }, null, enabled = !sitting) {
                    hint = CatMood.pet()
                    sitUntil = step + if (hint) 3.6f else 2.2f
                    app.sfx.purr()
                }
        ) {
            Canvas(Modifier.size(82.dp, 52.dp)) {
                scale(size.width / 74f, size.width / 74f, Offset.Zero) {
                    rotate(11f * sin(step * 2.2f), Offset(10f, 22f)) { drawPieces(tail) }
                    listOf(Offset(16f, 32f) to 1f, Offset(24f, 33f) to -1f, Offset(38f, 33f) to 1f, Offset(45f, 31f) to -1f).forEach { (o, d) ->
                        rotate(if (sitting) 0f else 14f * d * sin(step * 6.3f), o) {
                            drawLine(Color(0xFF0B0F1A), o, Offset(o.x, 44f), 4f, androidx.compose.ui.graphics.StrokeCap.Round)
                        }
                    }
                    drawPieces(body)
                    if (sitting) { // жмурится
                        drawLine(Color(0xFFFACC15), Offset(50.3f, 17f), Offset(53.4f, 17f), 1.1f); drawLine(Color(0xFFFACC15), Offset(55.6f, 17f), Offset(58.8f, 17f), 1.1f)
                    } else { drawCircle(Color(0xFFFACC15), 1.4f, Offset(52f, 17f)); drawCircle(Color(0xFFFACC15), 1.6f, Offset(57f, 17f)) }
                }
            }
            if (sitting && !hint) repeat(3) { i ->
                val u = ((step - (sitUntil - 2.2f) - i * 0.2f) / 1.6f)
                if (u in 0f..1f) Text("❤", Modifier.offset((44 + i * 10).dp, (-8 - 34 * u).dp), color = Color(0xFFFB7185).copy(alpha = if (u < 0.2f) u * 5 else 1f - (u - 0.2f) / 0.8f), fontSize = 15.sp)
            }
        }
        if (sitting && hint) {
            val shape = RoundedCornerShape(50)
            Text(
                tr("Поддержи автора 🧡", "Support the author 🧡"), color = Color(0xFFFDBA74), style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 56.dp).clip(shape).background(Color(0xE0140C06))
                    .border(1.dp, Color(0xB3FB923C), shape).clickable { PumpkyApp.open(ctx, PumpkyApp.SUPPORT_URL) }.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}
