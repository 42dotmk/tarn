package app.tarn.core

import java.text.Collator
import java.util.Locale

private val WORD_BREAK = Regex("[^\\p{L}\\p{N}]+")

private fun fold(text: String): String = stripMarks(text).lowercase(Locale.ROOT)

/** Lower is better; null means no match. */
internal fun matchRank(label: String, query: String): Int? {
    val name = fold(label)
    val wanted = fold(query.trim())
    if (wanted.isEmpty()) return null
    val words = name.split(WORD_BREAK).filter { it.isNotEmpty() }
    return when {
        name == wanted -> 0
        name.startsWith(wanted) -> 1
        words.any { it.startsWith(wanted) } -> 2
        words.size > 1 && words.joinToString("") { it.take(1) }.startsWith(wanted) -> 3
        name.contains(wanted) -> 4
        wanted.length > 1 && isSubsequence(wanted, name) -> 5
        else -> null
    }
}

private fun isSubsequence(needle: String, haystack: String): Boolean {
    var matched = 0
    for (c in haystack) if (matched < needle.length && c == needle[matched]) matched++
    return matched == needle.length
}

/** Matching apps, best first. Searches the original name too, so a renamed app is still found. */
fun searchApps(apps: List<AppEntry>, query: String, locale: Locale = Locale.getDefault()): List<AppEntry> {
    val order = labelOrder(Collator.getInstance(locale))
    return apps
        .mapNotNull { app ->
            val rank = listOfNotNull(matchRank(app.label, query), matchRank(app.systemLabel, query)).minOrNull()
            rank?.let { it to app }
        }
        .sortedWith(compareBy<Pair<Int, AppEntry>> { it.first }.then { a, b -> order.compare(a.second, b.second) })
        .map { it.second }
}
