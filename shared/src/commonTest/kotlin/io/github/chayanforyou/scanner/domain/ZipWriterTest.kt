package io.github.chayanforyou.scanner.domain

import io.github.chayanforyou.scanner.domain.word.ZipWriter
import io.github.chayanforyou.scanner.domain.word.crc32
import okio.Buffer
import kotlin.test.Test
import kotlin.test.assertEquals

class ZipWriterTest {
    private val contents = mapOf("a.txt" to "first", "folder/b.txt" to "the second file", "empty" to "")
    private val zip = ZipWriter().apply { contents.forEach { (name, text) -> add(name, text.encodeToByteArray()) } }.finish()

    private fun from(offset: Int) = Buffer().write(zip, offset, zip.size - offset)

    @Test
    fun everyFileIsFoundThroughTheDirectory() {
        val end = from(zip.size - END_SIZE)
        assertEquals(0x06054b50, end.readIntLe())
        end.skip(4)
        assertEquals(contents.size, end.readShortLe().toInt())
        assertEquals(contents.size, end.readShortLe().toInt())
        val directorySize = end.readIntLe()
        val directoryStart = end.readIntLe()
        assertEquals(zip.size - END_SIZE, directoryStart + directorySize)

        val directory = from(directoryStart)
        contents.forEach { (name, text) ->
            assertEquals(0x02014b50, directory.readIntLe())
            directory.skip(12)
            assertEquals(crc32(text.encodeToByteArray()), directory.readIntLe())
            assertEquals(text.length, directory.readIntLe())
            assertEquals(text.length, directory.readIntLe())
            assertEquals(name.length, directory.readShortLe().toInt())
            directory.skip(12)
            val fileStart = directory.readIntLe()
            assertEquals(name, directory.readUtf8(name.length.toLong()))

            val file = from(fileStart)
            assertEquals(0x04034b50, file.readIntLe())
            file.skip(26)
            assertEquals(name + text, file.readUtf8((name + text).length.toLong()))
        }
    }

    private companion object {
        const val END_SIZE = 22
    }
}
