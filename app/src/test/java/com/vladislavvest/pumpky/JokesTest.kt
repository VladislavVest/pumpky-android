package com.vladislavvest.pumpky

import com.vladislavvest.pumpky.data.Day
import com.vladislavvest.pumpky.data.Jokes
import com.vladislavvest.pumpky.data.Paper
import com.vladislavvest.pumpky.data.Stats
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JokesTest {
    private val PAIRS = setOf(Jokes.Kind.TALK, Jokes.Kind.COURT, Jokes.Kind.GOSSIP, Jokes.Kind.SPILL, Jokes.Kind.QUARREL, Jokes.Kind.RAIN, Jokes.Kind.NEWYEAR)
    private val SHORT = setOf(Jokes.Kind.TUG, Jokes.Kind.SPILL, Jokes.Kind.CROWN, Jokes.Kind.QUARREL, Jokes.Kind.EYE, Jokes.Kind.RAIN, Jokes.Kind.NEWYEAR)
    private val all = Jokes.split("один\nдва\n+ три\n+ четыре\nпять\n\nшесть\n", blocks = false)

    @Test fun `круг без повторов, продолжения идут подряд`() {
        assertEquals(listOf("один"), all[0]); assertEquals(listOf("два", "три", "четыре"), all[1])
        repeat(50) { seed ->
            val rnd = Random(seed); var seen = emptyList<String>(); val told = mutableListOf<String>()
            repeat(6) { Jokes.pick(all, seen, rnd).let { (j, s) -> told += j; seen = s } }
            assertEquals(all.flatten().toSet(), told.toSet())
            val two = told.indexOf("два")
            assertEquals(listOf("два", "три", "четыре"), told.subList(two, two + 3))
            // новый круг не начинается с последней
            assertNotEquals(told.last(), Jokes.pick(all, seen, rnd).first)
        }
    }

    @Test fun `вычеркнутые шутки круг не сбивают`() {
        val seen = listOf("нет такой", "один", "шесть").map(Jokes::id)
        val (j, s) = Jokes.pick(all, seen, Random(1)); assertTrue(j == "два" || j == "пять"); assertEquals(3, s.size)
    }

    @Test fun `в файлах нет пустых разделов и повторов`() {
        val items = mutableListOf<List<Int>>()
        for (k in Jokes.Kind.entries) for (l in listOf("ru", "en")) {
            val list = Jokes.split(File("src/main/assets/jokes/${k.name.lowercase()}.$l.txt").readText(), blocks = k == Jokes.Kind.RAVEN).flatten()
            assertTrue("$k $l", list.size >= if (k in SHORT) 16 else 39); assertEquals("$k $l", list.size, list.map(Jokes::id).toSet().size)
            if (k == Jokes.Kind.SIGN) assertTrue(list.all { it.split(" | ").size == 2 })
            if (k in PAIRS) assertTrue("$k $l", list.all { it.split(" | ").size in 2..5 })
            if (k == Jokes.Kind.NEST) { items += list.map(com.vladislavvest.pumpky.ui.RavensScene::itemOf); assertEquals((0..15).toSet(), items.last().toSet()) }
            if (k == Jokes.Kind.PAPER) assertTrue(list.all { ". " in it } && list.map { it.substringBefore('.') }.toSet().size >= 3)
        }
        assertEquals("на двух языках в гнезде одно и то же", items[0], items[1])
    }

    @Test fun `с редкой шуток не 666`() {
        val all = Jokes.Kind.entries.sumOf { k -> Jokes.split(File("src/main/assets/jokes/${k.name.lowercase()}.ru.txt").readText(), blocks = k == Jokes.Kind.RAVEN).flatten().size } + 1
        assertTrue("$all", all >= 1000 && all != 666)
        println("Шуток: $all")
    }

    @Test fun `газета считает только свою неделю`() {
        val day = LocalDate.of(2026, 12, 24).toEpochDay(); val week = Paper.week(day)
        assertEquals(DayOfWeek.MONDAY, LocalDate.ofEpochDay(Paper.monday(week)).dayOfWeek); assertEquals(week, Paper.week(Paper.monday(week) + 6)); assertEquals(week + 1, Paper.week(Paper.monday(week) + 7))
        val stats = Stats(days = mapOf(day to Day(popped = 3, ms = 60_000), day - 1 to Day(popped = 5, ms = 1), day - 7 to Day(popped = 40, ms = 9)), counts = mapOf("hog" to 7, "pet" to 2))
        val p = Paper.of(stats, week, mapOf("hog" to 5, "pet" to 2), 4) { listOf("a") }!!
        assertEquals(8, p.popped); assertEquals(day - 1, p.best); assertEquals(mapOf("hog" to 2), p.events); assertEquals(60_001, p.ms)
        assertNull(Paper.of(stats, week + 1, emptyMap(), 5) { emptyList() })
        assertEquals(listOf("тыква", "тыквы", "тыкв", "тыкв", "тыква"), listOf(1, 22, 5, 11, 101).map { Paper.plural(it, "тыква", "тыквы", "тыкв") })
    }
}
