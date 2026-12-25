package com.vladislavvest.pumpky.data

import com.vladislavvest.pumpky.tr
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

/** Настоящая луна на сегодня. [phase] 0..1: 0 — новолуние, 0.25 — первая четверть, 0.5 — полнолуние. [toFull] — дней до полнолуния. */
class Moon(val phase: Float, val toFull: Float, val full: Boolean) {
    /** Какая часть диска светится, 0..1. */
    val lit: Float get() = ((1 - cos(2 * PI * phase)) / 2).toFloat()
    val percent: Int get() = (lit * 100).roundToInt()
    val growing: Boolean get() = phase < 0.5f

    /** Коротко, для настроек: «растёт, полная на 62%». */
    val brief: String get() = when {
        full -> tr("полнолуние", "full moon")
        percent <= 2 -> tr("новолуние", "new moon")
        growing -> tr("растёт, полная на $percent%", "waxing, $percent% full")
        else -> tr("убывает, полная на $percent%", "waning, $percent% full")
    }

    /** Что про неё скажет кошка. [n] выбирает хвост фразы. */
    fun meow(n: Int): String {
        val days = toFull.roundToInt()
        val wait = tr("До полнолуния $days ${plural(days, "день", "дня", "дней")}. ", if (days == 1) "1 day till full moon. " else "$days days till full moon. ")
        fun pick(vararg s: String) = s[Math.floorMod(n, s.size)]
        return tr("Мяу! ", "Meow! ") + when {
            full -> tr("Луна полная, $percent%. ", "The moon is full, $percent%. ") + pick(tr("Оборотень уже распевается", "The werewolf is warming up his voice"), tr("Красиво, хоть вой. Но я кошка", "So pretty I could howl. But I'm a cat"), tr("Похожа на блюдце со сливками", "Looks like a saucer of cream"))
            percent <= 2 -> tr("Новолуние, луны видно $percent%. ", "New moon, $percent% visible. ") + pick(tr("Она там, просто стесняется", "It's there, just shy"), tr("Это не я её съела", "I did not eat it"), tr("Кто выключил свет?", "Who turned off the light?"))
            growing -> tr("Луна растёт, полная на $percent%. ", "The moon is growing, $percent% full. ") + wait + pick(tr("Я тоже расту, но в бока", "I'm growing too, sideways"), tr("Жду", "I'll wait"), tr("Кормят её, видимо, хорошо", "Someone feeds it well"))
            else -> tr("Луна убывает, полная на $percent%. ", "The moon is shrinking, $percent% full. ") + pick(tr("Кто-то откусывает по ночам", "Someone nibbles it at night"), tr("Не я. У меня алиби", "Not me. I have an alibi"), tr("Ей тоже надо отдыхать", "It needs a rest too"))
        }
    }

    companion object {
        fun now(): Moon = at(System.currentTimeMillis())

        fun at(wall: Long): Moon {
            val (before, after) = Feats.fullMoons(wall)
            val since = before / (before + after)
            return Moon(((0.5 + since) % 1.0).toFloat(), after.toFloat(), Feats.fullMoon(wall))
        }

        private fun plural(n: Int, one: String, few: String, many: String) =
            if (n % 100 in 11..14) many else when (n % 10) { 1 -> one; 2, 3, 4 -> few; else -> many }
    }
}
