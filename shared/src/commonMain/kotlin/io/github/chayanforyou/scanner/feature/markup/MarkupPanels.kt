package io.github.chayanforyou.scanner.feature.markup

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import io.github.chayanforyou.scanner.core.ui.AppButton
import io.github.chayanforyou.scanner.core.ui.AppIconButton
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.BackAction
import io.github.chayanforyou.scanner.core.ui.BarSlider
import io.github.chayanforyou.scanner.core.ui.ButtonSize
import io.github.chayanforyou.scanner.core.ui.ColorChoice
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.ToolButton
import io.github.chayanforyou.scanner.core.ui.ToolSheet
import io.github.chayanforyou.scanner.core.ui.drawSignature
import io.github.chayanforyou.scanner.domain.model.Ink
import io.github.chayanforyou.scanner.domain.model.PlacedMark
import io.github.chayanforyou.scanner.domain.model.Signature
import io.github.chayanforyou.scanner.domain.model.SignatureMark
import io.github.chayanforyou.scanner.domain.model.TextMark

private val MarkColors = Palette.MarkColors.map { it.toArgb() }
private const val BOLDEST = 3f

internal val FirstBrush = Ink(Palette.Remove.toArgb(), opacity = 1f, size = 0.26f)

internal val Ink.drawnColor: Int get() = Color(color).copy(alpha = opacity).toArgb()

@Composable
private fun PanelColumn(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(Space.m), content = content,
)

@Composable
private fun NamedSlider(name: String, value: Float, onChange: (Float) -> Unit, fill: Brush = SolidColor(MaterialTheme.colorScheme.outline)) =
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text(name, style = MaterialTheme.typography.bodySmall)
        BarSlider(value, onChange, name, fill = fill)
    }

@Composable
internal fun InkPanel(ink: Ink, onChange: (Ink) -> Unit, hasColor: Boolean) = PanelColumn {
    if (hasColor) {
        ColorChoice(MarkColors, ink.color, { onChange(ink.copy(color = it)) })
        val color = Color(ink.color)
        NamedSlider("Opacity", ink.opacity, { onChange(ink.copy(opacity = it.coerceAtLeast(0.05f))) }, Brush.horizontalGradient(listOf(color.copy(alpha = 0.1f), color)))
    }
    NamedSlider("Size", ink.size, { onChange(ink.copy(size = it)) })
}

@Composable
internal fun EraserPanel(size: Float, onChange: (Float) -> Unit) = PanelColumn { NamedSlider("Size", size, onChange) }

/** What can be changed on a signature or text that lies on the page. */
@Composable
internal fun MarkPanel(
    mark: PlacedMark,
    onChange: (PlacedMark) -> Unit,
    onEditText: () -> Unit,
    onApplyToAll: (() -> Unit)?,
    onClose: () -> Unit,
) = ToolSheet {
    BackAction(onBack = onClose)
    Row(Modifier.fillMaxWidth().padding(start = Space.l, end = Space.xs), verticalAlignment = Alignment.CenterVertically) {
        Text("Edit", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        TextButton(onClose) { Text("OK", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium) }
    }
    PanelColumn {
        when (mark) {
            is SignatureMark -> {
                NamedSlider("Thickness", mark.boldness / BOLDEST, { onChange(mark.copy(boldness = (it * BOLDEST).coerceAtLeast(0.2f))) })
                ColorChoice(MarkColors, mark.color, { onChange(mark.copy(color = it)) })
            }
            is TextMark -> ColorChoice(MarkColors, mark.color, { onChange(mark.copy(color = it)) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            if (mark is TextMark) AppButton("Edit text", onEditText, quiet = true, size = ButtonSize.Bar)
            if (onApplyToAll != null) AppButton("Apply to all pages", { onApplyToAll(); onClose() }, quiet = true, size = ButtonSize.Bar)
        }
    }
}

@Composable
internal fun WatermarkPanel(mark: TextMark, onChange: (TextMark) -> Unit) = PanelColumn {
    val color = Color(mark.color)
    ColorChoice(MarkColors, color.copy(alpha = 1f).toArgb(), { onChange(mark.copy(color = Color(it).copy(alpha = color.alpha).toArgb())) })
    NamedSlider(
        "Opacity", color.alpha, { onChange(mark.copy(color = color.copy(alpha = it.coerceAtLeast(0.05f)).toArgb())) },
        Brush.horizontalGradient(listOf(color.copy(alpha = 0.1f), color.copy(alpha = 1f))),
    )
    // The middle of the bar is level text.
    val tilt = (mark.frame.degrees + 180).mod(360f) / 360
    NamedSlider("Angle", tilt, { onChange(mark.copy(frame = mark.frame.copy(degrees = it * 360 - 180))) })
}

@Composable
internal fun SignatureSheet(
    signatures: List<Signature>,
    onUse: (Signature) -> Unit,
    onDraw: () -> Unit,
    onForget: (Signature) -> Unit,
    onClose: () -> Unit,
) = ToolSheet {
    var managing by remember { mutableStateOf(false) }
    BackAction(onBack = onClose)
    Row(Modifier.fillMaxWidth().padding(start = Space.m, end = Space.xs), verticalAlignment = Alignment.CenterVertically) {
        Text("Signature", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        if (signatures.isNotEmpty()) TextButton({ managing = !managing }) {
            Text(if (managing) "Done" else "Manage", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
        }
        AppIconButton(AppIcons.Close, "Close", onClose)
    }
    if (signatures.isEmpty()) {
        Text(
            "No signatures yet. Add one:", Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(vertical = Space.s, horizontal = Space.m),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
        )
    }
    LazyRow(
        Modifier.fillMaxWidth().padding(vertical = Space.m), horizontalArrangement = Arrangement.spacedBy(Space.m),
        contentPadding = PaddingValues(horizontal = Space.l), verticalAlignment = Alignment.CenterVertically,
    ) {
        item { ToolButton(AppIcons.Brush, "Draw", onDraw, Modifier.size(64.dp, 56.dp)) }
        items(signatures) { signature ->
            Box {
                Canvas(
                    Modifier.size(112.dp, 56.dp).background(Palette.White, MaterialTheme.shapes.small)
                        .clickable(enabled = !managing, role = Role.Button) { onUse(signature) }.semantics { contentDescription = "Use signature" }.padding(Space.s),
                ) {
                    val width = minOf(size.width, size.height * signature.aspectRatio)
                    drawContext.transform.translate((size.width - width) / 2, (size.height - width / signature.aspectRatio) / 2)
                    drawSignature(signature, width)
                }
                if (managing) AppIconButton(AppIcons.Trash, "Delete signature", { onForget(signature) }, Modifier.align(Alignment.Center).background(Palette.Black.copy(alpha = 0.5f), MaterialTheme.shapes.small))
            }
        }
    }
}

/** The dimmed page stays in sight behind it; a touch there changes nothing, so typed text is not lost. */
@Composable
internal fun TextEntry(initial: String, hint: String, title: String?, onConfirm: (String) -> Unit, onCancel: () -> Unit, selectsAll: Boolean = true) {
    val field = rememberTextFieldState(initial, TextRange(if (selectsAll) 0 else initial.length, initial.length))
    val focus = remember { FocusRequester() }
    val scheme = MaterialTheme.colorScheme
    LaunchedEffect(Unit) { focus.requestFocus() }
    BackAction(onBack = onCancel)
    Box(
        Modifier.fillMaxSize().background(Palette.Black.copy(alpha = 0.5f)).clickable(interactionSource = null, indication = null) {}.imePadding(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        ToolSheet {
            Column(Modifier.padding(Space.l), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.l)) {
                if (title != null) Text(title, style = MaterialTheme.typography.titleMedium)
                Box(Modifier.fillMaxWidth().height(64.dp).background(scheme.outlineVariant, MaterialTheme.shapes.small).padding(Space.s), contentAlignment = Alignment.CenterStart) {
                    if (field.text.isEmpty()) Text(hint, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    BasicTextField(
                        field, Modifier.fillMaxWidth().focusRequester(focus),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface), cursorBrush = SolidColor(scheme.primary),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    AppButton("Cancel", onCancel, Modifier.weight(1f), quiet = true, size = ButtonSize.Tall)
                    AppButton("Confirm", { onConfirm(field.text.trim().toString()) }, Modifier.weight(1f), enabled = field.text.isNotBlank(), size = ButtonSize.Tall)
                }
            }
        }
    }
}

/** Opens or closes its settings when it is touched while in use. */
@Composable
internal fun PenButton(icon: ImageVector, name: String, inUse: Boolean, onClick: () -> Unit, enabled: Boolean = true, tint: Color = MaterialTheme.colorScheme.onSurface) =
    ToolButton(
        icon, name, onClick,
        Modifier.size(92.dp, 56.dp).background(if (inUse) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent, MaterialTheme.shapes.small),
        enabled, tint,
    )

@Composable
internal fun PanelDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
