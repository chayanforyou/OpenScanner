package io.github.chayanforyou.scanner.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.chayanforyou.scanner.core.common.APP_NAME
import io.github.chayanforyou.scanner.core.common.MviViewModel
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppMenu
import io.github.chayanforyou.scanner.core.ui.AppSwitch
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.choice
import io.github.chayanforyou.scanner.core.ui.rememberAppVersion
import io.github.chayanforyou.scanner.core.ui.rememberSaveFolder
import io.github.chayanforyou.scanner.domain.model.AppSettings
import io.github.chayanforyou.scanner.domain.model.BorderHabit
import io.github.chayanforyou.scanner.domain.model.ExportQuality
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.PageSize
import io.github.chayanforyou.scanner.domain.model.ScanFilter
import io.github.chayanforyou.scanner.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

sealed interface SettingsEvent {
    data class Loaded(val settings: AppSettings) : SettingsEvent
    data class AutoCropChanged(val on: Boolean) : SettingsEvent
    data class BorderHabitChosen(val habit: BorderHabit) : SettingsEvent
    data class FilterChosen(val filter: ScanFilter) : SettingsEvent
    data class PageSizeChosen(val size: PageSize) : SettingsEvent
    data class QualityChosen(val quality: ExportQuality) : SettingsEvent
    data class SaveFolderChosen(val folder: String?) : SettingsEvent
}

internal fun reduceSettings(state: AppSettings, event: SettingsEvent): AppSettings = when (event) {
    is SettingsEvent.Loaded -> event.settings
    is SettingsEvent.AutoCropChanged -> state.copy(autoCrop = event.on)
    is SettingsEvent.BorderHabitChosen -> state.copy(borderHabit = event.habit)
    is SettingsEvent.FilterChosen -> state.copy(defaultFilter = event.filter)
    is SettingsEvent.PageSizeChosen -> state.copy(pageSize = event.size)
    is SettingsEvent.QualityChosen -> state.copy(quality = event.quality)
    is SettingsEvent.SaveFolderChosen -> state.copy(saveFolder = event.folder)
}

class SettingsViewModel(private val repository: SettingsRepository) :
    MviViewModel<AppSettings, SettingsEvent, Nothing>(repository.settings.value, ::reduceSettings) {
    init {
        repository.settings.onEach { send(SettingsEvent.Loaded(it)) }.launchIn(viewModelScope)
    }

    override fun handle(event: SettingsEvent) {
        if (event !is SettingsEvent.Loaded) repository.update { reduceSettings(it, event) }
    }
}

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onLicenses: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val send = viewModel::send
    Scaffold(modifier) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = Space.l, vertical = Space.m),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            SettingsCard("New scans") {
                SettingRow(
                    AppIcons.Crop, "Find page edges",
                    Modifier.toggleable(state.autoCrop, role = Role.Switch) { send(SettingsEvent.AutoCropChanged(it)) },
                ) { AppSwitch(state.autoCrop) }
                Picker(AppIcons.AutoCrop, "Adjust borders", BorderHabit.entries, state.borderHabit, { it.label }) { send(SettingsEvent.BorderHabitChosen(it)) }
                Picker(AppIcons.Filter, "Filter", ScanFilter.entries, state.defaultFilter, { it.choice().label }) { send(SettingsEvent.FilterChosen(it)) }
            }
            SettingsCard("Export") {
                Picker(AppIcons.Page, "Page size", PageSize.entries, state.pageSize, { it.name }) { send(SettingsEvent.PageSizeChosen(it)) }
                Picker(AppIcons.Images, "Quality", ExportQuality.entries, state.quality, { it.name }) { send(SettingsEvent.QualityChosen(it)) }
                rememberSaveFolder(state.saveFolder) { send(SettingsEvent.SaveFolderChosen(it)) }?.let { folder ->
                    Picker(
                        AppIcons.Folder, "Save folder", SavePlace.entries, if (state.saveFolder == null) SavePlace.Usual else SavePlace.Chosen,
                        { if (it == SavePlace.Usual) folder.usual else folder.chosen ?: "Choose folder…" },
                    ) { if (it == SavePlace.Usual) send(SettingsEvent.SaveFolderChosen(null)) else folder.choose() }
                }
            }
            SettingsCard("Developer") {
                LinkRow(AppIcons.Person, "Chayan Mistry", "GitHub", "https://github.com/chayanforyou")
                LinkRow(AppIcons.Globe, "Website", "chayanforyou.github.io", "https://chayanforyou.github.io")
                LinkRow(AppIcons.Code, "Source code", "GitHub", "https://github.com/chayanforyou/OpenScanner")
            }
            SettingsCard("About") {
                SettingRow(AppIcons.Info, "Version", Modifier) { Value(rememberAppVersion()) }
                LinkRow(AppIcons.Shield, "License", "GPL-3.0", "https://github.com/chayanforyou/OpenScanner/blob/main/LICENSE")
                NavigationRow(AppIcons.Code, "Open source licenses", "", onLicenses)
                Text(
                    "Scans never leave this device: $APP_NAME has no account, no ads and no internet access.",
                    Modifier.padding(horizontal = Space.l, vertical = Space.s),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

private enum class SavePlace { Usual, Chosen }

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(vertical = Space.s)) {
            Text(title, Modifier.padding(horizontal = Space.l, vertical = Space.s), style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, modifier: Modifier, trailing: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().height(48.dp).padding(start = 22.dp, end = Space.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null)
        Text(title, Modifier.weight(1f).padding(start = 22.dp), style = MaterialTheme.typography.bodyLarge)
        trailing()
    }
}

@Composable
private fun LinkRow(icon: ImageVector, title: String, place: String, address: String) {
    val browser = LocalUriHandler.current
    NavigationRow(icon, title, place) { browser.openUri(address) }
}

@Composable
private fun NavigationRow(icon: ImageVector, title: String, value: String, onClick: () -> Unit) =
    SettingRow(icon, title, Modifier.clickable(role = Role.Button, onClick = onClick)) {
        Value(value)
        Icon(AppIcons.ChevronRight, null, Modifier.padding(start = Space.xs).size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }

@Composable
private fun Value(text: String) = Text(
    text, Modifier.widthIn(max = 200.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
    style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
)

@Composable
private fun <T> Picker(icon: ImageVector, title: String, options: List<T>, selected: T, name: (T) -> String, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        SettingRow(icon, title, Modifier.clickable { open = true }) {
            Value(name(selected))
        }
        Box(Modifier.align(Alignment.BottomEnd)) {
            AppMenu(open, { open = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(name(option)) },
                        onClick = { open = false; onSelect(option) },
                        trailingIcon = { if (option == selected) Icon(AppIcons.Check, "Selected") },
                    )
                }
            }
        }
    }
}
