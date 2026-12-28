package app.tarn.core

fun List<String>.toggled(key: String): List<String> = if (key in this) this - key else this + key

/**
 * Moves [key] one step among the favourites that are [visible]. Favourites whose app is missing
 * for now (an update, a paused work profile) stay saved and are stepped over.
 */
fun List<String>.movedBy(key: String, step: Int, visible: Set<String>): List<String> {
    val shown = filter { it in visible }
    val from = shown.indexOf(key)
    val other = shown.getOrNull(from + step)
    if (from < 0 || other == null) return this
    return map { if (it == key) other else if (it == other) key else it }
}
