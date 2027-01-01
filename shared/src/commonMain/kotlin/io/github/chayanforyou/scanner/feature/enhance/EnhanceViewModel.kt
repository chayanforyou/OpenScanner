package io.github.chayanforyou.scanner.feature.enhance

import androidx.lifecycle.viewModelScope
import io.github.chayanforyou.scanner.core.common.ImportProgress
import io.github.chayanforyou.scanner.core.common.MviViewModel
import io.github.chayanforyou.scanner.core.common.attempt
import io.github.chayanforyou.scanner.core.common.importFailure
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.PageEdits
import io.github.chayanforyou.scanner.domain.model.ScanFilter
import io.github.chayanforyou.scanner.domain.model.TextLanguage
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.repository.SettingsRepository
import io.github.chayanforyou.scanner.domain.usecase.EditPage
import io.github.chayanforyou.scanner.domain.usecase.FinishDrafts
import io.github.chayanforyou.scanner.domain.usecase.ImportImages
import io.github.chayanforyou.scanner.domain.usecase.RenderPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class Look(val filter: ScanFilter, val brightness: Int = 0, val contrast: Int = 0, val details: Int = 0)

data class EnhanceItem(val page: Page, val look: Look)

data class PreviewKey(val pageId: String, val filter: ScanFilter, val details: Int = 0)

data class EnhanceState(
    val title: String = "",
    val documentPageCount: Int = 0,
    val items: List<EnhanceItem> = emptyList(),
    val index: Int = 0,
    val previews: Map<PreviewKey, String> = emptyMap(),
    val thumbnails: Map<PreviewKey, String> = emptyMap(),
    /** What the user is waiting for; null when the screen can be used. */
    val busyMessage: String? = null,
    val importing: ImportProgress? = null,
    /** The page shown first after an import has had its scan line. */
    val revealed: Boolean = false,
    val turning: Boolean = false,
    val languages: Set<TextLanguage> = emptySet(),
) {
    val item: EnhanceItem? get() = items.getOrNull(index)

    val hasUnsavedLooks: Boolean get() = items.any { it.look != it.page.edits.look }

    /** Takes over stored pages, keeping looks not saved yet and dropping previews of pages that no longer look like them. */
    fun withPages(pages: List<Page>): EnhanceState {
        val known = items.associateBy { it.page.id }
        val reshaped = pages.filter { page -> known[page.id]?.page?.isDrawnLike(page) == false }.mapTo(mutableSetOf()) { it.id }
        return copy(
            items = pages.map { page -> EnhanceItem(page, known[page.id]?.look ?: page.edits.look) },
            index = index.coerceIn(0, pages.lastIndex.coerceAtLeast(0)),
            previews = previews.filterKeys { it.pageId !in reshaped },
            thumbnails = thumbnails.filterKeys { it.pageId !in reshaped },
        )
    }

    fun updateItem(change: (Look) -> Look) =
        copy(items = items.mapIndexed { i, it -> if (i == index) it.copy(look = change(it.look)) else it })
}

private val PageEdits.look get() = Look(filter, brightness, contrast, details)

private fun Page.turned(quarterTurns: Int) = copy(edits = edits.turned(quarterTurns))

private fun PageEdits.turned(by: Int) = copy(quarterTurns = (quarterTurns + by).mod(4))

/** Whether previews of this page fit the other version too; the looks have previews of their own. */
private fun Page.isDrawnLike(other: Page) =
    edits.quad == other.edits.quad && edits.quarterTurns == other.edits.quarterTurns && edits.marks == other.edits.marks

sealed interface EnhanceEvent {
    data class DocumentLoaded(val title: String, val pageCount: Int) : EnhanceEvent
    data class Rename(val title: String) : EnhanceEvent
    data class TurnPages(val pageIds: Set<String>, val quarterTurns: Int) : EnhanceEvent
    data class TurnShownPage(val quarterTurns: Int) : EnhanceEvent
    data object TurnsStored : EnhanceEvent
    data object Revealed : EnhanceEvent
    data object ZoomedIn : EnhanceEvent
    data class LanguagesChosen(val languages: Set<TextLanguage>) : EnhanceEvent
    data class ImportAdvanced(val progress: ImportProgress) : EnhanceEvent
    data class DeletePages(val pageIds: Set<String>) : EnhanceEvent
    data class PagesReordered(val pageIds: List<String>) : EnhanceEvent
    data class ImagesPicked(val uris: List<String>) : EnhanceEvent
    data class Loaded(val pages: List<Page>) : EnhanceEvent
    data class PageShown(val index: Int) : EnhanceEvent
    data class FilterChosen(val filter: ScanFilter) : EnhanceEvent
    data class BrightnessChanged(val value: Int) : EnhanceEvent
    data class ContrastChanged(val value: Int) : EnhanceEvent
    data class DetailsChanged(val value: Int) : EnhanceEvent
    data object ApplyToAll : EnhanceEvent
    data class PreviewReady(val key: PreviewKey, val path: String) : EnhanceEvent
    data class ThumbnailReady(val key: PreviewKey, val path: String) : EnhanceEvent
    data object Save : EnhanceEvent
    data object WorkEnded : EnhanceEvent
}

sealed interface EnhanceEffect {
    data class Saved(val pageIds: List<String>) : EnhanceEffect
    data object NoPagesLeft : EnhanceEffect
    data class ShowPage(val index: Int) : EnhanceEffect
    data class Message(val text: String) : EnhanceEffect
}

internal fun reduceEnhance(state: EnhanceState, event: EnhanceEvent): EnhanceState = when (event) {
    is EnhanceEvent.DocumentLoaded -> state.copy(title = event.title, documentPageCount = event.pageCount)
    is EnhanceEvent.Loaded -> state.withPages(event.pages)
    is EnhanceEvent.PageShown -> state.copy(index = event.index)
    is EnhanceEvent.FilterChosen -> state.updateItem { it.copy(filter = event.filter) }
    is EnhanceEvent.BrightnessChanged -> state.updateItem { it.copy(brightness = event.value.coerceIn(-100, 100)) }
    is EnhanceEvent.ContrastChanged -> state.updateItem { it.copy(contrast = event.value.coerceIn(-100, 100)) }
    is EnhanceEvent.DetailsChanged -> state.updateItem { it.copy(details = event.value.coerceIn(-100, 100)) }
    EnhanceEvent.ApplyToAll -> state.item?.let { source ->
        state.copy(items = state.items.map { it.copy(look = source.look) })
    } ?: state
    is EnhanceEvent.PreviewReady -> state.copy(previews = state.previews + (event.key to event.path))
    is EnhanceEvent.ThumbnailReady -> state.copy(thumbnails = state.thumbnails + (event.key to event.path))
    EnhanceEvent.Save -> state.copy(busyMessage = "Saving pages")
    is EnhanceEvent.TurnPages -> state.copy(busyMessage = if (event.pageIds.size == 1) "Turning page" else "Turning pages")
    is EnhanceEvent.TurnShownPage -> state.withPages(
        state.items.mapIndexed { i, it -> if (i == state.index) it.page.turned(event.quarterTurns) else it.page },
    ).copy(turning = true, thumbnails = state.thumbnails)
    EnhanceEvent.TurnsStored -> state.copy(turning = false)
    is EnhanceEvent.LanguagesChosen -> state.copy(languages = event.languages)
    EnhanceEvent.Revealed -> state.copy(revealed = true)
    is EnhanceEvent.ImagesPicked -> state.copy(importing = ImportProgress(0, event.uris.size))
    is EnhanceEvent.ImportAdvanced -> state.copy(importing = event.progress)
    EnhanceEvent.WorkEnded -> state.copy(busyMessage = null, importing = null)
    EnhanceEvent.ZoomedIn,
    is EnhanceEvent.Rename, is EnhanceEvent.DeletePages, is EnhanceEvent.PagesReordered -> state
}

class EnhanceViewModel(
    private val documentId: String,
    pageIds: List<String>,
    private val documents: DocumentRepository,
    private val renderPreview: RenderPreview,
    private val editPage: EditPage,
    private val importImages: ImportImages,
    private val settings: SettingsRepository,
    private val finishDrafts: FinishDrafts,
) : MviViewModel<EnhanceState, EnhanceEvent, EnhanceEffect>(EnhanceState(languages = settings.settings.value.textLanguages), ::reduceEnhance) {
    private var rendering: Job? = null
    private var sharpening: Job? = null
    private val editing = Mutex()
    private var turnsWaiting = 0
    private val turnsToStore = mutableMapOf<String, Int>()

    private val editedPageIds = MutableStateFlow(pageIds)
    private var pageToShow: String? = null

    init {
        documents.observeDocument(documentId).filterNotNull()
            .onEach { send(EnhanceEvent.DocumentLoaded(it.title, it.pageCount)) }
            .launchIn(viewModelScope)
        combine(documents.observePages(documentId), editedPageIds) { pages, ids -> pages.filter { it.id in ids } }
            .distinctUntilChanged()
            // Turns show at once and are stored behind that, so what is stored lags while they run.
            .onEach { if (turnsWaiting == 0) send(EnhanceEvent.Loaded(it)) }
            .launchIn(viewModelScope)
    }

    /** Pages photographed for this document while the screen stayed open. */
    fun includePages(pageIds: List<String>) {
        val added = pageIds - editedPageIds.value.toSet()
        if (added.isEmpty()) return
        pageToShow = added.first()
        editedPageIds.update { it + added }
    }

    private fun showIncludedPage() {
        val index = current.items.indexOfFirst { it.page.id == pageToShow }
        if (index < 0) return
        pageToShow = null
        emit(EnhanceEffect.ShowPage(index))
    }

    override fun handle(event: EnhanceEvent) {
        when (event) {
            is EnhanceEvent.Loaded -> {
                showIncludedPage()
                render()
            }
            is EnhanceEvent.PageShown, is EnhanceEvent.FilterChosen, EnhanceEvent.ApplyToAll -> render()
            is EnhanceEvent.DetailsChanged -> render(pauseMillis = SLIDER_PAUSE_MILLIS)
            EnhanceEvent.Save -> save()
            is EnhanceEvent.TurnPages -> turnPages(event.pageIds, event.quarterTurns)
            is EnhanceEvent.TurnShownPage -> {
                render()
                storeTurn(event.quarterTurns)
            }
            EnhanceEvent.ZoomedIn -> sharpen()
            is EnhanceEvent.LanguagesChosen -> settings.update { it.copy(textLanguages = event.languages) }
            is EnhanceEvent.DeletePages -> deletePages(event.pageIds)
            is EnhanceEvent.PagesReordered -> reorder(event.pageIds)
            is EnhanceEvent.Rename -> viewModelScope.launch { documents.rename(documentId, event.title) }
            is EnhanceEvent.ImagesPicked -> addPages(event.uris)
            else -> Unit
        }
    }

    /** Large preview first, then the strip, then the original for comparing. A newer request replaces an older one. */
    private fun render(pauseMillis: Long = 0) {
        rendering?.cancel()
        sharpening?.cancel()
        val item = current.item ?: return
        rendering = viewModelScope.launch {
            attempt({
                delay(pauseMillis)
                if (!current.revealed) renderLargePreview(item.page, ScanFilter.Original)
                renderLargePreview(item.page, item.look.filter, item.look.details)
                ScanFilter.entries.forEach { renderThumbnail(item.page, it) }
                renderLargePreview(item.page, ScanFilter.Original)
                // A full render keeps the engine busy, so it waits for the previews, and for looks that are saved.
                if (!current.hasUnsavedLooks) finishDrafts.inBackground()
            }) {
                emit(EnhanceEffect.Message("The preview could not be drawn"))
            }
        }
    }

    private suspend fun renderLargePreview(page: Page, filter: ScanFilter, details: Int = 0) {
        val key = PreviewKey(page.id, filter, details)
        if (key !in current.previews) send(EnhanceEvent.PreviewReady(key, renderPreview(page, filter, details, PREVIEW_SIDE)))
    }

    private fun sharpen() {
        val item = current.item ?: return
        sharpening?.cancel()
        sharpening = viewModelScope.launch {
            attempt({
                val path = renderPreview(item.page, item.look.filter, item.look.details, ZOOMED_SIDE)
                send(EnhanceEvent.PreviewReady(PreviewKey(item.page.id, item.look.filter, item.look.details), path))
            }) {
                // The preview already shown stays.
            }
        }
    }

    private suspend fun renderThumbnail(page: Page, filter: ScanFilter) {
        val key = PreviewKey(page.id, filter)
        if (key !in current.thumbnails) send(EnhanceEvent.ThumbnailReady(key, renderPreview(page, filter, details = 0, THUMBNAIL_SIDE)))
    }

    private fun save() {
        rendering?.cancel()
        launchWork("The pages could not be saved. Check free storage and try again.") {
            current.items.forEach { item ->
                editPage(item.page.id) {
                    it.copy(filter = item.look.filter, brightness = item.look.brightness, contrast = item.look.contrast, details = item.look.details)
                }
            }
            emit(EnhanceEffect.Saved(current.items.map { it.page.id }))
        }
    }

    private fun turnPages(pageIds: Set<String>, quarterTurns: Int) = launchWork("The page could not be turned") {
        pageIds.forEach { id -> editPage(id) { it.turned(quarterTurns) } }
    }

    private fun storeTurn(quarterTurns: Int) {
        val pageId = current.item?.page?.id ?: return
        turnsWaiting++
        turnsToStore[pageId] = (turnsToStore[pageId] ?: 0) + quarterTurns
        launchWork("The page could not be turned") {
            try {
                // Storing keeps the engine busy, so quick turns are drawn first and stored together.
                delay(TURN_PAUSE_MILLIS)
                turnsToStore.remove(pageId)?.let { turns -> editPage(pageId) { it.turned(turns) } }
            } finally {
                if (--turnsWaiting == 0) {
                    send(EnhanceEvent.Loaded(documents.pages(documentId).filter { it.id in editedPageIds.value }))
                    send(EnhanceEvent.TurnsStored)
                }
            }
        }
    }

    private fun deletePages(pageIds: Set<String>) {
        viewModelScope.launch {
            editing.withLock {
                // An empty document has nothing to show or export, so the last pages take it along.
                if (documents.pages(documentId).all { it.id in pageIds }) documents.delete(setOf(documentId))
                else pageIds.forEach { documents.deletePage(it) }
                if (current.items.all { it.page.id in pageIds }) emit(EnhanceEffect.NoPagesLeft)
            }
        }
    }

    /** The document can hold pages that are not being edited here; those keep their places. */
    private fun reorder(editedIds: List<String>) {
        viewModelScope.launch {
            val stored = documents.pages(documentId).map { it.id }
            val nextEdited = editedIds.iterator()
            val reordered = stored.map { if (it in editedIds) nextEdited.next() else it }
            if (reordered != stored) documents.reorderPages(documentId, reordered)
        }
    }

    private fun addPages(uris: List<String>) = launchWork("The images could not be read") {
        val result = importImages(uris, intoDocument = documentId) { done, total -> send(EnhanceEvent.ImportAdvanced(ImportProgress(done, total))) }
        includePages(result.pageIds)
        if (result.failed > 0) emit(EnhanceEffect.Message(importFailure(result.failed, result.total)))
    }

    private fun launchWork(failureMessage: String, work: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                attempt({ editing.withLock { work() } }) { emit(EnhanceEffect.Message(failureMessage)) }
            } finally {
                send(EnhanceEvent.WorkEnded)
            }
        }
    }

    override fun onCleared() = finishDrafts.inBackground()

    private companion object {
        const val PREVIEW_SIDE = 1400
        const val ZOOMED_SIDE = 2800
        const val THUMBNAIL_SIDE = 220
        const val TURN_PAUSE_MILLIS = 400L
        const val SLIDER_PAUSE_MILLIS = 120L
    }
}
