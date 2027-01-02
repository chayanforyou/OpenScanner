package io.github.chayanforyou.scanner.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun Modifier.dashedUnderline(): Modifier {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    return drawBehind {
        val y = size.height + 1.dp.toPx()
        drawLine(color, Offset(0f, y), Offset(size.width, y), 1.3.dp.toPx(), pathEffect = dashes())
    }
}

internal fun DrawScope.dashes(): PathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.dp.toPx()))

fun Modifier.dashedBorder(color: Color) = drawBehind {
    drawRoundRect(color, cornerRadius = CornerRadius(4.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = dashes()))
}
