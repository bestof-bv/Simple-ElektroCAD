package com.simpleelektrocad.app.ui

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.clickable
import androidx.compose.runtime.saveable.rememberSaveable
import com.simpleelektrocad.core.model.ancestorsOf
import com.simpleelektrocad.core.rules.Finding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simpleelektrocad.app.AppViewModel
import com.simpleelektrocad.app.ShapeRenderer
import com.simpleelektrocad.core.calc.Calculations
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.Boards
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.circuitTitle
import com.simpleelektrocad.core.model.Category
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.model.find
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.Sources
import com.simpleelektrocad.core.render.EplanLayout
import com.simpleelektrocad.core.render.SchemaLayout
import com.simpleelektrocad.core.rules.Severity
import java.util.Locale
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.i18n.label

@Composable
fun SchemaScreen(vm: AppViewModel, page: Int, onPage: (Int) -> Unit) {
    val project by vm.project.collectAsStateWithLifecycle()
    val findings by vm.findings.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val eplan by vm.eplan.collectAsStateWithLifecycle()

    val errorIds = remember(findings) { findings.filter { it.severity == Severity.ERROR }.mapNotNull { it.blockId }.toSet() }
    val drawings = remember(project, errorIds, selected, eplan) {
        if (eplan) EplanLayout().layout(project, errorIds, selected, extras = false)  // only the schema: the plan and the board have their own tabs
        else project.roots.map { r -> SchemaLayout().layout(r, project.titleOf(r), errorIds, selected).copy(title = project.titleOf(r)) }
    }
    val pageIdx = page.coerceIn(0, drawings.lastIndex)
    val drawing = drawings[pageIdx]

    DisposableEffect(project, eplan, pageIdx) {
        val sheet = {
            if (eplan) EplanLayout().layout(project, extras = false).let { it[pageIdx.coerceAtMost(it.lastIndex)] }
            else project.roots.let { it[pageIdx.coerceAtMost(it.lastIndex)] }.let { r -> SchemaLayout().layout(r, project.titleOf(r)).copy(title = project.titleOf(r)) }
        }
        vm.currentSheet = sheet
        onDispose { if (vm.currentSheet === sheet) vm.currentSheet = null }
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var boardsMenu by remember { mutableStateOf(false) }
    var addingBoard by remember { mutableStateOf(false) }

    fun fit() {
        if (viewSize.width == 0) return
        scale = minOf(viewSize.width / drawing.width, viewSize.height / drawing.height).coerceIn(0.1f, 3f)
        offset = Offset(
            (viewSize.width - drawing.width * scale) / 2,
            if (eplan) (viewSize.height - drawing.height * scale) / 2 else 0f,
        )
    }
    LaunchedEffect(viewSize, eplan, pageIdx) { fit() }

    // when a block is selected from elsewhere (AI screen / tree), jump to the sheet that shows it
    LaunchedEffect(selected, eplan) {
        val id = selected ?: return@LaunchedEffect
        if (drawings[pageIdx].hitBoxes.none { it.blockId == id }) {
            drawings.indexOfFirst { d -> d.hitBoxes.any { it.blockId == id } }.takeIf { it >= 0 }?.let(onPage)
        }
    }

    val wide = LocalWide.current
    fun zoomBy(at: Offset, pan: Offset, zoom: Float) {
        val newScale = (scale * zoom).coerceIn(0.08f, 8f)
        offset = (offset - at) * (newScale / scale) + at + pan
        scale = newScale
    }
    val block = selected?.let { project.findBlock(it) }
    val canvas = @Composable {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { viewSize = it }
                .zoomAndPan(::zoomBy)
                .pointerInput(drawing) {
                    detectTapGestures { p ->
                        vm.select(drawing.hit((p.x - offset.x) / scale, (p.y - offset.y) / scale))
                    }
                },
        ) {
            withTransform({
                translate(offset.x, offset.y)
                scale(scale, scale, pivot = Offset.Zero)
            }) {
                drawRect(Color.White, size = androidx.compose.ui.geometry.Size(drawing.width, drawing.height))
                drawIntoCanvas { ShapeRenderer.draw(it.nativeCanvas, drawing) }
            }
        }
    }
    fun showBoard(id: String) { drawings.indexOfFirst { d -> d.hitBoxes.any { it.blockId == id } }.takeIf { it >= 0 }?.let(onPage) ?: vm.select(id) }

    if (wide) {
        /** 0: what can be added, 1: the boards with their circuits. */
        var list by rememberSaveable { mutableStateOf(1) }
        SideLayout(
            leftTitle = tr("Инструменты"),
            left = {
                Actions {
                    FilterChip(selected = eplan, onClick = { vm.setEplan(true) }, label = { Text("EPLAN") })
                    FilterChip(selected = !eplan, onClick = { vm.setEplan(false) }, label = { Text(tr("Обзор")) })
                }
                if (drawings.size > 1) Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onPage(pageIdx - 1) }, enabled = pageIdx > 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, tr("Назад")) }
                    Text(tr("Лист {0} из {1}", pageIdx + 1, drawings.size), style = MaterialTheme.typography.labelLarge)
                    IconButton(onClick = { onPage(pageIdx + 1) }, enabled = pageIdx < drawings.lastIndex) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Вперёд")) }
                }
                PanelTabs(listOf(tr("Компоненты"), tr("Линии")), list) { list = it }
                if (list == 0) {
                    // the selected block and what it hangs on: every one of them that takes blocks is a place to add to
                    val from = block ?: project.root
                    val places = ((project.rootOf(from.id)?.ancestorsOf(from.id) ?: emptyList()) + from).filter { BlockType.allowedChildren(it.type).isNotEmpty() }
                    var placeId by remember(from.id) { mutableStateOf(places.lastOrNull()?.id) }
                    val place = places.firstOrNull { it.id == placeId } ?: places.lastOrNull() ?: project.root
                    val tags = remember(project) { project.roots.fold(emptyMap<String, String>()) { m, r -> m + Numbering.tags(r) } }
                    ChoiceField(tr("Куда добавить"), places.ifEmpty { listOf(place) }, place, { b -> if (b.type == BlockType.AUTOMAAT) b.circuitTitle(tags[b.id]).ifBlank { b.displayName() } else b.displayName() }) { placeId = it.id }
                    Palette(deviceSections(BlockType.allowedChildren(place.type), null) { vm.addChild(place.id, it) }, first = "SOCKETS,PROTECTION")
                } else {
                    val rows = remember(project) { circuitRows(project) }
                    CircuitList(rows, selected) { r -> if (r.board) showBoard(r.id) else vm.select(r.id) }
                    TextButton(onClick = { addingBoard = true }) { Icon(Icons.Default.Add, null); Text(tr("Добавить щит…")) }
                }
            },
            rightTitle = tr("Параметры"),
            right = {
                if (block != null) BlockPanel(vm, block)
                else {
                    Text(tr("Коснитесь аппарата на чертеже или линии в списке. Параметры появятся здесь."), style = MaterialTheme.typography.bodySmall)
                    val open = findings.filter { it.severity != Severity.INFO }
                    if (open.isNotEmpty()) PanelLabel(tr("Проверка по AREI"))
                    open.forEach { FindingLine(vm, it, onClick = it.blockId?.let { id -> { vm.select(id) } }) }
                }
            },
        ) {
            canvas()
            if (eplan && drawing.title.isNotBlank()) Text(drawing.title, Modifier.align(Alignment.TopStart).padding(12.dp), style = MaterialTheme.typography.labelMedium, color = Tokens.Muted)
            ZoomBar({ zoomBy(Offset(viewSize.width / 2f, viewSize.height / 2f), Offset.Zero, it) }) { fit() }
        }
    } else Box(Modifier.fillMaxSize().background(Tokens.Table)) {
        canvas()

        // top toolbar: style + sheets
        Surface(Modifier.align(Alignment.TopCenter).padding(8.dp), shape = MaterialTheme.shapes.large, tonalElevation = 3.dp, shadowElevation = 2.dp) {
            // scrolls sideways on narrow phones so no button is cut off
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box {
                    AssistChip(onClick = { boardsMenu = true }, label = { Text(tr("Щиты")) }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.ViewList, null) })
                    DropdownMenu(expanded = boardsMenu, onDismissRequest = { boardsMenu = false }) {
                        Boards.all(project).forEach { (r, b) ->
                            DropdownMenuItem(
                                text = { Text((if (b.id == r.id) "" else "   ↳ ") + Boards.title(project, r, b)) },
                                onClick = {
                                    boardsMenu = false
                                    showBoard(b.id)
                                },
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text(tr("Добавить щит…")) }, leadingIcon = { Icon(Icons.Default.Add, null) },
                            onClick = { boardsMenu = false; addingBoard = true })
                    }
                }
                FilterChip(selected = eplan, onClick = { vm.setEplan(true) }, label = { Text("EPLAN") })
                FilterChip(selected = !eplan, onClick = { vm.setEplan(false) }, label = { Text(tr("Обзор")) })
                if (drawings.size > 1) {
                    IconButton(onClick = { onPage(pageIdx - 1) }, enabled = pageIdx > 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, tr("Назад")) }
                    Text("${pageIdx + 1}/${drawings.size}", style = MaterialTheme.typography.labelLarge)
                    IconButton(onClick = { onPage(pageIdx + 1) }, enabled = pageIdx < drawings.lastIndex) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Вперёд")) }
                }
                IconButton(onClick = { fit() }) { Icon(Icons.Default.FitScreen, tr("Вписать")) }
            }
        }
        if (eplan && drawing.title.isNotBlank()) {
            Text(drawing.title, Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 64.dp), style = MaterialTheme.typography.labelMedium, color = Color.Gray)
        }

        if (block != null) Card(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { BlockPanel(vm, block) }
        }
    }
    if (addingBoard) AddBoardDialog(project, onSub = vm::addSubBoard, onSupply = vm::addSupply) { addingBoard = false }
}

/** The selected block: its values, checks and buttons. Below the drawing on a phone, beside it in a wide window. */
@Composable
fun BlockPanel(vm: AppViewModel, block: Block) {
    val project by vm.project.collectAsStateWithLifecycle()
    val findings by vm.findings.collectAsStateWithLifecycle()
    val calcs by vm.calcs.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    val names = remember(project) { project.roots.fold(emptyMap<String, String>()) { m, r -> m + Numbering.compute(r) } }
    val tags = remember(project) { project.roots.fold(emptyMap<String, String>()) { m, r -> m + Numbering.tags(r) } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        VariantIcon(com.simpleelektrocad.core.model.Variant.of(block), 36.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(listOfNotNull(names[block.id], if (block.type == BlockType.AUTOMAAT) block.circuitTitle(tags[block.id]).ifBlank { block.displayName() } else listOfNotNull(tags[block.id], block.displayName()).joinToString("  ")).joinToString("  "), style = MaterialTheme.typography.titleMedium)
            Text(block.type.label + (block.summary().takeIf { it.isNotBlank() }?.let { " · ${it}" } ?: ""), style = MaterialTheme.typography.bodySmall)
        }
        IconButton(onClick = { vm.select(null) }) { Icon(Icons.Default.Close, tr("Закрыть")) }
    }
    val types = remember(project, block) { com.simpleelektrocad.core.model.Switching.choices(project, block) }
    if (types.size > 1) ChoiceField(tr("Тип аппарата"), types, block.type, { it.label }, { it }) { vm.setType(block.id, it) }
    QuickEdit(vm, block)
    calcs.firstOrNull { it.circuitId == block.id }?.let { CalcLine(it) }
    if (block.type.isSource) SourceLine(project, block, calcs)
    findings.filter { it.blockId == block.id && it.severity != Severity.INFO }.forEach { FindingLine(vm, it) }
    Actions {
        FilledTonalButton(onClick = { editing = true }) { Icon(Icons.Default.Edit, null); Text(tr(" Все свойства")) }
        Box {
            FilledTonalButton(onClick = { adding = true }) { Icon(Icons.Default.Add, null); Text(tr(" Добавить")) }
            AddBlockMenu(block.type, adding, { adding = false }) { vm.addChild(block.id, it) }
        }
        if (block.id != project.root.id) IconButton(onClick = { vm.delete(block.id) }) { Icon(Icons.Default.Delete, tr("Удалить")) }
    }
    if (editing) BlockEditDialog(block, types, onSave = vm::updateBlock) { editing = false }
}

@Composable
private fun FindingLine(vm: AppViewModel, f: Finding, onClick: (() -> Unit)? = null) =
    Row(if (onClick == null) Modifier else Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("• ${f.message}", color = severityColor(f.severity), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        f.fix?.let { AssistChip(onClick = { vm.applyFix(f) }, label = { Text(tr("Исправить")) }) }
    }

/** What the panels, the inverter and its circuit do together: shown for each of them. */
@Composable
private fun SourceLine(project: Project, block: Block, calcs: List<Calculations.CircuitCalc>) {
    val path = (project.rootOf(block.id)?.ancestorsOf(block.id) ?: return) + block
    val inverter = path.lastOrNull { it.type == BlockType.OMVORMER } ?: return
    val c = path.lastOrNull { it.type == BlockType.AUTOMAAT }?.let { k -> calcs.firstOrNull { it.circuitId == k.id } }
    val peak = Sources.peakW(inverter)
    fun kilo(w: Int) = fmtNum(Math.round(w / 10.0) / 100.0)
    Text(
        listOfNotNull(
            if (peak > 0) tr("Панели {0} kWp", kilo(peak)) else null,
            tr("инвертор {0} kVA", kilo(inverter.effectivePowerW)) + if (inverter.powerW == null && peak > 0) tr(" (по панелям)") else "",
            c?.let { tr("ток линии {0} A, автомат {1} A", fmt1(it.ib).replace('.', ','), it.inA ?: "?") },
        ).joinToString(" · "),
        style = MaterialTheme.typography.labelMedium, color = if (c != null && !c.loadOk) Tokens.Error else Color.Unspecified,
    )
}

/** Steppers that change the selected block immediately; the drawing, checks and calculations follow live. */
@Composable
private fun QuickEdit(vm: AppViewModel, b: Block) {
    Actions {
        val hasAmpere = b.type.category == Category.SUPPLY && b.type != BlockType.VERDEELBORD ||
            b.type.category == Category.PROTECTION || b.type == BlockType.AUTOMAAT
        if (hasAmpere) Stepper("${b.ampere ?: "?"} A", { vm.stepAmpere(b.id, -1) }, { vm.stepAmpere(b.id, +1) })
        if (b.type == BlockType.AUTOMAAT) {
            Stepper(tr("{0} мм²", b.cableSection ?: "?"), { vm.stepSection(b.id, -1) }, { vm.stepSection(b.id, +1) })
            AssistChip(onClick = { vm.cycleCurve(b.id) }, label = { Text(tr("кривая {0}", b.effectiveCurve)) })
            AssistChip(onClick = { vm.cycleBreakingCapacity(b.id) }, label = { Text("Icn ${b.breakingCapacityKa?.let { fmtNum(it) + tr(" кА") } ?: "?"}") })
        }
        if (hasAmpere) AssistChip(onClick = { vm.cyclePoles(b.id) }, label = { Text("${b.polesText}") })
        if (b.type == BlockType.DIFFERENTIEEL) AssistChip(onClick = { vm.cycleSensitivity(b.id) }, label = { Text("${b.sensitivityMa ?: "?"} mA") })
        if (b.type == BlockType.ZONNEPANELEN) Stepper(tr("{0} пан.", b.panels ?: "?"), { vm.stepPanels(b.id, -1) }, { vm.stepPanels(b.id, +1) })
        else if (b.type.isConsumer && !b.type.isSource || b.type == BlockType.SCHAKELAAR) Stepper("×${b.count}", { vm.stepCount(b.id, -1) }, { vm.stepCount(b.id, +1) })
        if (b.type == BlockType.AUTOMAAT) {
            var text by remember(b.id) { mutableStateOf(b.cableLengthM?.let { fmt0(it) } ?: "") }
            OutlinedTextField(
                text, { t -> text = t; vm.setLength(b.id, t.replace(',', '.').toDoubleOrNull()) },
                label = { Text(tr("Длина, м")) }, singleLine = true, modifier = Modifier.padding(bottom = 4.dp).width(120.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        }
    }
}

@Composable
private fun Stepper(text: String, minus: () -> Unit, plus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = minus) { Text("−") }
        Text(text, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.labelLarge)
        FilledTonalIconButton(onClick = plus) { Text("+") }
    }
}

private fun fmt0(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.ROOT, "%.1f", v)
private fun fmt1(v: Double) = String.format(Locale.ROOT, "%.1f", v)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CalcLine(c: Calculations.CircuitCalc) {
    val ok = Tokens.Success; val bad = Tokens.Error
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Ib ${fmt1(c.ib)} A", color = if (c.loadOk) ok else bad, style = MaterialTheme.typography.labelMedium)
        Text("Iz ${c.iz ?: "?"} A", style = MaterialTheme.typography.labelMedium)
        Text(c.cumulativeDropPct?.let { "ΔU ${fmt1(it)} %" } ?: tr("ΔU — (нет длины)"), color = if (c.dropOk) ok else bad, style = MaterialTheme.typography.labelMedium)
        Text(c.ikMinA?.let { "Ik ${it.toInt()} A ≥ ${c.ikRequiredA?.toInt()} A" } ?: "Ik —", color = if (c.tripOk) ok else bad, style = MaterialTheme.typography.labelMedium)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        c.izCorrected?.let { Text("Iz' ${fmt1(it)} A", color = if (c.deratedOk) ok else bad, style = MaterialTheme.typography.labelMedium) }
        c.ikMaxA?.let { Text(tr("Ik,max {0} кА / Icn {1}", fmt1(it / 1000), c.icnKa?.let { v -> fmtNum(v) } ?: "?"), color = if (c.breakingOk) ok else bad, style = MaterialTheme.typography.labelMedium) }
    }
}
