package io.github.chayanforyou.scanner.data

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.chayanforyou.scanner.core.ui.MakeMarkFills
import io.github.chayanforyou.scanner.core.ui.drawMarks
import io.github.chayanforyou.scanner.core.ui.pageTextMeasurer
import io.github.chayanforyou.scanner.domain.engine.MarkPainter
import io.github.chayanforyou.scanner.domain.model.Mark
import io.github.chayanforyou.scanner.domain.repository.ImageStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

internal expect fun ImageBitmap.toJpeg(quality: Int): ByteArray

/** Uses the drawing of the screen, so a stored page looks as it did while it was marked. */
class ComposeMarkPainter(
    private val images: ImageStore,
    private val makeFills: MakeMarkFills,
    private val fonts: FontFamily.Resolver,
    private val io: CoroutineDispatcher,
) : MarkPainter {
    override suspend fun paint(imagePath: String, marks: List<Mark>, jpegQuality: Int) = withContext(io) {
        val page = images.read(imagePath).decodeToImageBitmap()
        val target = ImageBitmap(page.width, page.height)
        val canvas = Canvas(target)
        canvas.drawImage(page, Offset.Zero, Paint())
        val texts = pageTextMeasurer(fonts)
        val fills = makeFills(imagePath, marks)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(page.width.toFloat(), page.height.toFloat())) {
            drawMarks(marks, texts, fills)
        }
        images.write(imagePath, target.toJpeg(jpegQuality))
    }
}
