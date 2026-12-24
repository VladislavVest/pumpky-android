package com.vladislavvest.pumpky.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.data.GameLogic
import com.vladislavvest.pumpky.data.Pumpkin
import com.vladislavvest.pumpky.tr
import com.vladislavvest.pumpky.update.Updater

@Composable
private fun TwoButtons(left: String, onLeft: () -> Unit, right: String, onRight: () -> Unit, rightEnabled: Boolean = true) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GhostButton(left, Modifier.weight(1f), onClick = onLeft)
        PrimaryButton(right, Modifier.weight(1f), rightEnabled, onRight)
    }
}

/** Название тыквы и удаление. */
@Composable
fun EditDialog(p: Pumpkin, onClose: () -> Unit) {
    val game = PumpkyApp.instance.game
    var text by remember(p.id) { mutableStateOf(TextFieldValue(p.title, TextRange(p.title.length))) }
    var sure by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    fun save() { if (text.text.trim() != p.title) game.rename(p.id, text.text); onClose() }
    ForestDialog(::save) {
        DialogTitle(tr("Что за задача?", "What's the task?"))
        OutlinedTextField(
            text, { if (it.text.length <= 48) text = it }, Modifier.fillMaxWidth().focusRequester(focus),
            placeholder = { Text(tr("Например: помыть посуду", "For example: wash the dishes"), color = Pal.Muted) },
            textStyle = MaterialTheme.typography.bodyLarge, maxLines = 2,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Pal.Amber, unfocusedBorderColor = Pal.PanelBorder, cursorColor = Pal.Orange),
        )
        PrimaryButton(tr("Готово", "Done"), Modifier.fillMaxWidth()) { save() }
        if (game.state.pumpkins.size > 1) GhostButton(
            if (sure) tr("Точно удалить? Нажми ещё раз", "Delete for sure? Tap again") else tr("🗑 Удалить тыкву", "🗑 Delete pumpkin"),
            Modifier.fillMaxWidth(), color = Pal.Red,
        ) { if (sure) { onClose(); game.remove(p.id) } else sure = true }
        Text(tr("Чтобы поменять тыквы местами, зажми карточку и перетащи.", "To reorder pumpkins, hold a card and drag it."), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalDialog(onClose: () -> Unit) {
    val game = PumpkyApp.instance.game
    val s = game.state
    var min by remember { mutableIntStateOf(if (s.goalMin > 0) s.goalMin else 60) }
    ForestDialog(onClose) {
        DialogTitle(tr("Цель 🔥", "Goal 🔥"))
        DialogText(tr("Сколько минут хочешь поработать? Когда время выйдет, позовёт сова, даже если экран погас.", "How many minutes do you want to work? The owl will call when time is up, even with the screen off."))
        if (s.goalMin > 0) {
            Text(GameLogic.short(s.goalMs(game.now)) + " / ${s.goalMin} " + tr("мин", "min"), style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton(if (s.goalSince != null) tr("❚❚ Пауза", "❚❚ Pause") else tr("▶ Дальше", "▶ Resume"), Modifier.weight(1f)) { game.toggleGoalPause() }
                GhostButton(tr("Без цели", "No goal"), Modifier.weight(1f)) { game.setGoal(0); onClose() }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 30, 60, 90, 120).forEach { m -> Chip("$m", min == m) { min = m } }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton("−", enabled = min > 5) { min = (min - 5).coerceAtLeast(5) }
            Text("$min " + tr("мин", "min"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = Pal.Gold, textAlign = TextAlign.Center)
            RoundButton("+", enabled = min < 600) { min = (min + 5).coerceAtMost(600) }
        }
        TwoButtons(tr("Закрыть", "Close"), onClose, if (s.goalMin > 0) tr("Начать заново", "Start over") else tr("Поставить цель", "Set goal"), { game.setGoal(min); onClose() })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlarmDialog(onClose: () -> Unit) {
    val game = PumpkyApp.instance.game
    val s = game.state
    var h by remember { mutableIntStateOf(0) }
    var m by remember { mutableIntStateOf(25) }
    ForestDialog(onClose) {
        DialogTitle(tr("Таймер ⏱️", "Timer ⏱️"))
        val at = s.alarmAt
        if (at != null) {
            Text(GameLogic.hms((at - game.now + 999).coerceAtLeast(0)), style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"))
            DialogText(tr("Прозвенит в ", "Rings at ") + clockTime(System.currentTimeMillis() + at - game.now) + tr(". Экран можно погасить.", ". You can turn the screen off."))
            TwoButtons(tr("Сбросить", "Reset"), { game.stopAlarm() }, tr("Хорошо", "OK"), onClose)
        } else {
            DialogText(tr("Чайник, духовка, перерыв. Прозвенит, даже если экран погас.", "Kettle, oven, a break. It rings even with the screen off."))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 25, 45).forEach { x -> Chip("$x " + tr("мин", "min"), h == 0 && m == x) { h = 0; m = x } }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundButton("−", enabled = h > 0) { h-- }
                Text("$h " + tr("ч", "h"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = Pal.Gold, textAlign = TextAlign.Center)
                RoundButton("+", enabled = h < 23) { h++ }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundButton("−", enabled = m > 0) { m-- }
                Text("$m " + tr("мин", "min"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = Pal.Gold, textAlign = TextAlign.Center)
                RoundButton("+", enabled = m < 59) { m++ }
            }
            TwoButtons(tr("Закрыть", "Close"), onClose, tr("Запустить", "Start"), { game.startAlarm((h * 60 + m) * 60_000L); onClose() }, h + m > 0)
        }
    }
}

/** Итог, когда лопнула последняя тыква. */
@Composable
fun SummaryDialog(onStay: () -> Unit, onNew: () -> Unit) {
    val game = PumpkyApp.instance.game
    val s = game.state
    val total = s.sessionMs(0)
    val longest = s.pumpkins.maxByOrNull { it.ms(0) }?.takeIf { it.ms(0) >= 1000 }
    ForestDialog(onStay) {
        Text("🎃", fontSize = 40.sp)
        DialogTitle(tr("Все тыквы лопнуты!", "All pumpkins popped!"))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Fact(tr("Закрыто тыкв", "Pumpkins done"), "${s.doneCount}")
            Fact(tr("Общее время", "Total time"), GameLogic.hms(total))
            if (total >= 1000) Fact(tr("В среднем на задачу", "Average per task"), GameLogic.short(total / s.pumpkins.size.coerceAtLeast(1)))
            longest?.let { Fact(tr("Самая долгая", "Longest"), game.titleOf(s, it) + " · " + GameLogic.short(it.ms(0))) }
            s.pumpkins.mapNotNull { it.doneAt }.maxOrNull()?.let { Fact(tr("Закончил в", "Finished at"), clockTime(it)) }
        }
        TwoButtons(tr("К поляне", "To garden"), onStay, tr("Новая сессия", "New session"), onNew)
    }
}

@Composable
fun Fact(name: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(name, style = MaterialTheme.typography.bodyMedium, color = Pal.Muted)
        Spacer(Modifier.weight(0.1f))
        Text(value, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleSmall, color = Pal.Gold, textAlign = TextAlign.End)
    }
}

/** Сигналы, на которые надо ответить: видны и после того, как открыл приложение из уведомления. */
@Composable
fun SignalDialogs() {
    val app = PumpkyApp.instance
    val game = app.game
    val s = game.state
    when {
        s.alarmRang -> ForestDialog({ game.dismissAlarm() }) {
            Text("⏱️", fontSize = 40.sp)
            DialogTitle(tr("Время вышло!", "Time is up!"))
            PrimaryButton(tr("Хорошо", "OK"), Modifier.fillMaxWidth()) { game.dismissAlarm() }
        }
        s.goalReached > 0 -> ForestDialog({ }, dismissable = false) {
            Text("🦉🔥", fontSize = 40.sp)
            DialogTitle(tr("Цель достигнута!", "Goal reached!"))
            DialogText(tr("Лесная сова подала знак: ${s.goalReached} мин позади. Идём дальше?", "The forest owl calls: ${s.goalReached} min done. Keep going?"))
            TwoButtons(tr("Хватит", "Enough"), { app.sfx.stopSignal(); game.pauseAll(); game.setGoal(0) }, tr("Ещё столько же", "Same again"), { app.sfx.stopSignal(); game.goalContinue() })
        }
        s.breakOver -> ForestDialog({ game.endBreak() }) {
            Text("☕", fontSize = 40.sp)
            DialogTitle(tr("Перерыв окончен", "Break is over"))
            DialogText(tr("Возвращаемся к тыквам?", "Back to the pumpkins?"))
            TwoButtons(tr("Не сейчас", "Not now"), { game.endBreak() }, tr("Продолжить", "Continue"), { game.resumeAfterBreak() })
        }
    }
}

/** «Вышло обновление»: весь список нового с прокруткой, ничего не обрезаем. */
@Composable
fun UpdateDialog() {
    val app = PumpkyApp.instance
    val u = app.updater
    val state by u.state.collectAsState()
    when (val st = state) {
        is Updater.State.Available -> {
            if (System.currentTimeMillis() < app.prefs.updateRemindAt) return
            val notes = remember(st.notes) { Updater.shortNotes(st.notes) }
            ForestDialog({ }, dismissable = false) {
                DialogTitle(tr("Вышел Pumpky ${st.version}", "Pumpky ${st.version} is out"))
                if (notes.isNotBlank()) Text(notes, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium)
                Text(tr("Тыквы, статистика и настройки сохранятся.", "Pumpkins, stats and settings are kept."), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                TwoButtons(
                    tr("Позже", "Later"), { app.prefs.updateRemindAt = System.currentTimeMillis() + 24L * 3_600_000; u.dismiss() },
                    tr("Обновить", "Update"), { u.fromPrompt = true; u.download(st) },
                )
            }
        }
        is Updater.State.Downloading -> if (u.fromPrompt) ForestDialog({ }, dismissable = false) {
            DialogTitle(tr("Скачиваю Pumpky ${st.version}", "Downloading Pumpky ${st.version}"))
            LinearProgressIndicator({ st.percent / 100f }, Modifier.fillMaxWidth(), color = Pal.Orange, trackColor = Pal.Dusk)
            Text("${st.percent}%", style = MaterialTheme.typography.bodySmall)
        }
        is Updater.State.Downloaded -> if (u.fromPrompt) ForestDialog({ }, dismissable = false) {
            DialogTitle(tr("Обновление скачано", "Update downloaded"))
            DialogText(tr("Нажми «Установить». Если телефон попросит разрешить установку, включи её для Pumpky, вернись сюда и нажми ещё раз.", "Tap «Install». If the phone asks for permission, allow it for Pumpky, come back and tap again."))
            TwoButtons(tr("Позже", "Later"), { u.fromPrompt = false; u.dismiss() }, tr("Установить", "Install"), { u.install(st.file) })
        }
        is Updater.State.Error -> if (u.fromPrompt) ForestDialog({ u.fromPrompt = false; u.dismiss() }) {
            DialogTitle(tr("Не получилось обновиться", "Update failed"))
            DialogText(st.message)
            TwoButtons(tr("Закрыть", "Close"), { u.fromPrompt = false; u.dismiss() }, tr("Ещё раз", "Try again"), { u.fromPrompt = false; u.dismiss(); u.check() })
        }
        else -> {}
    }
}
