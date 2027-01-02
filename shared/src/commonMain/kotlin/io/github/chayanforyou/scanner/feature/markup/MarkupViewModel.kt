package io.github.chayanforyou.scanner.feature.markup

import io.github.chayanforyou.scanner.domain.repository.SettingsRepository
import io.github.chayanforyou.scanner.domain.usecase.ReadPageText
import io.github.chayanforyou.scanner.domain.model.contains
import io.github.chayanforyou.scanner.domain.model.wordingOf
import io.github.chayanforyou.scanner.domain.model.reworded
import io.github.chayanforyou.scanner.domain.model.RewordedMark
import io.github.chayanforyou.scanner.domain.model.PrintedLine
import io.github.chayanforyou.scanner.core.ui.MatchLetters
import androidx.lifecycle.viewModelScope
import io.github.chayanforyou.scanner.core.common.MviViewModel
import io.github.chayanforyou.scanner.core.common.attempt
import io.github.chayanforyou.scanner.core.ui.MakeMarkFills
import io.github.chayanforyou.scanner.core.ui.MarkFills
import io.github.chayanforyou.scanner.domain.model.BrushMark
import io.github.chayanforyou.scanner.domain.model.EraseMark
import io.github.chayanforyou.scanner.domain.model.InkLine
import io.github.chayanforyou.scanner.domain.model.Mark
import io.github.chayanforyou.scanner.domain.model.MosaicMark
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.PageMarks
import io.github.chayanforyou.scanner.domain.model.PlacedMark
import io.github.chayanforyou.scanner.domain.model.Signature
import io.github.chayanforyou.scanner.domain.model.TextMark
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.repository.SignatureRepository
import io.github.chayanforyou.scanner.domain.usecase.EditPage
import io.github.chayanforyou.scanner.domain.usecase.FinishDrafts
import io.github.chayanforyou.scanner.domain.usecase.RenderPreview
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
enum class MarkupTool(val title: String) {
    Sign("Sign"),
    Text("Insert Text"),
    Brush("Brush"),
    Mosaic("Mosaic"),
    Erase("Smart Erase"),
    Reword("Edit Text"),
    Watermark("Add Watermark"),
}

/** [imagePath] shows the page without its marks. [lines] are missing until they were read. */
data class MarkedPage(
    val page: Page,
    val marks: List<Mark>,
    val imagePath: String? = null,
    val fills: MarkFills = MarkFills(),
    val lines: List<PrintedLine>? = null,
)

data class Rewording(val pageId: String, val before: List<Mark>, val after: List<Mark>)

data class MarkPlace(val pageId: String, val index: Int)

data class MarkupState(
    val tool: MarkupTool,
    val title: String = "",
    val pages: List<MarkedPage> = emptyList(),
    val selected: MarkPlace? = null,
    /** Lines drawn since the tool was opened; they form the last mark of the page. */
    val drawnLines: Int = 0,
    val undoneLines: List<InkLine> = emptyList(),
    val signatures: List<Signature> = emptyList(),
    val changed: Boolean = false,
    val saving: Boolean = false,
    val startIndex: Int = 0,
    /** Set until the first page was read. */
    val readingPercent: Int? = if (tool == MarkupTool.Reword) 0 else null,
    val rewordings: List<Rewording> = emptyList(),
    val undoneRewordings: List<Rewording> = emptyList(),
) {
    val characters: Int get() = pages.sumOf { page -> page.lines.orEmpty().sumOf { page.marks.wordingOf(it).length } }
    val selectedMark: PlacedMark? get() = selected?.let { place -> page(place.pageId)?.marks?.getOrNull(place.index) as? PlacedMark }

    fun page(id: String): MarkedPage? = pages.firstOrNull { it.page.id == id }
}

sealed interface MarkupEvent {
    data class Loaded(val title: String, val pages: List<MarkedPage>, val startIndex: Int = 0) : MarkupEvent
    data class ImageReady(val pageId: String, val path: String, val fills: MarkFills) : MarkupEvent
    data class SignaturesLoaded(val signatures: List<Signature>) : MarkupEvent
    data class SignatureAdded(val signature: Signature) : MarkupEvent
    data class SignatureForgotten(val signature: Signature) : MarkupEvent

    /** The new mark is selected. */
    data class MarkAdded(val pageId: String, val mark: PlacedMark) : MarkupEvent
    data class MarkSelected(val place: MarkPlace?) : MarkupEvent
    data class SelectedChanged(val mark: PlacedMark) : MarkupEvent
    data object SelectedCopiedToAllPages : MarkupEvent
    data object SelectedRemoved : MarkupEvent
    data class LineDrawn(val pageId: String, val line: InkLine) : MarkupEvent
    data object LineUndone : MarkupEvent
    data object LineRedone : MarkupEvent
    data class ReadingAdvanced(val percent: Int) : MarkupEvent
    data class LinesRead(val pageId: String, val lines: List<PrintedLine>) : MarkupEvent
    data object ReadingFailed : MarkupEvent
    data class Reworded(val pageId: String, val wordings: Map<PrintedLine, String>) : MarkupEvent
    data object RewordingUndone : MarkupEvent
    data object RewordingRedone : MarkupEvent
    data object Save : MarkupEvent
    data object SavingFailed : MarkupEvent
}

data object MarkupSaved

internal fun reduceMarkup(state: MarkupState, event: MarkupEvent): MarkupState = when (event) {
    is MarkupEvent.Loaded -> state.copy(title = event.title, pages = event.pages, startIndex = event.startIndex, selected = event.pages.firstOrNull()?.watermarkPlace().takeIf { state.tool == MarkupTool.Watermark })
    is MarkupEvent.ImageReady -> state.copy(
        pages = state.pages.map { if (it.page.id == event.pageId) it.copy(imagePath = event.path, fills = event.fills) else it },
    )
    is MarkupEvent.SignaturesLoaded -> state.copy(signatures = event.signatures)
    is MarkupEvent.SignatureAdded -> state.copy(signatures = listOf(event.signature) + state.signatures)
    is MarkupEvent.SignatureForgotten -> state.copy(signatures = state.signatures - event.signature)
    is MarkupEvent.MarkAdded -> state.withMarks(event.pageId) { it + event.mark }
        .copy(selected = MarkPlace(event.pageId, state.page(event.pageId)?.marks.orEmpty().size))
    is MarkupEvent.MarkSelected -> state.copy(selected = event.place)
    is MarkupEvent.SelectedChanged -> state.onSelected { place -> withMarks(place.pageId) { it.toMutableList().apply { set(place.index, event.mark) } } }
    MarkupEvent.SelectedCopiedToAllPages -> state.onSelected { place ->
        val mark = state.selectedMark ?: return@onSelected state
        state.pages.filter { it.page.id != place.pageId }.fold(state) { result, page -> result.withMarks(page.page.id) { it + mark } }
    }
    MarkupEvent.SelectedRemoved -> state.onSelected { place ->
        withMarks(place.pageId) { it.filterIndexed { index, _ -> index != place.index } }.copy(selected = null)
    }
    is MarkupEvent.LineDrawn -> state.withMarks(event.pageId) { it.withLine(event.line, state.tool, continues = state.drawnLines > 0) }
        .copy(drawnLines = state.drawnLines + 1, undoneLines = emptyList())
    MarkupEvent.LineUndone -> state.undoLine()
    MarkupEvent.LineRedone -> state.undoneLines.lastOrNull()?.let { line ->
        reduceMarkup(state, MarkupEvent.LineDrawn(state.pages.first().page.id, line)).copy(undoneLines = state.undoneLines.dropLast(1))
    } ?: state
    is MarkupEvent.ReadingAdvanced -> if (state.readingPercent == null) state else state.copy(readingPercent = event.percent)
    is MarkupEvent.LinesRead -> state.copy(
        readingPercent = null,
        pages = state.pages.map { if (it.page.id == event.pageId) it.copy(lines = event.lines.withRewordedOf(it.marks)) else it },
    )
    MarkupEvent.ReadingFailed -> state.copy(readingPercent = null)
    is MarkupEvent.Reworded -> state.page(event.pageId)?.let { page ->
        val rewording = Rewording(event.pageId, page.marks, page.marks.reworded(event.wordings))
        if (rewording.before == rewording.after) state
        else state.withMarks(event.pageId) { rewording.after }.copy(rewordings = state.rewordings + rewording, undoneRewordings = emptyList())
    } ?: state
    MarkupEvent.RewordingUndone -> state.rewordings.lastOrNull()?.let { last ->
        state.withMarks(last.pageId) { last.before }.copy(rewordings = state.rewordings.dropLast(1), undoneRewordings = state.undoneRewordings + last)
    } ?: state
    MarkupEvent.RewordingRedone -> state.undoneRewordings.lastOrNull()?.let { last ->
        state.withMarks(last.pageId) { last.after }.copy(rewordings = state.rewordings + last, undoneRewordings = state.undoneRewordings.dropLast(1))
    } ?: state
    MarkupEvent.Save -> (if (state.tool == MarkupTool.Watermark) state.watermarkOnAllPages() else state).copy(saving = true)
    MarkupEvent.SavingFailed -> state.copy(saving = false)
}

/** A line that was reworded on an earlier visit keeps the frame it was found in then. */
private fun List<PrintedLine>.withRewordedOf(marks: List<Mark>): List<PrintedLine> {
    val reworded = marks.filterIsInstance<RewordedMark>().map { it.line }
    return map { line -> reworded.firstOrNull { line.frame.center in it.frame } ?: line }.distinct()
}

private fun MarkedPage.watermarkPlace(): MarkPlace? = marks.indexOfFirst(::isWatermark).takeIf { it >= 0 }?.let { MarkPlace(page.id, it) }

/** The page in sight stands for the others that are open. */
private fun MarkupState.watermarkOnAllPages(): MarkupState {
    val watermark = pages.first().marks.filter(::isWatermark)
    if (watermark.isEmpty() && !changed) return this
    return copy(pages = pages.take(1) + pages.drop(1).map { it.copy(marks = it.marks.filterNot(::isWatermark) + watermark) })
}

private fun isWatermark(mark: Mark) = mark is TextMark && mark.isWatermark

private fun MarkupState.onSelected(change: MarkupState.(MarkPlace) -> MarkupState): MarkupState = selected?.let { change(it) } ?: this

private fun MarkupState.withMarks(pageId: String, change: (List<Mark>) -> List<Mark>): MarkupState =
    copy(pages = pages.map { if (it.page.id == pageId) it.copy(marks = change(it.marks)) else it }, changed = true)

private val Mark.lines: List<InkLine>
    get() = when (this) {
        is BrushMark -> lines
        is MosaicMark -> lines
        is EraseMark -> lines
        is PlacedMark, is RewordedMark -> emptyList()
    }

private fun inkMark(lines: List<InkLine>, tool: MarkupTool): Mark = when (tool) {
    MarkupTool.Mosaic -> MosaicMark(lines)
    MarkupTool.Erase, MarkupTool.Reword -> EraseMark(lines)
    else -> BrushMark(lines)
}

internal fun List<Mark>.withLine(line: InkLine, tool: MarkupTool, continues: Boolean): List<Mark> =
    if (continues) dropLast(1) + inkMark(last().lines + line, tool) else this + inkMark(listOf(line), tool)

/** Only one page is open while lines are drawn. */
private fun MarkupState.undoLine(): MarkupState {
    if (drawnLines == 0) return this
    val page = pages.first()
    val lines = page.marks.last().lines
    val rest = page.marks.dropLast(1)
    return withMarks(page.page.id) { if (drawnLines == 1) rest else rest + inkMark(lines.dropLast(1), tool) }
        .copy(drawnLines = drawnLines - 1, undoneLines = undoneLines + lines.last())
}

/** Without a [pageId], all pages of the document are open. Edit Text opens them all too, and starts at that page. */
class MarkupViewModel(
    private val documentId: String,
    private val pageId: String?,
    tool: MarkupTool,
    private val documents: DocumentRepository,
    private val signatures: SignatureRepository,
    private val renderPreview: RenderPreview,
    private val editPage: EditPage,
    private val makeFills: MakeMarkFills,
    private val readPageText: ReadPageText,
    private val matchLetters: MatchLetters,
    private val settings: SettingsRepository,
    private val finishDrafts: FinishDrafts,
) : MviViewModel<MarkupState, MarkupEvent, MarkupSaved>(MarkupState(tool), ::reduceMarkup) {
    private var stored: Map<String, List<Mark>> = emptyMap()

    init {
        launchOrTell("The pages could not be opened. Check free storage and try again.", { send(MarkupEvent.ReadingFailed) }) { load() }
        viewModelScope.launch { send(MarkupEvent.SignaturesLoaded(signatures.all())) }
    }

    private suspend fun load() {
        finishDrafts(documentId)
        val pages = documents.pages(documentId).filter { pageId == null || it.id == pageId || current.tool == MarkupTool.Reword }
            .map { MarkedPage(it, it.edits.marks.turnedTo(it.edits.quarterTurns, it.aspectRatio).items) }
        stored = pages.associate { it.page.id to it.marks }
        send(MarkupEvent.Loaded(documents.document(documentId)?.title.orEmpty(), pages, pages.indexOfFirst { it.page.id == pageId }.coerceAtLeast(0)))
        pages.sortedByDescending { it.page.id == pageId }.forEach { marked ->
            attempt({
                val path = renderPreview.withoutMarks(marked.page)
                val fills = makeFills(path, marked.marks + inkMark(emptyList(), current.tool))
                send(MarkupEvent.ImageReady(marked.page.id, path, fills))
                if (current.tool == MarkupTool.Reword) readLines(marked.page, path)
            }) {
                send(MarkupEvent.ReadingFailed)
                tell("The page could not be opened")
            }
        }
    }

    private suspend fun readLines(page: Page, imagePath: String) {
        val unmarked = page.copy(edits = page.edits.copy(marks = PageMarks()))
        val lines = readPageText.lines(unmarked, settings.settings.value.textLanguages) { send(MarkupEvent.ReadingAdvanced(it)) }
        send(MarkupEvent.LinesRead(page.id, matchLetters(imagePath, lines)))
    }

    override fun handle(event: MarkupEvent) {
        when (event) {
            is MarkupEvent.SignatureAdded, is MarkupEvent.SignatureForgotten -> viewModelScope.launch { signatures.store(current.signatures) }
            MarkupEvent.Save -> save()
            else -> Unit
        }
    }

    private fun save() = launchOrTell("The page could not be saved. Check free storage and try again.", { send(MarkupEvent.SavingFailed) }) {
        current.pages.filter { it.marks != stored[it.page.id] }.forEach { marked ->
            editPage(marked.page.id) { it.copy(marks = PageMarks(marked.marks, it.quarterTurns)) }
        }
        emit(MarkupSaved)
    }
}
