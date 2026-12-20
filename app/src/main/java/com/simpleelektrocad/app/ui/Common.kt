package com.simpleelektrocad.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.render.TypeIcons
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.simpleelektrocad.core.rules.Severity
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.i18n.label

/** Simple labelled dropdown. */
@Composable
fun <T> ChoiceField(label: String, options: List<T>, selected: T, text: (T) -> String, icon: ((T) -> BlockType?)? = null, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Box {
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
                icon?.invoke(selected)?.let { BlockIcon(it, 24.dp); Spacer(Modifier.width(8.dp)) }
                Text(text(selected), modifier = Modifier.weight(1f))
                Icon(Icons.Default.ArrowDropDown, null)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { o ->
                    val t = icon?.invoke(o)
                    DropdownMenuItem(text = { Text(text(o)) }, leadingIcon = t?.let { { BlockIcon(it, 24.dp) } }, onClick = { open = false; onSelect(o) })
                }
            }
        }
    }
}

/** Menu listing the block types that may be added below [parent]. */
@Composable
fun AddBlockMenu(parent: BlockType, expanded: Boolean, onDismiss: () -> Unit, onPick: (BlockType) -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        val allowed = BlockType.allowedChildren(parent)
        if (allowed.isEmpty()) DropdownMenuItem(text = { Text(tr("Сюда нельзя добавлять блоки")) }, onClick = onDismiss)
        allowed.forEach { t ->
            DropdownMenuItem(
                text = { Text(if (t.label == t.nl) t.nl else "${t.label}  ·  ${t.nl}") },
                leadingIcon = { BlockIcon(t, 24.dp) },
                onClick = { onDismiss(); onPick(t) },
            )
        }
    }
}

/** The icon of a block type (plan symbol, appliance pictogram or board symbol) on a white tile. */
@Composable
fun BlockIcon(type: BlockType, size: Dp = 28.dp) {
    val drawing = TypeIcons.drawing(type)
    Canvas(Modifier.size(size).background(Color.White, RoundedCornerShape(4.dp))) {
        val k = this.size.width / TypeIcons.SIZE
        withTransform({ scale(k, k, pivot = Offset.Zero) }) {
            drawIntoCanvas { com.simpleelektrocad.app.ShapeRenderer.draw(it.nativeCanvas, drawing) }
        }
    }
}

fun severityColor(s: Severity) = when (s) {
    Severity.ERROR -> Color(0xFFC62828)
    Severity.WARNING -> Color(0xFFEF6C00)
    Severity.INFO -> Color(0xFF1565C0)
}

fun severityText(s: Severity) = when (s) {
    Severity.ERROR -> tr("Ошибка")
    Severity.WARNING -> tr("Предупреждение")
    Severity.INFO -> tr("Инфо")
}

/** Pinch or drag (touch, mouse) and the mouse wheel: [onChange] gets centroid, pan and zoom factor. */
fun Modifier.zoomAndPan(onChange: (centroid: Offset, pan: Offset, zoom: Float) -> Unit) =
    pointerInput(Unit) { detectTransformGestures { c, pan, zoom, _ -> onChange(c, pan, zoom) } }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val e = awaitPointerEvent()
                    val ch = e.changes.firstOrNull() ?: continue
                    if (e.type == PointerEventType.Scroll && ch.scrollDelta.y != 0f) {
                        onChange(ch.position, Offset.Zero, if (ch.scrollDelta.y > 0) 0.9f else 1.1f)
                        ch.consume()
                    }
                }
            }
        }
