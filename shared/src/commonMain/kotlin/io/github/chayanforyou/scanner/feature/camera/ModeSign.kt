package io.github.chayanforyou.scanner.feature.camera

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.ToolIcons
import kotlinx.coroutines.delay

private const val APPEAR_MILLIS = 340
private const val STAY_MILLIS = 270L
private const val VANISH_MILLIS = 150
private val FadeEasing = CubicBezierEasing(0.37f, 0f, 0.63f, 1f)

/** Cards and books have a guide of their own instead. */
private val ScanMode.icon: ImageVector?
    get() = when (this) {
        ScanMode.Document -> ToolIcons.ModeScan
        ScanMode.Text -> ToolIcons.ModeText
        ScanMode.Word -> ToolIcons.ModeWord
        ScanMode.Sign -> ToolIcons.ModeSign
        ScanMode.Erase -> ToolIcons.ModeErase
        ScanMode.IdCards, ScanMode.Book -> null
    }

/** Names the [mode] for a moment when the camera opens in it or it is chosen. */
@Composable
internal fun ModeSign(mode: ScanMode, modifier: Modifier = Modifier) {
    // A camera that opens to scan documents shows the viewfinder first.
    var named by remember { mutableStateOf(ScanMode.Document) }
    val visibility = remember { Animatable(0f) }
    LaunchedEffect(mode) {
        if (mode == named) return@LaunchedEffect
        named = mode
        visibility.snapTo(0f)
        visibility.animateTo(1f, tween(APPEAR_MILLIS, easing = FadeEasing))
        delay(STAY_MILLIS)
        visibility.animateTo(0f, tween(VANISH_MILLIS, easing = FadeEasing))
    }
    val icon = named.icon ?: return
    Column(
        modifier.graphicsLayer { alpha = visibility.value }.clearAndSetSemantics {},
        Arrangement.spacedBy(Space.xs), Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(32.dp), tint = Palette.White)
        Text(named.label, color = Palette.White, style = MaterialTheme.typography.bodyLarge)
    }
}
