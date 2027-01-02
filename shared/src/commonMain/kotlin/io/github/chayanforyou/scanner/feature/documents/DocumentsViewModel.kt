package io.github.chayanforyou.scanner.feature.documents

import androidx.lifecycle.viewModelScope
import io.github.chayanforyou.scanner.core.common.ImportProgress
import io.github.chayanforyou.scanner.core.common.MviViewModel
import io.github.chayanforyou.scanner.core.common.toggled
import io.github.chayanforyou.scanner.domain.model.Document
import io.github.chayanforyou.scanner.domain.model.DocumentSort
import io.github.chayanforyou.scanner.domain.model.Folder
import io.github.chayanforyou.scanner.domain.model.withPagesNewestFirst
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.repository.FolderRepository
import io.github.chayanforyou.scanner.domain.repository.SettingsRepository
import io.github.chayanforyou.scanner.domain.usecase.ImportImages
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

data class DocumentsState(
    val folderId: String? = null,
    val loaded: Boolean = false,
    val documents: List<Document> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val query: String = "",
    val sort: DocumentSort = DocumentSort.UpdatedNewest,
    val grid: Boolean = true,
    val selection: Set<String> = emptySet(),
    val selecting: Boolean = false,
    val importing: ImportProgress? = null,
) {
    val folder: Folder? get() = folders.firstOrNull { it.id == folderId }

    val visibleIds: Set<String> get() = visible.mapTo(mutableSetOf()) { it.id }
    val allSelected: Boolean get() = selection.isNotEmpty() && selection == visibleIds

    val recent: List<Document> by lazy(LazyThreadSafetyMode.NONE) {
        documents.withPagesNewestFirst()
    }

    /** The top level lists loose documents; searching from there covers every folder. */
    val visible: List<Document> by lazy(LazyThreadSafetyMode.NONE) {
        val q = query.trim()
        documents
            // An import adds the document just before its first page.
            .filter { it.pageCount > 0 }
            .filter { if (folderId == null) q.isNotEmpty() || it.folderId == null else it.folderId == folderId }
            .filter { d -> q.isEmpty() || d.title.contains(q, true) || d.tags.any { it.contains(q, true) } }
            .let { list ->
                when (sort) {
                    DocumentSort.UpdatedNewest -> list.sortedByDescending { it.updatedAt }
                    DocumentSort.UpdatedOldest -> list.sortedBy { it.updatedAt }
                    DocumentSort.CreatedNewest -> list.sortedByDescending { it.createdAt }
                    DocumentSort.CreatedOldest -> list.sortedBy { it.createdAt }
                    DocumentSort.NameAscending -> list.sortedBy { it.title.lowercase() }
                    DocumentSort.NameDescending -> list.sortedByDescending { it.title.lowercase() }
                }
            }
    }
}

sealed interface DocumentsEvent {
    data class DocumentsLoaded(val documents: List<Document>) : DocumentsEvent
    data class FoldersLoaded(val folders: List<Folder>) : DocumentsEvent
    data class LayoutLoaded(val sort: DocumentSort, val grid: Boolean) : DocumentsEvent
    data class QueryChanged(val query: String) : DocumentsEvent
    data class SortChosen(val sort: DocumentSort) : DocumentsEvent
    data object LayoutToggled : DocumentsEvent
    data class SelectionToggled(val id: String) : DocumentsEvent
    data object SelectionStarted : DocumentsEvent
    data object AllSelected : DocumentsEvent
    data object SelectionCleared : DocumentsEvent
    data object DeleteSelected : DocumentsEvent
    data class MoveSelected(val folderId: String?) : DocumentsEvent
    data class RenameDocument(val id: String, val title: String) : DocumentsEvent
    data class TagDocument(val id: String, val tags: List<String>) : DocumentsEvent
    data class CreateFolder(val name: String, val moveSelection: Boolean) : DocumentsEvent
    data class RenameFolder(val name: String) : DocumentsEvent
    data object DeleteFolder : DocumentsEvent
    data class ImagesPicked(val uris: List<String>) : DocumentsEvent
    data class ImportAdvanced(val progress: ImportProgress) : DocumentsEvent
    data object ImportEnded : DocumentsEvent
}

sealed interface DocumentsEffect {
    data class ReviewPages(val documentId: String, val pageIds: List<String>, val notice: String?) : DocumentsEffect
    data object FolderGone : DocumentsEffect
}

internal fun reduceDocuments(state: DocumentsState, event: DocumentsEvent): DocumentsState = when (event) {
    is DocumentsEvent.DocumentsLoaded -> state.copy(
        documents = event.documents,
        loaded = true,
        selection = state.selection.filterTo(mutableSetOf()) { id -> event.documents.any { it.id == id } },
    )
    is DocumentsEvent.FoldersLoaded -> state.copy(folders = event.folders)
    is DocumentsEvent.LayoutLoaded -> state.copy(sort = event.sort, grid = event.grid)
    is DocumentsEvent.QueryChanged -> state.copy(query = event.query)
    is DocumentsEvent.SortChosen -> state.copy(sort = event.sort)
    DocumentsEvent.LayoutToggled -> state.copy(grid = !state.grid)
    is DocumentsEvent.SelectionToggled ->
        state.copy(selecting = true, selection = state.selection.toggled(event.id))
    DocumentsEvent.SelectionStarted -> state.copy(selecting = true)
    DocumentsEvent.AllSelected -> state.copy(selection = if (state.allSelected) emptySet() else state.visibleIds)
    DocumentsEvent.SelectionCleared -> state.copy(selecting = false, selection = emptySet())
    is DocumentsEvent.ImagesPicked -> state.copy(importing = ImportProgress(0, event.uris.size))
    is DocumentsEvent.ImportAdvanced -> state.copy(importing = event.progress)
    DocumentsEvent.ImportEnded -> state.copy(importing = null)
    is DocumentsEvent.RenameDocument, is DocumentsEvent.TagDocument, is DocumentsEvent.CreateFolder,
    is DocumentsEvent.RenameFolder, DocumentsEvent.DeleteFolder, DocumentsEvent.DeleteSelected,
    is DocumentsEvent.MoveSelected -> state
}

class DocumentsViewModel(
    folderId: String?,
    private val documents: DocumentRepository,
    private val folders: FolderRepository,
    private val settings: SettingsRepository,
    private val importImages: ImportImages,
) : MviViewModel<DocumentsState, DocumentsEvent, DocumentsEffect>(
    DocumentsState(folderId, sort = settings.settings.value.sort, grid = settings.settings.value.gridLayout),
    ::reduceDocuments,
) {
    init {
        documents.observeDocuments().onEach { send(DocumentsEvent.DocumentsLoaded(it)) }.launchIn(viewModelScope)
        folders.observeFolders().onEach { send(DocumentsEvent.FoldersLoaded(it)) }.launchIn(viewModelScope)
        settings.settings.onEach { send(DocumentsEvent.LayoutLoaded(it.sort, it.gridLayout)) }.launchIn(viewModelScope)
    }

    override fun handle(event: DocumentsEvent) {
        when (event) {
            is DocumentsEvent.SortChosen -> settings.update { it.copy(sort = event.sort) }
            DocumentsEvent.LayoutToggled -> settings.update { it.copy(gridLayout = current.grid) }
            DocumentsEvent.DeleteSelected -> onSelection { documents.delete(it) }
            is DocumentsEvent.MoveSelected -> onSelection { documents.moveToFolder(it, event.folderId) }
            is DocumentsEvent.RenameDocument -> viewModelScope.launch {
                documents.rename(event.id, event.title)
                send(DocumentsEvent.SelectionCleared)
            }
            is DocumentsEvent.TagDocument -> viewModelScope.launch {
                documents.setTags(event.id, event.tags)
                send(DocumentsEvent.SelectionCleared)
            }
            is DocumentsEvent.CreateFolder -> viewModelScope.launch {
                val id = folders.create(event.name)
                if (event.moveSelection) send(DocumentsEvent.MoveSelected(id))
            }
            is DocumentsEvent.RenameFolder -> current.folderId?.let { viewModelScope.launch { folders.rename(it, event.name) } }
            DocumentsEvent.DeleteFolder -> current.folderId?.let {
                viewModelScope.launch {
                    folders.delete(it)
                    emit(DocumentsEffect.FolderGone)
                }
            }
            is DocumentsEvent.ImagesPicked -> import(event.uris)
            else -> Unit
        }
    }

    private fun onSelection(action: suspend (Set<String>) -> Unit) {
        val ids = current.selection
        viewModelScope.launch {
            action(ids)
            send(DocumentsEvent.SelectionCleared)
        }
    }

    /** After a good import the progress stays until the pages cover this screen, which then ends it. */
    private fun import(uris: List<String>) = launchOrTell("The images could not be stored. Check free storage and try again.") {
        var reviewing = false
        try {
            val result = importImages(uris, folderId = current.folderId) { send(DocumentsEvent.ImportAdvanced(it)) }
            val documentId = result.documentId
            if (documentId != null) {
                reviewing = true
                emit(DocumentsEffect.ReviewPages(documentId, result.pageIds, result.failureMessage))
            } else {
                result.failureMessage?.let(::tell)
            }
        } finally {
            if (!reviewing) send(DocumentsEvent.ImportEnded)
        }
    }
}
