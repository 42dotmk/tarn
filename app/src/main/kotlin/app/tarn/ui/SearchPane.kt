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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import app.tarn.LauncherState
import app.tarn.R
import app.tarn.core.AppEntry
import app.tarn.core.searchApps
import app.tarn.core.searchPeople

/** Results build upwards from the field, so the best match sits closest to the keyboard. */
@Composable
fun SearchPane(
    state: LauncherState,
    onOpen: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
    onReply: (AppEntry) -> Unit,
    onCloseApp: (AppEntry) -> Unit,
    onWeb: (String) -> Unit,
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
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    CloseWithKeyboard(covered, onClose)

    Column(modifier.fillMaxSize().imePadding()) {
        Box(Modifier.weight(1f)) {
            Mirrored(state.settings) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
                    if (query.isNotBlank() && results.isEmpty() && people.isEmpty()) {
                        Column(Modifier.padding(start = 28.dp, end = 28.dp, bottom = 12.dp)) {
                            Text(stringResource(R.string.search_none, query.trim()), style = type.titleMedium, color = colors.onBackground)
                            TextButton({ onWeb(query.trim()) }) { Text(stringResource(R.string.search_web), style = type.labelLarge) }
                        }
                    }
                    LazyColumn(reverseLayout = true, modifier = Modifier.fillMaxWidth()) {
                        items(results, key = { it.key }) { app ->
                            AppRow(app, state.settings, { onOpen(app) }, { onMenu(app) }, preview = state.previewOf(app), onReply = { onReply(app) }, onClose = { onCloseApp(app) }.takeIf { state.isOpen(app) })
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
