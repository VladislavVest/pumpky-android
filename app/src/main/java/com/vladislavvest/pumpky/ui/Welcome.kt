package com.vladislavvest.pumpky.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.FOREST_SCENE
import com.vladislavvest.pumpky.data.HUT_SCENE
import com.vladislavvest.pumpky.data.MILL_SCENE
import com.vladislavvest.pumpky.data.RAVENS_SCENE
import com.vladislavvest.pumpky.data.STAIRS_SCENE
import com.vladislavvest.pumpky.tr
import kotlinx.coroutines.launch

/** Знакомство: что это за приложение и зачем оно. Само показывается один раз, потом живёт в «О приложении». */
@Composable
fun WelcomeScreen(last: String, onDone: () -> Unit) {
    val app = PumpkyApp.instance
    val pager = rememberPagerState { PAGES }
    val scope = rememberCoroutineScope()
    fun to(n: Int) { scope.launch { pager.animateScrollToPage(n) } }
    BackHandler { if (pager.currentPage > 0) to(pager.currentPage - 1) else onDone() }
    ForestScene(dim = 0.42f, front = false) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.End) {
                Text(
                    tr("Пропустить", "Skip"), style = MaterialTheme.typography.labelLarge, color = Pal.Soft,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { app.sfx.click(); onDone() }.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { n ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.widthIn(max = 420.dp).fillMaxWidth().height(290.dp), contentAlignment = Alignment.Center) { Scene(n) }
                    Spacer(Modifier.height(12.dp))
                    val (title, text) = words(n)
                    Panel(Modifier.widthIn(max = 460.dp).fillMaxWidth()) {
                        Text(title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall.copy(fontSize = 21.sp, lineHeight = 27.sp), color = Pal.Gold, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(8.dp))
                        Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                    }
                }
            }
            Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(PAGES) { i -> Box(Modifier.size(if (i == pager.currentPage) 22.dp else 8.dp, 8.dp).clip(CircleShape).background(if (i == pager.currentPage) Pal.Orange else Color(0x55FFFFFF))) }
            }
            val end = pager.currentPage == PAGES - 1
            PrimaryButton(if (end) last else tr("Дальше", "Next"), Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 18.dp)) {
                if (end) onDone() else to(pager.currentPage + 1)
            }
        }
    }
}

private const val PAGES = 4

private fun words(n: Int): Pair<String, String> = when (n) {
    0 -> tr("Pumpky: дела, которые хочется делать", "Pumpky: tasks you want to do") to
        tr("Каждое дело это тыква. Запиши, что надо сделать, а когда закончишь, лопни её. Это приятнее, чем ставить галочки.", "Every task is a pumpkin. Write down what to do, and pop it when you're done. It feels better than ticking boxes.")
    1 -> tr("Время под присмотром", "Time well watched") to
        tr("Нажми ▶ под тыквой, и Pumpky посчитает, сколько ушло на дело. Поставь цель, и когда время выйдет, позовёт лесная сова.", "Tap ▶ under a pumpkin and Pumpky counts the time you spend. Set a goal, and the forest owl will call when it's reached.")
    2 -> tr("У каждой поляны свой стиль", "Every garden has its own style") to
        tr("Создай свою: лес, избушка, лестница, вороны или мельница. На каждой свои жители и секреты, а можно поставить и свою картинку. Одна для работы, другая для учёбы, и дела не смешаются.", "Create your own: a forest, a hut, stairs, ravens or a mill. Each has its own residents and secrets, and you can use your own picture too. One for work, another for study, and tasks never mix.")
    else -> tr("Лес полон секретов", "The forest is full of secrets") to
        tr("Нажимай на луну, окна, воронов, гладь кота. Всё бесплатно и без рекламы, а твои дела остаются только на телефоне.", "Tap the moon, the windows, the ravens, pet the cat. Free, no ads, and your tasks stay on your phone.")
}

@Composable
private fun BoxScope.Scene(n: Int) = when (n) {
    0 -> {
        Art(R.drawable.skin_classic, 118.dp, Modifier.align(Alignment.BottomStart).padding(bottom = 26.dp))
        Art(R.drawable.skin_ember_broken, 118.dp, Modifier.align(Alignment.BottomEnd).padding(bottom = 26.dp))
        Art(R.drawable.logo, 236.dp, Modifier.align(Alignment.Center))
    }
    1 -> {
        Art(R.drawable.skin_ember, 132.dp, Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 14.dp))
        Art(R.drawable.big_clock, 210.dp, Modifier.align(Alignment.Center).offset(x = (-24).dp))
    }
    2 -> {
        Card(FOREST_SCENE, -4f, (-112).dp, (-72).dp)
        Card(STAIRS_SCENE, 4f, 112.dp, (-72).dp)
        Card(HUT_SCENE, 0f, 0.dp, (-76).dp)
        Card(RAVENS_SCENE, -2f, (-58).dp, 74.dp)
        Card(MILL_SCENE, 2f, 58.dp, 74.dp)
    }
    else -> {
        Art(R.drawable.ghost_lady, 150.dp, Modifier.align(Alignment.CenterStart).padding(start = 6.dp))
        Art(R.drawable.witch_fly, 170.dp, Modifier.align(Alignment.TopEnd))
        Art(R.drawable.hog1, 120.dp, Modifier.align(Alignment.BottomEnd).padding(end = 26.dp))
    }
}

@Composable
private fun Art(id: Int, width: Dp, modifier: Modifier) = Image(rememberArt(id, 1), null, modifier.width(width), contentScale = ContentScale.FillWidth)

/** Поляна карточкой с названием. */
@Composable
private fun BoxScope.Card(scene: String, turn: Float, x: Dp, y: Dp) = SceneCard(scene, Modifier.align(Alignment.Center).offset(x, y).rotate(turn).size(106.dp, 138.dp), true)

@Composable
internal fun SceneCard(scene: String, modifier: Modifier, on: Boolean) {
    val shape = RoundedCornerShape(14.dp)
    Box(modifier.clip(shape).border(if (on) 2.dp else 1.dp, if (on) Pal.Amber else Color(0x4094A3B8), shape)) {
        Image(rememberArt(scenePicture(scene), 4), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = if (on) 1f else 0.6f)
        Snug {
            Text(sceneName(scene), Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xB3070910)).padding(vertical = 3.dp), style = MaterialTheme.typography.labelSmall, color = if (on) Pal.Gold else Pal.Soft, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

private fun scenePicture(scene: String) = when (scene) { HUT_SCENE -> R.drawable.hut; STAIRS_SCENE -> R.drawable.stairs; RAVENS_SCENE -> R.drawable.ravens; MILL_SCENE -> R.drawable.mill; else -> R.drawable.forest }

@Composable
private fun rememberArt(id: Int, less: Int) = LocalContext.current.resources.let { res ->
    remember(id) { BitmapFactory.decodeResource(res, id, BitmapFactory.Options().apply { inSampleSize = less }).asImageBitmap() }
}
