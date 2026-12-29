package app.tarn.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Contacts
import android.util.Log
import app.tarn.core.Person
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** The contacts that have a phone number, for the search. Kept in memory only. */
class People(private val context: Context) {
    private val state = MutableStateFlow(emptyList<Person>())
    val people: StateFlow<List<Person>> = state.asStateFlow()

    val allowed get() = context.has(Manifest.permission.READ_CONTACTS)

    suspend fun refresh(wanted: Boolean) {
        state.value = if (wanted && allowed) withContext(Dispatchers.IO) { read() } else emptyList()
    }

    private fun read(): List<Person> = runCatching {
        val columns = arrayOf(Phone.CONTACT_ID, Phone.LOOKUP_KEY, Phone.DISPLAY_NAME_PRIMARY, Phone.NUMBER)
        // The number the user made the default comes first, then a mobile one.
        val order = "${Phone.IS_SUPER_PRIMARY} DESC, ${Phone.IS_PRIMARY} DESC, ${Phone.TYPE} = ${Phone.TYPE_MOBILE} DESC, ${Phone._ID}"
        val found = linkedMapOf<Long, Person>()
        context.contentResolver.query(Phone.CONTENT_URI, columns, null, null, order)?.use { row ->
            while (row.moveToNext()) {
                val name = row.getString(2)?.trim().orEmpty()
                val number = row.getString(3)?.trim().orEmpty()
                if (name.isEmpty() || number.isEmpty()) continue
                found.getOrPut(row.getLong(0)) { Person(row.getLong(0), row.getString(1).orEmpty(), name, number) }
            }
        }
        found.values.toList()
    }.onFailure { Log.w("Tarn", "Could not read the contacts", it) }.getOrDefault(emptyList())

    companion object {
        fun show(person: Person) = Intent(Intent.ACTION_VIEW, Contacts.getLookupUri(person.id, person.lookupKey))

        /** Opens the phone app with the number filled in. The user still presses call there. */
        fun call(person: Person) = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", person.number, null))

        fun message(person: Person) = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", person.number, null))
    }
}
