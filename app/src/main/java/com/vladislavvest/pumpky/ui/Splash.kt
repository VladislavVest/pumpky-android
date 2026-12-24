package com.vladislavvest.pumpky.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.tr
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

private const val LENGTH = 5.4f
private const val FRAME = 200

/** Глаза в темноте: место на картинке леса, ширина, когда открылись, когда моргнут. */
private class Eyes(val x: Float, val y: Float, val w: Float, val from: Float, val blink: Float)

private val EYES = listOf(
    Eyes(150f, 1080f, 62f, 0.7f, 2.6f), Eyes(905f, 1015f, 54f, 1.0f, 3.3f), Eyes(330f, 1235f, 46f, 1.3f, 2.2f),
    Eyes(760f, 1250f, 70f, 1.6f, 4.1f), Eyes(560f, 1330f, 40f, 1.9f, 3.7f), Eyes(950f, 1420f, 88f, 2.1f, 3.0f),
    Eyes(170f, 1480f, 96f, 2.3f, 4.4f), Eyes(420f, 1560f, 58f, 2.5f, 3.5f), Eyes(800f, 1640f, 64f, 2.7f, 4.6f),
)

/** Заставка Vestimo Studio: ночной лес, глаза в темноте, ворон на фоне луны, загорается надпись. */
@Composable
fun SplashScreen(onFinish: () -> Unit) {
    val finish by rememberUpdatedState(onFinish)
    val app = LocalContext.current.applicationContext as PumpkyApp
    val res = LocalContext.current.resources
    val forest = remember { ImageBitmap.imageResource(res, R.drawable.forest) }
    val logo = remember { ImageBitmap.imageResource(res, R.drawable.splash_logo) }
    val glow = remember { ImageBitmap.imageResource(res, R.drawable.splash_glow) }
    val eyes = remember { ImageBitmap.imageResource(res, R.drawable.splash_eyes) }
    val raven = remember { ImageBitmap.imageResource(res, R.drawable.raven_fly) }
    var t by rememberSaveable { mutableFloatStateOf(0f) }

    DisposableEffect(Unit) {
        app.music.waitForSplash(true)
        app.sfx.intro()
        onDispose { app.sfx.stopIntro(); app.music.waitForSplash(false) }
    }
    LaunchedEffect(Unit) {
        val from = t
        val start = withFrameNanos { it }
        while (t < LENGTH) withFrameNanos { t = from + (it - start) / 1e9f }
        finish()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Canvas(Modifier.fillMaxSize()) {
            val shown = smooth(t / 0.9f) * (1f - smooth((t - LENGTH + 0.6f) / 0.6f))
            // камера медленно подходит ближе
            scale(1.02f + 0.06f * t / LENGTH, Offset(size.width / 2, size.height * 0.45f)) { night(forest, eyes, raven, t) }
            title(logo, glow, eyes, t)
            if (shown < 1f) drawRect(Color.Black, alpha = 1f - shown)
        }
        val shape = RoundedCornerShape(10.dp)
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(24.dp)
                .clip(shape)
                .background(Color(0xB80B0E17))
                .border(1.dp, Color(0x33FFFFFF), shape)
                .clickable { finish() }
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(tr("Пропустить →", "Skip →"), style = MaterialTheme.typography.labelMedium, color = Pal.Soft)
        }
    }
}

private fun DrawScope.night(forest: ImageBitmap, eyes: ImageBitmap, raven: ImageBitmap, t: Float) {
    val f = Fit(size, forest.width.toFloat(), forest.height.toFloat())
    drawImage(forest, dstOffset = IntOffset(f.left.toInt(), f.top.toInt()), dstSize = IntSize(f.width.toInt() + 1, f.height.toInt() + 1), filterQuality = FilterQuality.Medium)
    val moon = f.toScreen(594f, 327f)
    // лес темнеет, свет остаётся вокруг луны
    drawRect(Brush.radialGradient(0f to Color.Transparent, 0.22f to Color(0x22070414), 0.6f to Color(0x99070414), 1f to Color(0xD8050310), center = moon, radius = size.height * 0.95f))
    val halo = 420f * f.k * (1f + 0.04f * sin(t * 1.7f))
    drawCircle(Brush.radialGradient(listOf(Color(0x22FFB765), Color.Transparent), moon, halo), halo, moon, blendMode = BlendMode.Plus)

    val fly = (t - 0.9f) / 2.0f
    if (fly in 0f..1f) {
        val c = f.toScreen(-80f + 1260f * fly, 470f - 250f * sin(fly * PI.toFloat() * 0.62f))
        val n = (t * 13f).toInt() % 8
        val d = (230f * f.k).toInt()
        drawImage(raven, IntOffset(n % 4 * FRAME, n / 4 * FRAME), IntSize(FRAME, FRAME), IntOffset((c.x - d / 2f).toInt(), (c.y - d / 2f).toInt()), IntSize(d, d), filterQuality = FilterQuality.Medium)
    }
    for (e in EYES) pair(eyes, f.toScreen(e.x, e.y), e.w * f.k, open(t, e.from, e.blink), 0.9f)
}

/** Насколько глаза открыты: раскрываются в момент [from], моргают в [blink]. */
private fun open(t: Float, from: Float, blink: Float): Float {
    val shut = 1f - kotlin.math.abs(t - blink) / 0.11f
    return smooth((t - from) / 0.3f) * (1f - shut.coerceIn(0f, 1f))
}

private fun DrawScope.pair(img: ImageBitmap, c: Offset, w: Float, open: Float, alpha: Float) {
    if (open < 0.03f) return
    val h = w * img.height / img.width
    scale(1f, open, c) {
        drawImage(img, dstOffset = IntOffset((c.x - w / 2).toInt(), (c.y - h / 2).toInt()), dstSize = IntSize(w.toInt(), h.toInt()), alpha = alpha, filterQuality = FilterQuality.Medium)
    }
}

/** Большие глаза и надпись: сначала разгорается свет, потом слева направо проступают буквы. */
private fun DrawScope.title(logo: ImageBitmap, glow: ImageBitmap, eyes: ImageBitmap, t: Float) {
    val w = min(size.width * 0.96f, size.height * 0.62f)
    val h = w * logo.height / logo.width
    val at = IntOffset(((size.width - w) / 2).toInt(), (size.height * 0.52f - h / 2).toInt())
    val box = IntSize(w.toInt(), h.toInt())
    val c = Offset(size.width / 2, size.height * 0.52f)
    val dark = smooth((t - 1.7f) / 0.8f)
    if (dark > 0f) drawOval(Brush.radialGradient(listOf(Color(0xE6040209), Color(0xB0040209), Color.Transparent), c, w * 0.62f), Offset(c.x - w * 0.62f, c.y - w * 0.62f), androidx.compose.ui.geometry.Size(w * 1.24f, w * 1.24f), alpha = dark)
    pair(eyes, Offset(c.x, at.y - h * 0.02f), w * 0.42f, open(t, 2.0f, 4.0f), 1f)
    val lit = smooth((t - 2.4f) / 0.9f)
    if (lit <= 0f) return
    val breath = 0.86f + 0.14f * sin(t * 5f) * sin(t * 2.3f)
    drawImage(glow, dstOffset = at, dstSize = box, alpha = lit * breath, blendMode = BlendMode.Plus, filterQuality = FilterQuality.Medium)
    // край проступающих букв мягкий: несколько узких полос с растущей прозрачностью
    val edge = at.x + w * (1.15f * smooth((t - 2.45f) / 1.1f))
    val soft = w * 0.15f
    clipRect(right = edge - soft) { drawImage(logo, dstOffset = at, dstSize = box, filterQuality = FilterQuality.Medium) }
    if (edge - soft < at.x + w) for (i in 0 until STRIPS) clipRect(left = edge - soft + soft * i / STRIPS, right = edge - soft + soft * (i + 1) / STRIPS) {
        drawImage(logo, dstOffset = at, dstSize = box, alpha = 1f - (i + 0.5f) / STRIPS, filterQuality = FilterQuality.Medium)
    }
}

private const val STRIPS = 12
