package io.github.chayanforyou.scanner.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.chayanforyou.scanner.domain.model.Page
import kotlin.math.min

/** Which page this is, readable on any picture. */
@Composable
fun PageNumber(text: String, modifier: Modifier = Modifier, coverAlpha: Float = 0.68f, sidePadding: Dp = Space.xs) = Text(
    text, modifier.background(Palette.Black.copy(alpha = coverAlpha), MaterialTheme.shapes.small).padding(horizontal = sidePadding, vertical = 3.dp),
    color = Palette.White, style = MaterialTheme.typography.bodySmall,
)

@Composable
fun PageChip(modifier: Modifier = Modifier, height: Dp = 28.dp, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.height(height).background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
            .padding(horizontal = if (height < 28.dp) Space.xs else Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** [endsInCard] when one more card, which is no page, follows the last one. */
@Composable
fun PageStepper(index: Int, count: Int, onShow: (index: Int) -> Unit, modifier: Modifier = Modifier, endsInCard: Boolean = false) = PageChip(modifier.width(114.dp)) {
    val step = Modifier.size(28.dp)
    AppIconButton(AppIcons.Previous, "Previous page", { onShow(index - 1) }, step, index > 0)
    Text("${min(index + 1, count)}/$count", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    AppIconButton(AppIcons.Next, "Next page", { onShow(index + 1) }, step, index < if (endsInCard) count else count - 1)
}

/** Shows the original for as long as it is held. */
@Composable
fun CompareButton(onShowOriginal: (Boolean) -> Unit) {
    val show by rememberUpdatedState(onShowOriginal)
    PageChip(
        Modifier.pointerInput(Unit) {
            detectTapGestures(onPress = {
                show(true)
                tryAwaitRelease()
                show(false)
            })
        },
    ) {
        Icon(AppIcons.Compare, null)
        Text("Compare", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun PageSheet(path: String?, description: String?, modifier: Modifier = Modifier, scale: ContentScale = ContentScale.Crop) {
    Box(
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.extraSmall)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraSmall),
        contentAlignment = Alignment.Center,
    ) {
        if (path == null) {
            Icon(AppIcons.Page, contentDescription = description, tint = MaterialTheme.colorScheme.outline)
        } else {
            AsyncImage(
                model = path,
                contentDescription = description,
                contentScale = scale,
                alignment = if (scale == ContentScale.Crop) Alignment.TopCenter else Alignment.Center,
                modifier = Modifier.fillMaxSize().padding(1.dp),
            )
        }
    }
}
