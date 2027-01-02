package io.github.chayanforyou.scanner.feature.viewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chayanforyou.scanner.core.ui.AppIconButton
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppTopBar
import io.github.chayanforyou.scanner.core.ui.BusyOverlay
import io.github.chayanforyou.scanner.core.ui.ConfirmDialog
import io.github.chayanforyou.scanner.core.ui.ImportingPage
import io.github.chayanforyou.scanner.core.ui.OnEffects
import io.github.chayanforyou.scanner.core.ui.PAGE_TILE_RATIO
import io.github.chayanforyou.scanner.core.ui.PageNumber
import io.github.chayanforyou.scanner.core.ui.PageSheet
import io.github.chayanforyou.scanner.core.ui.PageTile
import io.github.chayanforyou.scanner.core.ui.RenameDocumentDialog
import io.github.chayanforyou.scanner.core.ui.ReorderablePage
import io.github.chayanforyou.scanner.core.ui.SavedNotice
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.TagsDialog
import io.github.chayanforyou.scanner.core.ui.ToolButton
import io.github.chayanforyou.scanner.core.ui.dashedBorder
import io.github.chayanforyou.scanner.core.ui.picturesOf
import io.github.chayanforyou.scanner.core.ui.rememberGallerySaver
import io.github.chayanforyou.scanner.core.ui.rememberMessages
import io.github.chayanforyou.scanner.core.ui.tagEdge
import io.github.chayanforyou.scanner.core.ui.tagInk
import io.github.chayanforyou.scanner.core.ui.tagLabel
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.repository.SettingsRepository
import io.github.chayanforyou.scanner.domain.usecase.WaitingPage
import io.github.chayanforyou.scanner.feature.guide.EditTextGuide
import org.koin.compose.koinInject

private enum class PageLayout(val columns: Int) { List(1), Grid(2) }

private enum class DocumentDialog { More, Rename, Tags, Delete }

@Composable
fun DocumentScreen(
    viewModel: ViewerViewModel,
    startsAsGrid: Boolean,
    onOpenPage: (index: Int) -> Unit,
    onEdit: () -> Unit,
    onAddPages: () -> Unit,
    onToWord: () -> Unit,
    onExtractText: () -> Unit,
    onCollage: () -> Unit,
    onCompress: () -> Unit,
    onMerge: () -> Unit,
    onSign: () -> Unit,
    onShare: () -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val send = viewModel::send
    val snackbar = rememberMessages(viewModel)
    val settings = koinInject<SettingsRepository>()
    var layout by rememberSaveable { mutableStateOf(if (startsAsGrid || settings.settings.value.pageGrid) PageLayout.Grid else PageLayout.List) }
    var dialog by remember { mutableStateOf<DocumentDialog?>(null) }
    var saved by remember { mutableStateOf(false) }
    val saveToGallery = rememberGallerySaver { done -> if (done) saved = true else send(ViewerEvent.SavingPageFailed) }
    OnEffects(viewModel) { onBack() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            AppTopBar(state.document?.title.orEmpty(), onBack, onRename = { dialog = DocumentDialog.Rename }) {
                TagsButton { dialog = DocumentDialog.Tags }
                AppIconButton(
                    if (layout == PageLayout.List) AppIcons.Grid else AppIcons.PageList,
                    if (layout == PageLayout.List) "Show as grid" else "Show as list",
                    {
                        layout = if (layout == PageLayout.List) PageLayout.Grid else PageLayout.List
                        settings.update { it.copy(pageGrid = layout == PageLayout.Grid) }
                    },
                    Modifier.size(40.dp),
                )
                AppIconButton(AppIcons.More, "More", { dialog = DocumentDialog.More }, Modifier.size(40.dp))
            }
        },
        bottomBar = {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).navigationBarsPadding().padding(horizontal = Space.m)) {
                val slot = Modifier.weight(1f)
                val hasPages = state.pages.isNotEmpty()
                ToolButton(AppIcons.AddPage, "Add", onAddPages, slot)
                ToolButton(AppIcons.EditPage, "Edit", onEdit, slot, hasPages)
                ToolButton(AppIcons.ShareNodes, "Share", onShare, slot, hasPages)
                ToolButton(AppIcons.ToWord, "To Word", onToWord, slot, hasPages)
                ToolButton(AppIcons.Sign, "Sign", onSign, slot, hasPages)
            }
        },
    ) { padding ->
        PageGrid(state.pages, state.waiting, layout, send, onOpenPage, onAddPages, Modifier.padding(padding))
    }

    EditTextGuide(ready = state.pages.isNotEmpty() && state.waiting.isEmpty() && state.busy == null && dialog == null)
    state.busy?.let { BusyOverlay(it) }
    val dismiss = { dialog = null }
    when (dialog) {
        DocumentDialog.More -> DocumentMoreSheet(
            state.document?.title.orEmpty(), state.pages.firstOrNull()?.processedPath, state.pages.isNotEmpty(),
            DocumentActions(
                onRename = { dialog = DocumentDialog.Rename },
                onTags = { dialog = DocumentDialog.Tags },
                onSaveToGallery = { saveToGallery(picturesOf(state.document?.title.orEmpty(), state.pages)) },
                onToWord, onExtractText, onCollage, onCompress,
                onManagePages = { layout = PageLayout.Grid },
                onMerge,
                onDelete = { dialog = DocumentDialog.Delete },
            ),
            dismiss,
        )
        DocumentDialog.Rename -> RenameDocumentDialog(state.document?.title.orEmpty(), { send(ViewerEvent.Rename(it)) }, dismiss)
        DocumentDialog.Tags -> TagsDialog(state.document?.tags.orEmpty(), { send(ViewerEvent.TagsChanged(it)) }, dismiss)
        DocumentDialog.Delete -> ConfirmDialog(
            "Delete this document?",
            "All its pages are removed for good. Photos in your gallery are not touched.",
            "Delete", { send(ViewerEvent.DeleteDocument) }, dismiss,
        )
        null -> Unit
    }
    if (saved) SavedNotice { saved = false }
}

@Composable
private fun PageGrid(
    pages: List<Page>,
    waiting: List<WaitingPage>,
    layout: PageLayout,
    send: (ViewerEvent) -> Unit,
    onOpen: (Int) -> Unit,
    onAddPages: () -> Unit,
    modifier: Modifier,
) {
    val grid = rememberLazyGridState()
    LazyVerticalGrid(
        GridCells.Fixed(layout.columns),
        modifier.fillMaxSize(),
        state = grid,
        contentPadding = PaddingValues(horizontal = if (layout == PageLayout.List) Space.m else Space.l, vertical = Space.m),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
        verticalArrangement = Arrangement.spacedBy(Space.l),
    ) {
        itemsIndexed(pages, key = { _, page -> page.id }) { index, page ->
            ReorderablePage(
                index, pages.map { it.id }, grid,
                onMove = { id, onto -> send(ViewerEvent.PageDragged(id, onto)) },
                onDropped = { send(ViewerEvent.DragEnded) },
                clickLabel = "Open page",
                onClick = { onOpen(index) },
            ) {
                if (layout == PageLayout.List) PageInList(page, index, pages.size + waiting.size) else PageTile(page, index, ContentScale.Crop)
            }
        }
        itemsIndexed(waiting, key = { _, page -> page.id }) { index, page ->
            if (layout == PageLayout.List) {
                Box(Modifier.fillMaxWidth().aspectRatio(PAGE_TILE_RATIO)) {
                    PageSheet(null, null, Modifier.fillMaxSize())
                    ImportingPage(page.source)
                }
            } else PageTile(path = null, pages.size + index) { ImportingPage(page.source) }
        }
        // Shown alone first, this tile would keep its place and leave the list scrolled past the pages.
        if (pages.isNotEmpty()) item(key = "add") { AddPagesTile(layout, onAddPages) }
    }
}

@Composable
private fun PageInList(page: Page, index: Int, pageCount: Int) {
    Box {
        PageSheet(page.processedPath, "Page ${index + 1}", Modifier.fillMaxWidth().aspectRatio(page.aspectRatio), ContentScale.Fit)
        PageNumber("${index + 1}/$pageCount", Modifier.offset(x = -Space.xs).padding(top = Space.xs))
    }
}

@Composable
private fun AddPagesTile(layout: PageLayout, onAddPages: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val tile = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(scheme.surfaceContainer)
        .clickable(role = Role.Button, onClick = onAddPages)
    if (layout == PageLayout.List) {
        Row(
            tile.height(56.dp).dashedBorder(scheme.outline),
            horizontalArrangement = Arrangement.spacedBy(Space.s, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.AddPage, null, tint = scheme.onSurfaceVariant)
            Text("Add", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    } else {
        Column(
            tile.aspectRatio(PAGE_TILE_RATIO),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.s, Alignment.CenterVertically),
        ) {
            Icon(AppIcons.AddPage, null, Modifier.size(48.dp), tint = scheme.onSurfaceVariant)
            Text(
                "Add Pages",
                Modifier.background(scheme.secondaryContainer, MaterialTheme.shapes.small).padding(horizontal = Space.s, vertical = Space.xs),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
internal fun TagsButton(onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(onClick, shape = MaterialTheme.shapes.medium, color = Color.Transparent, contentColor = scheme.tagInk, border = BorderStroke(1.dp, scheme.tagEdge)) {
        Row(Modifier.height(20.dp).padding(horizontal = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Text("Tags", style = MaterialTheme.typography.tagLabel)
            Icon(AppIcons.Plus, null, Modifier.padding(start = 2.dp).size(12.dp))
        }
    }
}
