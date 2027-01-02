package io.github.chayanforyou.scanner.feature.export

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppSheet
import io.github.chayanforyou.scanner.core.ui.SavedNotice
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.rememberFileSharer
import io.github.chayanforyou.scanner.core.ui.rememberLocalSaver
import io.github.chayanforyou.scanner.core.ui.rememberShareTargets
import io.github.chayanforyou.scanner.domain.model.ExportedFile
import kotlinx.coroutines.launch

private const val APPS_PER_ROW = 4

private val USUAL_APPS = listOf("com.google.android.gm", "com.whatsapp", "com.facebook.orca", "org.telegram.messenger")

/** The apps of [recentApps] come first, then the usual ones, then the others as they were. */
internal fun <T> List<T>.inShareOrder(recentApps: List<String>, packageName: (T) -> String): List<T> {
    val first = (recentApps + USUAL_APPS).distinct()
    return sortedBy { first.indexOf(packageName(it)).takeIf { rank -> rank >= 0 } ?: first.size }
}

internal const val SAVE_TO_LOCAL = "Save to Local"
internal const val NOT_SAVED = "The document could not be saved. Check free storage and the save folder in the settings."

/** Save to Local and the apps that take [files], or the share sheet of the system where it does not tell which there are. */
@Composable
internal fun ShareViaSheet(files: List<ExportedFile>, recentApps: List<String>, saveFolder: String?, onSent: (app: String) -> Unit, onDismiss: () -> Unit) {
    val mimeType = files.first().mimeType
    val paths = files.map { it.path }
    val targets = rememberShareTargets(mimeType, files.size > 1)?.inShareOrder(recentApps) { it.packageName } ?: return
    if (targets.isEmpty()) {
        val share = rememberFileSharer()
        LaunchedEffect(files) {
            share(paths, mimeType)
            onDismiss()
        }
        return
    }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf(false) }
    val saveToLocal = rememberLocalSaver(saveFolder) { done -> if (done) saved = true else scope.launch { snackbar.showSnackbar(NOT_SAVED) } }
    if (saved) return SavedNotice(onDismiss)
    AppSheet(
        "Share via", onDismiss, MaterialTheme.typography.bodyLarge, titleInset = Space.xl, opensFully = true, tallest = 0.74f, headerColor = MaterialTheme.colorScheme.background,
        snackbar = snackbar,
    ) { closeThen ->
        Column(Modifier.padding(vertical = Space.m), verticalArrangement = Arrangement.spacedBy(23.dp)) {
            // Null stands for Save to Local.
            (listOf(null) + targets).chunked(APPS_PER_ROW).forEach { row ->
                Row {
                    row.forEach { target ->
                        val slot = Modifier.weight(1f)
                        if (target == null) ShareViaTile(SAVE_TO_LOCAL, { saveToLocal(paths, mimeType) }, slot) {
                            Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                                Icon(AppIcons.FolderSave, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                        else ShareViaTile(target.name, { closeThen { onSent(target.packageName); target.send(paths) } }, slot) { Image(target.icon, null, Modifier.size(48.dp)) }
                    }
                    repeat(APPS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun ShareViaTile(label: String, onClick: () -> Unit, modifier: Modifier, icon: @Composable () -> Unit) = Column(
    modifier.clickable(role = Role.Button, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally,
) {
    icon()
    Text(
        label, Modifier.padding(horizontal = Space.xs).padding(top = 10.dp),
        style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
}
