package com.vladislavvest.pumpky.data

import android.content.Context
import android.content.SharedPreferences
import com.vladislavvest.pumpky.L
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.tr
import kotlin.random.Random

/**
 * Шутки леса лежат в assets/jokes, по файлу на раздел и язык, одна строка — одна шутка.
 * «+ » в начале строки — продолжение предыдущей: такие идут подряд, по порядку.
 * Пока раздел не пройден целиком, ни одна не повторится, даже после перезапуска.
 */
object Jokes {
    enum class Kind { DOOR, POP, NOTE, OWL, SKELETON, WITCH, SNOWMAN, SIGN, PAPER, RAVEN, HAND, TALK, KING, NEST, COURT, GOSSIP, TUG, SPILL, CROWN, QUARREL, EYE, RAIN, DUSTY, WISH, NEWYEAR }

    private val loaded = HashMap<String, List<List<String>>>()
    private val sp: SharedPreferences by lazy { PumpkyApp.instance.getSharedPreferences("jokes", Context.MODE_PRIVATE) }

    private fun file(kind: Kind) = kind.name.lowercase() + if (L.en) ".en" else ".ru"

    fun all(kind: Kind): List<List<String>> = loaded.getOrPut(file(kind)) {
        split(PumpkyApp.instance.assets.open("jokes/${file(kind)}.txt").bufferedReader().use { it.readText() }, blocks = kind == Kind.RAVEN)
    }

    /** Следующая шутка раздела. [fits] — подойдёт ли она сейчас. */
    fun next(kind: Kind, fits: (String) -> Boolean = { true }): String {
        val key = file(kind)
        val (joke, seen) = pick(all(kind), sp.getString(key, "").orEmpty().split(',').filter { it.isNotEmpty() }, Random, fits)
        sp.edit().putString(key, seen.joinToString(",")).apply()
        return joke
    }

    /** Шутка №667: в общий круг не входит, выпадает раз на 666 стуков в избушку. */
    const val RARE_ONE_IN = 666
    val rare: String get() = tr("Шутка №667. Перед ней была 666-я, и лес немного волновался. Уже всё хорошо", "Joke no. 667. It comes right after no. 666, so the forest was a bit nervous. All is well now")

    fun flush() { sp.edit().commit() }

    /** Сколько секунд держать надпись, чтобы её успели прочитать. */
    fun seconds(text: String): Float = (2f + text.length * 0.055f).coerceIn(2.6f, 9f)

    /** Скриншоты разделены пустой строкой, всё остальное — построчно. Внутри — шутка вместе с продолжениями. */
    fun split(text: String, blocks: Boolean): List<List<String>> {
        val out = ArrayList<MutableList<String>>()
        text.replace("\r", "").split(if (blocks) "\n\n" else "\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach { l ->
            if (!blocks && l.startsWith("+ ") && out.isNotEmpty()) out.last() += l.drop(2) else out += mutableListOf(l)
        }
        return out
    }

    /** Помним сами шутки, а не их номера: список можно править, и круг не собьётся. */
    fun id(joke: String): String = Integer.toHexString(joke.hashCode())

    /** [seen] — что уже показали в этом круге, последняя в конце. */
    fun pick(all: List<List<String>>, seen: List<String>, rnd: Random, fits: (String) -> Boolean = { true }): Pair<String, List<String>> {
        val here = all.flatten().map(::id).toSet()
        val past = seen.filter { it in here }
        val last = past.lastOrNull()
        // у прошлой шутки есть продолжение
        all.firstNotNullOfOrNull { g -> g.getOrNull(g.indexOfFirst { id(it) == last }.let { if (it < 0) -1 else it + 1 }) }?.let { return it to past + id(it) }
        val left = all.map { it.first() }.filter { id(it) !in past && fits(it) }
        if (left.isNotEmpty()) return left.random(rnd).let { it to past + id(it) }
        // круг пройден: начинаем новый, но не с той, что была последней
        val again = all.filter { fits(it.first()) }.ifEmpty { all }
        val joke = again.filter { g -> g.none { id(it) == last } }.ifEmpty { again }.random(rnd).first()
        return joke to listOf(id(joke))
    }
}
