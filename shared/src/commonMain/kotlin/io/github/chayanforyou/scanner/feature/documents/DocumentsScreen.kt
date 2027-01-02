package io.github.chayanforyou.scanner.feature.documents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chayanforyou.scanner.core.common.APP_NAME
import io.github.chayanforyou.scanner.core.common.count
import io.github.chayanforyou.scanner.core.ui.AppIconButton
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppMenu
import io.github.chayanforyou.scanner.core.ui.AppTopBar
import io.github.chayanforyou.scanner.core.ui.BackAction
import io.github.chayanforyou.scanner.core.ui.ConfirmDialog
import io.github.chayanforyou.scanner.core.ui.OnEffects
import io.github.chayanforyou.scanner.core.ui.ProgressOverlay
import io.github.chayanforyou.scanner.core.ui.RenameDocumentDialog
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.TagsDialog
import io.github.chayanforyou.scanner.core.ui.TextInputDialog
import io.github.chayanforyou.scanner.core.ui.ToolButton
import io.github.chayanforyou.scanner.core.ui.rememberMessages
import io.github.chayanforyou.scanner.core.ui.topCorners
import io.github.chayanforyou.scanner.domain.model.Document
import io.github.chayanforyou.scanner.domain.model.Folder
import io.github.chayanforyou.scanner.feature.camera.ScanMode
import io.github.chayanforyou.scanner.feature.guide.CameraGuide
import io.github.chayanforyou.scanner.feature.guide.ImportFilesGuide
import io.github.chayanforyou.scanner.feature.pdftools.PdfTool

private enum class Sheet { NewFolder, NewFolderForSelection, RenameFolder, DeleteFolder, DeleteDocuments, RenameDocument, Tags, Move }

@Composable
fun DocumentsScreen(
    viewModel: DocumentsViewModel,
    showsFiles: Boolean,
    onFilesShown: () -> Unit,
    onOpenDocument: (String) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenCamera: (ScanMode) -> Unit,
    onImportImages: () -> Unit,
    onImportFiles: () -> Unit,
    onImportSeparately: () -> Unit,
    onReviewPages: (documentId: String, pageIds: List<String>, notice: String?) -> Unit,
    onExportDocument: (String) -> Unit,
    onPdfTools: () -> Unit,
    onPdfTool: (PdfTool) -> Unit,
    onMergeDocuments: (List<String>) -> Unit,
    onBack: (() -> Unit)?,
    settings: @Composable (PaddingValues) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val send = viewModel::send
    val snackbar = rememberMessages(viewModel)
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var tab by rememberSaveable { mutableStateOf(MainTab.Home) }
    var focusSearch by remember { mutableStateOf(false) }
    var importFilesTile by remember { mutableStateOf<Rect?>(null) }
    var scanButtonPlace by remember { mutableStateOf<Rect?>(null) }

    LaunchedEffect(showsFiles) {
        if (showsFiles) {
            tab = MainTab.Files
            onFilesShown()
        }
    }
    OnEffects(viewModel) { effect ->
        when (effect) {
            is DocumentsEffect.ReviewPages -> onReviewPages(effect.documentId, effect.pageIds, effect.notice)
            DocumentsEffect.FolderGone -> onBack?.invoke()
        }
    }

    val openDocument = { doc: Document ->
        if (state.selecting) send(DocumentsEvent.SelectionToggled(doc.id)) else onOpenDocument(doc.id)
    }
    val isMain = onBack == null
    val tools = remember(onOpenCamera, onImportImages, onImportFiles, onImportSeparately) {
        ToolCatalog(onOpenCamera, onImportImages, onImportFiles, onImportSeparately, onPdfTools, onPdfTool, { sheet = Sheet.NewFolder }, { tab = MainTab.Tools })
    }

    BackAction(enabled = state.selecting) { send(DocumentsEvent.SelectionCleared) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            when {
                state.selecting -> AppTopBar(
                    "${state.selection.size} selected",
                    onBack = { send(DocumentsEvent.SelectionCleared) },
                    backIcon = AppIcons.Close,
                ) {
                    TextButton({ send(DocumentsEvent.AllSelected) }) {
                        Text(if (state.allSelected) "Deselect All" else "Select All", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                !isMain -> AppTopBar(state.folder?.name.orEmpty(), onBack) {
                    AppIconButton(AppIcons.Edit, "Rename folder", { sheet = Sheet.RenameFolder })
                    AppIconButton(AppIcons.Trash, "Delete folder", { sheet = Sheet.DeleteFolder })
                }
            }
        },
        bottomBar = {
            if (state.selecting) SelectionBar(
                state.selection.size,
                onShare = { state.selection.singleOrNull()?.let(onExportDocument) },
                onMerge = {
                    onMergeDocuments(state.visible.map { it.id }.filter { it in state.selection })
                    send(DocumentsEvent.SelectionCleared)
                },
                open = { sheet = it },
            ) else if (isMain) MainBar(tab) { tab = it }
        },
        floatingActionButton = {
            if (!state.selecting && (!isMain || tab == MainTab.Home || tab == MainTab.Files)) ScanButton(
                Modifier.padding(end = 8.dp, bottom = 7.dp).onGloballyPositioned { scanButtonPlace = it.boundsInRoot() },
            ) { onOpenCamera(ScanMode.Document) }
        },
    ) { padding ->
        when {
            // While selecting, every place shows the plain list, so that nothing selected is out of sight.
            state.selecting || !isMain -> FileList(state, padding, send, openDocument, onOpenFolder)
            tab == MainTab.Home -> HomeTab(
                state, padding,
                tools = tools.home,
                onScan = { onOpenCamera(ScanMode.Document) },
                onSearch = { focusSearch = true; tab = MainTab.Files },
                onViewAll = { tab = MainTab.Files },
                onOpen = openDocument,
                onSelect = { send(DocumentsEvent.SelectionToggled(it.id)) },
                onExport = { onExportDocument(it.id) },
            )
            tab == MainTab.Files -> FilesTab(
                state, padding,
                actions = tools.files,
                focusSearch, { focusSearch = false }, send, openDocument, onOpenFolder, { importFilesTile = it },
            )
            tab == MainTab.Tools -> ToolsTab(padding, tools.sections)
            else -> settings(padding)
        }
    }

    LifecycleStartEffect(viewModel) {
        // Read from the view model: a short import can end and open its pages before this screen is drawn again.
        fun endFinishedImport() {
            if (viewModel.state.value.importing?.finished == true) send(DocumentsEvent.ImportEnded)
        }
        endFinishedImport()
        onStopOrDispose { endFinishedImport() }
    }
    scanButtonPlace?.let { place ->
        CameraGuide(
            ready = isMain && tab == MainTab.Home && state.loaded && state.recent.isEmpty(), place,
            drawButton = { ScanButton(onClick = it) }, onScan = { onOpenCamera(ScanMode.Document) },
        )
    }
    importFilesTile?.let { ImportFilesGuide(ready = isMain && tab == MainTab.Files && !state.selecting, it, onImportFiles) }
    state.importing?.let { ProgressOverlay(it.done, it.total) }
    Dialogs(sheet, state, send) { sheet = it }
}

@Composable
private fun ToolsTab(padding: PaddingValues, sections: List<Pair<String, List<ToolItem>>>) {
    Column(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
        Text(
            "Tools", Modifier.statusBarsPadding().padding(start = Space.l, top = 19.dp, bottom = Space.l),
            style = MaterialTheme.typography.headlineMedium,
        )
        Column(
            Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainer, topCorners(8.dp))
                .verticalScroll(rememberScrollState()).padding(horizontal = Space.xl).padding(bottom = Space.xl),
        ) {
            ToolSections(sections)
        }
    }
}

@Composable
private fun SelectionBar(count: Int, onShare: () -> Unit, onMerge: () -> Unit, open: (Sheet) -> Unit) {
    var showingMore by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Space.l)) {
            val slot = Modifier.weight(1f)
            ToolButton(AppIcons.ShareNodes, "Share", onShare, slot, enabled = count == 1)
            ToolButton(AppIcons.Folder, "Move", { open(Sheet.Move) }, slot, enabled = count > 0)
            ToolButton(AppIcons.Merge, "Merge", onMerge, slot, enabled = count > 1)
            ToolButton(AppIcons.Trash, "Delete", { open(Sheet.DeleteDocuments) }, slot, enabled = count > 0)
            Box(slot) {
                ToolButton(AppIcons.More, "More", { showingMore = true }, Modifier.fillMaxWidth(), enabled = count == 1)
                AppMenu(showingMore, { showingMore = false }) {
                    DropdownMenuItem({ Text("Rename") }, { showingMore = false; open(Sheet.RenameDocument) })
                    DropdownMenuItem({ Text("Tags") }, { showingMore = false; open(Sheet.Tags) })
                }
            }
        }
    }
}

@Composable
private fun Dialogs(sheet: Sheet?, state: DocumentsState, send: (DocumentsEvent) -> Unit, show: (Sheet?) -> Unit) {
    val dismiss = { show(null) }
    val selected = state.documents.firstOrNull { it.id == state.selection.singleOrNull() }
    when (sheet) {
        Sheet.NewFolder, Sheet.NewFolderForSelection -> TextInputDialog(
            "New folder", "", "Create",
            onConfirm = { send(DocumentsEvent.CreateFolder(it, moveSelection = sheet == Sheet.NewFolderForSelection)) },
            onDismiss = dismiss,
        )
        Sheet.RenameFolder -> TextInputDialog(
            "Rename folder", state.folder?.name.orEmpty(), "Rename", { send(DocumentsEvent.RenameFolder(it)) }, dismiss,
        )
        Sheet.DeleteFolder -> ConfirmDialog(
            "Delete this folder?", "Its documents are kept and move back to the main list.", "Delete folder",
            { send(DocumentsEvent.DeleteFolder) }, dismiss,
        )
        Sheet.DeleteDocuments -> ConfirmDialog(
            "Delete ${count(state.selection.size, "document")}?",
            "The scans and their original photos in $APP_NAME are removed for good. Photos in your gallery are not touched.",
            "Delete", { send(DocumentsEvent.DeleteSelected) }, dismiss,
        )
        Sheet.RenameDocument -> if (selected != null) {
            RenameDocumentDialog(selected.title, { send(DocumentsEvent.RenameDocument(selected.id, it)) }, dismiss)
        }
        Sheet.Tags -> if (selected != null) {
            TagsDialog(selected.tags, { send(DocumentsEvent.TagDocument(selected.id, it)) }, dismiss)
        }
        Sheet.Move -> MoveDialog(state, onMove = { dismiss(); send(DocumentsEvent.MoveSelected(it)) }, { show(Sheet.NewFolderForSelection) }, dismiss)
        null -> Unit
    }
}
