package io.github.chayanforyou.scanner.core.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Size

@Composable
fun DeletablePage(
    path: String,
    description: String,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    colorFilter: ColorFilter? = null,
    deletable: Boolean = true,
    quarterTurns: Int = 0,
    margin: Dp = Space.l,
    cover: @Composable BoxScope.() -> Unit = {},
) {
    var pageRatio by remember { mutableStateOf<Float?>(null) }
    var loadedPath by remember { mutableStateOf<String?>(null) }
    val turn = remember { PageTurn(quarterTurns) }
    LaunchedEffect(turn.quarterTurns) { turn.settle() }
    BoxWithConstraints(modifier.fillMaxSize().padding(margin), contentAlignment = Alignment.Center) {
        val slotRatio = maxWidth / maxHeight
        // Until the image is loaded its shape is unknown and it fills the space.
        Box((pageRatio?.let { Modifier.aspectRatio(it) } ?: Modifier.fillMaxSize()).graphicsLayer {
            rotationZ = turn.degrees
            scaleX = turn.scale
            scaleY = turn.scale
        }) {
            AsyncImage(
                // Decoded in full for zooming in, with the image before it in its place until then.
                model = ImageRequest.Builder(LocalPlatformContext.current).data(path).size(Size.ORIGINAL)
                    .memoryCacheKey(path).placeholderMemoryCacheKey(loadedPath).build(),
                contentDescription = description,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                colorFilter = colorFilter,
                onSuccess = { loaded ->
                    val ratio = loaded.painter.intrinsicSize.run { if (height > 0) width / height else null }
                    turn.start(quarterTurns, pageRatio, ratio, slotRatio)
                    pageRatio = ratio
                    loadedPath = path
                },
            )
            cover()
            if (pageRatio != null && deletable && !turn.running) DeleteBadge(onDelete)
        }
    }
}

private const val TURN_MILLIS = 250

/** Shows a page that was just turned as it lay before, and lets it swing into place. */
private class PageTurn(quarterTurns: Int) {
    var quarterTurns by mutableIntStateOf(quarterTurns)
        private set
    private var startDegrees = 0f
    private var startScale = 1f
    private var left by mutableFloatStateOf(0f)

    val running get() = left > 0f
    val degrees get() = startDegrees * left
    val scale get() = 1f + (startScale - 1f) * left

    fun start(turns: Int, oldRatio: Float?, newRatio: Float?, slotRatio: Float) {
        if (turns == quarterTurns) return
        val change = (turns - quarterTurns).mod(4)
        quarterTurns = turns
        startDegrees = if (change == 3) 90f else change * -90f
        startScale = if (change != 2 && oldRatio != null && newRatio != null) minOf(oldRatio, slotRatio) / minOf(1f, slotRatio / newRatio) else 1f
        left = 1f
    }

    suspend fun settle() {
        if (running) animate(1f, 0f, animationSpec = tween(TURN_MILLIS)) { value, _ -> left = value }
    }
}

@Composable
private fun DeleteBadge(onDelete: () -> Unit) {
    IconButton(onDelete) {
        Box(Modifier.size(24.dp).background(Palette.Black.copy(alpha = 0.55f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(AppIcons.Trash, "Delete page", Modifier.size(18.dp), tint = Palette.White)
        }
    }
}
