package com.vladislavvest.pumpky

import com.vladislavvest.pumpky.data.Moon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class MoonTest {
    private fun at(s: String) = Moon.at(Instant.parse(s).toEpochMilli())

    /** Настоящие даты: полнолуние 24.12.2026 01:28 UTC, новолуние 9.12.2026 00:52 UTC и 7.01.2027 20:24 UTC. */
    @Test fun phasesMatchTheSky() {
        assertTrue(at("2026-12-24T01:28:00Z").percent >= 99)
        assertTrue(at("2026-12-24T01:28:00Z").full)
        assertTrue(at("2026-12-09T00:52:00Z").percent <= 2)
        assertTrue(at("2027-01-07T20:24:00Z").percent <= 2)
        assertTrue(at("2026-12-17T05:43:00Z").let { it.growing && it.percent in 40..60 })
        assertTrue(at("2026-12-30T19:00:00Z").let { !it.growing && it.percent in 40..65 })
    }

    @Test fun phaseNeverJumps() {
        var last = at("2026-12-25T00:00:00Z")
        val start = Instant.parse("2026-12-25T00:00:00Z").toEpochMilli()
        for (h in 1..24 * 400) {
            val m = Moon.at(start + h * 3_600_000L)
            val step = (m.phase - last.phase + 1f) % 1f
            assertTrue("$h $step", step in 0.0005f..0.0025f)
            assertTrue(m.percent in 0..100 && m.toFull in 0f..30f)
            last = m
        }
    }

    @Test fun catSpeaksPlainly() {
        assertFalse(at("2026-12-28T12:00:00Z").growing)
        for (d in 0..29) for (n in 0..2) Moon.at(Instant.parse("2026-12-25T12:00:00Z").toEpochMilli() + d * 86_400_000L).let { m ->
            val s = m.meow(n); assertTrue(s, "${m.percent}%" in s && s.length < 130)
        }
        assertEquals(at("2027-01-15T12:00:00Z").meow(0), at("2027-01-15T12:00:00Z").meow(3))
    }
}
