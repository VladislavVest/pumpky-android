package com.vladislavvest.pumpky

import com.vladislavvest.pumpky.data.Day
import com.vladislavvest.pumpky.data.GameLogic
import com.vladislavvest.pumpky.data.GameState
import com.vladislavvest.pumpky.data.Pumpkin
import com.vladislavvest.pumpky.data.Rules
import com.vladislavvest.pumpky.data.Signal
import com.vladislavvest.pumpky.data.Stats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class GameLogicTest {
    private val zone = ZoneId.of("Europe/Moscow")
    private val min = 60_000L
    private val noon = LocalDateTime.of(2026, 12, 24, 12, 0).atZone(zone).toInstant().toEpochMilli()
    private val today = LocalDate.of(2026, 12, 24).toEpochDay()

    private fun run(s: GameState, now: Long, rules: Rules = Rules(), wall: Long = noon) = GameLogic.advance(s, now, wall, rules, zone)

    @Test fun timerSurvivesLongSleep() {
        // запустили тыкву, приложение не просыпалось 47 минут
        val s = GameState(pumpkins = listOf(Pumpkin(1, baseMs = 3 * min, runSince = 0)))
        val (r, sig) = run(s, 47 * min)
        assertEquals(50 * min, r.pumpkins[0].ms(47 * min))
        assertEquals(47 * min, r.stats.days[today]!!.ms)
        assertTrue(sig.isEmpty())
    }

    @Test fun manySmallTicksEqualOneBig() {
        var s = GameState(pumpkins = listOf(Pumpkin(1, runSince = 0)))
        for (t in 250L..10 * min step 250L) s = run(s, t).first
        assertEquals(10 * min, s.stats.days[today]!!.ms)
        assertEquals(10 * min, s.pumpkins[0].ms(10 * min))
    }

    @Test fun twoPumpkinsAreOneFocusTime() {
        val s = GameState(pumpkins = listOf(Pumpkin(1, runSince = 0), Pumpkin(2, runSince = 0)))
        assertEquals(10 * min, run(s, 10 * min).first.stats.days[today]!!.ms)
    }

    @Test fun midnightSplitsDays() {
        val wall = LocalDateTime.of(2026, 12, 24, 23, 50).atZone(zone).toInstant().toEpochMilli()
        val (r, _) = run(GameState(pumpkins = listOf(Pumpkin(1, runSince = 0))), 30 * min, wall = wall)
        assertEquals(10 * min, r.stats.days[today]!!.ms)
        assertEquals(20 * min, r.stats.days[today + 1]!!.ms)
    }

    @Test fun goalFiresOnceAndWaits() {
        val s = GameState(pumpkins = listOf(Pumpkin(1)), goalMin = 30, goalSince = 0)
        assertEquals(30 * min to Signal.GOAL, GameLogic.next(s, Rules()))
        val (r, sig) = run(s, 200 * min)
        assertEquals(listOf(Signal.GOAL), sig)
        assertEquals(30, r.goalReached)
        assertNull(r.goalSince)
        assertTrue(run(r, 900 * min).second.isEmpty())
    }

    @Test fun pausedGoalKeepsTime() {
        val s = GameState(goalMin = 30, goalBaseMs = 12 * min, goalSince = null)
        assertNull(GameLogic.next(s, Rules()))
        assertEquals(12 * min, s.goalMs(99 * min))
        assertEquals(18 * min + 5, GameLogic.next(s.copy(goalSince = 5), Rules())!!.first)
    }

    @Test fun alarmRings() {
        val (r, sig) = run(GameState(alarmAt = 5 * min), 6 * min)
        assertEquals(listOf(Signal.ALARM), sig)
        assertTrue(r.alarmRang)
        assertNull(r.alarmAt)
    }

    @Test fun pomodoroStopsExactlyOnTime() {
        // телефон спал 26 минут: работа обрезана ровно на 25-й, перерыв идёт с этого момента
        val rules = Rules(pomodoro = true, workMin = 25, breakMin = 5)
        val s = GameState(pumpkins = listOf(Pumpkin(1, runSince = 0), Pumpkin(2)))
        val (r, sig) = run(s, 26 * min, rules)
        assertEquals(listOf(Signal.BREAK_START), sig)
        assertEquals(25 * min, r.pumpkins[0].baseMs)
        assertFalse(r.anyRunning)
        assertEquals(30 * min, r.breakUntil)
        assertEquals(listOf(1), r.resumeIds)
        val (e, sig2) = run(r, 31 * min, rules)
        assertEquals(listOf(Signal.BREAK_END), sig2)
        assertTrue(e.breakOver)
        assertEquals(25 * min, e.stats.days[today]!!.ms)
    }

    @Test fun hourAchievementOnce() {
        val (r, sig) = run(GameState(pumpkins = listOf(Pumpkin(1, runSince = 0))), 130 * min)
        assertEquals(listOf(Signal.HOUR), sig)
        assertTrue("hour_nonstop" in r.stats.achieved)
    }

    @Test fun rebootPausesAtLastSave() {
        val s = GameState(pumpkins = listOf(Pumpkin(1, runSince = 100 * min)), goalMin = 60, goalSince = 90 * min, alarmAt = 500 * min, at = 110 * min, boot = 1)
        val r = GameLogic.afterReboot(s, now = 2 * min, boot = 2)
        assertEquals(10 * min, r.pumpkins[0].ms(999 * min))
        assertEquals(20 * min, r.goalMs(999 * min))
        assertNull(r.alarmAt)
        assertEquals(2 * min, r.at)
    }

    @Test fun streak() {
        val d = Day(popped = 1)
        assertEquals(0, Stats().streak(today))
        assertEquals(3, Stats(days = mapOf(today to d, today - 1 to d, today - 2 to d, today - 4 to d)).streak(today))
        // сегодня ещё не лопали — серия жива
        assertEquals(2, Stats(days = mapOf(today - 1 to d, today - 2 to d)).streak(today))
        assertEquals(0, Stats(days = mapOf(today - 2 to d)).streak(today))
    }

    @Test fun achievements() {
        val all = GameState(pumpkins = List(36) { Pumpkin(it + 1, popped = true) }, stats = Stats(days = mapOf(today to Day(popped = 36))))
        assertEquals(setOf("first_pop", "ten_today", "night_shift", "marathon", "golden", "combo"), GameLogic.achievementsAfterPop(all, true, 3, 2, today))
        assertEquals(setOf("first_pop"), GameLogic.achievementsAfterPop(GameState(pumpkins = listOf(Pumpkin(1, popped = true), Pumpkin(2))), false, 1, 12, today))
    }

    @Test fun swapAndFormat() {
        val l = listOf(Pumpkin(1), Pumpkin(2), Pumpkin(3))
        assertEquals(listOf(3, 2, 1), GameLogic.swap(l, 1, 3).map { it.id })
        assertEquals(l, GameLogic.swap(l, 1, 9))
        assertEquals("04:09", GameLogic.short(249_999))
        assertEquals("1:00:05", GameLogic.short(3_605_000))
        assertEquals("01:00:05", GameLogic.hms(3_605_000))
    }
}
