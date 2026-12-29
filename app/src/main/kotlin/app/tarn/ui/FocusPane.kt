@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.tarn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tarn.LauncherState
import app.tarn.R
import app.tarn.core.Focus
import app.tarn.core.FocusId
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Date

val FocusId.title: Int
    get() = when (this) {
        FocusId.WORK -> R.string.focus_work
        FocusId.NIGHT -> R.string.focus_night
    }

/** Sets up each focus: its apps, its hours and whether it turns the phone grey. */
@Composable
fun FocusPane(state: LauncherState, greyAllowed: Boolean, host: LauncherHost, onApps: (FocusId) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
        PaneTitle(stringResource(R.string.focus), onBack)
        Text(
            stringResource(R.string.focus_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 28.dp),
        )
        state.settings.focuses.forEach { focus -> FocusGroup(focus, state, greyAllowed, host) { onApps(focus.id) } }
    }
}

@Composable
private fun FocusGroup(focus: Focus, state: LauncherState, greyAllowed: Boolean, host: LauncherHost, onApps: () -> Unit) {
    val name = stringResource(focus.id.title)
    fun change(change: (Focus) -> Focus) = host.change { it.withFocus(focus.id, change) }
    val locale = LocalConfiguration.current.locales[0]
    var picking by remember { mutableStateOf<Boolean?>(null) }

    GroupTitle(name)
    SwitchRow(stringResource(R.string.focus_now, name), stringResource(R.string.focus_now_body), state.focus?.id == focus.id) { on ->
        if (on) host.startFocus(focus.id) else host.endFocus()
    }
    LinkRow(
        stringResource(R.string.focus_apps, name),
        state.apps.filter { it.key in focus.apps }.joinToString { it.label }.ifEmpty { stringResource(R.string.focus_apps_none) },
        onApps,
    )
    SwitchRow(stringResource(R.string.focus_scheduled, name), stringResource(R.string.focus_scheduled_body), focus.scheduled) { on ->
        change { it.copy(scheduled = on) }
    }
    if (focus.scheduled) {
        LinkRow(stringResource(R.string.focus_from, name), clockTime(focus.from)) { picking = true }
        LinkRow(stringResource(R.string.focus_to, name), clockTime(focus.to)) { picking = false }
        FlowRow(Modifier.padding(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayOfWeek.entries.forEach { day ->
                val on = day.value in focus.days
                val spoken = day.getDisplayName(TextStyle.FULL_STANDALONE, locale)
                FilterChip(
                    selected = on,
                    onClick = { change { it.copy(days = if (on) it.days - day.value else it.days + day.value) } },
                    label = { Text(day.getDisplayName(TextStyle.SHORT_STANDALONE, locale), style = MaterialTheme.typography.labelLarge) },
                    modifier = Modifier.semantics { contentDescription = "$name, $spoken" },
                )
            }
        }
    }
    if (greyAllowed) SwitchRow(stringResource(R.string.focus_grey, name), stringResource(R.string.focus_grey_body), focus.grey) { on ->
        change { it.copy(grey = on) }
    }
    picking?.let { start ->
        TimeDialog(if (start) focus.from else focus.to, { picking = null }) { minutes ->
            picking = null
            change { if (start) it.copy(from = minutes) else it.copy(to = minutes) }
        }
    }
}

@Composable
private fun TimeDialog(minutes: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val type = MaterialTheme.typography
    // The picker writes its hours in the clock's style, which is far too tall for its boxes.
    val fitting = type.copy(displayLarge = type.headlineSmall.copy(fontSize = 44.sp, lineHeight = 52.sp), displayMedium = type.headlineSmall.copy(fontSize = 40.sp, lineHeight = 48.sp))
    val time = rememberTimePickerState(minutes / 60, minutes % 60, android.text.format.DateFormat.is24HourFormat(LocalContext.current))
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { MaterialTheme(typography = fitting) { TimePicker(time, Modifier.verticalScroll(rememberScrollState())) } },
        confirmButton = { TextButton({ onPick(time.hour * 60 + time.minute) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun clockTime(minutes: Int): String {
    val at = LocalDate.now().atTime(LocalTime.of(minutes / 60, minutes % 60)).atZone(ZoneId.systemDefault()).toInstant()
    return formatTime(LocalContext.current, Date.from(at))
}

/** Ending a focus early takes one more tap, so that it doesn't happen out of habit. */
@Composable
fun EndFocusDialog(focus: Focus, onEnd: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.focus_end_title, stringResource(focus.id.title)), style = MaterialTheme.typography.headlineSmall) },
    text = { Text(stringResource(if (focus.scheduled) R.string.focus_end_scheduled else R.string.focus_end_body)) },
    confirmButton = { TextButton({ onDismiss(); onEnd() }) { Text(stringResource(R.string.focus_end)) } },
    dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
)
