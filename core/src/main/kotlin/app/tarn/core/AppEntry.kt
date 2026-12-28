package app.tarn.core

/** One launchable activity. [key] is stable across restarts and distinct per user profile. */
data class AppEntry(
    val packageName: String,
    val className: String,
    val userSerial: Long,
    val systemLabel: String,
    val customLabel: String? = null,
    val isWorkProfile: Boolean = false,
    /** Goes up when the package changes, so a new icon replaces the old one. */
    val revision: Int = 0,
) {
    val key: String get() = "$packageName/$className#$userSerial"
    val label: String get() = customLabel?.takeIf { it.isNotBlank() } ?: systemLabel
}
