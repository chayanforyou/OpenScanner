package io.github.chayanforyou.scanner.domain

import io.github.chayanforyou.scanner.domain.model.PageSize
import io.github.chayanforyou.scanner.domain.pdf.PdfWriter
import io.github.chayanforyou.scanner.domain.pdf.readJpegInfo
import io.github.chayanforyou.scanner.domain.usecase.safeFileName
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PdfWriterTest {
    /** Header-only JPEG: enough for the writer, which never decodes pixels. */
    private fun jpeg(w: Int, h: Int, components: Int): ByteArray = intArrayOf(
        0xFF, 0xD8, 0xFF, 0xE0, 0, 4, 1, 2,
        0xFF, 0xC0, 0, 17, 8, h shr 8, h and 255, w shr 8, w and 255, components,
        0, 0, 0, 0, 0, 0, 0, 0, 0, 0xFF, 0xD9,
    ).map { it.toByte() }.toByteArray()

    private fun ByteArray.latin1() = map { (it.toInt() and 0xFF).toChar() }.joinToString("")

    @Test
    fun readsFrameHeaderBehindOtherSegments() {
        val info = readJpegInfo(jpeg(1200, 1700, 1))
        assertEquals(listOf(1200, 1700, 1), listOf(info.width, info.height, info.components))
    }

    @Test
    fun rejectsOtherData() {
        assertFailsWith<IllegalArgumentException> { readJpegInfo("not a jpeg".encodeToByteArray()) }
    }

    @Test
    fun crossReferenceTablePointsAtEveryObject() {
        val parts = mutableListOf<Byte>()
        PdfWriter("Tést") { parts += it.asList() }.apply {
            addJpegPage(jpeg(1200, 1700, 3), PageSize.A4)
            addJpegPage(jpeg(1700, 1200, 1), PageSize.Letter)
        }.finish()
        val pdf = parts.toByteArray().latin1()
        val xref = pdf.substringAfterLast("startxref\n").substringBefore("\n").toInt()
        assertTrue(pdf.startsWith("xref\n0 10\n", xref))
        val entries = pdf.substring(xref).lines().drop(3).takeWhile { it.endsWith("n ") }
        assertEquals(9, entries.size)
        entries.forEachIndexed { i, line -> assertTrue(pdf.startsWith("${i + 1} 0 obj", line.take(10).toInt())) }
        assertContains(pdf, "/Count 2")
        assertContains(pdf, "/DeviceGray")
        assertContains(pdf, "/DeviceRGB")
        // The landscape scan turns the sheet instead of shrinking.
        assertContains(pdf, "/MediaBox [0 0 792.00 612.00]")
    }

    @Test
    fun fileNamesAreMadeSafe() {
        assertEquals("a_b_c", safeFileName("a/b:c"))
        assertEquals("Scan", safeFileName(" .. "))
        assertEquals("a".repeat(79), safeFileName("a".repeat(79) + " b"))
    }
}
