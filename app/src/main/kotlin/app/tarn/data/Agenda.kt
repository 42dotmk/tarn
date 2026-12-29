package app.tarn.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.provider.CalendarContract.Instances
import android.util.Log
import app.tarn.core.CalendarEvent
import app.tarn.core.EVENTS_AHEAD
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** What the phone's calendar holds for the coming day. Kept in memory only. */
class Agenda(private val context: Context) {
    private val state = MutableStateFlow(emptyList<CalendarEvent>())
    val events: StateFlow<List<CalendarEvent>> = state.asStateFlow()

    val allowed get() = context.has(Manifest.permission.READ_CALENDAR)

    suspend fun refresh(wanted: Boolean) {
        state.value = if (wanted && allowed) withContext(Dispatchers.IO) { read(System.currentTimeMillis()) } else emptyList()
    }

    private fun read(now: Long): List<CalendarEvent> = runCatching {
        val range = Instances.CONTENT_URI.buildUpon()
            .also { ContentUris.appendId(it, now) }
            .also { ContentUris.appendId(it, now + EVENTS_AHEAD) }
            .build()
        val columns = arrayOf(
            Instances.EVENT_ID, Instances.TITLE, Instances.BEGIN, Instances.END,
            Instances.ALL_DAY, Instances.SELF_ATTENDEE_STATUS, Instances.STATUS,
        )
        val found = mutableListOf<CalendarEvent>()
        context.contentResolver.query(range, columns, "${Instances.VISIBLE} = 1", null, null)?.use { row ->
            while (row.moveToNext()) {
                val declined = row.getInt(5) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED
                val cancelled = !row.isNull(6) && row.getInt(6) == CalendarContract.Events.STATUS_CANCELED
                if (row.getInt(4) == 0 && !declined && !cancelled) {
                    found += CalendarEvent(row.getLong(0), row.getString(1).orEmpty().trim(), row.getLong(2), row.getLong(3))
                }
            }
        }
        found
    }.onFailure { Log.w("Tarn", "Could not read the calendar", it) }.getOrDefault(emptyList())

    companion object {
        fun show(event: CalendarEvent): Intent =
            Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.id))
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.begin)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end)
    }
}

internal fun Context.has(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

/** Whether this build asks for [permission] at all. A build can leave one out in its manifest, and its setting goes too. */
internal fun Context.declares(permission: String): Boolean =
    packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().contains(permission)
