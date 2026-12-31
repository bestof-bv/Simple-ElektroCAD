package com.simpleelektrocad.app.ui

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.HighlightAlt
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import com.simpleelektrocad.app.LocalPlatform
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simpleelektrocad.app.AppViewModel
import com.simpleelektrocad.app.ShapeRenderer
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Boards
import com.simpleelektrocad.core.model.CableRoutes
import com.simpleelektrocad.core.model.CableSettings
import com.simpleelektrocad.core.model.CircuitLines
import com.simpleelektrocad.core.model.CircuitLinks
import com.simpleelektrocad.core.model.circuitTitle
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.model.ObjectKind
import com.simpleelektrocad.core.model.ObjectPreset
import com.simpleelektrocad.core.model.Variant
import com.simpleelektrocad.core.model.PlanObject
import com.simpleelektrocad.core.model.PlanTarget
import com.simpleelektrocad.core.model.WetKind
import com.simpleelektrocad.core.model.Plans
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.feedsBoard
import com.simpleelektrocad.core.model.walk
import com.simpleelektrocad.core.model.PlanLayer
import com.simpleelektrocad.core.model.ancestorsOf
import com.simpleelektrocad.core.model.localDescendants
import com.simpleelektrocad.core.render.PlanLayout
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.i18n.label

/**
 * Where devices can be put, with its name for the picker: a circuit, or a group (an RCD, or a board without RCD)
 * that gets a new circuit with the device (macro).
 */
private data class CircuitChoice(val id: String, val name: String, val group: Boolean = false)

private fun circuitChoices(p: Project): List<CircuitChoice> = Boards.all(p).flatMap { (root, board) ->
    val names = Numbering.compute(root)
    val tags = Numbering.tags(root)
    val title = Boards.title(p, root, board)
    val several = Boards.all(p).size > 1
    val circuits = Numbering.circuitsOf(board).filter { !it.feedsBoard() }.associateBy { it.id }
    fun circuit(k: Block): CircuitChoice {
        return CircuitChoice(k.id, listOfNotNull(if (several) title else null, names[k.id], k.circuitTitle(tags[k.id]).ifBlank { null }).joinToString(" · "))
    }
    // the board in tree order: each RCD (a group) followed by its circuits
    val out = mutableListOf<CircuitChoice>()
    fun walk(b: Block, depth: Int) {
        for (c in b.children) when (c.type) {
            BlockType.DIFFERENTIEEL -> {
                val rcd = listOfNotNull(c.label.ifBlank { null }, c.sensitivityMa?.let { "${it} mA" }).joinToString(" ")
                out += CircuitChoice(c.id, "  ".repeat(depth) + "▸ " + listOfNotNull(if (several) title else null, tr("группа: {0}", rcd)).joinToString(" · ") + tr(" (+ новый автомат)"), group = true)
                walk(c, depth + 1)
            }
            BlockType.HOOFDSCHAKELAAR -> walk(c, depth)
            BlockType.AUTOMAAT -> circuits[c.id]?.let { out += circuit(it).let { ch -> ch.copy(name = "  ".repeat(depth) + ch.name) } }
            else -> {}
        }
    }
    walk(board, 0)
    if (out.none { it.group }) out.add(0, CircuitChoice(board.id, "▸ " + title + tr(" (+ новый автомат)"), group = true))
    // circuits the walk did not reach stay pickable
    out + circuits.values.filter { k -> out.none { it.id == k.id } }.map(::circuit)
}

/** Every circuit whose cable can be laid, the feeders of sub-boards included. */
private fun cableChoices(p: Project): List<CircuitChoice> = Boards.all(p).flatMap { (root, board) ->
    val names = Numbering.compute(root)
    val tags = Numbering.tags(root)
    val title = Boards.title(p, root, board).takeIf { Boards.all(p).size > 1 }
    Numbering.circuitsOf(board).map { k -> CircuitChoice(k.id, listOfNotNull(title, names[k.id], k.circuitTitle(tags[k.id])).joinToString(" · ")) }
}

/** Name of a part of the plan for the picker. */
private fun layerName(l: PlanLayer) = when (l) {
    PlanLayer.ALL -> tr("Всё")
    PlanLayer.POWER -> tr("Розетки и выключатели")
    PlanLayer.LIGHT -> tr("Свет")
}

private fun linesName(l: CircuitLines) = when (l) {
    CircuitLines.ALL -> tr("Все")
    CircuitLines.ACTIVE -> tr("Активная")
    CircuitLines.NONE -> tr("Нет")
}

/** UNDERLAY moves the architect's plan, SCALE takes two points on it, TRACE two corners of a room. */
private enum class Mode { SELECT, PLACE, OBJECT, CABLE, UNDERLAY, SCALE, TRACE }

/**
 * Floor plan (situatieschema): levels with rooms; devices are put on the plan for a chosen circuit
 * and appear in the eendraadschema at once (and disappear from it when removed here).
 * @param linked beside the schema: what is selected there is selected here, and the other way round
 */
@Composable
fun PlanScreen(vm: AppViewModel, linked: Boolean = false, onShowBlock: (String) -> Unit) {
    val ui = LocalPlatform.current
    val project by vm.project.collectAsStateWithLifecycle()
    var levelId by rememberSaveable { mutableStateOf<String?>(null) }
    val level = Plans.level(project, levelId)
    var selected by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf(Mode.SELECT) }
    val circuits = remember(project) { circuitChoices(project) }
    var circuitId by rememberSaveable { mutableStateOf<String?>(null) }
    val circuit = circuits.firstOrNull { it.id == circuitId } ?: circuits.firstOrNull()
    var variant by remember { mutableStateOf(Variant(BlockType.STOPCONTACT)) }
    val type = variant.type
    var levelMenu by remember { mutableStateOf(false) }
    var addingRoom by remember { mutableStateOf(false) }
    var renamingLevel by remember { mutableStateOf(false) }
    var addingLevel by remember { mutableStateOf(false) }
    /** Place a device of the schema that is not yet on the plan (else: a new point). */
    var fromSchema by rememberSaveable { mutableStateOf(false) }
    var existingId by rememberSaveable { mutableStateOf<String?>(null) }
    var free by rememberSaveable { mutableStateOf(false) }
    var preset by rememberSaveable { mutableStateOf(ObjectPreset.BED) }
    var editingObject by remember { mutableStateOf(false) }

    /** The part that is being designed: everything, sockets and switches, or the lights with their switches. */
    var layer by rememberSaveable { mutableStateOf(PlanLayer.ALL) }
    var layerMenu by remember { mutableStateOf(false) }
    val palette = (Plans.placeable + BlockType.VERDEELBORD).filter(layer::offers)

    val cableCircuits = remember(project, layer) {
        val all = cableChoices(project)
        // on the lighting part only the circuits with switches or lights
        if (layer != PlanLayer.LIGHT) all
        else all.filter { c -> project.findBlock(c.id)?.localDescendants()?.any { it.type.isLight || it.type.isSwitch } == true }.ifEmpty { all }
    }
    var cableId by rememberSaveable { mutableStateOf<String?>(null) }
    val cable = cableCircuits.firstOrNull { it.id == cableId } ?: cableCircuits.firstOrNull()
    /** The run that the next tap goes on from; null: a new run or a branch. */
    var run by remember(cable?.id, levelId) { mutableStateOf<String?>(null) }
    var cableSettings by remember { mutableStateOf(false) }

    val lines = project.plan.circuitLines
    var linesMenu by remember { mutableStateOf(false) }
    /** The circuit that stands out when only its lines are shown. */
    val active = if (lines != CircuitLines.ACTIVE) null else circuits.filter { !it.group }.let { all -> all.firstOrNull { it.id == circuitId } ?: all.firstOrNull() }

    val loading by vm.loadingUnderlay.collectAsStateWithLifecycle()
    /** The first of the two points to be tapped, then with the second one while the distance is asked. */
    var first by remember(mode, levelId) { mutableStateOf<Pair<Double, Double>?>(null) }
    var second by remember(mode, levelId) { mutableStateOf<Pair<Double, Double>?>(null) }
    var traceName by remember { mutableStateOf("") }
    /** What fits on the sheet, held while the underlay is dragged: else the drawing would move along with it. */
    var held by remember { mutableStateOf<List<Double>?>(null) }

    if (level == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("План помещений (situatieschema)"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        tr("Нарисуйте комнаты этажа и расставьте розетки, светильники и выключатели. Каждый аппарат сразу ") +
                            tr("попадает в выбранную линию однолинейной схемы, а план выводится отдельным листом в PDF и DXF."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = { levelId = vm.addLevel("Gelijkvloers") }) { Icon(Icons.Default.Add, null); Text(tr(" Создать этаж")) }
                }
            }
        }
        return
    }

    val (drawing, sheet) = remember(project, level.id, selected, mode == Mode.CABLE, cable?.id, layer, active?.id, held) {
        PlanLayout().sheet(project, level, selected, cables = if (mode == Mode.CABLE) PlanLayout.CableView(cable?.id ?: "") else null, layer = layer, active = active?.id, extents = held)
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    fun fit() {
        if (viewSize.width == 0) return
        scale = minOf(viewSize.width / drawing.width, viewSize.height / drawing.height).coerceIn(0.1f, 3f)
        offset = Offset((viewSize.width - drawing.width * scale) / 2, (viewSize.height - drawing.height * scale) / 2)
    }
    LaunchedEffect(viewSize, level.id) { fit() }

    val selItem = selected?.takeIf { it.startsWith(PlanLayout.ITEM_PREFIX) }?.removePrefix(PlanLayout.ITEM_PREFIX)
        ?.let { id -> level.items.firstOrNull { it.id == id } }
    val selRoom = selected?.takeIf { it.startsWith(PlanLayout.ROOM_PREFIX) }?.removePrefix(PlanLayout.ROOM_PREFIX)
        ?.let { id -> level.rooms.firstOrNull { it.id == id } }
    val selObject = selected?.takeIf { it.startsWith(PlanLayout.OBJECT_PREFIX) }?.removePrefix(PlanLayout.OBJECT_PREFIX)
        ?.let { id -> level.objects.firstOrNull { it.id == id } }
    if (linked) {
        val shown by vm.selected.collectAsStateWithLifecycle()
        LaunchedEffect(shown) {
            val id = shown ?: return@LaunchedEffect
            (if (project.findBlock(id)?.type == BlockType.AUTOMAAT) id else CircuitLinks.circuitOf(project, id))?.let { circuitId = it }
            if (selItem?.blockId == id || mode != Mode.SELECT) return@LaunchedEffect
            val on = (listOf(level) + project.plan.levels).firstOrNull { l -> l.items.any { it.blockId == id } }
            if (on != null) levelId = on.id
            selected = on?.items?.first { it.blockId == id }?.let { PlanLayout.ITEM_PREFIX + it.id }
        }
        LaunchedEffect(selItem?.id) { selItem?.let { vm.select(it.blockId) } }
    }
    // beside the schema it is the schema that counts as the open sheet
    if (!linked) DisposableEffect(project, level.id, mode == Mode.CABLE, layer) {
        val sheet = {
            PlanLayout().sheet(project, if (level.underlay?.print == true) level else level.copy(underlay = null), null, cables = if (mode == Mode.CABLE) PlanLayout.CableView() else null, layer = layer).first
        }
        vm.currentSheet = sheet
        onDispose { if (vm.currentSheet === sheet) vm.currentSheet = null }
    }
    val unplaced = remember(project, circuit, layer) {
        when {
            circuit == null -> emptyList()
            // a group: what is not on the plan in all its circuits
            circuit.group -> project.findBlock(circuit.id)?.walk()?.filter { it.type == BlockType.AUTOMAAT }
                ?.flatMap { Plans.unplaced(project, it.id) }?.distinctBy { it.id }?.toList() ?: emptyList()
            else -> Plans.unplaced(project, circuit.id)
        }.filter { CableRoutes.shows(project, layer, it) }
    }
    val existing = unplaced.firstOrNull { it.id == existingId } ?: unplaced.firstOrNull()

    // the panel of the sheet (overview, legend) starts here: no placing on it
    val sheetRight = drawing.width - 300f
    val currentSheet = rememberUpdatedState(sheet)
    val currentDrawing = rememberUpdatedState(drawing)
    val currentLevel = rememberUpdatedState(level)
    val currentProject = rememberUpdatedState(project)
    val currentSelected = rememberUpdatedState(selected)
    /** The circuit whose cable is being laid; null outside the cable mode. */
    val currentLayer = rememberUpdatedState(layer)
    val currentCable = rememberUpdatedState(cable?.id?.takeIf { mode == Mode.CABLE })

    /** Taps up to 10 m around the building count (garden, terrace, drive); further out is the margin of the sheet. */
    fun nearPlan(x: Double, y: Double, px: Float): Boolean {
        val under = level.underlay?.takeIf { it.visible }?.bounds()
        if (level.rooms.isEmpty() && under == null) return x > -0.5 && y > -0.5
        val l = minOf(level.rooms.minOfOrNull { it.x } ?: 1e9, under?.get(0) ?: 1e9) - 10; val t = minOf(level.rooms.minOfOrNull { it.y } ?: 1e9, under?.get(1) ?: 1e9) - 10
        val r = maxOf(level.rooms.maxOfOrNull { it.x + it.w } ?: -1e9, under?.get(2) ?: -1e9) + 10; val b = maxOf(level.rooms.maxOfOrNull { it.y + it.h } ?: -1e9, under?.get(3) ?: -1e9) + 10
        return x in l..r && y in t..b && px < sheetRight
    }

    fun onTap(px: Float, py: Float) {
        val (x, y) = sheet.toMetres(px, py)
        when (mode) {
            Mode.PLACE -> {
                val c = circuit ?: run { ui.toast(tr("Сначала добавьте линию (automaat) в схему")); return }
                if (!nearPlan(x, y, px)) return
                if (fromSchema) {
                    val b = existing ?: run { ui.toast(tr("Все аппараты этой линии уже на плане")); return }
                    vm.placeExisting(level.id, b.id, x, y, free)
                } else {
                    val on = vm.placeOn(level.id, c.id, variant, x, y, free)
                    when {
                        on == null && type == BlockType.VERDEELBORD -> ui.toast(tr("Щит ставится для линии, а не для группы"))
                        on == null -> ui.toast(tr("Перекрёстный выключатель ставится после проходного в той же линии"), long = true)
                        on != c.id -> {
                            // the macro made a new circuit: the next devices go there
                            circuitId = on
                            ui.toast(tr("Добавлен новый автомат с аппаратом; следующие аппараты — в эту линию"))
                        }
                    }
                }
            }
            Mode.OBJECT -> {
                if (!nearPlan(x, y, px)) return
                vm.addObject(level.id, preset, x, y, preset.nl)?.let { selected = PlanLayout.OBJECT_PREFIX + it }
                mode = Mode.SELECT
            }
            Mode.CABLE -> {
                val c = cable ?: run { ui.toast(tr("Сначала добавьте линию (automaat) в схему")); return }
                if (!nearPlan(x, y, px)) return
                val item = drawing.hit(px, py)?.takeIf { it.startsWith(PlanLayout.ITEM_PREFIX) }?.removePrefix(PlanLayout.ITEM_PREFIX)
                val laid = vm.layCable(level.id, c.id, run, x, y, item)
                if (laid == null) ui.toast(tr("Этот аппарат на другой линии. Выберите её в списке линий.")) else run = laid
            }
            Mode.SELECT -> {
                selected = drawing.hit(px, py)
                // the circuit of the device is the one to look at
                val item = selected?.takeIf { it.startsWith(PlanLayout.ITEM_PREFIX) }?.removePrefix(PlanLayout.ITEM_PREFIX)?.let { id -> level.items.firstOrNull { it.id == id } }
                if (active != null && item != null) CircuitLinks.circuitOf(project, item.blockId)?.let { circuitId = it }
            }
            Mode.UNDERLAY -> {}
            Mode.SCALE -> if (px < sheetRight) { if (first == null) first = x to y else second = x to y }
            Mode.TRACE -> {
                if (!nearPlan(x, y, px)) return
                val a = first
                if (a == null) first = x to y
                else {
                    val id = vm.addRoomAt(level.id, traceName.trim(), a.first, a.second, x, y)
                    if (id == null) ui.toast(tr("Комната слишком маленькая: коснитесь противоположного угла."))
                    else traceName = ""
                    first = null
                }
            }
        }
    }

    val wide = LocalWide.current
    fun zoomBy(at: Offset, pan: Offset, zoom: Float) {
        val newScale = (scale * zoom).coerceIn(0.08f, 8f)
        offset = (offset - at) * (newScale / scale) + at + pan
        scale = newScale
    }
    val canvas = @Composable {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { viewSize = it }
                .zoomAndPan(::zoomBy)
                .pointerInput(level.id) {
                    // drag a device, a door or window (ends resize it), furniture, or the selected room (edges resize)
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // two points are being taken: a finger moves the sheet
                        if (mode == Mode.SCALE || mode == Mode.TRACE) return@awaitEachGesture
                        val sh = currentSheet.value
                        val lv = currentLevel.value
                        val k = scale * sh.scale
                        val (mx, my) = sh.toMetres((down.position.x - offset.x) / scale, (down.position.y - offset.y) / scale)
                        val sel = currentSelected.value
                        val laying = currentCable.value
                        // a device where its symbol is drawn (against the wall), else what the model finds there
                        val onSymbol = currentDrawing.value.hit((down.position.x - offset.x) / scale, (down.position.y - offset.y) / scale)
                        val target = if (mode == Mode.UNDERLAY) (if (lv.underlay?.visible == true) PlanTarget.Underlay else return@awaitEachGesture)
                        else if (laying != null) CableRoutes.grip(lv, laying, mx, my, 18.0 / k + 0.1) { c, i -> CableRoutes.inLayer(currentProject.value, lv, c, i, currentLayer.value) } ?: return@awaitEachGesture
                        else onSymbol?.takeIf { it.startsWith(PlanLayout.ITEM_PREFIX) }?.let { PlanTarget.Item(it.removePrefix(PlanLayout.ITEM_PREFIX)) } ?: Plans.hit(
                            currentProject.value, lv, mx, my, tol = 18.0 / k,
                            selectedRoom = sel?.takeIf { it.startsWith(PlanLayout.ROOM_PREFIX) }?.removePrefix(PlanLayout.ROOM_PREFIX),
                            selectedObject = sel?.takeIf { it.startsWith(PlanLayout.OBJECT_PREFIX) }?.removePrefix(PlanLayout.OBJECT_PREFIX),
                        ) ?: return@awaitEachGesture
                        var total = Offset.Zero
                        val start = awaitTouchSlopOrCancellation(down.id) { ch, over -> ch.consume(); total += over } ?: return@awaitEachGesture
                        if (target == PlanTarget.Underlay) {
                            // two fingers zoom
                            if (currentEvent.changes.count { it.pressed } > 1) return@awaitEachGesture
                            held = sh.extents
                        }
                        when (target) {
                            is PlanTarget.Item -> selected = PlanLayout.ITEM_PREFIX + target.itemId
                            is PlanTarget.Obj -> selected = PlanLayout.OBJECT_PREFIX + target.objectId
                            else -> {}
                        }
                        vm.drag(lv.id, target, (total.x / k).toDouble(), (total.y / k).toDouble())
                        drag(start.id) { ch ->
                            total += ch.positionChange()
                            ch.consume()
                            vm.drag(lv.id, target, (total.x / k).toDouble(), (total.y / k).toDouble())
                        }
                        vm.endDrag()
                        held = null
                    }
                }
                .pointerInput(drawing, mode, circuit, variant, fromSchema, existing, free, preset, cable, run, active) {
                    detectTapGestures { p -> onTap((p.x - offset.x) / scale, (p.y - offset.y) / scale) }
                },
        ) {
            withTransform({
                translate(offset.x, offset.y)
                scale(scale, scale, pivot = Offset.Zero)
            }) {
                drawRect(Color.White, size = androidx.compose.ui.geometry.Size(drawing.width, drawing.height))
                drawIntoCanvas { ShapeRenderer.draw(it.nativeCanvas, drawing) }
            }
            // the points tapped so far
            fun at(p: Pair<Double, Double>) = sheet.toSheet(p.first, p.second).let { (x, y) -> Offset(offset.x + x * scale, offset.y + y * scale) }
            val marks = listOfNotNull(first, second).map(::at)
            if (marks.size == 2) drawLine(Tokens.Primary, marks[0], marks[1], 2.dp.toPx())
            for (m in marks) {
                val a = 12.dp.toPx()
                drawLine(Tokens.Primary, m - Offset(a, 0f), m + Offset(a, 0f), 2.dp.toPx()); drawLine(Tokens.Primary, m - Offset(0f, a), m + Offset(0f, a), 2.dp.toPx())
                drawCircle(Tokens.Primary, 6.dp.toPx(), m, style = Stroke(2.dp.toPx()))
            }
        }
    }

    val allLocked = level.rooms.isNotEmpty() && level.rooms.all { it.locked } && level.objects.all { it.locked }
    fun showLayer(l: PlanLayer) {
        layer = l; selected = null; run = null
        if (!l.offers(type)) variant = Variant(if (l == PlanLayer.LIGHT) BlockType.LICHTPUNT else BlockType.STOPCONTACT)
    }
    fun openUnderlay() = ui.openFile(tr("План архитектора: JPG, PNG или DXF"), "*.dxf;*.jpg;*.jpeg;*.png") { name, read ->
        vm.loadUnderlay(level.id, name, read, { ui.jpeg(it, 2400) }, { ui.toast(it, long = true) }) { mode = Mode.UNDERLAY }
    }
    val linesChips = @Composable {
        PanelLabel(tr("Линии групп"))
        Actions { CircuitLines.entries.forEach { l -> FilterChip(selected = lines == l, onClick = { vm.setCircuitLines(l) }, label = { Text(linesName(l)) }) } }
        if (active != null) ChoiceField(tr("Активная линия"), circuits.filter { !it.group }, active, { it.name.trim() }) { circuitId = it.id }
        if (lines != CircuitLines.NONE) Text(tr("Дуги показывают, какие точки на одной линии. На печати видны все линии. Путь кабеля смотрите в режиме «Кабель»."), style = MaterialTheme.typography.bodySmall)
    }
    val levelsMenu = @Composable {
        DropdownMenu(expanded = levelMenu, onDismissRequest = { levelMenu = false }) {
            project.plan.levels.forEach { l ->
                DropdownMenuItem(text = { Text(l.name) }, onClick = { levelMenu = false; levelId = l.id; selected = null })
            }
            HorizontalDivider()
            DropdownMenuItem(text = { Text(tr("Добавить этаж…")) }, onClick = { levelMenu = false; addingLevel = true })
            DropdownMenuItem(text = { Text(tr("Переименовать этаж…")) }, onClick = { levelMenu = false; renamingLevel = true })
            DropdownMenuItem(text = { Text(tr("Удалить этаж")) }, onClick = {
                levelMenu = false; vm.removeLevel(level.id); levelId = null; selected = null
            })
        }
    }

    /** The parameters of what is being done or selected: below the plan on a phone, beside it in a wide window. */
    val params = @Composable {
        when {
            mode == Mode.PLACE -> {
                if (circuits.isEmpty()) Text(tr("В схеме нет линий (automaat): добавьте их на вкладке «Блоки»."), style = MaterialTheme.typography.bodySmall)
                else {
                    ChoiceField(tr("Линия или группа (УЗО)"), circuits, circuit!!, { it.name }) { circuitId = it.id }
                    if (circuit.group && !fromSchema) Text(com.simpleelektrocad.core.model.Macros.describe(type), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    Actions {
                        FilterChip(selected = !fromSchema, onClick = { fromSchema = false }, label = { Text(tr("Новая точка")) })
                        FilterChip(selected = fromSchema, onClick = { fromSchema = true }, label = { Text(tr("Со схемы ({0})", unplaced.size)) })
                    }
                    if (fromSchema) {
                        if (existing == null) Text(tr("Все аппараты этой линии уже стоят на плане."), style = MaterialTheme.typography.bodySmall)
                        else ChoiceField(tr("Аппарат схемы"), unplaced, existing, { b ->
                            val left = b.count - Plans.placedCount(project, b.id)
                            listOf("${b.type.label} · ${b.type.nl}", b.room, b.label, if (b.count > 1) tr("осталось {0} из {1}", left, b.count) else "")
                                .filter { it.isNotBlank() }.joinToString(" · ")
                        }) { existingId = it.id }
                    } else VariantField(tr("Аппарат"), palette, variant,
                        { if (it.type == BlockType.VERDEELBORD) tr("Щит этой линии · verdeelbord") else variantName(it) }) { variant = it }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(free, { free = it })
                        Text(tr("Свободное расположение (не к стене)"), style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(tr("Каждое касание — новая точка; аппараты прилипают к ближайшей стене (светильники — нет). Двойную, тройную или брызгозащищённую розетку выберите в списке «Розетки»: это одна точка. Перетаскивайте аппараты пальцем."), style = MaterialTheme.typography.bodySmall)
                }
            }
            mode == Mode.CABLE -> {
                if (cable == null) Text(tr("В схеме нет линий (automaat): добавьте их на вкладке «Блоки»."), style = MaterialTheme.typography.bodySmall)
                else CablePanel(vm, project, level.id, layer, cable, cableCircuits, run, { cableId = it }, { run = it }) { cableSettings = true }
            }
            mode == Mode.UNDERLAY -> UnderlayPanel(vm, level, loading, ::openUnderlay, onScale = { mode = Mode.SCALE }, onTrace = { mode = Mode.TRACE })
            mode == Mode.SCALE -> {
                Text(if (first == null) tr("Коснитесь первой точки, например угла дома.") else tr("Коснитесь второй точки. Чем дальше она от первой, тем точнее."), style = MaterialTheme.typography.titleSmall)
                Text(tr("Возьмите две точки, расстояние между которыми вы знаете: по размеру на плане или по замеру. Чтобы попасть точнее, увеличьте лист."), style = MaterialTheme.typography.bodySmall)
                Actions { OutlinedButton(onClick = { mode = Mode.UNDERLAY }) { Text(tr("Отмена")) } }
            }
            mode == Mode.TRACE -> {
                Text(if (first == null) tr("Коснитесь угла комнаты.") else tr("Коснитесь противоположного угла."), style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(traceName, { traceName = it }, label = { Text(tr("Название комнаты")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(tr("Стены прилипают к соседним комнатам. Двери и окна добавьте потом в меню комнаты."), style = MaterialTheme.typography.bodySmall)
                Actions { OutlinedButton(onClick = { mode = Mode.SELECT }) { Text(tr("Готово")) } }
            }
            mode == Mode.OBJECT && preset.kind != ObjectKind.FURNITURE -> {
                ChoiceField(tr("Ввод и заземление"), ObjectPreset.supply, preset, { "${it.label} · ${it.nl}" }) { preset = it }
                Text(tr("Коснитесь плана, чтобы поставить счётчик, разъединитель заземления или заземлитель. Они рисуются символом AREI и попадают в легенду; сопротивление Ra берётся из свойств проекта."), style = MaterialTheme.typography.bodySmall)
            }
            mode == Mode.OBJECT -> {
                ChoiceField(tr("Объект"), ObjectPreset.furniture, preset, { tr("{0} · {1} ({2} × {3} м)", it.label, it.nl, fmtNum(it.w), fmtNum(it.h)) }) { preset = it }
                Text(tr("Коснитесь плана, чтобы поставить. Мебель рисуется пунктиром и не входит в схему; тяните её за середину, а выбранную — за края и углы. Ванна, душ и раковина — мокрая зона: объёмы видны на плане, а проверка AREI предупреждает о розетках и выключателях в них."), style = MaterialTheme.typography.bodySmall)
            }
            selItem != null -> {
                val b = project.findBlock(selItem.blockId)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    b?.let { VariantIcon(Variant.of(it), 32.dp); Spacer(Modifier.width(8.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(b?.let { if (it.type.label == it.type.nl) it.type.nl else "${it.type.label} · ${it.type.nl}" } ?: "?", style = MaterialTheme.typography.titleSmall)
                        b?.let { Text(listOf(it.room, if (it.count > 1) tr("в блоке ×{0}", it.count) else "", if (it.outlets > 1) tr("{0}× розетка = 1 точка", it.outlets) else "").filter { s -> s.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall) }
                    }
                    IconButton(onClick = { selected = null }) { Icon(Icons.Default.Close, tr("Закрыть")) }
                }
                val types = remember(project, b) { b?.let { com.simpleelektrocad.core.model.Switching.choices(project, it) }.orEmpty() }
                if (b != null && types.size > 1) ChoiceField(tr("Тип аппарата"), types, b.type, { it.label }, { it }) { vm.setItemType(level.id, selItem.id, it) }
                // the circuit of the point: pick another one to move it there
                val own = b?.let { project.rootOf(it.id)?.ancestorsOf(it.id)?.lastOrNull { a -> a.type == BlockType.AUTOMAAT } }
                val ownChoice = circuits.firstOrNull { it.id == own?.id }
                if (b != null && ownChoice != null && !Plans.isBoard(b)) {
                    ChoiceField(tr("Линия (выберите другую, чтобы перенести)"), circuits.filter { !it.group }, ownChoice, { it.name.trim() }) { ch ->
                        if (ch.id != ownChoice.id) vm.moveToCircuit(level.id, selItem.id, ch.id)
                    }
                }
                Actions {
                    if (b?.type == BlockType.STOPCONTACT) {
                        FilledTonalButton(onClick = { vm.setOutlets(level.id, selItem.id, b.outlets - 1) }, enabled = b.outlets > 1) { Text(tr("− розетка")) }
                        FilledTonalButton(onClick = { vm.setOutlets(level.id, selItem.id, b.outlets + 1) }, enabled = b.outlets < 4) { Text(tr("+ розетка")) }
                    }
                    FilterChip(selected = selItem.free, onClick = { vm.setFree(level.id, selItem.id, !selItem.free) }, label = { Text(tr("Свободно")) })
                    FilledTonalButton(onClick = { onShowBlock(selItem.blockId) }) { Text(tr("На схеме")) }
                    IconButton(onClick = { vm.removeItem(level.id, selItem.id); selected = null }) { Icon(Icons.Default.Delete, tr("Удалить")) }
                }
            }
            selObject != null -> TitledActions(
                (if (selObject.kind != ObjectKind.FURNITURE) selObject.name else tr("{0} · {1} × {2} м", selObject.name, fmtNum(selObject.w), fmtNum(selObject.h))) + if (selObject.wet != WetKind.NONE) tr(" · мокрая зона ({0})", selObject.wet.label) else "",
                onClose = { selected = null },
            ) {
                LockBox(selObject.locked) { vm.setObjectLocked(level.id, selObject.id, it) }
                if (selObject.kind == ObjectKind.FURNITURE) TextButton(onClick = { vm.rotateObject(level.id, selObject.id) }) { Text(tr("Повернуть")) }
                TextButton(onClick = { editingObject = true }) { Text(tr("Изменить")) }
                IconButton(onClick = { vm.removeObject(level.id, selObject.id); selected = null }) { Icon(Icons.Default.Delete, tr("Удалить")) }
            }
            selRoom != null -> TitledActions(
                if (selRoom.locked) tr("{0} · {1} × {2} м · закреплена", selRoom.name, fmtNum(selRoom.w), fmtNum(selRoom.h))
                    else tr("{0} · {1} × {2} м · тяните за край или угол", selRoom.name, fmtNum(selRoom.w), fmtNum(selRoom.h)),
                onClose = { selected = null },
            ) {
                LockBox(selRoom.locked) { vm.setLocked(level.id, selRoom.id, it) }
                TextButton(onClick = { addingRoom = true }) { Text(tr("Изменить")) }
            }
            wide -> {
                Text(tr("Поставить аппарат: выберите его слева и коснитесь плана."), style = MaterialTheme.typography.bodySmall)
                Text(tr("Изменить: коснитесь аппарата, комнаты или мебели. Их параметры появятся здесь."), style = MaterialTheme.typography.bodySmall)
                Text(tr("Передвинуть: тяните. Комнату сначала коснитесь, потом тяните за середину, край или угол. «Закрепить всё» держит комнаты и мебель на месте."), style = MaterialTheme.typography.bodySmall)
            }
            else -> Text(
                tr("«Комната» — добавить комнату; «Поставить» — аппараты; «Мебель» — свободные объекты; «Кабель» — путь кабеля и его длина; «Ввод и заземление» — счётчик и заземлитель. Всё двигается пальцем; комнату — сначала коснитесь, потом тяните. Чтобы комнаты и мебель не сдвигались случайно, нажмите «Закрепить всё» или отметьте «Закрепить» у выбранной."),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    if (wide) {
        /** 0: what can be put on the plan, 1: the circuits with their cable. */
        var list by rememberSaveable { mutableStateOf(0) }
        SideLayout(
            leftTitle = tr("Инструменты"),
            left = {
                PanelLabel(tr("Этаж"))
                Box {
                    PanelField(level.name, Icons.Default.Layers) { levelMenu = true }
                    levelsMenu()
                }
                ToolTiles(listOf(
                    Tool(tr("Выбор"), Icons.Default.TouchApp, mode == Mode.SELECT) { mode = Mode.SELECT },
                    Tool(tr("Кабель"), Icons.Default.Cable, mode == Mode.CABLE) { mode = Mode.CABLE; selected = null; run = null; list = 1 },
                    Tool(tr("Комната"), Icons.Default.Add, false) { selected = null; addingRoom = true },
                    Tool(tr("Закрепить всё"), if (allLocked) Icons.Default.Lock else Icons.Default.LockOpen, allLocked) { vm.setLocked(level.id, null, !allLocked) },
                    Tool(tr("Подложка"), Icons.Default.Image, mode == Mode.UNDERLAY || mode == Mode.SCALE) { mode = Mode.UNDERLAY; selected = null },
                    Tool(tr("Обвести комнату"), Icons.Default.HighlightAlt, mode == Mode.TRACE) { mode = if (mode == Mode.TRACE) Mode.SELECT else Mode.TRACE; selected = null },
                ))
                PanelTabs(listOf(tr("Компоненты"), tr("Линии")), list) { list = it }
                if (list == 0) {
                    val putting = preset.takeIf { mode == Mode.OBJECT }
                    fun put(p: ObjectPreset) { if (p == putting) mode = Mode.SELECT else { preset = p; mode = Mode.OBJECT; selected = null } }
                    Palette(
                        deviceSections(palette, variant.takeIf { mode == Mode.PLACE && !fromSchema }, { if (it.type == BlockType.VERDEELBORD) tr("Щит этой линии · verdeelbord").substringBefore(" ·") else tileName(it) }) {
                            // the same tile again puts it down
                            if (mode == Mode.PLACE && !fromSchema && it == variant) mode = Mode.SELECT
                            else { variant = it; fromSchema = false; mode = Mode.PLACE; selected = null }
                        } + objectSection("SUPPLY", tr("Ввод и заземление"), ObjectPreset.supply, putting, ::put) +
                            objectSection("FURNITURE", tr("Мебель"), ObjectPreset.furniture, putting, ::put),
                    )
                } else {
                    val rows = remember(project) { circuitRows(project) { k -> CableRoutes.measure(project, k.id)?.let { tr("{0} м", metres(it.farthestM)) } ?: "" } }
                    // while placing, a circuit is where the device goes; else its cable is shown
                    CircuitList(rows.filter { !it.board || Boards.all(project).size > 1 }, if (mode == Mode.PLACE) circuit?.id else if (mode == Mode.CABLE) cable?.id else active?.id) { r ->
                        if (r.board) return@CircuitList
                        if ((mode == Mode.PLACE || active != null && mode != Mode.CABLE) && circuits.any { it.id == r.id }) circuitId = r.id
                        else { if (cableCircuits.none { it.id == r.id }) layer = PlanLayer.ALL; cableId = r.id; mode = Mode.CABLE; selected = null; run = null }
                    }
                    Text(if (active != null && mode != Mode.CABLE) tr("Коснитесь линии, чтобы выделить её на плане.") else tr("Коснитесь линии, чтобы увидеть её кабель и длину."), style = MaterialTheme.typography.bodySmall)
                }
            },
            rightTitle = tr("Параметры"),
            right = {
                params()
                if (selected == null && mode != Mode.UNDERLAY && mode != Mode.SCALE && mode != Mode.TRACE) {
                    // nothing selected: what the sheet shows
                    HorizontalDivider()
                    PanelLabel(tr("Что на листе"))
                    Actions { PlanLayer.entries.forEach { l -> FilterChip(selected = layer == l, onClick = { showLayer(l) }, label = { Text(layerName(l)) }) } }
                    if (mode != Mode.CABLE) linesChips()
                }
            },
        ) {
            canvas()
            ZoomBar({ zoomBy(Offset(viewSize.width / 2f, viewSize.height / 2f), Offset.Zero, it) }) { fit() }
        }
    } else Box(Modifier.fillMaxSize().background(Tokens.Table)) {
        canvas()

        // toolbar: level, rooms, mode
        Surface(Modifier.align(Alignment.TopCenter).padding(8.dp), shape = MaterialTheme.shapes.large, tonalElevation = 3.dp, shadowElevation = 2.dp) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box {
                    AssistChip(onClick = { levelMenu = true }, label = { Text(level.name) }, leadingIcon = { Icon(Icons.Default.Layers, null) })
                    levelsMenu()
                }
                Box {
                    FilterChip(selected = layer != PlanLayer.ALL, onClick = { layerMenu = true }, label = { Text(tr("Лист: {0}", layerName(layer))) })
                    DropdownMenu(expanded = layerMenu, onDismissRequest = { layerMenu = false }) {
                        PlanLayer.entries.forEach { l ->
                            DropdownMenuItem(text = { Text(layerName(l)) }, onClick = { layerMenu = false; showLayer(l) })
                        }
                    }
                }
                Box {
                    FilterChip(selected = lines != CircuitLines.NONE, onClick = { linesMenu = true }, label = { Text(tr("Линии групп: {0}", linesName(lines))) })
                    DropdownMenu(expanded = linesMenu, onDismissRequest = { linesMenu = false }) {
                        CircuitLines.entries.forEach { l -> DropdownMenuItem(text = { Text(linesName(l)) }, onClick = { linesMenu = false; vm.setCircuitLines(l) }) }
                        if (lines == CircuitLines.ACTIVE) {
                            HorizontalDivider()
                            circuits.filter { !it.group }.forEach { c -> DropdownMenuItem(text = { Text((if (c.id == active?.id) "✓ " else "") + c.name.trim()) }, onClick = { linesMenu = false; circuitId = c.id }) }
                        }
                    }
                }
                FilterChip(selected = mode == Mode.UNDERLAY || mode == Mode.SCALE, onClick = { mode = Mode.UNDERLAY; selected = null }, label = { Text(tr("Подложка")) }, leadingIcon = { Icon(Icons.Default.Image, null) })
                FilterChip(selected = mode == Mode.TRACE, onClick = { mode = Mode.TRACE; selected = null }, label = { Text(tr("Обвести комнату")) }, leadingIcon = { Icon(Icons.Default.HighlightAlt, null) })
                FilterChip(selected = allLocked, onClick = { vm.setLocked(level.id, null, !allLocked) },
                    label = { Text(tr("Закрепить всё")) }, leadingIcon = { Icon(if (allLocked) Icons.Default.Lock else Icons.Default.LockOpen, null) })
                AssistChip(onClick = { addingRoom = true }, label = { Text(tr("Комната")) }, leadingIcon = { Icon(Icons.Default.Add, null) })
                FilterChip(selected = mode == Mode.SELECT, onClick = { mode = Mode.SELECT }, label = { Text(tr("Выбор")) })
                FilterChip(selected = mode == Mode.PLACE, onClick = { mode = Mode.PLACE; selected = null }, label = { Text(tr("Поставить")) })
                FilterChip(selected = mode == Mode.CABLE, onClick = { mode = Mode.CABLE; selected = null; run = null }, label = { Text(tr("Кабель")) })
                val supplyPreset = preset.kind != ObjectKind.FURNITURE
                FilterChip(selected = mode == Mode.OBJECT && !supplyPreset, onClick = { mode = Mode.OBJECT; selected = null; if (supplyPreset) preset = ObjectPreset.BED }, label = { Text(tr("Мебель")) })
                FilterChip(selected = mode == Mode.OBJECT && supplyPreset, onClick = { mode = Mode.OBJECT; selected = null; if (!supplyPreset) preset = ObjectPreset.METER }, label = { Text(tr("Ввод и заземление")) })
                IconButton(onClick = { fit() }) { Icon(Icons.Default.FitScreen, tr("Вписать")) }
            }
        }

        // bottom panel
        Card(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { params() }
        }
    }

    val p1 = first; val p2 = second
    if (mode == Mode.SCALE && p1 != null && p2 != null) DistanceDialog(
        now = kotlin.math.hypot(p2.first - p1.first, p2.second - p1.second),
        onSave = { m -> vm.setUnderlay(level.id) { it.calibrated(p1.first, p1.second, p2.first, p2.second, m) }; mode = Mode.UNDERLAY },
    ) { second = null; first = null }
    if (cableSettings) CableSettingsDialog(project.plan.cabling, vm::setCabling) { cableSettings = false }
    if (addingRoom) {
        val r = selRoom
        RoomDialog(
            room = r,
            onSave = { name, x, y, w, h, openings ->
                if (r == null) vm.addRoom(level.id, name, w, h, openings)
                else vm.updateRoom(level.id, r.copy(name = name.ifBlank { r.name }, x = x, y = y, w = w, h = h, openings = openings))
            },
            onDelete = r?.let { room -> { vm.removeRoom(level.id, room.id); selected = null } },
        ) { addingRoom = false }
    }
    if (editingObject && selObject != null) {
        val o = selObject
        var name by remember { mutableStateOf(o.name) }
        var w by remember { mutableStateOf(fmtNum(o.w)) }
        var h by remember { mutableStateOf(fmtNum(o.h)) }
        fun d(s: String) = s.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
        AlertDialog(
            onDismissRequest = { editingObject = false },
            title = { Text(tr("Объект")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text(tr("Название")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(w, { w = it }, label = { Text(tr("Ширина, м")) }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(h, { h = it }, label = { Text(tr("Глубина, м")) }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    var wet by remember { mutableStateOf(o.wet) }
                    ChoiceField(tr("Мокрая зона (AREI 7.01)"), WetKind.entries, wet, {
                        when (it) {
                            WetKind.NONE -> tr("нет")
                            WetKind.SINK -> tr("раковина — зона брызг 0,60 м")
                            else -> tr("{0} — объёмы V1, V2 (+0,60 м), V3 (+2,40 м)", it.label)
                        }
                    }) { wet = it; vm.updateObject(level.id, (Plans.level(vm.project.value, level.id)?.objects?.firstOrNull { x -> x.id == o.id } ?: o).copy(wet = it)) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        var round by remember { mutableStateOf(o.round) }
                        Checkbox(round, { round = it; vm.updateObject(level.id, (Plans.level(vm.project.value, level.id)?.objects?.firstOrNull { x -> x.id == o.id } ?: o).copy(round = it)) })
                        Text(tr("Круглый / овальный"))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cur = Plans.level(vm.project.value, level.id)?.objects?.firstOrNull { it.id == o.id } ?: o
                    vm.updateObject(level.id, cur.copy(name = name.trim().ifBlank { o.name }, w = d(w) ?: o.w, h = d(h) ?: o.h))
                    editingObject = false
                }) { Text(tr("Сохранить")) }
            },
            dismissButton = { TextButton(onClick = { editingObject = false }) { Text(tr("Отмена")) } },
        )
    }
    if (addingLevel || renamingLevel) {
        var name by remember { mutableStateOf(if (renamingLevel) level.name else "Verdieping ${project.plan.levels.size}") }
        AlertDialog(
            onDismissRequest = { addingLevel = false; renamingLevel = false },
            title = { Text(if (renamingLevel) tr("Название этажа") else tr("Новый этаж")) },
            text = { OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(onClick = {
                    if (renamingLevel) vm.renameLevel(level.id, name.trim()) else levelId = vm.addLevel(name.trim())
                    addingLevel = false; renamingLevel = false
                }) { Text(tr("Сохранить")) }
            },
            dismissButton = { TextButton(onClick = { addingLevel = false; renamingLevel = false }) { Text(tr("Отмена")) } },
        )
    }
}

internal fun metres(v: Double) = String.format(java.util.Locale.ROOT, if (v % 1.0 == 0.0) "%.0f" else "%.1f", v).replace('.', ',')

@Composable
private fun LockBox(locked: Boolean, onChange: (Boolean) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Checkbox(locked, onChange)
    Text(tr("Закрепить"), style = MaterialTheme.typography.bodyMedium)
}

/** Laying the cable of one circuit: its length on the plan against the one in the schema and the longest allowed one. */
@Composable
private fun CablePanel(
    vm: AppViewModel, project: Project, levelId: String, layer: PlanLayer, cable: CircuitChoice, circuits: List<CircuitChoice>, run: String?,
    onCircuit: (String) -> Unit, onRun: (String?) -> Unit, onSettings: () -> Unit,
) {
    val calcs by vm.calcs.collectAsStateWithLifecycle()
    val m = remember(project, cable.id) { CableRoutes.measure(project, cable.id) }
    val given = project.findBlock(cable.id)?.cableLengthM
    val ui = LocalPlatform.current
    val holes = remember(project, cable.id, levelId) { Plans.level(project, levelId)?.let { CableRoutes.holes(it, cable.id) } ?: 0 }
    val open = remember(project, levelId, layer) { CableRoutes.withoutCable(project, levelId, layer).size }
    val max = calcs.firstOrNull { it.circuitId == cable.id }?.maxLengthM
    ChoiceField(tr("Линия"), circuits, cable, { it.name }) { onCircuit(it.id) }
    val small = MaterialTheme.typography.bodySmall
    if (m == null) Text(tr("Кабеля ещё нет. «Проложить» предложит путь через двери и коридор. Или касайтесь точек сами, от щита."), style = small)
    else {
        Text(tr("До самой дальней точки {0} м · весь кабель {1} м · с запасом {2} м", metres(m.farthestM), metres(m.totalM), metres(m.orderM)), style = MaterialTheme.typography.titleSmall)
        val here = remember(project, levelId, cable.id, layer) { Plans.level(project, levelId)?.let { CableRoutes.metres(project, it, cable.id, layer) } }
        if (here != null) Text(if (layer == PlanLayer.ALL) tr("Из них вверх и вниз по стенам: {0} м", metres(m.wallM))
            else tr("На этом листе {0} м, из них вверх и вниз по стенам {1} м", metres(here.first), metres(here.second)), style = small)
        val short = CableRoutes.tooShort(given, m)
        Text(if (given == null) tr("В схеме длина не указана: расчёт берёт длину с плана.") else if (short) tr("В схеме {0} м — меньше, чем на плане.", metres(given)) else tr("В схеме {0} м.", metres(given)),
            style = small, color = if (short) Tokens.Error else Color.Unspecified)
        if (max != null) {
            val long = m.farthestM > max
            Text(if (long) tr("Слишком длинно: по ΔU и Ik допустимо до {0} м.", metres(kotlin.math.floor(max))) else tr("По ΔU и Ik допустимо до {0} м.", metres(kotlin.math.floor(max))),
                style = small, color = if (long) Tokens.Error else Tokens.Success)
        }
        if (holes > 0) Text(tr("Отверстий в стенах: {0} — там нет дверного проёма.", holes), style = small)
        if (m.missing > 0) Text(tr("Точек без кабеля: {0}", m.missing), style = small, color = Tokens.Error)
    }
    Actions {
        OutlinedButton(onClick = { vm.autoCable(levelId, cable.id, layer); onRun(null) }) { Text(tr("Проложить")) }
        if (open > 0) OutlinedButton(onClick = {
            val n = vm.autoCables(levelId, layer); onRun(null)
            ui.toast(tr("Проложено линий: {0}", n))
        }) { Text(tr("Проложить все")) }
        if (m != null && given != m.farthestM) Button(onClick = { vm.setLength(cable.id, m.farthestM) }) { Text(tr("Записать {0} м в схему", metres(m.farthestM))) }
        FilterChip(selected = run == null, onClick = { onRun(null) }, label = { Text(tr("Новая ветка")) })
        if (run != null) TextButton(onClick = {
            vm.shortenCable(levelId, run)
            if (Plans.level(vm.project.value, levelId)?.cables?.none { it.id == run } != false) onRun(null)
        }) { Text(tr("− отрезок")) }
        TextButton(onClick = onSettings) { Text(tr("Настройки кабеля")) }
        if (m != null) IconButton(onClick = { vm.removeCables(levelId, cable.id, layer); onRun(null) }) { Icon(Icons.Default.Delete, tr("Удалить кабель")) }
    }
    if (m != null) Text(tr("Тяните за линию или дугу, чтобы изменить путь. «Новая ветка»: коснитесь кабеля, затем точки."), style = small)
}

@Composable
private fun CableSettingsDialog(c: CableSettings, onSave: (CableSettings) -> Unit, onClose: () -> Unit) {
    var height by remember { mutableStateOf(fmtNum(c.routeHeightM)) }
    var storey by remember { mutableStateOf(fmtNum(c.storeyM)) }
    var reserve by remember { mutableStateOf("${c.reservePct}") }
    var viaDoors by remember { mutableStateOf(c.viaDoors) }
    fun d(s: String) = s.replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(tr("Настройки кабеля")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(height, { height = it }, label = { Text(tr("Высота прокладки, м (0 = в полу)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(storey, { storey = it }, label = { Text(tr("Высота этажа, м")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(reserve, { reserve = it.filter(Char::isDigit) }, label = { Text(tr("Запас кабеля, %")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth().clickable { viaDoors = !viaDoors }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(viaDoors, { viaDoors = it })
                    Text(tr("Вести кабель через двери и коридор"))
                }
                Text(tr("Без галочки «Проложить» ведёт кабель напрямую, сквозь стены."), style = MaterialTheme.typography.bodySmall)
                Text(tr("Подъёмы и спуски считаются сами: от этой высоты до розетки, выключателя, светильника или щита."), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(CableSettings(d(height) ?: c.routeHeightM, d(storey) ?: c.storeyM, reserve.toIntOrNull() ?: c.reservePct, viaDoors)); onClose() }) { Text(tr("Сохранить")) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Отмена")) } },
    )
}
