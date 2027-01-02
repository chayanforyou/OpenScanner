package io.github.chayanforyou.scanner.core.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import io.github.chayanforyou.scanner.core.common.MviViewModel
import kotlinx.coroutines.CoroutineScope

@Composable
fun <Effect> OnEffects(viewModel: MviViewModel<*, *, Effect>, action: suspend CoroutineScope.(Effect) -> Unit) {
    val latest by rememberUpdatedState(action)
    LaunchedEffect(viewModel) { viewModel.effects.collect { latest(it) } }
}

@Composable
fun rememberMessages(viewModel: MviViewModel<*, *, *>): SnackbarHostState {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    return snackbar
}
