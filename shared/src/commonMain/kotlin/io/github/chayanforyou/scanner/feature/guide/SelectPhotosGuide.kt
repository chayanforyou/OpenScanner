package io.github.chayanforyou.scanner.feature.guide

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.chayanforyou.scanner.core.ui.AppButton
import io.github.chayanforyou.scanner.core.ui.ButtonSize
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.domain.model.Guide
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val GUIDED_PHOTOS = 3

private const val LOOP_MILLIS = 2600
private const val SWEEP_FROM = 0.1f
private const val SWEEP_UNTIL = 0.6f
private const val HAND_LEAVES = 0.9f
private const val NUMBER_GROWTH = 0.06f

/** Shows that a finger drawn across [photos] selects them one after another. */
@Composable
internal fun SelectPhotosGuide(ready: Boolean, photos: List<Rect>) = OnceGuide(Guide.SelectPhotos, ready && photos.size == GUIDED_PHOTOS, delayMillis = 300) { close ->
    val moment by rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(LOOP_MILLIS, easing = LinearEasing)))
    val texts = rememberTextMeasurer()
    val numberStyle = MaterialTheme.typography.bodyMedium.copy(color = Palette.White)
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = "Draw a finger across photos to select them" }) {
        val swept = ((moment - SWEEP_FROM) / (SWEEP_UNTIL - SWEEP_FROM)).coerceIn(0f, 1f)
        photos.forEachIndexed { index, photo ->
            val reachedAt = SWEEP_FROM + (SWEEP_UNTIL - SWEEP_FROM) * index / photos.lastIndex
            val grown = ((moment - reachedAt) / NUMBER_GROWTH).coerceIn(0f, 1f)
            if (grown > 0f) drawNumber(texts, "${index + 1}", numberStyle, photo.topLeft + Offset(11.dp.toPx(), 11.dp.toPx()), grown)
        }
        if (moment < HAND_LEAVES) drawHand(lerp(photos.first().center, photos.last().center, swept))
    }
    AppButton("Got It", close, Modifier.align(Alignment.Center), size = ButtonSize.Guide)
}

private fun DrawScope.drawNumber(texts: TextMeasurer, number: String, style: TextStyle, center: Offset, grown: Float) = scale(grown, center) {
    drawCircle(Palette.ToolTeal, 10.5.dp.toPx(), center)
    val text = texts.measure(number, style)
    drawText(text, topLeft = center - Offset(text.size.width / 2f, text.size.height / 2f))
}

/** A pointing hand whose fingertip touches [tip], with rays around the touch. */
private fun DrawScope.drawHand(tip: Offset) {
    for (ray in 0 until 6) {
        val angle = (150 + ray * 36) * PI.toFloat() / 180
        val direction = Offset(cos(angle), sin(angle))
        drawLine(Palette.ToolTeal, tip + direction * 9.dp.toPx(), tip + direction * 14.dp.toPx(), 2.dp.toPx(), StrokeCap.Round)
    }
    withTransform({
        translate(tip.x, tip.y)
        rotate(-28f, Offset.Zero)
    }) {
        fun part(left: Float, top: Float, width: Float, height: Float, corner: Float) = drawRoundRect(
            Palette.White, Offset(left.dp.toPx(), top.dp.toPx()), Size(width.dp.toPx(), height.dp.toPx()), CornerRadius(corner.dp.toPx()),
        )
        part(-4f, -3f, 8f, 30f, 4f)
        part(3.5f, 13f, 7.5f, 16f, 3.7f)
        part(10.5f, 14.5f, 7.5f, 16f, 3.7f)
        part(17.5f, 16.5f, 7f, 14f, 3.5f)
        part(-4f, 20f, 28.5f, 21f, 9f)
        rotate(-42f, Offset((-2).dp.toPx(), 32.dp.toPx())) { part(-5.5f, 15f, 7.5f, 21f, 3.7f) }
    }
}
