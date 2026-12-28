package app.tarn.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.tarn.LauncherState
import app.tarn.R
import app.tarn.core.AppEntry
import app.tarn.core.searchApps

/** Results build upwards from the field, so the best match sits closest to the keyboard. */
@Composable
fun SearchPane(
    state: LauncherState,
    onOpen: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
    onReply: (AppEntry) -> Unit,
    onWeb: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    initialQuery: String = "",
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    var query by remember { mutableStateOf(initialQuery) }
    val results = remember(query, state.apps) { searchApps(state.apps, query) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(modifier.fillMaxSize().imePadding()) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomStart) {
            if (query.isNotBlank() && results.isEmpty()) {
                Column(Modifier.padding(start = 28.dp, end = 28.dp, bottom = 12.dp)) {
                    Text(stringResource(R.string.search_none, query.trim()), style = type.titleMedium, color = colors.onBackground)
                    TextButton({ onWeb(query.trim()) }) { Text(stringResource(R.string.search_web), style = type.labelLarge) }
                }
            }
            LazyColumn(reverseLayout = true, modifier = Modifier.fillMaxWidth()) {
                items(results, key = { it.key }) { app ->
                    AppRow(app, state.settings, { onOpen(app) }, { onMenu(app) }, preview = state.previewOf(app), onReply = { onReply(app) })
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
            placeholder = { Text(stringResource(R.string.search_apps), style = type.titleMedium) },
            leadingIcon = {
                IconButton(onClose) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton({ query = "" }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear)) }
                }
            },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { results.firstOrNull()?.let(onOpen) }),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        )
    }
}
