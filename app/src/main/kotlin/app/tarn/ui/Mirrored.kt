package app.tarn.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import app.tarn.data.Settings

/** The direction and type of the phone's language, kept while [Mirrored] lays things out by the letter edge instead. */
private val LocalOwn = compositionLocalOf<Own?> { null }

private class Own(val direction: LayoutDirection, val type: Typography, val text: TextStyle)

/**
 * Lays out [content] starting from the side across from the letters: from the left with the letters on
 * the right, and as its mirror image with the letters on the left. Text still reads the way its language does.
 */
@Composable
fun Mirrored(settings: Settings, content: @Composable () -> Unit) {
    val type = MaterialTheme.typography
    val align = if (settings.railOnLeft) TextAlign.Right else TextAlign.Left
    fun TextStyle.sided() = copy(textDirection = TextDirection.Content, textAlign = align)
    val sided = type.copy(
        displayLarge = type.displayLarge.sided(),
        headlineSmall = type.headlineSmall.sided(),
        titleLarge = type.titleLarge.sided(),
        titleMedium = type.titleMedium.sided(),
        bodyLarge = type.bodyLarge.sided(),
        bodyMedium = type.bodyMedium.sided(),
        labelLarge = type.labelLarge.sided(),
        labelMedium = type.labelMedium.sided(),
    )
    CompositionLocalProvider(
        LocalOwn provides Own(LocalLayoutDirection.current, type, LocalTextStyle.current),
        LocalLayoutDirection provides if (settings.railOnLeft) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) { MaterialTheme(typography = sided, content = content) }
}

/** Goes back to the language's own direction, for dialogs and widgets inside something [Mirrored]. */
@Composable
fun NotMirrored(content: @Composable () -> Unit) {
    val own = LocalOwn.current ?: return content()
    CompositionLocalProvider(LocalLayoutDirection provides own.direction, LocalTextStyle provides own.text) {
        MaterialTheme(typography = own.type, content = content)
    }
}
