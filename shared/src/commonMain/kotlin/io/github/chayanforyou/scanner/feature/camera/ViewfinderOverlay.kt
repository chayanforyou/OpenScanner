package io.github.chayanforyou.scanner.feature.camera

import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.on
import io.github.chayanforyou.scanner.core.ui.polygon
import io.github.chayanforyou.scanner.domain.model.NormPoint
import io.github.chayanforyou.scanner.domain.model.Quad
import kotlinx.coroutines.delay

private const val OUTLINE_MOVE_MS = 200

@Composable
internal fun ViewfinderOverlay(tracker: PageTracker, grid: Boolean, outlined: Boolean, modifier: Modifier) {
    // Without a page the whole picture is what gets scanned, so the outline goes around all of it.
    val corners = slidingCorners(tracker.outline ?: Quad.Full)
    Canvas(modifier) {
        val image = fitted(tracker.frameAspect)
        if (grid) drawThirds(image)
        if (!outlined) return@Canvas
        val outline = polygon(corners.map { it.on(image.deflate(2.dp.toPx())) })
        drawPath(outline, Palette.ToolTeal.copy(alpha = 0.1f))
        drawPath(outline, Palette.ToolTeal, style = Stroke(2.dp.toPx(), join = StrokeJoin.Miter))
    }
}

/** Detection reports a few times a second; moving the corners in between keeps the outline calm. */
@Composable
private fun slidingCorners(quad: Quad): List<NormPoint> = quad.corners.map { corner ->
    val at by animateOffsetAsState(Offset(corner.x, corner.y), tween(OUTLINE_MOVE_MS))
    NormPoint(at.x, at.y)
}

private fun DrawScope.fitted(aspect: Float): Rect {
    val fit = if (size.width / size.height > aspect) Size(size.height * aspect, size.height) else Size(size.width, size.width / aspect)
    return Rect(Offset((size.width - fit.width) / 2, (size.height - fit.height) / 2), fit)
}

private fun DrawScope.drawThirds(area: Rect) {
    val color = Palette.White.copy(alpha = 0.5f)
    for (part in 1..2) {
        val x = area.left + area.width * part / 3
        val y = area.top + area.height * part / 3
        drawLine(color, Offset(x, area.top), Offset(x, area.bottom), 1.dp.toPx())
        drawLine(color, Offset(area.left, y), Offset(area.right, y), 1.dp.toPx())
    }
}

private const val ALIGN_GUIDE_MILLIS = 1000L
private const val ALIGN_WINDOW_LEFT = 0.164f
private const val ALIGN_WINDOW_TOP = 0.139f

/** Shows where to hold the paper, until the picture has been [live] for a moment. */
@Composable
internal fun AlignGuide(live: Boolean, modifier: Modifier, onOver: () -> Unit) {
    LaunchedEffect(live) {
        if (!live) return@LaunchedEffect
        delay(ALIGN_GUIDE_MILLIS)
        onOver()
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.TopCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val window = Rect(size.width * ALIGN_WINDOW_LEFT, size.height * ALIGN_WINDOW_TOP, size.width * (1 - ALIGN_WINDOW_LEFT), size.height * (1 - ALIGN_WINDOW_TOP))
            clipRect(window.left, window.top, window.right, window.bottom, ClipOp.Difference) { drawRect(Palette.Black.copy(alpha = 0.5f)) }
            drawCornerBrackets(window)
        }
        Box(
            Modifier.padding(top = maxHeight * 0.081f - 18.dp).height(36.dp).background(Palette.Black.copy(alpha = 0.5f), CircleShape).padding(horizontal = Space.l),
            contentAlignment = Alignment.Center,
        ) { Text("Align the file or image to scan", color = Palette.White, style = MaterialTheme.typography.bodyMedium) }
    }
}

private fun DrawScope.drawCornerBrackets(window: Rect) {
    val thickness = 3.dp.toPx()
    val arm = 24.dp.toPx()
    val inner = window.deflate(thickness / 2)
    for ((corner, across, down) in listOf(
        Triple(inner.topLeft, 1, 1), Triple(inner.topRight, -1, 1), Triple(inner.bottomRight, -1, -1), Triple(inner.bottomLeft, 1, -1),
    )) {
        drawLine(Palette.White, corner, corner + Offset(arm * across, 0f), thickness, StrokeCap.Square)
        drawLine(Palette.White, corner, corner + Offset(0f, arm * down), thickness, StrokeCap.Square)
    }
}
