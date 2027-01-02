package io.github.chayanforyou.scanner.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun rememberUnavailableNotice(snackbar: SnackbarHostState): (toolName: String) -> Unit {
    val scope = rememberCoroutineScope()
    return remember(snackbar, scope) { { toolName -> scope.launch { snackbar.showSnackbar("$toolName is not available yet") } } }
}

private const val NOTICE_MILLIS = 1500L

/** Says for a moment that something was saved, without being in the way. */
@Composable
fun SavedNotice(onEnd: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(NOTICE_MILLIS)
        onEnd()
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.size(91.dp).background(Palette.Black.copy(alpha = 0.8f), MaterialTheme.shapes.large),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s, Alignment.CenterVertically),
        ) {
            Icon(AppIcons.BoldCheck, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
            Text("Saved", color = Palette.White, style = MaterialTheme.typography.bodySmall)
        }
    }
}
