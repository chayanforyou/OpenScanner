package io.github.chayanforyou.scanner.feature.export

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.ShareTarget
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.rememberShareTargets
import io.github.chayanforyou.scanner.domain.model.Destination
import io.github.chayanforyou.scanner.domain.model.ExportFormat
import io.github.chayanforyou.scanner.domain.model.ExportedFile

/** Writes the files of a document and hands them to the app that was chosen, before or after they were written. */
internal class ShareFlow(private val viewModel: ExportViewModel) {
    private var receiver: ShareTarget? = null

    /** Waiting for an app to be chosen. */
    var files by mutableStateOf(emptyList<ExportedFile>())

    fun start(format: ExportFormat, app: ShareTarget? = null, destination: Destination = Destination.Share) {
        val state = viewModel.state.value
        if (state.working || state.pages.isEmpty()) return
        receiver = app
        viewModel.send(ExportEvent.FormatChosen(format))
        viewModel.send(ExportEvent.Export(destination))
    }

    /** Returns false when an app still has to be chosen. */
    fun deliver(written: List<ExportedFile>): Boolean {
        val app = receiver
        if (app == null) {
            files = written
            return false
        }
        rememberSharedTo(app.packageName)
        app.send(written.map(ExportedFile::path))
        return true
    }

    fun rememberSharedTo(app: String) = viewModel.send(ExportEvent.SharedTo(app))
}

private const val QUICK_APPS = 4

/** The apps shared to most likely, and More for all others. [onShare] gets null for More. */
@Composable
internal fun ShareAppsCard(
    title: String, recentApps: List<String>, onShare: (ShareTarget?) -> Unit, titleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    action: @Composable () -> Unit = {},
) = Surface(Modifier.padding(horizontal = Space.l).fillMaxWidth(), MaterialTheme.shapes.large, MaterialTheme.colorScheme.surfaceContainer) {
    val quickApps = rememberShareTargets("application/pdf", severalFiles = false).orEmpty()
        .distinctBy { it.packageName }.inShareOrder(recentApps) { it.packageName }.take(QUICK_APPS)
    Column(Modifier.height(119.dp)) {
        Row(Modifier.fillMaxWidth().height(36.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), color = titleColor, style = MaterialTheme.typography.bodyMedium)
            action()
        }
        Row(Modifier.padding(top = Space.m)) {
            val slot = Modifier.weight(1f)
            quickApps.forEach { app -> ShareTile(app.appName, { onShare(app) }, slot) { Image(app.icon, null, Modifier.size(28.dp)) } }
            ShareTile("More", { onShare(null) }, slot) { Icon(AppIcons.MoreSideways, null, Modifier.size(24.dp), tint = Palette.Grey4) }
            repeat(QUICK_APPS - quickApps.size) { Spacer(slot) }
        }
    }
}

@Composable
private fun ShareTile(label: String, onClick: () -> Unit, modifier: Modifier, icon: @Composable () -> Unit) = Column(
    modifier.clickable(role = Role.Button, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally,
) {
    Box(Modifier.size(40.dp).background(Palette.Grey1, MaterialTheme.shapes.small), contentAlignment = Alignment.Center) { icon() }
    Text(label, Modifier.padding(top = Space.s), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
