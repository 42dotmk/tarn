package app.tarn.core

import java.time.LocalDateTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FocusTest {
    private val work = Focus.DEFAULTS[0].copy(scheduled = true)
    private val night = Focus.DEFAULTS[1].copy(scheduled = true)

    /** 28 December 2026 is a Monday. */
    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, day, hour, minute)

    @Test fun `starts and ends on its days`() {
        assertNull(work.endsAt(at(28, 8, 59)))
        assertEquals(at(28, 17), work.endsAt(at(28, 9)))
        assertNull(work.endsAt(at(28, 17)))
        assertNull(work.endsAt(at(27, 12)))
        assertNull(work.copy(scheduled = false).endsAt(at(28, 12)))
    }

    @Test fun `a night belongs to the day it starts on`() {
        val sundays = night.copy(days = setOf(7))
        assertEquals(at(28, 7), sundays.endsAt(at(27, 23)))
        assertEquals(at(28, 7), sundays.endsAt(at(28, 6, 59)))
        assertNull(sundays.endsAt(at(28, 7)))
        assertNull(sundays.endsAt(at(28, 23)))
        assertNull(sundays.endsAt(at(27, 6)))
    }

    @Test fun `one switched on by hand wins and a pause ends with the scheduled time`() {
        val all = listOf(work, night)
        assertEquals(FocusId.WORK, activeFocus(all, null, null, at(28, 12))?.id)
        assertEquals(FocusId.NIGHT, activeFocus(all, FocusId.NIGHT, null, at(28, 12))?.id)
        val pause = FocusPause(FocusId.WORK, at(28, 17))
        assertNull(activeFocus(all, null, pause, at(28, 16)))
        assertEquals(FocusId.NIGHT, activeFocus(all, null, pause, at(28, 22))?.id)
        assertEquals(FocusId.WORK, activeFocus(all, null, pause, at(29, 9))?.id)
    }
}

class EventsTest {
    private val minute = 60_000L
    private fun event(id: Long, begin: Long, end: Long = begin + 30) = CalendarEvent(id, "$id", begin * minute, end * minute)

    @Test fun `shows the next one and one that just began`() {
        val events = listOf(event(1, 100), event(2, 60), event(3, 40, 200))
        assertEquals(2L, nextEvent(events, 50 * minute)?.id)
        assertEquals(3L, nextEvent(events, 45 * minute)?.id)
        assertEquals(2L, nextEvent(events, 65 * minute)?.id)
        assertEquals(1L, nextEvent(events, 70 * minute)?.id)
        assertNull(nextEvent(listOf(event(1, 3000)), 0))
        assertNull(nextEvent(listOf(event(1, 50, 52)), 53 * minute))
    }
}

class PeopleTest {
    private val people = listOf("Marko Petrov", "Ana Marić", "Mara", "Petar").mapIndexed { i, name -> Person(i.toLong(), "", name, "1") }

    @Test fun `finds people by any part of their name`() {
        fun names(query: String) = searchPeople(people, query, locale = Locale.ENGLISH).map { it.name }
        assertEquals(listOf("Mara", "Marko Petrov", "Ana Marić"), names("mar"))
        assertEquals(listOf("Ana Marić"), names("maric"))
        assertEquals(emptyList<String>(), names("m"))
        assertEquals(emptyList<String>(), names("mkp"))
    }
}
