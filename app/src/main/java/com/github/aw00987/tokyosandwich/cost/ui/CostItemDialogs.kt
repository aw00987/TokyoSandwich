package com.github.aw00987.tokyosandwich.cost.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.github.aw00987.tokyosandwich.R
import com.github.aw00987.tokyosandwich.core.data.ledger.CostItem
import com.github.aw00987.tokyosandwich.core.data.ledger.ItemKind

/** Confirms a deletion, or says why the item cannot be deleted yet. */
@Composable
internal fun DeletionDialog(pending: PendingDeletion, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val check = pending.check
    if (!check.allowed) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text(
                    stringResource(
                        R.string.cost_delete_blocked_title,
                        itemTitle(pending.item)
                    )
                )
            },
            text = {
                Text(
                    if (check.kind == ItemKind.Cost) stringResource(
                        R.string.cost_delete_blocked_bills,
                        check.bills
                    )
                    else stringResource(R.string.cost_delete_blocked_costs, check.costs)
                )
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cost_ok)) } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cost_delete_title, itemTitle(pending.item))) },
        text = {
            Text(
                if (check.sets == 0) stringResource(R.string.cost_delete_plain)
                else stringResource(R.string.cost_delete_with_sets, check.sets)
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    stringResource(R.string.cost_delete_item),
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cost_cancel)) } },
    )
}

/** Edits one text of the open item: its name (one line, not blank) or its note (any number of lines). */
@Composable
internal fun TextEditDialog(
    heading: String,
    initial: String,
    singleLine: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, selection = TextRange(initial.length)))
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(heading) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = singleLine,
                minLines = if (singleLine) 1 else 5,
                maxLines = if (singleLine) 1 else 12,
                keyboardOptions = KeyboardOptions(imeAction = if (singleLine) ImeAction.Done else ImeAction.Default),
                keyboardActions = KeyboardActions(onDone = { if (text.text.isNotBlank()) onSave(text.text) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(text.text) },
                enabled = !singleLine || text.text.isNotBlank()
            ) {
                Text(stringResource(R.string.cost_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cost_cancel)) } },
    )
}

/** Changes the open item's name (one line, not blank) and its icon (the button at the start of the name). */
@Composable
internal fun ItemEditDialog(
    item: CostItem,
    /** The sibling whose name clashes with the one typed (null: the name as it was), or null. */
    clash: (title: String?) -> CostItem?,
    onDismiss: () -> Unit,
    /** [title] is null when the name was left as it was, so an item with the app's own name keeps following the language. */
    onSave: (title: String?, icon: String?) -> Unit,
) {
    val shownTitle = itemTitle(item)
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(shownTitle, selection = TextRange(shownTitle.length)))
    }
    // An icon the app no longer knows shows, and is saved, as the default.
    var icon by rememberSaveable { mutableStateOf(ItemIcon.of(item.icon)?.key) }
    val newTitle = text.text.takeIf { it.trim() != shownTitle }
    val clashing = clash(newTitle)?.takeIf { newTitle != null }
    val canSave = text.text.isNotBlank() && clashing == null
    val save = { onSave(newTitle, icon) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cost_rename)) },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconChoiceButton(icon, defaultItemIcon(item.kind, item.provider)) { icon = it }
                Spacer(Modifier.width(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (canSave) save() }),
                    isError = clashing != null,
                    supportingText = clashing?.let {
                        { Text(stringResource(R.string.cost_name_taken, itemTitle(it))) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focus),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = save, enabled = canSave) {
                Text(stringResource(R.string.cost_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cost_cancel)) } },
    )
}

/** Icon, name and note of a new cost or set. A new set is empty. */
@Composable
internal fun NewItemDialog(
    kind: ItemKind,
    /** The item of the level whose name clashes with the one typed, or null. */
    clash: (title: String) -> CostItem?,
    onDismiss: () -> Unit,
    onSave: (title: String, note: String, icon: String?) -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var icon by rememberSaveable { mutableStateOf<String?>(null) }
    val clashing = title.takeIf { it.isNotBlank() }?.let(clash)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (kind == ItemKind.Set) R.string.cost_add_set else R.string.cost_add_cost))
        },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconChoiceButton(icon, defaultItemIcon(kind, provider = null)) { icon = it }
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.cost_item_title)) },
                        isError = clashing != null,
                        supportingText = clashing?.let {
                            { Text(stringResource(R.string.cost_name_taken, itemTitle(it))) }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focus),
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.cost_item_note)) },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title, note, icon) },
                enabled = title.isNotBlank() && clashing == null,
            ) {
                Text(stringResource(R.string.cost_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cost_cancel)) } },
    )
}
