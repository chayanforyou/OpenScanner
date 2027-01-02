package io.github.chayanforyou.scanner.feature.viewer

import androidx.lifecycle.viewModelScope
import io.github.chayanforyou.scanner.core.common.MviViewModel
import io.github.chayanforyou.scanner.core.common.moved
import io.github.chayanforyou.scanner.domain.model.Document
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.usecase.EditPage
import io.github.chayanforyou.scanner.domain.usecase.PageImports
import io.github.chayanforyou.scanner.domain.usecase.WaitingPage
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

data class ViewerState(
    val loaded: Boolean = false,
    val document: Document? = null,
    val pages: List<Page> = emptyList(),
    val waiting: List<WaitingPage> = emptyList(),
    val busy: String? = null,
)

sealed interface ViewerEvent {
    data class DocumentLoaded(val document: Document?) : ViewerEvent
    data class PagesLoaded(val pages: List<Page>) : ViewerEvent
    data class ImportAdvanced(val pages: List<Page>, val waiting: List<WaitingPage>) : ViewerEvent
    data class Rename(val title: String) : ViewerEvent
    data class TagsChanged(val tags: List<String>) : ViewerEvent
    data object DeleteDocument : ViewerEvent
    data class PageDragged(val pageId: String, val ontoPageId: String) : ViewerEvent
    data object DragEnded : ViewerEvent
    data class RotatePage(val pageId: String) : ViewerEvent
    data class TitlePage(val pageId: String, val title: String, val note: String) : ViewerEvent
    data class DeletePage(val pageId: String) : ViewerEvent
    data object SavingPageFailed : ViewerEvent
    data class Busy(val message: String?) : ViewerEvent
}

data object DocumentGone

internal fun reduceViewer(state: ViewerState, event: ViewerEvent): ViewerState = when (event) {
    is ViewerEvent.DocumentLoaded -> state.copy(document = event.document, loaded = true)
    is ViewerEvent.PagesLoaded -> state.withPages(event.pages, state.waiting)
    is ViewerEvent.ImportAdvanced -> state.withPages(event.pages, event.waiting)
    is ViewerEvent.PageDragged -> {
        val dragged = state.pages.find { it.id == event.pageId }
        val onto = state.pages.find { it.id == event.ontoPageId }
        if (dragged == null || onto == null) state else state.copy(pages = state.pages.moved(dragged, onto))
    }
    is ViewerEvent.Busy -> state.copy(busy = event.message)
    is ViewerEvent.RotatePage -> state.copy(busy = "Turning page")
    is ViewerEvent.Rename, is ViewerEvent.TagsChanged, ViewerEvent.DeleteDocument, ViewerEvent.DragEnded,
    is ViewerEvent.TitlePage, is ViewerEvent.DeletePage, ViewerEvent.SavingPageFailed -> state
}

/** A page can be stored a moment before it stops waiting, and must not show twice. */
private fun ViewerState.withPages(pages: List<Page>, waiting: List<WaitingPage>): ViewerState {
    val stored = pages.mapTo(mutableSetOf()) { it.id }
    return copy(pages = pages, waiting = waiting.filter { it.id !in stored })
}

class ViewerViewModel(
    private val documentId: String,
    private val documents: DocumentRepository,
    private val editPage: EditPage,
    private val pageImports: PageImports,
) : MviViewModel<ViewerState, ViewerEvent, DocumentGone>(ViewerState(), ::reduceViewer) {
    init {
        documents.observeDocument(documentId).onEach {
            send(ViewerEvent.DocumentLoaded(it))
            if (it == null) emit(DocumentGone)
        }.launchIn(viewModelScope)
        documents.observePages(documentId).onEach { send(ViewerEvent.PagesLoaded(it)) }.launchIn(viewModelScope)
        pageImports.observe(documentId).onEach { import ->
            send(ViewerEvent.ImportAdvanced(documents.pages(documentId), import?.waiting.orEmpty()))
            import?.failure?.let {
                pageImports.forget(documentId)
                it.failureMessage?.let(::tell)
            }
        }.launchIn(viewModelScope)
    }

    override fun handle(event: ViewerEvent) {
        when (event) {
            is ViewerEvent.Rename -> viewModelScope.launch { documents.rename(documentId, event.title) }
            is ViewerEvent.TagsChanged -> viewModelScope.launch { documents.setTags(documentId, event.tags) }
            ViewerEvent.SavingPageFailed -> tell("The page could not be saved there")
            ViewerEvent.DeleteDocument -> viewModelScope.launch { documents.delete(setOf(documentId)) }
            ViewerEvent.DragEnded -> viewModelScope.launch { saveOrder(current.pages.map { it.id }) }
            is ViewerEvent.RotatePage -> launchOrTell("The page could not be turned") {
                try {
                    editPage(event.pageId) { it.copy(quarterTurns = (it.quarterTurns + 1).mod(4)) }
                } finally {
                    send(ViewerEvent.Busy(null))
                }
            }
            is ViewerEvent.TitlePage -> viewModelScope.launch {
                documents.page(event.pageId)?.let { documents.updatePage(it.copy(title = event.title, note = event.note)) }
            }
            is ViewerEvent.DeletePage -> viewModelScope.launch {
                // An empty document has nothing to show or export, so the last page takes it along.
                if (current.pages.size + current.waiting.size <= 1) documents.delete(setOf(documentId)) else documents.deletePage(event.pageId)
            }
            else -> Unit
        }
    }

    override fun onCleared() = pageImports.discardIfEmpty(documentId)

    private suspend fun saveOrder(orderedIds: List<String>) {
        // A page lifted and put back must not mark the document as changed.
        if (documents.pages(documentId).map { it.id } != orderedIds) documents.reorderPages(documentId, orderedIds)
    }
}
