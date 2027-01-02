package io.github.chayanforyou.scanner.feature.camera

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import io.github.chayanforyou.scanner.core.common.count
import io.github.chayanforyou.scanner.core.ui.AppIconButton
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppRadio
import io.github.chayanforyou.scanner.core.ui.AppSwitch
import io.github.chayanforyou.scanner.core.ui.FilterChoice
import io.github.chayanforyou.scanner.core.ui.FilterIconTile
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.ToolButton
import io.github.chayanforyou.scanner.core.ui.photoSizeName
import io.github.chayanforyou.scanner.core.ui.photoSizeSides
import io.github.chayanforyou.scanner.domain.model.AppSettings
import io.github.chayanforyou.scanner.domain.model.FlashMode
import io.github.chayanforyou.scanner.domain.model.PhotoSize
import io.github.chayanforyou.scanner.domain.model.ScanFilter
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

private fun FlashMode.icon(): ImageVector = when (this) {
    FlashMode.On -> AppIcons.FlashOn
    FlashMode.Off -> AppIcons.FlashOff
    FlashMode.Auto -> AppIcons.FlashAuto
    FlashMode.Torch -> AppIcons.Torch
}

@Composable
internal fun CameraTopBar(
    flash: FlashMode,
    open: CameraMenu?,
    hasFilter: Boolean,
    hasResolution: Boolean,
    onToggleMenu: (CameraMenu) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        Row(Modifier.fillMaxWidth().height(40.dp).padding(start = Space.xs, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIconButton(AppIcons.Close, "Close camera", onClose, Modifier.size(40.dp))
            Spacer(Modifier.weight(1f))
            val button = Modifier.size(40.dp)
            AppIconButton(flash.icon(), "Flash: ${flash.label}", { onToggleMenu(CameraMenu.Flash) }, Modifier.padding(end = if (hasFilter) 19.dp else 15.4.dp).then(button))
            if (hasFilter) AppIconButton(AppIcons.AutoFilter, "Filter", { onToggleMenu(CameraMenu.Filter) }, Modifier.padding(end = 18.dp).then(button))
            if (hasResolution) AppIconButton(AppIcons.HighResolution, "Resolution", { onToggleMenu(CameraMenu.PhotoSize) }, Modifier.padding(end = 16.dp).then(button))
            AppIconButton(AppIcons.More, if (open == CameraMenu.Settings) "Hide settings" else "Settings", { onToggleMenu(CameraMenu.Settings) }, button)
        }
    }
}

@Composable
internal fun CameraMenus(
    open: CameraMenu?,
    state: CameraState,
    photoSizes: List<PhotoSize>,
    send: (CameraEvent) -> Unit,
    onClose: () -> Unit,
) {
    if (open == null) return
    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close", onClick = onClose)) {
        when (open) {
            CameraMenu.Flash -> FlashMenu(state.settings.flash) {
                send(CameraEvent.SettingsChanged(state.settings.copy(flash = it)))
                onClose()
            }
            CameraMenu.Filter -> FilterMenu(state.settings.defaultFilter) {
                send(CameraEvent.SettingsChanged(state.settings.copy(defaultFilter = it.filter)))
                onClose()
            }
            CameraMenu.PhotoSize -> photoSizes.chosen(state.settings.photoSize)?.let { selected ->
                PhotoSizeMenu(photoSizes, selected) {
                    send(CameraEvent.SettingsChanged(state.settings.copy(photoSize = it)))
                    onClose()
                }
            }
            CameraMenu.Settings -> SettingsPanel(state.settings, { send(CameraEvent.SettingsChanged(it)) }, onClose)
        }
    }
}

@Composable
private fun FlashMenu(selected: FlashMode, onSelect: (FlashMode) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Palette.Black).padding(horizontal = Space.s, vertical = Space.m)) {
        FlashMode.entries.forEach { flash ->
            val on = flash == selected
            Box(
                Modifier.weight(1f).height(44.dp).clip(MaterialTheme.shapes.small)
                    .background(if (on) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
                    .selectable(on, role = Role.RadioButton) { onSelect(flash) },
                contentAlignment = Alignment.Center,
            ) { Text(flash.label, color = if (on) Palette.CameraMark else Palette.White, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

private const val FILTERS_PER_ROW = 6

@Composable
private fun FilterMenu(selected: ScanFilter, onSelect: (FilterChoice) -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Palette.Black).padding(horizontal = 5.dp).padding(top = 29.dp, bottom = Space.m),
        verticalArrangement = Arrangement.spacedBy(Space.l),
    ) {
        FilterChoice.entries.chunked(FILTERS_PER_ROW).forEach { choices ->
            Row(Modifier.fillMaxWidth()) {
                choices.forEach { choice ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                        FilterIconTile(choice, choice.filter == selected) { onSelect(choice) }
                    }
                }
                val empty = FILTERS_PER_ROW - choices.size
                if (empty > 0) Spacer(Modifier.weight(empty.toFloat()))
            }
        }
    }
}

private val PhotoSizePanelShape = RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp)

@Composable
private fun PhotoSizeMenu(sizes: List<PhotoSize>, selected: PhotoSize, onSelect: (PhotoSize) -> Unit) {
    var listsAll by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(bottom = if (listsAll) 36.dp else 0.dp).background(Palette.Black, PhotoSizePanelShape)
            .padding(horizontal = Space.s).padding(top = Space.m, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (listsAll) Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            sizes.forEach { PhotoSizeRow(it, it == selected) { onSelect(it) } }
        } else Row(Modifier.fillMaxWidth()) {
            sizes.quickChoices(selected).forEach { PhotoSizeTile(it, it == selected, { onSelect(it) }, Modifier.weight(1f)) }
        }
        Row(
            Modifier.clickable(role = Role.Button) { listsAll = !listsAll }.padding(vertical = Space.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (listsAll) "Hide" else "List All Modes", style = MaterialTheme.typography.bodySmall)
            Icon(AppIcons.ChevronRight, null, Modifier.padding(start = 2.dp).size(11.dp).rotate(if (listsAll) -90f else 90f), tint = Palette.Grey3)
        }
    }
}

@Composable
private fun PhotoSizeTile(size: PhotoSize, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Column(
        modifier.clip(MaterialTheme.shapes.small).background(if (selected) Palette.White.copy(alpha = 0.2f) else Color.Transparent)
            .selectable(selected, role = Role.RadioButton, onClick = onClick).padding(vertical = Space.m),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Text(size.megapixelLabel, color = if (selected) Palette.CameraMark else Palette.White.copy(alpha = 0.8f), style = MaterialTheme.typography.photoSizeName)
        Text("($size)", color = if (selected) Palette.CameraMark else Palette.White.copy(alpha = 0.6f), style = MaterialTheme.typography.photoSizeSides, maxLines = 1)
    }
}

@Composable
private fun PhotoSizeRow(size: PhotoSize, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(top = Space.l, bottom = Space.l - DividerDefaults.Thickness), verticalAlignment = Alignment.CenterVertically) {
            Text("${size.megapixelLabel} ($size)", Modifier.weight(1f), style = MaterialTheme.typography.photoSizeName)
            AppRadio(selected, size = 16.dp, ring = 1.dp, dot = 8.dp)
        }
        HorizontalDivider(color = Palette.White.copy(alpha = 0.2f))
    }
}

@Composable
private fun SettingsPanel(settings: AppSettings, onChange: (AppSettings) -> Unit, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = Space.l)
            .background(Palette.Black.copy(alpha = 0.85f), MaterialTheme.shapes.extraLarge)
            .padding(horizontal = Space.xl).padding(top = 20.dp).verticalScroll(rememberScrollState()),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = Space.s), verticalAlignment = Alignment.CenterVertically) {
            Icon(AppIcons.Gear, null, Modifier.size(20.dp))
            Text("Settings", Modifier.weight(1f).padding(start = 6.dp), style = MaterialTheme.typography.titleLarge)
            AppIconButton(
                AppIcons.Close, "Close settings", onClose,
                Modifier.size(32.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape).padding(Space.s),
            )
        }
        SettingToggle("Auto Capture", settings.autoCapture) { onChange(settings.copy(autoCapture = it)) }
        SettingToggle("Grid", settings.cameraGrid) { onChange(settings.copy(cameraGrid = it)) }
        SettingToggle("Camera Sound", settings.cameraSound) { onChange(settings.copy(cameraSound = it)) }
        SettingToggle("Auto Crop", settings.autoCrop) { onChange(settings.copy(autoCrop = it)) }
    }
}

@Composable
private fun SettingToggle(title: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(66.dp).toggleable(on, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(if (on) "On" else "Off", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyLarge)
        }
        AppSwitch(on)
    }
}

/** A choice over the bottom of the live picture. */
@Composable
internal fun <T> CaptureSwitch(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier) {
    Row(modifier.height(32.dp).background(Palette.Night0.copy(alpha = 0.85f), CircleShape).padding(2.dp)) {
        options.forEach { option ->
            val on = option == selected
            Box(
                Modifier.fillMaxHeight().clip(CircleShape).background(if (on) Palette.White.copy(alpha = 0.3f) else Color.Transparent)
                    .selectable(on, role = Role.RadioButton) { onSelect(option) }.padding(horizontal = Space.l),
                contentAlignment = Alignment.Center,
            ) { Text(label(option), color = Palette.White, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

internal class ShutterActions(
    val onShutter: () -> Unit,
    val onDiscardBatch: () -> Unit,
    val onFinishBatch: () -> Unit,
    val onImportImages: () -> Unit,
    val onImportFiles: () -> Unit,
    val onMode: (ScanMode) -> Unit,
    val onAllFeatures: () -> Unit,
)

@Composable
internal fun ShutterPanel(state: CameraState, shutterEnabled: Boolean, actions: ShutterActions, modifier: Modifier) {
    Column(modifier.fillMaxWidth()) {
        ModeStrip(if (state.copyingCard) state.card.label else null, state.scanMode, showOthers = state.choosing, actions)
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), Arrangement.Center) {
                when {
                    state.choosing -> ToolButton(
                        AppIcons.AllFeatures, "All Features", actions.onAllFeatures, (if (state.scanMode.importsFiles) ToolSlot else Modifier).width(72.dp), tint = Palette.White,
                    )
                    state.collecting || state.copyingCard -> AppIconButton(AppIcons.Undo, "Discard scans", actions.onDiscardBatch, enabled = !state.busy)
                }
            }
            if (state.choosingCard) Spacer(Modifier.size(64.dp)) else ShutterButton(shutterEnabled, state.capturing, dimmed = !shutterEnabled && !state.busy, actions.onShutter)
            Row(Modifier.weight(1f), Arrangement.SpaceEvenly) {
                when {
                    state.choosing && state.scanMode == ScanMode.Erase ->
                        ToolButton(AppIcons.ImportImages, "Import Images", actions.onImportImages, Modifier.width(88.dp), tint = Palette.White)
                    state.choosing && state.scanMode.importsImages -> {
                        val slot = ToolSlot.width(56.dp)
                        ToolButton(AppIcons.ImportImages, "Import Images", actions.onImportImages, slot, tint = Palette.White, maxLines = 2)
                        ToolButton(AppIcons.ImportFile, "Import Files", actions.onImportFiles, slot, tint = Palette.White, maxLines = 2)
                    }
                    state.photos.isNotEmpty() && state.scanMode == ScanMode.Book -> BatchThumbnail(state.photos, !state.busy, actions.onFinishBatch, Modifier, labelled = false)
                    state.photos.isNotEmpty() && state.collects -> CompleteButton(!state.busy, actions.onFinishBatch)
                }
            }
        }
    }
}

// As tall as two lines of label need, so that both kinds of label start level.
private val ToolSlot = Modifier.height(68.dp)

@Composable
private fun CompleteButton(enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(56.dp, 32.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.primary)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text("Complete", color = Palette.White, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
}

@Composable
private fun ShutterButton(enabled: Boolean, capturing: Boolean, dimmed: Boolean, onClick: () -> Unit) {
    val glow = remember { Animatable(0f) }
    val pressed by rememberUpdatedState(capturing)
    // Quick photos end before the glow does, which then still fades to its end.
    LaunchedEffect(Unit) {
        snapshotFlow { pressed }.filter { it }.collect {
            glow.snapTo(0f)
            glow.animateTo(1f, tween(GLOW_MILLIS, easing = LinearEasing))
        }
    }
    Box(contentAlignment = Alignment.Center) {
        Box(Modifier.size(64.dp).drawBehind { drawGlow(glow.value * GLOW_MILLIS) })
        Box(
            Modifier.size(64.dp).graphicsLayer { alpha = if (dimmed) 0.5f else 1f }
                .border(4.dp, Palette.ToolTeal, CircleShape).padding(Space.s)
                .clip(CircleShape).background(Palette.Grey2)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = "Take photo" },
        )
    }
}

private const val GLOW_MILLIS = 690
private const val GLOW_GROWS_MILLIS = 120f
private const val GLOW_EVENS_MILLIS = 330f

/** Light spreads from behind the button, evens out and fades. */
private fun DrawScope.drawGlow(millis: Float) {
    val fade = ((GLOW_MILLIS - millis) / (GLOW_MILLIS - GLOW_EVENS_MILLIS)).coerceAtMost(1f)
    if (millis == 0f || fade <= 0f) return
    val radius = 46.dp.toPx() * (0.5f + 0.5f * (millis / GLOW_GROWS_MILLIS).coerceAtMost(1f))
    val evenness = (millis / GLOW_EVENS_MILLIS).coerceAtMost(1f)
    val light = Brush.radialGradient(
        0.55f to Palette.ToolTeal.copy(alpha = lerp(0.85f, 0.6f, evenness)),
        1f to Palette.ToolTeal.copy(alpha = lerp(0.1f, 0.55f, evenness)),
        center = center, radius = radius,
    )
    drawCircle(light, radius, alpha = fade)
}

@Composable
internal fun BatchThumbnail(photos: List<String>, enabled: Boolean, onClick: () -> Unit, modifier: Modifier, labelled: Boolean = true) {
    Row(
        modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "Review ${count(photos.size, "page")}" },
    ) {
        Box(Modifier.padding(top = 10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                AsyncImage(photos.last(), null, Modifier.size(44.dp), contentScale = ContentScale.Crop)
                if (labelled) Text(
                    "Modify", Modifier.width(44.dp).background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small),
                    color = Palette.White, style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp), textAlign = TextAlign.Center,
                )
            }
            Box(
                Modifier.align(Alignment.TopEnd).offset(10.dp, (-10).dp).size(20.dp)
                    .background(Palette.ToolRed, CircleShape).border(1.dp, Palette.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("${photos.size}", style = MaterialTheme.typography.bodySmall) }
        }
        Icon(AppIcons.ChevronRight, null, Modifier.padding(top = 30.dp).size(16.dp))
    }
}

private val ModeStripHeight = 28.dp
private val ModeOrder = listOf(ScanMode.Text, ScanMode.Word, ScanMode.Sign, ScanMode.Document, ScanMode.Erase, ScanMode.IdCards, ScanMode.Book)

/** The mode in use sits under the mark in the middle. Dragging brings another one there, and letting go takes the nearest. */
@Composable
private fun ModeStrip(title: String?, mode: ScanMode, showOthers: Boolean, actions: ShutterActions) {
    val names = if (showOthers) ModeOrder.map { it.label } else listOf(title ?: mode.label)
    val current = if (showOthers) ModeOrder.indexOf(mode) else 0
    val widths = modeLabelWidths(names)
    val centers = remember(widths) { widths.runningFold(0) { x, width -> x + width }.zip(widths) { start, width -> start + width / 2f } }
    val position = remember(centers) { Animatable(centers[current]).apply { updateBounds(centers.first(), centers.last()) } }
    val scope = rememberCoroutineScope()
    LaunchedEffect(centers, current) { position.animateTo(centers[current]) }

    fun chooseNearest() {
        val nearest = ModeOrder.minBy { abs(centers[ModeOrder.indexOf(it)] - position.value) }
        if (nearest == mode) scope.launch { position.animateTo(centers[current]) } else actions.onMode(nearest)
    }
    Box(
        Modifier.fillMaxWidth().height(ModeStripHeight).clipToBounds().draggable(
            rememberDraggableState { moved -> scope.launch { position.snapTo(position.value - moved) } },
            Orientation.Horizontal, enabled = showOthers, onDragStopped = { chooseNearest() },
        ),
    ) {
        Layout(
            content = {
                names.forEachIndexed { index, name ->
                    ModeLabel(name, selected = index == current) { if (showOthers) actions.onMode(ModeOrder[index]) }
                }
            },
        ) { measurables, constraints ->
            val labels = measurables.mapIndexed { i, label -> label.measure(Constraints.fixed(widths[i], constraints.maxHeight)) }
            layout(constraints.maxWidth, constraints.maxHeight) {
                var x = (constraints.maxWidth / 2f - position.value).roundToInt()
                labels.forEach { label -> label.place(x, 0); x += label.width }
            }
        }
        Box(
            Modifier.align(Alignment.TopCenter).size(28.dp, 3.dp)
                .background(Palette.CameraMark, RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)),
        )
    }
}

/** Every label takes the room of the larger size, so the gaps between them stay even. */
@Composable
private fun modeLabelWidths(names: List<String>): List<Int> {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyMedium
    val gaps = with(LocalDensity.current) { 26.dp.roundToPx() }
    return remember(names, measurer, style, gaps) { names.map { measurer.measure(it, style, maxLines = 1).size.width + gaps } }
}

@Composable
private fun ModeLabel(name: String, selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.selectable(selected, role = Role.Tab, onClick = onClick).padding(top = Space.s), contentAlignment = Alignment.Center) {
        val style = MaterialTheme.typography.run { if (selected) bodyMedium else bodySmall }
        Text(name, color = if (selected) MaterialTheme.colorScheme.primary else Palette.Grey3, style = style, maxLines = 1)
    }
}
