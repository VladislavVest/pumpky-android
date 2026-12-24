package com.vladislavvest.pumpky.data

import com.vladislavvest.pumpky.tr
import kotlinx.serialization.Serializable

/** Выпуск «Лесной газеты»: что случилось за неделю. [events] — что натворили в лесу, [notes] — заметки, выбранные при выпуске. */
@Serializable
data class Paper(
    val no: Int,
    /** Первый день недели (epochDay). */
    val from: Long,
    val popped: Int,
    val ms: Long,
    /** Самый урожайный день, null — все были пустыми. */
    val best: Long? = null,
    val events: Map<String, Int> = emptyMap(),
    val notes: List<String> = emptyList(),
) {
    companion object {
        /** Номер недели, понедельник — первый день. 1 января 1970 было четвергом. */
        fun week(day: Long): Long = Math.floorDiv(day + 3, 7L)
        fun monday(week: Long): Long = week * 7 - 3

        /** Собрать выпуск за [week]. null — тыкв не было, писать не о чем. */
        fun of(stats: Stats, week: Long, base: Map<String, Int>, no: Int, notes: () -> List<String>): Paper? {
            val from = monday(week)
            val days = stats.days.filterKeys { it in from..from + 6 }
            val popped = days.values.sumOf { it.popped }
            if (popped == 0) return null
            return Paper(
                no, from, popped, days.values.sumOf { it.ms }, days.filterValues { it.popped > 0 }.maxByOrNull { it.value.popped }?.key,
                stats.counts.mapValues { (k, v) -> v - (base[k] ?: 0) }.filterValues { it > 0 }, notes(),
            )
        }

        /** 1 тыква, 2 тыквы, 5 тыкв. */
        fun plural(n: Int, one: String, few: String, many: String): String =
            if (n % 100 in 11..14) many else when (n % 10) { 1 -> one; in 2..4 -> few; else -> many }

        private fun times(n: Int) = tr("$n " + plural(n, "раз", "раза", "раз"), if (n == 1) "once" else "$n times")
    }

    val headline: String get() {
        val n = popped
        val ru = "$n " + plural(n, "тыква", "тыквы", "тыкв"); val en = "$n " + if (n == 1) "pumpkin" else "pumpkins"
        return when ((no + n) % 10) {
            0 -> tr("Итог недели: $ru! Семечки ищут до сих пор", "This week: $en! Seeds are still being found")
            1 -> tr("Хлоп! В лесу закрыто дел: $n", "Pop! Tasks done in the forest: $n")
            2 -> tr("На счету недели $ru. Белки аплодируют", "The week's score: $en. Squirrels applaud")
            3 -> tr("Вороны пересчитали: $ru. Сошлось с третьего раза", "The ravens counted: $en. They agreed on the third try")
            4 -> tr("Сенсация! $ru, и ни одной в суп", "Sensation! $en, and none went into soup")
            5 -> tr("$ru за неделю. Грядка просит автограф", "$en in a week. The patch wants an autograph")
            6 -> tr("Неделя удалась: $ru", "A good week: $en")
            7 -> tr("Королевский указ: $ru признать подвигом", "Royal decree: $en shall count as a feat")
            8 -> tr("Сова подтвердила: $ru. Угу", "The owl confirms: $en. Hoo")
            else -> tr("Лес шумит: $ru за неделю", "The forest is buzzing: $en in a week")
        }
    }

    /** До трёх лесных новостей, самые громкие вперёд. */
    val news: List<String> get() = events.entries.sortedByDescending { it.value }.mapNotNull { (k, n) -> story(k, n) }.take(3)
        .ifEmpty { listOf(tr("Призраки требуют отпуск. Говорят, на этой неделе их никто не замечал.", "Ghosts demand a holiday. They say nobody noticed them this week.")) }

    /** Через неделю о том же пишут другими словами. */
    private fun story(key: String, n: Int): String? = (if (no % 2 == 0) again(key, n) else null) ?: first(key, n)

    private fun again(key: String, n: Int): String? = when (key) {
        "pet" -> tr("Мурчание слышали даже на болоте. Кошку гладили ${times(n)}.", "The purring reached the swamp. The cat was petted ${times(n)}.")
        "bolt" -> tr("Гроза без туч: ${times(n)}. Синоптики разводят лапами.", "Lightning out of a clear sky, ${times(n)}. Forecasters shrug their paws.")
        "hog" -> tr("Ёжика разбудили ${times(n)}. Он свернулся и сделал вид, что шишка.", "The hedgehog was woken ${times(n)}. He curled up and pretended to be a pine cone.")
        "door" -> tr("Избушка принимала гостей ${times(n)}. Чай кончился на третьем.", "The hut had visitors ${times(n)}. The tea ran out on the third.")
        "witch" -> tr("Ведьму сбивали ${times(n)}. Она записалась на курсы виражей.", "The witch was knocked down ${times(n)}. She has signed up for a steering course.")
        "snowman" -> tr("Снеговика собирали заново ${times(n)}. Морковка каждый раз на месте.", "The snowman was rebuilt ${times(n)}. The carrot was right there each time.")
        "skull" -> tr("Череп катился по ступеням ${times(n)}. Говорит, вид отличный.", "The skull rolled down the stairs ${times(n)}. It says the view is great.")
        "owl" -> tr("К сове за советом ходили ${times(n)}. Очередь ведёт себя мудро.", "The owl was consulted ${times(n)}. The queue behaves wisely.")
        "raven" -> tr("Скриншоты отобраны у ворона ${times(n)}. Коллекция спасена.", "The raven gave up his screenshots ${times(n)}. The collection is safe.")
        "hand" -> tr("Водяной пошутил ${times(n)}. Лягушки требуют продолжения.", "The swamp spirit cracked jokes ${times(n)}. The frogs demand more.")
        "scarecrow" -> tr("Шляпа пугала летала ${times(n)}. Просит билет туда и обратно.", "The scarecrow's hat flew off ${times(n)}. It would like a return ticket.")
        "king" -> tr("Во дворце шумно, указы звучали ${times(n)}. Стая кланяется до сих пор.", "Busy days at court, decrees were read ${times(n)}. The flock is still bowing.")
        "feather" -> tr("Перьев поймано: $n. На подушку не хватит, на удачу вполне.", "Feathers were caught ${times(n)}. Not enough for a pillow, plenty for luck.")
        else -> null
    }

    private fun first(key: String, n: Int): String? = when (key) {
        "pet" -> tr("Кошку погладили ${times(n)}. Кошка считает, что мало.", "The cat was petted ${times(n)}. The cat says that's not enough.")
        "bolt" -> tr("Молния сверкнула ${times(n)}. Луна просит предупреждать.", "Lightning struck ${times(n)}. The moon would like a warning.")
        "hog" -> tr("Ёжик фыркнул ${times(n)}. И каждый раз по делу.", "The hedgehog snorted ${times(n)}. Each time for a reason.")
        "door" -> tr("В избушку постучали ${times(n)}. Дверь держится молодцом.", "The hut's door was knocked on ${times(n)}. The door is holding up well.")
        "witch" -> tr("Ведьма рассыпалась ${times(n)}. Метла подыскивает работу поспокойнее.", "The witch fell apart ${times(n)}. The broom is looking for a quieter job.")
        "snowman" -> tr("Снеговик развалился ${times(n)}. Говорит, что так и задумано.", "The snowman collapsed ${times(n)}. He says it was the plan.")
        "skull" -> tr("Скелет терял голову ${times(n)}. Нашлась столько же.", "The skeleton lost his head ${times(n)}. It was found just as often.")
        "owl" -> tr("Сова дала советов: $n. Помогло ей самой.", "The owl gave advice ${times(n)}. It helped her a lot.")
        "raven" -> tr("Ворона поймали ${times(n)}. Он утверждает, что поддавался.", "The raven was caught ${times(n)}. He claims he let it happen.")
        "spill" -> tr("Воронье гнездо вытряхнули ${times(n)}. Ложки пересчитаны, одна довольна.", "The ravens' nest was shaken out ${times(n)}. The spoons were counted, one enjoyed it.")
        "nest" -> tr("Из гнезда показали блестяшек: $n. Музей завидует.", "Shiny things were shown off ${times(n)}. The museum is jealous.")
        "tug" -> tr("Сову дёрнули за перо ${times(n)}. Вороны утверждают, что это ветер.", "The owl's feather was tugged ${times(n)}. The ravens say it was the wind.")
        "spin" -> tr("Вороны катались на карусели ${times(n)}. Билеты спрашивали у солнца.", "The ravens rode the carousel ${times(n)}. The sun checked the tickets.")
        "hand" -> tr("Водяному пожали руку ${times(n)}. Рука просохнуть не успевает.", "The swamp spirit's hand was shaken ${times(n)}. It never gets a chance to dry.")
        "scarecrow" -> tr("Пугало чихнуло ${times(n)}. Лес хором желает здоровья.", "The scarecrow sneezed ${times(n)}. The whole forest says bless you.")
        "king" -> tr("Вороний король издал указов: $n. Выполнены почти все.", "The raven king issued decrees ${times(n)}. Most of them were obeyed.")
        "feather" -> tr("Поймано чёрных перьев: $n. Вороны просят вернуть, им дует.", "Black feathers were caught ${times(n)}. The ravens want them back, it's drafty.")
        "crown" -> tr("Корону угоняли ${times(n)}. Каждый раз возвращали с извинениями.", "The crown was hijacked ${times(n)}. It was always returned with an apology.")
        "quarrel" -> tr("Король и сова поссорились ${times(n)}. Мирились молча, но красиво.", "The king and the owl quarrelled ${times(n)}. They made up silently, but in style.")
        "undo" -> tr("Тыквы возвращались на грядку ${times(n)}. Соскучились.", "Pumpkins came back to the patch ${times(n)}. They missed it.")
        else -> null
    }
}
