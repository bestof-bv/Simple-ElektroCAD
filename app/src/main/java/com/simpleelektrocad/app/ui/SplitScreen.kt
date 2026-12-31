package com.simpleelektrocad.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.simpleelektrocad.app.AppViewModel

/**
 * The eendraadschema and the situatieschema side by side (naast elkaar). Each half is laid out like a phone, with its
 * tools above and below the drawing. What is selected in one half is shown in the other.
 */
@Composable
fun SplitScreen(vm: AppViewModel, page: Int, onPage: (Int) -> Unit) = CompositionLocalProvider(LocalWide provides false) {
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxHeight().clipToBounds().testTag("split_schema")) { SchemaScreen(vm, page, onPage) }
        Box(Modifier.fillMaxHeight().width(1.dp).background(Tokens.RuleStrong))
        Box(Modifier.weight(1f).fillMaxHeight().clipToBounds().testTag("split_plan")) { PlanScreen(vm, linked = true, onShowBlock = vm::select) }
    }
}
