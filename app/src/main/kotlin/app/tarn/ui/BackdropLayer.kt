package app.tarn.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import app.tarn.core.scrimFor
import app.tarn.data.Backdrop
import app.tarn.data.Background
import app.tarn.data.Settings

private val InGrey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

internal val Color.grey: Float get() = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/** The edge of the frost is a fade this wide, as a share of the screen. */
private const val FADE = 0.3f

/** How far across the screen text usually comes. In two columns the clock and date start in the middle, so they end further out. */
private fun namesReach(width: Dp, height: Dp) = if (isWide(width, height)) 0.9f else 0.7f

/** What lies behind every screen: the theme's shade, or a picture or wallpaper dimmed by it. */
@Composable
fun BackdropLayer(settings: Settings, backdrop: Backdrop?, home: Boolean) {
    val picture = backdrop.takeIf { settings.background == Background.PICTURE }
    when {
        picture != null && settings.frosted -> FrostedPicture(settings, picture, home)
        picture != null -> BoxWithConstraints(Modifier.fillMaxSize()) {
            Picture(picture.image, settings)
            val range = remember(picture, maxWidth, maxHeight, settings.framing) { picture.greys.range(maxWidth / maxHeight, framing = settings.framing) }
            Shade(scrimOver(range), home)
        }
        settings.background == Background.WALLPAPER && settings.frosted -> FrostedWallpaper(settings, home)
        // Apps can't read the phone's wallpaper, so assume it may hold both black and white.
        settings.background == Background.WALLPAPER -> Shade(scrimOver(0f to 1f), home)
        else -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
    }
}

@Composable
private fun scrimOver(range: Pair<Float, Float>, least: Float = 0.2f, wanted: Double = 5.0): Float {
    val colors = MaterialTheme.colorScheme
    return scrimFor(colors.background.grey, colors.onSurfaceVariant.grey, range.first, range.second, least, wanted)
}

@Composable
private fun Shade(strength: Float, home: Boolean) {
    val alpha = if (home) strength else maxOf(strength, 0.88f)
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = alpha)))
}

/** The picture laid out as chosen. Small copies of it land in exactly the same place. */
@Composable
private fun Picture(image: ImageBitmap, settings: Settings, modifier: Modifier = Modifier) = Canvas(modifier.fillMaxSize()) {
    val shown = settings.framing.frame(image.width / image.height.toFloat(), size.width / size.height)
    clipRect {
        withTransform({
            if (settings.framing.mirror) scale(-1f, 1f)
            translate(-shown.left / shown.width * size.width, -shown.top / shown.height * size.height)
            scale(size.width / shown.width / image.width, size.height / shown.height / image.height, Offset.Zero)
        }) {
            drawImage(image, colorFilter = if (settings.pictureInGrey) InGrey else null)
        }
    }
}

/**
 * The picture behind frosted glass, which melts into the sharp picture towards the letter edge.
 * Away from the home screen the glass slides over all of it, since there the text does too.
 */
@Composable
private fun FrostedPicture(settings: Settings, picture: Backdrop, home: Boolean) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val ground = MaterialTheme.colorScheme.background
    val left = settings.railOnLeft
    val aspect = maxWidth / maxHeight
    val framing = settings.framing
    val reach = settings.frostWidth / 100f
    val covered = remember(picture, aspect, left, reach, framing) {
        if (left) picture.frostedGreys.range(aspect, 1 - reach, 1f, framing = framing) else picture.frostedGreys.range(aspect, 0f, reach, framing = framing)
    }
    val clear = remember(picture, aspect, left, reach, framing) {
        if (left) picture.greys.range(aspect, 0f, 1 - reach, skip = 0.05f, framing = framing) else picture.greys.range(aspect, reach, 1f, skip = 0.05f, framing = framing)
    }
    val everywhere = remember(picture, aspect, framing) { picture.frostedGreys.range(aspect, framing = framing) }

    // Usually only the letters and icons sit on the clear part, so it can stay brighter. Once the frost
    // is too narrow for the app names, they sit there too and need the full contrast.
    val names = ((namesReach(maxWidth, maxHeight) - reach) / 0.2f).coerceIn(0f, 1f)
    val clearShade = scrimOver(clear, least = 0f, wanted = 3.0 + 2.0 * names)
    val frostShade = scrimOver(covered, least = 0.15f)
    val fullShade = maxOf(scrimOver(everywhere), 0.6f)

    val slide by animateFloatAsState(if (home) 0f else 1f, tween(260), label = "frost")
    val everything = 1 + FADE / 2
    val edge = if (settings.frostWidth >= 100) everything else reach
    val middle = edge + (everything - edge) * slide
    val shade = frostShade + (fullShade - frostShade) * slide

    Picture(picture.image, settings)
    Picture(
        picture.frosted,
        settings,
        Modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(fade(middle, left) { Color.Black.copy(alpha = it) }, blendMode = BlendMode.DstIn)
            },
    )
    Box(Modifier.fillMaxSize().background(fade(middle, left) { ground.copy(alpha = clearShade + (shade - clearShade) * it) }))
}

/**
 * The same for the phone's wallpaper. Android draws this blur, and it ends in a line instead of a fade.
 * Where Android won't blur, or blurs more than asked, the glass is milky instead: a denser shade that hides the detail behind it.
 */
@Composable
private fun FrostedWallpaper(settings: Settings, home: Boolean) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val glass = LocalWallpaperGlass.current
    val ground = MaterialTheme.colorScheme.background
    val left = settings.railOnLeft
    val reach = settings.frostWidth / 100f

    // Only the main colours are known. The blur evens out the rest, but the sharp part can stray further.
    val (darkest, brightest) = glass.greys
    fun around(margin: Float) = (darkest - margin).coerceAtLeast(0f) to (brightest + margin).coerceAtMost(1f)
    val names = ((namesReach(maxWidth, maxHeight) - reach) / 0.2f).coerceIn(0f, 1f)
    val clearShade = scrimOver(around(0.25f), least = 0f, wanted = 3.0 + 2.0 * names)
    val blurs = glass.blursFor(settings)
    val milk = 0.45f + 0.005f * settings.frostBlur
    val frostShade = scrimOver(around(if (blurs) 0.1f else 0.25f), least = if (blurs) 0.15f else milk)
    val fullShade = maxOf(frostShade, if (blurs) 0.6f else 0.88f)

    val slide by animateFloatAsState(if (home) 0f else 1f, tween(260), label = "frost")
    val end = reach + (1 - reach) * slide
    val everything = 1 + FADE / 2
    val edge = if (settings.frostWidth >= 100) everything else reach
    val shade = frostShade + (fullShade - frostShade) * slide

    // Android advises against a radius above 150 pixels.
    val radius = if (blurs) settings.frostBlur * 3 / 2 else 0
    SideEffect { if (left) glass.cover(1 - end, 1f, radius) else glass.cover(0f, end, radius) }
    DisposableEffect(glass) { onDispose { glass.cover(0f, 1f, 0) } }

    Box(
        Modifier.fillMaxSize().background(
            fade(edge + (everything - edge) * slide, left) { ground.copy(alpha = clearShade + (shade - clearShade) * it) },
        ),
    )
}

/** A brush across the screen from full frost (1) to none (0) around [middle], eased so that no edge shows. */
private fun fade(middle: Float, mirrored: Boolean, colour: (Float) -> Color): Brush {
    val steps = 24
    val colours = List(steps + 1) { i ->
        val at = i / steps.toFloat()
        val t = (((if (mirrored) 1 - at else at) - middle) / FADE + 0.5f).coerceIn(0f, 1f)
        colour(1 - t * t * (3 - 2 * t))
    }
    return Brush.horizontalGradient(colours)
}
