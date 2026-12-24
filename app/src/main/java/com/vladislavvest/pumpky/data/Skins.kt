package com.vladislavvest.pumpky.data

/** Кусочек рисунка: контур в формате SVG, заливка и обводка. */
class Shape(val path: String, val fill: Long? = null, val stroke: Long? = null, val width: Float = 0f)

/** Брызги при лопании. */
class Splat(val colors: List<Long>, val accent: Long, val spread: Float, val seconds: Float)

/** Скин тыквы. Рисунки перенесены из Pumpky для компьютера один в один. */
class Skin(
    val id: String, val ru: String, val en: String, val splat: Splat,
    val w: Float, val h: Float, val intact: List<Shape>, val broken: List<Shape>,
)

val GOLDEN_SPLAT = Splat(listOf(0xFFFDE047, 0xFFFACC15, 0xFFFBBF24, 0xFFFEF08A, 0xFFF59E0B, 0xFFFFF7CC), 0xFFFFFFFF, 66f, 2.6f)

fun List<Skin>.skin(id: String): Skin = firstOrNull { it.id == id } ?: first()

val SKINS = listOf(
    Skin(
        "classic", "🎃 Классическая", "🎃 Classic",
        Splat(listOf(0xFFFF9F43, 0xFFFF793F, 0xFFFB923C, 0xFFF97316, 0xFFFFB142, 0xFFFDBA74), 0xFFFEF08A, 52f, 2.2f),
        64f, 58f,
        intact = listOf(
            Shape("M32 14 C32 8, 37 5, 41 7", stroke = 0xFF4D7C0F, width = 4f),
            Shape("M7 34 A13 18 0 1 0 33 34 A13 18 0 1 0 7 34 Z", fill = 0xFFEA580C),
            Shape("M31 34 A13 18 0 1 0 57 34 A13 18 0 1 0 31 34 Z", fill = 0xFFEA580C),
            Shape("M20 34 A12 19 0 1 0 44 34 A12 19 0 1 0 20 34 Z", fill = 0xFFF97316),
            Shape("M27 21 C25 27, 25 38, 27 45", stroke = 0xA6FDBA74, width = 2f),
        ),
        broken = listOf(
            Shape("M10 44 A22 7 0 1 0 54 44 A22 7 0 1 0 10 44 Z", fill = 0xFF3B2618),
            Shape("M18 42 C22 34, 28 36, 31 43", stroke = 0xFFD97706, width = 3f),
            Shape("M45 41 C41 33, 35 36, 33 43", stroke = 0xFFB45309, width = 3f),
            Shape("M22 45 A2 2 0 1 0 26 45 A2 2 0 1 0 22 45 Z", fill = 0xFFFDE68A),
            Shape("M36 46 A2 2 0 1 0 40 46 A2 2 0 1 0 36 46 Z", fill = 0xFFFDE68A),
        ),
    ),
    Skin(
        "witch", "🧙 Ведьминская", "🧙 Witchy",
        Splat(listOf(0xFF9333EA, 0xFF7E22CE, 0xFF4ADE80, 0xFF22C55E, 0xFFC084FC, 0xFFA855F7), 0xFFBBF7D0, 60f, 2.5f),
        66f, 60f,
        intact = listOf(
            Shape("M20 15 L33 4 L46 15 Z", fill = 0xFF4C1D95),
            Shape("M17 15 L49 15", stroke = 0xFF4ADE80, width = 2.5f),
            Shape("M8.5 36 A12.5 17 0 1 0 33.5 36 A12.5 17 0 1 0 8.5 36 Z", fill = 0xFF581C87),
            Shape("M32.5 36 A12.5 17 0 1 0 57.5 36 A12.5 17 0 1 0 32.5 36 Z", fill = 0xFF581C87),
            Shape("M21.5 36 A11.5 18 0 1 0 44.5 36 A11.5 18 0 1 0 21.5 36 Z", fill = 0xFF7E22CE),
            Shape("M25.8 34 A2.2 2.2 0 1 0 30.2 34 A2.2 2.2 0 1 0 25.8 34 Z", fill = 0xFF86EFAC),
            Shape("M35.8 34 A2.2 2.2 0 1 0 40.2 34 A2.2 2.2 0 1 0 35.8 34 Z", fill = 0xFF86EFAC),
        ),
        broken = listOf(
            Shape("M9 45 A23 6.5 0 1 0 55 45 A23 6.5 0 1 0 9 45 Z", fill = 0xFF2E1065),
            Shape("M17 43 L25 36 L30 44", stroke = 0xFF86EFAC, width = 2.5f),
            Shape("M47 43 L39 37 L34 44", stroke = 0xFFC084FC, width = 2.5f),
            Shape("M29.8 45 A2.2 2.2 0 1 0 34.2 45 A2.2 2.2 0 1 0 29.8 45 Z", fill = 0xFF4ADE80),
        ),
    ),
    Skin(
        "ghost", "👻 Призрачная", "👻 Spectral",
        Splat(listOf(0xFFBAE6FD, 0xFF7DD3FC, 0xFFA5F3FC, 0xFFE0F2FE, 0xFF67E8F9, 0xFFCBD5E1), 0xFFFFFFFF, 64f, 2.7f),
        64f, 58f,
        intact = listOf(
            Shape("M32 13 C32 7, 36 5, 39 7", stroke = 0xFF67E8F9, width = 3.5f),
            Shape("M7 34 A13 17.5 0 1 0 33 34 A13 17.5 0 1 0 7 34 Z", fill = 0xBF38BDF8),
            Shape("M31 34 A13 17.5 0 1 0 57 34 A13 17.5 0 1 0 31 34 Z", fill = 0xBF38BDF8),
            Shape("M20 34 A12 18.5 0 1 0 44 34 A12 18.5 0 1 0 20 34 Z", fill = 0xE0BAE6FD),
            Shape("M25.2 33 A2.3 3.5 0 1 0 29.8 33 A2.3 3.5 0 1 0 25.2 33 Z", fill = 0xFF0F172A),
            Shape("M34.2 33 A2.3 3.5 0 1 0 38.8 33 A2.3 3.5 0 1 0 34.2 33 Z", fill = 0xFF0F172A),
        ),
        broken = listOf(
            Shape("M10 45 A22 6 0 1 0 54 45 A22 6 0 1 0 10 45 Z", fill = 0xB20F172A),
            Shape("M19 42 Q25 35 31 43", stroke = 0xFFBAE6FD, width = 2.5f),
            Shape("M45 42 Q39 36 33 43", stroke = 0xFF67E8F9, width = 2.5f),
            Shape("M24.2 45 A1.8 1.8 0 1 0 27.8 45 A1.8 1.8 0 1 0 24.2 45 Z", fill = 0xFFFFFFFF),
            Shape("M36.2 45 A1.8 1.8 0 1 0 39.8 45 A1.8 1.8 0 1 0 36.2 45 Z", fill = 0xFFE0F2FE),
        ),
    ),
    Skin(
        "ember", "🔥 Огненная", "🔥 Ember",
        Splat(listOf(0xFFEF4444, 0xFFF97316, 0xFFFBBF24, 0xFFDC2626, 0xFFF59E0B, 0xFFFB7185), 0xFFFEF08A, 58f, 2.0f),
        64f, 58f,
        intact = listOf(
            Shape("M32 14 C30 7, 36 3, 40 7 C38 10, 41 12, 39 15", fill = 0xFFFBBF24),
            Shape("M7 34 A13 18 0 1 0 33 34 A13 18 0 1 0 7 34 Z", fill = 0xFFB91C1C),
            Shape("M31 34 A13 18 0 1 0 57 34 A13 18 0 1 0 31 34 Z", fill = 0xFFB91C1C),
            Shape("M20 34 A12 19 0 1 0 44 34 A12 19 0 1 0 20 34 Z", fill = 0xFFEF4444),
            Shape("M25.5 35 A6.5 10 0 1 0 38.5 35 A6.5 10 0 1 0 25.5 35 Z", fill = 0xA6FB923C),
        ),
        broken = listOf(
            Shape("M9 45 A23 6.5 0 1 0 55 45 A23 6.5 0 1 0 9 45 Z", fill = 0xFF450A0A),
            Shape("M18 43 L24 35 L30 43", stroke = 0xFFFBBF24, width = 2.6f),
            Shape("M46 43 L40 36 L34 43", stroke = 0xFFF97316, width = 2.6f),
            Shape("M29.8 44 A2.2 2.2 0 1 0 34.2 44 A2.2 2.2 0 1 0 29.8 44 Z", fill = 0xFFFEF08A),
        ),
    ),
    Skin(
        "moss", "🌿 Мшистая", "🌿 Mossy",
        Splat(listOf(0xFF65A30D, 0xFF84CC16, 0xFF4D7C0F, 0xFFA3E635, 0xFFD97706, 0xFFA16207), 0xFFECFCCB, 50f, 2.4f),
        64f, 58f,
        intact = listOf(
            Shape("M32 14 C32 8, 37 5, 41 7", stroke = 0xFF84CC16, width = 4f),
            Shape("M7 34 A13 18 0 1 0 33 34 A13 18 0 1 0 7 34 Z", fill = 0xFF3F6212),
            Shape("M31 34 A13 18 0 1 0 57 34 A13 18 0 1 0 31 34 Z", fill = 0xFF3F6212),
            Shape("M20 34 A12 19 0 1 0 44 34 A12 19 0 1 0 20 34 Z", fill = 0xFF65A30D),
            Shape("M21 23 C25 20, 31 21, 35 24", stroke = 0xD9A3E635, width = 2.5f),
        ),
        broken = listOf(
            Shape("M10 45 A22 6.5 0 1 0 54 45 A22 6.5 0 1 0 10 45 Z", fill = 0xFF1A2E05),
            Shape("M18 42 C22 35, 28 37, 31 43", stroke = 0xFF84CC16, width = 3f),
            Shape("M45 42 C41 35, 35 37, 33 43", stroke = 0xFFA3E635, width = 3f),
            Shape("M23 45 A2 2 0 1 0 27 45 A2 2 0 1 0 23 45 Z", fill = 0xFFECFCCB),
            Shape("M36 45 A2 2 0 1 0 40 45 A2 2 0 1 0 36 45 Z", fill = 0xFFD97706),
        ),
    ),
    Skin(
        "jack", "😈 Хеллоуинская", "😈 Jack-o'-Lantern",
        Splat(listOf(0xFFFF793F, 0xFFF97316, 0xFFFACC15, 0xFFEA580C, 0xFFFDE047, 0xFFFB923C), 0xFFFEF9C3, 56f, 2.3f),
        64f, 58f,
        intact = listOf(
            Shape("M32 14 C32 8, 37 5, 41 7", stroke = 0xFF4D7C0F, width = 4f),
            Shape("M7 34 A13 18 0 1 0 33 34 A13 18 0 1 0 7 34 Z", fill = 0xFFEA580C),
            Shape("M31 34 A13 18 0 1 0 57 34 A13 18 0 1 0 31 34 Z", fill = 0xFFEA580C),
            Shape("M20 34 A12 19 0 1 0 44 34 A12 19 0 1 0 20 34 Z", fill = 0xFFF97316),
            Shape("M26 27 L22 33 L29 33 Z", fill = 0xFFFEF08A),
            Shape("M38 27 L35 33 L42 33 Z", fill = 0xFFFEF08A),
            Shape("M32 33 L29.5 37 L34.5 37 Z", fill = 0xFFFDE047),
            Shape("M21 40 L26 44 L30 40 L32 45 L34 40 L38 44 L43 40 L39 47 L25 47 Z", fill = 0xFFFEF08A),
        ),
        broken = listOf(
            Shape("M10 44 A22 7 0 1 0 54 44 A22 7 0 1 0 10 44 Z", fill = 0xFF3B2618),
            Shape("M24 41 L21 45 L27 45 Z", fill = 0xCCFEF08A),
            Shape("M40 41 L37 45 L43 45 Z", fill = 0xCCFEF08A),
            Shape("M18 42 C22 34, 28 36, 31 43", stroke = 0xFFEA580C, width = 3f),
            Shape("M45 41 C41 33, 35 36, 33 43", stroke = 0xFFD97706, width = 3f),
        ),
    ),
    // новогодние, нарисованы для телефона
    Skin(
        "santa", "🎅 Новогодняя", "🎅 Santa",
        Splat(listOf(0xFFEF4444, 0xFFF97316, 0xFFFFFFFF, 0xFFDC2626, 0xFFFB923C, 0xFFF8FAFC), 0xFFFDE047, 58f, 2.4f),
        64f, 60f,
        intact = listOf(
            Shape("M7 38 A13 17 0 1 0 33 38 A13 17 0 1 0 7 38 Z", fill = 0xFFEA580C),
            Shape("M31 38 A13 17 0 1 0 57 38 A13 17 0 1 0 31 38 Z", fill = 0xFFEA580C),
            Shape("M20 38 A12 18 0 1 0 44 38 A12 18 0 1 0 20 38 Z", fill = 0xFFF97316),
            Shape("M16 21 C19 9, 29 2, 40 4 C48 5, 54 10, 55 16 C50 12, 47 14, 47 21 Z", fill = 0xFFDC2626),
            Shape("M24 17 C27 11, 32 8, 38 8", stroke = 0x66FCA5A5, width = 2f),
            Shape("M17 22 L47 22", stroke = 0xFFF8FAFC, width = 6.5f),
            Shape("M51 17 A4 4 0 1 0 59 17 A4 4 0 1 0 51 17 Z", fill = 0xFFF8FAFC),
            Shape("M24.8 34 A2.2 2.8 0 1 0 29.2 34 A2.2 2.8 0 1 0 24.8 34 Z", fill = 0xFF1C1917),
            Shape("M34.8 34 A2.2 2.8 0 1 0 39.2 34 A2.2 2.8 0 1 0 34.8 34 Z", fill = 0xFF1C1917),
            Shape("M25 42 C28 47, 36 47, 39 42", stroke = 0xFF1C1917, width = 2f),
        ),
        broken = listOf(
            Shape("M10 45 A22 6.5 0 1 0 54 45 A22 6.5 0 1 0 10 45 Z", fill = 0xFF3B2618),
            Shape("M18 43 C22 35, 28 37, 31 43", stroke = 0xFFEA580C, width = 3f),
            Shape("M34 43 C35 33, 43 31, 48 38 L47 43 Z", fill = 0xFFDC2626),
            Shape("M34 44 L47 44", stroke = 0xFFF8FAFC, width = 3.5f),
            Shape("M47.5 38 A2.6 2.6 0 1 0 52.7 38 A2.6 2.6 0 1 0 47.5 38 Z", fill = 0xFFF8FAFC),
        ),
    ),
    Skin(
        "tree", "🎄 Ёлочная", "🎄 Christmas tree",
        Splat(listOf(0xFF16A34A, 0xFF22C55E, 0xFFEF4444, 0xFFFACC15, 0xFF38BDF8, 0xFF15803D), 0xFFFEF08A, 60f, 2.5f),
        64f, 60f,
        intact = listOf(
            Shape("M7 38 A13 17 0 1 0 33 38 A13 17 0 1 0 7 38 Z", fill = 0xFF166534),
            Shape("M31 38 A13 17 0 1 0 57 38 A13 17 0 1 0 31 38 Z", fill = 0xFF166534),
            Shape("M20 38 A12 18 0 1 0 44 38 A12 18 0 1 0 20 38 Z", fill = 0xFF15803D),
            Shape("M9 32 C20 41, 44 41, 55 32", stroke = 0xFFFACC15, width = 1.6f),
            Shape("M9 44 C20 53, 44 53, 55 44", stroke = 0xFFFACC15, width = 1.6f),
            Shape("M13.2 37 A2.8 2.8 0 1 0 18.8 37 A2.8 2.8 0 1 0 13.2 37 Z", fill = 0xFFEF4444),
            Shape("M29.2 40 A2.8 2.8 0 1 0 34.8 40 A2.8 2.8 0 1 0 29.2 40 Z", fill = 0xFF38BDF8),
            Shape("M45.2 37 A2.8 2.8 0 1 0 50.8 37 A2.8 2.8 0 1 0 45.2 37 Z", fill = 0xFFFACC15),
            Shape("M20.2 49 A2.8 2.8 0 1 0 25.8 49 A2.8 2.8 0 1 0 20.2 49 Z", fill = 0xFFF472B6),
            Shape("M38.2 49 A2.8 2.8 0 1 0 43.8 49 A2.8 2.8 0 1 0 38.2 49 Z", fill = 0xFFEF4444),
            Shape("M23.2 28 A2.4 2.4 0 1 0 28 28 A2.4 2.4 0 1 0 23.2 28 Z", fill = 0xFFFACC15),
            Shape("M36.2 28 A2.4 2.4 0 1 0 41 28 A2.4 2.4 0 1 0 36.2 28 Z", fill = 0xFF38BDF8),
            Shape("M32 3 L34.9 9.4 L41.8 10.1 L36.6 14.7 L38.1 21.5 L32 18 L25.9 21.5 L27.4 14.7 L22.2 10.1 L29.1 9.4 Z", fill = 0xFFFDE047),
        ),
        broken = listOf(
            Shape("M10 45 A22 6.5 0 1 0 54 45 A22 6.5 0 1 0 10 45 Z", fill = 0xFF052E16),
            Shape("M18 43 C22 35, 28 37, 31 43", stroke = 0xFF22C55E, width = 3f),
            Shape("M45 42 C41 35, 35 37, 33 43", stroke = 0xFF16A34A, width = 3f),
            Shape("M20.8 46 A2.2 2.2 0 1 0 25.2 46 A2.2 2.2 0 1 0 20.8 46 Z", fill = 0xFFEF4444),
            Shape("M29.8 47 A2.2 2.2 0 1 0 34.2 47 A2.2 2.2 0 1 0 29.8 47 Z", fill = 0xFFFACC15),
            Shape("M38.8 46 A2.2 2.2 0 1 0 43.2 46 A2.2 2.2 0 1 0 38.8 46 Z", fill = 0xFF38BDF8),
        ),
    ),
    Skin(
        "snow", "⛄ Снежная", "⛄ Snowy",
        Splat(listOf(0xFFF8FAFC, 0xFFE0F2FE, 0xFFBAE6FD, 0xFFFFFFFF, 0xFFCBD5E1, 0xFFEF4444), 0xFFFFFFFF, 62f, 2.7f),
        64f, 60f,
        intact = listOf(
            Shape("M32 14 C32 8, 37 5, 41 7", stroke = 0xFF92400E, width = 4f),
            Shape("M7 35 A13 18 0 1 0 33 35 A13 18 0 1 0 7 35 Z", fill = 0xFFBFDBFE),
            Shape("M31 35 A13 18 0 1 0 57 35 A13 18 0 1 0 31 35 Z", fill = 0xFFBFDBFE),
            Shape("M20 35 A12 19 0 1 0 44 35 A12 19 0 1 0 20 35 Z", fill = 0xFFF1F5F9),
            Shape("M24.7 27 A2.1 2.1 0 1 0 28.9 27 A2.1 2.1 0 1 0 24.7 27 Z", fill = 0xFF1E293B),
            Shape("M35.1 27 A2.1 2.1 0 1 0 39.3 27 A2.1 2.1 0 1 0 35.1 27 Z", fill = 0xFF1E293B),
            Shape("M31 30.5 L43 33.5 L31 35.5 Z", fill = 0xFFF97316),
            Shape("M9 42 C20 48, 44 48, 55 42", stroke = 0xFFDC2626, width = 5.5f),
            Shape("M43 46 L46 55", stroke = 0xFFB91C1C, width = 5.5f),
        ),
        broken = listOf(
            Shape("M10 45 A22 6.5 0 1 0 54 45 A22 6.5 0 1 0 10 45 Z", fill = 0xFF64748B),
            Shape("M14 44 A18 5 0 1 0 50 44 A18 5 0 1 0 14 44 Z", fill = 0xFFE2E8F0),
            Shape("M18 42 C24 37, 30 46, 37 41", stroke = 0xFFDC2626, width = 3.2f),
            Shape("M39 40 L48 43 L39 45 Z", fill = 0xFFF97316),
            Shape("M24.4 47 A1.6 1.6 0 1 0 27.6 47 A1.6 1.6 0 1 0 24.4 47 Z", fill = 0xFF1E293B),
        ),
    ),
)
