package com.vladislavvest.pumpky.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.vladislavvest.pumpky.R
import kotlin.math.min

/**
 * Свои иконки вместо смайликов: на разных телефонах смайлики разные и выбиваются из стиля.
 * В строках по-прежнему пишем смайлик, на экране вместо него встаёт картинка из icons.webp (6 в ряд, собирает icons_bake.py).
 */
private object Icons {
    const val CELL = 112
    const val COLS = 6
    val AT: Map<String, Int> = listOf(
        "🎯", "⏱", "➕", "📊", "⚙", "🔥", "🌲", "🔊", "🔇", "🏞", "🎃", "🌧", "🎵", "🍅", "🏆", "💬", "🌙", "🔄", "🧡", "🗑",
        "❄", "🌸", "🔒", "❓", "🖥", "🖼", "🔔", "📅", "✨", "☕", "✎", "🧪", "🍂", "🐈", "👻", "©", "🔋", "💾", "🚪", "↩", "💧", "🌦", "⛈",
    ).withIndex().associate { (i, s) -> s to i } + mapOf("🌱" to 2, "🌠" to 28)

    /** Куски строки: обычный текст или номер иконки. */
    fun split(text: String): List<Any> {
        val out = mutableListOf<Any>()
        val plain = StringBuilder()
        var i = 0
        while (i < text.length) {
            val n = Character.charCount(text.codePointAt(i))
            // «© 2026» остаётся буквой, иконка — только цветной знак
            val icon = AT[text.substring(i, i + n)]?.takeIf { text[i] != '©' || text.getOrNull(i + 1) == '\uFE0F' }
            if (icon == null) plain.append(text, i, i + n) else {
                if (plain.isNotEmpty()) { out += plain.toString(); plain.clear() }
                out += icon
            }
            i += n
            // за смайликом бывает невидимый знак «рисуй цветным»
            if (icon != null && i < text.length && text[i] == '\uFE0F') i++
        }
        if (plain.isNotEmpty()) out += plain.toString()
        return out
    }

    val NAME = AT.entries.associate { (k, v) -> v to k }
    val INLINE = AT.values.distinct().associate { n ->
        "i$n" to InlineTextContent(Placeholder(1.42.em, 1.42.em, PlaceholderVerticalAlign.TextCenter)) { Picture(n, Modifier.fillMaxSize()) }
    }
}

/** Выключенный звук гаснет, чтобы не путать с включённым. */
private val DULL = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    0.24f, 0.36f, 0.08f, 0f, 14f,
    0.24f, 0.36f, 0.08f, 0f, 18f,
    0.24f, 0.36f, 0.08f, 0f, 28f,
    0f, 0f, 0f, 1f, 0f,
)))

@Composable
private fun Picture(n: Int, modifier: Modifier) {
    val sheet = ImageBitmap.imageResource(R.drawable.icons)
    Canvas(modifier) {
        val d = min(size.width, size.height)
        drawImage(
            sheet, IntOffset(n % Icons.COLS * Icons.CELL, n / Icons.COLS * Icons.CELL), IntSize(Icons.CELL, Icons.CELL),
            IntOffset(((size.width - d) / 2).toInt(), ((size.height - d) / 2).toInt()), IntSize(d.toInt(), d.toInt()),
            filterQuality = FilterQuality.High, colorFilter = if (n == Icons.AT["🔇"]) DULL else null,
        )
    }
}

/** Иконка отдельно от текста. */
@Composable
fun Ico(emoji: String, size: Dp, modifier: Modifier = Modifier) {
    val n = Icons.AT[emoji.removeSuffix("\uFE0F")] ?: return
    Picture(n, modifier.size(size))
}

/** Строка меню начинается с иконки: отделяем её, чтобы нарисовать крупнее. */
fun leadIcon(text: String): Pair<String?, String> {
    val parts = Icons.split(text)
    val n = parts.firstOrNull() as? Int ?: return null to text
    return Icons.NAME[n] to text.substringAfter(' ')
}

/** Обычный текст, но смайлики в нём — наши иконки. */
@Composable
fun Text(
    text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, fontSize: TextUnit = TextUnit.Unspecified, fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null, overflow: TextOverflow = TextOverflow.Clip, maxLines: Int = Int.MAX_VALUE, style: TextStyle = LocalTextStyle.current,
) {
    val parts = remember(text) { Icons.split(text) }
    if (parts.none { it is Int }) {
        androidx.compose.material3.Text(text, modifier, color = color, fontSize = fontSize, fontWeight = fontWeight, textAlign = textAlign, overflow = overflow, maxLines = maxLines, style = style)
        return
    }
    val line: AnnotatedString = remember(parts) { buildAnnotatedString { parts.forEach { if (it is Int) appendInlineContent("i$it", Icons.NAME.getValue(it)) else append(it as String) } } }
    androidx.compose.material3.Text(line, modifier, color = color, fontSize = fontSize, fontWeight = fontWeight, textAlign = textAlign, overflow = overflow, maxLines = maxLines, style = style, inlineContent = Icons.INLINE)
}
