package app.tarn.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import app.tarn.core.scrimFor
import app.tarn.data.Backdrop
import app.tarn.data.Background
import app.tarn.data.Settings

private val InGrey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

internal val Color.grey: Float get() = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/** The edge of the frost is a fade this wide, as a share of the screen. */
private const val FADE = 0.3f

/** What lies behind every screen: the theme's shade, or a picture or wallpaper dimmed by it. */
@Composable
fun BackdropLayer(settings: Settings, backdrop: Backdrop?, home: Boolean) {
    val picture = backdrop.takeIf { settings.background == Background.PICTURE }
    when {
        picture != null && settings.frosted -> FrostedPicture(settings, picture, home)
        picture != null -> BoxWithConstraints(Modifier.fillMaxSize()) {
            Picture(picture.image, settings.pictureInGrey)
            val range = remember(picture, maxWidth, maxHeight) { picture.greys.range(maxWidth / maxHeight) }
            Shade(scrimOver(range), home)
        }
        settings.background == Background.WALLPAPER && settings.frosted && LocalWallpaperGlass.current.available -> FrostedWallpaper(settings, home)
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

@Composable
private fun Picture(image: ImageBitmap, grey: Boolean, modifier: Modifier = Modifier) = Image(
    image,
    contentDescription = null,
    modifier = modifier.fillMaxSize(),
    contentScale = ContentScale.Crop,
    colorFilter = if (grey) InGrey else null,
)

/**
 * The picture behind frosted glass, which melts into the sharp picture towards the letter edge.
 * Away from the home screen the glass slides over all of it, since there the text does too.
 */
@Composable
fun FrostedPicture(settings: Settings, picture: Backdrop, home: Boolean) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val ground = MaterialTheme.colorScheme.background
    val left = settings.railOnLeft
    val aspect = maxWidth / maxHeight
    val reach = settings.frostWidth / 100f
    val covered = remember(picture, aspect, left, reach) {
        if (left) picture.frostedGreys.range(aspect, 1 - reach, 1f) else picture.frostedGreys.range(aspect, 0f, reach)
    }
    val clear = remember(picture, aspect, left, reach) {
        if (left) picture.greys.range(aspect, 0f, 1 - reach, skip = 0.05f) else picture.greys.range(aspect, reach, 1f, skip = 0.05f)
    }
    val everywhere = remember(picture, aspect) { picture.frostedGreys.range(aspect) }

    // Usually only the letters and icons sit on the clear part, so it can stay brighter. Once the frost
    // is too narrow for the app names, they sit there too and need the full contrast.
    val names = ((0.7f - reach) / 0.2f).coerceIn(0f, 1f)
    val clearShade = scrimOver(clear, least = 0f, wanted = 3.0 + 2.0 * names)
    val frostShade = scrimOver(covered, least = 0.15f)
    val fullShade = maxOf(scrimOver(everywhere), 0.6f)

    val slide by animateFloatAsState(if (home) 0f else 1f, tween(260), label = "frost")
    val everything = 1 + FADE / 2
    val edge = if (settings.frostWidth >= 100) everything else reach
    val middle = edge + (everything - edge) * slide
    val shade = frostShade + (fullShade - frostShade) * slide

    Picture(picture.image, settings.pictureInGrey)
    Picture(
        picture.frosted,
        settings.pictureInGrey,
        Modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(fade(middle, left) { Color.Black.copy(alpha = it) }, blendMode = BlendMode.DstIn)
            },
    )
    Box(Modifier.fillMaxSize().background(fade(middle, left) { ground.copy(alpha = clearShade + (shade - clearShade) * it) }))
}

/** The same for the phone's wallpaper. Android draws this blur, and it ends in a line instead of a fade. */
@Composable
private fun FrostedWallpaper(settings: Settings, home: Boolean) {
    val glass = LocalWallpaperGlass.current
    val ground = MaterialTheme.colorScheme.background
    val left = settings.railOnLeft
    val reach = settings.frostWidth / 100f

    // Only the main colours are known. The blur evens out the rest, but the sharp part can stray further.
    val (darkest, brightest) = glass.greys
    fun around(margin: Float) = (darkest - margin).coerceAtLeast(0f) to (brightest + margin).coerceAtMost(1f)
    val names = ((0.7f - reach) / 0.2f).coerceIn(0f, 1f)
    val clearShade = scrimOver(around(0.25f), least = 0f, wanted = 3.0 + 2.0 * names)
    val frostShade = scrimOver(around(0.1f), least = 0.15f)
    val fullShade = maxOf(frostShade, 0.6f)

    val slide by animateFloatAsState(if (home) 0f else 1f, tween(260), label = "frost")
    val end = reach + (1 - reach) * slide
    val everything = 1 + FADE / 2
    val edge = if (settings.frostWidth >= 100) everything else reach
    val shade = frostShade + (fullShade - frostShade) * slide

    // Android advises against a radius above 150 pixels.
    val radius = settings.frostBlur * 3 / 2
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
