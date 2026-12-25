package com.vladislavvest.pumpky.ui

import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.vladislavvest.pumpky.Game
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.data.Feats
import com.vladislavvest.pumpky.data.GOLDEN_SPLAT
import com.vladislavvest.pumpky.data.GameLogic
import com.vladislavvest.pumpky.data.Jokes
import com.vladislavvest.pumpky.data.Pumpkin
import com.vladislavvest.pumpky.data.SKINS
import com.vladislavvest.pumpky.data.skin
import com.vladislavvest.pumpky.goalSpan
import com.vladislavvest.pumpky.hours
import com.vladislavvest.pumpky.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import kotlin.math.PI
import kotlin.math.sin

/** Цифры таймера одинаковой ширины, чтобы плашка не дёргалась каждую секунду. */
val Digits = TextStyle(fontFamily = Comfortaa, fontWeight = FontWeight(700), fontSize = 14.sp, fontFeatureSettings = "tnum")

private class Combo(val at: Offset, val n: Int)

@Composable
fun GardenScreen(openMenu: () -> Unit, openStats: () -> Unit, startCat: Boolean = false, openPranks: () -> Unit = {}) {
    val app = PumpkyApp.instance
    val game = app.game
    val prefs = app.prefs
    val s = game.state

    var zen by remember { mutableStateOf(false) }
    var goalOpen by remember { mutableStateOf(false) }
    var gladesOpen by remember { mutableStateOf(false) }
    var soundOpen by remember { mutableStateOf(false) }
    var alarmOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var summary by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    var bats by remember { mutableStateOf(false) }
    val bursts = rememberBursts()
    val combos = remember { mutableStateMapOf<Long, Combo>() }
    val places = remember { HashMap<Int, LayoutCoordinates>() }
    val trash = remember { TrashState() }
    val hiding = remember { mutableStateMapOf<Int, Boolean>() }
    var grown by remember { mutableStateOf<Int?>(null) }
    var armed by remember { mutableStateOf<Pair<Int, Long>?>(null) }

    BackHandler(zen) { zen = false }

    // проверка приколов: своя поляна, без карточек, если они мешают смотреть
    val test = Pranks.test
    LaunchedEffect(test) { zen = test?.zen == true }
    BackHandler(test != null) { openPranks() }

    // у новогодней тыквы ворон раз в несколько минут снимает шапку
    var robbed by remember { mutableStateOf<Int?>(null) }
    val asked = remember { Pranks.steal }
    LaunchedEffect(prefs.skin, robbed == null, Pranks.steal) {
        if (robbed != null) return@LaunchedEffect
        val now = Pranks.steal != asked && Pranks.santa
        if (!now && prefs.skin != "santa") return@LaunchedEffect
        delay(if (now) 300L else 90_000L + kotlin.random.Random.nextLong(210_000))
        val free = game.state.pumpkins.filter { !it.popped && places[it.id]?.takeIf { c -> c.isAttached }?.boundsInRoot()?.let { b -> b.height > 0 } == true }
        // вслепую шапки не крадут: ворона должно быть видно
        if (!zen && !trash.dragging) robbed = free.randomOrNull()?.id
    }
    var boo by remember { mutableStateOf<Int?>(null) }

    // лопнул тыкву и ничем не занят: можно спросить, нравится ли
    var popped by remember { mutableStateOf(0) }
    var untilJoke by remember { mutableStateOf(3 + kotlin.random.Random.nextInt(5)) }
    LaunchedEffect(popped) {
        if (popped == 0) return@LaunchedEffect
        delay(3_500)
        if (test == null && !zen && !goalOpen && !alarmOpen && editing == null && game.supportDue()) Pranks.card = Pranks.Card.SUPPORT
    }
    // на Xiaomi один раз, когда впервые завели таймер, цель или дело
    val waits = game.world.alarmAt != null || game.world.anyRunning || s.goalSince != null || s.pumpkins.any { it.remindAt != null }
    LaunchedEffect(waits, alarmOpen, goalOpen) {
        if (!waits || alarmOpen || goalOpen || prefs.batteryAsked || !Xiaomi.here) return@LaunchedEffect
        delay(2_000)
        if (com.vladislavvest.pumpky.notify.Notifier.allowed(app)) { prefs.batteryAsked = true; Pranks.card = Pranks.Card.BATTERY }
    }

    LaunchedEffect(Unit) {
        game.fx.collect { fx ->
            when (fx) {
                is Game.Fx.Toast -> toast = fx.text
                is Game.Fx.Grown -> grown = fx.id
                Game.Fx.Bats -> bats = true
                is Game.Fx.Boo -> boo = fx.id
                is Game.Fx.Popped -> {
                    popped++
                    // иногда лес отзывается шуткой, но ничего важного не перебивает
                    if (!prefs.focus && !fx.golden && !fx.allPopped && --untilJoke <= 0) { untilJoke = 5 + kotlin.random.Random.nextInt(5); launch { delay(650); if (toast == null && game.news.isEmpty()) toast = Jokes.next(Jokes.Kind.POP) } }
                    val at = places[fx.id]?.takeIf { it.isAttached }?.boundsInRoot()?.center ?: return@collect
                    val splat = if (fx.golden) GOLDEN_SPLAT else SKINS.skin(prefs.skin).splat
                    bursts += Burst(at, splat, fx.golden, fx.combo, prefs.popPower, prefs.skin)
                    if (fx.combo >= 2) combos[System.nanoTime()] = Combo(at, fx.combo)
                }
            }
        }
    }
    // достижения рассказываем по очереди, после обычных подсказок
    LaunchedEffect(toast == null, game.news.size) {
        if (toast == null && game.news.isNotEmpty()) { delay(250); game.news.removeFirstOrNull()?.let { toast = game.newsText(it) } }
    }
    // «Просто лес»: экран не гаснет, пока смотришь, но не дольше, чем нужно для «Бездельника»
    val view = LocalView.current
    LaunchedEffect(zen) {
        if (!zen) return@LaunchedEffect
        view.keepScreenOn = true
        try {
            var idle = 0L; var total = 0L
            while (total < Feats.IDLE_MS + 60_000) {
                delay(1000); total += 1000
                idle = if (!app.foreground || game.world.anyRunning) 0 else idle + 1000
                if (idle == Feats.IDLE_MS) game.achieve("idle")
            }
        } finally { view.keepScreenOn = false }
    }
    LaunchedEffect(toast) { toast?.let { delay((Jokes.seconds(it) * 1000).toLong()); toast = null } }
    LaunchedEffect(s.allPopped, s.summaryShown) {
        if (s.allPopped && !s.summaryShown) { delay(2200); game.summaryShown(); summary = true }
    }

    ForestScene(dim = if (zen) 0f else 0.18f) {
        AnimatedVisibility(!zen, enter = fadeIn(), exit = fadeOut()) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Snug { GladeTabs { gladesOpen = true } }
                Snug { TopBar(onGlades = { gladesOpen = true }, onGoal = { goalOpen = true }, onZen = { zen = true; toast = tr("Просто лес. Вернуть карточки можно кнопкой в углу", "Just the forest. Bring the cards back with the corner button") }, onSound = { soundOpen = true }) }
                BreakBar()
                Grid(
                    Modifier.weight(1f), hiding, places, trash, grown, { grown = null }, boo, { boo = null },
                    onPumpkin = { p ->
                        if (!p.popped) {
                            if (prefs.hidePopped) hiding[p.id] = true
                            game.pop(p.id)
                        } else {
                            val t = System.currentTimeMillis()
                            if (armed?.first == p.id && t - (armed?.second ?: 0) < 3000) { armed = null; toast = null; game.replant(p.id) }
                            else { app.sfx.click(); armed = p.id to t; toast = tr("Нажми ещё раз, чтобы посадить заново (время обнулится)", "Tap again to replant (time resets)") }
                        }
                    },
                    onEdit = { editing = it },
                )
                Snug { BottomBar(onTimer = { alarmOpen = true }, openStats, openMenu) { toast = tr("Нажми ещё раз, чтобы выйти. Всё сохранено", "Tap again to exit. Everything is saved") } }
            }
        }
        if (prefs.cat) GardenCat(zen, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (zen) 6.dp else 66.dp), startCat) { places.values.maxOfOrNull { c -> if (c.isAttached) c.boundsInRoot().bottom else 0f } ?: 0f }
        BurstLayer(bursts)
        combos.forEach { (key, c) -> androidx.compose.runtime.key(key) { ComboLabel(c) { combos.remove(key) } } }
        if (!zen) Grumble(places) { trash.dragging || editing != null || toast != null }
        if (bats) Bats { bats = false }
        robbed?.let { id ->
            HatThief(id, { places[id]?.takeIf { it.isAttached && !zen }?.let { androidx.compose.ui.geometry.Rect(it.positionInRoot(), androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())) } }) { robbed = null }
        }
        // возвращает карточки только кнопка: по лесу можно тыкать сколько угодно
        AnimatedVisibility(zen && test == null, Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 12.dp, bottom = 12.dp), enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier.size(54.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(0x8C0F1626)).border(1.dp, Color(0x66FFB142), androidx.compose.foundation.shape.CircleShape)
                    .clickable { app.sfx.click(); zen = false }.semantics { contentDescription = tr("Вернуть карточки", "Bring the cards back") }.alpha(0.88f),
                contentAlignment = Alignment.Center,
            ) { Ico("↩", 34.dp) }
        }
        if (test != null) TestBar(test, Modifier.align(Alignment.TopCenter).statusBarsPadding(), openPranks)

        if (trash.dragging) TrashCorner(trash, Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 10.dp, bottom = 6.dp))

        // «Вернуть» и подсказки
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (zen) 112.dp else 78.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            toast?.let { Pill { Text(it, style = MaterialTheme.typography.labelMedium, color = Pal.Gold, textAlign = TextAlign.Center) } }
            if (!zen && game.world.paperFresh && game.undo == null && game.removed == null) game.world.paper?.let { paper ->
                Pill {
                    Text(tr("Вышла «Лесная газета»", "The Forest Times is out"), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.padding(4.dp))
                    Text(
                        tr("Читать", "Read"), style = MaterialTheme.typography.labelMedium, color = Pal.Orange,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { app.sfx.open(); game.paperRead(); Pranks.paper = paper }.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                    Text("✕", style = MaterialTheme.typography.labelMedium, color = Pal.Muted, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { app.sfx.click(); game.paperRead() }.semantics { contentDescription = tr("Закрыть", "Close") }.padding(horizontal = 8.dp, vertical = 6.dp))
                }
            }
            if (!zen) game.removed?.let {
                Pill {
                    Text(tr("Тыква удалена", "Pumpkin removed"), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.padding(6.dp))
                    Text(
                        tr("Вернуть", "Undo"), style = MaterialTheme.typography.labelMedium, color = Pal.Orange,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { game.undoRemove() }.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
            if (!zen) game.undo?.let {
                Pill {
                    Text(tr("Тыква лопнута", "Pumpkin popped"), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.padding(6.dp))
                    Text(
                        tr("Вернуть", "Undo"), style = MaterialTheme.typography.labelMedium, color = Pal.Orange,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { hiding.remove(it.id); game.undoPop() }.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }

    if (soundOpen) SoundDialog { soundOpen = false }
    if (gladesOpen) GladesDialog { gladesOpen = false }
    if (goalOpen) GoalDialog { goalOpen = false }
    if (alarmOpen) AlarmDialog { alarmOpen = false }
    editing?.let { id -> s.pumpkins.firstOrNull { it.id == id }?.let { EditDialog(it) { editing = null } } }
    if (summary) SummaryDialog(onStay = { summary = false }, onNew = { summary = false; game.clearSession() })
    when (Pranks.card) {
        Pranks.Card.SUPPORT -> SupportDialog { Pranks.card = null }
        Pranks.Card.BATTERY -> BatteryDialog { Pranks.card = null }
        null -> Unit
    }
    if (Pranks.wish) WishDialog { Pranks.wish = false }
    Pranks.shot?.let { PostcardView(it) { Pranks.shot = null } }
    Pranks.note?.let { NoteView(it) { Pranks.note = null } }
    Pranks.paper?.let { PaperView(it) { Pranks.paper = null } }
    SignalDialogs()
}

/** Сверху на проверке прикола: как называется, повторить, назад к списку. */
@Composable
private fun TestBar(test: Pranks.Test, modifier: Modifier, back: () -> Unit) {
    Row(modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RoundButton("‹", Modifier.semantics { contentDescription = tr("К списку", "To the list") }, onClick = back)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Pill { Text(test.name, style = MaterialTheme.typography.labelSmall, color = Pal.Gold, textAlign = TextAlign.Center) } }
        RoundButton("↻", Modifier.semantics { contentDescription = tr("Ещё раз", "Again") }) { Pranks.again++ }
    }
}

@Composable
private fun Pill(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.clip(shape).background(Color(0xF20A0E18)).border(1.dp, Color(0x8CFFB142), shape).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun ComboLabel(c: Combo, onDone: () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, androidx.compose.animation.core.tween(1300)); onDone() }
    val d = LocalDensity.current
    Text(
        "x${c.n}!",
        style = MaterialTheme.typography.displaySmall.copy(color = Color(0xFFFDE047), fontSize = 26.sp),
        modifier = Modifier.offset { with(d) { IntOffset((c.at.x - 26.dp.toPx()).toInt(), (c.at.y - 62.dp.toPx() - 34.dp.toPx() * a.value).toInt()) } }
            .graphicsLayer { val v = a.value; alpha = if (v < 0.2f) v * 5 else 1 - (v - 0.2f) / 0.8f; val k = if (v < 0.2f) 0.6f + v * 3.2f else 1.24f - v * 0.24f; scaleX = k; scaleY = k },
    )
}

/** Забытая тыква ворчит: первый раз вскоре после захода, потом раз в несколько минут. */
@Composable
private fun Grumble(places: Map<Int, LayoutCoordinates>, busy: () -> Boolean) {
    val app = PumpkyApp.instance
    var said by remember { mutableStateOf<Pair<Int, String>?>(null) }
    val asked = remember { Pranks.grumble }
    val held by rememberUpdatedState(busy)
    LaunchedEffect(Pranks.grumble) {
        val now = Pranks.grumble != asked
        delay(if (now) 1_300L else 12_000L + kotlin.random.Random.nextLong(14_000))
        while (true) {
            val old = app.game.state.pumpkins.filter { p -> (p.id == Pranks.dusty || com.vladislavvest.pumpky.data.Chores.dust(p, System.currentTimeMillis()) > 0f) && places[p.id]?.takeIf { it.isAttached }?.boundsInRoot()?.let { it.height > 0 } == true }
            if (old.isNotEmpty() && !app.prefs.focus && app.foreground && !held()) {
                val text = Jokes.next(Jokes.Kind.DUSTY)
                said = old.random().id to text
                delay((Jokes.seconds(text) * 1000).toLong() + 600)
                said = null
            }
            delay(180_000L + kotlin.random.Random.nextLong(180_000))
        }
    }
    DisposableEffect(Unit) { onDispose { Pranks.dusty = null } }
    said?.let { (id, text) ->
        val at = places[id]?.takeIf { it.isAttached }?.boundsInRoot() ?: return@let
        // облачко над тыквой, целиком на экране
        androidx.compose.ui.layout.Layout({ Cloud(text) }) { m, c ->
            val p = m.first().measure(c.copy(minWidth = 0, minHeight = 0, maxWidth = minOf(c.maxWidth, 230.dp.roundToPx())))
            layout(c.maxWidth, c.maxHeight) {
                val edge = 8.dp.roundToPx()
                p.place((at.center.x.toInt() - p.width / 2).coerceIn(edge, maxOf(edge, c.maxWidth - p.width - edge)), (at.top.toInt() - p.height + 10.dp.roundToPx()).coerceAtLeast(edge))
            }
        }
    }
}

/** Корзина в углу: появляется, пока карточку держат в руке. */
private class TrashState {
    var dragging by mutableStateOf(false)
    var over by mutableStateOf(false)
    var box = androidx.compose.ui.geometry.Rect.Zero
}

@Composable
private fun TrashCorner(s: TrashState, modifier: Modifier) {
    val shape = RoundedCornerShape(18.dp)
    val k by androidx.compose.animation.core.animateFloatAsState(if (s.over) 1.12f else 1f, label = "trash")
    Column(
        modifier.onGloballyPositioned { s.box = it.boundsInRoot() }.width(124.dp)
            .graphicsLayer { scaleX = k; scaleY = k; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 1f) }
            .clip(shape).background(if (s.over) Color(0xF2B91C1C) else Color(0xF23B1218))
            .border(1.5.dp, if (s.over) Color(0xFFFECACA) else Pal.Red, shape).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Ico("🗑", 40.dp)
        Text(if (s.over) tr("Отпусти", "Release") else tr("Удалить", "Delete"), style = MaterialTheme.typography.labelMedium, color = Color(0xFFFEE2E2))
    }
}

// ---------- Верхняя и нижняя полоски ----------

private val Bar = Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xB3111727)).border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(16.dp))

/** Поляны в ряд: одно нажатие, и ты на другой. Видна всегда, чтобы сразу было понятно, что полян может быть несколько. */
@Composable
fun GladeTabs(onMore: () -> Unit) {
    val app = PumpkyApp.instance
    val game = app.game
    val w = game.world
    var adding by remember { mutableStateOf(false) }
    if (adding) AddGladeDialog({ adding = false })
    val scroll = rememberScrollState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val spots = remember { HashMap<Int, Pair<Int, Int>>() }
    val shape = RoundedCornerShape(12.dp)
    val arrow = with(androidx.compose.ui.platform.LocalDensity.current) { 40.dp.roundToPx() }
    val haptic = LocalHapticFeedback.current
    val gap = with(LocalDensity.current) { 6.dp.toPx() }
    val sorter = remember { Sorter(game, gap) }
    DisposableEffect(Unit) { onDispose { sorter.drop() } }
    // вкладку притащили к краю: ряд едет следом
    LaunchedEffect(sorter.held) {
        val id = sorter.held ?: return@LaunchedEffect
        while (true) {
            androidx.compose.runtime.withFrameNanos { }
            val (x, wide) = spots[id] ?: continue
            val left = x + sorter.shift - scroll.value
            val by = if (left < 0f) -gap else if (left + wide > scroll.viewportSize) gap else continue
            sorter.drag(scroll.scrollBy(by))
        }
    }
    // открытая поляна всегда на виду
    LaunchedEffect(w.current, scroll.maxValue) {
        val (x, wide) = spots[w.current] ?: return@LaunchedEffect
        val seen = scroll.viewportSize
        // запас, чтобы название не пряталось под стрелкой
        if (x - arrow < scroll.value) scroll.animateScrollTo((x - arrow).coerceAtLeast(0)) else if (x + wide + arrow > scroll.value + seen) scroll.animateScrollTo((x + wide + arrow - seen).coerceAtMost(scroll.maxValue))
    }
    fun move(dir: Int) { app.sfx.click(); scope.launch { scroll.animateScrollTo((scroll.value + dir * scroll.viewportSize * 2 / 3).coerceIn(0, scroll.maxValue)) } }
    Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Row(Modifier.horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                w.glades.forEach { g -> key(g.id) {
                    val on = g.id == w.current
                    val held = sorter.held == g.id
                    Row(
                        Modifier.zIndex(if (held) 1f else 0f).onGloballyPositioned { spots[g.id] = it.positionInParent().x.toInt() to it.size.width; sorter.measured(g.id, it.size.width) }
                            .graphicsLayer { if (held) { translationX = sorter.shift; scaleX = 1.06f; scaleY = 1.06f } }
                            .pointerInput(g.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); sorter.take(g.id) },
                                    onDragEnd = { sorter.drop() }, onDragCancel = { sorter.drop() },
                                ) { change, by -> change.consume(); sorter.drag(by.x) }
                            }.clip(shape).background(if (on) Color(0xCC5A3A1E) else Color(0xB3111727)).border(1.dp, if (on) Pal.Amber else Color(0x1FFFFFFF), shape)
                            .clickable { if (!on) { app.sfx.open(); game.open(g.id) } }.heightIn(min = 38.dp).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (g.anyRunning) Text("● ", style = MaterialTheme.typography.labelSmall, color = Pal.Orange)
                        Text(game.gladeName(g), Modifier.widthIn(max = 150.dp), style = MaterialTheme.typography.labelMedium, color = if (on) Pal.Gold else Pal.Soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } }
            }
            // стрелка появляется, когда с этой стороны есть ещё поляны
            if (scroll.canScrollBackward) MoreTabs("‹", tr("Поляны левее", "Gardens to the left"), Modifier.align(Alignment.CenterStart)) { move(-1) }
            if (scroll.canScrollForward) MoreTabs("›", tr("Поляны правее", "Gardens to the right"), Modifier.align(Alignment.CenterEnd)) { move(1) }
        }
        // яркая и всегда на месте, за край не уезжает
        if (w.glades.size < com.vladislavvest.pumpky.data.World.MAX) Box(
            Modifier.padding(start = 6.dp).shadow(8.dp, shape, ambientColor = Pal.Orange, spotColor = Pal.Orange).clip(shape).background(Brush.linearGradient(listOf(Color(0xFFFFB142), Color(0xFFFF793F))))
                .clickable { app.sfx.click(); adding = true }.semantics { contentDescription = tr("Новая поляна", "New garden") }.heightIn(min = 38.dp).padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) { Text(if (w.glades.size > 2) "＋" else tr("＋ Поляна", "＋ Garden"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight(800), color = Color(0xFF16120E), maxLines = 1) }
        Text("✎", fontSize = 17.sp, color = Pal.Amber, modifier = Modifier.padding(start = 2.dp).clip(shape).clickable { app.sfx.click(); onMore() }.semantics { contentDescription = tr("Настроить поляны", "Edit gardens") }.padding(horizontal = 12.dp, vertical = 8.dp))
    }
}

@Composable
private fun MoreTabs(sign: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.clip(shape).background(Color(0xF25A3A1E)).border(1.dp, Pal.Amber, shape).clickable(onClick = onClick).semantics { contentDescription = label }.size(34.dp, 38.dp),
        contentAlignment = Alignment.Center,
    ) { Text(sign, fontSize = 22.sp, fontWeight = FontWeight(800), color = Pal.Gold) }
}

@Composable
private fun TopBar(onGlades: () -> Unit, onGoal: () -> Unit, onZen: () -> Unit, onSound: () -> Unit) {
    val app = PumpkyApp.instance
    val s = app.game.state
    val streak = s.stats.streak(app.game.today())
    Row(Modifier.padding(start = 10.dp, end = 10.dp, top = 6.dp).fillMaxWidth().then(Bar).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "🎃 ${s.doneCount}/${s.pumpkins.size} ▾", style = MaterialTheme.typography.labelLarge, maxLines = 1,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { app.sfx.click(); onGlades() }.semantics { contentDescription = tr("Поляны", "Gardens") }.padding(horizontal = 6.dp, vertical = 11.dp),
        )
        if (streak > 1) Text(tr("📅 $streak дн.", "📅 $streak d"), style = MaterialTheme.typography.labelSmall, color = Pal.Muted, maxLines = 1)
        Spacer(Modifier.weight(1f))
        GoalChip(onGoal)
        Spacer(Modifier.padding(3.dp))
        IconBtn("🌲", tr("Спрятать карточки и смотреть на лес", "Hide the cards and watch the forest"), onZen)
        Box {
            IconBtn(if (app.prefs.musicOn || app.prefs.sfxOn) "🔊" else "🔇", tr("Звук", "Sound"), onSound)
            // что-то одно выключено: маленькая картинка показывает, что осталось
            if (app.prefs.musicOn != app.prefs.sfxOn) Ico(if (app.prefs.musicOn) "🎵" else "🎃", 15.dp, Modifier.align(Alignment.BottomEnd).padding(end = 3.dp, bottom = 5.dp))
        }
    }
}

@Composable
private fun IconBtn(icon: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(10.dp)).clickable { PumpkyApp.instance.sfx.click(); onClick() }.semantics { contentDescription = label }
            .heightIn(min = 44.dp).padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) { Ico(icon, 27.dp) }
}

@Composable
private fun GoalChip(onClick: () -> Unit) {
    val game = PumpkyApp.instance.game
    val s = game.state
    val shape = RoundedCornerShape(12.dp)
    val min = ((if (s.goalMin > 0) s.goalMs(game.now) else s.sessionMs(game.now)) / 60_000).toInt()
    val part = if (s.goalMin > 0) (s.goalMs(game.now).toFloat() / (s.goalMin * 60_000f)).coerceIn(0f, 1f) else 0f
    val paused = s.goalMin > 0 && s.goalSince == null
    Column(
        Modifier.clip(shape)
            .background(Brush.linearGradient(if (part >= 0.5f) listOf(Color(0xD1EA580C), Color(0x7AF59E0B)) else listOf(Color(0x80B4530A), Color(0x40EA580C))))
            .border(1.dp, if (paused) Color(0x6694A3B8) else Color(0xA6FBBF3C), shape)
            .clickable { PumpkyApp.instance.sfx.click(); onClick() }.heightIn(min = 40.dp).padding(horizontal = 11.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            if (s.goalMin > 0) (if (paused) "❚❚ " else "🔥 ") + (if (s.goalByWork) hours(min) + " / " + goalSpan(s.goalMin, true) else "$min / " + goalSpan(s.goalMin, false))
            else if (min > 0) "🔥 $min " + tr("мин", "min") else tr("🔥 Цель", "🔥 Goal"),
            style = MaterialTheme.typography.labelMedium, color = Color(0xFFFFF3C4), maxLines = 1,
        )
        if (s.goalMin > 0) androidx.compose.foundation.Canvas(Modifier.padding(top = 3.dp).width(84.dp).height(3.dp)) {
            val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
            drawRoundRect(Color(0x33FFFFFF), cornerRadius = r)
            if (part > 0f) drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFFFF7A18), Color(0xFFFFD166))), size = size.copy(width = size.width * part.coerceAtLeast(0.05f)), cornerRadius = r)
        }
    }
}

@Composable
private fun BottomBar(onTimer: () -> Unit, openStats: () -> Unit, openMenu: () -> Unit, exitHint: () -> Unit) {
    val app = PumpkyApp.instance
    val s = app.game.state
    val exit = rememberExit(exitHint)
    Row(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 6.dp, top = 4.dp).fillMaxWidth().then(Bar).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        val m = Modifier.weight(1f)
        NavBtn("🎯", tr("Фокус", "Focus"), m, app.prefs.focus) { app.prefs.focus = !app.prefs.focus }
        val left = s.alarmAt?.let { GameLogic.short((it - app.game.now + 999).coerceAtLeast(0)) }
        NavBtn("⏱️", left ?: tr("Таймер", "Timer"), m, left != null, onTimer)
        NavBtn("➕", tr("Тыква", "Plant"), m, false) { app.game.add() }
        NavBtn("📊", tr("Статы", "Stats"), m, false, openStats)
        NavBtn("⚙️", tr("Меню", "Menu"), m, false, openMenu)
        NavBtn("🚪", tr("Выход", "Exit"), m, false, exit)
    }
}

@Composable
private fun NavBtn(icon: String, label: String, modifier: Modifier, active: Boolean, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(if (active) Color(0x33FF9F43) else Color.Transparent)
            .clickable { PumpkyApp.instance.sfx.click(); onClick() }.padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Ico(icon, 28.dp)
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = if (active) Pal.Gold else Pal.Soft, maxLines = 1)
    }
}

/** Полоска перерыва помидоро. */
@Composable
private fun BreakBar() {
    val game = PumpkyApp.instance.game
    val until = game.state.breakUntil ?: return
    Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp).fillMaxWidth().then(Bar).padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(tr("☕ Перерыв", "☕ Break") + "  " + GameLogic.short((until - game.now + 999).coerceAtLeast(0)), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = Pal.Gold)
        GhostButton(tr("Пропустить", "Skip")) { game.resumeAfterBreak() }
    }
}

// ---------- Поляна ----------

@Composable
private fun Grid(
    modifier: Modifier, hiding: MutableMap<Int, Boolean>, places: HashMap<Int, LayoutCoordinates>, trash: TrashState, grown: Int?, onGrown: () -> Unit, boo: Int?, onBooed: () -> Unit,
    onPumpkin: (Pumpkin) -> Unit, onEdit: (Int) -> Unit,
) {
    val app = PumpkyApp.instance
    val game = app.game
    val s = game.state
    val grid = rememberLazyGridState()
    val list = if (app.prefs.hidePopped) s.pumpkins.filter { !it.popped || hiding[it.id] == true } else s.pumpkins
    val dimOthers = app.prefs.focus && s.anyRunning

    var dragId by remember { mutableStateOf<Int?>(null) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    var grab by remember { mutableStateOf(Offset.Zero) }
    var scroll by remember { mutableFloatStateOf(0f) }
    val dragging = dragId != null
    var place by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var before by remember { mutableStateOf(emptyList<Int>()) }
    var gridHeight by remember { mutableFloatStateOf(0f) }
    fun drop() { dragId = null; scroll = 0f; trash.dragging = false; trash.over = false }
    val clock = rememberForestClock()
    val tap by rememberUpdatedState(onPumpkin)

    fun itemAt(o: Offset) = grid.layoutInfo.visibleItemsInfo.firstOrNull {
        val y = o.y + grid.layoutInfo.viewportStartOffset
        o.x >= it.offset.x && o.x < it.offset.x + it.size.width && y >= it.offset.y && y < it.offset.y + it.size.height
    }

    fun swapUnderFinger() {
        if (trash.over || finger.y > gridHeight) return
        val id = dragId ?: return
        val target = itemAt(finger)?.key as? Int ?: return
        if (target != id) game.swap(id, target)
    }

    LaunchedEffect(dragging) { while (dragId != null) { if (scroll != 0f) { grid.scrollBy(scroll); swapUnderFinger() }; delay(16) } }
    LaunchedEffect(s.pumpkins.size) { if (grown != null && grown == s.pumpkins.lastOrNull()?.id) grid.animateScrollToItem(list.lastIndex.coerceAtLeast(0)) }

    if (list.isEmpty()) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(tr("Все тыквы лопнуты и спрятаны 🎃", "All pumpkins are popped and hidden 🎃"), style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    LazyVerticalGrid(
        GridCells.Adaptive(102.dp), state = grid, userScrollEnabled = !dragging,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().onGloballyPositioned { place = it; gridHeight = it.size.height.toFloat() }.pointerInput(Unit) {
            detectDragGesturesAfterLongPress(
                onDragStart = { o ->
                    itemAt(o)?.let { info ->
                        dragId = info.key as Int; finger = o
                        grab = Offset(o.x - info.offset.x, o.y - info.offset.y); before = game.state.pumpkins.map { it.id }; trash.dragging = true; app.sfx.lift()
                    }
                },
                onDrag = { ch, d ->
                    ch.consume(); finger += d
                    val over = place?.takeIf { it.isAttached }?.localToRoot(finger)?.let { trash.box.contains(it) } == true
                    if (over && !trash.over) app.sfx.lift()
                    trash.over = over
                    val edge = 70f * this.density
                    scroll = when { over || finger.y > size.height -> 0f; finger.y < edge -> -9f * this.density / 2; finger.y > size.height - edge -> 9f * this.density / 2; else -> 0f }
                    swapUnderFinger()
                },
                onDragEnd = { val id = dragId; val del = trash.over; drop(); if (del) game.order(before); game.changed(); if (del && id != null) game.remove(id) },
                onDragCancel = { drop(); game.changed() },
            )
        },
    ) {
        items(list, key = { it.id }) { p ->
            val dragged = p.id == dragId
            Snug { PumpkinCard(
                p, game.titleOf(s, p), p.title.isBlank(), dimmed = dimOthers && !p.running, dragged = dragged,
                modifier = (if (dragged) Modifier.zIndex(2f).graphicsLayer {
                    val info = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == p.id }
                    if (info != null) { translationX = finger.x - grab.x - info.offset.x; translationY = finger.y - grab.y - info.offset.y }
                    scaleX = 1.05f; scaleY = 1.05f
                } else Modifier.animateItem()),
                hidingNow = hiding[p.id] == true, onHidden = { hiding.remove(p.id) },
                grow = grown == p.id, onGrown = onGrown, boo = boo == p.id, onBooed = onBooed,
                onPlace = { places[p.id] = it }, clock = clock,
                // отпустили после перетаскивания — это не нажатие
                onPumpkin = { if (dragId == null) tap(p) }, onTimer = { if (dragId == null) { app.sfx.click(); game.toggle(p.id) } },
                onTitle = { if (dragId == null) { app.sfx.click(); onEdit(p.id) } },
            ) }
        }
    }
}

@Composable
private fun PumpkinCard(
    p: Pumpkin, title: String, placeholder: Boolean, dimmed: Boolean, dragged: Boolean, modifier: Modifier,
    hidingNow: Boolean, onHidden: () -> Unit, grow: Boolean, onGrown: () -> Unit, boo: Boolean, onBooed: () -> Unit, onPlace: (LayoutCoordinates) -> Unit,
    clock: () -> Float, onPumpkin: () -> Unit, onTimer: () -> Unit, onTitle: () -> Unit,
) {
    val app = PumpkyApp.instance
    val game = app.game
    val look = if (Pranks.santa) "santa" else app.prefs.skin
    val skin = SKINS.skin(if (Pranks.hatless == p.id && look == "santa" && !p.popped) "jack" else look)
    val seed = p.id
    val pop = remember { Animatable(1f) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(grow) {
        if (grow) { pop.snapTo(0.35f); pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)); onGrown() }
    }
    // «Бу»: тыква подпрыгивает и ещё немного дрожит
    val fright = remember { Animatable(0f) }
    LaunchedEffect(boo) { if (boo) { delay(250); fright.snapTo(0f); fright.animateTo(1f, androidx.compose.animation.core.tween(1500, easing = androidx.compose.animation.core.LinearEasing)); fright.snapTo(0f); onBooed() } }
    LaunchedEffect(hidingNow, p.popped) {
        if (hidingNow && p.popped) { delay(1700); fade.animateTo(0f, androidx.compose.animation.core.tween(600)); onHidden() } else fade.snapTo(1f)
    }
    val border = when { dragged -> Color(0xFFFDE047); p.running -> Color(0xA6FF9F43); p.popped -> Color(0x3394A3B8); else -> Color(0x42FFB142) }
    val quiet = remember { MutableInteractionSource() }

    Column(
        modifier.alpha(if (dimmed) 0.32f else 1f).graphicsLayer { alpha = fade.value }
            .clip(CardShape).background(if (p.popped) Color(0x8C0D111C) else if (p.running) Color(0xCC181C2C) else Color(0xA6101626))
            .border(if (p.running || dragged) 1.5.dp else 1.dp, border, CardShape).padding(7.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val ms = p.ms(if (p.running) game.now else 0L)
        val dust by androidx.compose.animation.core.animateFloatAsState(if (Pranks.dusty == p.id) 1f else com.vladislavvest.pumpky.data.Chores.dust(p, System.currentTimeMillis()), androidx.compose.animation.core.tween(900), label = "dust")
        Box(Modifier.fillMaxWidth()) {
        PumpkinPicture(
            p, skin, web = { dust }, grow = if (p.popped) 0f else (ms.toFloat() / GameLogic.CANDLE_MS).coerceIn(0f, 1f), candle = !p.popped && ms >= GameLogic.CANDLE_MS,
            modifier = Modifier.fillMaxWidth().height(74.dp).onGloballyPositioned(onPlace)
                .graphicsLayer {
                    val b = fright.value
                    val jump = if (b in 0.001f..0.36f) sin(b / 0.36f * PI.toFloat()) else 0f
                    val shiver = if (b > 0.36f) sin(b * 150f) * (1f - b) else 0f
                    // перед прыжком вытянулась, приземлилась и сплющилась
                    val squash = if (b in 0.36f..0.5f) sin((b - 0.36f) / 0.14f * PI.toFloat()) * 0.14f else -0.12f * jump
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, if (b > 0f) 0.95f else 0.5f)
                    translationY = -30.dp.toPx() * jump; translationX = 5.dp.toPx() * shiver
                    scaleX = pop.value * (1f + squash); scaleY = pop.value * (1f - squash)
                }
                .clickable(quiet, null, onClick = onPumpkin)
                .semantics { contentDescription = if (p.popped) tr("Посадить заново: ", "Replant: ") + title else tr("Лопнуть: ", "Pop: ") + title },
            angle = { val per = 3f + (seed % 5) * 0.35f; 2.5f * sin(2 * PI.toFloat() * (clock() / per + (seed % 7) * 0.13f)) },
            glow = { if (p.running) 0.55f + 0.45f * sin(clock() * 2.6f) else 0f }, clock = clock,
        )
        PlanMark(p, Modifier.align(Alignment.TopStart))
        }
        val pill = RoundedCornerShape(10.dp)
        Box(
            Modifier.fillMaxWidth().clip(pill).background(if (p.popped) Color(0x2E10B981) else if (p.running) Color(0x33FF9F43) else Color(0x8F0A0E18))
                .border(1.dp, if (p.running) Color(0xA6FFB142) else if (p.popped) Color.Transparent else Color(0x29FFFFFF), pill)
                .clickable(enabled = !p.popped, onClick = onTimer).heightIn(min = 36.dp).padding(horizontal = 4.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                (if (p.popped) "✓ " else if (p.running) "❚❚ " else "▶ ") + GameLogic.short(ms), style = Digits, maxLines = 1,
                color = if (p.popped) Color(0xFF6EE7B7) else if (p.running) Pal.Amber else Pal.Text,
            )
        }
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0x610A0E18)).clickable(onClick = onTitle)
                .heightIn(min = 38.dp).padding(horizontal = 3.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                title, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 14.sp, fontStyle = if (placeholder) FontStyle.Italic else FontStyle.Normal),
                color = if (placeholder) Color(0x99E2E8F0) else Pal.Text,
            )
        }
    }
}

fun clockTime(wall: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(wall))
