package io.github.chayanforyou.scanner.core.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Size
import io.github.chayanforyou.scanner.domain.model.Page
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AppTopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    backIcon: ImageVector = AppIcons.Back,
    titleStyle: TextStyle = MaterialTheme.typography.barTitle,
    onRename: (() -> Unit)? = null,
    background: Color = MaterialTheme.colorScheme.surfaceContainer,
    titleOffset: DpOffset = DpOffset(if (onBack == null || backIcon == AppIcons.Close) Space.m else Space.xs, 0.dp),
    onTitle: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().background(background).statusBarsPadding()
            .height(56.dp).padding(horizontal = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) AppIconButton(backIcon, if (backIcon == AppIcons.Close || backIcon == AppIcons.BoldClose) "Close" else "Back", onBack)
        Row(
            Modifier.weight(1f).offset(titleOffset.x, titleOffset.y)
                .then(if (onTitle != null) Modifier.clickable(role = Role.DropdownList, onClick = onTitle) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                Modifier.weight(1f, fill = false).then(if (onRename != null) Modifier.dashedUnderline() else Modifier),
                style = titleStyle,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            if (onTitle != null) Icon(AppIcons.OpenList, null, Modifier.padding(start = 6.dp).size(7.8.dp), tint = MaterialTheme.colorScheme.primary)
            if (onRename != null) AppIconButton(AppIcons.Edit, "Rename", onRename, Modifier.size(36.dp))
        }
        actions()
    }
}

@Composable
fun Modifier.dashedUnderline(): Modifier {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    return drawBehind {
        val y = size.height + 1.dp.toPx()
        drawLine(color, Offset(0f, y), Offset(size.width, y), 1.3.dp.toPx(), pathEffect = dashes())
    }
}

internal fun DrawScope.dashes(): PathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.dp.toPx()))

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

/** Which page this is, readable on any picture. */
@Composable
fun PageNumber(text: String, modifier: Modifier = Modifier, coverAlpha: Float = 0.68f, sidePadding: Dp = Space.xs) = Text(
    text, modifier.background(Palette.Black.copy(alpha = coverAlpha), MaterialTheme.shapes.small).padding(horizontal = sidePadding, vertical = 3.dp),
    color = Palette.White, style = MaterialTheme.typography.bodySmall,
)

@Composable
fun PageChip(modifier: Modifier = Modifier, height: Dp = 28.dp, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.height(height).background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
            .padding(horizontal = if (height < 28.dp) Space.xs else Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** [endsInCard] when one more card, which is no page, follows the last one. */
@Composable
fun PageStepper(index: Int, count: Int, onShow: (index: Int) -> Unit, modifier: Modifier = Modifier, endsInCard: Boolean = false) = PageChip(modifier.width(114.dp)) {
    val step = Modifier.size(28.dp)
    AppIconButton(AppIcons.Previous, "Previous page", { onShow(index - 1) }, step, index > 0)
    Text("${min(index + 1, count)}/$count", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    AppIconButton(AppIcons.Next, "Next page", { onShow(index + 1) }, step, index < if (endsInCard) count else count - 1)
}

/** Shows the original for as long as it is held. */
@Composable
fun CompareButton(onShowOriginal: (Boolean) -> Unit) {
    val show by rememberUpdatedState(onShowOriginal)
    PageChip(
        Modifier.pointerInput(Unit) {
            detectTapGestures(onPress = {
                show(true)
                tryAwaitRelease()
                show(false)
            })
        },
    ) {
        Icon(AppIcons.Compare, null)
        Text("Compare", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun rememberUnavailableNotice(snackbar: SnackbarHostState): (toolName: String) -> Unit {
    val scope = rememberCoroutineScope()
    return remember(snackbar, scope) { { toolName -> scope.launch { snackbar.showSnackbar("$toolName is not available yet") } } }
}

@Composable
fun AppIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IconButton(onClick, modifier, enabled = enabled) { Icon(icon, contentDescription = label) }
}

enum class ButtonSize(internal val height: Dp, internal val sidePadding: Dp) {
    Tall(48.dp, Space.s), Pill(40.dp, Space.xl), Guide(44.dp, Space.xl), Outline(35.dp, 18.5.dp), Step(39.dp, Space.m), Large(44.dp, Space.xl), Bar(31.dp, Space.m), Compact(31.6.dp, 6.5.dp)
}

/** [accent] marks the one action a screen is about; everything else stays quiet. */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Boolean = false,
    outlined: Boolean = false,
    quiet: Boolean = false,
    enabled: Boolean = true,
    size: ButtonSize = ButtonSize.Large,
    color: Color? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val fill = when {
        outlined -> Color.Transparent
        color != null -> color
        quiet -> scheme.secondaryContainer
        accent -> scheme.tertiary
        else -> scheme.primary
    }
    val ink = when {
        outlined && color != null -> color
        outlined || quiet -> scheme.onSurface
        accent -> scheme.onTertiary
        else -> scheme.onPrimary
    }
    Surface(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = if (size == ButtonSize.Pill) CircleShape else MaterialTheme.shapes.medium,
        color = if (enabled) fill else if (size == ButtonSize.Tall) fill.copy(alpha = 0.5f) else scheme.secondaryContainer,
        contentColor = if (enabled) ink else scheme.onSurfaceVariant,
        border = if (outlined) BorderStroke(1.dp, color ?: scheme.secondaryContainer) else null,
    ) {
        Row(
            Modifier.heightIn(min = size.height).padding(horizontal = size.sidePadding),
            horizontalArrangement = Arrangement.spacedBy(Space.s, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, contentDescription = null, Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.run {
                when (size) {
                    ButtonSize.Compact -> importButton
                    ButtonSize.Tall -> tallButton
                    ButtonSize.Pill -> pillButton
                    ButtonSize.Guide -> titleLarge
                    ButtonSize.Outline -> bodyMedium
                    ButtonSize.Step -> stepButton
                    else -> labelLarge
                }
            }, maxLines = 1)
        }
    }
}

/** The one action of a screen, across its bottom. */
@Composable
fun BottomButton(text: String, onClick: () -> Unit, enabled: Boolean = true, background: Color = MaterialTheme.colorScheme.surfaceContainer) {
    Box(Modifier.background(background).navigationBarsPadding().padding(Space.l)) {
        AppButton(text, onClick, Modifier.fillMaxWidth(), enabled = enabled, size = ButtonSize.Tall)
    }
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier, iconSize: Dp = 16.dp) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier, Arrangement.spacedBy(Space.xs), Alignment.CenterVertically) {
        Icon(AppIcons.Info, null, Modifier.size(iconSize), tint = color)
        Text(text, color = color, style = MaterialTheme.typography.bodySmall)
    }
}

/** Fades the sides of a scrolling row where more of it is hidden. */
fun Modifier.fadingSides(scroll: ScrollState, width: Dp = 24.dp): Modifier =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        val edge = width.toPx()
        if (scroll.canScrollBackward) {
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, edge), blendMode = BlendMode.DstIn)
        }
        if (scroll.canScrollForward) {
            drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), size.width - edge, size.width), blendMode = BlendMode.DstIn)
        }
    }

/** The filled tick that ends a tool row. */
@Composable
fun AcceptButton(description: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Surface(
        onClick, modifier.size(56.dp, 32.dp), enabled,
        shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 1f else 0.5f),
    ) { Icon(AppIcons.Check, description, Modifier.padding(Space.xs)) }
}

/** One of several choices. The row around it handles the touch. */
@Composable
fun AppRadio(
    on: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    ring: Dp = 2.dp,
    dot: Dp = 11.dp,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val ink = if (on) color else MaterialTheme.colorScheme.onSurface
    Box(modifier.size(size).border(ring, ink, CircleShape), contentAlignment = Alignment.Center) {
        if (on) Box(Modifier.size(dot).background(ink, CircleShape))
    }
}

private const val CROP_ICON = "crop"

/** The sign {crop} in [text] becomes the icon of that tool. */
@Composable
fun CropToolText(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.bodyMedium) {
    val (before, after) = text.split("{$CROP_ICON}")
    Text(
        buildAnnotatedString {
            append(before)
            appendInlineContent(CROP_ICON, "crop")
            append(after)
        },
        modifier, style = style,
        inlineContent = mapOf(CROP_ICON to InlineTextContent(Placeholder(26.sp, 20.sp, PlaceholderVerticalAlign.TextCenter)) { Icon(AppIcons.Crop, null, Modifier.padding(horizontal = 3.dp)) }),
    )
}

/** Shows a setting's state. The row around it handles the touch. */
@Composable
fun AppSwitch(on: Boolean) {
    val place by animateFloatAsState(if (on) 1f else 0f)
    val thumb = if (on) MaterialTheme.colorScheme.primary else Palette.Grey2
    Box(Modifier.size(34.dp, 20.dp), contentAlignment = Alignment.CenterStart) {
        val track = if (on) thumb.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        Box(Modifier.fillMaxWidth().height(14.dp).background(track, CircleShape))
        Box(Modifier.offset(x = 14.dp * place).size(20.dp).shadow(1.dp, CircleShape).background(thumb, CircleShape))
    }
}

@Composable
fun ToolButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    maxLines: Int = 1,
) {
    val color = if (enabled) tint else tint.copy(alpha = 0.38f)
    Column(
        modifier
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(top = Space.s),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color)
        Text(label, color = color, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = maxLines)
    }
}

@Composable
fun PageSheet(path: String?, description: String?, modifier: Modifier = Modifier, scale: ContentScale = ContentScale.Crop) {
    Box(
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.extraSmall)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraSmall),
        contentAlignment = Alignment.Center,
    ) {
        if (path == null) {
            Icon(AppIcons.Page, contentDescription = description, tint = MaterialTheme.colorScheme.outline)
        } else {
            AsyncImage(
                model = path,
                contentDescription = description,
                contentScale = scale,
                alignment = if (scale == ContentScale.Crop) Alignment.TopCenter else Alignment.Center,
                modifier = Modifier.fillMaxSize().padding(1.dp),
            )
        }
    }
}

@Composable
fun SelectionBox(selected: Boolean, modifier: Modifier = Modifier, size: Dp = 16.dp, border: Dp = 1.dp, mark: ImageVector = AppIcons.Check) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier.size(size + 4.dp).padding(2.dp)
            .then(if (selected) Modifier.background(scheme.primary, shape) else Modifier.border(border, scheme.boxEdge, shape)),
        contentAlignment = Alignment.Center,
    ) { if (selected) Icon(mark, null, Modifier.size(size - 2.dp), tint = scheme.onPrimary) }
}

@Composable
fun SearchBox(iconSize: Dp, color: Color, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.background(color, MaterialTheme.shapes.small).padding(start = Space.m),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Search, null, Modifier.size(iconSize), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
fun <T> SegmentedChoice(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().background(scheme.secondaryContainer, MaterialTheme.shapes.medium).padding(Space.xs)) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .background(if (on) scheme.primary else Color.Transparent, MaterialTheme.shapes.small)
                    .selectable(on, role = Role.RadioButton) { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (on) scheme.onPrimary else scheme.onSecondaryContainer,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Column(
        modifier.fillMaxWidth().padding(Space.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            body,
            Modifier.widthIn(max = 320.dp).padding(bottom = Space.l),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        action()
    }
}

/** Swallows touches while work that must not be interrupted runs, and covers the screen unless hidden. */
@Composable
internal fun BusyCover(modifier: Modifier = Modifier, visible: Boolean = true, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .then(if (visible) Modifier.background(Palette.Black.copy(alpha = 0.64f)) else Modifier)
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .then(modifier),
        contentAlignment = Alignment.Center,
    ) { if (visible) content() }
}

/** Quick work ends before its message would show. */
@Composable
internal fun isShownAfter(delayMillis: Long): Boolean {
    var shown by remember { mutableStateOf(delayMillis == 0L) }
    LaunchedEffect(Unit) {
        delay(delayMillis)
        shown = true
    }
    return shown
}

@Composable
fun BusyOverlay(message: String, delayMillis: Long = 0, blocksBack: Boolean = false) {
    if (blocksBack) BackAction {}
    BusyCover(visible = isShownAfter(delayMillis)) {
        BusyCard(message)
    }
}

@Composable
fun BusyCard(message: String) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier.padding(horizontal = Space.xl, vertical = Space.l),
            horizontalArrangement = Arrangement.spacedBy(Space.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
            Text(message, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
fun DialogCard(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismiss) {
        LimitTextScale {
            Surface(Modifier.width(320.dp), shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 20.dp)) {
                    Text(title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    content()
                }
            }
        }
    }
}

@Composable
fun ConfirmDialog(title: String, body: String?, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, destructive: Boolean = true) {
    DialogCard(title, onDismiss) {
        if (body != null) {
            // One line stands in the middle; more lines fill the width and start at the left.
            Box(Modifier.fillMaxWidth().padding(top = Space.m), contentAlignment = Alignment.Center) {
                Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            val scheme = MaterialTheme.colorScheme
            DialogButton("Cancel", scheme.onSurface, scheme.secondaryContainer, onDismiss)
            val (ink, fill) = if (destructive) scheme.error to scheme.error.copy(alpha = 0.3f) else scheme.onPrimary to scheme.primary
            DialogButton(confirm, ink, fill) { onDismiss(); onConfirm() }
        }
    }
}

@Composable
fun UnsavedChangesDialog(onDiscard: () -> Unit, onDismiss: () -> Unit) =
    ConfirmDialog("Unsaved Changes", "Leaving will discard the unsaved changes.", "Discard", onDiscard, onDismiss)

@Composable
fun DiscardScansDialog(onDiscard: () -> Unit, onDismiss: () -> Unit) = ConfirmDialog("Discard your scans?", body = null, "Discard", onDiscard, onDismiss)

@Composable
private fun RowScope.DialogButton(text: String, color: Color, background: Color, onClick: () -> Unit) {
    Box(
        Modifier.weight(1f).heightIn(min = 41.dp).clip(MaterialTheme.shapes.small).background(background)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = color, style = MaterialTheme.typography.titleSmall) }
}

@Composable
fun AppMenu(open: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) = DropdownMenu(open, onDismiss) {
    LimitTextScale { content() }
}

@Composable
fun AppAlertDialog(title: String, onDismiss: () -> Unit, confirmButton: @Composable () -> Unit = {}, content: @Composable () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { LimitTextScale { Text(title) } },
    text = { LimitTextScale(content) },
    confirmButton = { LimitTextScale(confirmButton) },
    dismissButton = { LimitTextScale { TextButton(onClick = onDismiss) { Text("Cancel") } } },
)

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    confirm: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    hint: String? = null,
    allowEmpty: Boolean = false,
) {
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    val valid = allowEmpty || value.text.isNotBlank()
    val submit = {
        if (valid) {
            onDismiss()
            onConfirm(value.text.trim())
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AppAlertDialog(title, onDismiss, confirmButton = { TextButton(onClick = submit, enabled = valid) { Text(confirm) } }) {
        OutlinedTextField(
            value,
            onValueChange = { value = it },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            singleLine = true,
            supportingText = hint?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
        )
    }
}

@Composable
fun RenameDocumentDialog(title: String, onRename: (String) -> Unit, onDismiss: () -> Unit) =
    TextInputDialog("Rename document", title, "Rename", onRename, onDismiss)

@Composable
fun TagsDialog(tags: List<String>, onSave: (List<String>) -> Unit, onDismiss: () -> Unit) = TextInputDialog(
    "Tags", tags.joinToString(", "), "Save", { onSave(it.split(',')) }, onDismiss,
    hint = "Separate tags with commas", allowEmpty = true,
)

@Composable
fun DeletePagesDialog(count: Int, totalCount: Int, onDelete: () -> Unit, onDismiss: () -> Unit) = ConfirmDialog(
    if (count == 1) "Delete this page?" else "Delete $count pages?",
    if (count == totalCount) "No page is left then, so the document is deleted too." else "This cannot be undone.",
    "Delete", onDelete, onDismiss,
)

@Composable
fun DeletablePage(
    path: String,
    description: String,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    colorFilter: ColorFilter? = null,
    deletable: Boolean = true,
    quarterTurns: Int = 0,
    margin: Dp = Space.l,
    cover: @Composable BoxScope.() -> Unit = {},
) {
    var pageRatio by remember { mutableStateOf<Float?>(null) }
    var loadedPath by remember { mutableStateOf<String?>(null) }
    val turn = remember { PageTurn(quarterTurns) }
    LaunchedEffect(turn.quarterTurns) { turn.settle() }
    BoxWithConstraints(modifier.fillMaxSize().padding(margin), contentAlignment = Alignment.Center) {
        val slotRatio = maxWidth / maxHeight
        // Until the image is loaded its shape is unknown and it fills the space.
        Box((pageRatio?.let { Modifier.aspectRatio(it) } ?: Modifier.fillMaxSize()).graphicsLayer {
            rotationZ = turn.degrees
            scaleX = turn.scale
            scaleY = turn.scale
        }) {
            AsyncImage(
                // Decoded in full for zooming in, with the image before it in its place until then.
                model = ImageRequest.Builder(LocalPlatformContext.current).data(path).size(Size.ORIGINAL)
                    .memoryCacheKey(path).placeholderMemoryCacheKey(loadedPath).build(),
                contentDescription = description,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                colorFilter = colorFilter,
                onSuccess = { loaded ->
                    val ratio = loaded.painter.intrinsicSize.run { if (height > 0) width / height else null }
                    turn.start(quarterTurns, pageRatio, ratio, slotRatio)
                    pageRatio = ratio
                    loadedPath = path
                },
            )
            cover()
            if (pageRatio != null && deletable && !turn.running) DeleteBadge(onDelete)
        }
    }
}

private const val TURN_MILLIS = 250

/** Shows a page that was just turned as it lay before, and lets it swing into place. */
private class PageTurn(quarterTurns: Int) {
    var quarterTurns by mutableIntStateOf(quarterTurns)
        private set
    private var startDegrees = 0f
    private var startScale = 1f
    private var left by mutableFloatStateOf(0f)

    val running get() = left > 0f
    val degrees get() = startDegrees * left
    val scale get() = 1f + (startScale - 1f) * left

    fun start(turns: Int, oldRatio: Float?, newRatio: Float?, slotRatio: Float) {
        if (turns == quarterTurns) return
        val change = (turns - quarterTurns).mod(4)
        quarterTurns = turns
        startDegrees = if (change == 3) 90f else change * -90f
        startScale = if (change != 2 && oldRatio != null && newRatio != null) minOf(oldRatio, slotRatio) / minOf(1f, slotRatio / newRatio) else 1f
        left = 1f
    }

    suspend fun settle() {
        if (running) animate(1f, 0f, animationSpec = tween(TURN_MILLIS)) { value, _ -> left = value }
    }
}

@Composable
private fun DeleteBadge(onDelete: () -> Unit) {
    IconButton(onDelete) {
        Box(Modifier.size(24.dp).background(Palette.Black.copy(alpha = 0.55f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(AppIcons.Trash, "Delete page", Modifier.size(18.dp), tint = Palette.White)
        }
    }
}

@Composable
fun RoundToolButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.clickable(role = Role.Button, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        RoundIcon(icon, description = null)
        Text(label, Modifier.padding(top = Space.xs), style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

/** For a button that lies over a picture. */
@Composable
fun RoundIconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    IconButton(onClick, modifier) { RoundIcon(icon, label) }

@Composable
private fun RoundIcon(icon: ImageVector, description: String?) =
    Box(Modifier.size(36.dp).background(MaterialTheme.colorScheme.background, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, description, Modifier.size(20.dp))
    }

fun Modifier.dashedBorder(color: Color) = drawBehind {
    drawRoundRect(color, cornerRadius = CornerRadius(4.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = dashes()))
}

private const val NOTICE_MILLIS = 1500L

/** Says for a moment that something was saved, without being in the way. */
@Composable
fun SavedNotice(onEnd: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(NOTICE_MILLIS)
        onEnd()
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.size(91.dp).background(Palette.Black.copy(alpha = 0.8f), MaterialTheme.shapes.large),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s, Alignment.CenterVertically),
        ) {
            Icon(AppIcons.BoldCheck, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
            Text("Saved", color = Palette.White, style = MaterialTheme.typography.bodySmall)
        }
    }
}
