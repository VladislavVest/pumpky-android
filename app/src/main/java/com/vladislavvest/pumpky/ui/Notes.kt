package com.vladislavvest.pumpky.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislavvest.pumpky.L
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.data.Jokes
import com.vladislavvest.pumpky.data.Paper
import com.vladislavvest.pumpky.hours
import com.vladislavvest.pumpky.tr
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Записка с предсказанием под дверью избушки: за третий стук в день, одна на день. */
object DoorNote {
    private const val KNOCKS = 3
    /** Просят с экрана проверки: день не важен. */
    private var forced = false
    private val prefs get() = PumpkyApp.instance.prefs
    private val today get() = PumpkyApp.instance.game.today()

    /** Лежит под дверью и ждёт. */
    val waiting: Boolean get() = forced || prefs.noteDay != today && prefs.knockDay == today && prefs.knocks >= KNOCKS

    fun force() { forced = true }

    /** Постучали. true — записку просунули только что. */
    fun knock(): Boolean {
        val was = waiting
        if (prefs.knockDay != today) { prefs.knockDay = today; prefs.knocks = 0 }
        prefs.knocks = (prefs.knocks + 1).coerceAtMost(KNOCKS)
        return !was && waiting
    }

    fun take() {
        if (!waiting) return
        if (forced) forced = false else prefs.noteDay = today
        Pranks.note = Jokes.next(Jokes.Kind.NOTE)
    }
}

private val PaperInk = Color(0xFF3A2A1C)
private val PaperFaint = Color(0xFF7D6650)

@Composable
fun NoteView(text: String, onClose: () -> Unit) = Unfolded(tr("Под дверью лежала записка", "There was a note under the door"), text, tr("Спрятать в карман", "Put it in a pocket"), onClose, more = {
    Text(tr("Завтра напишут новую", "They'll write a new one tomorrow"), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
}) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp)).background(Brush.linearGradient(listOf(Color(0xFFF6E7C4), Color(0xFFE9D09D), Color(0xFFDDBD85)))).drawBehind {
            // сгибы: записку складывали вчетверо
            fun fold(a: Offset, b: Offset, w: Offset) { drawLine(Color(0x33704A20), a, b, 1.5.dp.toPx()); drawLine(Color(0x55FFFFFF), a + w, b + w, 1.dp.toPx()) }
            fold(Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.49f), Offset(0f, 2.dp.toPx()))
            fold(Offset(size.width * 0.5f, 0f), Offset(size.width * 0.505f, size.height), Offset(2.dp.toPx(), 0f))
        }.border(1.dp, Color(0x66845A2A), RoundedCornerShape(5.dp)).padding(horizontal = 26.dp, vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(tr("Предсказание на сегодня", "Today's prediction"), style = MaterialTheme.typography.labelMedium, color = PaperFaint)
        Text(text, style = MaterialTheme.typography.titleMedium.copy(fontSize = 21.sp, lineHeight = 31.sp), color = PaperInk, textAlign = TextAlign.Center)
        Text(tr("Избушка", "The hut"), Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelMedium, color = PaperFaint, textAlign = TextAlign.End)
    }
}

/** Разворот «Лесной газеты». */
@Composable
fun PaperView(p: Paper, onClose: () -> Unit) = Unfolded("", p, tr("Дочитать и закрыть", "Done reading"), onClose) {
    val days = DateTimeFormatter.ofPattern("d MMMM", L.locale)
    fun day(d: Long) = LocalDate.ofEpochDay(d).format(days)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)).background(Brush.linearGradient(listOf(Color(0xFFF1E9D6), Color(0xFFE6DAC0)))).border(1.dp, Color(0x55604A30), RoundedCornerShape(3.dp)).padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Text(tr("Лесная газета", "The Forest Times"), Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall.copy(shadow = null, fontSize = 23.sp, fontWeight = FontWeight(800)), color = PaperInk, textAlign = TextAlign.Center)
        Rule()
        Snug { androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(tr("Выпуск №${p.no}", "Issue no. ${p.no}"), style = MaterialTheme.typography.labelSmall, color = PaperFaint)
            Text("${day(p.from)} – ${day(p.from + 6)}", style = MaterialTheme.typography.labelSmall, color = PaperFaint)
        } }
        Rule()
        Text(p.headline, style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp, lineHeight = 26.sp), color = PaperInk)
        val min = (p.ms / 60_000).toInt()
        val facts = listOfNotNull(
            if (min > 0) tr("В работе: ", "Time at work: ") + if (min < 60) "$min " + tr("мин", "min") else hours(min) + tr(" ч", " h") else null,
            p.best?.let { tr("Самый урожайный день: ", "Best day: ") + LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofPattern("EEEE", L.locale)) },
        )
        if (facts.isNotEmpty()) Text(facts.joinToString("\n"), style = MaterialTheme.typography.bodyMedium, color = PaperInk)
        Rubric(tr("Лесные новости", "Forest news"))
        p.news.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = PaperInk) }
        p.notes.forEach { n -> Rubric(n.substringBefore(". ")); Text(n.substringAfter(". "), style = MaterialTheme.typography.bodyMedium, color = PaperInk) }
        Rule()
        Text(tr("Главный редактор: сова. Угу", "Editor-in-chief: the owl. Hoo"), Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelSmall, color = PaperFaint, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Rule() = Box(Modifier.fillMaxWidth().height(1.5.dp).background(Color(0x99604A30)))

@Composable
private fun Rubric(text: String) = Text(text.uppercase(), Modifier.padding(top = 3.dp), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp), color = Color(0xFFA5522A))
