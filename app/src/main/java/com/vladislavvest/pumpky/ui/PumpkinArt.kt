package com.vladislavvest.pumpky.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import com.vladislavvest.pumpky.data.Pumpkin
import com.vladislavvest.pumpky.data.Shape
import com.vladislavvest.pumpky.data.Skin

/** Контур, разобранный один раз. */
class Piece(val path: Path, val fill: Color?, val stroke: Color?, val width: Float)

fun List<Shape>.pieces(tint: (Color) -> Color = { it }): List<Piece> = map {
    Piece(PathParser().parsePathString(it.path).toPath(), it.fill?.let(::Color)?.let(tint), it.stroke?.let(::Color)?.let(tint), it.width)
}

fun DrawScope.drawPieces(list: List<Piece>) = list.forEach { p ->
    p.fill?.let { drawPath(p.path, it) }
    p.stroke?.let { drawPath(p.path, it, style = Stroke(p.width, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
}

/** Лёгкий сдвиг оттенка: тыквы на поляне чуть разные. */
private fun Color.hue(deg: Int): Color {
    if (deg == 0) return this
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV((red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt(), hsv)
    return Color.hsv((hsv[0] + deg + 360) % 360, hsv[1], hsv[2], alpha)
}

/** Золотая тыква: тот же рисунок, только оттенки золота по яркости. */
private fun Color.gold(): Color {
    val l = 0.299f * red + 0.587f * green + 0.114f * blue
    return Color(red = (0.62f + l * 0.55f).coerceAtMost(1f), green = (0.40f + l * 0.66f).coerceAtMost(1f), blue = (0.02f + l * 0.42f).coerceAtMost(1f), alpha = alpha)
}

/**
 * Тыква на карточке. [grow] 0..1 — насколько выросла за работу, [candle] — внутри горит свечка,
 * [glow] 0..1 — дыхание света, пока таймер идёт.
 */
@Composable
fun PumpkinPicture(p: Pumpkin, skin: Skin, grow: Float, candle: Boolean, modifier: Modifier = Modifier, angle: () -> Float = { 0f }, glow: () -> Float = { 0f }) {
    val pieces = remember(skin.id, p.hue, p.popped, p.golden) {
        (if (p.popped) skin.broken else skin.intact).pieces { c -> if (p.golden) c.gold() else if (p.popped) c else c.hue(p.hue) }
    }
    Canvas(modifier) {
        val vw = if (p.popped) 64f else skin.w
        val vh = if (p.popped) 56f else skin.h
        if (p.popped) p.stainColor?.let { stain(Color(it), p.stainRot, p.stainScale) }
        val g = glow()
        if (!p.popped && (g > 0f || p.golden)) {
            val c = if (p.golden) Color(0xFFFACC15) else Color(0xFFFFB142)
            val a = if (g > 0f) 0.28f + 0.3f * g else 0.3f
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = a), Color.Transparent), center, size.minDimension * 0.62f), size.minDimension * 0.62f)
        }
        val k = minOf(size.width / vw, size.height / vh) * 0.92f * p.scale * (1f + 0.14f * grow)
        rotate(if (p.popped) 0f else angle(), Offset(center.x, size.height * 0.85f)) {
            translate(center.x - vw * k / 2, center.y - vh * k / 2) {
                scale(k, k, Offset.Zero) {
                    drawPieces(pieces)
                    if (candle && !p.popped) {
                        val c = Offset(vw / 2, vh * 0.6f)
                        val r = 15f + 3f * g
                        drawCircle(
                            Brush.radialGradient(0f to Color(0xF2FFF7C8), 0.4f to Color(0x99FDBA74), 1f to Color.Transparent, center = c, radius = r),
                            r, c, blendMode = BlendMode.Screen,
                        )
                    }
                }
            }
        }
    }
}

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
