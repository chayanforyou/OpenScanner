package io.github.chayanforyou.scanner.domain

import io.github.chayanforyou.scanner.domain.engine.CameraFrame
import io.github.chayanforyou.scanner.domain.engine.Detection
import io.github.chayanforyou.scanner.domain.engine.ImageSize
import io.github.chayanforyou.scanner.domain.engine.MarkPainter
import io.github.chayanforyou.scanner.domain.engine.ScanEngine
import io.github.chayanforyou.scanner.domain.model.AppSettings
import io.github.chayanforyou.scanner.domain.model.Document
import io.github.chayanforyou.scanner.domain.model.Mark
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.PageEdits
import io.github.chayanforyou.scanner.domain.model.Quad
import io.github.chayanforyou.scanner.domain.repository.AppClock
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.repository.IdGenerator
import io.github.chayanforyou.scanner.domain.repository.ImageImporter
import io.github.chayanforyou.scanner.domain.repository.ImageStore
import io.github.chayanforyou.scanner.domain.repository.SettingsRepository
import io.github.chayanforyou.scanner.domain.repository.SourcePage
import io.github.chayanforyou.scanner.domain.usecase.ImportImages
import io.github.chayanforyou.scanner.domain.usecase.OpenedImport
import io.github.chayanforyou.scanner.domain.usecase.PageImports
import io.github.chayanforyou.scanner.domain.usecase.RenderPage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Files are named after what is in them: "a.pdf" has two pages, a "broken" file cannot be read and a "slow" one never ends. */
class PageImportsTest {
    private val documents = MemoryDocuments()
    private val store = MemoryImages()
    private val settings = object : SettingsRepository {
        override val settings = MutableStateFlow(AppSettings(autoCrop = false))
        override fun update(transform: (AppSettings) -> AppSettings) = Unit
    }
    private val clock = object : AppClock {
        override fun now() = 0L
        override fun newDocumentTitle(name: String) = "New"
    }
    private val ids = object : IdGenerator {
        private val last = MutableStateFlow(0)
        override fun newId() = "${last.updateAndGet { it + 1 }}"
    }
    private val importImages = ImportImages(
        documents, NamedFiles, store, CopyingEngine, RenderPage(CopyingEngine, store, NoMarks), settings, ids, clock,
    )
    private val imports = PageImports(documents, importImages, NamedFiles, clock, Dispatchers.Default)

    private fun test(work: suspend CoroutineScope.() -> Unit) = runBlocking { withTimeout(10.seconds, work) }

    private suspend fun awaitDocuments(vararg titlesAndPages: Pair<String, Int>) {
        documents.all.first { all -> all.map { it.title to it.pages.size } == titlesAndPages.toList() }
    }

    @Test
    fun everyPdfBecomesItsOwnDocument() = test {
        assertEquals(OpenedImport(documentId = null, asGrid = false), imports.start(listOf("b.pdf", "a.pdf", ".pdf"), folderId = "f", separately = true))
        awaitDocuments("b" to 2, "a" to 2, "New" to 2)
        assertEquals(setOf<String?>("f"), documents.all.value.map { it.folderId }.toSet())
    }

    @Test
    fun severalPdfsShareOneDocument() = test {
        assertEquals(OpenedImport("doc0", asGrid = true), imports.start(listOf("a.pdf", "b.pdf"), folderId = null))
        awaitDocuments("New" to 4)
    }

    @Test
    fun onePdfOpens() = test {
        assertEquals(OpenedImport("doc0", asGrid = false), imports.start(listOf("a.pdf"), folderId = null))
        awaitDocuments("a" to 2)
    }

    @Test
    fun imagesShareOneDocument() = test {
        assertEquals(OpenedImport("doc0", asGrid = true), imports.start(listOf("1.jpg", "2.jpg"), folderId = null))
        awaitDocuments("New" to 2)
    }

    @Test
    fun oneImageIsReviewedFirst() = test {
        assertNull(imports.start(listOf("1.jpg"), folderId = null))
        awaitDocuments()
    }

    @Test
    fun imagesAmongPdfsShareOneDocument() = test {
        imports.start(listOf("a.pdf", "1.jpg", "b.pdf", "2.jpg", "3.jpg"), folderId = null, separately = true)
        awaitDocuments("a" to 2, "New" to 3, "b" to 2)
    }

    @Test
    fun brokenFileIsToldAndLeavesNothingBehind() = test {
        imports.start(listOf("a.pdf", "broken.pdf", "b.pdf"), folderId = null, separately = true)
        assertEquals("1 of 3 files could not be read", imports.messages.first())
        awaitDocuments("a" to 2, "b" to 2)
    }

    @Test
    fun brokenImageAmongPdfsIsTold() = test {
        imports.start(listOf("a.pdf", "1.jpg", "broken.jpg"), folderId = null, separately = true)
        assertEquals("1 of 3 files could not be read", imports.messages.first())
        awaitDocuments("a" to 2, "New" to 1)
    }

    @Test
    fun onlyBrokenFilesMakeNoDocument() = test {
        imports.start(listOf("broken.pdf", "broken.pdf"), folderId = null, separately = true)
        assertEquals("None of the files could be read", imports.messages.first())
        awaitDocuments()
    }

    @Test
    fun deletingOneDocumentStopsOnlyItsOwnImport() = test {
        imports.start(listOf("slow.pdf", "a.pdf", "broken.pdf"), folderId = null, separately = true)
        awaitDocuments("slow" to 0)
        documents.delete(setOf("doc0"))
        assertEquals("1 of 3 files could not be read", imports.messages.first())
        awaitDocuments("a" to 2)
    }
}

private object NamedFiles : ImageImporter {
    override suspend fun pdfTitle(sourceUri: String) = if (sourceUri.endsWith(".pdf")) sourceUri.removeSuffix(".pdf") else null

    override suspend fun pagesOf(sourceUri: String, workingCopy: String) = when {
        sourceUri == "slow.pdf" -> awaitCancellation()
        "broken" in sourceUri -> error("Not a PDF")
        pdfTitle(sourceUri) != null -> List(2) { SourcePage("$sourceUri#$it", isPhoto = false) }
        else -> listOf(SourcePage(sourceUri, isPhoto = true))
    }

    override suspend fun import(sourceUri: String, targetPath: String) = check("broken" !in sourceUri)
}

private data class MemoryDocument(val id: String, val title: String, val folderId: String?, val pages: List<Page> = emptyList())

private class MemoryDocuments : DocumentRepository {
    val all = MutableStateFlow(emptyList<MemoryDocument>())
    private var created = 0

    override fun observeDocuments() = all.map { all -> all.map { it.toDocument() } }
    override fun observeDocument(id: String) = observeDocuments().map { all -> all.find { it.id == id } }
    override fun observePages(documentId: String) = all.map { pages(documentId) }
    override suspend fun document(id: String) = observeDocument(id).first()
    override suspend fun pages(documentId: String) = all.value.find { it.id == documentId }?.pages.orEmpty()
    override suspend fun page(id: String) = all.value.flatMap { it.pages }.find { it.id == id }
    override suspend fun drafts() = emptyList<Page>()
    override suspend fun createDocument(title: String, folderId: String?): String {
        val id = "doc${created++}"
        all.update { it + MemoryDocument(id, title, folderId) }
        return id
    }
    override suspend fun delete(ids: Set<String>) = all.update { all -> all.filter { it.id !in ids } }
    override suspend fun appendPage(page: Page) = all.update { all -> all.map { if (it.id == page.documentId) it.copy(pages = it.pages + page) else it } }
    override suspend fun rename(id: String, title: String) = Unit
    override suspend fun moveToFolder(ids: Set<String>, folderId: String?) = Unit
    override suspend fun setTags(id: String, tags: List<String>) = Unit
    override suspend fun updatePage(page: Page) = Unit
    override suspend fun reorderPages(documentId: String, orderedIds: List<String>) = Unit
    override suspend fun deletePage(id: String) = Unit

    private fun MemoryDocument.toDocument() = Document(id, title, folderId, 0, 0, pages.size, coverPath = null, emptyList())
}

private class MemoryImages : ImageStore {
    override fun newOriginalPath(documentId: String, pageId: String) = "original/$pageId"
    override fun newRenderPath(documentId: String, pageId: String) = "render/$pageId"
    override fun newThumbnailPath(documentId: String, pageId: String) = "thumbnail/$pageId"
    override fun previewPath(name: String) = "preview/$name"
    override fun exportPath(fileName: String) = "export/$fileName"
    override fun read(path: String) = ByteArray(0)
    override fun write(path: String, bytes: ByteArray) = Unit
    override suspend fun writeInParts(path: String, writeAll: suspend (write: (ByteArray) -> Unit) -> Unit) = Unit
    override fun size(path: String) = 0L
    override fun delete(path: String) = Unit
    override fun clearPreviews() = Unit
    override fun clearExports() = Unit
}

private object CopyingEngine : ScanEngine {
    override suspend fun detectPage(imagePath: String) = Detection(Quad.Full, 0f)
    override suspend fun detectPage(frame: CameraFrame) = Detection(Quad.Full, 0f)
    override suspend fun render(sourcePath: String, targetPath: String, edits: PageEdits, maxSide: Int, jpegQuality: Int) = ImageSize(1, 1)
    override suspend fun clearPaper(sourcePath: String, targetPath: String) = Unit
    override suspend fun recompress(sourcePath: String, targetPath: String, maxSide: Int, jpegQuality: Int) = ImageSize(1, 1)
}

private object NoMarks : MarkPainter {
    override suspend fun paint(imagePath: String, marks: List<Mark>, jpegQuality: Int) = Unit
}
