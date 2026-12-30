package app.tarn.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tarn.R
import app.tarn.core.Section
import app.tarn.core.railIndexAt
import app.tarn.core.railInfluence

val RailWidth = 56.dp

/**
 * The letter edge, read like a depth gauge: each letter has a mark whose length shows how many apps
 * it holds. Sliding a finger along it drops a disc with the letter, and rings spread out from it.
 */
@Composable
fun DepthRail(
    sections: List<Section>,
    selected: Int?,
    onLeft: Boolean,
    onSelect: (Int) -> Unit,
    onRelease: () -> Unit,
    onOpenAll: () -> Unit,
    modifier: Modifier = Modifier,
    /** Drawn around the letters where a picture shows behind them. */
    halo: Color? = null,
    /** Hidden letters still take screen reader actions. */
    shown: Boolean = true,
) {
    if (sections.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val view = LocalView.current
    val measurer = rememberTextMeasurer(cacheSize = 128)
    val select by rememberUpdatedState(onSelect)
    val release by rememberUpdatedState(onRelease)
    val description = stringResource(R.string.rail_description)
    val openLabel = stringResource(R.string.rail_open)

    val active by animateFloatAsState(if (selected != null) 1f else 0f, tween(160), label = "rail")
    val visible by animateFloatAsState(if (shown) 1f else 0f, tween(if (shown) 120 else 300), label = "letters")
    val ripple = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected != null) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            ripple.snapTo(0f)
            ripple.animateTo(1f, tween(620, easing = LinearOutSlowInEasing))
        }
    }
    val most = remember(sections) { sections.maxOf { it.apps.size } }
    val fontScale = LocalDensity.current.fontScale

    Canvas(
        modifier
            .width(RailWidth)
            .fillMaxHeight()
            .graphicsLayer { alpha = visible }
            .systemGestureExclusion()
            .semantics {
                contentDescription = description
                onClick(openLabel) { onOpenAll(); true }
            }
            // Hidden letters must let touches through to the buttons beneath them.
            .then(
                if (!shown) Modifier else Modifier.pointerInput(sections.size) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        select(railIndexAt(down.position.y, size.height.toFloat(), sections.size))
                        try {
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (change.changedToUpIgnoreConsumed()) break
                                select(railIndexAt(change.position.y, size.height.toFloat(), sections.size))
                                change.consume()
                            }
                        } finally {
                            release()
                        }
                    }
                },
            ),
    ) {
        // Distances are measured inwards from the screen edge, whichever side that is.
        fun x(fromEdge: Float) = if (onLeft) fromEdge else size.width - fromEdge
        val slot = size.height / sections.size
        val letterSize = minOf(12.dp.toPx(), slot * 0.78f)
        val letterStyle = type.labelMedium.copy(fontSize = (letterSize / density / fontScale).sp)
        val finger = selected?.let { (it + 0.5f) * slot }

        sections.forEachIndexed { i, section ->
            val y = (i + 0.5f) * slot
            val near = if (finger == null) 0f else railInfluence(y, finger, 44.dp.toPx()) * active
            val length = 3.dp.toPx() + 9.dp.toPx() * section.apps.size / most
            drawLine(
                color = colors.onSurfaceVariant,
                start = Offset(x(8.dp.toPx()), y),
                end = Offset(x(8.dp.toPx() + length), y),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
                alpha = 0.45f + 0.55f * near,
            )
            val text = measurer.measure(section.letter, letterStyle)
            drawText(
                text,
                color = if (i == selected) colors.primary else colors.onSurfaceVariant,
                topLeft = Offset(x(33.dp.toPx()) - text.size.width / 2f, y - text.size.height / 2f),
                alpha = if (halo != null) 1f else 0.85f + 0.15f * near,
                shadow = halo?.let { Shadow(it, blurRadius = 4.dp.toPx()) },
            )
        }

        if (selected != null && finger != null && active > 0f) {
            val centre = Offset(x(92.dp.toPx()), finger)
            val radius = 28.dp.toPx()
            for (ring in 0..1) {
                val spread = (ripple.value - ring * 0.22f).coerceAtLeast(0f)
                drawCircle(
                    colors.primary,
                    radius = radius + 46.dp.toPx() * spread,
                    center = centre,
                    alpha = (1f - ripple.value) * 0.5f * active,
                    style = Stroke(1.5.dp.toPx()),
                )
            }
            drawCircle(colors.primary, radius, centre, alpha = active)
            val big = measurer.measure(sections.getOrNull(selected)?.letter.orEmpty(), type.headlineSmall)
            drawText(big, color = colors.onPrimary, topLeft = centre - Offset(big.size.width / 2f, big.size.height / 2f), alpha = active)
        }
    }
}
