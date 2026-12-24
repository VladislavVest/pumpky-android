package com.vladislavvest.pumpky.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive

/** Всё нажитое одним файлом: поляны, статистика с достижениями и настройки. Своих картинок и трека внутри нет. */
@Serializable
data class Backup(
    val app: String = "",
    val format: Int = 0,
    val version: String = "",
    /** Когда сохранили, обычное время. */
    val savedAt: Long = 0,
    val world: World = World(),
    val settings: Map<String, JsonPrimitive> = emptyMap(),
) {
    fun write(): String = JSON.encodeToString(this)

    companion object {
        const val APP = "pumpky-android"
        const val FORMAT = 1
        /** Больше настоящий файл не бывает: чужие гигабайты даже не читаем. */
        const val MAX_BYTES = 8 * 1024 * 1024
        private val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

        /** null — это не наше сохранение или оно испорчено. */
        fun read(text: String): Backup? {
            val b = runCatching { JSON.decodeFromString<Backup>(text) }.getOrNull() ?: return null
            if (b.app != APP || b.format !in 1..FORMAT) return null
            val glades = b.world.glades.filter { it.id in 1..World.MAX }.distinctBy { it.id }
                .map { g -> g.copy(pumpkins = g.pumpkins.distinctBy { it.id }.take(GameLogic.MAX)) }
            if (glades.isEmpty()) return null
            return b.copy(world = b.world.copy(glades = glades, current = b.world.current.takeIf { id -> glades.any { it.id == id } } ?: glades.first().id))
        }
    }
}

/** Когда показать «Понравилось? Поддержи автора»: человек уже распробовал, и мы ему не мешаем. */
object Support {
    const val POPS = 15
    const val AGAIN_DAYS = 14L
    /** Показано раз и попросили позже; больше не показывать. */
    const val LATER = 1
    const val NEVER = 2

    /** [firstDay] — день первого запуска, [askedDay] — когда показали в прошлый раз. */
    fun due(state: Int, popped: Int, firstDay: Long, askedDay: Long, today: Long): Boolean = when (state) {
        0 -> popped >= POPS && today - firstDay >= 2
        LATER -> today - askedDay >= AGAIN_DAYS
        else -> false
    }
}
