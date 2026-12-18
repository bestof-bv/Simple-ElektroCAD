package com.simpleelektrocad.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.simpleelektrocad.app.ai.ClaudeEngine
import kotlinx.coroutines.launch

fun main() = application {
    val vm = remember { AppViewModel(dataDir(), DesktopSettings()) { key -> ClaudeEngine(key) } }
    Window(
        onCloseRequest = ::exitApplication,
        title = "Simple ElektroCAD",
        state = rememberWindowState(size = DpSize(1280.dp, 860.dp)),
    ) {
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val ui = remember { DesktopPlatform({ window }) { scope.launch { snackbar.showSnackbar(it) } } }
        MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF1565C0), secondary = Color(0xFFF9A825))) {
            CompositionLocalProvider(LocalPlatform provides ui) {
                Box(Modifier.fillMaxSize()) {
                    App(vm)
                    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
                }
            }
        }
    }
}
