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

/**
 * Puts the favourites now on screen into [order]. Ones whose app is missing for now keep their place.
 * If the favourites changed in the meantime, the order no longer fits and nothing moves.
 */
fun List<String>.reorderedAs(order: List<String>): List<String> {
    val shown = order.toSet()
    if (shown.size != order.size || count { it in shown } != order.size) return this
    val next = order.iterator()
    return map { if (it in shown) next.next() else it }
}

/** Where a dragged row would land, and how far it still is from resting exactly there. */
data class Drop(val index: Int, val rest: Float)

/** Follows a row dragged by [distance] from [from]. It takes a neighbour's place once halfway across it. */
fun dropFor(heights: List<Float>, from: Int, distance: Float): Drop {
    var index = from
    var rest = distance
    while (index < heights.lastIndex && rest > heights[index + 1] / 2) rest -= heights[++index]
    while (index > 0 && rest < -heights[index - 1] / 2) rest += heights[--index]
    return Drop(index, rest)
}

fun <T> List<T>.withMoved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }
