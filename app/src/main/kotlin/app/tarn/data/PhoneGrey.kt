package app.tarn.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings.Secure
import android.util.Log
import androidx.core.content.edit
import app.tarn.BuildConfig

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

    fun turn(on: Boolean) {
        if (on && !allowed) return
        settings.update { it.copy(greyPhone = on) }
        if (on) toGrey() else toColour()
    }

    /** Call when Tarn comes to the front. */
    fun onHome() {
        if (!settings.settings.value.greyPhone || !allowed) return
        // Someone switched it off, or to another correction, in Android's own settings. Leave it that way.
        if (showing && !isGrey()) {
            showing = false
            settings.update { it.copy(greyPhone = false) }
        } else {
            toGrey()
        }
    }

    /** Call when Tarn opens the app with this [key]. */
    fun onOpen(key: String) {
        val now = settings.settings.value
        if (now.greyPhone && key in now.inColour) toColour()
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
