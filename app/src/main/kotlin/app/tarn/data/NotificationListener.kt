package app.tarn.data

import android.app.Notification
import android.content.Context
import android.os.UserManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What one app has waiting: its newest notification in short, and all of them in full. Held in memory only. */
data class Preview(val title: String, val text: String, val conversations: List<Conversation> = emptyList()) {
    val canReply get() = conversations.any { it.reply != null }
}

/** Keeps [previews] in step with the notification shade, once the user has granted access. */
class NotificationListener : NotificationListenerService() {
    override fun onListenerConnected() = refresh()
    override fun onNotificationPosted(sbn: StatusBarNotification) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification) = refresh()

    override fun onListenerDisconnected() {
        state.value = emptyMap()
    }

    private fun refresh() {
        // The system can drop the connection between the callback and this call.
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val users = getSystemService(UserManager::class.java)
        state.value = active
            .filter { it.isClearable && it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
            .groupBy { previewKey(it.packageName, users.getSerialNumberForUser(it.user)) }
            .mapNotNull { (key, items) ->
                val conversations = items.sortedByDescending { it.postTime }.mapNotNull { conversationOf(it.key, it.notification) }
                val newest = conversations.firstOrNull() ?: return@mapNotNull null
                key to Preview(newest.title, newest.messages.lastOrNull()?.text.orEmpty(), conversations)
            }
            .toMap()
    }

    companion object {
        private val state = MutableStateFlow<Map<String, Preview>>(emptyMap())
        val previews: StateFlow<Map<String, Preview>> = state.asStateFlow()

        fun previewKey(packageName: String, userSerial: Long) = "$packageName#$userSerial"

        fun isAllowed(context: Context) =
            context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    }
}
