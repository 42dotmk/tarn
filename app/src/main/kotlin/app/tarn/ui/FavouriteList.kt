package app.tarn.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.tarn.LauncherState
import app.tarn.R
import app.tarn.core.AppEntry
import app.tarn.core.Drop
import app.tarn.core.dropFor
import app.tarn.core.withMoved
import kotlin.math.abs
import kotlinx.coroutines.launch

/** A favourite being held. Rows keep their real places until it is let go; until then they only look moved. */
private class Hold(val key: String, val fingerStart: Float) {
    /** How far the finger has moved on screen, and how far the list has scrolled beneath it. */
    var finger by mutableFloatStateOf(0f)
    var scrolled by mutableFloatStateOf(0f)

    /** Stays true once the finger has clearly moved, even if it comes back to where it began. */
    var dragged by mutableStateOf(false)
    val distance get() = if (dragged) finger + scrolled else 0f
}

/**
 * The favourites. Holding one lifts it: letting go opens its menu, dragging it moves it.
 * [viewport] is the scrolling area around the list, which scrolls when a drag nears its edge.
 */
@Composable
fun FavouriteList(
    state: LauncherState,
    scroll: ScrollState,
    viewport: () -> LayoutCoordinates?,
    /** The parts of the viewport under the bars and icons. */
    covered: Bleed,
    onOpen: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
    onReply: (AppEntry) -> Unit,
    onClose: (AppEntry) -> Unit,
    onReorder: (List<String>) -> Unit,
    /** Runs as soon as a favourite is picked up. */
    onHold: () -> Unit,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val heights = remember { mutableMapOf<String, Float>() }
    val places = remember { mutableMapOf<String, LayoutCoordinates>() }
    var hold by remember { mutableStateOf<Hold?>(null) }
    // The row just let go glides the last few pixels into place.
    var settlingKey by remember { mutableStateOf<String?>(null) }
    var settling by remember { mutableFloatStateOf(0f) }
    // The new order shows at once, without waiting for it to be saved and read back.
    var pending by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(state.favourites) { pending = null }

    val apps = pending
        ?.let { order -> order.mapNotNull { key -> state.favourites.find { it.key == key } } }
        ?.takeIf { it.size == state.favourites.size }
        ?: state.favourites
    val keys by rememberUpdatedState(apps.map { it.key })
    val reorder by rememberUpdatedState(onReorder)

    fun dropOf(held: Hold): Drop? {
        val from = keys.indexOf(held.key)
        return if (from < 0) null else dropFor(keys.map { heights[it] ?: 0f }, from, held.distance)
    }

    fun letGo(held: Hold) {
        val drop = dropOf(held)
        hold = null
        if (drop == null) return
        val from = keys.indexOf(held.key)
        if (drop.index != from) {
            val order = keys.withMoved(from, drop.index)
            pending = order
            reorder(order)
        }
        settlingKey = held.key
        settling = drop.rest
        scope.launch { animate(drop.rest, 0f) { value, _ -> if (settlingKey == held.key) settling = value } }
    }

    val held = hold
    val drop = held?.let(::dropOf)
    val from = held?.let { keys.indexOf(it.key) } ?: -1

    LaunchedEffect(drop?.index) {
        if (drop != null && drop.index != from) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
    LaunchedEffect(held, covered.top, covered.bottom) {
        if (held == null) return@LaunchedEffect
        val edge = with(density) { 72.dp.toPx() }
        val top = with(density) { covered.top.toPx() }
        val bottom = with(density) { covered.bottom.toPx() }
        val fastest = with(density) { 10.dp.toPx() }
        while (true) {
            withFrameNanos { }
            val area = viewport()?.takeIf { it.isAttached }?.size?.height?.minus(bottom) ?: continue
            val y = held.fingerStart + held.finger
            val push = when {
                !held.dragged -> 0f
                y < top + edge -> -(top + edge - y) / edge
                y > area - edge -> (y - area + edge) / edge
                else -> 0f
            }
            if (push != 0f) held.scrolled += scroll.scrollBy(push.coerceIn(-1f, 1f) * fastest)
        }
    }

    Column {
        apps.forEachIndexed { i, app ->
            key(app.key) {
                val lifted = held?.key == app.key
                val makesRoom = when {
                    drop == null || lifted -> 0f
                    i in (from + 1)..drop.index -> -(heights[held.key] ?: 0f)
                    i in drop.index..<from -> heights[held.key] ?: 0f
                    else -> 0f
                }
                val room by animateFloatAsState(makesRoom, label = "room")
                val lift by animateFloatAsState(if (lifted) 1f else 0f, label = "lift")
                val open by rememberUpdatedState { onOpen(app) }
                val menu by rememberUpdatedState { onMenu(app) }
                val up = stringResource(R.string.move_up, app.label)
                val down = stringResource(R.string.move_down, app.label)

                Box(
                    Modifier
                        .zIndex(if (lifted || settlingKey == app.key) 1f else 0f)
                        .onSizeChanged { heights[app.key] = it.height.toFloat() }
                        .onGloballyPositioned { places[app.key] = it }
                        .graphicsLayer {
                            translationY = when {
                                lifted -> held.distance
                                settlingKey == app.key && held == null -> settling
                                // Once let go, rows are already in their new places.
                                held == null -> 0f
                                else -> room
                            }
                            scaleX = 1f + 0.02f * lift
                            scaleY = scaleX
                        }
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = lift)),
                ) {
                    AppRow(
                        app,
                        state.settings,
                        onOpen = { open() },
                        onMenu = null,
                        preview = state.previewOf(app),
                        onReply = { onReply(app) },
                        onClose = { onClose(app) }.takeIf { state.isOpen(app) },
                        gestures = Modifier
                            .semantics {
                                onLongClick { menu(); true }
                                customActions = listOfNotNull(
                                    CustomAccessibilityAction(up) { reorder(keys.withMoved(i, i - 1)); true }.takeIf { i > 0 },
                                    CustomAccessibilityAction(down) { reorder(keys.withMoved(i, i + 1)); true }.takeIf { i < apps.lastIndex },
                                )
                            }
                            .pointerInput(app.key) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { at ->
                                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                        val area = viewport()
                                        val row = places[app.key]
                                        val y = if (area != null && row != null) area.localPositionOf(row, at).y else at.y
                                        settlingKey = null
                                        onHold()
                                        hold = Hold(app.key, y)
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        hold?.let {
                                            it.finger += amount.y
                                            if (abs(it.finger) > viewConfiguration.touchSlop) it.dragged = true
                                        }
                                    },
                                    onDragEnd = {
                                        hold?.let {
                                            if (it.dragged) letGo(it) else {
                                                hold = null
                                                menu()
                                            }
                                        }
                                    },
                                    onDragCancel = { hold = null },
                                )
                            },
                    )
                }
            }
        }
    }
}
