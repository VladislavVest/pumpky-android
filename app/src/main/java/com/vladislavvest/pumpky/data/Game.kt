package com.vladislavvest.pumpky.data

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneId

/**
 * Вся логика поляны без Android: тыквы, цель, таймер, помидоро, статистика.
 *
 * Время здесь — часы, которые идут и во сне телефона (elapsedRealtime). Таймер не «тикает»:
 * мы помним, когда тыкву запустили, и считаем разницу. Поэтому время верное,
 * даже если телефон выгрузил приложение.
 */
@Serializable
data class Pumpkin(
    val id: Int,
    val title: String = "",
    val baseMs: Long = 0,
    val runSince: Long? = null,
    val popped: Boolean = false,
    /** Когда лопнули (обычное время). */
    val doneAt: Long? = null,
    val hue: Int = 0,
    val scale: Float = 1f,
    val golden: Boolean = false,
    val stainColor: Long? = null,
    val stainRot: Float = 0f,
    val stainScale: Float = 1f,
    /** По каким дням дело растёт снова: бит на день, понедельник первый. 0 — не повторяется. */
    val repeat: Int = 0,
    /** Когда напомнить (обычное время) и на который час просили: минуты от полуночи, -1 — не просили. */
    val remindAt: Long? = null,
    val remindMin: Int = -1,
    /** Напомнили, ждём ответа. */
    val rang: Boolean = false,
    /** Когда за дело брались в последний раз (обычное время). */
    val careAt: Long = 0,
    /** Повторяющееся дело: сколько раз подряд сделано без пропусков и в какой день в последний раз. */
    val row: Int = 0,
    val rowDay: Long = 0,
) {
    val running: Boolean get() = runSince != null
    fun ms(now: Long): Long = baseMs + (runSince?.let { (now - it).coerceAtLeast(0) } ?: 0)
}

@Serializable
data class Day(val ms: Long = 0, val popped: Int = 0)

@Serializable
data class Stats(
    /** Номер дня (epochDay) → минуты и тыквы. */
    val days: Map<Long, Day> = emptyMap(),
    val golden: Int = 0,
    val trackMs: Map<String, Long> = emptyMap(),
    val skinPops: Map<String, Int> = emptyMap(),
    val achieved: Set<String> = emptySet(),
    /** Поглаживания, молнии, «Вернуть»: всё, что копится для достижений. */
    val counts: Map<String, Int> = emptyMap(),
    /** Какие призраки уже приходили. */
    val ghosts: Set<String> = emptySet(),
) {
    fun count(key: String): Int = counts[key] ?: 0

    /** Самая длинная серия дней с тыквами за всё время. */
    val bestStreak: Int get() {
        var best = 0; var n = 0; var prev = Long.MIN_VALUE
        days.filterValues { it.popped > 0 }.keys.sorted().forEach { d -> n = if (d == prev + 1) n + 1 else 1; prev = d; best = maxOf(best, n) }
        return best
    }

    val allMs: Long get() = days.values.sumOf { it.ms }
    val allPopped: Int get() = days.values.sumOf { it.popped }

    /** Дни подряд с лопнутыми тыквами. Сегодня ещё не лопали — серия держится до конца дня. */
    fun streak(today: Long): Int {
        fun has(d: Long) = (days[d]?.popped ?: 0) > 0
        var d = if (has(today)) today else today - 1
        var n = 0
        while (has(d)) { n++; d-- }
        return n
    }

    fun change(day: Long, f: (Day) -> Day): Stats = copy(days = days + (day to f(days[day] ?: Day())))
}

const val OWN_SCENE = "own"
const val FOREST_SCENE = "forest"
const val HUT_SCENE = "hut"
const val STAIRS_SCENE = "stairs"
const val RAVENS_SCENE = "ravens"
const val MILL_SCENE = "mill"

/** Виды по порядку полян: у первой лес, у второй избушка и так далее. */
val SCENES = listOf(FOREST_SCENE, HUT_SCENE, STAIRS_SCENE, RAVENS_SCENE, MILL_SCENE)

@Serializable
data class GameState(
    /** Номер и название поляны. */
    val id: Int = 1,
    val name: String = "",
    /** Вид поляны: один из [SCENES] или своя картинка [OWN_SCENE]. Пусто — ещё не выбирали, см. [look]. */
    val scene: String = "",
    /** Временами наплывает туман. */
    val fog: Boolean = true,
    val pumpkins: List<Pumpkin> = emptyList(),
    /** Повторяющиеся дела, пока поляна пустая: вернутся с новой сессией. */
    val kept: List<Pumpkin> = emptyList(),
    val summaryShown: Boolean = false,
    val goalMin: Int = 0,
    /** Долгая цель: считается только время, когда тыква в работе, и переживает новую сессию. */
    val goalByWork: Boolean = false,
    val goalBaseMs: Long = 0,
    /** null — цель на паузе. */
    val goalSince: Long? = null,
    /** Цель достигнута, ждём ответа: сколько минут было. */
    val goalReached: Int = 0,
    val alarmAt: Long? = null,
    val alarmRang: Boolean = false,
    val pomoMs: Long = 0,
    val breakUntil: Long? = null,
    val breakOver: Boolean = false,
    /** Тыквы, которые помидоро поставил на паузу. */
    val resumeIds: List<Int> = emptyList(),
    val stats: Stats = Stats(),
    /** До какого момента всё посчитано. */
    val at: Long = 0,
    val boot: Int = 0,
) {
    val anyRunning: Boolean get() = pumpkins.any { it.running }
    val doneCount: Int get() = pumpkins.count { it.popped }
    val allPopped: Boolean get() = pumpkins.isNotEmpty() && pumpkins.all { it.popped }
    /** Пока человек не выбрал вид сам, у каждой поляны свой по порядку. */
    val look: String get() = scene.ifEmpty { SCENES[(id - 1).coerceIn(SCENES.indices)] }

    fun goalMs(now: Long): Long = goalBaseMs + when {
        goalSince == null -> 0
        goalByWork -> if (anyRunning) (now - at).coerceAtLeast(0) else 0
        else -> (now - goalSince).coerceAtLeast(0)
    }
    fun sessionMs(now: Long): Long = pumpkins.sumOf { it.ms(now) }
}

/** Настройки, от которых зависят правила. */
data class Rules(
    val pomodoro: Boolean = false,
    val workMin: Int = 25,
    val breakMin: Int = 5,
    /** Какая музыка сейчас играет (для «любимого трека»), null — тишина. */
    val track: String? = null,
)

enum class Signal { GOAL, ALARM, BREAK_START, BREAK_END, HOUR, REMIND }

object GameLogic {
    const val MAX = 36
    const val HOUR_MS = 3_600_000L
    const val CANDLE_MS = 25 * 60_000L

    fun dayOf(wall: Long, zone: ZoneId): Long = Instant.ofEpochMilli(wall).atZone(zone).toLocalDate().toEpochDay()

    /** Ближайшее событие, о котором надо подать сигнал. */
    fun next(s: GameState, r: Rules): Pair<Long, Signal>? = buildList {
        if (s.goalMin > 0 && s.goalSince != null) {
            if (!s.goalByWork) add(s.goalSince + s.goalMin * 60_000L - s.goalBaseMs to Signal.GOAL)
            else if (s.anyRunning) add(s.at + (s.goalMin * 60_000L - s.goalBaseMs).coerceAtLeast(0) to Signal.GOAL)
        }
        s.alarmAt?.let { add(it to Signal.ALARM) }
        s.breakUntil?.let { add(it to Signal.BREAK_END) }
        if (r.pomodoro && s.breakUntil == null && s.anyRunning) add(s.at + (r.workMin * 60_000L - s.pomoMs).coerceAtLeast(0) to Signal.BREAK_START)
        if ("hour_nonstop" !in s.stats.achieved) s.pumpkins.mapNotNull { it.runSince }.minOrNull()?.let { add(it + HOUR_MS to Signal.HOUR) }
    }.minByOrNull { it.first }

    /**
     * Проматываем время до [now]. События происходят ровно в свой момент, даже если приложение спало
     * и узнало о них позже. [wallOffset] = обычные часы минус [now].
     */
    fun advance(start: GameState, now: Long, wallOffset: Long, r: Rules, zone: ZoneId = ZoneId.systemDefault()): Pair<GameState, List<Signal>> {
        var s = start
        val out = mutableListOf<Signal>()
        while (true) {
            val (t, sig) = next(s, r) ?: break
            if (t > now) break
            s = accrue(s, t, wallOffset, r, zone)
            s = happen(s, t, sig, r)
            out += sig
        }
        return accrue(s, now, wallOffset, r, zone) to out
    }

    /** Что меняется на поляне, когда событие случилось. */
    fun happen(s: GameState, t: Long, sig: Signal, r: Rules): GameState = when (sig) {
        Signal.GOAL -> s.copy(goalReached = s.goalMin, goalBaseMs = 0, goalSince = null)
        Signal.ALARM -> s.copy(alarmAt = null, alarmRang = true)
        Signal.BREAK_START -> {
            val ids = s.pumpkins.filter { it.running }.map { it.id }
            s.copy(
                pumpkins = s.pumpkins.map { pause(it, maxOf(t, s.at)) }, pomoMs = 0,
                breakUntil = maxOf(t, s.at) + r.breakMin * 60_000L, breakOver = false, resumeIds = ids,
            )
        }
        Signal.BREAK_END -> s.copy(breakUntil = null, breakOver = true)
        Signal.HOUR -> s.copy(stats = s.stats.copy(achieved = s.stats.achieved + "hour_nonstop"))
        // напоминания идут по обычным часам, их ведёт Chores
        Signal.REMIND -> s
    }

    /** Прошло [d] мс: своё время поляны, помидоро и долгая цель. */
    fun own(s: GameState, d: Long, r: Rules): GameState = if (!s.anyRunning) s else s.copy(
        pomoMs = if (r.pomodoro) s.pomoMs + d else 0,
        goalBaseMs = if (s.goalByWork && s.goalSince != null) s.goalBaseMs + d else s.goalBaseMs,
    )

    /** Записываем в статистику время, пока хотя бы одна тыква в работе. Полночь делит его между днями. */
    private fun accrue(s: GameState, to: Long, wallOffset: Long, r: Rules, zone: ZoneId): GameState {
        val d = to - s.at
        if (d <= 0) return s
        return own(s, d, r).copy(at = to, stats = if (s.anyRunning) count(s.stats, s.at, to, wallOffset, r, zone) else s.stats)
    }

    /** Минуты с [start] до [to] в статистику по дням. */
    fun count(old: Stats, start: Long, to: Long, wallOffset: Long, r: Rules, zone: ZoneId): Stats {
        var stats = old
        var from = start
        while (from < to) {
            val date = Instant.ofEpochMilli(from + wallOffset).atZone(zone).toLocalDate()
            val midnight = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - wallOffset
            val till = minOf(to, maxOf(midnight, from + 1))
            stats = stats.change(date.toEpochDay()) { it.copy(ms = it.ms + (till - from)) }
            from = till
        }
        r.track?.let { stats = stats.copy(trackMs = stats.trackMs + (it to (stats.trackMs[it] ?: 0) + (to - start))) }
        return stats
    }

    fun pause(p: Pumpkin, now: Long): Pumpkin = if (p.runSince == null) p else p.copy(baseMs = p.ms(now), runSince = null)

    /** Телефон перезагрузили: часы начались с нуля. Останавливаем всё на последней сохранённой отметке. */
    fun afterReboot(s: GameState, now: Long, boot: Int): GameState = s.copy(
        pumpkins = s.pumpkins.map { pause(it, s.at) },
        goalBaseMs = s.goalMs(s.at), goalSince = if (s.goalByWork && s.goalSince != null) now else null,
        alarmAt = null, breakUntil = null, resumeIds = emptyList(), breakOver = false,
        at = now, boot = boot,
    )

    fun achievementsAfterPop(s: GameState, golden: Boolean, combo: Int, hour: Int, today: Long): Set<String> = buildSet {
        add("first_pop")
        if ((s.stats.days[today]?.popped ?: 0) >= 10) add("ten_today")
        if (hour < 5) add("night_shift")
        if (s.allPopped && s.pumpkins.size == MAX) add("marathon")
        if (golden) add("golden")
        if (s.stats.streak(today) >= 7) add("streak7")
        if (combo >= 3) add("combo")
    }

    fun swap(list: List<Pumpkin>, a: Int, b: Int): List<Pumpkin> {
        val i = list.indexOfFirst { it.id == a }
        val j = list.indexOfFirst { it.id == b }
        if (i < 0 || j < 0 || i == j) return list
        return list.toMutableList().apply { val x = this[i]; this[i] = this[j]; this[j] = x }
    }

    fun hms(ms: Long): String {
        val s = ms / 1000
        return "%02d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60)
    }

    /** 04:09, а после часа 1:04:09. */
    fun short(ms: Long): String {
        val s = ms / 1000
        return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
    }
}
