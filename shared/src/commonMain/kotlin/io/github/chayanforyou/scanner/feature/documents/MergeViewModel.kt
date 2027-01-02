package io.github.chayanforyou.scanner.feature.documents

import androidx.lifecycle.viewModelScope
import io.github.chayanforyou.scanner.core.common.MviViewModel
import io.github.chayanforyou.scanner.core.common.moved
import io.github.chayanforyou.scanner.domain.model.Document
import io.github.chayanforyou.scanner.domain.model.withPagesNewestFirst
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.usecase.MergeDocuments
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

data class MergeState(
    val order: List<String>,
    val library: List<Document> = emptyList(),
    val keepOriginals: Boolean = true,
    val merging: Boolean = false,
) {
    val chosen: List<Document> = order.mapNotNull { id -> library.firstOrNull { it.id == id } }
    val canMerge: Boolean get() = chosen.size > 1 && !merging
}

sealed interface MergeEvent {
    data class LibraryLoaded(val documents: List<Document>) : MergeEvent
    data class DocumentDragged(val id: String, val ontoId: String) : MergeEvent
    data class DocumentsAdded(val ids: Set<String>) : MergeEvent
    data object KeepOriginalsToggled : MergeEvent
    data object Merge : MergeEvent
    data object MergeFailed : MergeEvent
}

data class Merged(val documentId: String)

internal fun reduceMerge(state: MergeState, event: MergeEvent): MergeState = when (event) {
    is MergeEvent.LibraryLoaded -> state.copy(library = event.documents.withPagesNewestFirst())
    is MergeEvent.DocumentDragged -> state.copy(order = state.order.moved(event.id, event.ontoId))
    is MergeEvent.DocumentsAdded -> state.copy(order = state.order + (event.ids - state.order.toSet()))
    MergeEvent.KeepOriginalsToggled -> state.copy(keepOriginals = !state.keepOriginals)
    MergeEvent.Merge -> state.copy(merging = true)
    MergeEvent.MergeFailed -> state.copy(merging = false)
}

class MergeViewModel(
    documentIds: List<String>,
    private val folderId: String?,
    documents: DocumentRepository,
    private val mergeDocuments: MergeDocuments,
) : MviViewModel<MergeState, MergeEvent, Merged>(MergeState(documentIds), ::reduceMerge) {
    init {
        documents.observeDocuments().onEach { if (!current.merging) send(MergeEvent.LibraryLoaded(it)) }.launchIn(viewModelScope)
    }

    override fun handle(event: MergeEvent) {
        if (event !is MergeEvent.Merge) return
        val (ids, keepOriginals) = current.chosen.map { it.id } to current.keepOriginals
        launchOrTell("The documents could not be merged. Check free storage and try again.", { send(MergeEvent.MergeFailed) }) {
            emit(Merged(mergeDocuments(ids, folderId, keepOriginals)))
        }
    }
}
