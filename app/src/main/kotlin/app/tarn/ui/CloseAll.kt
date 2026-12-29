package app.tarn.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.tarn.LauncherState
import app.tarn.R
import app.tarn.data.Helper

/** Asks before closing every open app, or says why that isn't possible now. */
@Composable
fun CloseAllDialog(state: LauncherState, host: LauncherHost, onDismiss: () -> Unit) {
    val ready = state.helper == Helper.READY
    val apps = state.open
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    !ready -> stringResource(R.string.helper_needed)
                    apps.isEmpty() -> stringResource(R.string.close_none)
                    else -> pluralStringResource(R.plurals.close_title, apps.size, apps.size)
                },
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = if (ready && apps.isEmpty()) null else {
            {
                Text(
                    if (ready) stringResource(R.string.close_body, apps.map { it.label }.distinct().joinToString()) else stringResource(state.helper.explained),
                    Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                )
            }
        },
        confirmButton = {
            when {
                !ready && state.helper != Helper.UNSUPPORTED -> TextButton({ onDismiss(); host.setUpOpenApps() }) { Text(stringResource(state.helper.step)) }
                ready && apps.isNotEmpty() -> TextButton({ onDismiss(); host.close(apps) }) { Text(stringResource(R.string.close_all)) }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

val Helper.explained: Int
    get() = when (this) {
        Helper.UNSUPPORTED -> R.string.helper_unsupported
        Helper.MISSING -> R.string.helper_missing
        Helper.STOPPED -> R.string.helper_stopped
        Helper.NOT_ALLOWED -> R.string.helper_not_allowed
        Helper.READY -> R.string.helper_ready
    }

/** The button that takes the user on from here. */
val Helper.step: Int
    get() = when (this) {
        Helper.MISSING -> R.string.helper_get
        Helper.STOPPED -> R.string.helper_start
        else -> R.string.helper_allow
    }
