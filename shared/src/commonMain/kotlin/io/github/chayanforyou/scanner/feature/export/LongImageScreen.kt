package io.github.chayanforyou.scanner.feature.export

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.chayanforyou.scanner.core.ui.AppButton
import io.github.chayanforyou.scanner.core.ui.AppTopBar
import io.github.chayanforyou.scanner.core.ui.BusyOverlay
import io.github.chayanforyou.scanner.core.ui.ButtonSize
import io.github.chayanforyou.scanner.core.ui.OnEffects
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.rememberMessages
import io.github.chayanforyou.scanner.domain.model.ExportFormat

@Composable
fun LongImageScreen(viewModel: ExportViewModel, onSaved: (documentId: String) -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    val snackbar = rememberMessages(viewModel)
    val flow = remember(viewModel) { ShareFlow(viewModel) }

    OnEffects(viewModel) { effect ->
        when (effect) {
            is ExportEffect.Deliver -> flow.deliver(effect.files)
            is ExportEffect.SavedAsNew -> onSaved(effect.documentId)
        }
    }

    Scaffold(
        topBar = { AppTopBar(viewModel.longImageTitle, onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().background(scheme.surfaceContainer).navigationBarsPadding().padding(horizontal = Space.l, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                val ready = state.pages.isNotEmpty() && !state.working
                AppButton("Share", { flow.start(ExportFormat.LongImage) }, Modifier.weight(1f), outlined = true, enabled = ready, size = ButtonSize.Step, color = scheme.primary)
                AppButton("Save as New", { viewModel.send(ExportEvent.SaveLongImage(viewModel.longImageTitle)) }, Modifier.weight(1f), enabled = ready, size = ButtonSize.Step)
            }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(5.dp)) {
            items(state.pages, key = { it.id }) { page ->
                AsyncImage(page.processedPath, null, Modifier.fillMaxWidth().aspectRatio(page.aspectRatio), contentScale = ContentScale.FillBounds)
            }
        }
    }
    if (state.working) BusyOverlay("Joining the pages…")
    if (flow.files.isNotEmpty()) ShareViaSheet(flow.files, state.recentApps, state.saveFolder, flow::rememberSharedTo) { flow.files = emptyList() }
}
