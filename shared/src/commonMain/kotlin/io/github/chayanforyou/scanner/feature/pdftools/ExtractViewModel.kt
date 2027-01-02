package io.github.chayanforyou.scanner.feature.pdftools

import androidx.lifecycle.viewModelScope
import io.github.chayanforyou.scanner.core.common.MviViewModel
import io.github.chayanforyou.scanner.core.common.toggled
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.usecase.CopyPages
import kotlinx.coroutines.launch

data class ExtractState(val pages: List<Page> = emptyList(), val chosen: Set<String> = emptySet(), val working: Boolean = false)

sealed interface ExtractEvent {
    data class PagesLoaded(val pages: List<Page>) : ExtractEvent
    data class PageToggled(val pageId: String) : ExtractEvent
    data object Extract : ExtractEvent
    data object ExtractFailed : ExtractEvent
}

data class Extracted(val documentId: String)

internal fun reduceExtract(state: ExtractState, event: ExtractEvent): ExtractState = when (event) {
    is ExtractEvent.PagesLoaded -> state.copy(pages = event.pages)
    is ExtractEvent.PageToggled -> state.copy(chosen = state.chosen.toggled(event.pageId))
    ExtractEvent.Extract -> state.copy(working = true)
    ExtractEvent.ExtractFailed -> state.copy(working = false)
}

class ExtractViewModel(
    private val documentId: String,
    private val documents: DocumentRepository,
    private val copyPages: CopyPages,
) : MviViewModel<ExtractState, ExtractEvent, Extracted>(ExtractState(), ::reduceExtract) {
    init {
        viewModelScope.launch { send(ExtractEvent.PagesLoaded(documents.pages(documentId))) }
    }

    override fun handle(event: ExtractEvent) {
        if (event !is ExtractEvent.Extract) return
        val pages = current.run { pages.filter { it.id in chosen } }
        launchOrTell("The pages could not be copied. Check free storage and try again.", { send(ExtractEvent.ExtractFailed) }) {
            emit(Extracted(copyPages(pages, documents.document(documentId)?.folderId)))
        }
    }
}
