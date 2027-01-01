package io.github.chayanforyou.scanner.feature.guide

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.dp
import io.github.chayanforyou.scanner.core.ui.AppIconButton
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.FullMotion
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.cameraHint
import io.github.chayanforyou.scanner.domain.model.Guide
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val OPEN_MILLIS = 800
private const val HINT_AFTER_MILLIS = 500L
private const val HINT_FADE_MILLIS = 300
private const val COVER_ALPHA = 0.95f
private const val START_SCALE = 3f
private val OpenEasing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
private val HintGap = 13.dp
private val MinRadius = 112.dp
private val RadiusMargin = 26.dp

/** Points out the camera button of an empty home page. [button] is where the real one is, and [drawButton] draws it again on top. */
@Composable
internal fun CameraGuide(ready: Boolean, button: Rect, drawButton: @Composable (onClick: () -> Unit) -> Unit, onScan: () -> Unit) {
    val opening = remember { Animatable(0f) }
    var hint by remember { mutableStateOf(button) }
    OnceGuide(Guide.Camera, ready, delayMillis = 400, cover = { drawOpening(opening.value, hint, button) }) { close ->
        val hintAlpha = remember { Animatable(0f) }
        LaunchedEffect(Unit) { withContext(FullMotion) { opening.animateTo(1f, tween(OPEN_MILLIS, easing = OpenEasing)) } }
        LaunchedEffect(Unit) {
            delay(HINT_AFTER_MILLIS)
            withContext(FullMotion) { hintAlpha.animateTo(1f, tween(HINT_FADE_MILLIS, easing = OpenEasing)) }
        }
        Text(
            "HD scan\nStart here",
            Modifier
                .layout { measurable, constraints ->
                    val text = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        text.place(constraints.maxWidth - text.width - Space.l.roundToPx(), (button.top - HintGap.toPx()).roundToInt() - text.height)
                    }
                }
                .onPlaced { hint = it.boundsInParent() }
                .graphicsLayer { alpha = hintAlpha.value },
            style = MaterialTheme.typography.cameraHint,
        )
        Box(
            Modifier.layout { measurable, constraints ->
                val copy = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                layout(constraints.maxWidth, constraints.maxHeight) { copy.place(button.left.roundToInt(), button.top.roundToInt()) }
            },
        ) {
            drawButton {
                close()
                onScan()
            }
        }
        if (opening.value == 1f) CompositionLocalProvider(LocalContentColor provides Palette.White) {
            AppIconButton(AppIcons.Close, "Close", close, Modifier.statusBarsPadding().padding(start = Space.l, top = Space.xs).size(40.dp).padding(12.dp))
        }
    }
}

/** A white circle around the hint and the button closes in from outside the screen while the cover grows dense. */
private fun DrawScope.drawOpening(progress: Float, hint: Rect, button: Rect) {
    val lit = Rect(minOf(hint.left, button.left), minOf(hint.top, button.top), maxOf(hint.right, button.right), maxOf(hint.bottom, button.bottom))
    val radius = maxOf(MinRadius.toPx(), RadiusMargin.toPx() + Offset(lit.width, lit.height).getDistance() / 2)
    val scale = START_SCALE - (START_SCALE - 1f) * progress
    drawRect(Palette.GuideTeal, alpha = COVER_ALPHA * progress)
    withTransform({ scale(scale, scale, Offset(size.width, size.height)) }) {
        drawCircle(Palette.White, radius, lit.center, alpha = progress)
    }
}
