package io.github.chayanforyou.scanner.feature.collage

import androidx.lifecycle.viewModelScope
import io.github.chayanforyou.scanner.core.common.MviViewModel
import io.github.chayanforyou.scanner.domain.model.CollageLayout
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.PlacedImage
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.repository.SettingsRepository
import io.github.chayanforyou.scanner.domain.usecase.MakeCollage
import kotlinx.coroutines.launch

data class CollageState(
    val pages: List<Page> = emptyList(),
    val layout: CollageLayout = CollageLayout.TwoRows,
    val saving: Boolean = false,
) {
    val sheets: List<List<PlacedImage>> = layout.sheets(pages)
}

sealed interface CollageEvent {
    data class PagesLoaded(val pages: List<Page>) : CollageEvent
    data class LayoutChosen(val layout: CollageLayout) : CollageEvent
    data object Save : CollageEvent
    data object SavingFailed : CollageEvent
}

data class CollageSaved(val documentId: String)

internal fun reduceCollage(state: CollageState, event: CollageEvent): CollageState = when (event) {
    is CollageEvent.PagesLoaded -> state.copy(pages = event.pages)
    is CollageEvent.LayoutChosen -> state.copy(layout = event.layout)
    CollageEvent.Save -> state.copy(saving = true)
    CollageEvent.SavingFailed -> state.copy(saving = false)
}

class CollageViewModel(
    private val documentId: String,
    documents: DocumentRepository,
    private val makeCollage: MakeCollage,
    private val settings: SettingsRepository,
) : MviViewModel<CollageState, CollageEvent, CollageSaved>(CollageState(layout = settings.settings.value.collageLayout), ::reduceCollage) {
    init {
        viewModelScope.launch { send(CollageEvent.PagesLoaded(documents.pages(documentId))) }
    }

    override fun handle(event: CollageEvent) {
        when (event) {
            is CollageEvent.LayoutChosen -> settings.update { it.copy(collageLayout = event.layout) }
            CollageEvent.Save -> save()
            else -> Unit
        }
    }

    private fun save() =
        launchOrTell("The collage could not be saved. Check free storage and try again.", { send(CollageEvent.SavingFailed) }) {
            emit(CollageSaved(makeCollage(documentId, current.layout)))
        }
}
