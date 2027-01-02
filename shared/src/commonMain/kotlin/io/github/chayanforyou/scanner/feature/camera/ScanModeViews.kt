package io.github.chayanforyou.scanner.feature.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.chayanforyou.scanner.core.ui.AppButton
import io.github.chayanforyou.scanner.core.ui.ButtonSize
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.guideLetter
import io.github.chayanforyou.scanner.domain.model.BookSpread
import io.github.chayanforyou.scanner.domain.model.CardKind

/** Shown over the live picture before the first photo of a card, to choose which card it is. */
@Composable
internal fun CardChoice(selected: CardKind, onSelect: (CardKind) -> Unit, onStart: () -> Unit, modifier: Modifier) {
    Column(modifier.background(Palette.Black.copy(alpha = 0.8f)), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).padding(vertical = Space.s), contentAlignment = Alignment.Center) { CopyExample(selected) }
        Text(
            "Create and share ID copies for various situations, including banking, administration, and more.",
            Modifier.fillMaxWidth().padding(horizontal = Space.l), style = MaterialTheme.typography.bodySmall,
        )
        Row(
            Modifier.fillMaxWidth().padding(top = Space.l).horizontalScroll(rememberScrollState()).padding(horizontal = Space.l),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CardKind.entries.forEach { card ->
                val on = card == selected
                Box(
                    Modifier.width(64.dp).height(42.dp).clip(MaterialTheme.shapes.small)
                        .background(if (on) Palette.Chalk else Palette.White.copy(alpha = 0.06f))
                        .selectable(on, role = Role.RadioButton) { onSelect(card) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(card.label, color = if (on) Palette.Ink else Palette.White, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                }
            }
        }
        AppButton("Make it now", onStart, Modifier.fillMaxWidth().padding(horizontal = 49.dp, vertical = Space.xl), size = ButtonSize.Pill)
    }
}

private val ExampleHeight = 260.dp
private const val EXAMPLE_RATIO = 501f / 715f

/** A card under the camera, and the sheet with its copies. */
@Composable
private fun CopyExample(card: CardKind) {
    Box(Modifier.heightIn(max = ExampleHeight).aspectRatio(EXAMPLE_RATIO).background(Palette.White, MaterialTheme.shapes.small)) {
        Canvas(Modifier.matchParentSize()) {
            val copies = card.onSheet(card.sides)
            drawPhone(Rect(size.width * 0.106f, size.height * 0.296f, size.width * 0.345f, size.height * 0.657f), copies.first().run { height / width })
            val sheet = Rect(size.width * 0.391f, size.height * 0.226f, size.width * 0.892f, size.height * 0.727f)
            for (spread in 1..4) {
                val out = spread * 1.5.dp.toPx()
                drawRoundRect(Palette.Black.copy(alpha = 0.02f), sheet.topLeft - Offset(out, out), Size(sheet.width + 2 * out, sheet.height + 2 * out), CornerRadius(out))
            }
            drawRect(Palette.White, sheet.topLeft, sheet.size)
            copies.forEachIndexed { side, place ->
                val corner = sheet.topLeft + Offset(place.left, place.top) * sheet.width
                drawCard(Rect(corner, Size(place.width, place.height) * sheet.width), side)
            }
        }
        Text(
            "A4 paper example",
            Modifier.padding(start = Space.s, top = 10.dp).background(Palette.Black.copy(alpha = 0.4f), MaterialTheme.shapes.small).padding(horizontal = 6.dp),
            color = Palette.White, style = MaterialTheme.typography.labelSmall,
        )
    }
}

private fun DrawScope.drawPhone(phone: Rect, cardShape: Float) {
    drawRoundRect(Palette.Black, phone.topLeft, phone.size, CornerRadius(phone.width * 0.14f))
    val edge = phone.width * 0.03f
    val live = Rect(phone.left + edge, phone.top + phone.height * 0.12f, phone.right - edge, phone.top + phone.height * 0.75f)
    drawRect(Palette.Desk, live.topLeft, live.size)
    val cardSize = Size(live.width * 0.72f, live.width * 0.72f * cardShape)
    drawCard(Rect(live.center - Offset(cardSize.width / 2, cardSize.height / 2), cardSize), side = 0)
    val shutter = Offset(phone.center.x, phone.top + phone.height * 0.86f)
    drawCircle(Palette.ToolTeal, phone.width * 0.085f, shutter)
    drawCircle(Palette.White, phone.width * 0.065f, shutter)
}

/** The front has a photo, the back only lines. */
private fun DrawScope.drawCard(card: Rect, side: Int) {
    drawRoundRect(Palette.CardPaper, card.topLeft, card.size, CornerRadius(card.width * 0.04f))
    if (side == 0) {
        val photo = Rect(card.topLeft + Offset(card.width * 0.08f, card.height * 0.22f), Size(card.width * 0.26f, card.height * 0.58f))
        drawRect(Palette.BrandSoft, photo.topLeft, photo.size)
    }
    val lineStart = if (side == 0) 0.43f else 0.1f
    for (row in 0..2) {
        val y = card.top + card.height * (0.3f + row * 0.2f)
        drawLine(Palette.InkSoft, Offset(card.left + card.width * lineStart, y), Offset(card.left + card.width * (0.9f - row * 0.1f), y), card.height * 0.05f, StrokeCap.Round)
    }
}

/** Four corners to fit the card into, and the side that comes next. */
@Composable
internal fun CardGuide(card: CardKind, side: String, photoAspect: Float, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.TopCenter) {
        Canvas(Modifier.matchParentSize()) {
            val guide = card.guide(photoAspect).run { Rect(topLeft.x * size.width, topLeft.y * size.height, bottomRight.x * size.width, bottomRight.y * size.height) }
            val corner = CornerRadius(Space.s.toPx())
            clipPath(Path().apply { addRoundRect(RoundRect(guide, corner)) }, ClipOp.Difference) { drawRect(Palette.Black.copy(alpha = 0.55f)) }
            drawCorners(guide.topLeft, guide.bottomRight)
        }
        Text(
            side, Modifier.padding(top = Space.xl).background(Palette.Night1.copy(alpha = 0.7f), CircleShape).padding(horizontal = Space.l, vertical = Space.s),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private fun DrawScope.drawCorners(from: Offset, to: Offset) {
    val arm = 24.dp.toPx()
    val bend = Space.s.toPx()
    fun corner(at: Offset, right: Int, down: Int) = Path().apply {
        moveTo(at.x + arm * right, at.y)
        lineTo(at.x + bend * right, at.y)
        quadraticTo(at.x, at.y, at.x, at.y + bend * down)
        lineTo(at.x, at.y + arm * down)
    }
    val line = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    listOf(
        corner(from, 1, 1), corner(Offset(to.x, from.y), -1, 1), corner(to, -1, -1), corner(Offset(from.x, to.y), 1, -1),
    ).forEach { drawPath(it, Palette.White, style = line) }
}

/** Where the book goes: across the picture, with its spine on the line. */
@Composable
internal fun BookGuide(spread: BookSpread, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val frame = Rect(Offset.Zero, size).deflate(20.dp.toPx())
            val arm = 26.dp.toPx()
            for ((corner, inX, inY) in listOf(Triple(frame.topLeft, arm, arm), Triple(frame.topRight, -arm, arm), Triple(frame.bottomLeft, arm, -arm), Triple(frame.bottomRight, -arm, -arm))) {
                drawLine(Palette.White, corner, corner + Offset(inX, 0f), 3.dp.toPx(), StrokeCap.Square)
                drawLine(Palette.White, corner, corner + Offset(0f, inY), 3.dp.toPx(), StrokeCap.Square)
            }
            if (spread == BookSpread.Double) {
                val dashes = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx()))
                drawLine(Palette.White, Offset(0f, center.y), Offset(size.width, center.y), 2.5.dp.toPx(), pathEffect = dashes)
            }
        }
        if (spread == BookSpread.Double) listOf("A" to (-107).dp, "B" to 107.dp).forEach { (name, y) ->
            Text(name, Modifier.offset(y = y).rotate(90f), color = Palette.Black.copy(alpha = 0.3f), style = MaterialTheme.typography.guideLetter)
        }
    }
}
