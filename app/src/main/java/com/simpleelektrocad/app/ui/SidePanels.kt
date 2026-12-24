package com.simpleelektrocad.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.simpleelektrocad.app.ShapeRenderer
import com.simpleelektrocad.core.i18n.label
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Boards
import com.simpleelektrocad.core.model.Category
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.model.ObjectKind
import com.simpleelektrocad.core.model.ObjectPreset
import com.simpleelektrocad.core.model.PaletteGroup
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.Variant
import com.simpleelektrocad.core.model.circuitTitle
import com.simpleelektrocad.core.render.Drawing
import com.simpleelektrocad.core.render.PlanLayout
import com.simpleelektrocad.core.render.Shape

/**
 * A wide window (a tablet on its side, Windows): the tools stand left of the drawing and its parameters right of it,
 * so nothing lies over the drawing. On a phone they stay above and below it.
 */
val LocalWide = compositionLocalOf { false }

/** From this width on there is room for two panels beside the drawing. */
val WIDE_FROM = 840.dp

/** Tools, drawing and parameters side by side; each panel folds away to a strip. */
@Composable
fun SideLayout(
    leftTitle: String, left: @Composable ColumnScope.() -> Unit,
    rightTitle: String, right: @Composable ColumnScope.() -> Unit,
    drawing: @Composable BoxScope.() -> Unit,
) {
    var showLeft by rememberSaveable { mutableStateOf(true) }
    var showRight by rememberSaveable { mutableStateOf(true) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val roomy = maxWidth >= 1400.dp
        Row(Modifier.fillMaxSize()) {
            SidePanel(leftTitle, if (roomy) 280.dp else 248.dp, showLeft, { showLeft = !showLeft }, atLeft = true, content = left)
            // the drawing is clipped: zoomed in, it would run on under the panels
            Box(Modifier.weight(1f).fillMaxHeight().testTag("drawing").clipToBounds().background(Tokens.Table), content = drawing)
            SidePanel(rightTitle, if (roomy) 336.dp else 288.dp, showRight, { showRight = !showRight }, atLeft = false, content = right)
        }
    }
}

/** Only the parameters, beside a list. */
@Composable
fun RightPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    var show by rememberSaveable { mutableStateOf(true) }
    SidePanel(title, 336.dp, show, { show = !show }, atLeft = false, content = content)
}

@Composable
private fun SidePanel(title: String, width: Dp, open: Boolean, onToggle: () -> Unit, atLeft: Boolean, content: @Composable ColumnScope.() -> Unit) {
    @Composable
    fun toggle() = IconButton(onClick = onToggle, modifier = Modifier.size(44.dp)) {
        Icon(if (open == atLeft) Icons.Default.ChevronLeft else Icons.Default.ChevronRight, if (open) tr("Скрыть: {0}", title) else tr("Показать: {0}", title))
    }
    Row(Modifier.fillMaxHeight()) {
        if (!atLeft) Box(Modifier.fillMaxHeight().width(1.dp).background(Tokens.Rule))
        Column(Modifier.width(if (open) width else 44.dp).fillMaxHeight().background(Tokens.Paper).then(if (open) Modifier else Modifier.clickable(onClick = onToggle))) {
            Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!atLeft) toggle()
                if (open) Text(title, Modifier.weight(1f).padding(start = if (atLeft) 12.dp else 0.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (atLeft) toggle()
            }
            HorizontalDivider()
            if (open) Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp), content = content,
            )
        }
        if (atLeft) Box(Modifier.fillMaxHeight().width(1.dp).background(Tokens.Rule))
    }
}

/** Zoom buttons in the corner of the drawing. */
@Composable
fun BoxScope.ZoomBar(onZoom: (Float) -> Unit, onFit: () -> Unit) {
    Row(Modifier.align(Alignment.BottomEnd).padding(12.dp).background(Tokens.Paper, MaterialTheme.shapes.small).border(1.dp, Tokens.Rule, MaterialTheme.shapes.small)) {
        IconButton(onClick = { onZoom(1 / 1.25f) }) { Icon(Icons.Default.Remove, tr("Уменьшить")) }
        IconButton(onClick = { onZoom(1.25f) }) { Icon(Icons.Default.Add, tr("Увеличить")) }
        IconButton(onClick = onFit) { Icon(Icons.Default.FitScreen, tr("Вписать")) }
    }
}

/** Buttons that belong together: beside each other and on in the next line in a side panel, one scrolling line on a phone. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Actions(content: @Composable RowScope.() -> Unit) {
    if (LocalWide.current) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    else Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = content)
}

/** What is selected, with its buttons: one line on a phone, the buttons below the name in a side panel. */
@Composable
fun TitledActions(title: String, onClose: () -> Unit, actions: @Composable RowScope.() -> Unit) {
    val close = @Composable { IconButton(onClick = onClose) { Icon(Icons.Default.Close, tr("Закрыть")) } }
    if (LocalWide.current) {
        Row(verticalAlignment = Alignment.Top) {
            Text(title, Modifier.weight(1f).padding(top = 12.dp), style = MaterialTheme.typography.titleSmall)
            close()
        }
        Actions(actions)
    } else Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        actions()
        close()
    }
}

/** A field of a side panel that opens a menu. */
@Composable
fun PanelField(text: String, icon: ImageVector? = null, onClick: () -> Unit) {
    OutlinedButton(onClick, Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
        if (icon != null) { Icon(icon, null); Spacer(Modifier.width(8.dp)) }
        Text(text, Modifier.weight(1f))
        Icon(Icons.Default.ArrowDropDown, null)
    }
}

@Composable
fun PanelLabel(text: String) = Text(text, style = MaterialTheme.typography.labelMedium, color = Tokens.Muted)

/** Switches between the lists of a panel. */
@Composable
fun PanelTabs(names: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().border(1.dp, Tokens.Rule, MaterialTheme.shapes.small)) {
        names.forEachIndexed { i, name ->
            val on = i == selected
            Column(
                Modifier.weight(1f).background(if (on) Tokens.PrimaryTint else Color.Transparent).selectable(on, role = Role.Tab) { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) {
                    Text(name, style = MaterialTheme.typography.labelMedium, color = if (on) Tokens.Primary else Tokens.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(Modifier.fillMaxWidth().height(2.dp).background(if (on) Tokens.Primary else Color.Transparent))
            }
        }
    }
}

/** A cell with a picture and its name; the chosen one is blue. */
@Composable
fun RowScope.Tile(name: String, selected: Boolean, onClick: () -> Unit, low: Boolean = false, picture: @Composable () -> Unit) {
    Column(
        Modifier.weight(1f).fillMaxHeight().heightIn(min = if (low) 56.dp else 72.dp)
            .background(if (selected) Tokens.PrimaryTint else Tokens.Paper, MaterialTheme.shapes.small)
            .border(1.dp, if (selected) Tokens.Primary else Tokens.Rule, MaterialTheme.shapes.small)
            .selectable(selected, role = Role.Button, onClick = onClick).padding(horizontal = 4.dp, vertical = if (low) 4.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (low) 0.dp else 4.dp),
    ) {
        picture()
        Text(name, style = MaterialTheme.typography.labelMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/** A tool of the drawing: an interface icon and its name. */
data class Tool(val name: String, val icon: ImageVector, val selected: Boolean, val onClick: () -> Unit)

/** Tiles two in a row, all of a row equally high. */
@Composable
private fun <T> Pairs(items: List<T>, tile: @Composable RowScope.(T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(2).forEach { two ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                two.forEach { tile(it) }
                if (two.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun ToolTiles(tools: List<Tool>) = Pairs(tools) { t ->
    Tile(t.name, t.selected, t.onClick, low = true) { Icon(t.icon, null, tint = if (t.selected) Tokens.Primary else Tokens.Ink) }
}

/** One choice of the palette; [words] is what the search looks in. */
class PaletteEntry(val name: String, val words: String, val selected: Boolean, val onClick: () -> Unit, val picture: @Composable () -> Unit)

class PaletteSection(val id: String, val title: String, val color: Color, val entries: List<PaletteEntry>)

/** Everything that can be put on the drawing, in groups that open and close, with a search. */
@Composable
fun Palette(sections: List<PaletteSection>, first: String = PaletteGroup.SOCKETS.name) {
    var query by rememberSaveable { mutableStateOf("") }
    // names of the open groups; a string, so it can be saved
    var open by rememberSaveable { mutableStateOf(first) }
    val opened = open.split(',').toSet()
    OutlinedTextField(
        query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text(tr("Поиск")) },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = if (query.isEmpty()) null else ({ IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, tr("Очистить")) } }),
    )
    val q = query.trim().lowercase()
    val shown = sections.mapNotNull { s ->
        val e = if (q.isEmpty()) s.entries else s.entries.filter { q in it.words.lowercase() || q in s.title.lowercase() }
        if (e.isEmpty()) null else s to e
    }
    if (shown.isEmpty()) Text(tr("Ничего не найдено"), style = MaterialTheme.typography.bodySmall)
    shown.forEach { (s, entries) ->
        val isOpen = q.isNotEmpty() || s.id in opened
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth().height(40.dp).background(Tokens.Table).clickable { open = (if (s.id in opened) opened - s.id else opened + s.id).joinToString(",") },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.fillMaxHeight().width(4.dp).background(s.color))
                Text(s.title, Modifier.weight(1f).padding(horizontal = 8.dp), style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${entries.size}", style = MaterialTheme.typography.labelMedium, color = Tokens.Muted)
                Icon(if (isOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, Modifier.padding(horizontal = 4.dp))
            }
            if (isOpen) Pairs(entries) { e -> Tile(e.name, e.selected, e.onClick, picture = e.picture) }
        }
    }
}

/** Short name for a tile: the picture shows the rest. */
fun tileName(v: Variant): String =
    if (v.kit != null || v.label.isNotBlank() || v.smart.isNotEmpty() || v.outlets > 1 || v.splashProof) variantName(v).substringBefore(" — ") else v.type.label

/** The devices among [types] as sections of a palette. */
fun deviceSections(types: Collection<BlockType>, selected: Variant?, name: (Variant) -> String = ::tileName, onPick: (Variant) -> Unit): List<PaletteSection> =
    PaletteGroup.of(types).map { (g, vs) ->
        PaletteSection(g.name, groupName(g), Tokens.category(vs.first().type.category), vs.map { v ->
            PaletteEntry(name(v), "${name(v)} ${variantName(v)} ${v.type.nl}", v == selected, { onPick(v) }) { VariantIcon(v, 32.dp) }
        })
    }

/** Furniture, or the meter and the earthing, as a section of the palette. */
fun objectSection(id: String, title: String, presets: List<ObjectPreset>, selected: ObjectPreset?, onPick: (ObjectPreset) -> Unit) =
    PaletteSection(id, title, Tokens.category(if (presets.first().kind == ObjectKind.FURNITURE) Category.CONTROL else Category.SUPPLY), presets.map { p ->
        PaletteEntry(p.label, "${p.label} ${p.nl}", p == selected, { onPick(p) }) { ObjectIcon(p, 32.dp) }
    })

/** A free object of the plan as it is drawn there: dashed and to scale, or its symbol. */
@Composable
fun ObjectIcon(p: ObjectPreset, size: Dp = 32.dp) {
    if (p.kind != ObjectKind.FURNITURE) {
        val drawing = remember(p) { Drawing(32f, 32f, mutableListOf<Shape>().also { PlanLayout.supplySymbol(p.kind, 16f, 16f, it) }, emptyList()) }
        Canvas(Modifier.size(size)) {
            val k = this.size.width / drawing.width
            withTransform({ scale(k, k, pivot = Offset.Zero) }) { drawIntoCanvas { ShapeRenderer.draw(it.nativeCanvas, drawing) } }
        }
        return
    }
    Canvas(Modifier.size(size)) {
        val k = this.size.width * 0.9f / maxOf(p.w, p.h).toFloat()
        val s = Size(p.w.toFloat() * k, p.h.toFloat() * k)
        val at = Offset((this.size.width - s.width) / 2, (this.size.height - s.height) / 2)
        val stroke = Stroke(1.3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.dp.toPx())))
        if (p.round) drawOval(Tokens.Ink, at, s, style = stroke) else drawRect(Tokens.Ink, at, s, style = stroke)
    }
}

/** A line of the list of circuits; a board is a heading. */
data class CircuitRow(val id: String, val number: String?, val name: String, val value: String = "", val board: Boolean = false)

/** Every board with its circuits, in the order of the schema; [value] is the short fact at the end of the line. */
fun circuitRows(p: Project, value: (Block) -> String = { "" }): List<CircuitRow> = Boards.all(p).flatMap { (root, board) ->
    val names = Numbering.compute(root); val tags = Numbering.tags(root)
    listOf(CircuitRow(board.id, null, Boards.title(p, root, board), board = true)) +
        Numbering.circuitsOf(board).map { CircuitRow(it.id, names[it.id], it.circuitTitle(tags[it.id]).ifBlank { it.type.label }, value(it)) }
}

@Composable
fun CircuitList(rows: List<CircuitRow>, selected: String?, onClick: (CircuitRow) -> Unit) = Column(Modifier.fillMaxWidth()) {
    rows.forEach { r ->
        val on = r.id == selected
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).background(if (on) Tokens.PrimaryTint else if (r.board) Tokens.Table else Tokens.Paper)
                .selectable(on, role = Role.Button) { onClick(r) }.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (r.number != null) Box(Modifier.size(28.dp).background(Tokens.category(Category.CIRCUIT), MaterialTheme.shapes.small), contentAlignment = Alignment.Center) {
                Text(r.number, color = Tokens.Paper, style = MaterialTheme.typography.labelMedium)
            }
            Text(r.name, Modifier.weight(1f), style = if (r.board) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium)
            if (r.value.isNotBlank()) Text(r.value, style = MaterialTheme.typography.labelMedium, color = Tokens.Muted)
        }
        HorizontalDivider()
    }
}
