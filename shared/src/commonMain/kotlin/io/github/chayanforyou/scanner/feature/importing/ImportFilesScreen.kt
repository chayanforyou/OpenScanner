package io.github.chayanforyou.scanner.feature.importing

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppTopBar
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.ToolIcons
import io.github.chayanforyou.scanner.core.ui.importTitle
import io.github.chayanforyou.scanner.core.ui.rememberFilePicker
import io.github.chayanforyou.scanner.core.ui.sourceName

@Composable
fun ImportFilesScreen(separately: Boolean, onPicked: (List<String>) -> Unit, onOpenPhotos: () -> Unit, onBack: () -> Unit) {
    val picker = rememberFilePicker(onPicked)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            AppTopBar(if (separately) "Import Separately" else "Import Files", onBack, backIcon = AppIcons.BoldBack, titleOffset = DpOffset((-4).dp, 1.dp), titleStyle = MaterialTheme.typography.importTitle)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
                Text(
                    if (separately) "Each PDF becomes a document of its own" else "Supports PDF and image files", Modifier.padding(start = 22.dp, top = 11.dp, bottom = 17.3.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                )
                SourceRow(rememberVectorPainter(ToolIcons.FileManager), "File manager", picker.browse)
                if (!separately) SourceRow(rememberVectorPainter(ToolIcons.PhotoLibrary), "Images", onOpenPhotos)
                picker.apps.forEach { SourceRow(it.icon, it.name, it.open) }
            }
        }
    }
}

@Composable
private fun SourceRow(icon: Painter, name: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(56.4.dp).clickable(role = Role.Button, onClick = onClick).padding(start = 22.dp, end = Space.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(icon, null, Modifier.size(36.dp))
        Text(name, Modifier.padding(start = 14.dp).offset(y = 0.7.dp), style = MaterialTheme.typography.sourceName, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
