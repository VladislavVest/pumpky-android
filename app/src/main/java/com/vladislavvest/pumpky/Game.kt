package com.vladislavvest.pumpky

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vladislavvest.pumpky.data.Backup
import com.vladislavvest.pumpky.data.Chores
import com.vladislavvest.pumpky.data.Event
import com.vladislavvest.pumpky.data.Support
import com.vladislavvest.pumpky.data.Feats
import com.vladislavvest.pumpky.data.GameLogic
import com.vladislavvest.pumpky.data.GameState
import com.vladislavvest.pumpky.data.Jokes
import com.vladislavvest.pumpky.data.Paper
import com.vladislavvest.pumpky.data.Pumpkin
import com.vladislavvest.pumpky.data.SKINS
import com.vladislavvest.pumpky.data.OWN_SCENE
import com.vladislavvest.pumpky.data.Signal
import com.vladislavvest.pumpky.data.World
import com.vladislavvest.pumpky.data.skin
import com.vladislavvest.pumpky.data.GOLDEN_SPLAT
import com.vladislavvest.pumpky.notify.Notifier
import com.vladislavvest.pumpky.ui.CatGift
import com.vladislavvest.pumpky.ui.CatWish
import com.vladislavvest.pumpky.ui.Pranks
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.random.Random

/** Поляна: хранит состояние, сохраняет его, заводит сигналы. Всё вызывается из главного потока. */
class Game(private val app: PumpkyApp) {
    private val sp = app.getSharedPreferences("garden", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val prefs get() = app.prefs

    /** Все поляны. */
    var world by mutableStateOf(World()); private set
    private val view by derivedStateOf { world.view() }

    /** Открытая поляна вместе с общей статистикой и таймером. */
    var state: GameState
        get() = view
        private set(v) { world = world.put(v) }

    /** «Сейчас» для таймеров на экране. */
    var now by mutableLongStateOf(SystemClock.elapsedRealtime()); private set

    sealed interface Fx {
        data class Popped(val id: Int, val golden: Boolean, val combo: Int, val allPopped: Boolean) : Fx
        data class Grown(val id: Int) : Fx
        data class Toast(val text: String) : Fx
        data object Bats : Fx
        data class Boo(val id: Int) : Fx
    }

    val fx = MutableSharedFlow<Fx>(extraBufferCapacity = 32)

    /** Только что лопнутая тыква: её можно вернуть с тем же временем. */
    var undo by mutableStateOf<Pumpkin?>(null); private set
    private var undoAt = 0L

    /** Только что удалённая тыква и её место на поляне. */
    var removed by mutableStateOf<Pair<Int, Pumpkin>?>(null); private set

    /** Новые достижения, о которых ещё не рассказали. Показывает поляна, по одному. */
    val news = mutableStateListOf<String>()

    private var addedId = 0
    private var addedAt = 0L
    private var lastPopAt = 0L
    private var combo = 0
    private var savedAt = 0L

    init {
        val t = SystemClock.elapsedRealtime()
        val boot = Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, 0)
        val loaded = sp.getString("world", null)?.let { runCatching { json.decodeFromString<World>(it) }.getOrNull() }?.takeIf { it.glades.isNotEmpty() }
            // до полян всё лежало в «state»: это теперь первая поляна
            ?: sp.getString("state", null)?.let { runCatching { World.of(json.decodeFromString<GameState>(it).copy(scene = if (prefs.ownBg) OWN_SCENE else "")) }.getOrNull() }
            ?: World(at = t, boot = boot)
        world = if (loaded.boot != boot || loaded.at > t) World.afterReboot(loaded, t, boot, System.currentTimeMillis()) else loaded
    }

    /** Вызывается один раз, когда приложение полностью собрано. */
    fun begin() {
        if (prefs.firstDay == 0L) prefs.firstDay = world.stats.days.keys.minOrNull()?.coerceAtMost(today()) ?: today()
        // кто уже растил тыквы, тому знакомство не нужно
        if (!prefs.welcomed && (world.stats.allPopped > 0 || world.glades.any { it.pumpkins.isNotEmpty() })) prefs.welcomed = true
        // до 0.1.2 не помнили, когда за дело брались: считаем с сегодняшнего дня
        val wall = System.currentTimeMillis()
        world = world.copy(glades = world.glades.map { g -> g.copy(pumpkins = g.pumpkins.map { if (it.careAt == 0L) it.copy(careAt = wall) else it }) })
        tick(); changed()
    }

    // ---------- Сохранение в файл ----------

    fun backup(): Backup {
        tick()
        return Backup(Backup.APP, Backup.FORMAT, BuildConfig.VERSION_NAME, System.currentTimeMillis(), world, prefs.export())
    }

    /** Заменить всё на сохранённое. Таймеры в нём шли по часам другого запуска, поэтому тыквы встают на паузу, а время остаётся. */
    fun restore(b: Backup) {
        app.sfx.stopSignal()
        forget()
        news.clear()
        prefs.import(b.settings)
        if (prefs.track == Own.TRACK && !app.own.hasTrack) prefs.track = ""
        val t = SystemClock.elapsedRealtime()
        now = t
        world = World.afterReboot(Chores.skipMissed(b.world, System.currentTimeMillis(), ZoneId.systemDefault()), t, Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, 0)).let { w -> w.copy(alarmRang = false, glades = w.glades.map { it.copy(goalReached = 0) }) }
        L.apply(prefs.lang)
        Notifier.createChannels(app)
        changed()
        app.own.sync()
    }

    /** Пора ли спросить «Понравилось?»: тыквы лопаются, никто не занят делом. */
    fun supportDue(): Boolean = !world.anyRunning && !prefs.focus && !state.allPopped &&
        Support.due(prefs.supportState, world.stats.allPopped, prefs.firstDay, prefs.supportDay, today())

    private fun wallOffset() = System.currentTimeMillis() - SystemClock.elapsedRealtime()
    fun today(): Long = GameLogic.dayOf(System.currentTimeMillis(), ZoneId.systemDefault())

    /** Досчитать время до текущего момента и подать сигналы, если пора. */
    fun tick() {
        val t = SystemClock.elapsedRealtime()
        now = t
        if ((undo != null || removed != null) && t - undoAt > 6_000) { undo = null; removed = null }
        val (w, events) = World.advance(world, t, wallOffset(), prefs.rules)
        world = w
        val wall = System.currentTimeMillis(); val zone = ZoneId.systemDefault()
        val (morning, grown) = Chores.regrow(world, wall, zone) { fresh(it.id) }
        val (rung, rings) = Chores.ring(morning, wall, zone)
        val woke = rung !== world
        if (woke) world = rung
        if (grown.isNotEmpty()) {
            if (undo?.id in grown.map { it.id }) undo = null
            fx.tryEmit(Fx.Grown(grown.first().id))
            say(tr("Выросло снова: ", "Grown again: ") + grown.joinToString(limit = 3) { it.title.ifBlank { tr("тыква", "a pumpkin") } })
        }
        if (events.isNotEmpty() || woke) {
            changed()
            events.forEach(::signal)
            if (rings.isNotEmpty()) { if (app.foreground) app.sfx.signal(Signal.REMIND) else rings.forEach { Notifier.remind(app, it.glade, it.pumpkin) } }
        } else if (t - savedAt > 20_000 && w.glades.any { it.anyRunning || it.goalSince != null }) { review(); save() }
    }

    private fun signal(e: Event) {
        val sig = e.signal
        if (sig == Signal.HOUR) { news += "hour_nonstop"; return }
        if (sig == Signal.GOAL && world.view(e.glade).let { it.goalByWork && it.goalReached >= Feats.LONG_GOAL_MIN }) achieve("long_goal")
        if (app.foreground) app.sfx.signal(sig) else Notifier.signal(app, sig, world.view(e.glade))
        if (sig == Signal.GOAL && e.glade == world.current) fx.tryEmit(Fx.Bats)
    }

    private fun save() {
        savedAt = SystemClock.elapsedRealtime()
        sp.edit().putString("world", json.encodeToString(world)).apply()
    }

    /** Записать всё на диск и дождаться записи: приложение сейчас закроют. */
    fun saveNow() {
        tick(); save()
        sp.edit().commit(); prefs.flush(); Jokes.flush()
    }

    /** После каждого изменения: сохранить, перезавести сигнал, обновить уведомление и музыку. */
    fun changed() {
        review()
        save()
        Notifier.schedule(app, listOfNotNull(World.next(world, prefs.rules)?.let { it.at to it.signal }, Chores.nextRemind(world)?.let { it - wallOffset() to Signal.REMIND }).filter { it.second != Signal.HOUR }.minByOrNull { it.first })
        app.music.sync()
        Notifier.syncOngoing(app)
    }

    private inline fun edit(glade: Int = world.current, f: (GameState) -> GameState) {
        tick()
        world = world.put(f(world.view(glade)))
        changed()
    }

    fun onForeground(v: Boolean) {
        tick()
        if (v) { Notifier.clearSignals(app); app.music.onForeground(); award(Feats.onVisit(LocalDate.now(), System.currentTimeMillis())); publish() }
        changed()
    }

    // ---------- Поляны ----------

    fun gladeName(g: GameState): String = g.name.ifBlank { tr("Поляна ", "Garden ") + g.id }

    /** Перейти на другую поляну. На прежней всё продолжает идти. */
    fun open(id: Int) {
        if (id == world.current || !world.has(id)) return
        tick()
        forget()
        world = world.copy(current = id)
        changed()
        app.own.sync()
    }

    /** [scene] — какой вид выбрали, пусто — по номеру поляны. */
    fun addGlade(name: String, scene: String = "") {
        if (world.glades.size >= World.MAX) return
        tick()
        forget()
        val id = (1..World.MAX).first { !world.has(it) }
        world = world.copy(glades = world.glades + GameState(id = id, name = name.trim().take(20), scene = scene), current = id)
        changed()
        app.own.sync()
    }

    fun renameGlade(id: Int, name: String) = edit(id) { it.copy(name = name.trim().take(20)) }

    /** У каждой поляны свой вид. */
    fun setFog(id: Int, on: Boolean) = edit(id) { it.copy(fog = on) }
    fun setScene(id: Int, scene: String) = edit(id) { it.copy(scene = scene) }

    /** Поляна [id] встаёт на место [to]. Меняется только порядок: таймеры, вид и открытая поляна те же. На диск пишет [gladesSorted]. */
    fun moveGlade(id: Int, to: Int) { world = world.move(id, to) }

    fun gladesSorted() { tick(); changed() }

    fun removeGlade(id: Int) {
        if (world.glades.size <= 1 || !world.has(id)) return
        tick()
        if (id == world.current) forget()
        val i = world.glades.indexOfFirst { it.id == id }
        val rest = world.glades.filter { it.id != id }
        world = world.copy(glades = rest, current = if (id == world.current) rest[i.coerceAtMost(rest.lastIndex)].id else world.current)
        changed()
        app.own.forget(id)
        app.own.sync()
    }

    /** «Вернуть» и комбо относятся к поляне, с которой уходим. */
    private fun forget() { undo = null; removed = null; combo = 0; lastPopAt = 0 }

    // ---------- Сессия ----------

    private fun fresh(id: Int) = Pumpkin(
        id = id, hue = Random.nextInt(-7, 8), scale = 0.94f + Random.nextFloat() * 0.14f,
        golden = prefs.golden && Random.nextInt(50) == 0, careAt = System.currentTimeMillis(),
    )

    fun start(count: Int) = edit { s ->
        undo = null; removed = null; combo = 0
        s.copy(
            // повторяющиеся дела возвращаются первыми, новые встают за ними
            pumpkins = (s.kept.map { GameLogic.pause(it, now) } + List(count.coerceIn(1, GameLogic.MAX)) { fresh(0) }).take(GameLogic.MAX).mapIndexed { i, p -> p.copy(id = i + 1) }, kept = emptyList(), summaryShown = false,
            goalBaseMs = if (s.goalByWork) s.goalBaseMs else 0,
            goalSince = if (s.goalByWork) s.goalSince else if (s.goalMin > 0) now else null, goalReached = 0,
            pomoMs = 0, breakUntil = null, breakOver = false, resumeIds = emptyList(),
        )
    }

    /** Убрать поляну и вернуться к выбору количества тыкв. Статистика остаётся. */
    fun clearSession() = edit { s ->
        undo = null; removed = null
        s.copy(
            pumpkins = emptyList(), kept = (s.kept + s.pumpkins.filter { it.repeat != 0 }.map { GameLogic.pause(it, now) }).take(GameLogic.MAX), summaryShown = false, goalReached = 0,
            goalBaseMs = if (s.goalByWork) s.goalBaseMs else 0, goalSince = if (s.goalByWork) s.goalSince else null,
            pomoMs = 0, breakUntil = null, breakOver = false, resumeIds = emptyList(),
        )
    }

    fun toggle(id: Int) = edit { s ->
        val p = s.pumpkins.firstOrNull { it.id == id } ?: return@edit s
        if (p.popped) return@edit s
        val list = s.pumpkins.map { if (it.id != id) it else if (it.running) GameLogic.pause(it, now) else it.copy(runSince = now, careAt = System.currentTimeMillis()) }
        // запустил тыкву во время перерыва — значит, перерыв окончен
        s.copy(pumpkins = list, breakUntil = if (p.running) s.breakUntil else null, breakOver = if (p.running) s.breakOver else false)
    }

    /** «Пауза» из шторки: останавливает тыквы на всех полянах. */
    fun pauseEverywhere() {
        tick()
        world = world.copy(glades = world.glades.map { g -> g.copy(pumpkins = g.pumpkins.map { GameLogic.pause(it, now) }) })
        changed()
    }

    fun pauseAll(glade: Int = world.current) = edit(glade) { s -> s.copy(pumpkins = s.pumpkins.map { GameLogic.pause(it, now) }) }

    fun pop(id: Int) {
        tick()
        val p = state.pumpkins.firstOrNull { it.id == id } ?: return
        if (p.popped) return
        val wall = System.currentTimeMillis()
        combo = if (prefs.combo && now - lastPopAt <= 10_000) combo + 1 else 1
        lastPopAt = now
        val palette = if (p.golden) GOLDEN_SPLAT.colors else SKINS.skin(prefs.skin).splat.colors
        val forgotten = Chores.dust(p, wall) > 0f
        val done = GameLogic.pause(Chores.popped(p, wall, ZoneId.systemDefault()), now).copy(
            popped = true, doneAt = wall, stainColor = palette.random(),
            stainRot = Random.nextInt(-25, 26).toFloat(), stainScale = 0.85f + Random.nextFloat() * 0.35f,
        )
        edit { s0 ->
            val day = today()
            s0.copy(
                pumpkins = s0.pumpkins.map { if (it.id == id) done else it },
                stats = s0.stats.change(day) { it.copy(popped = it.popped + 1) }.let { st ->
                    st.copy(golden = st.golden + if (p.golden) 1 else 0, skinPops = st.skinPops + (prefs.skin to (st.skinPops[prefs.skin] ?: 0) + 1))
                },
            )
        }
        award(GameLogic.achievementsAfterPop(state, p.golden, combo, LocalDateTime.now().hour, today()) + Feats.onPop(LocalDateTime.now()) + if (forgotten) setOf("cobweb") else emptySet())
        if ((state.stats.days[today()]?.popped ?: 0) >= CatGift.POPS && prefs.giftDay != today() && prefs.cat) { prefs.giftDay = today(); CatGift.due = true }
        removed = null; undo = GameLogic.pause(p, now); undoAt = now
        app.sfx.pop(p.golden)
        fx.tryEmit(Fx.Popped(id, p.golden, combo, state.allPopped))
        if (p.golden) fx.tryEmit(Fx.Toast(tr("✨ Золотая тыква!", "✨ Golden pumpkin!")))
        if (state.allPopped) fx.tryEmit(Fx.Bats)
    }

    /** «Вернуть»: лопнул случайно — тыква цела, время на месте. */
    fun undoPop() {
        val p = undo ?: return
        undo = null
        if (state.pumpkins.none { it.id == p.id && it.popped }) return
        edit { s ->
            s.copy(
                pumpkins = s.pumpkins.map { if (it.id == p.id) p else it }, summaryShown = false,
                stats = s.stats.change(today()) { it.copy(popped = (it.popped - 1).coerceAtLeast(0)) }.let { st ->
                    st.copy(
                        golden = (st.golden - if (p.golden) 1 else 0).coerceAtLeast(0),
                        skinPops = st.skinPops + (prefs.skin to ((st.skinPops[prefs.skin] ?: 1) - 1).coerceAtLeast(0)),
                    )
                },
            )
        }
        lastPopAt = 0; combo = 0
        bump("undo")
        app.sfx.grow()
        fx.tryEmit(Fx.Grown(p.id))
    }

    fun replant(id: Int) {
        if (undo?.id == id) undo = null
        edit { s -> s.copy(pumpkins = s.pumpkins.map { if (it.id == id) fresh(id).copy(title = it.title, repeat = it.repeat, remindAt = it.remindAt, remindMin = it.remindMin) else it }, summaryShown = false) }
        app.sfx.grow()
        fx.tryEmit(Fx.Grown(id))
    }

    fun add() {
        if (state.pumpkins.size >= GameLogic.MAX) {
            fx.tryEmit(Fx.Toast(tr("Больше 36 тыкв на поляну не влезет", "The garden fits 36 pumpkins at most")))
            return
        }
        val id = (state.pumpkins.maxOfOrNull { it.id } ?: 0) + 1
        edit { s -> s.copy(pumpkins = s.pumpkins + fresh(id), summaryShown = false) }
        addedId = id; addedAt = now
        app.sfx.grow()
        fx.tryEmit(Fx.Grown(id))
    }

    fun remove(id: Int) {
        tick()
        val i = state.pumpkins.indexOfFirst { it.id == id }
        val p = state.pumpkins.getOrNull(i) ?: return
        if (state.pumpkins.size <= 1) {
            fx.tryEmit(Fx.Toast(tr("Последнюю тыкву не удалить. Новая сессия есть в меню", "Can't remove the last pumpkin. Start a new session in the menu")))
            return
        }
        edit { s -> s.copy(pumpkins = s.pumpkins.filter { it.id != id }) }
        undo = null; removed = i to GameLogic.pause(p, now); undoAt = now
        if (id == addedId && now - addedAt < 10_000) achieve("oops")
    }

    /** «Вернуть» удалённую: то же место, то же время, на паузе. */
    fun undoRemove() {
        val (i, p) = removed ?: return
        removed = null
        if (state.pumpkins.size >= GameLogic.MAX) return
        // пока её не было, номер могла занять новая тыква
        val back = if (state.pumpkins.none { it.id == p.id }) p else p.copy(id = state.pumpkins.maxOf { it.id } + 1)
        edit { s -> s.copy(pumpkins = s.pumpkins.toMutableList().apply { add(i.coerceAtMost(size), back) }) }
        bump("undo")
        app.sfx.grow()
        fx.tryEmit(Fx.Grown(back.id))
    }

    fun rename(id: Int, title: String) {
        edit { s -> s.copy(pumpkins = s.pumpkins.map { if (it.id == id) it.copy(title = title.trim().take(48), careAt = System.currentTimeMillis()) else it }) }
        Pranks.word(title)?.let { react(id, it) }
    }

    /** Повтор и напоминание у тыквы. [min] — минуты от полуночи, null — не напоминать, [inDays] — через сколько дней, если дело разовое. */
    fun plan(id: Int, repeat: Int, min: Int?, inDays: Int) = edit { s ->
        val zone = ZoneId.systemDefault(); val wall = System.currentTimeMillis()
        s.copy(pumpkins = s.pumpkins.map { p ->
            if (p.id != id) p else p.copy(
                repeat = repeat, rang = false, careAt = wall,
                remindAt = min?.let {
                    if (repeat != 0) Chores.nextRemind(repeat, it, wall, zone, Chores.day(wall, zone) + if (p.popped) 1 else 0)
                    else LocalDate.now().plusDays(inDays.toLong()).atTime(it / 60, it % 60).atZone(zone).toInstant().toEpochMilli().takeIf { at -> at > wall }
                },
            ).let { it.copy(remindMin = if (it.remindAt != null) min ?: -1 else -1) }
        })
    }

    /** Ответ на напоминание. [later] — позвать ещё раз через столько минут. */
    fun answer(glade: Int, id: Int, later: Int = 0) {
        app.sfx.stopSignal()
        val wall = System.currentTimeMillis()
        fun one(p: Pumpkin) = if (p.id != id || !p.rang) p else p.copy(rang = false, careAt = wall, remindAt = if (later > 0) wall + later * 60_000L else p.remindAt)
        if (world.has(glade)) edit(glade) { s -> s.copy(pumpkins = s.pumpkins.map(::one), kept = s.kept.map(::one)) }
    }

    /** «Сделано» прямо из напоминания: идём на ту поляну и лопаем. */
    fun answerDone(glade: Int, id: Int) {
        answer(glade, id)
        open(glade); pop(id)
        achieve("reminded")
    }

    /** Некоторые названия лес понимает по-своему. */
    fun react(id: Int, word: Pranks.Word) {
        when (word) {
            Pranks.Word.BOO -> { fx.tryEmit(Fx.Boo(id)); app.sfx.boo() }
            Pranks.Word.CAT -> if (prefs.cat) CatWish.now = true else say(tr("Кот спит. Разбуди его в меню «Лес и погода»", "The cat is asleep. Wake it in the «Forest and weather» menu"))
            Pranks.Word.CROWBOX -> Pranks.courier++
        }
    }

    fun say(text: String) { fx.tryEmit(Fx.Toast(text)) }

    fun swap(a: Int, b: Int) { state = state.copy(pumpkins = GameLogic.swap(state.pumpkins, a, b)) }

    /** Вернуть прежний порядок: пока несли к корзине, соседи успели сдвинуться. */
    fun order(ids: List<Int>) { state = state.copy(pumpkins = state.pumpkins.sortedBy { p -> ids.indexOf(p.id).let { if (it < 0) Int.MAX_VALUE else it } }) }

    fun summaryShown() = edit { it.copy(summaryShown = true) }

    // ---------- Цель ----------

    /** [byWork] — долгая цель: считаем только время, когда тыква в работе. */
    fun setGoal(min: Int, byWork: Boolean = false, glade: Int = world.current) = edit(glade) { s ->
        val m = min.coerceIn(0, if (byWork) 60_000 else 999)
        s.copy(goalMin = m, goalByWork = byWork && m > 0, goalBaseMs = 0, goalSince = if (m > 0) now else null, goalReached = 0)
    }

    fun toggleGoalPause() = edit { s ->
        if (s.goalSince != null) s.copy(goalBaseMs = s.goalMs(now), goalSince = null) else s.copy(goalSince = now)
    }

    /** Ответ на «Цель достигнута»: продолжаем — та же цель пошла заново. */
    fun goalContinue(glade: Int = world.current) = edit(glade) { s -> s.copy(goalReached = 0, goalBaseMs = 0, goalSince = if (s.goalMin > 0) now else null) }

    // ---------- Таймер ----------

    fun startAlarm(ms: Long) = edit { it.copy(alarmAt = now + ms, alarmRang = false) }
    fun stopAlarm() = edit { it.copy(alarmAt = null, alarmRang = false) }

    fun dismissAlarm() {
        app.sfx.stopSignal()
        edit { it.copy(alarmRang = false) }
    }

    // ---------- Помидоро ----------

    /** Пропустить перерыв или вернуться после него: те же тыквы снова в работе. */
    fun resumeAfterBreak(glade: Int = world.current) = edit(glade) { s ->
        s.copy(
            pumpkins = s.pumpkins.map { if (it.id in s.resumeIds && !it.popped && !it.running) it.copy(runSince = now) else it },
            breakUntil = null, breakOver = false, resumeIds = emptyList(), pomoMs = 0,
        )
    }

    fun endBreak(glade: Int = world.current) = edit(glade) { it.copy(breakUntil = null, breakOver = false, resumeIds = emptyList(), pomoMs = 0) }

    /** Помидоро включили, выключили или поменяли минуты. */
    fun rulesChanged() {
        tick()
        if (!prefs.pomodoro) world = world.copy(glades = world.glades.map { it.copy(pomoMs = 0, breakUntil = null, breakOver = false, resumeIds = emptyList()) })
        changed()
    }

    // ---------- Статистика ----------

    fun achieve(key: String) = award(setOf(key))

    private fun award(keys: Set<String>) {
        if (unlock(keys)) { review(); save() }
    }

    private fun unlock(keys: Set<String>): Boolean {
        val fresh = keys - world.stats.achieved
        if (fresh.isEmpty()) return false
        world = world.copy(stats = world.stats.copy(achieved = world.stats.achieved + fresh))
        news += fresh
        return true
    }

    /** Не накопилось ли на новое достижение, а за все сразу — на золотого кота. */
    private fun review() {
        // «Найди все секреты» зависит от других достижений, поэтому считаем, пока открывается новое
        while (unlock(Feats.earned(world))) Unit
        if (Feats.left(world.stats) == 0) unlock(setOf(Feats.GOLD_CAT))
    }

    /** Посчитать: погладили кота, ударила молния, нажали «Вернуть». */
    fun bump(key: String) {
        world = world.copy(stats = world.stats.let { it.copy(counts = it.counts + (key to it.count(key) + 1)) })
        review(); save()
    }

    // ---------- Лесная газета ----------

    /** Неделя кончилась: если были тыквы, выходит выпуск про неё. */
    private fun publish() {
        val week = Paper.week(today())
        val w = world
        if (week == w.paperWeek) return
        val p = if (w.paperWeek in 1 until week) Paper.of(w.stats, w.paperWeek, w.paperBase, (w.paper?.no ?: 0) + 1, ::paperNotes) else null
        world = w.copy(paper = p ?: w.paper, paperFresh = p != null || w.paperFresh, paperWeek = week, paperBase = w.stats.counts)
    }

    /** Три заметки из разных рубрик. */
    private fun paperNotes(): List<String> {
        val out = mutableListOf<String>()
        repeat(3) { out += Jokes.next(Jokes.Kind.PAPER) { n -> out.none { it.substringBefore('.') == n.substringBefore('.') } } }
        return out
    }

    fun paperRead() { if (world.paperFresh) { world = world.copy(paperFresh = false); save() } }

    /** Для проверки: выпуск про текущую неделю, будто она уже кончилась. */
    fun samplePaper(): Paper = Paper.of(world.stats, Paper.week(today()), world.paperBase, (world.paper?.no ?: 0) + 1, ::paperNotes)
        ?: Paper(1, Paper.monday(Paper.week(today())), 23, 5 * 3_600_000L, today(), mapOf("hog" to 6, "pet" to 14, "raven" to 2), paperNotes())

    /** Человек здесь не первый день, а в лесу ещё ни одного секрета не нашёл. */
    fun missesSecrets(): Boolean = !prefs.moonHint && prefs.firstDay > 0 && today() - prefs.firstDay >= 2 && world.stats.ghosts.isEmpty() && Feats.EGGS.none { it in world.stats.achieved }

    fun metGhost(names: List<String>) {
        world = world.copy(stats = world.stats.copy(ghosts = world.stats.ghosts + names))
        achieve("ghost")
        review(); save()
    }

    val goldCat: Boolean get() = Feats.GOLD_CAT in world.stats.achieved

    fun newsText(key: String): String = if (key == Feats.GOLD_CAT) tr("🐈 Все достижения открыты! Золотой кот теперь твой", "🐈 All achievements unlocked! The golden cat is yours")
    else "🏆 " + tr("Достижение: ", "Achievement: ") + achievementText(key).first

    fun clearStats() {
        // газета считает от начала недели: ей тоже с нуля
        world = world.copy(paperBase = emptyMap())
        edit { it.copy(stats = com.vladislavvest.pumpky.data.Stats()) }
    }

    fun titleOf(s: GameState, p: Pumpkin): String =
        p.title.ifBlank { tr("Задача ", "Task ") + "#" + (s.pumpkins.indexOfFirst { it.id == p.id } + 1) }
}

fun achievementText(key: String): Pair<String, String> = when (key) {
    "first_pop" -> tr("Первая тыква", "First pumpkin") to tr("Лопни первую тыкву", "Pop your first pumpkin")
    "ten_today" -> tr("Урожайный день", "Harvest day") to tr("10 тыкв за один день", "10 pumpkins in one day")
    "hour_nonstop" -> tr("Час без перерыва", "Hour nonstop") to tr("Таймер тыквы идёт 60 минут подряд", "A pumpkin timer runs 60 minutes in a row")
    "night_shift" -> tr("Ночная смена", "Night shift") to tr("Лопни тыкву с полуночи до 5 утра", "Pop a pumpkin between midnight and 5 am")
    "marathon" -> tr("Ведьмин марафон", "Witch marathon") to tr("Лопни все 36 тыкв в одной сессии", "Pop all 36 pumpkins in one session")
    "golden" -> tr("Золотоискатель", "Gold digger") to tr("Лопни золотую тыкву", "Pop a golden pumpkin")
    "streak7" -> tr("Неделя в лесу", "A week in the woods") to tr("7 дней подряд с тыквами", "7 days in a row with pumpkins")
    "combo" -> tr("Комбо x3", "Combo x3") to tr("Лопни 3 тыквы подряд, каждую не позже 10 секунд", "Pop 3 pumpkins in a row within 10 seconds each")
    "hut_eyes" -> tr("Кто в избушке?", "Who's in the hut?") to tr("Погаси свет в окне и подожди", "Turn off the window light and wait")
    "hut_dance" -> tr("Избушка, повернись!", "Dance, little hut!") to tr("Постучи в избушку три раза", "Knock on the hut three times")
    "stairs_guest" -> tr("Гость с фонарём", "The lantern guest") to tr("Погаси все факелы на лестнице", "Put out every torch on the stairs")
    "ravens_fly" -> tr("Кыш!", "Shoo!") to tr("Нажми на воронов три раза подряд", "Tap the ravens three times in a row")
    "ravens_gaze" -> tr("Он проснулся", "He woke up") to tr("Позови фигуру под деревом три раза", "Call the figure under the tree three times")
    "raven_king" -> tr("Ваше Каркейшество", "Your Cawjesty") to tr("Выслушай указ вороньего короля", "Hear a decree from the raven king")
    "crowbox_hello" -> tr("Привет из Crowbox", "Hello from Crowbox") to tr("Поймай ворона со скриншотом", "Catch the raven with a screenshot")
    "mill_shadow" -> tr("Мельник дома", "The miller is home") to tr("Загляни в окно мельницы", "Peek into the mill window")
    "mill_steps" -> tr("Чьи это следы?", "Whose footprints?") to tr("Наступи на следы три раза", "Tap the footprints three times")
    "pops100" -> tr("Первая сотня", "First hundred") to tr("Лопни 100 тыкв", "Pop 100 pumpkins")
    "pops1000" -> tr("Тысячник", "One thousand") to tr("Лопни 1000 тыкв", "Pop 1000 pumpkins")
    "hours100" -> tr("Марафонец", "Marathoner") to tr("100 часов в работе", "100 hours at work")
    "early_bird" -> tr("Ранняя пташка", "Early bird") to tr("Лопни тыкву с 5 до 7 утра", "Pop a pumpkin between 5 and 7 am")
    "streak30" -> tr("Месяц без пропусков", "A month without a miss") to tr("30 дней подряд с тыквами", "30 days in a row with pumpkins")
    "all_glades" -> tr("Хозяин леса", "Master of the forest") to tr("Дела на всех пяти полянах", "Tasks in all five gardens")
    "long_goal" -> tr("Цель взята", "Goal reached") to tr("Дойди до долгой цели от 20 часов", "Reach a long-term goal of 20 hours or more")
    "ghosts6" -> tr("Коллекционер призраков", "Ghost collector") to tr("Встреть шесть разных призраков", "Meet six different ghosts")
    "bolts50" -> tr("Громовержец", "Thunderer") to tr("Вызови 50 молний", "Call down 50 lightning bolts")
    "pets100" -> tr("Кошатник", "Cat person") to tr("Погладь кота 100 раз", "Pet the cat 100 times")
    "flies10" -> tr("Повелитель светлячков", "Lord of the fireflies") to tr("Поймай 10 светлячков за минуту", "Catch 10 fireflies in a minute")
    "elements" -> tr("Все стихии", "All the elements") to tr("Дождь, снег, листья и искры сразу", "Rain, snow, leaves and sparks at once")
    "all_secrets" -> tr("Знаток леса", "Forest expert") to tr("Найди все лесные пасхалки", "Find every easter egg in the forest")
    "halloween" -> tr("Хеллоуин", "Halloween") to tr("Лопни тыкву 31 октября", "Pop a pumpkin on October 31")
    "new_year" -> tr("Под бой курантов", "At the stroke of midnight") to tr("Лопни тыкву в новогоднюю ночь", "Pop a pumpkin on New Year's night")
    "birthday" -> tr("С днём рождения, Pumpky", "Happy birthday, Pumpky") to tr("Загляни в лес 24 декабря", "Visit the forest on December 24")
    "repeat7" -> tr("Ни дня пропуска", "Never missed") to tr("Сделай повторяющееся дело 7 раз подряд без пропусков", "Do a repeating task 7 times in a row without a miss")
    "reminded" -> tr("Сова довольна", "The owl approves") to tr("Ответь «Сделано» на напоминание", "Answer Done to a reminder")
    "cobweb" -> tr("Лучше поздно", "Better late") to tr("Лопни тыкву, которая успела зарасти паутиной", "Pop a pumpkin that got covered in cobwebs")
    "fogs5" -> tr("Ёжик в тумане", "Lost in the fog") to tr("Застань туман на всех пяти видах полян", "See the fog in all five kinds of gardens")
    "salute" -> tr("Главный по салюту", "Fireworks master") to tr("Запусти 10 ракет в новогодние дни: нажимай на небо", "Launch 10 rockets around New Year: tap the sky")
    "mouse" -> tr("Оскар мышке", "An Oscar for the mouse") to tr("Разбуди мышку, которую принесла кошка", "Wake up the mouse the cat brought")
    "tree_eye" -> tr("Не тычь в меня", "Stop poking me") to tr("Ткни глаз на дереве у лестницы три раза", "Poke the eye on the tree by the stairs three times")
    "star" -> tr("Загадай желание", "Make a wish") to tr("Поймай падающую звезду", "Catch a shooting star")
    "cat_ghost" -> tr("Не на ту напал", "Wrong cat") to tr("Кошка прогнала призрака", "The cat chased a ghost away")
    "joke667" -> tr("667-я", "Number 667") to tr("Услышь самую редкую шутку избушки", "Hear the hut's rarest joke")
    "idle" -> tr("Бездельник", "Idler") to tr("10 минут смотреть на лес без дел", "Watch the forest for 10 minutes doing nothing")
    "undo10" -> tr("Передумал", "Changed my mind") to tr("10 раз нажать «Вернуть»", "Tap Undo 10 times")
    "oops" -> tr("Ой", "Oops") to tr("Удалить тыкву сразу после посадки", "Remove a pumpkin right after planting it")
    "owl3" -> tr("Сова", "Night owl") to tr("Закрыть дело в 3 часа ночи", "Finish a task at 3 am")
    "black_cat" -> tr("Чёрная кошка", "Black cat") to tr("Кошка прошла в пятницу 13-го", "The cat walked by on Friday the 13th")
    "full_moon" -> tr("Полнолуние", "Full moon") to tr("Зайти в лес в настоящее полнолуние", "Visit the forest under a real full moon")
    else -> tr("Кто здесь?", "Who's there?") to tr("Найди пасхалку", "Find the easter egg")
}

/** Намёк на секрет, который ещё не найден. */
fun owlHint(key: String): String = when (key) {
    "ghost" -> tr("луна любит, когда её трогают три раза подряд", "the moon likes to be touched three times in a row")
    "cat_ghost" -> tr("кошка не боится призраков. Пусть встретятся", "the cat isn't afraid of ghosts. Let them meet")
    "hut_eyes" -> tr("говорят, в избушке кто-то дома, когда гаснет свет", "they say someone is home in the hut when the light goes out")
    "hut_dance" -> tr("избушке щекотно, если постучать не один раз", "the hut gets ticklish if you knock more than once")
    "stairs_guest" -> tr("на лестнице кто-то ждёт полной темноты", "someone on the stairs is waiting for full darkness")
    "ravens_fly" -> tr("вороны болтают, пока их не дёргать. А если быстро и три раза?", "the ravens chat until you bother them. What if you tap three times, fast?")
    "raven_king" -> tr("к воронам иногда прилетает кто-то в короне. Не стесняйся, подойди", "someone wearing a crown sometimes visits the ravens. Don't be shy, say hello")
    "ravens_gaze" -> tr("под деревом с воронами кто-то дремлет. Позови его, и не один раз", "someone dozes under the ravens' tree. Call him more than once")
    "crowbox_hello" -> tr("ворон таскает чужие скриншоты. Поймай его", "a raven steals screenshots. Catch it")
    "mill_shadow" -> tr("мельница пустая, а окно горит. Загляни", "the mill is empty, yet its window glows. Take a peek")
    "mill_steps" -> tr("на снегу у мельницы чьи-то следы. Потопчись рядом", "there are footprints in the snow by the mill. Stomp around")
    "mouse" -> tr("за пять дел в день кошка приносит подарок. Он не совсем настоящий", "the cat brings a gift for five tasks a day. It's not quite what it seems")
    "tree_eye" -> tr("дерево у лестницы иногда подглядывает. Ткни его в глаз, оно не обидится. Почти", "the tree by the stairs sometimes peeks at you. Poke its eye, it won't mind. Much")
    "star" -> tr("иногда с неба что-то падает. Успей дотронуться", "sometimes something falls from the sky. Be quick to touch it")
    "joke667" -> tr("избушка знает одну золотую шутку. Почти никто её не слышал", "the hut knows one golden joke. Hardly anyone has heard it")
    "idle" -> tr("лес любит, когда на него просто смотрят. Долго", "the forest likes just being watched. For a long time")
    "undo10" -> tr("передумать можно. Даже десять раз", "you may change your mind. Even ten times")
    "oops" -> tr("посади тыкву и сразу пожалей об этом", "plant a pumpkin and regret it right away")
    "owl3" -> tr("в три часа ночи не спят только совы. И ты?", "at three in the morning only owls are awake. And you?")
    "black_cat" -> tr("тринадцатое число иногда бывает пятницей", "the thirteenth is sometimes a Friday")
    "full_moon" -> tr("луна в небе и луна в лесу иногда совпадают", "the moon in the sky and the moon in the forest sometimes match")
    else -> tr("трогай всё, что блестит", "touch everything that shines")
}

/** «60 мин» или, для долгой цели, «40 ч». */
fun goalSpan(min: Int, byWork: Boolean): String = if (byWork) hours(min) + tr(" ч", " h") else "$min " + tr("мин", "min")

/** Часы с десятыми: 3,5. */
fun hours(min: Int): String {
    val tenth = min / 6
    return if (tenth % 10 == 0) "${tenth / 10}" else "${tenth / 10}" + tr(",", ".") + "${tenth % 10}"
}
