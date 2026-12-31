package app.tarn.data

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import app.tarn.core.PastSearch
import app.tarn.core.SearchPlace
import app.tarn.core.forgetting
import app.tarn.core.remembering
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** What was searched for, newest first. Kept apart from the settings, in a folder Android never backs up. */
class HistoryStore(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "searches.json"))
    private val state = MutableStateFlow(read())
    val searches: StateFlow<List<PastSearch>> = state.asStateFlow()

    fun remember(search: PastSearch) = save(state.value.remembering(search))
    fun forget(search: PastSearch) = save(state.value.forgetting(search))
    fun clear() = save(emptyList())

    private fun save(searches: List<PastSearch>) {
        state.value = searches
        runCatching {
            if (searches.isEmpty()) return@runCatching file.delete()
            val out = file.startWrite()
            try {
                out.write(encode(searches).toByteArray())
                file.finishWrite(out)
            } catch (e: Exception) {
                file.failWrite(out)
                throw e
            }
        }.onFailure { Log.w("Tarn", "Could not save the search history", it) }
    }

    private fun read(): List<PastSearch> {
        if (!file.baseFile.exists()) return emptyList()
        return runCatching { decode(String(file.readFully())) }.getOrDefault(emptyList())
    }

    private fun encode(searches: List<PastSearch>) = JSONArray(
        searches.map {
            when (it) {
                is PastSearch.App -> JSONObject().put("app", it.key)
                is PastSearch.Elsewhere -> JSONObject().put("query", it.query).put("place", it.place.name)
            }
        },
    ).toString()

    private fun decode(text: String): List<PastSearch> {
        val list = JSONArray(text)
        return List(list.length()) { list.getJSONObject(it) }.mapNotNull { json ->
            if (json.has("app")) return@mapNotNull PastSearch.App(json.getString("app"))
            val place = SearchPlace.entries.find { it.name == json.optString("place") } ?: return@mapNotNull null
            PastSearch.Elsewhere(json.getString("query"), place)
        }
    }
}
