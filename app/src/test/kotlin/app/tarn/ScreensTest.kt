@file:OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)

package app.tarn

import android.app.Activity
import android.app.Application
import android.app.Notification
import android.app.PendingIntent
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.Manifest
import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.database.MatrixCursor
import android.provider.Settings.Secure
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Looper
import android.telecom.TelecomManager
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import app.tarn.ui.LocalWallpaperGlass
import app.tarn.ui.WallpaperGlass
import app.tarn.ui.blursWholeWindow
import app.tarn.ui.keepBlurWithin
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.hasClickAction
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.Person as ChatPerson
import androidx.core.app.RemoteInput
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.tarn.core.AppEntry
import app.tarn.core.CalendarEvent
import app.tarn.core.DefaultApps
import app.tarn.core.Focus
import app.tarn.core.FocusId
import app.tarn.core.FocusPause
import app.tarn.core.Framing
import app.tarn.core.PastSearch
import app.tarn.core.Person
import app.tarn.core.SearchPlace
import app.tarn.core.forgetting
import app.tarn.core.remembering
import app.tarn.data.Agenda
import app.tarn.data.AppIcon
import app.tarn.data.AppRepository
import app.tarn.data.AssistantShortcut
import app.tarn.data.Backup
import app.tarn.data.People
import app.tarn.data.Backdrop
import app.tarn.data.Background
import app.tarn.data.BackgroundStore
import app.tarn.data.Brightness
import app.tarn.data.Conversation
import app.tarn.data.ItemSize
import app.tarn.data.Message
import app.tarn.data.ReplyAction
import app.tarn.data.conversationOf
import app.tarn.data.sendReply
import app.tarn.data.NotificationListener
import app.tarn.data.Palette
import app.tarn.data.Preview
import app.tarn.data.Helper
import app.tarn.data.HistoryStore
import app.tarn.data.ITasks
import app.tarn.data.OpenApp
import app.tarn.data.OpenApps
import app.tarn.data.PhoneGrey
import app.tarn.data.Settings
import app.tarn.data.SettingsStore
import app.tarn.data.WidgetOffer
import app.tarn.data.WidgetSlot
import app.tarn.data.WidgetSource
import app.tarn.data.WidgetView
import app.tarn.ui.Access
import app.tarn.ui.ClockFace
import app.tarn.ui.IconSource
import app.tarn.ui.LauncherHost
import app.tarn.ui.LauncherRoot
import app.tarn.ui.LocalIcons
import app.tarn.ui.LocalWidgets
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import java.time.Duration
import java.time.LocalDateTime
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers
import org.robolectric.Shadows.shadowOf

private val names = listOf(
    "Authenticator", "Bank", "Books", "Browser", "Calculator", "Calendar", "Camera", "Clock", "Contacts", "Drive",
    "Email", "Files", "Fitness", "Gallery", "Home control", "Keep notes", "Maps", "Messages", "Music", "News",
    "Phone", "Podcasts", "Recorder", "Settings", "Tasks", "Translate", "Video calls", "Wallet", "Weather", "2048",
)

private val apps = names.map { AppEntry("p.${it.lowercase()}", "Main", 0, it) }
private fun key(name: String) = apps.first { it.systemLabel == name }.key

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h891dp-420dpi")
class ScreensTest {
    @get:Rule val compose = createComposeRule()

    private var settings by mutableStateOf(
        Settings(brightness = Brightness.DARK, favourites = listOf("Phone", "Messages", "Camera", "Browser", "Music").map(::key)),
    )
    private var screen by mutableStateOf(Screen.HOME)
    private var backdrop by mutableStateOf<Backdrop?>(null)
    private var pickerOpened = 0
    private val opened = mutableListOf<String>()
    private var greyAllowed by mutableStateOf(false)
    private var greyChecks = 0
    private val asked = mutableListOf<String>()
    private val closed = mutableListOf<List<String>>()
    private var openNow by mutableStateOf(emptySet<OpenApp>())
    private var event by mutableStateOf<CalendarEvent?>(null)
    private var people by mutableStateOf(emptyList<Person>())
    private var calendar by mutableStateOf(Access.MISSING)
    private var contacts by mutableStateOf(Access.MISSING)
    /** A Monday. */
    private var now by mutableStateOf(LocalDateTime.of(2026, 12, 28, 10, 0))
    private var helper by mutableStateOf(Helper.READY)

    private var history by mutableStateOf(emptyList<PastSearch>())
    private var offered: List<AssistantShortcut>? = null
    private val host = object : LauncherHost {
        override fun open(app: AppEntry) { opened += app.label }
        override fun openClock() {}
        override fun openCalendar() {}
        override fun searchIn(place: SearchPlace, query: String) { asked += "$place $query" }
        override fun remember(search: PastSearch) { history = history.remembering(search) }
        override fun forget(search: PastSearch) { history = history.forgetting(search) }
        override fun clearHistory() { history = emptyList() }
        override fun makeDefaultHome() {}
        override fun openPreviewAccess() { asked += "access" }
        override fun agreeToPreviews() { asked += "agreed" }
        override fun sendFeedback() { asked += "feedback" }
        override fun openPrivacyPolicy() { asked += "privacy" }
        override fun reply(app: AppEntry, conversation: Conversation, text: String) = replies.add(conversation.key to text)
        override fun addWidget(offer: WidgetOffer) = change { it.copy(widgets = it.widgets + WidgetSlot(9, 100)) }
        override fun setUpWidget(id: Int) {}
        override fun removeWidget(id: Int) = change { s -> s.copy(widgets = s.widgets.filter { it.id != id }) }
        override fun openAndroidSettings() {}
        override fun openAssistant() { asked += "assistant" }
        override fun assistantShortcuts() = offered
        override fun choosePicture() { pickerOpened++ }
        override fun change(change: (Settings) -> Settings) { settings = change(settings) }
        override fun moveFavourite(app: AppEntry, step: Int) {}
        override fun reorderFavourites(order: List<String>) = change { it.reordered(order, now) }
        override fun shortcuts(app: AppEntry) = emptyList<ShortcutInfo>()
        override fun openShortcut(app: AppEntry, shortcut: ShortcutInfo) {}
        override fun turnPhoneGrey(on: Boolean) = change { it.copy(greyPhone = on) }
        override fun checkGreyAccess() { greyChecks++ }
        override fun allowPhoneGrey() { asked += "grey" }
        override fun showOpenApps(on: Boolean) = change { it.copy(openApps = on) }
        override fun setUpOpenApps() { asked += "set up" }
        override fun clear(conversations: List<Conversation>) { chats = chats - conversations.toSet() }
        override fun close(apps: List<AppEntry>) { closed += apps.map { it.label } }
        override fun toggleInColour(app: AppEntry) = change { it.copy(inColour = it.inColour + app.key) }
        override fun toggleFavourite(app: AppEntry) = change { it.copy(favourites = it.favourites - app.key) }
        override fun toggleHidden(app: AppEntry) = change { it.copy(hidden = it.hidden + app.key) }
        override fun rename(app: AppEntry, label: String) {}
        override fun openInfo(app: AppEntry) {}
        override fun uninstall(app: AppEntry) {}
        override fun showNextEvent(on: Boolean) { asked += "calendar $on" }
        override fun findPeople(on: Boolean) { asked += "contacts $on" }
        override fun openEvent(event: CalendarEvent) { opened += event.title }
        override fun openPerson(person: Person) { opened += person.name }
        override fun call(person: Person) { asked += "call ${person.number}" }
        override fun message(person: Person) { asked += "message ${person.number}" }
        override fun startFocus(id: FocusId) = change { it.focusStarted(id) }
        override fun endFocus() = change { it.focusEnded(now) }
        override fun useDoubleTap(on: Boolean) = change { it.copy(doubleTap = on) }
        override fun turnScreenOff() { asked += "screen off" }
        override fun saveBackup() { asked += "save" }
        override fun restoreBackup() { asked += "restore" }
    }

    /** Two thirds of the sample apps ship a one-colour glyph; the rest only have artwork. */
    private val icons = object : IconSource {
        override fun cached(app: AppEntry, mono: Boolean): AppIcon {
            val glyph = mono && app.hashCode() % 3 != 0
            val bitmap = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val hue = (app.hashCode() and 0xFFFF) % 360f
            if (!glyph) canvas.drawColor(Color.HSVToColor(floatArrayOf(hue, 0.65f, 0.85f)))
            paint.color = Color.WHITE
            when (names.indexOf(app.systemLabel) % 3) {
                0 -> canvas.drawCircle(60f, 60f, 26f, paint)
                1 -> canvas.drawRoundRect(36f, 36f, 84f, 84f, 12f, 12f, paint)
                else -> canvas.drawRoundRect(32f, 44f, 88f, 76f, 16f, 16f, paint)
            }
            return AppIcon(bitmap.asImageBitmap(), glyph)
        }
        override suspend fun load(app: AppEntry, mono: Boolean) = cached(app, mono)
    }

    private var holdWidget: () -> Unit = {}
    private val widgets = object : WidgetSource {
        override val revision = 0
        override suspend fun offers() = listOf("Agenda", "Month").map { name ->
            WidgetOffer("Calendar", name, false, 0, AppWidgetProviderInfo().apply { provider = ComponentName("p.calendar", name) })
        }
        override suspend fun preview(offer: WidgetOffer) = null
        override fun view(id: Int, onHold: () -> Unit): View? {
            if (id == 404) return null
            holdWidget = onHold
            if (id == 5) return WidgetView(RuntimeEnvironment.getApplication()).apply {
                this.onHold = onHold
                addView(Button(context).apply { setOnClickListener { opened += "widget button" } }, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
            return TextView(RuntimeEnvironment.getApplication()).apply {
                text = "Widget $id"
                textSize = 20f
                setTextColor(Color.WHITE)
                setPadding(48, 48, 48, 48)
                background = GradientDrawable().apply { setColor(Color.rgb(30, 110, 220)); cornerRadius = 60f }
            }
        }
        override fun resized(id: Int, widthDp: Int, heightDp: Int) {}
        override fun canSetUp(id: Int) = true
    }

    private fun chat(key: String, name: String, text: String) =
        Conversation(key, name, listOf(Message(null, "Running late"), Message(name, text)), ReplyAction(
            PendingIntent.getBroadcast(RuntimeEnvironment.getApplication(), 0, Intent("x"), PendingIntent.FLAG_IMMUTABLE), emptyArray(),
        ))
    private val ana = chat("ana", "Ana", "Are we still on for six?")
    private val marko = chat("marko", "Marko", "Call me")
    private var chats by mutableStateOf(emptyList<Conversation>())
    private val replies = mutableListOf<Pair<String, String>>()
    private val previews get() = mapOf(
        NotificationListener.previewKey("p.messages", 0) to Preview("Ana", "Are we still on for six?", chats),
    )

    private val glass = object : WallpaperGlass {
        override var available by mutableStateOf(false)
        override var blursAll by mutableStateOf(false)
        override val greys = 0.55f to 0.8f
        var covered: Triple<Float, Float, Int>? = null
        override fun cover(from: Float, to: Float, radius: Int) {
            covered = Triple(from, to, radius)
        }
    }

    private var wallpaper by mutableStateOf<ImageBitmap?>(null)

    private fun show() = compose.setContent { Launcher() }

    @Composable
    private fun Launcher() {
        root = LocalView.current
        wallpaper?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        CompositionLocalProvider(LocalIcons provides icons, LocalWidgets provides widgets, LocalWallpaperGlass provides glass) {
            LauncherRoot(
                launcherState(apps, settings, previews, Locale.ENGLISH, openNow, helper, settings.focusAt(now)).copy(nextEvent = event, people = people, history = history), screen,
                ClockFace("17:42", "Monday 28 December", "07:15"), backdrop, false, false, 0, host, greyAllowed, calendar, contacts,
            ) { screen = it }
        }
    }

    /** Draws behind a status bar and gesture bar, as on a phone. */
    private fun showWithBars() {
        val bars = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(0, 90, 0, 63)).build()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(bars)) { Launcher() }
        }
    }

    private fun shot(name: String) = compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/shots/$name.png")

    @Test fun `on its side the clock sits beside the favourites`() {
        settings = settings.copy(widgets = listOf(WidgetSlot(1, 90)))
        var size by mutableStateOf(DpSize(411.dp, 891.dp))
        compose.setContent { DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) { Launcher() } }
        fun place(name: String) = compose.onNodeWithText(name).fetchSemanticsNode().boundsInRoot
        fun described(name: String) = compose.onNodeWithContentDescription(name, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        fun middle() = compose.onRoot().fetchSemanticsNode().size.width / 2
        assertTrue(place("Phone").top > described("17:42").bottom)

        // Turning the phone moves everything over, widgets included.
        fun turn(to: DpSize) {
            size = to
            compose.waitForIdle()
        }
        turn(DpSize(891.dp, 411.dp))
        shot("sideways")
        // The clock and buttons take the letters' side.
        assertTrue(described("17:42").left > middle() * 0.9f)
        assertTrue(described("Search apps").left > middle() * 0.9f)
        listOf("Phone", "Messages", "Camera", "Browser", "Music").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
            assertTrue(place(it).right < middle())
        }
        settings = settings.copy(railOnLeft = true)
        compose.waitForIdle()
        shot("sideways-left")
        assertTrue(described("17:42").right < middle() * 1.1f)
        assertTrue(described("Android settings").right < middle() * 1.1f)
        assertTrue(place("Phone").left > middle())
        settings = settings.copy(railOnLeft = false)

        turn(DpSize(411.dp, 891.dp))
        assertTrue(place("Phone").top > described("17:42").bottom)
    }

    @Test @Config(qualifiers = "w891dp-h411dp-land-420dpi")
    fun `on its side the favourites scroll, open and move by themselves`() {
        settings = settings.copy(favourites = apps.take(14).map { it.key })
        showWithBars()
        val clock = compose.onNodeWithContentDescription("17:42")
        compose.onAllNodes(isRoot()).onLast().performTouchInput { click(Offset(width * 0.4f, height * 0.5f)) }
        compose.waitForIdle()
        assertEquals(1, opened.size)
        compose.onNodeWithText("Bank").performTouchInput {
            down(center)
            advanceEventTime(700)
            repeat(10) { moveBy(Offset(0f, 54.dp.toPx() / 5)) }
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf("Authenticator", "Books", "Browser", "Bank"), favouriteNames().take(4))
        // The clock stays while the list scrolls to its end, and pulling on opens the search.
        fun pull() {
            compose.onAllNodes(isRoot()).onLast().performTouchInput { swipe(Offset(width * 0.3f, height * 0.9f), Offset(width * 0.3f, height * 0.05f), 300) }
            compose.waitForIdle()
        }
        pull()
        clock.assertIsDisplayed()
        assertEquals(Screen.HOME, screen)
        repeat(4) { if (screen == Screen.HOME) pull() }
        assertEquals(Screen.SEARCH, screen)
    }

    @Test @Config(qualifiers = "w891dp-h411dp-land-420dpi")
    fun `on its side the letters take the full height`() {
        backdrop = BackgroundStore.backdropOf(forest(), 60)
        settings = settings.copy(background = Background.PICTURE)
        show()
        shot("sideways-frost")
        compose.mainClock.autoAdvance = false
        // With the clock stopped, one step may only bring up the change and the next one draw it.
        fun settle() = repeat(2) {
            compose.mainClock.advanceTimeBy(400)
            compose.waitForIdle()
        }
        val all = compose.onRoot()
        all.performTouchInput { click(Offset(width * 0.95f, height * 0.5f)) }
        settle()
        assertEquals(Screen.HOME, screen)
        shot("sideways-letters")
        // They take the place of the buttons.
        compose.onNodeWithContentDescription("Android settings").assertDoesNotExist()
        compose.onNodeWithContentDescription("All apps by letter").assertIsDisplayed()
        // The first letter is close to the top.
        all.performTouchInput { down(Offset(width * 0.97f, height * 0.07f)) }
        settle()
        assertEquals(Screen.APPS, screen)
        shot("sideways-apps")
        compose.onNodeWithText("Authenticator").assertIsDisplayed()
        all.performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        screen = Screen.HOME
        settings = settings.copy(railOnLeft = true, favourites = emptyList())
        compose.waitForIdle()
        shot("sideways-left-empty")
        compose.onNodeWithText("Choose favourites").assertIsDisplayed()
    }

    @Test fun home() {
        show()
        shot("home-mono-dark")
        settings = settings.copy(brightness = Brightness.LIGHT)
        compose.waitForIdle()
        shot("home-mono-light")
        settings = settings.copy(palette = Palette.LAKE, brightness = Brightness.DARK)
        compose.waitForIdle()
        shot("home-lake-dark")
        compose.onNodeWithText("Camera").performClick()
        assertEquals(listOf("Camera"), opened)
    }

    /** Bright sky, dark hills: both extremes behind the text. */
    private fun landscape() = Bitmap.createBitmap(900, 1600, Bitmap.Config.ARGB_8888).also {
        val canvas = Canvas(it)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 0f, 1000f, Color.rgb(70, 140, 230), Color.rgb(255, 225, 170), Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        paint.shader = null
        paint.color = Color.WHITE
        canvas.drawCircle(640f, 420f, 120f, paint)
        paint.color = Color.rgb(150, 60, 50)
        canvas.drawCircle(200f, 1900f, 1000f, paint)
        paint.color = Color.rgb(20, 60, 45)
        canvas.drawCircle(850f, 2100f, 1000f, paint)
    }

    /** Misty ridges and trees: fine, hard detail over a pale sky. */
    private fun forest() = Bitmap.createBitmap(1080, 2340, Bitmap.Config.ARGB_8888).also {
        val canvas = Canvas(it)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 0f, 2340f, Color.rgb(150, 180, 192), Color.rgb(205, 190, 200), Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        paint.shader = null
        val random = java.util.Random(4)
        for (ridge in 0..4) {
            val shade = 135 - ridge * 24
            paint.color = Color.rgb(shade - 6, shade + 4, shade + 10)
            for (tree in 0..45) {
                val x = random.nextFloat() * 1080
                val top = 800f + ridge * 300 + random.nextFloat() * 140
                val half = 26f + ridge * 9
                canvas.drawPath(android.graphics.Path().apply {
                    moveTo(x, top); lineTo(x + half, top + 260); lineTo(x - half, top + 260); close()
                }, paint)
            }
            canvas.drawRect(0f, 1040f + ridge * 300, 1080f, 1120f + ridge * 300, paint)
        }
    }

    @Test fun `frosted picture`() {
        backdrop = BackgroundStore.backdropOf(forest(), 60)
        settings = settings.copy(background = Background.PICTURE, picture = "x.jpg", brightness = Brightness.LIGHT)
        show()
        shot("frost-light")
        settings = settings.copy(brightness = Brightness.DARK)
        compose.waitForIdle()
        shot("frost-dark")
        settings = settings.copy(pictureInGrey = true, railOnLeft = true)
        compose.waitForIdle()
        shot("frost-grey-left")
        screen = Screen.APPS
        compose.waitForIdle()
        shot("frost-apps")
        settings = settings.copy(pictureInGrey = false, railOnLeft = false, brightness = Brightness.LIGHT, frostWidth = 40, frostBlur = 20)
        backdrop = BackgroundStore.backdropOf(forest(), 20)
        screen = Screen.HOME
        compose.waitForIdle()
        shot("frost-narrow")
        settings = settings.copy(frostWidth = 100, frostBlur = 100)
        backdrop = BackgroundStore.backdropOf(forest(), 100)
        compose.waitForIdle()
        shot("frost-full")
        screen = Screen.SETTINGS
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Frosted width").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(56f) }
        assertEquals(55, settings.frostWidth)
        compose.onNodeWithContentDescription("Frost strength").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(33f) }
        assertEquals(30, settings.frostBlur)
        compose.waitForIdle()
        shot("frost-settings")
        compose.onNodeWithText("Frosted glass").performScrollTo().performClick()
        assertEquals(false, settings.frosted)
    }

    /** The pictures for the README and the Google Play listing, which can be at most twice as tall as wide. */
    @Config(qualifiers = "w360dp-h640dp-480dpi")
    @Test fun `store pictures`() {
        fun picture(name: String) {
            compose.waitForIdle()
            shot("store-$name")
        }
        settings = settings.copy(favourites = settings.favourites.take(4))
            .withFocus(FocusId.WORK) { it.copy(apps = listOf("Email", "Calendar", "Files", "Tasks").map(::key)) }
        chats = listOf(ana)
        show()
        picture("1-home")
        compose.onNodeWithContentDescription("All apps by letter").performTouchInput {
            down(Offset(centerX, height * 0.3f))
            moveTo(Offset(centerX, height * 0.12f))
        }
        compose.mainClock.advanceTimeBy(250)
        picture("2-letters")
        compose.onNodeWithContentDescription("All apps by letter").performTouchInput { up() }
        screen = Screen.HOME
        backdrop = BackgroundStore.backdropOf(forest(), 60)
        settings = settings.copy(background = Background.PICTURE, picture = "x.jpg", brightness = Brightness.LIGHT)
        picture("3-frost")
        settings = settings.copy(background = Background.PLAIN, brightness = Brightness.DARK).focusStarted(FocusId.WORK)
        picture("5-focus")
        settings = settings.focusEnded(now).copy(railOnLeft = true)
        picture("6-left")
        settings = settings.copy(brightness = Brightness.LIGHT, railOnLeft = false)
        compose.onNodeWithContentDescription("Reply in Messages").performClick()
        compose.waitForIdle()
        captureScreenRoboImage("build/shots/store-4-reply.png")
    }

    @Test fun `asks before reading notifications`() {
        screen = Screen.SETTINGS
        show()
        compose.onNodeWithText("Privacy policy").performScrollTo().performClick()
        assertEquals(listOf("privacy"), asked)
        if (!BuildConfig.PREVIEWS) {
            compose.onNodeWithText("Message previews").assertDoesNotExist()
            return
        }
        compose.onNodeWithText("Message previews").performScrollTo().performClick()
        compose.waitForIdle()
        shot("consent")
        compose.onNodeWithText("Not now").performClick()
        assertEquals(listOf("privacy"), asked)
        compose.onNodeWithText("Message previews").performScrollTo().performClick()
        compose.onNodeWithText("Agree").performClick()
        assertEquals(listOf("privacy", "agreed"), asked)
        compose.onNodeWithText("Agree").assertDoesNotExist()
    }

    @Test fun `frosted wallpaper`() {
        settings = settings.copy(background = Background.WALLPAPER, brightness = Brightness.LIGHT)
        screen = Screen.SETTINGS
        show()
        // Without Android's blur the options are all still there, and the glass is milky.
        compose.onNodeWithText("milky", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Frosted width").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Frost strength").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Get a real blur").performScrollTo().assertIsDisplayed()
        shot("wallpaper-milky-settings")
        compose.onNodeWithText("TarnView ${BuildConfig.VERSION_NAME}").performScrollTo().assertIsDisplayed()
        assertEquals(0, glass.covered!!.third)
        wallpaper = forest().asImageBitmap()
        screen = Screen.HOME
        compose.waitForIdle()
        shot("wallpaper-milky-light")
        settings = settings.copy(brightness = Brightness.DARK)
        compose.waitForIdle()
        shot("wallpaper-milky-dark")
        settings = settings.copy(brightness = Brightness.LIGHT)
        wallpaper = null
        screen = Screen.SETTINGS
        glass.available = true
        compose.waitForIdle()
        assertEquals(Triple(0f, 1f, 90), glass.covered)
        compose.onNodeWithContentDescription("Frosted width").performScrollTo().assertIsDisplayed()
        shot("wallpaper-frost-settings")
        wallpaper = forest().asImageBitmap()
        screen = Screen.HOME
        compose.waitForIdle()
        assertEquals(0.7f, glass.covered!!.second, 0.001f)
        shot("wallpaper-frost-home")
        settings = settings.copy(brightness = Brightness.DARK)
        compose.waitForIdle()
        shot("wallpaper-frost-dark")
        settings = settings.copy(railOnLeft = true, frostWidth = 40, frostBlur = 100)
        compose.waitForIdle()
        assertEquals(0.6f, glass.covered!!.first, 0.001f)
        assertEquals(150, glass.covered!!.third)
        settings = settings.copy(frosted = false)
        compose.waitForIdle()
        assertEquals(0, glass.covered!!.third)
    }

    @Test fun `wallpaper frost keeps its width where the phone blurs everything`() {
        assertTrue(blursWholeWindow("OnePlus") && blursWholeWindow("OPPO"))
        assertEquals(false, blursWholeWindow("samsung"))
        glass.available = true
        glass.blursAll = true
        wallpaper = forest().asImageBitmap()
        settings = settings.copy(background = Background.WALLPAPER, brightness = Brightness.LIGHT, frostWidth = 40)
        show()
        // The phone isn't asked to blur, and the milky glass ends where chosen.
        assertEquals(0, glass.covered!!.third)
        shot("wallpaper-own-40")
        settings = settings.copy(frostWidth = 80)
        compose.waitForIdle()
        shot("wallpaper-own-80")
        screen = Screen.SETTINGS
        compose.waitForIdle()
        compose.onNodeWithText("Use the phone’s own blur").performScrollTo().performClick()
        assertEquals(true, settings.phoneBlur)
        compose.waitForIdle()
        assertEquals(90, glass.covered!!.third)
        shot("wallpaper-own-settings")
        // Other phones blur by themselves until that is switched off.
        glass.blursAll = false
        settings = settings.copy(phoneBlur = false)
        compose.waitForIdle()
        assertEquals(0, glass.covered!!.third)
    }

    @Test fun `only the blurred layer is narrowed`() {
        val blur = ColorDrawable(1)
        val own = ColorDrawable(2)
        val layers = LayerDrawable(arrayOf(blur, own))
        val background = InsetDrawable(layers, 0, 0, 0, 0)
        background.setBounds(0, 0, 1000, 2000)
        assertTrue(background.keepBlurWithin(0f, 0.7f, 1000))
        assertEquals(Rect(0, 0, 700, 2000), blur.bounds)
        assertEquals(Rect(0, 0, 1000, 2000), own.bounds)
        assertEquals(false, background.keepBlurWithin(0f, 0.7f, 1000))
        assertTrue(layers.keepBlurWithin(0.6f, 1f, 1000))
        assertEquals(Rect(600, 0, 1000, 2000), blur.bounds)
        assertEquals(false, own.keepBlurWithin(0f, 0.5f, 1000))
    }

    @Test fun `picture is moved, zoomed, stretched and mirrored`() {
        backdrop = BackgroundStore.backdropOf(landscape(), 60)
        settings = settings.copy(background = Background.PICTURE, picture = "x.jpg", frosted = false, brightness = Brightness.LIGHT)
        show()
        shot("framing-plain")
        settings = settings.copy(framing = Framing(mirror = true))
        compose.waitForIdle()
        shot("framing-mirror")
        settings = settings.copy(framing = Framing(stretch = true))
        compose.waitForIdle()
        shot("framing-stretch")
        settings = settings.copy(framing = Framing(zoom = 200, x = 0.2f, y = 0.9f), frosted = true)
        compose.waitForIdle()
        shot("framing-zoom")
        settings = settings.copy(framing = Framing())
        screen = Screen.SETTINGS
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Preview of the home screen").performScrollTo().performTouchInput {
            down(center)
            moveBy(Offset(width * 0.3f, 0f))
            moveBy(Offset(width * 0.3f, 0f))
            up()
        }
        assertTrue(settings.framing.x < 0.5f)
        compose.onNodeWithContentDescription("Zoom").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(152f) }
        assertEquals(150, settings.framing.zoom)
        compose.onNodeWithText("Mirror").performScrollTo().performClick()
        assertTrue(settings.framing.mirror)
        shot("framing-settings")
        compose.onNodeWithText("Stretch").performScrollTo().performClick()
        assertTrue(settings.framing.stretch)
    }

    @Test fun `black and white phone`() {
        screen = Screen.SETTINGS
        show()
        compose.onNodeWithText("Black and white phone").performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(1500)
        // Shizuku can do the set-up on the phone. Without it, a computer has to.
        compose.onNodeWithText("Set up with Shizuku").performScrollTo().performClick()
        assertEquals(listOf("grey"), asked)
        helper = Helper.MISSING
        compose.waitForIdle()
        compose.onNodeWithText(PhoneGrey.COMMAND).performScrollTo()
        shot("grey-setup")
        assertTrue(greyChecks > 0)
        greyAllowed = true
        compose.waitForIdle()
        compose.onNodeWithText(PhoneGrey.COMMAND).assertDoesNotExist()
        compose.onNodeWithText("Black and white phone").performScrollTo().performClick()
        assertTrue(settings.greyPhone)
        compose.onNodeWithText("Apps in colour").performScrollTo().performClick()
        compose.onNodeWithText("Camera").performClick()
        assertEquals(setOf(key("Camera")), settings.inColour)
        shot("grey-apps")
        screen = Screen.SETTINGS
        compose.waitForIdle()
        compose.onNodeWithText("Apps in colour").performScrollTo()
        shot("grey-settings")
    }

    @Test fun `open apps have a dot and swiping right closes them`() {
        settings = settings.copy(openApps = true)
        openNow = setOf(OpenApp("p.camera", 0), OpenApp("p.music", 0), OpenApp("p.maps", 0))
        show()
        shot("open-dots")
        fun pull(name: String, share: Float) = compose.onNodeWithText(name).performTouchInput {
            down(centerLeft)
            repeat(10) { moveBy(Offset(1078f * share / 10, 0f)) }
        }
        pull("Camera", 0.45f)
        compose.waitForIdle()
        shot("open-swipe")
        compose.onNodeWithText("Camera").performTouchInput { up() }
        assertEquals(listOf(listOf("Camera")), closed)
        // A short pull, or one on an app that isn't open, closes nothing. None of this opens an app.
        pull("Music", 0.15f)
        compose.onNodeWithText("Music").performTouchInput { up() }
        pull("Phone", 0.45f)
        compose.onNodeWithText("Phone").performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(1, closed.size)
        assertEquals(emptyList<String>(), opened)
        // It is still the same app until Android's list says otherwise.
        compose.onNodeWithText("Camera").performClick()
        assertEquals(listOf("Camera"), opened)
    }

    @Test fun `with the letters on the left everything is mirrored`() {
        settings = settings.copy(openApps = true, railOnLeft = true, widgets = listOf(WidgetSlot(1, 90)))
        openNow = setOf(OpenApp("p.camera", 0), OpenApp("p.music", 0))
        chats = listOf(ana)
        event = CalendarEvent(1, "Dentist", System.currentTimeMillis() + 60_000, System.currentTimeMillis() + 120_000)
        show()
        shot("mirror-home")
        fun pull(name: String, share: Float) {
            compose.onNodeWithText(name).performTouchInput {
                down(center)
                repeat(10) { moveBy(Offset(1078f * share / 10, 0f)) }
                up()
            }
            compose.waitForIdle()
        }
        // To the right is off the screen now, so only the other way closes.
        pull("Music", 0.1f)
        assertEquals(emptyList<List<String>>(), closed)
        pull("Music", -0.45f)
        assertEquals(listOf(listOf("Music")), closed)
        compose.onNodeWithContentDescription("Close all apps").performClick()
        compose.waitForIdle()
        captureScreenRoboImage("build/shots/mirror-dialog.png")
        compose.onNodeWithText("Cancel").performClick()
        screen = Screen.APPS
        compose.waitForIdle()
        shot("mirror-apps")
        people = listOf(Person(1, "a", "Camille Borg", "+356 1"))
        screen = Screen.SEARCH
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).performTextInput("cam")
        compose.waitForIdle()
        shot("mirror-search")
    }

    @Test fun `swiping clears the messages first and then closes the app`() {
        settings = settings.copy(openApps = true)
        openNow = setOf(OpenApp("p.messages", 0))
        chats = listOf(ana, marko)
        show()
        fun row() = compose.onNodeWithText("Messages")
        fun pull(share: Float) = row().performTouchInput {
            down(centerLeft)
            repeat(10) { moveBy(Offset(1078f * share / 10, 0f)) }
        }
        fun letGo() {
            row().performTouchInput { up() }
            compose.waitForIdle()
        }
        pull(0.15f)
        letGo()
        assertEquals(listOf(ana, marko), chats)
        pull(0.45f)
        compose.waitForIdle()
        compose.onNodeWithText("Clear 2 messages").assertIsDisplayed()
        shot("clear-swipe")
        // One that arrives during the swipe has not been seen, so it stays.
        val late = chat("late", "Iva", "Hello")
        chats = listOf(late, ana, marko)
        letGo()
        assertEquals(listOf(late), chats)
        pull(0.45f)
        letGo()
        assertEquals(emptyList<Conversation>(), chats)
        assertEquals(emptyList<List<String>>(), closed)
        pull(0.45f)
        letGo()
        assertEquals(listOf(listOf("Messages")), closed)
        assertEquals(emptyList<String>(), opened)
    }

    @Test fun `messages can be cleared from the menu and the reply sheet`() {
        chats = listOf(ana, marko)
        show()
        compose.onNodeWithContentDescription("Reply in Messages").performClick()
        compose.waitForIdle()
        captureScreenRoboImage("build/shots/clear-reply.png")
        // Only the person on screen is cleared; the sheet then goes on to the next.
        compose.onNodeWithContentDescription("Clear message").performClick()
        compose.waitForIdle()
        assertEquals(listOf(marko), chats)
        compose.onNodeWithText("Call me").assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear message").performClick()
        compose.waitForIdle()
        assertEquals(emptyList<Conversation>(), chats)
        compose.onNode(hasSetTextAction()).assertDoesNotExist()

        chats = listOf(ana)
        compose.onNodeWithText("Messages").performTouchInput { longClick() }
        compose.waitForIdle()
        captureScreenRoboImage("build/shots/clear-menu.png")
        compose.onNodeWithText("Clear message").performClick()
        compose.waitForIdle()
        assertEquals(emptyList<Conversation>(), chats)
        compose.onNodeWithText("Messages").performTouchInput { longClick() }
        compose.onNodeWithText("Clear message").assertDoesNotExist()
    }

    @Test fun `closing every app asks first`() {
        show()
        compose.onNodeWithContentDescription("Close all apps").assertDoesNotExist()
        settings = settings.copy(openApps = true)
        openNow = setOf(OpenApp("p.camera", 0), OpenApp("p.maps", 0))
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Close all apps").performClick()
        compose.onNodeWithText("Close 2 apps?").assertIsDisplayed()
        shot("open-close-all")
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(emptyList<List<String>>(), closed)
        compose.onNodeWithContentDescription("Close all apps").performClick()
        compose.onNodeWithText("Close all apps").performClick()
        assertEquals(listOf(listOf("Camera", "Maps")), closed)
        helper = Helper.STOPPED
        compose.onNodeWithContentDescription("Close all apps").performClick()
        compose.onNodeWithText("Start Shizuku").performClick()
        assertEquals(listOf("set up"), asked)
        assertEquals(1, closed.size)
        helper = Helper.MISSING
        screen = Screen.SETTINGS
        compose.waitForIdle()
        compose.onNodeWithText("Get Shizuku").performScrollTo()
        shot("open-settings")
    }

    @Test fun `picture backgrounds`() {
        backdrop = BackgroundStore.backdropOf(landscape(), 60)
        settings = settings.copy(background = Background.PICTURE, picture = "x.jpg", frosted = false)
        show()
        shot("picture-colour")
        settings = settings.copy(pictureInGrey = true)
        compose.waitForIdle()
        shot("picture-grey-dark")
        settings = settings.copy(brightness = Brightness.LIGHT)
        compose.waitForIdle()
        shot("picture-grey-light")
        screen = Screen.SETTINGS
        compose.waitForIdle()
        shot("picture-settings")
        compose.onNodeWithText("Black and white picture").performScrollTo().performClick()
        assertEquals(false, settings.pictureInGrey)
        compose.onNodeWithText("Plain").performScrollTo().performClick()
        assertEquals(Background.PLAIN, settings.background)
        assertEquals("x.jpg", settings.picture)
    }

    @Test fun `choosing picture for the first time opens the picker`() {
        screen = Screen.SETTINGS
        show()
        compose.onNodeWithText("Picture").performScrollTo().performClick()
        assertEquals(1, pickerOpened)
        assertEquals(Background.PLAIN, settings.background)
    }

    @Test fun `app size setting changes the rows`() {
        show()
        fun rowGap() = compose.onNodeWithText("Music").fetchSemanticsNode().positionInRoot.y -
            compose.onNodeWithText("Browser").fetchSemanticsNode().positionInRoot.y
        val gaps = ItemSize.entries.map { size ->
            settings = settings.copy(itemSize = size)
            compose.waitForIdle()
            shot("home-size-${size.name.lowercase()}")
            rowGap()
        }
        assertEquals(gaps.sorted().distinct(), gaps)
    }

    @Test fun `lists run behind the icons and system bars`() {
        settings = settings.copy(favourites = apps.take(14).map { it.key })
        showWithBars()
        shot("bleed-top")
        val screen = compose.onAllNodes(isRoot()).onLast().fetchSemanticsNode().boundsInRoot
        val icons = compose.onNodeWithContentDescription("Search apps").fetchSemanticsNode().boundsInRoot
        assertTrue(icons.bottom <= screen.bottom - 63)
        // Something shows between the icons and the bottom edge.
        val rows = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().map { it.boundsInRoot }
        assertTrue(rows.any { it.left == 0f && it.bottom > screen.bottom - 5 })
        // Scrolled to the end, the last one rests beside the lowest icon, clear of the gesture bar.
        compose.onAllNodes(isRoot()).onLast().performTouchInput { swipe(Offset(width * 0.3f, height * 0.8f), Offset(width * 0.3f, height * 0.1f)) }
        compose.waitForIdle()
        shot("bleed-end")
        val last = compose.onNodeWithText(apps[13].label).fetchSemanticsNode().boundsInRoot
        assertTrue(last.bottom <= screen.bottom - 63)
        assertTrue(last.center.y in icons.top..icons.bottom)
        this.screen = Screen.APPS
        compose.waitForIdle()
        shot("bleed-apps")
    }

    @Test fun `pulling up hard at the end of the list opens search`() {
        settings = settings.copy(favourites = apps.take(14).map { it.key })
        show()
        fun drag(vararg steps: Float) {
            compose.onRoot().performTouchInput {
                down(Offset(width * 0.3f, height * 0.7f))
                steps.forEach { step -> repeat(8) { moveBy(Offset(0f, height * step / 8)) } }
                up()
            }
            compose.waitForIdle()
        }
        // The swipe that brings the list to its end only scrolls, even though it goes on far past it.
        drag(-0.6f)
        assertEquals(Screen.HOME, screen)
        // Then a light pull, one that is taken back, and one the other way do nothing either.
        drag(-0.05f)
        drag(-0.3f, 0.28f)
        assertEquals(Screen.HOME, screen)
        // That scrolled the list back a little, so it has to come to its end again first.
        drag(-0.6f)
        assertEquals(Screen.HOME, screen)
        drag(-0.3f)
        assertEquals(Screen.SEARCH, screen)
        assertEquals(emptyList<String>(), opened)
    }

    @Test fun `clock scrolls away with a long list of favourites`() {
        settings = settings.copy(favourites = apps.take(14).map { it.key }, itemSize = ItemSize.LARGE)
        show()
        compose.onNodeWithContentDescription("17:42").assertIsDisplayed()
        shot("home-long-top")
        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.8f, endY = height * 0.3f) }
        compose.waitForIdle()
        shot("home-long-scrolled")
        compose.onNodeWithContentDescription("17:42").assertIsNotDisplayed()
        assertEquals(Screen.HOME, screen)
    }

    @Test fun `sliding on the edge opens a letter and lifting keeps the list`() {
        show()
        val rail = compose.onNodeWithContentDescription("All apps by letter")
        rail.performTouchInput {
            down(center.copy(y = height * 0.1f))
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        rail.performTouchInput { moveTo(center) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(260)
        shot("apps-sliding")
        compose.mainClock.autoAdvance = true
        assertEquals(Screen.APPS, screen)
        rail.performTouchInput { up() }
        compose.waitForIdle()
        shot("apps-list")
        assertEquals(Screen.APPS, screen)
    }

    @Test fun `letters show only around a touch on their side`() {
        show()
        shot("letters-hidden")
        // The buttons sit across from the app names, equally far from the edge.
        val buttons = listOf("Search apps", "TarnView settings", "Android settings")
        fun fromEdge() = compose.onRoot().fetchSemanticsNode().size.width -
            compose.onNodeWithContentDescription(buttons.last(), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.right
        assertEquals(with(compose.density) { 28.dp.toPx() }, fromEdge(), 2f)
        compose.mainClock.autoAdvance = false
        val row = compose.onNodeWithText("Camera")
        fun tapAt(share: Float) {
            compose.onRoot().performTouchInput { click(Offset(width * share, row.fetchSemanticsNode().boundsInRoot.center.y)) }
            compose.mainClock.advanceTimeBy(400)
        }
        // On the letters' side a tap brings them up, even over an app's row, and opens nothing.
        tapAt(0.75f)
        assertEquals(emptyList<String>(), opened)
        assertEquals(Screen.HOME, screen)
        shot("letters-shown")
        buttons.forEach { compose.onNodeWithContentDescription(it).assertDoesNotExist() }
        // Once they show, a tap on one opens it.
        compose.onRoot().performTouchInput { down(Offset(width * 0.97f, height * 0.7f)) }
        compose.mainClock.advanceTimeBy(100)
        assertEquals(Screen.APPS, screen)
        compose.onRoot().performTouchInput { up() }
        // Hidden again after a while, so the same place only brings them up.
        screen = Screen.HOME
        compose.mainClock.advanceTimeBy(4000)
        tapAt(0.97f)
        assertEquals(Screen.HOME, screen)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(4000)
        compose.waitForIdle()
        shot("letters-gone")
        // The rest of the screen works as before.
        tapAt(0.6f)
        assertEquals(listOf("Camera"), opened)
        // With the letters on the left, so is the part that brings them up.
        settings = settings.copy(railOnLeft = true)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(100)
        compose.waitForIdle()
        shot("letters-left")
        // Everything else swaps sides with them.
        fun bounds(name: String) = compose.onNodeWithContentDescription(name, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(with(compose.density) { 28.dp.toPx() }, bounds(buttons.last()).left, 2f)
        assertTrue(bounds("17:42").center.x > compose.onRoot().fetchSemanticsNode().size.width / 2)
        tapAt(0.25f)
        assertEquals(1, opened.size)
        tapAt(0.75f)
        assertEquals(2, opened.size)
        // The buttons come back with the letters gone, and work even where the letters would be.
        compose.mainClock.advanceTimeBy(4000)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1000)
        settings = settings.copy(railOnLeft = false)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithContentDescription("Search apps").performClick()
        compose.mainClock.advanceTimeBy(100)
        assertEquals(Screen.SEARCH, screen)
    }

    private val buttons = listOf("Close all apps", "Android settings", "TarnView settings", "Talk to the assistant", "Search apps")

    private fun checkButtons(name: String, onLeft: Boolean = false) {
        settings = settings.copy(openApps = true, railOnLeft = onLeft, widgets = listOf(WidgetSlot(1, 130)))
        chats = listOf(ana)
        showWithBars()
        shot("buttons-$name")
        fun place(name: String) = compose.onNodeWithContentDescription(name).fetchSemanticsNode().boundsInRoot
        val places = buttons.map(::place)
        // One above the other, all on the screen, with search at the bottom.
        places.zipWithNext { above, below -> assertTrue(above.bottom <= below.top && above.center.x == below.center.x) }
        assertTrue(places.first().top > 90)
        val rootNode = compose.onAllNodes(isRoot()).onLast().fetchSemanticsNode().boundsInRoot
        assertTrue(places.last().bottom <= rootNode.bottom - 63)
        // Clear of the clock and the reply arrow.
        (listOf("17:42", "Reply in Messages").map(::place) + compose.onNodeWithText("Monday 28 December").fetchSemanticsNode().boundsInRoot)
            .forEach { other -> places.forEach { assertTrue(!it.overlaps(other)) } }
        compose.onNodeWithContentDescription("Talk to the assistant").performClick()
        assertEquals(listOf("assistant"), asked)
    }

    @Test fun `the buttons are stacked beside everything else`() = checkButtons("upright")
    @Test fun `the buttons are stacked on the left`() = checkButtons("upright-left", onLeft = true)
    @Test @Config(qualifiers = "w891dp-h411dp-land-420dpi") fun `the buttons are stacked on its side`() = checkButtons("sideways")
    @Test @Config(qualifiers = "w891dp-h411dp-land-420dpi") fun `the buttons are stacked on its side on the left`() = checkButtons("sideways-left", onLeft = true)

    @Test fun `sliding on a button opens a letter and tapping presses it`() {
        show()
        val search = compose.onNodeWithContentDescription("Search apps")
        search.performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, -40f)) }
        }
        compose.waitForIdle()
        assertEquals(Screen.APPS, screen)
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(Screen.APPS, screen)
        screen = Screen.HOME
        compose.waitForIdle()
        // A finger that only trembles still presses the button.
        search.performTouchInput {
            down(center)
            moveBy(Offset(0f, -4f))
            up()
        }
        compose.waitForIdle()
        assertEquals(Screen.SEARCH, screen)
    }

    @Test fun `last letter opens next to the thumb`() {
        show()
        compose.onNodeWithContentDescription("All apps by letter").performTouchInput {
            down(center.copy(y = height * 0.9f))
            moveTo(center.copy(y = height * 0.99f))
        }
        compose.onNodeWithText("2048").assertIsDisplayed()
    }

    @Test fun `search opens the best match from the keyboard`() {
        screen = Screen.SEARCH
        show()
        compose.onNode(hasSetTextAction()).performTextInput("ca")
        shot("search")
        compose.onNode(hasSetTextAction()).performImeAction()
        assertEquals(listOf("Calculator"), opened)
    }

    @Test fun `without a match the search goes on elsewhere`() {
        screen = Screen.SEARCH
        show()
        compose.onNodeWithText("Search the web").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextInput("pizza oven ")
        shot("search-none")
        compose.onNodeWithText("Search the web").performClick()
        compose.onNodeWithText("Search the Play Store").performClick()
        assertEquals(listOf("WEB pizza oven", "PLAY_STORE pizza oven"), asked)
        assertEquals(2, history.size)
        // Pressing the keyboard's button must not send anything out by itself.
        compose.onNode(hasSetTextAction()).performImeAction()
        assertEquals(2, asked.size)
    }

    @Test fun `earlier searches show again and can be removed`() {
        history = listOf(
            PastSearch.App(key("Camera")), PastSearch.Elsewhere("pizza oven", SearchPlace.WEB), PastSearch.App("gone/Main/0"),
            PastSearch.Elsewhere("chess", SearchPlace.PLAY_STORE), PastSearch.App(key("Maps")), PastSearch.App(key("Bank")),
        )
        settings = settings.copy(hidden = setOf(key("Bank")))
        screen = Screen.SEARCH
        show()
        shot("search-history")
        compose.onNodeWithText("Bank").assertDoesNotExist()
        compose.onNodeWithContentDescription("Remove pizza oven from the search history").performClick()
        compose.onNodeWithText("pizza oven").assertDoesNotExist()
        compose.onNodeWithText("chess").performClick()
        compose.onNodeWithText("Maps").performClick()
        assertEquals(listOf("PLAY_STORE chess"), asked)
        assertEquals(listOf("Maps"), opened)
        assertEquals(PastSearch.App(key("Maps")), history.first())
        compose.onNode(hasSetTextAction()).performTextInput("ca")
        compose.onNodeWithText("chess").assertDoesNotExist()
        screen = Screen.SETTINGS
        compose.waitForIdle()
        compose.onNodeWithText("Clear search history").performScrollTo()
        shot("settings-history")
        compose.onNodeWithText("Clear search history").performClick()
        assertTrue(history.isNotEmpty())
        compose.onNodeWithText("Clear").performClick()
        assertEquals(emptyList<PastSearch>(), history)
        compose.onNodeWithText("There is nothing in it.").assertExists()
    }

    private lateinit var root: View

    private fun keyboard(shown: Boolean) {
        compose.runOnIdle {
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, if (shown) 900 else 0))
                .setVisible(WindowInsetsCompat.Type.ime(), shown)
                .build()
            ViewCompat.dispatchApplyWindowInsets(root, insets)
        }
        compose.waitForIdle()
    }

    @Test fun `search closes together with the keyboard`() {
        screen = Screen.SEARCH
        show()
        assertEquals(Screen.SEARCH, screen)
        keyboard(shown = true)
        assertEquals(Screen.SEARCH, screen)
        keyboard(shown = false)
        assertEquals(Screen.HOME, screen)
    }

    @Test fun `opening an app's menu from search does not close the search`() {
        screen = Screen.SEARCH
        show()
        keyboard(shown = true)
        compose.onNode(hasSetTextAction()).performTextInput("camera")
        compose.onNodeWithText("Camera").performTouchInput { longClick() }
        keyboard(shown = false)
        compose.onNodeWithText("App info").assertIsDisplayed()
        assertEquals(Screen.SEARCH, screen)
    }

    @Test fun `holding an app offers its actions`() {
        show()
        compose.onNodeWithText("Camera").performTouchInput { longClick() }
        compose.onNodeWithText("Remove from favourites").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertTrue(key("Camera") !in settings.favourites)
    }

    private fun favouriteNames() = settings.favourites.map { key -> apps.first { it.key == key }.label }

    @Test fun `holding and dragging a favourite moves it`() {
        show()
        val row = compose.onNodeWithText("Phone")
        val step = with(compose.density) { 60.dp.toPx() }
        compose.mainClock.autoAdvance = false
        row.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(700)
        repeat(13) {
            row.performTouchInput { moveBy(Offset(0f, step / 5)) }
            compose.mainClock.advanceTimeBy(32)
        }
        compose.mainClock.advanceTimeBy(400)
        shot("home-dragging")
        row.performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        shot("home-dropped")
        assertEquals(listOf("Messages", "Camera", "Browser", "Phone", "Music"), favouriteNames())
        assertEquals(emptyList<String>(), opened)
        compose.onNodeWithText("Remove from favourites").assertDoesNotExist()

        // A second drag, upwards, starts from the new order.
        compose.onNodeWithText("Music").performTouchInput {
            down(center)
            advanceEventTime(700)
            repeat(10) { moveBy(Offset(0f, -step / 5)) }
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf("Messages", "Camera", "Music", "Browser", "Phone"), favouriteNames())
    }

    @Test fun `dragging a favourite up never opens search`() {
        show()
        fun drag(from: Float, step: Float) {
            compose.mainClock.autoAdvance = false
            // A real finger never rests quite still.
            compose.onRoot().performTouchInput { down(Offset(300f, height * from)) }
            repeat(7) { i ->
                compose.mainClock.advanceTimeBy(100)
                compose.onRoot().performTouchInput { moveBy(Offset(if (i % 2 == 0) 3f else -3f, -2f)) }
            }
            repeat(40) {
                compose.onRoot().performTouchInput { moveBy(Offset(0f, step)) }
                compose.mainClock.advanceTimeBy(16)
            }
            compose.onRoot().performTouchInput { up() }
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
            assertEquals("$from by $step", Screen.HOME, screen)
        }
        // A list that fits, then one that is longer than the screen and rests at its end.
        val before = settings.favourites
        drag(0.85f, -12f)
        assertTrue(before != settings.favourites)
        settings = settings.copy(favourites = names.take(14).map(::key))
        compose.waitForIdle()
        for (from in listOf(0.85f, 0.7f)) for (step in listOf(-2f, -12f, -20f)) {
            compose.onRoot().performTouchInput { swipe(Offset(300f, height * 0.7f), Offset(300f, height * 0.1f), 400) }
            compose.waitForIdle()
            screen = Screen.HOME
            compose.waitForIdle()
            val order = settings.favourites
            drag(from, step)
            if (step < -2f) assertTrue(order != settings.favourites)
        }
    }

    @Test fun `dragging near the edge scrolls a long list`() {
        settings = settings.copy(favourites = apps.take(14).map { it.key }, itemSize = ItemSize.LARGE)
        show()
        val row = compose.onNodeWithText("Bank")
        compose.mainClock.autoAdvance = false
        row.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(700)
        val pull = with(compose.density) { 112.dp.toPx() }
        repeat(5) {
            row.performTouchInput { moveBy(Offset(0f, pull)) }
            compose.mainClock.advanceTimeBy(32)
        }
        compose.mainClock.advanceTimeBy(3000)
        row.performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals("Bank", favouriteNames().last())
        compose.onNodeWithContentDescription("17:42").assertIsNotDisplayed()
    }

    @Test fun `a reply goes only to the chosen person and only when sent`() {
        chats = listOf(ana)
        show()
        shot("reply-home")
        compose.onNodeWithContentDescription("Reply in Messages").performClick()
        compose.onNodeWithContentDescription("Send reply").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextInput("Yes, see you")

        // A newer message from someone else must not take over the reply being written.
        chats = listOf(marko, ana)
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).assertTextContains("Yes, see you")
        captureScreenRoboImage("build/shots/reply-sheet.png")
        compose.onNodeWithText("Marko").performClick()
        compose.onNode(hasSetTextAction()).assert(hasText("Yes, see you").not())
        compose.onNodeWithText("Ana").performClick()
        assertEquals(emptyList<Pair<String, String>>(), replies)
        compose.onNodeWithContentDescription("Send reply").performClick()
        assertEquals(listOf("ana" to "Yes, see you"), replies)
    }

    @Test fun `a message that went away can't be answered`() {
        chats = listOf(ana, marko)
        show()
        compose.onNodeWithContentDescription("Reply in Messages").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("On my way")
        chats = listOf(marko)
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).assertTextContains("On my way").performImeAction()
        compose.onNodeWithContentDescription("Send reply").assertIsNotEnabled()
        assertEquals(emptyList<Pair<String, String>>(), replies)
    }

    @Test fun `widgets can be resized moved and removed`() {
        settings = settings.copy(palette = Palette.LAKE, widgets = listOf(WidgetSlot(1, 120)))
        show()
        shot("widgets-colour")
        settings = settings.copy(palette = Palette.MONO)
        compose.waitForIdle()
        shot("widgets-mono")
        settings = settings.copy(widgets = settings.widgets + WidgetSlot(404, 80))
        compose.waitForIdle()
        compose.onNodeWithText("This widget’s app isn’t available. Tap to remove it.").performClick()
        compose.onNodeWithContentDescription("Move widget up").performClick()
        assertEquals(listOf(404, 1), settings.widgets.map { it.id })
        compose.onNodeWithText("Remove").performClick()
        assertEquals(listOf(1), settings.widgets.map { it.id })

        compose.runOnIdle { holdWidget() }
        compose.waitForIdle()
        shot("widgets-editing")
        compose.onNodeWithContentDescription("Drag to change the height").performTouchInput { swipe(center, center + Offset(0f, 80.dp.toPx()), 300) }
        assertTrue(settings.widgets.single().height in 170..200)
    }

    @Test fun `a widget takes taps and holding it opens its controls`() {
        settings = settings.copy(widgets = listOf(WidgetSlot(5, 120)))
        show()
        val density = compose.density.density
        val middle = Offset(200 * density, 250 * density)
        fun wait(millis: Long) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))
            compose.mainClock.advanceTimeBy(millis)
        }
        compose.onRoot().performTouchInput { click(middle) }
        wait(100)
        assertEquals(listOf("widget button"), opened)

        // Swiping up across it searches, and neither presses nor holds it.
        compose.onRoot().performTouchInput { swipe(middle, middle - Offset(0f, 150 * density), 200) }
        wait(800)
        assertEquals(Screen.SEARCH, screen)
        screen = Screen.HOME
        compose.waitForIdle()
        compose.onNodeWithText("Remove").assertDoesNotExist()

        compose.onRoot().performTouchInput { down(middle) }
        wait(900)
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
        compose.onNodeWithText("Remove").assertIsDisplayed()
        assertEquals(Screen.HOME, screen)
        assertEquals(listOf("widget button"), opened)
    }

    @Test fun `picking a widget adds it`() {
        screen = Screen.WIDGETS
        show()
        shot("widget-picker")
        compose.onNodeWithText("Month").performClick()
        assertEquals(listOf(WidgetSlot(9, 100)), settings.widgets)
    }

    @Test fun `next event shows under the clock and opens`() {
        val soon = System.currentTimeMillis() + 60_000
        event = CalendarEvent(1, "Dentist", soon, soon + 60_000)
        show()
        shot("next-event")
        compose.onNode(hasText("Dentist", substring = true)).performClick()
        assertEquals(listOf("Dentist"), opened)
        screen = Screen.SETTINGS
        compose.waitForIdle()
        compose.onNodeWithText("Next event").performScrollTo().assertIsOff().performClick()
        assertEquals(listOf("calendar true"), asked)
        // Restored from a backup, but not allowed on this phone.
        settings = settings.copy(nextEvent = true, people = true)
        compose.waitForIdle()
        compose.onNodeWithText("Next event").assertIsOff()
        calendar = Access.GRANTED
        contacts = Access.NOT_IN_BUILD
        compose.waitForIdle()
        compose.onNodeWithText("Next event").assertIsOn()
        compose.onNodeWithText("Contacts in search").assertDoesNotExist()
    }

    @Test fun `people in search can be called and messaged`() {
        people = listOf(Person(1, "a", "Camille Borg", "+356 1"), Person(2, "b", "Marko", "+356 2"))
        screen = Screen.SEARCH
        show()
        compose.onNode(hasSetTextAction()).performTextInput("cam")
        shot("search-people")
        compose.onNodeWithContentDescription("Call Camille Borg").performClick()
        compose.onNodeWithContentDescription("Message Camille Borg").performClick()
        assertEquals(listOf("call +356 1", "message +356 1"), asked)
        compose.onNodeWithText("Camille Borg").performClick()
        compose.onNode(hasSetTextAction()).performImeAction()
        assertEquals(listOf("Camille Borg", "Camera"), opened)
        compose.onNodeWithText("Marko").assertDoesNotExist()
    }

    @Test fun `a focus shows only its apps until it is ended`() {
        settings = settings.withFocus(FocusId.WORK) { it.copy(apps = listOf("Email", "Calendar").map(::key), scheduled = true) }
        show()
        compose.onNodeWithText("Calendar").assertIsDisplayed()
        compose.onNodeWithText("Camera").assertDoesNotExist()
        shot("focus-home")
        screen = Screen.SEARCH
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).performTextInput("ca")
        compose.onNodeWithText("Camera").assertDoesNotExist()
        screen = Screen.FAVOURITES
        compose.waitForIdle()
        compose.onNodeWithText("Camera").assertIsDisplayed()
        screen = Screen.HOME
        compose.waitForIdle()
        compose.onNodeWithText("Work focus is on").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("End focus").performClick()
        compose.onNodeWithText("Camera").assertIsDisplayed()
        // The same scheduled time doesn't bring it back, the next one does.
        now = now.withHour(16)
        compose.onNodeWithText("Camera").assertIsDisplayed()
        now = now.plusDays(1)
        compose.onNodeWithText("Camera").assertDoesNotExist()
    }

    @Test fun `setting up a focus`() {
        screen = Screen.SETTINGS
        greyAllowed = true
        show()
        compose.onNodeWithText("Focus mode").performScrollTo().performClick()
        assertEquals(Screen.FOCUS, screen)
        compose.onNodeWithText("Apps for Night").performScrollTo().performClick()
        compose.onNodeWithText("Books").performClick()
        assertEquals(listOf(key("Books")), settings.focuses[1].apps)
        screen = Screen.FOCUS
        compose.waitForIdle()
        compose.onNodeWithText("Start Work by itself").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Work, Friday").performScrollTo().performClick()
        assertEquals((1..4).toSet(), settings.focuses[0].days)
        shot("focus-settings")
        compose.onNodeWithText("Work starts").performScrollTo().performClick()
        compose.waitForIdle()
        shot("focus-time")
        compose.onNodeWithText("Save").performClick()
        assertEquals(9 * 60, settings.focuses[0].from)
        compose.onNodeWithText("Night focus").performScrollTo().performClick()
        assertEquals(FocusId.NIGHT, settings.focusOn)
        screen = Screen.HOME
        compose.waitForIdle()
        compose.onNodeWithText("Books").assertIsDisplayed()
    }

    @Test fun `double tap on an empty place turns the screen off`() {
        show()
        val empty = Offset(300f, 900f)
        compose.onRoot().performTouchInput { doubleClick(empty) }
        assertEquals(emptyList<String>(), asked)
        settings = settings.copy(doubleTap = true)
        compose.waitForIdle()
        compose.onRoot().performTouchInput { doubleClick(empty) }
        compose.waitForIdle()
        assertEquals(listOf("screen off"), asked)
        assertEquals(Screen.HOME, screen)
    }

    @Test fun `the assistant button can be taken away`() {
        show()
        shot("assistant")
        compose.onNodeWithContentDescription("Talk to the assistant").performClick()
        assertEquals(listOf("assistant"), asked)
        screen = Screen.SETTINGS
        compose.waitForIdle()
        compose.onNodeWithText("Assistant button").performScrollTo().performClick()
        shot("assistant-settings")
        screen = Screen.HOME
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Talk to the assistant").assertDoesNotExist()
        compose.onNodeWithContentDescription("Search apps").assertIsDisplayed()
    }

    @Test fun `the microphone can open an assistant's shortcut instead`() {
        screen = Screen.SETTINGS
        show()
        fun openList() {
            compose.onNodeWithText("The microphone opens").performScrollTo().performClick()
            compose.waitForIdle()
        }
        openList()
        compose.onNodeWithText("only once TarnView is your home app", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        val voice = AssistantShortcut("p.claude", "voice", "Claude", "Voice mode")
        offered = listOf(AssistantShortcut("p.claude", "chat", "Claude", "New chat"), voice)
        openList()
        captureScreenRoboImage("build/shots/assistant-list.png")
        compose.onNodeWithText("Claude: Voice mode").performClick()
        assertEquals(voice, settings.assistantShortcut)
        compose.onNodeWithText("Claude: Voice mode").assertIsDisplayed()
        openList()
        compose.onNodeWithText("The phone's assistant").performClick()
        assertEquals(null, settings.assistantShortcut)
    }

    @Test fun `restoring a backup asks first`() {
        screen = Screen.SETTINGS
        show()
        compose.onNodeWithText("Save a backup").performScrollTo().performClick()
        compose.onNodeWithText("Restore a backup").performScrollTo().performClick()
        assertEquals(listOf("save"), asked)
        shot("backup")
        compose.onNodeWithText("Pick a file").performClick()
        assertEquals(listOf("save", "restore"), asked)
    }

    @Test fun `other panes`() {
        screen = Screen.SETTINGS
        show()
        shot("settings")
        screen = Screen.FAVOURITES
        compose.waitForIdle()
        shot("favourites")
        settings = settings.copy(favourites = emptyList())
        screen = Screen.HOME
        compose.waitForIdle()
        shot("home-empty")
        compose.onNodeWithText("Choose favourites").assertIsDisplayed()
    }
}

/** The real activity on the oldest and newest Android versions covered, with no apps installed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], application = TarnApp::class)
class LauncherActivityTest {
    @get:Rule val compose = createAndroidComposeRule<LauncherActivity>()

    @Test fun `starts and returns home`() {
        compose.onNodeWithContentDescription("Android settings").performClick()
        assertEquals(android.provider.Settings.ACTION_SETTINGS, shadowOf(compose.activity).nextStartedActivity.action)
        compose.onNodeWithContentDescription("TarnView settings").performClick()
        compose.onNodeWithText("Monochrome").assertIsDisplayed()
        compose.onNodeWithText("Send feedback").performScrollTo().performClick()
        val email = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Intent.ACTION_SENDTO, email.action)
        assertTrue(email.dataString.orEmpty().startsWith("mailto:contact@codechem.com?subject=TarnView%20"))
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithContentDescription("Search apps").assertIsDisplayed()
    }

    // Robolectric has no assistant of its own to show, so this covers what happens without one.
    @Test fun `opens the chosen assistant's screen, or else the setting for it`() {
        val started = shadowOf(compose.activity)
        val button = compose.onNodeWithContentDescription("Talk to the assistant")
        button.performClick()
        assertEquals(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS, started.nextStartedActivity.action)
        Secure.putString(compose.activity.contentResolver, "assistant", "p.assistant/.Main")
        button.performClick()
        val opened = started.nextStartedActivity
        assertEquals(Intent.ACTION_ASSIST, opened.action)
        assertEquals("p.assistant", opened.`package`)
        // A picked shortcut that is gone falls back to the assistant.
        compose.activity.change { it.copy(assistantShortcut = AssistantShortcut("p.gone", "voice", "Gone", "Voice")) }
        button.performClick()
        assertEquals("p.assistant", started.nextStartedActivity.`package`)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], application = Application::class)
class ConversationTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val send get() = PendingIntent.getBroadcast(context, 1, Intent("app.reply").setPackage("p.chat"), PendingIntent.FLAG_UPDATE_CURRENT or 0x02000000)

    private fun notification(withReply: Boolean): Notification {
        val ana = ChatPerson.Builder().setName("Ana").build()
        val style = NotificationCompat.MessagingStyle(ChatPerson.Builder().setName("Me").build())
            .addMessage("Dinner?", 1, ana).addMessage("Sure", 2, null as ChatPerson?).addMessage("At six", 3, ana)
        val builder = NotificationCompat.Builder(context, "c").setSmallIcon(android.R.drawable.ic_dialog_email).setStyle(style)
        builder.addAction(0, "Mark as read", send)
        if (withReply) builder.addAction(
            NotificationCompat.Action.Builder(0, "Reply", send).addRemoteInput(RemoteInput.Builder("answer").build()).build(),
        )
        return builder.build()
    }

    @Test fun `messages and reply are read from a chat notification`() {
        val chat = checkNotNull(conversationOf("k", notification(withReply = true)))
        assertEquals(listOf("Dinner?", "Sure", "At six"), chat.messages.map { it.text })
        assertEquals(listOf("Ana", null, "Ana"), chat.messages.map { it.sender })
        assertEquals(null, conversationOf("k", notification(withReply = false))?.reply)
    }

    @Test fun `a sent reply reaches the app with the typed text`() {
        val reply = checkNotNull(conversationOf("k", notification(withReply = true))?.reply)
        assertTrue(shadowOf(context).broadcastIntents.none { it.action == "app.reply" })
        assertTrue(sendReply(context, reply, "See you"))
        val received = shadowOf(context).broadcastIntents.single { it.action == "app.reply" }
        assertEquals("See you", RemoteInput.getResultsFromIntent(received)?.getCharSequence("answer").toString())
    }

    @Test fun `clearing takes the group's heading along with its last message`() {
        val service = Robolectric.buildService(NotificationListener::class.java).create().get()
        val shade = shadowOf(service)
        fun post(id: Int, group: String, heading: Boolean = false, pinned: Boolean = false) = shade.addActiveNotification(
            "p.mail", id,
            NotificationCompat.Builder(context, "c").setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle("Mail $id").setGroup(group).setGroupSummary(heading).setOngoing(pinned).build(),
        )
        post(1, "inbox", heading = true)
        post(2, "inbox")
        post(3, "inbox")
        post(4, "other", heading = true)
        post(5, "other")
        post(6, "sync", pinned = true)
        NotificationListener.agree(context)
        service.onListenerConnected()
        fun left() = service.activeNotifications.map { it.id }.toSet()
        fun waiting() = NotificationListener.previews.value.values.flatMap { it.conversations }
        fun clear(vararg titles: String) = NotificationListener.clear(waiting().filter { it.title in titles })
        assertEquals(setOf("Mail 2", "Mail 3", "Mail 5"), waiting().map { it.title }.toSet())
        clear("Mail 2")
        assertEquals(setOf(1, 3, 4, 5, 6), left())
        clear("Mail 3")
        assertEquals(setOf(4, 5, 6), left())
        service.onListenerDisconnected()
    }

    @Test fun `a withdrawn reply action is reported`() {
        val reply = checkNotNull(conversationOf("k", notification(withReply = true))?.reply)
        send.cancel()
        assertEquals(false, sendReply(context, reply, "See you"))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], application = TarnApp::class)
class AddWidgetTest {
    private val app get() = RuntimeEnvironment.getApplication() as TarnApp
    private val offer = WidgetOffer("Test", "Test", false, 0, AppWidgetProviderInfo().apply {
        provider = ComponentName("p.test", "Widget")
        minHeight = 90
    }.also { ReflectionHelpers.setField(it, "providerInfo", ActivityInfo().apply { applicationInfo = ApplicationInfo() }) })

    private fun activity() = Robolectric.buildActivity(LauncherActivity::class.java).setup().get()

    /** Android's permission question comes up first; [answer] is what the user picks. */
    private fun addAndAnswer(answer: Int): List<WidgetSlot> {
        val activity = activity()
        activity.addWidget(offer)
        val question = shadowOf(activity).nextStartedActivityForResult.intent
        assertEquals(AppWidgetManager.ACTION_APPWIDGET_BIND, question.action)
        assertEquals(0, app.settings.settings.value.widgets.size)
        shadowOf(activity).receiveResult(question, answer, null)
        return app.settings.settings.value.widgets
    }

    @Test fun `an allowed widget lands on the home screen`() = assertEquals(1, addAndAnswer(Activity.RESULT_OK).size)

    @Test fun `a refused widget is not added`() = assertEquals(0, addAndAnswer(Activity.RESULT_CANCELED).size)
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TarnApp::class)
class HomeOfferTest {
    private fun promptOnOpen(): String? =
        shadowOf(Robolectric.buildActivity(LauncherActivity::class.java).setup().get()).nextStartedActivityForResult?.intent?.action

    @Test fun `offers to be the home app on first open only`() {
        shadowOf(RuntimeEnvironment.getApplication().getSystemService(RoleManager::class.java)).addAvailableRole(RoleManager.ROLE_HOME)
        val prompt = RuntimeEnvironment.getApplication().getSystemService(RoleManager::class.java)
            .createRequestRoleIntent(RoleManager.ROLE_HOME).action
        assertEquals(prompt, promptOnOpen())
        assertEquals(null, promptOnOpen())
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class SettingsStoreTest {
    private val installed = listOf("com.discord", "com.example", "org.browser", "org.dialer", "com.facebook.orca", "com.whatsapp", "com.samsung.android.calendar", "com.google.android.gm")
        .map { AppEntry(it, "Main", 0, it) }

    private val defaults = DefaultApps("org.dialer", "org.browser", "com.google.android.gm")

    @Test fun `a fresh install starts in monochrome with common apps, once`() {
        val context = RuntimeEnvironment.getApplication()
        assertEquals(Palette.MONO, SettingsStore(context).settings.value.palette)
        assertEquals(ItemSize.MEDIUM, SettingsStore(context).settings.value.itemSize)
        // Stopped before the app list was there: the next start still counts as the first.
        SettingsStore(context).apply {
            offeredAsHome = true
            addStarters(installed, defaults)
            assertEquals(
                listOf("org.dialer", "com.samsung.android.calendar", "com.google.android.gm", "com.whatsapp", "com.facebook.orca", "com.discord", "org.browser"),
                settings.value.favourites.map { it.substringBefore('/') },
            )
            update { it.copy(favourites = emptyList()) }
            addStarters(installed, defaults)
        }
        SettingsStore(context).addStarters(installed, defaults)
        assertEquals(emptyList<String>(), SettingsStore(context).settings.value.favourites)
    }

    @Test fun `an update leaves favourites and size alone`() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("tarn", 0).edit().putString("settings", """{"itemSize":"LARGE"}""").commit()
        val store = SettingsStore(context).apply { addStarters(installed, defaults) }
        assertEquals(Settings(itemSize = ItemSize.LARGE), store.settings.value)
    }

    @Test fun `the old wallpaper switch carries over`() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("tarn", 0).edit().putString("settings", """{"showWallpaper":true}""").commit()
        assertEquals(Background.WALLPAPER, SettingsStore(context).settings.value.background)
    }

    @Test fun `settings saved before app size existed keep their favourites`() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("tarn", 0).edit().putString("settings", """{"favourites":["a"]}""").commit()
        assertEquals(Settings(favourites = listOf("a")), SettingsStore(context).settings.value)
    }

    @Test fun `settings survive a restart`() {
        val context = RuntimeEnvironment.getApplication()
        SettingsStore(context).apply {
            toggleFavourite("a")
            toggleHidden("b")
            rename("c", " Camera roll ")
            update { it.copy(widgets = listOf(WidgetSlot(7, 120)), widgetsInGrey = false) }
            update { it.copy(background = Background.PICTURE, picture = "1.jpg", pictureInGrey = true, framing = Framing(true, 150, 0.25f, 0.75f, true), frosted = false, frostWidth = 45, frostBlur = 20, phoneBlur = false) }
            update { it.copy(greyPhone = true, inColour = setOf("d"), openApps = true) }
            update { it.copy(nextEvent = true, people = true, doubleTap = true, assistant = false, assistantShortcut = AssistantShortcut("p", "v", "P", "Voice"), focusOn = FocusId.NIGHT, focusPause = FocusPause(FocusId.WORK, LocalDateTime.of(2026, 12, 28, 17, 0))) }
            update { s -> s.withFocus(FocusId.WORK) { it.copy(apps = listOf("w"), scheduled = true, days = setOf(2, 4), from = 480, to = 990, grey = true) } }
            update { it.copy(palette = Palette.LAKE, itemSize = ItemSize.SMALL, railOnLeft = true) }
        }
        val restored = SettingsStore(context).settings.value
        val work = Focus(FocusId.WORK, listOf("w"), true, setOf(2, 4), 480, 990, true)
        assertEquals(
            Settings(Palette.LAKE, framing = Framing(true, 150, 0.25f, 0.75f, true), frosted = false, frostWidth = 45, frostBlur = 20, phoneBlur = false, background = Background.PICTURE, picture = "1.jpg", pictureInGrey = true, itemSize = ItemSize.SMALL, railOnLeft = true, favourites = listOf("a"), hidden = setOf("b"), customLabels = mapOf("c" to "Camera roll"), widgets = listOf(WidgetSlot(7, 120)), widgetsInGrey = false, greyPhone = true, inColour = setOf("d"), openApps = true, nextEvent = true, people = true, doubleTap = true, assistant = false, assistantShortcut = AssistantShortcut("p", "v", "P", "Voice"), focuses = listOf(work, Focus.DEFAULTS[1]), focusOn = FocusId.NIGHT, focusPause = FocusPause(FocusId.WORK, LocalDateTime.of(2026, 12, 28, 17, 0))),
            restored,
        )
    }
}

/** On Android 8 and 16, which read pictures in different ways. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [26, 36], application = Application::class)
class BackgroundStoreTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test fun `a large picture is copied in smaller and replaces the last one`() = runBlocking {
        val source = File(context.cacheDir, "big.png")
        val big = Bitmap.createBitmap(6000, 3000, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        source.outputStream().use { big.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val store = BackgroundStore(context)
        val first = checkNotNull(store.import(Uri.fromFile(source)))
        Thread.sleep(5)
        val second = checkNotNull(store.import(Uri.fromFile(source)))
        store.keepOnly(second)
        assertEquals(null, store.load(first))
        val loaded = checkNotNull(store.load(second))
        assertTrue(loaded.width in 2400..3000 && loaded.width == loaded.height * 2)
        assertEquals(1f, BackgroundStore.backdropOf(loaded, 60).frostedGreys.range(0.5f).first, 0.01f)
    }

    @Test fun `a file that is not a picture is refused`() = runBlocking {
        val source = File(context.cacheDir, "note.txt").apply { writeText("hello") }
        assertEquals(null, BackgroundStore(context).import(Uri.fromFile(source)))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], application = TarnApp::class)
class PhoneGreyTest {
    private val app get() = RuntimeEnvironment.getApplication() as TarnApp
    private fun read(name: String) = Secure.getInt(app.contentResolver, name, -9)
    private val correction get() = read(PhoneGrey.ENABLED) to read(PhoneGrey.MODE)
    private val grey = 1 to PhoneGrey.GREY

    @Test fun `stays off without the permission`() {
        app.phoneGrey.turn(true)
        assertEquals(false, app.settings.settings.value.greyPhone)
        assertEquals(-9 to -9, correction)
    }

    @Test fun `chosen apps open in colour and home turns grey again`() {
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        app.settings.toggleInColour("camera")
        app.phoneGrey.turn(true)
        assertEquals(grey, correction)
        app.phoneGrey.onOpen("mail")
        assertEquals(grey, correction)
        app.phoneGrey.onOpen("camera")
        assertEquals(0, read(PhoneGrey.ENABLED))
        app.phoneGrey.onHome()
        assertEquals(grey, correction)
        app.phoneGrey.turn(false)
        assertEquals(0, read(PhoneGrey.ENABLED))
        app.phoneGrey.onHome()
        assertEquals(0, read(PhoneGrey.ENABLED))
    }

    @Test fun `a focus turns the phone grey and back`() {
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        app.settings.toggleInColour("camera")
        app.settings.update { s -> s.withFocus(FocusId.NIGHT) { it.copy(grey = true) }.focusStarted(FocusId.NIGHT) }
        app.phoneGrey.refresh()
        assertEquals(grey, correction)
        // A minute passing must not take the colour from an app that was opened in colour.
        app.phoneGrey.onOpen("camera")
        app.phoneGrey.refresh()
        assertEquals(0, read(PhoneGrey.ENABLED))
        app.phoneGrey.onHome()
        assertEquals(grey, correction)
        // Switched off in Android's settings: it stays off for the rest of this focus.
        Secure.putInt(app.contentResolver, PhoneGrey.ENABLED, 0)
        app.phoneGrey.onHome()
        app.phoneGrey.onHome()
        assertEquals(0, read(PhoneGrey.ENABLED))
        app.settings.update { it.focusEnded(LocalDateTime.now()) }
        app.phoneGrey.refresh()
        app.settings.update { it.focusStarted(FocusId.NIGHT) }
        app.phoneGrey.refresh()
        assertEquals(grey, correction)
        app.settings.update { it.focusEnded(LocalDateTime.now()) }
        app.phoneGrey.refresh()
        assertEquals(0, read(PhoneGrey.ENABLED))
    }

    @Test fun `someone's own colour correction comes back`() {
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        Secure.putInt(app.contentResolver, PhoneGrey.ENABLED, 1)
        Secure.putInt(app.contentResolver, PhoneGrey.MODE, 12)
        app.phoneGrey.turn(true)
        app.phoneGrey.onHome()
        assertEquals(grey, correction)
        app.phoneGrey.turn(false)
        assertEquals(1 to 12, correction)
    }

    @Test fun `switching it off in Android's settings switches it off here`() {
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        app.phoneGrey.turn(true)
        Secure.putInt(app.contentResolver, PhoneGrey.ENABLED, 0)
        app.phoneGrey.onHome()
        assertEquals(false, app.settings.settings.value.greyPhone)
        assertEquals(0, read(PhoneGrey.ENABLED))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class OpenAppsTest {
    private val tasks = linkedMapOf(7 to "p.mail", 8 to "p.maps", 9 to "p.mail")
    private var asleep = 0
    private val stubborn = mutableSetOf<Int>()
    private val helper = object : ITasks.Stub() {
        override fun list() = tasks.entries.joinToString("") { (id, name) ->
            "RootTask id=$id bounds=[0,0][1,1] displayId=0 userId=0\n configuration={mActivityType=standard}\n  taskId=$id: $name/$name.Main bounds=[0,0][1,1] userId=0 visible=false\n"
        }
        override fun remove(taskId: Int) { if (taskId !in stubborn) tasks -= taskId }
        override fun allowPhoneGrey() = Unit
        override fun turnScreenOff() { asleep++ }
        override fun destroy() = Unit
    }
    private val mail = OpenApp("p.mail", 0)
    private val maps = OpenApp("p.maps", 0)

    @Test fun `closes every window of an app and nothing else`() = runBlocking {
        val apps = OpenApps(RuntimeEnvironment.getApplication()) { helper }
        apps.refresh()
        assertEquals(setOf(mail, maps), apps.open.value)
        assertEquals(emptySet<OpenApp>(), apps.close(setOf(mail)))
        assertEquals(setOf(maps), apps.open.value)
        assertEquals(setOf(8), tasks.keys)
    }

    @Test fun `an app that stays is reported and keeps its dot`() = runBlocking {
        stubborn += 8
        val apps = OpenApps(RuntimeEnvironment.getApplication()) { helper }
        assertEquals(setOf(maps), apps.close(setOf(mail, maps)))
        assertEquals(setOf(maps), apps.open.value)
    }

    @Test fun `turns the screen off only through the helper`() = runBlocking {
        assertTrue(OpenApps(RuntimeEnvironment.getApplication()) { helper }.turnScreenOff())
        assertEquals(1, asleep)
        assertEquals(false, OpenApps(RuntimeEnvironment.getApplication()) { null }.turnScreenOff())
    }

    @Test fun `without the helper nothing counts as closed`() = runBlocking {
        val apps = OpenApps(RuntimeEnvironment.getApplication()) { null }
        assertEquals(setOf(mail), apps.close(setOf(mail)))
        assertEquals(emptySet<OpenApp>(), apps.open.value)
        assertEquals(Helper.MISSING, apps.checkHelper())
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [26, 36], application = Application::class)
class BackupTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val file get() = Uri.fromFile(File(context.cacheDir, "backup.zip"))

    @Test fun `a backup brings back the settings and picture but keeps the widgets`() = runBlocking {
        val store = SettingsStore(context)
        val backgrounds = BackgroundStore(context)
        val backup = Backup(context, store, backgrounds) { false }
        val source = File(context.cacheDir, "sky.png")
        val sky = Bitmap.createBitmap(60, 120, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }
        source.outputStream().use { sky.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val picture = backgrounds.import(Uri.fromFile(source))
        store.update {
            Settings(favourites = listOf("a", "b"), background = Background.PICTURE, picture = picture, widgets = listOf(WidgetSlot(1, 90)), greyPhone = true, people = true)
                .focusStarted(FocusId.WORK)
        }
        assertTrue(backup.save(file))

        store.update { Settings(favourites = listOf("c"), widgets = listOf(WidgetSlot(7, 100))) }
        backgrounds.keepOnly("")
        assertTrue(backup.restore(file))
        val now = store.settings.value
        assertEquals(listOf("a", "b"), now.favourites)
        assertEquals(listOf(WidgetSlot(7, 100)), now.widgets)
        assertEquals(60, checkNotNull(backgrounds.load(checkNotNull(now.picture))).width)
        // Greys need a permission this phone hasn't given, and a focus belongs to the moment.
        assertEquals(false, now.greyPhone)
        assertEquals(null, now.focusOn)
        assertTrue(now.people)
    }

    @Test fun `another file changes nothing`() = runBlocking {
        val store = SettingsStore(context).apply { toggleFavourite("a") }
        val backup = Backup(context, store, BackgroundStore(context)) { true }
        File(context.cacheDir, "backup.zip").writeText("not a backup")
        assertEquals(false, backup.restore(file))
        assertEquals(false, backup.restore(Uri.fromFile(File(context.cacheDir, "missing.zip"))))
        assertEquals(listOf("a"), store.settings.value.favourites)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], application = Application::class)
class DefaultAppsTest {
    @Test fun `finds the default browser and mail app`() {
        val context = RuntimeEnvironment.getApplication()
        fun install(name: String, action: String, scheme: String) {
            val activity = ComponentName(name, "$name.Main")
            shadowOf(context.packageManager).addActivityIfNotPresent(activity)
            shadowOf(context.packageManager).addIntentFilterForActivity(activity, IntentFilter(action).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addCategory(Intent.CATEGORY_BROWSABLE)
                addDataScheme(scheme)
            })
        }
        assertEquals(DefaultApps(), AppRepository(context).defaults())
        install("org.browser", Intent.ACTION_VIEW, "http")
        install("org.mail", Intent.ACTION_SENDTO, "mailto")
        shadowOf(context.getSystemService(TelecomManager::class.java)).setDefaultDialerPackage("org.dialer")
        assertEquals(DefaultApps("org.dialer", "org.browser", "org.mail"), AppRepository(context).defaults())
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], application = Application::class)
class AssistantShortcutsTest {
    @Test fun `lists the shortcuts of assistant apps for the home app only`() {
        val context = RuntimeEnvironment.getApplication()
        val launcher = shadowOf(context.getSystemService(LauncherApps::class.java))
        Secure.putString(context.contentResolver, "assistant", "p.claude/.Voice")
        fun shortcut(app: String, id: String, label: String) = launcher.addDynamicShortcut(
            ShortcutInfo.Builder(context.createPackageContext(context.packageName, 0), id).setShortLabel(label).setIntent(Intent("x")).build()
                .also { ReflectionHelpers.setField(it, "mPackageName", app) },
        )
        shortcut("p.claude", "voice", "Voice mode")
        shortcut("p.other", "voice", "Not an assistant")
        shortcut("com.google.android.apps.bard", "live", "Live")
        val apps = AppRepository(context)
        launcher.setHasShortcutHostPermission(false)
        assertEquals(null, apps.assistantShortcuts())
        launcher.setHasShortcutHostPermission(true)
        assertEquals(listOf("p.claude/voice", "com.google.android.apps.bard/live"), apps.assistantShortcuts()?.map { "${it.packageName}/${it.id}" })
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], application = Application::class)
class SearchElsewhereTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test fun `the web search asks the default browser first`() {
        val apps = AppRepository(context)
        assertEquals(listOf(null, null), apps.searches("a", SearchPlace.WEB).map { it.`package` })
        val browser = ComponentName("org.browser", "org.browser.Main")
        shadowOf(context.packageManager).addActivityIfNotPresent(browser)
        shadowOf(context.packageManager).addIntentFilterForActivity(browser, IntentFilter(Intent.ACTION_VIEW).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            addCategory(Intent.CATEGORY_BROWSABLE)
            addDataScheme("http")
        })
        val first = apps.searches("fish & chips", SearchPlace.WEB).first()
        assertEquals("org.browser", first.`package`)
        assertEquals("fish & chips", first.getStringExtra("query"))
        assertEquals("market://search?q=fish%20%26%20chips&c=apps", apps.searches("fish & chips", SearchPlace.PLAY_STORE).first().dataString)
    }

    @Test fun `the history outlives the app but not clearing`() {
        val web = PastSearch.Elsewhere("fish & chips", SearchPlace.WEB)
        val app = PastSearch.App("a/Main/0")
        HistoryStore(context).apply { remember(web); remember(app) }
        assertEquals(listOf(app, web), HistoryStore(context).searches.value)
        HistoryStore(context).forget(app)
        assertEquals(listOf(web), HistoryStore(context).searches.value)
        HistoryStore(context).clear()
        assertEquals(emptyList<PastSearch>(), HistoryStore(context).searches.value)
        File(context.noBackupFilesDir, "searches.json").writeText("broken")
        assertEquals(emptyList<PastSearch>(), HistoryStore(context).searches.value)
    }
}

/** Reads from stand-ins for Android's own calendar and contacts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], application = Application::class)
class ProvidersTest {
    private val context get() = RuntimeEnvironment.getApplication()

    class Rows : ContentProvider() {
        override fun onCreate() = true
        override fun query(uri: Uri, columns: Array<out String>?, where: String?, values: Array<out String>?, order: String?) =
            MatrixCursor(columns).apply { rows.forEach { addRow(it) } }
        override fun getType(uri: Uri) = null
        override fun insert(uri: Uri, values: ContentValues?) = null
        override fun delete(uri: Uri, where: String?, values: Array<out String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<out String>?) = 0
    }

    @Test fun `declined, cancelled and all-day events are left out`() = runBlocking {
        Robolectric.setupContentProvider(Rows::class.java, "com.android.calendar")
        rows = listOf(
            arrayOf(1, "Standup", 100, 200, 0, 1, 1), arrayOf(2, "Declined", 100, 200, 0, 2, 1),
            arrayOf(3, "Cancelled", 100, 200, 0, 1, 2), arrayOf(4, "Holiday", 100, 200, 1, 0, null), arrayOf(5, null, 100, 200, 0, 0, null),
        )
        val agenda = Agenda(context)
        agenda.refresh(true)
        assertEquals(emptyList<CalendarEvent>(), agenda.events.value)
        shadowOf(context).grantPermissions(Manifest.permission.READ_CALENDAR)
        agenda.refresh(true)
        assertEquals(listOf("Standup", ""), agenda.events.value.map { it.title })
        agenda.refresh(false)
        assertEquals(emptyList<CalendarEvent>(), agenda.events.value)
    }

    @Test fun `each contact is listed once with the first number`() = runBlocking {
        Robolectric.setupContentProvider(Rows::class.java, "com.android.contacts")
        rows = listOf(arrayOf(1, "k", "Ana", "111"), arrayOf(2, "m", "Marko", "222"), arrayOf(1, "k", "Ana", "333"), arrayOf(3, "n", null, "444"))
        val people = People(context)
        people.refresh(true)
        assertEquals(emptyList<Person>(), people.people.value)
        shadowOf(context).grantPermissions(Manifest.permission.READ_CONTACTS)
        people.refresh(true)
        assertEquals(listOf(Person(1, "k", "Ana", "111"), Person(2, "m", "Marko", "222")), people.people.value)
        assertEquals("tel:111", People.call(people.people.value[0]).dataString)
    }

    private companion object {
        var rows: List<Array<Any?>> = emptyList()
    }
}
