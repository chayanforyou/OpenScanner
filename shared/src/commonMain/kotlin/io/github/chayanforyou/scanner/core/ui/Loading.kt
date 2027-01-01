package io.github.chayanforyou.scanner.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay

private const val DOTS = 14
private const val DOT_MILLIS = 100
private const val PETALS = 8
private const val PETAL_TURN_MILLIS = 2400
private const val LOADER_DELAY_MILLIS = 500L
private const val PAGE_DIM = 0.39f

@Composable
fun DotSpinner(modifier: Modifier = Modifier) {
    val turn by rememberLoop(DOTS * DOT_MILLIS)
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier.size(42.dp)) {
        val dot = Size(4.4.dp.toPx(), 6.2.dp.toPx())
        repeat(DOTS) { index ->
            val age = ((turn * DOTS).toInt() - index).mod(DOTS)
            rotate(index * 360f / DOTS) {
                drawRoundRect(
                    color, Offset(center.x - dot.width / 2, 0f), dot, CornerRadius(dot.width / 2),
                    alpha = (1f - (age - 4).coerceAtLeast(0) / (DOTS - 4f)).coerceIn(0.2f, 1f),
                )
            }
        }
    }
}

/** Covers a page that is still being imported with its unprocessed photo. */
@Composable
fun BoxScope.ImportingPage(source: String) {
    Box(Modifier.matchParentSize().clip(MaterialTheme.shapes.extraSmall), contentAlignment = Alignment.Center) {
        AsyncImage(source, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
        Box(Modifier.fillMaxSize().background(Palette.Black.copy(alpha = 0.5f)))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PetalSpinner()
            Text(
                "Processing images…\nPlease do NOT quit the app", Modifier.padding(top = 9.dp),
                color = Palette.White.copy(alpha = 0.87f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun PetalSpinner() {
    val turn by rememberLoop(PETAL_TURN_MILLIS)
    Canvas(Modifier.size(30.dp)) {
        val petal = Size(4.8.dp.toPx(), 9.4.dp.toPx())
        repeat(PETALS) { index ->
            rotate((turn - index.toFloat() / PETALS) * 360) {
                drawRoundRect(
                    Palette.White, Offset(center.x - petal.width / 2, 0f), petal, CornerRadius(petal.width / 2),
                    alpha = 0.9f - 0.8f * index / (PETALS - 1),
                )
            }
        }
    }
}

/** Dims a page while it is worked on. Quick work never shows it, unless it must be there [atOnce]. */
@Composable
fun BoxScope.PageLoader(loading: Boolean, atOnce: Boolean = false) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(loading) {
        if (loading && !atOnce) delay(LOADER_DELAY_MILLIS)
        shown = loading
    }
    if (!shown && !(loading && atOnce)) return
    Box(Modifier.matchParentSize().background(Palette.Black.copy(alpha = PAGE_DIM)), contentAlignment = Alignment.Center) { DotSpinner() }
}

/** A line that runs down a new page and leaves a fading grid behind. [progress] goes from 0 to 1. */
@Composable
fun BoxScope.ScanSweep(progress: () -> Float) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.matchParentSize()) {
        val trail = size.height * 0.45f
        val line = progress() * size.height * 1.3f
        val band = 8.5.dp.toPx()
        clipRect {
            drawRect(Palette.Black, alpha = PAGE_DIM)
            drawRect(Palette.Black, Offset(0f, line), size.copy(height = (size.height - line).coerceAtLeast(0f)), alpha = 0.31f)
            drawRect(color, Offset(0f, line), Size(size.width, band), alpha = 0.55f)
            drawRect(fadingUp(color, line - trail, line), Offset(0f, line - trail), Size(size.width, trail), alpha = 0.75f)
            drawGrid(line - trail, line)
        }
        if (line <= size.height) drawArrows(color, line - 6.8.dp.toPx())
    }
}

private fun fadingUp(color: Color, top: Float, bottom: Float) = Brush.verticalGradient(listOf(color.copy(alpha = 0f), color), top, bottom)

private fun DrawScope.drawGrid(top: Float, bottom: Float) {
    val pitch = 5.3.dp.toPx()
    val brush = fadingUp(Palette.White, top, bottom)
    var x = pitch
    while (x < size.width) {
        drawLine(brush, Offset(x, top), Offset(x, bottom), alpha = 0.2f)
        x += pitch
    }
    var y = pitch
    while (y < bottom) {
        if (y > top) drawLine(Palette.White, Offset(0f, y), Offset(size.width, y), alpha = 0.2f * (y - top) / (bottom - top))
        y += pitch
    }
}

private fun DrawScope.drawArrows(color: Color, y: Float) {
    val gap = 4.7.dp.toPx()
    val length = 5.5.dp.toPx()
    val half = 4.2.dp.toPx()
    for ((tip, base) in listOf(-gap to -gap - length, size.width + gap to size.width + gap + length)) {
        drawPath(Path().apply { moveTo(tip, y); lineTo(base, y - half); lineTo(base, y + half); close() }, color)
    }
}

/** Covers the screen while text is read from pages. */
@Composable
fun ReadingOverlay(percent: Int, onCancel: () -> Unit) {
    BackAction(onBack = onCancel)
    BusyCover {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            DotSpinner()
            Text("$percent%", Modifier.padding(top = Space.xl), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
            Text("Recognizing…", Modifier.padding(vertical = Space.xs), color = Palette.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodyMedium)
            Box(
                Modifier.padding(top = Space.s).size(120.dp, 40.dp).clip(CircleShape).border(1.dp, Palette.White.copy(alpha = 0.6f), CircleShape)
                    .clickable(role = Role.Button, onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) { Text("Cancel", color = Palette.White, style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** Covers the screen while pages are read, with how many are done. */
@Composable
fun ProgressOverlay(done: Int, total: Int, delayMillis: Long = 0) {
    val scheme = MaterialTheme.colorScheme
    val share = if (total > 0) done.toFloat() / total else 0f
    BusyCover(Modifier.systemBarsPadding(), visible = isShownAfter(delayMillis)) {
        Surface(Modifier.width(303.dp).height(96.4.dp), shape = MaterialTheme.shapes.small, color = scheme.surfaceContainer) {
            Box(Modifier.padding(horizontal = 22.5.dp)) {
                Text("Processing...", Modifier.padding(start = 10.dp, top = 14.dp), style = MaterialTheme.typography.titleMedium)
                Box(Modifier.padding(top = 51.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(1.dp)).background(scheme.secondaryContainer)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(share).background(scheme.primary))
                }
                Row(Modifier.fillMaxWidth().padding(top = 56.6.dp)) {
                    Text("${(share * 100).toInt()}%", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text("$done/ $total", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
