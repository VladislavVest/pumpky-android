package com.vladislavvest.pumpky

import com.vladislavvest.pumpky.data.GameLogic
import com.vladislavvest.pumpky.data.GameState
import com.vladislavvest.pumpky.data.Pumpkin
import com.vladislavvest.pumpky.data.Rules
import com.vladislavvest.pumpky.data.Signal
import com.vladislavvest.pumpky.data.Stats
import com.vladislavvest.pumpky.data.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class WorldTest {
    private val min = 60_000L
    private val hour = 60 * min
    private fun run(id: Int, since: Long = 0) = Pumpkin(id = id, runSince = since)
    private fun World.go(to: Long, r: Rules = Rules()) = World.advance(this, to, 0, r, ZoneOffset.UTC)
    private fun World.dayMs() = stats.days.values.sumOf { it.ms }

    @Test fun timersRunEverywhereAndStatsCountOnce() {
        val w = World(listOf(GameState(id = 1, pumpkins = listOf(run(1))), GameState(id = 2, pumpkins = listOf(run(1)))))
        val (a, _) = w.go(30 * min)
        val (b, _) = a.copy(current = 2).go(50 * min)
        assertEquals(50 * min, b.view(1).pumpkins[0].ms(50 * min))
        assertEquals(50 * min, b.view(2).pumpkins[0].ms(50 * min))
        assertEquals(50 * min, b.dayMs())
    }

    @Test fun closedGladeSignalsAndOpenOneIsUntouched() {
        val open = GameState(id = 1, pumpkins = listOf(run(1)))
        val w = World(listOf(open, GameState(id = 2, goalMin = 10, goalSince = 0)))
        val (a, ev) = w.go(11 * min)
        assertEquals(listOf(Signal.GOAL to 2), ev.map { it.signal to it.glade })
        assertEquals(10 * min, ev[0].at)
        assertEquals(10, a.view(2).goalReached)
        assertEquals(0, a.view(1).goalReached)
        assertTrue(a.view(1).anyRunning)
    }

    @Test fun breakPausesOnlyItsGlade() {
        val w = World(listOf(GameState(id = 1, pumpkins = listOf(run(1))), GameState(id = 2, pumpkins = listOf(run(1, 10 * min))), GameState(id = 3)), at = 0)
        val r = Rules(pomodoro = true, workMin = 25, breakMin = 5)
        val s = w.copy(glades = w.glades.map { if (it.id == 1) it.copy(pomoMs = 15 * min) else it })
        val (a, ev) = s.go(11 * min, r)
        assertEquals(listOf(Signal.BREAK_START to 1), ev.map { it.signal to it.glade })
        assertTrue(!a.view(1).anyRunning && a.view(2).anyRunning)
    }

    @Test fun longGoalCountsOnlyWork() {
        val w = World(listOf(GameState(id = 1, goalMin = 120, goalByWork = true, goalSince = 0)))
        val (idle, none) = w.go(5 * hour)
        assertTrue(none.isEmpty())
        assertEquals(0L, idle.view().goalMs(5 * hour))
        assertNull(World.next(idle, Rules()))
        val busy = idle.put(idle.view().copy(pumpkins = listOf(run(1, 5 * hour))))
        assertEquals(30 * min, busy.view().goalMs(5 * hour + 30 * min))
        val (done, ev) = busy.go(8 * hour)
        assertEquals(7 * hour, ev.first { it.signal == Signal.GOAL }.at)
        assertEquals(120, done.view().goalReached)
    }

    @Test fun timerSurvivesReboot() {
        val wall = 1_800_000_000_000L
        val (w, _) = World(listOf(GameState(id = 1)), alarmAt = 40 * min).run { World.advance(this, 10 * min, wall - 10 * min, Rules()) }
        // выключили за 30 минут до сигнала, включили через 20
        assertEquals(5_000 + 10 * min, World.afterReboot(w, 5_000, 7, wall + 20 * min).alarmAt)
        // чуть опоздали: звонит сразу, на полдня: уже незачем
        assertEquals(5_000L, World.afterReboot(w, 5_000, 7, wall + 50 * min).alarmAt)
        assertNull(World.afterReboot(w, 5_000, 7, wall + 720 * min).alarmAt)
        assertNull(World.afterReboot(w, 5_000, 7).alarmAt)
    }

    @Test fun longGoalSurvivesReboot() {
        val w = World(listOf(GameState(id = 1, goalMin = 600, goalByWork = true, goalSince = 0, pumpkins = listOf(run(1))), GameState(id = 2, pumpkins = listOf(run(1)))))
        val a = World.afterReboot(w.go(hour).first, 5_000, 7)
        assertTrue(!a.anyRunning)
        assertEquals(hour, a.view(1).goalMs(5_000))
        assertTrue(a.view(1).goalSince != null)
        assertEquals(hour, a.view(2).pumpkins[0].ms(5_000))
        assertEquals(hour, a.dayMs())
        assertEquals(7, a.boot)
    }

    @Test fun oldSaveBecomesFirstGlade() {
        val old = GameState(pumpkins = listOf(run(1), Pumpkin(id = 2)), goalMin = 60, goalSince = 0, stats = Stats(achieved = setOf("hour_nonstop")), alarmAt = 99 * min, at = 5, boot = 3)
        assertEquals(old, World.of(old).view())
    }

    @Test fun sharedAlarmRingsOnce() {
        val w = World(listOf(GameState(id = 1), GameState(id = 2)), alarmAt = min)
        val (a, ev) = w.go(2 * min)
        assertEquals(1, ev.size)
        assertTrue(a.alarmRang && a.alarmAt == null)
    }

    @Test fun sameAsSingleGarden() {
        val s = GameState(pumpkins = listOf(run(1)), goalMin = 30, goalSince = 0)
        val r = Rules(pomodoro = true, workMin = 25, breakMin = 5)
        val (one, sig) = GameLogic.advance(s, 70 * min, 0, r, ZoneOffset.UTC)
        val (w, ev) = World.of(s).go(70 * min, r)
        assertEquals(one, w.view()); assertEquals(sig, ev.map { it.signal })
    }

    @Test fun movingKeepsEverythingButOrder() {
        val w = World(listOf(GameState(id = 1, pumpkins = listOf(run(1))), GameState(id = 2, name = "б"), GameState(id = 4, goalMin = 30, goalSince = 0)), current = 2, alarmAt = 9 * min)
        val m = w.move(1, 2)
        assertEquals(listOf(2, 4, 1), m.glades.map { it.id }); assertEquals(2, m.current); assertEquals(w.alarmAt, m.alarmAt)
        assertEquals(w.glades.toSet(), m.glades.toSet()); assertEquals("forest", m.glades.last().look)
        assertEquals(listOf(4, 2, 1), m.move(4, 0).glades.map { it.id }); assertEquals(m, m.move(9, 0)); assertEquals(listOf(4, 1, 2), m.move(2, 99).glades.map { it.id })
        assertEquals(5 * min, m.go(5 * min).first.view(1).pumpkins[0].ms(5 * min))
    }

    @Test fun everyGladeHasItsOwnLook() {
        assertEquals(listOf("forest", "hut", "stairs", "ravens", "mill"), (1..World.MAX).map { GameState(id = it).look })
        assertEquals("mill", GameState(id = 1, scene = "mill").look)
        assertEquals("own", GameState(id = 2, scene = "own").look)
    }
}
