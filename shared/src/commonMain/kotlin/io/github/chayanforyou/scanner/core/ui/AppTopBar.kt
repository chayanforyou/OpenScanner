package io.github.chayanforyou.scanner.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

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
