package io.github.chayanforyou.scanner.feature.documents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chayanforyou.scanner.core.ui.AppButton
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppTopBar
import io.github.chayanforyou.scanner.core.ui.BackAction
import io.github.chayanforyou.scanner.core.ui.BusyOverlay
import io.github.chayanforyou.scanner.core.ui.ButtonSize
import io.github.chayanforyou.scanner.core.ui.ConfirmDialog
import io.github.chayanforyou.scanner.core.ui.ReorderHint
import io.github.chayanforyou.scanner.core.ui.ReorderablePage
import io.github.chayanforyou.scanner.core.ui.SelectionBox
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.domain.model.Document

@Composable
fun MergeScreen(viewModel: MergeViewModel, onMerged: (documentId: String) -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var adding by remember { mutableStateOf(false) }
    var confirmingLeave by remember { mutableStateOf(false) }
    val leave = { confirmingLeave = true }
    BackAction(onBack = leave)
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is MergeEffect.Merged -> onMerged(effect.documentId)
                is MergeEffect.Message -> snackbar.showSnackbar(effect.text)
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = { AppTopBar("Merge Documents", leave) },
        bottomBar = { MergeBar(state, viewModel::send, onAdd = { adding = true }) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ReorderHint(padding = 10.dp)
            DocumentOrder(state.chosen) { id, onto -> viewModel.send(MergeEvent.DocumentDragged(id, onto)) }
        }
    }
    if (adding) {
        AddDocuments(
            state.library, alreadyChosen = state.order.toSet(),
            onAdd = { viewModel.send(MergeEvent.DocumentsAdded(it)); adding = false },
            onClose = { adding = false },
        )
    }
    if (confirmingLeave) {
        ConfirmDialog("Discard Merge", "Your selected documents will not be saved if you go back.", "Discard", onBack, { confirmingLeave = false })
    }
    if (state.merging) BusyOverlay("Merging…", delayMillis = 300, blocksBack = true)
}

@Composable
private fun DocumentOrder(documents: List<Document>, onMove: (id: String, ontoId: String) -> Unit) {
    val grid = rememberLazyGridState()
    val order = documents.map { it.id }
    LazyVerticalGrid(GridCells.Fixed(1), Modifier.fillMaxSize(), grid) {
        itemsIndexed(documents, key = { _, doc -> doc.id }) { index, doc ->
            ReorderablePage(index, order, grid, onMove, onDropped = {}) {
                DocumentLine(
                    doc, Modifier.background(MaterialTheme.colorScheme.surfaceContainer),
                    titleStyle = MaterialTheme.typography.titleMedium,
                ) {
                    Box(Modifier.width(48.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Icon(AppIcons.List, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun MergeBar(state: MergeState, send: (MergeEvent) -> Unit, onAdd: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(scheme.surfaceContainer).navigationBarsPadding()) {
        HorizontalDivider(color = scheme.outlineVariant)
        Row(
            Modifier.toggleable(state.keepOriginals, role = Role.Checkbox) { send(MergeEvent.KeepOriginalsToggled) }
                .fillMaxWidth().height(40.dp).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SelectionBox(state.keepOriginals, size = 14.dp)
            Text("Keep originals", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Row(Modifier.padding(start = Space.l, end = Space.l, bottom = Space.l), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            AppButton("Add File", onAdd, Modifier.weight(1f), quiet = true, size = ButtonSize.Tall)
            AppButton("Merge Documents", { send(MergeEvent.Merge) }, Modifier.weight(1f), enabled = state.canMerge, size = ButtonSize.Tall)
        }
    }
}

@Composable
private fun AddDocuments(library: List<Document>, alreadyChosen: Set<String>, onAdd: (Set<String>) -> Unit, onClose: () -> Unit) {
    var chosen by remember { mutableStateOf(emptySet<String>()) }
    BackAction(onBack = onClose)
    Scaffold(
        topBar = {
            AppTopBar("Add Documents", onClose) {
                TextButton(onClose) { Text("Cancel", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge) }
            }
        },
        bottomBar = {
            Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainer).navigationBarsPadding().padding(horizontal = Space.l, vertical = Space.l)) {
                AppButton("Add", { onAdd(chosen) }, Modifier.fillMaxWidth(), enabled = chosen.isNotEmpty(), size = ButtonSize.Tall)
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            items(library, key = { it.id }) { doc ->
                val toggle = { chosen = if (doc.id in chosen) chosen - doc.id else chosen + doc.id }
                val fixed = doc.id in alreadyChosen
                DocumentRow(doc, fixed || doc.id in chosen, toggle, toggle, enabled = !fixed)
            }
        }
    }
}
