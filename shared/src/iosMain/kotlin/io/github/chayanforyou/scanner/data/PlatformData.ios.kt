package io.github.chayanforyou.scanner.data

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.room3.Room
import androidx.room3.RoomDatabase
import io.github.chayanforyou.scanner.data.db.AppDatabase
import io.github.chayanforyou.scanner.data.db.DATABASE_FILE
import io.github.chayanforyou.scanner.domain.repository.ImageImporter
import io.github.chayanforyou.scanner.domain.repository.PDF_PAGE
import io.github.chayanforyou.scanner.domain.repository.PDF_PAGE_SIDE
import io.github.chayanforyou.scanner.domain.repository.PhotoLibrary
import io.github.chayanforyou.scanner.domain.repository.SourcePage
import kotlin.math.max
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.IOException
import okio.Path.Companion.toPath
import okio.SYSTEM
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSSearchPathDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.writeToFile
import platform.PDFKit.PDFDocument
import platform.PDFKit.kPDFDisplayBoxCropBox
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation

private const val MAX_SIDE = 4608.0

actual val platformDataModule: Module = module {
    single<RoomDatabase.Builder<AppDatabase>> {
        val folder = directory(NSApplicationSupportDirectory) + "/databases"
        FileSystem.SYSTEM.createDirectories(folder.toPath())
        Room.databaseBuilder("$folder/$DATABASE_FILE")
    }
    single { StorageRoots(directory(NSApplicationSupportDirectory), directory(NSCachesDirectory)) }
    single<FontFamily.Resolver> { createFontFamilyResolver() }
    single<ImageImporter> { IosImageImporter(get()) }
    single<PhotoLibrary> { IosPhotoLibrary(get()) }
}

private fun directory(kind: NSSearchPathDirectory): String =
    NSSearchPathForDirectoriesInDomains(kind, NSUserDomainMask, true).first() as String

@OptIn(ExperimentalForeignApi::class)
internal class IosImageImporter(private val io: CoroutineDispatcher) : ImageImporter {
    override suspend fun pdfTitle(sourceUri: String): String? =
        pdfUrl(sourceUri)?.lastPathComponent?.substringBeforeLast('.')

    private fun pdfUrl(sourceUri: String): NSURL? = NSURL.URLWithString(sourceUri)?.takeIf { it.pathExtension?.lowercase() == "pdf" }

    override suspend fun pagesOf(sourceUri: String, workingCopy: String): List<SourcePage> = withContext(io) {
        val pdf = pdfUrl(sourceUri)?.let { PDFDocument(it) }?.takeUnless { it.isLocked() }
        if (pdf == null) listOf(SourcePage(sourceUri, isPhoto = true))
        else List(pdf.pageCount.toInt()) { SourcePage("$sourceUri#$PDF_PAGE$it", isPhoto = false) }
    }

    private suspend fun read(sourceUri: String): UIImage? {
        photoAsset(sourceUri)?.let { return originalOf(it)?.let(UIImage::imageWithData) }
        val url = NSURL.URLWithString(sourceUri)
        val pdfPage = url?.fragment?.removePrefix(PDF_PAGE)?.toIntOrNull()
        return if (pdfPage != null) drawPage(NSURL.fileURLWithPath(url.path!!), pdfPage) else UIImage.imageWithContentsOfFile(url?.path ?: sourceUri)
    }

    private fun drawPage(file: NSURL, index: Int): UIImage? {
        val page = PDFDocument(file).pageAtIndex(index.toULong()) ?: return null
        val (w, h) = page.boundsForBox(kPDFDisplayBoxCropBox).useContents { size.width to size.height }
        val turned = page.rotation % 180 != 0L
        val s = PDF_PAGE_SIDE / max(w, h)
        val size = if (turned) CGSizeMake(h * s, w * s) else CGSizeMake(w * s, h * s)
        return page.thumbnailOfSize(size, kPDFDisplayBoxCropBox)
    }

    override suspend fun import(sourceUri: String, targetPath: String): Unit = withContext(io) {
        val image = read(sourceUri) ?: throw IOException("Unsupported image")
        val (w, h) = image.size.useContents { width * image.scale to height * image.scale }
        val s = minOf(1.0, MAX_SIDE / max(w, h))
        val format = UIGraphicsImageRendererFormat().apply {
            scale = 1.0
            opaque = true
        }
        // Drawing bakes the EXIF orientation into the pixels.
        val upright = UIGraphicsImageRenderer(CGSizeMake(w * s, h * s), format).imageWithActions {
            image.drawInRect(CGRectMake(0.0, 0.0, w * s, h * s))
        }
        val data = UIImageJPEGRepresentation(upright, 0.95) ?: throw IOException("Could not encode image")
        if (!data.writeToFile(targetPath, atomically = true)) throw IOException("Could not store image")
    }
}
