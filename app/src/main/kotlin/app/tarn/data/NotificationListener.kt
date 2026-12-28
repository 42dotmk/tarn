package app.tarn.data

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.os.UserManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The newest notification of one app. Held in memory only. */
data class Preview(val title: String, val text: String, val count: Int, val open: PendingIntent?)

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
                val newest = items.maxBy { it.postTime }
                val extras = newest.notification.extras
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
                if (title.isEmpty() && text.isEmpty()) null
                else key to Preview(title, text, items.size, newest.notification.contentIntent)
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
