package com.vladislavvest.pumpky.ui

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vladislavvest.pumpky.PumpkyApp

private fun click(f: () -> Unit): () -> Unit = { PumpkyApp.instance.sfx.click(); f() }

val CardShape = RoundedCornerShape(16.dp)

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Color(0xE61C243A), Color(0xEE101523))))
            .border(1.dp, Color(0x47FF9F43), RoundedCornerShape(20.dp)).padding(16.dp),
        content = content,
    )
}

/** Тесные места: крупный шрифт телефона здесь растёт, но не настолько, чтобы слова рвались посередине. */
@Composable
fun Snug(content: @Composable () -> Unit) {
    val d = androidx.compose.ui.platform.LocalDensity.current
    if (d.fontScale <= SNUG) content()
    else androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, SNUG), content = content)
}
private const val SNUG = 1.06f

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.then(if (enabled) Modifier.shadow(10.dp, shape, ambientColor = Pal.Orange, spotColor = Pal.Orange) else Modifier).clip(shape)
            .background(Brush.linearGradient(if (enabled) listOf(Color(0xFFFFB142), Color(0xFFFF793F)) else listOf(Color(0xFF4B5563), Color(0xFF374151))))
            .clickable(enabled = enabled, onClick = click(onClick)).heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Snug { Text(text, style = MaterialTheme.typography.labelLarge, color = if (enabled) Color(0xFF16120E) else Pal.Muted, textAlign = TextAlign.Center) } }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, color: Color = Pal.Soft, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.clip(shape).background(Color(0x12FFFFFF)).border(1.dp, Color(0x2BFFFFFF), shape)
            .clickable(onClick = click(onClick)).heightIn(min = 46.dp).padding(horizontal = 9.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) { Snug { Text(text, style = MaterialTheme.typography.labelMedium, color = color, textAlign = TextAlign.Center) } }
}

/** Чья-то реплика. */
@Composable
fun Cloud(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Text(text, modifier.clip(shape).background(Color(0xF00A0E18)).border(1.dp, Color(0x8CFFB142), shape).padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium, color = Pal.Gold, textAlign = TextAlign.Center)
}

/** Маленькая плашка-выбор. */
@Composable
fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.clip(shape).background(if (selected) Color(0x40FF9F43) else Color(0x990F172A))
            .border(1.dp, if (selected) Pal.Amber else Color(0x4094A3B8), shape)
            .clickable(onClick = click(onClick)).heightIn(min = 40.dp).padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) { Snug { Text(text, style = MaterialTheme.typography.labelMedium, color = if (selected) Pal.Gold else Pal.Soft, textAlign = TextAlign.Center) } }
}

@Composable
fun RoundButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.size(44.dp).clip(CircleShape).background(Color(0x33FF9F43)).border(1.dp, Color(0x66FFB142), CircleShape)
            .clickable(enabled = enabled, onClick = click(onClick)),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleLarge, color = if (enabled) Pal.Amber else Pal.Muted) }
}

/** Окно в стиле леса. Длинный текст прокручивается. */
@Composable
fun ForestDialog(onDismiss: () -> Unit, dismissable: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismiss, DialogProperties(dismissOnBackPress = dismissable, dismissOnClickOutside = dismissable, usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 460.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF1C243A), Color(0xFF101523))))
                .border(1.dp, Color(0x55FF9F43), RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun DialogTitle(text: String) = Text(text, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)

@Composable
fun DialogText(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)

// ---------- Строки настроек ----------

@Composable
fun ToggleRow(title: String, value: Boolean, note: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(remember0(), null) { click { onChange(!value) }() }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            value, { click { onChange(it) }() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Pal.Night, checkedTrackColor = Pal.Orange,
                uncheckedThumbColor = Pal.Muted, uncheckedTrackColor = Pal.Dusk, uncheckedBorderColor = Color(0x5594A3B8),
            ),
        )
    }
}

@Composable
private fun remember0() = androidx.compose.runtime.remember { MutableInteractionSource() }

@Composable
fun SliderRow(title: String, value: Int, range: IntRange, label: (Int) -> String = { "$it%" }, onDone: () -> Unit = {}, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(label(value), style = MaterialTheme.typography.labelMedium, color = Pal.Amber)
        }
        Slider(
            value.toFloat(), { v -> val n = Math.round(v); if (n != value) onChange(n) },
            valueRange = range.first.toFloat()..range.last.toFloat(), onValueChangeFinished = onDone,
            colors = forestSlider(),
        )
    }
}

@Composable
fun forestSlider() = SliderDefaults.colors(thumbColor = Pal.Amber, activeTrackColor = Pal.Orange, inactiveTrackColor = Pal.Dusk)

@Composable
fun StepRow(title: String, value: Int, range: IntRange, step: Int = 1, label: (Int) -> String = { "$it" }, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        RoundButton("−", enabled = value > range.first) { onChange((value - step).coerceIn(range)) }
        Text(label(value), Modifier.widthIn(min = 64.dp), style = MaterialTheme.typography.labelLarge, color = Pal.Gold, textAlign = TextAlign.Center)
        RoundButton("+", enabled = value < range.last) { onChange((value + step).coerceIn(range)) }
    }
}

@Composable
fun LinkRow(title: String, note: String? = null, color: Color = Pal.Text, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = click(onClick)).heightIn(min = 48.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val (icon, name) = leadIcon(title)
        if (icon != null) Ico(icon, 34.dp)
        Column(Modifier.weight(1f).padding(start = if (icon != null) 12.dp else 0.dp)) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = color)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall)
        }
        Text("›", style = MaterialTheme.typography.titleLarge, color = Pal.Muted)
    }
}
