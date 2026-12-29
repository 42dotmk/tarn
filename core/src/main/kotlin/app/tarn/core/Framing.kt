package app.tarn.core

/** The part of a picture that shows, as shares of its width and height. */
data class Frame(val left: Float, val top: Float, val width: Float, val height: Float)

/** How a picture is laid out on the screen. */
data class Framing(
    /** Bends the picture to the screen's shape instead of cropping it. */
    val stretch: Boolean = false,
    /** In percent; 100 just covers the screen. */
    val zoom: Int = 100,
    /** Which part shows where the picture is larger than the screen, from 0 (left, top) to 1 (right, bottom). */
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    /** Swaps left and right. */
    val mirror: Boolean = false,
) {
    /** What shows of a picture with this aspect ratio (width over height), before any mirroring. */
    fun frame(pictureAspect: Float, screenAspect: Float): Frame {
        val scale = 100f / zoom
        val width = scale * if (stretch) 1f else minOf(1f, screenAspect / pictureAspect)
        val height = scale * if (stretch) 1f else minOf(1f, pictureAspect / screenAspect)
        return Frame((1 - width) * x, (1 - height) * y, width, height)
    }

    /** Moves the picture along with a finger that went [dx] and [dy], as shares of the screen. */
    fun dragged(dx: Float, dy: Float, pictureAspect: Float, screenAspect: Float): Framing {
        val frame = frame(pictureAspect, screenAspect)
        fun moved(at: Float, by: Float, shown: Float) = if (1 - shown < 0.001f) at else (at - by * shown / (1 - shown)).coerceIn(0f, 1f)
        return copy(x = moved(x, if (mirror) -dx else dx, frame.width), y = moved(y, dy, frame.height))
    }

    companion object {
        val ZOOMS = 100..300
    }
}
