package com.vladislavvest.pumpky

import com.vladislavvest.pumpky.data.Backup
import com.vladislavvest.pumpky.data.Day
import com.vladislavvest.pumpky.data.GameState
import com.vladislavvest.pumpky.data.Pumpkin
import com.vladislavvest.pumpky.data.Stats
import com.vladislavvest.pumpky.data.Support
import com.vladislavvest.pumpky.data.World
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private val world = World(
        listOf(GameState(id = 1, pumpkins = listOf(Pumpkin(1, title = "Чай"), Pumpkin(2))), GameState(id = 3, name = "Учёба", goalMin = 600, goalByWork = true)), current = 3,
        stats = Stats(days = mapOf(20_000L to Day(60_000, 4)), achieved = setOf("combo")), at = 555, boot = 7,
    )
    private val file = Backup(Backup.APP, Backup.FORMAT, "0.1.0", 1_000, world, mapOf("rain" to JsonPrimitive(40), "skin" to JsonPrimitive("moss")))

    @Test fun `сохранили и прочитали то же самое`() = assertEquals(file, Backup.read(file.write()))

    @Test fun `чужой и испорченный файл не берём`() {
        assertNull(Backup.read("")); assertNull(Backup.read("{}")); assertNull(Backup.read("привет"))
        assertNull(Backup.read(file.write().dropLast(20)))
        assertNull(Backup.read(file.copy(app = "другое").write()))
        assertNull(Backup.read(file.copy(format = 99).write()))
        assertNull(Backup.read(file.copy(world = world.copy(glades = emptyList())).write()))
    }

    @Test fun `лишнее и повторы отсекаем`() {
        val many = world.copy(glades = List(9) { GameState(id = it / 2, pumpkins = List(80) { n -> Pumpkin(n) }) }, current = 42)
        val b = Backup.read(file.copy(world = many).write())!!
        assertEquals(listOf(1, 2, 3, 4), b.world.glades.map { it.id })
        assertEquals(36, b.world.glades[0].pumpkins.size)
        assertEquals(1, b.world.current)
    }

    @Test fun `о поддержке спрашиваем не сразу и не больше двух раз`() {
        assertFalse(Support.due(0, 14, 100, 0, 200))
        assertFalse(Support.due(0, 40, 100, 0, 101))
        assertTrue(Support.due(0, 15, 100, 0, 102))
        assertFalse(Support.due(Support.LATER, 90, 100, 102, 115))
        assertTrue(Support.due(Support.LATER, 90, 100, 102, 116))
        assertFalse(Support.due(Support.NEVER, 900, 100, 102, 900))
    }
}
