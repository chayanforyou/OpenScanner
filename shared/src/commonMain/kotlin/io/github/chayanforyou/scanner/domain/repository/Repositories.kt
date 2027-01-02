package io.github.chayanforyou.scanner.domain.repository

import io.github.chayanforyou.scanner.core.common.APP_NAME
import io.github.chayanforyou.scanner.domain.model.AppSettings
import io.github.chayanforyou.scanner.domain.model.Document
import io.github.chayanforyou.scanner.domain.model.Folder
import io.github.chayanforyou.scanner.domain.model.Guide
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.Signature
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface DocumentRepository {
    fun observeDocuments(): Flow<List<Document>>
    fun observeDocument(id: String): Flow<Document?>
    fun observePages(documentId: String): Flow<List<Page>>

    suspend fun document(id: String): Document?
    suspend fun pages(documentId: String): List<Page>
    suspend fun page(id: String): Page?
    suspend fun drafts(): List<Page>

    suspend fun createDocument(title: String, folderId: String?): String
    suspend fun rename(id: String, title: String)
    suspend fun moveToFolder(ids: Set<String>, folderId: String?)
    suspend fun setTags(id: String, tags: List<String>)

    suspend fun delete(ids: Set<String>)

    suspend fun appendPage(page: Page)

    /** Stores the page and removes the rendered files it replaces. */
    suspend fun updatePage(page: Page)
    suspend fun reorderPages(documentId: String, orderedIds: List<String>)
    suspend fun deletePage(id: String)
}

interface FolderRepository {
    fun observeFolders(): Flow<List<Folder>>
    suspend fun create(name: String): String
    suspend fun rename(id: String, name: String)

    suspend fun delete(id: String)
}

interface SettingsRepository {
    val settings: StateFlow<AppSettings>
    fun update(transform: (AppSettings) -> AppSettings)
}

private const val REMEMBERED_SHARE_APPS = 4

fun SettingsRepository.rememberSharedTo(app: String) =
    update { it.copy(recentShareApps = (listOf(app) + (it.recentShareApps - app)).take(REMEMBERED_SHARE_APPS)) }

fun SettingsRepository.markSeen(guide: Guide) = update { it.copy(seenGuides = it.seenGuides + guide) }

interface SignatureRepository {
    suspend fun all(): List<Signature>
    suspend fun store(signatures: List<Signature>)
}

interface ImageStore {
    fun newOriginalPath(documentId: String, pageId: String): String
    fun newRenderPath(documentId: String, pageId: String): String
    fun newThumbnailPath(documentId: String, pageId: String): String
    fun previewPath(name: String): String
    fun exportPath(fileName: String): String
    fun read(path: String): ByteArray
    fun write(path: String, bytes: ByteArray)

    /** For files too large to be put together in memory. */
    suspend fun writeInParts(path: String, writeAll: suspend (write: (ByteArray) -> Unit) -> Unit)

    fun size(path: String): Long
    fun delete(path: String)
    fun clearPreviews()
    fun clearExports()
}

/** Marks the page in the address of a PDF page. */
internal const val PDF_PAGE = "page="

/** Long edge in pixels a PDF page is drawn at: A4 at about 250 dpi. */
internal const val PDF_PAGE_SIDE = 2900

internal const val FILE_SCHEME = "file://"

internal fun fileUri(path: String) = FILE_SCHEME + path

/** One page to import. A photo still has to be cut to its page, a page of a PDF does not. */
data class SourcePage(val uri: String, val isPhoto: Boolean)

interface ImageImporter {
    /** The file name without its ending, or null when the source is not a PDF. */
    suspend fun pdfTitle(sourceUri: String): String?

    /** A PDF gives one entry per page and may be copied to [workingCopy], which must stay until they are imported. */
    suspend fun pagesOf(sourceUri: String, workingCopy: String): List<SourcePage>

    /** Copies the page into [targetPath] as an upright JPEG, whatever its source format. */
    suspend fun import(sourceUri: String, targetPath: String)
}

interface IdGenerator {
    fun newId(): String
}

interface AppClock {
    fun now(): Long

    /** Names the app and the local time; safe for use in file names. */
    fun newDocumentTitle(name: String = APP_NAME): String
}
