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
import com.simpleelektrocad.core.model.Boards
import com.simpleelektrocad.core.model.Category
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.Standards
import com.simpleelektrocad.core.model.CheckProfile
import com.simpleelektrocad.core.model.PlanRoom
import com.simpleelektrocad.core.model.PlanOpening
import com.simpleelektrocad.core.model.OpeningKind
import com.simpleelektrocad.core.model.WallSide
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.layout.Row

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
                    if (t == BlockType.AUTOMAAT) {
                        // a breaker: 1P to 4P one module per pole, or the compact 1P+N in one module
                        val opts = listOf("1P", "1P+N", "2P", "3P", "4P")
                        ChoiceField("Полюса", opts, b.polesText, {
                            when (it) {
                                "1P" -> "1P (230V, только фаза) — 1 мод."
                                "1P+N" -> "1P+N компактный (230V) — 1 мод."
                                "2P" -> "2P (230V, L+N) — 2 мод."
                                "3P" -> "3P (3×230V) — 3 мод."
                                else -> "4P (3N~400V) — 4 мод."
                            }
                        }) {
                            b = when (it) {
                                "1P+N" -> b.copy(poles = 2, modules = 1, cableCores = null)
                                else -> b.copy(poles = it.removeSuffix("P").toInt(), modules = null, cableCores = null)
                            }
                        }
                    } else ChoiceField("Полюса", listOf(2, 3, 4), b.poles, {
                        when (it) { 4 -> "4P (3N~400V)"; 3 -> "3P (3×230V)"; else -> "2P (230V)" }
                    }) { b = b.copy(poles = it, cableCores = null) }
                }
                if (t in railTypes) {
                    // width on the DIN rail: the standard one of the type, or one the user gives (any modular device)
                    val std = com.simpleelektrocad.core.calc.BoardSize.modules(b.copy(modules = null))
                    val none = t == BlockType.MODULAIR
                    ChoiceField("Ширина в щите", listOf<Int?>(null) + (1..12).toList(), b.modules, {
                        when (it) { null -> if (none) "не задана (укажите)" else "стандартная ($std мод.)"; else -> "$it мод." }
                    }) { b = b.copy(modules = it) }
                }
                if (t == BlockType.MODULAIR) {
                    Text("Контактор, реле времени, УЗИП, счётчик и т. п.: укажите название и ширину в модулях.", style = MaterialTheme.typography.bodySmall)
                }
                if (t == BlockType.DIFFERENTIEEL) {
                    ChoiceField("Чувствительность", listOf(30, 100, 300), b.sensitivityMa ?: 300, { "$it mA" }) { b = b.copy(sensitivityMa = it) }
                    ChoiceField("Тип УЗО", listOf("AC", "A", "B"), b.rcdType ?: "A", { "Тип $it" }) { b = b.copy(rcdType = it) }
                }
                if (t == BlockType.AANSLUITING) {
                    ChoiceField("Сечение кабеля ввода", Standards.maxAmpereForSection.keys.toList(), b.cableSection ?: 10.0, { "$it мм²" }) { b = b.copy(cableSection = it) }
                    ChoiceField("Тип кабеля ввода", listOf("XVB", "EXVB", "VOB", "XGB"), b.cableType ?: "XVB", { it }) { b = b.copy(cableType = it) }
                    ChoiceField("Жилы", listOf(2, 3, 4, 5), b.effectiveCores, { "${it}G" }) { b = b.copy(cableCores = it) }
                }
                if (t == BlockType.AUTOMAAT) {
                    ChoiceField("Сечение кабеля", Standards.maxAmpereForSection.keys.toList(), b.cableSection ?: 2.5,
                        { "$it мм² (макс. ${Standards.maxAmpere(it)} A)" }) { b = b.copy(cableSection = it) }
                    ChoiceField("Тип кабеля", listOf("XVB", "VOB", "EXVB", "XGB", "XFVB"), b.cableType ?: "XVB", { it }) { b = b.copy(cableType = it) }
                    ChoiceField("Жилы", listOf(2, 3, 4, 5), b.effectiveCores, { "${it}G" }) { b = b.copy(cableCores = it) }
                    ChoiceField("Кривая", listOf("B", "C", "D"), b.effectiveCurve, { "Кривая $it" }) { b = b.copy(curve = it) }
                    ChoiceField("Отключающая способность Icn", listOf<Double?>(null) + Standards.standardBreakingCapacities, b.breakingCapacityKa,
                        { it?.let { v -> "${fmtNum(v)} кА" } ?: "не указана" }) { b = b.copy(breakingCapacityKa = it) }
                    OutlinedTextField(
                        lengthText, { lengthText = it; b = b.copy(cableLengthM = it.replace(',', '.').toDoubleOrNull()?.takeIf { v -> v > 0 }) },
                        label = { Text("Длина кабеля, м (для ΔU и Ik)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Условия прокладки (поправки к Iz, IEC 60364-5-52)", style = MaterialTheme.typography.labelLarge)
                    ChoiceField("Способ прокладки", listOf<String?>(null) + Standards.InstallMethod.entries.map { it.name }, b.installMethod,
                        { m -> Standards.InstallMethod.of(m)?.let { "${it.ru} (${it.iec})" } ?: "не указан (без поправок)" }) { b = b.copy(installMethod = it) }
                    ChoiceField("Линий в одном пучке / трубе", (1..12).toList(), b.bundled ?: 1, { if (it == 1) "1 (отдельно)" else "$it" }) {
                        b = b.copy(bundled = it.takeIf { n -> n > 1 })
                    }
                    ChoiceField("Температура среды", listOf(20, 25, 30, 35, 40, 45, 50), b.ambientC ?: 30, { "$it °C" }) {
                        b = b.copy(ambientC = it.takeIf { t -> t != 30 })
                    }
                    Standards.izCorrected(b)?.let { iz ->
                        Text("Iz' с поправками ≈ ${fmtNum(Math.round(iz * 10) / 10.0)} A", style = MaterialTheme.typography.bodySmall)
                    }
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
    var ra by remember { mutableStateOf(project.earthResistanceOhm?.let { fmtNum(it) } ?: "") }
    var ik by remember { mutableStateOf(project.ikMaxKa?.let { fmtNum(it) } ?: "") }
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
                Text("Установщик (Installateur)", style = MaterialTheme.typography.labelLarge)
                field(p.installer, "Фирма / имя") { p = p.copy(installer = it) }
                field(p.installerAddress, "Адрес установщика") { p = p.copy(installerAddress = it) }
                field(p.installerVat, "BTW-nummer") { p = p.copy(installerVat = it) }
                field(p.installerPhone, "Телефон") { p = p.copy(installerPhone = it) }
                field(p.installerEmail, "E-mail") { p = p.copy(installerEmail = it) }
                field(p.drawnBy, "Чертил (Getekend)") { p = p.copy(drawnBy = it) }
                field(p.createdOn, "Дата") { p = p.copy(createdOn = it) }
                OutlinedTextField(
                    znet, { znet = it; it.replace(',', '.').toDoubleOrNull()?.let { v -> p = p.copy(networkImpedanceOhm = v.coerceIn(0.01, 5.0)) } },
                    label = { Text("Сопротивление сети Zнет, Ом (для Ik)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                )
                Text("Сеть и заземление", style = MaterialTheme.typography.labelLarge)
                ChoiceField("Система заземления", listOf("TT", "TN-S", "TN-C-S", "IT"), p.earthing,
                    { if (it == "TT") "TT (обычно в Бельгии)" else it }) { p = p.copy(earthing = it) }
                if (p.earthing == "TT") OutlinedTextField(
                    ra, { ra = it; p = p.copy(earthResistanceOhm = it.replace(',', '.').toDoubleOrNull()?.takeIf { v -> v > 0 }) },
                    label = { Text("Сопротивление заземления Ra, Ом (≤ 30; до 100 — с УЗО 30 mA)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    ik, { ik = it; p = p.copy(ikMaxKa = it.replace(',', '.').toDoubleOrNull()?.takeIf { v -> v > 0 }?.coerceAtMost(50.0)) },
                    label = { Text("Ik max на вводе, кА (пусто = принять ${fmtNum(Standards.ASSUMED_IK_MAX_KA)} кА)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                )
                Text("Значение Ik max даёт сетевая компания (Fluvius, Sibelga, ORES, RESA).", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(p); onDismiss() }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}


/** Adds a board: a sub-board fed from an existing board, or a separate board with its own supply. */
@Composable
fun AddBoardDialog(
    project: Project,
    onSub: (boardId: String, name: String, poles: Int, ampere: Int) -> Unit,
    onSupply: (name: String, poles: Int, ampere: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val boards = remember(project) { Boards.all(project) }
    var name by remember { mutableStateOf("") }
    var ownSupply by remember { mutableStateOf(false) }
    var from by remember { mutableStateOf(boards.first()) }
    var poles by remember { mutableStateOf(2) }
    var ampere by remember { mutableStateOf(25) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый щит") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Название (напр. APP_ZOLDER, GARAGE)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ChoiceField("Питание", listOf(false, true), ownSupply,
                    { if (it) "Отдельный ввод (свой счётчик)" else "Подщит — от линии другого щита" }) {
                    ownSupply = it; ampere = if (it) 40 else 25
                }
                if (!ownSupply) {
                    ChoiceField("Питается от щита", boards, from, { (r, b) -> Boards.title(project, r, b) }) { from = it }
                }
                ChoiceField("Сеть", listOf(2, 3, 4), poles, {
                    when (it) { 4 -> "3N~400V (4P, кабель 5G)"; 3 -> "3×230V (3P, кабель 4G)"; else -> "230V (2P, кабель 3G)" }
                }) { poles = it }
                ChoiceField(if (ownSupply) "Ввод, A" else "Автомат питающей линии, A", Standards.standardBreakers, ampere, { "$it A" }) { ampere = it }
                Text(
                    if (ownSupply) "Будет создан ввод (TELLER) с главным УЗО 300 mA. Щит получит свои листы и свою нумерацию."
                    else "В выбранный щит добавится линия-фидер (автомат + кабель), за ней — подщит с УЗО 300 mA на отдельном листе.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (ownSupply) onSupply(name, poles, ampere) else onSub(from.second.id, name, poles, ampere)
                onDismiss()
            }) { Text("Добавить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
fun RenameDialog(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Название щита") },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { onSave(name.trim()); onDismiss() }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}


fun fmtNum(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString().replace('.', ',')

/** Limits of the check: a preset or own values (never looser than AREI), JSON import / export. */
@Composable
fun ProfileDialog(
    current: CheckProfile,
    onSave: (CheckProfile) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    var c by remember { mutableStateOf(current) }
    var light by remember { mutableStateOf(fmtNum(current.dropLimitLightPct)) }
    var other by remember { mutableStateOf(fmtNum(current.dropLimitOtherPct)) }
    @Composable
    fun num(value: String, label: String, set: (String) -> Unit) = OutlinedTextField(
        value, set, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Профиль проверки") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Профиль может только ужесточить требования AREI, но не ослабить их.", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CheckProfile.presets.forEach { pr ->
                        androidx.compose.material3.FilterChip(selected = c == pr, onClick = {
                            c = pr; light = fmtNum(pr.dropLimitLightPct); other = fmtNum(pr.dropLimitOtherPct)
                        }, label = { Text(pr.name) })
                    }
                }
                OutlinedTextField(c.name, { c = c.copy(name = it) }, label = { Text("Название") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                num(light, "ΔU свет, % (AREI ≤ 3)") { light = it; it.replace(',', '.').toDoubleOrNull()?.let { v -> c = c.copy(dropLimitLightPct = v) } }
                num(other, "ΔU прочее, % (AREI ≤ 5)") { other = it; it.replace(',', '.').toDoubleOrNull()?.let { v -> c = c.copy(dropLimitOtherPct = v) } }
                ChoiceField("Розеток на линию", (4..8).toList(), c.maxSocketsPerCircuit, { "$it" }) { c = c.copy(maxSocketsPerCircuit = it) }
                ChoiceField("Автомат розеточной линии, макс.", listOf(16, 20), c.maxSocketAmpere, { "$it A" }) { c = c.copy(maxSocketAmpere = it) }
                ChoiceField("Сечение розеточной линии, мин.", listOf(2.5, 4.0), c.minSocketSection, { "${fmtNum(it)} мм²" }) { c = c.copy(minSocketSection = it) }
                ChoiceField("Запас мощности ввода", listOf(0, 10, 20, 30), c.loadReservePct, { "$it %" }) { c = c.copy(loadReservePct = it) }
                ChoiceField("Резерв модулей в щите", listOf(0, 10, 20, 30, 40), c.spareModulesPct, { "$it %" }) { c = c.copy(spareModulesPct = it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onExport) { Text("Экспорт JSON") }
                    TextButton(onClick = onImport) { Text("Импорт JSON") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(c.sanitized()); onDismiss() }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

/** A new room (size only) or an existing one (name, position and size, delete). */
@Composable
fun RoomDialog(room: PlanRoom?, onSave: (name: String, x: Double, y: Double, w: Double, h: Double, openings: List<PlanOpening>) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(room?.name ?: "") }
    var x by remember { mutableStateOf(room?.let { fmtNum(it.x) } ?: "") }
    var y by remember { mutableStateOf(room?.let { fmtNum(it.y) } ?: "") }
    var w by remember { mutableStateOf(room?.let { fmtNum(it.w) } ?: "4") }
    var h by remember { mutableStateOf(room?.let { fmtNum(it.h) } ?: "3") }
    var openings by remember { mutableStateOf(room?.openings ?: emptyList()) }
    // texts of the offset / width fields per opening id, so a half-typed number is not lost
    val offsetText = remember { mutableStateMapOf<String, String>() }
    val widthText = remember { mutableStateMapOf<String, String>() }
    fun d(s: String) = s.replace(',', '.').toDoubleOrNull()
    @Composable
    fun num(value: String, label: String, modifier: Modifier = Modifier.fillMaxWidth(), set: (String) -> Unit) = OutlinedTextField(
        value, set, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = modifier,
    )
    fun change(id: String, f: (PlanOpening) -> PlanOpening) { openings = openings.map { if (it.id == id) f(it) else it } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (room == null) "Новая комната" else "Комната") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Название (Keuken, Badkamer…)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Название комнаты попадает в поле «Помещение» аппаратов: ванная (Badkamer) требует УЗО 30 mA.", style = MaterialTheme.typography.bodySmall)
                num(w, "Ширина, м") { w = it }
                num(h, "Глубина, м") { h = it }
                if (room != null) {
                    num(x, "X от левого края, м") { x = it }
                    num(y, "Y от верхнего края, м") { y = it }
                }
                Text("Двери и окна", style = MaterialTheme.typography.titleSmall)
                Text("Отступ — от левого конца стены (верхняя/нижняя) или от верхнего (левая/правая). Дверь открывается внутрь комнаты.",
                    style = MaterialTheme.typography.bodySmall)
                for (o in openings) {
                    androidx.compose.material3.OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ChoiceField("Тип", OpeningKind.entries.toList(), o.kind, { "${it.ru} · ${it.nl}" }) { k -> change(o.id) { it.copy(kind = k) } }
                            ChoiceField("Стена", WallSide.entries.toList(), o.side, { "${it.ru} · ${it.nl}" }) { sd -> change(o.id) { it.copy(side = sd) } }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                num(offsetText[o.id] ?: fmtNum(o.offset), "Отступ, м", Modifier.weight(1f)) { t ->
                                    offsetText[o.id] = t; d(t)?.let { v -> change(o.id) { it.copy(offset = v) } }
                                }
                                num(widthText[o.id] ?: fmtNum(o.width), "Ширина, м", Modifier.weight(1f)) { t ->
                                    widthText[o.id] = t; d(t)?.let { v -> change(o.id) { it.copy(width = v) } }
                                }
                            }
                            Row {
                                if (o.kind == OpeningKind.DOOR) TextButton(onClick = { change(o.id) { it.copy(flip = !it.flip) } }) {
                                    Text(if (o.flip) "Петли: в конце ↔" else "Петли: в начале ↔")
                                }
                                TextButton(onClick = { openings = openings.filter { it.id != o.id } }) { Text("Удалить") }
                            }
                        }
                    }
                }
                Row {
                    TextButton(onClick = { openings = openings + PlanOpening(kind = OpeningKind.DOOR) }) { Text("+ Дверь") }
                    TextButton(onClick = { openings = openings + PlanOpening(kind = OpeningKind.WINDOW, side = WallSide.N, width = 1.2) }) { Text("+ Окно") }
                }
                if (onDelete != null) TextButton(onClick = { onDelete(); onDismiss() }) { Text("Удалить комнату") }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val ww = d(w); val hh = d(h)
                if (ww != null && hh != null && ww > 0 && hh > 0) {
                    val rx = d(x) ?: room?.x ?: 0.0; val ry = d(y) ?: room?.y ?: 0.0
                    val box = PlanRoom(name = name, x = rx, y = ry, w = ww, h = hh)
                    onSave(name.trim(), rx, ry, ww, hh, openings.map { it.fitted(box) }); onDismiss()
                }
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}


/** Devices that sit on the DIN rail of a board. */
private val railTypes = setOf(
    BlockType.AUTOMAAT, BlockType.DIFFERENTIEEL, BlockType.HOOFDSCHAKELAAR, BlockType.TELERUPTOR,
    BlockType.TRANSFORMATOR, BlockType.MODULAIR,
)
