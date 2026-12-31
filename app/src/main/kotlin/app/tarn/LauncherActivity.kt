package app.tarn

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings as SystemSettings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tarn.core.AppEntry
import app.tarn.core.CalendarEvent
import app.tarn.core.FocusId
import app.tarn.core.PastSearch
import app.tarn.core.Person
import app.tarn.core.SearchPlace
import app.tarn.data.Agenda
import app.tarn.data.AppIcon
import app.tarn.data.Conversation
import app.tarn.data.Helper
import app.tarn.data.NotificationListener
import app.tarn.data.People
import app.tarn.data.Settings
import app.tarn.data.WidgetBoard
import app.tarn.data.WidgetOffer
import app.tarn.data.WidgetSlot
import app.tarn.data.declares
import app.tarn.data.has
import app.tarn.data.sendReply
import app.tarn.ui.Access
import app.tarn.ui.IconSource
import app.tarn.ui.LauncherHost
import app.tarn.ui.LauncherRoot
import app.tarn.ui.LocalIcons
import app.tarn.ui.LocalWallpaperGlass
import app.tarn.ui.LocalWidgets
import app.tarn.ui.WindowGlass
import app.tarn.ui.isDark
import app.tarn.ui.rememberClock
import java.time.LocalDate
import java.time.LocalDateTime
import rikka.shizuku.Shizuku

class LauncherActivity : ComponentActivity(), LauncherHost {
    private val model: LauncherViewModel by viewModels()
    private val tarn get() = application as TarnApp

    private var isDefaultHome by mutableStateOf(false)
    private var previewsAllowed by mutableStateOf(false)
    private var greyAllowed by mutableStateOf(false)
    private var calendar by mutableStateOf(Access.MISSING)
    private var contacts by mutableStateOf(Access.MISSING)
    private val askForRole = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refreshAccess() }

    private val askForPicture = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { source ->
        if (source != null) {
            model.usePicture(source) { Toast.makeText(this, R.string.cannot_open_picture, Toast.LENGTH_SHORT).show() }
        }
    }

    private val askForCalendar = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) model.refresh() else tell(R.string.calendar_refused)
        tarn.settings.update { it.copy(nextEvent = granted) }
        refreshAccess()
    }
    private val askForContacts = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) tell(R.string.contacts_refused)
        tarn.settings.update { it.copy(people = granted) }
        refreshAccess()
    }
    private val askWhereToSave = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { target ->
        if (target != null) model.saveBackup(target) { tell(if (it) R.string.backup_saved else R.string.backup_failed) }
    }
    private val askWhatToRestore = registerForActivityResult(ActivityResultContracts.OpenDocument()) { source ->
        if (source != null) model.restoreBackup(source) { tell(if (it) R.string.restore_done else R.string.restore_failed) }
    }

    private val widgets by lazy { WidgetBoard(this) }
    private val glass by lazy { WindowGlass(this) }
    private val askToBind = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) setUpNewWidget() else dropNewWidget()
    }

    private val iconSource = object : IconSource {
        override fun cached(app: AppEntry, mono: Boolean): AppIcon? = tarn.icons.cached(app, mono)
        override suspend fun load(app: AppEntry, mono: Boolean): AppIcon? = tarn.icons.load(app, mono)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addBinderReceivedListenerSticky(shizukuCame)
        Shizuku.addBinderDeadListener(shizukuWent)
        Shizuku.addRequestPermissionResultListener(shizukuAnswered)
        enableEdgeToEdge()
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            val screen by model.screen.collectAsStateWithLifecycle()
            val homePresses by model.homePresses.collectAsStateWithLifecycle()
            val backdrop by model.backdrop.collectAsStateWithLifecycle()
            val dark = isDark(state.settings)
            LaunchedEffect(dark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(bars, bars)
            }
            CompositionLocalProvider(LocalIcons provides iconSource, LocalWidgets provides widgets, LocalWallpaperGlass provides glass) {
                LauncherRoot(state, screen, rememberClock(), backdrop, isDefaultHome, previewsAllowed, homePresses, this, greyAllowed, calendar, contacts) { model.screen.value = it }
            }
        }
    }

    private val shizukuCame = Shizuku.OnBinderReceivedListener { model.refreshOpenApps() }
    private val shizukuWent = Shizuku.OnBinderDeadListener { model.refreshOpenApps() }
    private val shizukuAnswered = Shizuku.OnRequestPermissionResultListener { _, _ -> model.refreshOpenApps() }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(shizukuCame)
        Shizuku.removeBinderDeadListener(shizukuWent)
        Shizuku.removeRequestPermissionResultListener(shizukuAnswered)
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        widgets.start()
        glass.start()
    }

    override fun onStop() {
        super.onStop()
        widgets.stop()
        glass.stop()
    }

    override fun onResume() {
        super.onResume()
        tarn.phoneGrey.onHome()
        tarn.apps.reload()
        refreshAccess()
        model.refresh()
        offerAsHome()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) model.goHome()
    }

    private fun holdsHome(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = getSystemService(RoleManager::class.java)
            if (roles.isRoleAvailable(RoleManager.ROLE_HOME)) return roles.isRoleHeld(RoleManager.ROLE_HOME)
        }
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == packageName
    }

    private fun refreshAccess() {
        isDefaultHome = holdsHome()
        previewsAllowed = NotificationListener.isAllowed(this)
        checkGreyAccess()
        calendar = accessTo(Manifest.permission.READ_CALENDAR)
        contacts = accessTo(Manifest.permission.READ_CONTACTS)
    }

    private fun accessTo(permission: String) = when {
        has(permission) -> Access.GRANTED
        declares(permission) -> Access.MISSING
        else -> Access.NOT_IN_BUILD
    }

    override fun showNextEvent(on: Boolean) =
        if (on && !tarn.agenda.allowed) askForCalendar.launch(Manifest.permission.READ_CALENDAR) else change { it.copy(nextEvent = on) }

    override fun findPeople(on: Boolean) =
        if (on && !tarn.people.allowed) askForContacts.launch(Manifest.permission.READ_CONTACTS) else change { it.copy(people = on) }

    override fun openEvent(event: CalendarEvent) = start(Agenda.show(event))
    override fun openPerson(person: Person) = reach(People.show(person))
    override fun call(person: Person) = reach(People.call(person))
    override fun message(person: Person) = reach(People.message(person))

    private fun reach(intent: Intent) {
        start(intent)
        model.screen.value = Screen.HOME
    }

    override fun startFocus(id: FocusId) = change { it.focusStarted(id) }
    override fun endFocus() = change { it.focusEnded(LocalDateTime.now()) }

    override fun turnScreenOff() = model.turnScreenOff {
        // Says what is missing, now that the user can see nothing happened.
        tell(if (tarn.openApps.checkHelper() == Helper.STOPPED) R.string.screen_off_stopped else R.string.screen_off_failed)
    }

    override fun useDoubleTap(on: Boolean) {
        change { it.copy(doubleTap = on) }
        model.refresh()
    }

    override fun saveBackup() = ask { askWhereToSave.launch("TarnView ${LocalDate.now()}.zip") }

    // File managers don't agree on a zip file's type, so all files are offered. Tarn checks what it gets.
    override fun restoreBackup() = ask { askWhatToRestore.launch(arrayOf("*/*")) }

    private fun ask(question: () -> Unit) {
        runCatching(question).onFailure { tell(R.string.cannot_open_action) }
    }

    private fun tell(text: Int) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    override fun checkGreyAccess() {
        greyAllowed = tarn.phoneGrey.allowed
    }

    override fun allowPhoneGrey() = model.allowPhoneGrey()

    override fun showOpenApps(on: Boolean) {
        tarn.settings.update { it.copy(openApps = on) }
        model.refreshOpenApps()
    }

    override fun setUpOpenApps() = tarn.openApps.goOn(::start)

    override fun close(apps: List<AppEntry>) = model.close(apps) { left ->
        val message = when {
            left.isNotEmpty() -> getString(R.string.close_failed, left.joinToString { it.label })
            apps.size > 1 -> resources.getQuantityString(R.plurals.closed, apps.size, apps.size)
            else -> return@close
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun turnPhoneGrey(on: Boolean) = tarn.phoneGrey.turn(on)
    override fun toggleInColour(app: AppEntry) = tarn.settings.toggleInColour(app.key)

    override fun open(app: AppEntry) {
        if (tarn.apps.open(app, null)) opened(app) else couldNotOpen(app)
    }

    override fun shortcuts(app: AppEntry): List<ShortcutInfo> = tarn.apps.shortcuts(app)

    override fun openShortcut(app: AppEntry, shortcut: ShortcutInfo) {
        if (tarn.apps.openShortcut(shortcut)) opened(app) else couldNotOpen(app)
    }

    private fun opened(app: AppEntry) {
        tarn.phoneGrey.onOpen(app.key)
        model.screen.value = Screen.HOME
    }

    override fun toggleFavourite(app: AppEntry) = tarn.settings.toggleFavourite(app.key)
    override fun toggleHidden(app: AppEntry) = tarn.settings.toggleHidden(app.key)
    override fun rename(app: AppEntry, label: String) = tarn.settings.rename(app.key, label)
    override fun change(change: (Settings) -> Settings) = tarn.settings.update(change)

    override fun moveFavourite(app: AppEntry, step: Int) =
        tarn.settings.moveFavourite(app.key, step, model.state.value.favourites.map { it.key }.toSet())

    override fun reorderFavourites(order: List<String>) = tarn.settings.reorderFavourites(order)

    override fun openInfo(app: AppEntry) {
        if (!tarn.apps.openInfo(app)) couldNotOpen(app)
    }

    override fun uninstall(app: AppEntry) {
        if (!tarn.apps.uninstall(app)) couldNotOpen(app)
    }

    override fun openClock() = start(Intent(AlarmClock.ACTION_SHOW_ALARMS))

    override fun openCalendar() =
        start(Intent(Intent.ACTION_VIEW, Uri.withAppendedPath(CalendarContract.CONTENT_URI, "time/${System.currentTimeMillis()}")))

    override fun searchIn(place: SearchPlace, query: String) {
        val opened = tarn.apps.searches(query, place).any { intent ->
            runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        }
        if (opened) model.screen.value = Screen.HOME else tell(R.string.cannot_open_action)
    }

    override fun remember(search: PastSearch) = tarn.history.remember(search)
    override fun forget(search: PastSearch) = tarn.history.forget(search)
    override fun clearHistory() = tarn.history.clear()

    override fun openAndroidSettings() = start(Intent(SystemSettings.ACTION_SETTINGS))

    override fun assistantShortcuts() = tarn.apps.assistantShortcuts()

    override fun openAssistant() {
        val shortcut = tarn.settings.settings.value.assistantShortcut
        if (shortcut != null && tarn.apps.openAssistantShortcut(shortcut)) return
        // Does the same as the phone's own gesture for the assistant.
        if (showAssist(null)) return
        // Some assistants are only a screen to open.
        val chosen = tarn.apps.chosenAssistant()
        val opened = chosen != null && runCatching {
            startActivity(Intent(Intent.ACTION_ASSIST).setPackage(chosen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (opened) return
        tell(R.string.assistant_missing)
        start(Intent(SystemSettings.ACTION_VOICE_INPUT_SETTINGS))
    }

    override fun openPreviewAccess() = start(Intent(SystemSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS))

    override fun agreeToPreviews() {
        NotificationListener.agree(this)
        refreshAccess()
        if (!previewsAllowed) openPreviewAccess()
    }

    override fun sendFeedback() {
        val subject = getString(R.string.version, BuildConfig.VERSION_NAME)
        // Helps to find a problem. The user sees it in the email and can delete it.
        val body = "\n\n${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}"
        start(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${getString(R.string.feedback_address)}?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}")))
    }

    override fun openPrivacyPolicy() = start(Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.privacy_url))))

    /**
     * Android never lets an app make itself the home app, so the first time Tarn opens it shows the
     * system's prompt. Before Android 10 there is none; there, pressing Home asks which app to use.
     */
    private fun offerAsHome() {
        if (isDefaultHome || tarn.settings.offeredAsHome || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val roles = getSystemService(RoleManager::class.java)
        if (!roles.isRoleAvailable(RoleManager.ROLE_HOME)) return
        tarn.settings.offeredAsHome = true
        askForRole.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))
    }

    /** Opens the system's list, because Android stops showing the prompt once it has been refused twice. */
    override fun makeDefaultHome() = start(Intent(SystemSettings.ACTION_HOME_SETTINGS))

    override fun clear(conversations: List<Conversation>) = NotificationListener.clear(conversations)

    override fun reply(app: AppEntry, conversation: Conversation, text: String): Boolean {
        val passed = conversation.reply?.let { sendReply(this, it, text) } == true
        val message = getString(if (passed) R.string.reply_passed else R.string.reply_failed, app.label)
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        return passed
    }

    override fun addWidget(offer: WidgetOffer) {
        dropNewWidget()
        val id = widgets.allocate()
        model.newWidget = id
        if (widgets.bind(id, offer.provider)) {
            setUpNewWidget()
        } else {
            runCatching { askToBind.launch(widgets.askToBind(id, offer.provider)) }.onFailure { couldNotAddWidget() }
        }
    }

    private fun setUpNewWidget() {
        val id = model.newWidget ?: return
        if (!widgets.mustSetUp(id)) placeNewWidget() else if (!widgets.setUp(id, SET_UP_NEW)) couldNotAddWidget()
    }

    private fun placeNewWidget() {
        val id = model.newWidget ?: return
        model.newWidget = null
        tarn.settings.update { it.copy(widgets = it.widgets + WidgetSlot(id, widgets.firstHeight(id))) }
        model.screen.value = Screen.HOME
    }

    private fun dropNewWidget() {
        model.newWidget?.let(widgets::delete)
        model.newWidget = null
    }

    private fun couldNotAddWidget() {
        dropNewWidget()
        Toast.makeText(this, R.string.widget_failed, Toast.LENGTH_SHORT).show()
    }

    override fun setUpWidget(id: Int) {
        if (!widgets.setUp(id, SET_UP_AGAIN)) Toast.makeText(this, R.string.cannot_open_action, Toast.LENGTH_SHORT).show()
    }

    override fun removeWidget(id: Int) {
        tarn.settings.update { s -> s.copy(widgets = s.widgets.filter { it.id != id }) }
        widgets.delete(id)
    }

    // The widget host can only answer through this older callback.
    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == SET_UP_NEW) if (resultCode == RESULT_OK) placeNewWidget() else dropNewWidget()
    }

    override fun choosePicture() = askForPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    private fun start(intent: Intent) {
        runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { Toast.makeText(this, R.string.cannot_open_action, Toast.LENGTH_SHORT).show() }
    }

    private fun couldNotOpen(app: AppEntry) =
        Toast.makeText(this, getString(R.string.cannot_open, app.label), Toast.LENGTH_SHORT).show()

    private companion object {
        const val SET_UP_NEW = 1
        const val SET_UP_AGAIN = 2
    }
}
