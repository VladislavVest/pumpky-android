package com.vladislavvest.pumpky

import com.vladislavvest.pumpky.data.Chores
import com.vladislavvest.pumpky.data.GameState
import com.vladislavvest.pumpky.data.Pumpkin
import com.vladislavvest.pumpky.data.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ChoresTest {
    private val zone = ZoneId.of("Europe/Moscow")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
    private fun world(vararg p: Pumpkin) = World(listOf(GameState(pumpkins = p.toList())))
    private fun grow(w: World, now: String) = Chores.regrow(w, at(now), zone) { Pumpkin(it.id) }

    @Test fun dailyGrowsBackInTheMorning() {
        val done = Chores.popped(Pumpkin(3, "Зарядка", baseMs = 500, repeat = Chores.DAILY), at("2026-12-25T09:00"), zone).copy(popped = true, doneAt = at("2026-12-25T09:00"))
        assertTrue(grow(world(done), "2026-12-25T23:59").second.isEmpty())
        assertTrue(grow(world(done), "2026-12-26T03:59").second.isEmpty())
        val (w, out) = grow(world(done), "2026-12-26T04:01")
        val p = w.glades[0].pumpkins[0]
        assertEquals(1, out.size); assertFalse(p.popped); assertEquals("Зарядка", p.title); assertEquals(0L, p.baseMs); assertEquals(Chores.DAILY, p.repeat); assertEquals(3, p.id)
        // во второй раз расти нечему
        assertTrue(grow(w, "2026-12-26T05:00").second.isEmpty())
    }

    @Test fun lateNightCountsAsYesterday() {
        val done = Pumpkin(1, repeat = Chores.DAILY, popped = true, doneAt = at("2026-12-26T01:00"))
        assertEquals(1, grow(world(done), "2026-12-26T08:00").second.size)
    }

    @Test fun weekdaysSkipTheWeekend() {
        // 25 декабря 2026 — пятница
        val done = Pumpkin(1, repeat = Chores.WORKDAYS, popped = true, doneAt = at("2026-12-25T18:00"))
        assertTrue(grow(world(done), "2026-12-27T12:00").second.isEmpty())
        assertEquals(1, grow(world(done), "2026-12-28T09:00").second.size)
        // неделю не заходили — всё равно вырастет
        assertEquals(1, grow(world(done), "2027-01-08T09:00").second.size)
        assertTrue(grow(world(done.copy(repeat = 0)), "2027-01-08T09:00").second.isEmpty())
    }

    @Test fun onceRingsOnce() {
        val w = world(Pumpkin(1, "Маме", remindAt = at("2026-12-25T18:00"), remindMin = 18 * 60))
        assertTrue(Chores.ring(w, at("2026-12-25T17:59"), zone).second.isEmpty())
        val (r, out) = Chores.ring(w, at("2026-12-25T18:00"), zone)
        assertEquals(1, out.size); assertTrue(r.glades[0].pumpkins[0].rang); assertNull(r.glades[0].pumpkins[0].remindAt); assertEquals(-1, r.glades[0].pumpkins[0].remindMin)
        assertTrue(Chores.ring(r, at("2026-12-25T18:01"), zone).second.isEmpty())
    }

    @Test fun repeatingRingsNextDayAtTheAskedTimeEvenAfterSnooze() {
        val p = Pumpkin(1, "Зарядка", repeat = Chores.DAILY, remindMin = 8 * 60, remindAt = at("2026-12-25T08:10"))
        assertEquals(at("2026-12-26T08:00"), Chores.ring(world(p), at("2026-12-25T08:10"), zone).first.glades[0].pumpkins[0].remindAt)
        // лопнули раньше времени: сегодня уже не напоминаем
        assertEquals(at("2026-12-26T08:00"), Chores.popped(p, at("2026-12-25T06:00"), zone).remindAt)
        // телефон молчал неделю: звонит один раз
        val (r, out) = Chores.ring(world(p), at("2027-01-02T12:00"), zone)
        assertEquals(1, out.size); assertEquals(at("2027-01-03T08:00"), r.glades[0].pumpkins[0].remindAt)
    }

    @Test fun nightRemindersBelongToTheEvening() {
        assertEquals(at("2026-12-26T01:30"), Chores.nextRemind(Chores.DAILY, 90, at("2026-12-25T20:00"), zone))
        assertEquals(at("2026-12-28T09:00"), Chores.nextRemind(Chores.WORKDAYS, 540, at("2026-12-25T10:00"), zone))
        for (m in 1..127) for (min in listOf(0, 239, 240, 1439)) Chores.nextRemind(m, min, at("2026-12-25T12:00"), zone)!!.let { assertTrue("$m $min", it > at("2026-12-25T12:00") && it <= at("2027-01-02T12:00")) }
    }

    @Test fun poppedAndOldBackupsStaySilent() {
        val p = Pumpkin(1, "Маме", popped = true, remindAt = at("2026-12-25T18:00"), remindMin = 1080)
        assertTrue(Chores.ring(world(p), at("2026-12-25T19:00"), zone).second.isEmpty())
        val w = Chores.skipMissed(world(p.copy(popped = false)), at("2027-02-01T10:00"), zone)
        assertFalse(w.glades[0].pumpkins[0].rang); assertNull(w.glades[0].pumpkins[0].remindAt)
    }

    @Test fun onlyNamedIdleTasksGetDusty() {
        val now = at("2026-12-25T12:00"); val week = now - 7 * 86_400_000L
        val p = Pumpkin(1, "Отчёт", careAt = week)
        assertTrue(Chores.dust(p, now) > 0.5f)
        assertEquals(0f, Chores.dust(p.copy(careAt = week + 60_000), now)); assertEquals(0f, Chores.dust(p.copy(title = ""), now)); assertEquals(0f, Chores.dust(p.copy(popped = true), now))
        assertEquals(0f, Chores.dust(p.copy(runSince = 5), now)); assertEquals(0f, Chores.dust(p.copy(careAt = 0), now)); assertEquals(1f, Chores.dust(p.copy(careAt = now - 60 * 86_400_000L), now))
    }

    private fun row(mask: Int, vararg days: String): Int {
        var p = Pumpkin(1, "Зарядка", repeat = mask)
        for (d in days) p = Chores.popped(p, at("${d}T12:00"), zone).copy(popped = true, doneAt = at("${d}T12:00")).let { grow(world(it), "2027-03-01T12:00").first.glades[0].pumpkins[0] }
        return p.row
    }

    @Test fun rowCountsOnlyWithoutMisses() {
        assertEquals(7, row(Chores.DAILY, *(20..26).map { "2026-12-$it" }.toTypedArray()))
        // пропустил среду
        assertEquals(1, row(Chores.DAILY, "2026-12-21", "2026-12-22", "2026-12-24"))
        // выходные не в счёт, а пятничное дело в субботу ещё засчитывается
        assertEquals(3, row(Chores.WORKDAYS, "2026-12-24", "2026-12-26", "2026-12-28"))
        assertEquals(1, row(Chores.WORKDAYS, "2026-12-24", "2026-12-28"))
        assertEquals(0, row(0, "2026-12-24", "2026-12-25"))
    }
}
