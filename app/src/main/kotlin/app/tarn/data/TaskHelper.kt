package app.tarn.data

import androidx.annotation.Keep
import app.tarn.BuildConfig
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/** Runs in a process of its own that Shizuku starts, where these commands are allowed. */
@Keep
class TaskHelper : ITasks.Stub() {
    override fun list(): String = run("cmd", "activity", "stack", "list")

    /** Does what swiping the app away in the recents screen does. */
    override fun remove(taskId: Int) {
        run("cmd", "activity", "stack", "remove", taskId.toString())
    }

    override fun allowPhoneGrey() {
        run("pm", "grant", BuildConfig.APPLICATION_ID, "android.permission.WRITE_SECURE_SETTINGS")
    }

    /** Presses the sleep key, which only ever turns the screen off. Fingerprint and face still unlock it. */
    override fun turnScreenOff() {
        run("input", "keyevent", "KEYCODE_SLEEP")
    }

    override fun destroy() = exitProcess(0)

    private fun run(vararg command: String): String {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val text = process.inputStream.bufferedReader().use { it.readText() }
        process.waitFor(5, TimeUnit.SECONDS)
        return text
    }
}
