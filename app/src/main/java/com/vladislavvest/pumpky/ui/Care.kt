package com.vladislavvest.pumpky.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vladislavvest.pumpky.PumpkyApp
import com.vladislavvest.pumpky.R
import com.vladislavvest.pumpky.data.Backup
import com.vladislavvest.pumpky.data.Feats
import com.vladislavvest.pumpky.data.Support
import com.vladislavvest.pumpky.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date

// ---------- «Понравилось?» ----------

@Composable
fun SupportDialog(onClose: () -> Unit) {
    val app = PumpkyApp.instance
    val ctx = LocalContext.current
    fun done(state: Int) { app.prefs.supportState = maxOf(app.prefs.supportState, state); onClose() }
    // показали во второй раз — третьего не будет
    val second = remember { app.prefs.supportState == Support.LATER }
    LaunchedEffect(Unit) { app.prefs.supportState = if (second) Support.NEVER else maxOf(app.prefs.supportState, Support.LATER); app.prefs.supportDay = app.game.today() }
    ForestDialog(onClose) {
        Ico("🧡", 76.dp)
        DialogTitle(tr("Нравится Pumpky?", "Enjoying Pumpky?"))
        DialogText(tr(
            "Лес бесплатный, без рекламы, и таким останется. Делает его один человек. Если хочется помочь, поддержи автора или просто напиши, что понравилось.",
            "The forest is free, has no ads and will stay that way. One person makes it. If you'd like to help, support the author or just write what you liked.",
        ))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(tr("Поддержать", "Support"), Modifier.fillMaxWidth()) { PumpkyApp.open(ctx, PumpkyApp.SUPPORT_URL); done(Support.NEVER) }
            GhostButton(tr("💬 Написать отзыв", "💬 Send feedback"), Modifier.fillMaxWidth(), color = Pal.Gold) { PumpkyApp.open(ctx, PumpkyApp.FEEDBACK_URL); done(Support.NEVER) }
            GhostButton(tr("Позже", "Later"), Modifier.fillMaxWidth(), onClick = onClose)
            GhostButton(tr("Больше не показывать", "Don't show again"), Modifier.fillMaxWidth(), color = Pal.Muted) { done(Support.NEVER) }
        }
    }
}

// ---------- Xiaomi усыпляет приложения ----------

object Xiaomi {
    val here: Boolean get() = listOf(Build.MANUFACTURER, Build.BRAND).any { it.lowercase() in setOf("xiaomi", "redmi", "poco") }

    /** Первое окно, которое есть на этом телефоне. В крайнем случае страница приложения в настройках. */
    private fun first(ctx: Context, vararg ways: Intent) {
        val page = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
        for (i in ways.toList() + page) if (runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    }

    fun autostart(ctx: Context) = first(
        ctx, Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
        Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT),
    )

    fun battery(ctx: Context) = first(
        ctx, Intent().setComponent(ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"))
            .putExtra("package_name", ctx.packageName).putExtra("package_label", ctx.getString(R.string.app_name)),
    )
}

@Composable
fun BatteryDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    ForestDialog(onClose) {
        Ico("🔋", 76.dp)
        DialogTitle(tr("Чтобы таймер не молчал", "So the timer never goes silent"))
        DialogText(tr(
            "Xiaomi, Redmi и POCO усыпляют приложения ради батареи, и сигнал может не прозвенеть. Разреши Pumpky две вещи:",
            "Xiaomi, Redmi and POCO put apps to sleep to save battery, so the signal may not ring. Allow Pumpky two things:",
        ))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton(tr("1. Автозапуск: включи Pumpky", "1. Autostart: turn Pumpky on"), Modifier.fillMaxWidth(), color = Pal.Gold) { Xiaomi.autostart(ctx) }
            GhostButton(tr("2. Батарея: выбери «Нет ограничений»", "2. Battery: choose «No restrictions»"), Modifier.fillMaxWidth(), color = Pal.Gold) { Xiaomi.battery(ctx) }
            PrimaryButton(tr("Готово", "Done"), Modifier.fillMaxWidth(), onClick = onClose)
        }
        Text(tr("Найти снова можно в Меню, «О приложении».", "You can find this again in Menu, «About»."), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}

// ---------- Сохранение в файл ----------

@Composable
fun BackupPanel() {
    val app = PumpkyApp.instance
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf<Backup?>(null) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val text = app.game.backup().write()
            scope.launch {
                val ok = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }.isSuccess }
                note = if (ok) tr("Сохранено. Положи файл туда, где он не пропадёт вместе с телефоном: в облако или себе в сообщения.", "Saved. Keep the file somewhere safe from losing the phone: in a cloud or in a message to yourself.")
                else tr("Не получилось записать файл. Попробуй другую папку.", "Couldn't write the file. Try another folder.")
            }
        }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val b = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openInputStream(uri)!!.use { s ->
                        val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(64 * 1024)
                        while (true) { val n = s.read(buf); if (n < 0) break; out.write(buf, 0, n); check(out.size() <= Backup.MAX_BYTES) }
                        out.toString("UTF-8")
                    }
                }.getOrNull()?.let(Backup::read)
            }
            if (b == null) note = tr("Это не сохранение Pumpky или файл испорчен. Ничего не изменилось.", "This isn't a Pumpky save, or the file is damaged. Nothing has changed.") else found = b
        }
    }
    val none = tr("На телефоне нет программы для выбора файлов.", "There's no file picker on this phone.")

    Panel(Modifier.fillMaxWidth()) {
        Text(
            tr("Поляны, статистика, достижения и настройки одним файлом. Пригодится, если сменишь телефон или удалишь приложение. Своих картинок и трека в файле нет.",
                "Gardens, stats, achievements and settings in one file. Handy if you change phones or remove the app. Your own pictures and track are not included."),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(12.dp))
        PrimaryButton(tr("Сохранить в файл", "Save to a file"), Modifier.fillMaxWidth()) { runCatching { save.launch("Pumpky-${LocalDate.now()}.json") }.onFailure { note = none } }
        Spacer(Modifier.height(12.dp))
        GhostButton(tr("Загрузить из файла", "Load from a file"), Modifier.fillMaxWidth(), color = Pal.Gold) { runCatching { load.launch(arrayOf("*/*")) }.onFailure { note = none } }
        note?.let { Text(it, Modifier.fillMaxWidth().padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium, color = Pal.Amber, textAlign = TextAlign.Center) }
    }

    found?.let { b -> RestoreDialog(b, { found = null }) { found = null; app.game.restore(b); note = tr("Готово, всё на месте.", "Done, everything is back.") } }
}

@Composable
fun RestoreDialog(b: Backup, onNo: () -> Unit, onYes: () -> Unit) = ForestDialog(onNo) {
    val st = b.world.stats
    DialogTitle(tr("Загрузить это сохранение?", "Load this save?"))
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Fact(tr("Сохранено", "Saved"), DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(b.savedAt)))
        Fact(tr("Полян", "Gardens"), "${b.world.glades.size}")
        Fact(tr("Лопнуто тыкв", "Pumpkins popped"), "${st.allPopped}")
        Fact(tr("Достижений", "Achievements"), "${st.achieved.count { it in Feats.ALL }}")
    }
    DialogText(tr("Всё, что сейчас в приложении, заменится. Вернуть его будет нельзя, поэтому сначала можно сохранить и его.", "Everything in the app now will be replaced and can't be brought back, so you may want to save it first."))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GhostButton(tr("Отмена", "Cancel"), Modifier.weight(1f), onClick = onNo)
        PrimaryButton(tr("Загрузить", "Load"), Modifier.weight(1f), onClick = onYes)
    }
}
