package app.tarn.data

import android.app.ActivityOptions
import android.app.SearchManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.service.voice.VoiceInteractionService
import android.telecom.TelecomManager
import android.util.Log
import app.tarn.core.AppEntry
import app.tarn.core.DefaultApps
import app.tarn.core.SearchPlace
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The launchable apps of every profile, kept current as packages come and go. */
class AppRepository(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val reloads = Channel<Unit>(Channel.CONFLATED)

    private val revisions = ConcurrentHashMap<String, Int>()
    private val state = MutableStateFlow<List<AppEntry>?>(null)

    /** Null until the first load has finished. */
    val apps: StateFlow<List<AppEntry>?> = state.asStateFlow()

    init {
        launcherApps.registerCallback(object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = reload()
            override fun onPackageAdded(packageName: String, user: UserHandle) = reload()
            override fun onPackageChanged(packageName: String, user: UserHandle) {
                revisions.merge(packageName, 1, Int::plus)
                reload()
            }
            override fun onPackagesAvailable(packages: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
            override fun onPackagesUnavailable(packages: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
        }, Handler(Looper.getMainLooper()))
        scope.launch {
            for (request in reloads) {
                runCatching { load() }
                    .onSuccess { state.value = it }
                    .onFailure { Log.w(TAG, "Could not read the app list", it) }
            }
        }
        reload()
    }

    /** Also called on resume, because a language change or paused profile sends no callback. */
    fun reload() {
        reloads.trySend(Unit)
    }

    private fun load(): List<AppEntry> = launcherApps.profiles.flatMap { user ->
        val serial = users.getSerialNumberForUser(user)
        launcherApps.getActivityList(null, user)
            .filter { it.componentName.packageName != context.packageName }
            .map {
                AppEntry(
                    packageName = it.componentName.packageName,
                    className = it.componentName.className,
                    userSerial = serial,
                    systemLabel = it.label.toString(),
                    isWorkProfile = user != Process.myUserHandle(),
                    revision = revisions[it.componentName.packageName] ?: 0,
                )
            }
    }

    /** Without a default, Android names its own chooser here, which is never in the app list. */
    fun defaults() = DefaultApps(
        phone = context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage,
        browser = browser(),
        mail = handler(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))),
    )

    private fun browser() = handler(Intent(Intent.ACTION_VIEW, Uri.parse("http://")).addCategory(Intent.CATEGORY_BROWSABLE))

    private fun handler(intent: Intent) =
        context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName

    /**
     * Ways to look for [query] in [place], best first. On the web that is the default browser, which uses the
     * search engine chosen in it, then whatever app the phone searches the web with, then a plain page.
     */
    fun searches(query: String, place: SearchPlace): List<Intent> {
        val text = Uri.encode(query)
        fun page(address: String) = Intent(Intent.ACTION_VIEW, Uri.parse(address))
        return when (place) {
            SearchPlace.WEB -> {
                val search = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query)
                listOfNotNull(browser()?.let { Intent(search).setPackage(it) }, search, page("https://www.google.com/search?q=$text"))
            }
            SearchPlace.PLAY_STORE -> listOf(
                page("market://search?q=$text&c=apps").setPackage("com.android.vending"),
                page("https://play.google.com/store/search?q=$text&c=apps"),
            )
        }
    }

    fun userOf(app: AppEntry): UserHandle? = users.getUserForSerialNumber(app.userSerial)

    fun open(app: AppEntry, options: ActivityOptions?): Boolean = attempt {
        launcherApps.startMainActivity(ComponentName(app.packageName, app.className), requireUser(app), null, options?.toBundle())
    }

    fun openInfo(app: AppEntry): Boolean = attempt {
        launcherApps.startAppDetailsActivity(ComponentName(app.packageName, app.className), requireUser(app), null, null)
    }

    @Suppress("DEPRECATION") // ACTION_UNINSTALL_PACKAGE is the only form that takes a profile.
    fun uninstall(app: AppEntry): Boolean = attempt {
        context.startActivity(
            Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.fromParts("package", app.packageName, null))
                .putExtra(Intent.EXTRA_USER, requireUser(app))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Android only shares shortcuts with the default home app; otherwise this is empty. */
    fun shortcuts(app: AppEntry): List<ShortcutInfo> = runCatching {
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        val query = LauncherApps.ShortcutQuery()
            .setPackage(app.packageName)
            .setActivity(ComponentName(app.packageName, app.className))
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)
        launcherApps.getShortcuts(query, requireUser(app)).orEmpty()
            .filter { it.isEnabled }
            .sortedWith(compareBy({ !it.isDeclaredInManifest }, { it.rank }))
            .take(4)
    }.getOrElse {
        Log.w(TAG, "Could not read shortcuts", it)
        emptyList()
    }

    fun openShortcut(shortcut: ShortcutInfo): Boolean = attempt { launcherApps.startShortcut(shortcut, null, null) }

    /** The app chosen as assistant in Android's settings. Android has no public name for that setting. */
    fun chosenAssistant(): String? = runCatching { Settings.Secure.getString(context.contentResolver, "assistant") }.getOrNull()
        ?.let(ComponentName::unflattenFromString)?.packageName

    /** The shortcuts of every app that can be the assistant, the chosen one first. Null unless Tarn is the default home app. */
    fun assistantShortcuts(): List<AssistantShortcut>? = runCatching {
        if (!launcherApps.hasShortcutHostPermission()) return null
        val packages = context.packageManager
        val screens = packages.queryIntentActivities(Intent(Intent.ACTION_ASSIST), 0).map { it.activityInfo.packageName }
        val services = packages.queryIntentServices(Intent(VoiceInteractionService.SERVICE_INTERFACE), 0).map { it.serviceInfo.packageName }
        (listOfNotNull(chosenAssistant()) + (screens + services).sorted() + GEMINI).distinct().flatMap { name ->
            val app = runCatching { packages.getApplicationInfo(name, 0).loadLabel(packages).toString() }.getOrDefault(name)
            val query = LauncherApps.ShortcutQuery().setPackage(name).setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
            )
            launcherApps.getShortcuts(query, Process.myUserHandle()).orEmpty().filter { it.isEnabled }.map {
                AssistantShortcut(name, it.id, app, (it.shortLabel ?: it.longLabel ?: it.id).toString())
            }
        }
    }.getOrElse {
        Log.w(TAG, "Could not read the assistants' shortcuts", it)
        emptyList()
    }

    /** False if the app or its shortcut is gone, or Tarn is no longer the default home app. */
    fun openAssistantShortcut(shortcut: AssistantShortcut): Boolean = attempt {
        launcherApps.startShortcut(shortcut.packageName, shortcut.id, null, null, Process.myUserHandle())
    }

    private fun requireUser(app: AppEntry) = checkNotNull(userOf(app)) { "Profile is gone" }

    private fun attempt(action: () -> Unit): Boolean = runCatching(action)
        .onFailure { Log.w(TAG, "Launch failed", it) }
        .isSuccess

    private companion object {
        const val TAG = "Tarn"

        /** Gemini answers as assistant through the Google app, so its own app may not say that it can be one. */
        const val GEMINI = "com.google.android.apps.bard"
    }
}
