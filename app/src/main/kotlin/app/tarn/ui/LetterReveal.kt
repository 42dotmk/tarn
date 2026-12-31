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
    val places = mutableMapOf<Any, LayoutCoordinates>()

    fun holds(at: Offset, within: LayoutCoordinates?): Boolean =
        within != null && places.values.any { it.isAttached && at in within.localBoundingBoxOf(it) }
}

val LocalTouchKeepers = staticCompositionLocalOf { TouchKeepers() }

/** Marks something that keeps its touches where a touch would otherwise bring up the letters. */
fun Modifier.keepsTouches(): Modifier = composed {
    val keepers = LocalTouchKeepers.current
    val key = remember { Any() }
    DisposableEffect(keepers) { onDispose { keepers.places.remove(key) } }
    onGloballyPositioned { keepers.places[key] = it }
}

/**
 * Takes the touches that [starts] accepts before anything inside sees them. [onSlide] gets the finger's
 * height once it has clearly moved up or down, so a plain tap never jumps to a letter.
 */
fun Modifier.revealGesture(
    starts: (Offset, width: Int) -> Boolean,
    onDown: () -> Unit,
    onSlide: (Float) -> Unit,
    onEnd: () -> Unit,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!starts(down.position, size.width)) return@awaitEachGesture
        down.consume()
        onDown()
        var sliding = false
        try {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                val up = change.changedToUpIgnoreConsumed()
                change.consume()
                if (up) break
                if (abs(change.position.y - down.position.y) > viewConfiguration.touchSlop) sliding = true
                if (sliding) onSlide(change.position.y)
            }
        } finally {
            onEnd()
        }
    }
}
