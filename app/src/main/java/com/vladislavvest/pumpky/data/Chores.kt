package com.vladislavvest.pumpky.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Повторяющиеся дела, напоминания и забытые тыквы. Всё это живёт по обычным часам, а не по таймерам поляны.
 * Новый день начинается в четыре утра: зарядка, закрытая в час ночи, относится ко вчера.
 */
object Chores {
    const val DAILY = 0b1111111
    const val WORKDAYS = 0b0011111
    private const val DAWN = 4
    private const val DAY_MS = 86_400_000L
    /** Через столько дней тыква обрастает паутиной, а через столько она уже совсем старая. */
    const val DUSTY_DAYS = 7
    private const val OLD_DAYS = 21

    /** День дела для момента [wall]. */
    fun day(wall: Long, zone: ZoneId): Long = Instant.ofEpochMilli(wall).atZone(zone).toLocalDateTime().minusHours(DAWN.toLong()).toLocalDate().toEpochDay()

    fun on(mask: Int, day: Long): Boolean = mask shr (LocalDate.ofEpochDay(day).dayOfWeek.value - 1) and 1 == 1

    /** Ближайший день повтора не раньше [from]. */
    fun nextDay(mask: Int, from: Long): Long? = (from until from + 7).firstOrNull { on(mask, it) }

    /** Момент [min] (минуты от полуночи) в день дела [day]: час ночи — это уже следующее число. */
    fun moment(day: Long, min: Int, zone: ZoneId): Long =
        LocalDateTime.of(LocalDate.ofEpochDay(if (min < DAWN * 60) day + 1 else day), java.time.LocalTime.of(min / 60, min % 60)).atZone(zone).toInstant().toEpochMilli()

    /** Когда напомнить о повторяющемся деле в следующий раз, строго после [after] и не раньше дня [from]. */
    fun nextRemind(mask: Int, min: Int, after: Long, zone: ZoneId, from: Long = day(after, zone)): Long? {
        var d = nextDay(mask, from) ?: return null
        repeat(3) {
            val at = moment(d, min, zone)
            if (at > after) return at
            d = nextDay(mask, d + 1) ?: return null
        }
        return null
    }

    /** Лопнутое повторяющееся дело: в какой день оно вырастет снова. */
    fun back(p: Pumpkin, zone: ZoneId): Long? = p.doneAt?.takeIf { p.popped && p.repeat != 0 }?.let { nextDay(p.repeat, day(it, zone) + 1) }

    /** С прошлого раза не пропустили ни одного дня повтора. Опоздать на день, когда дела не было, можно. */
    private fun kept(p: Pumpkin, today: Long): Boolean {
        if (p.row == 0) return false
        val due = nextDay(p.repeat, p.rowDay + 1) ?: return false
        return due >= today || nextDay(p.repeat, due + 1)!! > today
    }

    /** Тыкву лопнули: одно напоминание больше не нужно, повторяющееся ждёт следующего дня. */
    fun popped(p: Pumpkin, wall: Long, zone: ZoneId): Pumpkin =
        p.copy(rang = false, row = if (p.repeat == 0) 0 else if (kept(p, day(wall, zone))) p.row + 1 else 1, rowDay = day(wall, zone), remindMin = if (p.repeat != 0) p.remindMin else -1,
            remindAt = if (p.repeat != 0 && p.remindMin >= 0) nextRemind(p.repeat, p.remindMin, wall, zone, day(wall, zone) + 1) else null)

    /** Настало утро: повторяющиеся дела вырастают заново. [fresh] сажает новую тыкву на место старой. Второе — что выросло на открытой поляне. */
    fun regrow(w: World, wall: Long, zone: ZoneId, fresh: (Pumpkin) -> Pumpkin): Pair<World, List<Pumpkin>> {
        val today = day(wall, zone)
        fun due(p: Pumpkin) = back(p, zone)?.let { it <= today } == true
        if (w.glades.none { g -> g.pumpkins.any(::due) || g.kept.any(::due) }) return w to emptyList()
        fun grow(p: Pumpkin) = if (due(p)) fresh(p).copy(title = p.title, repeat = p.repeat, remindAt = p.remindAt, remindMin = p.remindMin, careAt = wall, row = p.row, rowDay = p.rowDay) else p
        val out = w.glades.firstOrNull { it.id == w.current }?.pumpkins.orEmpty().filter(::due)
        return w.copy(glades = w.glades.map { g -> g.copy(pumpkins = g.pumpkins.map(::grow), kept = g.kept.map(::grow), summaryShown = g.summaryShown && g.pumpkins.none(::due)) }) to out
    }

    /** Ближайшее напоминание на всех полянах. */
    fun nextRemind(w: World): Long? = w.glades.flatMap { it.pumpkins + it.kept }.mapNotNull { it.remindAt }.minOrNull()

    class Ring(val glade: Int, val pumpkin: Pumpkin)

    /** Пора напомнить: отмечаем тыквы, а повторяющимся назначаем следующий раз. */
    fun ring(w: World, wall: Long, zone: ZoneId): Pair<World, List<Ring>> {
        if ((nextRemind(w) ?: return w to emptyList()) > wall) return w to emptyList()
        val out = mutableListOf<Ring>()
        fun one(g: GameState, p: Pumpkin): Pumpkin {
            if ((p.remindAt ?: return p) > wall) return p
            val next = if (p.repeat != 0 && p.remindMin >= 0) nextRemind(p.repeat, p.remindMin, wall, zone) else null
            // лопнутой напоминать не о чем
            return p.copy(remindAt = next, remindMin = if (next != null) p.remindMin else -1, rang = !p.popped).also { if (!p.popped) out += Ring(g.id, it) }
        }
        return w.copy(glades = w.glades.map { g -> g.copy(pumpkins = g.pumpkins.map { one(g, it) }, kept = g.kept.map { one(g, it) }) }) to out
    }

    /** Файл сохранения достали через месяц: прошедшие напоминания не звонят все разом. */
    fun skipMissed(w: World, wall: Long, zone: ZoneId): World = ring(w, wall, zone).first.let { v ->
        v.copy(glades = v.glades.map { g -> g.copy(pumpkins = g.pumpkins.map { it.copy(rang = false) }, kept = g.kept.map { it.copy(rang = false) }) })
    }

    /** Насколько тыква заросла: 0 — свежая, 1 — о ней забыли на три недели. Безымянные не в счёт: это запас, а не дело. */
    fun dust(p: Pumpkin, wall: Long): Float {
        if (p.popped || p.running || p.careAt <= 0 || p.title.isBlank()) return 0f
        val days = (wall - p.careAt) / DAY_MS.toFloat()
        return if (days < DUSTY_DAYS) 0f else (0.55f + 0.45f * (days - DUSTY_DAYS) / (OLD_DAYS - DUSTY_DAYS)).coerceAtMost(1f)
    }
}
