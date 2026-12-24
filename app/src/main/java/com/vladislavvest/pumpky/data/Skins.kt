package com.vladislavvest.pumpky.data

import com.vladislavvest.pumpky.R

/** Кусочек рисунка: контур в формате SVG, заливка и обводка. */
class Shape(val path: String, val fill: Long? = null, val stroke: Long? = null, val width: Float = 0f)

/** Брызги при лопании. */
class Splat(val colors: List<Long>, val accent: Long, val spread: Float, val seconds: Float)

/** Скин тыквы: целая и лопнутая. У обеих картинок одно основание, поэтому тыква не прыгает. */
class Skin(
    val id: String, val ru: String, val en: String, val splat: Splat,
    val intact: Int, val broken: Int,
)

val GOLDEN_SPLAT = Splat(listOf(0xFFFDE047, 0xFFFACC15, 0xFFFBBF24, 0xFFFEF08A, 0xFFF59E0B, 0xFFFFF7CC), 0xFFFFFFFF, 66f, 2.6f)

fun List<Skin>.skin(id: String): Skin = firstOrNull { it.id == id } ?: first()

val SKINS = listOf(
    Skin(
        "classic", "🎃 Классическая", "🎃 Classic",
        Splat(listOf(0xFFFF9F43, 0xFFFF793F, 0xFFFB923C, 0xFFF97316, 0xFFFFB142, 0xFFFDBA74), 0xFFFEF08A, 52f, 2.2f),
        R.drawable.skin_classic, R.drawable.skin_classic_broken,
    ),
    Skin(
        "witch", "🧙 Ведьминская", "🧙 Witchy",
        Splat(listOf(0xFF9333EA, 0xFF7E22CE, 0xFF4ADE80, 0xFF22C55E, 0xFFC084FC, 0xFFA855F7), 0xFFBBF7D0, 60f, 2.5f),
        R.drawable.skin_witch, R.drawable.skin_witch_broken,
    ),
    Skin(
        "ghost", "👻 Призрачная", "👻 Spectral",
        Splat(listOf(0xFFBAE6FD, 0xFF7DD3FC, 0xFFA5F3FC, 0xFFE0F2FE, 0xFF67E8F9, 0xFFCBD5E1), 0xFFFFFFFF, 64f, 2.7f),
        R.drawable.skin_ghost, R.drawable.skin_ghost_broken,
    ),
    Skin(
        "ember", "🔥 Огненная", "🔥 Ember",
        Splat(listOf(0xFFEF4444, 0xFFF97316, 0xFFFBBF24, 0xFFDC2626, 0xFFF59E0B, 0xFFFB7185), 0xFFFEF08A, 58f, 2.0f),
        R.drawable.skin_ember, R.drawable.skin_ember_broken,
    ),
    Skin(
        "moss", "🌿 Мшистая", "🌿 Mossy",
        Splat(listOf(0xFF65A30D, 0xFF84CC16, 0xFF4D7C0F, 0xFFA3E635, 0xFFD97706, 0xFFA16207), 0xFFECFCCB, 50f, 2.4f),
        R.drawable.skin_moss, R.drawable.skin_moss_broken,
    ),
    Skin(
        "jack", "😈 Хеллоуинская", "😈 Jack-o'-Lantern",
        Splat(listOf(0xFFFF793F, 0xFFF97316, 0xFFFACC15, 0xFFEA580C, 0xFFFDE047, 0xFFFB923C), 0xFFFEF9C3, 56f, 2.3f),
        R.drawable.skin_jack, R.drawable.skin_jack_broken,
    ),
    // новогодние
    Skin(
        "santa", "🎅 Новогодняя", "🎅 Santa",
        Splat(listOf(0xFFEF4444, 0xFFF97316, 0xFFFFFFFF, 0xFFDC2626, 0xFFFB923C, 0xFFF8FAFC), 0xFFFDE047, 58f, 2.4f),
        R.drawable.skin_santa, R.drawable.skin_santa_broken,
    ),
    Skin(
        "tree", "🎄 Ёлочная", "🎄 Christmas tree",
        Splat(listOf(0xFF16A34A, 0xFF22C55E, 0xFFEF4444, 0xFFFACC15, 0xFF38BDF8, 0xFF15803D), 0xFFFEF08A, 60f, 2.5f),
        R.drawable.skin_tree, R.drawable.skin_tree_broken,
    ),
    Skin(
        "snow", "⛄ Снежная", "⛄ Snowy",
        Splat(listOf(0xFFF8FAFC, 0xFFE0F2FE, 0xFFBAE6FD, 0xFFFFFFFF, 0xFFCBD5E1, 0xFFEF4444), 0xFFFFFFFF, 62f, 2.7f),
        R.drawable.skin_snow, R.drawable.skin_snow_broken,
    ),
)
