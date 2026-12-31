package app.tarn

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tarn.core.CalendarEvent
import app.tarn.core.Focus
import app.tarn.core.Framing
import app.tarn.core.PastSearch
import app.tarn.core.Person
import app.tarn.core.nextEvent
import app.tarn.core.AppEntry
import app.tarn.core.Section
import app.tarn.core.buildSections
import app.tarn.data.Backdrop
import app.tarn.data.Background
import app.tarn.data.BackgroundStore
import app.tarn.data.Helper
import app.tarn.data.NotificationListener
import app.tarn.data.OpenApp
import app.tarn.data.asOpen
import app.tarn.data.Preview
import app.tarn.data.Settings
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private fun localTime(millis: Long) = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())

enum class Screen { HOME, APPS, SEARCH, SETTINGS, FAVOURITES, WIDGETS, COLOUR, FOCUS, FOCUS_APPS }

data class LauncherState(
    val loaded: Boolean = false,
    val settings: Settings = Settings(),
    /** Every app, hidden ones included. */
    val apps: List<AppEntry> = emptyList(),
    /** What the letters and the home screen show. While a [focus] is on, only its apps. */
    val sections: List<Section> = emptyList(),
    val favourites: List<AppEntry> = emptyList(),
    /** The same without regard to a focus, for the settings. */
    val allSections: List<Section> = sections,
    val allFavourites: List<AppEntry> = favourites,
    val focus: Focus? = null,
    val nextEvent: CalendarEvent? = null,
    val people: List<Person> = emptyList(),
    val hidden: List<AppEntry> = emptyList(),
    /** What the search was used for, newest first. It may name apps that are gone. */
    val history: List<PastSearch> = emptyList(),
    val previews: Map<String, Preview> = emptyMap(),
    /** The open apps, as far as Tarn can tell. */
    val open: List<AppEntry> = emptyList(),
    val helper: Helper = Helper.UNSUPPORTED,
) {
    /** What the search looks through. */
    val searchable: List<AppEntry> get() = if (focus == null) apps else apps.filter { it.key in focus.apps }

    fun isOpen(app: AppEntry) = open.any { it.key == app.key }

    fun previewOf(app: AppEntry): Preview? =
        previews[NotificationListener.previewKey(app.packageName, app.userSerial)]
}

fun launcherState(
    loadedApps: List<AppEntry>?,
    settings: Settings,
    previews: Map<String, Preview> = emptyMap(),
    locale: Locale = Locale.getDefault(),
    open: Set<OpenApp> = emptySet(),
    helper: Helper = Helper.UNSUPPORTED,
    focus: Focus? = null,
): LauncherState {
    val apps = loadedApps.orEmpty().map { it.copy(customLabel = settings.customLabels[it.key]) }
    val byKey = apps.associateBy { it.key }
    val (hidden, visible) = apps.partition { it.key in settings.hidden }
    val allSections = buildSections(visible, locale)
    val allFavourites = settings.favourites.mapNotNull { byKey[it] }
    return LauncherState(
        loaded = loadedApps != null,
        settings = settings,
        apps = apps,
        sections = if (focus == null) allSections else buildSections(visible.filter { it.key in focus.apps }, locale),
        favourites = if (focus == null) allFavourites else focus.apps.mapNotNull { byKey[it] },
        allSections = allSections,
        allFavourites = allFavourites,
        focus = focus,
        hidden = hidden.sortedBy { it.label.lowercase(locale) },
        previews = previews,
        open = if (settings.openApps) apps.filter { it.asOpen in open } else emptyList(),
        helper = helper,
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val tarn = app as TarnApp

    private val settingsNow = combine(tarn.settings.settings, tarn.minutes.now) { settings, now -> settings to settings.focusAt(localTime(now)) }
        .distinctUntilChanged()

    private val withApps =
        combine(tarn.apps.apps, settingsNow, NotificationListener.previews, tarn.openApps.open, tarn.openApps.helper) { apps, (settings, focus), previews, open, helper ->
            launcherState(apps, settings, previews, open = open, helper = helper, focus = focus)
        }

    val state: StateFlow<LauncherState> =
        combine(withApps, tarn.agenda.events, tarn.people.people, tarn.minutes.now, tarn.history.searches) { state, events, people, now, history ->
            state.copy(nextEvent = nextEvent(events, now), people = people, history = history)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, LauncherState(settings = tarn.settings.settings.value))

    val screen = MutableStateFlow(Screen.HOME)

    private val picture = tarn.settings.settings
        .map { if (it.background == Background.PICTURE) it.picture else null }
        .distinctUntilChanged()
        .mapLatest { name -> name?.let { tarn.backgrounds.load(it) } }

    val backdrop: StateFlow<Backdrop?> =
        combine(picture, tarn.settings.settings.map { it.frostBlur }.distinctUntilChanged()) { picture, blur -> picture to blur }
            .mapLatest { (picture, blur) -> picture?.let { BackgroundStore.backdropOf(it, blur) } }
            .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { tarn.settings.addStarters(tarn.apps.apps.filterNotNull().first(), tarn.apps.defaults()) }
        // Every minute, because a focus can begin or end and the calendar can change.
        viewModelScope.launch {
            combine(tarn.minutes.now, tarn.settings.settings.map { it.nextEvent }.distinctUntilChanged()) { _, wanted -> wanted }
                .collect { tarn.agenda.refresh(it) }
        }
        viewModelScope.launch { settingsNow.map { it.second }.distinctUntilChanged().collect { tarn.phoneGrey.refresh() } }
        viewModelScope.launch {
            combine(screen, tarn.settings.settings.map { it.people }.distinctUntilChanged()) { screen, wanted -> (screen == Screen.SEARCH) to wanted }
                .distinctUntilChanged()
                .collect { (searching, wanted) -> if (searching || !wanted) tarn.people.refresh(wanted) }
        }
    }

    /** Looks again at whatever may have changed while another app was in front. */
    fun refresh() {
        tarn.minutes.refresh()
        refreshOpenApps()
        if (tarn.settings.settings.value.doubleTap && tarn.openApps.helper.value == Helper.READY) viewModelScope.launch { tarn.openApps.wake() }
    }

    fun turnScreenOff(onFailure: () -> Unit) {
        viewModelScope.launch { if (!tarn.openApps.turnScreenOff()) onFailure() }
    }

    fun saveBackup(to: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(tarn.backup.save(to)) }
    }

    fun restoreBackup(from: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val restored = tarn.backup.restore(from)
            tarn.phoneGrey.refresh()
            onResult(restored)
        }
    }

    /** Makes the picture at [source] the background. */
    fun usePicture(source: Uri, onFailure: () -> Unit) {
        viewModelScope.launch {
            val name = tarn.backgrounds.import(source) ?: return@launch onFailure()
            tarn.settings.update { it.copy(background = Background.PICTURE, picture = name, framing = Framing()) }
            tarn.backgrounds.keepOnly(name)
        }
    }

    /** Looks again at what is open. Quiet when the feature is off or Shizuku isn't there. */
    fun refreshOpenApps() {
        val helper = tarn.openApps.checkHelper()
        if (helper == Helper.READY && tarn.settings.settings.value.openApps) viewModelScope.launch { tarn.openApps.refresh() }
    }

    /** Closes [apps] and tells how it went, going by Android's own list. */
    fun close(apps: List<AppEntry>, onResult: (left: List<AppEntry>) -> Unit) {
        viewModelScope.launch {
            val left = tarn.openApps.close(apps.mapTo(mutableSetOf()) { it.asOpen })
            onResult(apps.filter { it.asOpen in left })
        }
    }

    fun allowPhoneGrey() {
        viewModelScope.launch { tarn.openApps.allowPhoneGrey() }
    }

    /** The widget waiting for the user's permission or for its own set-up screen. */
    var newWidget: Int? = null

    /** Counts presses of the Home button, which also matter when the home screen is already showing. */
    val homePresses = MutableStateFlow(0)

    fun goHome() {
        screen.value = Screen.HOME
        homePresses.value++
    }
}
