package io.github.chayanforyou.scanner.feature.documents

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.chayanforyou.scanner.core.common.APP_NAME
import io.github.chayanforyou.scanner.core.ui.AppIconButton
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.ChoiceSheet
import io.github.chayanforyou.scanner.core.ui.EmptyState
import io.github.chayanforyou.scanner.core.ui.SearchBox
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.domain.model.Document
import io.github.chayanforyou.scanner.domain.model.DocumentSort

@Composable
internal fun FilesTab(
    state: DocumentsState,
    padding: PaddingValues,
    actions: List<ToolItem>,
    focusSearch: Boolean,
    onSearchFocused: () -> Unit,
    send: (DocumentsEvent) -> Unit,
    onOpen: (Document) -> Unit,
    onOpenFolder: (String) -> Unit,
    onFirstActionPlaced: (Rect) -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
        Row(
            Modifier.statusBarsPadding().fillMaxWidth().height(49.dp).padding(start = Space.l, end = Space.l, top = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(APP_NAME, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            SearchField(state.query, focusSearch, onSearchFocused) { send(DocumentsEvent.QueryChanged(it)) }
        }
        Row(Modifier.padding(horizontal = Space.l, vertical = Space.l), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            actions.forEachIndexed { index, action ->
                Column(
                    Modifier.weight(1f).height(82.dp)
                        .then(if (index == 0) Modifier.onGloballyPositioned { onFirstActionPlaced(it.boundsInRoot()) } else Modifier)
                        .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large)
                        .clickable(role = Role.Button, onClick = action.onClick).padding(top = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(action.icon, null, Modifier.size(32.dp), tint = Color.Unspecified)
                    Text(action.label, Modifier.padding(top = 11.dp), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                }
            }
        }
        FileList(state, PaddingValues(0.dp), send, onOpen, onOpenFolder, Modifier.weight(1f))
    }
}

@Composable
internal fun FileList(
    state: DocumentsState,
    padding: PaddingValues,
    send: (DocumentsEvent) -> Unit,
    onOpen: (Document) -> Unit,
    onOpenFolder: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val full: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
    val folders = if (state.folderId == null && state.query.isBlank()) state.folders else emptyList()
    val select = { doc: Document -> send(DocumentsEvent.SelectionToggled(doc.id)) }
    Column(modifier.fillMaxSize().padding(padding).background(MaterialTheme.colorScheme.surfaceContainer)) {
        if (!state.selecting) ListHeader(state, send)
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (state.grid) GRID_COLUMNS else 1),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            if (folders.isNotEmpty()) {
                if (state.grid) {
                    itemsIndexed(folders, key = { _, it -> "folder-${it.id}" }) { index, folder ->
                        GridCell(index) { FolderCard(folder) { onOpenFolder(folder.id) } }
                    }
                } else {
                    items(folders, key = { "folder-${it.id}" }) { FolderItem(it, enabled = !state.selecting) { onOpenFolder(it.id) } }
                }
            }
            if (state.visible.isEmpty() && state.loaded) {
                item(key = "empty", span = full) {
                    if (state.query.isNotBlank()) {
                        EmptyState("No matches", "Nothing here is named or tagged \u201C${state.query.trim()}\u201D.")
                    } else {
                        EmptyState("No documents here", "Import photos of paper. $APP_NAME finds the page and makes a PDF.")
                    }
                }
            }
            if (state.grid) {
                itemsIndexed(state.visible, key = { _, doc -> doc.id }) { index, doc ->
                    GridCell(folders.size + index) {
                        DocumentCard(doc, doc.id in state.selection, { onOpen(doc) }, { select(doc) })
                    }
                }
            } else {
                items(state.visible, key = { it.id }) { doc ->
                    DocumentRow(doc, doc.id in state.selection, { onOpen(doc) }, { select(doc) })
                }
            }
        }
    }
}

private const val GRID_COLUMNS = 3

/** Outer margins of 16 dp and gaps of 12 dp, shared out so that every column is equally wide. */
@Composable
private fun GridCell(index: Int, content: @Composable () -> Unit) {
    val margin = 16.dp
    val gap = 12.dp
    val room = (margin * 2 + gap * (GRID_COLUMNS - 1)) / GRID_COLUMNS
    val start = margin + (gap - room) * (index % GRID_COLUMNS)
    Box(Modifier.padding(start = start, end = room - start, top = Space.s, bottom = Space.xs)) { content() }
}

@Composable
private fun SearchField(query: String, focus: Boolean, onFocused: () -> Unit, onChange: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val textStyle = MaterialTheme.typography.bodySmall
    val requester = remember { FocusRequester() }
    val field = rememberTextFieldState(query)
    val changed by rememberUpdatedState(onChange)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { changed(it) } }
    LaunchedEffect(focus) {
        if (focus) {
            requester.requestFocus()
            onFocused()
        }
    }
    BasicTextField(
        field,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = textStyle.copy(color = scheme.onSurface),
        cursorBrush = SolidColor(scheme.primary),
        modifier = Modifier.width(185.dp).focusRequester(requester).semantics { contentDescription = "Search documents" },
        decorator = { input ->
            SearchBox(iconSize = 16.dp, color = scheme.surfaceContainer, Modifier.height(30.dp)) {
                Box(Modifier.weight(1f)) {
                    if (field.text.isEmpty()) Text("Search", color = scheme.onSurfaceVariant, style = textStyle)
                    input()
                }
                if (field.text.isNotEmpty()) AppIconButton(AppIcons.Close, "Clear search", { field.clearText() }, Modifier.size(30.dp))
            }
        },
    )
}

private fun DocumentSort.label() = when (this) {
    DocumentSort.UpdatedNewest -> "Date Edited (Newest to Oldest)"
    DocumentSort.UpdatedOldest -> "Date Edited (Oldest to Newest)"
    DocumentSort.CreatedNewest -> "Date Created (Newest to Oldest)"
    DocumentSort.CreatedOldest -> "Date Created (Oldest to Newest)"
    DocumentSort.NameAscending -> "Title (A to Z)"
    DocumentSort.NameDescending -> "Title (Z to A)"
}

@Composable
private fun ListHeader(state: DocumentsState, send: (DocumentsEvent) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().height(56.dp).padding(start = Space.l, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("All", style = MaterialTheme.typography.titleLarge)
        Text(
            "(${state.visible.size})", Modifier.weight(1f).padding(start = Space.xs),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleSmall,
        )
        AppIconButton(AppIcons.Sort, "Sort", { open = true }, Modifier.size(40.dp))
        AppIconButton(
            if (state.grid) AppIcons.Sections else AppIcons.Grid,
            if (state.grid) "Show as list" else "Show as grid",
            { send(DocumentsEvent.LayoutToggled) }, Modifier.size(40.dp),
        )
        AppIconButton(AppIcons.SelectAll, "Select", { send(DocumentsEvent.SelectionStarted) }, Modifier.size(40.dp), enabled = state.visible.isNotEmpty())
    }
    if (open) ChoiceSheet("Sort by", DocumentSort.entries, state.sort, { it.label() }, { send(DocumentsEvent.SortChosen(it)) }, { open = false })
}
