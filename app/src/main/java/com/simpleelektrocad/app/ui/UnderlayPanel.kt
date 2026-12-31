package com.simpleelektrocad.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import com.simpleelektrocad.app.AppViewModel
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.model.PlanLevel

/** The architect's plan under a level: load it, set its scale, turn it, make it paler, choose the layers of a DXF. */
@Composable
fun UnderlayPanel(vm: AppViewModel, level: PlanLevel, loading: Boolean, onOpen: () -> Unit, onScale: () -> Unit, onTrace: () -> Unit) {
    val small = MaterialTheme.typography.bodySmall
    if (loading) {
        Text(tr("Загружаю план…"), style = small)
        LinearProgressIndicator(Modifier.fillMaxWidth())
        return
    }
    val u = level.underlay
    if (u == null) {
        Text(tr("Загрузите план архитектора и обведите по нему комнаты."), style = MaterialTheme.typography.titleSmall)
        Text(tr("Подходит картинка (JPG, PNG) или чертёж DXF. DWG сначала сохраните в CAD как DXF."), style = small)
        Actions { Button(onClick = onOpen) { Text(tr("Загрузить план")) } }
        return
    }
    fun edit(f: (com.simpleelektrocad.core.model.PlanUnderlay) -> com.simpleelektrocad.core.model.PlanUnderlay) = vm.setUnderlay(level.id, f)
    Text(u.name, style = MaterialTheme.typography.titleSmall)
    Text(tr("{0} × {1} м · тяните план пальцем, чтобы передвинуть", metres(u.w * u.scale), metres(u.h * u.scale)), style = small)
    Actions {
        Button(onClick = onScale) { Text(tr("Масштаб по двум точкам")) }
        OutlinedButton(onClick = onTrace) { Text(tr("Обвести комнату")) }
        FilterChip(selected = u.visible, onClick = { edit { it.copy(visible = !it.visible) } }, label = { Text(tr("Показывать")) })
        OutlinedButton(onClick = onOpen) { Text(tr("Заменить")) }
        IconButton(onClick = { vm.removeUnderlay(level.id) }) { Icon(Icons.Default.Delete, tr("Удалить подложку")) }
    }
    PanelLabel(tr("Непрозрачность: {0} %", u.opacity))
    Slider(u.opacity.toFloat(), { v -> vm.previewUnderlay(level.id) { it.copy(opacity = v.toInt()) } }, Modifier.fillMaxWidth().testTag("opacity"), valueRange = 5f..100f, onValueChangeFinished = vm::endDrag)
    PanelLabel(tr("Поворот: {0}°", metres(u.rotation)))
    Actions {
        OutlinedButton(onClick = { edit { it.turned(-90.0) } }) { Text("−90°") }
        OutlinedButton(onClick = { edit { it.turned(-0.5) } }) { Text("−0,5°") }
        OutlinedButton(onClick = { edit { it.turned(0.5) } }) { Text("+0,5°") }
        OutlinedButton(onClick = { edit { it.turned(90.0) } }) { Text("+90°") }
    }
    CheckRow(tr("Печатать вместе с планом"), u.print) { v -> edit { it.copy(print = v) } }
    // on a phone the panel lies over the plan: no room there for a long list
    if (LocalWide.current && u.layers.size > 1) {
        PanelLabel(tr("Слои чертежа"))
        u.layers.forEach { l -> CheckRow(l.name, !l.hidden) { on -> edit { p -> p.copy(layers = p.layers.map { if (it.name == l.name) it.copy(hidden = !on) else it }) } } }
    }
}

@Composable
private fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onChange)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }

/** The real distance between the two points; [now]: what it is at the present scale. */
@Composable
fun DistanceDialog(now: Double, onSave: (Double) -> Unit, onClose: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val m = text.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it < 1000 }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(tr("Расстояние между точками")) },
        text = {
            OutlinedTextField(
                text, { text = it }, label = { Text(tr("Расстояние, м")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                supportingText = { Text(tr("Сейчас на плане: {0} м", fmtNum(Math.round(now * 100) / 100.0))) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        confirmButton = { TextButton(onClick = { m?.let(onSave) }, enabled = m != null) { Text(tr("Применить")) } },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Отмена")) } },
    )
}
