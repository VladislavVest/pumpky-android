package com.vladislavvest.pumpky.data

import com.vladislavvest.pumpky.tr
import kotlin.random.Random

/**
 * Подсказки кошки. Простые — про то, что лежит на поверхности, загадки — про секретные достижения ([Feats.SECRET]),
 * их текст берём у совы. Найденное больше не подсказываем.
 */
object Hints {
    /** [looks] — на каких полянах это можно найти, пусто — на любой. [key] — счётчик в [Stats.counts] или достижение. */
    class Hint(val key: String, val looks: List<String>, val riddle: Boolean = false)

    private val MOON = listOf(FOREST_SCENE, HUT_SCENE, STAIRS_SCENE, MILL_SCENE)
    private val LIVING = MOON + RAVENS_SCENE

    val ALL = listOf(
        Hint("bolt", MOON), Hint("owl", LIVING), Hint("witch", listOf(FOREST_SCENE, HUT_SCENE)), Hint("hog", listOf(FOREST_SCENE)),
        Hint("door", listOf(HUT_SCENE)), Hint("hand", listOf(HUT_SCENE)), Hint("skull", listOf(STAIRS_SCENE)), Hint("snowman", listOf(MILL_SCENE)),
        Hint("raven", LIVING), Hint("nest", listOf(RAVENS_SCENE)), Hint("spill", listOf(RAVENS_SCENE)), Hint("spin", listOf(RAVENS_SCENE)),
        Hint("feather", listOf(RAVENS_SCENE)), Hint("scarecrow", listOf(RAVENS_SCENE)), Hint("king", listOf(RAVENS_SCENE)), Hint("flies10", emptyList()), Hint("pet", emptyList()),
        Hint("ghost", MOON, true), Hint("cat_ghost", MOON, true), Hint("hut_eyes", listOf(HUT_SCENE), true), Hint("hut_dance", listOf(HUT_SCENE), true),
        Hint("joke667", listOf(HUT_SCENE), true), Hint("stairs_guest", listOf(STAIRS_SCENE), true), Hint("ravens_fly", listOf(RAVENS_SCENE), true), Hint("ravens_gaze", listOf(RAVENS_SCENE), true),
        Hint("mill_shadow", listOf(MILL_SCENE), true), Hint("mill_steps", listOf(MILL_SCENE), true), Hint("tree_eye", listOf(STAIRS_SCENE), true), Hint("star", emptyList(), true), Hint("mouse", emptyList(), true), Hint("idle", emptyList(), true), Hint("undo10", emptyList(), true),
        Hint("oops", emptyList(), true), Hint("owl3", emptyList(), true), Hint("black_cat", emptyList(), true), Hint("full_moon", emptyList(), true),
    )

    /**
     * Что подсказать на поляне [look]. [seen] — что уже говорила, последнее в конце. Сначала здешнее и ещё не сказанное.
     * Загадка — примерно каждая пятая. null — подсказывать нечего.
     */
    fun pick(stats: Stats, look: String, seen: List<String>, rnd: Random = Random): Hint? {
        val left = ALL.filter { it.key !in stats.achieved && stats.count(it.key) == 0 }.let { l -> l.filter { it.key != seen.lastOrNull() } }
        val (riddles, easy) = left.partition { it.riddle }
        val pool = if (easy.isEmpty() || riddles.isNotEmpty() && rnd.nextInt(5) == 0) riddles else easy
        return listOf<(Hint) -> Boolean>({ look in it.looks && it.key !in seen }, { it.looks.isEmpty() && it.key !in seen }, { it.key !in seen }, { look in it.looks }, { true })
            .firstNotNullOfOrNull { fits -> pool.filter(fits).randomOrNull(rnd) }
    }

    /** Простая подсказка словами кошки. Если это на другой поляне, она скажет, на какой. */
    fun easy(key: String): String = when (key) {
        "bolt" -> tr("Луна сегодня с искрой. Потрогай", "The moon has a spark tonight. Touch it")
        "owl" -> tr("Сова притворяется, что спит. Разбуди, она умная", "The owl only pretends to sleep. Wake her, she's wise")
        "witch" -> tr("Ведьма летает без зеркал. Поймай её пальцем", "The witch flies without mirrors. Catch her with a finger")
        "hog" -> tr("За камнем кто-то сопит и колется. Нажми на него", "Someone prickly is sniffling behind the stone. Tap him")
        "door" -> tr("Постучи в избушку. Она любит поговорить", "Knock on the hut's door. It loves to talk")
        "hand" -> tr("Из болота машет рука. Пожми, она мокрая, но добрая", "A hand waves from the swamp. Shake it, it's wet but kind")
        "skull" -> tr("За валуном на лестнице кто-то костлявый. Нажми на него", "Someone bony hides behind the boulder on the stairs. Tap him")
        "snowman" -> tr("Снеговик подходит ближе, когда не смотришь. Ткни его", "The snowman comes closer when you look away. Poke him")
        "raven" -> tr("Ворон несёт чужой скриншот. Лови прямо в полёте", "The raven carries a screenshot. Catch him mid-flight")
        "nest" -> tr("В гнезде на дереве что-то блестит. Нажми на него", "Something shines in the nest on the tree. Tap it")
        "spill" -> tr("Поводи пальцем по ветке с гнездом, туда-сюда", "Rub your finger back and forth on the branch with the nest")
        "spin" -> tr("Нарисуй в небе круг. Вороны любят карусель", "Draw a circle in the sky. Ravens love a carousel")
        "feather" -> tr("Падает чёрное перо? Лови, на нём написано", "See a black feather falling? Catch it, there's writing on it")
        "scarecrow" -> tr("Из травы вылезет пугало. Пощекочи ему нос", "A scarecrow will rise from the grass. Tickle his nose")
        "king" -> tr("К воронам летает король. Нажми на него, будет указ", "A king visits the ravens. Tap him for a decree")
        "flies10" -> tr("Светлячки вспыхивают, если их трогать. Проверь на десяти", "Fireflies flash when you touch them. Try ten")
        else -> tr("Самая главная пасхалка тут я. Погладь", "The best secret here is me. Pet me")
    }

    /** Где искать, если не здесь. */
    fun place(h: Hint, look: String): String = if (h.looks.isEmpty() || look in h.looks) "" else when (h.looks.first()) {
        HUT_SCENE -> tr("На поляне с избушкой: ", "In the garden with the hut: ")
        STAIRS_SCENE -> tr("На поляне с лестницей: ", "In the garden with the stairs: ")
        RAVENS_SCENE -> tr("На поляне с воронами: ", "In the garden with the ravens: ")
        MILL_SCENE -> tr("На поляне с мельницей: ", "In the garden with the mill: ")
        else -> tr("На лесной поляне: ", "In the forest garden: ")
    }
}
