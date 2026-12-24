package com.vladislavvest.pumpky

import com.vladislavvest.pumpky.data.Day
import com.vladislavvest.pumpky.data.Feats
import com.vladislavvest.pumpky.data.GameState
import com.vladislavvest.pumpky.data.Pumpkin
import com.vladislavvest.pumpky.data.Stats
import com.vladislavvest.pumpky.data.World
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

class FeatsTest {
    private fun at(s: String) = Instant.parse(s).toEpochMilli()

    @Test fun oldStatisticsCount() {
        // 34 дня подряд, по 3 тыквы и 3 часа: сотня тыкв, 100 часов и месяц уже есть
        val days = (100L until 134L).associateWith { Day(ms = 3 * 3_600_000L, popped = 3) }
        assertEquals(setOf("pops100", "hours100", "streak30"), Feats.earned(World(stats = Stats(days = days))))
    }

    @Test fun brokenStreakIsNotAMonth() {
        val days = ((0L until 29L) + (30L until 59L)).associateWith { Day(popped = 1) }
        assertEquals(29, Stats(days = days).bestStreak)
        assertFalse("streak30" in Feats.earned(World(stats = Stats(days = days))))
    }

    @Test fun countersSurviveRestart() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
        val s = Stats(counts = mapOf("pet" to 100, "bolt" to 49), ghosts = setOf("A", "B", "C", "D", "E", "F"))
        val back = json.decodeFromString<World>(json.encodeToString(World(stats = s)))
        assertEquals(setOf("pets100", "ghosts6"), Feats.earned(back))
    }

    @Test fun fiveGladesNeedTasks() {
        val g = (1..5).map { GameState(id = it, pumpkins = listOf(Pumpkin(1))) }
        assertTrue("all_glades" in Feats.earned(World(glades = g)))
        assertFalse("all_glades" in Feats.earned(World(glades = g.dropLast(1) + GameState(id = 5))))
    }

    @Test fun goldenCatSkipsRareOnes() {
        val s = Stats(achieved = Feats.ALL.toSet() - Feats.RARE.toSet())
        assertEquals(0, Feats.left(s))
        assertEquals(1, Feats.left(s.copy(achieved = s.achieved - "oops")))
    }

    @Test fun everyAchievementHasItsOwnText() {
        assertEquals(Feats.ALL.size, Feats.ALL.toSet().size)
        assertEquals(Feats.ALL.size, Feats.ALL.map { achievementText(it).first }.toSet().size)
    }

    @Test fun popTimes() {
        assertEquals(setOf("early_bird"), Feats.onPop(LocalDateTime.of(2026, 5, 5, 6, 59)))
        assertEquals(emptySet<String>(), Feats.onPop(LocalDateTime.of(2026, 5, 5, 7, 0)))
        assertEquals(setOf("owl3"), Feats.onPop(LocalDateTime.of(2026, 5, 5, 3, 10)))
        assertEquals(setOf("halloween"), Feats.onPop(LocalDateTime.of(2026, 10, 31, 12, 0)))
        assertEquals(setOf("new_year"), Feats.onPop(LocalDateTime.of(2026, 12, 31, 23, 59)))
        assertEquals(setOf("new_year"), Feats.onPop(LocalDateTime.of(2027, 1, 1, 0, 1)))
        assertEquals(emptySet<String>(), Feats.onPop(LocalDateTime.of(2026, 12, 31, 12, 0)))
    }

    @Test fun realFullMoons() {
        // известные полнолуния (UTC)
        listOf("2025-01-13T22:27:00Z", "2025-10-07T03:48:00Z", "2026-01-03T10:03:00Z", "2026-12-24T01:28:00Z").forEach {
            assertTrue(it, Feats.fullMoon(at(it)))
            assertTrue(it, Feats.fullMoon(at(it) + 17 * 3_600_000L))
            assertTrue(it, Feats.fullMoon(at(it) - 17 * 3_600_000L))
            assertFalse(it, Feats.fullMoon(at(it) + 20 * 3_600_000L))
            assertFalse(it, Feats.fullMoon(at(it) - 20 * 3_600_000L))
        }
        // такие ночи бывают примерно раз в месяц
        assertEquals(12.4, (0 until 3650).count { Feats.fullMoon(at("2026-01-01T00:00:00Z") + it * 86_400_000L) } / 10.0 / 1.5, 0.6)
    }

    @Test fun fridayThe13th() {
        assertTrue(Feats.blackCatDay(LocalDate.of(2026, 11, 13)))
        assertFalse(Feats.blackCatDay(LocalDate.of(2026, 12, 13)))
    }
}
