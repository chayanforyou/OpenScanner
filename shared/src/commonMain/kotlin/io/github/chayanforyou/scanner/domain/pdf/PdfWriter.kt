package io.github.chayanforyou.scanner.domain.pdf

import io.github.chayanforyou.scanner.core.common.APP_NAME
import io.github.chayanforyou.scanner.domain.model.PageSize
import kotlin.math.min
import kotlin.math.roundToLong

internal data class JpegInfo(val width: Int, val height: Int, val components: Int) {
    val aspectRatio: Float get() = width.toFloat() / height
}

/** Reads size and channel count from a JPEG's start-of-frame marker. */
internal fun readJpegInfo(data: ByteArray): JpegInfo {
    fun u8(i: Int) = data[i].toInt() and 0xFF
    fun u16(i: Int) = (u8(i) shl 8) or u8(i + 1)
    require(data.size > 4 && u8(0) == 0xFF && u8(1) == 0xD8) { "Not a JPEG" }
    var i = 2
    while (i + 9 < data.size) {
        if (u8(i) != 0xFF) { i++; continue }
        val marker = u8(i + 1)
        when {
            marker == 0xFF -> i++
            marker == 0x01 || marker in 0xD0..0xD9 -> i += 2
            marker in 0xC0..0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC ->
                return JpegInfo(width = u16(i + 7), height = u16(i + 5), components = u8(i + 9))
            else -> i += 2 + u16(i + 2)
        }
    }
    throw IllegalArgumentException("JPEG has no frame header")
}

/**
 * Minimal PDF 1.4 writer: one JPEG per page, embedded as-is.
 * No bitmap is decoded, so memory stays close to the size of the finished file.
 */
class PdfWriter(private val title: String) {
    private val chunks = mutableListOf<ByteArray>()
    private var length = 0
    private val offsets = mutableMapOf<Int, Int>()
    private val pageIds = mutableListOf<Int>()
    private var nextId = FIRST_FREE_ID

    init {
        // The comment's high bytes tell transfer tools that the file is binary.
        raw("%PDF-1.4\n%".encodeToByteArray())
        raw(byteArrayOf(0xE2.toByte(), 0xE3.toByte(), 0xCF.toByte(), 0xD3.toByte(), 0x0A))
    }

    fun addJpegPage(jpeg: ByteArray, size: PageSize) {
        val info = readJpegInfo(jpeg)
        val landscape = info.width > info.height
        val (pageW, pageH) = when {
            size == PageSize.Auto -> {
                // Long edge matches A4 so scans of any resolution open at a sensible size.
                val scale = PageSize.A4.heightPt / maxOf(info.width, info.height)
                info.width * scale to info.height * scale
            }
            landscape -> size.heightPt to size.widthPt
            else -> size.widthPt to size.heightPt
        }
        val scale = min(pageW / info.width, pageH / info.height)
        val w = info.width * scale
        val h = info.height * scale
        val content = "q ${n(w)} 0 0 ${n(h)} ${n((pageW - w) / 2)} ${n((pageH - h) / 2)} cm /Im0 Do Q"

        val pageId = nextId++
        val contentId = nextId++
        val imageId = nextId++
        pageIds += pageId
        obj(
            pageId,
            "<< /Type /Page /Parent $PAGES_ID 0 R /MediaBox [0 0 ${n(pageW)} ${n(pageH)}] " +
                "/Resources << /XObject << /Im0 $imageId 0 R >> >> /Contents $contentId 0 R >>",
        )
        stream(contentId, "", content.encodeToByteArray())
        val colorSpace = when (info.components) {
            1 -> "/DeviceGray"
            4 -> "/DeviceCMYK"
            else -> "/DeviceRGB"
        }
        stream(
            imageId,
            "/Type /XObject /Subtype /Image /Width ${info.width} /Height ${info.height} " +
                "/ColorSpace $colorSpace /BitsPerComponent 8 /Filter /DCTDecode ",
            jpeg,
        )
    }

    fun finish(): ByteArray {
        check(pageIds.isNotEmpty()) { "A PDF needs at least one page" }
        obj(CATALOG_ID, "<< /Type /Catalog /Pages $PAGES_ID 0 R >>")
        obj(PAGES_ID, "<< /Type /Pages /Count ${pageIds.size} /Kids [${pageIds.joinToString(" ") { "$it 0 R" }}] >>")
        obj(INFO_ID, "<< /Title ${utf16Hex(title)} /Producer ($APP_NAME) >>")
        val xref = length
        text("xref\n0 $nextId\n0000000000 65535 f \n")
        for (id in 1 until nextId) text("${offsets.getValue(id).toString().padStart(10, '0')} 00000 n \n")
        text("trailer\n<< /Size $nextId /Root $CATALOG_ID 0 R /Info $INFO_ID 0 R >>\nstartxref\n$xref\n%%EOF\n")

        val out = ByteArray(length)
        var at = 0
        for (c in chunks) { c.copyInto(out, at); at += c.size }
        return out
    }

    private fun obj(id: Int, body: String) {
        offsets[id] = length
        text("$id 0 obj\n$body\nendobj\n")
    }

    private fun stream(id: Int, dict: String, data: ByteArray) {
        offsets[id] = length
        text("$id 0 obj\n<< $dict/Length ${data.size} >>\nstream\n")
        raw(data)
        text("\nendstream\nendobj\n")
    }

    private fun text(s: String) = raw(s.encodeToByteArray())

    private fun raw(b: ByteArray) {
        chunks += b
        length += b.size
    }

    private companion object {
        const val CATALOG_ID = 1
        const val PAGES_ID = 2
        const val INFO_ID = 3
        const val FIRST_FREE_ID = 4

        /** Two fixed decimals. PDF does not allow exponent notation, which Float.toString may produce. */
        fun n(v: Float): String {
            val hundredths = (v * 100.0).roundToLong()
            return "${hundredths / 100}.${(hundredths % 100).toString().padStart(2, '0')}"
        }

        fun utf16Hex(s: String): String =
            s.map { it.code.toString(16).padStart(4, '0') }.joinToString("", "<feff", ">")
    }
}
