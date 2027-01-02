package io.github.chayanforyou.scanner.core.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One-way data flow: [send] runs the feature's pure [reducer], then [handle] starts any side effect.
 * Side effects report back by sending more events, so state only ever changes in the reducer.
 */
abstract class MviViewModel<State, Event, Effect>(
    initial: State,
    private val reducer: (State, Event) -> State,
) : ViewModel() {
    private val _state = MutableStateFlow(initial)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _effects = Channel<Effect>(Channel.BUFFERED)
    val effects: Flow<Effect> = _effects.receiveAsFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    protected val current: State get() = _state.value

    fun send(event: Event) {
        _state.update { reducer(it, event) }
        handle(event)
    }

    protected open fun handle(event: Event) = Unit

    protected fun emit(effect: Effect) {
        _effects.trySend(effect)
    }

    /** Apart from the effects, which must not wait until a message was read. */
    protected fun tell(message: String) {
        _messages.trySend(message)
    }

    protected fun launchOrTell(failureMessage: String, onFailure: () -> Unit = {}, work: suspend () -> Unit): Job = viewModelScope.launch {
        attempt({ work() }) {
            onFailure()
            tell(failureMessage)
        }
    }
}
