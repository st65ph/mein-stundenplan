package de.meinstundenplan.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.meinstundenplan.app.data.local.AppDatabase
import de.meinstundenplan.app.data.model.School
import de.meinstundenplan.app.data.model.Favorite
import de.meinstundenplan.app.ui.theme.ImportedFontStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SetupBackupTest {
    @Test fun exportsAndRestoresSetupAndRejectsWrongPassword() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getInstance(context)
        val display = context.getSharedPreferences("plan_display", Context.MODE_PRIVATE)
        val appearance = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
        val sync = context.getSharedPreferences("plan_sync", Context.MODE_PRIVATE)
        val secret = EncryptedSharedPreferences.create(context, "credentials", MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(), EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV, EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
        val id = db.schoolDao().insert(School(name = "Testschule", schoolNumber = "123456", username = "schueler", serverSuffix = 2, isActive = true))
        secret.edit().putString(id.toString(), "school-secret-test").commit()
        db.favoriteDao().insert(Favorite(id, "KLASSEN", "10a"))
        display.edit().putStringSet("subjects_${id}_KLASSEN_10a", setOf("Bio")).putString("subject_color_${id}_Ma", "#112233").commit()
        val fontStore = ImportedFontStore(context)
        val systemFont = File("/system/fonts/Roboto-Regular.ttf")
        assertTrue(systemFont.exists())
        val font = fontStore.import(Uri.fromFile(systemFont))
        appearance.edit().putString("font", "custom:${font.id}").putString("design", "FOREST").commit()
        sync.edit().putBoolean("enabled", true).putInt("minutes", 10).commit()
        val file = File(context.cacheDir, "test-backup.mspb")
        val uri = Uri.fromFile(file)
        val backup = SetupBackup(context)
        val password = "correct backup password".toCharArray()
        backup.export(uri, password)
        assertFalse(file.readBytes().toString(Charsets.ISO_8859_1).contains("school-secret-test"))
        db.schoolDao().deleteById(id); secret.edit().clear().commit(); display.edit().clear().commit()
        appearance.edit().clear().commit(); sync.edit().clear().commit(); fontStore.delete(font.id)
        try { backup.restore(uri, "wrong password".toCharArray()); fail("Wrong password accepted") } catch (_: Exception) { }
        assertTrue(db.schoolDao().getAll().isEmpty())
        backup.restore(uri, password)
        val school = db.schoolDao().getAll().single()
        assertEquals(id, school.id)
        assertEquals("123456", school.schoolNumber)
        assertEquals(2, school.serverSuffix)
        assertTrue(school.isActive)
        assertEquals("school-secret-test", secret.getString(id.toString(), null))
        assertEquals("10a", db.favoriteDao().forSchool(id).single().name)
        assertEquals(setOf("Bio"), display.getStringSet("subjects_${id}_KLASSEN_10a", null))
        assertEquals("#112233", display.getString("subject_color_${id}_Ma", null))
        assertEquals("FOREST", appearance.getString("design", null))
        assertEquals("custom:${font.id}", appearance.getString("font", null))
        assertNotNull(fontStore.file(font.id))
        assertTrue(sync.getBoolean("enabled", false))
        assertEquals(10, sync.getInt("minutes", 0))
        try { backup.restore(uri, password); fail("Restore into existing setup accepted") } catch (_: IllegalStateException) { }
        assertEquals("school-secret-test", secret.getString(id.toString(), null))
        file.delete()
        Unit
    }
}
