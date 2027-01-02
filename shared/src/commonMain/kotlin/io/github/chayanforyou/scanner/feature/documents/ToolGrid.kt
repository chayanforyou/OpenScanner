package io.github.chayanforyou.scanner.feature.documents

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.ToolIcons
import io.github.chayanforyou.scanner.core.ui.toolLabel
import io.github.chayanforyou.scanner.domain.model.Folder
import io.github.chayanforyou.scanner.feature.camera.ScanMode
import io.github.chayanforyou.scanner.feature.pdftools.PdfTool
import io.github.chayanforyou.scanner.feature.pdftools.pdfToolSections

internal class ToolItem(
    val icon: ImageVector,
    val label: String,
    val accent: Color = Palette.Brand,
    /** For icons of one colour; the others bring their own. */
    val tint: Color = Color.Unspecified,
    val onClick: () -> Unit,
)

internal class ToolCatalog(
    openCamera: (ScanMode) -> Unit,
    importImages: () -> Unit,
    importFiles: () -> Unit,
    importSeparately: () -> Unit,
    openPdfTools: () -> Unit,
    openPdfTool: (PdfTool) -> Unit,
    createFolder: () -> Unit,
    showAllTools: () -> Unit,
) {
    private val idCards = ToolItem(ToolIcons.IdCards, "ID Cards") { openCamera(ScanMode.IdCards) }
    private val extractText = ToolItem(ToolIcons.ExtractText, "Extract Text") { openCamera(ScanMode.Text) }
    private val book = ToolItem(ToolIcons.Book, "Book") { openCamera(ScanMode.Book) }
    private val importFiles = ToolItem(ToolIcons.ImportFiles, "Import Files", Palette.ToolBlue, onClick = importFiles)
    private val importSeparately = ToolItem(ToolIcons.ImportSeparately, "Import Separately", Palette.ToolBlue, onClick = importSeparately)
    private val importImages = ToolItem(ToolIcons.ImportPictures, "Import Images", onClick = importImages)

    val home = listOf(
        ToolItem(ToolIcons.SmartScan, "Smart Scan") { openCamera(ScanMode.Document) },
        ToolItem(ToolIcons.PdfTools, "PDF Tools", Palette.ToolRed, onClick = openPdfTools),
        ToolItem(ToolIcons.ImportImages, "Import Images", Palette.ToolBlue, onClick = importImages),
        this.importFiles,
        idCards,
        extractText,
        book,
        ToolItem(ToolIcons.All, "All", onClick = showAllTools),
    )
    val files = listOf(this.importFiles, this.importImages, ToolItem(ToolIcons.CreateFolder, "Create Folder", Palette.ToolBlue, onClick = createFolder))
    val sections = listOf("Scan" to listOf(idCards, extractText, book), "Import" to listOf(this.importImages, this.importFiles, this.importSeparately)) + pdfToolSections(openPdfTool)
}

internal enum class ToolGridStyle(val columnGap: Dp, val rowGap: Dp, val tintedCircles: Boolean) {
    Home(columnGap = 8.dp, rowGap = 8.dp, tintedCircles = false),
    Tools(columnGap = 16.dp, rowGap = 16.dp, tintedCircles = true),
}

private const val TOOLS_PER_ROW = 4

@Composable
internal fun ToolGrid(tools: List<ToolItem>, style: ToolGridStyle) {
    Column(verticalArrangement = Arrangement.spacedBy(style.rowGap)) {
        tools.chunked(TOOLS_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(style.columnGap)) {
                row.forEach { ToolCell(it, style, Modifier.weight(1f)) }
                repeat(TOOLS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
internal fun ToolSections(sections: List<Pair<String, List<ToolItem>>>) = sections.forEach { (title, items) ->
    Text(title, Modifier.offset(x = -Space.xs).padding(top = 20.dp, bottom = Space.l), style = MaterialTheme.typography.titleSmall)
    ToolGrid(items, ToolGridStyle.Tools)
}

@Composable
private fun ToolCell(tool: ToolItem, style: ToolGridStyle, modifier: Modifier) {
    val typography = MaterialTheme.typography
    val labelStyle = if (style.tintedCircles) typography.labelSmall else typography.toolLabel
    Column(
        modifier.clickable(role = Role.Button, onClick = tool.onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(44.dp).then(
                if (style.tintedCircles) Modifier.background(tool.accent.copy(alpha = 0.12f), CircleShape)
                else Modifier.border(Dp.Hairline, MaterialTheme.colorScheme.outlineVariant, CircleShape),
            ),
            contentAlignment = Alignment.Center,
        ) { Icon(tool.icon, null, Modifier.size(24.dp), tint = tool.tint) }
        Text(
            tool.label,
            if (style.tintedCircles) Modifier.padding(top = Space.xs)
            else Modifier.padding(top = 6.dp).wrapContentWidth(unbounded = true),
            style = labelStyle, textAlign = TextAlign.Center, maxLines = 2,
        )
    }
}
