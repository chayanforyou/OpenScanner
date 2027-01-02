package io.github.chayanforyou.scanner.feature.text

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chayanforyou.scanner.core.ui.AcceptButton
import io.github.chayanforyou.scanner.core.ui.ActionSheet
import io.github.chayanforyou.scanner.core.ui.AppIcons
import io.github.chayanforyou.scanner.core.ui.AppTopBar
import io.github.chayanforyou.scanner.core.ui.BackAction
import io.github.chayanforyou.scanner.core.ui.ConfirmDialog
import io.github.chayanforyou.scanner.core.ui.OnEffects
import io.github.chayanforyou.scanner.core.ui.PageStepper
import io.github.chayanforyou.scanner.core.ui.ReadingOverlay
import io.github.chayanforyou.scanner.core.ui.SheetAction
import io.github.chayanforyou.scanner.core.ui.Space
import io.github.chayanforyou.scanner.core.ui.TextEntry
import io.github.chayanforyou.scanner.core.ui.ToolButton
import io.github.chayanforyou.scanner.core.ui.ToolSheet
import io.github.chayanforyou.scanner.core.ui.fadingSides
import io.github.chayanforyou.scanner.core.ui.plainTextClip
import io.github.chayanforyou.scanner.core.ui.readingText
import io.github.chayanforyou.scanner.core.ui.rememberFileDelivery
import io.github.chayanforyou.scanner.core.ui.rememberMessages
import io.github.chayanforyou.scanner.core.ui.rememberTextSharer
import io.github.chayanforyou.scanner.domain.model.Destination
import io.github.chayanforyou.scanner.domain.model.ExportedFile
import io.github.chayanforyou.scanner.domain.usecase.TextFormat
import io.github.chayanforyou.scanner.feature.export.ShareViaSheet
import kotlinx.coroutines.launch

private enum class Panel { Proofread, Languages, Word, Share, Discard, DiscardReading }

/** [newScan] when the pages come from the camera and are kept only if their text is saved. */
@Composable
fun TextScreen(viewModel: TextViewModel, asWord: Boolean, newScan: Boolean, onSaved: () -> Unit, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val send = viewModel::send
    val snackbar = rememberMessages(viewModel)
    var sharing by remember { mutableStateOf(emptyList<ExportedFile>()) }
    val deliver = rememberFileDelivery(snackbar, onShare = { sharing = it })
    val shareText = rememberTextSharer()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    var panel by remember { mutableStateOf<Panel?>(null) }
    val fields = remember(state.pages, state.readings) {
        state.pages.associate { it.id to TextFieldState(state.texts[it.id]?.text.orEmpty(), TextRange.Zero) }
    }
    val leave = {
        when {
            newScan -> panel = Panel.DiscardReading
            state.edited -> panel = Panel.Discard
            else -> onClose()
        }
    }

    LaunchedEffect(fields) {
        fields.forEach { (id, field) -> launch { snapshotFlow { field.text.toString() }.collect { send(TextEvent.TextChanged(id, it)) } } }
    }
    OnEffects(viewModel) { effect ->
        when (effect) {
            TextEffect.Saved -> onSaved()
            TextEffect.Closed -> onClose()
            is TextEffect.Deliver -> deliver(listOf(effect.file), effect.destination)
        }
    }
    BackAction(onBack = leave)

    val field = state.page?.let { fields[it.id] }
    if (asWord) WordPanel(state, fields, snackbar, send, leave)
    else if (field != null) Scaffold(
        Modifier.imePadding(),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Box {
                AppTopBar("", leave) {
                    TextButton({ panel = Panel.Proofread }, enabled = state.text != null) { Text("Proofread", style = MaterialTheme.typography.bodyLarge) }
                }
                LanguageButton(state.languages, { panel = Panel.Languages }, Modifier.align(Alignment.BottomCenter))
            }
        },
        bottomBar = {
            ToolSheet {
                val scroll = rememberScrollState()
                val hasText = field.text.isNotEmpty()
                Row(Modifier.fillMaxWidth().height(56.dp).padding(start = Space.l, end = Space.l), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).fadingSides(scroll).horizontalScroll(scroll)) {
                        val slot = Modifier.width(68.dp)
                        ToolButton(AppIcons.Copy, "Copy", {
                            scope.launch {
                                clipboard.setClipEntry(plainTextClip(field.text.toString()))
                                snackbar.showSnackbar("Copied")
                            }
                        }, slot, hasText)
                        ToolButton(AppIcons.AddText, "Select Text", { focus.requestFocus(); field.edit { selectAll() } }, slot, hasText)
                        ToolButton(AppIcons.ToWord, "To Word", { panel = Panel.Word }, slot, hasText)
                        ToolButton(AppIcons.ShareNodes, "Share", { panel = Panel.Share }, slot, hasText)
                    }
                    AcceptButton("Save", { send(TextEvent.Save) }, Modifier.padding(start = Space.xs), enabled = state.texts.isNotEmpty())
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(start = Space.l, end = Space.l, top = Space.m, bottom = Space.l),
            Arrangement.spacedBy(Space.m), Alignment.CenterHorizontally,
        ) {
            if (state.text != null) {
                ReadText(field, focus, Modifier.weight(1f))
            }
            if (state.pages.size > 1) PageStepper(state.index, state.pages.size, { send(TextEvent.PageShown(it)) })
        }
    }

    val dismiss = { panel = null }
    when (panel) {
        Panel.Proofread -> if (field != null) ProofreadPanel(state, field, { send(TextEvent.PageShown(it)) }, dismiss)
        Panel.Languages -> LanguagePanel(state.languages, "Re-extract", { dismiss(); send(TextEvent.LanguagesChosen(it)) }, dismiss)
        Panel.Word -> WordPanel(state, fields, snackbar, send, dismiss)
        Panel.Share -> ActionSheet(
            "Share",
            listOf(
                SheetAction(AppIcons.Page, "Share as TXT") { send(TextEvent.Export(TextFormat.Txt, Destination.Share)) },
                SheetAction(AppIcons.Letters, "Share as Text") { shareText(field?.text?.toString().orEmpty()) },
                SheetAction(AppIcons.ToWord, "Share as Word") { send(TextEvent.Export(TextFormat.Word, Destination.Share)) },
            ),
            dismiss,
        )
        Panel.Discard -> ConfirmDialog("Discard your changes?", "The changed text is not saved yet.", "Discard", onClose, dismiss)
        Panel.DiscardReading -> ConfirmDialog("Prompt", "Are you sure you want to discard the recognition results?", "OK", onClose, dismiss, destructive = false)
        null -> Unit
    }
    if (sharing.isNotEmpty()) ShareViaSheet(sharing, state.recentApps, state.saveFolder, { send(TextEvent.SharedTo(it)) }) { sharing = emptyList() }
    state.progress?.let { ReadingOverlay(it, onCancel = { send(TextEvent.ReadingStopped) }) }
}

@Composable
internal fun ReadText(field: TextFieldState, focus: FocusRequester, modifier: Modifier = Modifier) = TextEntry(
    field, "No text found", modifier.fillMaxSize().focusRequester(focus), style = MaterialTheme.typography.readingText, label = "Extracted text",
)
