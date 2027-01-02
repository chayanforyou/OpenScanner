package io.github.chayanforyou.scanner.feature.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.chayanforyou.scanner.core.ui.AppIconButton
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.barTitle
import io.github.chayanforyou.scanner.core.ui.polygon
import io.github.chayanforyou.scanner.core.ui.topCorners
import io.github.chayanforyou.scanner.domain.model.Guide
import kotlin.math.roundToInt

private val CardWidth = 290.dp
private val ArrowHeight = 12.dp
private val PictureHeight = 218.dp

@Composable
internal fun ImportFilesGuide(ready: Boolean, tile: Rect, onImport: () -> Unit) = OnceGuide(Guide.ImportFiles, ready, delayMillis = 200, tile) { close ->
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .layout { measurable, constraints ->
                val card = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                val left = (tile.left + 18.dp.toPx()).roundToInt().coerceAtMost(constraints.maxWidth - card.width).coerceAtLeast(0)
                val top = (tile.bottom + Space.s.toPx()).roundToInt().coerceAtMost(constraints.maxHeight - card.height).coerceAtLeast(0)
                layout(constraints.maxWidth, constraints.maxHeight) { card.place(left, top) }
            }
            .width(CardWidth)
            .drawBehind {
                val tip = Offset(38.dp.toPx(), 0f)
                val base = ArrowHeight.toPx()
                drawPath(polygon(listOf(tip, tip + Offset(base, base), tip + Offset(-base, base))), scheme.surfaceContainerHighest)
            }
            .padding(top = ArrowHeight)
            .clip(MaterialTheme.shapes.large).background(scheme.surfaceContainer),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(PictureHeight).background(scheme.surfaceContainerHighest)) {
            PhoneWithFiles(Modifier.align(Alignment.BottomCenter))
            AppIconButton(
                AppIcons.Close, "Close", close,
                Modifier.align(Alignment.TopEnd).padding(Space.l).size(32.dp).background(scheme.onSurface.copy(alpha = 0.12f), CircleShape).padding(Space.s),
            )
        }
        Text("New Features", Modifier.padding(top = Space.l), style = MaterialTheme.typography.barTitle)
        Text(
            "Supports PDF, JPG, PNG and other picture files.",
            Modifier.padding(horizontal = 45.dp).padding(top = Space.m, bottom = Space.l),
            color = scheme.onSurface.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.outlineVariant))
        Box(
            Modifier.fillMaxWidth().height(43.dp).clickable(role = Role.Button) {
                close()
                onImport()
            },
            contentAlignment = Alignment.Center,
        ) { Text("Import", color = scheme.primary, style = MaterialTheme.typography.barTitle) }
    }
}

private val FileKinds = listOf("PDF" to Palette.ToolRed, "JPG" to Palette.ToolAmber, "PNG" to Palette.ToolBlue, "WEBP" to Palette.ToolGreen)

/** The upper part of a phone that lists files. */
@Composable
private fun PhoneWithFiles(modifier: Modifier) {
    val outline = topCorners(20.dp)
    Column(
        modifier.size(192.dp, 167.dp).clipToBounds().background(Palette.White, outline).border(4.dp, Palette.Black, outline)
            .padding(start = 26.dp, top = 19.dp),
        Arrangement.spacedBy(16.dp),
    ) {
        FileKinds.forEach { (name, color) ->
            Row(Modifier.requiredHeight(23.dp), Arrangement.spacedBy(Space.s), Alignment.CenterVertically) {
                Box(Modifier.size(21.dp, 23.dp).background(color, MaterialTheme.shapes.small), contentAlignment = Alignment.Center) {
                    Text(name.take(1), color = Palette.White, style = MaterialTheme.typography.labelMedium)
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (width in listOf(48.dp, 78.dp)) Spacer(Modifier.size(width, 6.dp).background(Palette.Grey3))
                }
            }
        }
    }
}
