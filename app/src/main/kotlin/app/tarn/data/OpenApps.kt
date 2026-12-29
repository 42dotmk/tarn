package app.tarn.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import app.tarn.BuildConfig
import app.tarn.core.AppEntry
import app.tarn.core.OpenTask
import app.tarn.core.parseTasks
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

/** What still stands between Tarn and the list of open apps. */
enum class Helper { UNSUPPORTED, MISSING, STOPPED, NOT_ALLOWED, READY }

/** Which app, in which profile. */
data class OpenApp(val packageName: String, val userSerial: Long)

val AppEntry.asOpen get() = OpenApp(packageName, userSerial)

/**
 * The apps in Android's recents list, and a way to clear them from it. Android keeps both from normal
 * apps, so this goes through Shizuku, which the user installs, starts and allows.
 */
class OpenApps(private val context: Context, private val connect: suspend () -> ITasks? = Connector::tasks) {
    private val users = context.getSystemService(UserManager::class.java)
    private val state = MutableStateFlow(emptySet<OpenApp>())
    private val helperState = MutableStateFlow(Helper.UNSUPPORTED)

    /** Empty whenever Tarn can't tell. */
    val open: StateFlow<Set<OpenApp>> = state.asStateFlow()
    val helper: StateFlow<Helper> = helperState.asStateFlow()

    fun checkHelper(): Helper {
        val now = when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> Helper.UNSUPPORTED
            running() -> if (allowed()) Helper.READY else Helper.NOT_ALLOWED
            context.packageManager.getLaunchIntentForPackage(SHIZUKU) != null -> Helper.STOPPED
            else -> Helper.MISSING
        }
        helperState.value = now
        if (now != Helper.READY) state.value = emptySet()
        return now
    }

    private fun running() = runCatching { Shizuku.pingBinder() && !Shizuku.isPreV11() }.getOrDefault(false)
    private fun allowed() = runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)

    /** Takes the user to whatever is still missing. */
    fun goOn(start: (Intent) -> Unit) {
        when (checkHelper()) {
            Helper.MISSING -> start(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
            Helper.STOPPED -> context.packageManager.getLaunchIntentForPackage(SHIZUKU)?.let(start)
            // Shizuku no longer asks once it was refused for good; there it can still be allowed by hand.
            Helper.NOT_ALLOWED -> if (runCatching { Shizuku.shouldShowRequestPermissionRationale() }.getOrDefault(true)) {
                context.packageManager.getLaunchIntentForPackage(SHIZUKU)?.let(start)
            } else {
                runCatching { Shizuku.requestPermission(0) }
            }
            Helper.UNSUPPORTED, Helper.READY -> Unit
        }
    }

    suspend fun refresh() {
        tasks()?.let(::show)
    }

    /** Clears these apps from recents. Returns the ones that are still there afterwards. */
    suspend fun close(apps: Set<OpenApp>): Set<OpenApp> {
        val before = tasks() ?: return apps
        before.filter { it.app in apps }.forEach { task -> ask { it.remove(task.id) } }
        // Android takes a moment. Only its own list says whether an app is really gone.
        repeat(8) {
            val now = tasks() ?: return apps
            show(now)
            if (now.none { it.app in apps }) return emptySet()
            delay(250)
        }
        return apps.filterTo(mutableSetOf()) { it in state.value }
    }

    /** Grants the permission behind the black and white phone, without a computer. */
    suspend fun allowPhoneGrey() {
        ask { it.allowPhoneGrey() }
    }

    /** False if the helper isn't there to do it. */
    suspend fun turnScreenOff(): Boolean = ask { it.turnScreenOff() } != null

    /** Starts the helper ahead of time, so that the first double tap doesn't have to wait for it. */
    suspend fun wake() {
        ask { }
    }

    private suspend fun tasks(): List<OpenTask>? = ask { it.list() }?.let(::parseTasks)

    private fun show(tasks: List<OpenTask>) {
        state.value = tasks.mapTo(mutableSetOf()) { it.app }
    }

    private val OpenTask.app
        get() = OpenApp(packageName, users.getSerialNumberForUser(UserHandle.getUserHandleForUid(userId * UIDS_PER_USER)))

    private suspend fun <T> ask(question: (ITasks) -> T): T? = withContext(Dispatchers.IO) {
        runCatching { connect()?.let(question) }.onFailure { Log.w("Tarn", "The helper did not answer", it) }.getOrNull()
    }

    companion object {
        const val SHIZUKU = "moe.shizuku.privileged.api"
        private const val UIDS_PER_USER = 100_000
    }
}

/** Keeps one connection to the helper process. */
private object Connector {
    private var waiting: CompletableDeferred<ITasks>? = null

    private val args = Shizuku.UserServiceArgs(ComponentName(BuildConfig.APPLICATION_ID, TaskHelper::class.java.name))
        .daemon(false)
        .processNameSuffix("tasks")
        .version(BuildConfig.VERSION_CODE)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder?) {
            if (binder != null) synchronized(Connector) { waiting }?.complete(ITasks.Stub.asInterface(binder))
        }

        override fun onServiceDisconnected(name: ComponentName) = synchronized(Connector) { waiting = null }
    }

    suspend fun tasks(): ITasks? {
        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) return null
        val (answer, fresh) = synchronized(this) {
            val old = waiting?.takeUnless { it.isCompleted && !it.getCompletedOrNull().isAlive() }
            (old ?: CompletableDeferred<ITasks>().also { waiting = it }) to (old == null)
        }
        if (fresh) Shizuku.bindUserService(args, connection)
        return withTimeoutOrNull(8000) { answer.await() } ?: null.also { synchronized(this) { waiting = null } }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun CompletableDeferred<ITasks>.getCompletedOrNull() = runCatching { getCompleted() }.getOrNull()
    private fun ITasks?.isAlive() = this?.asBinder()?.isBinderAlive == true
}
