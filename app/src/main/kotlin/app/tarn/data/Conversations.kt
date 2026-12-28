package app.tarn.data

import android.app.Activity
import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.core.app.NotificationCompat

/** One message; [sender] is null for the user's own. */
data class Message(val sender: String?, val text: String)

/** The reply action an app put on its notification. */
class ReplyAction(val send: PendingIntent, val inputs: Array<RemoteInput>)

/** One notification with something to read. [key] stays the same while the app updates it. */
data class Conversation(
    val key: String,
    val title: String,
    val messages: List<Message>,
    /** Null when the app offers no typed reply. */
    val reply: ReplyAction?,
)

private const val MOST_MESSAGES = 6

/** Null when the notification has no text to show. */
fun conversationOf(key: String, notification: Notification): Conversation? {
    val extras = notification.extras
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
    val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
    val chat = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
    val messages = chat?.messages.orEmpty().mapNotNull { message ->
        message.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { Message(message.person?.name?.toString(), it) }
    }.takeLast(MOST_MESSAGES).ifEmpty { if (text.isEmpty()) emptyList() else listOf(Message(title, text)) }
    val name = chat?.conversationTitle?.toString()?.trim().orEmpty().ifEmpty { title }
    if (name.isEmpty() && messages.isEmpty()) return null
    return Conversation(key, name, messages, replyOf(notification))
}

private fun replyOf(notification: Notification): ReplyAction? {
    // Some apps put the reply only among the actions meant for watches.
    val actions = notification.actions.orEmpty().toList() + Notification.WearableExtender(notification).actions
    val typed = actions.filter { action -> action.actionIntent != null && action.remoteInputs.orEmpty().any { it.allowFreeFormInput } }
    val action = typed.firstOrNull { Build.VERSION.SDK_INT >= 28 && it.semanticAction == Notification.Action.SEMANTIC_ACTION_REPLY }
        ?: typed.firstOrNull()
        ?: return null
    return ReplyAction(action.actionIntent, action.remoteInputs)
}

/**
 * Hands [text] to the app that owns the conversation, as the notification shade does. That app does
 * the sending. False if it no longer accepts a reply. Only call this for text the user chose to send.
 */
fun sendReply(context: Context, action: ReplyAction, text: String): Boolean {
    val results = Bundle()
    action.inputs.filter { it.allowFreeFormInput }.forEach { results.putCharSequence(it.resultKey, text) }
    val answer = Intent().addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
    RemoteInput.addResultsToIntent(action.inputs, answer, results)
    if (Build.VERSION.SDK_INT >= 28) RemoteInput.setResultsSource(answer, RemoteInput.SOURCE_FREE_FORM_INPUT)
    return try {
        action.send.send(context, Activity.RESULT_OK, answer)
        true
    } catch (e: PendingIntent.CanceledException) {
        Log.w("Tarn", "The app no longer accepts this reply", e)
        false
    }
}
