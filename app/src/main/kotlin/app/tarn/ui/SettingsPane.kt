package app.tarn.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tarn.BuildConfig
import app.tarn.LauncherState
import app.tarn.R
import app.tarn.core.AppEntry
import app.tarn.data.Background
import app.tarn.data.Brightness
import app.tarn.data.ItemSize
import app.tarn.data.Palette
import app.tarn.data.Settings

@Composable
internal fun PaneTitle(title: String, onBack: () -> Unit) {
    Row(Modifier.padding(start = 12.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), tint = MaterialTheme.colorScheme.onBackground) }
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 4.dp).semantics { heading() },
        )
    }
}

@Composable
internal fun GroupTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 28.dp, bottom = 4.dp).semantics { heading() },
    )
}

@Composable
private fun Labels(title: String, body: String?, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        if (body != null) Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val rowPadding = Modifier.padding(horizontal = 28.dp, vertical = 10.dp)

@Composable
private fun LinkRow(title: String, body: String?, onClick: () -> Unit) =
    Labels(title, body, Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).then(rowPadding))

@Composable
private fun SwitchRow(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).then(rowPadding),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
) {
    Labels(title, body, Modifier.weight(1f))
    Switch(checked, onCheckedChange = null)
}

@Composable
private fun <T> ChoiceRow(title: String, options: List<Pair<T, String>>, selected: T, body: String? = null, onSelect: (T) -> Unit) {
    Column(Modifier.fillMaxWidth().then(rowPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Labels(title, body)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, (value, label) ->
                SegmentedButton(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                    icon = {},
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primary,
                        activeContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) { Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

@Composable
fun SettingsPane(
    state: LauncherState,
    isDefaultHome: Boolean,
    previewsAllowed: Boolean,
    onChange: ((Settings) -> Settings) -> Unit,
    onMakeDefault: () -> Unit,
    onPreviewAccess: () -> Unit,
    onChoosePicture: () -> Unit,
    onFavourites: () -> Unit,
    onWidgets: () -> Unit,
    onUnhide: (AppEntry) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = state.settings
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
        PaneTitle(stringResource(R.string.settings), onBack)
        if (!isDefaultHome) {
            LinkRow(stringResource(R.string.settings_default), stringResource(R.string.settings_default_body), onMakeDefault)
        }

        GroupTitle(stringResource(R.string.settings_look))
        ChoiceRow(
            stringResource(R.string.palette),
            listOf(Palette.MONO to stringResource(R.string.palette_mono), Palette.LAKE to stringResource(R.string.palette_lake)),
            s.palette,
        ) { choice -> onChange { it.copy(palette = choice) } }
        ChoiceRow(
            stringResource(R.string.brightness),
            listOf(
                Brightness.SYSTEM to stringResource(R.string.brightness_system),
                Brightness.LIGHT to stringResource(R.string.brightness_light),
                Brightness.DARK to stringResource(R.string.brightness_dark),
            ),
            s.brightness,
        ) { choice -> onChange { it.copy(brightness = choice) } }
        ChoiceRow(
            stringResource(R.string.item_size),
            listOf(
                ItemSize.SMALL to stringResource(R.string.size_small),
                ItemSize.MEDIUM to stringResource(R.string.size_medium),
                ItemSize.LARGE to stringResource(R.string.size_large),
            ),
            s.itemSize,
        ) { choice -> onChange { it.copy(itemSize = choice) } }
        SwitchRow(stringResource(R.string.show_icons), stringResource(R.string.show_icons_body), s.showIcons) { on -> onChange { it.copy(showIcons = on) } }
        ChoiceRow(
            stringResource(R.string.background),
            listOf(
                Background.PLAIN to stringResource(R.string.background_plain),
                Background.PICTURE to stringResource(R.string.background_picture),
                Background.WALLPAPER to stringResource(R.string.background_wallpaper),
            ),
            s.background,
            body = stringResource(
                when (s.background) {
                    Background.PLAIN -> R.string.background_plain_body
                    Background.PICTURE -> R.string.background_picture_body
                    Background.WALLPAPER -> R.string.background_wallpaper_body
                },
            ),
        ) { choice ->
            // The first time, the choice takes effect once a picture has been picked.
            if (choice == Background.PICTURE && s.picture == null) onChoosePicture() else onChange { it.copy(background = choice) }
        }
        if (s.background == Background.PICTURE) {
            SwitchRow(stringResource(R.string.frosted), stringResource(R.string.frosted_body), s.frosted) { on ->
                onChange { it.copy(frosted = on) }
            }
            SwitchRow(stringResource(R.string.picture_grey), stringResource(R.string.picture_grey_body), s.pictureInGrey) { on ->
                onChange { it.copy(pictureInGrey = on) }
            }
            LinkRow(stringResource(R.string.picture_change), null, onChoosePicture)
        }

        GroupTitle(stringResource(R.string.settings_home))
        LinkRow(stringResource(R.string.settings_favourites), stringResource(R.string.settings_favourites_body, state.favourites.size), onFavourites)
        LinkRow(
            stringResource(R.string.widget_add),
            stringResource(if (s.widgets.isEmpty()) R.string.settings_widgets_body else R.string.settings_widgets_hold),
            onWidgets,
        )
        if (s.widgets.isNotEmpty() && s.palette == Palette.MONO) {
            SwitchRow(stringResource(R.string.widgets_grey), stringResource(R.string.widgets_grey_body), s.widgetsInGrey) { on ->
                onChange { it.copy(widgetsInGrey = on) }
            }
        }
        if (BuildConfig.PREVIEWS) LinkRow(
            stringResource(R.string.settings_notifications),
            stringResource(if (previewsAllowed) R.string.settings_notifications_on else R.string.settings_notifications_off),
            onPreviewAccess,
        )

        GroupTitle(stringResource(R.string.settings_reach))
        ChoiceRow(
            stringResource(R.string.rail_side),
            listOf(true to stringResource(R.string.side_left), false to stringResource(R.string.side_right)),
            s.railOnLeft,
        ) { choice -> onChange { it.copy(railOnLeft = choice) } }

        GroupTitle(stringResource(R.string.settings_hidden))
        Text(
            stringResource(if (state.hidden.isEmpty()) R.string.hidden_none else R.string.settings_hidden_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 6.dp),
        )
        state.hidden.forEach { app ->
            Row(Modifier.fillMaxWidth().padding(start = 28.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Labels(app.label, null, Modifier.weight(1f))
                TextButton({ onUnhide(app) }) { Text(stringResource(R.string.action_unhide)) }
            }
        }
    }
}

@Composable
fun FavouritesPane(
    state: LauncherState,
    onToggle: (AppEntry) -> Unit,
    onMove: (AppEntry, Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val favourites = state.favourites
    val others = state.sections.flatMap { it.apps }.filter { app -> app.key !in state.settings.favourites }
    LazyColumn(modifier.fillMaxSize()) {
        item { PaneTitle(stringResource(R.string.choose_favourites), onBack) }
        if (favourites.isNotEmpty()) item { GroupTitle(stringResource(R.string.on_home)) }
        items(favourites, key = { it.key }) { app ->
            PickRow(app, state.settings, true, { onToggle(app) }, Modifier.animateItem()) {
                IconButton({ onMove(app, -1) }, enabled = app != favourites.first()) {
                    Icon(painterResource(R.drawable.ic_up), stringResource(R.string.move_up, app.label))
                }
                IconButton({ onMove(app, 1) }, enabled = app != favourites.last()) {
                    Icon(painterResource(R.drawable.ic_down), stringResource(R.string.move_down, app.label))
                }
            }
        }
        item { GroupTitle(stringResource(R.string.all_apps)) }
        items(others, key = { it.key }) { app -> PickRow(app, state.settings, false, { onToggle(app) }, Modifier.animateItem()) {} }
    }
}

@Composable
private fun PickRow(
    app: AppEntry,
    settings: Settings,
    picked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier,
    trailing: @Composable () -> Unit,
) = Row(
    modifier.fillMaxWidth().toggleable(picked, role = Role.Checkbox, onValueChange = { onToggle() }).heightIn(min = 60.dp).padding(start = 28.dp, end = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Checkbox(picked, onCheckedChange = null)
    Row(Modifier.weight(1f).padding(start = 16.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        AppIconImage(app, settings, 34.dp)
        Text(app.label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    trailing()
}
