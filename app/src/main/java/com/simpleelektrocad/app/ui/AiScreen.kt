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
import androidx.compose.material3.Checkbox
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
import com.simpleelektrocad.core.calc.Calculations
import com.simpleelektrocad.app.Photos
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale
import com.simpleelektrocad.app.Exporter
import com.simpleelektrocad.core.calc.BoardSize
import com.simpleelektrocad.core.report.Bom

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
    val engine = vm.engine
    val engineStatus by engine.status.collectAsStateWithLifecycle()
    /** Runs [action] when the engine can be used; otherwise opens the key settings (Claude) or explains (Nano). */
    fun withAi(action: () -> Unit) {
        when {
            engine.needsKey && apiKey.isBlank() -> onOpenSettings()
            !engine.needsKey && !engineStatus.ready -> vm.refreshEngine()
            else -> action()
        }
    }
    var description by rememberSaveable { mutableStateOf("") }
    var question by rememberSaveable { mutableStateOf("") }
    val summary = RuleEngine.summary(findings)
    val project by vm.project.collectAsStateWithLifecycle()
    val calcs by vm.calcs.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var hint by rememberSaveable { mutableStateOf("") }
    var asNewBoard by rememberSaveable { mutableStateOf(false) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    fun read(uri: Uri) = withAi { vm.readPhoto(uri, hint, asNewBoard) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pendingUri
        if (ok && u != null) read(u)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) read(uri) }

    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ---------------------------------------------------------- on-device model state (Nano app)
        if (!engine.needsKey && !engineStatus.ready) item {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(engine.name, style = MaterialTheme.typography.titleMedium)
                    Text(engineStatus.text, style = MaterialTheme.typography.bodySmall)
                    if (engineStatus.downloading) {
                        val pr = engineStatus.progress
                        if (pr != null) androidx.compose.material3.LinearProgressIndicator(progress = { pr }, modifier = Modifier.fillMaxWidth())
                        else androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (engineStatus.canDownload) Button(onClick = { vm.downloadModel() }) { Text("Скачать модель") }
                        OutlinedButton(onClick = { vm.refreshEngine() }) { Text("Проверить снова") }
                    }
                }
            }
        }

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
                            onClick = { withAi { vm.generateWithAi(description) } },
                            enabled = description.isNotBlank() && !ai.busy && (engine.needsKey || engineStatus.ready),
                        ) { Text("Собрать с ${engine.name}") }
                    }
                }
            }
        }

        // ---------------------------------------------------------- photo
        item {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Схема щита по фото", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Сфотографируйте открытый щит (маркировку автоматов и УЗО) или бумажную схему. ${engine.name} распознает аппараты, " +
                            "номиналы и кабели, соберёт дерево блоков и запустит проверку с расчётом. Личные данные со штампа не переносятся.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(hint, { hint = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Подсказка (необязательно): «щит гаража, ввод 3x400V»") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(asNewBoard, { asNewBoard = it })
                        Text("Добавить как ещё один щит проекта (иначе заменить основной)", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val u = Photos.newCaptureUri(ctx); pendingUri = u; camera.launch(u)
                        }, enabled = !ai.busy) { Icon(Icons.Default.PhotoCamera, null); Text(" Камера") }
                        OutlinedButton(onClick = {
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }, enabled = !ai.busy) { Icon(Icons.Default.PhotoLibrary, null); Text(" Галерея") }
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

        // ---------------------------------------------------------- calculations
        item {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Расчёт линий", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Ib — расчётный ток, In — автомат, Iz — допустимый ток кабеля (Iz' — с поправками на прокладку), ΔU — падение напряжения от ввода " +
                            "(лимит ${fmtNum(project.checks.dropLimitLightPct)} % свет / ${fmtNum(project.checks.dropLimitOtherPct)} % прочее, профиль ${project.checks.name}), " +
                            "Ik — минимальный ток КЗ в конце линии (Zнет = ${project.networkImpedanceOhm} Ом), Ik,max — максимальный ток КЗ у автомата " +
                            "(ввод ${fmtNum(project.effectiveIkMaxKa)} кА${if (project.ikMaxKa == null) ", принято" else ""}) против его Icn.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (calcs.isEmpty()) Text("Нет линий.")
                    calcs.forEach { c ->
                        Column(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(c.name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                TextButton(onClick = { onShowBlock(c.circuitId) }) { Text("Показать") }
                            }
                            Text(
                                "In ${c.inA ?: "?"} A ${c.curve}${if (c.threePhase) " 3~" else ""}" +
                                    (c.lengthM?.let { " · L ${String.format(Locale.ROOT, "%.0f", it)} м" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            CalcLine(c)
                        }
                    }
                    project.roots.forEach { r -> Calculations.phaseBalance(project, r)?.let { bal ->
                        Text("Распределение по фазам — ${project.titleOf(r)} (предложение)", style = MaterialTheme.typography.labelLarge)
                        bal.forEach { (ph, v) ->
                            Text("$ph: ${String.format(Locale.ROOT, "%.1f", v.first)} A — ${v.second.joinToString(", ").ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                        }
                    } }
                }
            }
        }

        // ---------------------------------------------------------- boards and materials
        item {
            val sizes = remember(project) { BoardSize.of(project) }
            val bom = remember(project) { Bom.of(project) }
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Щиты и материалы", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Модули DIN по 17,5 мм: автомат 1P+N = 1, УЗО 2P = 2, 3P/4P = 4. Резерв — по профилю проверки (${project.checks.spareModulesPct} %).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    sizes.forEach { r ->
                        Text(
                            "${r.title}: ${r.modules} мод., с резервом ${r.withReserve} → " + r.rows.entries.joinToString(" или ") { (w, n) -> "$n ряд(а) по $w" },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    HorizontalDividerCompat()
                    bom.groupBy { it.group }.forEach { (g, lines) ->
                        Text(g.ru, style = MaterialTheme.typography.labelLarge)
                        lines.forEach { l -> Text("${l.qtyText} ${l.unit} — ${l.description}", style = MaterialTheme.typography.bodySmall) }
                    }
                    OutlinedButton(onClick = {
                        runCatching { Exporter.share(ctx, Exporter.bomCsv(ctx, project), "text/csv") }
                    }) { Text("Перечень материалов (CSV)") }
                }
            }
        }

        // ---------------------------------------------------------- Claude review
        item {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Спросить ${engine.name} о схеме", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        question, { question = it }, modifier = Modifier.fillMaxWidth(),
                        label = { Text("Вопрос (необязательно)") },
                    )
                    OutlinedButton(
                        onClick = { withAi { vm.reviewWithAi(question) } },
                        enabled = !ai.busy && (engine.needsKey || engineStatus.ready),
                    ) { Text("Анализ схемы") }
                }
            }
        }
    }
}

@Composable
private fun HorizontalDividerCompat() = androidx.compose.material3.HorizontalDivider()
