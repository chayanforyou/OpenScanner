package io.github.chayanforyou.scanner.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
