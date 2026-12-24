package com.vladislavvest.pumpky

import com.vladislavvest.pumpky.ui.BELLS
import com.vladislavvest.pumpky.ui.BELL_GAP
import com.vladislavvest.pumpky.ui.Pranks
import com.vladislavvest.pumpky.ui.leadIcon
import com.vladislavvest.pumpky.ui.toll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PranksTest {
    @Test fun `лес узнаёт свои слова`() {
        assertEquals(Pranks.Word.BOO, Pranks.word(" Бу! "))
        assertEquals(Pranks.Word.CAT, Pranks.word("кот"))
        assertEquals(Pranks.Word.CROWBOX, Pranks.word("Crowbox"))
        assertNull(Pranks.word("Купить коту корм"))
        assertNull(Pranks.word(""))
    }

    @Test fun `луна вспыхивает на каждом из двенадцати ударов`() {
        repeat(BELLS) { assertTrue(toll(it * BELL_GAP + 0.15f) > 0.9f) }
        assertEquals(0f, toll(-1f)); assertEquals(0f, toll(BELLS * BELL_GAP + 2f))
    }

    @Test fun `смайлик в начале строки становится иконкой`() {
        assertEquals("🎃" to "Тыквы", leadIcon("🎃 Тыквы"))
        assertEquals("⚙" to "Меню", leadIcon("⚙️ Меню"))
        assertEquals(null to "Помидоро", leadIcon("Помидоро"))
        assertEquals(null to "© 2026 Vestimo Studio", leadIcon("© 2026 Vestimo Studio"))
    }
}
