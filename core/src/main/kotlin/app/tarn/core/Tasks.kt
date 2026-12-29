package app.tarn.core

/** An app's entry in Android's list of recent apps. */
data class OpenTask(val id: Int, val packageName: String, val userId: Int)

private val TaskLine = Regex("""^\s+taskId=(\d+): ([\w.]+)/\S+ .*?userId=(\d+)""")

/** Reads what `cmd activity stack list` prints, leaving out the home screen and the recents screen. */
fun parseTasks(text: String): List<OpenTask> {
    var special = false
    return text.lines().mapNotNull { line ->
        if (line.startsWith("RootTask id=")) special = false
        if ("mActivityType=home" in line || "mActivityType=recents" in line) special = true
        TaskLine.find(line)?.takeUnless { special }?.destructured?.let { (id, name, user) -> OpenTask(id.toInt(), name, user.toInt()) }
    }
}
