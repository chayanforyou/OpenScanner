package io.github.chayanforyou.scanner.feature.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chayanforyou.scanner.core.ui.AppButton
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppTheme
import io.github.chayanforyou.scanner.core.ui.AppTopBar
import io.github.chayanforyou.scanner.core.ui.BusyOverlay
import io.github.chayanforyou.scanner.core.ui.ButtonSize
import io.github.chayanforyou.scanner.core.ui.DeletablePage
import io.github.chayanforyou.scanner.core.ui.DeletePagesDialog
import io.github.chayanforyou.scanner.core.ui.OnEffects
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.ToolButton
import io.github.chayanforyou.scanner.core.ui.ToolSheet
import io.github.chayanforyou.scanner.core.ui.rememberMessages
import io.github.chayanforyou.scanner.core.ui.rememberUnavailableNotice
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.feature.markup.MarkupTool
import kotlinx.coroutines.launch

@Composable
fun PageEditScreen(
    viewModel: ViewerViewModel,
    startIndex: Int,
    onRetake: (pageId: String) -> Unit,
    onCrop: (pageId: String) -> Unit,
    onFilter: (pageId: String) -> Unit,
    onMarkup: (pageId: String, tool: MarkupTool) -> Unit,
    onCollage: () -> Unit,
    onShare: () -> Unit,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberMessages(viewModel)
    val announceUnavailable = rememberUnavailableNotice(snackbar)
    var titling by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    OnEffects(viewModel) { onClose() }

    AppTheme(dark = true) {
        if (state.pages.isEmpty()) return@AppTheme
        val pager = rememberPagerState(startIndex.coerceIn(state.pages.indices)) { state.pages.size }
        val page = state.pages.getOrNull(pager.currentPage)
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column {
                AppTopBar("", onClose, backIcon = AppIcons.Close) {
                    AppButton("Share", onShare, outlined = true, size = ButtonSize.Bar)
                    AppButton("Done", onClose, Modifier.padding(horizontal = Space.m), size = ButtonSize.Bar)
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    HorizontalPager(pager, Modifier.fillMaxSize(), key = { state.pages[it].id }) { index ->
                        DeletablePage(state.pages[index].processedPath, "Page ${index + 1}", { confirmingDelete = true })
                    }
                    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
                }
                ToolSheet {
                    fun onPage(action: (pageId: String) -> Unit) = { page?.let { action(it.id) } ?: Unit }
                    fun markup(icon: ImageVector, name: String, tool: MarkupTool) = EditTool(icon, name, onPage { onMarkup(it, tool) })
                    fun notBuilt(icon: ImageVector, name: String) = EditTool(icon, name) { announceUnavailable(name) }
                    EditTools(
                        listOf(
                            EditGroup(
                                "Images",
                                listOf(
                                    EditTool(AppIcons.Crop, "Crop", onPage(onCrop)),
                                    EditTool(AppIcons.Filter, "Filter", onPage(onFilter)),
                                    markup(AppIcons.TextScan, "Edit Text", MarkupTool.Reword),
                                    markup(AppIcons.Eraser, "Smart Erase", MarkupTool.Erase),
                                    EditTool(AppIcons.Retake, "Retake", onPage(onRetake)),
                                ),
                            ),
                            EditGroup(
                                "Markup",
                                listOf(
                                    markup(AppIcons.Sign, "Sign", MarkupTool.Sign),
                                    markup(AppIcons.AddText, "Add Text", MarkupTool.Text),
                                    markup(AppIcons.Brush, "Brush", MarkupTool.Brush),
                                    markup(AppIcons.Mosaic, "Mosaic", MarkupTool.Mosaic),
                                    markup(AppIcons.Watermark, "Add Watermark", MarkupTool.Watermark),
                                ),
                            ),
                            EditGroup(
                                "Page",
                                listOf(
                                    EditTool(AppIcons.RotateRight, "Right", onPage { viewModel.send(ViewerEvent.RotatePage(it)) }),
                                    EditTool(AppIcons.Collage, "Collage", onCollage),
                                    EditTool(AppIcons.PageTitle, "Page Title") { titling = true },
                                ),
                            ),
                        ),
                    )
                }
            }
            state.busy?.let { BusyOverlay(it) }
            if (titling && page != null) PageTitleSheet(
                page.title, page.note, onSave = { title, note -> titling = false; viewModel.send(ViewerEvent.TitlePage(page.id, title, note)) }, onClose = { titling = false },
            )
        }
        if (confirmingDelete && page != null) {
            DeletePagesDialog(count = 1, state.pages.size, { viewModel.send(ViewerEvent.DeletePage(page.id)) }, { confirmingDelete = false })
        }
    }
}

private class EditTool(val icon: ImageVector, val name: String, val onClick: () -> Unit)

private class EditGroup(val name: String, val tools: List<EditTool>)

/** All groups share one scrolling row. A tab jumps to its group, and scrolling moves the mark to the group in sight. */
@Composable
private fun EditTools(groups: List<EditGroup>) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val row = rememberLazyListState()
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    val starts = groups.runningFold(0) { start, group -> start + group.tools.size }
    LaunchedEffect(row) {
        snapshotFlow { row.isScrollInProgress to row.firstVisibleItemIndex }.collect { (scrolling, first) ->
            if (scrolling) chosen = starts.indexOfLast { it <= first }.coerceIn(groups.indices)
        }
    }
    Row(Modifier.padding(start = Space.s, top = 14.dp)) {
        groups.forEachIndexed { index, group ->
            val on = index == chosen
            Column(
                Modifier.selectable(on, role = Role.Tab) {
                    scope.launch {
                        row.animateScrollToItem(starts[index])
                        chosen = index
                    }
                }.padding(horizontal = Space.s),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    group.name, color = if (on) scheme.primary else scheme.onSurfaceVariant,
                    style = if (on) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                )
                Box(Modifier.padding(top = 3.dp).size(16.dp, 2.dp).background(if (on) scheme.primary else Color.Transparent, CircleShape))
            }
        }
    }
    LazyRow(Modifier.fillMaxWidth().padding(top = 7.dp).height(68.dp), row, contentPadding = PaddingValues(horizontal = Space.s)) {
        itemsIndexed(groups.flatMap { it.tools }) { index, tool ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (index > 0 && index in starts) VerticalDivider(Modifier.height(32.dp), color = scheme.outlineVariant)
                ToolButton(tool.icon, tool.name, tool.onClick, Modifier.width(62.dp), maxLines = 2)
            }
        }
    }
}
