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

private val Color.grey: Float get() = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/** The frost covers this share of the home screen. Its edge is a fade this wide, centred there. */
private const val FROST = 0.7f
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
private fun FrostedPicture(settings: Settings, picture: Backdrop, home: Boolean) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val ground = MaterialTheme.colorScheme.background
    val left = settings.railOnLeft
    val aspect = maxWidth / maxHeight
    val covered = remember(picture, aspect, left) {
        if (left) picture.frostedGreys.range(aspect, 1 - FROST, 1f) else picture.frostedGreys.range(aspect, 0f, FROST)
    }
    val clear = remember(picture, aspect, left) {
        if (left) picture.greys.range(aspect, 0f, 1 - FROST, skip = 0.05f) else picture.greys.range(aspect, FROST, 1f, skip = 0.05f)
    }
    val everywhere = remember(picture, aspect) { picture.frostedGreys.range(aspect) }

    // Only the letters and an icon sit on the clear part. They have a halo, so it can stay brighter.
    val clearShade = scrimOver(clear, least = 0f, wanted = 3.0)
    val frostShade = scrimOver(covered, least = 0.15f)
    val fullShade = maxOf(scrimOver(everywhere), 0.6f)

    val slide by animateFloatAsState(if (home) 0f else 1f, tween(260), label = "frost")
    val middle = FROST + (1 + FADE / 2 - FROST) * slide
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
