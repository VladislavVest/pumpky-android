package com.vladislavvest.pumpky.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.data.Jokes
import com.vladislavvest.pumpky.tr
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Падающая звезда: редкая, летит поверх всего. Успел коснуться — загадывай. */
class Star {
    private var at = -100f
    private var from = Offset.Zero
    private var side = 1f
    private var caughtAt = -100f
    private var spot = Offset.Zero
    private val soon = Chance(170f, 380f)

    fun fly(t: Float) {
        if (t - at in 0f..FLIGHT) return
        at = t; side = if (Random.nextBoolean()) 1f else -1f
        from = Offset(if (side > 0) -0.05f + 0.15f * Random.nextFloat() else 1.05f - 0.15f * Random.nextFloat(), 0.09f + 0.08f * Random.nextFloat())
    }

    /** Время идёт, только пока лес на экране и человек не в фокусе. */
    fun tick(t: Float, dt: Float) { if (soon.due(dt)) fly(t) }

    /** Где она сейчас, null — не летит. */
    fun place(t: Float, size: Size): Offset? = if (t - at in 0f..FLIGHT) way((t - at) / FLIGHT, size) else null

    private fun way(u: Float, size: Size) = Offset((from.x + side * 0.86f * u) * size.width, (from.y + 0.17f * u + 0.07f * u * u) * size.height)

    fun catch(t: Float, size: Size): Boolean {
        spot = place(t, size) ?: return false
        caughtAt = t; at = -100f
        return true
    }

    fun DrawScope.draw(t: Float) {
        val u = (t - at) / FLIGHT
        if (u in 0f..1f) {
            val a = smooth(u / 0.10f) * (1f - smooth((u - 0.82f) / 0.18f))
            val h = way(u, size)
            // хвост гаснет к концу, по пути сыплются искры
            for (i in 0 until 9) {
                val p = way(u - 0.017f * i, size); val q = way(u - 0.017f * (i + 1), size); val k = 1f - i / 9f
                drawLine(Color(0xFFCFE2FF).copy(alpha = 0.75f * a * k * k), q, p, (4.2f * k + 0.6f) * density, StrokeCap.Round)
            }
            repeat(7) { i -> val v = ((t * 1.6f + i / 7f) % 1f); val p = way(u - 0.13f * v, size); drawCircle(Color(0xFFFFF3C4).copy(alpha = a * (1f - v)), 1.3f * density, p + Offset(9f * density * sin(i * 2.4f) * v, 16f * density * v)) }
            val r = 19f * density
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = a), Color(0xFFBFD8FF).copy(alpha = 0.45f * a), Color.Transparent), h, r), r, h)
        }
        val s = t - caughtAt
        if (s in 0f..1.8f) repeat(26) { i ->
            val v = 1f - (1f - s / 1.8f) * (1f - s / 1.8f)
            val g = i * 2 * PI.toFloat() / 26; val far = (34f + i * 37 % 46) * v * density
            drawCircle((if (i % 2 == 0) Color(0xFFFFF3C4) else Color(0xFFBFD8FF)).copy(alpha = 1f - s / 1.8f), 2.3f * (1.2f - v) * density, spot + Offset(cos(g) * far, sin(g) * far + 18f * density * v * v))
        }
    }

    companion object { const val FLIGHT = 3.2f }
}

/** Что сова думает о желании. Знакомые слова узнаёт, на остальное отвечает из запаса. */
object Wish {
    private val KNOWN: List<Triple<Regex, String, String>> = listOf(
        Triple(Regex("спать|поспать|высп|\\bсон\\b|sleep|nap"), "Сон? Наконец-то разумный человек. Ложись, я посторожу", "Sleep? At last, a sensible person. Go to bed, I'll keep watch"),
        Triple(Regex("ден[ье]г|миллион|богат|зарплат|money|rich|million"), "Деньги? Вороны сказали, что поделятся. Соврали, конечно", "Money? The ravens said they'd share. They lied, of course"),
        Triple(Regex("любов|любви|влюб|love"), "Любовь? Начни с кошки. Она примет и колбасой", "Love? Start with the cat. She accepts sausage too"),
        Triple(Regex("кот[аиыу]?\\b|кошк|котик|котён|\\bcat|kitten"), "Кошку? Одна уже ходит внизу и делает вид, что главная", "A cat? One already walks down there and acts like the boss"),
        Triple(Regex("отпуск|мор[еяю]\\b|отдых|vacation|\\bsea\\b|holiday"), "Отдых? Одобряю. Я отдыхаю каждый день, с рассвета", "A holiday? Approved. I take one every day, from dawn"),
        Triple(Regex("здоров|health"), "Самое мудрое желание за ночь. Принято без очереди", "The wisest wish tonight. Accepted, no queue"),
        Triple(Regex("ничего|не знаю|nothing|don.t know"), "Ничего не надо? Завидую. Исполнено немедленно", "You need nothing? I'm jealous. Granted at once"),
    )

    fun answer(wish: String): String = KNOWN.firstOrNull { it.first.containsMatchIn(wish.lowercase()) }?.let { tr(it.second, it.third) } ?: Jokes.next(Jokes.Kind.WISH)
}

/** Поймал звезду: загадай желание, вслух или про себя. Текст никуда не сохраняется. */
@Composable
fun WishDialog(onClose: () -> Unit) {
    val app = PumpkyApp.instance
    var wish by remember { mutableStateOf("") }
    var reply by remember { mutableStateOf<String?>(null) }
    fun ask() { if (reply == null) { reply = Wish.answer(wish); app.sfx.hoot() } }
    ForestDialog(onClose) {
        val said = reply
        if (said == null) {
            DialogTitle(tr("Звезда поймана!", "You caught a star!"))
            DialogText(tr("Загадай желание. Можно написать, а можно про себя: сова всё равно узнает.", "Make a wish. Type it or keep it to yourself: the owl will know anyway."))
            OutlinedTextField(
                wish, { if (it.length <= 60) wish = it }, Modifier.fillMaxWidth(),
                placeholder = { Text(tr("Хочу…", "I wish…"), color = Pal.Muted) }, textStyle = MaterialTheme.typography.bodyLarge, maxLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { ask() }),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Pal.Amber, unfocusedBorderColor = Pal.PanelBorder, cursorColor = Pal.Orange),
            )
            PrimaryButton(tr("Загадать", "Make a wish"), Modifier.fillMaxWidth()) { ask() }
        } else {
            OwlHead()
            if (wish.isNotBlank()) Text("«${wish.trim()}»", style = MaterialTheme.typography.bodyMedium, color = Pal.Muted, textAlign = TextAlign.Center)
            DialogTitle(said)
            PrimaryButton(tr("Спасибо, сова", "Thank you, owl"), Modifier.fillMaxWidth(), onClick = onClose)
        }
    }
}
