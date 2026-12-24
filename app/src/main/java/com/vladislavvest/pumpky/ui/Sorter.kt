package com.vladislavvest.pumpky.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vladislavvest.pumpky.Game

/** Поляны меняют порядок перетаскиванием: вкладки по горизонтали, строки списка по вертикали. [gap] — просвет между ними в пикселях. */
class Sorter(private val game: Game, private val gap: Float) {
    /** Какую поляну сейчас тащат. */
    var held by mutableStateOf<Int?>(null); private set
    /** Насколько её сдвинули от места в ряду. */
    var shift by mutableFloatStateOf(0f); private set
    private val sizes = HashMap<Int, Int>()

    fun measured(id: Int, size: Int) { sizes[id] = size }

    fun take(id: Int) { held = id; shift = 0f }

    fun drag(by: Float) {
        val id = held ?: return
        shift += by
        while (true) {
            val ids = game.world.glades.map { it.id }
            val i = ids.indexOf(id)
            // соседа перешагнули больше чем наполовину: меняемся местами
            val dir = if (shift > 0) 1 else -1
            val step = (sizes[ids.getOrNull(i + dir) ?: return] ?: return) + gap
            if (shift * dir <= step / 2) return
            game.moveGlade(id, i + dir)
            shift -= dir * step
        }
    }

    fun drop() { if (held != null) { held = null; shift = 0f; game.gladesSorted() } }
}
