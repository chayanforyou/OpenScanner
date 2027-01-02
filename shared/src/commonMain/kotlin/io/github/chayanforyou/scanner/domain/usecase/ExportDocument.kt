package io.github.chayanforyou.scanner.domain.usecase

import io.github.chayanforyou.scanner.domain.engine.ScanEngine
import io.github.chayanforyou.scanner.domain.engine.SheetPainter
import io.github.chayanforyou.scanner.domain.model.ExportFormat
import io.github.chayanforyou.scanner.domain.model.ExportQuality
import io.github.chayanforyou.scanner.domain.model.ExportedFile
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.PageSize
import io.github.chayanforyou.scanner.domain.model.longImage
import io.github.chayanforyou.scanner.domain.pdf.PdfWriter
import io.github.chayanforyou.scanner.domain.repository.DocumentRepository
import io.github.chayanforyou.scanner.domain.repository.ImageStore
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

private const val LONG_IMAGE_WIDTH = 1440
// Keeps the picture, at 4 bytes per pixel, within what a phone can hold in memory.
private const val LONG_IMAGE_PIXELS = 40_000_000f
private const val LONGEST_JPEG = 65_000f

data class ExportRequest(
    val documentId: String,
    val format: ExportFormat,
    val pageSize: PageSize,
    val quality: ExportQuality,
)

class ExportDocument(
    private val documents: DocumentRepository,
    private val images: ImageStore,
    private val engine: ScanEngine,
    private val painter: SheetPainter,
    private val finishDrafts: FinishDrafts,
) {
    suspend operator fun invoke(request: ExportRequest, onProgress: (done: Int) -> Unit = {}): List<ExportedFile> = withContext(Dispatchers.IO) {
        val document = requireNotNull(documents.document(request.documentId)) { "Document no longer exists" }
        finishDrafts(request.documentId)
        val pages = documents.pages(request.documentId)
        require(pages.isNotEmpty()) { "Document has no pages" }
        val name = safeFileName(document.title)
        images.clearExports()

        when (request.format) {
            ExportFormat.Pdf -> {
                val path = images.exportPath("$name.pdf")
                images.writeInParts(path) { write ->
                    val writer = PdfWriter(document.title, write)
                    pages.forEachIndexed { i, page ->
                        writer.addJpegPage(sized(page, request.quality), request.pageSize)
                        onProgress(i + 1)
                    }
                    writer.finish()
                }
                listOf(ExportedFile(path, "application/pdf", images.size(path)))
            }

            ExportFormat.LongImage -> {
                val (placed, height) = longImage(pages)
                val width = minOf(LONG_IMAGE_WIDTH, sqrt(LONG_IMAGE_PIXELS / height).toInt(), (LONGEST_JPEG / height).toInt())
                val path = images.exportPath("$name.jpg")
                painter.paintSheet(path, placed, height, width)
                onProgress(pages.size)
                listOf(ExportedFile(path, "image/jpeg", images.size(path)))
            }

            ExportFormat.Jpeg -> pages.mapIndexed { i, page ->
                val path = images.exportPath(pictureName(document.title, i, pages.size))
                images.write(path, sized(page, request.quality))
                onProgress(i + 1)
                ExportedFile(path, "image/jpeg", images.size(path))
            }
        }
    }

    /** High quality embeds the page JPEG untouched, so nothing is lost to a second compression. */
    private suspend fun sized(page: Page, quality: ExportQuality): ByteArray {
        if (quality.maxSide == 0) return images.read(page.processedPath)
        val resized = images.previewPath("export_${page.id}.jpg")
        try {
            engine.recompress(page.processedPath, resized, quality.maxSide, quality.jpegQuality)
            return images.read(resized)
        } finally {
            images.delete(resized)
        }
    }
}

internal fun pictureName(title: String, index: Int, count: Int): String {
    val suffix = if (count > 1) "_${(index + 1).toString().padStart(2, '0')}" else ""
    return "${safeFileName(title)}$suffix.jpg"
}

internal fun safeFileName(title: String): String =
    title.map { if (it in "\\/:*?\"<>|" || it < ' ') '_' else it }
        .joinToString("")
        .trim(' ', '.')
        .take(80)
        .trimEnd(' ', '.')
        .ifEmpty { "Scan" }
