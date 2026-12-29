package de.meinstundenplan.app.data.cache

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import de.meinstundenplan.app.data.model.PlanType
import de.meinstundenplan.app.data.model.School
import org.json.JSONObject
import java.time.LocalDate

data class CachedXml(val xml: String, val savedAt: Long)

/** Encrypted on-device cache. Credentials are never part of the cached document. */
class PlanCache private constructor(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(context, "offline_plans", MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(), EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV, EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    private val deletedSchools = mutableSetOf<Long>()
    private fun key(school: School, type: PlanType, date: LocalDate) = planCacheKey(school.id, school.serverSuffix, type, date)

    @Synchronized fun read(school: School, type: PlanType, date: LocalDate): CachedXml? {
        if (school.id in deletedSchools) return null
        return runCatching {
            val raw = prefs.getString(key(school, type, date), null) ?: return null
            val item = JSONObject(raw)
            CachedXml(item.getString("xml"), item.getLong("savedAt"))
        }.getOrNull()
    }

    @Synchronized fun write(school: School, type: PlanType, date: LocalDate, xml: String) {
        if (school.id in deletedSchools || xml.toByteArray(Charsets.UTF_8).size > 2_000_000) return
        val cacheKey = key(school, type, date)
        val item = JSONObject().put("xml", xml).put("savedAt", System.currentTimeMillis()).toString()
        prefs.edit().putString(cacheKey, item).apply()
        val entries = prefs.all.filterKeys { it.startsWith(planCachePrefix(school.id)) }.map { entry ->
            entry.key to runCatching { JSONObject(entry.value as String).getLong("savedAt") }.getOrDefault(0L)
        }
        val expired = keysToEvict(entries)
        if (expired.isNotEmpty()) prefs.edit().apply { expired.forEach { remove(it) } }.apply()
    }

    private fun catalogKey(school: School) = "catalog:${school.id}:${school.serverSuffix}"

    @Synchronized fun readCatalog(school: School): CachedXml? {
        if (school.id in deletedSchools) return null
        val direct = runCatching { prefs.getString(catalogKey(school), null) }.getOrNull()
        val candidates = prefs.all.filterKeys { it.startsWith("${planCachePrefix(school.id)}${school.serverSuffix}:${PlanType.KLASSEN.name}:") }
            .values.mapNotNull { it as? String }
        fun decode(raw: String): CachedXml? = runCatching { JSONObject(raw).let { CachedXml(it.getString("xml"), it.getLong("savedAt")) } }.getOrNull()
        return direct?.let(::decode) ?: candidates.mapNotNull(::decode).maxByOrNull { it.savedAt }
    }

    @Synchronized fun writeCatalog(school: School, xml: String) {
        if (school.id in deletedSchools || xml.toByteArray(Charsets.UTF_8).size > 2_000_000) return
        prefs.edit().putString(catalogKey(school), JSONObject().put("xml", xml).put("savedAt", System.currentTimeMillis()).toString()).apply()
    }

    @Synchronized fun removeSchool(id: Long) {
        deletedSchools += id
        prefs.edit().apply { prefs.all.keys.filter { it.startsWith(planCachePrefix(id)) || it.startsWith("catalog:$id:") }.forEach { remove(it) } }.apply()
    }

    companion object {
        @Volatile private var instance: PlanCache? = null
        fun get(context: Context): PlanCache = instance ?: synchronized(this) {
            instance ?: PlanCache(context.applicationContext).also { instance = it }
        }
    }
}
