package com.vladislavvest.pumpky.data

import kotlinx.serialization.Serializable
import java.time.ZoneId

/**
 * Все поляны сразу. У каждой свои тыквы, цель и перерывы, и таймеры идут на всех одновременно.
 * Общее у них одно: статистика с достижениями и таймер-будильник.
 */
@Serializable
data class World(
    val glades: List<GameState> = listOf(GameState()),
    val current: Int = 1,
    val stats: Stats = Stats(),
    val alarmAt: Long? = null,
    val alarmRang: Boolean = false,
    /** До какого момента всё посчитано. */
    val at: Long = 0,
    val boot: Int = 0,
    /** Который был час в момент [at]: по нему таймер находит себя после перезагрузки телефона. 0 — не знаем. */
    val wall: Long = 0,
    /** Последний выпуск «Лесной газеты» и не прочитан ли он ещё. */
    val paper: Paper? = null,
    val paperFresh: Boolean = false,
    /** Неделя, о которой пишем сейчас, и счётчики на её начало. */
    val paperWeek: Long = 0,
    val paperBase: Map<String, Int> = emptyMap(),
) {
    val anyRunning: Boolean get() = glades.any { it.anyRunning }
    fun move(id: Int, to: Int): World {
        val g = glades.firstOrNull { it.id == id } ?: return this
        return copy(glades = (glades - g).toMutableList().apply { add(to.coerceIn(0, size), g) })
    }
    fun has(id: Int): Boolean = glades.any { it.id == id }

    /** Поляна вместе с общими данными. */
    fun view(id: Int = current): GameState =
        (glades.firstOrNull { it.id == id } ?: glades.first()).copy(stats = stats, alarmAt = alarmAt, alarmRang = alarmRang, at = at, boot = boot)

    /** Положить изменённую поляну обратно: общее в общее, своё на место. */
    fun put(v: GameState): World = copy(
        glades = glades.map { if (it.id == v.id) v.alone() else it },
        stats = v.stats, alarmAt = v.alarmAt, alarmRang = v.alarmRang, at = v.at, boot = v.boot,
    )

    companion object {
        const val MAX = 5
        private const val LATE_MS = 3_600_000L
        private fun GameState.alone() = copy(stats = Stats(), alarmAt = null, alarmRang = false, at = 0, boot = 0)

        /** Поляна из первых версий, где она была одна. */
        fun of(old: GameState): World = World(listOf(old.copy(id = 1)), 1).put(old.copy(id = 1))

        /** Ближайшее событие на любой из полян. */
        fun next(w: World, r: Rules): Event? = (
            w.glades.mapNotNull { g -> GameLogic.next(w.view(g.id).copy(alarmAt = null), r)?.let { Event(it.first, it.second, g.id) } } +
                listOfNotNull(w.alarmAt?.let { Event(it, Signal.ALARM, w.current) })
            ).minByOrNull { it.at }

        /** То же, что [GameLogic.advance], но для всех полян: события идут по порядку, где бы ни случились. */
        fun advance(start: World, now: Long, wallOffset: Long, r: Rules, zone: ZoneId = ZoneId.systemDefault()): Pair<World, List<Event>> {
            var w = start
            val out = mutableListOf<Event>()
            while (true) {
                val e = next(w, r) ?: break
                if (e.at > now) break
                w = accrue(w, e.at, wallOffset, r, zone)
                w = w.put(GameLogic.happen(w.view(e.glade), e.at, e.signal, r))
                out += e
            }
            return accrue(w, now, wallOffset, r, zone).copy(wall = now + wallOffset) to out
        }

        /** На каждой поляне своё время идёт полностью, а в общей статистике одни и те же минуты считаются один раз. */
        private fun accrue(w: World, to: Long, wallOffset: Long, r: Rules, zone: ZoneId): World {
            val d = to - w.at
            if (d <= 0) return w
            return w.copy(
                glades = w.glades.map { GameLogic.own(it, d, r) },
                stats = if (w.anyRunning) GameLogic.count(w.stats, w.at, to, wallOffset, r, zone) else w.stats, at = to,
            )
        }

        /** Тыквы встают на паузу, а таймер звонит в своё время, [wall] — который час сейчас. Опоздали немного — звонит сразу, сильно — уже незачем. */
        fun afterReboot(w: World, now: Long, boot: Int, wall: Long = 0): World = w.copy(
            glades = w.glades.map { GameLogic.afterReboot(w.view(it.id), now, boot).alone() },
            alarmAt = w.alarmAt?.takeIf { w.wall > 0 && wall > 0 }?.let { it - w.at + w.wall - wall }?.takeIf { it > -LATE_MS }?.let { now + it.coerceAtLeast(0) },
            at = now, boot = boot, wall = wall,
        )
    }
}

/** Сигнал: когда, какой и с какой поляны. */
data class Event(val at: Long, val signal: Signal, val glade: Int)
