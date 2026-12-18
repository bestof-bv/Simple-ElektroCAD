package com.simpleelektrocad.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.ViewModule
import com.simpleelektrocad.app.ui.BoardScreen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Column
import com.simpleelektrocad.core.model.Examples
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simpleelektrocad.app.ui.AiScreen
import com.simpleelektrocad.app.ui.BlocksScreen
import com.simpleelektrocad.app.ui.PlanScreen
import com.simpleelektrocad.app.ui.ProfileDialog
import com.simpleelektrocad.app.ui.ProjectDialog
import com.simpleelektrocad.app.ui.SchemaScreen
import com.simpleelektrocad.app.ui.SettingsDialog
import com.simpleelektrocad.core.rules.Severity

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF1565C0), secondary = Color(0xFFF9A825))) {
                App(vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(vm: AppViewModel) {
    val ctx = LocalContext.current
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
    val version = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            val ok = text != null && vm.importJson(text)
            Toast.makeText(ctx, if (ok) "Проект импортирован" else "Не удалось прочитать файл", Toast.LENGTH_SHORT).show()
        }
    }

    fun safely(action: () -> Unit) = try { action() } catch (e: Exception) {
        Toast.makeText(ctx, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
    }

    val profileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            val ok = text != null && vm.importProfile(text)
            Toast.makeText(ctx, if (ok) "Профиль проверки загружен" else "Не удалось прочитать профиль", Toast.LENGTH_SHORT).show()
        }
    }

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
                                menu = false; safely { Exporter.share(ctx, Exporter.pdf(ctx, project), "application/pdf") }
                            })
                            DropdownMenuItem(text = { Text("Экспорт DXF (все листы)") }, onClick = {
                                menu = false; safely { Exporter.share(ctx, Exporter.dxf(ctx, project), "image/vnd.dxf") }
                            })
                            DropdownMenuItem(text = { Text("Перечень материалов (CSV)") }, onClick = {
                                menu = false; safely { Exporter.share(ctx, Exporter.bomCsv(ctx, project), "text/csv") }
                            })
                            DropdownMenuItem(text = { Text("Экспорт SVG (текущий лист)") }, onClick = {
                                menu = false; safely { Exporter.share(ctx, Exporter.svg(ctx, project, page), "image/svg+xml") }
                            })
                            DropdownMenuItem(text = { Text("Экспорт проекта (JSON)") }, onClick = {
                                menu = false; safely { Exporter.share(ctx, Exporter.json(ctx, project, vm.exportJson()), "application/json") }
                            })
                            DropdownMenuItem(text = { Text("Импорт проекта (JSON)") }, onClick = {
                                menu = false; importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            })
                            DropdownMenuItem(text = { Text("Профиль проверки (${project.checks.name})") }, onClick = { menu = false; showProfile = true })
                            if (vm.engine.needsKey) DropdownMenuItem(text = { Text("Настройки ИИ") }, onClick = { menu = false; showSettings = true })
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("Версия $version", style = MaterialTheme.typography.bodySmall) }, onClick = { menu = false }, enabled = false)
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
        onExport = { safely { Exporter.share(ctx, Exporter.profileJson(ctx, vm.exportProfile()), "application/json") } },
        onImport = { showProfile = false; profileLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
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
