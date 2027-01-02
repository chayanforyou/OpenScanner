package io.github.chayanforyou.scanner.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Swallows touches while work that must not be interrupted runs, and covers the screen unless hidden. */
@Composable
internal fun BusyCover(modifier: Modifier = Modifier, visible: Boolean = true, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .then(if (visible) Modifier.background(Palette.Black.copy(alpha = 0.64f)) else Modifier)
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .then(modifier),
        contentAlignment = Alignment.Center,
    ) { if (visible) content() }
}

/** Quick work ends before its message would show. */
@Composable
internal fun isShownAfter(delayMillis: Long): Boolean {
    var shown by remember { mutableStateOf(delayMillis == 0L) }
    LaunchedEffect(Unit) {
        delay(delayMillis)
        shown = true
    }
    return shown
}

@Composable
fun BusyOverlay(message: String, delayMillis: Long = 0, blocksBack: Boolean = false) {
    if (blocksBack) BackAction {}
    BusyCover(visible = isShownAfter(delayMillis)) {
        BusyCard(message)
    }
}

@Composable
fun BusyCard(message: String) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier.padding(horizontal = Space.xl, vertical = Space.l),
            horizontalArrangement = Arrangement.spacedBy(Space.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
            Text(message, style = MaterialTheme.typography.titleSmall)
        }
    }
}
