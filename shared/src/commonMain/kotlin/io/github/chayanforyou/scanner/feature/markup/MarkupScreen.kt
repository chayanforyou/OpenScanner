package io.github.chayanforyou.scanner.feature.markup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chayanforyou.scanner.core.common.formatNumericDate
import io.github.chayanforyou.scanner.core.ui.AcceptButton
import io.github.chayanforyou.scanner.core.ui.AppIconButton
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppTheme
import io.github.chayanforyou.scanner.core.ui.AppTopBar
import io.github.chayanforyou.scanner.core.ui.BackAction
import io.github.chayanforyou.scanner.core.ui.BusyOverlay
import io.github.chayanforyou.scanner.core.ui.CompareButton
import io.github.chayanforyou.scanner.core.ui.OnEffects
import io.github.chayanforyou.scanner.core.ui.PageChip
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.SheetTitleBar
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.ToolButton
import io.github.chayanforyou.scanner.core.ui.ToolSheet
import io.github.chayanforyou.scanner.core.ui.UnsavedChangesDialog
import io.github.chayanforyou.scanner.core.ui.ZoomState
import io.github.chayanforyou.scanner.core.ui.heightToWidth
import io.github.chayanforyou.scanner.core.ui.pinchZoom
import io.github.chayanforyou.scanner.core.ui.rememberMessages
import io.github.chayanforyou.scanner.core.ui.rememberSetting
import io.github.chayanforyou.scanner.core.ui.zoomed
import io.github.chayanforyou.scanner.domain.model.MarkFrame
import io.github.chayanforyou.scanner.domain.model.MarkPoint
import io.github.chayanforyou.scanner.domain.model.PlacedMark
import io.github.chayanforyou.scanner.domain.model.Signature
import io.github.chayanforyou.scanner.domain.model.SignatureMark
import io.github.chayanforyou.scanner.domain.model.TextMark
import kotlin.math.abs
import kotlin.time.Clock

private const val THICKEST_LINE = 0.06f
private const val WIDEST_TEXT = 0.9f

@Composable
fun MarkupScreen(viewModel: MarkupViewModel, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberMessages(viewModel)
    var confirmingLeave by remember { mutableStateOf(false) }
    OnEffects(viewModel) { onClose() }
    val leave = { if (state.changed) confirmingLeave = true else onClose() }
    val save = { if (state.changed) viewModel.send(MarkupEvent.Save) else onClose() }

    AppTheme(dark = true) {
        BackAction(onBack = leave)
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box {
                when (state.tool) {
                    MarkupTool.Sign -> SignTool(state, viewModel::send, leave, save)
                    MarkupTool.Brush, MarkupTool.Mosaic, MarkupTool.Erase -> PenTool(state, viewModel::send, leave, save)
                    MarkupTool.Reword -> RewordTool(state, viewModel::send, leave, save)
                    MarkupTool.Text -> TextTool(state, viewModel::send, leave, save)
                    MarkupTool.Watermark -> WatermarkTool(state, viewModel::send, leave, save)
                }
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
            }
            if (state.saving) BusyOverlay("Saving…", blocksBack = true)
        }
        if (confirmingLeave) UnsavedChangesDialog(onClose, { confirmingLeave = false })
    }
}

private fun textFrame(texts: TextMeasurer, text: String, center: MarkPoint, lineHeight: Float, degrees: Float = 0f): MarkFrame {
    val height = lineHeight * (text.count { it == '\n' } + 1)
    val width = height / texts.heightToWidth(text)
    val shrink = (WIDEST_TEXT / width).coerceAtMost(1f)
    return MarkFrame(center, width * shrink, height * shrink, degrees)
}

/** Keeps place and letter size when the wording changes. */
private fun TextMark.reworded(texts: TextMeasurer, text: String): TextMark =
    copy(text = text, frame = textFrame(texts, text, frame.center, frame.height / (this.text.count { it == '\n' } + 1), frame.degrees))

private fun MarkedPage.center() = MarkPoint(0.5f, 0.5f / page.aspectRatio)

private fun LazyListState.pageInSight(): Int = layoutInfo.run {
    val middle = (viewportStartOffset + viewportEndOffset) / 2
    visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - middle) }?.index ?: 0
}

@Composable
private fun SignTool(state: MarkupState, send: (MarkupEvent) -> Unit, onLeave: () -> Unit, onSave: () -> Unit) {
    val list = rememberLazyListState()
    val texts = rememberTextMeasurer()
    var choosing by remember { mutableStateOf(false) }
    var signing by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var rewording by remember { mutableStateOf(false) }
    fun place(create: (MarkedPage) -> PlacedMark) {
        val page = state.pages.getOrNull(list.pageInSight()) ?: return
        send(MarkupEvent.MarkAdded(page.page.id, create(page)))
        choosing = false
    }
    fun place(signature: Signature) = place { SignatureMark(signature, MarkFrame(it.center(), 0.3f, 0.3f / signature.aspectRatio)) }

    Column(Modifier.fillMaxSize()) {
        AppTopBar(state.title, onLeave)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), list, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            itemsIndexed(state.pages, key = { _, it -> it.page.id }) { index, marked ->
                Box {
                    MarkupPage(
                        marked, state.tool, Modifier.fillMaxWidth(),
                        selectedIndex = state.selected?.takeIf { it.pageId == marked.page.id }?.index,
                        frameActions = FrameActions(
                            onChange = { send(MarkupEvent.SelectedChanged(it)) },
                            onRemove = { editing = false; send(MarkupEvent.SelectedRemoved) },
                            onEdit = { editing = true },
                        ),
                        onTap = { _, hit ->
                            editing = false
                            send(MarkupEvent.MarkSelected(hit?.let { MarkPlace(marked.page.id, it) }))
                        },
                    )
                    PageChip(Modifier.offset(10.dp, 14.dp), height = 22.dp) {
                        Text("${index + 1}/${state.pages.size}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        val selected = state.selectedMark
        when {
            editing && selected != null -> MarkPanel(
                selected, { send(MarkupEvent.SelectedChanged(it)) }, onEditText = { rewording = true },
                onApplyToAll = { send(MarkupEvent.SelectedCopiedToAllPages) }.takeIf { state.pages.size > 1 }, onClose = { editing = false },
            )
            choosing -> SignatureSheet(
                state.signatures, onUse = ::place, onDraw = { signing = true }, onForget = { send(MarkupEvent.SignatureForgotten(it)) }, onClose = { choosing = false },
            )
            else -> ToolSheet {
                Row(Modifier.fillMaxWidth().padding(end = Space.l), verticalAlignment = Alignment.CenterVertically) {
                    ToolButton(AppIcons.Sign, "Signature", { choosing = true }, Modifier.weight(1f))
                    ToolButton(AppIcons.Calendar, "Date", {
                        val today = formatNumericDate(Clock.System.now().toEpochMilliseconds())
                        place { TextMark(today, Palette.Black.toArgb(), textFrame(texts, today, it.center(), 0.045f)) }
                    }, Modifier.weight(1f))
                    AcceptButton("Save", onSave, Modifier.padding(start = Space.l), enabled = state.changed)
                }
            }
        }
    }
    if (signing) SignaturePad(
        onDone = { signing = false; send(MarkupEvent.SignatureAdded(it)); place(it) },
        onCancel = { signing = false },
    )
    RewordEntry(state, send, texts, rewording) { rewording = false }
}

@Composable
private fun RewordEntry(state: MarkupState, send: (MarkupEvent) -> Unit, texts: TextMeasurer, open: Boolean, title: String? = null, onClose: () -> Unit) {
    val mark = state.selectedMark as? TextMark
    if (open && mark != null) TextEntry(
        mark.text, "Enter text to insert", title,
        onConfirm = { send(MarkupEvent.SelectedChanged(mark.reworded(texts, it))); onClose() }, onCancel = onClose,
    )
}

/** One page above the controls of a tool. */
@Composable
private fun PageTool(
    title: String,
    onLeave: () -> Unit,
    onSave: () -> Unit,
    page: @Composable () -> Unit,
    floating: @Composable () -> Unit = {},
    controls: @Composable () -> Unit,
) = Column(Modifier.fillMaxSize()) {
    Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().statusBarsPadding().padding(Space.l), contentAlignment = Alignment.Center) { page() }
    floating()
    ToolSheet {
        controls()
        SheetTitleBar(title, onLeave, onSave, acceptEnabled = true)
    }
}

@Composable
private fun PenTool(state: MarkupState, send: (MarkupEvent) -> Unit, onLeave: () -> Unit, onSave: () -> Unit) {
    val hasColor = state.tool == MarkupTool.Brush
    var ink by if (hasColor) rememberSetting({ it.brush ?: FirstBrush }) { settings, ink -> settings.copy(brush = ink) }
    else rememberSetting({ FirstBrush.copy(size = it.smartEraseSize) }) { settings, ink -> settings.copy(smartEraseSize = ink.size) }
    var eraserSize by rememberSetting({ it.eraserSize }) { settings, size -> settings.copy(eraserSize = size) }
    var erasing by remember { mutableStateOf(false) }
    var showsSettings by remember { mutableStateOf(false) }
    var showsMarks by remember { mutableStateOf(true) }
    val zoom = remember { ZoomState() }
    val canErase = state.drawnLines > 0
    val marked = state.pages.firstOrNull() ?: return
    val pen = if (erasing && canErase) Pen(eraserSize * THICKEST_LINE, erases = true) else Pen((ink.size * THICKEST_LINE).coerceAtLeast(0.002f), if (hasColor) ink.drawnColor else Palette.Black.toArgb())

    PageTool(
        state.tool.title, onLeave, onSave,
        page = {
            Box(Modifier.fillMaxSize().pinchZoom(zoom, oneFingerPans = false), contentAlignment = Alignment.Center) {
                MarkupPage(
                    marked, state.tool, Modifier.zoomed(zoom), showsMarks = showsMarks, pen = pen, continuesDrawing = canErase,
                    onLine = { showsSettings = false; send(MarkupEvent.LineDrawn(marked.page.id, it)) },
                )
            }
        },
        floating = {
            Row(Modifier.fillMaxWidth().padding(start = Space.l, end = Space.l, bottom = Space.m), horizontalArrangement = Arrangement.SpaceBetween) {
                if (state.drawnLines > 0 || state.undoneLines.isNotEmpty()) {
                    PageChip(height = 30.dp) {
                        AppIconButton(AppIcons.Undo, "Undo", { send(MarkupEvent.LineUndone) }, Modifier.size(30.dp), state.drawnLines > 0)
                        AppIconButton(AppIcons.Redo, "Redo", { send(MarkupEvent.LineRedone) }, Modifier.size(30.dp), state.undoneLines.isNotEmpty())
                    }
                    CompareButton { showsMarks = !it }
                }
            }
        },
    ) {
        if (showsSettings) {
            BackAction { showsSettings = false }
            if (erasing) EraserPanel(eraserSize) { eraserSize = it.coerceAtLeast(0.05f) } else InkPanel(ink, { ink = it }, hasColor)
            PanelDivider()
        }
        fun use(eraser: Boolean) {
            showsSettings = if (erasing == eraser) !showsSettings else false
            erasing = eraser
        }
        Row(Modifier.fillMaxWidth().padding(vertical = Space.s), horizontalArrangement = Arrangement.SpaceEvenly) {
            PenButton(AppIcons.Brush, "Brush", !erasing || !canErase, { use(eraser = false) }, tint = if (hasColor) Color(ink.color) else MaterialTheme.colorScheme.onSurface)
            PenButton(AppIcons.Eraser, "Eraser", erasing && canErase, { use(eraser = true) }, canErase)
        }
        PanelDivider()
    }
}

@Composable
private fun TextTool(state: MarkupState, send: (MarkupEvent) -> Unit, onLeave: () -> Unit, onSave: () -> Unit) {
    val texts = rememberTextMeasurer()
    var newTextAt by remember { mutableStateOf<MarkPoint?>(null) }
    var editing by remember { mutableStateOf(false) }
    var rewording by remember { mutableStateOf(false) }
    val marked = state.pages.firstOrNull() ?: return
    val selected = state.selectedMark
    Box(Modifier.fillMaxSize()) {
        PageTool(
            state.tool.title, onLeave, onSave,
            page = {
                MarkupPage(
                    marked, state.tool, selectedIndex = state.selected?.index,
                    frameActions = FrameActions({ send(MarkupEvent.SelectedChanged(it)) }, { editing = false; send(MarkupEvent.SelectedRemoved) }, { editing = true }),
                    onTap = { at, hit ->
                        editing = false
                        send(MarkupEvent.MarkSelected(hit?.let { MarkPlace(marked.page.id, it) }))
                        if (hit == null && state.selected == null) newTextAt = at
                    },
                )
            },
        ) {
            Text(
                "Tap anywhere on the image to add text.", Modifier.fillMaxWidth().padding(vertical = Space.l),
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            )
        }
        if (editing && selected != null) Box(Modifier.align(Alignment.BottomCenter)) {
            MarkPanel(selected, { send(MarkupEvent.SelectedChanged(it)) }, onEditText = { rewording = true }, onApplyToAll = null, onClose = { editing = false })
        }
    }
    newTextAt?.let { at ->
        TextEntry(
            "", "Enter text to insert", title = null,
            onConfirm = {
                newTextAt = null
                send(MarkupEvent.MarkAdded(marked.page.id, TextMark(it, Palette.Black.toArgb(), textFrame(texts, it, at, 0.055f))))
            },
            onCancel = { newTextAt = null },
        )
    }
    RewordEntry(state, send, texts, rewording) { rewording = false }
}

@Composable
private fun WatermarkTool(state: MarkupState, send: (MarkupEvent) -> Unit, onLeave: () -> Unit, onSave: () -> Unit) {
    val texts = rememberTextMeasurer()
    var adjusting by remember { mutableStateOf(false) }
    var rewording by remember { mutableStateOf(false) }
    val marked = state.pages.firstOrNull() ?: return
    val mark = state.selectedMark as? TextMark
    PageTool(
        state.tool.title, onLeave, onSave,
        page = { MarkupPage(marked, state.tool, selectedIndex = state.selected?.index, frameActions = FrameActions({ send(MarkupEvent.SelectedChanged(it)) })) },
    ) {
        if (adjusting && mark != null) {
            BackAction { adjusting = false }
            WatermarkPanel(mark) { send(MarkupEvent.SelectedChanged(it)) }
            PanelDivider()
        }
        Row(Modifier.fillMaxWidth().padding(vertical = Space.s)) {
            val slot = Modifier.weight(1f)
            ToolButton(AppIcons.AddText, "Edit Text", { rewording = true }, slot)
            ToolButton(AppIcons.Sliders, "Adjust", { adjusting = !adjusting }, slot, enabled = mark != null)
            ToolButton(AppIcons.Trash, "Remove Watermark", { adjusting = false; send(MarkupEvent.SelectedRemoved) }, slot, enabled = mark != null)
        }
        PanelDivider()
    }
    val asksForText = mark == null && !state.changed
    when {
        rewording && mark != null -> RewordEntry(state, send, texts, open = true, title = state.tool.title) { rewording = false }
        asksForText || rewording -> TextEntry(
            "Confidential", "Enter text to insert", state.tool.title,
            onConfirm = {
                rewording = false
                val frame = textFrame(texts, it, marked.center(), 0.09f, degrees = -45f)
                send(MarkupEvent.MarkAdded(marked.page.id, TextMark(it, Palette.InkSoft.copy(alpha = 0.6f).toArgb(), frame, isWatermark = true)))
            },
            onCancel = { if (rewording) rewording = false else onLeave() },
        )
    }
}
