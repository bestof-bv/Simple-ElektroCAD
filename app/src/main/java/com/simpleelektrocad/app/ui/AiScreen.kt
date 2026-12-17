package com.simpleelektrocad.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simpleelektrocad.app.AppViewModel
import com.simpleelektrocad.core.rules.RuleEngine

private const val EXAMPLE = """Ввод 40A.
Кухня: 8 розеток, варочная панель, духовка, посудомойка, 3 светильника
Ванная: 2 розетки, 2 светильника, выключатель
Гостиная: 7 розеток, 4 светильника, 2 выключателя
Спальня: 4 розетки, светильник
Гараж: стиральная машина, сушилка"""

@Composable
fun AiScreen(vm: AppViewModel, onShowBlock: (String) -> Unit, onOpenSettings: () -> Unit) {
    val findings by vm.findings.collectAsStateWithLifecycle()
    val ai by vm.ai.collectAsStateWithLifecycle()
    val apiKey by vm.apiKey.collectAsStateWithLifecycle()
    var description by rememberSaveable { mutableStateOf("") }
    var question by rememberSaveable { mutableStateOf("") }
    val summary = RuleEngine.summary(findings)

    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ---------------------------------------------------------- generator
        item {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Собрать схему из описания", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Опишите помещения и приборы (русский, нидерландский или английский). ИИ подберёт линии, автоматы, " +
                            "сечения и УЗО по AREI. Текущая схема будет заменена (можно отменить).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        description, { description = it }, modifier = Modifier.fillMaxWidth(), minLines = 4,
                        label = { Text("Описание жилья") },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = { description = EXAMPLE }, label = { Text("Пример") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.generateOffline(description) }, enabled = description.isNotBlank() && !ai.busy) {
                            Text("Собрать (офлайн)")
                        }
                        OutlinedButton(
                            onClick = { if (apiKey.isBlank()) onOpenSettings() else vm.generateWithClaude(description) },
                            enabled = description.isNotBlank() && !ai.busy,
                        ) { Text("Собрать с Claude") }
                    }
                }
            }
        }

        // ---------------------------------------------------------- assistant output
        if (ai.busy || ai.message.isNotBlank()) item {
            Card(colors = CardDefaults.cardColors(containerColor = if (ai.isError) Color(0xFFFFEBEE) else MaterialTheme.colorScheme.secondaryContainer)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (ai.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    SelectionContainer { Text(ai.message) }
                }
            }
        }

        // ---------------------------------------------------------- check
        item {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Проверка по AREI", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (summary.errors == 0 && summary.warnings == 0) Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF2E7D32))
                        Text("Ошибок: ${summary.errors} · Предупреждений: ${summary.warnings}")
                    }
                    if (findings.any { it.fix != null && it.severity != com.simpleelektrocad.core.rules.Severity.INFO }) {
                        FilledTonalButton(onClick = vm::autoFixAll) {
                            Icon(Icons.Default.AutoFixHigh, null); Text("  Исправить всё автоматически")
                        }
                    }
                }
            }
        }
        items(findings, key = { it.ruleId + it.blockId + it.message }) { f ->
            Card {
                Column(Modifier.padding(12.dp)) {
                    Text("${severityText(f.severity)} · ${f.ruleId}", color = severityColor(f.severity), style = MaterialTheme.typography.labelMedium)
                    Text(f.message, style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        f.fix?.let { fix -> TextButton(onClick = { vm.applyFix(f) }) { Text(fix.title) } }
                        f.blockId?.let { id -> TextButton(onClick = { onShowBlock(id) }) { Text("Показать") } }
                    }
                }
            }
        }

        // ---------------------------------------------------------- Claude review
        item {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Спросить Claude о схеме", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        question, { question = it }, modifier = Modifier.fillMaxWidth(),
                        label = { Text("Вопрос (необязательно)") },
                    )
                    OutlinedButton(
                        onClick = { if (apiKey.isBlank()) onOpenSettings() else vm.reviewWithClaude(question) },
                        enabled = !ai.busy,
                    ) { Text("Анализ схемы") }
                }
            }
        }
    }
}
