package com.vladislavvest.pumpky.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.Jokes
import com.vladislavvest.pumpky.tr

/**
 * Скриншот ворона. Они лежат в assets/jokes/raven.*.txt: первая строка «# вид | заголовок | …», дальше содержимое.
 * Знак в начале строки: «!» крупно, «~» мелко, «<» и «>» реплики, «[x]» галочка, «*» запрос, «★5» оценка, «а = б» две колонки.
 */
class Postcard(text: String) {
    private val head: List<String>
    val lines: List<String>
    init { val all = text.lines(); head = all.first().removePrefix("#").split("|").map { it.trim() }; lines = all.drop(1) }
    val kind get() = head[0]
    fun part(i: Int): String = head.getOrElse(i) { "" }
    /** Цвет шапки. */
    val color: Color get() = Color(0xFF000000 or (part(2).toLongOrNull(16) ?: 0x5B5F8C))

    companion object { fun next() = Postcard(Jokes.next(Jokes.Kind.RAVEN)) }
}

private val Ink = Color(0xFF241C2E)
private val Faint = Color(0xFF7A7086)

/** Скриншот раскрылся на весь экран: посмеяться, поделиться или заглянуть в Crowbox. */
@Composable
fun PostcardView(card: Postcard, onClose: () -> Unit) {
    val ctx = LocalContext.current
    Unfolded(tr("Ворон нёс вот это", "The raven was carrying this"), card, tr("Отпустить ворона", "Let the raven go"), onClose, more = {
        GhostButton(tr("Посмотреть Crowbox", "See Crowbox"), Modifier.fillMaxWidth(), color = Pal.Gold) { PumpkyApp.open(ctx, PumpkyApp.CROWBOX_URL) }
        Text(tr("Crowbox: ворон, который наводит порядок в твоих скриншотах", "Crowbox: a raven that tidies up your screenshots"), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }) {
        val shape = RoundedCornerShape(24.dp)
        Column(Modifier.fillMaxWidth().clip(shape).background(Color(0xFFFAF4EA)).border(5.dp, Color(0xFF15121C), shape).padding(5.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp)) {
                Text("23:57", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = Faint)
                Text(tr("Лес 1G · 13%", "Forest 1G · 13%"), style = MaterialTheme.typography.labelSmall, color = Faint)
            }
            Page(card)
        }
    }
}

@Composable
private fun Line(text: String, color: Color = Ink, big: Boolean = false, modifier: Modifier = Modifier) =
    Text(text, modifier, style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, color = color)

@Composable
private fun Small(text: String, modifier: Modifier = Modifier, color: Color = Faint) = Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = color)

@Composable
private fun Body(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content)

@Composable
private fun Head(text: String, color: Color) = Text(text, Modifier.fillMaxWidth().background(color).padding(horizontal = 16.dp, vertical = 10.dp), style = MaterialTheme.typography.titleMedium, color = Color.White)

/** Снимок на странице: кто-то из жителей леса на закате. */
@Composable
private fun Photo(name: String, tall: Int = 190) {
    val sky = Modifier.fillMaxWidth().height(tall.dp).background(Brush.verticalGradient(listOf(Color(0xFF26304E), Color(0xFF5B3A4E), Color(0xFFC46A34))))
    val high = Modifier.height((tall - 14).dp)
    val id = when (name) {
        "hog" -> R.drawable.hog2; "bones" -> R.drawable.bones1; "wolf" -> R.drawable.wolf1; "witch" -> R.drawable.witch_laugh; "frog" -> R.drawable.frog1
        "guest" -> R.drawable.guest4; "spider" -> R.drawable.spider; "snowman" -> R.drawable.snowman1; "hat" -> R.drawable.folk_raven_hat; "ghost" -> R.drawable.ghost_monk
        "cat" -> R.drawable.cat_hunt
        else -> return
    }
    Box(sky, contentAlignment = Alignment.BottomCenter) {
        if (name == "cat") {
            // последняя поза охоты: сидит и смотрит вверх
            val sheet = ImageBitmap.imageResource(id)
            Image(remember(sheet) { BitmapPainter(sheet, IntOffset(3 * 324, 250), IntSize(324, 250)) }, null, high, contentScale = ContentScale.Fit)
        } else Image(painterResource(id), null, if (name == "frog" || name == "spider") Modifier.height((tall * 0.5f).dp).padding(bottom = 14.dp) else high, contentScale = ContentScale.Fit, alpha = if (name == "ghost") 0.16f else 1f)
    }
}

@Composable
private fun Page(card: Postcard) {
    when (card.kind) {
        "weather" -> Column(Modifier.background(Brush.verticalGradient(listOf(Color(0xFF26335C), Color(0xFF7A5470))))) { Body {
            Text(card.part(1), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, color = Color.White, textAlign = TextAlign.Center)
            Text(card.part(2), Modifier.fillMaxWidth(), style = MaterialTheme.typography.displaySmall.copy(fontSize = 50.sp), color = Color.White, textAlign = TextAlign.Center, maxLines = 1)
            card.lines.forEach { l ->
                val (a, b) = l.split(" = ", limit = 2).let { it[0] to it.getOrNull(1) }
                if (b == null) Small(l.removePrefix("~ "), color = Color(0xFFCFC4E8))
                else Row { Line(a, Color.White, modifier = Modifier.width(122.dp)); Line(b, Color(0xFFE6DFF5), modifier = Modifier.weight(1f)) }
            }
        } }
        "search" -> Body {
            Text("⌕  ${card.part(1)}|", Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).border(1.dp, Color(0xFFB9AEC6), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium, color = Ink)
            card.lines.forEach { Entry(it, card) }
        }
        "post" -> Column { Post(card.part(1), card.part(2)); Photo(card.part(3)); Body { card.lines.forEach { Entry(it, card) } } }
        "duo" -> Column { Post(card.part(1), card.part(2)); Row(Modifier.fillMaxWidth()) {
            listOf(tr("ДО", "BEFORE"), tr("ПОСЛЕ", "AFTER")).forEach { Box(Modifier.weight(1f)) { Photo(card.part(3), 130); Text(it, Modifier.padding(8.dp), style = MaterialTheme.typography.labelMedium, color = Color.White) } }
        }; Body { card.lines.forEach { Entry(it, card) } } }
        else -> Column { Head(card.part(1), card.color); Photo(card.part(3), 160); Body { card.lines.forEach { Entry(it, card) } } }
    }
}

/** Строка страницы, вид задаёт знак в начале. */
@Composable
private fun Entry(l: String, card: Postcard) {
    val rest = l.substringAfter(' ')
    when {
        l.startsWith("! ") -> Line(rest, big = true)
        l.startsWith("~ ") -> Small(rest)
        l.startsWith("< ") -> Say(rest, false)
        l.startsWith("> ") -> Say(rest, true)
        l.startsWith("* ") -> Line("⌕  $rest")
        l.startsWith("★") -> { val n = l[1].digitToInt(); Row { Line("★".repeat(n) + "☆".repeat(5 - n), Color(0xFFE09A1C)); Spacer(Modifier.width(8.dp)); Small(rest, Modifier.padding(top = 2.dp)) } }
        l.startsWith("[") -> {
            val done = l[1] == 'x'; val what = l.drop(4)
            Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 3.dp).size(16.dp).clip(RoundedCornerShape(4.dp)).background(if (done) card.color else Color.Transparent).border(1.5.dp, card.color, RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) { if (done) androidx.compose.material3.Text("✓", color = Color.White, fontSize = 11.sp, lineHeight = 13.sp) }
                Spacer(Modifier.width(10.dp))
                Line(what, if (done) Faint else Ink)
            }
        }
        " = " in l -> {
            val (a, b) = l.split(" = ", limit = 2)
            Row { Line(a, modifier = Modifier.weight(1f)); Spacer(Modifier.width(8.dp)); Line(b, when { b.startsWith("+") -> Color(0xFF2F7D4F); b.startsWith("−") -> Color(0xFFB4413A); else -> Ink }) }
        }
        else -> Line(l)
    }
}

@Composable
private fun Post(name: String, note: String) = Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(30.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFFFB142), Color(0xFF8A3FD1)))))
    Spacer(Modifier.width(10.dp))
    Column { Text(name, style = MaterialTheme.typography.labelLarge, color = Ink); Small(note) }
}

@Composable
private fun Say(text: String, mine: Boolean) = Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
    Text(text, Modifier.widthIn(max = 230.dp).clip(RoundedCornerShape(15.dp)).background(if (mine) Color(0xFFE3D3F7) else Color(0xFFEDE4D6)).padding(horizontal = 13.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium, color = Ink)
}
