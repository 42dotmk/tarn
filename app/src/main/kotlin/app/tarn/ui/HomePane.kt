package app.tarn.ui

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import app.tarn.LauncherState
import app.tarn.R
import app.tarn.core.AppEntry
import java.util.Date
import java.util.Locale

/** What the clock shows, already formatted for the user's locale and 12/24-hour choice. */
data class ClockFace(val time: String, val date: String, val alarm: String?)

@Composable
fun rememberClock(): ClockFace {
    val context = LocalContext.current
    var face by remember { mutableStateOf(readClock(context)) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                face = readClock(context)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
        }
        // These are all protected system broadcasts, so no export flag is needed.
        context.registerReceiver(receiver, filter)
        face = readClock(context)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return face
}

private fun readClock(context: Context): ClockFace {
    val locale = Locale.getDefault()
    fun format(skeleton: String, at: Date) = DateFormat.format(DateFormat.getBestDateTimePattern(locale, skeleton), at).toString()
    val timeSkeleton = if (DateFormat.is24HourFormat(context)) "Hm" else "hm"
    val now = Date()
    val alarm = context.getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime
        ?.takeIf { it - now.time < 24 * 60 * 60 * 1000L }
    return ClockFace(
        // The AM/PM mark is left off the large clock; the alarm below keeps it.
        time = format(timeSkeleton, now).filter { it.isDigit() || it == ':' || it == '.' },
        date = format("EEEEdMMMM", now),
        alarm = alarm?.let { format(timeSkeleton, Date(it)) },
    )
}

private val IconBarHeight = 72.dp

@Composable
fun HomePane(
    state: LauncherState,
    clock: ClockFace,
    onOpen: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
    onReply: (AppEntry) -> Unit,
    onReorder: (List<String>) -> Unit,
    onClock: () -> Unit,
    onDate: () -> Unit,
    editingWidget: Int?,
    onEditWidget: (Int?) -> Unit,
    host: LauncherHost,
    bleed: Bleed,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onChooseFavourites: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val scroll = rememberScrollState()
    val settings = state.settings
    var home by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var closing by remember { mutableStateOf(false) }
    if (closing) CloseAllDialog(state, host) { closing = false }
    var widgetArea by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        modifier
            .bleeding(bleed)
            .onGloballyPositioned { home = it }
            .fillMaxSize()
            .pointerInput(Unit) { 
                detectTapGestures(onLongPress = { at ->
                    // Widgets handle being held themselves, but as Android views they can't say so here.
                    val area = home?.let { h -> widgetArea?.takeIf { it.isAttached }?.let { h.localBoundingBoxOf(it) } }
                    if (area == null || at !in area) onSettings()
                })
            }
            .pointerInput(Unit) {
                var travelled = 0f
                detectVerticalDragGestures(
                    onDragStart = { travelled = 0f },
                    onDragEnd = { if (travelled < -64.dp.toPx()) onSearch() },
                ) { change, amount ->
                    change.consume()
                    travelled += amount
                }
            }
            .absolutePadding(
                left = if (settings.railOnLeft) RailWidth else 0.dp,
                right = if (settings.railOnLeft) 0.dp else RailWidth,
            ),
    ) {
        // The clock and favourites scroll as one, behind the icons and system bars to the edges of the screen.
        // When they fit, the favourites rest above the icons, by the thumb.
        var viewport by remember { mutableStateOf<LayoutCoordinates?>(null) }
        BoxWithConstraints(Modifier.fillMaxSize().fadingUnderStatusBar(bleed).onGloballyPositioned { viewport = it }) {
            Column(
                Modifier.fillMaxWidth().onPullUp(scroll, onSearch).verticalScroll(scroll, enabled = scroll.maxValue > 0).heightIn(min = maxHeight)
                    .padding(top = bleed.top, bottom = bleed.bottom + IconBarHeight),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    ClockHeader(clock, onClock, onDate)
                    if (settings.widgets.isNotEmpty()) {
                        WidgetStack(
                            settings, editingWidget, onEditWidget, host,
                            Modifier.padding(start = 24.dp, bottom = 24.dp).onGloballyPositioned { widgetArea = it }.keepsTouches(),
                        )
                    }
                }
                when {
                    state.favourites.isNotEmpty() -> FavouriteList(state, scroll, { viewport }, Bleed(bleed.top, bleed.bottom + IconBarHeight), onOpen, onMenu, onReply, { host.close(listOf(it)) }, onReorder)
                    state.loaded -> Column(
                        Modifier.padding(start = 28.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(stringResource(R.string.home_empty_title), style = type.headlineSmall, color = colors.onBackground)
                        Text(stringResource(R.string.home_empty_body), style = type.bodyLarge, color = colors.onSurfaceVariant)
                        Button(onChooseFavourites, Modifier.padding(top = 6.dp).keepsTouches()) {
                            Text(stringResource(R.string.choose_favourites), style = type.labelLarge)
                        }
                    }
                }
            }
        }

        // Next to the letter edge, on the side the thumb is.
        Row(
            Modifier
                .align(if (settings.railOnLeft) AbsoluteAlignment.BottomLeft else AbsoluteAlignment.BottomRight)
                .padding(bottom = bleed.bottom)
                .height(IconBarHeight)
                .padding(horizontal = 4.dp)
                .keepsTouches(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onSearch) {
                Icon(painterResource(R.drawable.ic_search), stringResource(R.string.search_apps), tint = colors.onSurfaceVariant)
            }
            IconButton(onSettings) {
                Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings), tint = colors.onSurfaceVariant)
            }
            IconButton(host::openAndroidSettings) {
                Icon(painterResource(R.drawable.ic_android_settings), stringResource(R.string.android_settings), tint = colors.onSurfaceVariant)
            }
            if (settings.openApps) {
                IconButton({ closing = true }) {
                    Icon(painterResource(R.drawable.ic_power), stringResource(R.string.close_all), tint = colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ClockHeader(clock: ClockFace, onClock: () -> Unit, onDate: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Column(Modifier.padding(start = 24.dp, top = 36.dp, bottom = 24.dp)) {
        // A gap stands in for the colon; screen readers still get the time as it is normally written.
        Row(
            Modifier.keepsTouches().clip(MaterialTheme.shapes.large).clickable(onClick = onClock)
                .clearAndSetSemantics { contentDescription = clock.time },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            clock.time.split(':', '.').forEach { part ->
                Text(part, style = type.displayLarge, color = colors.onBackground, maxLines = 1)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(start = 4.dp)) {
            Text(clock.date, style = type.labelLarge, color = colors.onBackground, modifier = Modifier.keepsTouches().clickable(onClick = onDate))
            clock.alarm?.let {
                Text(stringResource(R.string.next_alarm, it), style = type.labelLarge, color = colors.onSurfaceVariant)
            }
        }
    }
}
