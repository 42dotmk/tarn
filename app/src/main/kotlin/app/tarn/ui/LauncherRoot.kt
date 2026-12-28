package app.tarn.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tarn.LauncherState
import app.tarn.Screen
import app.tarn.core.AppEntry
import app.tarn.data.Settings

/** Everything the screens ask of the activity. */
interface LauncherHost : AppActions {
    fun open(app: AppEntry)
    fun openClock()
    fun openCalendar()
    fun searchWeb(query: String)
    fun makeDefaultHome()
    fun openPreviewAccess()
    fun change(change: (Settings) -> Settings)
    fun moveFavourite(app: AppEntry, step: Int)
}

@Composable
fun LauncherRoot(
    state: LauncherState,
    screen: Screen,
    clock: ClockFace,
    isDefaultHome: Boolean,
    previewsAllowed: Boolean,
    homePresses: Int,
    host: LauncherHost,
    onScreen: (Screen) -> Unit,
) = TarnTheme(state.settings) {
    val colors = MaterialTheme.colorScheme
    var menuFor by remember { mutableStateOf<String?>(null) }
    var letter by remember { mutableStateOf<Int?>(null) }
    val openMenu = { app: AppEntry -> menuFor = app.key }

    // Pressing Home clears whatever is open over the home screen.
    LaunchedEffect(homePresses) { menuFor = null }
    BackHandler { onScreen(if (screen == Screen.FAVOURITES) Screen.SETTINGS else Screen.HOME) }

    // Lists need a solid ground; the home screen may let the wallpaper through.
    val ground = when {
        !state.settings.showWallpaper -> 1f
        screen == Screen.HOME && letter == null -> 0.5f
        else -> 0.88f
    }
    CompositionLocalProvider(LocalContentColor provides colors.onBackground) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(colors.background.copy(alpha = ground)).systemBarsPadding().displayCutoutPadding(),
        ) {
            when (screen) {
                Screen.HOME, Screen.APPS -> {
                    val railHeight = maxHeight * 0.66f
                    val railTop = maxHeight - railHeight - 16.dp
                    if (screen == Screen.HOME) {
                        HomePane(
                            state, clock, host::open, openMenu, host::openClock, host::openCalendar,
                            onSearch = { onScreen(Screen.SEARCH) },
                            onSettings = { onScreen(Screen.SETTINGS) },
                            onChooseFavourites = { onScreen(Screen.FAVOURITES) },
                        )
                    } else {
                        AppsPane(state, letter, railTop, railHeight, host::open, openMenu)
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
                        modifier = Modifier
                            .align(if (state.settings.railOnLeft) AbsoluteAlignment.TopLeft else AbsoluteAlignment.TopRight)
                            .offset(y = railTop)
                            .height(railHeight),
                    )
                }
                Screen.SEARCH -> SearchPane(state, host::open, openMenu, host::searchWeb, { onScreen(Screen.HOME) })
                Screen.SETTINGS -> SettingsPane(
                    state, isDefaultHome, previewsAllowed, host::change, host::makeDefaultHome, host::openPreviewAccess,
                    onFavourites = { onScreen(Screen.FAVOURITES) },
                    onUnhide = host::toggleHidden,
                    onBack = { onScreen(Screen.HOME) },
                )
                Screen.FAVOURITES -> FavouritesPane(state, host::toggleFavourite, host::moveFavourite, { onScreen(Screen.SETTINGS) })
            }
        }
        // Looked up by key so the sheet follows a rename and closes when the app is uninstalled.
        state.apps.find { it.key == menuFor }?.let { app -> AppSheet(app, state.settings, host) { menuFor = null } }
    }
}
