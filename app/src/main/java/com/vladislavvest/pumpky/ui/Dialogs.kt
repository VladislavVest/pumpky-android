package com.vladislavvest.pumpky.ui

import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import com.vladislavvest.pumpky.data.SCENES
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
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
import com.vladislavvest.pumpky.data.GameState
import com.vladislavvest.pumpky.data.Pumpkin
import com.vladislavvest.pumpky.data.World
import com.vladislavvest.pumpky.goalSpan
import com.vladislavvest.pumpky.hours
import com.vladislavvest.pumpky.tr
import com.vladislavvest.pumpky.update.Updater

@Composable
private fun TwoButtons(left: String, onLeft: () -> Unit, right: String, onRight: () -> Unit, rightEnabled: Boolean = true) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GhostButton(left, Modifier.weight(1f), onClick = onLeft)
        PrimaryButton(right, Modifier.weight(1f), rightEnabled, onRight)
    }
}

/** Пароль от спрятанного пункта меню. */
@Composable
fun PasswordDialog(onClose: () -> Unit, onRight: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    fun check() { if (text.trim() == Pranks.PASSWORD) { PumpkyApp.instance.sfx.gold(); onRight() } else { wrong = true; text = "" } }
    ForestDialog(onClose) {
        DialogTitle(tr("Пароль", "Password"))
        OutlinedTextField(
            text, { if (it.length <= 12) { text = it; wrong = false } }, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true, isError = wrong,
            placeholder = { Text(if (wrong) tr("Не подошёл, попробуй ещё", "That's not it, try again") else tr("Скажи волшебное число", "Say the magic number"), color = Pal.Muted) },
            textStyle = MaterialTheme.typography.bodyLarge,
            keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { check() }),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Pal.Amber, unfocusedBorderColor = Pal.PanelBorder, cursorColor = Pal.Orange),
        )
        PrimaryButton(tr("Открыть", "Open"), Modifier.fillMaxWidth()) { check() }
    }
}

/** Название тыквы и удаление. */
@Composable
fun EditDialog(p: Pumpkin, onClose: () -> Unit) {
    val game = PumpkyApp.instance.game
    var text by remember(p.id) { mutableStateOf(TextFieldValue(p.title, TextRange(p.title.length))) }
    var sure by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    // клавиатура сразу нужна только безымянной тыкве
    LaunchedEffect(Unit) { if (p.title.isBlank()) runCatching { focus.requestFocus() } }
    val keys = androidx.compose.ui.platform.LocalFocusManager.current
    val plan = remember(p.id) { PlanDraft(p) }
    fun save() {
        if (text.text.trim() != p.title) game.rename(p.id, text.text)
        if (plan.changed) game.plan(p.id, plan.repeat, plan.min, plan.days)
        onClose()
    }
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
        PlanRows(plan) { keys.clearFocus() }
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
    var long by remember { mutableStateOf(s.goalByWork) }
    var min by remember { mutableIntStateOf(if (s.goalMin > 0 && !s.goalByWork) s.goalMin else 60) }
    var hrs by remember { mutableIntStateOf(if (s.goalByWork) (s.goalMin / 60).coerceAtLeast(1) else 20) }
    ForestDialog(onClose) {
        DialogTitle(tr("Цель 🔥", "Goal 🔥"))
        if (s.goalMin > 0) {
            Text(
                if (s.goalByWork) hours((s.goalMs(game.now) / 60_000).toInt()) + " / " + goalSpan(s.goalMin, true)
                else GameLogic.short(s.goalMs(game.now)) + " / " + goalSpan(s.goalMin, false),
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton(if (s.goalSince != null) tr("❚❚ Пауза", "❚❚ Pause") else tr("▶ Дальше", "▶ Resume"), Modifier.weight(1f)) { game.toggleGoalPause() }
                GhostButton(tr("Без цели", "No goal"), Modifier.weight(1f)) { game.setGoal(0); onClose() }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(tr("На сейчас", "For now"), !long, Modifier.weight(1f)) { long = false }
            Chip(tr("Надолго", "Long-term"), long, Modifier.weight(1f)) { long = true }
        }
        DialogText(
            if (long) tr("Например, 40 часов за месяц. Считается только время, когда тыква в работе. Новая сессия такую цель не сбросит.", "For example, 40 hours a month. Only time with a pumpkin at work counts. A new session won't reset it.")
            else tr("Сколько минут хочешь поработать? Когда время выйдет, позовёт сова, даже если экран погас.", "How many minutes do you want to work? The owl will call when time is up, even with the screen off.")
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (long) listOf(5, 10, 20, 40, 80).forEach { h -> Chip("$h", hrs == h) { hrs = h } }
            else listOf(15, 30, 60, 90, 120).forEach { m -> Chip("$m", min == m) { min = m } }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton("−", enabled = if (long) hrs > 1 else min > 5) { if (long) hrs-- else min = (min - 5).coerceAtLeast(5) }
            Text(if (long) goalSpan(hrs * 60, true) else goalSpan(min, false), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = Pal.Gold, textAlign = TextAlign.Center)
            RoundButton("+", enabled = if (long) hrs < 500 else min < 600) { if (long) hrs++ else min = (min + 5).coerceAtMost(600) }
        }
        TwoButtons(tr("Закрыть", "Close"), onClose, if (s.goalMin > 0) tr("Начать заново", "Start over") else tr("Поставить цель", "Set goal"), { if (long) game.setGoal(hrs * 60, byWork = true) else game.setGoal(min); onClose() })
    }
}

/** Громкость кнопок и леса, по отдельности. */
@Composable
fun SoundSliders() {
    val app = PumpkyApp.instance
    val p = app.prefs
    SliderRow(tr("Кнопки", "Buttons"), p.clickVolume, 0..100, { if (it == 0) tr("тихо", "silent") else "$it%" }) { p.clickVolume = it; app.sfx.tryButtons() }
    SliderRow(tr("Звуки леса", "Forest sounds"), p.forestVolume, 0..100, { if (it == 0) tr("тихо", "silent") else "$it%" }) { p.forestVolume = it; app.sfx.tryForest() }
}

/** Рожок: что именно выключить. */
@Composable
fun SoundDialog(onClose: () -> Unit) {
    val app = PumpkyApp.instance
    val p = app.prefs
    fun set(music: Boolean, sfx: Boolean) {
        val woke = music && !p.musicOn
        p.sound(music, sfx)
        if (woke) app.music.userTurnedOn()
        app.game.changed()
    }
    ForestDialog(onClose) {
        DialogTitle(tr("Звук", "Sound"))
        ToggleRow(tr("🎵 Музыка", "🎵 Music"), p.musicOn) { set(it, p.sfxOn) }
        ToggleRow(tr("🎃 Звуки леса и кнопок", "🎃 Forest and button sounds"), p.sfxOn) { set(p.musicOn, it) }
        if (p.sfxOn) SoundSliders()
        val on = p.musicOn || p.sfxOn
        GhostButton(if (on) tr("🔇 Выключить всё", "🔇 Turn everything off") else tr("🔊 Включить всё", "🔊 Turn everything on"), Modifier.fillMaxWidth()) { set(!on, !on) }
        Text(
            if (on || p.signalsIgnoreMute) tr("Сигнал таймера и цели прозвучит всё равно.", "Timer and goal signals will still sound.") else tr("Сигналы таймера сейчас тоже молчат. Включить их можно в меню, раздел «Звук и музыка».", "Timer signals are silent now too. Turn them on in the menu, “Sound and music”."),
            style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        PrimaryButton(tr("Готово", "Done"), Modifier.fillMaxWidth(), onClick = onClose)
    }
}

/** Все поляны: перейти, переименовать, убрать, завести новую. */
@Composable
fun GladesDialog(onClose: () -> Unit) {
    val app = PumpkyApp.instance
    val game = app.game
    val w = game.world
    var editing by remember { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf(false) }
    val gap = with(LocalDensity.current) { 12.dp.toPx() }
    val sorter = remember { Sorter(game, gap) }
    DisposableEffect(Unit) { onDispose { sorter.drop() } }
    ForestDialog(onClose) {
        DialogTitle(tr("Поляны", "Gardens"))
        DialogText(tr("У каждой свои тыквы и своя цель. Таймеры идут на всех сразу.", "Each has its own pumpkins and goal. Timers run in all of them at once."))
        if (w.glades.size > 1) DialogText(tr("Чтобы поменять порядок, потяни за полоски слева.", "To change the order, drag the lines on the left."))
        w.glades.forEach { g -> key(g.id) {
            val on = g.id == w.current
            val shape = RoundedCornerShape(14.dp)
            val held = sorter.held == g.id
            Row(
                Modifier.zIndex(if (held) 1f else 0f).onSizeChanged { sorter.measured(g.id, it.height) }.graphicsLayer { if (held) { translationY = sorter.shift; scaleX = 1.02f; scaleY = 1.02f } }
                    .fillMaxWidth().clip(shape).background(if (on) Color(0x40FF9F43) else Color(0x990F172A)).border(1.dp, if (on) Pal.Amber else Color(0x4094A3B8), shape)
                    .clickable { app.sfx.open(); game.open(g.id); onClose() }.padding(start = if (w.glades.size > 1) 0.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (w.glades.size > 1) Canvas(
                    Modifier.semantics { contentDescription = tr("Передвинуть: ", "Move: ") + game.gladeName(g) }
                        .pointerInput(g.id) { detectDragGestures(onDragStart = { sorter.take(g.id) }, onDragEnd = { sorter.drop() }, onDragCancel = { sorter.drop() }) { change, by -> change.consume(); sorter.drag(by.y) } }
                        .size(48.dp, 52.dp),
                ) {
                    val half = 9.dp.toPx()
                    for (i in -1..1) drawLine(Pal.Amber, center + Offset(-half, i * 6.dp.toPx()), center + Offset(half, i * 6.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
                }
                Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    Text(game.gladeName(g), style = MaterialTheme.typography.titleSmall, color = if (on) Pal.Gold else Pal.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val run = g.pumpkins.count { it.running }
                    Text(
                        (if (g.pumpkins.isEmpty()) tr("Пока пусто", "Empty yet") else "🎃 ${g.doneCount}/${g.pumpkins.size}") +
                            (if (run > 0) tr(" · в работе $run", " · $run running") else "") +
                            (if (g.goalMin > 0) " · 🔥 " + goalSpan(g.goalMin, g.goalByWork) else ""),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(
                    "✎", fontSize = 20.sp, color = Pal.Amber,
                    modifier = Modifier.semantics { contentDescription = tr("Изменить: ", "Edit: ") + game.gladeName(g) }.clickable { app.sfx.click(); editing = g.id }.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            }
        } }
        if (w.glades.size < World.MAX) PrimaryButton(tr("＋ Новая поляна", "＋ New garden"), Modifier.fillMaxWidth()) { adding = true }
        GhostButton(tr("Закрыть", "Close"), Modifier.fillMaxWidth(), onClick = onClose)
    }
    if (adding) AddGladeDialog({ adding = false }, onClose)
    editing?.let { id ->
        w.glades.firstOrNull { it.id == id }?.let { g ->
            NameDialog(tr("Поляна", "Garden"), g.name, tr("Готово", "Done"), { editing = null }, onDelete = if (w.glades.size > 1) ({ editing = null; game.removeGlade(id) }) else null) { game.renameGlade(id, it); editing = null }
        }
    }
}

/** Название новой поляны. После создания сразу открываем её. */
@Composable
fun AddGladeDialog(onClose: () -> Unit, onAdded: () -> Unit = onClose) {
    val app = PumpkyApp.instance
    // сразу предлагаем вид, которого ещё нет
    var scene by remember { mutableStateOf(app.game.world.glades.map { it.look }.let { used -> SCENES.firstOrNull { it !in used } ?: SCENES[0] }) }
    NameDialog(tr("Новая поляна", "New garden"), "", tr("Создать", "Create"), onClose, extra = {
        DialogText(tr("Выбери стиль. Потом его можно сменить в меню.", "Pick a style. You can change it later in the menu."))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SCENES.forEach { id -> SceneCard(id, Modifier.size(78.dp, 104.dp).clickable { app.sfx.click(); scene = id }.semantics { selected = id == scene }, id == scene) }
        }
    }) { onAdded(); app.game.addGlade(it, scene); app.sfx.open() }
}

@Composable
private fun NameDialog(title: String, start: String, ok: String, onClose: () -> Unit, onDelete: (() -> Unit)? = null, extra: @Composable () -> Unit = {}, onOk: (String) -> Unit) {
    var text by remember { mutableStateOf(TextFieldValue(start, TextRange(start.length))) }
    var sure by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    ForestDialog(onClose) {
        DialogTitle(title)
        OutlinedTextField(
            text, { if (it.text.length <= 20) text = it }, Modifier.fillMaxWidth().focusRequester(focus),
            placeholder = { Text(tr("Например: Декабрь", "For example: December"), color = Pal.Muted) },
            textStyle = MaterialTheme.typography.bodyLarge, singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onOk(text.text) }),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Pal.Amber, unfocusedBorderColor = Pal.PanelBorder, cursorColor = Pal.Orange),
        )
        extra()
        PrimaryButton(ok, Modifier.fillMaxWidth()) { onOk(text.text) }
        if (onDelete != null) GhostButton(
            if (sure) tr("Удалить вместе с тыквами? Нажми ещё раз", "Delete with its pumpkins? Tap again") else tr("🗑 Удалить поляну", "🗑 Delete garden"),
            Modifier.fillMaxWidth(), color = Pal.Red,
        ) { if (sure) onDelete() else sure = true }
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
            Unheard()
            DialogText(tr("Прозвенит в ", "Rings at ") + clockTime(System.currentTimeMillis() + at - game.now) + tr(". Экран можно погасить.", ". You can turn the screen off."))
            TwoButtons(tr("Сбросить", "Reset"), { game.stopAlarm() }, tr("Хорошо", "OK"), onClose)
        } else {
            Unheard()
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

/** Сколько ждём второго нажатия на «Выход». */
const val EXIT_MS = 3_000L

/** Кнопка «Выход»: пока идёт время, спрашивает, что с ним делать, иначе просит нажать ещё раз ([hint]). */
@Composable
fun rememberExit(hint: () -> Unit): () -> Unit {
    val app = PumpkyApp.instance
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var ask by remember { mutableStateOf(false) }
    val first = remember { longArrayOf(-EXIT_MS) }
    if (ask) ForestDialog({ ask = false }) {
        DialogTitle(tr("Выйти?", "Exit?"))
        DialogText(tr("Тыквы ещё в работе. Время может идти и без приложения, а можно поставить всё на паузу. Всё сохранится само.", "Pumpkins are still at work. Time can keep running without the app, or you can pause everything. It all saves itself."))
        PrimaryButton(tr("Выйти, время пусть идёт", "Exit, keep the time running"), Modifier.fillMaxWidth()) { ask = false; app.exit(ctx) }
        GhostButton(tr("Поставить всё на паузу и выйти", "Pause everything and exit"), Modifier.fillMaxWidth(), color = Pal.Gold) { ask = false; app.game.pauseEverywhere(); app.exit(ctx) }
        GhostButton(tr("Остаться", "Stay"), Modifier.fillMaxWidth()) { ask = false }
    }
    return {
        val t = android.os.SystemClock.elapsedRealtime()
        if (app.game.world.anyRunning) ask = true
        else if (t - first[0] < EXIT_MS) app.exit(ctx)
        else { first[0] = t; hint() }
    }
}

/** Уведомления запрещены: с погашенным экраном таймер промолчит, об этом надо сказать сразу. */
@Composable
internal fun Unheard() {
    val app = PumpkyApp.instance
    // пока не спрашивали разрешение, предупреждать рано: спросим, когда таймер запустят
    if (!app.prefs.askedNotify && android.os.Build.VERSION.SDK_INT >= 33 || com.vladislavvest.pumpky.notify.Notifier.allowed(app)) return
    Text(
        tr("🔔 Уведомления выключены, с погашенным экраном таймер промолчит. Нажми, чтобы включить", "🔔 Notifications are off, so the timer stays silent with the screen off. Tap to enable"),
        Modifier.fillMaxWidth().clickable { app.sfx.click(); com.vladislavvest.pumpky.notify.Notifier.openSettings(app) }.padding(vertical = 4.dp),
        style = MaterialTheme.typography.bodyMedium, color = Pal.Orange, textAlign = TextAlign.Center,
    )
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
    val w = game.world
    val goal = w.glades.firstOrNull { it.goalReached > 0 }
    val rest = w.glades.firstOrNull { it.breakOver }
    val rung = w.glades.firstNotNullOfOrNull { g -> (g.pumpkins + g.kept).firstOrNull { it.rang }?.let { g to it } }
    /** Когда полян несколько, пишем, с какой позвали. */
    @Composable fun from(g: GameState) { if (w.glades.size > 1) Text(game.gladeName(g), style = MaterialTheme.typography.titleSmall, color = Pal.Amber) }
    when {
        w.alarmRang -> ForestDialog({ game.dismissAlarm() }) {
            Text("⏱️", fontSize = 40.sp)
            DialogTitle(tr("Время вышло!", "Time is up!"))
            PrimaryButton(tr("Хорошо", "OK"), Modifier.fillMaxWidth()) { game.dismissAlarm() }
        }
        rung != null -> ForestDialog({ game.answer(rung.first.id, rung.second.id) }) {
            val (g, p) = rung
            OwlHead()
            from(g)
            DialogTitle(game.titleOf(g, p))
            DialogText(tr("Угу! Пора, сова напоминает.", "Hoo! It's time, says the owl."))
            // дело ждёт новой сессии: лопать пока нечего
            if (g.pumpkins.any { it.id == p.id }) TwoButtons(tr("Через 10 минут", "In 10 minutes"), { game.answer(g.id, p.id, later = 10) }, tr("Сделано", "Done"), { game.answerDone(g.id, p.id) })
            else GhostButton(tr("Через 10 минут", "In 10 minutes"), Modifier.fillMaxWidth()) { game.answer(g.id, p.id, later = 10) }
            GhostButton(tr("Хорошо, помню", "OK, got it"), Modifier.fillMaxWidth()) { game.answer(g.id, p.id) }
        }
        goal != null -> ForestDialog({ }, dismissable = false) {
            val span = goalSpan(goal.goalReached, goal.goalByWork)
            Text("🔥", fontSize = 40.sp)
            from(goal)
            DialogTitle(tr("Цель достигнута!", "Goal reached!"))
            DialogText(tr("Лесная сова подала знак: $span позади. Идём дальше?", "The forest owl calls: $span done. Keep going?"))
            TwoButtons(tr("Хватит", "Enough"), { app.sfx.stopSignal(); game.pauseAll(goal.id); game.setGoal(0, glade = goal.id); }, tr("Ещё столько же", "Same again"), { app.sfx.stopSignal(); game.goalContinue(goal.id) })
        }
        rest != null -> ForestDialog({ game.endBreak(rest.id) }) {
            Text("☕", fontSize = 40.sp)
            from(rest)
            DialogTitle(tr("Перерыв окончен", "Break is over"))
            DialogText(tr("Возвращаемся к тыквам?", "Back to the pumpkins?"))
            TwoButtons(tr("Не сейчас", "Not now"), { game.endBreak(rest.id) }, tr("Продолжить", "Continue"), { game.resumeAfterBreak(rest.id) })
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
