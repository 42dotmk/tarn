package app.tarn.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Whether there is room for two columns: a phone on its side, or a tablet that is wider than it is tall. */
fun isWide(width: Dp, height: Dp): Boolean = width > height && width >= 560.dp

/** How far the system bars reach into the screen at the top and bottom. */
class Bleed(val top: Dp, val bottom: Dp)

@Composable
fun systemBleed(): Bleed {
    val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    return Bleed(bars.calculateTopPadding(), bars.calculateBottomPadding())
}

/** Lets a list inside the system bars' padding run behind them, to the edges of the screen. */
fun Modifier.bleeding(bleed: Bleed): Modifier = layout { measurable, constraints ->
    val top = bleed.top.roundToPx()
    val extra = top + bleed.bottom.roundToPx()
    val placeable = measurable.measure(
        constraints.copy(minHeight = constraints.maxHeight + extra, maxHeight = constraints.maxHeight + extra),
    )
    layout(placeable.width, constraints.maxHeight) { placeable.place(0, -top) }
}

/** Fades what scrolls under the status bar, so it doesn't run into the phone's own clock and icons. */
fun Modifier.fadingUnderStatusBar(bleed: Bleed): Modifier = if (bleed.top.value <= 0f) this else this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val height = bleed.top.toPx()
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, 0.5f to Color.Transparent, 1f to Color.Black, endY = height),
            size = Size(size.width, height),
            blendMode = BlendMode.DstIn,
        )
    }
