package app.tarn.core

import kotlin.math.roundToInt

/** Blurs [pixels] (opaque ARGB, [width] by [height]) in place. Three box passes come close to a Gaussian. */
fun boxBlur(pixels: IntArray, width: Int, height: Int, radius: Int) {
    val line = IntArray(maxOf(width, height))
    fun pass(start: Int, step: Int, length: Int) {
        for (i in 0 until length) line[i] = pixels[start + i * step]
        val span = 2 * radius + 1
        var r = 0
        var g = 0
        var b = 0
        fun add(at: Int, sign: Int) {
            // Edge pixels repeat, so the picture doesn't darken towards its borders.
            val p = line[at.coerceIn(0, length - 1)]
            r += sign * (p shr 16 and 0xFF)
            g += sign * (p shr 8 and 0xFF)
            b += sign * (p and 0xFF)
        }
        for (i in -radius..radius) add(i, 1)
        for (i in 0 until length) {
            pixels[start + i * step] =
                (0xFF shl 24) or ((r + radius) / span shl 16) or ((g + radius) / span shl 8) or ((b + radius) / span)
            add(i + radius + 1, 1)
            add(i - radius, -1)
        }
    }
    repeat(3) {
        for (y in 0 until height) pass(y * width, 1, width)
        for (x in 0 until width) pass(x, width, height)
    }
}

/** How to blur a picture: shrink it to [side] on its longer side, then blur by [radius]. */
data class BlurPlan(val side: Int, val radius: Int)

/**
 * A blur of [percent] strength. Strong blurs work on a tiny copy, which costs next to nothing and still
 * looks smooth when stretched back up. Weak ones need a larger copy to keep some detail.
 */
fun blurPlan(percent: Int): BlurPlan {
    val spread = percent * 0.0006f // as a share of the picture's longer side
    val side = (5.5f / spread).toInt().coerceIn(1, 800)
    return BlurPlan(side, (side * spread - 0.5f).roundToInt().coerceAtLeast(1))
}

/** The brightness of a picture on a coarse [side] by [side] grid, whatever the picture's [aspect] (width over height). */
class GreyGrid(private val values: FloatArray, private val side: Int, val aspect: Float) {
    /**
     * The darkest and brightest areas between [from] and [to] across a screen that shows the picture
     * as [framing] says. The outermost [skip] share is ignored as specks too small to matter.
     */
    fun range(screenAspect: Float, from: Float = 0f, to: Float = 1f, skip: Float = 0.01f, framing: Framing = Framing()): Pair<Float, Float> {
        val frame = framing.frame(aspect, screenAspect)
        val (start, end) = if (framing.mirror) 1 - to to 1 - from else from to to
        fun cells(edge: Float, share: Float, start: Float, end: Float): IntRange {
            val first = ((edge + start * share) * side).toInt().coerceIn(0, side - 1)
            return first..((edge + end * share) * side).toInt().coerceIn(first, side - 1)
        }
        val seen = cells(frame.top, frame.height, 0f, 1f).flatMap { y -> cells(frame.left, frame.width, start, end).map { x -> values[y * side + x] } }.sorted()
        val ignored = (seen.size * skip).toInt()
        return seen[ignored] to seen[seen.lastIndex - ignored]
    }
}
