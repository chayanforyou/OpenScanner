package io.github.chayanforyou.scanner.feature.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.chayanforyou.scanner.core.ui.AcceptButton
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppTopBar
import io.github.chayanforyou.scanner.core.ui.BackAction
import io.github.chayanforyou.scanner.core.ui.CompareButton
import io.github.chayanforyou.scanner.core.ui.FilterChoice
import io.github.chayanforyou.scanner.core.ui.FilterIconTile
import io.github.chayanforyou.scanner.core.ui.PageChip
import io.github.chayanforyou.scanner.core.ui.PageLoader
import io.github.chayanforyou.scanner.core.ui.PageStepper
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.RenameDocumentDialog
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.ToolButton
import io.github.chayanforyou.scanner.core.ui.ToolSheet
import io.github.chayanforyou.scanner.core.ui.UnsavedChangesDialog
import io.github.chayanforyou.scanner.domain.model.A4_ASPECT
import io.github.chayanforyou.scanner.domain.model.CardKind
import io.github.chayanforyou.scanner.domain.model.CardSide
import io.github.chayanforyou.scanner.domain.model.Quad
import io.github.chayanforyou.scanner.domain.model.ScanFilter
import io.github.chayanforyou.scanner.feature.crop.CropCanvas
import io.github.chayanforyou.scanner.feature.crop.CropTools

private const val FILTERS_PER_ROW = 4
private val SheetFilters = FilterChoice.entries - setOf(FilterChoice.NoWatermark, FilterChoice.NoHandwriting, FilterChoice.Invert)

/** All sides of the card on one sheet, as it will be stored. */
@Composable
internal fun CardSheetScreen(sheet: CardSheet, card: CardKind, send: (CameraEvent) -> Unit, onBack: () -> Unit) {
    var showingPlain by remember { mutableStateOf(false) }
    var choosingFilter by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var croppedSide by remember { mutableStateOf<Int?>(null) }
    BackAction { if (choosingFilter) choosingFilter = false else onBack() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column {
            AppTopBar(sheet.title, onBack, onRename = { renaming = true })
            Hint("Tap the image to rotate or retake", Modifier.padding(start = 10.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Box(Modifier.padding(horizontal = 10.dp).align(Alignment.TopCenter).aspectRatio(A4_ASPECT).background(Palette.White)) {
                    AsyncImage(
                        if (showingPlain) sheet.plain ?: sheet.drawn else sheet.drawn, "Card sheet",
                        Modifier.fillMaxSize().pointerInput(sheet.sides) {
                            detectTapGestures { tap ->
                                val (x, y) = tap / size.width.toFloat()
                                val side = card.placed(sheet.sides).indexOfFirst { x in it.left..it.left + it.width && y in it.top..it.top + it.height }
                                if (side >= 0) croppedSide = side
                            }
                        },
                    )
                    PageLoader(loading = sheet.drawing, atOnce = sheet.drawn == null)
                    PageChip(Modifier.padding(Space.m)) { Text("01", style = MaterialTheme.typography.bodyMedium) }
                    Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) { CompareButton { showingPlain = it } }
                }
                if (choosingFilter) FilterPanel(sheet.filter, Modifier.align(Alignment.BottomCenter)) { send(CameraEvent.SheetFilterChosen(it)) }
            }
            SheetTools({ send(CameraEvent.SheetAccepted(addsWatermark = false)) }) {
                val slot = Modifier.weight(1f)
                ToolButton(AppIcons.Crop, "Crop", { croppedSide = 0 }, slot)
                ToolButton(
                    AppIcons.Filter, "Filter", { choosingFilter = !choosingFilter }, slot,
                    tint = if (choosingFilter) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                ToolButton(AppIcons.Watermark, "Add Watermark", { send(CameraEvent.SheetAccepted(addsWatermark = true)) }, slot)
            }
        }
    }
    croppedSide?.let { first ->
        SideCropScreen(
            sheet.sides, first,
            onRetake = { croppedSide = null; send(CameraEvent.SideRetaken(it)) },
            onDone = { croppedSide = null; if (it != sheet.sides) send(CameraEvent.SidesChanged(it)) },
            onBack = { croppedSide = null },
        )
    }
    if (renaming) RenameDocumentDialog(sheet.title, { send(CameraEvent.SheetRenamed(it)) }, { renaming = false })
}

@Composable
private fun Hint(text: String, modifier: Modifier) {
    Row(modifier.height(32.dp), Arrangement.spacedBy(Space.xs), Alignment.CenterVertically) {
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        Icon(AppIcons.Info, null, Modifier.size(14.dp), tint = color)
        Text(text, color = color, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SheetTools(onAccept: () -> Unit, tools: @Composable RowScope.() -> Unit) = ToolSheet {
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Space.l), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), content = tools)
        AcceptButton("Save", onAccept)
    }
}

@Composable
private fun FilterPanel(selected: ScanFilter, modifier: Modifier, onSelect: (ScanFilter) -> Unit) {
    Column(
        modifier.padding(Space.s).fillMaxWidth().background(Palette.Black.copy(alpha = 0.85f), MaterialTheme.shapes.small).padding(Space.m),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Text("Filter (will apply to all pictures in this page)", color = Palette.InkSoft, style = MaterialTheme.typography.bodyMedium)
        SheetFilters.chunked(FILTERS_PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { choice ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { FilterIconTile(choice, choice.filter == selected) { onSelect(choice.filter) } }
                }
            }
        }
    }
}

@Composable
private fun SideCropScreen(sides: List<CardSide>, first: Int, onRetake: (Int) -> Unit, onDone: (List<CardSide>) -> Unit, onBack: () -> Unit) {
    var edited by remember { mutableStateOf(sides) }
    var index by remember { mutableIntStateOf(first) }
    fun change(edit: CardSide.() -> CardSide) {
        edited = edited.mapIndexed { i, side -> if (i == index) side.edit() else side }
    }
    var confirmingLeave by remember { mutableStateOf(false) }
    val leave = { if (edited != sides) confirmingLeave = true else onBack() }
    BackAction(onBack = leave)
    Surface(Modifier.fillMaxSize(), color = Palette.Black, contentColor = MaterialTheme.colorScheme.onBackground) {
        Column {
            AppTopBar("Crop", leave)
            Hint("Drag the frame to adjust the area", Modifier.padding(start = Space.xl))
            val side = edited[index]
            key(side.photo) {
                CropCanvas(side.photo, side.quad, side.quarterTurns, { if (it.isValid) change { copy(quad = it) } }, Modifier.weight(1f).fillMaxWidth())
            }
            PageStepper(index, edited.size, { index = it }, Modifier.align(Alignment.CenterHorizontally).padding(bottom = Space.s))
            SheetTools({ onDone(edited) }) {
                ToolButton(AppIcons.Retake, "Retake", { onRetake(index) }, Modifier.weight(1f))
                CropTools({ change { copy(quarterTurns = (quarterTurns + it).mod(4)) } }, { change { copy(quad = found) } }, { change { copy(quad = Quad.Full) } })
            }
        }
    }
    if (confirmingLeave) UnsavedChangesDialog(onBack, { confirmingLeave = false })
}
