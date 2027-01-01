package io.github.chayanforyou.scanner.feature.enhance

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.chayanforyou.scanner.core.ui.AcceptButton
import io.github.chayanforyou.scanner.core.ui.AppButton
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppTheme
import io.github.chayanforyou.scanner.core.ui.AppTopBar
import io.github.chayanforyou.scanner.core.ui.BackAction
import io.github.chayanforyou.scanner.core.ui.BusyOverlay
import io.github.chayanforyou.scanner.core.ui.ButtonSize
import io.github.chayanforyou.scanner.core.ui.CompareButton
import io.github.chayanforyou.scanner.core.ui.ConfirmDialog
import io.github.chayanforyou.scanner.core.ui.DeletablePage
import io.github.chayanforyou.scanner.core.ui.DeletePagesDialog
import io.github.chayanforyou.scanner.core.ui.DiscardScansDialog
import io.github.chayanforyou.scanner.core.ui.FilterChoice
import io.github.chayanforyou.scanner.core.ui.FilterIconTile
import io.github.chayanforyou.scanner.core.ui.PageLoader
import io.github.chayanforyou.scanner.core.ui.PageStepper
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.ProgressOverlay
import io.github.chayanforyou.scanner.core.ui.RenameDocumentDialog
import io.github.chayanforyou.scanner.core.ui.ScanSweep
import io.github.chayanforyou.scanner.core.ui.SheetTitleBar
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.ToolButton
import io.github.chayanforyou.scanner.core.ui.ToolSheet
import io.github.chayanforyou.scanner.core.ui.UnsavedChangesDialog
import io.github.chayanforyou.scanner.core.ui.ZoomState
import io.github.chayanforyou.scanner.core.ui.choice
import io.github.chayanforyou.scanner.core.ui.dashedBorder
import io.github.chayanforyou.scanner.core.ui.fadingSides
import io.github.chayanforyou.scanner.core.ui.toneFilter
import io.github.chayanforyou.scanner.core.ui.zoomGestures
import io.github.chayanforyou.scanner.core.ui.zoomed
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.ScanFilter
import io.github.chayanforyou.scanner.feature.camera.ScanMode
import io.github.chayanforyou.scanner.feature.text.LanguageButton
import io.github.chayanforyou.scanner.feature.text.LanguagePanel
import kotlin.math.abs
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val DOUBLE_TAP_SCALE = 2.2f
private const val SWEEP_MILLIS = 770

@Composable
fun EnhanceScreen(
    viewModel: EnhanceViewModel,
    afterImport: Boolean,
    fromCamera: Boolean,
    mode: ScanMode,
    onAdd: () -> Unit,
    onImportImages: () -> Unit,
    onRetake: (pageId: String) -> Unit,
    onCrop: (pageId: String) -> Unit,
    onExtractText: (pageId: String) -> Unit,
    onSign: (pageId: String) -> Unit,
    onSaved: (pageIds: List<String>) -> Unit,
    onDiscarded: () -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val send = viewModel::send
    val snackbar = remember { SnackbarHostState() }
    val addsPages = afterImport && fromCamera && mode == ScanMode.Document
    val pager = rememberPagerState { if (addsPages && state.items.isNotEmpty()) state.items.size + 1 else state.items.size }
    val onAddCard = addsPages && state.items.isNotEmpty() && pager.currentPage >= state.items.size
    val density = LocalDensity.current
    var controlsHeight by remember { mutableStateOf(47.dp) }
    val zoom = remember(state.item?.page?.id, state.item?.look?.filter, state.item?.page?.edits?.quarterTurns) { ZoomState() }
    LaunchedEffect(zoom.zoomed) { if (zoom.zoomed) send(EnhanceEvent.ZoomedIn) }
    LaunchedEffect(Unit) { if (!afterImport || mode == ScanMode.Text) send(EnhanceEvent.Revealed) }
    var showingOriginal by remember { mutableStateOf(false) }
    var adjustingTone by remember { mutableStateOf(false) }
    var managingPages by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var choosingLanguages by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var confirmingLeave by remember { mutableStateOf(false) }
    var discarding by remember { mutableStateOf(false) }
    val leave = {
        if (state.busyMessage == null && state.importing == null && !discarding) {
            if (state.items.isNotEmpty() && (afterImport || state.hasUnsavedLooks)) confirmingLeave = true else onBack()
        }
    }
    BackAction(onBack = leave)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is EnhanceEffect.Saved -> onSaved(effect.pageIds)
                is EnhanceEffect.ShowPage -> {
                    snapshotFlow { state.items.size }.first { it > effect.index }
                    pager.scrollToPage(effect.index)
                }
                EnhanceEffect.NoPagesLeft -> if (discarding) onDiscarded() else onBack()
                is EnhanceEffect.Message -> snackbar.showSnackbar(effect.text)
            }
        }
    }
    // A new page takes the place of the card that adds it, so the same index can turn into a page.
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage.takeIf { it in state.items.indices } }.filterNotNull().collect { send(EnhanceEvent.PageShown(it)) } }

    AppTheme(dark = true) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column {
                if (mode == ScanMode.Text) {
                    Box {
                        AppTopBar("", leave, background = MaterialTheme.colorScheme.background)
                        LanguageButton(state.languages, { choosingLanguages = true }, Modifier.align(Alignment.BottomCenter))
                    }
                } else if (afterImport) {
                    AppTopBar(state.title, leave, onRename = { renaming = true }, background = MaterialTheme.colorScheme.background) {
                        if (addsPages) TextButton(onAdd) { Text("Add", style = MaterialTheme.typography.bodyLarge) }
                    }
                } else {
                    Spacer(Modifier.statusBarsPadding())
                }
                Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                    HorizontalPager(
                        pager, Modifier.fillMaxSize(),
                        // A zoomed page also covers the room of the controls, which hide then.
                        contentPadding = when {
                            addsPages -> PaddingValues(start = 40.dp, top = Space.m, end = 40.dp, bottom = controlsHeight + 10.dp)
                            afterImport -> PaddingValues(start = 34.dp, end = 34.dp, bottom = controlsHeight)
                            else -> PaddingValues(bottom = controlsHeight)
                        },
                        userScrollEnabled = !zoom.zoomed,
                        key = { state.items.getOrNull(it)?.page?.id ?: ADD_CARD_KEY },
                    ) { index ->
                        val side = if (addsPages) Modifier.recedingFrom(pager, index) else Modifier
                        if (index >= state.items.size) {
                            AddPageCard(onAdd, side.fillMaxSize())
                            return@HorizontalPager
                        }
                        val current = index == pager.currentPage
                        Box(side.fillMaxSize().alpha(if (current || !zoom.zoomed) 1f else 0f).then(if (current) Modifier.zoomGestures(zoom, DOUBLE_TAP_SCALE) else Modifier)) {
                            PagePreview(
                                state.items[index], state, showingOriginal,
                                current = current,
                                revealing = current && afterImport && !state.revealed,
                                deletable = !zoom.zoomed,
                                margin = if (addsPages) 10.dp else Space.l,
                                onRevealed = { send(EnhanceEvent.Revealed) },
                                onDelete = { confirmingDelete = true },
                                modifier = if (current) Modifier.zoomed(zoom) else Modifier,
                            )
                        }
                    }
                    Column(Modifier.align(Alignment.BottomCenter)) {
                        SnackbarHost(snackbar)
                        if (!zoom.zoomed) Box(Modifier.onSizeChanged { controlsHeight = with(density) { it.height.toDp() } }) {
                            state.item?.takeIf { adjustingTone && !afterImport }?.let { item ->
                                ToneCard(item.look, send, { adjustingTone = false }, Modifier.padding(horizontal = Space.m).padding(bottom = Space.m))
                            } ?: PreviewControls(
                                pager, state.items.size.coerceAtLeast(1),
                                showStepper = afterImport || state.items.size > 1,
                                hasAddCard = addsPages,
                                stepperOnly = adjustingTone,
                                changesLook = mode != ScanMode.Text,
                                onApplyToAll = { send(EnhanceEvent.ApplyToAll) },
                                onShowOriginal = { showingOriginal = it },
                            )
                        }
                    }
                }
                ToolSheet(if (onAddCard) Modifier.disabledCover() else Modifier) {
                    val item = state.item
                    if (!mode.readsText) FilterStrip(
                        state, showIcons = fromCamera && mode == ScanMode.Document, Modifier.padding(top = if (afterImport) 10.dp else 22.dp, bottom = Space.l),
                        onChoose = { send(EnhanceEvent.FilterChosen(it)) },
                        onAdjust = { adjustingTone = !adjustingTone },
                    )
                    if (afterImport) {
                        ImportTools(state, send, onImportImages, onRetake.takeIf { fromCamera }, onCrop, onExtractText, onSign, allTools = mode == ScanMode.Document, onManagePages = { managingPages = true })
                    } else {
                        SheetTitleBar("Filter", leave, { send(EnhanceEvent.Save) }, acceptEnabled = item != null)
                    }
                }
            }
            state.item?.takeIf { adjustingTone && afterImport }?.let { item ->
                Box(contentAlignment = Alignment.BottomCenter) {
                    key(item.page.id) { TonePanel(item.look, send, onClose = { adjustingTone = false }) }
                }
            }
            if (managingPages) {
                ManagePagesPanel(state, send, onClose = { managingPages = false })
            }
            if (choosingLanguages) {
                LanguagePanel(state.languages, "OK", { choosingLanguages = false; send(EnhanceEvent.LanguagesChosen(it)) }, { choosingLanguages = false })
            }
            state.busyMessage?.let { BusyOverlay(it, delayMillis = 500) }
            state.importing?.let { ProgressOverlay(it.done, it.total) }
        }
        if (renaming) RenameDocumentDialog(state.title, { send(EnhanceEvent.Rename(it)) }, { renaming = false })
        if (confirmingLeave) {
            val dismiss = { confirmingLeave = false }
            val discard = {
                discarding = true
                send(EnhanceEvent.DeletePages(state.items.mapTo(mutableSetOf()) { it.page.id }))
            }
            when {
                !afterImport -> UnsavedChangesDialog(onBack, dismiss)
                !fromCamera -> ConfirmDialog("Note", "Images not saved yet. Do you want to discard images?", "Discard", discard, dismiss)
                // The document was there before these pages, and it stays.
                state.documentPageCount > state.items.size -> DiscardScansDialog(discard, dismiss)
                else -> ConfirmDialog("Unsaved Document", "Leaving without saving will discard your document. Continue?", "Leave", discard, dismiss)
            }
        }
        if (confirmingDelete) {
            DeletePagesDialog(
                count = 1, state.documentPageCount,
                { state.item?.let { send(EnhanceEvent.DeletePages(setOf(it.page.id))) } }, { confirmingDelete = false },
            )
        }
    }
}

private const val ADD_CARD_KEY = "add"
private const val SIDE_SCALE = 0.9f
private const val SIDE_ALPHA = 0.5f

/** Pages beside the one in the middle are smaller and fainter. */
private fun Modifier.recedingFrom(pager: PagerState, index: Int) = graphicsLayer {
    val distance = abs(pager.currentPage - index + pager.currentPageOffsetFraction).coerceAtMost(1f)
    scaleX = lerp(1f, SIDE_SCALE, distance)
    scaleY = scaleX
    alpha = lerp(1f, SIDE_ALPHA, distance)
}

@Composable
private fun AddPageCard(onAdd: () -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.dashedBorder(scheme.onBackground.copy(alpha = 0.8f)).clickable(role = Role.Button, onClick = onAdd),
        Arrangement.spacedBy(Space.s, Alignment.CenterVertically), Alignment.CenterHorizontally,
    ) {
        Icon(AppIcons.AddPage, null, Modifier.size(48.dp), tint = scheme.primary)
        Box(Modifier.size(85.dp, 27.dp).background(scheme.primary.copy(alpha = 0.12f), MaterialTheme.shapes.small), contentAlignment = Alignment.Center) {
            Text("Add Page", color = scheme.primary, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
        }
    }
}

/** Dims what it lies on and keeps touches from it. */
private fun Modifier.disabledCover() = clearAndSetSemantics {}.alpha(0.3f).pointerInput(Unit) {
    awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
}

@Composable
private fun PagePreview(
    item: EnhanceItem,
    state: EnhanceState,
    showingOriginal: Boolean,
    current: Boolean,
    revealing: Boolean,
    deletable: Boolean,
    margin: Dp,
    onRevealed: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shownFilter = if (showingOriginal) ScanFilter.Original else item.look.filter
    val ready = state.previews[PreviewKey(item.page.id, shownFilter, if (showingOriginal) 0 else item.look.details)]?.let {
        ShownPreview(it, item.page.edits.quarterTurns, if (showingOriginal) null else toneFilter(item.look.brightness, item.look.contrast))
    }
    // Until the new look is ready the page keeps the one before, so nothing flashes empty.
    var last by remember { mutableStateOf(ShownPreview(item.page.processedPath, item.page.edits.quarterTurns)) }
    LaunchedEffect(ready) { if (ready != null) last = ready }

    val cropped = state.previews[PreviewKey(item.page.id, ScanFilter.Original)]
    var swept by remember { mutableFloatStateOf(0f) }
    if (revealing) {
        LaunchedEffect(cropped != null) {
            if (cropped != null) animate(0f, 1f, animationSpec = tween(SWEEP_MILLIS, easing = LinearEasing)) { value, _ -> swept = value }
        }
        LaunchedEffect(swept == 1f && ready != null) { if (swept == 1f && ready != null) onRevealed() }
    }

    val shown = if (revealing) ShownPreview(cropped ?: item.page.originalPath, item.page.edits.quarterTurns) else ready ?: last
    val sweeping = revealing && cropped != null && swept < 1f
    DeletablePage(
        path = shown.path,
        description = "Page preview",
        onDelete = onDelete,
        modifier = modifier,
        colorFilter = shown.tone,
        deletable = deletable,
        quarterTurns = shown.quarterTurns,
        margin = margin,
    ) {
        PageLoader(loading = current && (ready == null || swept == 1f && revealing) && !sweeping, atOnce = revealing && swept == 1f)
        if (sweeping) ScanSweep { swept }
    }
}

private data class ShownPreview(val path: String, val quarterTurns: Int, val tone: ColorFilter? = null)

@Composable
private fun PreviewControls(
    pager: PagerState,
    pageCount: Int,
    showStepper: Boolean,
    hasAddCard: Boolean,
    stepperOnly: Boolean,
    changesLook: Boolean,
    onApplyToAll: () -> Unit,
    onShowOriginal: (Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    fun showPage(index: Int) = scope.launch { pager.animateScrollToPage(index) }
    Row(
        Modifier.fillMaxWidth().padding(start = Space.l, end = Space.l, bottom = Space.l).heightIn(min = 31.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp, if (stepperOnly || !changesLook) Alignment.CenterHorizontally else Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (pageCount > 1 && !stepperOnly && changesLook) {
            AppButton("Use on all", onApplyToAll, outlined = true, size = ButtonSize.Bar)
            Spacer(Modifier.weight(1f))
        }
        if (showStepper) {
            PageStepper(pager.currentPage, pageCount, { showPage(it) }, endsInCard = hasAddCard)
        }
        if (!stepperOnly && changesLook) Box(if (pager.currentPage >= pageCount) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier) { CompareButton(onShowOriginal) }
    }
}

@Composable
private fun ImportTools(
    state: EnhanceState,
    send: (EnhanceEvent) -> Unit,
    onImportImages: () -> Unit,
    onRetake: ((pageId: String) -> Unit)?,
    onCrop: (pageId: String) -> Unit,
    onExtractText: (pageId: String) -> Unit,
    onSign: (pageId: String) -> Unit,
    allTools: Boolean,
    onManagePages: () -> Unit,
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    val scroll = rememberScrollState()
    // Other screens read the stored page, so a turn still being stored has to end first.
    var waitingScreen by remember { mutableStateOf<((pageId: String) -> Unit)?>(null) }
    LaunchedEffect(waitingScreen, state.turning) {
        val open = waitingScreen
        if (open != null && !state.turning) {
            waitingScreen = null
            state.item?.let { open(it.page.id) }
        }
    }
    Row(Modifier.fillMaxWidth().height(if (allTools) 67.dp else 56.dp).padding(start = if (allTools) Space.m else Space.l, end = Space.l)) {
        Row(Modifier.weight(1f).then(if (allTools) Modifier.fadingSides(scroll).horizontalScroll(scroll) else Modifier)) {
            val slot = if (allTools) Modifier.width(68.dp) else Modifier.weight(1f)
            val hasPage = state.item != null
            if (onRetake == null) {
                ToolButton(AppIcons.Images, "Import", onImportImages, slot)
            } else {
                ToolButton(AppIcons.Retake, "Retake", { state.item?.let { onRetake(it.page.id) } }, slot, hasPage)
            }
            ToolButton(AppIcons.RotateLeft, "Left", { send(EnhanceEvent.TurnShownPage(quarterTurns = -1)) }, slot, hasPage)
            ToolButton(AppIcons.Crop, "Crop", { waitingScreen = onCrop }, slot, hasPage)
            if (!allTools) return@Row
            ToolButton(AppIcons.TextScan, "Extract Text", { waitingScreen = onExtractText }, slot, hasPage)
            ToolButton(AppIcons.Sign, "Sign", { waitingScreen = onSign }, slot, hasPage)
            ToolButton(AppIcons.ManagePages, "Manage Pages", onManagePages, slot, hasPage, maxLines = 2)
        }
        AcceptButton(
            "Save", { send(EnhanceEvent.Save) },
            Modifier.align(Alignment.CenterVertically).padding(start = Space.xs), enabled = state.item != null,
        )
    }
}

/** Choosing the selected filter again opens its tone sliders. */
@Composable
private fun FilterStrip(
    state: EnhanceState,
    showIcons: Boolean,
    modifier: Modifier,
    onChoose: (ScanFilter) -> Unit,
    onAdjust: () -> Unit,
) {
    val item = state.item
    val list = rememberLazyListState()
    // The end of the filter before stays in sight, which shows that the strip goes on to both sides.
    val peek = with(LocalDensity.current) { if (showIcons) 12.dp.roundToPx() else 0 }
    LaunchedEffect(item?.page?.id) { item?.let { list.scrollToItem(it.look.filter.choice().ordinal, -peek) } }
    LazyRow(
        modifier.fillMaxWidth().height(if (showIcons) 80.dp else 60.dp), list,
        contentPadding = PaddingValues(horizontal = Space.l), horizontalArrangement = Arrangement.spacedBy(if (showIcons) Space.m else Space.s),
    ) {
        items(FilterChoice.entries, key = { it.name }) { choice ->
            val filter = choice.filter
            val chosen = filter == item?.look?.filter
            val onClick = { if (chosen) onAdjust() else onChoose(filter) }
            if (showIcons) {
                FilterIconTile(choice, chosen, onClick)
            } else {
                val thumbnail = item?.let { state.thumbnails[PreviewKey(it.page.id, filter)] }
                FilterTile(choice.label, thumbnail, chosen, onClick)
            }
        }
    }
}

@Composable
private fun FilterTile(label: String, thumbnail: String?, chosen: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val labelColor by animateColorAsState(if (chosen) scheme.primary else Palette.Black.copy(alpha = 0.5f))
    val shape = MaterialTheme.shapes.small
    Box(
        Modifier.size(60.dp).clip(shape).background(scheme.secondaryContainer)
            .then(if (chosen) Modifier.border(1.dp, scheme.primary, shape) else Modifier)
            .selectable(chosen, role = Role.RadioButton, onClick = onClick),
    ) {
        if (thumbnail == null) {
            Box(Modifier.fillMaxWidth().height(40.dp).background(Palette.Grey1), contentAlignment = Alignment.Center) {
                Icon(AppIcons.Images, null, tint = Palette.Grey3)
            }
        }
        AsyncImage(thumbnail, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
        AnimatedVisibility(chosen, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxWidth().height(40.dp).background(scheme.primary.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                Icon(AppIcons.Tone, "Adjust", tint = scheme.primary)
            }
        }
        Text(
            label,
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(20.dp)
                .background(labelColor).wrapContentHeight(),
            color = Palette.White, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}
