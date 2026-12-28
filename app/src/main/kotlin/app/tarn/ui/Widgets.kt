package app.tarn.ui

import android.graphics.ColorMatrix as ViewColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.View
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.tarn.R
import app.tarn.data.Palette
import app.tarn.data.Settings
import app.tarn.data.WidgetOffer
import app.tarn.data.WidgetSlot
import app.tarn.data.WidgetSource
import kotlin.math.roundToInt

val LocalWidgets = staticCompositionLocalOf<WidgetSource> { error("No widget source") }

private val GreyPaint = Paint().apply { colorFilter = ColorMatrixColorFilter(ViewColorMatrix().apply { setSaturation(0f) }) }
private val GreyPreview = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

private val Settings.greyWidgets get() = palette == Palette.MONO && widgetsInGrey

/** The home screen's widgets, one below the other. The one being edited shows its controls. */
@Composable
fun WidgetStack(
    settings: Settings,
    editing: Int?,
    onEdit: (Int?) -> Unit,
    host: LauncherHost,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        settings.widgets.forEachIndexed { i, slot ->
            key(slot.id) {
                WidgetItem(slot, settings.greyWidgets, i, settings.widgets.lastIndex, editing == slot.id, onEdit, host)
            }
        }
    }
}

@Composable
private fun WidgetItem(
    slot: WidgetSlot,
    grey: Boolean,
    index: Int,
    last: Int,
    editing: Boolean,
    onEdit: (Int?) -> Unit,
    host: LauncherHost,
) {
    val source = LocalWidgets.current
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    var height by remember(slot.height) { mutableFloatStateOf(slot.height.toFloat()) }
    val view = remember(slot.id, source.revision) { source.view(slot.id) { onEdit(slot.id) } }

    Column {
        BoxWithConstraints(Modifier.fillMaxWidth().height(height.dp)) {
            val width = maxWidth
            if (view != null) {
                key(view) {
                    AndroidView(
                        factory = { view },
                        update = {
                            // Reported once a resize is finished, since every report makes the app redraw.
                            source.resized(slot.id, width.value.roundToInt(), slot.height)
                            it.setLayerType(if (grey) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_NONE, if (grey) GreyPaint else null)
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                Box(
                    Modifier.fillMaxSize().clip(MaterialTheme.shapes.large).background(colors.surfaceContainer)
                        .clickable { onEdit(slot.id) }.padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.widget_gone), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            if (editing) {
                Box(
                    Modifier.fillMaxSize().border(1.5.dp, colors.primary, MaterialTheme.shapes.large).clip(MaterialTheme.shapes.large)
                        .clickable(onClickLabel = stringResource(R.string.widget_done)) { onEdit(null) },
                )
            }
        }
        if (editing) {
            val resize = stringResource(R.string.widget_resize)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .semantics { contentDescription = resize }
                    .draggable(
                        rememberDraggableState { delta ->
                            height = (height + with(density) { delta.toDp().value }).coerceIn(WidgetSlot.HEIGHTS)
                        },
                        Orientation.Vertical,
                        onDragStopped = { host.change { it.withWidgetHeight(slot.id, height.roundToInt()) } },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(44.dp, 5.dp).background(colors.primary, CircleShape))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ host.change { it.withWidgetMoved(slot.id, -1) } }, enabled = index > 0) {
                    Icon(painterResource(R.drawable.ic_up), stringResource(R.string.widget_up))
                }
                IconButton({ host.change { it.withWidgetMoved(slot.id, 1) } }, enabled = index < last) {
                    Icon(painterResource(R.drawable.ic_down), stringResource(R.string.widget_down))
                }
                if (source.canSetUp(slot.id)) {
                    IconButton({ host.setUpWidget(slot.id) }) {
                        Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.widget_set_up))
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton({
                    onEdit(null)
                    host.removeWidget(slot.id)
                }) { Text(stringResource(R.string.widget_remove), style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

/** Every widget the installed apps offer. */
@Composable
fun WidgetPicker(settings: Settings, onPick: (WidgetOffer) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val source = LocalWidgets.current
    val offers by produceState<List<WidgetOffer>?>(null, source.revision) { value = source.offers() }
    LazyColumn(modifier.fillMaxSize()) {
        item { PaneTitle(stringResource(R.string.widget_add), onBack) }
        item {
            Text(
                stringResource(if (offers?.isEmpty() == true) R.string.widget_none else R.string.widget_add_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 4.dp),
            )
        }
        offers.orEmpty().groupBy { it.appLabel to it.isWork }.forEach { (app, widgets) ->
            item(key = "app $app") { GroupTitle(if (app.second) "${app.first} · ${stringResource(R.string.work_badge)}" else app.first) }
            items(widgets, key = { it.key }) { offer -> OfferRow(offer, settings.greyWidgets) { onPick(offer) } }
        }
    }
}

@Composable
private fun OfferRow(offer: WidgetOffer, grey: Boolean, onPick: () -> Unit) {
    val source = LocalWidgets.current
    val preview by produceState<ImageBitmap?>(null, offer.key) { value = source.preview(offer) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onPick).heightIn(min = 96.dp).padding(horizontal = 28.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Box(
            Modifier.size(112.dp, 80.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainer).padding(6.dp),
            contentAlignment = Alignment.Center,
        ) {
            preview?.let {
                Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, colorFilter = if (grey) GreyPreview else null)
            }
        }
        Text(
            offer.label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
