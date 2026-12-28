package app.tarn.data

import android.content.Context
import androidx.core.content.edit
import app.tarn.core.movedBy
import app.tarn.core.reorderedAs
import app.tarn.core.toggled
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class Palette { MONO, LAKE }
enum class Brightness { SYSTEM, LIGHT, DARK }
enum class Background { PLAIN, PICTURE, WALLPAPER }
enum class ItemSize { SMALL, MEDIUM, LARGE }

data class Settings(
    val palette: Palette = Palette.MONO,
    val brightness: Brightness = Brightness.SYSTEM,
    val itemSize: ItemSize = ItemSize.LARGE,
    val showIcons: Boolean = true,
    val background: Background = Background.PLAIN,
    /** File name of the chosen picture, kept while another background is showing. */
    val picture: String? = null,
    val pictureInGrey: Boolean = false,
    val railOnLeft: Boolean = false,
    val favourites: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val customLabels: Map<String, String> = emptyMap(),
)

/** Settings, kept in one JSON document so that a change is written all at once. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("tarn", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(decode(prefs.getString(KEY, null)))
    val settings: StateFlow<Settings> = state.asStateFlow()

    /** Whether Tarn has offered to become the home app. It asks by itself only once. */
    var offeredAsHome: Boolean
        get() = prefs.getBoolean(OFFERED, false)
        set(value) = prefs.edit { putBoolean(OFFERED, value) }

    fun update(change: (Settings) -> Settings) {
        state.value = change(state.value)
        prefs.edit { putString(KEY, encode(state.value)) }
    }

    fun toggleFavourite(key: String) = update { it.copy(favourites = it.favourites.toggled(key)) }

    fun moveFavourite(key: String, step: Int, visible: Set<String>) =
        update { it.copy(favourites = it.favourites.movedBy(key, step, visible)) }

    fun reorderFavourites(order: List<String>) = update { it.copy(favourites = it.favourites.reorderedAs(order)) }

    fun toggleHidden(key: String) =
        update { it.copy(hidden = if (key in it.hidden) it.hidden - key else it.hidden + key) }

    fun rename(key: String, label: String) = update {
        val name = label.trim()
        it.copy(customLabels = if (name.isEmpty()) it.customLabels - key else it.customLabels + (key to name))
    }

    private companion object {
        const val KEY = "settings"
        const val OFFERED = "offeredAsHome"

        fun encode(s: Settings): String = JSONObject()
            .put("palette", s.palette.name)
            .put("brightness", s.brightness.name)
            .put("itemSize", s.itemSize.name)
            .put("showIcons", s.showIcons)
            .put("background", s.background.name)
            .putOpt("picture", s.picture)
            .put("pictureInGrey", s.pictureInGrey)
            .put("railOnLeft", s.railOnLeft)
            .put("favourites", JSONArray(s.favourites))
            .put("hidden", JSONArray(s.hidden))
            .put("customLabels", JSONObject(s.customLabels))
            .toString()

        fun decode(text: String?): Settings {
            val json = text?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return Settings()
            val base = Settings()
            val labels = json.optJSONObject("customLabels") ?: JSONObject()
            return Settings(
                palette = Palette.entries.find { it.name == json.optString("palette") } ?: base.palette,
                brightness = Brightness.entries.find { it.name == json.optString("brightness") } ?: base.brightness,
                itemSize = ItemSize.entries.find { it.name == json.optString("itemSize") } ?: base.itemSize,
                showIcons = json.optBoolean("showIcons", base.showIcons),
                // Up to 0.1.3 the only choice was the phone's wallpaper, on or off.
                background = Background.entries.find { it.name == json.optString("background") }
                    ?: if (json.optBoolean("showWallpaper")) Background.WALLPAPER else base.background,
                picture = json.optString("picture").ifEmpty { null },
                pictureInGrey = json.optBoolean("pictureInGrey", base.pictureInGrey),
                railOnLeft = json.optBoolean("railOnLeft", base.railOnLeft),
                favourites = json.optJSONArray("favourites").strings(),
                hidden = json.optJSONArray("hidden").strings().toSet(),
                customLabels = labels.keys().asSequence().associateWith { labels.getString(it) },
            )
        }

        fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else List(length()) { getString(it) }
    }
}
