package com.simpleelektrocad.app.ui

import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas

import androidx.compose.ui.graphics.drawscope.drawIntoCanvas

import androidx.compose.foundation.background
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
    modules?.let { add("$it мод.") }
    sensitivityMa?.let { add("$it mA") }
    rcdType?.let { add("тип $it") }
    cableDescription()?.let { add(it) }
    if (count > 1) add("×$count")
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

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Щитов в проекте: ${Boards.all(project).size}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = { addingBoard = true }) { Icon(Icons.Default.Add, null); Text(" Щит") }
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
                IconButton(onClick = { renaming = root }) { Icon(Icons.Default.Edit, "Переименовать") }
            }
        }
        items(rows, key = { it.block.id }) { r ->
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
            )
            HorizontalDivider()
        }
        }
    }
    if (addingBoard) AddBoardDialog(project, onSub = vm::addSubBoard, onSupply = vm::addSupply) { addingBoard = false }
    renaming?.let { r ->
        RenameDialog(project.titleOf(r), onSave = { vm.renameBoard(r.id, it) }) { renaming = null }
    }
    editing?.let { b -> BlockEditDialog(b, onSave = vm::updateBlock) { editing = null } }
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
) {
    val b = row.block
    var adding by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = (8 + row.depth * 18).dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
            Text(b.summary().ifBlank { b.type.ru }, style = MaterialTheme.typography.bodySmall)
        }
        Box {
            IconButton(onClick = { adding = true }) { Icon(Icons.Default.Add, "Добавить") }
            AddBlockMenu(b.type, adding, { adding = false }, onAdd)
        }
        if (!isRoot) Box {
            IconButton(onClick = { more = true }) { Icon(Icons.Default.MoreVert, "Ещё") }
            DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                DropdownMenuItem(text = { Text("Выше") }, leadingIcon = { Icon(Icons.Default.KeyboardArrowUp, null) }, onClick = { more = false; onUp() })
                DropdownMenuItem(text = { Text("Ниже") }, leadingIcon = { Icon(Icons.Default.KeyboardArrowDown, null) }, onClick = { more = false; onDown() })
                DropdownMenuItem(text = { Text("Дублировать") }, leadingIcon = { Icon(Icons.Default.ContentCopy, null) }, onClick = { more = false; onDuplicate() })
                DropdownMenuItem(text = { Text("Удалить") }, leadingIcon = { Icon(Icons.Default.Delete, null) }, onClick = { more = false; onDelete() })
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
