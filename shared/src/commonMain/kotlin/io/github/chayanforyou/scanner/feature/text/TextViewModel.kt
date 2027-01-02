package io.github.chayanforyou.scanner.feature.text

import androidx.lifecycle.viewModelScope
import io.github.chayanforyou.scanner.core.common.MviViewModel
import io.github.chayanforyou.scanner.core.common.attempt
import io.github.chayanforyou.scanner.domain.model.Destination
import io.github.chayanforyou.scanner.domain.model.ExportedFile
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.PageSize
import io.github.chayanforyou.scanner.domain.model.PageText
import io.github.chayanforyou.scanner.domain.model.TextLanguage
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.repository.SettingsRepository
import io.github.chayanforyou.scanner.domain.repository.rememberSharedTo
import io.github.chayanforyou.scanner.domain.usecase.ExportText
import io.github.chayanforyou.scanner.domain.usecase.FinishDrafts
import io.github.chayanforyou.scanner.domain.usecase.ReadPageText
import io.github.chayanforyou.scanner.domain.usecase.TextFormat
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class TextState(
    val title: String = "",
    val pages: List<Page> = emptyList(),
    val index: Int = 0,
    val texts: Map<String, PageText> = emptyMap(),
    /** Empty when all languages are looked for. */
    val languages: Set<TextLanguage> = emptySet(),
    /** Percentage of all pages; null when nothing is being read. */
    val progress: Int? = null,
    /** Counts readings, so that the text field knows when to start over. */
    val readings: Int = 0,
    val edited: Boolean = false,
    /** What Word lays the text out on. */
    val paper: PageSize = PageSize.A4,
    val saveFolder: String? = null,
    val recentApps: List<String> = emptyList(),
) {
    val page: Page? get() = pages.getOrNull(index)
    val text: PageText? get() = page?.let { texts[it.id] }
}

sealed interface TextEvent {
    data class Loaded(val title: String, val pages: List<Page>, val languages: Set<TextLanguage>, val paper: PageSize) : TextEvent
    data class PageShown(val index: Int) : TextEvent
    data class LanguagesChosen(val languages: Set<TextLanguage>) : TextEvent
    data object ReadingStarted : TextEvent
    data class ReadingAdvanced(val percent: Int) : TextEvent
    data class PageRead(val pageId: String, val text: PageText) : TextEvent
    data object ReadingEnded : TextEvent
    data object ReadingStopped : TextEvent
    data class TextChanged(val pageId: String, val text: String) : TextEvent
    /** A Word file holds all pages, a text file the one that is shown. */
    data class Export(val format: TextFormat, val destination: Destination) : TextEvent
    data class SharedTo(val app: String) : TextEvent
    data object Save : TextEvent
    data object Saved : TextEvent
}

sealed interface TextEffect {
    data object Saved : TextEffect
    data object Closed : TextEffect
    data class Deliver(val file: ExportedFile, val destination: Destination) : TextEffect
}

internal fun reduceText(state: TextState, event: TextEvent): TextState = when (event) {
    is TextEvent.Loaded -> state.copy(
        title = event.title, pages = event.pages, languages = event.languages, paper = event.paper,
        texts = event.pages.mapNotNull { page -> page.text?.let { page.id to it } }.toMap(),
    )
    is TextEvent.PageShown -> state.copy(index = event.index.coerceIn(0, state.pages.lastIndex.coerceAtLeast(0)))
    is TextEvent.LanguagesChosen -> state.copy(languages = event.languages)
    TextEvent.ReadingStarted -> state.copy(progress = 0)
    // A reading that was stopped can still report once.
    is TextEvent.ReadingAdvanced -> if (state.progress == null) state else state.copy(progress = event.percent)
    is TextEvent.PageRead -> state.copy(texts = state.texts + (event.pageId to event.text), readings = state.readings + 1)
    TextEvent.ReadingEnded, TextEvent.ReadingStopped -> state.copy(progress = null)
    is TextEvent.TextChanged -> {
        val text = state.texts[event.pageId]
        if (event.text == text?.text.orEmpty()) state
        else state.copy(texts = state.texts + (event.pageId to (text ?: PageText("")).edited(event.text)), edited = true)
    }
    TextEvent.Saved -> state.copy(edited = false)
    is TextEvent.Export, is TextEvent.SharedTo, TextEvent.Save -> state
}

class TextViewModel(
    private val documentId: String,
    /** All pages when empty. */
    private val pageIds: List<String>,
    private val documents: DocumentRepository,
    private val readPageText: ReadPageText,
    private val settings: SettingsRepository,
    private val exportText: ExportText,
    private val finishDrafts: FinishDrafts,
) : MviViewModel<TextState, TextEvent, TextEffect>(settings.settings.value.let { TextState(saveFolder = it.saveFolder, recentApps = it.recentShareApps) }, ::reduceText) {
    private var reading: Job? = null

    init {
        viewModelScope.launch {
            // Text is read from the photo, so a page that could not be finished does no harm.
            attempt({ finishDrafts(documentId) }) {}
            val stored = documents.pages(documentId)
            val pages = if (pageIds.isEmpty()) stored else pageIds.mapNotNull { id -> stored.firstOrNull { it.id == id } }
            val (languages, paper) = settings.settings.value.run { textLanguages to pageSize }
            send(TextEvent.Loaded(documents.document(documentId)?.title.orEmpty(), pages, languages, paper))
            read(current.pages.filter { it.text == null })
        }
    }

    override fun handle(event: TextEvent) {
        when (event) {
            is TextEvent.LanguagesChosen -> {
                settings.update { it.copy(textLanguages = event.languages) }
                read(current.pages)
            }
            TextEvent.ReadingStopped -> {
                reading?.cancel()
                if (current.texts.isEmpty()) emit(TextEffect.Closed)
            }
            is TextEvent.Export -> export(event.format, event.destination)
            is TextEvent.SharedTo -> settings.rememberSharedTo(event.app)
            TextEvent.Save -> save()
            else -> Unit
        }
    }

    private fun read(pages: List<Page>) {
        if (pages.isEmpty()) return
        send(TextEvent.ReadingStarted)
        reading = viewModelScope.launch {
            attempt({
                pages.forEachIndexed { done, page ->
                    val text = readPageText(page, current.languages) { send(TextEvent.ReadingAdvanced((done * 100 + it) / pages.size)) }
                    send(TextEvent.PageRead(page.id, text))
                }
            }) {
                tell("The text could not be read. Check free storage and try again.")
            }
            send(TextEvent.ReadingEnded)
        }
    }

    private fun export(format: TextFormat, destination: Destination) = launchOrTell("The file could not be written. Check free storage and try again.") {
        store()
        val pages = if (format == TextFormat.Word) current.pages else listOfNotNull(current.page)
        val file = exportText(current.title, pages.map { it to (current.texts[it.id] ?: PageText("")) }, format)
        emit(TextEffect.Deliver(file, destination))
    }

    private fun save() = launchOrTell("The text could not be saved. Check free storage and try again.") {
        store()
        emit(TextEffect.Saved)
    }

    private suspend fun store() {
        current.texts.forEach { (id, text) ->
            documents.page(id)?.takeIf { it.text != text }?.let { documents.updatePage(it.copy(text = text)) }
        }
        send(TextEvent.Saved)
    }
}
