package com.simpleelektrocad.app.ui

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simpleelektrocad.app.AppViewModel
import com.simpleelektrocad.app.ShapeRenderer
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Boards
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.model.Plans
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.feedsBoard
import com.simpleelektrocad.core.render.PlanLayout

/** A circuit that devices can be placed on, with its name for the picker. */
private data class CircuitChoice(val id: String, val name: String)

private fun circuitChoices(p: Project): List<CircuitChoice> = Boards.all(p).flatMap { (root, board) ->
    val names = Numbering.compute(root)
    val tags = Numbering.tags(root)
    val title = Boards.title(p, root, board)
    val several = Boards.all(p).size > 1
    Numbering.circuitsOf(board).filter { !it.feedsBoard() }.map { k ->
        val what = k.label.ifBlank { k.rooms().joinToString(", ").ifBlank { k.consumersSummary() } }
        CircuitChoice(k.id, listOfNotNull(if (several) title else null, names[k.id], tags[k.id], what.ifBlank { null }).joinToString(" · "))
    }
}

private fun Block.rooms(): List<String> = (listOf(room) + children.map { it.room }).filter { it.isNotBlank() }.distinct()
private fun Block.consumersSummary(): String = children.joinToString(", ") { it.type.nl.lowercase() }

private enum class Mode { SELECT, PLACE, MOVE }

/**
 * Floor plan (situatieschema): levels with rooms; devices are put on the plan for a chosen circuit
 * and appear in the eendraadschema at once (and disappear from it when removed here).
 */
@Composable
fun PlanScreen(vm: AppViewModel, onShowBlock: (String) -> Unit) {
    val ctx = LocalContext.current
    val project by vm.project.collectAsStateWithLifecycle()
    var levelId by rememberSaveable { mutableStateOf<String?>(null) }
    val level = Plans.level(project, levelId)
    var selected by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf(Mode.SELECT) }
    val circuits = remember(project) { circuitChoices(project) }
    var circuitId by rememberSaveable { mutableStateOf<String?>(null) }
    val circuit = circuits.firstOrNull { it.id == circuitId } ?: circuits.firstOrNull()
    var type by rememberSaveable { mutableStateOf(BlockType.STOPCONTACT) }
    var levelMenu by remember { mutableStateOf(false) }
    var addingRoom by remember { mutableStateOf(false) }
    var renamingLevel by remember { mutableStateOf(false) }
    var addingLevel by remember { mutableStateOf(false) }

    if (level == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("План помещений (situatieschema)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Нарисуйте комнаты этажа и расставьте розетки, светильники и выключатели. Каждый аппарат сразу " +
                            "попадает в выбранную линию однолинейной схемы, а план выводится отдельным листом в PDF и DXF.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = { levelId = vm.addLevel("Gelijkvloers") }) { Icon(Icons.Default.Add, null); Text(" Создать этаж") }
                }
            }
        }
        return
    }

    val (drawing, sheet) = remember(project, level.id, selected) { PlanLayout().sheet(project, level, selected) }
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

    fun onTap(px: Float, py: Float) {
        val (x, y) = sheet.toMetres(px, py)
        when (mode) {
            Mode.PLACE -> {
                val c = circuit ?: run { Toast.makeText(ctx, "Сначала добавьте линию (automaat) в схему", Toast.LENGTH_SHORT).show(); return }
                if (x < -0.5 || y < -0.5) return
                if (!vm.placeItem(level.id, c.id, type, x, y)) {
                    Toast.makeText(ctx, "Перекрёстный выключатель ставится после проходного в той же линии", Toast.LENGTH_LONG).show()
                }
            }
            Mode.MOVE -> {
                selItem?.let { vm.moveItem(level.id, it.id, x, y) }
                mode = Mode.SELECT
            }
            Mode.SELECT -> selected = drawing.hit(px, py)
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFFEDEFF2))) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { viewSize = it }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(0.08f, 8f)
                        offset = (offset - centroid) * (newScale / scale) + centroid + pan
                        scale = newScale
                    }
                }
                .pointerInput(drawing, mode, circuit, type) {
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
        }

        // toolbar: level, rooms, mode
        Surface(Modifier.align(Alignment.TopCenter).padding(8.dp), shape = MaterialTheme.shapes.large, tonalElevation = 3.dp, shadowElevation = 2.dp) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box {
                    AssistChip(onClick = { levelMenu = true }, label = { Text(level.name) }, leadingIcon = { Icon(Icons.Default.Layers, null) })
                    DropdownMenu(expanded = levelMenu, onDismissRequest = { levelMenu = false }) {
                        project.plan.levels.forEach { l ->
                            DropdownMenuItem(text = { Text(l.name) }, onClick = { levelMenu = false; levelId = l.id; selected = null })
                        }
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text("Добавить этаж…") }, onClick = { levelMenu = false; addingLevel = true })
                        DropdownMenuItem(text = { Text("Переименовать этаж…") }, onClick = { levelMenu = false; renamingLevel = true })
                        DropdownMenuItem(text = { Text("Удалить этаж") }, onClick = {
                            levelMenu = false; vm.removeLevel(level.id); levelId = null; selected = null
                        })
                    }
                }
                AssistChip(onClick = { addingRoom = true }, label = { Text("Комната") }, leadingIcon = { Icon(Icons.Default.Add, null) })
                FilterChip(selected = mode == Mode.SELECT, onClick = { mode = Mode.SELECT }, label = { Text("Выбор") })
                FilterChip(selected = mode == Mode.PLACE, onClick = { mode = Mode.PLACE; selected = null }, label = { Text("Поставить") })
                IconButton(onClick = { fit() }) { Icon(Icons.Default.FitScreen, "Вписать") }
            }
        }

        // bottom panel
        Card(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    mode == Mode.PLACE -> {
                        if (circuits.isEmpty()) Text("В схеме нет линий (automaat): добавьте их на вкладке «Блоки».", style = MaterialTheme.typography.bodySmall)
                        else {
                            ChoiceField("Линия", circuits, circuit!!, { it.name }) { circuitId = it.id }
                            ChoiceField("Аппарат", Plans.placeable + BlockType.VERDEELBORD, type,
                                { if (it == BlockType.VERDEELBORD) "Щит этой линии · verdeelbord" else "${it.ru} · ${it.nl}" }) { type = it }
                            Text("Коснитесь плана, чтобы поставить. Розетки и светильники одной комнаты объединяются в один блок схемы; свет вешается на последний выключатель комнаты.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    mode == Mode.MOVE -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Коснитесь нового места аппарата", Modifier.weight(1f))
                        TextButton(onClick = { mode = Mode.SELECT }) { Text("Отмена") }
                    }
                    selItem != null -> {
                        val b = project.findBlock(selItem.blockId)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(b?.let { "${it.type.ru} · ${it.type.nl}" } ?: "?", style = MaterialTheme.typography.titleSmall)
                                b?.let { Text(listOf(it.room, if (it.count > 1) "в блоке ×${it.count}" else "").filter { s -> s.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall) }
                            }
                            IconButton(onClick = { selected = null }) { Icon(Icons.Default.Close, "Закрыть") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            FilledTonalButton(onClick = { mode = Mode.MOVE }) { Text("Переместить") }
                            FilledTonalButton(onClick = { onShowBlock(selItem.blockId) }) { Text("На схеме") }
                            IconButton(onClick = { vm.removeItem(level.id, selItem.id); selected = null }) { Icon(Icons.Default.Delete, "Удалить") }
                        }
                    }
                    selRoom != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${selRoom.name} · ${fmtNum(selRoom.w)} × ${fmtNum(selRoom.h)} м", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = { addingRoom = true }) { Text("Изменить") }
                        IconButton(onClick = { selected = null }) { Icon(Icons.Default.Close, "Закрыть") }
                    }
                    else -> Text(
                        "«Комната» — добавить комнату; «Поставить» — расставить аппараты; в режиме «Выбор» коснитесь аппарата или комнаты.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }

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
    if (addingLevel || renamingLevel) {
        var name by remember { mutableStateOf(if (renamingLevel) level.name else "Verdieping ${project.plan.levels.size}") }
        AlertDialog(
            onDismissRequest = { addingLevel = false; renamingLevel = false },
            title = { Text(if (renamingLevel) "Название этажа" else "Новый этаж") },
            text = { OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(onClick = {
                    if (renamingLevel) vm.renameLevel(level.id, name.trim()) else levelId = vm.addLevel(name.trim())
                    addingLevel = false; renamingLevel = false
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { addingLevel = false; renamingLevel = false }) { Text("Отмена") } },
        )
    }
}
