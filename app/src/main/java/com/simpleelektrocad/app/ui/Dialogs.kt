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
import com.simpleelektrocad.core.model.Sources
import com.simpleelektrocad.core.model.Standards
import com.simpleelektrocad.core.model.CheckProfile
import com.simpleelektrocad.core.model.PlanRoom
import com.simpleelektrocad.core.model.PlanOpening
import com.simpleelektrocad.core.model.OpeningKind
import com.simpleelektrocad.core.model.WallSide
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.layout.Row
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.i18n.label
import com.simpleelektrocad.core.model.Switching

/** Edits the properties of one block; fields depend on the block type. */
@Composable
fun BlockEditDialog(block: Block, types: List<BlockType>, onSave: (Block) -> Unit, onDismiss: () -> Unit) {
    var b by remember(block.id) { mutableStateOf(block) }
    var countText by remember(block.id) { mutableStateOf(block.count.toString()) }
    var powerText by remember(block.id) { mutableStateOf(block.powerW?.toString() ?: "") }
    var lengthText by remember(block.id) { mutableStateOf(block.cableLengthM?.toString() ?: "") }
    val t = b.type

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (t.label == t.nl) t.nl else "${t.label} · ${t.nl}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (types.size > 1) ChoiceField(tr("Тип аппарата"), types, t, { it.label }, { it }) { b = Switching.retyped(b, it); powerText = "" }
                OutlinedTextField(b.label, { b = b.copy(label = it) }, label = { Text(tr("Подпись")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (t.category == Category.PROTECTION || t == BlockType.AUTOMAAT || t == BlockType.TRANSFORMATOR) {
                    OutlinedTextField(b.tag, { b = b.copy(tag = it.trim()) }, label = { Text(tr("Обозначение EPLAN (пусто = авто, напр. -F3)")) },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                }

                if (t.category == Category.CONSUMER || t.category == Category.CONTROL || t == BlockType.AUTOMAAT) {
                    OutlinedTextField(b.room, { b = b.copy(room = it) }, label = { Text(tr("Помещение (Keuken, Badkamer…)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                if ((t.category == Category.CONSUMER && !t.isSource) || t == BlockType.SCHAKELAAR) {
                    OutlinedTextField(
                        countText, { countText = it; it.toIntOrNull()?.let { n -> b = b.copy(count = n.coerceIn(1, 99)) } },
                        label = { Text(tr("Количество")) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (t == BlockType.STOPCONTACT) {
                    ChoiceField(tr("Розеток в точке (это одна точка)"), (1..4).toList(), b.outlets, { "$it×" }) { b = b.copy(outlets = it) }
                    ChoiceField(tr("Исполнение"), listOf(false, true), b.splashProof,
                        { if (it) tr("брызгозащищённая / влагозащищённая (h)") else tr("обычная, с защитой от детей") }) { b = b.copy(splashProof = it) }
                }
                if (t.canBeSmart) {
                    Text(tr("Домотика: чем управляется (пусто = обычный аппарат)"), style = MaterialTheme.typography.labelLarge)
                    com.simpleelektrocad.core.model.SmartControl.entries.forEach { sc ->
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            androidx.compose.material3.Checkbox(sc in b.smart, { on -> b = b.copy(smart = if (on) (b.smart + sc).sorted() else b.smart - sc) })
                            Text(sc.label)
                        }
                    }
                }
                @Composable
                fun number(label: String, value: Double?, set: (Double?) -> Unit) {
                    var text by remember(block.id, label) { mutableStateOf(value?.let { fmtNum(it) } ?: "") }
                    OutlinedTextField(text, { text = it; set(it.replace(',', '.').toDoubleOrNull()?.takeIf { v -> v > 0 }) }, label = { Text(label) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                }
                if (t == BlockType.OMVORMER) ChoiceField(tr("Подключение к сети"), listOf(2, 4), if (b.poles >= 4) 4 else 2, { if (it == 4) "3N~400V" else "1N~230V" }) { b = b.copy(poles = it) }
                if (t == BlockType.ZONNEPANELEN) {
                    number(tr("Число панелей в цепочке"), b.panels?.toDouble()) { b = b.copy(panels = it?.toInt()) }
                    number(tr("Мощность одной панели, Wp"), b.panelWp?.toDouble()) { b = b.copy(panelWp = it?.toInt()) }
                }
                if (t == BlockType.THUISBATTERIJ) number(tr("Ёмкость, kWh"), b.capacityKwh) { b = b.copy(capacityKwh = it) }
                if (t.isSource) number(tr("Наибольшее напряжение постоянного тока, V"), b.dcVolt?.toDouble()) { b = b.copy(dcVolt = it?.toInt()) }
                if (t.isDcSource) number(tr("Сечение кабеля постоянного тока, мм²"), b.cableSection) { b = b.copy(cableSection = it) }
                if (t == BlockType.DC_SCHEIDER || t == BlockType.DC_ZEKERING) number(tr("Номинал"), b.ampere?.toDouble()) { b = b.copy(ampere = it?.toInt()) }
                if (t.category == Category.CONSUMER && !t.isDcSource) {
                    OutlinedTextField(
                        powerText, { powerText = it; b = b.copy(powerW = it.toIntOrNull()) },
                        label = { Text(tr("Мощность, Вт (пусто = {0})", Sources.inverterPowerW(b) ?: t.defaultPowerW)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (t.category == Category.SUPPLY || t.category == Category.PROTECTION || t == BlockType.AUTOMAAT) {
                    val options = if (t == BlockType.DIFFERENTIEEL) Standards.standardRcdAmpere else Standards.standardBreakers
                    ChoiceField(if (t == BlockType.AANSLUITING) tr("Номинал главного автомата (hoofdautomaat)") else tr("Номинал"), (options + listOfNotNull(b.ampere)).distinct().sorted(), b.ampere ?: options.first(), { "${it} A" }) {
                        b = b.copy(ampere = it)
                    }
                    if (t == BlockType.AUTOMAAT) {
                        // a breaker: 1P to 4P one module per pole, or the compact 1P+N in one module
                        val opts = listOf("1P", "1P+N", "2P", "3P", "4P")
                        ChoiceField(tr("Полюса"), opts, b.polesText, {
                            when (it) {
                                "1P" -> tr("1P (230V, только фаза) — 1 мод.")
                                "1P+N" -> tr("1P+N компактный (230V) — 1 мод.")
                                "2P" -> tr("2P (230V, L+N) — 2 мод.")
                                "3P" -> tr("3P (3×230V) — 3 мод.")
                                else -> tr("4P (3N~400V) — 4 мод.")
                            }
                        }) {
                            b = when (it) {
                                "1P+N" -> b.copy(poles = 2, modules = 1, cableCores = null)
                                else -> b.copy(poles = it.removeSuffix("P").toInt(), modules = null, cableCores = null)
                            }
                        }
                    } else ChoiceField(tr("Полюса"), listOf(2, 3, 4), b.poles, {
                        when (it) { 4 -> "4P (3N~400V)"; 3 -> "3P (3×230V)"; else -> "2P (230V)" }
                    }) { b = b.copy(poles = it, cableCores = null) }
                }
                if (t in railTypes) {
                    // width on the DIN rail: the standard one of the type, or one the user gives (any modular device)
                    val std = com.simpleelektrocad.core.calc.BoardSize.modules(b.copy(modules = null))
                    val none = t == BlockType.MODULAIR
                    ChoiceField(tr("Ширина в щите"), listOf<Int?>(null) + (1..12).toList(), b.modules, {
                        when (it) { null -> if (none) tr("не задана (укажите)") else tr("стандартная ({0} мод.)", std); else -> tr("{0} мод.", it) }
                    }) { b = b.copy(modules = it) }
                }
                if (t == BlockType.MODULAIR) {
                    Text(tr("Контактор, реле времени, УЗИП, счётчик и т. п.: укажите название и ширину в модулях."), style = MaterialTheme.typography.bodySmall)
                }
                if (t == BlockType.DIFFERENTIEEL) {
                    ChoiceField(tr("Чувствительность"), listOf(30, 100, 300), b.sensitivityMa ?: 300, { "${it} mA" }) { b = b.copy(sensitivityMa = it) }
                    ChoiceField(tr("Тип УЗО"), listOf("AC", "A", "B"), b.rcdType ?: "A", { tr("Тип {0}", it) }) { b = b.copy(rcdType = it) }
                }
                if (t == BlockType.AANSLUITING) {
                    ChoiceField(tr("Сечение кабеля ввода"), Standards.maxAmpereForSection.keys.toList(), b.cableSection ?: 10.0, { tr("{0} мм²", it) }) { b = b.copy(cableSection = it) }
                    ChoiceField(tr("Тип кабеля ввода"), listOf("XVB", "EXVB", "VOB", "XGB"), b.cableType ?: "XVB", { it }) { b = b.copy(cableType = it) }
                    ChoiceField(tr("Класс кабеля по пожаростойкости (CPR)"), Block.cableClasses, b.effectiveCableClass,
                        { if (it.isBlank()) tr("не указывать") else it }) { b = b.copy(cableClass = it) }
                    ChoiceField(tr("Жилы"), listOf(2, 3, 4, 5), b.effectiveCores, { "${it}G" }) { b = b.copy(cableCores = it) }
                    ChoiceField(tr("Способ прокладки"), listOf<String?>(null) + Standards.InstallMethod.entries.map { it.name }, b.installMethod,
                        { m -> Standards.InstallMethod.of(m)?.let { "${it.label} · ${it.nl}" } ?: tr("{0} (по умолчанию)", Standards.InstallMethod.DEFAULT.label) }) { b = b.copy(installMethod = it) }
                }
                if (t == BlockType.AUTOMAAT) {
                    ChoiceField(tr("Сечение кабеля"), Standards.maxAmpereForSection.keys.toList(), b.cableSection ?: 2.5,
                        { tr("{0} мм² (макс. {1} A)", it, Standards.maxAmpere(it)) }) { b = b.copy(cableSection = it) }
                    ChoiceField(tr("Тип кабеля"), listOf("XVB", "VOB", "EXVB", "XGB", "XFVB"), b.cableType ?: "XVB", { it }) { b = b.copy(cableType = it) }
                    ChoiceField(tr("Класс кабеля по пожаростойкости (CPR)"), Block.cableClasses, b.effectiveCableClass,
                        { if (it.isBlank()) tr("не указывать") else it }) { b = b.copy(cableClass = it) }
                    ChoiceField(tr("Жилы"), listOf(2, 3, 4, 5), b.effectiveCores, { "${it}G" }) { b = b.copy(cableCores = it) }
                    ChoiceField(tr("Кривая"), listOf("B", "C", "D"), b.effectiveCurve, { tr("Кривая {0}", it) }) { b = b.copy(curve = it) }
                    ChoiceField(tr("Отключающая способность Icn"), listOf<Double?>(null) + Standards.standardBreakingCapacities, b.breakingCapacityKa,
                        { it?.let { v -> tr("{0} кА", fmtNum(v)) } ?: tr("не указана") }) { b = b.copy(breakingCapacityKa = it) }
                    OutlinedTextField(
                        lengthText, { lengthText = it; b = b.copy(cableLengthM = it.replace(',', '.').toDoubleOrNull()?.takeIf { v -> v > 0 }) },
                        label = { Text(tr("Длина кабеля, м (для ΔU и Ik)")) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                    )
                    Text(tr("Условия прокладки (поправки к Iz, IEC 60364-5-52)"), style = MaterialTheme.typography.labelLarge)
                    ChoiceField(tr("Способ прокладки"), listOf<String?>(null) + Standards.InstallMethod.entries.map { it.name }, b.installMethod,
                        { m -> Standards.InstallMethod.of(m)?.let { "${it.label} · ${it.nl}" } ?: tr("{0} (по умолчанию)", Standards.InstallMethod.DEFAULT.label) }) { b = b.copy(installMethod = it) }
                    ChoiceField(tr("Линий в одном пучке / трубе"), (1..12).toList(), b.bundled ?: 1, { if (it == 1) tr("1 (отдельно)") else "${it}" }) {
                        b = b.copy(bundled = it.takeIf { n -> n > 1 })
                    }
                    ChoiceField(tr("Температура среды"), listOf(20, 25, 30, 35, 40, 45, 50), b.ambientC ?: 30, { "${it} °C" }) {
                        b = b.copy(ambientC = it.takeIf { t -> t != 30 })
                    }
                    Standards.izCorrected(b)?.let { iz ->
                        Text(tr("Iz' с поправками ≈ {0} A", fmtNum(Math.round(iz * 10) / 10.0)), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(b); onDismiss() }) { Text(tr("Сохранить")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Отмена")) } },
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
        title = { Text(tr("Свойства проекта / штамп")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                field(p.name, tr("Название")) { p = p.copy(name = it) }
                field(p.address, tr("Адрес установки")) { p = p.copy(address = it) }
                field(p.client, tr("Заказчик (Klant)")) { p = p.copy(client = it) }
                field(p.clientAddress, tr("Адрес заказчика")) { p = p.copy(clientAddress = it) }
                field(p.boardNumber, tr("Номер щита (Bordnummer)")) { p = p.copy(boardNumber = it) }
                Text(tr("Установщик (Installateur)"), style = MaterialTheme.typography.labelLarge)
                field(p.installer, tr("Фирма / имя")) { p = p.copy(installer = it) }
                field(p.installerCapacity, tr("Кем выступает (hoedanigheid), пусто = Installateur")) { p = p.copy(installerCapacity = it) }
                field(p.installerAddress, tr("Адрес установщика")) { p = p.copy(installerAddress = it) }
                field(p.installerVat, "BTW-nummer") { p = p.copy(installerVat = it) }
                field(p.installerPhone, tr("Телефон")) { p = p.copy(installerPhone = it) }
                field(p.installerEmail, "E-mail") { p = p.copy(installerEmail = it) }
                field(p.drawnBy, tr("Чертил (Getekend)")) { p = p.copy(drawnBy = it) }
                field(p.createdOn, tr("Дата")) { p = p.copy(createdOn = it) }
                field(p.version, tr("Версия чертежей")) { p = p.copy(version = it) }
                OutlinedTextField(
                    znet, { znet = it; it.replace(',', '.').toDoubleOrNull()?.let { v -> p = p.copy(networkImpedanceOhm = v.coerceIn(0.01, 5.0)) } },
                    label = { Text(tr("Сопротивление сети Zнет, Ом (для Ik)")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                )
                Text(tr("Сеть и заземление"), style = MaterialTheme.typography.labelLarge)
                ChoiceField(tr("Система заземления"), listOf("TT", "TN-S", "TN-C-S", "IT"), p.earthing,
                    { if (it == "TT") tr("TT (обычно в Бельгии)") else it }) { p = p.copy(earthing = it) }
                if (p.earthing == "TT") OutlinedTextField(
                    ra, { ra = it; p = p.copy(earthResistanceOhm = it.replace(',', '.').toDoubleOrNull()?.takeIf { v -> v > 0 }) },
                    label = { Text(tr("Сопротивление заземления Ra, Ом (≤ 30; до 100 — с УЗО 30 mA)")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    ik, { ik = it; p = p.copy(ikMaxKa = it.replace(',', '.').toDoubleOrNull()?.takeIf { v -> v > 0 }?.coerceAtMost(50.0)) },
                    label = { Text(tr("Ik max на вводе, кА (пусто = принять {0} кА)", fmtNum(Standards.ASSUMED_IK_MAX_KA))) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                )
                Text(tr("Значение Ik max даёт сетевая компания (Fluvius, Sibelga, ORES, RESA)."), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(p); onDismiss() }) { Text(tr("Сохранить")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Отмена")) } },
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
        title = { Text(tr("Новый щит")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(tr("Название (напр. APP_ZOLDER, GARAGE)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ChoiceField(tr("Питание"), listOf(false, true), ownSupply,
                    { if (it) tr("Отдельный ввод (свой счётчик)") else tr("Подщит — от линии другого щита") }) {
                    ownSupply = it; ampere = if (it) 40 else 25
                }
                if (!ownSupply) {
                    ChoiceField(tr("Питается от щита"), boards, from, { (r, b) -> Boards.title(project, r, b) }) { from = it }
                }
                ChoiceField(tr("Сеть"), listOf(2, 3, 4), poles, {
                    when (it) { 4 -> tr("3N~400V (4P, кабель 5G)"); 3 -> tr("3×230V (3P, кабель 4G)"); else -> tr("230V (2P, кабель 3G)") }
                }) { poles = it }
                ChoiceField(if (ownSupply) tr("Ввод, A") else tr("Автомат питающей линии, A"), Standards.standardBreakers, ampere, { "${it} A" }) { ampere = it }
                Text(
                    if (ownSupply) tr("Будет создан ввод (TELLER) с главным УЗО 300 mA. Щит получит свои листы и свою нумерацию.")
                    else tr("В выбранный щит добавится линия-фидер (автомат + кабель), за ней — подщит с УЗО 300 mA на отдельном листе."),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (ownSupply) onSupply(name, poles, ampere) else onSub(from.second.id, name, poles, ampere)
                onDismiss()
            }) { Text(tr("Добавить")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Отмена")) } },
    )
}

@Composable
fun RenameDialog(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Название щита")) },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { onSave(name.trim()); onDismiss() }) { Text(tr("Сохранить")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Отмена")) } },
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
        title = { Text(tr("Профиль проверки")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Профиль может только ужесточить требования AREI, но не ослабить их."), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CheckProfile.presets.forEach { pr ->
                        androidx.compose.material3.FilterChip(selected = c == pr, onClick = {
                            c = pr; light = fmtNum(pr.dropLimitLightPct); other = fmtNum(pr.dropLimitOtherPct)
                        }, label = { Text(pr.name) })
                    }
                }
                OutlinedTextField(c.name, { c = c.copy(name = it) }, label = { Text(tr("Название")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                num(light, tr("ΔU свет, % (AREI ≤ 3)")) { light = it; it.replace(',', '.').toDoubleOrNull()?.let { v -> c = c.copy(dropLimitLightPct = v) } }
                num(other, tr("ΔU прочее, % (AREI ≤ 5)")) { other = it; it.replace(',', '.').toDoubleOrNull()?.let { v -> c = c.copy(dropLimitOtherPct = v) } }
                ChoiceField(tr("Розеток на линию"), (4..8).toList(), c.maxSocketsPerCircuit, { "${it}" }) { c = c.copy(maxSocketsPerCircuit = it) }
                ChoiceField(tr("Автомат розеточной линии, макс."), listOf(16, 20), c.maxSocketAmpere, { "${it} A" }) { c = c.copy(maxSocketAmpere = it) }
                ChoiceField(tr("Сечение розеточной линии, мин."), listOf(2.5, 4.0), c.minSocketSection, { tr("{0} мм²", fmtNum(it)) }) { c = c.copy(minSocketSection = it) }
                ChoiceField(tr("Запас мощности ввода"), listOf(0, 10, 20, 30), c.loadReservePct, { "${it} %" }) { c = c.copy(loadReservePct = it) }
                ChoiceField(tr("Резерв модулей в щите"), listOf(0, 10, 20, 30, 40), c.spareModulesPct, { "${it} %" }) { c = c.copy(spareModulesPct = it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onExport) { Text(tr("Экспорт JSON")) }
                    TextButton(onClick = onImport) { Text(tr("Импорт JSON")) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(c.sanitized()); onDismiss() }) { Text(tr("Сохранить")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Отмена")) } },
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
        title = { Text(if (room == null) tr("Новая комната") else tr("Комната")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(tr("Название (Keuken, Badkamer…)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(tr("Название комнаты попадает в поле «Помещение» аппаратов: ванная (Badkamer) требует УЗО 30 mA."), style = MaterialTheme.typography.bodySmall)
                num(w, tr("Ширина, м")) { w = it }
                num(h, tr("Глубина, м")) { h = it }
                if (room != null) {
                    num(x, tr("X от левого края, м")) { x = it }
                    num(y, tr("Y от верхнего края, м")) { y = it }
                }
                Text(tr("Двери и окна"), style = MaterialTheme.typography.titleSmall)
                Text(tr("Отступ — от левого конца стены (верхняя/нижняя) или от верхнего (левая/правая). Дверь открывается внутрь комнаты."),
                    style = MaterialTheme.typography.bodySmall)
                for (o in openings) {
                    androidx.compose.material3.OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ChoiceField(tr("Тип"), OpeningKind.entries.toList(), o.kind, { "${it.label} · ${it.nl}" }) { k -> change(o.id) { it.copy(kind = k) } }
                            ChoiceField(tr("Стена"), WallSide.entries.toList(), o.side, { "${it.label} · ${it.nl}" }) { sd -> change(o.id) { it.copy(side = sd) } }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                num(offsetText[o.id] ?: fmtNum(o.offset), tr("Отступ, м"), Modifier.weight(1f)) { t ->
                                    offsetText[o.id] = t; d(t)?.let { v -> change(o.id) { it.copy(offset = v) } }
                                }
                                num(widthText[o.id] ?: fmtNum(o.width), tr("Ширина, м"), Modifier.weight(1f)) { t ->
                                    widthText[o.id] = t; d(t)?.let { v -> change(o.id) { it.copy(width = v) } }
                                }
                            }
                            Row {
                                if (o.kind == OpeningKind.DOOR) TextButton(onClick = { change(o.id) { it.copy(flip = !it.flip) } }) {
                                    Text(if (o.flip) tr("Петли: в конце ↔") else tr("Петли: в начале ↔"))
                                }
                                TextButton(onClick = { openings = openings.filter { it.id != o.id } }) { Text(tr("Удалить")) }
                            }
                        }
                    }
                }
                Row {
                    TextButton(onClick = { openings = openings + PlanOpening(kind = OpeningKind.DOOR) }) { Text(tr("+ Дверь")) }
                    TextButton(onClick = { openings = openings + PlanOpening(kind = OpeningKind.WINDOW, side = WallSide.N, width = 1.2) }) { Text(tr("+ Окно")) }
                }
                if (onDelete != null) TextButton(onClick = { onDelete(); onDismiss() }) { Text(tr("Удалить комнату")) }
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
            }) { Text(tr("Сохранить")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Отмена")) } },
    )
}


/** Devices that sit on the DIN rail of a board. */
private val railTypes = setOf(
    BlockType.AUTOMAAT, BlockType.DIFFERENTIEEL, BlockType.HOOFDSCHAKELAAR, BlockType.TELERUPTOR, BlockType.TIJDSCHAKELAAR, BlockType.SCHAKELKLOK,
    BlockType.TRANSFORMATOR, BlockType.MODULAIR,
)
