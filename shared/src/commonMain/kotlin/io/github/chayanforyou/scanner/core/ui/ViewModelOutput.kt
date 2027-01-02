package io.github.chayanforyou.scanner.core.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.chayanforyou.scanner.core.common.MviViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

@Composable
fun <Effect> OnEffects(viewModel: MviViewModel<*, *, Effect>, action: suspend CoroutineScope.(Effect) -> Unit) {
    val latest by rememberUpdatedState(action)
    LaunchedEffect(viewModel) { viewModel.effects.collect { latest(it) } }
}

/** What a closing screen still has to say. The next screen with messages shows it. */
val LocalMessagesForNextScreen = staticCompositionLocalOf { Channel<String>(Channel.BUFFERED) }

@Composable
fun rememberMessages(viewModel: MviViewModel<*, *, *>): SnackbarHostState {
    val snackbar = remember { SnackbarHostState() }
    val handedOn = LocalMessagesForNextScreen.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(handedOn, lifecycle) {
        // The closing screen is no longer resumed, so it cannot take the message itself.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            for (message in handedOn) this@LaunchedEffect.launch { snackbar.showSnackbar(message) }
        }
    }
    return snackbar
}
