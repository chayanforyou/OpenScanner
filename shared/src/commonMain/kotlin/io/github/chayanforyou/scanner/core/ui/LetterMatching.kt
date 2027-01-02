package io.github.chayanforyou.scanner.core.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import io.github.chayanforyou.scanner.domain.model.MarkFrame
import io.github.chayanforyou.scanner.domain.model.MarkPoint
import io.github.chayanforyou.scanner.domain.model.PrintedLine
import io.github.chayanforyou.scanner.domain.model.TextLine
import io.github.chayanforyou.scanner.domain.repository.ImageStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap
import kotlin.math.abs
import kotlin.math.roundToInt

private const val COMPARED_ROWS = 16
private const val COLOURS_BEHIND = 8
private const val PAGE_MARGIN = 0.05f

/** Finds letters for lines read from a page that look like the printed ones. */
class MatchLetters(private val images: ImageStore, private val fonts: FontFamily.Resolver) {
    suspend operator fun invoke(pagePath: String, lines: List<TextLine>): List<PrintedLine> = withContext(Dispatchers.Default) {
        val page = images.read(pagePath).decodeToImageBitmap()
        val texts = pageTextMeasurer(fonts)
        val printed = lines.mapNotNull { page.printed(it, texts) }
        printed.paragraphs().flatMap { paragraph ->
            val style = paragraph.bestStyle()
            val pageEdge = 1f - paragraph[0].line.area.left.coerceAtMost(PAGE_MARGIN)
            val paragraphEdge = paragraph.maxOf { it.line.area.right }
            paragraph.map { it.inStyle(style, if (it == paragraph.last()) pageEdge else paragraphEdge, page) }
        }
    }

    private class Printed(val line: TextLine, val ink: Ink, val samples: Map<Style, Sample>)

    private fun ImageBitmap.printed(line: TextLine, texts: TextMeasurer): Printed? {
        val ink = inkOf(line) ?: return null
        val samples = Style.entries.associateWith { texts.sample(line.text, it) ?: return null }
        return Printed(line, ink, samples)
    }

    /** The lines of a paragraph share one style, which is surer than a choice for each. */
    private fun List<Printed>.bestStyle(): Style = Style.entries.minBy { style ->
        sumOf { (it.ink.shape.width * it.ink.shape.differenceTo(it.samples.getValue(style).shape, it.line.text.trim().count(Char::isWhitespace))).toDouble() }
    }

    private fun List<Printed>.paragraphs(): List<List<Printed>> = fold(emptyList()) { paragraphs, printed ->
        if (printed.line.startsParagraph || paragraphs.isEmpty()) paragraphs + listOf(listOf(printed))
        else paragraphs.dropLast(1) + listOf(paragraphs.last() + printed)
    }

    private fun Printed.inStyle(style: Style, rightEdge: Float, page: ImageBitmap): PrintedLine {
        val sample = samples.getValue(style)
        val width = page.width.toFloat()
        val across = ink.shape.width.toFloat() / sample.shape.width
        // A pen stroke through the line makes its ink higher than its letters.
        val scale = (ink.shape.height.toFloat() / sample.shape.height).coerceIn(across * 0.85f, across * 1.25f)
        val frame = line.area.run {
            MarkFrame(MarkPoint((left + right) / 2, (top + bottom) / 2 * page.height / width), right - left, (bottom - top) * page.height / width)
        }
        return PrintedLine(
            line.text, frame, LAYOUT_SIZE * scale / width, (ink.top + sample.aboveBaseline * scale) / width,
            (rightEdge - line.area.left).coerceAtLeast(frame.width) * 1.01f, ink.color, ink.behind, across / scale, style.serif, style.bold, line.startsParagraph,
        )
    }

    private enum class Style(val serif: Boolean, val bold: Boolean) {
        Sans(false, false), SansBold(false, true), Serif(true, false), SerifBold(true, true)
    }

    /** [top] is the distance from the top of the line to its ink. */
    private class Ink(val shape: InkShape, val top: Int, val color: Int, val behind: List<Int>)

    /** [aboveBaseline] is how far the ink reaches over the baseline. */
    private class Sample(val shape: InkShape, val aboveBaseline: Float)

    private fun TextMeasurer.sample(text: String, style: Style): Sample? {
        val layout = layOut(text, lettersOf(style.serif, style.bold))
        if (layout.size.width == 0) return null
        val image = ImageBitmap(layout.size.width, layout.size.height)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(image.width.toFloat(), image.height.toFloat())) {
            drawRect(Color.White)
            drawText(layout, Color.Black)
        }
        val pixels = image.pixels(0, 0, image.width, image.height)
        val found = InkShape.find(image.width, image.height) { Color(pixels[it]).luminance() < 0.3f } ?: return null
        return Sample(found.shape, layout.firstBaseline - found.top)
    }

    private fun ImageBitmap.inkOf(line: TextLine): Ink? {
        val left = (line.area.left * width).roundToInt().coerceIn(0, width - 1)
        val top = (line.area.top * height).roundToInt().coerceIn(0, height - 1)
        val columns = (line.area.right * width).roundToInt().coerceIn(left + 1, width) - left
        val rows = (line.area.bottom * height).roundToInt().coerceIn(top + 1, height) - top
        val pixels = pixels(left, top, columns, rows)
        val light = FloatArray(pixels.size) { brightness(pixels[it]) }
        val sorted = light.sortedArray()
        val middle = (sorted[sorted.size / 50] + sorted[sorted.size - 1 - sorted.size / 50]) / 2
        val darkInk = light.count { it < middle } * 2 <= light.size
        fun isInk(index: Int) = if (darkInk) light[index] < middle else light[index] > middle
        val found = InkShape.find(columns, rows, ::isInk) ?: return null
        // Pixels at the rim of a letter are mixed with paper, so only the strongest tell its colour.
        val strongest = pixels.indices.filter(::isInk).sortedBy { if (darkInk) light[it] else -light[it] }
        val color = pixels.averageColor(strongest.take((strongest.size / 3).coerceAtLeast(1)))
        val behind = if (darkInk) emptyList() else List(COLOURS_BEHIND) { part ->
            val around = pixels.indices.filter { !isInk(it) && it % columns * COLOURS_BEHIND / columns == part }.sortedBy { light[it] }
            around.take((around.size / 2)).takeIf { it.isNotEmpty() }?.let(pixels::averageColor)
        }.filterNotNull()
        return Ink(found.shape, found.top, color, behind)
    }
}

private fun IntArray.averageColor(indices: List<Int>): Int {
    val colors = indices.map { Color(this[it]) }
    return Color(colors.map { it.red }.average().toFloat(), colors.map { it.green }.average().toFloat(), colors.map { it.blue }.average().toFloat()).toArgb()
}

private fun brightness(argb: Int) = ((argb shr 16 and 0xFF) * 0.299f + (argb shr 8 and 0xFF) * 0.587f + (argb and 0xFF) * 0.114f) / 255

private fun ImageBitmap.pixels(left: Int, top: Int, columns: Int, rows: Int) = IntArray(columns * rows).also { readPixels(it, left, top, columns, rows) }

/** The inked part of a line. */
private class InkShape(private val columns: Int, private val isInk: BooleanArray, private val area: IntRect) {
    val width get() = area.width
    val height get() = area.height

    /** Compares word by word, as letters of another font drift apart along a line. */
    fun differenceTo(other: InkShape, gaps: Int): Float {
        val own = words(gaps)
        val others = other.words(gaps)
        if (own.size != others.size) return 1f
        val sizes = own.map { (it.width * COMPARED_ROWS / height).coerceAtLeast(2) }
        val differences = own.indices.map { index ->
            val cells = sizes[index] * COMPARED_ROWS
            val (mine, theirs) = shrunk(own[index], sizes[index]) to other.shrunk(others[index], sizes[index])
            (0 until cells).sumOf { abs(mine[it] - theirs[it]).toDouble() }
        }
        return (differences.sum() / (sizes.sum() * COMPARED_ROWS)).toFloat()
    }

    /** Parts the line at its widest [gaps]. */
    private fun words(gaps: Int): List<IntRect> {
        val empty = (area.left until area.right).filter { column -> (area.top until area.bottom).none { isInk[it * columns + column] } }
        val runs = empty.fold(emptyList<IntRange>()) { runs, column ->
            if (runs.lastOrNull()?.last == column - 1) runs.dropLast(1) + listOf(runs.last().first..column) else runs + listOf(column..column)
        }
        val parted = runs.sortedByDescending { it.last - it.first }.take(gaps).sortedBy { it.first }
        val starts = listOf(area.left) + parted.map { it.last + 1 }
        val ends = parted.map { it.first } + area.right
        return starts.zip(ends) { start, end -> area.copy(left = start, right = end) }
    }

    /** How full of ink each cell is when [part] is laid out in [across] times [COMPARED_ROWS] cells. */
    private fun shrunk(part: IntRect, across: Int): FloatArray = FloatArray(across * COMPARED_ROWS) { cell ->
        val row = cell / across
        val column = cell % across
        val top = part.top + row * part.height / COMPARED_ROWS
        val bottom = (part.top + (row + 1) * part.height / COMPARED_ROWS).coerceAtLeast(top + 1)
        val left = part.left + column * part.width / across
        val right = (part.left + (column + 1) * part.width / across).coerceAtLeast(left + 1)
        var ink = 0
        for (y in top until bottom) for (x in left until right) if (isInk[y * columns + x]) ink++
        ink.toFloat() / ((bottom - top) * (right - left))
    }

    class Found(val shape: InkShape, val top: Int)

    companion object {
        fun find(columns: Int, rows: Int, isInk: (index: Int) -> Boolean): Found? {
            val ink = BooleanArray(columns * rows, isInk)
            val used = ink.indices.filter { ink[it] }
            if (used.isEmpty()) return null
            val area = IntRect(used.minOf { it % columns }, used.first() / columns, used.maxOf { it % columns } + 1, used.last() / columns + 1)
            return Found(InkShape(columns, ink, area), area.top)
        }
    }
}
