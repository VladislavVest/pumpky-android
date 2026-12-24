package com.vladislavvest.pumpky

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vladislavvest.pumpky.data.GameLogic
import com.vladislavvest.pumpky.data.GameState
import com.vladislavvest.pumpky.data.Pumpkin
import com.vladislavvest.pumpky.data.SKINS
import com.vladislavvest.pumpky.data.Signal
import com.vladislavvest.pumpky.data.skin
import com.vladislavvest.pumpky.data.GOLDEN_SPLAT
import com.vladislavvest.pumpky.notify.Notifier
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random

/** Поляна: хранит состояние, сохраняет его, заводит сигналы. Всё вызывается из главного потока. */
class Game(private val app: PumpkyApp) {
    private val sp = app.getSharedPreferences("garden", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val prefs get() = app.prefs

    var state by mutableStateOf(GameState()); private set

    /** «Сейчас» для таймеров на экране. */
    var now by mutableLongStateOf(SystemClock.elapsedRealtime()); private set

    sealed interface Fx {
        data class Popped(val id: Int, val golden: Boolean, val combo: Int, val allPopped: Boolean) : Fx
        data class Grown(val id: Int) : Fx
        data class Toast(val text: String) : Fx
        data object Bats : Fx
    }

    val fx = MutableSharedFlow<Fx>(extraBufferCapacity = 32)

    /** Только что лопнутая тыква: её можно вернуть с тем же временем. */
    var undo by mutableStateOf<Pumpkin?>(null); private set
    private var undoAt = 0L

    /** Только что удалённая тыква и её место на поляне. */
    var removed by mutableStateOf<Pair<Int, Pumpkin>?>(null); private set

    private var lastPopAt = 0L
    private var combo = 0
    private var savedAt = 0L

    init {
        val t = SystemClock.elapsedRealtime()
        val boot = Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, 0)
        val loaded = sp.getString("state", null)?.let { runCatching { json.decodeFromString<GameState>(it) }.getOrNull() } ?: GameState(at = t, boot = boot)
        state = if (loaded.boot != boot || loaded.at > t) GameLogic.afterReboot(loaded, t, boot) else loaded
    }

    /** Вызывается один раз, когда приложение полностью собрано. */
    fun begin() { tick(); changed() }

    private fun wallOffset() = System.currentTimeMillis() - SystemClock.elapsedRealtime()
    fun today(): Long = GameLogic.dayOf(System.currentTimeMillis(), ZoneId.systemDefault())

    /** Досчитать время до текущего момента и подать сигналы, если пора. */
    fun tick() {
        val t = SystemClock.elapsedRealtime()
        now = t
        if ((undo != null || removed != null) && t - undoAt > 6_000) { undo = null; removed = null }
        val (s, signals) = GameLogic.advance(state, t, wallOffset(), prefs.rules)
        state = s
        if (signals.isNotEmpty()) {
            changed()
            signals.forEach(::signal)
        } else if (t - savedAt > 20_000 && (s.anyRunning || s.goalSince != null)) save()
    }

    private fun signal(sig: Signal) {
        if (sig == Signal.HOUR) { achievementToast("hour_nonstop"); return }
        if (app.foreground) app.sfx.signal(sig) else Notifier.signal(app, sig, state)
        if (sig == Signal.GOAL) fx.tryEmit(Fx.Bats)
    }

    private fun save() {
        savedAt = SystemClock.elapsedRealtime()
        sp.edit().putString("state", json.encodeToString(state)).apply()
    }

    /** После каждого изменения: сохранить, перезавести сигнал, обновить уведомление и музыку. */
    fun changed() {
        save()
        Notifier.schedule(app, GameLogic.next(state, prefs.rules))
        app.music.sync()
        Notifier.syncOngoing(app, state)
    }

    private inline fun edit(f: (GameState) -> GameState) {
        tick()
        state = f(state)
        changed()
    }

    fun onForeground(v: Boolean) {
        tick()
        if (v) { Notifier.clearSignals(app); app.music.onForeground() }
        changed()
    }

    // ---------- Сессия ----------

    private fun fresh(id: Int) = Pumpkin(
        id = id, hue = Random.nextInt(-7, 8), scale = 0.94f + Random.nextFloat() * 0.14f,
        golden = prefs.golden && Random.nextInt(50) == 0,
    )

    fun start(count: Int) = edit { s ->
        undo = null; removed = null; combo = 0
        s.copy(
            pumpkins = List(count.coerceIn(1, GameLogic.MAX)) { fresh(it + 1) }, summaryShown = false,
            goalBaseMs = 0, goalSince = if (s.goalMin > 0) now else null, goalReached = 0,
            pomoMs = 0, breakUntil = null, breakOver = false, resumeIds = emptyList(),
        )
    }

    /** Убрать поляну и вернуться к выбору количества тыкв. Статистика остаётся. */
    fun clearSession() = edit { s ->
        undo = null; removed = null
        s.copy(
            pumpkins = emptyList(), summaryShown = false, goalBaseMs = 0, goalSince = null, goalReached = 0,
            pomoMs = 0, breakUntil = null, breakOver = false, resumeIds = emptyList(),
        )
    }

    fun toggle(id: Int) = edit { s ->
        val p = s.pumpkins.firstOrNull { it.id == id } ?: return@edit s
        if (p.popped) return@edit s
        val list = s.pumpkins.map { if (it.id != id) it else if (it.running) GameLogic.pause(it, now) else it.copy(runSince = now) }
        // запустил тыкву во время перерыва — значит, перерыв окончен
        s.copy(pumpkins = list, breakUntil = if (p.running) s.breakUntil else null, breakOver = if (p.running) s.breakOver else false)
    }

    fun pauseAll() = edit { s -> s.copy(pumpkins = s.pumpkins.map { GameLogic.pause(it, now) }) }

    fun pop(id: Int) {
        tick()
        val p = state.pumpkins.firstOrNull { it.id == id } ?: return
        if (p.popped) return
        val wall = System.currentTimeMillis()
        combo = if (prefs.combo && now - lastPopAt <= 10_000) combo + 1 else 1
        lastPopAt = now
        val palette = if (p.golden) GOLDEN_SPLAT.colors else SKINS.skin(prefs.skin).splat.colors
        val done = GameLogic.pause(p, now).copy(
            popped = true, doneAt = wall, stainColor = palette.random(),
            stainRot = Random.nextInt(-25, 26).toFloat(), stainScale = 0.85f + Random.nextFloat() * 0.35f,
        )
        val before = state.stats.achieved
        edit { s0 ->
            val day = today()
            val s = s0.copy(
                pumpkins = s0.pumpkins.map { if (it.id == id) done else it },
                stats = s0.stats.change(day) { it.copy(popped = it.popped + 1) }.let { st ->
                    st.copy(golden = st.golden + if (p.golden) 1 else 0, skinPops = st.skinPops + (prefs.skin to (st.skinPops[prefs.skin] ?: 0) + 1))
                },
            )
            s.copy(stats = s.stats.copy(achieved = before + GameLogic.achievementsAfterPop(s, p.golden, combo, LocalTime.now().hour, day)))
        }
        removed = null; undo = GameLogic.pause(p, now); undoAt = now
        app.sfx.pop(p.golden)
        fx.tryEmit(Fx.Popped(id, p.golden, combo, state.allPopped))
        if (p.golden) fx.tryEmit(Fx.Toast(tr("✨ Золотая тыква!", "✨ Golden pumpkin!")))
        (state.stats.achieved - before).forEach(::achievementToast)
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
        app.sfx.grow()
        fx.tryEmit(Fx.Grown(p.id))
    }

    fun replant(id: Int) {
        if (undo?.id == id) undo = null
        edit { s -> s.copy(pumpkins = s.pumpkins.map { if (it.id == id) fresh(id).copy(title = it.title) else it }, summaryShown = false) }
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
    }

    /** «Вернуть» удалённую: то же место, то же время, на паузе. */
    fun undoRemove() {
        val (i, p) = removed ?: return
        removed = null
        if (state.pumpkins.size >= GameLogic.MAX) return
        // пока её не было, номер могла занять новая тыква
        val back = if (state.pumpkins.none { it.id == p.id }) p else p.copy(id = state.pumpkins.maxOf { it.id } + 1)
        edit { s -> s.copy(pumpkins = s.pumpkins.toMutableList().apply { add(i.coerceAtMost(size), back) }) }
        app.sfx.grow()
        fx.tryEmit(Fx.Grown(back.id))
    }

    fun rename(id: Int, title: String) = edit { s ->
        s.copy(pumpkins = s.pumpkins.map { if (it.id == id) it.copy(title = title.trim().take(48)) else it })
    }

    fun swap(a: Int, b: Int) { state = state.copy(pumpkins = GameLogic.swap(state.pumpkins, a, b)) }

    /** Вернуть прежний порядок: пока несли к корзине, соседи успели сдвинуться. */
    fun order(ids: List<Int>) { state = state.copy(pumpkins = state.pumpkins.sortedBy { p -> ids.indexOf(p.id).let { if (it < 0) Int.MAX_VALUE else it } }) }

    fun summaryShown() = edit { it.copy(summaryShown = true) }

    // ---------- Цель ----------

    fun setGoal(min: Int) = edit { s ->
        val m = min.coerceIn(0, 999)
        s.copy(goalMin = m, goalBaseMs = 0, goalSince = if (m > 0) now else null, goalReached = 0)
    }

    fun toggleGoalPause() = edit { s ->
        if (s.goalSince != null) s.copy(goalBaseMs = s.goalMs(now), goalSince = null) else s.copy(goalSince = now)
    }

    /** Ответ на «Цель достигнута»: продолжаем — та же цель пошла заново. */
    fun goalContinue() = edit { s -> s.copy(goalReached = 0, goalBaseMs = 0, goalSince = if (s.goalMin > 0) now else null) }

    // ---------- Таймер ----------

    fun startAlarm(ms: Long) = edit { it.copy(alarmAt = now + ms, alarmRang = false) }
    fun stopAlarm() = edit { it.copy(alarmAt = null, alarmRang = false) }

    fun dismissAlarm() {
        app.sfx.stopSignal()
        edit { it.copy(alarmRang = false) }
    }

    // ---------- Помидоро ----------

    /** Пропустить перерыв или вернуться после него: те же тыквы снова в работе. */
    fun resumeAfterBreak() = edit { s ->
        s.copy(
            pumpkins = s.pumpkins.map { if (it.id in s.resumeIds && !it.popped && !it.running) it.copy(runSince = now) else it },
            breakUntil = null, breakOver = false, resumeIds = emptyList(), pomoMs = 0,
        )
    }

    fun endBreak() = edit { it.copy(breakUntil = null, breakOver = false, resumeIds = emptyList(), pomoMs = 0) }

    /** Помидоро включили, выключили или поменяли минуты. */
    fun rulesChanged() = edit { s -> if (prefs.pomodoro) s else s.copy(pomoMs = 0, breakUntil = null, breakOver = false, resumeIds = emptyList()) }

    // ---------- Статистика ----------

    fun achieve(key: String) {
        if (key in state.stats.achieved) return
        edit { it.copy(stats = it.stats.copy(achieved = it.stats.achieved + key)) }
        achievementToast(key)
    }

    private fun achievementToast(key: String) {
        fx.tryEmit(Fx.Toast("🏆 " + tr("Достижение: ", "Achievement: ") + achievementText(key).first))
    }

    fun clearStats() = edit { it.copy(stats = com.vladislavvest.pumpky.data.Stats()) }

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
    else -> tr("Кто здесь?", "Who's there?") to tr("Найди пасхалку", "Find the easter egg")
}
