package com.vladislavvest.pumpky

import com.vladislavvest.pumpky.update.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test fun versions() {
        assertTrue(Updater.isNewer("0.1.1", "0.1.0"))
        assertTrue(Updater.isNewer("v0.2.0", "0.1.9"))
        assertFalse(Updater.isNewer("0.1.0", "0.1.0"))
        assertFalse(Updater.isNewer("0.1.0", "0.1.1"))
    }

    @Test fun testBuildUpdatesToRelease() {
        assertTrue(Updater.isNewer("0.1.0", "0.1.0-test3"))
        assertTrue(Updater.isNewer("0.1.1", "0.1.0-test16"))
        assertTrue(Updater.isNewer("0.1.1", "0.1.1-test17"))
        assertFalse(Updater.isNewer("0.1.0", "0.2.0-test1"))
    }

    @Test fun notesAreNotCut() {
        val long = "x".repeat(400)
        val body = "Шапка\n\n## ✨ Что нового\n- **Раз**: $long\n- Два\n\n## Что умеет\n- Три"
        assertEquals("• Раз: $long\n• Два", Updater.shortNotes(body))
    }

    @Test fun `спойлеры в окно обновления не попадают`() {
        assertEquals("• Шутки", Updater.shortNotes("## Что нового\n- Шутки\n\n<details>\n<summary>Спойлеры</summary>\n- Нажми на луну\n</details>"))
        assertEquals("• Лес", Updater.shortNotes("Лес\n<details><summary>Спойлеры</summary>\nсекрет</details>"))
    }
}
