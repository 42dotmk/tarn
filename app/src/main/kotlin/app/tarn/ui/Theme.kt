@file:OptIn(ExperimentalTextApi::class)

package app.tarn.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.tarn.R
import app.tarn.data.Background
import app.tarn.data.Brightness
import app.tarn.data.Palette
import app.tarn.data.Settings

private fun onest(weight: FontWeight) =
    Font(R.font.onest, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val Onest = FontFamily(onest(FontWeight.Light), onest(FontWeight.Normal), onest(FontWeight.Medium), onest(FontWeight.SemiBold))

/** Tall, narrow and heavy, for the clock alone. */
private val BigShoulders = FontFamily(
    Font(R.font.big_shoulders, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
)

private fun type(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) =
    TextStyle(fontFamily = Onest, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.sp)

private val TarnType = Typography(
    displayLarge = TextStyle(fontFamily = BigShoulders, fontWeight = FontWeight.ExtraBold, fontSize = 104.sp, lineHeight = 104.sp),
    headlineSmall = type(24, 30, FontWeight.Medium, -0.3),
    titleLarge = type(21, 27, FontWeight.Medium, -0.2),
    titleMedium = type(17, 23, FontWeight.Medium),
    bodyLarge = type(17, 24, FontWeight.Normal),
    bodyMedium = type(14, 20, FontWeight.Normal),
    labelLarge = type(15, 20, FontWeight.Medium),
    labelMedium = type(13, 18, FontWeight.Medium),
)

/** The few shades a theme needs. In monochrome the accent is the text colour itself. */
private class Shades(val ground: Color, val raised: Color, val line: Color, val quiet: Color, val text: Color, val accent: Color)

private val MonoDark = Shades(Color(0xFF0C0C0D), Color(0xFF1D1D1F), Color(0xFF3A3A3D), Color(0xFFA0A0A5), Color(0xFFF4F4F5), Color(0xFFF4F4F5))
private val MonoLight = Shades(Color(0xFFF6F6F6), Color(0xFFE6E6E7), Color(0xFFC6C6C9), Color(0xFF5E5E63), Color(0xFF131314), Color(0xFF131314))
private val LakeDark = Shades(Color(0xFF0D1C22), Color(0xFF18303A), Color(0xFF31505C), Color(0xFF9AB4BD), Color(0xFFE8F1F3), Color(0xFFF08A4B))
private val LakeLight = Shades(Color(0xFFE7EEF0), Color(0xFFD3DFE3), Color(0xFFAEC1C8), Color(0xFF486069), Color(0xFF11262E), Color(0xFFA8430F))

private fun Shades.scheme(dark: Boolean): ColorScheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = accent,
    onPrimary = ground,
    primaryContainer = raised,
    onPrimaryContainer = text,
    secondaryContainer = raised,
    onSecondaryContainer = text,
    background = ground,
    onBackground = text,
    surface = ground,
    onSurface = text,
    onSurfaceVariant = quiet,
    surfaceVariant = raised,
    surfaceContainerLowest = ground,
    surfaceContainerLow = raised,
    surfaceContainer = raised,
    surfaceContainerHigh = raised,
    surfaceContainerHighest = raised,
    surfaceTint = ground,
    outline = line,
    outlineVariant = line,
)

@Composable
fun isDark(settings: Settings): Boolean = when (settings.brightness) {
    Brightness.SYSTEM -> isSystemInDarkTheme()
    Brightness.LIGHT -> false
    Brightness.DARK -> true
}

@Composable
fun TarnTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = isDark(settings)
    val shades = when (settings.palette) {
        Palette.MONO -> if (dark) MonoDark else MonoLight
        Palette.LAKE -> if (dark) LakeDark else LakeLight
    }
    val scheme = shades.scheme(dark).let {
        // Over a picture, secondary text moves towards the main text colour, so less of the picture needs covering.
        if (settings.background == Background.PLAIN) it
        else it.copy(onSurfaceVariant = lerp(shades.quiet, shades.text, 0.6f))
    }
    MaterialTheme(colorScheme = scheme, typography = TarnType, content = content)
}
