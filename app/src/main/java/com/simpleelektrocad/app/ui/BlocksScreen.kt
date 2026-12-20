package com.simpleelektrocad.app.ui

import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas

import androidx.compose.ui.graphics.drawscope.drawIntoCanvas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import com.simpleelektrocad.app.LocalPlatform
import com.simpleelektrocad.core.model.Drop
import com.simpleelektrocad.core.model.Moves
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simpleelektrocad.app.AppViewModel
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.Boards
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FilledTonalButton
import com.simpleelektrocad.core.model.Category
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.rules.Severity
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.i18n.label

private data class TreeRow(val block: Block, val depth: Int)

private fun flatten(b: Block, depth: Int = 0): List<TreeRow> = listOf(TreeRow(b, depth)) + b.children.flatMap { flatten(it, depth + 1) }

private fun categoryColor(c: Category) = when (c) {
    Category.SUPPLY -> Color(0xFF455A64)
    Category.PROTECTION -> Color(0xFF6A1B9A)
    Category.CIRCUIT -> Color(0xFF1565C0)
    Category.CONTROL -> Color(0xFF00838F)
    Category.CONSUMER -> Color(0xFF2E7D32)
}

fun Block.summary(): String = buildList {
    ampere?.let { add("${it} A") }
    if (type.category != Category.CONSUMER && type.category != Category.CONTROL) add(polesText)
    modules?.let { add(tr("{0} мод.", it)) }
    sensitivityMa?.let { add("${it} mA") }
    rcdType?.let { add(tr("тип {0}", it)) }
    cableDescription()?.let { add(it) }
    if (count > 1) add("×${count}")
    if (room.isNotBlank()) add(room)
}.joinToString(" · ")

/** Tree editor: the "simple blocks" view of the schema. */
@Composable
fun BlocksScreen(vm: AppViewModel) {
    val project by vm.project.collectAsStateWithLifecycle()
    val findings by vm.findings.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val trees = remember(project) { project.roots.map { r -> r to flatten(r) } }
    val names = remember(project) { project.roots.fold(emptyMap<String, String>()) { m, r -> m + Numbering.compute(r) } }
    val worst = remember(findings) {
        findings.filter { it.blockId != null && it.severity != Severity.INFO }
            .groupBy { it.blockId!! }.mapValues { (_, f) -> f.minOf { it.severity } }
    }
    var editing by remember { mutableStateOf<Block?>(null) }
    var addingBoard by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Block?>(null) }
    var movingTo by remember { mutableStateOf<Block?>(null) }
    val ui = LocalPlatform.current

    // drag and drop: the block held by its handle, where the pointer is in the list, what it would land on
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var dragId by remember { mutableStateOf<String?>(null) }
    var pointerY by remember { mutableFloatStateOf(0f) }
    var drop by remember { mutableStateOf<Pair<String, Drop>?>(null) }
    fun hover() {
        val id = dragId ?: return
        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { (it.key as? String)?.let { k -> project.findBlock(k) } != null && pointerY >= it.offset && pointerY < it.offset + it.size }
        val target = info?.key as? String
        drop = if (info == null || target == null || target == id) null else {
            val rel = (pointerY - info.offset) / info.size
            val order = when {
                rel < 0.3f -> listOf(Drop.BEFORE, Drop.INTO)
                rel > 0.7f -> listOf(Drop.AFTER, Drop.INTO)
                else -> listOf(Drop.INTO, Drop.AFTER, Drop.BEFORE)
            }
            order.firstOrNull { Moves.parentFor(project, id, target, it) != null }?.let { target to it }
        }
    }
    fun dragHandle(id: String) = Modifier.pointerInput(id) {
        detectDragGestures(
            onDragStart = {
                val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }
                pointerY = (info?.offset ?: 0) + (info?.size ?: 0) / 2f
                dragId = id; drop = null
            },
            onDrag = { ch, d ->
                ch.consume()
                pointerY += d.y
                // scroll when the block is held near the top or bottom
                val end = listState.layoutInfo.viewportEndOffset
                if (pointerY < 60f) scope.launch { listState.scrollBy(-24f) } else if (pointerY > end - 60f) scope.launch { listState.scrollBy(24f) }
                hover()
            },
            onDragEnd = {
                val d = drop; val id0 = dragId
                dragId = null; drop = null
                if (id0 != null && d != null && !vm.moveBlock(id0, d.first, d.second)) ui.toast(tr("Сюда этот блок поставить нельзя"))
            },
            onDragCancel = { dragId = null; drop = null },
        )
    }

    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Щитов в проекте: {0}", Boards.all(project).size), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = { addingBoard = true }) { Icon(Icons.Default.Add, null); Text(tr(" Щит")) }
            }
            HorizontalDivider()
        }
        for ((root, rows) in trees) {
        item(key = "hdr-" + root.id) {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(project.titleOf(root), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = { renaming = root }) { Icon(Icons.Default.Edit, tr("Переименовать")) }
            }
        }
        items(rows, key = { it.block.id }) { r ->
            val dragging = dragId == r.block.id
            val target = drop?.takeIf { it.first == r.block.id }?.second
            val line = MaterialTheme.colorScheme.primary
            Box(
                Modifier
                    .zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer {
                        if (dragging) {
                            val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == r.block.id }
                            translationY = if (info != null) pointerY - info.offset - info.size / 2f else 0f
                            alpha = 0.85f; shadowElevation = 12f
                        }
                    }
                    .then(if (target == Drop.INTO) Modifier.border(2.dp, line) else Modifier)
                    .drawBehind {
                        if (target == Drop.BEFORE) drawLine(line, Offset(0f, 0f), Offset(size.width, 0f), 6f)
                        if (target == Drop.AFTER) drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), 6f)
                    }
                    .background(if (dragging) MaterialTheme.colorScheme.surface else Color.Transparent),
            ) {
            BlockRow(
                row = r,
                number = names[r.block.id],
                isSelected = r.block.id == selected,
                severity = worst[r.block.id],
                isRoot = r.block.id == project.root.id,
                onClick = { vm.select(r.block.id); editing = r.block },
                onAdd = { t -> vm.addChild(r.block.id, t) },
                onUp = { vm.shift(r.block.id, -1) },
                onDown = { vm.shift(r.block.id, +1) },
                onDuplicate = { vm.duplicate(r.block.id) },
                onDelete = { vm.delete(r.block.id) },
                onMoveTo = { movingTo = r.block },
                handle = if (r.block.id in project.roots.map { it.id }) null else dragHandle(r.block.id),
            )
            }
            HorizontalDivider()
        }
        }
    }
    if (addingBoard) AddBoardDialog(project, onSub = vm::addSubBoard, onSupply = vm::addSupply) { addingBoard = false }
    renaming?.let { r ->
        RenameDialog(project.titleOf(r), onSave = { vm.renameBoard(r.id, it) }) { renaming = null }
    }
    editing?.let { b -> BlockEditDialog(b, onSave = vm::updateBlock) { editing = null } }
    movingTo?.let { b ->
        val targets = remember(project, b.id) { Moves.targets(project, b.id) }
        AlertDialog(
            onDismissRequest = { movingTo = null },
            title = { Text(tr("Перенести «{0}» в…", b.displayName())) },
            text = {
                LazyColumn {
                    if (targets.isEmpty()) item { Text(tr("Нет подходящих мест: тип блока сюда не подходит.")) }
                    items(targets, key = { it.id }) { t ->
                        val root = project.rootOf(t.id)
                        val board = if (project.roots.size > 1 && root != null) project.titleOf(root) + " · " else ""
                        Text(
                            board + listOfNotNull(names[t.id], t.displayName(), t.summary().ifBlank { null }).joinToString(" · "),
                            Modifier.fillMaxWidth().clickable { vm.moveBlock(b.id, t.id, Drop.INTO); movingTo = null }.padding(vertical = 10.dp),
                        )
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = { TextButton(onClick = { movingTo = null }) { Text(tr("Отмена")) } },
        )
    }
}

@Composable
private fun BlockRow(
    row: TreeRow,
    number: String?,
    isSelected: Boolean,
    severity: Severity?,
    isRoot: Boolean,
    onClick: () -> Unit,
    onAdd: (com.simpleelektrocad.core.model.BlockType) -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onMoveTo: () -> Unit,
    handle: Modifier?,
) {
    val b = row.block
    var adding by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = (2 + row.depth * 18).dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // drag handle: hold and move the block up, down, into another breaker or group
        if (handle != null) Icon(Icons.Default.DragIndicator, tr("Перетащить"), handle.size(28.dp).padding(2.dp), tint = MaterialTheme.colorScheme.outline)
        else Spacer(Modifier.width(28.dp))
        Box(
            Modifier.size(34.dp).background(categoryColor(b.type.category), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(number ?: b.type.short, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
        }
        if (com.simpleelektrocad.core.render.ApplianceSymbols.has(b.type)) {
            Spacer(Modifier.width(6.dp))
            ApplianceIcon(b.type)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                b.displayName(),
                fontWeight = FontWeight.SemiBold,
                color = severity?.let { severityColor(it) } ?: Color.Unspecified,
            )
            Text(b.summary().ifBlank { b.type.label }, style = MaterialTheme.typography.bodySmall)
        }
        Box {
            IconButton(onClick = { adding = true }) { Icon(Icons.Default.Add, tr("Добавить")) }
            AddBlockMenu(b.type, adding, { adding = false }, onAdd)
        }
        if (!isRoot) Box {
            IconButton(onClick = { more = true }) { Icon(Icons.Default.MoreVert, tr("Ещё")) }
            DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                DropdownMenuItem(text = { Text(tr("Выше")) }, leadingIcon = { Icon(Icons.Default.KeyboardArrowUp, null) }, onClick = { more = false; onUp() })
                DropdownMenuItem(text = { Text(tr("Ниже")) }, leadingIcon = { Icon(Icons.Default.KeyboardArrowDown, null) }, onClick = { more = false; onDown() })
                DropdownMenuItem(text = { Text(tr("Перенести в…")) }, leadingIcon = { Icon(Icons.Default.SubdirectoryArrowRight, null) }, onClick = { more = false; onMoveTo() })
                DropdownMenuItem(text = { Text(tr("Дублировать")) }, leadingIcon = { Icon(Icons.Default.ContentCopy, null) }, onClick = { more = false; onDuplicate() })
                DropdownMenuItem(text = { Text(tr("Удалить")) }, leadingIcon = { Icon(Icons.Default.Delete, null) }, onClick = { more = false; onDelete() })
            }
        }
    }
}


/** The pictogram of a known appliance, as on the schema and the plan. */
@Composable
fun ApplianceIcon(type: com.simpleelektrocad.core.model.BlockType, size: androidx.compose.ui.unit.Dp = 28.dp) {
    val drawing = remember(type) {
        val shapes = mutableListOf<com.simpleelektrocad.core.render.Shape>()
        com.simpleelektrocad.core.render.ApplianceSymbols.draw(type, 12f, 12f, 22f, shapes)
        com.simpleelektrocad.core.render.Drawing(24f, 24f, shapes, emptyList())
    }
    androidx.compose.foundation.Canvas(Modifier.size(size).background(Color.White, RoundedCornerShape(4.dp))) {
        val k = this.size.width / 24f
        withTransform({ scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) }) {
            drawIntoCanvas { com.simpleelektrocad.app.ShapeRenderer.draw(it.nativeCanvas, drawing) }
        }
    }
}
