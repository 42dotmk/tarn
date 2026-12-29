package app.tarn.core

/** One appointment in the phone's calendar. Times are in milliseconds since 1970. */
data class CalendarEvent(val id: Long, val title: String, val begin: Long, val end: Long)

const val EVENTS_AHEAD = 24 * 60 * 60 * 1000L
private const val JUST_STARTED = 10 * 60 * 1000L

/** The appointment to show: the next one within a day, or one that began in the last ten minutes. */
fun nextEvent(events: List<CalendarEvent>, now: Long): CalendarEvent? = events
    .filter { it.begin > now - JUST_STARTED && it.begin <= now + EVENTS_AHEAD && it.end > now }
    .minWithOrNull(compareBy({ it.begin }, { it.end }, { it.id }))
