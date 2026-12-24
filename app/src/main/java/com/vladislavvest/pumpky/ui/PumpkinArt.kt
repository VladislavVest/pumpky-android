package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vladislavvest.pumpky.data.Pumpkin
import com.vladislavvest.pumpky.data.Shape
import com.vladislavvest.pumpky.data.Skin
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Контур, разобранный один раз. */
class Piece(val path: Path, val fill: Color?, val stroke: Color?, val width: Float)

fun List<Shape>.pieces(tint: (Color) -> Color = { it }): List<Piece> = map {
    Piece(PathParser().parsePathString(it.path).toPath(), it.fill?.let(::Color)?.let(tint), it.stroke?.let(::Color)?.let(tint), it.width)
}

fun DrawScope.drawPieces(list: List<Piece>) = list.forEach { p ->
    p.fill?.let { drawPath(p.path, it) }
    p.stroke?.let { drawPath(p.path, it, style = Stroke(p.width, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
}

/** Картинки скинов: каждую открываем один раз, когда она впервые понадобилась. */
private val pictures = HashMap<Int, ImageBitmap>()
private fun picture(res: Resources, id: Int) = pictures.getOrPut(id) { BitmapFactory.decodeResource(res, id).asImageBitmap() }

/** Лёгкий сдвиг оттенка: тыквы на поляне чуть разные. */
private fun hue(deg: Int): ColorFilter? {
    if (deg == 0) return null
    val a = deg * PI.toFloat() / 180f
    val c = cos(a); val s = sin(a)
    val r = 0.213f; val g = 0.715f; val b = 0.072f
    return ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        r + c * (1 - r) - s * r, g - c * g - s * g, b - c * b + s * (1 - b), 0f, 0f,
        r - c * r + s * 0.143f, g + c * (1 - g) + s * 0.140f, b - c * b - s * 0.283f, 0f, 0f,
        r - c * r - s * (1 - r), g - c * g + s * g, b + c * (1 - b) + s * b, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )))
}

/** Золотая тыква: тот же рисунок, отлитый в золоте. */
private val GOLD = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    0.62f, 1.20f, 0.24f, 0f, 34f,
    0.44f, 0.86f, 0.17f, 0f, 12f,
    0.10f, 0.22f, 0.05f, 0f, 0f,
    0f, 0f, 0f, 1f, 0f,
)))

/**
 * Тыква на карточке. [grow] 0..1 — насколько выросла за работу, [candle] — внутри горит свечка,
 * [glow] 0..1 — дыхание света, пока таймер идёт.
 */
@Composable
fun PumpkinPicture(p: Pumpkin, skin: Skin, grow: Float, candle: Boolean, modifier: Modifier = Modifier, angle: () -> Float = { 0f }, glow: () -> Float = { 0f }) {
    val res = LocalContext.current.resources
    val image = remember(skin.id, p.popped) { picture(res, if (p.popped) skin.broken else skin.intact) }
    val filter = remember(p.hue, p.golden) { if (p.golden) GOLD else hue(p.hue) }
    Canvas(modifier) {
        if (p.popped) p.stainColor?.let { stain(Color(it), p.stainRot, p.stainScale) }
        val g = glow()
        if (!p.popped && (g > 0f || p.golden)) {
            val c = if (p.golden) Color(0xFFFACC15) else Color(0xFFFFB142)
            val a = if (g > 0f) 0.28f + 0.3f * g else 0.3f
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = a), Color.Transparent), center, size.minDimension * 0.62f), size.minDimension * 0.62f)
        }
        // тыква стоит на земле и растёт вверх; шапка и хвостик могут выйти за край
        val k = minOf(size.width / FIT, size.height / FIT) * p.scale * (1f + 0.14f * grow)
        val ground = Offset(center.x, size.height * 0.95f)
        rotate(if (p.popped) 0f else angle(), ground) {
            drawImage(
                image, dstOffset = IntOffset((ground.x - image.width * k / 2).toInt(), (ground.y - BASE * k).toInt()),
                dstSize = IntSize((image.width * k).toInt(), (image.height * k).toInt()), colorFilter = filter, filterQuality = FilterQuality.Medium,
            )
            if (candle && !p.popped) {
                val c = Offset(ground.x, ground.y - 88f * k)
                val r = (72f + 14f * g) * k
                drawCircle(Brush.radialGradient(0f to Color(0xCCFFF1B0), 0.4f to Color(0x80FDA54A), 1f to Color.Transparent, center = c, radius = r), r, c, blendMode = BlendMode.Screen)
            }
        }
    }
}

/** На картинке скина: сколько пикселей занимает сама тыква и где под ней земля. */
private const val FIT = 252f
private const val BASE = 268f

/** Пятно от брызг под лопнутой тыквой. */
private fun DrawScope.stain(c: Color, rot: Float, sc: Float) {
    val col = c.copy(alpha = 0.42f)
    val w = size.width * 1.25f * sc
    val h = size.height * 0.5f * sc
    val o = Offset(center.x, size.height * 0.8f)
    rotate(rot * 0.5f, o) {
        fun blob(x: Float, y: Float, rx: Float, ry: Float) =
            drawOval(col, Offset(o.x + (x - 0.5f) * w - rx * w, o.y + (y - 0.5f) * h - ry * h), Size(rx * w * 2, ry * h * 2))
        blob(0.5f, 0.55f, 0.26f, 0.3f); blob(0.18f, 0.6f, 0.1f, 0.17f); blob(0.82f, 0.52f, 0.09f, 0.15f)
        blob(0.05f, 0.3f, 0.035f, 0.1f); blob(0.95f, 0.28f, 0.03f, 0.08f); blob(0.32f, 0.08f, 0.022f, 0.06f); blob(0.7f, 0.98f, 0.022f, 0.06f)
    }
}
