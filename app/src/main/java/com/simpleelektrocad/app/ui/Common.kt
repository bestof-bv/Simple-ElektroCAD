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
import com.simpleelektrocad.core.rules.Severity
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.i18n.label

/** Simple labelled dropdown. */
@Composable
fun <T> ChoiceField(label: String, options: List<T>, selected: T, text: (T) -> String, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Box {
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
                Text(text(selected), modifier = Modifier.weight(1f))
                Icon(Icons.Default.ArrowDropDown, null)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { o ->
                    DropdownMenuItem(text = { Text(text(o)) }, onClick = { open = false; onSelect(o) })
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
                onClick = { onDismiss(); onPick(t) },
            )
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
