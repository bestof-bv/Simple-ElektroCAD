package com.simpleelektrocad.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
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
import com.simpleelektrocad.app.ui.SettingsDialog
import com.simpleelektrocad.core.model.Examples
import com.simpleelektrocad.core.rules.Severity

/** The whole app UI, the same on Android and on the desktop. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(vm: AppViewModel) {
    val ui = LocalPlatform.current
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(project.name, maxLines = 1) },
                actions = {
                    IconButton(onClick = vm::undo, enabled = canUndo) { Icon(Icons.AutoMirrored.Filled.Undo, "Отменить") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Меню") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Свойства проекта") }, onClick = { menu = false; showProject = true })
                            DropdownMenuItem(text = { Text("Новый проект") }, onClick = { menu = false; vm.newProject(); page = 0 })
                            DropdownMenuItem(text = { Text("Примеры схем") }, onClick = { menu = false; showExamples = true })
                            DropdownMenuItem(text = { Text("Экспорт PDF (EPLAN A3, все листы)") }, onClick = {
                                menu = false; safely { ui.pdf(project) }
                            })
                            DropdownMenuItem(text = { Text("Экспорт DXF (все листы)") }, onClick = {
                                menu = false; safely { ui.dxf(project) }
                            })
                            DropdownMenuItem(text = { Text("Перечень материалов (CSV)") }, onClick = {
                                menu = false; safely { ui.bomCsv(project) }
                            })
                            DropdownMenuItem(text = { Text("Экспорт SVG (текущий лист)") }, onClick = {
                                menu = false; safely { ui.svg(project, page) }
                            })
                            DropdownMenuItem(text = { Text("Экспорт проекта (JSON)") }, onClick = {
                                menu = false; safely { ui.json("${Exports.safeName(project)}.json", vm.exportJson()) }
                            })
                            DropdownMenuItem(text = { Text("Импорт проекта (JSON)") }, onClick = {
                                menu = false; ui.openText { ui.toast(if (vm.importJson(it)) "Проект импортирован" else "Не удалось прочитать файл") }
                            })
                            DropdownMenuItem(text = { Text("Профиль проверки (${project.checks.name})") }, onClick = { menu = false; showProfile = true })
                            if (vm.engine.needsKey) DropdownMenuItem(text = { Text("Настройки ИИ") }, onClick = { menu = false; showSettings = true })
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("Версия ${ui.version}", style = MaterialTheme.typography.bodySmall) }, onClick = { menu = false }, enabled = false)
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.AccountTree, null) }, label = { Text("Схема") })
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.Map, null) }, label = { Text("План") })
                NavigationBarItem(selected = tab == 4, onClick = { tab = 4 },
                    icon = { Icon(Icons.Default.ViewModule, null) }, label = { Text("Щит") })
                NavigationBarItem(selected = tab == 2, onClick = { tab = 2 },
                    icon = { Icon(Icons.Default.Widgets, null) }, label = { Text("Блоки") })
                val errors = findings.count { it.severity == Severity.ERROR }
                NavigationBarItem(selected = tab == 3, onClick = { tab = 3 },
                    icon = {
                        BadgedBox(badge = { if (errors > 0) Badge { Text("$errors") } }) { Icon(Icons.Default.AutoAwesome, null) }
                    },
                    label = { Text("ИИ") })
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                0 -> SchemaScreen(vm, page) { page = it }
                1 -> PlanScreen(vm, onShowBlock = { id -> vm.select(id); tab = 0 })
                2 -> BlocksScreen(vm)
                4 -> BoardScreen(vm, onShowBlock = { id -> vm.select(id); tab = 0 })
                else -> AiScreen(vm, onShowBlock = { id -> vm.select(id); tab = 0 }, onOpenSettings = { showSettings = true })
            }
        }
    }

    if (showSettings) SettingsDialog(vm) { showSettings = false }
    if (showProfile) ProfileDialog(
        project.checks,
        onSave = vm::setProfile,
        onExport = { safely { ui.json("profiel.json", vm.exportProfile()) } },
        onImport = { showProfile = false; ui.openText { ui.toast(if (vm.importProfile(it)) "Профиль проверки загружен" else "Не удалось прочитать профиль") } },
    ) { showProfile = false }
    if (showProject) ProjectDialog(project, onSave = vm::updateProjectInfo) { showProject = false }
    if (showExamples) AlertDialog(
        onDismissRequest = { showExamples = false },
        title = { Text("Примеры схем") },
        text = {
            Column {
                Examples.all.forEachIndexed { i, ex ->
                    TextButton(onClick = { vm.loadExample(i); page = 0; tab = 0; showExamples = false }) { Column { Text(ex.title); Text(ex.description, style = MaterialTheme.typography.bodySmall) } }
                }
                Text("Текущий проект будет заменён (можно отменить).", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { showExamples = false }) { Text("Закрыть") } },
    )
}
