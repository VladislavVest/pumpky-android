package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vladislavvest.pumpky.R
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private const val FRAME = 200
private var wings: ImageBitmap? = null

/** Летящий ворон из восьми кадров, общий для всех сцен. */
internal fun ravenWings(res: Resources): ImageBitmap = wings ?: BitmapFactory.decodeResource(res, R.drawable.raven_fly).asImageBitmap().also { wings = it }

internal fun DrawScope.raven(fly: ImageBitmap, c: Offset, k: Float, phase: Float, left: Boolean, tilt: Float, alpha: Float) {
    val n = ((phase % 8f) + 8f).toInt() % 8
    val d = (FRAME * k).toInt()
    scale(if (left) -1f else 1f, 1f, c) {
        rotate(tilt, c) {
            drawImage(fly, IntOffset(n % 4 * FRAME, n / 4 * FRAME), IntSize(FRAME, FRAME), IntOffset((c.x - d / 2f).toInt(), (c.y - d / 2f).toInt()), IntSize(d, d), alpha = alpha)
        }
    }
}

/**
 * Ворон из Crowbox со скриншотом в клюве. На поляне с воронами прилетает сам, на остальных — когда позовут ([call]).
 * Время до него идёт, только пока поляна на экране: из меню его не пропустишь.
 */
class Courier(res: Resources) {
    private val fly = ravenWings(res)
    private var wait = FIRST_WAIT
    private var flight = -1f
    private var side = if (Random.nextBoolean()) 1 else -1
    private var high = 0.3f
    private var called = false
    private var caught = false
    private var fall = -1f
    private var fallFrom = Offset.Zero
    private var last = -1f
    private var asked = false

    /** Где он сейчас на экране, null — не летит. */
    var at: Offset? = null
        private set

    fun call() { if (flight < 0f) { asked = true; wait = 1.7f; called = false } }

    fun catch(stage: Stage) {
        if (caught || at == null) return
        caught = true; fall = 0f; fallFrom = at!!; at = null
        stage.sfx.caw(); stage.sfx.wings(); stage.achieve("crowbox_hello"); stage.bump("raven")
        // скриншот падает прямо к тебе и раскрывается
        stage.after(750) { Pranks.shot = Postcard.next() }
    }

    /** [own] — здесь его дом, прилетает без приглашения. */
    fun DrawScope.draw(t: Float, stage: Stage, own: Boolean, unit: Float) {
        val dt = if (last < 0f) 0f else (t - last).coerceIn(0f, 0.1f)
        last = t
        val k = 0.9f * unit
        if (flight < 0f) {
            if (own || asked) {
                wait -= dt
                // сначала слышно, потом видно
                if (wait < 1.7f && !called) { called = true; stage.sfx.caw(0.9f); stage.after(650) { stage.sfx.caw(0.7f) } }
                if (wait <= 0f) { flight = 0f; asked = false; caught = false; high = 0.20f + Random.nextFloat() * 0.34f; stage.sfx.wings() }
            }
        } else {
            flight += dt
            val u = flight / SECONDS
            if (u >= 1f) {
                at = null; flight = -1f; called = false; side = -side
                // поймали — вернётся не скоро, пропустили — скоро попробует ещё раз
                wait = if (caught) 70f + Random.nextFloat() * 50f else 14f + Random.nextFloat() * 10f
            } else {
                // над серединой экрана ворон зависает подольше: так его легче поймать
                val way = u + 0.11f * sin(u * 2 * PI.toFloat())
                val c = Offset(size.width * (-0.2f + 1.4f * (if (side > 0) way else 1f - way)), size.height * (high + 0.035f * sin(u * 9f)))
                if (!caught) {
                    at = c
                    val halo = 120f * k
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB45A).copy(alpha = 0.30f + 0.10f * sin(t * 5f)), Color.Transparent), c, halo), halo, c)
                }
                raven(fly, c, k, t * 11f, side < 0, -4f, 1f)
                if (!caught) card(Offset(c.x + side * 66f * k, c.y + 6f * k), k, 14f * sin(t * 4f) - side * 10f, 1f)
            }
        }
        // поймали: скриншот падает, кружась
        if (fall in 0f..0.9f) {
            fall += dt
            val go = smooth(fall / 0.8f)
            val from = Offset(fallFrom.x + side * 66f * k, fallFrom.y)
            card(Offset(from.x + (center.x - from.x) * go, from.y + (size.height * 0.40f - from.y) * go + 50f * unit * sin(go * PI.toFloat())), k * (1f + 2.6f * go), 360f * go, 1f - smooth((fall - 0.7f) / 0.2f))
        }
    }

    /** Маленький скриншот: шапка, картинка и строчки. [c] — за что держит клюв. */
    private fun DrawScope.card(c: Offset, k: Float, tilt: Float, alpha: Float) {
        val w = 44f * k; val h = 76f * k
        rotate(tilt, c) {
            val o = Offset(c.x - w / 2, c.y - 2f * k)
            val r = CornerRadius(5f * k)
            drawRoundRect(Color(0xFFF7EFE2).copy(alpha = alpha), o, Size(w, h), r)
            drawRoundRect(Color(0xFFFF9F43).copy(alpha = alpha), Offset(o.x + 4 * k, o.y + 5 * k), Size(w - 8 * k, 7 * k), CornerRadius(2 * k))
            drawRoundRect(Color(0xFF5B7FA6).copy(alpha = alpha), Offset(o.x + 4 * k, o.y + 16 * k), Size(w - 8 * k, 28 * k), CornerRadius(2 * k))
            drawCircle(Color(0xFFFFE08A).copy(alpha = alpha), 5 * k, Offset(o.x + w * 0.7f, o.y + 25 * k))
            repeat(3) { drawRoundRect(Color(0xFF8A7F78).copy(alpha = alpha), Offset(o.x + 4 * k, o.y + (50 + it * 8) * k), Size((w - 8 * k) * (if (it == 2) 0.55f else 1f), 3.5f * k), CornerRadius(2 * k)) }
        }
    }

    private companion object {
        const val SECONDS = 11.5f
        const val FIRST_WAIT = 6f
    }
}
