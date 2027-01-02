package io.github.chayanforyou.scanner.feature.export

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.chayanforyou.scanner.core.ui.AppIconButton
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.BusyOverlay
import io.github.chayanforyou.scanner.core.ui.OnEffects
import io.github.chayanforyou.scanner.core.ui.PageNumber
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.ToolIcons
import io.github.chayanforyou.scanner.core.ui.rememberFileDelivery
import io.github.chayanforyou.scanner.core.ui.rememberMessages
import io.github.chayanforyou.scanner.core.ui.sheetTitle
import io.github.chayanforyou.scanner.domain.model.Destination
import io.github.chayanforyou.scanner.domain.model.ExportFormat
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.PageSize

@Composable
fun PdfShareScreen(viewModel: ExportViewModel, onPreferences: () -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    val snackbar = rememberMessages(viewModel)
    val deliver = rememberFileDelivery(snackbar)
    val flow = remember(viewModel) { ShareFlow(viewModel) }

    OnEffects(viewModel) { effect ->
        if (effect is ExportEffect.Deliver) {
            if (effect.destination == Destination.Save) deliver(effect.files, Destination.Save) else flow.deliver(effect.files)
        }
    }

    Scaffold(
        topBar = { PdfBar("${state.document?.title.orEmpty()}.pdf", onPreferences, onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Box(Modifier.background(scheme.background).navigationBarsPadding().padding(top = Space.l, bottom = 18.dp)) {
                ShareAppsCard("Share PDF", state.recentApps, { flow.start(ExportFormat.Pdf, it) }, titleColor = scheme.onSurface) {
                    Row(
                        Modifier.clickable(!state.working && state.pages.isNotEmpty(), role = Role.Button) { viewModel.send(ExportEvent.Export(Destination.Save)) },
                        horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Save", color = scheme.primary, style = MaterialTheme.typography.bodyMedium)
                        Icon(AppIcons.ChevronRight, null, Modifier.size(10.dp), tint = scheme.primary)
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(horizontal = 28.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            itemsIndexed(state.pages, key = { _, page -> page.id }) { index, page -> PdfPage(page, state.pageSize, "${index + 1}/${state.pages.size}") }
        }
    }
    if (state.working) BusyOverlay(state.progressText())
    if (flow.files.isNotEmpty()) ShareViaSheet(flow.files, state.recentApps, state.saveFolder, flow::rememberSharedTo) { flow.files = emptyList() }
}

@Composable
private fun PdfBar(fileName: String, onPreferences: () -> Unit, onBack: () -> Unit) = Row(
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).statusBarsPadding().height(44.dp).padding(start = Space.xs, end = Space.l),
    verticalAlignment = Alignment.CenterVertically,
) {
    AppIconButton(AppIcons.Back, "Back", onBack)
    Icon(ToolIcons.PdfTools, null, Modifier.size(20.dp), tint = Color.Unspecified)
    Text(
        fileName, Modifier.weight(1f).padding(horizontal = Space.s),
        style = MaterialTheme.typography.sheetTitle, maxLines = 1, overflow = TextOverflow.MiddleEllipsis,
    )
    Text("PDF Preferences", Modifier.clickable(role = Role.Button, onClick = onPreferences), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun PdfPage(page: Page, size: PageSize, position: String) = Box {
    val upright = size.widthPt / size.heightPt
    val shape = when {
        size == PageSize.Auto -> page.aspectRatio
        page.aspectRatio > 1 -> 1 / upright
        else -> upright
    }
    AsyncImage(page.processedPath, "Page $position", Modifier.fillMaxWidth().aspectRatio(shape).background(Palette.White), contentScale = ContentScale.Fit)
    PageNumber(position, Modifier.offset((-13).dp, 6.dp))
}
