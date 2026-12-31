package app.tarn.core

import java.util.Locale

/** Where to look for something that isn't on the phone. */
enum class SearchPlace { WEB, PLAY_STORE }

/** Something the search was used for. */
sealed interface PastSearch {
    /** The same for two searches that should be listed once. */
    val id: String

    data class App(val key: String) : PastSearch {
        override val id get() = "app $key"
    }

    data class Elsewhere(val query: String, val place: SearchPlace) : PastSearch {
        override val id get() = "$place ${query.lowercase(Locale.ROOT)}"
    }
}

const val HISTORY_LIMIT = 20

/** Newest first, each once. */
fun List<PastSearch>.remembering(search: PastSearch): List<PastSearch> =
    (listOf(search) + forgetting(search)).take(HISTORY_LIMIT)

fun List<PastSearch>.forgetting(search: PastSearch): List<PastSearch> = filter { it.id != search.id }
