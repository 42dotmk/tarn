package app.tarn.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tarn.LauncherState
import app.tarn.core.AppEntry
import app.tarn.core.groupTop
import app.tarn.data.Conversation
import kotlin.math.roundToInt

private val HeaderHeight = 44.dp

/** Every app by letter. While [selected] is set, that letter's apps open beside the thumb and the rest dim. */
@Composable
fun AppsPane(
    state: LauncherState,
    selected: Int?,
    railTop: Dp,
    railHeight: Dp,
    bleed: Bleed,
    onOpen: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
    onReply: (AppEntry) -> Unit,
    onClose: (AppEntry) -> Unit,
    onClear: (List<Conversation>) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val sections = state.sections
    val headerIndex = remember(sections) { sections.runningFold(0) { at, section -> at + 1 + section.apps.size } }
    val density = LocalDensity.current
    val rowHeight = state.settings.itemSize.metrics.height
    val left = state.settings.railOnLeft

    BoxWithConstraints(modifier.bleeding(bleed).fillMaxSize()) {
        val viewport = maxHeight - bleed.top - bleed.bottom
        LaunchedEffect(selected, sections, rowHeight) {
            val section = selected?.let(sections::getOrNull) ?: return@LaunchedEffect
            with(density) {
                val thumb = railTop + railHeight * ((selected + 0.5f) / sections.size)
                val top = groupTop(
                    thumbY = (thumb - HeaderHeight - rowHeight / 2).toPx(),
                    groupHeight = (HeaderHeight + rowHeight * section.apps.size).toPx(),
                    viewportBottom = viewport.toPx(),
                    minTop = 24.dp.toPx(),
                )
                // A negative offset leaves room above the header, filled by the letters before it.
                listState.scrollToItem(headerIndex[selected], (railTop.toPx() - top).roundToInt())
            }
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = railTop + bleed.top, bottom = viewport / 2 + bleed.bottom),
            modifier = Modifier.fillMaxSize().fadingUnderStatusBar(bleed).absolutePadding(
                left = if (left) RailWidth else 0.dp,
                right = if (left) 0.dp else RailWidth,
            ),
        ) {
            sections.forEachIndexed { i, section ->
                item(key = "letter ${section.letter}", contentType = "letter") {
                    Text(
                        section.letter,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HeaderHeight)
                            .wrapContentHeight(Alignment.Bottom)
                            .padding(start = 28.dp, bottom = 4.dp)
                            .alpha(emphasis(selected, i))
                            .semantics { heading() },
                    )
                }
                items(section.apps, key = { it.key }, contentType = { "app" }) { app ->
                    AppRow(
                        app,
                        state.settings,
                        { onOpen(app) },
                        { onMenu(app) },
                        preview = state.previewOf(app),
                        onReply = { onReply(app) },
                        onClose = { onClose(app) }.takeIf { state.isOpen(app) },
                        onClear = onClear,
                        modifier = Modifier.alpha(emphasis(selected, i)),
                    )
                }
            }
        }
    }
}

@Composable
private fun emphasis(selected: Int?, section: Int): Float {
    val value by animateFloatAsState(if (selected == null || selected == section) 1f else 0.16f, label = "emphasis")
    return value
}
