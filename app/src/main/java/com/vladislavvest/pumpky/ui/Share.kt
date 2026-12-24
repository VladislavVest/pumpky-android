package com.vladislavvest.pumpky.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Листок раскрывается на весь экран: скриншот ворона, записка из-под двери, газета.
 * [sheet] — сам листок, он же уходит картинкой по кнопке «Поделиться». [more] — кнопки под ней.
 */
@Composable
fun Unfolded(title: String, key: Any, close: String, onClose: () -> Unit, more: @Composable ColumnScope.() -> Unit = {}, sheet: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    var busy by remember { mutableStateOf(false) }
    val open = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(key) { open.snapTo(0f); open.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.62f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)) }
    androidx.activity.compose.BackHandler(onBack = onClose)
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = (open.value * 2f).coerceIn(0f, 1f) }.background(Color(0xD9070910)).clickable(remember { MutableInteractionSource() }, null, onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp, vertical = 14.dp).widthIn(max = 380.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (title.isNotEmpty()) Text(title, style = MaterialTheme.typography.titleMedium, color = Pal.Gold)
            Box(
                Modifier.graphicsLayer { scaleX = 0.25f + 0.75f * open.value; scaleY = scaleX; rotationZ = -34f * (1f - open.value) - 1.6f }
                    .fillMaxWidth().clickable(remember { MutableInteractionSource() }, null) {}
                    .drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) },
            ) { sheet() }
            PrimaryButton(tr("Поделиться", "Share"), Modifier.fillMaxWidth(), enabled = !busy) {
                busy = true
                scope.launch {
                    runCatching {
                        val shot = layer.toImageBitmap().asAndroidBitmap()
                        val file = withContext(Dispatchers.IO) { ShareCard.save(ctx, ShareCard.frame(ctx, shot)) }
                        ShareCard.send(ctx, file)
                    }.onFailure { PumpkyApp.instance.game.say(tr("Не получилось сделать картинку", "Couldn't make the picture")) }
                    busy = false
                }
            }
            more()
            GhostButton(close, Modifier.fillMaxWidth(), onClick = onClose)
        }
    }
}

/** Картинка для друзей: листок на фоне ночи и маленькая подпись внизу. */
object ShareCard {
    fun frame(ctx: Context, shot: Bitmap): Bitmap {
        val soft = if (shot.config == Bitmap.Config.HARDWARE) shot.copy(Bitmap.Config.ARGB_8888, false) else shot
        val side = soft.width * 0.085f; val foot = soft.width * 0.17f
        val w = (soft.width + 2 * side).toInt(); val h = (soft.height + 2 * side + foot).toInt()
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0xFF1D2745.toInt(), 0xFF2A1D3A.toInt(), 0xFF0E111C.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p); p.shader = null
        c.save(); c.rotate(-1.2f, w / 2f, side + soft.height / 2f); c.drawBitmap(soft, side, side, p); c.restore()
        // подпись
        val icon = BitmapFactory.decodeResource(ctx.resources, R.drawable.skin_jack)
        p.typeface = ResourcesCompat.getFont(ctx, R.font.comfortaa); p.color = 0xFFFFD27A.toInt(); p.textSize = foot * 0.31f
        val text = "Pumpky" + tr(": список дел в ночном лесу", ": a to-do list in a night forest")
        val iw = foot * 0.62f; val ih = iw * icon.height / icon.width
        val all = iw + foot * 0.10f + p.measureText(text); val x = (w - all) / 2; val mid = h - foot * 0.62f
        c.drawBitmap(icon, null, RectF(x, mid - ih * 0.56f, x + iw, mid + ih * 0.44f), p)
        c.drawText(text, x + iw + foot * 0.10f, mid + foot * 0.10f, p)
        return out
    }

    fun save(ctx: Context, b: Bitmap): File {
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        // прошлую картинку ещё может читать мессенджер, старые убираем
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(3)?.forEach { it.delete() }
        return File(dir, "pumpky-${System.currentTimeMillis()}.png").also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    fun send(ctx: Context, file: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newUri(ctx.contentResolver, "Pumpky", uri)
        ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
