package com.vladislavvest.pumpky

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.vladislavvest.pumpky.notify.Notifier
import com.vladislavvest.pumpky.ui.AppRoot
import com.vladislavvest.pumpky.ui.PumpkyTheme
import com.vladislavvest.pumpky.ui.SplashScreen
import com.vladislavvest.pumpky.ui.UpdateDialog
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val app get() = application as PumpkyApp
    private var ticker: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) app.updater.check(silent = true)
        // сработал сигнал: сразу показываем поляну, без заставки
        val w = app.game.world
        val skipSplash = savedInstanceState != null || w.alarmRang || w.glades.any { it.goalReached > 0 || it.breakOver || (it.pumpkins + it.kept).any { p -> p.rang } }
        setContent {
            PumpkyTheme {
                var splashDone by rememberSaveable { mutableStateOf(skipSplash) }
                if (!splashDone) {
                    SplashScreen { splashDone = true }
                    BackHandler { splashDone = true }
                    return@PumpkyTheme
                }
                AppRoot()
                AskNotifications()
                UpdateDialog()
            }
        }
    }

    /** Разрешение на уведомления спрашиваем, когда впервые запустили таймер: тогда понятно зачем. */
    @androidx.compose.runtime.Composable
    private fun AskNotifications() {
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { app.game.changed() }
        val w = app.game.world
        val need = w.alarmAt != null || w.glades.any { it.anyRunning || it.goalSince != null || (it.pumpkins + it.kept).any { p -> p.remindAt != null } }
        LaunchedEffect(need) {
            if (need && Build.VERSION.SDK_INT >= 33 && !app.prefs.askedNotify && !Notifier.allowed(this@MainActivity)) {
                app.prefs.askedNotify = true
                ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        app.foreground = true
        ticker = lifecycleScope.launch { while (true) { app.game.tick(); delay(250) } }
        val u = app.updater
        if (u.lastCheckMs > 0 && System.currentTimeMillis() - u.lastCheckMs > 6L * 3_600_000) u.check(silent = true)
    }

    override fun onStop() {
        super.onStop()
        ticker?.cancel()
        app.foreground = false
    }
}
