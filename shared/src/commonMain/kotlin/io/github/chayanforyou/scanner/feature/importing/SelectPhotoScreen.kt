package io.github.chayanforyou.scanner.feature.importing

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.chayanforyou.scanner.core.ui.AppButton
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppTopBar
import io.github.chayanforyou.scanner.core.ui.BackAction
import io.github.chayanforyou.scanner.core.ui.ButtonSize
import io.github.chayanforyou.scanner.core.ui.EmptyState
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.importTitle
import io.github.chayanforyou.scanner.core.ui.rememberImagePicker
import io.github.chayanforyou.scanner.core.ui.rememberPhotoAccess
import io.github.chayanforyou.scanner.domain.repository.PhotoAlbum
import io.github.chayanforyou.scanner.feature.guide.GUIDED_PHOTOS
import io.github.chayanforyou.scanner.feature.guide.SelectPhotosGuide

private const val COLUMNS = 3
internal val ImportTitleOffset = DpOffset(Space.xs, 0.7.dp)

@Composable
fun SelectPhotoScreen(viewModel: SelectPhotoViewModel, onImport: (List<String>) -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val send = viewModel::send
    val access = rememberPhotoAccess()
    val pickWithoutAccess = rememberImagePicker(onImport)
    var choosingAlbum by remember { mutableStateOf(false) }
    var openedPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    val firstPhotos = remember { mutableStateMapOf<Int, Rect>() }

    LaunchedEffect(Unit) { if (!access.granted) access.request() }
    // Photos can be added, or access widened, while the app is in the background.
    LifecycleResumeEffect(access.granted) {
        if (access.granted) send(SelectPhotoEvent.Refresh)
        onPauseOrDispose {}
    }
    BackAction(enabled = choosingAlbum) { choosingAlbum = false }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box {
            Column {
                AppTopBar(
                    "Select Photo", onBack, backIcon = AppIcons.BoldClose, titleOffset = ImportTitleOffset,
                    titleStyle = MaterialTheme.typography.importTitle,
                    onTitle = { choosingAlbum = true }.takeIf { access.granted },
                ) {
                    ImportButton(state.selection.size) { onImport(state.selection) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                when {
                    access.granted -> if (state.loaded) PhotoGrid(state, send, onOpen = { openedPhoto = it }, onFirstPhotoPlaced = { index, place -> firstPhotos[index] = place })
                    access.refused -> EmptyState(
                        "Photo access is off",
                        "Allow photos in Settings to see your gallery here. Photos stay on this device.",
                    ) {
                        AppButton("Open Settings", access.openSettings)
                        TextButton(pickWithoutAccess) { Text("Pick without access") }
                    }
                }
            }
            AlbumSheet(
                choosingAlbum, state,
                onChoose = { send(SelectPhotoEvent.AlbumChosen(it)); choosingAlbum = false },
                onDismiss = { choosingAlbum = false },
            )
            openedPhoto?.let { photo ->
                PhotoPreview(
                    state.album?.photos.orEmpty(), photo, state.selection,
                    onToggle = { send(SelectPhotoEvent.PhotoToggled(it)) },
                    onImport = { onImport(state.selection) },
                    onBack = { openedPhoto = null },
                )
            }
            SelectPhotosGuide(ready = access.granted && state.loaded, firstPhotos.toSortedRects())
        }
    }
}

@Composable
internal fun ImportButton(count: Int, onClick: () -> Unit) {
    AppButton("Import($count)", onClick, Modifier.padding(end = Space.m), enabled = count > 0, size = ButtonSize.Compact)
}

private fun Map<Int, Rect>.toSortedRects() = entries.sortedBy { it.key }.map { it.value }

@Composable
private fun PhotoGrid(state: SelectPhotoState, send: (SelectPhotoEvent) -> Unit, onOpen: (String) -> Unit, onFirstPhotoPlaced: (index: Int, place: Rect) -> Unit) {
    val photos = state.album?.photos.orEmpty()
    if (photos.isEmpty()) return EmptyState("No photos", "Photos on this device appear here.")
    val grid = rememberLazyGridState()
    LazyVerticalGrid(
        GridCells.Fixed(COLUMNS),
        Modifier.fillMaxSize().navigationBarsPadding().sweepSelection(grid, COLUMNS, isSelected = { photos[it] in state.selection }) { swept, selected ->
            send(SelectPhotoEvent.PhotosSwept(swept.mapNotNull(photos::getOrNull), selected))
        },
        state = grid,
        contentPadding = PaddingValues(start = 7.dp, top = 5.7.dp, end = 7.dp, bottom = Space.s),
        horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        itemsIndexed(photos, key = { _, photo -> photo }) { index, photo ->
            PhotoTile(
                photo, state.selection.indexOf(photo) + 1, onOpen = { onOpen(photo) }, onToggle = { send(SelectPhotoEvent.PhotoToggled(photo)) },
                if (index < GUIDED_PHOTOS) Modifier.onGloballyPositioned { onFirstPhotoPlaced(index, it.boundsInRoot()) } else Modifier,
            )
        }
    }
}

/** [place] is the photo's number in the selection, or 0 when it is not selected. */
@Composable
private fun PhotoTile(photo: String, place: Int, onOpen: () -> Unit, onToggle: () -> Unit, modifier: Modifier) {
    val selected = place > 0
    Box(
        modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClickLabel = "Open", onClick = onOpen),
    ) {
        AsyncImage(photo, "Photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (selected) Box(Modifier.fillMaxSize().background(Palette.Black.copy(alpha = 0.5f)))
        Box(
            Modifier.size(40.dp).toggleable(selected, remember { MutableInteractionSource() }, indication = null, role = Role.Checkbox) { onToggle() }
                .semantics { contentDescription = "Select photo" },
        ) { SelectionNumber(place, Modifier.padding(5.dp)) }
    }
}

@Composable
private fun SelectionNumber(place: Int, modifier: Modifier) {
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier.size(18.dp).then(
            if (place > 0) Modifier.background(MaterialTheme.colorScheme.primary, shape)
            else Modifier.background(Palette.Black.copy(alpha = 0.2f), shape).border(1.5.dp, Palette.White, shape),
        ),
        contentAlignment = Alignment.Center,
    ) { if (place > 0) Text("$place", color = Palette.White, style = MaterialTheme.typography.bodySmall) }
}

@Composable
private fun BoxScope.AlbumSheet(visible: Boolean, state: SelectPhotoState, onChoose: (String) -> Unit, onDismiss: () -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier.fillMaxSize().background(Palette.Black.copy(alpha = 0.6f))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close", onClick = onDismiss),
        )
    }
    AnimatedVisibility(
        visible, Modifier.align(Alignment.BottomCenter).statusBarsPadding().padding(top = 211.dp),
        enter = slideInVertically { it }, exit = slideOutVertically { it },
    ) {
        LazyColumn(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.background, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).navigationBarsPadding(),
        ) { items(state.albums, key = { it.id }) { AlbumRow(it, selected = it.id == state.album?.id) { onChoose(it.id) } } }
    }
}

@Composable
private fun AlbumRow(album: PhotoAlbum, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(92.dp).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(start = Space.m, end = 26.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumCover(album.photos.firstOrNull())
        Column(Modifier.weight(1f).padding(horizontal = Space.l).padding(bottom = 3.6.dp), verticalArrangement = Arrangement.spacedBy(7.6.dp)) {
            Text(album.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${album.photos.size}", color = scheme.onSurface.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
        }
        val ring = if (selected) Palette.BrandSoft else scheme.onSurface
        Box(Modifier.offset(y = (-0.4).dp).size(18.dp).padding(1.35.dp).border(1.4.dp, ring, CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Box(Modifier.size(7.6.dp).background(ring, CircleShape))
        }
    }
    HorizontalDivider(color = scheme.secondaryContainer)
}

/** Looks like the top of a pile of prints. */
@Composable
private fun AlbumCover(photo: String?) {
    val line = MaterialTheme.colorScheme.onSurface
    Box(
        Modifier.drawBehind {
            fun edge(gap: Dp, start: Dp, strength: Float) {
                val far = size.width + gap.toPx()
                val from = start.toPx()
                val path = Path().apply { moveTo(far, from); lineTo(far, far); lineTo(from, far) }
                drawPath(path, line, strength, Stroke(1.dp.toPx(), join = StrokeJoin.Round))
            }
            edge(1.7.dp, 4.7.dp, 0.7f)
            edge(3.5.dp, 6.8.dp, 0.22f)
        },
    ) {
        AsyncImage(photo, null, Modifier.size(68.dp).background(MaterialTheme.colorScheme.surfaceContainer), contentScale = ContentScale.Crop)
    }
}
