package app.tarn.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

private val PullDistance = 96.dp

/**
 * Runs [onPull] when a list that already rests at its end is pulled up hard and let go. A swipe that
 * scrolls the list to its end never counts, however far it goes on.
 */
fun Modifier.onPullUp(scroll: ScrollState, onPull: () -> Unit): Modifier = composed {
    val view = LocalView.current
    val needed = with(LocalDensity.current) { PullDistance.toPx() }
    val pull by rememberUpdatedState(onPull)
    val connection = remember(scroll, needed) {
        object : NestedScrollConnection {
            private var began = false
            private var fromEnd = false
            private var pulled = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && !began) {
                    began = true
                    fromEnd = !scroll.canScrollForward
                    pulled = 0f
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || !fromEnd) return Offset.Zero
                val before = pulled
                // Going back down takes the pull back.
                pulled = (pulled - available.y - consumed.y).coerceAtLeast(0f)
                if (before < needed && pulled >= needed) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                return Offset.Zero
            }

            // Comes once the finger lifts, whether or not the list then glides on.
            override suspend fun onPreFling(available: Velocity): Velocity {
                val far = fromEnd && pulled >= needed
                began = false
                fromEnd = false
                pulled = 0f
                if (far) pull()
                return Velocity.Zero
            }
        }
    }
    nestedScroll(connection)
}
