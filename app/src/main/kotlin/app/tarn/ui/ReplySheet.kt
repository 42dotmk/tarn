@file:OptIn(ExperimentalMaterial3Api::class)

package app.tarn.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tarn.R
import app.tarn.core.AppEntry
import app.tarn.data.Conversation

@Composable
fun ReplySheet(
    app: AppEntry,
    conversations: List<Conversation>,
    drafts: MutableMap<String, String>,
    onSend: (Conversation, String) -> Boolean,
    onClear: (Conversation) -> Unit,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    ) {
        ReplyContent(app, conversations, drafts, onSend, onClear, onOpen, onDismiss)
    }
}

/**
 * Shows an app's conversations and takes a reply to one of them. The chosen conversation never changes
 * by itself, even when a newer message arrives, so a reply can't go to someone else. Each has its own draft.
 */
@Composable
private fun ReplyContent(
    app: AppEntry,
    conversations: List<Conversation>,
    drafts: MutableMap<String, String>,
    onSend: (Conversation, String) -> Boolean,
    onClear: (Conversation) -> Unit,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    var chosen by remember { mutableStateOf(conversations.firstOrNull { it.reply != null } ?: conversations.firstOrNull()) }
    val live = conversations.find { it.key == chosen?.key }
    // Keeps the last known text on screen if the notification goes away while the user is typing.
    SideEffect { if (live != null) chosen = live }
    val shown = live ?: chosen ?: return
    val draft = drafts[shown.key].orEmpty()
    val canSend = live?.reply != null && draft.isNotBlank()

    fun send() {
        if (live != null && canSend && onSend(live, draft.trim())) {
            drafts.remove(live.key)
            onDismiss()
        }
    }

    fun clear() {
        if (live == null) return
        onClear(live)
        val next = conversations.firstOrNull { it.key != live.key }
        if (next == null) onDismiss() else chosen = next
    }

    Column(Modifier.imePadding().padding(bottom = 16.dp)) {
        Row(Modifier.padding(start = 28.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(shown.title.ifEmpty { app.label }, style = type.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(app.label, style = type.bodyMedium, color = colors.onSurfaceVariant)
            }
            if (live != null) {
                val clear = clearLabel(1)
                TextButton(::clear, Modifier.semantics { contentDescription = clear }) {
                    Text(stringResource(R.string.reply_clear), style = type.labelLarge)
                }
            }
            TextButton(onOpen) { Text(stringResource(R.string.reply_open_app), style = type.labelLarge) }
        }
        if (conversations.count { it.key != shown.key } > 0) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                conversations.forEach { other ->
                    FilterChip(
                        selected = other.key == shown.key,
                        onClick = { chosen = other },
                        label = { Text(other.title.ifEmpty { app.label }, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.primary, selectedLabelColor = colors.onPrimary),
                    )
                }
            }
        }
        Column(
            Modifier.weight(1f, fill = false).heightIn(max = 260.dp).verticalScroll(rememberScrollState(), reverseScrolling = true)
                .padding(horizontal = 28.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // In a chat where only the other person has written, the title already says who.
            val named = shown.messages.any { it.sender != shown.title }
            shown.messages.forEachIndexed { i, message ->
                val sender = message.sender ?: stringResource(R.string.reply_you)
                Column {
                    if (named && (i == 0 || shown.messages[i - 1].sender != message.sender)) {
                        Text(sender, style = type.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.onSurfaceVariant)
                    }
                    Text(message.text, style = type.bodyLarge)
                }
            }
        }
        if (live == null || live.reply == null) {
            Text(
                stringResource(if (live == null) R.string.reply_gone else R.string.reply_none, app.label),
                style = type.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 4.dp),
            )
        }
        if (live?.reply != null || draft.isNotEmpty()) {
            Row(Modifier.padding(start = 28.dp, end = 16.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { drafts[shown.key] = it },
                    modifier = Modifier.weight(1f),
                    textStyle = type.bodyLarge,
                    placeholder = { Text(stringResource(R.string.reply_hint), style = type.bodyLarge) },
                    maxLines = 4,
                    shape = MaterialTheme.shapes.extraLarge,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                )
                IconButton(::send, enabled = canSend, modifier = Modifier.padding(start = 4.dp)) {
                    Icon(painterResource(R.drawable.ic_send), stringResource(R.string.reply_send))
                }
            }
        }
    }
}
