package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import com.vladislavvest.pumpky.R
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Старая лестница. Четыре факела гасятся и зажигаются; погасишь все, и наверху появится кто-то с фонарём. */
class StairsScene(res: Resources) : Living(res, R.drawable.stairs, R.drawable.stairs_sky, bias = 0.56f) {
    override val moon = Offset(798f, 134f)
    override val moonR = 67f
    override val moonLight = Color(0xFFEAF3FF) to Color(0xFF8FB8F0)

    /** [flame] — язык огня на сетке, [off] — как всё вокруг выглядит без этого факела. */
    private inner class Torch(flameId: Int, val x: Float, val top: Float, val bottom: Float, val w: Float, offId: Int, val offX: Float, val offY: Float, val phase: Float) {
        val flame = Sheet(bitmap(flameId), x, top, 5, 12)
        val off = bitmap(offId).asImageBitmap()
        val high = bottom - top
        val at = Offset(x + w / 2, bottom - high * 0.15f)
        var lit = true
        var dark = 0f
        var changed = -100f
    }

    private val torches = listOf(
        Torch(R.drawable.flame3, 333f, 440f, 520f, 45f, R.drawable.torch3, 43f, 285f, 0.0f),
        Torch(R.drawable.flame4, 662f, 508f, 584f, 42f, R.drawable.torch4, 430f, 382f, 2.1f),
        Torch(R.drawable.flame1, 120f, 736f, 864f, 76f, R.drawable.torch1, 0f, 308f, 4.4f),
        Torch(R.drawable.flame2, 764f, 892f, 1036f, 78f, R.drawable.torch2, 106f, 419f, 1.2f),
    )
    private val guest = bitmap(R.drawable.guest).asImageBitmap()
    private val lantern = bitmap(R.drawable.lantern).asImageBitmap()
    private var darkAt = -100f
    private var seen = 0f

    override fun tap(p: Offset, minR: Float, t: Float, stage: Stage): Hit {
        // у факела ловим и пламя, и чашу
        val torch = torches.filter { (p - it.at).getDistance() < max(it.high * 0.62f, minR) }.minByOrNull { (p - it.at).getDistance() } ?: return Hit.NONE
        torch.lit = !torch.lit; torch.changed = t
        if (torch.lit) stage.sfx.ignite() else stage.sfx.putOut()
        if (torches.none { it.lit }) {
            darkAt = t
            stage.after(1_700) { if (torches.none { it.lit }) stage.sfx.whisper() }
            stage.after(3_000) { if (torches.none { it.lit }) stage.achieve("stairs_guest") }
        }
        return Hit.DONE
    }

    override fun DrawScope.draw(f: Fit, t: Float, dt: Float) {
        place(image, f, 0f, 0f)
        for (o in torches) {
            o.dark += ((if (o.lit) 0f else 1f) - o.dark) * min(1f, dt * (if (o.lit) 4f else 6f))
            place(o.off, f, o.offX, o.offY, alpha = max(o.dark, 0.30f * flicker(t + o.phase * 7, 4.3f + o.phase * 0.3f)))
        }
        val ready = torches.none { it.lit } && t - darkAt > 1.6f
        seen += ((if (ready) 1f else 0f) - seen) * min(1f, dt * (if (ready) 0.9f else 5f))
        if (seen > 0.01f) visitor(f, t)
        torches.forEach { fire(it, f, t) }
    }

    private fun DrawScope.fire(o: Torch, f: Fit, t: Float) {
        val live = 1f - o.dark
        if (live > 0.02f) {
            val c = f.toScreen(o.at.x, o.at.y - o.high * 0.2f)
            val r = o.high * (1.25f + 0.2f * flicker(t + o.phase, 5f)) * f.k
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFA63D).copy(alpha = 0.22f * live), Color(0xFFFF6A00).copy(alpha = 0.07f * live), Color.Transparent), c, r), r, c)
            // волны бегут по огню снизу вверх: у чаши он держится, кончик пляшет
            val tall = live * (0.94f + 0.16f * sin(t * 6.1f + o.phase) * sin(t * 2.3f + o.phase * 2))
            mesh(o.flame, f, min(1f, live * 1.6f)) { i ->
                val h = ((o.bottom - py[i]) / o.high).coerceIn(0f, 1f)
                val loose = h.pow(1.25f)
                dx = o.w * loose * (0.17f * sin(t * 7.4f - h * 5.5f + o.phase) + 0.08f * sin(t * 13.1f - h * 11f + o.phase * 3))
                dy = h * o.high * (1f - tall) + o.high * loose * 0.05f * sin(t * 11f + px[i] * 0.2f)
            }
            repeat(5) { i -> // искры
                val u = (t * (0.45f + 0.09f * i) + i * 0.37f + o.phase) % 1f
                val p = f.toScreen(o.at.x + o.w * (0.30f * sin(i * 2.4f + o.phase) + 0.22f * sin(u * 7f + i)), o.bottom - o.high * (0.35f + 1.15f * u))
                drawCircle(Color(0xFFFFB14A).copy(alpha = live * (1f - u) * min(1f, u * 6f)), o.w * 0.016f * (1.3f - u * 0.6f) * f.k, p)
            }
        }
        val gone = t - o.changed
        if (!o.lit && gone in 0f..3.4f) repeat(6) { i -> // дымок от погашенного
            val u = (gone - i * 0.22f) / 2.2f
            if (u in 0f..1f) puff(f.toScreen(o.at.x + o.w * 0.25f * sin(u * 5f + i), o.bottom - o.high * (0.2f + 1.3f * u)), o.w * (0.18f + 0.5f * u) * f.k, i * 60f + u * 50f, 0.4f * smooth(u / 0.15f) * (1f - u))
        }
    }

    /** Гость в арке: проступает из тумана, фонарь покачивается. */
    private fun DrawScope.visitor(f: Fit, t: Float) {
        val a = smooth(seen)
        val high = 128f * (0.90f + 0.10f * a) // будто сделал шаг вперёд
        val w = high * guest.width / guest.height
        val x = 528f - w * 0.62f; val y = 634f - high + 0.8f * sin(t * 1.1f)
        val hand = f.toScreen(x + w * 0.24f, y + high * 0.40f)
        val body = f.toScreen(x + w * 0.62f, y + high * 0.30f)
        place(guest, f, x, y, w, high, alpha = a)
        drawLine(Color(0xFF0B1018).copy(alpha = a), body, hand, 3.4f * f.k)
        val swing = 9f * sin(t * 1.5f)
        val lw = 17f * f.k; val lh = lw * lantern.height / lantern.width
        rotate(swing, hand) {
            val c = Offset(hand.x, hand.y + lh * 0.6f)
            val glow = (58f + 8f * flicker(t, 4f)) * f.k
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC163).copy(alpha = 0.50f * a), Color(0xFFFF9327).copy(alpha = 0.16f * a), Color.Transparent), c, glow), glow, c)
            place(lantern, f, (hand.x - lw / 2 - f.left) / f.k, (hand.y - f.top) / f.k, lw / f.k, lh / f.k, alpha = a)
        }
        // свет фонаря на ступенях
        val s = f.toScreen(500f, 640f); val r = 70f * f.k
        drawOval(Brush.radialGradient(listOf(Color(0xFFFFB04D).copy(alpha = 0.20f * a), Color.Transparent), s, r), Offset(s.x - r, s.y - r * 0.28f), androidx.compose.ui.geometry.Size(2 * r, 0.7f * r))
    }
}
