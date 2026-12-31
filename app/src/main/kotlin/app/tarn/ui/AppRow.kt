package app.tarn.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tarn.R
import app.tarn.core.AppEntry
import app.tarn.data.AppIcon
import app.tarn.data.Conversation
import app.tarn.data.ItemSize
import app.tarn.data.Palette
import app.tarn.data.Preview
import app.tarn.data.Settings

/** Where rows get their icons; the second argument asks for the monochrome version. */
interface IconSource {
    fun cached(app: AppEntry, mono: Boolean): AppIcon?
    suspend fun load(app: AppEntry, mono: Boolean): AppIcon?
}

val LocalIcons = staticCompositionLocalOf<IconSource> { error("No icon source") }

/** How large an app's name, icon and row are drawn in lists. Rows never go below a 48 dp touch target. */
class RowMetrics(val text: TextUnit, val line: TextUnit, val icon: Dp, val gap: Dp, val height: Dp)

val ItemSize.metrics: RowMetrics
    get() = when (this) {
        ItemSize.SMALL -> RowMetrics(15.sp, 20.sp, 28.dp, 14.dp, 48.dp)
        ItemSize.MEDIUM -> RowMetrics(18.sp, 24.sp, 34.dp, 16.dp, 54.dp)
        ItemSize.LARGE -> RowMetrics(21.sp, 27.sp, 40.dp, 18.dp, 60.dp)
    }

private val IconShape = RoundedCornerShape(percent = 34)

/** Greys squeezed between [low] and [high], so white icon plates don't glare next to tinted glyphs. */
private fun greys(low: Float, high: Float): ColorFilter {
    val span = high - low
    val row = floatArrayOf(0.2126f * span, 0.7152f * span, 0.0722f * span, 0f, low * 255f)
    return ColorFilter.colorMatrix(ColorMatrix(row + row + row + floatArrayOf(0f, 0f, 0f, 1f, 0f)))
}

private val GreysOnDark = greys(0.11f, 0.80f)
private val GreysOnLight = greys(0.20f, 0.93f)

@Composable
fun AppIconImage(app: AppEntry, settings: Settings, size: Dp) {
    val mono = settings.palette == Palette.MONO
    val source = LocalIcons.current
    val icon by produceState(source.cached(app, mono), app.key, app.revision, mono) { value = source.load(app, mono) }
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(size).clip(IconShape).background(colors.surfaceContainer)) {
        icon?.let {
            Image(
                bitmap = it.image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                colorFilter = when {
                    it.glyph -> ColorFilter.tint(colors.onBackground)
                    mono -> if (colors.background.luminance() < 0.5f) GreysOnDark else GreysOnLight
                    else -> null
                },
            )
        }
    }
}

@Composable
fun AppRow(
    app: AppEntry,
    settings: Settings,
    onOpen: () -> Unit,
    /** Runs when the row is held. Null when [gestures] handles holding itself. */
    onMenu: (() -> Unit)?,
    modifier: Modifier = Modifier,
    gestures: Modifier = Modifier,
    preview: Preview? = null,
    onReply: () -> Unit = {},
    /** Set while the app is open, which a dot shows. Swiping the row away from its edge of the screen closes it. */
    onClose: (() -> Unit)? = null,
    /** Gets the messages in [preview]. While there are any, the same swipe clears them instead of closing the app. */
    onClear: (List<Conversation>) -> Unit = {},
    /** What else a screen reader offers for the row. */
    moreActions: List<CustomAccessibilityAction> = emptyList(),
    padding: PaddingValues = PaddingValues(horizontal = 28.dp),
) {
    val colors = MaterialTheme.colorScheme
    val metrics = settings.itemSize.metrics
    val dot = colors.onBackground
    val openText = stringResource(R.string.is_open)
    val closeText = stringResource(R.string.action_close)
    val messages = preview?.conversations.orEmpty()
    val clearText = clearLabel(messages.size)
    val close = onClose?.let { Swipe(closeText, it) }
    val clear = if (messages.isEmpty()) null else Swipe(clearText) { onClear(messages) }
    SwipeAway(clear ?: close, modifier) { Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClose == null) Modifier else Modifier
                    .drawBehind { drawCircle(dot, 2.5.dp.toPx(), Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - 14.dp.toPx() else 14.dp.toPx(), center.y)) }
                    .semantics { stateDescription = openText },
            )
            .semantics {
                val swipes = listOfNotNull(clear, close).map { CustomAccessibilityAction(it.label) { it.run(); true } }
                if (swipes.size + moreActions.size > 0) customActions = swipes + moreActions
            }
            .combinedClickable(onLongClick = onMenu, onClick = onOpen)
            // Inside the click, so a finished drag can stop its release from counting as a tap.
            .then(gestures)
            .heightIn(min = metrics.height)
            .padding(padding)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(metrics.gap),
    ) {
        if (settings.showIcons) AppIconImage(app, settings, metrics.icon)
        Column(Modifier.weight(1f, fill = preview?.canReply == true)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    app.label,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = metrics.text, lineHeight = metrics.line),
                    color = colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (preview != null) Box(Modifier.size(7.dp).background(colors.primary, CircleShape))
                if (app.isWorkProfile) {
                    Text(stringResource(R.string.work_badge), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
            }
            if (preview != null) {
                Text(
                    listOf(preview.title, preview.text).filter { it.isNotEmpty() }.joinToString(": "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (preview?.canReply == true) {
            IconButton(onReply, Modifier.keepsTouches()) {
                Icon(painterResource(R.drawable.ic_reply), stringResource(R.string.reply_to, app.label), tint = colors.onSurfaceVariant)
            }
        }
    } }
}

@Composable
fun clearLabel(messages: Int) = pluralStringResource(R.plurals.action_clear, messages, messages)

/** What pulling a row away does, and the text that shows behind it meanwhile. */
private class Swipe(val label: String, val run: () -> Unit)

/** Lets a row be pulled away from the side it starts on. Letting go past a third of its width runs [swipe]. */
@Composable
private fun SwipeAway(swipe: Swipe?, modifier: Modifier, row: @Composable () -> Unit) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val pulled = remember { Animatable(0f) }
    val offered by rememberUpdatedState(swipe)
    // Settled when the pull starts, so a message that comes or goes meanwhile can't change what letting go does.
    var pulling by remember { mutableStateOf<Swipe?>(null) }
    val colors = MaterialTheme.colorScheme
    val away = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    Box(
        // A row with nothing to clear or close stays put, but a sideways swipe on it still must not count as a tap.
        modifier.then(
            Modifier.pointerInput(away) {
                var far = false
                var travelled = 0f
                fun back() = scope.launch { pulled.animateTo(0f) }
                detectHorizontalDragGestures(
                    onDragStart = {
                        pulling = offered
                        far = false
                        travelled = 0f
                    },
                    onDragEnd = {
                        if (far) pulling?.run?.invoke()
                        back()
                    },
                    onDragCancel = { back() },
                ) { change, amount ->
                    change.consume()
                    if (pulling == null) return@detectHorizontalDragGestures
                    travelled += amount * away
                    val to = travelled.coerceIn(0f, size.width * 0.6f)
                    scope.launch { pulled.snapTo(to) }
                    val now = to > size.width / 3f
                    if (now != far) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    far = now
                }
            },
        ),
    ) {
        if (pulled.value > 0f) {
            Text(
                pulling?.label.orEmpty(),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onBackground,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 28.dp)
                    .graphicsLayer { alpha = (pulled.value / 96.dp.toPx()).coerceIn(0f, 1f) },
            )
        }
        Box(Modifier.graphicsLayer { translationX = pulled.value * away }) { row() }
    }
}
