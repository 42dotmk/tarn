package app.tarn.data

import android.content.Context
import androidx.core.content.edit
import app.tarn.core.AppEntry
import app.tarn.core.DefaultApps
import app.tarn.core.Focus
import app.tarn.core.FocusId
import app.tarn.core.FocusPause
import app.tarn.core.Framing
import app.tarn.core.activeFocus
import app.tarn.core.movedBy
import app.tarn.core.reorderedAs
import app.tarn.core.starterFavourites
import app.tarn.core.toggled
import app.tarn.core.withMoved
import java.time.LocalDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class Palette { MONO, LAKE }
enum class Brightness { SYSTEM, LIGHT, DARK }
enum class Background { PLAIN, PICTURE, WALLPAPER }
enum class ItemSize { SMALL, MEDIUM, LARGE }

/** A widget on the home screen. It is as wide as the screen allows; [height] is in dp. */
data class WidgetSlot(val id: Int, val height: Int) {
    companion object {
        val HEIGHTS = 56f..560f
    }
}

/** A shortcut of an assistant app, such as the one into its voice mode. The names are kept to show in Settings. */
data class AssistantShortcut(val packageName: String, val id: String, val app: String, val label: String)

data class Settings(
    val palette: Palette = Palette.MONO,
    val brightness: Brightness = Brightness.SYSTEM,
    val itemSize: ItemSize = ItemSize.MEDIUM,
    val showIcons: Boolean = true,
    val background: Background = Background.PLAIN,
    /** File name of the chosen picture, kept while another background is showing. */
    val picture: String? = null,
    val pictureInGrey: Boolean = false,
    val framing: Framing = Framing(),
    /** Frosted glass over the picture behind the clock and app names. */
    val frosted: Boolean = true,
    /** How much of the screen's width is frosted, in percent. */
    val frostWidth: Int = 70,
    /** How strong the blur is, in percent. */
    val frostBlur: Int = 60,
    /** Lets Android blur the wallpaper. Null until chosen: then it depends on the phone. */
    val phoneBlur: Boolean? = null,
    val railOnLeft: Boolean = false,
    val favourites: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val customLabels: Map<String, String> = emptyMap(),
    val widgets: List<WidgetSlot> = emptyList(),
    /** Applies in the monochrome theme only. */
    val widgetsInGrey: Boolean = true,
    /** Shows every app on the phone in greys, except those in [inColour]. */
    val greyPhone: Boolean = false,
    val inColour: Set<String> = emptySet(),
    /** Marks open apps and lets them be closed. Needs Shizuku. */
    val openApps: Boolean = false,
    /** Shows the next appointment under the clock. Needs the calendar permission. */
    val nextEvent: Boolean = false,
    /** Finds contacts in the search. Needs the contacts permission. */
    val people: Boolean = false,
    /** Turns the screen off on a double tap. Needs Shizuku. */
    val doubleTap: Boolean = false,
    /** Shows the button for the phone's assistant. */
    val assistant: Boolean = true,
    /** What that button opens. Null for the assistant itself, as chosen in Android's settings. */
    val assistantShortcut: AssistantShortcut? = null,
    val focuses: List<Focus> = Focus.DEFAULTS,
    /** The focus switched on by hand. */
    val focusOn: FocusId? = null,
    val focusPause: FocusPause? = null,
) {
    fun focusAt(now: LocalDateTime): Focus? = activeFocus(focuses, focusOn, focusPause, now)

    fun withFocus(id: FocusId, change: (Focus) -> Focus) = copy(focuses = focuses.map { if (it.id == id) change(it) else it })

    fun focusStarted(id: FocusId) = copy(focusOn = id, focusPause = null)

    /** Ends the focus that is on. If its scheduled time is still running, it stays off until that is over. */
    fun focusEnded(now: LocalDateTime): Settings {
        val until = focusAt(now)?.let { focus -> focus.endsAt(now)?.let { FocusPause(focus.id, it) } }
        return copy(focusOn = null, focusPause = until)
    }

    /** Puts the apps on the home screen into [order]: those of the focus that is on, or else the favourites. */
    fun reordered(order: List<String>, now: LocalDateTime): Settings {
        val focus = focusAt(now) ?: return copy(favourites = favourites.reorderedAs(order))
        return withFocus(focus.id) { it.copy(apps = it.apps.reorderedAs(order)) }
    }

    fun withWidgetHeight(id: Int, height: Int) =
        copy(widgets = widgets.map { if (it.id == id) it.copy(height = height) else it })

    fun withWidgetMoved(id: Int, step: Int): Settings {
        val from = widgets.indexOfFirst { it.id == id }
        return if (from < 0 || from + step !in widgets.indices) this else copy(widgets = widgets.withMoved(from, from + step))
    }
}

val FROST_WIDTHS = 20..100
val FROST_BLURS = 10..100

/** Settings, kept in one JSON document so that a change is written all at once. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("tarn", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(decode(prefs.getString(KEY, null)))
    val settings: StateFlow<Settings> = state.asStateFlow()

    init {
        // Nothing saved yet means a fresh install. Kept until the app list is there, even if Tarn is stopped before.
        if (!prefs.contains(KEY) && !prefs.contains(OFFERED)) prefs.edit { putBoolean(FIRST_START, true) }
    }

    /** On a fresh install, starts with a few common apps as favourites, unless some were chosen already. */
    fun addStarters(apps: List<AppEntry>, defaults: DefaultApps) {
        if (!prefs.getBoolean(FIRST_START, false)) return
        prefs.edit { remove(FIRST_START) }
        update { if (it.favourites.isEmpty()) it.copy(favourites = starterFavourites(apps, defaults)) else it }
    }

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

    fun reorderFavourites(order: List<String>) = update { it.reordered(order, LocalDateTime.now()) }

    fun toggleHidden(key: String) =
        update { it.copy(hidden = if (key in it.hidden) it.hidden - key else it.hidden + key) }

    fun toggleInColour(key: String) =
        update { it.copy(inColour = if (key in it.inColour) it.inColour - key else it.inColour + key) }

    fun rename(key: String, label: String) = update {
        val name = label.trim()
        it.copy(customLabels = if (name.isEmpty()) it.customLabels - key else it.customLabels + (key to name))
    }

    internal companion object {
        private const val KEY = "settings"
        private const val FIRST_START = "firstStart"
        private const val OFFERED = "offeredAsHome"

        fun encode(s: Settings): String = JSONObject()
            .put("palette", s.palette.name)
            .put("brightness", s.brightness.name)
            .put("itemSize", s.itemSize.name)
            .put("showIcons", s.showIcons)
            .put("background", s.background.name)
            .putOpt("picture", s.picture)
            .put("pictureInGrey", s.pictureInGrey)
            .put("pictureStretch", s.framing.stretch)
            .put("pictureZoom", s.framing.zoom)
            .put("pictureX", s.framing.x.toDouble())
            .put("pictureY", s.framing.y.toDouble())
            .put("pictureMirror", s.framing.mirror)
            .put("frosted", s.frosted)
            .put("frostWidth", s.frostWidth)
            .put("frostBlur", s.frostBlur)
            .putOpt("phoneBlur", s.phoneBlur)
            .put("railOnLeft", s.railOnLeft)
            .put("favourites", JSONArray(s.favourites))
            .put("hidden", JSONArray(s.hidden))
            .put("customLabels", JSONObject(s.customLabels))
            .put("widgets", JSONArray(s.widgets.map { JSONObject().put("id", it.id).put("height", it.height) }))
            .put("widgetsInGrey", s.widgetsInGrey)
            .put("greyPhone", s.greyPhone)
            .put("inColour", JSONArray(s.inColour))
            .put("openApps", s.openApps)
            .put("nextEvent", s.nextEvent)
            .put("people", s.people)
            .put("doubleTap", s.doubleTap)
            .put("assistant", s.assistant)
            .putOpt("assistantShortcut", s.assistantShortcut?.let {
                JSONObject().put("package", it.packageName).put("id", it.id).put("app", it.app).put("label", it.label)
            })
            .put("focuses", JSONArray(s.focuses.map(::encode)))
            .putOpt("focusOn", s.focusOn?.name)
            .putOpt("focusPaused", s.focusPause?.id?.name)
            .putOpt("focusPausedUntil", s.focusPause?.until?.toString())
            .toString()

        private fun encode(f: Focus) = JSONObject()
            .put("id", f.id.name)
            .put("apps", JSONArray(f.apps))
            .put("scheduled", f.scheduled)
            .put("days", JSONArray(f.days.sorted()))
            .put("from", f.from)
            .put("to", f.to)
            .put("grey", f.grey)

        private fun focusesIn(list: JSONArray?): List<Focus> {
            val saved = if (list == null) emptyList() else List(list.length()) { list.getJSONObject(it) }
            return Focus.DEFAULTS.map { base ->
                val json = saved.find { it.optString("id") == base.id.name } ?: return@map base
                val days = json.optJSONArray("days")
                base.copy(
                    apps = json.optJSONArray("apps").strings(),
                    scheduled = json.optBoolean("scheduled"),
                    days = if (days == null) base.days else List(days.length()) { days.getInt(it) }.filter { it in 1..7 }.toSet(),
                    from = json.optInt("from", base.from).coerceIn(0, 1439),
                    to = json.optInt("to", base.to).coerceIn(0, 1439),
                    grey = json.optBoolean("grey"),
                )
            }
        }

        private fun focusIn(name: String) = FocusId.entries.find { it.name == name }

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
                framing = Framing(
                    stretch = json.optBoolean("pictureStretch"),
                    zoom = json.optInt("pictureZoom", 100).coerceIn(Framing.ZOOMS),
                    x = json.optDouble("pictureX", 0.5).toFloat().coerceIn(0f, 1f),
                    y = json.optDouble("pictureY", 0.5).toFloat().coerceIn(0f, 1f),
                    mirror = json.optBoolean("pictureMirror"),
                ),
                frosted = json.optBoolean("frosted", base.frosted),
                frostWidth = json.optInt("frostWidth", base.frostWidth).coerceIn(FROST_WIDTHS),
                frostBlur = json.optInt("frostBlur", base.frostBlur).coerceIn(FROST_BLURS),
                phoneBlur = if (json.has("phoneBlur")) json.optBoolean("phoneBlur") else null,
                railOnLeft = json.optBoolean("railOnLeft", base.railOnLeft),
                favourites = json.optJSONArray("favourites").strings(),
                hidden = json.optJSONArray("hidden").strings().toSet(),
                customLabels = labels.keys().asSequence().associateWith { labels.getString(it) },
                widgets = json.optJSONArray("widgets")?.let { list ->
                    List(list.length()) { list.getJSONObject(it) }.map { WidgetSlot(it.getInt("id"), it.getInt("height")) }
                }.orEmpty(),
                widgetsInGrey = json.optBoolean("widgetsInGrey", base.widgetsInGrey),
                greyPhone = json.optBoolean("greyPhone"),
                inColour = json.optJSONArray("inColour").strings().toSet(),
                openApps = json.optBoolean("openApps"),
                nextEvent = json.optBoolean("nextEvent"),
                people = json.optBoolean("people"),
                doubleTap = json.optBoolean("doubleTap"),
                assistant = json.optBoolean("assistant", base.assistant),
                assistantShortcut = json.optJSONObject("assistantShortcut")?.let {
                    AssistantShortcut(it.optString("package"), it.optString("id"), it.optString("app"), it.optString("label"))
                }?.takeIf { it.packageName.isNotEmpty() && it.id.isNotEmpty() },
                focuses = focusesIn(json.optJSONArray("focuses")),
                focusOn = focusIn(json.optString("focusOn")),
                focusPause = focusIn(json.optString("focusPaused"))?.let { id ->
                    runCatching { FocusPause(id, LocalDateTime.parse(json.optString("focusPausedUntil"))) }.getOrNull()
                },
            )
        }

        private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else List(length()) { getString(it) }
    }
}
