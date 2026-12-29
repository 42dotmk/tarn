package app.tarn.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings.Secure
import android.util.Log
import androidx.core.content.edit
import app.tarn.BuildConfig
import app.tarn.core.FocusId
import java.time.LocalDateTime

/**
 * Shows the whole phone in greys through Android's own colour correction. Writing that setting takes a
 * permission that can only be granted from a computer, with [COMMAND].
 *
 * Android doesn't tell Tarn which app is in front, so apps kept in colour only are when Tarn opens them.
 */
class PhoneGrey(private val context: Context, private val settings: SettingsStore) {
    private val prefs = context.getSharedPreferences("phoneGrey", Context.MODE_PRIVATE)
    private val resolver get() = context.contentResolver

    val allowed: Boolean
        get() = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** Whether the greys on screen now are Tarn's. Kept, because Tarn may be stopped while another app shows. */
    private var showing: Boolean
        get() = prefs.getBoolean(SHOWING, false)
        set(value) = prefs.edit { putBoolean(SHOWING, value) }

    /** An app that stays in colour was opened from Tarn and may still be in front. */
    private var leftInColour = false

    /** The focus whose greys were switched off in Android's own settings. */
    private var declined: FocusId? = null

    private fun wanted(): Boolean {
        val focus = focus()
        return settings.settings.value.greyPhone || (focus?.grey == true && focus.id != declined)
    }

    private fun focus() = settings.settings.value.focusAt(LocalDateTime.now())

    fun turn(on: Boolean) {
        if (on && !allowed) return
        settings.update { it.copy(greyPhone = on) }
        refresh()
    }

    /** Call when a focus may have begun or ended, also while another app shows. */
    fun refresh() {
        if (declined != null && focus()?.id != declined) declined = null
        if (!allowed || leftInColour) return
        if (wanted()) toGrey() else toColour()
    }

    /** Call when Tarn comes to the front. */
    fun onHome() {
        leftInColour = false
        if (!allowed) return
        // Someone switched it off, or to another correction, in Android's own settings. Leave it that way.
        if (showing && !isGrey()) {
            showing = false
            settings.update { it.copy(greyPhone = false) }
            declined = focus()?.id
        } else {
            refresh()
        }
    }

    /** Call when Tarn opens the app with this [key]. */
    fun onOpen(key: String) {
        if (!wanted() || key !in settings.settings.value.inColour) return
        leftInColour = true
        toColour()
    }

    private fun isGrey() = Secure.getInt(resolver, ENABLED, 0) == 1 && Secure.getInt(resolver, MODE, UNSET) == GREY

    private fun toGrey() {
        if (showing) return
        // Someone may use colour correction for their eyesight. It comes back whenever the greys go.
        prefs.edit {
            putInt(ENABLED, Secure.getInt(resolver, ENABLED, 0))
            putInt(MODE, Secure.getInt(resolver, MODE, UNSET))
        }
        if (write(mode = GREY, enabled = 1)) showing = true
    }

    private fun toColour() {
        if (!showing) return
        if (!isGrey() || write(prefs.getInt(MODE, UNSET), prefs.getInt(ENABLED, 0))) showing = false
    }

    private fun write(mode: Int, enabled: Int): Boolean = runCatching {
        if (mode != UNSET) Secure.putInt(resolver, MODE, mode)
        Secure.putInt(resolver, ENABLED, enabled)
    }.onFailure { Log.w("Tarn", "Could not change the colour correction", it) }.getOrDefault(false)

    companion object {
        const val COMMAND = "adb shell pm grant ${BuildConfig.APPLICATION_ID} android.permission.WRITE_SECURE_SETTINGS"

        // Android's names for these are hidden from apps, but the settings themselves can be read and written.
        const val ENABLED = "accessibility_display_daltonizer_enabled"
        const val MODE = "accessibility_display_daltonizer"
        const val GREY = 0
        private const val UNSET = -2
        private const val SHOWING = "showing"
    }
}
