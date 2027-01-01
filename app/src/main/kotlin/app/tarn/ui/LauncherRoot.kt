package app.tarn.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.tarn.LauncherState
import app.tarn.Screen
import app.tarn.core.AppEntry
import app.tarn.core.CalendarEvent
import app.tarn.core.FocusId
import app.tarn.core.PastSearch
import app.tarn.core.Person
import app.tarn.core.SearchPlace
import app.tarn.core.railIndexAt
import app.tarn.data.AssistantShortcut
import app.tarn.data.Backdrop
import app.tarn.data.Background
import app.tarn.data.Conversation
import app.tarn.data.Settings
import app.tarn.data.WidgetOffer
import kotlinx.coroutines.delay

/** Whether the user has allowed something Android guards. Some builds leave a permission out altogether. */
enum class Access { NOT_IN_BUILD, MISSING, GRANTED }

/** Everything the screens ask of the activity. */
interface LauncherHost : AppActions {
    fun open(app: AppEntry)
    fun openClock()
    fun openCalendar()
    /** Looks for something in the user's own browser or in the Play Store. */
    fun searchIn(place: SearchPlace, query: String)
    fun remember(search: PastSearch)
    fun forget(search: PastSearch)
    fun clearHistory()
    fun makeDefaultHome()
    fun openPreviewAccess()
    /** The user has read what Tarn does with notifications and wants it. */
    fun agreeToPreviews()
    fun openPrivacyPolicy()
    /** Starts an email in the user's own mail app. */
    fun sendFeedback()
    fun openAndroidSettings()
    /** Shows the assistant chosen in Android's settings, whichever app that is, or the shortcut picked instead. */
    fun openAssistant()
    /** What else that button could open. Null while Android keeps it from Tarn. */
    fun assistantShortcuts(): List<AssistantShortcut>?
    fun turnPhoneGrey(on: Boolean)
    /** Grants the permission for that through Shizuku. */
    fun allowPhoneGrey()
    fun showOpenApps(on: Boolean)
    /** Opens whatever is still missing for that. */
    fun setUpOpenApps()
    /** Looks again whether the permission for that has been granted. */
    fun checkGreyAccess()
    fun choosePicture()
    fun change(change: (Settings) -> Settings)
    fun moveFavourite(app: AppEntry, step: Int)
    fun reorderFavourites(order: List<String>)
    /** Sends what the user typed. False if the app no longer takes a reply. */
    fun reply(app: AppEntry, conversation: Conversation, text: String): Boolean
    fun addWidget(offer: WidgetOffer)
    fun setUpWidget(id: Int)
    fun removeWidget(id: Int)
    /** These two ask for the permission first if it is missing. */
    fun showNextEvent(on: Boolean)
    fun findPeople(on: Boolean)
    fun openEvent(event: CalendarEvent)
    fun openPerson(person: Person)
    fun call(person: Person)
    fun message(person: Person)
    fun startFocus(id: FocusId)
    fun endFocus()
    fun useDoubleTap(on: Boolean)
    fun turnScreenOff()
    fun saveBackup()
    fun restoreBackup()
}

@Composable
fun LauncherRoot(
    state: LauncherState,
    screen: Screen,
    clock: ClockFace,
    backdrop: Backdrop?,
    isDefaultHome: Boolean,
    previewsAllowed: Boolean,
    homePresses: Int,
    host: LauncherHost,
    greyAllowed: Boolean = false,
    calendar: Access = Access.MISSING,
    contacts: Access = Access.MISSING,
    onScreen: (Screen) -> Unit,
) = TarnTheme(state.settings) {
    val colors = MaterialTheme.colorScheme
    var menuFor by remember { mutableStateOf<String?>(null) }
    var editingWidget by remember { mutableStateOf<Int?>(null) }
    var letter by remember { mutableStateOf<Int?>(null) }
    var replyFor by remember { mutableStateOf<String?>(null) }
    var choosingFor by remember { mutableStateOf(FocusId.WORK) }
    val drafts = remember { mutableStateMapOf<String, String>() }
    val openReply = { app: AppEntry -> replyFor = app.key }
    val openMenu = { app: AppEntry -> menuFor = app.key }

    // Pressing Home clears whatever is open over the home screen.
    LaunchedEffect(homePresses) {
        menuFor = null
        replyFor = null
        editingWidget = null
    }
    LaunchedEffect(screen) { if (screen != Screen.HOME) editingWidget = null }

    // The home screen only shows the letters around a touch on their side.
    var touchingSide by remember { mutableStateOf(false) }
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(screen, touchingSide, revealed) {
        if (screen != Screen.HOME) revealed = false
        if (revealed && !touchingSide) {
            delay(REVEAL_MILLIS)
            revealed = false
        }
    }
    val keepers = remember { TouchKeepers() }
    var area by remember { mutableStateOf<LayoutCoordinates?>(null) }
    BackHandler {
        editingWidget = null
        onScreen(
            when (screen) {
                Screen.FAVOURITES, Screen.WIDGETS, Screen.COLOUR, Screen.FOCUS -> Screen.SETTINGS
                Screen.FOCUS_APPS -> Screen.FOCUS
                else -> Screen.HOME
            },
        )
    }

    CompositionLocalProvider(LocalContentColor provides colors.onBackground, LocalTouchKeepers provides keepers) {
        BackdropLayer(state.settings, backdrop, home = screen == Screen.HOME && letter == null)
        val bleed = systemBleed()
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding().displayCutoutPadding()) {
            val fullHeight = with(LocalDensity.current) { maxHeight.toPx() }
            val onLeft by rememberUpdatedState(state.settings.railOnLeft)
            val current by rememberUpdatedState(screen)
            val goTo by rememberUpdatedState(onScreen)
            val sections by rememberUpdatedState(state.sections)
            val height by rememberUpdatedState(fullHeight)
            when (screen) {
                Screen.HOME, Screen.APPS -> {
                    val wide = isWide(maxWidth, maxHeight)
                    // A phone on its side has little height, so the letters take all of it.
                    val railHeight = if (wide) maxHeight - 32.dp else maxHeight * 0.66f
                    val railHeightNow by rememberUpdatedState(with(LocalDensity.current) { railHeight.toPx() })
                    val railTop = maxHeight - railHeight - 16.dp
                    val gap = with(LocalDensity.current) { 16.dp.toPx() }
                    val railPixels = with(LocalDensity.current) { RailWidth.toPx() }
                    val reveal = Modifier.fillMaxSize().onGloballyPositioned { area = it }.revealGesture(
                        starts = { at, width ->
                            val inwards = if (onLeft) at.x else width - at.x
                            // Letters that already show take their own touches, so a tap on one opens it.
                            val onLetters = revealed && inwards <= railPixels && at.y in height - gap - railHeightNow..height - gap
                            val reveals = current == Screen.HOME && sections.isNotEmpty() && editingWidget == null &&
                                inwards <= minOf(width.toFloat(), height) * REVEAL_SHARE && !onLetters
                            if (reveals) keepers.touch(at, area) else SideTouch.IGNORED
                        },
                        onDown = {
                            touchingSide = true
                            revealed = true
                        },
                        onSlide = { y ->
                            letter = railIndexAt(y - (height - railHeightNow - gap), railHeightNow, sections.size)
                            goTo(Screen.APPS)
                        },
                        onEnd = {
                            touchingSide = false
                            letter = null
                        },
                    )
                    Box(reveal) {
                        Mirrored(state.settings) {
                            if (screen == Screen.HOME) {
                                HomePane(
                                    state, clock, host::open, openMenu, openReply, host::reorderFavourites, host::openClock, host::openCalendar,
                                    editingWidget = editingWidget,
                                    onEditWidget = { editingWidget = it },
                                    host = host,
                                    bleed = bleed,
                                    onSearch = { onScreen(Screen.SEARCH) },
                                    onSettings = { onScreen(Screen.SETTINGS) },
                                    lettersShown = revealed,
                                    wide = wide,
                                    onChooseFavourites = {
                                        val focus = state.focus
                                        if (focus != null) choosingFor = focus.id
                                        onScreen(if (focus != null) Screen.FOCUS_APPS else Screen.FAVOURITES)
                                    },
                                )
                            } else {
                                AppsPane(state, letter, railTop, railHeight, bleed, host::open, openMenu, openReply, { host.close(listOf(it)) }, host::clear)
                            }
                        }
                        DepthRail(
                            sections = state.sections,
                            selected = letter,
                            onLeft = state.settings.railOnLeft,
                            onSelect = {
                                letter = it
                                onScreen(Screen.APPS)
                            },
                            onRelease = { letter = null },
                            onOpenAll = { onScreen(Screen.APPS) },
                            halo = colors.background.takeIf { state.settings.background != Background.PLAIN },
                            shown = screen == Screen.APPS || revealed,
                            modifier = Modifier
                                .align(if (state.settings.railOnLeft) AbsoluteAlignment.TopLeft else AbsoluteAlignment.TopRight)
                                .offset(y = railTop)
                                .height(railHeight),
                        )
                    }
                }
                Screen.SEARCH -> SearchPane(state, openMenu, openReply, { host.close(listOf(it)) }, { onScreen(Screen.HOME) }, covered = menuFor != null || replyFor != null, host = host)
                Screen.SETTINGS -> SettingsPane(
                    state, backdrop, isDefaultHome, previewsAllowed, host::change, host::makeDefaultHome, host::openPreviewAccess, host::choosePicture,
                    onAgreeToPreviews = host::agreeToPreviews,
                    onPrivacyPolicy = host::openPrivacyPolicy,
                    onFavourites = { onScreen(Screen.FAVOURITES) },
                    onWidgets = { onScreen(Screen.WIDGETS) },
                    onUnhide = host::toggleHidden,
                    greyAllowed = greyAllowed,
                    onGreyPhone = host::turnPhoneGrey,
                    onCheckGreyAccess = host::checkGreyAccess,
                    onAllowGrey = host::allowPhoneGrey,
                    onOpenApps = host::showOpenApps,
                    onSetUpOpenApps = host::setUpOpenApps,
                    onInColour = { onScreen(Screen.COLOUR) },
                    host = host,
                    calendar = calendar,
                    contacts = contacts,
                    onFocus = { onScreen(Screen.FOCUS) },
                    onBack = { onScreen(Screen.HOME) },
                )
                Screen.WIDGETS -> WidgetPicker(state.settings, host::addWidget, { onScreen(Screen.SETTINGS) })
                Screen.COLOUR -> ColourPane(state, host::toggleInColour, { onScreen(Screen.SETTINGS) })
                Screen.FOCUS -> FocusPane(
                    state, greyAllowed, host,
                    onApps = {
                        choosingFor = it
                        onScreen(Screen.FOCUS_APPS)
                    },
                    onBack = { onScreen(Screen.SETTINGS) },
                )
                Screen.FOCUS_APPS -> FocusAppsPane(state, choosingFor, host, { onScreen(Screen.FOCUS) })
                Screen.FAVOURITES -> FavouritesPane(state, host::toggleFavourite, host::moveFavourite, { onScreen(Screen.SETTINGS) })
            }
        }
        // Looked up by key so the sheet follows a rename and closes when the app is uninstalled.
        state.apps.find { it.key == menuFor }?.let { app -> AppSheet(app, state.settings, host, state.isOpen(app), state.previewOf(app)?.conversations.orEmpty()) { menuFor = null } }
        state.apps.find { it.key == replyFor }?.let { app ->
            ReplySheet(
                app,
                state.previewOf(app)?.conversations.orEmpty(),
                drafts,
                onClear = { host.clear(listOf(it)) },
                onSend = { conversation, text -> host.reply(app, conversation, text) },
                onOpen = {
                    replyFor = null
                    host.open(app)
                },
                onDismiss = { replyFor = null },
            )
        }
    }
}
