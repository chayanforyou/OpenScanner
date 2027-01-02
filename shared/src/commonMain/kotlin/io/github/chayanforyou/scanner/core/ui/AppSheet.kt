package io.github.chayanforyou.scanner.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private const val TOOLS_PER_ROW = 4

/** A titled page that slides up from the bottom, and fills the screen up to [roomAbove] when that is given. [content] gets a function that slides it away and then does what was chosen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(
    title: String,
    onDismiss: () -> Unit,
    titleStyle: TextStyle = MaterialTheme.typography.titleLarge,
    titleInset: Dp = Space.l,
    closeSize: Dp = 32.dp,
    closeColor: Color = MaterialTheme.colorScheme.boxEdge,
    opensFully: Boolean = false,
    roomAbove: Dp? = null,
    tallest: Float = 1f,
    headerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    bodyColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    onRename: (() -> Unit)? = null,
    snackbar: SnackbarHostState? = null,
    content: @Composable ColumnScope.(closeThen: (() -> Unit) -> Unit) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val fillsScreen = roomAbove != null
    val sheet = rememberBottomSheetState(SheetValue.Hidden, if (opensFully || fillsScreen) setOf(SheetValue.Hidden, SheetValue.Expanded) else SheetValue.entries.toSet())
    val scope = rememberCoroutineScope()
    val maxHeight = with(LocalDensity.current) {
        val window = LocalWindowInfo.current.containerSize.height
        if (roomAbove != null) window.toDp() - roomAbove
        else minOf((window - WindowInsets.statusBars.getTop(this)).toDp() - Space.l, (window * tallest).toDp())
    }
    var closing by remember { mutableStateOf(false) }
    val closeThen = { action: () -> Unit ->
        if (!closing) {
            closing = true
            scope.launch { sheet.hide() }.invokeOnCompletion {
                closing = false
                onDismiss()
                action()
            }
        }
    }
    ModalBottomSheet(
        onDismiss, sheetState = sheet, sheetMaxWidth = if (fillsScreen) Dp.Unspecified else BottomSheetDefaults.SheetMaxWidth,
        shape = if (fillsScreen) RectangleShape else topCorners(),
        containerColor = bodyColor, contentColor = scheme.onSurface, scrimColor = Palette.Black.copy(alpha = 0.5f), dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        LimitTextScale {
            Box(Modifier.heightIn(min = if (fillsScreen) maxHeight else 0.dp, max = maxHeight).navigationBarsPadding()) {
                Column {
                    Row(
                        Modifier.fillMaxWidth().height(if (fillsScreen) 58.dp else 57.dp).background(headerColor).padding(start = titleInset, end = Space.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Text(title, Modifier.weight(1f, fill = false), style = titleStyle, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                            if (onRename != null) AppIconButton(AppIcons.Edit, "Rename", onRename, Modifier.size(36.dp))
                        }
                        IconButton({ closeThen {} }) {
                            Box(Modifier.size(closeSize).background(closeColor, CircleShape), contentAlignment = Alignment.Center) {
                                Icon(if (fillsScreen) AppIcons.BoldClose else AppIcons.Close, "Close", Modifier.size(closeSize * if (fillsScreen) 0.8f else 0.55f), tint = scheme.tagInk)
                            }
                        }
                    }
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) { content(closeThen) }
                }
                if (snackbar != null) SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

@Composable
fun SheetDivider(inset: Dp) = Spacer(Modifier.padding(horizontal = inset).fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))

/** One of several answers, each on its own line. */
@Composable
fun <T> ChoiceSheet(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    AppSheet(title, onDismiss, MaterialTheme.typography.sheetTitle, closeSize = 24.dp, opensFully = true) { closeThen ->
        options.forEachIndexed { index, option ->
            if (index > 0) SheetDivider(Space.l)
            val color = if (option == selected) scheme.primary else scheme.onSurface
            Row(
                Modifier.fillMaxWidth().height(55.dp).clickable(role = Role.RadioButton) { closeThen { onSelect(option) } }.padding(start = Space.xl, end = Space.l),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label(option), Modifier.weight(1f), color = color, style = MaterialTheme.typography.bodyLarge)
                if (option == selected) Icon(AppIcons.Check, "Selected", Modifier.size(20.dp), tint = color)
            }
        }
    }
}

/** What matters most in a sheet, as buttons in full colour. */
@Composable
fun SheetButtons(actions: List<SheetAction>, color: Color, enabled: Boolean = true) =
    SheetGrid(actions, enabled, circleSize = 44.dp, circle = color, ink = Palette.White, labelColor = MaterialTheme.colorScheme.onSurface)

@Composable
fun SheetSection(title: String, actions: List<SheetAction>, enabled: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.padding(vertical = Space.l), verticalArrangement = Arrangement.spacedBy(Space.l)) {
        Text(title, Modifier.padding(horizontal = Space.l), style = MaterialTheme.typography.titleSmall)
        SheetGrid(actions, enabled, circleSize = 40.dp, circle = scheme.toolCircle, ink = scheme.onSurface, labelColor = scheme.onSurfaceVariant)
    }
}

@Composable
private fun SheetGrid(actions: List<SheetAction>, enabled: Boolean, circleSize: Dp, circle: Color, ink: Color, labelColor: Color) = Column(
    Modifier.padding(horizontal = Space.m).alpha(if (enabled) 1f else 0.4f), verticalArrangement = Arrangement.spacedBy(Space.l),
) {
    actions.chunked(TOOLS_PER_ROW).forEach { row ->
        Row {
            row.forEach { action ->
                Column(
                    Modifier.weight(1f).clickable(enabled, role = Role.Button, onClick = action.onClick),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(circleSize).background(circle, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(action.icon, null, Modifier.size(24.dp), tint = ink)
                    }
                    Text(action.label, Modifier.padding(top = Space.s), color = labelColor, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                }
            }
            repeat(TOOLS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
fun ToolSheet(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, topCorners())
            .navigationBarsPadding(),
        content = content,
    )
}

class SheetAction(val icon: ImageVector, val label: String, val onClick: () -> Unit)

/** A choice that comes up from the bottom of the screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionSheet(title: String, actions: List<SheetAction>, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(onDismiss, containerColor = scheme.background, shape = topCorners(), dragHandle = null) {
        LimitTextScale {
            Row(Modifier.fillMaxWidth().height(64.dp).padding(start = Space.l, end = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton(onDismiss) {
                    Icon(AppIcons.Close, "Close", Modifier.size(24.dp).background(scheme.secondaryContainer, CircleShape).padding(5.dp))
                }
            }
            HorizontalDivider(color = scheme.outlineVariant)
            Column(Modifier.padding(Space.l).fillMaxWidth().background(scheme.surfaceContainer, MaterialTheme.shapes.large).padding(vertical = Space.xs)) {
                actions.forEach { action ->
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { onDismiss(); action.onClick() }.height(48.dp).padding(horizontal = Space.l),
                        Arrangement.spacedBy(Space.l), Alignment.CenterVertically,
                    ) {
                        Icon(action.icon, null)
                        Text(action.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun SheetTitleBar(title: String, onDiscard: () -> Unit, onAccept: () -> Unit, acceptEnabled: Boolean) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.fillMaxWidth().height(51.dp).padding(start = Space.xs, end = Space.xs, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIconButton(AppIcons.Close, "Discard", onDiscard)
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        AppIconButton(AppIcons.Check, "Accept", onAccept, enabled = acceptEnabled)
    }
}
