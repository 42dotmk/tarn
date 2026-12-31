@file:OptIn(ExperimentalMaterial3Api::class)

package app.tarn.ui

import android.content.pm.ShortcutInfo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.tarn.R
import app.tarn.core.AppEntry
import app.tarn.data.Conversation
import app.tarn.data.Settings

interface AppActions {
    fun shortcuts(app: AppEntry): List<ShortcutInfo>
    fun openShortcut(app: AppEntry, shortcut: ShortcutInfo)
    fun toggleFavourite(app: AppEntry)
    fun toggleHidden(app: AppEntry)
    fun toggleInColour(app: AppEntry)
    /** Removes these from the phone's notifications. The app keeps its messages. */
    fun clear(conversations: List<Conversation>)
    fun close(apps: List<AppEntry>)
    fun rename(app: AppEntry, label: String)
    fun openInfo(app: AppEntry)
    fun uninstall(app: AppEntry)
}

@Composable
fun AppSheet(app: AppEntry, settings: Settings, actions: AppActions, isOpen: Boolean, messages: List<Conversation>, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        AppSheetContent(app, settings, actions, isOpen, messages, onDismiss)
    }
}

@Composable
fun AppSheetContent(app: AppEntry, settings: Settings, actions: AppActions, isOpen: Boolean, messages: List<Conversation>, onDismiss: () -> Unit) {
    var renaming by remember { mutableStateOf(false) }
    val shortcuts = remember(app.key) { actions.shortcuts(app) }
    fun then(action: () -> Unit): () -> Unit = { action(); onDismiss() }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Row(
            Modifier.padding(start = 28.dp, end = 28.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AppIconImage(app, settings, 44.dp)
            Text(app.label, style = MaterialTheme.typography.headlineSmall)
        }
        if (shortcuts.isNotEmpty()) {
            shortcuts.forEach { shortcut ->
                val label = (shortcut.shortLabel ?: shortcut.longLabel)?.toString().orEmpty()
                if (label.isNotBlank()) Action(label, then { actions.openShortcut(app, shortcut) })
            }
            HorizontalDivider(Modifier.padding(horizontal = 28.dp, vertical = 8.dp))
        }
        if (messages.isNotEmpty()) Action(clearLabel(messages.size), then { actions.clear(messages) })
        if (isOpen) Action(stringResource(R.string.action_close), then { actions.close(listOf(app)) })
        val favourite = app.key in settings.favourites
        Action(
            stringResource(if (favourite) R.string.action_remove_favourite else R.string.action_add_favourite),
            then { actions.toggleFavourite(app) },
        )
        Action(stringResource(R.string.action_rename), { renaming = true })
        Action(
            stringResource(if (app.key in settings.hidden) R.string.action_unhide else R.string.action_hide),
            then { actions.toggleHidden(app) },
        )
        if (settings.greyPhone || settings.focuses.any { it.grey }) Action(
            stringResource(if (app.key in settings.inColour) R.string.action_in_grey else R.string.action_in_colour),
            then { actions.toggleInColour(app) },
        )
        Action(stringResource(R.string.action_info), then { actions.openInfo(app) })
        Action(stringResource(R.string.action_uninstall), then { actions.uninstall(app) })
    }

    if (renaming) {
        var name by remember { mutableStateOf(app.label) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(stringResource(R.string.rename_title, app.systemLabel), style = MaterialTheme.typography.headlineSmall) },
            text = {
                OutlinedTextField(
                    name,
                    { name = it },
                    singleLine = true,
                    supportingText = { Text(stringResource(R.string.rename_hint)) },
                )
            },
            confirmButton = {
                TextButton(then { actions.rename(app, name.takeIf { it.trim() != app.systemLabel }.orEmpty()) }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = { TextButton({ renaming = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Action(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 28.dp, vertical = 14.dp),
    )
}
