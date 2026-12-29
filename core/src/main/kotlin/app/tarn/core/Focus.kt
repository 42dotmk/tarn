package app.tarn.core

import java.time.LocalDateTime

enum class FocusId { WORK, NIGHT }

/** A time when only the chosen [apps] show. [from] and [to] are minutes after midnight. */
data class Focus(
    val id: FocusId,
    val apps: List<String> = emptyList(),
    /** Whether it starts and ends by itself. */
    val scheduled: Boolean = false,
    /** The days it starts on, 1 for Monday to 7 for Sunday. */
    val days: Set<Int> = (1..7).toSet(),
    val from: Int,
    val to: Int,
    /** Shows the whole phone in greys while it is on. */
    val grey: Boolean = false,
) {
    /** When the scheduled time around [now] ends, or null outside of it. A time past midnight belongs to the day it starts on. */
    fun endsAt(now: LocalDateTime): LocalDateTime? {
        if (!scheduled) return null
        return listOf(now.toLocalDate(), now.toLocalDate().minusDays(1))
            .filter { it.dayOfWeek.value in days }
            .map { day ->
                val start = day.atStartOfDay().plusMinutes(from.toLong())
                val end = day.plusDays(if (to <= from) 1 else 0).atStartOfDay().plusMinutes(to.toLong())
                start to end
            }
            .firstOrNull { (start, end) -> now >= start && now < end }
            ?.second
    }

    companion object {
        val DEFAULTS = listOf(
            Focus(FocusId.WORK, days = (1..5).toSet(), from = 9 * 60, to = 17 * 60),
            Focus(FocusId.NIGHT, from = 22 * 60, to = 7 * 60),
        )
    }
}

/** A scheduled focus the user ended early. It stays off until its time is over. */
data class FocusPause(val id: FocusId, val until: LocalDateTime)

/** The focus that applies at [now]. One switched [on] by hand wins and stays until it is switched off. */
fun activeFocus(all: List<Focus>, on: FocusId?, pause: FocusPause?, now: LocalDateTime): Focus? =
    all.find { it.id == on }
        ?: all.find { it.endsAt(now) != null && (pause == null || pause.id != it.id || now >= pause.until) }
