package io.github.chayanforyou.scanner.domain.usecase

import io.github.chayanforyou.scanner.domain.model.ExportFormat
import io.github.chayanforyou.scanner.domain.model.ExportQuality
import io.github.chayanforyou.scanner.domain.model.PageSize
import io.github.chayanforyou.scanner.domain.repository.AppClock
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.repository.fileUri

/** Stores the pages of a document, joined into one picture, as a new document. */
class SaveLongImage(
    private val documents: DocumentRepository,
    private val exportDocument: ExportDocument,
    private val importImages: ImportImages,
    private val clock: AppClock,
) {
    fun newTitle(): String = clock.newDocumentTitle("Long Image")

    suspend operator fun invoke(documentId: String, title: String): String? {
        val picture = exportDocument(ExportRequest(documentId, ExportFormat.LongImage, PageSize.Auto, ExportQuality.High)).single()
        val folderId = documents.document(documentId)?.folderId
        return importImages(listOf(fileUri(picture.path)), folderId = folderId, content = PhotoContent.AsItIs, title = title).documentId
    }
}
