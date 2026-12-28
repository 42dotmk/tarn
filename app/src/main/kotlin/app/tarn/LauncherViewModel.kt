package app.tarn

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tarn.core.AppEntry
import app.tarn.core.Section
import app.tarn.core.buildSections
import app.tarn.data.NotificationListener
import app.tarn.data.Preview
import app.tarn.data.Settings
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

enum class Screen { HOME, APPS, SEARCH, SETTINGS, FAVOURITES }

data class LauncherState(
    val loaded: Boolean = false,
    val settings: Settings = Settings(),
    /** Every app, hidden ones included. */
    val apps: List<AppEntry> = emptyList(),
    val sections: List<Section> = emptyList(),
    val favourites: List<AppEntry> = emptyList(),
    val hidden: List<AppEntry> = emptyList(),
    val previews: Map<String, Preview> = emptyMap(),
) {
    fun previewOf(app: AppEntry): Preview? =
        previews[NotificationListener.previewKey(app.packageName, app.userSerial)]
}

fun launcherState(
    loadedApps: List<AppEntry>?,
    settings: Settings,
    previews: Map<String, Preview> = emptyMap(),
    locale: Locale = Locale.getDefault(),
): LauncherState {
    val apps = loadedApps.orEmpty().map { it.copy(customLabel = settings.customLabels[it.key]) }
    val byKey = apps.associateBy { it.key }
    val (hidden, visible) = apps.partition { it.key in settings.hidden }
    return LauncherState(
        loaded = loadedApps != null,
        settings = settings,
        apps = apps,
        sections = buildSections(visible, locale),
        favourites = settings.favourites.mapNotNull { byKey[it] },
        hidden = hidden.sortedBy { it.label.lowercase(locale) },
        previews = previews,
    )
}

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val tarn = app as TarnApp

    val state: StateFlow<LauncherState> =
        combine(tarn.apps.apps, tarn.settings.settings, NotificationListener.previews) { apps, settings, previews ->
            launcherState(apps, settings, previews)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, LauncherState(settings = tarn.settings.settings.value))

    val screen = MutableStateFlow(Screen.HOME)

    /** Counts presses of the Home button, which also matter when the home screen is already showing. */
    val homePresses = MutableStateFlow(0)

    fun goHome() {
        screen.value = Screen.HOME
        homePresses.value++
    }
}
