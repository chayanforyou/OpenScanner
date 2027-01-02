package io.github.chayanforyou.scanner.domain.usecase

import io.github.chayanforyou.scanner.core.common.attempt
import io.github.chayanforyou.scanner.domain.engine.MarkPainter
import io.github.chayanforyou.scanner.domain.engine.ScanEngine
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.PageEdits
import io.github.chayanforyou.scanner.domain.model.PageMarks
import io.github.chayanforyou.scanner.domain.model.ScanFilter
import io.github.chayanforyou.scanner.domain.model.reworded
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.repository.ImageStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Rebuilds a page's processed image and thumbnail. Each render gets fresh paths so image caches never go stale. */
class RenderPage(private val engine: ScanEngine, private val images: ImageStore, private val painter: MarkPainter) {
    suspend operator fun invoke(page: Page): Page {
        val processed = images.newRenderPath(page.documentId, page.id)
        val thumbnail = images.newThumbnailPath(page.documentId, page.id)
        val size = engine.render(page.originalPath, processed, page.edits)
        val marks = page.edits.marks.turnedTo(page.edits.quarterTurns, size.aspectRatio)
        if (marks.items.isNotEmpty()) painter.paint(processed, marks.items, MARKED_QUALITY)
        engine.recompress(processed, thumbnail, THUMBNAIL_SIDE, 80)
        return page.copy(
            processedPath = processed,
            thumbnailPath = thumbnail,
            width = size.width,
            height = size.height,
            edits = page.edits.copy(marks = marks),
        )
    }

    private companion object {
        const val THUMBNAIL_SIDE = 480
        const val MARKED_QUALITY = 95
    }
}

class EditPage(private val documents: DocumentRepository, private val renderPage: RenderPage) {
    private val rendering = Mutex()

    suspend operator fun invoke(pageId: String, change: (PageEdits) -> PageEdits): Unit = rendering.withLock {
        val page = documents.page(pageId) ?: return
        val edits = change(page.edits)
        if (edits == page.edits && !page.isDraft) return
        // Another cut of the photo holds other text.
        val text = page.text?.takeIf { edits.quad == page.edits.quad }?.turned(edits.quarterTurns - page.edits.quarterTurns)
            ?.reworded(page.edits.marks.items, edits.marks.items, page.aspectRatio)
        documents.updatePage(renderPage(page.copy(edits = edits, text = text)))
    }
}

/** Renders the pages that were stored as drafts, so that the camera did not have to wait for it. */
class FinishDrafts(private val documents: DocumentRepository, private val editPage: EditPage, dispatcher: CoroutineDispatcher) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    suspend operator fun invoke(documentId: String) = documents.pages(documentId).filter { it.isDraft }.forEach { finish(it) }

    fun inBackground() {
        scope.launch {
            // What fails here stays a draft and is tried again later.
            attempt({ documents.drafts() }) { emptyList() }.forEach { attempt({ finish(it) }) {} }
        }
    }

    private suspend fun finish(draft: Page) = editPage(draft.id) { it }
}

/** Small renders of one page, used by the filter strip and the live preview. */
class RenderPreview(private val engine: ScanEngine, private val images: ImageStore, private val painter: MarkPainter) {
    private val rendering = Mutex()

    /** Brightness and contrast are left out: the UI applies them live with the same formula the engine uses. */
    suspend operator fun invoke(page: Page, filter: ScanFilter, details: Int, maxSide: Int): String {
        val edits = page.edits.copy(filter = filter, brightness = 0, contrast = 0, details = details)
        return cached("${page.id}_${edits.hashCode().toUInt()}_$maxSide.jpg") { path ->
            val size = engine.render(page.originalPath, path, edits, maxSide, 85)
            val marks = edits.marks.turnedTo(edits.quarterTurns, size.aspectRatio).items
            if (marks.isNotEmpty()) painter.paint(path, marks, jpegQuality = 85)
        }
    }

    /** The page as it is stored, but free of the marks on it. */
    suspend fun withoutMarks(page: Page): String {
        if (page.edits.marks.items.isEmpty()) return page.processedPath
        val edits = page.edits.copy(marks = PageMarks())
        return cached("${page.id}_${edits.hashCode().toUInt()}_unmarked.jpg") { engine.render(page.originalPath, it, edits, UNMARKED_SIDE, 90) }
    }

    /** A file that is there counts as finished, so one that was given up half way must go. */
    private suspend fun cached(name: String, draw: suspend (path: String) -> Unit): String = rendering.withLock {
        val path = images.previewPath(name)
        if (images.size(path) > 0L) return path
        try {
            draw(path)
        } catch (e: Throwable) {
            images.delete(path)
            throw e
        }
        path
    }

    private companion object {
        const val UNMARKED_SIDE = 2400
    }
}

/** Puts freshly imported pages where an older page was, and removes that page. */
class ReplacePage(private val documents: DocumentRepository) {
    suspend operator fun invoke(documentId: String, oldPageId: String, newPageIds: List<String>) {
        val kept = documents.pages(documentId).map { it.id } - newPageIds.toSet()
        if (oldPageId !in kept) return
        documents.reorderPages(documentId, kept.flatMap { if (it == oldPageId) newPageIds + it else listOf(it) })
        documents.deletePage(oldPageId)
    }
}
