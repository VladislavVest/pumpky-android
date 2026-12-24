package com.vladislavvest.pumpky.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.tr

/** Что было на скриншоте у ворона. */
enum class Postcard { TODO, CHAT, WEATHER, SEARCH, BANK, HEDGEHOG, DIET, REVIEW }

/** Скриншоты показываем по кругу в случайном порядке: пока не посмотришь все, они не повторяются. */
object Postcards {
    private val left = ArrayDeque<Postcard>()
    fun next(): Postcard {
        if (left.isEmpty()) left += Postcard.entries.shuffled()
        return left.removeFirst()
    }
}

private val Ink = Color(0xFF241C2E)
private val Faint = Color(0xFF7A7086)

/** Скриншот раскрылся на весь экран. Отсюда можно перейти к Crowbox, а можно просто посмеяться и закрыть. */
@Composable
fun PostcardView(card: Postcard, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val open = remember { Animatable(0f) }
    LaunchedEffect(card) { open.snapTo(0f); open.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)) }
    BackHandler(onBack = onClose)
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = (open.value * 2f).coerceIn(0f, 1f) }.background(Color(0xD9070910)).clickable(remember { MutableInteractionSource() }, null, onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp, vertical = 14.dp).widthIn(max = 380.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(tr("Ворон нёс вот это", "The raven was carrying this"), style = MaterialTheme.typography.titleMedium, color = Pal.Gold)
            val shape = RoundedCornerShape(24.dp)
            Column(
                Modifier.graphicsLayer { scaleX = 0.25f + 0.75f * open.value; scaleY = scaleX; rotationZ = -34f * (1f - open.value) - 1.6f }
                    .fillMaxWidth().clip(shape).background(Color(0xFFFAF4EA)).border(5.dp, Color(0xFF15121C), shape).clickable(remember { MutableInteractionSource() }, null) {}.padding(5.dp),
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp)) {
                    Text("23:57", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = Faint)
                    Text(tr("Лес 1G · 13%", "Forest 1G · 13%"), style = MaterialTheme.typography.labelSmall, color = Faint)
                }
                Page(card)
            }
            Spacer(Modifier.height(2.dp))
            PrimaryButton(tr("Посмотреть Crowbox", "See Crowbox"), Modifier.fillMaxWidth()) { PumpkyApp.open(ctx, PumpkyApp.CROWBOX_URL) }
            Text(tr("Crowbox: ворон, который наводит порядок в твоих скриншотах", "Crowbox: a raven that tidies up your screenshots"), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            GhostButton(tr("Отпустить ворона", "Let the raven go"), Modifier.fillMaxWidth(), onClick = onClose)
        }
    }
}

@Composable
private fun Line(text: String, color: Color = Ink, big: Boolean = false, modifier: Modifier = Modifier) =
    Text(text, modifier, style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, color = color)

@Composable
private fun Small(text: String, modifier: Modifier = Modifier, color: Color = Faint) = Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = color)

@Composable
private fun Body(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content)

@Composable
private fun Head(text: String, color: Color) = Text(text, Modifier.fillMaxWidth().background(color).padding(horizontal = 16.dp, vertical = 10.dp), style = MaterialTheme.typography.titleMedium, color = Color.White)

@Composable
private fun Photo(id: Int, tall: Int = 190) = Box(
    Modifier.fillMaxWidth().height(tall.dp).background(Brush.verticalGradient(listOf(Color(0xFF26304E), Color(0xFF5B3A4E), Color(0xFFC46A34)))), contentAlignment = Alignment.BottomCenter,
) { Image(painterResource(id), null, Modifier.height((tall - 14).dp), contentScale = ContentScale.Fit) }

@Composable
private fun Page(card: Postcard) {
    when (card) {
        Postcard.TODO -> { Head(tr("Заметки ворона", "Raven's notes"), Color(0xFFD98A1F)); Body {
            Line(tr("План на неделю", "Plan for the week"), big = true)
            listOf(
                true to tr("Украсть шапку у тыквы", "Steal the pumpkin's hat"), true to tr("Вернуть шапку", "Return the hat"), true to tr("Украсть ещё раз, красиво", "Steal it again, with style"),
                false to tr("Перестать красть шапки", "Stop stealing hats"), false to tr("Найти скриншот №4812. Там было что-то важное", "Find screenshot #4812. It was something important"), false to tr("Вспомнить, что было важное", "Remember what was important"),
            ).forEach { (done, what) ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(Modifier.padding(top = 3.dp).size(16.dp).clip(RoundedCornerShape(4.dp)).background(if (done) Color(0xFFD98A1F) else Color.Transparent).border(1.5.dp, Color(0xFFD98A1F), RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) { if (done) androidx.compose.material3.Text("✓", color = Color.White, fontSize = 11.sp, lineHeight = 13.sp) }
                    Spacer(Modifier.width(10.dp))
                    Line(what, if (done) Faint else Ink)
                }
            }
        } }
        Postcard.CHAT -> { Head(tr("Ведьма (не брать трубку)", "Witch (don't pick up)"), Color(0xFF5E3B8C)); Body {
            Say(tr("Ты где?", "Where are you?"), false); Say(tr("Лечу", "On my way"), true)
            Say(tr("Ты это писал час назад", "You said that an hour ago"), false); Say(tr("Ветер встречный", "Headwind"), true)
            Say(tr("Я тебя в окно вижу. Ты сидишь на заборе", "I can see you from the window. You're sitting on the fence"), false)
            Say(tr("Это другой ворон", "That's another raven"), true); Small(tr("Ведьма печатает…", "Witch is typing…"))
        } }
        Postcard.WEATHER -> Column(Modifier.background(Brush.verticalGradient(listOf(Color(0xFF26335C), Color(0xFF7A5470))))) { Body {
            Text(tr("Тёмный лес", "Dark forest"), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, color = Color.White, textAlign = TextAlign.Center)
            Text("−2°", Modifier.fillMaxWidth(), style = MaterialTheme.typography.displaySmall.copy(fontSize = 54.sp), color = Color.White, textAlign = TextAlign.Center)
            listOf(
                tr("🌙 Вечером", "🌙 Evening") to tr("местами призраки", "scattered ghosts"), tr("🌧 Ночью", "🌧 Night") to tr("ведьмы, порывами до 40 мётел в час", "witches, gusts up to 40 brooms per hour"),
                tr("🍂 Утром", "🍂 Morning") to tr("туман и чувство, что кто-то смотрит", "fog and a feeling of being watched"), tr("🎃 Завтра", "🎃 Tomorrow") to tr("то же самое, но в пятницу", "the same, but on a Friday"),
            ).forEach { (a, b) -> Row { Line(a, Color.White, modifier = Modifier.width(104.dp)); Line(b, Color(0xFFE6DFF5), modifier = Modifier.weight(1f)) } }
            Small(tr("Ощущается как: жутковато", "Feels like: spooky"), color = Color(0xFFCFC4E8))
        } }
        Postcard.SEARCH -> Body {
            Text(tr("🐈  как поймать светлячка|", "🐈  how to catch a firefly|"), Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).border(1.dp, Color(0xFFB9AEC6), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium, color = Ink)
            listOf(
                tr("как поймать светлячка", "how to catch a firefly"), tr("светлячок смеётся надо мной что делать", "firefly laughs at me what to do"), tr("можно ли есть светлячков", "can you eat fireflies"),
                tr("сидеть и смотреть вверх с достоинством", "how to sit looking up with dignity"), tr("почему хозяин лопает тыквы без меня", "why does my human pop pumpkins without me"), tr("где еда", "where is food"),
            ).forEach { Line("⌕  $it") }
            Small(tr("История поиска: кошка, сегодня", "Search history: the cat, today"))
        }
        Postcard.BANK -> { Head(tr("Семечко-Банк", "Seed Bank"), Color(0xFF2F7D4F)); Body {
            Small(tr("На счету", "Balance")); Line(tr("1 274 семечка", "1,274 seeds"), big = true)
            listOf(
                tr("Лопнул тыкву", "Popped a pumpkin") to "+34", tr("Ёжик, перевод «за молчание»", "Hedgehog, transfer “for silence”") to "−12", tr("Подписка «Полная луна», раз в месяц", "“Full Moon” subscription, monthly") to "−99",
                tr("Штраф: каркал после полуночи", "Fine: cawing after midnight") to "−50", tr("Кэшбэк мышами", "Cashback in bats") to tr("+3 мыши", "+3 bats"),
            ).forEach { (a, b) -> Row { Line(a, modifier = Modifier.weight(1f)); Spacer(Modifier.width(8.dp)); Line(b, if (b.startsWith("+")) Color(0xFF2F7D4F) else Color(0xFFB4413A)) } }
        } }
        Postcard.HEDGEHOG -> Column { Post(tr("ёжик_за_камнем", "hedgehog_behind_a_stone"), tr("только что", "just now")); Photo(R.drawable.hog2); Body {
            Line(tr("Сегодня меня потрогали пальцем. Фыркнул. Горжусь собой.", "Someone poked me with a finger today. I snorted. Proud of myself."))
            Small(tr("Нравится: 312, из них 300 листьев", "312 likes, 300 of them leaves")); Small(tr("сова: угу", "owl: hoo")); Small(tr("оборотень: сильно", "werewolf: powerful"))
        } }
        Postcard.DIET -> Column { Post(tr("скелет.фитнес", "skeleton.fitness"), tr("реклама", "sponsored")); Row(Modifier.fillMaxWidth()) {
            listOf(tr("ДО", "BEFORE"), tr("ПОСЛЕ", "AFTER")).forEach { Box(Modifier.weight(1f)) { Photo(R.drawable.bones1, 130); Text(it, Modifier.padding(8.dp), style = MaterialTheme.typography.labelMedium, color = Color.White) } }
        }; Body {
            Line(tr("Похудел за 300 лет. Без диет, без спорта, без кожи.", "Lost weight in 300 years. No diets, no gym, no skin."))
            Small(tr("гость_с_фонарём: разницы не вижу, посветил дважды", "lantern_guest: can't see the difference, checked twice with a light"))
        } }
        Postcard.REVIEW -> Column { Head(tr("Отзывы: Луна", "Reviews: the Moon"), Color(0xFF3C4F86)); Photo(R.drawable.wolf1, 170); Body {
            Row { Line("★★★★★", Color(0xFFE09A1C)); Spacer(Modifier.width(8.dp)); Small(tr("оборотень, постоянный гость", "werewolf, regular guest"), Modifier.padding(top = 2.dp)) }
            Line(tr("Хожу сюда каждый месяц. Вид отличный, акустика супер, вою от души. Соседи жалуются, но звезду за это не сниму.", "I come here every month. Great view, superb acoustics, I howl my heart out. The neighbours complain, but I won't take a star off for that."))
            Small(tr("Ответ владельца: спасибо, ждём в полнолуние", "Reply from the owner: thanks, see you at the full moon"))
        } }
    }
}

@Composable
private fun Post(name: String, note: String) = Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(30.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFFFB142), Color(0xFF8A3FD1)))))
    Spacer(Modifier.width(10.dp))
    Column { Text(name, style = MaterialTheme.typography.labelLarge, color = Ink); Small(note) }
}

@Composable
private fun Say(text: String, mine: Boolean) = Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
    Text(text, Modifier.widthIn(max = 230.dp).clip(RoundedCornerShape(15.dp)).background(if (mine) Color(0xFFE3D3F7) else Color(0xFFEDE4D6)).padding(horizontal = 13.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium, color = Ink)
}
