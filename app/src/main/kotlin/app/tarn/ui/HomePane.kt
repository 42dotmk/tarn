package app.tarn.ui

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.tarn.LauncherState
import app.tarn.R
import app.tarn.core.AppEntry
import app.tarn.core.CalendarEvent
import app.tarn.core.Focus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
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
    val now = Date()
    val alarm = context.getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime
        ?.takeIf { it - now.time < 24 * 60 * 60 * 1000L }
    return ClockFace(
        // The AM/PM mark is left off the large clock; the alarm below keeps it.
        time = formatTime(context, now).filter { it.isDigit() || it == ':' || it == '.' },
        date = format("EEEEdMMMM", now),
        alarm = alarm?.let { formatTime(context, Date(it)) },
    )
}

/** A time of day the way the user's locale and 12/24-hour choice write it. */
internal fun formatTime(context: Context, at: Date): String {
    val skeleton = if (DateFormat.is24HourFormat(context)) "Hm" else "hm"
    return DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton), at).toString()
}

private val IconBarHeight = 72.dp

/** How far app rows stay from the edge of the screen. */
private val ListMargin = 28.dp

/** The least room above and below the favourites when they have a column to themselves. */
private val WideMargin = 12.dp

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
    lettersShown: Boolean,
    /** Puts the clock and widgets beside the favourites instead of above them. */
    wide: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    val settings = state.settings
    // A touch that picks something up, to drag it or to change a widget, never also counts as a pull for the search.
    var pickedUp by remember { mutableStateOf(false) }
    val editing by rememberUpdatedState(editingWidget != null)
    val search by rememberUpdatedState(onSearch)
    val pullSearch = remember { { if (!pickedUp && !editing) search() } }
    var home by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var closing by remember { mutableStateOf(false) }
    if (closing) NotMirrored { CloseAllDialog(state, host) { closing = false } }
    var ending by remember { mutableStateOf(false) }
    if (ending) state.focus?.let { focus -> NotMirrored { EndFocusDialog(focus, host::endFocus) { ending = false } } }
    var widgetArea by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        modifier
            .bleeding(bleed)
            .onGloballyPositioned { home = it }
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    pickedUp = false
                }
            }
            .pointerInput(settings.doubleTap) {
                // Widgets handle touches themselves, but as Android views they can't say so here.
                fun onWidget(at: Offset): Boolean {
                    val area = home?.let { h -> widgetArea?.takeIf { it.isAttached }?.let { h.localBoundingBoxOf(it) } }
                    return area != null && at in area
                }
                val sleep = { at: Offset -> if (!onWidget(at)) host.turnScreenOff() }
                detectTapGestures(
                    onDoubleTap = sleep.takeIf { settings.doubleTap },
                    onLongPress = { at -> if (!onWidget(at)) onSettings() },
                )
            }
            .pointerInput(Unit) {
                var travelled = 0f
                detectVerticalDragGestures(
                    onDragStart = { travelled = 0f },
                    onDragEnd = { if (travelled < -64.dp.toPx()) pullSearch() },
                ) { change, amount ->
                    change.consume()
                    travelled += amount
                }
            },
    ) {
        val besideLetters = Modifier.absolutePadding(
            left = if (settings.railOnLeft) RailWidth else 0.dp,
            right = if (settings.railOnLeft) 0.dp else RailWidth,
        )
        var viewport by remember { mutableStateOf<LayoutCoordinates?>(null) }
        val header = @Composable {
            Column {
                ClockHeader(clock, onClock, onDate, state.nextEvent, host::openEvent, state.focus) { ending = true }
                if (settings.widgets.isNotEmpty()) {
                    Box(Modifier.padding(start = 24.dp, bottom = 24.dp)) {
                        NotMirrored {
                            WidgetStack(
                                settings, editingWidget, { pickedUp = true; onEditWidget(it) }, host,
                                Modifier.onGloballyPositioned { widgetArea = it }.keepsTouches(),
                            )
                        }
                    }
                }
            }
        }
        val favourites = @Composable { covered: Bleed ->
            when {
                state.favourites.isNotEmpty() -> FavouriteList(state, scroll, { viewport }, covered, onOpen, onMenu, onReply, { host.close(listOf(it)) }, host::clear, onReorder, onHold = { pickedUp = true })
                state.loaded -> NoFavourites(state.focus, onChooseFavourites)
            }
        }
        val underIcons = Bleed(bleed.top, bleed.bottom + IconBarHeight)
        val buttons = @Composable {
            Row(
                // Each icon sits 12 dp inside its button.
                Modifier.height(IconBarHeight).padding(horizontal = ListMargin - 12.dp).keepsTouches(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // At the far end, so that switching it on or off leaves the others in place.
                if (settings.assistant) {
                    IconButton(host::openAssistant) {
                        Icon(painterResource(R.drawable.ic_mic), stringResource(R.string.assistant_open), tint = colors.onSurfaceVariant)
                    }
                }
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
        // Lists run behind the icons and system bars to the edges of the screen.
        if (wide) {
            Row(besideLetters.fillMaxSize().fadingUnderStatusBar(bleed)) {
                // Nothing covers this side, so the favourites rest in the middle of its full height.
                val ends = Bleed(bleed.top + WideMargin, bleed.bottom + WideMargin)
                ScrollingColumn(scroll, pullSearch, ends, Arrangement.Center, Modifier.weight(1f).onGloballyPositioned { viewport = it }) { favourites(ends) }
                // The clock and buttons share the letters' side and lean towards it, as the favourites do towards theirs.
                // The letters show beside them, so the buttons can stay.
                val upright = LocalLayoutDirection.current
                val towardsLetters = if (settings.railOnLeft) LayoutDirection.Ltr else LayoutDirection.Rtl
                CompositionLocalProvider(LocalLayoutDirection provides towardsLetters) {
                    Box(Modifier.weight(1f)) {
                        ScrollingColumn(rememberScrollState(), pullSearch, underIcons, Arrangement.Top, Modifier.fillMaxSize()) { header() }
                        Box(Modifier.align(Alignment.BottomStart).padding(bottom = bleed.bottom)) {
                            // In the same order as upright.
                            CompositionLocalProvider(LocalLayoutDirection provides upright) { buttons() }
                        }
                    }
                }
            }
        } else {
            // The clock and favourites scroll as one. When they fit, the favourites rest above the icons, by the thumb.
            ScrollingColumn(
                scroll, pullSearch, underIcons, Arrangement.SpaceBetween,
                besideLetters.fillMaxSize().fadingUnderStatusBar(bleed).onGloballyPositioned { viewport = it },
            ) {
                header()
                favourites(underIcons)
            }
            // Across from the app names, as far from the edge as they are. The letters need this place while they show.
            AnimatedVisibility(
                !lettersShown,
                Modifier.align(Alignment.BottomEnd).padding(bottom = bleed.bottom),
                enter = fadeIn(),
                exit = fadeOut(tween(90)),
            ) { buttons() }
        }
    }
}

/** One scrolling part of the home screen. What fits is spread over the height that [covered] leaves. */
@Composable
private fun ScrollingColumn(
    scroll: ScrollState,
    onPull: () -> Unit,
    covered: Bleed,
    arrangement: Arrangement.Vertical,
    modifier: Modifier,
    content: @Composable () -> Unit,
) = BoxWithConstraints(modifier) {
    Column(
        Modifier.fillMaxWidth().onPullUp(scroll, onPull).verticalScroll(scroll, enabled = scroll.maxValue > 0).heightIn(min = maxHeight)
            .padding(top = covered.top, bottom = covered.bottom),
        verticalArrangement = arrangement,
    ) { content() }
}

@Composable
private fun NoFavourites(focus: Focus?, onChoose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Column(
        Modifier.padding(start = 28.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(focus?.let { stringResource(R.string.focus_empty_title, stringResource(it.id.title)) } ?: stringResource(R.string.home_empty_title), style = type.headlineSmall, color = colors.onBackground)
        Text(stringResource(if (focus != null) R.string.focus_empty_body else R.string.home_empty_body), style = type.bodyLarge, color = colors.onSurfaceVariant)
        Button(onChoose, Modifier.padding(top = 6.dp).keepsTouches()) {
            Text(stringResource(if (focus != null) R.string.focus_choose else R.string.choose_favourites), style = type.labelLarge)
        }
    }
}

@Composable
private fun ClockHeader(
    clock: ClockFace,
    onClock: () -> Unit,
    onDate: () -> Unit,
    event: CalendarEvent?,
    onEvent: (CalendarEvent) -> Unit,
    focus: Focus?,
    onFocus: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Column(Modifier.padding(start = 24.dp, top = 36.dp, bottom = 24.dp)) {
        // A gap stands in for the colon; screen readers still get the time as it is normally written.
        // Hours come before minutes in every language and on either side.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                Modifier.keepsTouches().clip(MaterialTheme.shapes.large).clickable(onClick = onClock)
                    .clearAndSetSemantics { contentDescription = clock.time },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                clock.time.split(':', '.').forEach { part ->
                    Text(part, style = type.displayLarge, color = colors.onBackground, maxLines = 1)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(start = 4.dp)) {
            Text(clock.date, style = type.labelLarge, color = colors.onBackground, modifier = Modifier.keepsTouches().clickable(onClick = onDate))
            clock.alarm?.let {
                Text(stringResource(R.string.next_alarm, it), style = type.labelLarge, color = colors.onSurfaceVariant)
            }
        }
        if (event != null) {
            Text(
                eventLine(event),
                style = type.labelLarge,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.keepsTouches().clickable { onEvent(event) }.padding(start = 4.dp, top = 6.dp, bottom = 6.dp),
            )
        }
        if (focus != null) {
            Text(
                stringResource(R.string.focus_is_on, stringResource(focus.id.title)),
                style = type.labelLarge,
                color = colors.onBackground,
                modifier = Modifier.keepsTouches().clickable(onClick = onFocus).padding(start = 4.dp, top = 6.dp, bottom = 6.dp),
            )
        }
    }
}

@Composable
private fun eventLine(event: CalendarEvent): String {
    val time = formatTime(LocalContext.current, Date(event.begin))
    val title = event.title.ifEmpty { stringResource(R.string.event_untitled) }
    // Only ever within a day from now, so a later date means tomorrow.
    val day = Instant.ofEpochMilli(event.begin).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = !day.isAfter(LocalDate.now())
    return stringResource(if (today) R.string.event_today else R.string.event_tomorrow, time, title)
}
