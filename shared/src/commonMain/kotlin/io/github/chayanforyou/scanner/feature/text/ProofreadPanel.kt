package io.github.chayanforyou.scanner.feature.text

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.chayanforyou.scanner.core.ui.AppTopBar
import io.github.chayanforyou.scanner.core.ui.BackAction
import io.github.chayanforyou.scanner.core.ui.Hint
import io.github.chayanforyou.scanner.core.ui.PageStepper
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.topCorners
import io.github.chayanforyou.scanner.domain.model.NormPoint
import io.github.chayanforyou.scanner.domain.model.Page
import io.github.chayanforyou.scanner.domain.model.PageText
import io.github.chayanforyou.scanner.domain.model.TextSpot
import kotlin.math.roundToInt

private const val MARK_STRENGTH = 0.3f
private const val CHOSEN_STRENGTH = 0.55f
private val TOUCH_REACH = 12.dp

/** Shows the page with its lines marked above the text. Touching either finds the same place in the other. */
@Composable
internal fun ProofreadPanel(state: TextState, field: TextFieldState, onShowPage: (Int) -> Unit, onClose: () -> Unit) {
    val page = state.page ?: return
    val text = state.text ?: PageText("")
    val focus = remember { FocusRequester() }
    BackAction(onBack = onClose)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.imePadding()) {
            AppTopBar("Proofread", onClose)
            Hint("Tap text to locate extraction results.", Modifier.fillMaxWidth().height(40.dp).padding(horizontal = Space.l))
            Box(Modifier.weight(1f)) {
                MarkedPage(page, text.spots, text.spotAt(field.selection.start)) { spot ->
                    focus.requestFocus()
                    field.edit { selection = TextRange(spot.start, spot.end) }
                }
                if (state.pages.size > 1) {
                    PageStepper(state.index, state.pages.size, onShowPage, Modifier.align(Alignment.BottomCenter).padding(bottom = Space.s))
                }
            }
            Box(
                Modifier.weight(1f).background(MaterialTheme.colorScheme.background, topCorners())
                    .navigationBarsPadding().padding(Space.l),
            ) { ReadText(field, focus) }
        }
    }
}

@Composable
private fun MarkedPage(page: Page, spots: List<TextSpot>, chosen: TextSpot?, onChoose: (TextSpot) -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val scroll = rememberScrollState()
    val choose by rememberUpdatedState(onChoose)
    val color = MaterialTheme.colorScheme.primary
    val pageHeight: Dp = maxWidth / page.aspectRatio
    val density = LocalDensity.current
    LaunchedEffect(chosen) {
        if (chosen != null) scroll.animateScrollTo(with(density) { (pageHeight * chosen.area.top - maxHeight / 3).toPx() }.roundToInt())
    }
    Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
        Box(Modifier.fillMaxWidth().aspectRatio(page.aspectRatio)) {
            AsyncImage(page.processedPath, "Page", Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            Canvas(
                Modifier.fillMaxSize().pointerInput(spots) {
                    detectTapGestures { tap ->
                        val point = NormPoint(tap.x / size.width, tap.y / size.height)
                        val reach = TOUCH_REACH.toPx()
                        spots.filter { point in it.area.grown(reach / size.width, reach / size.height) }
                            .minByOrNull { it.area.distanceTo(point.y) }?.let { choose(it) }
                    }
                },
            ) {
                spots.forEach { spot ->
                    val start = Offset(spot.area.left * size.width, spot.area.top * size.height)
                    val end = Offset(spot.area.right * size.width, spot.area.bottom * size.height)
                    val box = Size(end.x - start.x, end.y - start.y)
                    drawRect(color, start, box, alpha = if (spot == chosen) CHOSEN_STRENGTH else MARK_STRENGTH)
                    drawRect(color, start, box, style = Stroke(1.dp.toPx()))
                }
            }
        }
    }
}
