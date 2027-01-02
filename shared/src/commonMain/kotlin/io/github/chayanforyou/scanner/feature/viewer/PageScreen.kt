package io.github.chayanforyou.scanner.feature.viewer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppTheme
import io.github.chayanforyou.scanner.core.ui.OnEffects
import io.github.chayanforyou.scanner.core.ui.PageNumber
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.RoundIconButton
import io.github.chayanforyou.scanner.core.ui.RoundToolButton
import io.github.chayanforyou.scanner.core.ui.SavedNotice
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.ZoomableImage
import io.github.chayanforyou.scanner.core.ui.picturesOf
import io.github.chayanforyou.scanner.core.ui.rememberGallerySaver
import io.github.chayanforyou.scanner.core.ui.rememberMessages
import io.github.chayanforyou.scanner.domain.model.Page

@Composable
fun PageScreen(
    viewModel: ViewerViewModel,
    startIndex: Int,
    onEdit: (index: Int) -> Unit,
    onToWord: (pageId: String) -> Unit,
    onShare: () -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberMessages(viewModel)
    var saved by remember { mutableStateOf(false) }
    val saveToGallery = rememberGallerySaver { done -> if (done) saved = true else viewModel.send(ViewerEvent.SavingPageFailed) }
    OnEffects(viewModel) { onBack() }

    AppTheme(dark = true) {
        // The pager reads its start page once, so it must not exist before the pages do.
        if (state.pages.isEmpty()) return@AppTheme
        val pager = rememberPagerState(startIndex.coerceIn(state.pages.indices)) { state.pages.size }
        val page = state.pages.getOrNull(pager.currentPage)
        Surface(Modifier.fillMaxSize(), color = Palette.Black, contentColor = MaterialTheme.colorScheme.onBackground) {
            Box {
                HorizontalPager(pager, Modifier.fillMaxSize(), key = { state.pages[it].id }) { index ->
                    ZoomableImage(state.pages[index].processedPath, "Page ${index + 1}", Modifier.fillMaxSize())
                }
                if (saved) SavedNotice { saved = false }
                RoundIconButton(AppIcons.Back, "Back", onBack, Modifier.statusBarsPadding().padding(Space.xs))
                Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                    SnackbarHost(snackbar)
                    PageNumber("${pager.currentPage + 1}/${state.pages.size}", coverAlpha = 0.3f, sidePadding = 13.dp)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 20.dp, bottom = Space.l)) {
                        val slot = Modifier.weight(1f)
                        RoundToolButton(AppIcons.EditPage, "Edit", { onEdit(pager.currentPage) }, slot)
                        RoundToolButton(AppIcons.ToWord, "To Word", { page?.let { onToWord(it.id) } }, slot)
                        RoundToolButton(AppIcons.Save, "Save to Gallery", { saveToGallery(listOfNotNull(picturesOf(state.document?.title.orEmpty(), state.pages).getOrNull(pager.currentPage))) }, slot)
                        RoundToolButton(AppIcons.Share, "Share", onShare, slot)
                    }
                }
            }
        }
    }
}
