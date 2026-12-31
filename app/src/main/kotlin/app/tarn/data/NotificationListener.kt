package app.tarn.data

import android.app.Notification
import android.content.Context
import android.os.UserManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What one app has waiting: its newest notification in short, and all of them in full. Held in memory only. */
data class Preview(val title: String, val text: String, val conversations: List<Conversation> = emptyList()) {
    val canReply get() = conversations.any { it.reply != null }
}

/** Keeps [previews] in step with the notification shade, once the user has granted access. */
class NotificationListener : NotificationListenerService() {
    override fun onListenerConnected() {
        connected = this
        refresh()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification) = refresh()

    override fun onListenerDisconnected() {
        connected = null
        state.value = emptyMap()
    }

    private fun refresh() {
        // Access can also be granted in Android's settings, without having read what Tarn does with it.
        if (!hasAgreed(this)) return
        // The system can drop the connection between the callback and this call.
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val users = getSystemService(UserManager::class.java)
        state.value = active
            .filter { it.isClearable && !it.isGroupSummary }
            .groupBy { previewKey(it.packageName, users.getSerialNumberForUser(it.user)) }
            .mapNotNull { (key, items) ->
                val conversations = items.sortedByDescending { it.postTime }.mapNotNull { conversationOf(it.key, it.notification) }
                val newest = conversations.firstOrNull() ?: return@mapNotNull null
                key to Preview(newest.title, newest.messages.lastOrNull()?.text.orEmpty(), conversations)
            }
            .toMap()
    }

    private fun dismiss(keys: Set<String>) {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val (going, staying) = active.partition { it.key in keys && it.isClearable }
        // Without its last message, a group would leave an empty heading behind in the notification shade.
        val groups = going.map { it.groupKey } - staying.filterNot { it.isGroupSummary }.map { it.groupKey }.toSet()
        val headings = staying.filter { it.isGroupSummary && it.isClearable && it.groupKey in groups }
        (going + headings).forEach { cancelNotification(it.key) }
    }

    private val StatusBarNotification.isGroupSummary get() = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0

    companion object {
        private val state = MutableStateFlow<Map<String, Preview>>(emptyMap())
        val previews: StateFlow<Map<String, Preview>> = state.asStateFlow()

        fun previewKey(packageName: String, userSerial: Long) = "$packageName#$userSerial"

        private var connected: NotificationListener? = null

        private fun choices(context: Context) = context.getSharedPreferences("previews", Context.MODE_PRIVATE)
        private fun hasAgreed(context: Context) = choices(context).getBoolean("agreed", false)

        /** Call when the user agrees to Tarn reading notifications. Nothing is read before that. */
        fun agree(context: Context) {
            choices(context).edit { putBoolean("agreed", true) }
            connected?.refresh()
        }

        /** Removes these from the phone's notifications, as swiping them away there does. The app keeps its messages. */
        fun clear(conversations: List<Conversation>) {
            // The system can drop the connection at any moment; the previews then go away by themselves.
            runCatching { connected?.dismiss(conversations.map { it.key }.toSet()) }
        }

        /** Whether the user has agreed in Tarn and granted the access in Android's settings. */
        fun isAllowed(context: Context) =
            hasAgreed(context) && context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
    }
}
