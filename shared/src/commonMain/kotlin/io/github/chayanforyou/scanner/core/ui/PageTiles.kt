package io.github.chayanforyou.scanner.core.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.zIndex
import io.github.chayanforyou.scanner.domain.model.Page

const val PAGE_TILE_RATIO = 160f / 228f

@Composable
fun PageTile(page: Page, index: Int, scale: ContentScale = ContentScale.Fit, overlay: @Composable BoxScope.() -> Unit = {}) =
    PageTile(page.thumbnailPath, index, scale, page.title, overlay)

@Composable
fun PageTile(path: String?, index: Int, scale: ContentScale = ContentScale.Fit, title: String = "", overlay: @Composable BoxScope.() -> Unit = {}) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().aspectRatio(PAGE_TILE_RATIO)) {
            PageSheet(path, "Page ${index + 1}", Modifier.matchParentSize(), scale)
            overlay()
        }
        Text(
            "${(index + 1).toString().padStart(2, '0')} $title".trimEnd(), Modifier.padding(top = Space.s).height(20.dp),
            style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SelectablePageTile(page: Page, index: Int, selected: Boolean, scale: ContentScale) = PageTile(page, index, scale) {
    if (selected) Box(Modifier.matchParentSize().border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall))
    SelectionBox(selected, Modifier.align(Alignment.TopEnd).padding(Space.s))
}

/** Long-press lifts a page; dropping it over another takes that place. */
@Composable
fun LazyGridItemScope.ReorderablePage(
    index: Int,
    order: List<String>,
    grid: LazyGridState,
    onMove: (id: String, ontoId: String) -> Unit,
    onDropped: () -> Unit,
    clickLabel: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val pageId = order[index]
    val move by rememberUpdatedState(onMove)
    val drop by rememberUpdatedState(onDropped)
    fun step(ontoId: String): Boolean {
        move(pageId, ontoId)
        drop()
        return true
    }
    // Where the lifted tile's top-left should be, in grid coordinates; null while at rest.
    var lifted by remember { mutableStateOf<Offset?>(null) }

    fun slot() = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == pageId }

    Box(
        Modifier
            .zIndex(if (lifted != null) 1f else 0f)
            .then(if (lifted == null) Modifier.animateItem() else Modifier)
            .pointerInput(pageId) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        lifted = slot()?.offset?.toOffset()
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDragEnd = { lifted = null; drop() },
                    onDragCancel = { lifted = null; drop() },
                ) { change, amount ->
                    change.consume()
                    val at = (lifted ?: return@detectDragGesturesAfterLongPress) + amount
                    lifted = at
                    val own = slot() ?: return@detectDragGesturesAfterLongPress
                    val center = at + Offset(own.size.width / 2f, own.size.height / 2f)
                    grid.layoutInfo.visibleItemsInfo.firstOrNull {
                        it.key != pageId &&
                            center.x >= it.offset.x && center.x <= it.offset.x + it.size.width &&
                            center.y >= it.offset.y && center.y <= it.offset.y + it.size.height
                    }?.let { move(pageId, it.key as String) }
                }
            }
            .graphicsLayer {
                lifted?.let { at ->
                    val rest = slot()?.offset?.toOffset() ?: at
                    translationX = at.x - rest.x
                    translationY = at.y - rest.y
                    scaleX = 1.04f
                    scaleY = 1.04f
                }
            }
            .then(if (onClick != null) Modifier.clickable(onClickLabel = clickLabel, onClick = onClick) else Modifier)
            .semantics {
                customActions = listOfNotNull(
                    order.getOrNull(index - 1)?.let { CustomAccessibilityAction("Move earlier") { step(it) } },
                    order.getOrNull(index + 1)?.let { CustomAccessibilityAction("Move later") { step(it) } },
                )
            },
    ) { content() }
}

@Composable
fun ReorderHint(padding: Dp = Space.m) = Hint("Hold and drag to reorder", Modifier.padding(horizontal = Space.l, vertical = padding))
