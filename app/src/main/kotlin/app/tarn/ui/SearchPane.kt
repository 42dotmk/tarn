package app.tarn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import app.tarn.core.Person
import app.tarn.core.sectionLetter
import app.tarn.data.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tarn.LauncherState
import app.tarn.R
import app.tarn.core.AppEntry
import app.tarn.core.PastSearch
import app.tarn.core.SearchPlace
import app.tarn.core.searchApps
import app.tarn.core.searchPeople

/** Results build upwards from the field, so the best match sits closest to the keyboard. */
@Composable
fun SearchPane(
    state: LauncherState,
    onMenu: (AppEntry) -> Unit,
    onReply: (AppEntry) -> Unit,
    onCloseApp: (AppEntry) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** Whether something open on top of the search, such as an app's menu, is why the keyboard went away. */
    covered: Boolean = false,
    host: LauncherHost,
    initialQuery: String = "",
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    var query by remember { mutableStateOf(initialQuery) }
    val results = remember(query, state.searchable) { searchApps(state.searchable, query) }
    val people = remember(query, state.people) { searchPeople(state.people, query) }
    val past = remember(state.history, state.apps, state.focus, state.hidden) { pastRows(state) }
    val onOpen = { app: AppEntry ->
        host.remember(PastSearch.App(app.key))
        host.open(app)
    }
    val onSearchIn = { place: SearchPlace, text: String ->
        host.remember(PastSearch.Elsewhere(text, place))
        host.searchIn(place, text)
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    CloseWithKeyboard(covered, onClose)

    Column(modifier.fillMaxSize().imePadding()) {
        Box(Modifier.weight(1f)) {
            Mirrored(state.settings) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
                    if (query.isNotBlank() && results.isEmpty() && people.isEmpty()) {
                        Column {
                            Text(
                                stringResource(if (state.people.isEmpty()) R.string.search_none else R.string.search_none_all, query.trim()),
                                style = type.titleMedium,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(start = 28.dp, end = 28.dp, bottom = 8.dp),
                            )
                            PlaceRow(stringResource(R.string.search_play), SearchPlace.PLAY_STORE, state.settings, { onSearchIn(SearchPlace.PLAY_STORE, query.trim()) })
                            PlaceRow(stringResource(R.string.search_web), SearchPlace.WEB, state.settings, { onSearchIn(SearchPlace.WEB, query.trim()) })
                        }
                    }
                    LazyColumn(reverseLayout = true, modifier = Modifier.fillMaxWidth()) {
                        if (query.isBlank()) items(past, key = { it.search.id }) { row ->
                            val onForget = { host.forget(row.search) }
                            when (val search = row.search) {
                                is PastSearch.App -> row.app?.let { app ->
                                    HistoryRow(app.label, state.settings, { onOpen(app) }, onForget) { AppIconImage(app, state.settings, it) }
                                }
                                is PastSearch.Elsewhere -> PlaceRow(search.query, search.place, state.settings, { onSearchIn(search.place, search.query) }, onForget)
                            }
                        }
                        items(results, key = { it.key }) { app ->
                            AppRow(app, state.settings, { onOpen(app) }, { onMenu(app) }, preview = state.previewOf(app), onReply = { onReply(app) }, onClose = { onCloseApp(app) }.takeIf { state.isOpen(app) }, onClear = host::clear)
                        }
                        items(people, key = { "person ${it.id}" }) { person -> PersonRow(person, state.settings, host) }
                    }
                }
            }
        }
        TextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).focusRequester(focus),
            textStyle = type.titleMedium,
            singleLine = true,
            shape = CircleShape,
            placeholder = { Text(stringResource(if (state.people.isEmpty()) R.string.search_apps else R.string.search_all), style = type.titleMedium) },
            leadingIcon = {
                IconButton(onClose) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton({ query = "" }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear)) }
                }
            },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { results.firstOrNull()?.let(onOpen) ?: people.firstOrNull()?.let(host::openPerson) }),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        )
    }
}

/**
 * Android spends the first Back on hiding the keyboard, without telling the app. Leaving search as
 * soon as the keyboard goes makes that one Back enough.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CloseWithKeyboard(covered: Boolean, onClose: () -> Unit) {
    // The target changes when the keyboard starts to leave, not once it has slid away.
    val open = WindowInsets.imeAnimationTarget.getBottom(LocalDensity.current) > 0
    val focused = LocalWindowInfo.current.isWindowFocused
    var wasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (wasOpen && !open && focused && !covered) onClose()
        wasOpen = open
    }
}

private class PastRow(val search: PastSearch, val app: AppEntry?)

/** Leaves out apps that are gone, hidden, or not part of the focus that is on. */
private fun pastRows(state: LauncherState): List<PastRow> {
    val apps = state.searchable.filter { it.key !in state.settings.hidden }.associateBy { it.key }
    return state.history.mapNotNull { search ->
        when (search) {
            is PastSearch.App -> apps[search.key]?.let { PastRow(search, it) }
            is PastSearch.Elsewhere -> PastRow(search, null)
        }
    }
}

/** Looks for something outside the phone. With [onForget] it is an earlier search. */
@Composable
private fun PlaceRow(text: String, place: SearchPlace, settings: Settings, onClick: () -> Unit, onForget: (() -> Unit)? = null) {
    val name = stringResource(if (place == SearchPlace.WEB) R.string.search_web else R.string.search_play)
    HistoryRow(text, settings, onClick, onForget, always = true) { size ->
        Box(Modifier.size(size).background(MaterialTheme.colorScheme.surfaceContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(
                painterResource(if (place == SearchPlace.WEB) R.drawable.ic_web else R.drawable.ic_store),
                name.takeIf { onForget != null },
                Modifier.size(size * 0.6f),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun HistoryRow(
    text: String,
    settings: Settings,
    onClick: () -> Unit,
    /** Shows an x that takes the row out of the history. */
    onForget: (() -> Unit)?,
    /** Whether the icon says something the text doesn't, so it stays when app icons are off. */
    always: Boolean = false,
    icon: @Composable (Dp) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val metrics = settings.itemSize.metrics
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = metrics.height).padding(start = 28.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(metrics.gap),
    ) {
        if (settings.showIcons || always) icon(metrics.icon)
        Text(
            text,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = metrics.text, lineHeight = metrics.line),
            color = colors.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onForget != null) IconButton(onForget) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.history_forget, text), Modifier.size(20.dp), tint = colors.onSurfaceVariant)
        }
    }
}

/** Someone from the contacts. A tap opens their card, which has their other numbers and apps. */
@Composable
private fun PersonRow(person: Person, settings: Settings, host: LauncherHost) {
    val colors = MaterialTheme.colorScheme
    val metrics = settings.itemSize.metrics
    Row(
        Modifier.fillMaxWidth().clickable { host.openPerson(person) }.heightIn(min = metrics.height).padding(start = 28.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(metrics.gap),
    ) {
        if (settings.showIcons) {
            Box(Modifier.size(metrics.icon).background(colors.surfaceContainer, CircleShape), contentAlignment = Alignment.Center) {
                Text(sectionLetter(person.name), style = MaterialTheme.typography.labelLarge, color = colors.onBackground, modifier = Modifier.clearAndSetSemantics { })
            }
        }
        Text(
            person.name,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = metrics.text, lineHeight = metrics.line),
            color = colors.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Row {
            IconButton({ host.call(person) }) { Icon(painterResource(R.drawable.ic_call), stringResource(R.string.call, person.name), tint = colors.onSurfaceVariant) }
            IconButton({ host.message(person) }) { Icon(painterResource(R.drawable.ic_message), stringResource(R.string.message, person.name), tint = colors.onSurfaceVariant) }
        }
    }
}
