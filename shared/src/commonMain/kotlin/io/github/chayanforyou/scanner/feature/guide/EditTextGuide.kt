package io.github.chayanforyou.scanner.feature.guide

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.chayanforyou.scanner.core.common.APP_NAME
import io.github.chayanforyou.scanner.core.ui.AppButton
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppLogo
import io.github.chayanforyou.scanner.core.ui.ButtonSize
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.guideTitle
import io.github.chayanforyou.scanner.core.ui.rememberLoop
import io.github.chayanforyou.scanner.core.ui.samplePage
import io.github.chayanforyou.scanner.domain.model.Guide
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Shows on a sample page how printed text is changed. */
@Composable
internal fun EditTextGuide(ready: Boolean) = OnceGuide(Guide.EditText, ready, delayMillis = 800) { close ->
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = Space.xl, vertical = Space.l),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Text(
            "Enhanced Text Editing", Modifier.drawBehind { drawFlourish() },
            color = Palette.White, style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(MaterialTheme.colorScheme.primary)) { append("Easily edit") }
                append(" text in images")
            },
            Modifier.padding(top = Space.xs, bottom = Space.l).widthIn(max = CardWidth), color = Palette.White, style = MaterialTheme.typography.guideTitle,
        )
        BoxWithConstraints(Modifier.weight(1f, fill = false), contentAlignment = Alignment.Center) {
            val scale = minOf(1f, maxWidth / PageWidth, maxHeight / PageHeight)
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density * scale, fontScale = 1f)) { SamplePage() }
        }
        AppButton("Got It", close, Modifier.padding(top = Space.xxl).width(188.dp), size = ButtonSize.Guide)
    }
}

private val CardWidth = 276.dp

/** A looped stroke under the last word and two stars above its end. */
private fun DrawScope.drawFlourish() {
    val stroke = Path().apply {
        moveTo(size.width * 0.63f, size.height * 1.02f)
        cubicTo(size.width * 0.75f, size.height * 0.98f, size.width * 0.9f, size.height * 0.9f, size.width * 0.84f, size.height * 1.14f)
        cubicTo(size.width * 0.79f, size.height * 1.26f, size.width * 0.72f, size.height * 1.02f, size.width, size.height * 1.05f)
    }
    drawPath(stroke, Palette.ToolAmber, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    drawStar(Offset(size.width, -8.dp.toPx()), 9.dp.toPx())
    drawStar(Offset(size.width + 13.dp.toPx(), 7.dp.toPx()), 5.dp.toPx())
}

private fun DrawScope.drawStar(center: Offset, radius: Float) {
    val star = Path()
    for (point in 0 until 10) {
        val angle = (point * 36 - 80) * PI.toFloat() / 180
        val reach = if (point % 2 == 0) radius else radius * 0.5f
        val at = center + Offset(cos(angle), sin(angle)) * reach
        if (point == 0) star.moveTo(at.x, at.y) else star.lineTo(at.x, at.y)
    }
    star.close()
    drawPath(star, Palette.StarGold)
}

private val PageWidth = 275.dp
private val PageHeight = 382.dp

private const val LOOP_MILLIS = 7000
private val TapMillis = 650f..970f
private val ToolMenuMillis = 970f..1890f
private val ReadingMillis = 1890f..3050f
private val LineMenuMillis = 3220f..4170f
private val TypingMillis = 4400f..7000f
private const val TYPED_FROM = 4500f
private const val TYPED_UNTIL = 5200f

private const val HEADING = "01  Pocket Scanner"
private const val TYPED_TEXT = " for Every Page"

private class SampleSection(val top: Dp, val heading: String, val body: String)

private val SampleSections = listOf(
    SampleSection(142.dp, HEADING, "Point the camera at a page. Its borders are found, and the photo\nis straightened and cleaned."),
    SampleSection(194.dp, "02  Extract Text", "Printed text is read on the device. Copy it, share it or turn\nthe page into a Word file."),
    SampleSection(246.dp, "03  PDF Tools", "Merge, reorder, compress and sign documents. Each page can\nalso be saved as a picture."),
    SampleSection(298.dp, "04  Smart Erase", "Wipe away what does not belong on the page, and keep the\nrest as it is."),
)

/** How far [moment] is between two times, from 0 to 1. */
private fun progress(moment: Float, from: Float, to: Float) = ((moment - from) / (to - from)).coerceIn(0f, 1f)

@Composable
private fun SamplePage() {
    val loop by rememberLoop(LOOP_MILLIS)
    val moment = loop * LOOP_MILLIS
    val style = MaterialTheme.typography.samplePage
    Box(Modifier.size(PageWidth, PageHeight).background(Palette.White).clearAndSetSemantics {}) {
        Text(APP_NAME, Modifier.align(Alignment.TopEnd).padding(top = 24.dp, end = Space.xl), Palette.InkSoft, style = style.copy(fontSize = 5.sp, lineHeight = 7.sp))
        Row(Modifier.offset(Space.xl, 56.dp), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
            Image(AppLogo, null, Modifier.size(26.dp).clip(RoundedCornerShape(percent = 22)))
            Text(APP_NAME, color = Palette.Navy, style = style.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold))
        }
        Text("Scan, edit and share on your phone", Modifier.offset(Space.xl, 91.dp), style = style.copy(fontSize = 12.sp, lineHeight = 16.sp))
        SampleSections.forEach { section ->
            Text(
                section.heading,
                Modifier.offset(Space.xl, section.top).background(if (section.heading == HEADING && moment in LineMenuMillis) Palette.ToolTeal.copy(alpha = 0.35f) else Color.Transparent),
                style = style,
            )
            Text(section.body, Modifier.offset(Space.xl, section.top + 17.dp), Palette.InkSoft, style = style.copy(fontSize = 7.3.sp, lineHeight = 9.5.sp, fontWeight = FontWeight.Normal))
        }
        Canvas(Modifier.matchParentSize()) {
            if (moment in TapMillis) drawTap(Offset(64.dp.toPx(), 149.dp.toPx()), progress(moment, TapMillis.start, TapMillis.endInclusive))
            if (moment in ReadingMillis) drawReading(progress(moment, ReadingMillis.start + 100, ReadingMillis.endInclusive))
        }
        if (moment in ToolMenuMillis) SampleMenu(
            listOf(AppIcons.TextScan to "Edit Text", AppIcons.Eraser to "Smart Erase", AppIcons.AddText to "Add Text"),
            Modifier.offset(17.dp, 72.dp).width(73.dp),
        )
        if (moment in LineMenuMillis) SampleMenu(
            listOf(AppIcons.Copy to "Copy", AppIcons.Trash to "Delete", AppIcons.AddText to "Select All", AppIcons.TextScan to "Edit Text"),
            Modifier.offset(21.dp, 161.dp).width(62.dp),
        )
        if (moment in TypingMillis) TypedLine(moment)
    }
}

private fun DrawScope.drawTap(at: Offset, spread: Float) {
    drawCircle(Palette.ToolTeal.copy(alpha = 0.4f), 14.dp.toPx() * spread, at)
    drawCircle(Palette.ToolTeal.copy(alpha = 0.8f), 11.dp.toPx() * spread, at)
}

/** A line runs down the dimmed page and leaves the text above it coloured. */
private fun DrawScope.drawReading(done: Float) {
    drawRect(Palette.Black.copy(alpha = 0.4f))
    val line = size.height * done
    val trail = size.height * 0.4f
    val light = Brush.verticalGradient(listOf(Palette.ToolTeal.copy(alpha = 0f), Palette.ToolTeal.copy(alpha = 0.6f)), line - trail, line)
    val top = (line - trail).coerceAtLeast(0f)
    drawRect(light, Offset(0f, top), Size(size.width, line - top), blendMode = BlendMode.SrcAtop)
    drawLine(Palette.White, Offset(0f, line), Offset(size.width, line), 1.dp.toPx())
}

@Composable
private fun SampleMenu(rows: List<Pair<ImageVector, String>>, modifier: Modifier) = Column(
    modifier.background(Palette.Night1, RoundedCornerShape(3.dp)).padding(horizontal = 7.dp, vertical = 5.dp),
    Arrangement.spacedBy(3.dp),
) {
    rows.forEach { (icon, label) ->
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(9.dp), tint = Palette.White)
            Text(label, color = Palette.White, style = MaterialTheme.typography.samplePage.copy(fontSize = 6.5.sp))
        }
    }
}

/** The heading under a lens, while words are added to it. */
@Composable
private fun TypedLine(moment: Float) = Box(
    Modifier.offset(13.dp, 126.dp).size(219.dp, 47.dp).background(Palette.White, CircleShape).border(1.3.dp, Palette.ToolTeal, CircleShape).padding(start = 7.dp),
    contentAlignment = Alignment.CenterStart,
) {
    val typed = (TYPED_TEXT.length * progress(moment, TYPED_FROM, TYPED_UNTIL)).toInt()
    Row(Modifier.padding(start = Space.s), verticalAlignment = Alignment.CenterVertically) {
        Text(HEADING + TYPED_TEXT.take(typed), style = MaterialTheme.typography.samplePage.copy(fontSize = 12.sp, lineHeight = 16.sp))
        Box(Modifier.size(1.dp, 13.dp).background(Palette.ToolTeal))
    }
}
