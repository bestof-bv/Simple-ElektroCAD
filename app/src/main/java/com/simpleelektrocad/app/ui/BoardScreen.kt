package com.simpleelektrocad.app.ui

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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simpleelektrocad.app.AppViewModel
import com.simpleelektrocad.app.ShapeRenderer
import com.simpleelektrocad.core.model.BoardViews
import com.simpleelektrocad.core.model.Boards
import com.simpleelektrocad.core.model.Enclosures
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.render.BoardViewLayout

/**
 * Front view of the boards (bordaanzicht): drawn automatically from the schema, the arrangement can be changed —
 * devices moved along and between rails, empty modules added, rail width and number of rails chosen.
 */
@Composable
fun BoardScreen(vm: AppViewModel, onShowBlock: (String) -> Unit) {
    val project by vm.project.collectAsStateWithLifecycle()
    val boards = remember(project) { Boards.all(project) }
    var boardId by rememberSaveable { mutableStateOf<String?>(null) }
    val pair = boards.firstOrNull { it.second.id == boardId } ?: boards.firstOrNull() ?: return
    val (root, board) = pair
    val title = Boards.title(project, root, board)
    var boardMenu by remember { mutableStateOf(false) }
    var enclosureMenu by remember { mutableStateOf(false) }
    var customSize by remember { mutableStateOf(false) }
    // a block id for a device (follows it when it moves), a slot id for an empty module or the free end of a rail
    var selected by remember { mutableStateOf<String?>(null) }

    val (drawing, result) = remember(project, board.id, selected) { BoardViewLayout.sheet(project, root, board, title, selected) }
    val a = result.arrangement
    /** Position of the selection on the rails. */
    val pos: Pair<Int, Int>? = BoardViewLayout.parseSlot(selected) ?: selected?.let { id ->
        a.rows.withIndex().firstNotNullOfOrNull { (r, row) -> row.indexOfFirst { it.block?.id == id }.takeIf { it >= 0 }?.let { r to it } }
    }
    val slot = pos?.let { (r, i) -> a.rows.getOrNull(r)?.getOrNull(i) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    fun fit() {
        if (viewSize.width == 0) return
        scale = minOf(viewSize.width / drawing.width, viewSize.height / drawing.height).coerceIn(0.1f, 3f)
        offset = Offset((viewSize.width - drawing.width * scale) / 2, (viewSize.height - drawing.height * scale) / 2)
    }
    LaunchedEffect(viewSize, board.id) { fit() }

    fun tap(px: Float, py: Float) {
        val hit = drawing.hit(px, py)
        val p = BoardViewLayout.parseSlot(hit)
        selected = p?.let { (r, i) -> a.rows.getOrNull(r)?.getOrNull(i)?.block?.id } ?: hit
    }

    fun move(dx: Int, dy: Int) {
        val (r, i) = pos ?: return
        vm.editBoardView { BoardViews.move(it, board, r, i, dx, dy) }
        // an empty module has no id: its selection follows the position
        if (slot?.isSpare == true) selected = if (dy != 0) BoardViewLayout.slotId(r + dy, i) else BoardViewLayout.slotId(r, i + dx)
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
                .pointerInput(drawing) { detectTapGestures { p -> tap((p.x - offset.x) / scale, (p.y - offset.y) / scale) } },
        ) {
            withTransform({
                translate(offset.x, offset.y)
                scale(scale, scale, pivot = Offset.Zero)
            }) {
                drawRect(Color.White, size = androidx.compose.ui.geometry.Size(drawing.width, drawing.height))
                drawIntoCanvas { ShapeRenderer.draw(it.nativeCanvas, drawing) }
            }
        }

        // toolbar: board, rail width, rails, automatic arrangement
        Surface(Modifier.align(Alignment.TopCenter).padding(8.dp), shape = MaterialTheme.shapes.large, tonalElevation = 3.dp, shadowElevation = 2.dp) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box {
                    AssistChip(onClick = { boardMenu = true }, label = { Text(title) }, leadingIcon = { Icon(Icons.Default.ViewModule, null) })
                    DropdownMenu(expanded = boardMenu, onDismissRequest = { boardMenu = false }) {
                        boards.forEach { (r, b) ->
                            DropdownMenuItem(text = { Text(Boards.title(project, r, b)) }, onClick = { boardMenu = false; boardId = b.id; selected = null })
                        }
                    }
                }
                Box {
                    val kast = when {
                        a.custom -> "Свой: ${a.rowCount?.let { "$it×" } ?: ""}${a.rowWidth}"
                        a.enclosure != null -> "${a.enclosure!!.series} ${a.enclosure!!.rows}×${a.enclosure!!.modules}" + if (a.suggested) " ?" else ""
                        else -> "Шкаф"
                    }
                    AssistChip(onClick = { enclosureMenu = true }, label = { Text(kast) })
                    DropdownMenu(expanded = enclosureMenu, onDismissRequest = { enclosureMenu = false }) {
                        DropdownMenuItem(text = { Text("Подобрать автоматически") }, onClick = {
                            enclosureMenu = false; vm.editBoardView { BoardViews.setEnclosure(it, board, null) }; selected = null
                        })
                        DropdownMenuItem(text = { Text("Свой размер…") }, onClick = { enclosureMenu = false; customSize = true })
                        Enclosures.all.groupBy { it.series }.forEach { (series, list) ->
                            HorizontalDivider()
                            Text("Hager $series · ${list.first().modules} мод. в ряду", style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                            list.forEach { e ->
                                val fits = e.capacity >= a.used
                                DropdownMenuItem(
                                    text = { Text("${e.rows} × ${e.modules} = ${e.capacity} мод." + (if (e.code.isNotBlank()) "  ${e.code}" else "") + if (!fits) "  (мало)" else "") },
                                    onClick = { enclosureMenu = false; vm.editBoardView { BoardViews.setEnclosure(it, board, e.id) }; selected = null },
                                )
                            }
                        }
                    }
                }
                FilterChip(selected = a.busbar, onClick = { vm.editBoardView { BoardViews.setBusbar(it, board, !a.busbar) } }, label = { Text("Шина") })
                TextButton(onClick = { vm.editBoardView { BoardViews.addRow(it, board) } }) { Text("+ ряд") }
                TextButton(onClick = { vm.editBoardView { BoardViews.removeRow(it, board) } }) { Text("− ряд") }
                FilterChip(selected = !a.manual, onClick = { vm.editBoardView { BoardViews.reset(it, board.id) }; selected = null }, label = { Text("Авто") })
                IconButton(onClick = { fit() }) { Icon(Icons.Default.FitScreen, "Вписать") }
            }
        }

        Card(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    pos != null && (slot != null) -> {
                        val b = slot.block
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                if (b != null) {
                                    val tag = Numbering.tags(root)[b.id] ?: ""
                                    val name = Numbering.compute(root)[b.id]
                                    Text(listOfNotNull(tag.ifBlank { null }, name, b.type.ru).joinToString(" · "), style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Ряд ${pos.first + 1}, место ${pos.second + 1} · " +
                                            if (com.simpleelektrocad.core.calc.BoardSize.sizeUnknown(b)) "ширина не задана — укажите кнопками «− / + мод.»" else "${slot.modules} мод.",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                } else Text("Резервный модуль · ряд ${pos.first + 1}", style = MaterialTheme.typography.titleSmall)
                            }
                            IconButton(onClick = { selected = null }) { Icon(Icons.Default.Close, "Закрыть") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            FilledTonalIconButton(onClick = { move(-1, 0) }) { Icon(Icons.Default.ChevronLeft, "Влево") }
                            FilledTonalIconButton(onClick = { move(1, 0) }) { Icon(Icons.Default.ChevronRight, "Вправо") }
                            FilledTonalIconButton(onClick = { move(0, -1) }) { Icon(Icons.Default.ArrowUpward, "На ряд выше") }
                            FilledTonalIconButton(onClick = { move(0, 1) }) { Icon(Icons.Default.ArrowDownward, "На ряд ниже") }
                            if (b != null) {
                                // width of the device on the rail
                                TextButton(onClick = { vm.setModules(b.id, (slot.modules - 1).coerceAtLeast(1)) }) { Text("− мод.") }
                                TextButton(onClick = { vm.setModules(b.id, slot.modules + 1) }) { Text("+ мод.") }
                                FilledTonalButton(onClick = { vm.editBoardView { BoardViews.insertSpare(it, board, pos.first, pos.second) } }) { Text("Резерв перед") }
                                FilledTonalButton(onClick = { onShowBlock(b.id) }) { Text("На схеме") }
                            } else {
                                FilledTonalButton(onClick = {
                                    vm.editBoardView { BoardViews.removeSpare(it, board, pos.first, pos.second) }; selected = null
                                }) { Text("Убрать резерв") }
                            }
                        }
                    }
                    pos != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Свободное место · ряд ${pos.first + 1}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        FilledTonalButton(onClick = { vm.editBoardView { BoardViews.insertSpare(it, board, pos.first, pos.second) } }) { Text("Добавить резерв") }
                        IconButton(onClick = { selected = null }) { Icon(Icons.Default.Close, "Закрыть") }
                    }
                    else -> Text(
                        (if (a.overflowRows > 0) "⚠ Не помещается в выбранный шкаф: нужно ещё ${a.overflowRows} ряд(а). " else "") +
                        (if (a.unknownSize.isNotEmpty()) "⚠ У ${a.unknownSize.size} компонент(ов) не задана ширина. " else "") +
                        "Щит нарисован по схеме автоматически: ${a.rows.size} ряд(а) по ${a.rowWidth} модулей, занято ${a.used} из ${a.capacity}. " +
                            "Коснитесь аппарата, чтобы передвинуть его, изменить ширину или вставить резерв; шкаф Hager или свой размер, шина и число рядов — сверху, «Авто» возвращает автоматическую раскладку. " +
                            "Новые линии из схемы добавляются сами.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }

    if (customSize) CustomSizeDialog(a.rowWidth, a.rowCount ?: a.rows.size, onDismiss = { customSize = false }) { w, r ->
        customSize = false
        vm.editBoardView { BoardViews.setCustom(it, board, w, r) }
        selected = null
    }
}

/** Free enclosure size: modules per rail and number of rails. */
@Composable
private fun CustomSizeDialog(width0: Int, rows0: Int, onDismiss: () -> Unit, onSave: (Int, Int) -> Unit) {
    var width by remember { mutableStateOf(width0.toString()) }
    var rows by remember { mutableStateOf(rows0.toString()) }
    val w = width.toIntOrNull()?.takeIf { it in 4..36 }
    val r = rows.toIntOrNull()?.takeIf { it in 1..12 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Свой размер шкафа") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(width, { width = it.filter(Char::isDigit) }, label = { Text("Модулей в ряду (4–36)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = w == null)
                OutlinedTextField(rows, { rows = it.filter(Char::isDigit) }, label = { Text("Рядов (1–12)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = r == null)
                Text("Hager: Volta — 12, Gamma — 13, Vega — 18, Vega D — 24 модуля в ряду.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { if (w != null && r != null) onSave(w, r) }, enabled = w != null && r != null) { Text("Готово") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}
