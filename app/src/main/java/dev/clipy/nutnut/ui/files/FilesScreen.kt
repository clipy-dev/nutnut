package dev.clipy.nutnut.ui.files

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.clipy.nutnut.NutNutApp
import dev.clipy.nutnut.R
import dev.clipy.nutnut.data.workspace.WorkspaceEntry
import dev.clipy.nutnut.ui.components.Win98Button
import dev.clipy.nutnut.ui.components.WinText
import dev.clipy.nutnut.ui.components.bevel
import dev.clipy.nutnut.ui.theme.Win98Colors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun FilesContent(onOpenFile: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as NutNutApp
    var path by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<WorkspaceEntry>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(path) {
        loading = true
        val listing = withContext(Dispatchers.IO) { app.container.files.list(path) }
        entries = listing.entries
        error = listing.error
        loading = false
    }
    Column(Modifier.fillMaxSize()) {
        WinText(path.ifBlank { stringResource(R.string.files_title) }, maxLines = 1)
        Spacer(Modifier.height(6.dp))
        if (path.isNotEmpty()) {
            Win98Button(
                text = stringResource(R.string.files_up),
                onClick = { path = path.substringBeforeLast('/', "") },
            )
            Spacer(Modifier.height(6.dp))
        }
        when {
            loading -> WinText(stringResource(R.string.files_loading))
            error != null -> WinText(error ?: "")
            entries.isEmpty() -> WinText(stringResource(R.string.files_empty))
            else -> {
                LazyColumn(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Win98Colors.canvas)
                        .bevel(sunken = true),
                ) {
                    items(entries, key = { it.relativePath }) { entry ->
                        val suffix = if (entry.directory) stringResource(R.string.dir_suffix) else "  ${entry.size}"
                        WinText(
                            text = entry.name + suffix,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (entry.directory) path = entry.relativePath else onOpenFile(entry.relativePath)
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FileViewer(path: String) {
    val app = LocalContext.current.applicationContext as NutNutApp
    var body by remember(path) { mutableStateOf<String?>(null) }
    LaunchedEffect(path) {
        body = withContext(Dispatchers.IO) { app.container.files.readPreview(path) }
    }
    Column(Modifier.fillMaxSize()) {
        WinText(path, maxLines = 2)
        Spacer(Modifier.height(6.dp))
        SelectionContainer(Modifier.weight(1f)) {
            WinText(
                text = body ?: stringResource(R.string.files_loading),
                modifier = Modifier
                    .fillMaxSize()
                    .background(Win98Colors.canvas)
                    .bevel(sunken = true)
                    .verticalScroll(rememberScrollState())
                    .padding(8.dp),
            )
        }
    }
}
