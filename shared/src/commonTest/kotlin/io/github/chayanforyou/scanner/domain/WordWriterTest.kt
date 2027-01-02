package io.github.chayanforyou.scanner.domain

import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.PageEdits
import io.github.chayanforyou.scanner.domain.model.PageSize
import io.github.chayanforyou.scanner.domain.model.PageText
import io.github.chayanforyou.scanner.domain.model.TextArea
import io.github.chayanforyou.scanner.domain.model.TextLine
import io.github.chayanforyou.scanner.domain.word.crc32
import io.github.chayanforyou.scanner.domain.word.wordPage
import io.github.chayanforyou.scanner.domain.word.writeWord
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class WordWriterTest {
    private fun page(width: Int = 1000, height: Int = 1414) = Page("page", "document", 0, "", "", "", width, height, PageEdits())

    private fun line(text: String, top: Float, height: Float) = TextLine(text, TextArea(0.1f, top, 0.9f, top + height), startsParagraph = true)

    private val text = PageText.of(
        listOf(line("Big page", 0.1f, 0.027f), line("Some plain body text, and it goes on for quite a while", 0.2f, 0.0122f), line("Body text again, slightly off", 0.3f, 0.0135f)),
    )

    private fun wordOf(vararg pages: Page, text: PageText = this.text) = writeWord(pages.map { wordPage(it, text, PageSize.A4) }).decodeToString()

    @Test fun knowsTheStandardChecksum() = assertEquals(0xCBF43926.toInt(), crc32("123456789".encodeToByteArray()))

    @Test fun headingsStayLargerThanTheEvenedOutBody() = assertEquals(listOf(24, 11, 11), wordPage(page(), text, PageSize.A4).paragraphs.map { it.sizePt })

    @Test
    fun aPenStrokeThroughALineDoesNotMakeItsLettersLarge() {
        val body = "This body text is as long as the line that is under it here, and it fills the whole width of the page"
        val crossed = PageText.of(listOf(line(body, 0.2f, 0.0122f), line(body, 0.3f, 0.04f)))
        assertEquals(listOf(11, 11), wordPage(page(), crossed, PageSize.A4).paragraphs.map { it.sizePt })
    }

    @Test fun textWithoutPlacesGetsTheUsualSize() = assertEquals(listOf(11, 11), wordPage(page(), PageText("a\nb"), PageSize.Auto).paragraphs.map { it.sizePt })

    @Test
    fun escapesMarkupAndKeepsBangla() {
        val word = wordOf(page(), text = PageText("a < b & c > d\u0001\nবার্ষিক প্রতিবেদন"))
        assertContains(word, "a &lt; b &amp; c &gt; d</w:t>")
        assertContains(word, "বার্ষিক প্রতিবেদন")
    }

    @Test
    fun everyPageHasItsOwnLayout() {
        val word = wordOf(page(), page(width = 1414, height = 1000), page())
        assertEquals(3, word.split("<w:sectPr>").size - 1)
        assertEquals(1, word.split("""w:orient="landscape"""").size - 1)
    }
}
