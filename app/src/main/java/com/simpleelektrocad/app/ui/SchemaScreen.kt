package com.simpleelektrocad.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simpleelektrocad.app.AppViewModel
import com.simpleelektrocad.app.ShapeRenderer
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.model.find
import com.simpleelektrocad.core.render.SchemaLayout
import com.simpleelektrocad.core.rules.Severity

@Composable
fun SchemaScreen(vm: AppViewModel) {
    val project by vm.project.collectAsStateWithLifecycle()
    val findings by vm.findings.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()

    val errorIds = remember(findings) { findings.filter { it.severity == Severity.ERROR }.mapNotNull { it.blockId }.toSet() }
    val drawing = remember(project, errorIds, selected) {
        SchemaLayout().layout(project.root, project.name, errorIds, selected)
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var fitted by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }

    fun fit() {
        if (viewSize.width == 0) return
        scale = minOf(viewSize.width / drawing.width, viewSize.height / drawing.height).coerceIn(0.2f, 3f)
        offset = Offset.Zero
    }
    LaunchedEffect(viewSize) { if (!fitted && viewSize.width > 0) { fit(); fitted = true } }

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { viewSize = it }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(0.15f, 6f)
                        // zoom around the gesture centroid
                        offset = (offset - centroid) * (newScale / scale) + centroid + pan
                        scale = newScale
                    }
                }
                .pointerInput(drawing) {
                    detectTapGestures { p ->
                        val x = (p.x - offset.x) / scale
                        val y = (p.y - offset.y) / scale
                        vm.select(drawing.hit(x, y))
                    }
                },
        ) {
            withTransform({
                translate(offset.x, offset.y)
                scale(scale, scale, pivot = Offset.Zero)
            }) {
                drawIntoCanvas { ShapeRenderer.draw(it.nativeCanvas, drawing) }
            }
        }

        SmallFloatingActionButton(onClick = { fit() }, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)) {
            Icon(Icons.Default.FitScreen, "Вписать")
        }

        val block = selected?.let { project.root.find(it) }
        if (block != null) {
            val names = remember(project) { Numbering.compute(project.root) }
            Card(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        listOfNotNull(names[block.id], block.displayName()).joinToString("  "),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(block.type.ru, style = MaterialTheme.typography.bodySmall)
                    findings.filter { it.blockId == block.id && it.severity != Severity.INFO }.forEach {
                        Text("• ${it.message}", color = severityColor(it.severity), style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalButton(onClick = { editing = true }) { Icon(Icons.Default.Edit, null); Text(" Изменить") }
                        Box {
                            FilledTonalButton(onClick = { adding = true }) { Icon(Icons.Default.Add, null); Text(" Добавить") }
                            AddBlockMenu(block.type, adding, { adding = false }) { vm.addChild(block.id, it) }
                        }
                        if (block.id != project.root.id) IconButton(onClick = { vm.delete(block.id) }) { Icon(Icons.Default.Delete, "Удалить") }
                    }
                }
            }
            if (editing) BlockEditDialog(block, onSave = vm::updateBlock) { editing = false }
        }
    }
}
