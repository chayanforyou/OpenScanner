package io.github.chayanforyou.scanner.feature.pdftools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chayanforyou.scanner.core.common.count
import io.github.chayanforyou.scanner.core.ui.AppTopBar
import io.github.chayanforyou.scanner.core.ui.BottomButton
import io.github.chayanforyou.scanner.core.ui.BusyOverlay
import io.github.chayanforyou.scanner.core.ui.OnEffects
import io.github.chayanforyou.scanner.core.ui.SelectablePageTile
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.rememberMessages

@Composable
fun ExtractScreen(viewModel: ExtractViewModel, onExtracted: (documentId: String) -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberMessages(viewModel)
    OnEffects(viewModel) { onExtracted(it.documentId) }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = { AppTopBar("Select Pages", onBack) },
        bottomBar = {
            BottomButton(
                if (state.chosen.isEmpty()) "Extract" else "Extract ${count(state.chosen.size, "page")}",
                { viewModel.send(ExtractEvent.Extract) }, enabled = state.chosen.isNotEmpty(),
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            GridCells.Fixed(2), Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(Space.l),
            horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.l),
        ) {
            itemsIndexed(state.pages, key = { _, page -> page.id }) { index, page ->
                Box(Modifier.clickable { viewModel.send(ExtractEvent.PageToggled(page.id)) }) {
                    SelectablePageTile(page, index, selected = page.id in state.chosen, ContentScale.Crop)
                }
            }
        }
    }
    if (state.working) BusyOverlay("Copying pages…", delayMillis = 300)
}
