package de.meinstundenplan.app.data.backup

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import android.net.Uri
import android.util.Base64
import androidx.room.withTransaction
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import de.meinstundenplan.app.data.local.AppDatabase
import de.meinstundenplan.app.data.model.Favorite
import de.meinstundenplan.app.data.model.PlanType
import de.meinstundenplan.app.data.model.School
import de.meinstundenplan.app.ui.theme.ImportedFontStore
import de.meinstundenplan.app.ui.theme.supportedFontHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

private const val MAX_BACKUP = 150 * 1024 * 1024
private val fontId = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")

class SetupBackup(private val context: Context) {
    private val app = context.applicationContext
    private val db = AppDatabase.getInstance(app)
    private val display = app.getSharedPreferences("plan_display", Context.MODE_PRIVATE)
    private val appearance = app.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    private val sync = app.getSharedPreferences("plan_sync", Context.MODE_PRIVATE)
    private val fontPrefs = app.getSharedPreferences("imported_fonts", Context.MODE_PRIVATE)
    private val credentials = EncryptedSharedPreferences.create(app, "credentials", MasterKey.Builder(app).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(), EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV, EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)

    private fun prefsToJson(prefs: SharedPreferences): JSONObject = JSONObject().apply {
        prefs.all.forEach { (key, value) -> when (value) {
            is String, is Boolean, is Int, is Long -> put(key, value)
            is Set<*> -> put(key, JSONArray(value.filterIsInstance<String>().sorted()))
        } }
    }
    private fun writePrefs(editor: SharedPreferences.Editor, obj: JSONObject) {
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            when (val value = obj.get(key)) {
                is String -> editor.putString(key, value)
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is JSONArray -> editor.putStringSet(key, (0 until value.length()).map { value.getString(it) }.toSet())
                else -> error("Ungültige Einstellung im Backup.")
            }
        }
    }
    suspend fun export(uri: Uri, password: CharArray) = withContext(Dispatchers.IO) {
        val schools = db.schoolDao().getAll()
        val list = JSONArray()
        for (school in schools) {
            val passwordForSchool = credentials.getString(school.id.toString(), null) ?: error("Zugangsdaten einer Schule fehlen.")
            val favorites = JSONArray()
            db.favoriteDao().forSchool(school.id).forEach { favorites.put(JSONObject().put("type", it.planType).put("name", it.name).put("createdAt", it.createdAt)) }
            list.put(JSONObject().put("id", school.id).put("name", school.name).put("number", school.schoolNumber).put("username", school.username).put("server", school.serverSuffix).put("active", school.isActive).put("createdAt", school.createdAt).put("password", passwordForSchool).put("favorites", favorites))
        }
        val fonts = JSONArray()
        val store = ImportedFontStore(app)
        store.list().forEach { font ->
            val file = store.file(font.id) ?: error("Schriftdatei fehlt.")
            require(file.length() in 1..10L * 1024 * 1024) { "Schriftdatei ist zu groß." }
            fonts.put(JSONObject().put("id", font.id).put("name", font.name).put("data", Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)))
        }
        val json = JSONObject().put("version", 1).put("schools", list).put("display", prefsToJson(display)).put("appearance", prefsToJson(appearance)).put("sync", prefsToJson(sync)).put("fonts", fonts)
        val raw = json.toString().toByteArray(Charsets.UTF_8)
        require(raw.size <= MAX_BACKUP - 64) { "Das Backup ist zu groß." }
        val encrypted = BackupCipher.encrypt(raw, password)
        app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(encrypted) } ?: error("Datei kann nicht geschrieben werden.")
    }
    suspend fun restore(uri: Uri, password: CharArray) = withContext(Dispatchers.IO) {
        val data = app.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream(); val buf = ByteArray(8192); var total = 0
            while (true) { val count = input.read(buf); if (count < 0) break; total += count; require(total <= MAX_BACKUP) { "Backup ist zu groß." }; out.write(buf, 0, count) }
            out.toByteArray()
        } ?: error("Datei kann nicht geöffnet werden.")
        val plaintext = BackupCipher.decrypt(data, password)
        val root = JSONObject(plaintext.toString(Charsets.UTF_8))
        require(root.getInt("version") == 1) { "Unbekannte Backupversion." }
        val schools = root.getJSONArray("schools")
        val fonts = root.getJSONArray("fonts")
        require(schools.length() in 1..100 && fonts.length() <= 10) { "Ungültiges Backup." }
        // Validate all content before touching persistent state.
        val ids = mutableSetOf<Long>()
        val validatedSchools = (0 until schools.length()).map { index ->
            val item = schools.getJSONObject(index); val id = item.getLong("id")
            require(id > 0 && ids.add(id) && item.getString("number").matches(Regex("[0-9]{1,12}")))
            require(item.getString("username") in setOf("schueler", "lehrer") && item.getInt("server") in 0..10)
            require(item.getString("name").length <= 200 && item.getString("password").length in 1..1024)
            val favorites = item.getJSONArray("favorites"); require(favorites.length() <= 5)
            for (f in 0 until favorites.length()) { val favorite = favorites.getJSONObject(f); require(PlanType.entries.any { it.name == favorite.getString("type") } && favorite.getString("name").length in 1..60); favorite.getLong("createdAt") }
            item.getBoolean("active"); item.getLong("createdAt"); item
        }
        require(validatedSchools.count { it.getBoolean("active") } <= 1)
        val fontFiles = (0 until fonts.length()).map { index ->
            val item = fonts.getJSONObject(index); val id = item.getString("id"); val name = item.getString("name")
            require(fontId.matches(id) && name.length in 1..80)
            val bytes = Base64.decode(item.getString("data"), Base64.NO_WRAP)
            require(bytes.size in 1..10 * 1024 * 1024 && supportedFontHeader(bytes))
            Triple(id, name, bytes)
        }
        require(fontFiles.map { it.first }.distinct().size == fontFiles.size)
        val displayData = root.getJSONObject("display"); val appearanceData = root.getJSONObject("appearance"); val syncData = root.getJSONObject("sync")
        // Fresh installations only: avoid destructive merge/overwrite across different stores.
        check(db.schoolDao().getAll().isEmpty()) { "Import nur möglich, wenn noch keine Schule eingerichtet ist." }
        val dir = File(app.filesDir, "imported_fonts")
        check(dir.exists() || dir.mkdirs())
        val createdFiles = mutableListOf<File>()
        val insertedIds = mutableListOf<Long>()
        val oldDisplay = prefsToJson(display); val oldAppearance = prefsToJson(appearance)
        val oldSync = prefsToJson(sync); val oldFontPrefs = prefsToJson(fontPrefs)
        try {
            fontFiles.forEach { (id, _, bytes) ->
                val file = File(dir, "$id.font"); check(!file.exists()) { "Schriftdatei ist bereits vorhanden." }
                file.writeBytes(bytes); createdFiles += file
                try { Typeface.Builder(file).build() } catch (_: RuntimeException) { error("Ungültige Schriftdatei.") }
            }
            db.withTransaction {
                check(db.schoolDao().getAll().isEmpty()) { "Es ist bereits eine Schule eingerichtet." }
                validatedSchools.forEach { item ->
                    val id = db.schoolDao().insert(School(id = item.getLong("id"), name = item.getString("name"), schoolNumber = item.getString("number"), username = item.getString("username"), serverSuffix = item.getInt("server"), isActive = item.getBoolean("active"), createdAt = item.getLong("createdAt")))
                    insertedIds += id
                    check(credentials.edit().putString(id.toString(), item.getString("password")).commit())
                    val favorites = item.getJSONArray("favorites")
                    for (f in 0 until favorites.length()) { val fav = favorites.getJSONObject(f); check(db.favoriteDao().insert(Favorite(id, fav.getString("type"), fav.getString("name"), fav.getLong("createdAt"))) != -1L) }
                }
                check(display.edit().also { writePrefs(it.clear(), displayData) }.commit())
                check(appearance.edit().also { writePrefs(it.clear(), appearanceData) }.commit())
                check(sync.edit().also { writePrefs(it.clear(), syncData) }.commit())
                check(fontPrefs.edit().apply { clear(); fontFiles.forEach { (id, name, _) -> putString(id, name) } }.commit())
            }
        } catch (e: Exception) {
            // Rollback best effort; no previously configured schools are allowed here.
            insertedIds.forEach { credentials.edit().remove(it.toString()).commit() }
            createdFiles.forEach { it.delete() }
            runCatching { display.edit().also { writePrefs(it.clear(), oldDisplay) }.commit() }
            runCatching { appearance.edit().also { writePrefs(it.clear(), oldAppearance) }.commit() }
            runCatching { sync.edit().also { writePrefs(it.clear(), oldSync) }.commit() }
            runCatching { fontPrefs.edit().also { writePrefs(it.clear(), oldFontPrefs) }.commit() }
            throw e
        }
    }
}
