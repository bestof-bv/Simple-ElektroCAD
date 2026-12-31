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
import com.simpleelektrocad.core.model.Macros
import com.simpleelektrocad.core.model.PaletteGroup
import com.simpleelektrocad.core.model.Variant
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.simpleelektrocad.core.render.TypeIcons
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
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
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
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

/** Name of a picker group. */
fun groupName(g: PaletteGroup): String = when (g) {
    PaletteGroup.SOCKETS -> tr("Розетки")
    PaletteGroup.LIGHTING -> tr("Освещение")
    PaletteGroup.CONTROL -> tr("Управление")
    PaletteGroup.BOARD -> tr("Аппараты в щите")
    PaletteGroup.PROTECTION -> tr("Защита")
    PaletteGroup.KITCHEN -> tr("Кухня")
    PaletteGroup.LAUNDRY -> tr("Стирка и вода")
    PaletteGroup.CLIMATE -> tr("Отопление и климат")
    PaletteGroup.ENERGY -> tr("Энергия")
    PaletteGroup.DOMOTICS -> tr("Домотика")
    PaletteGroup.KITS -> tr("Готовые узлы со своим УЗО")
    PaletteGroup.OTHER -> tr("Прочее")
}

/** Name of one choice: a socket by its number of outlets (one point, AREI), the rest by its type. */
fun variantName(v: Variant): String {
    val t = v.type
    val name = if (t.label == t.nl) t.nl else "${t.label}  ·  ${t.nl}"
    return when {
        v.kit == Macros.Kit.EV -> tr("Зарядная станция: УЗО 30 mA тип B + автомат")
        v.kit == Macros.Kit.PV -> tr("Солнечные панели: УЗО + автомат + инвертор")
        v.kit == Macros.Kit.PV_BATTERY -> tr("Солнечные панели с батареей: гибридный инвертор")
        v.label.isNotBlank() -> v.label
        v.smart.isNotEmpty() -> "${t.label}: " + v.smart.joinToString(", ") { it.label }
        t != BlockType.STOPCONTACT -> name
        v.splashProof -> tr("Брызгозащищённая розетка (h)")
        v.outlets == 2 -> tr("Двойная розетка — 1 точка")
        v.outlets == 3 -> tr("Тройная розетка — 1 точка")
        v.outlets == 4 -> tr("Четверная розетка — 1 точка")
        else -> name
    }
}

/** The icon of a choice: a socket with as many domes as outlets. */
@Composable
fun VariantIcon(v: Variant, size: Dp = 24.dp) {
    if (v.smart.isEmpty() && (v.type != BlockType.STOPCONTACT || (v.outlets <= 1 && !v.splashProof))) { BlockIcon(v.type, size); return }
    val drawing = remember(v) {
        val out = mutableListOf<com.simpleelektrocad.core.render.Shape>()
        if (v.smart.isNotEmpty()) {
            val b = v.create()
            val w = maxOf(28f, com.simpleelektrocad.core.render.PlanLayout.smartWidth(b) + 4f)
            com.simpleelektrocad.core.render.PlanLayout.smartSymbol(b, w / 2, w / 2 + 4f, out)
            return@remember com.simpleelektrocad.core.render.Drawing(w, w, out, emptyList())
        }
        val n = v.outlets
        val k = if (n > 1) 1f / (0.4f + 0.6f * n) else 1f
        com.simpleelektrocad.core.render.PlanLayout.multiSymbol(BlockType.STOPCONTACT, n, 14f / k, 16f / k, out, v.splashProof)
        com.simpleelektrocad.core.render.Drawing(28f / k, 28f / k, out, emptyList())
    }
    Canvas(Modifier.size(size).background(Color.White, RoundedCornerShape(4.dp))) {
        val s = this.size.width / drawing.width
        withTransform({ scale(s, s, pivot = Offset.Zero) }) {
            drawIntoCanvas { com.simpleelektrocad.app.ShapeRenderer.draw(it.nativeCanvas, drawing) }
        }
    }
}

/**
 * Picker of devices in two steps: the groups (sockets, lighting, control, kitchen, …), then the choices of the
 * group with their icon. A group with one choice is picked at once.
 */
@Composable
fun VariantMenu(types: Collection<BlockType>, expanded: Boolean, onDismiss: () -> Unit, onPick: (Variant) -> Unit) {
    val groups = remember(types) { PaletteGroup.of(types) }
    var open by remember(expanded) { mutableStateOf<PaletteGroup?>(null) }
    DropdownMenu(expanded = expanded, onDismissRequest = { open = null; onDismiss() }) {
        if (groups.isEmpty()) DropdownMenuItem(text = { Text(tr("Сюда нельзя добавлять блоки")) }, onClick = onDismiss)
        val current = groups.firstOrNull { it.first == open } ?: groups.singleOrNull()
        if (current == null) groups.forEach { (g, vs) ->
            DropdownMenuItem(
                text = { Text(groupName(g) + "  (${vs.size})") },
                leadingIcon = { VariantIcon(vs.first()) },
                trailingIcon = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
                onClick = { if (vs.size == 1) { onDismiss(); onPick(vs.first()) } else open = g },
            )
        } else {
            if (groups.size > 1) DropdownMenuItem(
                text = { Text(groupName(current.first), style = MaterialTheme.typography.titleSmall) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Назад")) },
                onClick = { open = null },
            )
            current.second.forEach { v ->
                DropdownMenuItem(text = { Text(variantName(v)) }, leadingIcon = { VariantIcon(v) }, onClick = { open = null; onDismiss(); onPick(v) })
            }
        }
    }
}

/** Menu of the devices that may be added below [parent], grouped. */
@Composable
fun AddBlockMenu(parent: BlockType, expanded: Boolean, onDismiss: () -> Unit, onPick: (Variant) -> Unit) =
    VariantMenu(BlockType.allowedChildren(parent), expanded, onDismiss, onPick)

/** A field showing the chosen device; tapping it opens the grouped picker. */
@Composable
fun VariantField(label: String, types: Collection<BlockType>, selected: Variant, name: (Variant) -> String = ::variantName, onSelect: (Variant) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Box {
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                VariantIcon(selected); Spacer(Modifier.width(8.dp))
                Text(name(selected), modifier = Modifier.weight(1f))
                Icon(Icons.Default.ArrowDropDown, null)
            }
            VariantMenu(types, open, { open = false }, onSelect)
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
    Severity.ERROR -> Tokens.Error
    Severity.WARNING -> Tokens.Warning
    Severity.INFO -> Tokens.Primary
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
