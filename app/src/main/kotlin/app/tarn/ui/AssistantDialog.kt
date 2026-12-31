package app.tarn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.tarn.R
import app.tarn.data.AssistantShortcut

/** Picks what the microphone opens. [shortcuts] is null while Android doesn't share them with Tarn. */
@Composable
fun AssistantDialog(chosen: AssistantShortcut?, shortcuts: List<AssistantShortcut>?, onChoose: (AssistantShortcut?) -> Unit, onDismiss: () -> Unit) {
    // A choice whose app is gone stays in the list, so that it is clear what is set.
    val offers = shortcuts.orEmpty().let { list ->
        if (chosen == null || list.any { it.isSameAs(chosen) }) list else list + chosen
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.assistant_opens), style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                Column(Modifier.selectableGroup()) {
                    Choice(stringResource(R.string.assistant_itself), chosen == null) { onChoose(null); onDismiss() }
                    offers.forEach { offer ->
                        Choice(stringResource(R.string.assistant_shortcut, offer.app, offer.label), chosen != null && offer.isSameAs(chosen)) {
                            onChoose(offer)
                            onDismiss()
                        }
                    }
                }
                val note = when {
                    shortcuts == null -> R.string.assistant_not_home
                    shortcuts.isEmpty() -> R.string.assistant_no_shortcuts
                    else -> R.string.assistant_shortcuts_body
                }
                Text(
                    stringResource(note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Labels follow the phone's language, so they don't count. */
private fun AssistantShortcut.isSameAs(other: AssistantShortcut) = packageName == other.packageName && id == other.id

@Composable
private fun Choice(text: String, selected: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onClick).heightIn(min = 52.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
) {
    RadioButton(selected, onClick = null)
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
}
