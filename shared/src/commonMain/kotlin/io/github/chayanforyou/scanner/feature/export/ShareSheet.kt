package io.github.chayanforyou.scanner.feature.export

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppSheet
import io.github.chayanforyou.scanner.core.ui.BusyCard
import io.github.chayanforyou.scanner.core.ui.LimitTextScale
import io.github.chayanforyou.scanner.core.ui.OnEffects
import io.github.chayanforyou.scanner.core.ui.PageSheet
import io.github.chayanforyou.scanner.core.ui.RenameDocumentDialog
import io.github.chayanforyou.scanner.core.ui.SavedNotice
import io.github.chayanforyou.scanner.core.ui.SheetAction
import io.github.chayanforyou.scanner.core.ui.SheetDivider
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.picturesOf
import io.github.chayanforyou.scanner.core.ui.rememberDownloadSaver
import io.github.chayanforyou.scanner.core.ui.rememberGallerySaver
import io.github.chayanforyou.scanner.core.ui.rememberMessages
import io.github.chayanforyou.scanner.domain.model.Destination
import io.github.chayanforyou.scanner.domain.model.ExportFormat
import io.github.chayanforyou.scanner.domain.model.ExportedFile
import io.github.chayanforyou.scanner.domain.model.Page
import kotlinx.coroutines.launch

@Composable
fun ShareSheet(viewModel: ExportViewModel, onSharePdf: () -> Unit, onShareWord: () -> Unit, onShareLongImage: () -> Unit, onDismiss: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    val snackbar = rememberMessages(viewModel)
    val scope = rememberCoroutineScope()
    val flow = remember(viewModel) { ShareFlow(viewModel) }
    var saved by remember { mutableStateOf(false) }
    val saveToGallery = rememberGallerySaver { done ->
        if (done) saved = true else scope.launch { snackbar.showSnackbar("The pages could not be saved. Check free storage and photo access.") }
    }
    val saveToDownloads = rememberDownloadSaver { done ->
        if (done) saved = true else scope.launch { snackbar.showSnackbar("The PDF could not be saved. Check free storage.") }
    }
    var renaming by remember { mutableStateOf(false) }

    OnEffects(viewModel) { effect ->
        if (effect is ExportEffect.Deliver) {
            if (effect.destination == Destination.Save) saveToDownloads(effect.files.map(ExportedFile::path), effect.files.first().mimeType)
            else if (flow.deliver(effect.files)) onDismiss()
        }
    }

    if (saved) return SavedNotice(onDismiss)
    if (flow.files.isNotEmpty()) return ShareViaSheet(flow.files, state.recentApps, flow::rememberSharedTo, onDismiss)
    AppSheet(
        state.document?.title.orEmpty(), onDismiss, opensFully = true, bodyColor = scheme.background,
        onRename = { renaming = true }, snackbar = snackbar,
    ) { closeThen ->
        PagePreviews(state.pages)
        ShareAppsCard("Share", state.recentApps, { flow.start(ExportFormat.Pdf, it) })
        Text(
            "More Sharing Options", Modifier.padding(start = Space.xl, top = 17.dp, bottom = Space.s),
            color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
        )
        Surface(Modifier.padding(start = Space.l, end = Space.l, bottom = Space.xl).fillMaxWidth(), MaterialTheme.shapes.large, scheme.surfaceContainer) {
            Column {
                listOf(
                    SheetAction(AppIcons.ToPdf, "Share as PDF") { closeThen(onSharePdf) },
                    SheetAction(AppIcons.ToWord, "Share as Word") { closeThen(onShareWord) },
                    SheetAction(AppIcons.Images, "Share as Images") { flow.start(ExportFormat.Jpeg) },
                    SheetAction(AppIcons.LongImage, "Share as Long Image") { closeThen(onShareLongImage) },
                    SheetAction(AppIcons.Folder, "Save to Local") { flow.start(ExportFormat.Pdf, destination = Destination.Save) },
                    SheetAction(AppIcons.Save, "Save to Gallery") { saveToGallery(picturesOf(state.document?.title.orEmpty(), state.pages)) },
                ).forEachIndexed { index, action ->
                    if (index > 0) SheetDivider(18.dp)
                    ShareRow(action, enabled = state.pages.isNotEmpty())
                }
            }
        }
    }
    if (renaming) RenameDocumentDialog(state.document?.title.orEmpty(), { viewModel.send(ExportEvent.Renamed(it)) }, { renaming = false })
    if (state.working) Dialog({}) { LimitTextScale { BusyCard(state.progressText()) } }
}

@Composable
private fun PagePreviews(pages: List<Page>) = Box(Modifier.fillMaxWidth().padding(top = Space.s, bottom = Space.m).height(233.dp), contentAlignment = Alignment.Center) {
    LazyRow(contentPadding = PaddingValues(horizontal = Space.l), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        items(pages, key = { it.id }) { page ->
            PageSheet(page.processedPath, "Page ${page.position + 1}", Modifier.size(181.dp, 233.dp), ContentScale.Fit)
        }
    }
}

@Composable
private fun ShareRow(action: SheetAction, enabled: Boolean) = Row(
    Modifier.fillMaxWidth().height(55.dp).clickable(enabled, role = Role.Button, onClick = action.onClick).padding(horizontal = Space.xl),
    horizontalArrangement = Arrangement.spacedBy(Space.l), verticalAlignment = Alignment.CenterVertically,
) {
    Icon(action.icon, null, Modifier.size(24.dp))
    Text(action.label, style = MaterialTheme.typography.bodyLarge)
}
