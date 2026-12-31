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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.simpleelektrocad.app.LocalPlatform
import com.simpleelektrocad.app.Photo
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.runtime.remember
import java.util.Locale
import com.simpleelektrocad.app.Exports.bomCsv
import com.simpleelektrocad.core.calc.BoardSize
import com.simpleelektrocad.core.report.Bom
import com.simpleelektrocad.core.ai.DescSource
import com.simpleelektrocad.core.ai.Description
import com.simpleelektrocad.core.ai.DescriptionEntry
import com.simpleelektrocad.core.ai.LineStatus
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.font.FontFamily
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.i18n.I18n
import com.simpleelektrocad.core.i18n.Lang
import com.simpleelektrocad.core.i18n.label

@Composable
private fun DescriptionEntryCard(e: DescriptionEntry) {
    val who = when (e.source) {
        DescSource.TEXT -> tr("Описание")
        DescSource.AI -> tr("Описание · ИИ")
        DescSource.SCHEMA -> tr("Изменено на схеме")
    }
    val time = if (e.time > 0) java.text.SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(java.util.Date(e.time)) else ""
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (e.source == DescSource.SCHEMA) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(Modifier.padding(10.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("${who}  ${time}".trim(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            for (l in e.lines) {
                val (mark, color) = when (l.status) {
                    LineStatus.OK -> "✓" to Tokens.Success
                    LineStatus.UNKNOWN -> "✗" to Tokens.Error
                    LineStatus.NOT_FOUND -> "!" to Tokens.Warning
                    LineStatus.CHANGE -> "✎" to MaterialTheme.colorScheme.onSurfaceVariant
                    LineStatus.NOTE -> "i" to MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(mark, color = color, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(14.dp))
                    Column {
                        Text(l.text, style = MaterialTheme.typography.bodySmall)
                        if (l.note.isNotBlank()) Text(l.note, style = MaterialTheme.typography.labelSmall, color = color)
                    }
                }
            }
        }
    }
}

/** A sample description in the interface language (the parser reads all four). */
private fun example(): String = when (I18n.lang) {
    Lang.RU -> """Ввод 40A.
Кухня: 8 розеток, варочная панель, духовка, посудомойка, 3 светильника
Ванная: 2 розетки, 2 светильника, выключатель
Гостиная: 7 розеток, 4 светильника, 2 выключателя
Спальня: 4 розетки, светильник
Гараж: стиральная машина, сушилка"""
    Lang.NL -> """Aansluiting 40A.
Keuken: 8 stopcontacten, kookplaat, oven, vaatwasser, 3 lichtpunten
Badkamer: 2 stopcontacten, 2 lichtpunten, schakelaar
Woonkamer: 7 stopcontacten, 4 lichtpunten, 2 schakelaars
Slaapkamer: 4 stopcontacten, lichtpunt
Garage: wasmachine, droogkast"""
    Lang.FR -> """Raccordement 40A.
Cuisine: 8 prises, plaque de cuisson, 1 four, lave-vaisselle, 3 points lumineux
Salle de bain: 2 prises, 2 points lumineux, interrupteur
Séjour: 7 prises, 4 points lumineux, 2 interrupteurs
Chambre: 4 prises, point lumineux
Garage: lave-linge, sèche-linge"""
    Lang.EN -> """Main 40A.
Kitchen: 8 sockets, hob, oven, dishwasher, 3 lights
Bathroom: 2 sockets, 2 lights, switch
Living room: 7 sockets, 4 lights, 2 switches
Bedroom: 4 sockets, light
Garage: washing machine, dryer"""
}

@Composable
fun AiScreen(vm: AppViewModel, onShowBlock: (String) -> Unit, onOpenPro: () -> Unit) {
    val findings by vm.findings.collectAsStateWithLifecycle()
    val ai by vm.ai.collectAsStateWithLifecycle()
    val pro by vm.pro.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshPro() }
    val engine = vm.engine
    val engineStatus by engine.status.collectAsStateWithLifecycle()
    /** Runs [action] when AI can be used; otherwise opens the PRO dialog or checks the on-device model (Nano). */
    fun withAi(action: () -> Unit) {
        when {
            !pro.status.active -> onOpenPro()
            !engine.needsKey && !engineStatus.ready -> vm.refreshEngine()
            else -> action()
        }
    }
    var description by rememberSaveable { mutableStateOf("") }
    val projectNow by vm.project.collectAsStateWithLifecycle()
    val log = projectNow.descriptionLog
    val currentText = remember(projectNow.root, projectNow.extraBoards) { Description.summary(projectNow) }
    // a text that was applied moves into the history: the field is free for the next change
    var seenLog by rememberSaveable { mutableStateOf(log.size) }
    LaunchedEffect(log.size) {
        if (log.size > seenLog && log.lastOrNull()?.source != DescSource.SCHEMA) description = ""
        seenLog = log.size
    }
    var question by rememberSaveable { mutableStateOf("") }
    val summary = RuleEngine.summary(findings)
    val project by vm.project.collectAsStateWithLifecycle()
    val calcs by vm.calcs.collectAsStateWithLifecycle()
    val ui = LocalPlatform.current
    var hint by rememberSaveable { mutableStateOf("") }
    var asNewBoard by rememberSaveable { mutableStateOf(false) }
    fun read(photo: Photo) = withAi { vm.readPhoto(photo, hint, asNewBoard) }

    // a readable column in the middle of a wide window
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
    val side = maxOf(12.dp, (maxWidth - 760.dp) / 2)
    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = side, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ---------------------------------------------------------- PRO
        if (!pro.status.active) item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("ИИ — в версии PRO"), style = MaterialTheme.typography.titleMedium)
                    Text(proPitch(), style = MaterialTheme.typography.bodySmall)
                    Button(onClick = onOpenPro) {
                        Text(if (pro.status.signedIn) tr("Оформить PRO") else tr("Подробнее о PRO") )
                    }
                }
            }
        }

        // ---------------------------------------------------------- on-device model state (Nano app)
        if (pro.status.active && !engine.needsKey && !engineStatus.ready) item {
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
                        if (engineStatus.canDownload) Button(onClick = { vm.downloadModel() }) { Text(tr("Скачать модель")) }
                        OutlinedButton(onClick = { vm.refreshEngine() }) { Text(tr("Проверить снова")) }
                    }
                }
            }
        }

        // ---------------------------------------------------------- description <-> schema
        item {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Описание схемы"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        tr("Опишите помещения и приборы (русский, нидерландский, французский или английский). Число задаёт количество в помещении ") +
                            tr("(«Кухня: 8 розеток»), «+2 розетки» или «ещё» добавляет, «-1 светильник» или «убрать» удаляет. ") +
                            tr("Помещения, которых нет в тексте, не меняются; пустая схема собирается целиком. ") +
                            tr("Все записи сохраняются ниже с отметками, а изменения, сделанные на схеме, попадают в историю сами."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (currentText.isNotBlank()) {
                        Text(tr("Схема сейчас"), style = MaterialTheme.typography.labelLarge)
                        SelectionContainer {
                            Text(currentText, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
                        }
                        TextButton(onClick = { description = currentText }) { Text(tr("Править как текст")) }
                    }
                    OutlinedTextField(
                        description, { description = it }, modifier = Modifier.fillMaxWidth(), minLines = 3,
                        label = { Text(if (currentText.isBlank()) tr("Описание жилья") else tr("Что изменить: «Гараж: +2 розетки»")) },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = { description = example() }, label = { Text(tr("Пример")) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.generateOffline(description) }, enabled = description.isNotBlank() && !ai.busy) {
                            Text(tr("Применить (офлайн)"))
                        }
                        OutlinedButton(
                            onClick = { withAi { vm.generateWithAi(description) } },
                            enabled = description.isNotBlank() && !ai.busy && (engine.needsKey || engineStatus.ready),
                        ) { Text(tr("С {0}", engine.name)) }
                    }
                }
            }
        }

        // ---------------------------------------------------------- description history
        if (log.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("История описания"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.clearDescriptionLog() }) { Text(tr("Очистить")) }
                }
            }
            items(log.asReversed().take(40)) { e -> DescriptionEntryCard(e) }
        }

        // ---------------------------------------------------------- photo
        item {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Схема щита по фото"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        tr("Сфотографируйте открытый щит (маркировку автоматов и УЗО) или бумажную схему. {0} распознает аппараты, ", engine.name) +
                            tr("номиналы и кабели, соберёт дерево блоков и запустит проверку с расчётом. Личные данные со штампа не переносятся."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(hint, { hint = it }, modifier = Modifier.fillMaxWidth(), label = { Text(tr("Подсказка (необязательно): «щит гаража, ввод 3x400V»")) })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(asNewBoard, { asNewBoard = it })
                        Text(tr("Добавить как ещё один щит проекта (иначе заменить основной)"), style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ui.takePhoto?.let { take ->
                            Button(onClick = { take(::read) }, enabled = !ai.busy) { Icon(Icons.Default.PhotoCamera, null); Text(tr(" Камера")) }
                        }
                        OutlinedButton(onClick = { ui.pickPhoto(::read) }, enabled = !ai.busy) {
                            Icon(Icons.Default.PhotoLibrary, null); Text(if (ui.takePhoto == null) tr(" Открыть фото") else tr(" Галерея"))
                        }
                    }
                }
            }
        }

        // ---------------------------------------------------------- assistant output
        if (ai.busy || ai.message.isNotBlank()) item {
            Card(colors = CardDefaults.cardColors(containerColor = if (ai.isError) Tokens.ErrorTint else MaterialTheme.colorScheme.secondaryContainer)) {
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
                    Text(tr("Проверка по AREI"), style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (summary.errors == 0 && summary.warnings == 0) Icon(Icons.Default.CheckCircle, null, tint = Tokens.Success)
                        Text(tr("Ошибок: {0} · Предупреждений: {1}", summary.errors, summary.warnings))
                    }
                    if (findings.any { it.fix != null && it.severity != com.simpleelektrocad.core.rules.Severity.INFO }) {
                        FilledTonalButton(onClick = vm::autoFixAll) {
                            Icon(Icons.Default.AutoFixHigh, null); Text(tr("  Исправить всё автоматически"))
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
                    // a long name of the fix sends "show" to the next line instead of squeezing it
                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        f.fix?.let { fix -> TextButton(onClick = { vm.applyFix(f) }) { Text(fix.title) } }
                        f.blockId?.let { id -> TextButton(onClick = { onShowBlock(id) }) { Text(tr("Показать")) } }
                    }
                }
            }
        }

        // ---------------------------------------------------------- calculations
        item {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Расчёт линий"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        tr("Ib — расчётный ток, In — автомат, Iz — допустимый ток кабеля (Iz' — с поправками на прокладку), ΔU — падение напряжения от ввода ") +
                            tr("(лимит {0} % свет / {1} % прочее, профиль {2}), ", fmtNum(project.checks.dropLimitLightPct), fmtNum(project.checks.dropLimitOtherPct), project.checks.name) +
                            tr("Ik — минимальный ток КЗ в конце линии (Zнет = {0} Ом), Ik,max — максимальный ток КЗ у автомата ", project.networkImpedanceOhm) +
                            tr("(ввод {0} кА{1}) против его Icn.", fmtNum(project.effectiveIkMaxKa), if (project.ikMaxKa == null) tr(", принято") else ""),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (calcs.isEmpty()) Text(tr("Нет линий."))
                    calcs.forEach { c ->
                        Column(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(c.name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                TextButton(onClick = { onShowBlock(c.circuitId) }) { Text(tr("Показать")) }
                            }
                            Text(
                                "In ${c.inA ?: "?"} A ${c.curve}${if (c.threePhase) " 3~" else ""}" +
                                    (c.lengthM?.let { tr(" · L {0} м", String.format(Locale.ROOT, "%.0f", it)) } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            CalcLine(c)
                        }
                    }
                    project.roots.forEach { r -> Calculations.phaseBalance(project, r)?.let { bal ->
                        Text(tr("Распределение по фазам — {0} (предложение)", project.titleOf(r)), style = MaterialTheme.typography.labelLarge)
                        bal.forEach { (ph, v) ->
                            Text("${ph}: ${String.format(Locale.ROOT, "%.1f", v.first)} A — ${v.second.joinToString(", ").ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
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
                    Text(tr("Щиты и материалы"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        tr("Модули DIN по 17,5 мм: автомат 1P+N = 1, УЗО 2P = 2, 3P/4P = 4. Резерв — по профилю проверки ({0} %).", project.checks.spareModulesPct),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    sizes.forEach { r ->
                        Text(
                            tr("{0}: {1} мод., с резервом {2} → ", r.title, r.modules, r.withReserve) + r.rows.entries.joinToString(tr(" или ")) { (w, n) -> tr("{0} ряд(а) по {1}", n, w) },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    HorizontalDividerCompat()
                    bom.groupBy { it.group }.forEach { (g, lines) ->
                        Text(g.label, style = MaterialTheme.typography.labelLarge)
                        lines.forEach { l -> Text("${l.qtyText} ${l.unit} — ${l.description}", style = MaterialTheme.typography.bodySmall) }
                    }
                    OutlinedButton(onClick = {
                        runCatching { ui.bomCsv(project) }
                    }) { Text(tr("Перечень материалов (CSV)")) }
                }
            }
        }

        // ---------------------------------------------------------- Claude review
        item {
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Спросить {0} о схеме", engine.name), style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        question, { question = it }, modifier = Modifier.fillMaxWidth(),
                        label = { Text(tr("Вопрос (необязательно)")) },
                    )
                    OutlinedButton(
                        onClick = { withAi { vm.reviewWithAi(question) } },
                        enabled = !ai.busy && (engine.needsKey || engineStatus.ready),
                    ) { Text(tr("Анализ схемы")) }
                }
            }
        }
    }
    }
}

@Composable
private fun HorizontalDividerCompat() = androidx.compose.material3.HorizontalDivider()
