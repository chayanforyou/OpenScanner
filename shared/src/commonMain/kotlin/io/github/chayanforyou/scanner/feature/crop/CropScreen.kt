package io.github.chayanforyou.scanner.feature.crop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chayanforyou.scanner.core.ui.AcceptButton
import io.github.chayanforyou.scanner.core.ui.BackAction
import io.github.chayanforyou.scanner.core.ui.BusyOverlay
import io.github.chayanforyou.scanner.core.ui.Palette
import io.github.chayanforyou.scanner.core.ui.AppTheme
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppTopBar
import io.github.chayanforyou.scanner.core.ui.SheetTitleBar
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.ToolButton
import io.github.chayanforyou.scanner.core.ui.ToolSheet
import io.github.chayanforyou.scanner.core.ui.UnsavedChangesDialog

@Composable
fun CropScreen(viewModel: CropViewModel, afterImport: Boolean, onSaved: () -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val send = viewModel::send
    val snackbar = remember { SnackbarHostState() }
    var confirmingLeave by remember { mutableStateOf(false) }
    val leave = { if (state.item?.changed == true) confirmingLeave = true else onBack() }
    BackAction { if (!state.saving) leave() }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect {
            when (it) {
                CropEffect.Saved -> onSaved()
                is CropEffect.Message -> snackbar.showSnackbar(it.text)
            }
        }
    }

    // The workspace is always dark so the photo is the brightest thing on screen.
    AppTheme(dark = true) {
        Surface(
            color = if (afterImport) Palette.Black else MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            Column(Modifier.fillMaxSize()) {
                if (afterImport) AppTopBar("Crop", leave, background = MaterialTheme.colorScheme.background) else Spacer(Modifier.statusBarsPadding())
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    state.item?.let { item ->
                        key(item.page.id) {
                            CropCanvas(
                                item.page.originalPath, item.quad, item.turns,
                                onQuadChange = { send(CropEvent.QuadChanged(it)) },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
                }
                if (afterImport) {
                    Row(
                        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).navigationBarsPadding()
                            .padding(start = Space.m, end = Space.l),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CropTools(state, send)
                        AcceptButton("Save", { send(CropEvent.Save) }, Modifier.padding(start = Space.l), enabled = state.item != null)
                    }
                } else {
                    ToolSheet {
                        Row(Modifier.fillMaxWidth().padding(vertical = Space.s)) { CropTools(state, send) }
                        SheetTitleBar("Crop", leave, { send(CropEvent.Save) }, acceptEnabled = state.item != null)
                    }
                }
            }
            if (state.saving) BusyOverlay("Flattening page")
        }
        if (confirmingLeave) UnsavedChangesDialog(onBack, { confirmingLeave = false })
    }
}

@Composable
private fun RowScope.CropTools(state: CropState, send: (CropEvent) -> Unit) =
    CropTools({ send(CropEvent.Turned(it)) }, { send(CropEvent.Detect) }, { send(CropEvent.WholeImage) }, canDetect = !state.detecting)

@Composable
internal fun RowScope.CropTools(onTurn: (quarterTurns: Int) -> Unit, onAutoCrop: () -> Unit, onWhole: () -> Unit, canDetect: Boolean = true) {
    val slot = Modifier.weight(1f)
    ToolButton(AppIcons.RotateLeft, "Left", { onTurn(-1) }, slot)
    ToolButton(AppIcons.RotateRight, "Right", { onTurn(1) }, slot)
    ToolButton(AppIcons.AutoCrop, "Auto Crop", onAutoCrop, slot, enabled = canDetect)
    ToolButton(AppIcons.Expand, "All", onWhole, slot)
}
