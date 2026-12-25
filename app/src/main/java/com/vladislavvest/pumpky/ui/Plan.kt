package com.vladislavvest.pumpky.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislavvest.pumpky.L
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.Chores
import com.vladislavvest.pumpky.data.Pumpkin
import com.vladislavvest.pumpky.tr
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private fun weekdays() = if (L.en) listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su") else listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
private val MONTHS_RU = listOf("янв", "фев", "мар", "апр", "мая", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")
private val MONTHS_EN = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** «сегодня», «завтра», «сб, 2 янв». */
private fun dayName(d: LocalDate): String = when (ChronoUnit.DAYS.between(LocalDate.now(), d)) {
    0L -> tr("сегодня", "today")
    1L -> tr("завтра", "tomorrow")
    else -> weekdays()[d.dayOfWeek.value - 1].lowercase().let { if (L.en) it.replaceFirstChar(Char::uppercase) else it } + ", ${d.dayOfMonth} " + (if (L.en) MONTHS_EN else MONTHS_RU)[d.monthValue - 1]
}

private fun time(min: Int) = "%d:%02d".format(min / 60, min % 60)

fun repeatName(mask: Int): String = when (mask) {
    0 -> tr("нет", "no")
    Chores.DAILY -> tr("каждый день", "every day")
    Chores.WORKDAYS -> tr("по будням", "on weekdays")
    else -> weekdays().filterIndexed { i, _ -> mask shr i and 1 == 1 }.joinToString(" ")
}

/** Повтор и напоминание, пока окно задачи открыто. Сохраняются вместе с названием. */
class PlanDraft(p: Pumpkin) {
    private val zone = ZoneId.systemDefault()
    var repeat by mutableIntStateOf(p.repeat)
    /** Минуты от полуночи, null — не напоминать. */
    var min by mutableStateOf(p.remindMin.takeIf { it >= 0 })
    /** Разовое напоминание: через сколько дней. */
    var days by mutableIntStateOf(p.remindAt?.let { ChronoUnit.DAYS.between(LocalDate.now(), Instant.ofEpochMilli(it).atZone(zone).toLocalDate()).toInt().coerceAtLeast(0) } ?: 0)
    private val was = Triple(repeat, min, days)
    val changed get() = Triple(repeat, min, days) != was

    /** Сегодня это время уже прошло: разовое напоминание само переезжает на завтра. */
    fun fix() { val m = min ?: return; if (repeat == 0 && days == 0 && m <= LocalTime.now().let { it.hour * 60 + it.minute }) days = 1 }

    /** Ближайшие удобные полчаса, но не раньше чем через десять минут. */
    fun suggest() { val now = LocalTime.now().let { it.hour * 60 + it.minute } + 10; min = ((now + 29) / 30 * 30) % 1440; days = 0; fix() }
}

/** Две строки в окне задачи. Нажал — раскрылось. */
@Composable
fun PlanRows(d: PlanDraft, onOpen: () -> Unit) {
    var open by remember { mutableIntStateOf(0) }
    fun toggle(n: Int) { onOpen(); open = if (open == n) 0 else n }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PlanRow("🔄 " + tr("Повторять", "Repeat"), repeatName(d.repeat), d.repeat != 0, open == 1) { toggle(1) }
        AnimatedVisibility(open == 1) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    weekdays().forEachIndexed { i, name -> DayChip(name, d.repeat shr i and 1 == 1, Modifier.weight(1f)) { d.repeat = d.repeat xor (1 shl i); d.fix() } }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip(tr("Каждый день", "Every day"), d.repeat == Chores.DAILY, Modifier.weight(1.2f)) { d.repeat = if (d.repeat == Chores.DAILY) 0 else Chores.DAILY; d.fix() }
                    Chip(tr("По будням", "Weekdays"), d.repeat == Chores.WORKDAYS, Modifier.weight(1f)) { d.repeat = if (d.repeat == Chores.WORKDAYS) 0 else Chores.WORKDAYS; d.fix() }
                }
                Note(tr("Лопнул, а к утру нужного дня тыква вырастет снова.", "Pop it, and the pumpkin grows back by the morning of the next chosen day."))
            }
        }
        val on = d.min
        PlanRow(
            "🔔 " + tr("Напомнить", "Remind me"),
            if (on == null) tr("нет", "no") else if (d.repeat != 0) tr("в ", "at ") + time(on) else dayName(LocalDate.now().plusDays(d.days.toLong())) + tr(" в ", " at ") + time(on), on != null, open == 2,
        ) { if (d.min == null && open != 2) d.suggest(); toggle(2) }
        AnimatedVisibility(open == 2) {
            val m = d.min ?: 0
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                fun set(v: Int) { d.min = Math.floorMod(v, 1440); d.fix() }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Dial("%02d".format(m / 60), Modifier.weight(1f), { set(m - 60) }) { set(m + 60) }
                    Text(":", style = MaterialTheme.typography.titleLarge, color = Pal.Gold)
                    Dial("%02d".format(m % 60), Modifier.weight(1f), { set(m / 60 * 60 + Math.floorMod((m % 60 + 4) / 5 * 5 - 5, 60)) }) { set(m / 60 * 60 + (m % 60 / 5 * 5 + 5) % 60) }
                }
                if (d.repeat == 0) Dial(dayName(LocalDate.now().plusDays(d.days.toLong())), Modifier.fillMaxWidth(), { if (d.days > 0) d.days--; d.fix() }) { if (d.days < 60) d.days++ }
                GhostButton(tr("Не напоминать", "Don't remind"), Modifier.fillMaxWidth()) { d.min = null; d.days = 0; open = 0 }
                Unheard()
            }
        }
    }
}

@Composable
private fun PlanRow(name: String, value: String, on: Boolean, open: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (on) Color(0x26FF9F43) else Color(0x12FFFFFF)).border(1.dp, if (on || open) Color(0x8CFFB142) else Color(0x2BFFFFFF), shape)
            .clickable { PumpkyApp.instance.sfx.click(); onClick() }.heightIn(min = 46.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        Text(value + if (open) " ▴" else " ▾", Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.labelMedium, color = if (on) Pal.Gold else Pal.Muted, textAlign = TextAlign.End, maxLines = 2)
    }
}

@Composable
private fun DayChip(name: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier.clip(shape).background(if (on) Color(0x66FF9F43) else Color(0x990F172A)).border(1.dp, if (on) Pal.Amber else Color(0x2BFFFFFF), shape)
            .clickable { PumpkyApp.instance.sfx.click(); onClick() }.heightIn(min = 42.dp),
        contentAlignment = Alignment.Center,
    ) { Snug { Text(name, style = MaterialTheme.typography.labelSmall, color = if (on) Pal.Gold else Pal.Soft, maxLines = 1) } }
}

/** «− 18 +». */
@Composable
private fun Dial(value: String, modifier: Modifier, less: () -> Unit, more: () -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        RoundButton("−", onClick = less)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"), color = Pal.Gold, textAlign = TextAlign.Center, maxLines = 1)
        RoundButton("+", onClick = more)
    }
}

@Composable
private fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)

/** Значки в углу карточки: повторяется, напомнят во столько-то, а у лопнутой — когда вырастет. */
@Composable
fun PlanMark(p: Pumpkin, modifier: Modifier) {
    if (p.repeat == 0 && p.remindAt == null) return
    val zone = ZoneId.systemDefault()
    val back = Chores.back(p, zone)
    Column(modifier) {
        if (p.repeat != 0) Row(verticalAlignment = Alignment.CenterVertically) {
            Ico("🔄", 15.dp)
            if (back != null) Tiny(LocalDate.ofEpochDay(back).let { if (it <= LocalDate.now()) tr("утром", "at dawn") else if (ChronoUnit.DAYS.between(LocalDate.now(), it) <= 1) dayName(it) else weekdays()[it.dayOfWeek.value - 1].lowercase() })
        }
        if (!p.popped) p.remindAt?.let { at ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ico("🔔", 14.dp)
                val z = Instant.ofEpochMilli(at).atZone(zone)
                Tiny(if (ChronoUnit.HOURS.between(Instant.now(), z.toInstant()) < 20) time(z.hour * 60 + z.minute) else if (p.repeat != 0) time(p.remindMin) else "${z.dayOfMonth} " + (if (L.en) MONTHS_EN else MONTHS_RU)[z.monthValue - 1])
            }
        }
    }
}

@Composable
private fun Tiny(text: String) = Text(text, Modifier.padding(start = 2.dp), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontFeatureSettings = "tnum"), color = Pal.Gold, maxLines = 1)

/** Сова, которая говорит: для окон напоминания и желания. */
@Composable
fun OwlHead(modifier: Modifier = Modifier) {
    val sheet = ImageBitmap.imageResource(R.drawable.owl)
    // клетка «крыло вверх» из листа совы, 3 на 2
    Canvas(modifier.size(118.dp, 100.dp)) { drawImage(sheet, IntOffset(0, 240), IntSize(284, 240), IntOffset.Zero, IntSize(size.width.toInt(), size.height.toInt())) }
}
