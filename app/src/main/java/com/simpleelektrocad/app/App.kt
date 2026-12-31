package com.simpleelektrocad.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.simpleelektrocad.app.ui.LocalWide
import com.simpleelektrocad.app.ui.Tokens
import com.simpleelektrocad.app.ui.WIDE_FROM
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.simpleelektrocad.core.i18n.I18n
import com.simpleelektrocad.core.i18n.Lang
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.simpleelektrocad.app.ui.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simpleelektrocad.app.Exports.bomCsv
import com.simpleelektrocad.app.Exports.dxf
import com.simpleelektrocad.app.Exports.json
import com.simpleelektrocad.app.Exports.pdf
import com.simpleelektrocad.app.Exports.svg
import com.simpleelektrocad.app.ui.AiScreen
import com.simpleelektrocad.app.ui.BlocksScreen
import com.simpleelektrocad.app.ui.BoardScreen
import com.simpleelektrocad.app.ui.PlanScreen
import com.simpleelektrocad.app.ui.ProfileDialog
import com.simpleelektrocad.app.ui.ProjectDialog
import com.simpleelektrocad.app.ui.SchemaScreen
import com.simpleelektrocad.app.ui.ProDialog
import com.simpleelektrocad.app.ui.SplitScreen
import com.simpleelektrocad.core.model.Examples
import com.simpleelektrocad.core.rules.Severity
import com.simpleelektrocad.core.i18n.tr

/** The whole app UI, the same on Android and on the desktop; a new language rebuilds it with the new texts. */
@Composable
fun App(vm: AppViewModel) {
    val lang by vm.lang.collectAsStateWithLifecycle()
    val ui = LocalPlatform.current
    LaunchedEffect(Unit) { vm.checkUpdates(ui.version, manual = false) }
    key(lang) { AppContent(vm) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppContent(vm: AppViewModel) {
    val ui = LocalPlatform.current
    val update by vm.update.collectAsStateWithLifecycle()
    var showLang by remember { mutableStateOf(false) }
    val project by vm.project.collectAsStateWithLifecycle()
    val findings by vm.findings.collectAsStateWithLifecycle()
    val canUndo by vm.canUndo.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showProject by remember { mutableStateOf(false) }
    var showExamples by remember { mutableStateOf(false) }
    var showProfile by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(0) }
    fun safely(action: () -> Unit) = ui.safely(action)

    val errors = findings.count { it.severity == Severity.ERROR }
    val tabs = listOf(
        MainTab(0, tr("Схема"), Icons.Default.AccountTree), MainTab(1, tr("План"), Icons.Default.Map),
        MainTab(SPLIT, tr("Рядом"), Icons.Default.VerticalSplit), MainTab(4, tr("Щит"), Icons.Default.ViewModule),
        MainTab(2, tr("Блоки"), Icons.Default.Widgets), MainTab(3, tr("ИИ"), Icons.Default.AutoAwesome, errors),
    )
    val actions: @Composable RowScope.() -> Unit = {
        IconButton(onClick = vm::undo, enabled = canUndo) { Icon(Icons.AutoMirrored.Filled.Undo, tr("Отменить")) }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, tr("Меню")) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(tr("Свойства проекта")) }, onClick = { menu = false; showProject = true })
                DropdownMenuItem(text = { Text(tr("Новый проект")) }, onClick = { menu = false; vm.newProject(); page = 0 })
                DropdownMenuItem(text = { Text(tr("Примеры схем")) }, onClick = { menu = false; showExamples = true })
                DropdownMenuItem(text = { Text(tr("Экспорт PDF (EPLAN A3, все листы)")) }, onClick = {
                    menu = false; safely { ui.pdf(project) }
                })
                DropdownMenuItem(text = { Text(tr("Экспорт DXF (все листы)")) }, onClick = {
                    menu = false; safely { ui.dxf(project) }
                })
                DropdownMenuItem(text = { Text(tr("Перечень материалов (CSV)")) }, onClick = {
                    menu = false; safely { ui.bomCsv(project) }
                })
                DropdownMenuItem(text = { Text(tr("Экспорт SVG (текущий лист)")) }, onClick = {
                    menu = false; safely { vm.currentSheet?.let { ui.svg(project, it()) } ?: ui.toast(tr("Откройте вкладку «Схема», «План» или «Щит».")) }
                })
                DropdownMenuItem(text = { Text(tr("Экспорт проекта (JSON)")) }, onClick = {
                    menu = false; safely { ui.json("${Exports.safeName(project)}.json", vm.exportJson()) }
                })
                DropdownMenuItem(text = { Text(tr("Импорт проекта (JSON)")) }, onClick = {
                    menu = false; ui.openText { ui.toast(if (vm.importJson(it)) tr("Проект импортирован") else tr("Не удалось прочитать файл")) }
                })
                DropdownMenuItem(text = { Text(tr("Профиль проверки ({0})", project.checks.name)) }, onClick = { menu = false; showProfile = true })
                DropdownMenuItem(text = { Text("PRO") }, onClick = { menu = false; showSettings = true })
                DropdownMenuItem(text = { Text("Язык · Taal · Langue · Language") }, onClick = { menu = false; showLang = true })
                DropdownMenuItem(text = { Text(tr("Руководство пользователя (PDF)")) }, onClick = {
                    menu = false; ui.openUrl(com.simpleelektrocad.core.Manual.pdfUrl(com.simpleelektrocad.core.i18n.I18n.lang))
                })
                DropdownMenuItem(text = { Text(tr("Проверить обновления")) }, onClick = {
                    menu = false; vm.checkUpdates(ui.version, manual = true) { ui.toast(it, long = true) }
                })
                HorizontalDivider()
                DropdownMenuItem(text = { Text(tr("Версия {0}", ui.version), style = MaterialTheme.typography.bodySmall) }, onClick = { menu = false }, enabled = false)
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= WIDE_FROM
        // side by side needs the width: turned upright, the plan stays
        val shown = if (wide) tab else if (tab == SPLIT) 1 else tab
        CompositionLocalProvider(LocalWide provides wide) {
            Scaffold(
                topBar = {
                    if (wide) WideTopBar(project.name, tabs, shown, { tab = it }, actions)
                    else TopAppBar(title = { Text(project.name, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }, actions = actions)
                },
                bottomBar = {
                    if (!wide) NavigationBar {
                        tabs.filter { it.id != SPLIT }.forEach { t ->
                            NavigationBarItem(selected = shown == t.id, onClick = { tab = t.id }, icon = { TabIcon(t) }, label = { Text(t.name) })
                        }
                    }
                },
            ) { padding ->
                Box(Modifier.padding(padding)) {
                    when (shown) {
                        SPLIT -> SplitScreen(vm, page) { page = it }
                        0 -> SchemaScreen(vm, page) { page = it }
                        1 -> PlanScreen(vm, onShowBlock = { id -> vm.select(id); tab = 0 })
                        2 -> BlocksScreen(vm)
                        4 -> BoardScreen(vm, onShowBlock = { id -> vm.select(id); tab = 0 })
                        else -> AiScreen(vm, onShowBlock = { id -> vm.select(id); tab = 0 }, onOpenPro = { showSettings = true })
                    }
                }
            }
        }
    }

    if (showSettings) ProDialog(vm) { showSettings = false }
    if (showLang) AlertDialog(
        onDismissRequest = { showLang = false },
        title = { Text("Язык · Taal · Langue · Language") },
        text = {
            Column {
                Lang.entries.forEach { l ->
                    Row(Modifier.fillMaxWidth().clickable { showLang = false; vm.setLang(l) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = l == I18n.lang, onClick = { showLang = false; vm.setLang(l) })
                        Text(l.native)
                    }
                }
                Text(tr("Чертежи (PDF, DXF) всегда на нидерландском, как принято в Бельгии."), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { showLang = false }) { Text(tr("Закрыть")) } },
    )
    update?.let { rel ->
        val asset = rel.asset(ui.installKind)
        AlertDialog(
            onDismissRequest = { vm.dismissUpdate() },
            title = { Text(tr("Доступна версия {0}", rel.version)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(tr("Установлена версия {0}.", ui.version))
                    if (asset != null) Text(tr("Файл: {0}", asset.name), style = MaterialTheme.typography.bodySmall)
                    if (rel.notes.isNotBlank()) Text(rel.notes.take(800), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = { ui.openUrl(asset?.url ?: rel.page); vm.dismissUpdate() }) { Text(tr("Скачать")) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { vm.dismissUpdate(skip = true) }) { Text(tr("Пропустить")) }
                    TextButton(onClick = { ui.openUrl(rel.page); vm.dismissUpdate() }) { Text(tr("Все файлы")) }
                    TextButton(onClick = { vm.dismissUpdate() }) { Text(tr("Позже")) }
                }
            },
        )
    }
    if (showProfile) ProfileDialog(
        project.checks,
        onSave = vm::setProfile,
        onExport = { safely { ui.json("profiel.json", vm.exportProfile()) } },
        onImport = { showProfile = false; ui.openText { ui.toast(if (vm.importProfile(it)) tr("Профиль проверки загружен") else tr("Не удалось прочитать профиль")) } },
    ) { showProfile = false }
    if (showProject) ProjectDialog(project, onSave = vm::updateProjectInfo) { showProject = false }
    if (showExamples) AlertDialog(
        onDismissRequest = { showExamples = false },
        title = { Text(tr("Примеры схем")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Examples.all.forEachIndexed { i, ex ->
                    // a row, not a button: the rounded button shape cut off titles of several lines
                    Column(Modifier.fillMaxWidth().clickable { vm.loadExample(i); page = 0; tab = 0; showExamples = false }.padding(vertical = 10.dp)) {
                        Text(ex.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Text(ex.description, style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                }
                Text(modifier = Modifier.padding(top = 10.dp), text = tr("Текущий проект будет заменён (можно отменить)."), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { showExamples = false }) { Text(tr("Закрыть")) } },
    )
}

/** The tab with the schema and the plan side by side, only in a wide window. */
private const val SPLIT = 5

private class MainTab(val id: Int, val name: String, val icon: ImageVector, val errors: Int = 0)

@Composable
private fun TabIcon(t: MainTab) = BadgedBox(badge = { if (t.errors > 0) Badge { Text("${t.errors}") } }) { Icon(t.icon, null) }

/** The bar of a wide window: project, the main tabs in the middle and the menu in one line, so the drawing keeps the height. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WideTopBar(title: String, tabs: List<MainTab>, selected: Int, onSelect: (Int) -> Unit, actions: @Composable RowScope.() -> Unit) {
    // the status bar above stays light: its icons are dark
    Box(Modifier.background(Tokens.Paper).windowInsetsPadding(TopAppBarDefaults.windowInsets)) {
        CompositionLocalProvider(LocalContentColor provides Tokens.Paper) {
            Row(Modifier.fillMaxWidth().height(52.dp).background(Tokens.Frame), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f).padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                tabs.forEach { t ->
                    val on = t.id == selected
                    Column(Modifier.width(IntrinsicSize.Max).selectable(on, role = Role.Tab) { onSelect(t.id) }) {
                        Row(Modifier.weight(1f).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TabIcon(t)
                            Text(t.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                        Box(Modifier.fillMaxWidth().height(3.dp).background(if (on) Tokens.Signal else Color.Transparent))
                    }
                }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically, content = actions)
            }
        }
    }
}
