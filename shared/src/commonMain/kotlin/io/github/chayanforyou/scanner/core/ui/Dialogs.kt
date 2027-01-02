package io.github.chayanforyou.scanner.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@Composable
fun DialogCard(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismiss) {
        LimitTextScale {
            Surface(Modifier.width(320.dp), shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 20.dp)) {
                    Text(title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    content()
                }
            }
        }
    }
}

@Composable
fun ConfirmDialog(title: String, body: String?, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, destructive: Boolean = true) {
    DialogCard(title, onDismiss) {
        if (body != null) {
            // One line stands in the middle; more lines fill the width and start at the left.
            Box(Modifier.fillMaxWidth().padding(top = Space.m), contentAlignment = Alignment.Center) {
                Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            val scheme = MaterialTheme.colorScheme
            DialogButton("Cancel", scheme.onSurface, scheme.secondaryContainer, onDismiss)
            val (ink, fill) = if (destructive) scheme.error to scheme.error.copy(alpha = 0.3f) else scheme.onPrimary to scheme.primary
            DialogButton(confirm, ink, fill) { onDismiss(); onConfirm() }
        }
    }
}

@Composable
fun UnsavedChangesDialog(onDiscard: () -> Unit, onDismiss: () -> Unit) =
    ConfirmDialog("Unsaved Changes", "Leaving will discard the unsaved changes.", "Discard", onDiscard, onDismiss)

@Composable
fun DiscardScansDialog(onDiscard: () -> Unit, onDismiss: () -> Unit) = ConfirmDialog("Discard your scans?", body = null, "Discard", onDiscard, onDismiss)

@Composable
private fun RowScope.DialogButton(text: String, color: Color, background: Color, onClick: () -> Unit) {
    Box(
        Modifier.weight(1f).heightIn(min = 41.dp).clip(MaterialTheme.shapes.small).background(background)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = color, style = MaterialTheme.typography.titleSmall) }
}

@Composable
fun AppMenu(open: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) = DropdownMenu(open, onDismiss) {
    LimitTextScale { content() }
}

@Composable
fun AppAlertDialog(title: String, onDismiss: () -> Unit, confirmButton: @Composable () -> Unit = {}, content: @Composable () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { LimitTextScale { Text(title) } },
    text = { LimitTextScale(content) },
    confirmButton = { LimitTextScale(confirmButton) },
    dismissButton = { LimitTextScale { TextButton(onClick = onDismiss) { Text("Cancel") } } },
)

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    confirm: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    hint: String? = null,
    allowEmpty: Boolean = false,
) {
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    val valid = allowEmpty || value.text.isNotBlank()
    val submit = {
        if (valid) {
            onDismiss()
            onConfirm(value.text.trim())
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AppAlertDialog(title, onDismiss, confirmButton = { TextButton(onClick = submit, enabled = valid) { Text(confirm) } }) {
        OutlinedTextField(
            value,
            onValueChange = { value = it },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            singleLine = true,
            supportingText = hint?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
        )
    }
}

@Composable
fun RenameDocumentDialog(title: String, onRename: (String) -> Unit, onDismiss: () -> Unit) =
    TextInputDialog("Rename document", title, "Rename", onRename, onDismiss)

@Composable
fun TagsDialog(tags: List<String>, onSave: (List<String>) -> Unit, onDismiss: () -> Unit) = TextInputDialog(
    "Tags", tags.joinToString(", "), "Save", { onSave(it.split(',')) }, onDismiss,
    hint = "Separate tags with commas", allowEmpty = true,
)

@Composable
fun DeletePagesDialog(count: Int, totalCount: Int, onDelete: () -> Unit, onDismiss: () -> Unit) = ConfirmDialog(
    if (count == 1) "Delete this page?" else "Delete $count pages?",
    if (count == totalCount) "No page is left then, so the document is deleted too." else "This cannot be undone.",
    "Delete", onDelete, onDismiss,
)
