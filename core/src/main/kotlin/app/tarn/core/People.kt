package app.tarn.core

import java.text.Collator
import java.util.Locale

/** Someone in the phone's contacts, with the number to call or message first. */
data class Person(val id: Long, val lookupKey: String, val name: String, val number: String)

/** The best matches for [query], best first. A single letter would match almost anyone, so it finds nobody. */
fun searchPeople(people: List<Person>, query: String, limit: Int = 4, locale: Locale = Locale.getDefault()): List<Person> {
    if (query.trim().length < 2) return emptyList()
    val collator = Collator.getInstance(locale)
    return people
        .mapNotNull { person -> matchRank(person.name, query)?.takeIf { it <= LOOSEST }?.let { it to person } }
        .sortedWith(compareBy<Pair<Int, Person>> { it.first }.then { a, b -> collator.compare(a.second.name, b.second.name) })
        .map { it.second }
        .take(limit)
}

/** Scattered letters are a fair guess at an app, but not at whom to call. */
private const val LOOSEST = 4
