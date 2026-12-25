package com.vladislavvest.pumpky.ui

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.HUT_SCENE
import com.vladislavvest.pumpky.data.MILL_SCENE
import com.vladislavvest.pumpky.data.RAVENS_SCENE
import com.vladislavvest.pumpky.data.STAIRS_SCENE
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Каким бывает туман на поляне: картинка, цвет и три полосы от дальней к ближней.
 * [floor] — низ полосы, [tall] — её высота, доли высоты сцены. [speed] — точек в секунду у дальней полосы.
 */
class FogLook(@param:DrawableRes val picture: Int, val tint: Color, val floor: List<Float>, val tall: List<Float>, val speed: Float, val alpha: Float)

/** Туман временами наплывает сбоку и снизу, держится и тает. */
class Fog(private val res: Resources, private val scene: String, private val look: FogLook) {
    private val image by lazy { BitmapFactory.decodeResource(res, look.picture).asImageBitmap() }
    private val tint = ColorFilter.tint(look.tint)
    private val soon = Chance(100f, 240f)
    private var at = -1000f
    private var way = 1f

    fun roll(t: Float) {
        if (t - at in 0f..LAST) return
        at = t; way = if (Random.nextBoolean()) 1f else -1f
    }

    fun tick(t: Float, dt: Float) { if (soon.due(dt)) roll(t) }

    private var counted = false
    /** Туман сгустился при человеке: считаем для достижения, одного раза на вид поляны хватит. */
    fun met(t: Float, stage: Stage) {
        if (counted || t - at !in 9f..LAST - 14f) return
        counted = true
        stage.after(0) { if (PumpkyApp.instance.game.world.stats.count("fog_$scene") == 0) stage.bump("fog_$scene") }
    }

    /** Каждая полоса — одна растянутая картинка, поэтому телефону легко. */
    fun DrawScope.draw(f: Fit, t: Float) {
        val s = t - at
        if (s !in 0f..LAST) return
        for (i in 0..2) {
            // дальняя приходит первой, ближняя последней уходит
            val a = smooth((s - 2.5f * i) / 11f) * (1f - smooth((s - LAST + 14f - 2f * i) / 12f))
            if (a < 0.01f) continue
            val w = (f.width * (1.35f + 0.4f * i)).roundToInt(); val h = (f.height * look.tall[i]).roundToInt()
            val top = f.top + f.height * (look.floor[i] + 0.06f * (1f - a) + 0.006f * sin(t * 0.4f + i * 2f)) - h
            // целые точки и шаг ровно в ширину: стык соседних кусков не виден
            var x = (f.left + (way * look.speed * (1f + 0.75f * i) * density * s + w * 0.31f * i).mod(w.toFloat())).roundToInt() - w
            while (x < size.width) {
                if (x + w > 0) drawImage(image, dstOffset = IntOffset(x, top.roundToInt()), dstSize = IntSize(w, h), alpha = a * look.alpha * (0.85f + 0.07f * i), colorFilter = tint, filterQuality = FilterQuality.Low)
                x += w
            }
        }
    }

    companion object {
        private const val LAST = 52f

        fun of(res: Resources, scene: String) = Fog(res, scene, when (scene) {
            // дымка с завитками стоит низко и почти не движется
            HUT_SCENE -> FogLook(R.drawable.fog_hut, Color(0xFFC3B2EE), listOf(0.76f, 0.90f, 1.02f), listOf(0.19f, 0.25f, 0.30f), 6f, 0.75f)
            // густые клубы ползут по ступеням
            STAIRS_SCENE -> FogLook(R.drawable.fog_stairs, Color(0xFFA9BEE6), listOf(0.72f, 0.89f, 1.03f), listOf(0.17f, 0.23f, 0.29f), 8f, 0.70f)
            // рваные клочья быстро гонит ветром
            RAVENS_SCENE -> FogLook(R.drawable.fog_ravens, Color(0xFFDDB1A6), listOf(0.68f, 0.85f, 1.01f), listOf(0.17f, 0.23f, 0.30f), 19f, 0.80f)
            // морозная пыль с искрами
            MILL_SCENE -> FogLook(R.drawable.fog_mill, Color(0xFFD5E6FF), listOf(0.70f, 0.87f, 1.03f), listOf(0.19f, 0.26f, 0.33f), 12f, 0.80f)
            else -> FogLook(R.drawable.fog_forest, Color(0xFFC0D2EC), listOf(0.70f, 0.87f, 1.03f), listOf(0.18f, 0.25f, 0.32f), 9f, 0.85f)
        })
    }
}
