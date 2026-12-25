package com.vladislavvest.pumpky.data

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.RawRes
import androidx.compose.runtime.mutableStateOf
import com.vladislavvest.pumpky.Own
import com.vladislavvest.pumpky.R
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** Настройки. Экраны сами обновляются, когда значение меняется. */
class Prefs(ctx: Context) {
    private val sp: SharedPreferences = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val resets = mutableListOf<() -> Unit>()
    private val loads = HashMap<String, (JsonPrimitive) -> Unit>()

    private val month = java.time.LocalDate.now().monthValue

    private inner class P<T>(val key: String, val def: T, val read: SharedPreferences.() -> T, val write: SharedPreferences.Editor.(T) -> Unit, resettable: Boolean) :
        ReadWriteProperty<Any?, T> {
        private val st = mutableStateOf(sp.read())
        init {
            if (resettable) resets += { set(def) }
            loads[key] = { v ->
                val ok = when (def) {
                    is Boolean -> v.booleanOrNull
                    is Int -> v.intOrNull?.coerceIn(0, if (key.startsWith("pomo")) 90 else if (key == "metYear") 9999 else 100)
                    is Long -> v.longOrNull
                    else -> v.takeIf { it.isString }?.content?.take(80)
                }
                @Suppress("UNCHECKED_CAST") if (ok != null) set(ok as T)
            }
        }
        private fun set(v: T) { st.value = v; sp.edit().apply { write(v) }.apply() }
        override fun getValue(thisRef: Any?, property: KProperty<*>): T = st.value
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) = set(value)
    }

    private fun bool(k: String, d: Boolean, r: Boolean = true) = P(k, d, { getBoolean(k, d) }, { putBoolean(k, it) }, r)
    private fun int(k: String, d: Int, r: Boolean = true) = P(k, d, { getInt(k, d) }, { putInt(k, it) }, r)
    private fun long(k: String, d: Long) = P(k, d, { getLong(k, d) }, { putLong(k, it) }, false)
    private fun str(k: String, d: String, r: Boolean = true) = P(k, d, { getString(k, d) ?: d }, { putString(k, it) }, r)

    // звук
    var volume by int("volume", 100)
    var muted by bool("muted", false)
    var sfx by bool("sfx", true)
    var music by bool("music", true)
    var musicVolume by int("musicVolume", 35)
    var track by str("track", "")
    var ownTrackName by str("ownTrackName", "", false)
    var musicInBackground by bool("musicInBackground", true)
    /** Раньше дождь и гром были на одном ползунке: что человек выбрал, то и остаётся. */
    var rainVolume by int("rainVolume", sp.getInt("weatherVolume", 60))
    var thunderVolume by int("thunderVolume", sp.getInt("weatherVolume", 70))
    /** Кнопки и всё живое в лесу: у каждого свой ползунок. */
    var clickVolume by int("clickVolume", 40)
    var forestVolume by int("forestVolume", 100)
    var signalsIgnoreMute by bool("signalsIgnoreMute", true)

    // лес
    var fireflies by int("fireflies", 4)
    var leaves by int("leaves", 4)
    var petals by int("petals", if (month in 3..5) 4 else 0)
    /** Снег: сам идёт зимой, пока человек не выбрал своё. */
    var snow by int("snow", if (month == 12 || month <= 2) 5 else 0)
    /** Искры поднимаются снизу вверх, как от костра. */
    var sparks by int("sparks", 3)
    var rain by int("rain", 0)
    var ownBg by bool("ownBg", false)
    var cat by bool("cat", true)
    /** Луна в лесу и у избушки такая же, как сегодня в небе. */
    var moonPhase by bool("moonPhase", true)
    /** Золотой кот: включается, только когда заслужен. */
    var goldCat by bool("goldCat", true)

    // тыквы
    var skin by str("skin", "classic")
    var popPower by int("popPower", 1)
    var golden by bool("golden", true)
    var combo by bool("combo", true)
    var vibro by bool("vibro", true)
    var hidePopped by bool("hidePopped", false)
    var focus by bool("focus", false)

    // фокус
    var pomodoro by bool("pomodoro", false)
    var pomoWork by int("pomoWork", 25)
    var pomoBreak by int("pomoBreak", 5)

    // система
    var lang by str("lang", "system")
    var updateRemindAt by long("updateRemindAt", 0L)
    var askedNotify by bool("askedNotify", false, false)

    /** Сколько шагов к тебе сделал снеговик у мельницы. */
    var snowman by int("snowman", 0, false)

    /** Записка под дверью избушки: день и сколько раз стучали, в какой день уже взяли. */
    var knockDay by long("knockDay", 0L)
    var knocks by int("knocks", 0, false)
    var noteDay by long("noteDay", 0L)
    /** Проверку приколов открыли паролем. */
    var pranksOpen by bool("pranksOpen", false, false)
    /** Кошка уже показывала новичку на луну. */
    var moonHint by bool("moonHint", false, false)
    /** Что кошка уже подсказывала, через запятую, и через сколько прогулок скажет ещё. */
    var catHints by str("catHints", "", false)
    var catHintIn by int("catHintIn", 1, false)

    /** В какой день кошка уже приносила подарок и какой Новый год уже встретили. */
    var giftDay by long("giftDay", 0L)
    var metYear by int("metYear", 0, false)

    /** Уже познакомились, уже спрашивали про батарею, что ответили на «Понравилось?» и когда всё началось. */
    var welcomed by bool("welcomed", false, false)
    var batteryAsked by bool("batteryAsked", false, false)
    var supportState by int("supportState", 0, false)
    var supportDay by long("supportDay", 0L)
    var firstDay by long("firstDay", 0L)

    /** Настройки для файла сохранения. То, что относится только к этому телефону, остаётся здесь. */
    fun export(): Map<String, JsonPrimitive> = sp.all.filterKeys { it in loads && it !in LOCAL }.mapNotNull { (k, v) ->
        when (v) { is Boolean -> k to JsonPrimitive(v); is Number -> k to JsonPrimitive(v); is String -> k to JsonPrimitive(v); else -> null }
    }.toMap()

    fun import(m: Map<String, JsonPrimitive>) {
        reset()
        m.forEach { (k, v) -> if (k !in LOCAL) loads[k]?.invoke(v) }
    }

    private companion object { val LOCAL = setOf("pranksOpen", "updateRemindAt", "askedNotify", "batteryAsked", "welcomed", "ownBg", "ownTrackName", "knockDay", "knocks", "noteDay") }

    /** Дождаться, пока всё запишется. */
    fun flush() { sp.edit().commit() }

    fun reset() = resets.forEach { it() }

    /** Что считать в статистике: свой трек или встроенная мелодия. */
    private val trackId: String? get() = if (track == Own.TRACK) track else builtInTrack(track)?.id

    val musicOn: Boolean get() = music && !muted
    val sfxOn: Boolean get() = sfx && !muted
    /** Что должно звучать. Выключили и то и другое — это «без звука». */
    fun sound(music: Boolean, sfx: Boolean) {
        muted = !music && !sfx
        if (!muted) { this.music = music; this.sfx = sfx }
    }
    val rules: Rules get() = Rules(pomodoro, pomoWork, pomoBreak, if (music && !muted && musicVolume > 0 && volume > 0) trackId else null)
}

data class Track(val id: String, val title: String, @RawRes val res: Int)

/** Встроенная музыка: первая играет по умолчанию. Авторы и лицензии: res/raw/license_music.txt и SOUND_CREDITS.md. */
val TRACKS = listOf(
    Track("darkness", "A Darkness Opus", R.raw.music_darkness),
    Track("forest", "Dark Forest Theme", R.raw.music_forest),
    Track("osare", "Osare Unrest", R.raw.music_osare),
    Track("woods", "The Dark Woods", R.raw.music_woods),
    Track("nightfall", "Nightfall", R.raw.music_nightfall),
)

/** Выбранная встроенная мелодия. Если её больше нет, играет первая. */
fun builtInTrack(id: String): Track? = TRACKS.firstOrNull { it.id == id } ?: TRACKS.firstOrNull()
