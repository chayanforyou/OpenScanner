package io.github.chayanforyou.scanner.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LifecycleStartEffect
import io.github.chayanforyou.scanner.domain.model.AppSettings
import io.github.chayanforyou.scanner.domain.repository.SettingsRepository
import org.koin.compose.koinInject

/** A choice that starts as it was last time. It is stored when the screen is left, as a slider changes it many times a second. */
@Composable
fun <T> rememberSetting(read: (AppSettings) -> T, write: (AppSettings, T) -> AppSettings): MutableState<T> {
    val settings = koinInject<SettingsRepository>()
    val choice = remember { mutableStateOf(read(settings.settings.value)) }
    LifecycleStartEffect(settings) { onStopOrDispose { settings.update { write(it, choice.value) } } }
    return choice
}
