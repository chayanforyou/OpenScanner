package io.github.chayanforyou.scanner.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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

/** The filled tick that ends a tool row. */
@Composable
fun AcceptButton(description: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Surface(
        onClick, modifier.size(56.dp, 32.dp), enabled,
        shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 1f else 0.5f),
    ) { Icon(AppIcons.Check, description, Modifier.padding(Space.xs)) }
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
