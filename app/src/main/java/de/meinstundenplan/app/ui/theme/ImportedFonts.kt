package de.meinstundenplan.app.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

private const val MAX_FONT_BYTES = 10 * 1024 * 1024
private const val MAX_FONTS = 10
private val validId = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")

data class ImportedFont(val id: String, val name: String)

/** Copy with a hard limit even when the document provider does not report its size. */
internal fun copyFontBytes(input: InputStream, output: OutputStream, limit: Int = MAX_FONT_BYTES) {
    val buffer = ByteArray(8192)
    var total = 0L
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        if (count == 0) continue
        total += count
        require(total <= limit) { "Die Schriftdatei ist größer als 10 MB." }
        output.write(buffer, 0, count)
    }
    require(total > 0) { "Die Schriftdatei ist leer." }
}

internal fun supportedFontHeader(bytes: ByteArray): Boolean = bytes.size >= 4 && (
    bytes.sliceArray(0..3).contentEquals(byteArrayOf(0, 1, 0, 0)) ||
    bytes.sliceArray(0..3).contentEquals("OTTO".toByteArray(Charsets.US_ASCII)) ||
    bytes.sliceArray(0..3).contentEquals("true".toByteArray(Charsets.US_ASCII))
)

class ImportedFontStore(context: Context) {
    private val app = context.applicationContext
    private val directory = File(app.filesDir, "imported_fonts")
    private val prefs = app.getSharedPreferences("imported_fonts", Context.MODE_PRIVATE)

    fun file(id: String): File? = if (validId.matches(id)) File(directory, "$id.font").takeIf { it.isFile } else null
    fun list(): List<ImportedFont> = prefs.all.mapNotNull { (id, name) ->
        if (name is String && file(id) != null) ImportedFont(id, name) else null
    }.sortedBy { it.name.lowercase() }

    /** Import one standalone TTF/OTF, validate before committing, never use the provider's name as a path. */
    fun import(uri: Uri): ImportedFont {
        require(list().size < MAX_FONTS) { "Maximal zehn eigene Schriftarten. Bitte zuerst eine entfernen." }
        val name = runCatching {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()?.filterNot { it.isISOControl() }?.trim()?.take(80)?.takeIf { it.isNotEmpty() } ?: "Eigene Schrift"
        check(directory.exists() || directory.mkdirs()) { "Schriftspeicher konnte nicht erstellt werden." }
        val id = UUID.randomUUID().toString()
        val temporary = File(directory, "$id.tmp")
        val destination = File(directory, "$id.font")
        try {
            val stream = app.contentResolver.openInputStream(uri) ?: error("Datei konnte nicht geöffnet werden.")
            stream.use { input -> temporary.outputStream().use { output -> copyFontBytes(input, output) } }
            val header = ByteArray(4)
            val count = temporary.inputStream().use { it.read(header) }
            require(count == 4 && supportedFontHeader(header)) { "Bitte eine einzelne TTF- oder OTF-Datei auswählen." }
            try { Typeface.Builder(temporary).build() } catch (_: RuntimeException) { error("Die Schriftdatei ist ungültig oder wird nicht unterstützt.") }
            check(temporary.renameTo(destination)) { "Die Schriftdatei konnte nicht gespeichert werden." }
            check(prefs.edit().putString(id, name).commit()) { "Die Schriftart konnte nicht gespeichert werden." }
            return ImportedFont(id, name)
        } catch (e: Exception) {
            temporary.delete()
            destination.delete()
            throw e
        }
    }

    fun delete(id: String) {
        if (!validId.matches(id)) return
        check(prefs.edit().remove(id).commit()) { "Die Schriftart konnte nicht entfernt werden." }
        File(directory, "$id.font").delete()
    }
}
