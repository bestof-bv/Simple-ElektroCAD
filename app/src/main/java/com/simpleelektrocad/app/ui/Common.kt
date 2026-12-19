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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.rules.Severity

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
        if (allowed.isEmpty()) DropdownMenuItem(text = { Text("Сюда нельзя добавлять блоки") }, onClick = onDismiss)
        allowed.forEach { t ->
            DropdownMenuItem(
                text = { Text("${t.ru}  ·  ${t.nl}") },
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
    Severity.ERROR -> "Ошибка"
    Severity.WARNING -> "Предупреждение"
    Severity.INFO -> "Инфо"
}
