package app.tarn.data

import android.content.Context
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Saves the settings and the background picture to one file, and reads them back. */
class Backup(
    private val context: Context,
    private val settings: SettingsStore,
    private val backgrounds: BackgroundStore,
    private val greyAllowed: () -> Boolean,
) {
    suspend fun save(to: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val now = settings.settings.value
            val document = JSONObject().put(MARK, VERSION).put("settings", JSONObject(SettingsStore.encode(now)))
            // "wt" also empties a longer file that is being replaced.
            checkNotNull(context.contentResolver.openOutputStream(to, "wt")).use { out ->
                ZipOutputStream(out).use { zip ->
                    zip.putNextEntry(ZipEntry(SETTINGS))
                    zip.write(document.toString(2).toByteArray())
                    zip.closeEntry()
                    now.picture?.let(backgrounds::fileOf)?.takeIf { it.exists() }?.let { picture ->
                        zip.putNextEntry(ZipEntry(PICTURE))
                        picture.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        }.onFailure { Log.w("Tarn", "Could not save the backup", it) }.isSuccess
    }

    /** Replaces the settings with those in the file. Nothing changes if it isn't one of Tarn's backups. */
    suspend fun restore(from: Uri): Boolean = withContext(Dispatchers.IO) {
        val extracted = File(context.cacheDir, "restored-picture")
        try {
            runCatching {
                val saved = checkNotNull(read(from, extracted)) { "Not a backup" }
                val picture = if (extracted.exists()) backgrounds.import(Uri.fromFile(extracted)) else null
                settings.update { now -> saved.adoptedBy(now, picture) }
                backgrounds.keepOnly(picture.orEmpty())
            }.onFailure { Log.w("Tarn", "Could not restore the backup", it) }.isSuccess
        } finally {
            extracted.delete()
        }
    }

    private fun Settings.adoptedBy(now: Settings, picture: String?) = copy(
        picture = picture,
        background = if (background == Background.PICTURE && picture == null) Background.PLAIN else background,
        // Android ties a widget to the installation it was added on.
        widgets = now.widgets,
        greyPhone = greyPhone && greyAllowed(),
        focusOn = null,
        focusPause = null,
    )

    private fun read(from: Uri, picture: File): Settings? {
        picture.delete()
        var found: Settings? = null
        ZipInputStream(checkNotNull(context.contentResolver.openInputStream(from))).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                when (entry.name) {
                    SETTINGS -> {
                        val document = JSONObject(String(zip.upTo(MAX_SETTINGS)))
                        check(document.getInt(MARK) <= VERSION) { "Saved by a newer version" }
                        found = SettingsStore.decode(document.getJSONObject("settings").toString())
                    }
                    PICTURE -> picture.writeBytes(zip.upTo(MAX_PICTURE))
                }
            }
        }
        return found
    }

    /** Reads this entry, but refuses a file that would fill the phone's memory. */
    private fun InputStream.upTo(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(64 * 1024)
        while (true) {
            val count = read(chunk)
            if (count < 0) return out.toByteArray()
            out.write(chunk, 0, count)
            check(out.size() <= limit) { "Too large" }
        }
    }

    private companion object {
        const val MARK = "tarnview-backup"
        const val VERSION = 1
        const val SETTINGS = "settings.json"
        const val PICTURE = "background.jpg"
        const val MAX_SETTINGS = 4 * 1024 * 1024
        const val MAX_PICTURE = 32 * 1024 * 1024
    }
}
