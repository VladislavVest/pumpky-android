package com.vladislavvest.pumpky.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/**
 * Достижения. Всё, что можно посчитать по статистике, считается по ней: накопленное раньше тоже идёт в зачёт.
 * Остальное ([Stats.counts], [Stats.ghosts]) копится и переживает перезапуск.
 */
object Feats {
    /** Дела. */
    val WORK = listOf(
        "first_pop", "ten_today", "pops100", "pops1000", "combo", "golden", "marathon", "hour_nonstop", "hours100",
        "streak7", "streak30", "early_bird", "night_shift", "all_glades", "long_goal", "repeat7", "reminded", "cobweb",
    )
    val FOREST = listOf("bolts50", "flies10", "pets100", "elements", "ghosts6", "fogs5", "all_secrets")
    val HOLIDAYS = listOf("halloween", "new_year", "salute", "birthday")
    /** Пасхалки, которые можно найти в лесу в любой день. */
    val EGGS = listOf(
        "ghost", "cat_ghost", "hut_eyes", "hut_dance", "stairs_guest", "ravens_fly", "ravens_gaze", "raven_king", "crowbox_hello", "mill_shadow", "mill_steps",
        "mouse", "tree_eye", "star",
    )
    /** Пока не открыты, видны только как «???». */
    val SECRET = EGGS + listOf("idle", "undo10", "oops", "owl3", "black_cat", "full_moon", "joke667")
    val ALL = WORK + FOREST + HOLIDAYS + SECRET

    /** Зависят от календаря или большой удачи. Для золотого кота не нужны, иначе ждать пришлось бы год. */
    val RARE = HOLIDAYS + listOf("black_cat", "full_moon", "joke667")
    /** Награда за всё остальное. Остаётся навсегда, даже если потом добавятся новые достижения. */
    const val GOLD_CAT = "gold_cat"

    /** Шесть призраков, которых можно встретить. */
    val GHOSTS = setOf("SHROUD", "LADY", "BOY", "KNIGHT", "MONK", "CAT")
    const val LONG_GOAL_MIN = 20 * 60
    const val IDLE_MS = 10 * 60_000L

    /** На скольких видах полян видели туман. */
    private fun fogs(s: Stats) = SCENES.count { s.count("fog_$it") > 0 }
    const val ROCKETS = 10
    const val ROW = 7

    /** Сколько ещё до золотого кота. */
    fun left(s: Stats): Int = (ALL - RARE.toSet()).count { it !in s.achieved }

    /** Счётчик и цель для достижений, которые копятся. */
    fun progress(key: String, w: World): Pair<Int, Int>? = when (key) {
        "pops100" -> w.stats.allPopped to 100
        "pops1000" -> w.stats.allPopped to 1000
        "hours100" -> (w.stats.allMs / GameLogic.HOUR_MS).toInt() to 100
        "streak30" -> w.stats.bestStreak to 30
        "all_glades" -> w.glades.count { it.pumpkins.isNotEmpty() } to World.MAX
        "bolts50" -> w.stats.count("bolt") to 50
        "pets100" -> w.stats.count("pet") to 100
        "ghosts6" -> w.stats.ghosts.count { it in GHOSTS } to GHOSTS.size
        "all_secrets" -> EGGS.count { it in w.stats.achieved } to EGGS.size
        "fogs5" -> fogs(w.stats) to SCENES.size
        "salute" -> w.stats.count("rocket") to ROCKETS
        "repeat7" -> (w.glades.flatMap { it.pumpkins + it.kept }.maxOfOrNull { it.row } ?: 0) to ROW
        "undo10" -> w.stats.count("undo") to 10
        else -> null
    }

    /** Что уже заслужено, судя по накопленному. */
    fun earned(w: World): Set<String> = ALL.filterTo(mutableSetOf()) { k -> progress(k, w)?.let { it.first >= it.second } == true }

    /** Всё, что зависит от времени, когда лопнули тыкву. */
    fun onPop(at: LocalDateTime): Set<String> = buildSet {
        val d = at.toLocalDate()
        if (at.hour in 5..6) add("early_bird")
        if (at.hour == 3) add("owl3")
        if (d.monthValue == 10 && d.dayOfMonth == 31) add("halloween")
        if ((d.monthValue == 12 && d.dayOfMonth == 31 && at.hour >= 22) || (d.dayOfYear == 1 && at.hour < 5)) add("new_year")
    }

    /** Просто зашли в лес в особый день. */
    fun onVisit(date: LocalDate, wall: Long): Set<String> = buildSet {
        if (date.monthValue == 12 && date.dayOfMonth == 24) add("birthday")
        if (fullMoon(wall)) add("full_moon")
    }

    fun blackCatDay(d: LocalDate): Boolean = d.dayOfMonth == 13 && d.dayOfWeek == DayOfWeek.FRIDAY

    /** Настоящее полнолуние: до самой полной луны или после неё меньше 18 часов. */
    fun fullMoon(wall: Long): Boolean {
        val days = (wall - EPOCH) / 86_400_000.0
        val k = floor(days / MONTH)
        return (-1..1).any { abs(fullMoonAt(k + it + 0.5) - days) < 0.75 }
    }

    /** Сколько дней прошло от прошлого полнолуния и сколько осталось до следующего. */
    fun fullMoons(wall: Long): Pair<Double, Double> {
        val days = (wall - EPOCH) / 86_400_000.0
        val k = floor(days / MONTH)
        val all = (-2..2).map { fullMoonAt(k + it + 0.5) }
        return days - all.last { it <= days } to all.first { it > days } - days
    }

    /** Момент полнолуния в днях от новолуния 6 января 2000 года (Meeus, главные поправки). */
    private fun fullMoonAt(k: Double): Double {
        fun rad(d: Double) = d * PI / 180
        val sun = rad(2.5534 + 29.10535670 * k)
        val moon = rad(201.5643 + 385.81693528 * k)
        val node = rad(160.7108 + 390.67050284 * k)
        return MONTH * k - 0.40614 * sin(moon) + 0.17302 * sin(sun) + 0.01614 * sin(2 * moon) + 0.01043 * sin(2 * node)
    }

    private const val MONTH = 29.530588861
    private val EPOCH = Instant.from(LocalDateTime.of(2000, 1, 6, 14, 20).atOffset(ZoneOffset.UTC)).toEpochMilli()
}
