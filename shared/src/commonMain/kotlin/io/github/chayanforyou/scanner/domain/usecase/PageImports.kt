package io.github.chayanforyou.scanner.domain.usecase

import io.github.chayanforyou.scanner.core.common.attempt
import io.github.chayanforyou.scanner.domain.repository.AppClock
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.repository.ImageImporter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [failure] is set once an import that lost some pages has ended. */
data class PageImport(val job: Job, val waiting: List<WaitingPage>, val failure: ImportResult? = null)

/** Without a [documentId] the files become several documents, which show up one after the other. */
data class OpenedImport(val documentId: String?, val asGrid: Boolean)

/** [pdfTitle] is null unless this is a single PDF. */
private class NewDocument(val sources: List<String>, val pdfTitle: String?)

/**
 * Imports files into a new document that can be opened, and left, while they are still coming in.
 * Separately, each PDF gets a document of its own, and the images share one.
 */
class PageImports(
    private val documents: DocumentRepository,
    private val importImages: ImportImages,
    private val importer: ImageImporter,
    private val clock: AppClock,
    dispatcher: CoroutineDispatcher,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val imports = MutableStateFlow<Map<String, PageImport>>(emptyMap())
    private val _messages = Channel<String>(Channel.BUFFERED)

    /** What to tell once several documents were imported, whichever screen is open by then. */
    val messages: Flow<String> = _messages.receiveAsFlow()

    fun observe(documentId: String): Flow<PageImport?> = imports.map { it[documentId] }.distinctUntilChanged()

    fun forget(documentId: String) = imports.update { it - documentId }

    /** Returns null for a single photo, which is reviewed before it becomes a document. */
    suspend fun start(sources: List<String>, folderId: String?, separately: Boolean = false): OpenedImport? {
        val files = if (separately || sources.size == 1) split(sources) else listOf(NewDocument(sources, pdfTitle = null))
        val only = files.singleOrNull()
        if (only == null) {
            scope.launch { importEach(files, folderId) }
            return OpenedImport(documentId = null, asGrid = false)
        }
        if (only.pdfTitle == null && sources.size == 1) return null
        val documentId = create(only, folderId)
        launchImport(only.sources, documentId)
        return OpenedImport(documentId, asGrid = only.pdfTitle == null)
    }

    private suspend fun split(sources: List<String>): List<NewDocument> {
        val titles = sources.map { source -> attempt({ importer.pdfTitle(source) }) { null } }
        return sources.indices.groupBy { index -> index.takeIf { titles[it] != null } }
            .map { (pdf, files) -> NewDocument(files.map(sources::get), pdf?.let(titles::get)) }
    }

    /** One after the other, to keep the order of the files and not to hold several PDFs in memory. */
    private suspend fun importEach(files: List<NewDocument>, folderId: String?) {
        var failed = 0
        files.forEach { file ->
            attempt({
                val documentId = create(file, folderId)
                launchImport(file.sources, documentId) { result ->
                    // A PDF that lost only some pages says so when it is opened.
                    failed += if (file.pdfTitle == null) result.failed else if (result.pageIds.isEmpty()) 1 else 0
                }.join()
                discardIfEmpty(documentId)
            }) { failed += file.sources.size }
        }
        val total = files.sumOf { it.sources.size }
        if (failed > 0) _messages.trySend(if (failed == total) "None of the files could be read" else "$failed of $total files could not be read")
    }

    private suspend fun create(file: NewDocument, folderId: String?): String =
        documents.createDocument(file.pdfTitle?.ifBlank { null } ?: clock.newDocumentTitle(), folderId)

    private fun launchImport(sources: List<String>, documentId: String, onEnded: (ImportResult) -> Unit = {}): Job {
        val job = scope.launch(start = CoroutineStart.LAZY) { onEnded(import(sources, documentId)) }
        imports.update { it + (documentId to PageImport(job, sources.mapIndexed { index, source -> WaitingPage("$index", source) })) }
        job.start()
        inBackground { stopWhenDeleted(documentId, job) }
        return job
    }

    /** Called when a document is left. One that got no page from its import has nothing to show later. */
    fun discardIfEmpty(documentId: String) = inBackground {
        imports.value[documentId]?.job?.join()
        if (documents.pages(documentId).isEmpty()) {
            forget(documentId)
            documents.delete(setOf(documentId))
        }
    }

    private fun inBackground(work: suspend () -> Unit) {
        scope.launch { attempt({ work() }) {} }
    }

    private suspend fun import(sources: List<String>, documentId: String): ImportResult {
        val result = attempt({
            importImages(sources, intoDocument = documentId, onWaiting = { waiting -> change(documentId) { it.copy(waiting = waiting) } })
        }) {
            ImportResult(documentId, emptyList(), failed = sources.size, total = sources.size)
        }
        if (result.failed == 0) forget(documentId) else change(documentId) { it.copy(failure = result) }
        return result
    }

    private suspend fun stopWhenDeleted(documentId: String, job: Job) = coroutineScope {
        val deletion = launch {
            documents.observeDocument(documentId).first { it == null }
            job.cancel()
        }
        job.join()
        deletion.cancel()
        if (job.isCancelled) {
            forget(documentId)
            // The page being written when its document went may have left files behind.
            documents.delete(setOf(documentId))
        }
    }

    private fun change(documentId: String, change: (PageImport) -> PageImport) =
        imports.update { all -> all[documentId]?.let { all + (documentId to change(it)) } ?: all }
}
