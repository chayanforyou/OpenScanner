package io.github.chayanforyou.scanner.core.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import io.github.chayanforyou.scanner.domain.model.BrushMark
import io.github.chayanforyou.scanner.domain.model.EraseMark
import io.github.chayanforyou.scanner.domain.model.InkLine
import io.github.chayanforyou.scanner.domain.model.Mark
import io.github.chayanforyou.scanner.domain.model.MarkFrame
import io.github.chayanforyou.scanner.domain.model.MarkPoint
import io.github.chayanforyou.scanner.domain.model.MosaicMark
import io.github.chayanforyou.scanner.domain.model.PrintedLine
import io.github.chayanforyou.scanner.domain.model.RewordedMark
import io.github.chayanforyou.scanner.domain.model.Signature
import io.github.chayanforyou.scanner.domain.model.SignatureMark
import io.github.chayanforyou.scanner.domain.model.TextMark
import io.github.chayanforyou.scanner.engine.phoneLanguageTags
import kotlin.math.roundToInt

private const val MOSAIC_COLUMNS = 80
internal const val LAYOUT_SIZE = 64f
/** Letters may reach a little over the frame they were read in. */
private const val COVERED_EDGE = 0.12f

/** Draws on a page that fills this scope. */
fun DrawScope.drawMarks(marks: List<Mark>, texts: TextMeasurer, fills: MarkFills) = marks.forEach { mark ->
    when (mark) {
        is BrushMark -> inLayer { drawInk(mark.lines, size.width) }
        is MosaicMark -> drawFilled(mark.lines, fills.mosaic, FilterQuality.None)
        is EraseMark -> drawFilled(mark.lines, fills.paper, FilterQuality.Low)
        is RewordedMark -> fills.paper?.let { drawReworded(mark, texts, it) }
        is SignatureMark -> inFrame(mark.frame) { drawSignature(mark.signature, it.width, mark.color?.let(::Color), mark.boldness) }
        is TextMark -> inFrame(mark.frame) {
            val layout = texts.layOut(mark.text)
            withTransform({ scale(it.width / layout.size.width, it.height / layout.size.height, Offset.Zero) }) {
                val color = Color(mark.color)
                drawText(layout, color.copy(alpha = 1f), alpha = color.alpha)
            }
        }
    }
}

private fun DrawScope.drawReworded(mark: RewordedMark, texts: TextMeasurer, paper: ImageBitmap) {
    val line = mark.line
    val unit = size.width
    val center = Offset(line.frame.center.x, line.frame.center.y) * unit
    val edge = line.frame.height * COVERED_EDGE
    val cover = Size(line.frame.width + edge * 2, line.frame.height + edge * 2) * unit
    val outline = Path().apply {
        addRect(Rect(center - Offset(cover.width, cover.height) / 2f, cover))
        transform(Matrix().apply {
            translate(center.x, center.y)
            rotateZ(line.frame.degrees)
            translate(-center.x, -center.y)
        })
    }
    when (line.behind.size) {
        0 -> clipPath(outline) { drawImage(paper, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low) }
        1 -> drawPath(outline, Color(line.behind.single()))
        else -> inFrame(line.frame) { frame ->
            val brush = Brush.horizontalGradient(line.behind.map(::Color), endX = frame.width)
            drawRect(brush, Offset(-edge, -edge) * unit, cover)
        }
    }
    if (mark.text.isEmpty()) return
    inFrame(line.frame) {
        val layout = texts.layOut(mark.text, line.letters)
        val scale = line.letterSize * unit / LAYOUT_SIZE
        val stretch = line.stretch.coerceAtMost(line.room * unit / (layout.size.width * scale))
        withTransform({
            translate(0f, line.baseline * unit - layout.firstBaseline * scale)
            scale(scale * stretch, scale, Offset.Zero)
        }) { drawText(layout, Color(line.color)) }
    }
}

val PrintedLine.letters: TextStyle
    get() = lettersOf(serif, bold)

fun lettersOf(serif: Boolean, bold: Boolean) = TextStyle(
    fontFamily = if (serif) FontFamily.Serif else FontFamily.SansSerif, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
)

/** Whether [text] is no wider than the [line] may be. */
fun TextMeasurer.fits(line: PrintedLine, text: String): Boolean = layOut(text, line.letters).size.width * line.stretch * line.letterSize / LAYOUT_SIZE <= line.room

private fun DrawScope.drawFilled(lines: List<InkLine>, fill: ImageBitmap?, quality: FilterQuality) {
    if (fill == null) return
    inLayer {
        drawInk(lines, size.width)
        drawImage(fill, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = quality, blendMode = BlendMode.SrcIn)
    }
}

fun DrawScope.drawSignature(signature: Signature, width: Float, color: Color? = null, boldness: Float = 1f) =
    drawInk(signature.lines, width, color, boldness)

/** The page in few large blocks, to be stretched over it again. */
fun mosaicOf(page: ImageBitmap): ImageBitmap {
    var small = page
    // Halving mixes all pixels into the blocks; one large step would leave most of them out.
    while (small.width >= MOSAIC_COLUMNS * 2) small = small.scaledTo(small.width / 2, (small.height / 2).coerceAtLeast(1))
    return small.scaledTo(MOSAIC_COLUMNS, (MOSAIC_COLUMNS * page.height / page.width).coerceAtLeast(1))
}

private fun ImageBitmap.scaledTo(width: Int, height: Int): ImageBitmap = ImageBitmap(width, height).also { target ->
    Canvas(target).drawImageRect(
        this, dstSize = IntSize(width, height), paint = Paint().apply { filterQuality = FilterQuality.Low },
    )
}

/** Height over width of a text, for the frame it is put in. */
fun TextMeasurer.heightToWidth(text: String): Float = layOut(text).size.run { height.toFloat() / width }

// One fixed size, scaled to the frame, so that lines break and letters fit the same way at every page size.
internal fun TextMeasurer.layOut(text: String, style: TextStyle = TextStyle.Default): TextLayoutResult =
    measure(text, style.copy(fontSize = LAYOUT_SIZE.sp), density = Density(1f))

private fun DrawScope.inLayer(draw: DrawScope.() -> Unit) {
    drawContext.canvas.saveLayer(Rect(Offset.Zero, size), Paint())
    draw()
    drawContext.canvas.restore()
}

private fun DrawScope.inFrame(frame: MarkFrame, draw: DrawScope.(frameSize: Size) -> Unit) {
    val center = Offset(frame.center.x, frame.center.y) * size.width
    val frameSize = Size(frame.width, frame.height) * size.width
    withTransform({
        rotate(frame.degrees, center)
        translate(center.x - frameSize.width / 2, center.y - frameSize.height / 2)
    }) { draw(frameSize) }
}

private fun DrawScope.drawInk(lines: List<InkLine>, unit: Float, color: Color? = null, boldness: Float = 1f) = lines.forEach { line ->
    val ink = color ?: Color(line.color)
    val blend = if (line.erases) BlendMode.Clear else BlendMode.SrcOver
    val width = line.width * unit * boldness
    if (line.points.size == 1) drawCircle(ink, width / 2, line.points[0].at(unit), blendMode = blend)
    else drawPath(smoothPath(line.points, unit), ink, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = blend)
}

private fun MarkPoint.at(unit: Float) = Offset(x * unit, y * unit)

/** Curves through the middles of the drawn steps, so that quick strokes have no corners. */
private fun smoothPath(points: List<MarkPoint>, unit: Float) = Path().apply {
    val first = points.first().at(unit)
    moveTo(first.x, first.y)
    points.zipWithNext { from, to ->
        val control = from.at(unit)
        val middle = (control + to.at(unit)) / 2f
        quadraticTo(control.x, control.y, middle.x, middle.y)
    }
    val last = points.last().at(unit)
    lineTo(last.x, last.y)
}

/** Measures in pixels of the page, away from any screen. */
internal fun pageTextMeasurer(fonts: FontFamily.Resolver) =
    TextMeasurer(fonts, LocaleList(phoneLanguageTags().joinToString(",")), Density(1f), LayoutDirection.Ltr)
