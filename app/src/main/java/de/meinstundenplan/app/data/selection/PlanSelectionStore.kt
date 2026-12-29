package de.meinstundenplan.app.data.selection

import android.content.SharedPreferences
import de.meinstundenplan.app.data.model.PlanType

internal data class PlanSelection(val type: PlanType, val name: String)

internal interface SelectionStorage {
    fun get(key: String): String?
    fun put(values: Map<String, String>)
    fun remove(keys: List<String>)
}

internal class SharedSelectionStorage(private val preferences: SharedPreferences) : SelectionStorage {
    override fun get(key: String): String? = preferences.getString(key, null)
    override fun put(values: Map<String, String>) {
        preferences.edit().apply { values.forEach { (key, value) -> putString(key, value) } }.apply()
    }
    override fun remove(keys: List<String>) {
        preferences.edit().apply { keys.forEach { remove(it) } }.apply()
    }
}

internal class PlanSelectionStore(private val storage: SelectionStorage) {
    private fun typeKey(id: Long) = "last_plan_type_$id"
    private fun nameKey(id: Long, type: PlanType) = "last_plan_name_${id}_${type.name}"

    fun load(id: Long): PlanSelection {
        val type = PlanType.entries.find { it.name == storage.get(typeKey(id)) } ?: PlanType.KLASSEN
        return loadType(id, type)
    }

    fun loadType(id: Long, type: PlanType) = PlanSelection(type, storage.get(nameKey(id, type)).orEmpty())

    fun save(id: Long, selection: PlanSelection) {
        storage.put(mapOf(typeKey(id) to selection.type.name, nameKey(id, selection.type) to selection.name))
    }

    fun remove(id: Long) {
        storage.remove(listOf(typeKey(id)) + PlanType.entries.map { nameKey(id, it) })
    }
}
