package com.vladislavvest.pumpky

import com.vladislavvest.pumpky.data.Feats
import com.vladislavvest.pumpky.data.HUT_SCENE
import com.vladislavvest.pumpky.data.Hints
import com.vladislavvest.pumpky.data.RAVENS_SCENE
import com.vladislavvest.pumpky.data.Stats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HintsTest {
    @Test fun `сначала здешнее, найденное не подсказывает, подряд не повторяет`() {
        val stats = Stats(counts = mapOf("nest" to 1), achieved = setOf("ravens_fly"))
        repeat(200) { seed ->
            val rnd = Random(seed); val seen = mutableListOf<String>()
            repeat(6) { val h = Hints.pick(stats, RAVENS_SCENE, seen, rnd)!!; assertNotEquals(seen.lastOrNull(), h.key); assertTrue(h.key != "nest" && h.key != "ravens_fly"); if (it == 0) assertTrue(RAVENS_SCENE in h.looks); seen += h.key }
        }
    }

    @Test fun `загадки редко, а когда всё найдено, молчит`() {
        val rnd = Random(3); val n = (1..2000).count { Hints.pick(Stats(), HUT_SCENE, emptyList(), rnd)!!.riddle }
        assertTrue("$n", n in 300..500)
        assertNull(Hints.pick(Stats(achieved = Hints.ALL.map { it.key }.toSet()), HUT_SCENE, emptyList()))
        assertEquals(Hints.ALL.size, Hints.ALL.map { it.key }.toSet().size)
        assertTrue(Hints.ALL.filter { it.riddle }.all { it.key in Feats.SECRET })
    }
}
