package com.simpleelektrocad.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simpleelektrocad.app.AppViewModel
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Category
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.Standards

/** Edits the properties of one block; fields depend on the block type. */
@Composable
fun BlockEditDialog(block: Block, onSave: (Block) -> Unit, onDismiss: () -> Unit) {
    var b by remember(block.id) { mutableStateOf(block) }
    var countText by remember(block.id) { mutableStateOf(block.count.toString()) }
    var powerText by remember(block.id) { mutableStateOf(block.powerW?.toString() ?: "") }
    var lengthText by remember(block.id) { mutableStateOf(block.cableLengthM?.toString() ?: "") }
    val t = b.type

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${t.ru} · ${t.nl}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(b.label, { b = b.copy(label = it) }, label = { Text("Подпись") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (t.category == Category.PROTECTION || t == BlockType.AUTOMAAT || t == BlockType.TRANSFORMATOR) {
                    OutlinedTextField(b.tag, { b = b.copy(tag = it.trim()) }, label = { Text("Обозначение EPLAN (пусто = авто, напр. -F3)") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                }

                if (t.category == Category.CONSUMER || t.category == Category.CONTROL || t == BlockType.AUTOMAAT) {
                    OutlinedTextField(b.room, { b = b.copy(room = it) }, label = { Text("Помещение (Keuken, Badkamer…)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                if (t.category == Category.CONSUMER || t == BlockType.SCHAKELAAR) {
                    OutlinedTextField(
                        countText, { countText = it; it.toIntOrNull()?.let { n -> b = b.copy(count = n.coerceIn(1, 99)) } },
                        label = { Text("Количество") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (t.category == Category.CONSUMER) {
                    OutlinedTextField(
                        powerText, { powerText = it; b = b.copy(powerW = it.toIntOrNull()) },
                        label = { Text("Мощность, Вт (пусто = ${t.defaultPowerW})") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (t.category == Category.SUPPLY || t.category == Category.PROTECTION || t == BlockType.AUTOMAAT) {
                    val options = if (t == BlockType.DIFFERENTIEEL) Standards.standardRcdAmpere else Standards.standardBreakers
                    ChoiceField("Номинал", (options + listOfNotNull(b.ampere)).distinct().sorted(), b.ampere ?: options.first(), { "$it A" }) {
                        b = b.copy(ampere = it)
                    }
                    ChoiceField("Полюса", listOf(2, 3, 4), b.poles, { when (it) { 4 -> "4P (3N~400V)"; 3 -> "3P (3~230/400V)"; else -> "2P (230V)" } }) { b = b.copy(poles = it, cableCores = null) }
                }
                if (t == BlockType.DIFFERENTIEEL) {
                    ChoiceField("Чувствительность", listOf(30, 100, 300), b.sensitivityMa ?: 300, { "$it mA" }) { b = b.copy(sensitivityMa = it) }
                    ChoiceField("Тип УЗО", listOf("AC", "A", "B"), b.rcdType ?: "A", { "Тип $it" }) { b = b.copy(rcdType = it) }
                }
                if (t == BlockType.AUTOMAAT) {
                    ChoiceField("Сечение кабеля", Standards.maxAmpereForSection.keys.toList(), b.cableSection ?: 2.5,
                        { "$it мм² (макс. ${Standards.maxAmpere(it)} A)" }) { b = b.copy(cableSection = it) }
                    ChoiceField("Тип кабеля", listOf("XVB", "VOB", "EXVB", "XGB", "XFVB"), b.cableType ?: "XVB", { it }) { b = b.copy(cableType = it) }
                    ChoiceField("Жилы", listOf(2, 3, 4, 5), b.effectiveCores, { "${it}G" }) { b = b.copy(cableCores = it) }
                    ChoiceField("Кривая", listOf("B", "C", "D"), b.effectiveCurve, { "Кривая $it" }) { b = b.copy(curve = it) }
                    OutlinedTextField(
                        lengthText, { lengthText = it; b = b.copy(cableLengthM = it.replace(',', '.').toDoubleOrNull()?.takeIf { v -> v > 0 }) },
                        label = { Text("Длина кабеля, м (для ΔU и Ik)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(b); onDismiss() }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
fun SettingsDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val current by vm.apiKey.collectAsStateWithLifecycle()
    var key by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Настройки ИИ (Claude)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Проверка по AREI, автоисправление и офлайн-сборка схемы работают без интернета. " +
                        "Ключ Anthropic API нужен только для функций «Собрать с Claude» и «Анализ схемы». " +
                        "Ключ хранится только на этом устройстве.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    key, { key = it }, label = { Text("Anthropic API key") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { vm.setApiKey(key); onDismiss() }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
fun ProjectDialog(project: Project, onSave: (Project) -> Unit, onDismiss: () -> Unit) {
    var p by remember { mutableStateOf(project) }
    var znet by remember { mutableStateOf(project.networkImpedanceOhm.toString()) }
    @Composable
    fun field(value: String, label: String, set: (String) -> Unit) =
        OutlinedTextField(value, set, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Свойства проекта / штамп") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                field(p.name, "Название") { p = p.copy(name = it) }
                field(p.address, "Адрес установки") { p = p.copy(address = it) }
                field(p.client, "Заказчик (Klant)") { p = p.copy(client = it) }
                field(p.clientAddress, "Адрес заказчика") { p = p.copy(clientAddress = it) }
                field(p.boardNumber, "Номер щита (Bordnummer)") { p = p.copy(boardNumber = it) }
                field(p.installer, "Установщик / фирма") { p = p.copy(installer = it) }
                field(p.drawnBy, "Чертил (Getekend)") { p = p.copy(drawnBy = it) }
                field(p.createdOn, "Дата") { p = p.copy(createdOn = it) }
                OutlinedTextField(
                    znet, { znet = it; it.replace(',', '.').toDoubleOrNull()?.let { v -> p = p.copy(networkImpedanceOhm = v.coerceIn(0.01, 5.0)) } },
                    label = { Text("Сопротивление сети Zнет, Ом (для Ik)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(p); onDismiss() }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}
