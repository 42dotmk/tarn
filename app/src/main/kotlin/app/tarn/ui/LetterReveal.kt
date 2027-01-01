package app.tarn.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.abs

/** Touches this close to the letters' side of the home screen, as a share of its shorter side, bring the letters up. */
const val REVEAL_SHARE = 0.3f

/** How long the letters stay after a tap. */
const val REVEAL_MILLIS = 3000L

/** The buttons and widgets that keep working inside the part of the screen that brings up the letters. */
class TouchKeepers {
    private class Place(val at: LayoutCoordinates, val slides: Boolean)
    private val places = mutableMapOf<Any, Place>()

    fun put(key: Any, at: LayoutCoordinates, slides: Boolean) { places[key] = Place(at, slides) }
    fun remove(key: Any) { places.remove(key) }

    /** What a touch at [at] does for the letters. */
    fun touch(at: Offset, within: LayoutCoordinates?): SideTouch {
        val place = places.values.find { within != null && it.at.isAttached && at in within.localBoundingBoxOf(it.at) }
        return when {
            place == null -> SideTouch.REVEALS
            place.slides -> SideTouch.REVEALS_ON_SLIDE
            else -> SideTouch.IGNORED
        }
    }
}

enum class SideTouch { IGNORED, REVEALS, /** Belongs to what is under it until the finger moves up or down. */ REVEALS_ON_SLIDE }

val LocalTouchKeepers = staticCompositionLocalOf { TouchKeepers() }

/**
 * Marks something that keeps its touches where a touch would otherwise bring up the letters.
 * With [slides] it only keeps taps, and moving up or down on it still brings up the letters.
 */
fun Modifier.keepsTouches(slides: Boolean = false): Modifier = composed {
    val keepers = LocalTouchKeepers.current
    val key = remember { Any() }
    DisposableEffect(keepers) { onDispose { keepers.remove(key) } }
    onGloballyPositioned { keepers.put(key, it, slides) }
}

/**
 * Takes the touches that [starts] doesn't ignore before anything inside sees them, or as soon as they slide. [onSlide] gets the finger's
 * height once it has clearly moved up or down, so a plain tap never jumps to a letter.
 */
fun Modifier.revealGesture(
    starts: (Offset, width: Int) -> SideTouch,
    onDown: () -> Unit,
    onSlide: (Float) -> Unit,
    onEnd: () -> Unit,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val touch = starts(down.position, size.width)
        if (touch == SideTouch.IGNORED) return@awaitEachGesture
        var taken = touch == SideTouch.REVEALS
        if (taken) {
            down.consume()
            onDown()
        }
        var sliding = false
        try {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                val up = change.changedToUpIgnoreConsumed()
                if (taken) change.consume()
                if (up) break
                if (abs(change.position.y - down.position.y) > viewConfiguration.touchSlop) sliding = true
                if (sliding && !taken) {
                    taken = true
                    change.consume()
                    onDown()
                }
                if (sliding) onSlide(change.position.y)
            }
        } finally {
            if (taken) onEnd()
        }
    }
}
