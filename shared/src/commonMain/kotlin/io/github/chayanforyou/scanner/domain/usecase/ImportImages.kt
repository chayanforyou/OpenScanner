package io.github.chayanforyou.scanner.domain.usecase

import io.github.chayanforyou.scanner.core.common.ImportProgress
import io.github.chayanforyou.scanner.core.common.attempt
import io.github.chayanforyou.scanner.domain.engine.ScanEngine
import io.github.chayanforyou.scanner.domain.model.NormPoint
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.PageEdits
import io.github.chayanforyou.scanner.domain.model.Quad
import io.github.chayanforyou.scanner.domain.model.ScanFilter
import io.github.chayanforyou.scanner.domain.pdf.readJpegInfo
import io.github.chayanforyou.scanner.domain.repository.AppClock
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.repository.FILE_SCHEME
import io.github.chayanforyou.scanner.domain.repository.IdGenerator
import io.github.chayanforyou.scanner.domain.repository.ImageImporter
import io.github.chayanforyou.scanner.domain.repository.ImageStore
import io.github.chayanforyou.scanner.domain.repository.SettingsRepository
import io.github.chayanforyou.scanner.domain.repository.SourcePage
import kotlin.math.hypot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/** A page still to be imported. It keeps [id] once it is stored. */
data class WaitingPage(val id: String, val source: String)

/** What a photo shows, and so how it is cut. */
enum class PhotoContent { Page, OpenBook, AsItIs }

/** What the user or the task already settled; the rest is found or comes from the settings. */
data class PhotoCut(val quad: Quad? = null, val filter: ScanFilter? = null)

data class ImportResult(val documentId: String?, val pageIds: List<String>, val failed: Int, val total: Int) {
    val failureMessage: String?
        get() = when (failed) {
            0 -> null
            total -> if (total == 1) "That file could not be read" else "None of the pages could be read"
            else -> "$failed of $total pages could not be read"
        }
}

class ImportImages(
    private val documents: DocumentRepository,
    private val importer: ImageImporter,
    private val images: ImageStore,
    private val engine: ScanEngine,
    private val renderPage: RenderPage,
    private val settings: SettingsRepository,
    private val ids: IdGenerator,
    private val clock: AppClock,
) {
    /** [asDrafts] is for photos the camera wrote itself. They are stored at once and rendered later, by [FinishDrafts]. */
    suspend operator fun invoke(
        sources: List<String>,
        intoDocument: String? = null,
        folderId: String? = null,
        content: PhotoContent = PhotoContent.Page,
        cut: PhotoCut = PhotoCut(),
        title: String? = null,
        asDrafts: Boolean = false,
        onWaiting: (List<WaitingPage>) -> Unit = {},
        onProgress: (ImportProgress) -> Unit = {},
    ): ImportResult = withContext(Dispatchers.IO) {
        val workingCopies = sources.map { images.previewPath("import_${ids.newId()}.pdf") }
        try {
            importPages(sources.zip(workingCopies).flatMap { (source, copy) -> pagesOf(source, copy) }, intoDocument, folderId, content, cut, title, asDrafts, onWaiting, onProgress)
        } finally {
            workingCopies.forEach(images::delete)
        }
    }

    private suspend fun pagesOf(source: String, workingCopy: String): List<SourcePage> = attempt({
        importer.pagesOf(source, workingCopy)
    }) {
        listOf(SourcePage(source, isPhoto = true))  // Fails again below, where it is counted.
    }

    private suspend fun importPages(
        sources: List<SourcePage>,
        intoDocument: String?,
        folderId: String?,
        content: PhotoContent,
        cut: PhotoCut,
        title: String?,
        asDrafts: Boolean,
        onWaiting: (List<WaitingPage>) -> Unit,
        onProgress: (ImportProgress) -> Unit,
    ): ImportResult {
        var documentId = intoDocument
        var failed = 0
        val imported = mutableListOf<String>()
        val waiting = sources.map { WaitingPage(ids.newId(), it.uri) }
        onWaiting(waiting)
        sources.forEachIndexed { index, source ->
            // A new document is only created once a first image decodes, so a failed import leaves nothing behind.
            val pageId = waiting[index].id
            val staged = images.previewPath("import_$pageId.jpg")
            try {
                // The camera's own photos can be read as they are.
                val photo = if (asDrafts) source.uri.removePrefix(FILE_SCHEME) else staged.also { importer.import(source.uri, it) }
                val cuts = if (source.isPhoto && content != PhotoContent.AsItIs) cutPhoto(photo, content, cut) else listOf(PageEdits(filter = ScanFilter.Original))
                val target = documentId
                    ?: documents.createDocument(title ?: clock.newDocumentTitle(), folderId).also { documentId = it }
                cuts.forEachIndexed { part, edits ->
                    val id = if (part == 0) pageId else ids.newId()
                    documents.appendPage(newPage(id, target, photo, edits, asDrafts))
                    imported += id
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // One unreadable image must not lose the others.
                failed++
            } finally {
                images.delete(staged)
            }
            onWaiting(waiting.drop(index + 1))
            onProgress(ImportProgress(index + 1, sources.size))
        }
        if (imported.isEmpty() && intoDocument == null) {
            documentId?.let { documents.delete(setOf(it)) }
            documentId = null
        }
        return ImportResult(documentId, imported, failed, sources.size)
    }

    private suspend fun cutPhoto(path: String, content: PhotoContent, cut: PhotoCut): List<PageEdits> {
        val prefs = settings.settings.value
        val quad = cut.quad ?: if (prefs.autoCrop) engine.detectPage(path).quad else Quad.Full
        val whole = PageEdits(quad = quad, filter = cut.filter ?: prefs.defaultFilter)
        return if (content == PhotoContent.OpenBook) whole.bookPages(readJpegInfo(images.read(path)).aspectRatio) else listOf(whole)
    }

    private suspend fun newPage(id: String, documentId: String, source: String, edits: PageEdits, asDraft: Boolean): Page {
        val original = images.newOriginalPath(documentId, id)
        images.write(original, images.read(source))
        val draft = Page(id, documentId, position = 0, original, processedPath = original, thumbnailPath = original, width = 0, height = 0, edits)
        return if (asDraft) draft else renderPage(draft)
    }
}

/** An open book is wider than high. If it is not in the photo, the phone was held sideways with its top to the left. */
internal fun PageEdits.bookPages(photoAspect: Float): List<PageEdits> {
    fun length(a: NormPoint, b: NormPoint) = hypot((a.x - b.x) * photoAspect, a.y - b.y)
    val sideways = quad.run { length(topLeft, topRight) + length(bottomLeft, bottomRight) < length(topLeft, bottomLeft) + length(topRight, bottomRight) }
    if (!sideways) return quad.halves().toList().map { copy(quad = it) }
    val upright = quad.rotated(SIDEWAYS_TURNS).halves()
    return upright.toList().map { copy(quad = it.rotated(4 - SIDEWAYS_TURNS), quarterTurns = SIDEWAYS_TURNS) }
}

private const val SIDEWAYS_TURNS = 3
