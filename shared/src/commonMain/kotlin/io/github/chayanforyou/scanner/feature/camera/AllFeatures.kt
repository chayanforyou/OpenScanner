package io.github.chayanforyou.scanner.feature.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppSheet
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.screenSheetTitle
import io.github.chayanforyou.scanner.core.ui.sheetTitle

private val FeatureSections = listOf(
    "Scan Documents" to listOf(ScanMode.Document, ScanMode.IdCards, ScanMode.Book),
    "Convert Formats" to listOf(ScanMode.Word),
    "Doc Tools" to listOf(ScanMode.Sign, ScanMode.Text),
    "Enhance Images" to listOf(ScanMode.Erase),
)
private const val FEATURES_PER_ROW = 4

private val ScanMode.lineIcon: ImageVector
    get() = when (this) {
        ScanMode.Document -> AppIcons.PageLines
        ScanMode.Text -> AppIcons.TextScan
        ScanMode.Word -> AppIcons.ToWord
        ScanMode.Sign -> AppIcons.Sign
        ScanMode.Erase -> AppIcons.Eraser
        ScanMode.IdCards -> AppIcons.CardLines
        ScanMode.Book -> AppIcons.OpenBook
    }

@Composable
internal fun AllFeaturesSheet(roomAbove: Dp, onChoose: (ScanMode) -> Unit, onDismiss: () -> Unit) = AppSheet(
    "All Features", onDismiss,
    titleStyle = MaterialTheme.typography.screenSheetTitle, closeSize = 24.dp, closeColor = Palette.Night1,
    roomAbove = roomAbove, headerColor = Palette.Black, bodyColor = Palette.Black,
) { closeThen ->
    HiddenStatusBar()
    Column(Modifier.padding(horizontal = Space.m)) {
        FeatureSections.forEachIndexed { index, (title, modes) ->
            if (index > 0) HorizontalDivider(Modifier.padding(top = Space.s, bottom = 3.dp), color = Palette.White.copy(alpha = 0.14f))
            Text(title, Modifier.padding(start = 2.dp).height(35.dp).wrapContentHeight(), style = MaterialTheme.typography.sheetTitle)
            modes.chunked(FEATURES_PER_ROW).forEach { row ->
                Row {
                    row.forEach { mode -> Feature(mode, { closeThen { onChoose(mode) } }, Modifier.weight(1f)) }
                    repeat(FEATURES_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun Feature(mode: ScanMode, onClick: () -> Unit, modifier: Modifier) = Column(
    modifier.padding(vertical = Space.xs).clickable(role = Role.Button, onClick = onClick).padding(top = Space.xs),
    Arrangement.spacedBy(Space.xs), Alignment.CenterHorizontally,
) {
    Box(Modifier.size(48.dp).background(Palette.Night1, MaterialTheme.shapes.small), contentAlignment = Alignment.Center) {
        Icon(mode.lineIcon, null, Modifier.size(32.dp), tint = Palette.White)
    }
    Text(mode.label, color = Palette.White, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
}
