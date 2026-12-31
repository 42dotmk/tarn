package app.tarn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import android.content.Intent
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import app.tarn.data.PhoneGrey
import kotlinx.coroutines.delay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import app.tarn.data.Helper
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tarn.BuildConfig
import app.tarn.LauncherState
import app.tarn.R
import app.tarn.core.Framing
import app.tarn.core.AppEntry
import app.tarn.core.FocusId
import app.tarn.core.toggled
import app.tarn.data.Backdrop
import app.tarn.data.Background
import app.tarn.data.Brightness
import app.tarn.data.FROST_BLURS
import app.tarn.data.FROST_WIDTHS
import app.tarn.data.ItemSize
import app.tarn.data.Palette
import app.tarn.data.Settings
import kotlin.math.roundToInt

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
internal fun LinkRow(title: String, body: String?, onClick: () -> Unit) =
    Labels(title, body, Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).then(rowPadding))

@Composable
internal fun SwitchRow(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) = Row(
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
private fun PercentRow(title: String, value: Int, range: IntRange, step: Int, onChange: (Int) -> Unit) = Column(Modifier.fillMaxWidth().then(rowPadding)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Labels(title, null, Modifier.weight(1f))
        Text("$value%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Slider(
        value = value.toFloat(),
        onValueChange = { raw ->
            val chosen = (raw / step).roundToInt() * step
            if (chosen != value) onChange(chosen)
        },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        modifier = Modifier.semantics { contentDescription = title },
    )
}

/** The home screen in miniature, since the settings themselves are shaded all over. Dragging it moves the picture. */
@Composable
private fun PicturePreview(saved: Settings, backdrop: Backdrop, onMove: (Framing) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val screen = LocalWindowInfo.current.containerSize
    val aspect = screen.width / screen.height.toFloat()
    // While a finger moves the picture, only this preview follows it.
    var draft by remember { mutableStateOf<Framing?>(null) }
    val framing by rememberUpdatedState(saved.framing)
    val move by rememberUpdatedState(onMove)
    val settings = draft?.let { saved.copy(framing = it) } ?: saved
    val description = stringResource(R.string.picture_preview)
    val nudges = listOf(
        stringResource(R.string.picture_left) to Offset(-0.1f, 0f),
        stringResource(R.string.picture_right) to Offset(0.1f, 0f),
        stringResource(R.string.picture_up) to Offset(0f, -0.1f),
        stringResource(R.string.picture_down) to Offset(0f, 0.1f),
    )
    Box(
        rowPadding
            .height(200.dp)
            .aspectRatio(aspect, matchHeightConstraintsFirst = true)
            .clip(MaterialTheme.shapes.medium)
            .border(1.dp, colors.outline, MaterialTheme.shapes.medium)
            .semantics {
                contentDescription = description
                customActions = nudges.map { (label, by) ->
                    CustomAccessibilityAction(label) {
                        move(framing.dragged(by.x, by.y, backdrop.greys.aspect, aspect))
                        true
                    }
                }
            }
            .pointerInput(backdrop, aspect) {
                fun finish() {
                    draft?.let(move)
                    draft = null
                }
                detectDragGestures(onDragStart = { draft = framing }, onDragEnd = ::finish, onDragCancel = ::finish) { change, amount ->
                    change.consume()
                    draft = (draft ?: framing).dragged(amount.x / size.width, amount.y / size.height, backdrop.greys.aspect, aspect)
                }
            },
    ) {
        BackdropLayer(settings, backdrop, home = true)
        // Stand-ins for the app names.
        Column(
            Modifier
                .align(if (settings.railOnLeft) AbsoluteAlignment.BottomRight else AbsoluteAlignment.BottomLeft)
                .fillMaxWidth(0.86f)
                .padding(start = if (settings.railOnLeft) 0.dp else 8.dp, end = if (settings.railOnLeft) 8.dp else 0.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = if (settings.railOnLeft) AbsoluteAlignment.Right else AbsoluteAlignment.Left,
        ) {
            listOf(0.42f, 0.55f, 0.36f, 0.5f).forEach { Box(Modifier.fillMaxWidth(it).height(5.dp).background(colors.onBackground, CircleShape)) }
        }
    }
}

@Composable
fun SettingsPane(
    state: LauncherState,
    backdrop: Backdrop?,
    isDefaultHome: Boolean,
    previewsAllowed: Boolean,
    onChange: ((Settings) -> Settings) -> Unit,
    onMakeDefault: () -> Unit,
    onPreviewAccess: () -> Unit,
    onChoosePicture: () -> Unit,
    onAgreeToPreviews: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    onFavourites: () -> Unit,
    onWidgets: () -> Unit,
    onUnhide: (AppEntry) -> Unit,
    greyAllowed: Boolean,
    onGreyPhone: (Boolean) -> Unit,
    onCheckGreyAccess: () -> Unit,
    onInColour: () -> Unit,
    onAllowGrey: () -> Unit,
    onOpenApps: (Boolean) -> Unit,
    onSetUpOpenApps: () -> Unit,
    host: LauncherHost,
    calendar: Access,
    contacts: Access,
    onFocus: () -> Unit,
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
            fun frame(change: (Framing) -> Framing) = onChange { it.copy(framing = change(it.framing)) }
            if (backdrop != null) {
                PicturePreview(s, backdrop) { moved -> frame { it.copy(x = moved.x, y = moved.y) } }
                Text(
                    stringResource(R.string.picture_drag),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 28.dp),
                )
            }
            PercentRow(stringResource(R.string.picture_zoom), s.framing.zoom, Framing.ZOOMS, 10) { value -> frame { it.copy(zoom = value) } }
            ChoiceRow(
                stringResource(R.string.picture_fit),
                listOf(false to stringResource(R.string.picture_fill), true to stringResource(R.string.picture_stretch)),
                s.framing.stretch,
                body = stringResource(if (s.framing.stretch) R.string.picture_stretch_body else R.string.picture_fill_body),
            ) { choice -> frame { it.copy(stretch = choice) } }
            SwitchRow(stringResource(R.string.picture_mirror), stringResource(R.string.picture_mirror_body), s.framing.mirror) { on ->
                frame { it.copy(mirror = on) }
            }
        }
        if (s.background != Background.PLAIN) {
            val glass = LocalWallpaperGlass.current
            val canBlur = s.background == Background.PICTURE || glass.available
            val blurs = s.background == Background.PICTURE || glass.blursFor(s)
            val body = if (blurs) R.string.frosted_body else if (canBlur) R.string.frosted_milky else R.string.frosted_unavailable
            SwitchRow(stringResource(R.string.frosted), stringResource(body), s.frosted) { on ->
                onChange { it.copy(frosted = on) }
            }
            if (s.frosted) {
                PercentRow(stringResource(R.string.frost_width), s.frostWidth, FROST_WIDTHS, 5) { value -> onChange { it.copy(frostWidth = value) } }
                PercentRow(stringResource(R.string.frost_strength), s.frostBlur, FROST_BLURS, 10) { value -> onChange { it.copy(frostBlur = value) } }
                if (s.background == Background.WALLPAPER && glass.available) {
                    SwitchRow(stringResource(R.string.phone_blur), stringResource(R.string.phone_blur_body), blurs) { on -> onChange { it.copy(phoneBlur = on) } }
                }
                if (!blurs) LinkRow(stringResource(R.string.frost_real), stringResource(R.string.frost_real_body), onChoosePicture)
            }
        }
        if (s.background == Background.PICTURE) {
            SwitchRow(stringResource(R.string.picture_grey), stringResource(R.string.picture_grey_body), s.pictureInGrey) { on ->
                onChange { it.copy(pictureInGrey = on) }
            }
            LinkRow(stringResource(R.string.picture_change), null, onChoosePicture)
        }

        GroupTitle(stringResource(R.string.focus))
        LinkRow(
            stringResource(R.string.focus_set_up),
            state.focus?.let { stringResource(R.string.focus_is_on, stringResource(it.id.title)) } ?: stringResource(R.string.focus_set_up_body),
            onFocus,
        )

        GroupTitle(stringResource(R.string.settings_phone))
        if (greyAllowed) {
            SwitchRow(stringResource(R.string.grey_phone), stringResource(R.string.grey_phone_body), s.greyPhone, onGreyPhone)
            if (s.greyPhone || s.focuses.any { it.grey }) LinkRow(
                stringResource(R.string.in_colour),
                if (s.inColour.isEmpty()) stringResource(R.string.in_colour_none)
                else state.apps.filter { it.key in s.inColour }.joinToString { it.label },
                onInColour,
            )
        } else {
            var settingUp by remember { mutableStateOf(false) }
            LinkRow(stringResource(R.string.grey_phone), stringResource(R.string.grey_phone_locked)) { settingUp = !settingUp }
            if (settingUp) GreySetUp(onCheckGreyAccess, onAllowGrey.takeIf { state.helper == Helper.READY })
        }
        SwitchRow(stringResource(R.string.open_apps), stringResource(R.string.open_apps_body), s.openApps, onOpenApps)
        SwitchRow(stringResource(R.string.double_tap), stringResource(R.string.double_tap_body), s.doubleTap, host::useDoubleTap)
        if (s.openApps || s.doubleTap) {
            if (state.helper == Helper.UNSUPPORTED || state.helper == Helper.READY) {
                Text(
                    stringResource(state.helper.explained),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 28.dp),
                )
            } else {
                LinkRow(stringResource(state.helper.step), stringResource(state.helper.explained), onSetUpOpenApps)
            }
        }

        GroupTitle(stringResource(R.string.settings_home))
        LinkRow(stringResource(R.string.settings_favourites), stringResource(R.string.settings_favourites_body, state.allFavourites.size), onFavourites)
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
        SwitchRow(stringResource(R.string.assistant), stringResource(R.string.assistant_body), s.assistant) { on -> onChange { it.copy(assistant = on) } }
        var picking by remember { mutableStateOf(false) }
        if (s.assistant) LinkRow(
            stringResource(R.string.assistant_opens),
            s.assistantShortcut?.let { stringResource(R.string.assistant_shortcut, it.app, it.label) } ?: stringResource(R.string.assistant_itself),
        ) { picking = true }
        if (picking) AssistantDialog(s.assistantShortcut, remember { host.assistantShortcuts() }, { choice -> onChange { it.copy(assistantShortcut = choice) } }) { picking = false }
        // Without the permission these show as off, even if a restored backup had them on.
        if (calendar != Access.NOT_IN_BUILD) {
            SwitchRow(stringResource(R.string.next_event), stringResource(R.string.next_event_body), s.nextEvent && calendar == Access.GRANTED, host::showNextEvent)
        }
        if (contacts != Access.NOT_IN_BUILD) {
            SwitchRow(stringResource(R.string.people), stringResource(R.string.people_body), s.people && contacts == Access.GRANTED, host::findPeople)
        }
        var explaining by remember { mutableStateOf(false) }
        if (BuildConfig.PREVIEWS) LinkRow(
            stringResource(R.string.settings_notifications),
            stringResource(if (previewsAllowed) R.string.settings_notifications_on else R.string.settings_notifications_off),
        ) { if (previewsAllowed) onPreviewAccess() else explaining = true }
        if (explaining) PreviewConsent({ explaining = false; onAgreeToPreviews() }, { explaining = false })

        GroupTitle(stringResource(R.string.settings_reach))
        ChoiceRow(
            stringResource(R.string.rail_side),
            listOf(true to stringResource(R.string.side_left), false to stringResource(R.string.side_right)),
            s.railOnLeft,
            body = stringResource(R.string.rail_side_body),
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
        GroupTitle(stringResource(R.string.history))
        var clearing by remember { mutableStateOf(false) }
        LinkRow(
            stringResource(R.string.history_clear),
            stringResource(if (state.history.isEmpty()) R.string.history_empty else R.string.history_clear_body),
        ) { clearing = state.history.isNotEmpty() }
        if (clearing) AlertDialog(
            onDismissRequest = { clearing = false },
            title = { Text(stringResource(R.string.history_clear_ask), style = MaterialTheme.typography.headlineSmall) },
            text = { Text(stringResource(R.string.history_clear_ask_body)) },
            confirmButton = { TextButton({ clearing = false; host.clearHistory() }) { Text(stringResource(R.string.clear)) } },
            dismissButton = { TextButton({ clearing = false }) { Text(stringResource(R.string.cancel)) } },
        )
        GroupTitle(stringResource(R.string.backup))
        var replacing by remember { mutableStateOf(false) }
        LinkRow(stringResource(R.string.backup_save), stringResource(R.string.backup_save_body), host::saveBackup)
        LinkRow(stringResource(R.string.backup_restore), stringResource(R.string.backup_restore_body)) { replacing = true }
        if (replacing) AlertDialog(
            onDismissRequest = { replacing = false },
            title = { Text(stringResource(R.string.restore_ask), style = MaterialTheme.typography.headlineSmall) },
            text = { Text(stringResource(R.string.restore_ask_body)) },
            confirmButton = { TextButton({ replacing = false; host.restoreBackup() }) { Text(stringResource(R.string.restore_pick)) } },
            dismissButton = { TextButton({ replacing = false }) { Text(stringResource(R.string.cancel)) } },
        )
        GroupTitle(stringResource(R.string.settings_about))
        LinkRow(stringResource(R.string.feedback), stringResource(R.string.feedback_body), host::sendFeedback)
        LinkRow(stringResource(R.string.privacy), stringResource(R.string.privacy_body), onPrivacyPolicy)
        Text(
            stringResource(R.string.version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
        )
    }
}

/** Says what Tarn reads and why, before Android's own page for allowing it. */
@Composable
fun PreviewConsent(onAgree: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.previews_ask), style = MaterialTheme.typography.headlineSmall) },
    text = { Text(stringResource(R.string.previews_ask_body), Modifier.verticalScroll(rememberScrollState())) },
    confirmButton = { TextButton(onAgree) { Text(stringResource(R.string.agree)) } },
    dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.not_now)) } },
)

/** How to grant the permission from a computer. While this shows, it keeps looking whether that has happened. */
@Composable
private fun GreySetUp(onCheck: () -> Unit, onAllow: (() -> Unit)?) = Column(Modifier.padding(horizontal = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    val context = LocalContext.current
    val check by rememberUpdatedState(onCheck)
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            check()
        }
    }
    if (onAllow != null) {
        Button(onAllow) { Text(stringResource(R.string.grey_shizuku)) }
        return@Column
    }
    Text(stringResource(R.string.grey_steps), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    SelectionContainer {
        Text(
            PhoneGrey.COMMAND,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium).padding(14.dp),
        )
    }
    TextButton({
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, PhoneGrey.COMMAND)
        context.startActivity(Intent.createChooser(send, null))
    }) { Text(stringResource(R.string.grey_send)) }
}

/** Picks the apps that stay in colour while the phone is grey. */
@Composable
fun ColourPane(state: LauncherState, onToggle: (AppEntry) -> Unit, onBack: () -> Unit) =
    AppPicker(state, stringResource(R.string.in_colour), stringResource(R.string.in_colour_limits), state.settings.inColour, onToggle, onBack)

/** Picks the apps that show while a focus is on. */
@Composable
fun FocusAppsPane(state: LauncherState, id: FocusId, host: LauncherHost, onBack: () -> Unit) = AppPicker(
    state,
    stringResource(R.string.focus_apps, stringResource(id.title)),
    stringResource(R.string.focus_apps_body),
    state.settings.focuses.first { it.id == id }.apps.toSet(),
    { app -> host.change { s -> s.withFocus(id) { it.copy(apps = it.apps.toggled(app.key)) } } },
    onBack,
)

@Composable
private fun AppPicker(state: LauncherState, title: String, body: String, picked: Set<String>, onToggle: (AppEntry) -> Unit, onBack: () -> Unit) =
    LazyColumn(Modifier.fillMaxSize()) {
        item { PaneTitle(title, onBack) }
        item {
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 28.dp, end = 28.dp, bottom = 12.dp),
            )
        }
        items(state.allSections.flatMap { it.apps }, key = { it.key }) { app ->
            PickRow(app, state.settings, app.key in picked, { onToggle(app) }, Modifier) {}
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
    val favourites = state.allFavourites
    val others = state.allSections.flatMap { it.apps }.filter { app -> app.key !in state.settings.favourites }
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
