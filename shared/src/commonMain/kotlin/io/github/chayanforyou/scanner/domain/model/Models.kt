package io.github.chayanforyou.scanner.domain.model

import kotlinx.serialization.Serializable

/**
 * Colour treatments, in the order the filter strip shows them.
 * [nativeId] is the value the scan core expects; never renumber it. Names are stored in the database.
 */
enum class ScanFilter(val nativeId: Int) {
    Original(0),
    Lighten(3),
    Magic(1),
    MagicPro(8),
    NoWatermark(9),
    NoHandwriting(10),
    NoShadow(2),
    BlackWhite(5),
    Eco(6),
    Grayscale(4),
    Invert(7),
}

/** Everything needed to rebuild a page image from its untouched original. */
data class PageEdits(
    val quad: Quad = Quad.Full,
    val quarterTurns: Int = 0,
    val filter: ScanFilter = ScanFilter.Magic,
    /** -100..100 */
    val brightness: Int = 0,
    /** -100..100 */
    val contrast: Int = 0,
    /** -100..100, from soft to sharp */
    val details: Int = 0,
    val marks: PageMarks = PageMarks(),
)

data class Page(
    val id: String,
    val documentId: String,
    val position: Int,
    val originalPath: String,
    val processedPath: String,
    val thumbnailPath: String,
    val width: Int,
    val height: Int,
    val edits: PageEdits,
    val title: String = "",
    val note: String = "",
    /** Text read from the page and kept by the user. */
    val text: PageText? = null,
) {
    /** Width over height; an unknown size counts as square. */
    val aspectRatio: Float get() = if (width > 0 && height > 0) width.toFloat() / height else 1f

    /** The photo stands in for the processed image, which still has to be rendered. */
    val isDraft: Boolean get() = processedPath == originalPath
}

data class Document(
    val id: String,
    val title: String,
    val folderId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val pageCount: Int,
    val coverPath: String?,
    val tags: List<String>,
)

/** A document has no pages while its first one is still being imported. */
fun List<Document>.withPagesNewestFirst(): List<Document> = filter { it.pageCount > 0 }.sortedByDescending { it.updatedAt }

data class Folder(
    val id: String,
    val name: String,
    val createdAt: Long,
    val documentCount: Int,
)

enum class DocumentSort { UpdatedNewest, UpdatedOldest, CreatedNewest, CreatedOldest, NameAscending, NameDescending }

enum class PageSize(val widthPt: Float, val heightPt: Float) {
    /** The PDF page takes the shape of the scan. */
    Auto(0f, 0f),
    A4(595.28f, 841.89f),
    Letter(612f, 792f),
    Legal(612f, 1008f),
}

/** [maxSide] caps the long edge in pixels; 0 keeps the scan as it is. */
enum class ExportQuality(val maxSide: Int, val jpegQuality: Int) {
    High(0, 92),
    Medium(2000, 80),
    Small(1400, 65),
}

@Serializable
enum class ExportFormat { Pdf, Jpeg, LongImage }

enum class Destination { Share, Save }

data class ExportedFile(val path: String, val mimeType: String, val sizeBytes: Long)

/** When the borders found in a photo are shown to be corrected. */
enum class BorderHabit(val label: String) { Ask("Ask"), EachScan("After each scan"), Later("Later") }

enum class FlashMode(val label: String) { On("On"), Off("Off"), Auto("Auto"), Torch("Stay On") }

enum class CaptureMode(val label: String) { Single("Single"), Batch("Batch") }

/** How many pages of a book one photo shows. */
enum class BookSpread(val label: String) { Single("Single"), Double("Double") }

/** What is shown only until it was seen once. */
enum class Guide { Camera, ImportFiles, EditText, SelectPhotos }

/** The long side is the width, as camera sensors give it. */
data class PhotoSize(val width: Int, val height: Int) {
    val pixels: Int get() = width * height
    val aspect: Float get() = width.toFloat() / height

    override fun toString() = "${width}x$height"

    companion object {
        fun parse(text: String): PhotoSize? {
            val sides = text.split('x').mapNotNull { it.toIntOrNull() }
            return if (sides.size == 2) PhotoSize(sides[0], sides[1]) else null
        }
    }
}

/** How a pen draws. [size] is the part of the thickest line it can draw. */
data class Ink(val color: Int, val opacity: Float, val size: Float)

data class AppSettings(
    val defaultFilter: ScanFilter = ScanFilter.Magic,
    val pageSize: PageSize = PageSize.A4,
    val quality: ExportQuality = ExportQuality.High,
    /** The address of the folder for Save to Local. Null until one was chosen. */
    val saveFolder: String? = null,
    val autoCrop: Boolean = true,
    val gridLayout: Boolean = false,
    val sort: DocumentSort = DocumentSort.UpdatedNewest,
    val autoCapture: Boolean = false,
    val cameraGrid: Boolean = false,
    val cameraSound: Boolean = true,
    /** Null for the largest the camera has. */
    val photoSize: PhotoSize? = null,
    val flash: FlashMode = FlashMode.Off,
    val captureMode: CaptureMode = CaptureMode.Single,
    val bookSpread: BookSpread = BookSpread.Double,
    val borderHabit: BorderHabit = BorderHabit.Ask,
    /** The pages of an open document, not the documents. */
    val pageGrid: Boolean = false,
    val collageLayout: CollageLayout = CollageLayout.TwoRows,
    /** Null until a pen was chosen. */
    val brush: Ink? = null,
    val signaturePen: Ink? = null,
    val smartEraseSize: Float = 0.7f,
    val eraserSize: Float = 0.4f,
    /** Empty when all languages are looked for. */
    val textLanguages: Set<TextLanguage> = emptySet(),
    val seenGuides: Set<Guide> = emptySet(),
    /** Packages of the apps last shared to, newest first. */
    val recentShareApps: List<String> = emptyList(),
)
