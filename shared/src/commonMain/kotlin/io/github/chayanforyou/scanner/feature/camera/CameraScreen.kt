package io.github.chayanforyou.scanner.feature.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chayanforyou.scanner.core.ui.AppButton
import io.github.chayanforyou.scanner.core.ui.AppTheme
import io.github.chayanforyou.scanner.core.ui.BackAction
import io.github.chayanforyou.scanner.core.ui.ConfirmDialog
import io.github.chayanforyou.scanner.core.ui.DiscardScansDialog
import io.github.chayanforyou.scanner.core.ui.EmptyState
import io.github.chayanforyou.scanner.core.ui.OnEffects
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.ProgressOverlay
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.rememberMessages
import io.github.chayanforyou.scanner.domain.model.BookSpread
import io.github.chayanforyou.scanner.domain.model.BorderHabit
import io.github.chayanforyou.scanner.domain.model.CaptureMode
import io.github.chayanforyou.scanner.feature.crop.CropCanvas
import kotlinx.coroutines.launch

private const val PHOTO_RATIO = 3f / 4f
private val TopBarHeight = 72.dp
private val ShutterPanelMinHeight = 160.dp

internal enum class CameraMenu { Flash, Filter, PhotoSize, Settings }

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    onImportImages: (returnsFiles: Boolean) -> Unit,
    onImportFiles: (returnsFiles: Boolean) -> Unit,
    onReviewPages: (CameraEffect.ReviewPages) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val returnsFiles = state.scanMode != ScanMode.Document
    val send = viewModel::send
    val snackbar = rememberMessages(viewModel)
    val access = rememberCameraAccess()
    var camera by remember { mutableStateOf<PhotoCamera?>(null) }
    var cameraMissing by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf<CameraMenu?>(null) }
    val statusBarRoom = lastStatusBarHeight()
    var showsAllFeatures by remember { mutableStateOf(false) }
    var choosingHabit by remember { mutableStateOf(false) }
    var aligned by rememberSaveable { mutableStateOf(false) }
    var confirmingDiscard by remember { mutableStateOf(false) }
    val currentCamera by rememberUpdatedState(camera)
    val chooseMode = { mode: ScanMode -> aligned = true; send(CameraEvent.ScanModeSelected(mode)) }
    // Presses during a photo do nothing, rather than bring up the volume.
    val volumeTakesPhotos = camera != null && state.border == null && !state.choosingCard && !showsAllFeatures && !confirmingDiscard
    val leave = { if (state.photos.isEmpty()) onBack() else confirmingDiscard = true }

    val sheet = state.sheet.takeIf { state.showsSheet }
    if (sheet == null) CaptureWindow()
    BackAction { if (menu != null) menu = null else if (state.retakenSide != null && !state.busy) send(CameraEvent.RetakeCancelled) else if (state.border != null && state.importing == null) viewModel.retake() else if (!state.busy) leave() }
    LaunchedEffect(Unit) { if (!access.granted) access.request() }
    OnEffects(viewModel) { effect ->
        when (effect) {
            is CameraEffect.TakePhoto -> launch {
                send(
                    try {
                        (currentCamera ?: throw PhotoException("No camera")).takePhoto(effect.targetPath, effect.withSound)
                        CameraEvent.PhotoTaken(effect.targetPath)
                    } catch (_: PhotoException) {
                        CameraEvent.PhotoFailed
                    },
                )
            }
            is CameraEffect.ReviewPages -> onReviewPages(effect)
        }
    }

    AppTheme(dark = true) {
        if (sheet != null) CardSheetScreen(sheet, state.card, send) { if (!state.capturing && state.importing == null) leave() }
        else Surface(Modifier.fillMaxSize(), color = Palette.Black, contentColor = Palette.White) {
            BoxWithConstraints(Modifier.navigationBarsPadding()) {
                val topHeight = statusBarRoom + TopBarHeight
                val room = maxHeight - topHeight
                val photoHeight = min(maxWidth / PHOTO_RATIO, room - ShutterPanelMinHeight)
                val panelHeight = room - photoHeight
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    val border = state.border
                    if (border != null) Spacer(Modifier.height(topHeight)) else CameraTopBar(
                        state.settings.flash, menu, hasFilter = state.scanMode == ScanMode.Document, hasResolution = state.scanMode != ScanMode.Text,
                        onToggleMenu = { menu = if (menu == it) null else it },
                        onClose = leave,
                        Modifier.height(topHeight),
                    )
                    Box(Modifier.fillMaxWidth().height(photoHeight), contentAlignment = Alignment.Center) {
                        when {
                            access.granted && !cameraMissing -> {
                                val photoArea = Modifier.size(photoHeight * PHOTO_RATIO, photoHeight)
                                CameraPreview(
                                    state.settings.flash, state.settings.photoSize, viewModel::checkFrame, { camera = it; cameraMissing = it == null },
                                    onVolumeButton = if (volumeTakesPhotos) viewModel::pressShutter else null, photoArea,
                                )
                                if (state.scanMode == ScanMode.IdCards) state.cardSide?.let { CardGuide(state.card, it, PHOTO_RATIO, photoArea) }
                                else ViewfinderOverlay(
                                    state.tracker, state.settings.cameraGrid, outlined = state.scanMode == ScanMode.Document && aligned && !state.busy, photoArea,
                                )
                                if (state.scanMode == ScanMode.Book) BookGuide(state.settings.bookSpread, photoArea)
                                if (state.scanMode == ScanMode.Document && !aligned) AlignGuide(state.live, photoArea) { aligned = true }
                                ModeSign(state.scanMode)
                            }
                            cameraMissing -> EmptyState("No camera found", "You can still import photos from your library.") {
                                AppButton("Import photos", { onImportImages(returnsFiles) })
                            }
                            access.refused -> EmptyState(
                                "Camera access is off",
                                "Allow the camera in Settings to scan paper. Photos stay on this device.",
                            ) { AppButton("Open Settings", access.openSettings) }
                        }
                        if (state.choosingCard) {
                            CardChoice(
                                state.card, { send(CameraEvent.CardSelected(it)) }, { send(CameraEvent.CardStarted) }, Modifier.fillMaxSize(),
                            )
                        } else if (state.choosing && state.scanMode != ScanMode.Erase) {
                            val place = Modifier.align(Alignment.BottomCenter).padding(bottom = Space.m)
                            if (state.scanMode == ScanMode.Book) CaptureSwitch(BookSpread.entries, state.settings.bookSpread, { it.label }, { send(CameraEvent.SettingsChanged(state.settings.copy(bookSpread = it))) }, place)
                            else CaptureSwitch(CaptureMode.entries, state.mode, { it.label }, { send(CameraEvent.ModeSelected(it)) }, place)
                        }
                        if (state.photos.isNotEmpty() && state.collects && state.scanMode != ScanMode.Book) {
                            BatchThumbnail(
                                state.photos, enabled = !state.busy, { send(CameraEvent.BatchFinished) },
                                Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = Space.s),
                            )
                        }
                        CameraMenus(menu, state, camera?.photoSizes.orEmpty(), send) { menu = null }
                        if (border != null) {
                            CropCanvas(
                                border.path, border.quad, turns = 0, { send(CameraEvent.BorderMoved(it)) },
                                Modifier.fillMaxSize().background(Palette.Black), margin = 0.dp, shade = 0.2f,
                            )
                        }
                    }
                    if (border != null) BorderPanel(
                        border.autoCrop, { send(CameraEvent.AutoCropSwitched(it)) }, viewModel::retake,
                        onContinue = { if (state.settings.borderHabit == BorderHabit.Ask) choosingHabit = true else send(CameraEvent.BorderAccepted) },
                        Modifier.height(panelHeight),
                    )
                    else ShutterPanel(
                        state,
                        shutterEnabled = camera != null && !state.busy,
                        actions = ShutterActions(
                            onShutter = viewModel::pressShutter,
                            onDiscardBatch = { if (state.retakenSide != null) send(CameraEvent.RetakeCancelled) else if (state.photos.isEmpty()) viewModel.discardBatch() else confirmingDiscard = true },
                            onFinishBatch = { send(CameraEvent.BatchFinished) },
                            onImportImages = { onImportImages(returnsFiles) },
                            onImportFiles = { onImportFiles(returnsFiles) },
                            onMode = chooseMode,
                            onAllFeatures = { showsAllFeatures = true },
                        ),
                        Modifier.height(panelHeight),
                    )
                }
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = panelHeight))
            }
        }
        if (showsAllFeatures) AllFeaturesSheet(statusBarRoom, chooseMode) { showsAllFeatures = false }
        if (choosingHabit) {
            BorderHabitDialog(
                {
                    choosingHabit = false
                    send(CameraEvent.SettingsChanged(state.settings.copy(borderHabit = it)))
                    send(CameraEvent.BorderAccepted)
                },
                { choosingHabit = false },
            )
        }
        state.importing?.let { ProgressOverlay(it.done, it.total, delayMillis = 800) }
        if (confirmingDiscard) {
            val dismiss = { confirmingDiscard = false }
            if (sheet == null) DiscardScansDialog(viewModel::discardBatch, dismiss)
            else ConfirmDialog("Discard Scans", "Closing will discard the scans you captured.", "Discard", viewModel::discardBatch, dismiss)
        }
    }
}

/** The camera hides the status bar, but its room stays, so that nothing moves when the bar goes. */
@Composable
private fun lastStatusBarHeight(): Dp {
    val current = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var largest by remember { mutableStateOf(current) }
    SideEffect { if (current > largest) largest = current }
    return max(current, largest)
}
