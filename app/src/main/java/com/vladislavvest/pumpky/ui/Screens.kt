package com.vladislavvest.pumpky.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislavvest.pumpky.BuildConfig
import com.vladislavvest.pumpky.L
import com.vladislavvest.pumpky.Own
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.achievementText
import com.vladislavvest.pumpky.owlHint
import com.vladislavvest.pumpky.data.Feats
import com.vladislavvest.pumpky.data.GameLogic
import com.vladislavvest.pumpky.data.HUT_SCENE
import com.vladislavvest.pumpky.data.MILL_SCENE
import com.vladislavvest.pumpky.data.RAVENS_SCENE
import com.vladislavvest.pumpky.data.SCENES
import com.vladislavvest.pumpky.data.STAIRS_SCENE
import com.vladislavvest.pumpky.data.OWN_SCENE
import com.vladislavvest.pumpky.data.Pumpkin
import com.vladislavvest.pumpky.data.SKINS
import com.vladislavvest.pumpky.data.skin
import com.vladislavvest.pumpky.data.TRACKS
import com.vladislavvest.pumpky.notify.Notifier
import com.vladislavvest.pumpky.tr
import com.vladislavvest.pumpky.update.Updater
import java.time.LocalDate
import java.time.format.TextStyle

@Composable
fun AppRoot(start: String = "main") {
    val app = PumpkyApp.instance
    var screen by rememberSaveable { mutableStateOf(start) }
    BackHandler(screen != "main") { screen = "main" }
    if (!app.prefs.welcomed) {
        WelcomeScreen(tr("Посадить первую тыкву", "Plant the first pumpkin")) { app.prefs.welcomed = true }
        return
    }
    when (screen) {
        "menu" -> SettingsScreen({ screen = "main" }, { screen = "stats" })
        "pranks" -> SettingsScreen({ screen = "main" }, { screen = "stats" }, "pranks")
        "stats" -> StatsScreen { screen = "main" }
        else -> key(app.game.world.current) { if (app.game.state.pumpkins.isEmpty() && Pranks.test == null) StartScreen({ screen = "menu" }, { screen = "stats" })
        else GardenScreen({ screen = "menu" }, { screen = "stats" }, openPranks = { Pranks.test = null; screen = "pranks" }) }
    }
}

// ---------- Старт ----------

@Composable
fun StartScreen(openMenu: () -> Unit, openStats: () -> Unit) {
    val app = PumpkyApp.instance
    var count by rememberSaveable { mutableIntStateOf(6) }
    var sure by remember { mutableStateOf(false) }
    var gladesOpen by remember { mutableStateOf(false) }
    if (gladesOpen) GladesDialog { gladesOpen = false }
    val several = app.game.world.glades.size > 1
    ForestScene(dim = 0f) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Snug { GladeTabs { gladesOpen = true } }
            Spacer(Modifier.height(186.dp))
            PumpkinPicture(remember { Pumpkin(1) }, SKINS.skin(app.prefs.skin), 0f, false, Modifier.size(104.dp))
            Text(if (several) app.game.gladeName(app.game.state) else "Pumpky", style = MaterialTheme.typography.displaySmall.copy(fontSize = if (several) 26.sp else 32.sp), textAlign = TextAlign.Center, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Spacer(Modifier.height(16.dp))
            Panel(Modifier.widthIn(max = 460.dp).fillMaxWidth()) {
                Text(
                    tr("Сколько дел на сейчас? Каждая тыква это одно дело: сделал, лопнул.", "How many tasks for now? Each pumpkin is one task: done, popped."),
                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
                if (!several) Text(
                    tr("У каждой поляны свой стиль. Нажми «＋\u00a0Поляна» сверху и создай свою.", "Every garden has its own style. Tap “＋\u00a0Garden” at the top and create yours."),
                    style = MaterialTheme.typography.bodySmall, color = Pal.Gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundButton("−", enabled = count > 1) { count-- }
                    Text("$count", Modifier.weight(1f), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
                    RoundButton("+", enabled = count < GameLogic.MAX) { count++ }
                }
                Slider(count.toFloat(), { count = Math.round(it) }, valueRange = 1f..GameLogic.MAX.toFloat(), colors = forestSlider())
                PrimaryButton(tr("Посадить тыквы", "Plant pumpkins"), Modifier.fillMaxWidth()) { app.sfx.grow(); app.game.start(count) }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostButton(tr("📊 Статистика", "📊 Stats"), Modifier.weight(1f), onClick = openStats)
                    GhostButton(tr("⚙️ Меню", "⚙️ Menu"), Modifier.weight(1f), onClick = openMenu)
                }
                Spacer(Modifier.height(10.dp))
                val exit = rememberExit { sure = true }
                GhostButton(if (sure) tr("🚪 Нажми ещё раз, чтобы выйти", "🚪 Tap again to exit") else tr("🚪 Выход", "🚪 Exit"), Modifier.fillMaxWidth(), color = if (sure) Pal.Gold else Pal.Soft, onClick = exit)
                LaunchedEffect(sure) { if (sure) { kotlinx.coroutines.delay(EXIT_MS); sure = false } }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

// ---------- Общий вид страниц ----------

@Composable
private fun Page(title: String, onBack: () -> Unit, weather: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    ForestScene(dim = 0.45f, front = weather) {
        Column(Modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton("‹", onClick = onBack)
                Text(title, Modifier.padding(start = 14.dp), style = MaterialTheme.typography.headlineSmall)
            }
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).navigationBarsPadding().padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp), content = content,
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) = Panel(Modifier.fillMaxWidth()) {
    Text(title, style = MaterialTheme.typography.titleLarge.copy(color = Pal.Gold, fontSize = 16.sp))
    Spacer(Modifier.height(8.dp))
    content()
}

// ---------- Настройки ----------

/** Какая поляна открыта на проверке приколов. */
private var lastPlace = ""

/** Меню: короткий список разделов, внутри каждого только своё. [part] — открытый раздел. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, openStats: () -> Unit, startPart: String = "") {
    val app = PumpkyApp.instance
    val p = app.prefs
    val own = app.own
    val game = app.game
    val ctx = LocalContext.current
    var part by rememberSaveable { mutableStateOf(startPart) }
    var askNew by remember { mutableStateOf(false) }
    var askReset by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf(false) }
    var rights by remember { mutableStateOf(false) }
    var glades by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf<String?>(null) }
    fun sound() = game.changed()
    val startGlade = remember { game.world.current }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) own.setBackground(uri, { failed = tr("Эту картинку открыть не вышло. Попробуй другую.", "Couldn't open this picture. Try another one.") })
    }
    val pickTrack = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) own.setTrack(uri) { failed = tr("Этот файл не играет. Попробуй mp3, m4a, ogg или flac.", "This file won't play. Try mp3, m4a, ogg or flac.") }
    }
    fun chooseImage() = pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    fun chooseTrack() { runCatching { pickTrack.launch(arrayOf("audio/*", "application/ogg")) }.onFailure { failed = tr("На телефоне нет программы для выбора файлов.", "There's no file picker on this phone.") } }

    BackHandler(part != "") { part = "" }
    val back = { part = "" }
    val knocks = remember { Taps(7, 3f) }
    var secret by remember { mutableStateOf(false) }
    if (secret) PasswordDialog({ secret = false }) { p.pranksOpen = true; secret = false }
    var hello by remember { mutableStateOf(false) }
    var battery by remember { mutableStateOf(false) }
    if (hello) { WelcomeScreen(tr("Понятно", "Got it")) { hello = false }; return }
    if (battery) BatteryDialog { battery = false }
    key(part) { when (part) {
        "pranks" -> Page(tr("Проверка приколов", "Easter egg check"), back) {
            var place by rememberSaveable { mutableStateOf(lastPlace) }
            Section(tr("Где смотреть", "Where")) {
                Text(tr("Выбери место, потом прикол: он сразу начнётся.", "Pick a place, then a prank: it starts right away."), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("" to tr("🎃 Везде", "🎃 Everywhere"), com.vladislavvest.pumpky.data.FOREST_SCENE to tr("Лес", "Forest"), HUT_SCENE to tr("Избушка", "Hut"), STAIRS_SCENE to tr("Лестница", "Stairs"), RAVENS_SCENE to tr("Вороны", "Ravens"), MILL_SCENE to tr("Мельница", "Mill"))
                        .forEach { (id, name) -> Chip(name, place == id) { place = id; lastPlace = id } }
                }
            }
            Section(tr("Приколы", "Pranks")) {
                val list = remember(place) {
                    if (place == "") Pranks.everywhere() else own.living(place)?.shows.orEmpty().mapIndexed { i, trick -> Pranks.Test(place, trick.name, true) { living, t, stage -> living?.shows?.getOrNull(i)?.run?.invoke(t, stage) } }
                }
                list.forEach { LinkRow(it.name) { Pranks.test = it; onBack() } }
            }
            GhostButton(tr("Спрятать снова", "Hide again"), Modifier.fillMaxWidth()) { app.sfx.click(); p.pranksOpen = false; part = "" }
        }
        "pumpkins" -> Page(tr("Тыквы", "Pumpkins"), back) {
            Section(tr("Вид", "Look")) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SKINS.chunked(3).forEach { row -> Snug { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { sk ->
                    val on = p.skin == sk.id
                    val shape = RoundedCornerShape(14.dp)
                    Column(
                        Modifier.weight(1f).clip(shape).background(if (on) Color(0x40FF9F43) else Color(0x660F172A)).border(1.dp, if (on) Pal.Amber else Color(0x3394A3B8), shape)
                            .clickable { app.sfx.pop(false); p.skin = sk.id }.padding(vertical = 8.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PumpkinPicture(remember { Pumpkin(1) }, sk, 0f, false, Modifier.size(58.dp))
                        Text(if (L.en) sk.en else sk.ru, style = MaterialTheme.typography.labelSmall, color = if (on) Pal.Gold else Pal.Soft, textAlign = TextAlign.Center, maxLines = 1)
                    }
                } } } }
            }
            }
            Section(tr("Лопанье", "Popping")) {
            SliderRow(tr("Сила лопанья", "Pop power"), p.popPower, 1..10, { "${it}x" }) { p.popPower = it }
            ToggleRow(tr("Прятать лопнутые", "Hide popped"), p.hidePopped) { p.hidePopped = it }
            ToggleRow(tr("Золотые тыквы", "Golden pumpkins"), p.golden, tr("Выпадают редко, одна из 50", "Rare, one in 50")) { p.golden = it }
            ToggleRow(tr("Комбо", "Combo"), p.combo, tr("Когда лопаешь быстро, брызг больше", "Pop fast for bigger splashes")) { p.combo = it }
            ToggleRow(tr("Вибрация", "Vibration"), p.vibro) { p.vibro = it }
            }
        }

        "sound" -> Page(tr("Звук и музыка", "Sound and music"), back) {
            Section(tr("Громкость", "Volume")) {
                ToggleRow(tr("Весь звук", "All sound"), p.musicOn || p.sfxOn) { p.sound(it, it); if (it) app.music.userTurnedOn(); sound() }
                SliderRow(tr("Общая громкость", "Master volume"), p.volume, 0..100, onDone = ::sound) { p.volume = it; app.music.applyVolume() }
                ToggleRow(tr("Звуки леса и кнопок", "Forest and button sounds"), p.sfxOn) { p.sound(p.musicOn, it); sound() }
                if (p.sfxOn) SoundSliders()
                ToggleRow(tr("Сигналы даже без звука", "Signals even when muted"), p.signalsIgnoreMute, tr("Сова, таймер и помидоро", "Owl, timer and pomodoro")) { p.signalsIgnoreMute = it }
            }
            Section(tr("Музыка", "Music")) {
                ToggleRow(tr("Музыка", "Music"), p.musicOn) { p.sound(it, p.sfxOn); if (it) app.music.userTurnedOn(); sound() }
                if (p.musicOn) {
                    SliderRow(tr("Громкость музыки", "Music volume"), p.musicVolume, 0..100, onDone = ::sound) { p.musicVolume = it; app.music.applyVolume() }
                    TRACKS.forEach { t ->
                        Chip(t.title, app.music.playing == t.id, Modifier.fillMaxWidth()) { p.track = t.id; sound() }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (own.hasTrack) {
                        Chip("🎵 " + p.ownTrackName.ifBlank { tr("Свой трек", "My track") }, p.track == Own.TRACK, Modifier.fillMaxWidth()) { p.track = Own.TRACK; sound() }
                        Spacer(Modifier.height(8.dp))
                    }
                    GhostButton(
                        if (own.busy) tr("Открываю…", "Opening…") else if (own.hasTrack) tr("Выбрать другой трек", "Choose another track") else tr("🎵 Поставить свой трек", "🎵 Use my own track"),
                        Modifier.fillMaxWidth(), color = Pal.Gold,
                    ) { if (!own.busy) chooseTrack() }
                    Spacer(Modifier.height(6.dp))
                    ToggleRow(tr("Музыка с погашенным экраном", "Music with the screen off"), p.musicInBackground, tr("Играет, пока тыква в работе", "Plays while a pumpkin is at work")) { p.musicInBackground = it; sound() }
                }
            }
        }

        "forest" -> Page(tr("Лес и погода", "Forest and weather"), back, weather = true) {
            Section(tr("Погода", "Weather")) {
                StepRow(tr("❄️ Снег", "❄️ Snow"), p.snow, 0..10) { p.snow = it }
                StepRow(tr("🍂 Листики", "🍂 Leaves"), p.leaves, 0..8) { p.leaves = it }
                StepRow(tr("🌸 Лепестки", "🌸 Petals"), p.petals, 0..8) { p.petals = it }
                StepRow(tr("✨ Искры", "✨ Sparks"), p.sparks, 0..10) { p.sparks = it }
                SliderRow(tr("💧 Сила дождя", "💧 Rain strength"), p.rain, 0..100, { if (it == 0) tr("выкл", "off") else "$it%" }) { p.rain = it }
                SliderRow(tr("🌦 Громкость дождя", "🌦 Rain volume"), p.rainVolume, 0..100, { if (it == 0) tr("тихо", "silent") else "$it%" }) { p.rainVolume = it }
                SliderRow(tr("⛈ Гром", "⛈ Thunder"), p.thunderVolume, 0..100, { if (it == 0) tr("тихо", "silent") else "$it%" }, onDone = { app.sfx.thunder(0.5f) }) { p.thunderVolume = it }
                if (!p.sfxOn) Text(tr("Сейчас звуки леса выключены, включить их можно в разделе «Звук и музыка».", "Forest sounds are off now, turn them on in “Sound and music”."), style = MaterialTheme.typography.bodySmall)
            }
            // на своей картинке тумана нет
            game.world.glades.filter { it.look != OWN_SCENE }.takeIf { it.isNotEmpty() }?.let { glades ->
                Section(tr("Туман", "Fog")) {
                    Text(tr("Раз в несколько минут наплывает и тает. На каждой поляне свой.", "Rolls in every few minutes and melts away. Each garden has its own."), style = MaterialTheme.typography.bodySmall)
                    glades.forEach { g -> ToggleRow(game.gladeName(g), g.fog, sceneName(g.look)) { on -> game.setFog(g.id, on) } }
                }
            }
            Section(if (game.world.glades.size > 1) tr("Фон поляны «", "Background of “") + game.gladeName(game.state) + tr("»", "”") else tr("Фон", "Background")) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val look = if (own.background != null) OWN_SCENE else game.state.look
                    SCENES.forEach { id -> Chip(sceneName(id), look == id) { own.show(id) } }
                    if (own.hasBackground) Chip(tr("Свой", "My own"), look == OWN_SCENE) { own.show(OWN_SCENE) }
                }
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    if (own.busy) tr("Открываю…", "Opening…") else if (own.hasBackground) tr("Выбрать другую картинку", "Choose another picture") else tr("🖼️ Поставить свой фон", "🖼️ Use my own background"),
                    Modifier.fillMaxWidth(), color = Pal.Gold,
                ) { if (!own.busy) chooseImage() }
            }
            Section(tr("Жители", "Residents")) {
                ToggleRow(tr("🌙 Луна как в небе", "🌙 Moon like in the sky"), p.moonPhase, tr("В лесу и у избушки. Сегодня: ", "In the forest and by the hut. Today: ") + remember { com.vladislavvest.pumpky.data.Moon.now() }.brief) { p.moonPhase = it }
                StepRow(tr("Светлячки", "Fireflies"), p.fireflies, 0..10) { p.fireflies = it }
                ToggleRow(tr("Котик", "Cat"), p.cat, tr("Гуляет по поляне. Его можно гладить", "Walks around the garden. You can pet it")) { p.cat = it }
            }
        }

        "pomodoro" -> Page(tr("Помидоро", "Pomodoro"), back) {
            Panel(Modifier.fillMaxWidth()) {
            ToggleRow(tr("Перерывы сами", "Automatic breaks"), p.pomodoro, tr("Поработал, тыквы встали на паузу, отдохнул", "Work, pumpkins pause, take a rest")) { p.pomodoro = it; game.rulesChanged() }
            if (p.pomodoro) {
                StepRow(tr("Работа", "Work"), p.pomoWork, 5..90, 5, { "$it " + tr("мин", "min") }) { p.pomoWork = it; game.rulesChanged() }
                StepRow(tr("Перерыв", "Break"), p.pomoBreak, 1..30, 1, { "$it " + tr("мин", "min") }) { p.pomoBreak = it; game.rulesChanged() }
            }
            }
        }

        "backup" -> Page(tr("Сохранение", "Save file"), back) { BackupPanel() }

        "about" -> Page(tr("О приложении", "About"), back) {
            Panel(Modifier.fillMaxWidth()) {
                LinkRow(tr("🎃 Знакомство с Pumpky", "🎃 Meet Pumpky"), tr("Что это и зачем", "What it is and why")) { app.sfx.open(); hello = true }
                LinkRow(tr("❓ Как всё устроено", "❓ How it works")) { about = true }
                LinkRow(tr("🖥 Pumpky для компьютера", "🖥 Pumpky for desktop"), tr("Тот же лес для Windows", "The same forest for Windows")) { PumpkyApp.open(ctx, PumpkyApp.DESKTOP_URL) }
                if (Xiaomi.here) LinkRow(tr("🔋 Чтобы таймер не молчал", "🔋 So the timer never goes silent"), tr("Настройки для Xiaomi, Redmi и POCO", "Settings for Xiaomi, Redmi and POCO")) { battery = true }
                LinkRow(tr("🔒 Политика конфиденциальности", "🔒 Privacy policy"), tr("Коротко: мы ничего о тебе не собираем", "In short: we collect nothing about you")) { PumpkyApp.open(ctx, PumpkyApp.PRIVACY_URL) }
                LinkRow(tr("©️ Права и лицензии", "©️ Rights and licenses"), tr("Что можно, что нельзя и чьи шрифты", "What is allowed and whose fonts these are")) { rights = true }
                LinkRow(tr("🔄 Настройки по умолчанию", "🔄 Default settings"), color = Pal.Muted) { askReset = true }
            }
        }

        else -> Page(tr("Меню", "Menu"), onBack) {
            if (game.state.pumpkins.isNotEmpty()) GhostButton(tr("🌱 Новая сессия", "🌱 New session"), Modifier.fillMaxWidth(), color = Pal.Gold) { askNew = true }
            Section(tr("Настройки", "Settings")) {
            if (!Notifier.allowed(ctx)) LinkRow(tr("🔔 Уведомления выключены", "🔔 Notifications are off"), tr("Без них не услышишь таймер с погашенным экраном. Нажми, чтобы включить", "Without them you won't hear the timer with the screen off. Tap to enable"), Pal.Orange) {
                Notifier.openSettings(ctx)
            }
                LinkRow(tr("🏞️ Поляны", "🏞️ Gardens"), tr("Сегодня, месяц, учёба: до 5 штук", "Today, month, study: up to 5")) { glades = true }
                LinkRow(tr("🎃 Тыквы", "🎃 Pumpkins"), tr("Скины, золотые, комбо, вибрация", "Skins, golden, combo, vibration")) { app.sfx.open(); part = "pumpkins" }
                LinkRow(tr("🌧 Лес и погода", "🌧 Forest and weather"), tr("Сцены, снег, дождь, листики, котик", "Scenes, snow, rain, leaves, cat")) { app.sfx.open(); part = "forest" }
                LinkRow(tr("🔊 Звук и музыка", "🔊 Sound and music"), tr("Громкость, свой трек", "Volume, own track")) { app.sfx.open(); part = "sound" }
                LinkRow(tr("🍅 Помидоро", "🍅 Pomodoro"), tr("Перерывы сами", "Automatic breaks")) { app.sfx.open(); part = "pomodoro" }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ru" to "Русский", "en" to "English").forEach { (code, name) ->
                        Chip(name, L.code == code, Modifier.weight(1f)) { p.lang = code; L.apply(code); Notifier.createChannels(app); game.changed() }
                    }
                }
            }
            Panel(Modifier.fillMaxWidth()) {
                if (BuildConfig.SELF_UPDATE) UpdateRow()
                if (p.pranksOpen) LinkRow(tr("🧪 Проверка приколов", "🧪 Easter egg check"), tr("Любой прикол сразу", "Any prank right away")) { app.sfx.open(); part = "pranks" }
                LinkRow(tr("📊 Статистика и достижения", "📊 Stats and achievements"), onClick = openStats)
                LinkRow(tr("💾 Сохранение в файл", "💾 Save to a file"), tr("Чтобы всё не пропало с телефоном", "So nothing is lost with the phone")) { app.sfx.open(); part = "backup" }
                LinkRow(tr("💬 Написать отзыв", "💬 Send feedback"), tr("Чат в Telegram", "Telegram chat")) { PumpkyApp.open(ctx, PumpkyApp.FEEDBACK_URL) }
                LinkRow(tr("🌙 О приложении", "🌙 About"), tr("Как всё устроено, политика, сброс настроек", "How it works, privacy, reset settings")) { app.sfx.open(); part = "about" }
            }
            PrimaryButton(tr("🧡 Поддержать автора", "🧡 Support the author"), Modifier.fillMaxWidth()) { PumpkyApp.open(ctx, PumpkyApp.SUPPORT_URL) }
            Text("Pumpky ${BuildConfig.VERSION_NAME} · Vestimo Studio", Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, null) { if (!p.pranksOpen && knocks.hit(android.os.SystemClock.uptimeMillis() / 1000f)) secret = true }, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            Text(
                tr("© 2026 Vestimo Studio. Все права защищены. Копировать, изменять и продавать без разрешения автора нельзя.", "© 2026 Vestimo Studio. All rights reserved. No copying, modifying or selling without the author's permission."),
                Modifier.fillMaxWidth().clickable { app.sfx.click(); rights = true }.padding(vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = Pal.Muted, textAlign = TextAlign.Center,
            )
        }
    } }

    failed?.let { text -> ForestDialog({ failed = null }) { DialogTitle(tr("Не получилось", "Didn't work")); DialogText(text); PrimaryButton(tr("Понятно", "Got it"), Modifier.fillMaxWidth()) { failed = null } } }
    if (glades) GladesDialog { if (game.world.current != startGlade) onBack(); glades = false }
    if (askNew) Confirm(
        tr("Новая сессия?", "New session?"), tr("Тыквы с этой поляны исчезнут. Статистика останется.", "Pumpkins from this garden will be gone. Stats stay."),
        tr("Начать", "Start"), { askNew = false },
    ) { askNew = false; game.clearSession(); onBack() }
    if (askReset) Confirm(
        tr("Вернуть настройки?", "Reset settings?"), tr("Звук, лес и скин станут как в начале. Тыквы и статистика останутся.", "Sound, forest and skin go back to defaults. Pumpkins and stats stay."),
        tr("Вернуть", "Reset"), { askReset = false },
    ) { askReset = false; p.reset(); own.show(""); L.apply(p.lang); game.rulesChanged() }
    if (about) AboutDialog { about = false }
    if (rights) RightsDialog { rights = false }
}

/** Права на Pumpky и лицензии чужих частей. Тексты лежат в res/raw. */
@Composable
private fun RightsDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var full by remember { mutableStateOf<Int?>(null) }
    ForestDialog(onClose) {
        DialogTitle(tr("Права и лицензии", "Rights and licenses"))
        full.let { id ->
            if (id == null) {
                DialogText(tr(
                    "© 2026 Vestimo Studio. Все права защищены.\n\nPumpky можно бесплатно скачивать и использовать. Копировать, изменять, продавать и распространять программу или её части без письменного разрешения автора нельзя.\n\nЧужие части остаются под своими лицензиями: шрифты Comfortaa и Unbounded (SIL OFL 1.1), библиотеки Android и Kotlin (Apache 2.0). Музыка: Alexandr Zhelanov, cynicmusic, Augmentality, HitCtrl, Scott Buckley (подробности ниже). Звук заставки: «Autumn, fall background», Pixabay Content License. Гром и карканье: xUMR, WuxiaScrub, Jofae (CC0). Смех: AuraVoice (CC0). Волки, лягушка и дождь: National Park Service, США (общественное достояние).",
                    "© 2026 Vestimo Studio. All rights reserved.\n\nPumpky is free to download and use. Copying, modifying, selling or distributing the app or its parts without the author's written permission is not allowed.\n\nThird-party parts keep their own licenses: Comfortaa and Unbounded fonts (SIL OFL 1.1), Android and Kotlin libraries (Apache 2.0). Music: Alexandr Zhelanov, cynicmusic, Augmentality, HitCtrl, Scott Buckley (details below). Intro sound: “Autumn, fall background”, Pixabay Content License. Thunder and caws: xUMR, WuxiaScrub, Jofae (CC0). Laughter: AuraVoice (CC0). Wolves, frog and rain: U.S. National Park Service (public domain).",
                ))
                GhostButton(tr("Музыка: авторы и лицензии", "Music: authors and licenses"), Modifier.fillMaxWidth()) { full = R.raw.license_music }
                GhostButton(tr("Лицензия шрифтов", "Font license"), Modifier.fillMaxWidth()) { full = R.raw.license_ofl }
                GhostButton(tr("Лицензия библиотек", "Library license"), Modifier.fillMaxWidth()) { full = R.raw.license_apache }
            } else Text(remember(id) { ctx.resources.openRawResource(id).bufferedReader().use { it.readText() } }, style = MaterialTheme.typography.bodySmall)
        }
        PrimaryButton(if (full == null) tr("Понятно", "Got it") else tr("Назад", "Back"), Modifier.fillMaxWidth()) { if (full == null) onClose() else full = null }
    }
}

internal fun sceneName(id: String): String = when (id) {
    HUT_SCENE -> tr("Избушка", "Hut")
    STAIRS_SCENE -> tr("Лестница", "Stairs")
    RAVENS_SCENE -> tr("Вороны", "Ravens")
    MILL_SCENE -> tr("Мельница", "Mill")
    else -> tr("Лес", "Forest")
}

@Composable
private fun UpdateRow() {
    val u = PumpkyApp.instance.updater
    val st by u.state.collectAsState()
    val note = when (val s = st) {
        Updater.State.Checking -> tr("Проверяю…", "Checking…")
        Updater.State.UpToDate -> tr("У тебя последняя версия", "You have the latest version")
        is Updater.State.Preparing -> tr("${s.version} скоро будет, загляни через пару минут", "${s.version} is coming, check in a few minutes")
        is Updater.State.Available -> tr("Вышла ${s.version}. Нажми, чтобы обновить", "${s.version} is out. Tap to update")
        is Updater.State.Downloading -> tr("Скачиваю ${s.percent}%", "Downloading ${s.percent}%")
        is Updater.State.Downloaded -> tr("Скачано. Нажми, чтобы установить", "Downloaded. Tap to install")
        is Updater.State.Error -> s.message
        else -> tr("Приходят сами, но можно проверить", "Arrive on their own, but you can check")
    }
    LinkRow(tr("🔄 Обновления", "🔄 Updates"), note) {
        when (val s = st) {
            is Updater.State.Available -> { u.fromPrompt = true; u.download(s) }
            is Updater.State.Downloaded -> u.install(s.file)
            is Updater.State.Downloading, Updater.State.Checking -> {}
            else -> { PumpkyApp.instance.prefs.updateRemindAt = 0; u.check() }
        }
    }
}

@Composable
private fun Confirm(title: String, text: String, yes: String, onNo: () -> Unit, onYes: () -> Unit) = ForestDialog(onNo) {
    DialogTitle(title); DialogText(text)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GhostButton(tr("Отмена", "Cancel"), Modifier.weight(1f), onClick = onNo)
        PrimaryButton(yes, Modifier.weight(1f), onClick = onYes)
    }
}

@Composable
private fun AboutDialog(onClose: () -> Unit) = ForestDialog(onClose) {
    DialogTitle(tr("Как всё устроено", "How it works"))
    listOf(
        tr("Тыква = дело", "Pumpkin = task") to tr("Нажми на надпись под тыквой и впиши задачу. Сделал, нажми на тыкву, и она лопнет.", "Tap the label under a pumpkin and type the task. Done? Tap the pumpkin and it pops."),
        tr("Время", "Time") to tr("Кнопка ▶ считает, сколько ушло на дело. Идёт и с погашенным экраном. Поработал 25 минут, внутри тыквы загорится свечка.", "The ▶ button counts time spent. It runs with the screen off too. After 25 minutes a candle lights up inside."),
        tr("Случайно лопнул", "Popped by accident") to tr("Сразу нажми «Вернуть» внизу. Позже можно посадить заново: нажми на лопнутую два раза, время обнулится.", "Tap «Undo» at the bottom right away. Later you can replant: tap a popped one twice, time resets."),
        tr("Поляны", "Gardens") to tr("Можно завести до 5: на сегодня, на месяц, для учёбы. Нажми на 🎃 вверху слева. Таймеры идут на всех сразу, в статистике одновременное время считается один раз.", "You can have up to 5: for today, a month, study. Tap 🎃 at the top left. Timers run in all of them, and stats count overlapping time once."),
        tr("Порядок", "Order") to tr("Зажми карточку и перетащи. В углу появится корзина: донеси до неё, и тыква удалится.", "Hold a card and drag it. A bin appears in the corner: drop the card there to delete it."),
        tr("🎯 Фокус и 🌲 лес", "🎯 Focus and 🌲 forest") to tr("Фокус притушит всё, кроме тыквы в работе. 🌲 спрячет карточки, останется только лес.", "Focus dims everything but the working pumpkin. 🌲 hides the cards and leaves just the forest."),
        tr("Лес живой", "The forest is alive") to tr("Нажми на луну, и ударит молния. Светлячков можно трогать, котика гладить. А ещё где-то тут пасхалка 👻", "Tap the moon for lightning. You can touch fireflies and pet the cat. And there's an easter egg somewhere 👻"),
    ).forEach { (a, b) ->
        Column(Modifier.fillMaxWidth()) {
            Text(a, style = MaterialTheme.typography.titleSmall, color = Pal.Gold)
            Text(b, style = MaterialTheme.typography.bodyMedium)
        }
    }
    PrimaryButton(tr("Понятно", "Got it"), Modifier.fillMaxWidth(), onClick = onClose)
}

// ---------- Статистика ----------

@Composable
fun StatsScreen(onBack: () -> Unit) {
    val app = PumpkyApp.instance
    val game = app.game
    val s = game.state
    val st = s.stats
    val today = game.today()
    var askClear by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    fun min(ms: Long) = "${ms / 60_000} " + tr("мин", "min")

    Page(tr("Статистика", "Stats"), onBack) {
        val day = st.days[today]
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(tr("Сегодня", "Today"), "${day?.popped ?: 0} 🎃", min(day?.ms ?: 0), Modifier.weight(1f))
            Tile(tr("Серия", "Streak"), "${st.streak(today)} 📅", tr("дней подряд", "days in a row"), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(tr("Всего", "Total"), "${st.allPopped} 🎃", min(st.allMs), Modifier.weight(1f))
            Tile(tr("Золотых", "Golden"), "${st.golden} ✨", tr("одна из 50", "one in 50"), Modifier.weight(1f))
        }
        Section(tr("Последние 7 дней, минуты", "Last 7 days, minutes")) { WeekChart((6 downTo 0).map { today - it to ((st.days[today - it]?.ms ?: 0) / 60_000).toInt() }) }
        val track = st.trackMs.filterKeys { k -> k == Own.TRACK || TRACKS.any { it.id == k } }.maxByOrNull { it.value }?.key
            ?.let { id -> TRACKS.firstOrNull { it.id == id }?.title ?: app.prefs.ownTrackName.ifBlank { tr("Свой трек", "My track") } }
        val skin = st.skinPops.filterValues { it > 0 }.maxByOrNull { it.value }?.key?.let { id -> SKINS.firstOrNull { it.id == id } }
        if (track != null || skin != null) Panel(Modifier.fillMaxWidth()) {
            track?.let { Fact(tr("Любимый трек", "Favourite track"), it) }
            skin?.let { Fact(tr("Любимый скин", "Favourite skin"), if (L.en) it.en else it.ru) }
        }
        game.world.paper?.let { paper -> GhostButton(tr("Последняя «Лесная газета»", "The latest Forest Times"), Modifier.fillMaxWidth(), color = Pal.Gold) { game.paperRead(); reading = true } }
        val have = Feats.ALL.count { it in st.achieved }
        Section(tr("Достижения", "Achievements") + "  $have/${Feats.ALL.size}") {
            if (game.goldCat) ToggleRow(tr("🐈 Золотой кот", "🐈 Golden cat"), app.prefs.goldCat, tr("Награда за все достижения", "The reward for every achievement")) { app.prefs.goldCat = it }
            else Text(
                tr("🐈 Открой все, и по лесу пойдёт золотой кот. Осталось: ", "🐈 Unlock them all and a golden cat will walk the forest. Left: ") + Feats.left(st) + tr(". Праздники, полнолуние, пятница 13-е и шутка №667 не обязательны.", ". Holidays, the full moon, Friday the 13th and joke 667 are optional."),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Feat(tr("Дела", "Tasks"), Feats.WORK)
        Feat(tr("Лес", "Forest"), Feats.FOREST)
        Feat(tr("Праздники", "Holidays"), Feats.HOLIDAYS)
        val hidden = Feats.SECRET.count { it !in st.achieved }
        Section(tr("Секреты", "Secrets") + "  ${Feats.SECRET.size - hidden}/${Feats.SECRET.size}") {
            Feats.SECRET.filter { it in st.achieved }.forEach { FeatRow(it) }
            if (hidden > 0) {
                FlowRow(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(hidden) {
                        Text(
                            "???", style = MaterialTheme.typography.titleSmall, color = Pal.Muted,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0x990F172A)).border(1.dp, Color(0x4094A3B8), RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
                // сова подсказывает один секрет в день
                Feats.SECRET.filter { it !in st.achieved }.let { it[(today % it.size).toInt()] }.let { key ->
                    Text(tr("Сова шепчет: ", "The owl whispers: ") + owlHint(key), Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.bodyMedium, color = Pal.Gold)
                }
                Text(tr("Трогай всё, что видишь в лесу, и заглядывай в необычное время.", "Touch everything you see in the forest, and drop by at odd hours."), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (st.days.isNotEmpty()) GhostButton(tr("🗑 Сбросить статистику", "🗑 Clear stats"), Modifier.fillMaxWidth(), color = Pal.Muted) { askClear = true }
    }
    if (reading) game.world.paper?.let { PaperView(it) { reading = false } }
    if (askClear) Confirm(
        tr("Сбросить статистику?", "Clear stats?"), tr("Минуты, серия и достижения обнулятся. Вернуть их будет нельзя.", "Minutes, streak and achievements will be erased. This can't be undone."),
        tr("Сбросить", "Clear"), { askClear = false },
    ) { askClear = false; game.clearStats() }
}

@Composable
private fun Feat(title: String, keys: List<String>) {
    val st = PumpkyApp.instance.game.world.stats
    Section("$title  ${keys.count { it in st.achieved }}/${keys.size}") { keys.sortedBy { it !in st.achieved }.forEach { FeatRow(it) } }
}

@Composable
private fun FeatRow(key: String) {
    val w = PumpkyApp.instance.game.world
    val on = key in w.stats.achieved
    val (a, b) = achievementText(key)
    Row(Modifier.padding(vertical = 6.dp).alpha(if (on) 1f else 0.6f), verticalAlignment = Alignment.CenterVertically) {
        Ico(if (on) "🏆" else "🔒", 30.dp); Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(a, style = MaterialTheme.typography.titleSmall, color = if (on) Pal.Gold else Pal.Text)
            Text(b, style = MaterialTheme.typography.bodySmall)
        }
        if (!on) Feats.progress(key, w)?.let { (n, of) -> Text("$n/$of", style = MaterialTheme.typography.labelMedium, color = Pal.Amber, modifier = Modifier.padding(start = 10.dp)) }
    }
}

@Composable
private fun Tile(name: String, value: String, note: String, modifier: Modifier) = Panel(modifier) {
    Text(name, style = MaterialTheme.typography.bodySmall)
    Text(value, style = MaterialTheme.typography.titleLarge.copy(color = Pal.Gold, fontSize = 22.sp), maxLines = 1)
    Text(note, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun WeekChart(days: List<Pair<Long, Int>>) {
    val max = days.maxOf { it.second }.coerceAtLeast(1)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        days.forEachIndexed { i, (day, v) -> Snug {
            val now = i == days.lastIndex
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$v", style = MaterialTheme.typography.labelSmall, color = if (v > 0) Pal.Gold else Pal.Muted, maxLines = 1)
                Canvas(Modifier.padding(vertical = 4.dp).fillMaxWidth().height(90.dp)) {
                    val r = CornerRadius(6.dp.toPx())
                    drawRoundRect(Color(0x22FFFFFF), cornerRadius = r)
                    if (v > 0) {
                        val h = (size.height * v / max).coerceAtLeast(6.dp.toPx())
                        drawRoundRect(Brush.verticalGradient(if (now) listOf(Color(0xFFFFD166), Color(0xFFFF7A18)) else listOf(Color(0xCCFFB142), Color(0x99D35400))), Offset(0f, size.height - h), Size(size.width, h), r)
                    }
                }
                Text(
                    LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(TextStyle.SHORT, L.locale).replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelSmall, color = if (now) Pal.Gold else Pal.Muted, maxLines = 1,
                )
            }
        } }
    }
}

