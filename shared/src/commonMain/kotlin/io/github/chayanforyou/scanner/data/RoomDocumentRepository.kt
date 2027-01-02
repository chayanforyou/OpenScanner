package io.github.chayanforyou.scanner.data

import io.github.chayanforyou.scanner.data.db.DocumentDao
import io.github.chayanforyou.scanner.data.db.DocumentEntity
import io.github.chayanforyou.scanner.data.db.DocumentSummary
import io.github.chayanforyou.scanner.data.db.PageEntity
import io.github.chayanforyou.scanner.domain.model.Document
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.PageEdits
import io.github.chayanforyou.scanner.domain.model.PageMarks
import io.github.chayanforyou.scanner.domain.model.Quad
import io.github.chayanforyou.scanner.domain.model.ScanFilter
import io.github.chayanforyou.scanner.domain.repository.AppClock
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.repository.IdGenerator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private const val TAG_SEPARATOR = '\u001F'

class RoomDocumentRepository(
    private val dao: DocumentDao,
    private val files: FileImageStore,
    private val ids: IdGenerator,
    private val clock: AppClock,
    private val io: CoroutineDispatcher,
) : DocumentRepository {
    override fun observeDocuments(): Flow<List<Document>> =
        dao.observeDocuments().map { rows -> rows.map { it.toDomain() } }

    override fun observeDocument(id: String): Flow<Document?> = dao.observeDocument(id).map { it?.toDomain() }

    override fun observePages(documentId: String): Flow<List<Page>> =
        dao.observePages(documentId).map { rows -> rows.map { it.toDomain() } }

    override suspend fun document(id: String): Document? = dao.document(id)?.toDomain()

    override suspend fun pages(documentId: String): List<Page> = dao.pages(documentId).map { it.toDomain() }

    override suspend fun page(id: String): Page? = dao.page(id)?.toDomain()

    override suspend fun drafts(): List<Page> = dao.drafts().map { it.toDomain() }

    override suspend fun createDocument(title: String, folderId: String?): String {
        val id = ids.newId()
        val now = clock.now()
        dao.insertDocument(DocumentEntity(id, title, folderId, now, now))
        return id
    }

    override suspend fun rename(id: String, title: String) = dao.rename(id, title, clock.now())

    override suspend fun moveToFolder(ids: Set<String>, folderId: String?) = dao.move(ids.toList(), folderId)

    override suspend fun setTags(id: String, tags: List<String>) = dao.replaceTags(
        id,
        tags.map { it.replace(TAG_SEPARATOR, ' ').trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() },
    )

    override suspend fun delete(ids: Set<String>) {
        // Rows go first: a leftover file is harmless, a row without its file is a broken document.
        dao.deleteDocuments(ids)
        withContext(io) { ids.forEach(files::deleteDocument) }
    }

    override suspend fun appendPage(page: Page) = dao.appendPage(page.toEntity(), clock.now())

    override suspend fun updatePage(page: Page) {
        val new = page.toEntity()
        // A page deleted while it was rendered leaves only the new files behind.
        val unused = dao.updatePage(new, clock.now())?.run { renders - new.renders } ?: new.renders
        withContext(io) { unused.forEach { files.delete(files.toAbsolute(it)) } }
    }

    override suspend fun reorderPages(documentId: String, orderedIds: List<String>) =
        dao.reorderPages(documentId, orderedIds, clock.now())

    override suspend fun deletePage(id: String) {
        val old = dao.deletePage(id, clock.now()) ?: return
        withContext(io) {
            listOf(old.originalFile, old.processedFile, old.thumbnailFile).forEach { files.delete(files.toAbsolute(it)) }
        }
    }

    private fun DocumentSummary.toDomain() = Document(
        id = id,
        title = title,
        folderId = folderId,
        createdAt = createdAt,
        updatedAt = updatedAt,
        pageCount = pageCount,
        coverPath = coverFile?.let(files::toAbsolute),
        tags = tags?.split(TAG_SEPARATOR).orEmpty(),
    )

    private fun PageEntity.toDomain() = Page(
        id = id,
        documentId = documentId,
        position = position,
        originalPath = files.toAbsolute(originalFile),
        processedPath = files.toAbsolute(processedFile),
        thumbnailPath = files.toAbsolute(thumbnailFile),
        width = width,
        height = height,
        edits = PageEdits(
            quad = decodeQuad(quad),
            quarterTurns = quarterTurns,
            filter = ScanFilter.entries.firstOrNull { it.name == filter } ?: ScanFilter.Original,
            brightness = brightness,
            contrast = contrast,
            details = details,
            marks = decodeOrNull(marks) ?: PageMarks(),
        ),
        title = title,
        note = note,
        text = decodeOrNull(text),
    )

    private fun Page.toEntity() = PageEntity(
        id = id,
        documentId = documentId,
        position = position,
        originalFile = files.toStored(originalPath),
        processedFile = files.toStored(processedPath),
        thumbnailFile = files.toStored(thumbnailPath),
        width = width,
        height = height,
        quad = edits.quad.toFloatArray().joinToString(" "),
        quarterTurns = edits.quarterTurns.mod(4),
        filter = edits.filter.name,
        brightness = edits.brightness,
        contrast = edits.contrast,
        details = edits.details,
        marks = if (edits.marks.items.isEmpty()) "" else marksJson.encodeToString(edits.marks),
        title = title,
        note = note,
        text = text?.let { marksJson.encodeToString(it) }.orEmpty(),
    )
}

private val PageEntity.renders get() = setOf(processedFile, thumbnailFile) - originalFile

private fun decodeQuad(text: String): Quad {
    val v = text.split(' ').mapNotNull { it.toFloatOrNull() }
    return if (v.size == 8) Quad.fromValues(v::get) else Quad.Full
}
