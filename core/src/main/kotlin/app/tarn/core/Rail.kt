package app.tarn.core

import kotlin.math.exp

/** The rail slot under [y]. Positions past either end hold on to the nearest slot. */
fun railIndexAt(y: Float, railHeight: Float, count: Int): Int {
    if (count <= 0) return -1
    if (railHeight <= 0f) return 0
    return (y / railHeight * count).toInt().coerceIn(0, count - 1)
}

/** 1 at the finger, falling smoothly to 0 a few slots away. */
fun railInfluence(slotCentre: Float, finger: Float, spread: Float): Float {
    if (spread <= 0f) return 0f
    val d = (slotCentre - finger) / spread
    return exp(-d * d)
}

/**
 * Where the top of a letter's group should sit so it opens beside the thumb.
 * A group that would run off the bottom moves up, but never above [minTop].
 */
fun groupTop(thumbY: Float, groupHeight: Float, viewportBottom: Float, minTop: Float): Float =
    minOf(thumbY, viewportBottom - groupHeight).coerceAtLeast(minTop)
